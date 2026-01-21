# Plataforma Octronic - Versión Web

Aplicación web para la gestión de tareas, anuncios y comunicación interna de Octronic.

## 🚀 Características

- **Autenticación**: Login con Firebase Authentication
- **Anuncios**: Sistema de publicación de anuncios (solo admins)
- **Tareas**: Gestión de tareas con asignación de usuarios
- **Chat**: Sistema de mensajería en tiempo real
- **Perfil**: Visualización de información del usuario

## 📋 Requisitos

- Navegador web moderno (Chrome, Firefox, Edge, Safari)
- Servidor web local (Python, Node.js, o cualquier servidor HTTP)

## 🔧 Instalación

1. Clona este repositorio:
```bash
git clone https://github.com/slockmr/OctronicControlWeb.git
cd OctronicControlWeb
```

2. Inicia un servidor local:

**Opción 1 - Python:**
```bash
python -m http.server 8000
```

**Opción 2 - Node.js:**
```bash
npx http-server -p 8000
```

3. Abre tu navegador en `http://localhost:8000`

## 🔑 Credenciales de Prueba

Usa las credenciales configuradas en Firebase Authentication.

## 📁 Estructura del Proyecto

```
OctronicWeb/
├── index.html              # Página principal
├── css/
│   └── style.css          # Estilos de la aplicación
├── js/
│   ├── config.js          # Configuración de Firebase
│   ├── auth.js            # Manejo de autenticación
│   ├── navigation.js      # Navegación entre secciones
│   ├── announcements.js   # Gestión de anuncios
│   ├── tasks.js           # Gestión de tareas
│   ├── chat.js            # Sistema de chat
│   └── profile.js         # Perfil de usuario
└── Analisis App/          # Código fuente Android de referencia
```

## 🔥 Configuración de Firebase

El proyecto está configurado para usar el proyecto Firebase: `octroniccontrol`

**Servicios utilizados:**
- Firebase Authentication
- Cloud Firestore (para users, tasks, announcements, conversations)
- Realtime Database (para mensajes de chat)

## 📱 Compatibilidad con App Android

Esta versión web sincroniza datos en tiempo real con la aplicación Android móvil.

**Estructura de datos compatible:**

### Tareas (Firestore - colección `tasks`)
```javascript
{
  title: string,
  description: string,
  assignees: [uid],
  status: 'open' | 'done',
  createdAt: Timestamp,
  createdBy: uid,
  updatedAt: Timestamp,
  notes: []
}
```

### Anuncios (Firestore - colección `announcements`)
```javascript
{
  title: string,
  message: string,
  timestamp: Timestamp,
  createdBy: uid
}
```

### Chat (Realtime Database - nodo `Chats/{chatId}/mensajes`)
```javascript
{
  emisor: uid,
  mensaje: string,
  timestamp: number
}
```

## 👥 Roles de Usuario

- **Admin**: Puede crear anuncios y tareas, ver todas las tareas
- **Usuario**: Solo ve tareas asignadas y puede participar en chats

## 🛠️ Desarrollo

Para hacer cambios:

1. Modifica los archivos necesarios
2. Prueba en tu servidor local
3. Haz commit de los cambios:
```bash
git add .
git commit -m "Descripción de los cambios"
git push origin main
```

## 📝 Notas Técnicas

- Usa Firebase SDK v10.7.1 en modo compat
- Los timestamps en tareas usan `Timestamp.now()` (cliente) para `createdAt` y `serverTimestamp()` para `updatedAt`
- El sistema de chat usa Realtime Database para sincronización instantánea
- Las consultas de tareas filtran por `assignees` (array-contains) y `status`

## 🐛 Solución de Problemas

**Las tareas no aparecen en Android:**
- Verifica que los campos coincidan exactamente con la estructura Android
- Revisa la consola del navegador para logs de creación
- Confirma que el usuario está asignado correctamente

**Error de autenticación:**
- Verifica las credenciales en Firebase Console
- Asegúrate de que el dominio está autorizado en Firebase Authentication

## 📄 Licencia

Propiedad de Octronic - Todos los derechos reservados

## 👨‍💻 Autor

Desarrollado para Octronic Control
