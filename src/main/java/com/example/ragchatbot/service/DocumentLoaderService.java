package com.example.ragchatbot.service;

import com.example.ragchatbot.entity.Document;
import com.example.ragchatbot.repository.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * 다양한 형식의 문서를 로드하는 서비스
 * 지원 형식: TXT, CSV, Python, PDF, 웹페이지, 폴더
 */
@Service
public class DocumentLoaderService {
    
    private static final Logger logger = LoggerFactory.getLogger(DocumentLoaderService.class);
    
    @Autowired
    private DocumentRepository documentRepository;
    
    /**
     * 1. 텍스트 파일 로드 (.txt)
     */
    public com.example.ragchatbot.entity.Document loadTextFile(MultipartFile file) throws IOException {
        logger.info("Loading text file: {}", file.getOriginalFilename());
        
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        
        com.example.ragchatbot.entity.Document document = 
            new com.example.ragchatbot.entity.Document(
                file.getOriginalFilename(),
                "TXT",
                "uploaded/" + file.getOriginalFilename()
            );
        document.setContent(content);
        document.setFileSize(file.getSize());
        document.setStatus("COMPLETED");
        document.setProcessedAt(LocalDateTime.now());
        
        return documentRepository.save(document);
    }
    
    /**
     * 2. CSV 파일 로드
     */
    public com.example.ragchatbot.entity.Document loadCsvFile(MultipartFile file) throws IOException {
        logger.info("Loading CSV file: {}", file.getOriginalFilename());
        
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
        }
        
        com.example.ragchatbot.entity.Document document = 
            new com.example.ragchatbot.entity.Document(
                file.getOriginalFilename(),
                "CSV",
                "uploaded/" + file.getOriginalFilename()
            );
        document.setContent(content.toString());
        document.setFileSize(file.getSize());
        document.setStatus("COMPLETED");
        document.setProcessedAt(LocalDateTime.now());
        
