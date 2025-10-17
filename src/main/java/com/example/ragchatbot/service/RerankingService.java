package com.example.ragchatbot.service;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RerankingService {
    
    @Autowired
    private ChatLanguageModel chatLanguageModel;
    
    /**
     * Cross-Encoder 방식의 재순위화 (LLM 기반)
     */
    public List<EmbeddingMatch<TextSegment>> rerank(
        String query,
        List<EmbeddingMatch<TextSegment>> candidates,
        int topK
    ) {
        if (candidates.isEmpty() || candidates.size() <= topK) {
            return candidates;
        }
        
        log.info("Reranking {} candidates for query: {}", candidates.size(), query);
        
        // 1. 각 후보에 대해 관련성 점수 계산
        List<ScoredMatch> scoredMatches = new ArrayList<>();
        
        for (int i = 0; i < candidates.size(); i++) {
            EmbeddingMatch<TextSegment> match = candidates.get(i);
            double relevanceScore = calculateRelevance(query, match.embedded().text());
            
            scoredMatches.add(new ScoredMatch(
                match,
                relevanceScore,
                i
            ));
        }
        
        // 2. 재순위화된 결과 정렬
        scoredMatches.sort(Comparator.comparingDouble(ScoredMatch::relevanceScore).reversed());
        
        // 3. topK 반환
        List<EmbeddingMatch<TextSegment>> reranked = scoredMatches.stream()
            .limit(topK)
            .map(ScoredMatch::match)
            .collect(Collectors.toList());
        
        log.info("Reranked to top {} results", topK);
        return reranked;
    }
    
    /**
     * LLM을 사용한 관련성 점수 계산
     */
    private double calculateRelevance(String query, String document) {
        String prompt = String.format("""
            다음 질문과 문서의 관련성을 0-10 사이의 점수로 평가해주세요.
            숫자만 출력하세요.
            
            질문: %s
            
            문서: %s
            
            점수:
            """, query, document.substring(0, Math.min(500, document.length())));
        
        try {
            String response = chatLanguageModel.generate(prompt).trim();
            // 숫자만 추출
            String scoreStr = response.replaceAll("[^0-9.]", "");
            return Double.parseDouble(scoreStr) / 10.0; // 0-1로 정규화
        } catch (Exception e) {
            log.warn("Failed to parse relevance score, using default: {}", e.getMessage());
            return 0.5; // 기본값
        }
    }
    
    /**
     * 간단한 키워드 기반 재순위화 (빠른 방식)
     */
    public List<EmbeddingMatch<TextSegment>> fastRerank(
        String query,
        List<EmbeddingMatch<TextSegment>> candidates,
        int topK
    ) {
        log.info("Fast reranking {} candidates", candidates.size());
        
        // 질문의 키워드 추출
        Set<String> queryKeywords = extractKeywords(query);
        
        List<ScoredMatch> scoredMatches = new ArrayList<>();
        
        for (int i = 0; i < candidates.size(); i++) {
            EmbeddingMatch<TextSegment> match = candidates.get(i);
            String text = match.embedded().text().toLowerCase();
            
            // 키워드 매칭 점수 계산
            long keywordMatches = queryKeywords.stream()
                .filter(text::contains)
                .count();
            
            double keywordScore = (double) keywordMatches / queryKeywords.size();
            
            // 원본 유사도 점수 가져오기
            double embeddingScore = getScore(match);
            
            // 원본 유사도와 키워드 점수 결합
            double combinedScore = (embeddingScore * 0.7) + (keywordScore * 0.3);
            
            scoredMatches.add(new ScoredMatch(match, combinedScore, i));
        }
        
        return scoredMatches.stream()
            .sorted(Comparator.comparingDouble(ScoredMatch::relevanceScore).reversed())
            .limit(topK)
            .map(ScoredMatch::match)
            .collect(Collectors.toList());
    }
    
    /**
     * 키워드 추출 (간단한 방식)
     */
    private Set<String> extractKeywords(String text) {
        // 불용어 제거 및 키워드 추출
        Set<String> stopwords = Set.of("은", "는", "이", "가", "을", "를", "에", "의", "와", "과");
        
        return Arrays.stream(text.toLowerCase().split("\\s+"))
            .map(word -> word.replaceAll("[^가-힣a-z0-9]", ""))
            .filter(word -> word.length() > 1)
            .filter(word -> !stopwords.contains(word))
            .collect(Collectors.toSet());
    }
    
    /**
     * 유사도 점수 가져오기 (API 버전 대응)
     */
    private double getScore(EmbeddingMatch<TextSegment> match) {
        try {
            return match.score();
        } catch (NoSuchMethodError e) {
            try {
                var scoreField = match.getClass().getDeclaredField("score");
                scoreField.setAccessible(true);
                return (double) scoreField.get(match);
            } catch (Exception ex) {
                log.warn("Failed to get score from EmbeddingMatch", ex);
                return 0.0;
            }
        }
    }
    
    /**
     * 점수가 매겨진 매치
     */
    private record ScoredMatch(
        EmbeddingMatch<TextSegment> match,
        double relevanceScore,
        int originalIndex
    ) {}
}