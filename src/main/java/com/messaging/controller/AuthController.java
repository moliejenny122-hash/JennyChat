package com.messaging.controller;

import com.messaging.dto.AuthResponse;
import com.messaging.dto.LoginRequest;
import com.messaging.dto.RegisterRequest;
import com.messaging.model.User;
import com.messaging.service.JwtService;
import com.messaging.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    @Autowired private UserService userService;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        try {
            User user = userService.registerUser(request);
            String token = jwtService.generateToken(user.getUsername(), user.getId());
            return ResponseEntity.ok(new AuthResponse(token, user.getId(), user.getUsername(), user.getEmail()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        try {
            User user = userService.findByUsername(request.getUsername());
            if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
                return ResponseEntity.badRequest().body("Nom d'utilisateur ou mot de passe incorrect");
            }
            String token = jwtService.generateToken(user.getUsername(), user.getId());
            userService.setUserOnline(user.getId(), true);
            return ResponseEntity.ok(new AuthResponse(token, user.getId(), user.getUsername(), user.getEmail()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Nom d'utilisateur ou mot de passe incorrect");
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestParam Long userId) {
        try {
            userService.setUserOnline(userId, false);
            return ResponseEntity.ok("Déconnexion réussie");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Étape 1 du reset : renvoie la question secrète associée au nom d'utilisateur.
     * Ne révèle pas si l'utilisateur existe (message vague en cas d'erreur).
     */
    @GetMapping("/secret-question")
    public ResponseEntity<?> getSecretQuestion(@RequestParam String username) {
        try {
            String question = userService.getSecretQuestion(username);
            return ResponseEntity.ok(Map.of("question", question));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Étape 2 du reset : vérifie la réponse secrète (insensible à la casse) et change le mdp.
     */
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody Map<String, String> request) {
        try {
            String username     = request.get("username");
            String secretAnswer = request.get("secretAnswer");
            String newPassword  = request.get("newPassword");
            String confirmPassword = request.get("confirmPassword");

            if (username == null || username.trim().isEmpty())
                return ResponseEntity.badRequest().body("Nom d'utilisateur requis");
            if (secretAnswer == null || secretAnswer.trim().isEmpty())
                return ResponseEntity.badRequest().body("La réponse secrète est requise");
            if (newPassword == null || newPassword.length() < 6)
                return ResponseEntity.badRequest().body("Le nouveau mot de passe doit contenir au moins 6 caractères");
            if (!newPassword.equals(confirmPassword))
                return ResponseEntity.badRequest().body("Les mots de passe ne correspondent pas");

            userService.resetPasswordWithSecretAnswer(username, secretAnswer, newPassword);
            return ResponseEntity.ok("Mot de passe réinitialisé avec succès");

        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * Changement de mot de passe depuis le profil (ancien mot de passe obligatoire).
     */
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> request) {
        try {
            String username    = request.get("username");
            String oldPassword = request.get("oldPassword");
            String newPassword = request.get("newPassword");

            if (username == null || username.trim().isEmpty())
                return ResponseEntity.badRequest().body("Nom d'utilisateur requis");
            if (oldPassword == null || oldPassword.isEmpty())
                return ResponseEntity.badRequest().body("L'ancien mot de passe est requis");
            if (newPassword == null || newPassword.length() < 6)
                return ResponseEntity.badRequest().body("Le nouveau mot de passe doit contenir au moins 6 caractères");

            User user;
            try {
                user = userService.findByUsername(username.trim());
            } catch (Exception e) {
                return ResponseEntity.badRequest().body("Nom d'utilisateur ou mot de passe incorrect");
            }

            if (!passwordEncoder.matches(oldPassword, user.getPassword()))
                return ResponseEntity.badRequest().body("L'ancien mot de passe est incorrect");

            if (passwordEncoder.matches(newPassword, user.getPassword()))
                return ResponseEntity.badRequest().body("Le nouveau mot de passe doit être différent de l'ancien");

            userService.changePassword(username.trim(), newPassword);
            return ResponseEntity.ok("Mot de passe changé avec succès");

        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Erreur lors du changement de mot de passe");
        }
    }
}
