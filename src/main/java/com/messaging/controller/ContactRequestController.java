package com.messaging.controller;

import com.messaging.dto.ContactRequestDTO;
import com.messaging.model.ContactRequest;
import com.messaging.repository.ContactRequestRepository;
import com.messaging.service.ContactRequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/contact-requests")
@CrossOrigin(origins = "*")
public class ContactRequestController {
    
    @Autowired
    private ContactRequestService requestService;
    
    @Autowired
    private ContactRequestRepository requestRepository;
    
    @Autowired
    private SimpMessagingTemplate messagingTemplate;
    
    @PostMapping("/send")
    public ResponseEntity<?> sendRequest(@RequestBody Map<String, Long> request) {
        try {
            Long senderId = request.get("senderId");
            Long receiverId = request.get("receiverId");
            
            requestService.sendRequest(senderId, receiverId);
            
            messagingTemplate.convertAndSendToUser(
                receiverId.toString(),
                "/queue/requests",
                Map.of("type", "NEW_REQUEST", "message", "Nouvelle demande d'ami !")
            );
            
            return ResponseEntity.ok(Map.of("success", true));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    
    @PostMapping("/{requestId}/accept")
    public ResponseEntity<?> acceptRequest(@PathVariable Long requestId,
                                            @RequestBody(required = false) Map<String, Long> body) {
        try {
            // Recuperer la demande AVANT acceptation pour avoir les IDs
            ContactRequest cr = requestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Demande non trouvee"));
            
            Long senderId = cr.getSender().getId();
            Long receiverId = cr.getReceiver().getId();
            
            // Accepter (ajoute contacts + message systeme centre)
            requestService.acceptRequest(requestId);
            
            // Notifier l'envoyeur -> bouton passe a "Ami"
            messagingTemplate.convertAndSendToUser(
                senderId.toString(),
                "/queue/requests",
                Map.of("type", "REQUEST_ACCEPTED",
                       "message", "Votre demande d'ami a ete acceptee !",
                       "receiverId", receiverId)
            );
            
            // Notifier aussi le receveur pour recharger ses contacts
            messagingTemplate.convertAndSendToUser(
                receiverId.toString(),
                "/queue/requests",
                Map.of("type", "CONTACTS_UPDATED", "message", "")
            );
            
            return ResponseEntity.ok(Map.of("success", true, "senderId", senderId));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    
    @PostMapping("/{requestId}/reject")
    public ResponseEntity<?> rejectRequest(@PathVariable Long requestId) {
        try {
            requestService.rejectRequest(requestId);
            return ResponseEntity.ok("Demande refusee");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    
    @GetMapping("/{userId}/pending")
    public ResponseEntity<List<ContactRequestDTO>> getPendingRequests(@PathVariable Long userId) {
        return ResponseEntity.ok(requestService.getPendingRequests(userId));
    }
    
    @GetMapping("/check")
    public ResponseEntity<Boolean> checkPendingRequest(@RequestParam Long senderId, @RequestParam Long receiverId) {
        return ResponseEntity.ok(requestService.hasPendingRequest(senderId, receiverId));
    }
}
