package com.messaging.controller;

import com.messaging.dto.MessageDTO;
import com.messaging.model.Message;
import com.messaging.repository.MessageRepository;
import com.messaging.service.MessageService;
import com.messaging.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@Controller
@CrossOrigin(origins = "*")
public class MessageController {

    @Autowired
    private MessageService messageService;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/chat.send")
    public void sendMessage(@Payload Map<String, Object> payload) {
        try {
            Long senderId = Long.valueOf(payload.get("senderId").toString());
            Long receiverId = Long.valueOf(payload.get("receiverId").toString());
            String content = payload.containsKey("content") && payload.get("content") != null
                ? payload.get("content").toString() : "";
            String attachmentUrl = payload.containsKey("attachmentUrl") && payload.get("attachmentUrl") != null
                ? payload.get("attachmentUrl").toString() : null;
            String attachmentType = payload.containsKey("attachmentType") && payload.get("attachmentType") != null
                ? payload.get("attachmentType").toString() : null;

            // Sauvegarder le message en base
            Message message = messageService.sendMessage(senderId, receiverId, content);

            // Sauvegarder les infos de pièce jointe si présentes
            if (attachmentUrl != null && !attachmentUrl.isEmpty()) {
                message.setAttachmentUrl(attachmentUrl);
                message.setAttachmentType(attachmentType);
                messageRepository.save(message);
            }

            // Construire le DTO à envoyer
            MessageDTO dto = new MessageDTO();
            dto.setId(message.getId());
            dto.setSenderId(senderId);
            dto.setSenderUsername(message.getSender().getUsername());
            dto.setReceiverId(receiverId);
            dto.setReceiverUsername(message.getReceiver().getUsername());
            dto.setContent(content);
            dto.setSentAt(message.getSentAt());
            dto.setRead(false);
            dto.setStatus("SENT");
            dto.setSystemMessage(false);
            dto.setAttachmentUrl(attachmentUrl);
            dto.setAttachmentType(attachmentType);

            // Envoyer au destinataire
            messagingTemplate.convertAndSendToUser(
                receiverId.toString(), "/queue/messages", dto);

            // Envoyer confirmation à l'expéditeur (pour avoir le vrai ID du message)
            messagingTemplate.convertAndSendToUser(
                senderId.toString(), "/queue/messages", dto);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @MessageMapping("/chat.markRead")
    public void markAsRead(@Payload Map<String, Object> payload) {
        try {
            Long messageId = Long.valueOf(payload.get("messageId").toString());
            Long senderId = Long.valueOf(payload.get("senderId").toString());
            messageService.markAsRead(messageId);
            messagingTemplate.convertAndSendToUser(
                senderId.toString(), "/queue/messages",
                Map.of("type", "READ_RECEIPT", "messageId", messageId));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @GetMapping("/api/messages/conversation")
    @ResponseBody
    public ResponseEntity<List<MessageDTO>> getConversation(
            @RequestParam Long userId1, @RequestParam Long userId2) {
        return ResponseEntity.ok(messageService.getConversation(userId1, userId2));
    }

    @PutMapping("/api/messages/{messageId}/read")
    @ResponseBody
    public ResponseEntity<?> markMessageAsRead(@PathVariable Long messageId) {
        try {
            messageService.markAsRead(messageId);
            return ResponseEntity.ok("Lu");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PutMapping("/api/messages/conversation/read")
    @ResponseBody
    public ResponseEntity<?> markConversationAsRead(
            @RequestParam Long userId, @RequestParam Long contactId) {
        try {
            messageService.markConversationAsRead(userId, contactId);
            return ResponseEntity.ok("OK");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
