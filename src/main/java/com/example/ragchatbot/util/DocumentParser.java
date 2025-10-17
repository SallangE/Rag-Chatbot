package com.example.ragchatbot.util;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 문서에서 제목, 섹션, 태그를 자동 추출하는 파서
 */
public class DocumentParser {
    
    // Markdown 헤더 패턴 (# 제목, ## 소제목 등)
    private static final Pattern HEADER_PATTERN = 
        Pattern.compile("^(#{1,6})\\s+(.+)$", Pattern.MULTILINE);
    
    // 키워드 사전 (실제로는 더 정교하게)
    private static final Map<String, List<String>> KEYWORD_CATEGORIES = new HashMap<>();
    
    static {
        KEYWORD_CATEGORIES.put("AWS", Arrays.asList("aws", "bedrock", "클라우드", "아마존"));
        KEYWORD_CATEGORIES.put("AI", Arrays.asList("ai", "인공지능", "머신러닝", "딥러닝", "llm", "claude"));
        KEYWORD_CATEGORIES.put("가격", Arrays.asList("가격", "요금", "비용", "달러", "토큰당"));
        KEYWORD_CATEGORIES.put("기술", Arrays.asList("api", "벡터", "임베딩", "rag", "검색"));
        KEYWORD_CATEGORIES.put("데이터베이스", Arrays.asList("postgresql", "pgvector", "데이터베이스", "db"));
    }
    
    /**
     * 문서 전체의 metadata 추출
     */
    public static Map<String, Object> extractDocumentMetadata(String content, String filename) {
        Map<String, Object> metadata = new HashMap<>();
        
        // 제목 추출 (첫 번째 # 헤더)
        Matcher matcher = HEADER_PATTERN.matcher(content);
        if (matcher.find()) {
            metadata.put("title", matcher.group(2).trim());
        } else {
            metadata.put("title", filename);
        }
        
        // 전체 섹션 목록
        List<String> sections = extractAllSections(content);
        metadata.put("sections", sections);
        metadata.put("section_count", sections.size());
        
        // 전체 태그
        Set<String> allTags = extractTags(content);
        metadata.put("tags", new ArrayList<>(allTags));
        
        // 통계
        metadata.put("character_count", content.length());
        metadata.put("word_count", content.split("\\s+").length);
        
        return metadata;
    }
    
    /**
     * 특정 텍스트 청크의 metadata 추출
     */
    public static Map<String, Object> extractChunkMetadata(
            String chunkText, 
            String fullContent, 
            int chunkIndex,
            Long documentId,
            String filename) {
        
        Map<String, Object> metadata = new HashMap<>();
        
        // 기본 정보
        metadata.put("document_id", documentId);
        metadata.put("chunk_index", chunkIndex);
        metadata.put("filename", filename);
        
        // 이 청크가 속한 섹션 찾기
        String section = findSectionForChunk(chunkText, fullContent);
        metadata.put("section", section);
        
        // 헤딩 레벨 (# = 1, ## = 2, ...)
        int headingLevel = getHeadingLevel(chunkText);
        if (headingLevel > 0) {
            metadata.put("heading_level", headingLevel);
            metadata.put("is_heading", true);
        } else {
            metadata.put("is_heading", false);
        }
        
        // 청크별 태그
        Set<String> tags = extractTags(chunkText);
        metadata.put("tags", new ArrayList<>(tags));
        
        // 통계
        metadata.put("chunk_length", chunkText.length());
        
        return metadata;
    }
    
    /**
     * 문서의 모든 섹션 추출
     */
    private static List<String> extractAllSections(String content) {
        List<String> sections = new ArrayList<>();
        Matcher matcher = HEADER_PATTERN.matcher(content);
        
        while (matcher.find()) {
            String headerText = matcher.group(2).trim();
            sections.add(headerText);
        }
        
        return sections;
    }
    
    /**
     * 청크가 속한 섹션 찾기
     */
    private static String findSectionForChunk(String chunkText, String fullContent) {
        // 청크 위치 찾기
        int chunkPosition = fullContent.indexOf(chunkText);
        if (chunkPosition == -1) {
            return "Unknown";
        }
        
        // 청크 이전의 가장 가까운 헤더 찾기
        String beforeChunk = fullContent.substring(0, chunkPosition);
        Matcher matcher = HEADER_PATTERN.matcher(beforeChunk);
        
        String lastSection = "Introduction";
        while (matcher.find()) {
            lastSection = matcher.group(2).trim();
        }
        
        return lastSection;
    }
    
    /**
     * 헤딩 레벨 확인 (# = 1, ## = 2, ...)
     */
    private static int getHeadingLevel(String text) {
        Matcher matcher = HEADER_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).length();  // # 개수
        }
        return 0;
    }
    
    /**
     * 키워드 기반 태그 자동 추출
     */
    public static Set<String> extractTags(String text) {
        Set<String> tags = new HashSet<>();
        String lowerText = text.toLowerCase();
        
        // 키워드 사전 기반 태그 추출
        for (Map.Entry<String, List<String>> entry : KEYWORD_CATEGORIES.entrySet()) {
            String category = entry.getKey();
            List<String> keywords = entry.getValue();
            
            for (String keyword : keywords) {
                if (lowerText.contains(keyword)) {
                    tags.add(category);
                    break;
                }
            }
        }
        
        return tags;
    }
    
    /**
     * 간단한 요약 생성 (첫 100자)
     */
    public static String generateSummary(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }
}