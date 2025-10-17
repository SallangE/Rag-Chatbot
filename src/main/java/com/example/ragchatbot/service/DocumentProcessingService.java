package com.example.ragchatbot.service;

import com.example.ragchatbot.entity.Document;
import com.example.ragchatbot.repository.DocumentRepository;
import com.example.ragchatbot.repository.EmbeddingRepository;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 문서 처리 서비스: 분할 -> 임베딩 -> 벡터 DB 저장 (metadata 포함)
 * application.yml에서 청크 크기 설정 읽어옴
 */
@Service
public class DocumentProcessingService {
    
    private static final Logger logger = LoggerFactory.getLogger(DocumentProcessingService.class);
    
    // application.yml에서 청크 크기 설정 읽기
    @Value("${rag.chunk-size:500}")
    private int chunkSize;
    
    @Value("${rag.chunk-overlap:50}")
    private int chunkOverlap;
    
    @Autowired
    private DocumentRepository documentRepository;
    
    @Autowired
    private EmbeddingRepository embeddingRepository;
    
    @Autowired
    private EmbeddingModel embeddingModel;
    
    @Autowired
    private EmbeddingStore<TextSegment> embeddingStore;
    
    @Autowired
    private CostTrackingService costTrackingService;
    
    /**
     * 전체 처리 파이프라인: 문서 로드 -> 분할 -> 임베딩 -> 저장
     */
    @Transactional
    public void processDocument(Long documentId) {
        Document document = documentRepository.findById(documentId)
            .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));
        
        try {
            logger.info("Processing document: {} ({}) - Chunk size: {}, Overlap: {}", 
                document.getFilename(), document.getFileType(), chunkSize, chunkOverlap);
            
            // 상태 업데이트: PROCESSING
            document.setStatus("PROCESSING");
            documentRepository.save(document);
            
            // 비용 추적 시작
            costTrackingService.startTracking();
            
            // 1단계: 문서 분할
            List<TextSegment> chunks = splitDocument(document);
            logger.info("Split document into {} chunks", chunks.size());
            
            // 2단계: 임베딩 생성
            List<dev.langchain4j.data.embedding.Embedding> embeddings = generateEmbeddings(chunks);
            logger.info("Generated {} embeddings", embeddings.size());
            
            // 3단계: 벡터 DB에 저장 (LangChain4j EmbeddingStore 사용)
            storeEmbeddings(document, chunks, embeddings);
            logger.info("Stored embeddings in vector DB");
            
            // 비용 로깅
            double totalCost = costTrackingService.getLastEmbeddingCost();
            logger.info("Embedding cost: ${}", String.format("%.6f", totalCost));
            
            // 상태 업데이트: COMPLETED
            document.setStatus("COMPLETED");
            document.setProcessedAt(LocalDateTime.now());
            documentRepository.save(document);
            
            logger.info("Document processing completed: {}", document.getFilename());
            
        } catch (Exception e) {
            logger.error("Failed to process document: {}", documentId, e);
            document.setStatus("FAILED");
            documentRepository.save(document);
            throw new RuntimeException("Document processing failed", e);
        }
    }
    
    /**
     * 1단계: 문서 분할
     * application.yml의 chunk-size, chunk-overlap 사용
     */
    private List<TextSegment> splitDocument(Document document) {
        String content = document.getContent();
        
        if (content == null || content.isEmpty()) {
            throw new IllegalArgumentException("Document content is empty");
        }
        
        // LangChain4j의 DocumentSplitter 사용 (application.yml 값)
        DocumentSplitter splitter = DocumentSplitters.recursive(
            chunkSize,      // ← application.yml에서 읽음
            chunkOverlap    // ← application.yml에서 읽음
        );
        
        // LangChain4j Document 생성
        dev.langchain4j.data.document.Document lcDocument = 
            dev.langchain4j.data.document.Document.from(content);
        
        // 분할 실행
        List<TextSegment> segments = splitter.split(lcDocument);
        
        logger.debug("Split into {} segments with chunk_size={}, overlap={}", 
            segments.size(), chunkSize, chunkOverlap);
        
        return segments;
    }
    
    /**
     * 2단계: 임베딩 생성
     */
    private List<dev.langchain4j.data.embedding.Embedding> generateEmbeddings(List<TextSegment> chunks) {
        List<dev.langchain4j.data.embedding.Embedding> embeddings = new ArrayList<>();
        
        for (TextSegment chunk : chunks) {
            // 임베딩 생성 (AWS Bedrock Titan API 호출)
            dev.langchain4j.data.embedding.Embedding embedding = 
                embeddingModel.embed(chunk).content();
            
            embeddings.add(embedding);
            
            // 비용 추적
            costTrackingService.calculateEmbeddingCost(chunk.text());
        }
        
        logger.debug("Generated {} embeddings", embeddings.size());
        return embeddings;
    }
    
    /**
     * 3단계: 벡터 DB에 저장 (pgvector - LangChain4j가 관리)
     */
    private void storeEmbeddings(
            Document document, 
            List<TextSegment> chunks, 
            List<dev.langchain4j.data.embedding.Embedding> embeddings) {
        
        // LangChain4j EmbeddingStore를 통해 pgvector에 저장
        for (int i = 0; i < chunks.size(); i++) {
            TextSegment segment = chunks.get(i);
            dev.langchain4j.data.embedding.Embedding embedding = embeddings.get(i);
            
            // 메타데이터 추가
            segment.metadata().put("document_id", document.getId().toString());
            segment.metadata().put("chunk_index", String.valueOf(i));
            segment.metadata().put("filename", document.getFilename());
            segment.metadata().put("file_type", document.getFileType());
            
            // 벡터 DB에 저장 (langchain4j_embeddings 테이블에 자동 저장)
            embeddingStore.add(embedding, segment);
        }
        
        logger.debug("Stored {} embeddings in vector DB", chunks.size());
    }
    
    /**
     * 모든 문서 일괄 처리
     */
    @Transactional
    public void processAllPendingDocuments() {
        List<Document> pendingDocs = documentRepository.findPendingDocuments();
        logger.info("Found {} pending documents to process", pendingDocs.size());
        
        for (Document doc : pendingDocs) {
            try {
                processDocument(doc.getId());
            } catch (Exception e) {
                logger.error("Failed to process document: {}", doc.getId(), e);
            }
        }
    }
    
    /**
     * 특정 문서의 임베딩 재생성
     */
    @Transactional
    public void reprocessDocument(Long documentId) {
        // 기존 임베딩 삭제
        embeddingRepository.deleteByDocumentId(documentId);
        
        // 문서 상태 초기화
        Document document = documentRepository.findById(documentId)
            .orElseThrow(() -> new IllegalArgumentException("Document not found: " + documentId));
        document.setStatus("PENDING");
        document.setProcessedAt(null);
        documentRepository.save(document);
        
        // 재처리
        processDocument(documentId);
    }
    
    /**
     * 문서 처리 통계 조회
     */
    public String getProcessingStats() {
        Object[] docStats = documentRepository.getDocumentStats();
        Object[] embStats = embeddingRepository.getEmbeddingStats();
        
        return String.format(
            "Documents: %d (Total Size: %d bytes) | Embeddings: %d (Avg Chunk Size: %.1f)",
            docStats[0], docStats[1], embStats[0], embStats[1]
        );
    }
}