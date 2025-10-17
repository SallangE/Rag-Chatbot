package com.example.ragchatbot.entity;

import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import org.hibernate.annotations.Type;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "documents")
public class Document {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false, length = 500)
    private String filename;
    
    @Column(name = "file_type", nullable = false, length = 50)
    private String fileType;
    
    @Column(name = "file_size")
    private Long fileSize;
    
    @Column(name = "source_path", columnDefinition = "TEXT")
    private String sourcePath;
    
    @Column(columnDefinition = "TEXT")
    private String content;
    
    // metadata는 현재 사용하지 않음 (필요시 나중에 추가)
    // @Column(columnDefinition = "JSONB")
    // private String metadata;
    
    @Column(name = "uploaded_at")
    private LocalDateTime uploadedAt;
    
    @Column(name = "processed_at")
    private LocalDateTime processedAt;
    
    @Column(length = 20)
    private String status;
    
    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<com.example.ragchatbot.entity.Embedding> embeddings = new ArrayList<>();
    
    // 기본 생성자
    public Document() {
        this.uploadedAt = LocalDateTime.now();
        this.status = "PENDING";
    }
    
    // 3개 파라미터 생성자
    public Document(String filename, String fileType, String sourcePath) {
        this();
        this.filename = filename;
        this.fileType = fileType;
        this.sourcePath = sourcePath;
    }
    
    // 전체 생성자
    public Document(String filename, String fileType, Long fileSize, String sourcePath, String content) {
        this();
        this.filename = filename;
        this.fileType = fileType;
        this.fileSize = fileSize;
        this.sourcePath = sourcePath;
        this.content = content;
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getFilename() {
        return filename;
    }
    
    public void setFilename(String filename) {
        this.filename = filename;
    }
    
    public String getFileType() {
        return fileType;
    }
    
    public void setFileType(String fileType) {
        this.fileType = fileType;
    }
    
    public Long getFileSize() {
        return fileSize;
    }
    
    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }
    
    public String getSourcePath() {
        return sourcePath;
    }
    
    public void setSourcePath(String sourcePath) {
        this.sourcePath = sourcePath;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    // metadata getter/setter (사용 안 함)
    // public String getMetadata() {
    //     return metadata;
    // }
    // 
    // public void setMetadata(String metadata) {
    //     this.metadata = metadata;
    // }
    
    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }
    
    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }
    
    public LocalDateTime getProcessedAt() {
        return processedAt;
    }
    
    public void setProcessedAt(LocalDateTime processedAt) {
        this.processedAt = processedAt;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public List<com.example.ragchatbot.entity.Embedding> getEmbeddings() {
        return embeddings;
    }
    
    public void setEmbeddings(List<com.example.ragchatbot.entity.Embedding> embeddings) {
        this.embeddings = embeddings;
    }
    
    // 헬퍼 메서드
    public void addEmbedding(com.example.ragchatbot.entity.Embedding embedding) {
        embeddings.add(embedding);
        embedding.setDocument(this);
    }
    
    public void removeEmbedding(com.example.ragchatbot.entity.Embedding embedding) {
        embeddings.remove(embedding);
        embedding.setDocument(null);
    }
    
    @Override
    public String toString() {
        return "Document{" +
                "id=" + id +
                ", filename='" + filename + '\'' +
                ", fileType='" + fileType + '\'' +
                ", status='" + status + '\'' +
                ", uploadedAt=" + uploadedAt +
                '}';
    }
}