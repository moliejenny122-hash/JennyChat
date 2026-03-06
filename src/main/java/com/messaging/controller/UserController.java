package com.messaging.controller;

import com.messaging.dto.UserDTO;
import com.messaging.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {
    
    @Autowired
    private UserService userService;
    
    @GetMapping("/search")
    public ResponseEntity<List<UserDTO>> searchUsers(@RequestParam String query) {
        return ResponseEntity.ok(userService.searchUsers(query));
    }
    
    @GetMapping("/{userId}/contacts")
    public ResponseEntity<List<UserDTO>> getContacts(@PathVariable Long userId) {
        return ResponseEntity.ok(userService.getContacts(userId));
    }
    
    @GetMapping("/{userId}/contacts/{contactId}/is-contact")
    public ResponseEntity<Boolean> isContact(@PathVariable Long userId, @PathVariable Long contactId) {
        return ResponseEntity.ok(userService.isContact(userId, contactId));
    }
    
    @PostMapping("/{userId}/contacts/{contactId}")
    public ResponseEntity<?> addContact(@PathVariable Long userId, @PathVariable Long contactId) {
        try {
            userService.addContact(userId, contactId);
            return ResponseEntity.ok("Contact ajouté");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    
    @DeleteMapping("/{userId}/contacts/{contactId}")
    public ResponseEntity<?> removeContact(@PathVariable Long userId, @PathVariable Long contactId) {
        try {
            userService.removeContact(userId, contactId);
            return ResponseEntity.ok("Contact supprimé");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    
    @PutMapping("/{userId}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Long userId, @RequestParam boolean online) {
        try {
            userService.setUserOnline(userId, online);
            return ResponseEntity.ok("Statut mis à jour");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
