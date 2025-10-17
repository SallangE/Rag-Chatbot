package com.example.ragchatbot.repository;

import com.example.ragchatbot.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    
    Optional<Conversation> findBySessionId(String sessionId);
    
    List<Conversation> findByUserIdAndIsActiveTrue(String userId);
    
    List<Conversation> findByUserIdOrderByUpdatedAtDesc(String userId);
}