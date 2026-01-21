// Manejo de autenticación
const authContainer = document.getElementById('auth-container');
const appContainer = document.getElementById('app-container');
const loginForm = document.getElementById('login-form');
const logoutBtn = document.getElementById('logout-btn');

// Login
loginForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const email = document.getElementById('email').value;
    const password = document.getElementById('password').value;

    try {
        await auth.signInWithEmailAndPassword(email, password);
    } catch (error) {
        console.error('Error de login:', error);
        alert('Error al iniciar sesión: ' + error.message);
    }
});

// Logout
logoutBtn.addEventListener('click', async () => {
    try {
        await auth.signOut();
    } catch (error) {
        console.error('Error al cerrar sesión:', error);
    }
});

// Observer de autenticación
auth.onAuthStateChanged(async (user) => {
    if (user) {
        currentUser = user;
        
        // Cargar datos del usuario desde Firestore
        try {
            const userDoc = await db.collection('users').doc(user.uid).get();
            if (userDoc.exists) {
                currentUserData = userDoc.data();
                console.log('Usuario logueado:', currentUserData);
            }
        } catch (error) {
            console.error('Error cargando datos del usuario:', error);
        }

        authContainer.style.display = 'none';
        appContainer.style.display = 'flex';
        
        // Cargar módulos
        loadAnnouncements();
        loadTasks();
        loadChats();
        initAdmin();
        loadProfile();
    } else {
        currentUser = null;
        currentUserData = null;
        authContainer.style.display = 'flex';
        appContainer.style.display = 'none';
    }
});
