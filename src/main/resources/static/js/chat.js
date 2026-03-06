const API_URL = 'http://localhost:8080/api';
const WS_URL = 'http://localhost:8080/ws';
let stompClient = null;
let currentUserId = null;
let currentUsername = null;
let selectedContact = null;
let contacts = [];
let selectedFile = null;

document.addEventListener('DOMContentLoaded', function() {
    if (!localStorage.getItem('token')) {
        window.location.href = '/';
        return;
    }
    
    currentUserId = parseInt(localStorage.getItem('userId'));
    currentUsername = localStorage.getItem('username');
    
    initializeUI();
    initTheme();
    connectWebSocket();
    loadContacts();
    loadContactRequests();
    
    setInterval(loadContacts, 4000);
    setInterval(loadContactRequests, 5000);
});

function initializeUI() {
    document.getElementById('currentUsername').textContent = currentUsername;
    document.getElementById('currentUserInitial').textContent = currentUsername.charAt(0).toUpperCase();
}

// ==================== WEBSOCKET ====================

function connectWebSocket() {
    var socket = new SockJS(WS_URL);
    stompClient = Stomp.over(socket);
    stompClient.debug = null;
    
    stompClient.connect({}, function(frame) {
        
        // Messages entrants
        stompClient.subscribe('/user/' + currentUserId + '/queue/messages', function(msg) {
            var data = JSON.parse(msg.body);
            handleIncomingMessage(data);
        });
        
        // Notifications demandes d'ami
        stompClient.subscribe('/user/' + currentUserId + '/queue/requests', function(notif) {
            var data = JSON.parse(notif.body);
            handleRequestNotification(data);
        });
        
        updateUserStatus(true);
        
    }, function(error) {
        console.error('WebSocket erreur:', error);
        setTimeout(connectWebSocket, 3000);
    });
}

function handleRequestNotification(data) {
    if (data.type === 'REQUEST_ACCEPTED') {
        // Notre demande a été acceptée -> mettre à jour le bouton dans la recherche
        showNotification('Votre demande a été acceptée ! 🎉', 'success');
        loadContacts();
        // Rafraîchir la recherche si ouverte pour changer le bouton "En attente" -> "Ami ✓"
        var searchInput = document.getElementById('searchUsers');
        if (searchInput && searchInput.value.length >= 2) {
            searchUsers();
        }
    } else if (data.type === 'CONTACTS_UPDATED') {
        loadContacts();
    } else if (data.type === 'NEW_REQUEST') {
        showNotification(data.message || 'Nouvelle demande d\'ami !', 'info');
        loadContactRequests();
    } else {
        if (data.message) showNotification(data.message, 'info');
        loadContactRequests();
        loadContacts();
    }
}

async function updateUserStatus(online) {
    try {
        await fetch(API_URL + '/users/' + currentUserId + '/status?online=' + online, {
            method: 'PUT'
        });
    } catch(e) {}
}

// ==================== CONTACTS ====================

async function loadContacts() {
    try {
        var resp = await fetch(API_URL + '/users/' + currentUserId + '/contacts');
        if (!resp.ok) return;
        contacts = await resp.json();
        displayContacts();
        var total = contacts.reduce(function(s, c) { return s + (c.unreadCount || 0); }, 0);
        updateUnreadBadge(total);
    } catch(e) {}
}

function displayContacts() {
    var list = document.getElementById('contactsList');
    if (contacts.length === 0) {
        list.innerHTML = '<div class="empty-state"><p>Aucun contact pour le moment</p><small>Recherchez des utilisateurs pour commencer</small></div>';
        return;
    }
    list.innerHTML = contacts.map(function(c) {
        var active = selectedContact && selectedContact.id === c.id;
        return '<div class="contact-item' + (active ? ' active' : '') + '" onclick="selectContact(' + c.id + ')">' +
            '<div class="avatar"><span>' + c.username.charAt(0).toUpperCase() + '</span></div>' +
            '<div class="contact-info"><h4>' + escapeHtml(c.username) + '</h4>' +
            '<p class="status ' + (c.online ? 'online' : 'offline') + '">' + (c.online ? 'En ligne' : 'Hors ligne') + '</p></div>' +
            '<div class="contact-meta">' + (c.unreadCount > 0 ? '<span class="badge">' + c.unreadCount + '</span>' : '') + '</div>' +
            '</div>';
    }).join('');
}

