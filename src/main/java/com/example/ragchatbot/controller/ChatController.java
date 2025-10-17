package com.example.ragchatbot.controller;

import com.example.ragchatbot.dto.ChatRequest;
import com.example.ragchatbot.dto.ChatResponse;
import com.example.ragchatbot.service.ChatService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/chat")
@CrossOrigin(origins = "*")
public class ChatController {
    
    @Autowired
    private ChatService chatService;
    
    /**
     * RAG 챗봇 질의응답
     * 
     * @param request 채팅 요청 (질문, 전략, 옵션 등)
     * @return 답변 및 메타데이터
     */
    @PostMapping
    public ResponseEntity<?> chat(@Valid @RequestBody ChatRequest request) {
        try {
            log.info("Chat request received - User: {}, Session: {}, Strategy: {}", 
                request.getUserId(), request.getSessionId(), request.getStrategy());
            
            // 요청 검증
            validateRequest(request);
            
            // 채팅 처리
            ChatResponse response = chatService.chat(request);
            
            log.info("Chat completed - Session: {}, Chunks: {}, Time: {}ms", 
                response.getSessionId(), 
                response.getRetrievedChunks(),
                response.getMetrics().getResponseTimeMs());
            
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            log.warn("Invalid request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                "error", "요청이 올바르지 않습니다",
                "message", e.getMessage()
            ));
            
        } catch (Exception e) {
            log.error("Error processing chat request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "error", "채팅 처리 중 오류가 발생했습니다",
                "message", e.getMessage()
            ));
        }
    }
    
    /**
     * 간단한 질의응답 (기본 옵션 사용)
     */
    @PostMapping("/simple")
    public ResponseEntity<?> simpleChat(@RequestBody Map<String, String> request) {
        try {
            String question = request.get("question");
            
            if (question == null || question.trim().isEmpty()) {
                return ResponseEntity.badRequest().body(Map.of(
                    "error", "질문을 입력해주세요"
                ));
            }
            
            ChatRequest chatRequest = ChatRequest.builder()
                .question(question)
                .strategy(ChatRequest.QueryStrategyType.BASIC)
                .useReranking(true)
                .useHistory(false)
                .topK(5)
                .minScore(0.5)
                .build();
            
            ChatResponse response = chatService.chat(chatRequest);
            
            // 간소화된 응답
            return ResponseEntity.ok(Map.of(
                "answer", response.getAnswer(),
                "hasContext", response.getHasContext(),
                "sources", response.getSources() != null ? response.getSources().size() : 0
            ));
            
        } catch (Exception e) {
            log.error("Error in simple chat", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 헬스체크
     */
    @GetMapping("/health")
    public ResponseEntity<?> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "RAG Chatbot",
            "timestamp", System.currentTimeMillis()
        ));
    }
    
    /**
     * 요청 검증
     */
    private void validateRequest(ChatRequest request) {
        if (request.getTopK() != null && (request.getTopK() < 1 || request.getTopK() > 20)) {
            throw new IllegalArgumentException("topK는 1-20 사이여야 합니다");
        }
        
        if (request.getMinScore() != null && (request.getMinScore() < 0 || request.getMinScore() > 1)) {
            throw new IllegalArgumentException("minScore는 0-1 사이여야 합니다");
        }
    }
}