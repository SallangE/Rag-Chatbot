package com.example.ragchatbot.service;

import dev.langchain4j.model.chat.ChatLanguageModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class QueryStrategyService {
    
    @Autowired
    private ChatLanguageModel chatLanguageModel;
    
    /**
     * Multi-Query: 원본 질문을 여러 관점으로 재작성
     */
    public List<String> generateMultiQueries(String originalQuery) {
        log.info("Generating multi-queries for: {}", originalQuery);
        
        String prompt = String.format("""
            당신은 검색 쿼리 생성 전문가입니다.
            다음 질문을 3가지 다른 관점으로 재작성해주세요.
            각 질문은 원본의 의도를 유지하되, 다른 표현과 키워드를 사용하세요.
            
            원본 질문: %s
            
            다음 형식으로 답변해주세요:
            1. [첫 번째 재작성 질문]
            2. [두 번째 재작성 질문]
            3. [세 번째 재작성 질문]
            """, originalQuery);
        
        String response = chatLanguageModel.generate(prompt);
        
        List<String> queries = new ArrayList<>();
        queries.add(originalQuery); // 원본도 포함
        
        // 응답 파싱
        String[] lines = response.split("\n");
        for (String line : lines) {
            line = line.trim();
            if (line.matches("^\\d+\\.\\s+.*")) {
                String query = line.replaceFirst("^\\d+\\.\\s+", "").trim();
                queries.add(query);
            }
        }
        
        log.info("Generated {} queries", queries.size());
        return queries;
    }
    
    /**
     * HyDE (Hypothetical Document Embeddings): 
     * 가상의 답변을 생성하고 그것으로 검색
     */
    public String generateHypotheticalAnswer(String query) {
        log.info("Generating hypothetical answer for: {}", query);
        
        String prompt = String.format("""
            다음 질문에 대한 상세하고 구체적인 답변을 작성해주세요.
            실제 정보를 모르더라도, 질문의 주제와 관련된 전문적인 문서의 일부처럼 작성하세요.
            
            질문: %s
            
            답변 (200-300자):
            """, query);
        
        String hypotheticalDoc = chatLanguageModel.generate(prompt);
        log.debug("Hypothetical document generated: {}", hypotheticalDoc);
        
        return hypotheticalDoc;
    }
    
    /**
     * Query Decomposition: 복잡한 질문을 하위 질문으로 분해
     */
    public List<String> decompose(String complexQuery) {
        log.info("Decomposing complex query: {}", complexQuery);
        
        String prompt = String.format("""
            다음 복잡한 질문을 더 단순한 하위 질문들로 분해해주세요.
            각 하위 질문은 독립적으로 답변 가능해야 합니다.
            
            복잡한 질문: %s
            
            다음 형식으로 답변해주세요:
            1. [첫 번째 하위 질문]
            2. [두 번째 하위 질문]
            3. [세 번째 하위 질문]
            
            최대 3개까지만 생성하세요.
            """, complexQuery);
        
        String response = chatLanguageModel.generate(prompt);
        
        List<String> subQueries = new ArrayList<>();
        String[] lines = response.split("\n");
        
        for (String line : lines) {
            line = line.trim();
            if (line.matches("^\\d+\\.\\s+.*")) {
                String query = line.replaceFirst("^\\d+\\.\\s+", "").trim();
                subQueries.add(query);
            }
        }
        
        log.info("Decomposed into {} sub-queries", subQueries.size());
        return subQueries;
    }
    
    /**
     * Query Expansion: 쿼리에 동의어와 관련어 추가
     */
    public List<String> expandQuery(String query) {
        log.info("Expanding query: {}", query);
        
        String prompt = String.format("""
            다음 검색어와 관련된 동의어, 유사어, 관련 개념을 포함하여 
            검색 쿼리를 확장해주세요.
            
            원본 검색어: %s
            
            확장된 검색어 (키워드 나열):
            """, query);
        
        String expanded = chatLanguageModel.generate(prompt);
        
        List<String> expandedQueries = new ArrayList<>();
        expandedQueries.add(query); // 원본 포함
        expandedQueries.add(expanded);
        
        return expandedQueries;
    }
}