async function selectContact(contactId) {
    var contact = contacts.find(function(c) { return c.id === contactId; });
    if (!contact) return;
    
    selectedContact = contact;
    displayContacts();
    
    document.getElementById('searchResults').style.display = 'none';
    document.getElementById('searchUsers').value = '';
    document.getElementById('welcomeScreen').style.display = 'none';
    document.getElementById('chatScreen').style.display = 'flex';
    document.getElementById('chatUsername').textContent = contact.username;
    document.getElementById('chatUserInitial').textContent = contact.username.charAt(0).toUpperCase();
    document.getElementById('chatUserStatus').textContent = contact.online ? 'En ligne' : 'Hors ligne';
    document.getElementById('chatUserStatus').className = 'status ' + (contact.online ? 'online' : 'offline');
    
    await loadConversation(contactId);
    await markConversationAsRead(contactId);
}

// ==================== DEMANDES D'AMI ====================

async function loadContactRequests() {
    try {
        var resp = await fetch(API_URL + '/contact-requests/' + currentUserId + '/pending');
        if (!resp.ok) return;
        var requests = await resp.json();
        
        if (requests.length > 0) {
            displayContactRequests(requests);
        } else {
            var section = document.getElementById('contactRequests');
            if (section) section.remove();
        }
    } catch(e) {}
}

function displayContactRequests(requests) {
    var container = document.getElementById('contactRequests');
    if (!container) {
        container = document.createElement('div');
        container.id = 'contactRequests';
        container.className = 'contact-requests';
        
        var sidebar = document.querySelector('.sidebar');
        var contactsHeader = document.querySelector('.contacts-header');
        sidebar.insertBefore(container, contactsHeader);
    }
    
    container.innerHTML = 
        '<div class="requests-header"><h4>Demandes d\'ami (' + requests.length + ')</h4></div>' +
        requests.map(function(req) {
            return '<div class="request-item">' +
                '<div class="avatar" style="width:36px;height:36px;font-size:14px;flex-shrink:0"><span>' + 
                    req.senderUsername.charAt(0).toUpperCase() + 
                '</span></div>' +
                '<div class="request-info">' +
                    '<h4>' + escapeHtml(req.senderUsername) + '</h4>' +
                    '<small>Veut vous ajouter</small>' +
                '</div>' +
                '<div class="request-actions">' +
                    '<button class="btn-accept" onclick="acceptRequest(' + req.id + ',' + req.senderId + ')" title="Accepter">✓</button>' +
                    '<button class="btn-reject" onclick="rejectRequest(' + req.id + ')" title="Refuser">✗</button>' +
                '</div>' +
            '</div>';
        }).join('');
}

async function acceptRequest(requestId, senderId) {
    try {
        var resp = await fetch(API_URL + '/contact-requests/' + requestId + '/accept', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ senderId: senderId })
        });
        
        if (resp.ok) {
            showNotification('Contact ajouté ! 🎉', 'success');
            await loadContacts();
            await loadContactRequests();
        } else {
            var err = await resp.text();
            showNotification('Erreur: ' + err, 'error');
        }
    } catch(e) {
        console.error('Erreur acceptRequest:', e);
    }
}

async function rejectRequest(requestId) {
    try {
        await fetch(API_URL + '/contact-requests/' + requestId + '/reject', { method: 'POST' });
        await loadContactRequests();
    } catch(e) {}
}

// ==================== RECHERCHE ====================

