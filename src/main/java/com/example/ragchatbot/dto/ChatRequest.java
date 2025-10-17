package com.example.ragchatbot.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRequest {
    
    @NotBlank(message = "질문을 입력해주세요")
    private String question;
    
    private String sessionId; // 대화 세션 ID (없으면 새로 생성)
    
    private String userId; // 사용자 ID (인증 시스템과 연동)
    
    @Builder.Default
    private QueryStrategyType strategy = QueryStrategyType.BASIC;
    
    @Builder.Default
    private Boolean useReranking = true;
    
    @Builder.Default
    private Boolean useHistory = true; // 대화 히스토리 사용 여부
    
    @Builder.Default
    private Integer topK = 5; // 검색할 문서 수
    
    @Builder.Default
    private Double minScore = 0.5; // 최소 유사도 점수
    
    public enum QueryStrategyType {
        BASIC,          // 기본 검색
        MULTI_QUERY,    // 다중 쿼리 생성
        HYDE,           // 가상 문서 생성
        DECOMPOSITION   // 질문 분해
    }
}