        return documentRepository.save(document);
    }
    
    /**
     * 3. Python 파일 로드 (.py)
     */
    public com.example.ragchatbot.entity.Document loadPythonFile(MultipartFile file) throws IOException {
        logger.info("Loading Python file: {}", file.getOriginalFilename());
        
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        
        com.example.ragchatbot.entity.Document document = 
            new com.example.ragchatbot.entity.Document(
                file.getOriginalFilename(),
                "PYTHON",
                "uploaded/" + file.getOriginalFilename()
            );
        document.setContent(content);
        document.setFileSize(file.getSize());
        document.setStatus("COMPLETED");
        document.setProcessedAt(LocalDateTime.now());
        
        return documentRepository.save(document);
    }
    
    /**
     * 4. PDF 파일 로드 (LangChain4j의 Document Parser 사용)
     * 실제 구현은 DocumentProcessingService에서 수행
     */
    public com.example.ragchatbot.entity.Document loadPdfFile(MultipartFile file) throws IOException {
        logger.info("Loading PDF file: {}", file.getOriginalFilename());
        
        // PDF는 별도 처리가 필요하므로 PENDING 상태로 저장
        com.example.ragchatbot.entity.Document document = 
            new com.example.ragchatbot.entity.Document(
                file.getOriginalFilename(),
                "PDF",
                "uploaded/" + file.getOriginalFilename()
            );
        document.setFileSize(file.getSize());
        document.setStatus("PENDING");
        
        // 임시로 파일 저장 (실제로는 S3 등 사용 권장)
        Path tempFile = Files.createTempFile("pdf_", ".pdf");
        file.transferTo(tempFile.toFile());
        document.setSourcePath(tempFile.toString());
        
        return documentRepository.save(document);
    }
    
    /**
     * 5. 웹페이지 로드 (URL)
     */
    public com.example.ragchatbot.entity.Document loadWebPage(String url) throws IOException {
        logger.info("Loading web page: {}", url);
        
        StringBuilder content = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new URL(url).openStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append("\n");
            }
        }
        
        com.example.ragchatbot.entity.Document document = 
            new com.example.ragchatbot.entity.Document(
                extractFilenameFromUrl(url),
                "WEB",
                url
            );
        document.setContent(content.toString());
        document.setFileSize((long) content.length());
        document.setStatus("COMPLETED");
        document.setProcessedAt(LocalDateTime.now());
        
        return documentRepository.save(document);
    }
    
    /**
     * 6. 폴더 내 모든 파일 로드
     */
    public List<com.example.ragchatbot.entity.Document> loadFolder(String folderPath) throws IOException {
        logger.info("Loading folder: {}", folderPath);
        
        List<com.example.ragchatbot.entity.Document> documents = new ArrayList<>();
        Path folder = Paths.get(folderPath);
        
        try (Stream<Path> paths = Files.walk(folder)) {
            paths.filter(Files::isRegularFile)
                 .forEach(path -> {
                     try {
                         String filename = path.getFileName().toString();
                         String extension = getFileExtension(filename);
                         
                         String content = Files.readString(path, StandardCharsets.UTF_8);
                         
                         com.example.ragchatbot.entity.Document document = 
                             new com.example.ragchatbot.entity.Document(
                                 filename,
                                 extension.toUpperCase(),
                                 path.toString()
                             );
                         document.setContent(content);
                         document.setFileSize(Files.size(path));
                         document.setStatus("COMPLETED");
                         document.setProcessedAt(LocalDateTime.now());
                         
                         documents.add(documentRepository.save(document));
                         logger.info("Loaded file from folder: {}", filename);
                         
                     } catch (IOException e) {
                         logger.error("Failed to load file: {}", path, e);
                     }
                 });
        }
        
        return documents;
    }
    
    /**
     * 파일 형식 자동 감지 및 로드
     */
    public com.example.ragchatbot.entity.Document loadFile(MultipartFile file) throws IOException {
        String filename = file.getOriginalFilename();
        String extension = getFileExtension(filename);
        
        switch (extension.toLowerCase()) {
            case "txt":
                return loadTextFile(file);
            case "csv":
                return loadCsvFile(file);
            case "py":
                return loadPythonFile(file);
            case "pdf":
                return loadPdfFile(file);
            default:
                logger.warn("Unsupported file type: {}", extension);
                throw new IllegalArgumentException("Unsupported file type: " + extension);
        }
    }
    
    // 유틸리티 메서드
    private String getFileExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        return lastDot > 0 ? filename.substring(lastDot + 1) : "";
    }
    
    private String extractFilenameFromUrl(String url) {
        String[] parts = url.split("/");
        return parts[parts.length - 1];
    }
    
    /**
     * 문서 저장 (공통 메서드)
     */
    public com.example.ragchatbot.entity.Document saveDocument(com.example.ragchatbot.entity.Document document) {
        return documentRepository.save(document);
    }
    
    /**
     * 텍스트 문서 생성 및 저장
     */
    public com.example.ragchatbot.entity.Document createTextDocument(String title, String text) {
        com.example.ragchatbot.entity.Document document = 
            new com.example.ragchatbot.entity.Document(title + ".txt", "TXT", "direct_input");
        document.setContent(text);
        document.setFileSize((long) text.length());
        document.setStatus("PENDING");
        
        return documentRepository.save(document);
    }
    
    /**
     * 문서 조회
     */
    public com.example.ragchatbot.entity.Document getDocumentById(Long id) {
        return documentRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Document not found: " + id));
    }
    
    /**
     * 모든 문서 조회
     */
    public List<com.example.ragchatbot.entity.Document> getAllDocuments() {
        return documentRepository.findAll();
    }
    
    /**
     * 문서 삭제
     */
    public void deleteDocument(Long id) {
        documentRepository.deleteById(id);
        logger.info("Deleted document: {}", id);
    }
}