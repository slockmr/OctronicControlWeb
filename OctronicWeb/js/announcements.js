// Manejo de anuncios
const announcementsList = document.getElementById('announcements-list');
const btnNewAnnouncement = document.getElementById('btn-new-announcement');
const announcementModal = document.getElementById('announcement-modal');
const announcementForm = document.getElementById('announcement-form');

function loadAnnouncements() {
    // Verificar si es admin
    if (currentUserData && currentUserData.role === 'admin') {
        btnNewAnnouncement.style.display = 'block';
    }

    // Escuchar cambios en anuncios
    db.collection('announcements')
        .orderBy('timestamp', 'desc')
        .onSnapshot((snapshot) => {
            announcementsList.innerHTML = '';
            
            if (snapshot.empty) {
                announcementsList.innerHTML = '<div class="empty-state"><h3>No hay anuncios</h3><p>Los anuncios aparecerán aquí</p></div>';
                return;
            }

            snapshot.forEach(doc => {
                const announcement = {...doc.data(), id: doc.id};
                const div = document.createElement('div');
                div.className = 'announcement-card';
                div.style.cursor = 'pointer';
                div.onclick = () => openAnnouncementDetail(announcement);
                
                const date = announcement.timestamp ? announcement.timestamp.toDate().toLocaleDateString('es-ES') : '';
                
                div.innerHTML = `
                    <h3>${announcement.title || 'Sin título'}</h3>
                    <p>${announcement.message || ''}</p>
                    <div class="meta">Publicado el ${date}</div>
                `;
                
                announcementsList.appendChild(div);
            });
        }, (error) => {
            console.error('Error cargando anuncios:', error);
            announcementsList.innerHTML = '<div class="empty-state"><h3>Error</h3><p>No se pudieron cargar los anuncios</p></div>';
        });
}

// Crear nuevo anuncio
btnNewAnnouncement.addEventListener('click', () => {
    announcementModal.classList.add('active');
    announcementForm.reset();
});

announcementForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    
    const title = document.getElementById('announcement-title').value;
    const message = document.getElementById('announcement-message').value;
    
    try {
        await db.collection('announcements').add({
            title: title,
            message: message,
            timestamp: firebase.firestore.FieldValue.serverTimestamp(),
            createdBy: currentUser.uid
        });
        
        announcementModal.classList.remove('active');
        announcementForm.reset();
    } catch (error) {
        console.error('Error creando anuncio:', error);
        alert('Error al crear el anuncio');
    }
});

// Cerrar modal de anuncio
document.getElementById('btn-cancel-announcement').addEventListener('click', () => {
    announcementModal.classList.remove('active');
});

// Abrir detalles de anuncio
function openAnnouncementDetail(announcement) {
    const isAdmin = currentUserData && currentUserData.role === 'admin';
    
    let date = '';
    if (announcement.timestamp) {
        try {
            if (announcement.timestamp.toDate) {
                date = announcement.timestamp.toDate().toLocaleDateString('es-ES', { 
                    year: 'numeric', 
                    month: 'long', 
                    day: 'numeric',
                    hour: '2-digit',
                    minute: '2-digit'
                });
            }
        } catch (error) {}
    }
    
    const actionsHtml = isAdmin ? `
        <div style="margin-top: 1.5rem; display: flex; gap: 1rem; justify-content: space-between;">
            <button onclick="deleteAnnouncement('${announcement.id}')" style="padding: 0.75rem 1.5rem; background: #e74c3c; color: white; border: none; border-radius: 5px; cursor: pointer; font-weight: 600;">Eliminar Anuncio</button>
            <button onclick="closeAnnouncementDetail()" class="btn-primary">Cerrar</button>
        </div>
    ` : `
        <div style="margin-top: 1.5rem;">
            <button onclick="closeAnnouncementDetail()" class="btn-primary">Cerrar</button>
        </div>
    `;
    
    const detailHtml = `
        <div style="padding: 1.5rem;">
            <h3 style="color: #2c3e50; margin-bottom: 1rem;">${announcement.title}</h3>
            <div style="color: #999; font-size: 0.875rem; margin-bottom: 1.5rem;">
                Publicado el ${date}
            </div>
            <p style="color: #666; line-height: 1.6; white-space: pre-wrap;">${announcement.message || 'Sin contenido'}</p>
            ${actionsHtml}
        </div>
    `;
    
    const modal = document.createElement('div');
    modal.id = 'announcement-detail-modal';
    modal.style.cssText = 'position: fixed; top: 0; left: 0; width: 100%; height: 100%; background: rgba(0,0,0,0.5); display: flex; justify-content: center; align-items: center; z-index: 1000;';
    modal.innerHTML = `<div style="background: white; border-radius: 10px; max-width: 700px; width: 90%; max-height: 90vh; overflow-y: auto;">${detailHtml}</div>`;
    modal.onclick = (e) => { if (e.target === modal) closeAnnouncementDetail(); };
    
    document.body.appendChild(modal);
}

function closeAnnouncementDetail() {
    const modal = document.getElementById('announcement-detail-modal');
    if (modal) modal.remove();
}

async function deleteAnnouncement(announcementId) {
    if (!confirm('¿Estás seguro de que quieres eliminar este anuncio? Esta acción no se puede deshacer.')) {
        return;
    }
    
    try {
        await db.collection('announcements').doc(announcementId).delete();
        closeAnnouncementDetail();
    } catch (error) {
        console.error('Error eliminando anuncio:', error);
        alert('Error al eliminar el anuncio: ' + error.message);
    }
}
