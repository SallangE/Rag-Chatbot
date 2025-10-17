package com.example.ragchatbot.service;

import com.example.ragchatbot.dto.ChatRequest;
import com.example.ragchatbot.dto.ChatResponse;
import com.example.ragchatbot.entity.Conversation;
import com.example.ragchatbot.entity.Message;
import com.example.ragchatbot.entity.QueryLog;
import com.example.ragchatbot.repository.QueryLogRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ChatService {
    
    @Autowired
    private ChatLanguageModel chatLanguageModel;
    
    @Autowired
    private ConversationService conversationService;
    
    @Autowired
    private RetrievalService retrievalService;
    
    @Autowired
    private RerankingService rerankingService;
    
    @Autowired
    private CostTrackingService costTrackingService;
    
    @Autowired
    private QueryLogRepository queryLogRepository;
    
    @Autowired
    private ObjectMapper objectMapper;
    
    private static final int MAX_HISTORY_MESSAGES = 6; // 최근 3턴(6개 메시지)
    
    /**
     * RAG 기반 질의응답 (엔터프라이즈 버전)
     */
    @Transactional
    public ChatResponse chat(ChatRequest request) {
        long startTime = System.currentTimeMillis();
        
        String query = request.getQuestion();
        log.info("Processing chat request - Query: {}, Strategy: {}, Session: {}", 
            query, request.getStrategy(), request.getSessionId());
        
        try {
            // 1. 대화 세션 준비
            Conversation conversation = conversationService.getOrCreateConversation(
                request.getSessionId(), 
                request.getUserId()
            );
            
            // 2. 사용자 메시지 저장
            conversationService.saveUserMessage(conversation, query);
            
            // 3. 대화 히스토리 로드 (옵션)
            String conversationHistory = "";
            if (request.getUseHistory() && request.getSessionId() != null) {
                List<Message> recentMessages = conversationService.getRecentMessages(
                    request.getSessionId(), 
                    MAX_HISTORY_MESSAGES
                );
                conversationHistory = conversationService.formatHistoryForPrompt(recentMessages);
            }
            
            // 4. 문서 검색 (전략에 따라)
            List<EmbeddingMatch<TextSegment>> retrievedDocs = retrievalService.retrieve(request);
            
            log.info("Retrieved {} documents before reranking", retrievedDocs.size());
            
            // 5. Re-ranking (옵션)
            if (request.getUseReranking() && retrievedDocs.size() > request.getTopK()) {
                retrievedDocs = rerankingService.fastRerank(
                    query, 
                    retrievedDocs, 
                    request.getTopK()
                );
                log.info("Reranked to top {} documents", retrievedDocs.size());
            }
            
            // 검색 결과 없음
            if (retrievedDocs.isEmpty()) {
                return handleNoContext(
                    conversation, 
                    query, 
                    startTime,
                    request
                );
            }
            
            // 6. 컨텍스트 생성
            String context = buildContext(retrievedDocs);
            
            // 7. 프롬프트 생성
            String prompt = buildPrompt(context, query, conversationHistory);
            
            // 8. LLM 호출 (비용 추적)
            costTrackingService.startTracking();
            String answer = chatLanguageModel.generate(prompt);
            double llmCost = costTrackingService.getLastLLMCost();
            
            // 9. 출처 정보 생성
            List<ChatResponse.SourceInfo> sources = buildSourceInfo(retrievedDocs);
            
            // 10. 메트릭 계산
            long responseTime = System.currentTimeMillis() - startTime;
            double embeddingCost = calculateEmbeddingCost(request.getStrategy());
            double totalCost = embeddingCost + llmCost;
            int tokensUsed = estimateTokens(prompt + answer);
            
            ChatResponse.MetricsInfo metrics = ChatResponse.MetricsInfo.builder()
                .responseTimeMs(responseTime)
                .embeddingCost(embeddingCost)
                .llmCost(llmCost)
                .totalCost(totalCost)
                .tokensUsed(tokensUsed)
                .build();
            
            // 11. AI 응답 저장
            String sourcesJson = serializeSources(sources);
            conversationService.saveAssistantMessage(
                conversation,
                answer,
                retrievedDocs.size(),
                sourcesJson,
                responseTime,
                tokensUsed,
                totalCost
            );
            
            // 12. 쿼리 로그 저장
            saveQueryLog(request, retrievedDocs.size(), responseTime, 
                embeddingCost, llmCost, totalCost, true, null);
            
            log.info("Chat completed successfully - Time: {}ms, Cost: ${}", 
                responseTime, String.format("%.6f", totalCost));
            
            // 13. 응답 반환
            return ChatResponse.builder()
                .answer(answer)
                .sessionId(conversation.getSessionId())
                .sources(sources)
                .hasContext(true)
                .retrievedChunks(retrievedDocs.size())
                .metrics(metrics)
                .queryStrategy(request.getStrategy().name())
                .build();
            
        } catch (Exception e) {
            log.error("Error processing chat request", e);
            
            // 오류 로그 저장
            saveQueryLog(request, 0, 
                System.currentTimeMillis() - startTime, 
                0.0, 0.0, 0.0, false, e.getMessage());
            
            throw new RuntimeException("채팅 처리 중 오류가 발생했습니다: " + e.getMessage(), e);
        }
    }
    
    /**
     * 검색 결과 없을 때 처리
     */
    private ChatResponse handleNoContext(
        Conversation conversation,
        String query,
        long startTime,
        ChatRequest request
    ) {
        String answer = "죄송합니다. 질문과 관련된 문서를 찾을 수 없습니다. " +
                       "다른 표현으로 질문하시거나, 더 구체적으로 질문해주세요.";
        
        long responseTime = System.currentTimeMillis() - startTime;
        
        // 응답 저장
        conversationService.saveAssistantMessage(
            conversation, answer, 0, null, responseTime, 0, 0.0
        );
        
        // 로그 저장
        saveQueryLog(request, 0, responseTime, 0.0, 0.0, 0.0, true, null);
        
        return ChatResponse.builder()
            .answer(answer)
            .sessionId(conversation.getSessionId())
            .sources(List.of())
            .hasContext(false)
            .retrievedChunks(0)
            .metrics(ChatResponse.MetricsInfo.builder()
                .responseTimeMs(responseTime)
                .embeddingCost(0.0)
                .llmCost(0.0)
                .totalCost(0.0)
                .tokensUsed(0)
                .build())
            .queryStrategy(request.getStrategy().name())
            .build();
    }
    
    /**
     * 컨텍스트 생성
     */
    private String buildContext(List<EmbeddingMatch<TextSegment>> matches) {
        return matches.stream()
            .map(match -> {
                String filename = match.embedded().metadata().getString("filename");
                String text = match.embedded().text();
                return String.format("[출처: %s]\n%s", filename, text);
            })
            .collect(Collectors.joining("\n\n---\n\n"));
    }
    
    /**
     * 프롬프트 생성 (대화 히스토리 포함)
     */
    private String buildPrompt(String context, String query, String conversationHistory) {
        StringBuilder prompt = new StringBuilder();
        
        prompt.append("""
            당신은 제공된 문서를 기반으로 질문에 답변하는 전문 AI 어시스턴트입니다.
            
            # 중요 규칙
            1. 제공된 참고 문서의 내용만을 바탕으로 답변하세요
            2. 문서에 없는 내용은 절대 추측하거나 상상하지 마세요
            3. 답변은 명확하고 구체적으로 작성하세요
            4. 출처가 명확하지 않은 내용은 언급하지 마세요
            5. 한국어로 답변하세요
            6. 문서에서 답을 찾을 수 없다면 솔직히 "제공된 문서에서 해당 정보를 찾을 수 없습니다"라고 답변하세요
            
            """);
        
        // 대화 히스토리 추가
        if (!conversationHistory.isEmpty()) {
            prompt.append("# 이전 대화 내역\n");
            prompt.append(conversationHistory);
            prompt.append("\n\n");
        }
        
        // 참고 문서
        prompt.append("# 참고 문서\n");
        prompt.append(context);
        prompt.append("\n\n");
        
        // 현재 질문
        prompt.append("# 질문\n");
        prompt.append(query);
        prompt.append("\n\n");
        
        prompt.append("# 답변\n");
        
        return prompt.toString();
    }
    
    /**
     * 출처 정보 생성
     */
    private List<ChatResponse.SourceInfo> buildSourceInfo(
        List<EmbeddingMatch<TextSegment>> matches
    ) {
        return matches.stream()
            .map(match -> {
                String filename = match.embedded().metadata().getString("filename");
                String chunkIndex = match.embedded().metadata().getString("chunk_index");
                String text = match.embedded().text();
                String preview = text.length() > 200 
                    ? text.substring(0, 197) + "..." 
                    : text;
                
                return ChatResponse.SourceInfo.builder()
                    .filename(filename)
                    .chunkIndex(chunkIndex)
                    .score(match.score())
                    .preview(preview)
                    .build();
            })
            .collect(Collectors.toList());
    }
    
    /**
     * 임베딩 비용 계산 (전략에 따라)
     */
    private double calculateEmbeddingCost(ChatRequest.QueryStrategyType strategy) {
        // Titan Embedding 비용: $0.0001 per 1K tokens
        int queryCount = switch (strategy) {
            case MULTI_QUERY -> 4; // 원본 + 3개 재작성
            case HYDE -> 2; // 원본 + 가상 문서
            case DECOMPOSITION -> 3; // 평균 3개 하위 질문
            default -> 1; // 기본
        };
        
        double avgTokensPerQuery = 50.0; // 평균 토큰 수
        double totalTokens = queryCount * avgTokensPerQuery;
        
        return (totalTokens / 1000.0) * 0.0001;
    }
    
    /**
     * 토큰 수 추정 (간단한 방식)
     */
    private int estimateTokens(String text) {
        // 한국어는 대략 1.5자당 1토큰
        return (int) (text.length() / 1.5);
    }
    
    /**
     * 출처 정보 JSON 직렬화
     */
    private String serializeSources(List<ChatResponse.SourceInfo> sources) {
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize sources", e);
            return "[]";
        }
    }
    
    /**
     * 쿼리 로그 저장
     */
    private void saveQueryLog(
        ChatRequest request,
        int retrievedCount,
        long responseTime,
        double embeddingCost,
        double llmCost,
        double totalCost,
        boolean success,
        String errorMessage
    ) {
        try {
            QueryLog queryLog = QueryLog.builder()
                .sessionId(request.getSessionId())
                .userId(request.getUserId())
                .query(request.getQuestion())
                .queryStrategy(request.getStrategy().name())
                .retrievedCount(retrievedCount)
                .responseTimeMs(responseTime)
                .embeddingCost(embeddingCost)
                .llmCost(llmCost)
                .totalCost(totalCost)
                .success(success)
                .errorMessage(errorMessage)
                .build();
            
            queryLogRepository.save(queryLog);
        } catch (Exception e) {
            log.error("Failed to save query log", e);
        }
    }
}