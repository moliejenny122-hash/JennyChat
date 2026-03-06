// ===== TOGGLE MOT DE PASSE (afficher/masquer) =====
function togglePwd(fieldId, btn) {
    var input = document.getElementById(fieldId);
    if (input.classList.contains('pwd-hidden')) {
        input.classList.remove('pwd-hidden');
        btn.textContent = '🙈';
    } else {
        input.classList.add('pwd-hidden');
        btn.textContent = '👁';
    }
}

const API_URL = 'http://localhost:8080/api';

// Nom d'utilisateur retenu entre l'étape 1 et 2 du reset
let forgotUsername = '';

function showRegisterForm() {
    hideAll();
    document.getElementById('registerForm').style.display = 'block';
    clearErrors();
}

function showLoginForm() {
    hideAll();
    document.getElementById('loginForm').style.display = 'block';
    clearErrors();
}

function showForgotPasswordForm() {
    hideAll();
    document.getElementById('forgotStep1').style.display = 'block';
    clearErrors();
}

function hideAll() {
    ['loginForm','forgotStep1','forgotStep2','registerForm'].forEach(function(id) {
        var el = document.getElementById(id);
        if (el) el.style.display = 'none';
    });
}

function clearErrors() {
    ['loginError','registerError','forgotStep1Error','forgotStep2Error'].forEach(function(id) {
        var el = document.getElementById(id);
        if (el) { el.classList.remove('show'); el.textContent = ''; }
    });
    var s = document.getElementById('forgotStep2Success');
    if (s) { s.classList.remove('show'); s.textContent = ''; }
}

// ===== CONNEXION =====
async function handleLogin(event) {
    event.preventDefault();
    var username = document.getElementById('loginUsername').value.trim();
    var password = document.getElementById('loginPassword').value;
    var errorDiv = document.getElementById('loginError');

    try {
        var resp = await fetch(API_URL + '/auth/login', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ username: username, password: password })
        });

        if (resp.ok) {
            var data = await resp.json();
            localStorage.setItem('token', data.token);
            localStorage.setItem('userId', data.userId);
            localStorage.setItem('username', data.username);
            localStorage.setItem('email', data.email || '');
            window.location.href = '/chat';
        } else {
            var msg = await resp.text();
            errorDiv.textContent = msg || 'Identifiants incorrects';
            errorDiv.classList.add('show');
        }
    } catch(e) {
        errorDiv.textContent = 'Erreur de connexion au serveur';
        errorDiv.classList.add('show');
    }
}

// ===== INSCRIPTION =====
async function handleRegister(event) {
    event.preventDefault();
    var username        = document.getElementById('registerUsername').value.trim();
    var countryCode     = document.getElementById('registerCountry').value;
    var phoneNumber     = document.getElementById('registerPhone').value.trim();
    var email           = document.getElementById('registerEmail').value.trim();
    var fullName        = document.getElementById('registerFullName').value.trim();
    var secretQuestion  = document.getElementById('registerSecretQuestion').value;
    var secretAnswer    = document.getElementById('registerSecretAnswer').value.trim();
    var password        = document.getElementById('registerPassword').value;
    var confirmPassword = document.getElementById('registerConfirmPassword').value;
    var errorDiv        = document.getElementById('registerError');

    if (!secretQuestion) {
        errorDiv.textContent = 'Veuillez choisir une question secrète';
        errorDiv.classList.add('show');
        return;
    }
    if (!secretAnswer) {
        errorDiv.textContent = 'Veuillez entrer une réponse secrète';
        errorDiv.classList.add('show');
        return;
    }
    if (password !== confirmPassword) {
        errorDiv.textContent = 'Les mots de passe ne correspondent pas';
        errorDiv.classList.add('show');
        return;
    }
    if (password.length < 6) {
        errorDiv.textContent = 'Le mot de passe doit contenir au moins 6 caractères';
        errorDiv.classList.add('show');
        return;
    }

    try {
        var resp = await fetch(API_URL + '/auth/register', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                username: username,
                phoneNumber: phoneNumber,
                countryCode: countryCode,
                email: email || null,
                fullName: fullName || null,
                secretQuestion: secretQuestion,
                secretAnswer: secretAnswer,
                password: password
            })
        });

        if (resp.ok) {
            var data = await resp.json();
            localStorage.setItem('token', data.token);
            localStorage.setItem('userId', data.userId);
            localStorage.setItem('username', data.username);
            localStorage.setItem('email', data.email || '');
            window.location.href = '/chat';
        } else {
            var msg = await resp.text();
            errorDiv.textContent = msg || "Erreur lors de l'inscription";
            errorDiv.classList.add('show');
        }
    } catch(e) {
        errorDiv.textContent = "Erreur de connexion au serveur";
        errorDiv.classList.add('show');
    }
}

