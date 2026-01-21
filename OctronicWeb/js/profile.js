// Manejo de perfil
const profileInfo = document.getElementById('profile-info');

function loadProfile() {
    if (!currentUser || !currentUserData) return;

    profileInfo.innerHTML = `
        <div class="profile-field">
            <label>Nombre</label>
            <span>${currentUserData.name || 'No disponible'}</span>
        </div>
        <div class="profile-field">
            <label>Email</label>
            <span>${currentUser.email}</span>
        </div>
        <div class="profile-field">
            <label>Rol</label>
            <span>${currentUserData.role === 'admin' ? 'Administrador' : 'Usuario'}</span>
        </div>
        <div class="profile-field">
            <label>UID</label>
            <span>${currentUser.uid}</span>
        </div>
    `;
}