async function searchUsers() {
    var query = document.getElementById('searchUsers').value.trim();
    var results = document.getElementById('searchResults');
    
    if (query.length < 2) {
        results.style.display = 'none';
        return;
    }
    
    try {
        var resp = await fetch(API_URL + '/users/search?query=' + encodeURIComponent(query));
        if (!resp.ok) return;
        var users = await resp.json();
        var filtered = users.filter(function(u) { return u.id !== currentUserId; });
        
        if (filtered.length === 0) {
            results.innerHTML = '<div class="empty-state"><p>Aucun utilisateur trouvé</p></div>';
        } else {
            var items = [];
            for (var i = 0; i < filtered.length; i++) {
                var user = filtered[i];
                var isContact = false;
                var hasPending = false;
                
                try {
                    var cr = await fetch(API_URL + '/users/' + currentUserId + '/contacts/' + user.id + '/is-contact');
                    isContact = await cr.json();
                } catch(e) {}
                
                if (!isContact) {
                    try {
                        var pr = await fetch(API_URL + '/contact-requests/check?senderId=' + currentUserId + '&receiverId=' + user.id);
                        hasPending = await pr.json();
                    } catch(e) {}
                }
                
                var btnHtml;
                if (isContact) {
                    btnHtml = '<button class="btn-add" style="background:#10b981;cursor:default" disabled>Ami ✓</button>';
                } else if (hasPending) {
                    btnHtml = '<button class="btn-add" style="background:#f59e0b;cursor:default" disabled>En attente...</button>';
                } else {
                    btnHtml = '<button class="btn-add" onclick="sendContactRequest(' + user.id + ')">Ajouter</button>';
                }
                
                items.push(
                    '<div class="search-item" id="search-item-' + user.id + '">' +
                    '<div class="search-user-info">' +
                        '<div class="avatar" style="width:38px;height:38px;font-size:15px"><span>' + user.username.charAt(0).toUpperCase() + '</span></div>' +
                        '<div><h4>' + escapeHtml(user.username) + '</h4>' +
                        '<p class="status ' + (user.online ? 'online' : 'offline') + '">' + (user.online ? 'En ligne' : 'Hors ligne') + '</p></div>' +
                    '</div>' + btnHtml + '</div>'
                );
            }
            results.innerHTML = items.join('');
        }
        results.style.display = 'block';
    } catch(e) {
        console.error('Erreur recherche:', e);
    }
}

async function sendContactRequest(receiverId) {
    try {
        var resp = await fetch(API_URL + '/contact-requests/send', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ senderId: currentUserId, receiverId: receiverId })
        });
        
        if (resp.ok) {
            var item = document.getElementById('search-item-' + receiverId);
            if (item) {
                var btn = item.querySelector('.btn-add');
                btn.textContent = 'En attente...';
                btn.style.background = '#f59e0b';
                btn.style.cursor = 'default';
                btn.disabled = true;
                btn.onclick = null;
            }
            showNotification('Demande envoyée !', 'success');
        } else {
            var msg = await resp.text();
            showNotification('Erreur: ' + msg, 'error');
        }
    } catch(e) {
        console.error('Erreur sendContactRequest:', e);
    }
}

// ==================== MESSAGES ====================

async function loadConversation(contactId) {
    try {
        var resp = await fetch(API_URL + '/messages/conversation?userId1=' + currentUserId + '&userId2=' + contactId);
        if (!resp.ok) return;
        var messages = await resp.json();
        
        var container = document.getElementById('messagesContainer');
        container.innerHTML = messages.map(createMessageElement).join('');
        scrollToBottom();
    } catch(e) {}
}

function createMessageElement(msg) {
    // MESSAGE SYSTEME - affiché au centre
    if (msg.systemMessage) {
        return '<div class="message system-message">' +
            '<div class="system-bubble">' + escapeHtml(msg.content) + '</div>' +
            '</div>';
    }
    
    var isSent = msg.senderId === currentUserId;
    var sentDate = new Date(msg.sentAt);
    var now = new Date();
    var isToday = sentDate.toDateString() === now.toDateString();
    var isYesterday = new Date(now - 86400000).toDateString() === sentDate.toDateString();
    
    var timeDisplay;
    if (isToday) {
        timeDisplay = sentDate.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    } else if (isYesterday) {
        timeDisplay = 'Hier ' + sentDate.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    } else {
        timeDisplay = sentDate.toLocaleDateString('fr-FR', { day: 'numeric', month: 'short' }) + ' ' +
                      sentDate.toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' });
    }
    
    // Pièce jointe
    var attachHtml = '';
    if (msg.attachmentUrl) {
        var type = msg.attachmentType || '';
        if (type.startsWith('image/')) {
            attachHtml = '<div class="message-attachment">' +
                '<img src="' + msg.attachmentUrl + '" class="message-image" onclick="window.open(\'' + msg.attachmentUrl + '\')" alt="Image">' +
                '</div>';
        } else {
            var fname = decodeURIComponent(msg.attachmentUrl.split('/').pop());
            attachHtml = '<div class="message-file">' +
                '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">' +
                '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/>' +
                '<polyline points="14 2 14 8 20 8"/></svg>' +
                '<a href="' + msg.attachmentUrl + '" target="_blank" class="file-link">' + escapeHtml(fname) + '</a>' +
                '</div>';
        }
    }
    
    var textHtml = msg.content ? '<div class="message-content">' + escapeHtml(msg.content) + '</div>' : '';
    var readStatus = isSent ? (msg.read ? ' <span class="read-status read">✓✓</span>' : ' <span class="read-status">✓</span>') : '';
    
    return '<div class="message ' + (isSent ? 'sent' : 'received') + '" data-id="' + (msg.id || '') + '">' +
        '<div class="message-bubble">' +
        textHtml + attachHtml +
        '<div class="message-meta">' + timeDisplay + readStatus + '</div>' +
        '</div></div>';
}

