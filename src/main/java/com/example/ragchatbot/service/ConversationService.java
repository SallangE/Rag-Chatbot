package com.example.ragchatbot.service;

import com.example.ragchatbot.entity.Conversation;
import com.example.ragchatbot.entity.Message;
import com.example.ragchatbot.repository.ConversationRepository;
import com.example.ragchatbot.repository.MessageRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
public class ConversationService {
    
    @Autowired
    private ConversationRepository conversationRepository;
    
    @Autowired
    private MessageRepository messageRepository;
    
    /**
     * 새로운 대화 세션 생성
     */
    @Transactional
    public Conversation createConversation(String userId) {
        String sessionId = UUID.randomUUID().toString();
        
        Conversation conversation = Conversation.builder()
            .sessionId(sessionId)
            .userId(userId)
            .isActive(true)
            .build();
        
        Conversation saved = conversationRepository.save(conversation);
        log.info("Created new conversation: sessionId={}, userId={}", sessionId, userId);
        
        return saved;
    }
    
    /**
     * 기존 대화 세션 조회 또는 새로 생성
     */
    @Transactional
    public Conversation getOrCreateConversation(String sessionId, String userId) {
        if (sessionId != null) {
            Optional<Conversation> existing = conversationRepository.findBySessionId(sessionId);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        
        return createConversation(userId);
    }
    
    /**
     * 사용자 메시지 저장
     */
    @Transactional
    public Message saveUserMessage(Conversation conversation, String content) {
        Message message = Message.builder()
            .conversation(conversation)
            .role(Message.MessageRole.USER)
            .content(content)
            .build();
        
        Message saved = messageRepository.save(message);
        
        // 첫 메시지인 경우 대화 제목 자동 생성
        if (conversation.getTitle() == null) {
            String title = content.length() > 50 
                ? content.substring(0, 47) + "..." 
                : content;
            conversation.setTitle(title);
            conversationRepository.save(conversation);
        }
        
        return saved;
    }
    
    /**
     * AI 응답 메시지 저장
     */
    @Transactional
    public Message saveAssistantMessage(
        Conversation conversation, 
        String content,
        Integer retrievedChunks,
        String sources,
        Long responseTimeMs,
        Integer tokenCount,
        Double cost
    ) {
        Message message = Message.builder()
            .conversation(conversation)
            .role(Message.MessageRole.ASSISTANT)
            .content(content)
            .retrievedChunks(retrievedChunks)
            .sources(sources)
            .responseTimeMs(responseTimeMs)
            .tokenCount(tokenCount)
            .cost(cost)
            .build();
        
        return messageRepository.save(message);
    }
    
    /**
     * 대화 히스토리 조회 (최근 N개)
     */
    public List<Message> getRecentMessages(String sessionId, int limit) {
        Optional<Conversation> conversation = conversationRepository.findBySessionId(sessionId);
        
        if (conversation.isEmpty()) {
            return List.of();
        }
        
        List<Message> messages = messageRepository
            .findByConversationIdOrderByCreatedAtAsc(conversation.get().getId());
        
        // 최근 limit개만 반환
        int start = Math.max(0, messages.size() - limit);
        return messages.subList(start, messages.size());
    }
    
    /**
     * 대화 히스토리를 프롬프트용 텍스트로 변환
     */
    public String formatHistoryForPrompt(List<Message> messages) {
        return messages.stream()
            .map(msg -> {
                String role = msg.getRole() == Message.MessageRole.USER ? "사용자" : "AI";
                return String.format("%s: %s", role, msg.getContent());
            })
            .collect(Collectors.joining("\n"));
    }
    
    /**
     * 사용자의 모든 대화 목록 조회
     */
    public List<Conversation> getUserConversations(String userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
    }
    
    /**
     * 대화 삭제
     */
    @Transactional
    public void deleteConversation(String sessionId) {
        conversationRepository.findBySessionId(sessionId)
            .ifPresent(conversation -> {
                conversation.setIsActive(false);
                conversationRepository.save(conversation);
                log.info("Deactivated conversation: {}", sessionId);
            });
    }
}