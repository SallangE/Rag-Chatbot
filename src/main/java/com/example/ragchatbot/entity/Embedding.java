package com.example.ragchatbot.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "embeddings", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"document_id", "chunk_index"})
})
public class Embedding {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    private com.example.ragchatbot.entity.Document document;
    
    @Column(name = "chunk_index", nullable = false)
    private Integer chunkIndex;
    
    @Column(name = "chunk_text", nullable = false, columnDefinition = "TEXT")
    private String chunkText;
    
    @Column(name = "chunk_size")
    private Integer chunkSize;
    
    // pgvector는 JPA에서 직접 매핑이 어려우므로 String으로 저장 후 변환
    // 실제 벡터 저장은 LangChain4j의 EmbeddingStore가 처리
    @Column(columnDefinition = "vector(1024)")
    private String embedding;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    // 기본 생성자
    public Embedding() {
        this.createdAt = LocalDateTime.now();
    }
    
    // 생성자
    public Embedding(Integer chunkIndex, String chunkText) {
        this();
        this.chunkIndex = chunkIndex;
        this.chunkText = chunkText;
        this.chunkSize = chunkText.length();
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public com.example.ragchatbot.entity.Document getDocument() {
        return document;
    }
    
    public void setDocument(com.example.ragchatbot.entity.Document document) {
        this.document = document;
    }
    
    public Integer getChunkIndex() {
        return chunkIndex;
    }
    
    public void setChunkIndex(Integer chunkIndex) {
        this.chunkIndex = chunkIndex;
    }
    
    public String getChunkText() {
        return chunkText;
    }
    
    public void setChunkText(String chunkText) {
        this.chunkText = chunkText;
        this.chunkSize = chunkText != null ? chunkText.length() : 0;
    }
    
    public Integer getChunkSize() {
        return chunkSize;
    }
    
    public void setChunkSize(Integer chunkSize) {
        this.chunkSize = chunkSize;
    }
    
    public String getEmbedding() {
        return embedding;
    }
    
    public void setEmbedding(String embedding) {
        this.embedding = embedding;
    }
    
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    
    @Override
    public String toString() {
        return "Embedding{" +
                "id=" + id +
                ", chunkIndex=" + chunkIndex +
                ", chunkSize=" + chunkSize +
                ", createdAt=" + createdAt +
                '}';
    }
}