function handleIncomingMessage(msg) {
    // Eviter les doublons par id
    if (msg.id && document.querySelector('[data-id="' + msg.id + '"]')) return;
    
    if (!selectedContact) {
        loadContacts();
        return;
    }
    
    var isForCurrentChat = false;
    if (msg.systemMessage) {
        isForCurrentChat = (
            (msg.systemForUser1 === currentUserId && msg.systemForUser2 === selectedContact.id) ||
            (msg.systemForUser1 === selectedContact.id && msg.systemForUser2 === currentUserId)
        );
    } else {
        isForCurrentChat = (
            (msg.senderId === selectedContact.id && msg.receiverId === currentUserId) ||
            (msg.senderId === currentUserId && msg.receiverId === selectedContact.id)
        );
    }
    
    if (isForCurrentChat) {
        var container = document.getElementById('messagesContainer');
        container.innerHTML += createMessageElement(msg);
        scrollToBottom();
        if (!msg.systemMessage && msg.senderId === selectedContact.id) {
            markMessageAsRead(msg.id);
        }
    }
    
    loadContacts();
}

function sendMessage(event) {
    event.preventDefault();
    
    var input = document.getElementById('messageInput');
    var content = input.value.trim();
    
    if (!selectedContact) return;
    if (!content && !selectedFile) return;
    
    if (selectedFile) {
        uploadAndSend(content);
        return;
    }
    
    // Affichage immédiat
    var tempMsg = {
        id: null,
        senderId: currentUserId,
        receiverId: selectedContact.id,
        content: content,
        sentAt: new Date().toISOString(),
        read: false,
        systemMessage: false
    };
    var container = document.getElementById('messagesContainer');
    container.innerHTML += createMessageElement(tempMsg);
    scrollToBottom();
    input.value = '';
    
    stompClient.send('/app/chat.send', {}, JSON.stringify({
        senderId: currentUserId,
        receiverId: selectedContact.id,
        content: content
    }));
}

async function uploadAndSend(textContent) {
    if (!selectedFile || !selectedContact) return;
    
    var btn = document.querySelector('.btn-send');
    if (btn) btn.disabled = true;
    
    try {
        var formData = new FormData();
        formData.append('file', selectedFile);
        
        var uploadResp = await fetch(API_URL + '/upload', {
            method: 'POST',
            body: formData
        });
        
        if (!uploadResp.ok) {
            var errText = await uploadResp.text();
            showNotification('Erreur upload: ' + errText, 'error');
            return;
        }
        
        var uploadData = await uploadResp.json();
        var msgContent = textContent || '';
        
        // Affichage immédiat
        var tempMsg = {
            id: null,
            senderId: currentUserId,
            receiverId: selectedContact.id,
            content: msgContent,
            attachmentUrl: uploadData.url,
            attachmentType: uploadData.type,
            sentAt: new Date().toISOString(),
            read: false,
            systemMessage: false
        };
        
        var container = document.getElementById('messagesContainer');
        container.innerHTML += createMessageElement(tempMsg);
        scrollToBottom();
        
        document.getElementById('messageInput').value = '';
        cancelFile();
        
        // Envoyer via WebSocket avec l'URL du fichier
        stompClient.send('/app/chat.send', {}, JSON.stringify({
            senderId: currentUserId,
            receiverId: selectedContact.id,
            content: msgContent || ('📎 ' + selectedFile.name),
            attachmentUrl: uploadData.url,
            attachmentType: uploadData.type
        }));
        
    } catch(e) {
        console.error('Erreur upload:', e);
        showNotification('Erreur lors de l\'envoi du fichier', 'error');
    } finally {
        if (btn) btn.disabled = false;
    }
}

// ==================== FICHIERS ====================

