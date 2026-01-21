// Manejo de chat
const chatList = document.getElementById('chat-list');
const chatEmpty = document.getElementById('chat-empty');
const chatActive = document.getElementById('chat-active');
const chatTitle = document.getElementById('chat-title');
const messagesContainer = document.getElementById('messages-container');
const messageForm = document.getElementById('message-form');
const messageInput = document.getElementById('message-input');

let currentChatId = null;
let messagesListener = null;

function loadChats() {
    if (!currentUser) return;

    // Cargar lista de chats desde Realtime Database
    const chatsRef = rtdb.ref('Chats');
    
    chatsRef.on('value', (snapshot) => {
        chatList.innerHTML = '';
        const chats = snapshot.val();
        
        if (!chats) {
            chatList.innerHTML = '<div style="padding: 1rem; text-align: center; color: #999;">No hay conversaciones</div>';
            return;
        }

        // Filtrar solo los chats donde el usuario actual es participante
        const myChats = Object.keys(chats).filter(chatId => {
            const chat = chats[chatId];
            // Verificar si el usuario está en participants
            return chat.participants && chat.participants[currentUser.uid] === true;
        });

        if (myChats.length === 0) {
            chatList.innerHTML = '<div style="padding: 1rem; text-align: center; color: #999;">No hay conversaciones</div>';
            return;
        }

        // Cargar nombres de usuarios para los chats
        myChats.forEach(async (chatId) => {
            const chat = chats[chatId];
            const div = document.createElement('div');
            div.className = 'chat-item';
            div.dataset.chatId = chatId;
            
            // Buscar el otro participante del chat (no el usuario actual)
            let displayName = `Chat ${chatId}`;
            
            if (chat.participants) {
                const participantIds = Object.keys(chat.participants);
                // Encontrar el participante que NO es el usuario actual
                const otherUserId = participantIds.find(uid => uid !== currentUser.uid);
                
                if (otherUserId) {
                    try {
                        const userDoc = await db.collection('users').doc(otherUserId).get();
                        if (userDoc.exists) {
                            const userData = userDoc.data();
                            displayName = userData.name || userData.email || otherUserId;
                        }
                    } catch (error) {
                        console.error('Error obteniendo nombre de usuario:', error);
                    }
                }
            }
            
            // Obtener último mensaje del meta o de mensajes
            let lastMessage = '';
            if (chat.meta && chat.meta.lastMessage) {
                lastMessage = chat.meta.lastMessage;
            } else if (chat.mensajes) {
                const mensajes = Object.values(chat.mensajes);
                if (mensajes.length > 0) {
                    const ultimo = mensajes[mensajes.length - 1];
                    lastMessage = ultimo.mensaje || '';
                }
            }
            
            // Truncar mensaje si es muy largo
            if (lastMessage.length > 40) {
                lastMessage = lastMessage.substring(0, 40) + '...';
            }
            
            div.innerHTML = `
                <div class="chat-item-name">${displayName}</div>
                <div class="chat-item-preview">${lastMessage || 'Sin mensajes'}</div>
            `;
            div.onclick = () => openChat(chatId, displayName);
            chatList.appendChild(div);
        });
    });
}

function openChat(chatId, chatName) {
    currentChatId = chatId;
    chatEmpty.style.display = 'none';
    chatActive.style.display = 'flex';
    chatTitle.textContent = chatName || 'Chat';
    
    // Remover clase active de todos los chats
    document.querySelectorAll('.chat-item').forEach(item => {
        item.classList.remove('active');
    });
    
    // Agregar clase active al chat seleccionado
    const selectedChat = document.querySelector(`[data-chat-id="${chatId}"]`);
    if (selectedChat) {
        selectedChat.classList.add('active');
    }

    // Remover listener anterior si existe
    if (messagesListener) {
        messagesListener.off();
    }

    // Escuchar mensajes
    const messagesRef = rtdb.ref(`Chats/${chatId}/mensajes`);
    messagesListener = messagesRef;

    messagesRef.on('value', async (snapshot) => {
        messagesContainer.innerHTML = '';
        const messages = snapshot.val();

        if (!messages) {
            messagesContainer.innerHTML = '<div style="text-align: center; color: #999; padding: 2rem;">No hay mensajes</div>';
            return;
        }

        // Obtener usuarios para mostrar nombres
        const usersCache = {};
        
        for (const messageId of Object.keys(messages)) {
            const msg = messages[messageId];
            const div = document.createElement('div');
            
            // El campo puede ser 'emisor' o 'usuario' según la estructura
            const senderId = msg.usuario || msg.emisor;
            const isSent = senderId === currentUser.uid;
            
            div.className = isSent ? 'message sent' : 'message received';
            
            const time = msg.timestamp ? new Date(msg.timestamp).toLocaleTimeString('es-ES', { hour: '2-digit', minute: '2-digit' }) : '';
            
            // Obtener nombre del emisor si no es el usuario actual
            let senderName = '';
            if (!isSent && senderId) {
                if (!usersCache[senderId]) {
                    try {
                        const userDoc = await db.collection('users').doc(senderId).get();
                        if (userDoc.exists) {
                            const userData = userDoc.data();
                            usersCache[senderId] = userData.name || userData.email || 'Usuario';
                        } else {
                            usersCache[senderId] = 'Usuario';
                        }
                    } catch (error) {
                        usersCache[senderId] = 'Usuario';
                    }
                }
                senderName = usersCache[senderId];
            }
            
            div.innerHTML = `
                ${!isSent && senderName ? `<div class="message-sender">${senderName}</div>` : ''}
                <div class="message-text">${msg.mensaje || ''}</div>
                <div class="message-time">${time}</div>
            `;
            
            messagesContainer.appendChild(div);
        }

        // Scroll al final
        setTimeout(() => {
            messagesContainer.scrollTop = messagesContainer.scrollHeight;
        }, 100);
    });

    // Marcar items activos
    document.querySelectorAll('.chat-item').forEach(item => {
        item.classList.remove('active');
        if (item.textContent === chatName) {
            item.classList.add('active');
        }
    });
}

// Enviar mensaje
messageForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    
    if (!currentChatId || !messageInput.value.trim()) return;

    const message = messageInput.value.trim();
    
    try {
        const messagesRef = rtdb.ref(`Chats/${currentChatId}/mensajes`);
        await messagesRef.push({
            usuario: currentUser.uid,
            mensaje: message,
            timestamp: firebase.database.ServerValue.TIMESTAMP,
            visto: false
        });
        
        messageInput.value = '';
    } catch (error) {
        console.error('Error enviando mensaje:', error);
        alert('Error al enviar el mensaje');
    }
});
