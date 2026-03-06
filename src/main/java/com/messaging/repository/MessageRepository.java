package com.messaging.repository;

import com.messaging.model.Message;
import com.messaging.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {
    
    @Query("SELECT m FROM Message m WHERE " +
           "((m.sender.id = :userId1 AND m.receiver.id = :userId2) OR " +
           " (m.sender.id = :userId2 AND m.receiver.id = :userId1) OR " +
           " (m.systemMessage = true AND " +
           "  ((m.systemForUser1 = :userId1 AND m.systemForUser2 = :userId2) OR " +
           "   (m.systemForUser1 = :userId2 AND m.systemForUser2 = :userId1)))) " +
           "ORDER BY m.sentAt ASC")
    List<Message> findConversation(Long userId1, Long userId2);
    
    @Query("SELECT m FROM Message m WHERE m.receiver.id = :userId AND m.read = false AND m.systemMessage = false")
    List<Message> findUnreadMessages(Long userId);
    
    @Query("SELECT COUNT(m) FROM Message m WHERE m.receiver.id = :userId AND m.read = false AND m.systemMessage = false")
    Long countUnreadMessages(Long userId);
    
    @Query("SELECT COUNT(m) FROM Message m WHERE m.receiver.id = :userId AND m.sender.id = :senderId AND m.read = false AND m.systemMessage = false")
    Long countUnreadMessagesFromUser(Long userId, Long senderId);
    
    List<Message> findByReceiverAndReadFalse(User receiver);
}
