package com.example.ragchatbot.controller;

import com.example.ragchatbot.entity.Conversation;
import com.example.ragchatbot.repository.ConversationRepository;
import com.example.ragchatbot.repository.QueryLogRepository;
import com.example.ragchatbot.service.ConversationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/admin")
@CrossOrigin(origins = "*")
public class AdminController {
    
    @Autowired
    private ConversationService conversationService;
    
    @Autowired
    private ConversationRepository conversationRepository;
    
    @Autowired
    private QueryLogRepository queryLogRepository;
    
    /**
     * 대화 목록 조회
     */
    @GetMapping("/conversations")
    public ResponseEntity<?> getConversations(
        @RequestParam(required = false) String userId
    ) {
        try {
            List<Conversation> conversations;
            
            if (userId != null) {
                conversations = conversationService.getUserConversations(userId);
            } else {
                conversations = conversationRepository.findAll();
            }
            
            return ResponseEntity.ok(conversations);
            
        } catch (Exception e) {
            log.error("Error fetching conversations", e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 대화 상세 조회
     */
    @GetMapping("/conversations/{sessionId}")
    public ResponseEntity<?> getConversation(@PathVariable String sessionId) {
        try {
            var conversation = conversationRepository.findBySessionId(sessionId);
            
            if (conversation.isEmpty()) {
                return ResponseEntity.notFound().build();
            }
            
            return ResponseEntity.ok(conversation.get());
            
        } catch (Exception e) {
            log.error("Error fetching conversation", e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 통계 조회
     */
    @GetMapping("/stats")
    public ResponseEntity<?> getStats(@RequestParam(defaultValue = "24") int hours) {
        try {
            LocalDateTime since = LocalDateTime.now().minusHours(hours);
            
            Double totalCost = queryLogRepository.getTotalCostSince(since);
            Double avgResponseTime = queryLogRepository.getAverageResponseTimeSince(since);
            Long failureCount = queryLogRepository.getFailureCountSince(since);
            Long totalQueries = queryLogRepository.count();
            
            return ResponseEntity.ok(Map.of(
                "period", hours + " hours",
                "totalCost", totalCost != null ? totalCost : 0.0,
                "avgResponseTimeMs", avgResponseTime != null ? avgResponseTime : 0.0,
                "failureCount", failureCount != null ? failureCount : 0,
                "totalQueries", totalQueries
            ));
            
        } catch (Exception e) {
            log.error("Error fetching stats", e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 쿼리 로그 조회
     */
    @GetMapping("/logs")
    public ResponseEntity<?> getLogs(
        @RequestParam(required = false) String sessionId,
        @RequestParam(defaultValue = "50") int limit
    ) {
        try {
            if (sessionId != null) {
                return ResponseEntity.ok(queryLogRepository.findBySessionId(sessionId));
            } else {
                return ResponseEntity.ok(
                    queryLogRepository.findAll().stream()
                        .limit(limit)
                        .toList()
                );
            }
        } catch (Exception e) {
            log.error("Error fetching logs", e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", e.getMessage()
            ));
        }
    }
    
    /**
     * 대화 삭제
     */
    @DeleteMapping("/conversations/{sessionId}")
    public ResponseEntity<?> deleteConversation(@PathVariable String sessionId) {
        try {
            conversationService.deleteConversation(sessionId);
            return ResponseEntity.ok(Map.of(
                "message", "대화가 삭제되었습니다",
                "sessionId", sessionId
            ));
        } catch (Exception e) {
            log.error("Error deleting conversation", e);
            return ResponseEntity.badRequest().body(Map.of(
                "error", e.getMessage()
            ));
        }
    }
}