package com.messaging.service;

import com.messaging.dto.RegisterRequest;
import com.messaging.dto.UserDTO;
import com.messaging.model.User;
import com.messaging.repository.MessageRepository;
import com.messaging.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Transactional
    public User registerUser(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Ce nom d'utilisateur existe déjà");
        }
        if (request.getEmail() != null && !request.getEmail().trim().isEmpty()) {
            if (userRepository.existsByEmail(request.getEmail())) {
                throw new RuntimeException("Cet email est déjà utilisé");
            }
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail((request.getEmail() != null && !request.getEmail().trim().isEmpty()) ? request.getEmail() : null);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setFullName(request.getFullName());
        user.setPhoneNumber(request.getPhoneNumber());
        user.setCountryCode(request.getCountryCode());
        user.setOnline(false);

        // Stocker la question telle quelle et hasher la réponse (en minuscules pour ignorer la casse)
        user.setSecretQuestion(request.getSecretQuestion());
        user.setSecretAnswer(passwordEncoder.encode(request.getSecretAnswer().trim().toLowerCase()));

        return userRepository.save(user);
    }

    public User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé"));
    }

    @Transactional
    public void setUserOnline(Long userId, boolean online) {
        User user = findById(userId);
        user.setOnline(online);
        user.setLastSeen(LocalDateTime.now());
        userRepository.save(user);
    }

    public List<UserDTO> searchUsers(String query) {
        return userRepository.findByUsernameContainingIgnoreCase(query)
                .stream().map(this::convertToDTO).collect(Collectors.toList());
    }

    @Transactional
    public void addContact(Long userId, Long contactId) {
        User user = findById(userId);
        User contact = findById(contactId);
        user.getContacts().add(contact);
        contact.getContacts().add(user);
        userRepository.save(user);
        userRepository.save(contact);
    }

    @Transactional
    public void removeContact(Long userId, Long contactId) {
        User user = findById(userId);
        User contact = findById(contactId);
        user.getContacts().remove(contact);
        contact.getContacts().remove(user);
        userRepository.save(user);
        userRepository.save(contact);
    }

    public List<UserDTO> getContacts(Long userId) {
        User user = findById(userId);
        return user.getContacts().stream()
                .map(contact -> {
                    UserDTO dto = convertToDTO(contact);
                    Long unreadCount = messageRepository.countUnreadMessagesFromUser(userId, contact.getId());
                    dto.setUnreadCount(unreadCount);
                    return dto;
                }).collect(Collectors.toList());
    }

    public boolean isContact(Long userId, Long contactId) {
        User user = findById(userId);
        return user.getContacts().stream().anyMatch(c -> c.getId().equals(contactId));
    }

    /**
     * Retourne la question secrète d'un utilisateur (sans révéler la réponse).
     * Message vague si l'utilisateur n'existe pas.
     */
    public String getSecretQuestion(String username) {
        try {
            User user = findByUsername(username.trim());
            if (user.getSecretQuestion() == null || user.getSecretQuestion().isEmpty()) {
                throw new RuntimeException("Aucune question secrète configurée pour ce compte");
            }
            return user.getSecretQuestion();
        } catch (RuntimeException e) {
            // Message vague pour ne pas confirmer l'existence du compte
            throw new RuntimeException("Nom d'utilisateur introuvable");
        }
    }

    /**
     * Vérifie la réponse secrète (insensible à la casse) et change le mot de passe.
     */
    @Transactional
    public void resetPasswordWithSecretAnswer(String username, String secretAnswer, String newPassword) {
        User user;
        try {
            user = findByUsername(username.trim());
        } catch (Exception e) {
            throw new RuntimeException("Nom d'utilisateur ou réponse incorrecte");
        }

        if (user.getSecretAnswer() == null) {
            throw new RuntimeException("Aucune question secrète configurée pour ce compte");
        }

        // Comparer en minuscules (insensible à la casse)
        String answerLower = secretAnswer.trim().toLowerCase();
        if (!passwordEncoder.matches(answerLower, user.getSecretAnswer())) {
            throw new RuntimeException("Nom d'utilisateur ou réponse incorrecte");
        }

        if (newPassword.length() < 6) {
            throw new RuntimeException("Le nouveau mot de passe doit contenir au moins 6 caractères");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    @Transactional
    public void changePassword(String username, String newPassword) {
        User user = findByUsername(username);
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    private UserDTO convertToDTO(User user) {
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setEmail(user.getEmail());
        dto.setFullName(user.getFullName());
        dto.setAvatarUrl(user.getAvatarUrl());
        dto.setOnline(user.isOnline());
        dto.setLastSeen(user.getLastSeen());
        return dto;
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }
}
