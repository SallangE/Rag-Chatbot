package com.example.ragchatbot.repository;

import com.example.ragchatbot.entity.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {
    Optional<Document> findByFilename(String filename);
    List<Document> findByFileType(String fileType);
    List<Document> findByStatus(String status);
    
    @Query("SELECT d FROM Document d WHERE d.status = 'PENDING' ORDER BY d.uploadedAt ASC")
    List<Document> findPendingDocuments();
    
    boolean existsByFilename(String filename);
    
    @Query("SELECT COUNT(d), SUM(d.fileSize) FROM Document d")
    Object[] getDocumentStats();
}