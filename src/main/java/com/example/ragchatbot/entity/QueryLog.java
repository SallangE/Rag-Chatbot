package com.example.ragchatbot.entity;

import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Type;

import java.time.LocalDateTime;

@Entity
@Table(name = "query_logs")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QueryLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id")
    private String sessionId;

    @Column(name = "user_id")
    private String userId;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String query;

    @Column(name = "query_strategy")
    private String queryStrategy;

    @Column(name = "retrieved_count")
    private Integer retrievedCount;

    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    @Column(name = "embedding_cost")
    private Double embeddingCost;

    @Column(name = "llm_cost")
    private Double llmCost;

    @Column(name = "total_cost")
    private Double totalCost;

    @Column(name = "success")
    private Boolean success;

    @Column(name = "error_message")
    private String errorMessage;

    @Type(JsonType.class)
    @Column(name = "metadata", columnDefinition = "jsonb")
    private String metadata;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}