package com.messaging.repository;

import com.messaging.model.ContactRequest;
import com.messaging.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ContactRequestRepository extends JpaRepository<ContactRequest, Long> {
    
    List<ContactRequest> findByReceiverAndStatus(User receiver, ContactRequest.RequestStatus status);
    
    @Query("SELECT cr FROM ContactRequest cr WHERE cr.sender.id = :senderId AND cr.receiver.id = :receiverId AND cr.status = 'PENDING'")
    Optional<ContactRequest> findPendingRequest(Long senderId, Long receiverId);
    
    boolean existsBySenderAndReceiverAndStatus(User sender, User receiver, ContactRequest.RequestStatus status);
    
    @Query("SELECT cr FROM ContactRequest cr WHERE " +
           "(cr.sender.id = :senderId AND cr.receiver.id = :receiverId) OR " +
           "(cr.sender.id = :receiverId AND cr.receiver.id = :senderId)")
    List<ContactRequest> findAllBetweenUsers(Long senderId, Long receiverId);
}