function handleFileSelect(event) {
    var file = event.target.files[0];
    if (!file) return;
    
    // Limite 10 Mo
    if (file.size > 10 * 1024 * 1024) {
        showNotification('Fichier trop volumineux (max 10 Mo)', 'error');
        event.target.value = '';
        return;
    }
    
    selectedFile = file;
    var preview = document.getElementById('filePreview');
    var previewName = document.getElementById('filePreviewName');
    
    var icon = '📎';
    if (file.type.startsWith('image/')) icon = '🖼️';
    else if (file.type === 'application/pdf') icon = '📄';
    else if (file.type.includes('word') || file.name.endsWith('.doc') || file.name.endsWith('.docx')) icon = '📝';
    
    previewName.textContent = icon + ' ' + file.name;
    preview.style.display = 'flex';
    
    // Focus sur l'input texte
    document.getElementById('messageInput').focus();
}

function cancelFile() {
    selectedFile = null;
    var fi = document.getElementById('fileInput');
    if (fi) fi.value = '';
    document.getElementById('filePreview').style.display = 'none';
    document.getElementById('filePreviewName').textContent = '';
}

// ==================== UTILITAIRES ====================

async function markMessageAsRead(messageId) {
    if (!messageId) return;
    try {
        await fetch(API_URL + '/messages/' + messageId + '/read', { method: 'PUT' });
    } catch(e) {}
}

async function markConversationAsRead(contactId) {
    try {
        await fetch(API_URL + '/messages/conversation/read?userId=' + currentUserId + '&contactId=' + contactId, { method: 'PUT' });
        loadContacts();
    } catch(e) {}
}

function closeChat() {
    selectedContact = null;
    cancelFile();
    document.getElementById('chatScreen').style.display = 'none';
    document.getElementById('welcomeScreen').style.display = 'flex';
    displayContacts();
}

async function logout() {
    if (!confirm('Se déconnecter ?')) return;
    try { await updateUserStatus(false); } catch(e) {}
    if (stompClient) try { stompClient.disconnect(); } catch(e) {}
    localStorage.clear();
    window.location.href = '/';
}

function updateUnreadBadge(count) {
    var badge = document.getElementById('unreadBadge');
    badge.textContent = count;
    badge.style.display = count > 0 ? 'inline' : 'none';
}

function scrollToBottom() {
    var c = document.getElementById('messagesContainer');
    c.scrollTop = c.scrollHeight;
}

function escapeHtml(text) {
    if (!text) return '';
    var d = document.createElement('div');
    d.textContent = text;
    return d.innerHTML;
}

function showNotification(message, type) {
    var notif = document.createElement('div');
    notif.className = 'notification' + (type === 'error' ? ' notification-error' : '');
    notif.textContent = message;
    document.body.appendChild(notif);
    setTimeout(function() { notif.classList.add('show'); }, 30);
    setTimeout(function() {
        notif.classList.remove('show');
        setTimeout(function() { notif.remove(); }, 300);
    }, 3500);
}

// ==================== EMOJIS ====================

function toggleEmojiPicker() {
    var picker = document.getElementById('emojiPicker');
    picker.style.display = picker.style.display === 'none' ? 'grid' : 'none';
}

function insertEmoji(emoji) {
    var input = document.getElementById('messageInput');
    var pos = input.selectionStart;
    var val = input.value;
    input.value = val.slice(0, pos) + emoji + val.slice(pos);
    input.selectionStart = input.selectionEnd = pos + emoji.length;
    input.focus();
    document.getElementById('emojiPicker').style.display = 'none';
}

// Fermer le picker si on clique ailleurs
document.addEventListener('click', function(e) {
    var wrapper = document.querySelector('.emoji-wrapper');
    if (wrapper && !wrapper.contains(e.target)) {
        var picker = document.getElementById('emojiPicker');
        if (picker) picker.style.display = 'none';
    }
});

// ==================== THÈME SOMBRE / CLAIR ====================

function initTheme() {
    var saved = localStorage.getItem('theme') || 'light';
    applyTheme(saved);
}

function toggleTheme() {
    var current = localStorage.getItem('theme') || 'light';
    var next = current === 'dark' ? 'light' : 'dark';
    applyTheme(next);
    localStorage.setItem('theme', next);
}

function applyTheme(theme) {
    var body = document.body;
    var icon = document.getElementById('themeIcon');
    if (theme === 'dark') {
        body.classList.add('dark-mode');
        body.classList.remove('light-mode');
        if (icon) icon.textContent = '☀️';
    } else {
        body.classList.remove('dark-mode');
        body.classList.add('light-mode');
        if (icon) icon.textContent = '🌙';
    }
}

window.addEventListener('beforeunload', function() {
    try { updateUserStatus(false); } catch(e) {}
});