// ===== RESET MOT DE PASSE : ÉTAPE 1 — Récupérer la question secrète =====
async function handleForgotStep1(event) {
    event.preventDefault();
    var username = document.getElementById('forgotUsername').value.trim();
    var errorDiv = document.getElementById('forgotStep1Error');
    errorDiv.classList.remove('show');

    var btn = event.target.querySelector('button[type="submit"]');
    btn.disabled = true;
    btn.textContent = 'Chargement...';

    try {
        var resp = await fetch(API_URL + '/auth/secret-question?username=' + encodeURIComponent(username));

        if (resp.ok) {
            var data = await resp.json();
            // Passer à l'étape 2 avec la question affichée
            forgotUsername = username;
            document.getElementById('displayedQuestion').textContent = data.question;
            hideAll();
            document.getElementById('forgotStep2').style.display = 'block';
            document.getElementById('forgotAnswer').focus();
        } else {
            var msg = await resp.text();
            errorDiv.textContent = msg || "Utilisateur introuvable";
            errorDiv.classList.add('show');
        }
    } catch(e) {
        errorDiv.textContent = 'Erreur de connexion au serveur';
        errorDiv.classList.add('show');
    } finally {
        btn.disabled = false;
        btn.textContent = 'Continuer →';
    }
}

// ===== RESET MOT DE PASSE : ÉTAPE 2 — Vérifier réponse + changer mdp =====
async function handleForgotStep2(event) {
    event.preventDefault();
    var answer          = document.getElementById('forgotAnswer').value.trim();
    var newPassword     = document.getElementById('forgotNewPassword').value;
    var confirmPassword = document.getElementById('forgotConfirmPassword').value;
    var errorDiv        = document.getElementById('forgotStep2Error');
    var successDiv      = document.getElementById('forgotStep2Success');

    errorDiv.classList.remove('show');
    successDiv.classList.remove('show');

    if (newPassword !== confirmPassword) {
        errorDiv.textContent = 'Les mots de passe ne correspondent pas';
        errorDiv.classList.add('show');
        return;
    }
    if (newPassword.length < 6) {
        errorDiv.textContent = 'Le mot de passe doit contenir au moins 6 caractères';
        errorDiv.classList.add('show');
        return;
    }

    var btn = event.target.querySelector('button[type="submit"]');
    btn.disabled = true;
    btn.textContent = 'Vérification...';

    try {
        var resp = await fetch(API_URL + '/auth/reset-password', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({
                username: forgotUsername,
                secretAnswer: answer,
                newPassword: newPassword,
                confirmPassword: confirmPassword
            })
        });

        if (resp.ok) {
            successDiv.textContent = '✓ Mot de passe réinitialisé ! Redirection vers la connexion...';
            successDiv.classList.add('show');
            // Vider tous les champs
            document.getElementById('forgotAnswer').value = '';
            document.getElementById('forgotNewPassword').value = '';
            document.getElementById('forgotConfirmPassword').value = '';
            forgotUsername = '';
            setTimeout(showLoginForm, 2200);
        } else {
            var msg = await resp.text();
            errorDiv.textContent = msg || 'Réponse incorrecte';
            errorDiv.classList.add('show');
        }
    } catch(e) {
        errorDiv.textContent = 'Erreur de connexion au serveur';
        errorDiv.classList.add('show');
    } finally {
        btn.disabled = false;
        btn.textContent = 'Réinitialiser le mot de passe';
    }
}
