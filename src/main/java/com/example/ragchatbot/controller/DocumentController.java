package com.example.ragchatbot.controller;

import com.example.ragchatbot.entity.Document;
import com.example.ragchatbot.service.DocumentLoaderService;
import com.example.ragchatbot.service.DocumentProcessingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 문서 관리 REST API
 */
@RestController
@RequestMapping("/api/documents")
@CrossOrigin(origins = "*")
public class DocumentController {
    
    private static final Logger logger = LoggerFactory.getLogger(DocumentController.class);
    
    @Autowired
    private DocumentLoaderService documentLoaderService;
    
    @Autowired
    private DocumentProcessingService documentProcessingService;
    
    /**
     * 1. 파일 업로드 (자동 형식 감지)
     * POST /api/documents/upload
     */
    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@RequestParam("file") MultipartFile file) {
        try {
            logger.info("Uploading file: {}", file.getOriginalFilename());
            
            // 파일 로드
            Document document = documentLoaderService.loadFile(file);
            
            // 비동기로 처리 (또는 즉시 처리)
            documentProcessingService.processDocument(document.getId());
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", document.getId());
            response.put("filename", document.getFilename());
            response.put("fileType", document.getFileType());
            response.put("status", document.getStatus());
            response.put("message", "File uploaded and processing started");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Failed to upload file", e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 2. 텍스트 직접 추가
     * POST /api/documents/text
     */
    @PostMapping("/text")
    public ResponseEntity<?> addText(@RequestBody Map<String, String> request) {
        try {
            String text = request.get("text");
            String title = request.getOrDefault("title", "Untitled");
            
            logger.info("Adding text document: {}", title);
            
            // 문서 생성 및 DB 저장
            Document savedDocument = documentLoaderService.createTextDocument(title, text);
            
            logger.info("Document saved with ID: {}", savedDocument.getId());
            
            // 문서 처리 (임베딩 생성)
            documentProcessingService.processDocument(savedDocument.getId());
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", savedDocument.getId());
            response.put("filename", savedDocument.getFilename());
            response.put("status", savedDocument.getStatus());
            response.put("message", "Text added and processing started");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Failed to add text", e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 3. 웹페이지 로드
     * POST /api/documents/web
     */
    @PostMapping("/web")
    public ResponseEntity<?> loadWebPage(@RequestBody Map<String, String> request) {
        try {
            String url = request.get("url");
            logger.info("Loading web page: {}", url);
            
            Document document = documentLoaderService.loadWebPage(url);
            documentProcessingService.processDocument(document.getId());
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentId", document.getId());
            response.put("url", url);
            response.put("message", "Web page loaded successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Failed to load web page", e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 4. 폴더 로드
     * POST /api/documents/folder
     */
    @PostMapping("/folder")
    public ResponseEntity<?> loadFolder(@RequestBody Map<String, String> request) {
        try {
            String folderPath = request.get("path");
            logger.info("Loading folder: {}", folderPath);
            
            List<Document> documents = documentLoaderService.loadFolder(folderPath);
            
            // 모든 문서 처리
            for (Document doc : documents) {
                documentProcessingService.processDocument(doc.getId());
            }
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("documentCount", documents.size());
            response.put("message", "Folder loaded successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Failed to load folder", e);
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 5. 문서 목록 조회
     * GET /api/documents
     */
    @GetMapping
    public ResponseEntity<List<Document>> getAllDocuments() {
        List<Document> documents = documentLoaderService.getAllDocuments();
        return ResponseEntity.ok(documents);
    }
    
    /**
     * 6. 특정 문서 조회
     * GET /api/documents/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<?> getDocument(@PathVariable Long id) {
        try {
            Document document = documentLoaderService.getDocumentById(id);
            return ResponseEntity.ok(document);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.notFound().build();
        }
    }
    
    /**
     * 7. 문서 삭제
     * DELETE /api/documents/{id}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteDocument(@PathVariable Long id) {
        try {
            documentLoaderService.deleteDocument(id);
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Document deleted successfully");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 8. 문서 재처리
     * POST /api/documents/{id}/reprocess
     */
    @PostMapping("/{id}/reprocess")
    public ResponseEntity<?> reprocessDocument(@PathVariable Long id) {
        try {
            documentProcessingService.reprocessDocument(id);
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Document reprocessing started");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 9. 처리 대기 중인 문서 일괄 처리
     * POST /api/documents/process-pending
     */
    @PostMapping("/process-pending")
    public ResponseEntity<?> processPendingDocuments() {
        try {
            documentProcessingService.processAllPendingDocuments();
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Pending documents processing started");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return ResponseEntity.badRequest().body(error);
        }
    }
    
    /**
     * 10. 처리 통계 조회
     * GET /api/documents/stats
     */
    @GetMapping("/stats")
    public ResponseEntity<?> getStats() {
        String stats = documentProcessingService.getProcessingStats();
        Map<String, Object> response = new HashMap<>();
        response.put("stats", stats);
        return ResponseEntity.ok(response);
    }
}