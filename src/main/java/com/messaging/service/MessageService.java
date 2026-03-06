package com.messaging.service;

import com.messaging.dto.MessageDTO;
import com.messaging.model.Message;
import com.messaging.model.User;
import com.messaging.repository.MessageRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class MessageService {
    
    @Autowired
    private MessageRepository messageRepository;
    
    @Autowired
    private UserService userService;
    
    @Transactional
    public Message sendMessage(Long senderId, Long receiverId, String content) {
        User sender = userService.findById(senderId);
        User receiver = userService.findById(receiverId);
        
        Message message = new Message();
        message.setSender(sender);
        message.setReceiver(receiver);
        message.setContent(content);
        message.setRead(false);
        message.setSystemMessage(false);
        message.setStatus(Message.MessageStatus.SENT);
        
        return messageRepository.save(message);
    }
    
    /**
     * Envoie un message système (affiché au milieu, sans expéditeur ni destinataire)
     * Ce message appartient à la conversation entre user1 et user2
     */
    @Transactional
    public Message sendSystemMessage(Long user1Id, Long user2Id, String content) {
        Message message = new Message();
        message.setSender(null);
        message.setReceiver(null);
        message.setContent(content);
        message.setRead(true);
        message.setSystemMessage(true);
        message.setSystemForUser1(user1Id);
        message.setSystemForUser2(user2Id);
        message.setStatus(Message.MessageStatus.READ);
        
        return messageRepository.save(message);
    }
    
    public List<MessageDTO> getConversation(Long userId1, Long userId2) {
        return messageRepository.findConversation(userId1, userId2)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    public List<MessageDTO> getUnreadMessages(Long userId) {
        return messageRepository.findUnreadMessages(userId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    public Long countUnreadMessages(Long userId) {
        return messageRepository.countUnreadMessages(userId);
    }
    
    @Transactional
    public void markAsRead(Long messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new RuntimeException("Message non trouvé"));
        
        if (!message.isRead()) {
            message.setRead(true);
            message.setReadAt(LocalDateTime.now());
            message.setStatus(Message.MessageStatus.READ);
            messageRepository.save(message);
        }
    }
    
    @Transactional
    public void markConversationAsRead(Long userId, Long contactId) {
        List<Message> messages = messageRepository.findConversation(userId, contactId);
        
        for (Message message : messages) {
            if (!message.isSystemMessage() && 
                message.getReceiver() != null && 
                message.getReceiver().getId().equals(userId) && 
                !message.isRead()) {
                message.setRead(true);
                message.setReadAt(LocalDateTime.now());
                message.setStatus(Message.MessageStatus.READ);
            }
        }
        
        messageRepository.saveAll(messages);
    }
    
    private MessageDTO convertToDTO(Message message) {
        MessageDTO dto = new MessageDTO();
        dto.setId(message.getId());
        dto.setSystemMessage(message.isSystemMessage());
        dto.setContent(message.getContent());
        dto.setSentAt(message.getSentAt());
        dto.setRead(message.isRead());
        dto.setReadAt(message.getReadAt());
        dto.setStatus(message.getStatus() != null ? message.getStatus().toString() : "SENT");
        
        if (message.isSystemMessage()) {
            dto.setSenderId(null);
            dto.setSenderUsername(null);
            dto.setReceiverId(null);
            dto.setReceiverUsername(null);
            dto.setSystemForUser1(message.getSystemForUser1());
            dto.setSystemForUser2(message.getSystemForUser2());
        } else {
            if (message.getSender() != null) {
                dto.setSenderId(message.getSender().getId());
                dto.setSenderUsername(message.getSender().getUsername());
            }
            if (message.getReceiver() != null) {
                dto.setReceiverId(message.getReceiver().getId());
                dto.setReceiverUsername(message.getReceiver().getUsername());
            }
        }
        
        dto.setAttachmentUrl(message.getAttachmentUrl());
        dto.setAttachmentType(message.getAttachmentType());
        
        return dto;
    }
}
