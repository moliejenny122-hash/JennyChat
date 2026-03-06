package com.messaging;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class InstantMessengerApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(InstantMessengerApplication.class, args);
        System.out.println("\n========================================");
        System.out.println("✓ JennyChat démarré avec succès!");
        System.out.println("✓ Accédez à: http://localhost:8080");
        System.out.println("========================================\n");
    }
}
