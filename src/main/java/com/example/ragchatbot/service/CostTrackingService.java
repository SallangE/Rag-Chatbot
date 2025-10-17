package com.example.ragchatbot.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class CostTrackingService {
    
    // 비용 상수
    private static final double TITAN_EMBED_COST_PER_1K_TOKENS = 0.0001; // $0.0001 per 1K tokens
    private static final double CLAUDE_SONNET_INPUT_COST_PER_1K_TOKENS = 0.003; // $0.003 per 1K tokens
    private static final double CLAUDE_SONNET_OUTPUT_COST_PER_1K_TOKENS = 0.015; // $0.015 per 1K tokens
    
    // 추적 변수 (ThreadLocal로 스레드 안전성 보장)
    private final ThreadLocal<Double> lastEmbeddingCost = ThreadLocal.withInitial(() -> 0.0);
    private final ThreadLocal<Double> lastLLMCost = ThreadLocal.withInitial(() -> 0.0);
    private final ThreadLocal<Integer> lastInputTokens = ThreadLocal.withInitial(() -> 0);
    private final ThreadLocal<Integer> lastOutputTokens = ThreadLocal.withInitial(() -> 0);
    
    /**
     * 추적 시작
     */
    public void startTracking() {
        lastEmbeddingCost.set(0.0);
        lastLLMCost.set(0.0);
        lastInputTokens.set(0);
        lastOutputTokens.set(0);
    }
    
    /**
     * 임베딩 비용 계산
     */
    public double calculateEmbeddingCost(String text) {
        int tokens = estimateTokens(text);
        double cost = (tokens / 1000.0) * TITAN_EMBED_COST_PER_1K_TOKENS;
        
        // 현재 비용에 추가
        lastEmbeddingCost.set(lastEmbeddingCost.get() + cost);
        
        log.debug("Embedding cost: {} tokens, ${}", tokens, String.format("%.6f", cost));
        return cost;
    }
    
    /**
     * LLM 비용 계산
     */
    public double calculateLLMCost(String input, String output) {
        int inputTokens = estimateTokens(input);
        int outputTokens = estimateTokens(output);
        
        double inputCost = (inputTokens / 1000.0) * CLAUDE_SONNET_INPUT_COST_PER_1K_TOKENS;
        double outputCost = (outputTokens / 1000.0) * CLAUDE_SONNET_OUTPUT_COST_PER_1K_TOKENS;
        double totalCost = inputCost + outputCost;
        
        lastInputTokens.set(inputTokens);
        lastOutputTokens.set(outputTokens);
        lastLLMCost.set(totalCost);
        
        log.debug("LLM cost: input={} tokens (${}) + output={} tokens (${}), total=${}",
            inputTokens, String.format("%.6f", inputCost),
            outputTokens, String.format("%.6f", outputCost),
            String.format("%.6f", totalCost));
        
        return totalCost;
    }
    
    /**
     * 마지막 임베딩 비용 조회
     */
    public double getLastEmbeddingCost() {
        return lastEmbeddingCost.get();
    }
    
    /**
     * 마지막 LLM 비용 조회
     */
    public double getLastLLMCost() {
        return lastLLMCost.get();
    }
    
    /**
     * 마지막 총 비용 조회
     */
    public double getLastTotalCost() {
        return lastEmbeddingCost.get() + lastLLMCost.get();
    }
    
    /**
     * 마지막 토큰 수 조회
     */
    public int getLastInputTokens() {
        return lastInputTokens.get();
    }
    
    public int getLastOutputTokens() {
        return lastOutputTokens.get();
    }
    
    public int getLastTotalTokens() {
        return lastInputTokens.get() + lastOutputTokens.get();
    }
    
    /**
     * 토큰 수 추정 (간단한 방식)
     * 한국어: 약 1.5자당 1토큰
     * 영어: 약 4자당 1토큰
     */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        
        // 한글과 영문 분리
        long koreanChars = text.chars().filter(c -> c >= 0xAC00 && c <= 0xD7A3).count();
        long otherChars = text.length() - koreanChars;
        
        // 한글: 1.5자당 1토큰, 영문: 4자당 1토큰
        return (int) ((koreanChars / 1.5) + (otherChars / 4.0));
    }
    
    /**
     * 추적 정보 초기화
     */
    public void reset() {
        lastEmbeddingCost.remove();
        lastLLMCost.remove();
        lastInputTokens.remove();
        lastOutputTokens.remove();
    }
}