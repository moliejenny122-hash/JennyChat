package com.messaging.service;

import com.messaging.dto.ContactRequestDTO;
import com.messaging.model.ContactRequest;
import com.messaging.model.User;
import com.messaging.repository.ContactRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ContactRequestService {
    
    @Autowired
    private ContactRequestRepository requestRepository;
    
    @Autowired
    private UserService userService;
    
    @Autowired
    private MessageService messageService;
    
    @Transactional
    public ContactRequest sendRequest(Long senderId, Long receiverId) {
        User sender = userService.findById(senderId);
        User receiver = userService.findById(receiverId);
        
        // Vérifier si déjà amis
        if (userService.isContact(senderId, receiverId)) {
            throw new RuntimeException("Vous êtes déjà amis");
        }
        
        if (requestRepository.existsBySenderAndReceiverAndStatus(sender, receiver, ContactRequest.RequestStatus.PENDING)) {
            throw new RuntimeException("Demande déjà envoyée");
        }
        
        ContactRequest request = new ContactRequest();
        request.setSender(sender);
        request.setReceiver(receiver);
        request.setStatus(ContactRequest.RequestStatus.PENDING);
        
        return requestRepository.save(request);
    }
    
    @Transactional
    public void acceptRequest(Long requestId) {
        ContactRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Demande non trouvée"));
        
        request.setStatus(ContactRequest.RequestStatus.ACCEPTED);
        requestRepository.save(request);
        
        // Ajouter aux contacts (bidirectionnel)
        userService.addContact(request.getReceiver().getId(), request.getSender().getId());
        
        // Envoyer un message SYSTÈME (affiché au milieu, sans expéditeur)
        messageService.sendSystemMessage(
            request.getSender().getId(),
            request.getReceiver().getId(),
            "🎉 Vous pouvez maintenant discuter !"
        );
    }
    
    @Transactional
    public void rejectRequest(Long requestId) {
        ContactRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Demande non trouvée"));
        
        request.setStatus(ContactRequest.RequestStatus.REJECTED);
        requestRepository.save(request);
    }
    
    public List<ContactRequestDTO> getPendingRequests(Long userId) {
        User user = userService.findById(userId);
        return requestRepository.findByReceiverAndStatus(user, ContactRequest.RequestStatus.PENDING)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }
    
    public boolean hasPendingRequest(Long senderId, Long receiverId) {
        return requestRepository.findPendingRequest(senderId, receiverId).isPresent();
    }
    
    private ContactRequestDTO convertToDTO(ContactRequest request) {
        ContactRequestDTO dto = new ContactRequestDTO();
        dto.setId(request.getId());
        dto.setSenderId(request.getSender().getId());
        dto.setSenderUsername(request.getSender().getUsername());
        dto.setReceiverId(request.getReceiver().getId());
        dto.setReceiverUsername(request.getReceiver().getUsername());
        dto.setStatus(request.getStatus().toString());
        dto.setSentAt(request.getSentAt());
        return dto;
    }
}
