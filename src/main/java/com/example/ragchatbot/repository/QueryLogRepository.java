package com.example.ragchatbot.repository;

import com.example.ragchatbot.entity.QueryLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface QueryLogRepository extends JpaRepository<QueryLog, Long> {
    
    List<QueryLog> findBySessionId(String sessionId);
    
    @Query("SELECT SUM(q.totalCost) FROM QueryLog q WHERE q.createdAt >= :startDate")
    Double getTotalCostSince(LocalDateTime startDate);
    
    @Query("SELECT AVG(q.responseTimeMs) FROM QueryLog q WHERE q.success = true AND q.createdAt >= :startDate")
    Double getAverageResponseTimeSince(LocalDateTime startDate);
    
    @Query("SELECT COUNT(q) FROM QueryLog q WHERE q.success = false AND q.createdAt >= :startDate")
    Long getFailureCountSince(LocalDateTime startDate);
}