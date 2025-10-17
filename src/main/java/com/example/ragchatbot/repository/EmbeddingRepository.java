package com.example.ragchatbot.repository;

import com.example.ragchatbot.entity.Embedding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmbeddingRepository extends JpaRepository<Embedding, Long> {
    List<Embedding> findByDocumentIdOrderByChunkIndex(Long documentId);
    long countByDocumentId(Long documentId);
    void deleteByDocumentId(Long documentId);
    
    @Query("SELECT COUNT(e), AVG(e.chunkSize) FROM Embedding e")
    Object[] getEmbeddingStats();
    
    @Query("SELECT AVG(e.chunkSize) FROM Embedding e WHERE e.document.id = :documentId")
    Double getAverageChunkSize(@Param("documentId") Long documentId);
}