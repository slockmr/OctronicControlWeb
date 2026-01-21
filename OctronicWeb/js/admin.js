// Módulo de administración
const createUserForm = document.getElementById('create-user-form');
const navAdmin = document.getElementById('nav-admin');

// Mostrar menú de admin solo para administradores
function initAdmin() {
    if (currentUserData && currentUserData.role === 'admin') {
        navAdmin.style.display = 'block';
    } else {
        navAdmin.style.display = 'none';
    }
}

// Crear usuario (solo admin)
if (createUserForm) {
    createUserForm.addEventListener('submit', async (e) => {
        e.preventDefault();
        
        if (!currentUserData || currentUserData.role !== 'admin') {
            alert('No tienes permisos para crear usuarios');
            return;
        }
        
        const email = document.getElementById('user-email').value.trim();
        const password = document.getElementById('user-password').value;
        const name = document.getElementById('user-name').value.trim();
        const role = document.getElementById('user-role').value;
        
        if (!email || !password || !name || !role) {
            alert('Por favor completa todos los campos');
            return;
        }
        
        if (password.length < 6) {
            alert('La contraseña debe tener al menos 6 caracteres');
            return;
        }
        
        try {
            // Crear usuario en Authentication
            const response = await fetch(`https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${firebaseConfig.apiKey}`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    email: email,
                    password: password,
                    returnSecureToken: true
                })
            });
            
            const data = await response.json();
            
            if (data.error) {
                throw new Error(data.error.message);
            }
            
            const newUserId = data.localId;
            
            // Crear documento en Firestore
            await db.collection('users').doc(newUserId).set({
                uid: newUserId,
                email: email,
                name: name,
                role: role,
                active: true,
                fcmToken: "",
                createdAt: firebase.firestore.FieldValue.serverTimestamp()
            });
            
            alert('Usuario creado exitosamente');
            createUserForm.reset();
            
        } catch (error) {
            console.error('Error creando usuario:', error);
            let errorMessage = 'Error al crear el usuario';
            
            if (error.message.includes('EMAIL_EXISTS')) {
                errorMessage = 'Este email ya está registrado';
            } else if (error.message.includes('WEAK_PASSWORD')) {
                errorMessage = 'La contraseña es muy débil';
            } else if (error.message.includes('INVALID_EMAIL')) {
                errorMessage = 'Email inválido';
            }
            
            alert(errorMessage);
        }
    });
}
