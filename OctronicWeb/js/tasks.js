// Manejo de tareas
const tasksList = document.getElementById('tasks-list');
const btnNewTask = document.getElementById('btn-new-task');
const taskModal = document.getElementById('task-modal');
const taskForm = document.getElementById('task-form');
let allUsers = [];

function loadTasks() {
    // Verificar si es admin
    if (currentUserData && currentUserData.role === 'admin') {
        btnNewTask.style.display = 'block';
        loadUsersForTasks();
    }

    // Query según el rol - EXACTO como Android FirestoreRepository
    let query;
    if (currentUserData && currentUserData.role === 'admin') {
        // Admin ve todas las tareas ordenadas por fecha
        query = db.collection('tasks').orderBy('createdAt', 'desc');
    } else {
        // Usuario normal: SOLO whereArrayContains - SIN orderBy ni where status
        // Igual que getOpenTasksForUser() en Android
        query = db.collection('tasks')
            .where('assignees', 'array-contains', currentUser.uid);
    }

    // Escuchar cambios
    query.onSnapshot((snapshot) => {
        tasksList.innerHTML = '';
        
        if (snapshot.empty) {
            tasksList.innerHTML = '<div class="empty-state"><h3>No hay tareas</h3><p>Las tareas aparecerán aquí</p></div>';
            return;
        }

        // Filtrar y ordenar en el cliente - EXACTO como Android
        let tasks = [];
        snapshot.forEach(doc => {
            const task = {...doc.data(), id: doc.id};
            // Si es admin, mostrar todas; si es usuario, solo las 'open'
            if (currentUserData && currentUserData.role === 'admin') {
                tasks.push(task);
            } else if (!task.status || task.status === 'open') {
                // Filtrar status == open en el cliente (igual que Android)
                tasks.push(task);
            }
        });

        if (tasks.length === 0) {
            tasksList.innerHTML = '<div class="empty-state"><h3>No hay tareas</h3><p>Las tareas aparecerán aquí</p></div>';
            return;
        }

        // Ordenar por createdAt descendente en el cliente (usuarios normales)
        if (currentUserData && currentUserData.role !== 'admin') {
            tasks.sort((a, b) => {
                let timeA = 0, timeB = 0;
                try {
                    if (a.createdAt) {
                        if (a.createdAt.toDate) timeA = a.createdAt.toDate().getTime();
                        else if (a.createdAt.seconds) timeA = a.createdAt.seconds * 1000;
                    }
                } catch (e) {}
                try {
                    if (b.createdAt) {
                        if (b.createdAt.toDate) timeB = b.createdAt.toDate().getTime();
                        else if (b.createdAt.seconds) timeB = b.createdAt.seconds * 1000;
                    }
                } catch (e) {}
                return timeB - timeA; // Descendente
            });
        }

        tasks.forEach(task => {
            const div = document.createElement('div');
            div.className = 'task-card';
            if (task.status === 'done') {
                div.classList.add('completed');
            }
            
            // Hacer la tarea clickeable
            div.style.cursor = 'pointer';
            div.onclick = () => openTaskDetail(task);
            
            // Manejar timestamp de Firestore de forma segura
            let date = '';
            if (task.createdAt) {
                try {
                    // Si es un Timestamp de Firestore, tiene método toDate()
                    if (task.createdAt.toDate) {
                        date = task.createdAt.toDate().toLocaleDateString('es-ES');
                    } else if (task.createdAt.seconds) {
                        // Si es un objeto con seconds (formato de Firestore)
                        date = new Date(task.createdAt.seconds * 1000).toLocaleDateString('es-ES');
                    }
                } catch (error) {
                    console.error('Error formateando fecha:', error);
                }
            }
            
            const statusClass = task.status === 'done' ? 'done' : 'open';
            const statusText = task.status === 'done' ? 'Completada' : 'Abierta';
            
            div.innerHTML = `
                <h3>${task.title || 'Sin título'}</h3>
                <p>${task.description || ''}</p>
                <div class="task-meta">
                    <span class="task-status ${statusClass}">${statusText}</span>
                    <span>${date}</span>
                </div>
            `;
            
            tasksList.appendChild(div);
        });
    }, (error) => {
        console.error('Error cargando tareas:', error);
        tasksList.innerHTML = '<div class="empty-state"><h3>Error</h3><p>No se pudieron cargar las tareas</p></div>';
    });
}

// Cargar usuarios para el selector
async function loadUsersForTasks() {
    try {
        const snapshot = await db.collection('users').get();
        allUsers = [];
        snapshot.forEach(doc => {
            allUsers.push(doc.data());
        });
        
        // Actualizar selector en el modal
        const select = document.getElementById('task-assigned-to');
        select.innerHTML = '';
        allUsers.forEach(user => {
            const option = document.createElement('option');
            option.value = user.uid;
            option.textContent = user.name || user.email;
            select.appendChild(option);
        });
    } catch (error) {
        console.error('Error cargando usuarios:', error);
    }
}

// Crear nueva tarea
document.getElementById('btn-new-task').addEventListener('click', () => {
    document.getElementById('task-modal').classList.add('active');
    document.getElementById('task-modal-title').textContent = 'Nueva Tarea';
    document.getElementById('task-form').reset();
});

document.getElementById('task-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    
    const title = document.getElementById('task-title').value.trim();
    const description = document.getElementById('task-description').value.trim();
    const assignedTo = document.getElementById('task-assigned-to').value;
    const priority = document.getElementById('task-priority').value;
    
    if (!title || !assignedTo) {
        alert('Por favor completa los campos requeridos');
        return;
    }
    
    try {
        // Estructura EXACTA igual que TasksFragment.java + FirestoreRepository.java
        const taskData = {
            title: title,
            description: description,
            assignees: [assignedTo],
            status: 'open',
            createdAt: firebase.firestore.Timestamp.now(), // Timestamp del cliente como Android
            createdBy: currentUser.uid, // FirestoreRepository agrega esto si no existe
            updatedAt: firebase.firestore.Timestamp.now(), // Mismo timestamp - NO serverTimestamp
            notes: [] // Array vacío
            // NO incluir dueDate, priority, departmentId si son null (Android no los envía)
        };
        
        console.log('=== CREANDO TAREA EN FIRESTORE ===');
        console.log('Estructura de la tarea:', taskData);
        console.log('Usuario asignado:', assignedTo);
        console.log('Usuario creador:', currentUser.uid);
        
        const docRef = await db.collection('tasks').add(taskData);
        console.log('✓ Tarea creada exitosamente en Firestore');
        console.log('✓ ID del documento:', docRef.id);
        
        // Verificar que se guardó correctamente
        const savedTask = await docRef.get();
        console.log('✓ Tarea verificada en Firestore:', savedTask.data());
        console.log('✓ Campos guardados:', Object.keys(savedTask.data()));
        
        // Verificación final: leer directamente desde Firestore
        setTimeout(async () => {
            const verifyDoc = await db.collection('tasks').doc(docRef.id).get();
            if (verifyDoc.exists) {
                console.log('✓✓ CONFIRMADO: La tarea existe en Firestore');
                console.log('✓✓ Datos completos:', JSON.stringify(verifyDoc.data(), null, 2));
            } else {
                console.error('✗✗ ERROR: La tarea NO existe en Firestore');
            }
        }, 1000);
        
        taskModal.classList.remove('active');
        taskForm.reset();
    } catch (error) {
        console.error('Error creando tarea:', error);
        alert('Error al crear la tarea: ' + error.message);
    }
});
