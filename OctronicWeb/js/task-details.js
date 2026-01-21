// Funcionalidad de detalles de tareas

// Abrir detalles de tarea
function openTaskDetail(task) {
    const isAdmin = currentUserData && currentUserData.role === 'admin';
    const canComplete = task.status === 'open';
    
    let notesHtml = '';
    if (task.notes && task.notes.length > 0) {
        notesHtml = '<div style="margin-top: 1rem;"><strong>Notas:</strong><ul style="margin: 0.5rem 0; padding-left: 1.5rem;">';
        task.notes.forEach(note => {
            notesHtml += `<li>${note}</li>`;
        });
        notesHtml += '</ul></div>';
    }
    
    const statusText = task.status === 'done' ? 'Completada' : 'Abierta';
    const statusColor = task.status === 'done' ? '#4caf50' : '#FF6B35';
    
    let date = '';
    if (task.createdAt) {
        try {
            if (task.createdAt.toDate) {
                date = task.createdAt.toDate().toLocaleDateString('es-ES');
            } else if (task.createdAt.seconds) {
                date = new Date(task.createdAt.seconds * 1000).toLocaleDateString('es-ES');
            }
        } catch (error) {}
    }
    
    let actionsHtml = '';
    if (isAdmin) {
        // Admin puede eliminar cualquier tarea
        actionsHtml = `
            <div style="margin-top: 1.5rem; display: flex; gap: 1rem; justify-content: space-between;">
                <button onclick="deleteTask('${task.id}')" style="padding: 0.75rem 1.5rem; background: #e74c3c; color: white; border: none; border-radius: 5px; cursor: pointer; font-weight: 600;">Eliminar Tarea</button>
                <button onclick="closeTaskDetail()" class="btn-secondary">Cerrar</button>
            </div>
        `;
    } else if (canComplete) {
        // Usuario normal puede marcar como completada si está abierta
        actionsHtml = `
            <div style="margin-top: 1.5rem; display: flex; gap: 1rem;">
                <button onclick="markTaskComplete('${task.id}')" class="btn-primary">Marcar como Completada</button>
                <button onclick="closeTaskDetail()" class="btn-secondary">Cerrar</button>
            </div>
        `;
    } else {
        // Solo cerrar
        actionsHtml = `
            <div style="margin-top: 1.5rem;">
                <button onclick="closeTaskDetail()" class="btn-secondary">Cerrar</button>
            </div>
        `;
    }
    
    const detailHtml = `
        <div style="padding: 1.5rem;">
            <h3 style="color: #2c3e50; margin-bottom: 1rem;">${task.title}</h3>
            <p style="color: #666; margin-bottom: 1rem;">${task.description || 'Sin descripción'}</p>
            <div style="display: flex; gap: 1rem; margin-bottom: 1rem;">
                <span style="background: ${statusColor}20; color: ${statusColor}; padding: 0.25rem 0.75rem; border-radius: 20px; font-size: 0.875rem; font-weight: bold;">${statusText}</span>
                <span style="color: #999; font-size: 0.875rem;">${date}</span>
            </div>
            ${notesHtml}
            ${actionsHtml}
        </div>
    `;
    
    // Crear modal simple
    const modal = document.createElement('div');
    modal.id = 'task-detail-modal';
    modal.style.cssText = 'position: fixed; top: 0; left: 0; width: 100%; height: 100%; background: rgba(0,0,0,0.5); display: flex; justify-content: center; align-items: center; z-index: 1000;';
    modal.innerHTML = `<div style="background: white; border-radius: 10px; max-width: 600px; width: 90%; max-height: 90vh; overflow-y: auto;">${detailHtml}</div>`;
    modal.onclick = (e) => { if (e.target === modal) closeTaskDetail(); };
    
    document.body.appendChild(modal);
}

function closeTaskDetail() {
    const modal = document.getElementById('task-detail-modal');
    if (modal) modal.remove();
}

async function markTaskComplete(taskId) {
    try {
        await db.collection('tasks').doc(taskId).update({
            status: 'done',
            updatedAt: firebase.firestore.Timestamp.now()
        });
        closeTaskDetail();
    } catch (error) {
        console.error('Error marcando tarea como completada:', error);
        alert('Error al actualizar la tarea: ' + error.message);
    }
}

async function deleteTask(taskId) {
    if (!confirm('¿Estás seguro de que quieres eliminar esta tarea? Esta acción no se puede deshacer.')) {
        return;
    }
    
    try {
        await db.collection('tasks').doc(taskId).delete();
        closeTaskDetail();
    } catch (error) {
        console.error('Error eliminando tarea:', error);
        alert('Error al eliminar la tarea: ' + error.message);
    }
}

// Cerrar modal de creación de tarea
document.getElementById('btn-cancel-task').addEventListener('click', () => {
    document.getElementById('task-modal').classList.remove('active');
});
