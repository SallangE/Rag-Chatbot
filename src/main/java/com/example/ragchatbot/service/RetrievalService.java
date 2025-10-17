package com.example.ragchatbot.service;

import com.example.ragchatbot.dto.ChatRequest;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class RetrievalService {
    
    @Autowired
    private EmbeddingModel embeddingModel;
    
    @Autowired
    private EmbeddingStore<TextSegment> embeddingStore;
    
    @Autowired
    private QueryStrategyService queryStrategyService;
    
    /**
     * 기본 검색: 단일 쿼리로 유사도 검색
     */
    public List<EmbeddingMatch<TextSegment>> basicRetrieval(String query, int topK, double minScore) {
        log.info("Basic retrieval for query: {}", query);
        
        Embedding queryEmbedding = embeddingModel.embed(query).content();
        
        List<EmbeddingMatch<TextSegment>> results = embeddingStore.findRelevant(
            queryEmbedding, 
            topK * 2, // 더 많이 가져온 후 필터링
            minScore
        );
        
        // 중복 제거 (같은 document_id + chunk_index)
        results = deduplicateResults(results);
        
        // topK개만 반환
        return results.stream()
            .limit(topK)
            .collect(Collectors.toList());
    }
    
    /**
     * Multi-Query Retrieval: 여러 쿼리로 검색 후 결과 병합
     */
    public List<EmbeddingMatch<TextSegment>> multiQueryRetrieval(
        String originalQuery, 
        int topK, 
        double minScore
    ) {
        log.info("Multi-query retrieval for: {}", originalQuery);
        
        // 1. 다중 쿼리 생성
        List<String> queries = queryStrategyService.generateMultiQueries(originalQuery);
        
        // 2. 각 쿼리로 검색
        Map<String, EmbeddingMatch<TextSegment>> allResults = new HashMap<>();
        
        for (String query : queries) {
            Embedding queryEmbedding = embeddingModel.embed(query).content();
            List<EmbeddingMatch<TextSegment>> results = embeddingStore.findRelevant(
                queryEmbedding, 
                topK,
                minScore
            );
            
            // 결과 병합 (최대 유사도 점수 유지)
            for (EmbeddingMatch<TextSegment> match : results) {
                String key = getMatchKey(match);
                double currentScore = getScore(match);
                
                if (!allResults.containsKey(key) || 
                    getScore(allResults.get(key)) < currentScore) {
                    allResults.put(key, match);
                }
            }
        }
        
        // 3. 점수 기준 정렬 후 topK 반환
        return allResults.values().stream()
            .sorted(Comparator.comparingDouble(this::getScore).reversed())
            .limit(topK)
            .collect(Collectors.toList());
    }
    
    /**
     * HyDE Retrieval: 가상 문서 생성 후 검색
     */
    public List<EmbeddingMatch<TextSegment>> hydeRetrieval(
        String query, 
        int topK, 
        double minScore
    ) {
        log.info("HyDE retrieval for: {}", query);
        
        // 1. 가상 답변 생성
        String hypotheticalDoc = queryStrategyService.generateHypotheticalAnswer(query);
        
        // 2. 가상 답변으로 검색
        Embedding hydeEmbedding = embeddingModel.embed(hypotheticalDoc).content();
        
        List<EmbeddingMatch<TextSegment>> results = embeddingStore.findRelevant(
            hydeEmbedding, 
            topK,
            minScore
        );
        
        return deduplicateResults(results);
    }
    
    /**
     * Decomposition Retrieval: 질문 분해 후 각각 검색
     */
    public List<EmbeddingMatch<TextSegment>> decompositionRetrieval(
        String complexQuery, 
        int topK, 
        double minScore
    ) {
        log.info("Decomposition retrieval for: {}", complexQuery);
        
        // 1. 질문 분해
        List<String> subQueries = queryStrategyService.decompose(complexQuery);
        
        if (subQueries.isEmpty()) {
            // 분해 실패 시 기본 검색
            return basicRetrieval(complexQuery, topK, minScore);
        }
        
        // 2. 각 하위 질문으로 검색
        Map<String, EmbeddingMatch<TextSegment>> allResults = new HashMap<>();
        
        for (String subQuery : subQueries) {
            Embedding queryEmbedding = embeddingModel.embed(subQuery).content();
            List<EmbeddingMatch<TextSegment>> results = embeddingStore.findRelevant(
                queryEmbedding, 
                topK / subQueries.size() + 1,
                minScore
            );
            
            for (EmbeddingMatch<TextSegment> match : results) {
                String key = getMatchKey(match);
                double currentScore = getScore(match);
                
                if (!allResults.containsKey(key) || 
                    getScore(allResults.get(key)) < currentScore) {
                    allResults.put(key, match);
                }
            }
        }
        
        // 3. 정렬 후 반환
        return allResults.values().stream()
            .sorted(Comparator.comparingDouble(this::getScore).reversed())
            .limit(topK)
            .collect(Collectors.toList());
    }
    
    /**
     * 전략에 따른 검색 수행
     */
    public List<EmbeddingMatch<TextSegment>> retrieve(ChatRequest request) {
        String query = request.getQuestion();
        int topK = request.getTopK();
        double minScore = request.getMinScore();
        
        return switch (request.getStrategy()) {
            case MULTI_QUERY -> multiQueryRetrieval(query, topK, minScore);
            case HYDE -> hydeRetrieval(query, topK, minScore);
            case DECOMPOSITION -> decompositionRetrieval(query, topK, minScore);
            default -> basicRetrieval(query, topK, minScore);
        };
    }
    
    /**
     * 중복 제거
     */
    private List<EmbeddingMatch<TextSegment>> deduplicateResults(
        List<EmbeddingMatch<TextSegment>> results
    ) {
        Map<String, EmbeddingMatch<TextSegment>> uniqueResults = new LinkedHashMap<>();
        
        for (EmbeddingMatch<TextSegment> match : results) {
            String key = getMatchKey(match);
            if (!uniqueResults.containsKey(key)) {
                uniqueResults.put(key, match);
            }
        }
        
        return new ArrayList<>(uniqueResults.values());
    }
    
    /**
     * 매치 고유 키 생성
     */
    private String getMatchKey(EmbeddingMatch<TextSegment> match) {
        String docId = match.embedded().metadata().getString("document_id");
        String chunkIdx = match.embedded().metadata().getString("chunk_index");
        return docId + "_" + chunkIdx;
    }
    
    /**
     * 유사도 점수 가져오기 (API 버전 대응)
     */
    private double getScore(EmbeddingMatch<TextSegment> match) {
        try {
            // LangChain4j 최신 버전
            return match.score();
        } catch (NoSuchMethodError e) {
            // 구버전 대응: score 필드 직접 접근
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
}