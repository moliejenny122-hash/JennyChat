# 💬 JennyChat

1. **Bouton "En attente" → "Ami ✓"** : Après acceptation d'une invitation, le bouton se met à jour automatiquement via WebSocket
2. **Message système centré** : "🎉 Vous pouvez maintenant discuter !" s'affiche au milieu de la conversation, sans expéditeur ni destinataire
3. **Mot de passe oublié** : Nouvel écran sur la page de connexion pour changer son mot de passe
4. **Envoi de fichiers et photos** : Bouton 📎 fonctionnel dans la barre de saisie

## 🚀 Démarrage

```bash
cd jennychat
mvn spring-boot:run
```

Ouvrez : **http://localhost:8080**

## Test des fonctionnalités

### 1. Inscription 
- Nom d'utilisateur, Téléphone, Mot de passe, Confirmation 

### 2. Mot de passe oublié
- Page de connexion → "Mot de passe oublié ?"
- Entrez nom d'utilisateur + nouveau mot de passe
- Confirmation puis redirection vers connexion

### 3. Demandes d'ami 
1. Alice recherche "bob" → bouton **"Ajouter"**
2. Alice clique → bouton devient **"En attente..."** 🟠
3. Bob voit la demande → clique **✓ Accepter**
4. ➡️ **Le bouton d'Alice passe à "Ami ✓" 🟢** (via WebSocket)
5. Message **"🎉 Vous pouvez maintenant discuter !"** apparaît **AU MILIEU**

### 4. Envoi de fichiers/photos
- Cliquer le bouton 📎 dans la barre de message
- Sélectionner image (.jpg, .png, .gif...) ou fichier (.pdf, .doc, .txt, .zip)
- Les images s'affichent directement dans la bulle
- Les autres fichiers s'affichent avec un lien téléchargeable

##  Prérequis
- Java 17+
- Maven 3.6+

##  Structure
```
src/main/
├── java/com/messaging/
│   ├── config/         # Security, WebSocket
│   ├── controller/     # REST + WebSocket controllers
│   ├── dto/            # Data Transfer Objects
│   ├── model/          # Entités JPA
│   ├── repository/     # JPA Repositories
│   └── service/        # Business logic
└── resources/
    ├── static/
    │   ├── css/        # style.css, notifications.css
    │   └── js/         # auth.js, chat.js
    └── templates/      # index.html, chat.html
```
