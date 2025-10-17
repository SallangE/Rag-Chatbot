package com.example.ragchatbot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatResponse {
    
    private String answer;
    
    private String sessionId;
    
    private List<SourceInfo> sources;
    
    private Boolean hasContext;
    
    private Integer retrievedChunks;
    
    private MetricsInfo metrics;
    
    private String queryStrategy;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SourceInfo {
        private String filename;
        private String chunkIndex;
        private Double score;
        private String preview; // 텍스트 미리보기
    }
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MetricsInfo {
        private Long responseTimeMs;
        private Double embeddingCost;
        private Double llmCost;
        private Double totalCost;
        private Integer tokensUsed;
    }
}