package com.octronic.plataforma.data.repository;

import android.util.Log;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.auth.FirebaseAuth;
import com.octronic.plataforma.data.model.Announcement;
import com.octronic.plataforma.data.model.Conversation;
import com.octronic.plataforma.data.model.Message;
import com.octronic.plataforma.data.model.Task;
import com.octronic.plataforma.data.model.User;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FirestoreRepository {
    private static final String TAG = "FirestoreRepository";
    private static FirestoreRepository instance;
    private final FirebaseFirestore db;

    private FirestoreRepository() {
        db = FirebaseFirestore.getInstance();
        try {
            // Enable offline persistence and set reasonable cache size
            com.google.firebase.firestore.FirebaseFirestoreSettings settings = new com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                    .setPersistenceEnabled(true)
                    .setCacheSizeBytes(com.google.firebase.firestore.FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                    .build();
            db.setFirestoreSettings(settings);
            Log.i(TAG, "Firestore persistence enabled");
        } catch (Exception e) {
            Log.w(TAG, "Could not enable persistence: " + e.getMessage());
        }
    }

    public static synchronized FirestoreRepository getInstance() {
        if (instance == null) instance = new FirestoreRepository();
        return instance;
    }

    public LiveData<User> getUser(String uid) {
        MutableLiveData<User> live = new MutableLiveData<>();
        db.collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User u = documentSnapshot.toObject(User.class);
                        live.postValue(u);
                    } else {
                        live.postValue(null);
                    }
                });
        return live;
    }

    public ListenerRegistration listenUser(String uid, com.google.firebase.firestore.EventListener<DocumentSnapshot> listener) {
        return db.collection("users").document(uid).addSnapshotListener(listener);
    }

    public void updateUserMeta(String uid, Map<String, Object> updates) {
        db.collection("users").document(uid).update(updates);
    }

    public void createUserDocument(String uid, User user) {
        Map<String, Object> data = new HashMap<>();
        data.put("uid", user.uid);
        data.put("name", user.name);
        data.put("email", user.email);
        data.put("role", user.role);
        data.put("departmentId", user.departmentId);
        data.put("active", user.active);
        db.collection("users").document(uid).set(data);
    }

    // Tasks
    public LiveData<List<Task>> getTasks() {
        MutableLiveData<List<Task>> live = new MutableLiveData<>();
        db.collection("tasks").orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) {
                        live.postValue(null);
                        return;
                    }
                    List<Task> list = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                            Task t = ds.toObject(Task.class);
                            if (t != null) {
                                // asignar id del documento para poder mapear y reconciliar
                                t.id = ds.getId();
                                list.add(t);
                            }
                        }
                    }
                    live.postValue(list);
                });
        return live;
    }

    // Devuelve solo tareas abiertas (status == "open") — usamos equality en vez de inequality para evitar restricciones
    public LiveData<List<Task>> getOpenTasks() {
        MutableLiveData<List<Task>> live = new MutableLiveData<>();
        db.collection("tasks").whereEqualTo("status", "open").orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) {
                        Log.w(TAG, "getOpenTasks listener error: " + e.getMessage());
                        live.postValue(null);
                        return;
                    }
                    List<Task> list = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                            Task t = ds.toObject(Task.class);
                            if (t != null) {
                                t.id = ds.getId();
                                list.add(t);
                            }
                        }
                    }
                    live.postValue(list);
                });
        return live;
    }

    // Devuelve tareas abiertas asignadas a uid (filtramos por status == 'open')
    public LiveData<List<Task>> getOpenTasksForUser(String uid) {
        MutableLiveData<List<Task>> live = new MutableLiveData<>();
        if (uid == null) { live.postValue(new ArrayList<>()); return live; }
        // Query only by assignee (avoid combined filters + orderBy which can require composite indexes)
        db.collection("tasks")
                .whereArrayContains("assignees", uid)
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) { Log.w(TAG, "getOpenTasksForUser listener error: " + e.getMessage()); live.postValue(null); return; }
                    List<Task> list = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                            Task t = ds.toObject(Task.class);
                            if (t != null) {
                                t.id = ds.getId();
                                // filter client-side for status == open
                                if (t.status == null || "open".equalsIgnoreCase(t.status)) {
                                    list.add(t);
                                }
                            }
                        }
                    }
                    // sort by createdAt desc on client to keep consistent ordering
                    list.sort((a, b) -> {
                        long ta = 0L, tb = 0L;
                        try { if (a.createdAt != null) ta = a.createdAt.toDate().getTime(); } catch (Exception ex) {}
                        try { if (b.createdAt != null) tb = b.createdAt.toDate().getTime(); } catch (Exception ex) {}
                        return Long.compare(tb, ta);
                    });
                    live.postValue(list);
                });
        return live;
    }

    public void createTask(Task task, OperationCallback callback) {
        // Log de diagnóstico: UID actual
        String currentUid = null;
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            currentUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        Log.i(TAG, "createTask called - currentUid=" + (currentUid != null ? currentUid : "<null>"));

        // Construir un mapa con campos explícitos para usar FieldValue.serverTimestamp()
        Map<String, Object> data = new HashMap<>();
        if (task.title != null) data.put("title", task.title);
        if (task.description != null) data.put("description", task.description);
        if (task.assignees != null) data.put("assignees", task.assignees);
        if (task.dueDate != null) data.put("dueDate", task.dueDate);
        if (task.priority != null) data.put("priority", task.priority);
        if (task.status != null) data.put("status", task.status);
        if (task.departmentId != null) data.put("departmentId", task.departmentId);
        if (task.notes != null) data.put("notes", task.notes);

        // Asegurar createdBy: si el cliente no lo puso, asignar el UID actual
        if (task.createdBy != null) data.put("createdBy", task.createdBy);
        else if (currentUid != null) data.put("createdBy", currentUid);

        // Timestamps del servidor o cliente
        if (task.createdAt != null) {
            data.put("createdAt", task.createdAt);
        } else {
            data.put("createdAt", FieldValue.serverTimestamp());
        }
        // updatedAt siempre server timestamp
        data.put("updatedAt", FieldValue.serverTimestamp());

        db.collection("tasks").add(data)
                .addOnSuccessListener(docRef -> {
                    Log.i(TAG, "createTask success - docId=" + docRef.getId());
                    if (callback != null) callback.onSuccess(docRef.getId());
                })
                .addOnFailureListener(ex -> {
                    Log.w(TAG, "createTask failed - error=" + (ex != null ? ex.getMessage() : "unknown"));
                    if (callback != null) callback.onFailure(ex != null ? ex.getMessage() : "Error desconocido");
                });
    }

    public void createTask(Task task) { createTask(task, null); }

    public void updateTask(String taskId, Map<String, Object> updates, OperationCallback callback) {
        if (taskId == null) {
            if (callback != null) callback.onFailure("taskId null");
            return;
        }
        db.collection("tasks").document(taskId).update(updates)
                .addOnSuccessListener(v -> { if (callback != null) callback.onSuccess(taskId); })
                .addOnFailureListener(ex -> { if (callback != null) callback.onFailure(ex.getMessage()); });
    }

    // Delete a task document (admin-only expected)
    public void deleteTask(String taskId, OperationCallback callback){
        if (taskId == null){ if (callback!=null) callback.onFailure("taskId null"); return; }
        db.collection("tasks").document(taskId).delete()
                .addOnSuccessListener(v -> { if (callback!=null) callback.onSuccess(taskId); })
                .addOnFailureListener(ex -> { if (callback!=null) callback.onFailure(ex!=null?ex.getMessage():"Error"); });
    }

    // Conversations
    public LiveData<List<Conversation>> getConversations() {
        MutableLiveData<List<Conversation>> live = new MutableLiveData<>();
        db.collection("conversations").orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) { live.postValue(null); return; }
                    List<Conversation> list = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                            Conversation c = ds.toObject(Conversation.class);
                            if (c != null) {
                                c.id = ds.getId();
                                list.add(c);
                            }
                        }
                    }
                    live.postValue(list);
                });
        return live;
    }

    // Obtener conversaciones donde participa uid
    public LiveData<List<Conversation>> getConversationsForUser(String uid) {
        MutableLiveData<List<Conversation>> live = new MutableLiveData<>();
        if (uid == null) { live.postValue(new ArrayList<>()); return live; }
        db.collection("conversations").whereArrayContains("participants", uid).orderBy("updatedAt", Query.Direction.DESCENDING)
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) { live.postValue(null); return; }
                    List<Conversation> list = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                            Conversation c = ds.toObject(Conversation.class);
                            if (c != null) {
                                c.id = ds.getId();
                                list.add(c);
                            }
                        }
                    }
                    live.postValue(list);
                });
        return live;
    }

    public void createConversation(Conversation conversation, OperationCallback callback) {
        // Build initial map to create the conversation in a single request (avoid subsequent update calls)
        Map<String, Object> data = new HashMap<>();
        if (conversation.title != null) data.put("title", conversation.title);
        if (conversation.participants != null) data.put("participants", conversation.participants);
        if (conversation.lastMessage != null) data.put("lastMessage", conversation.lastMessage);
        data.put("createdAt", FieldValue.serverTimestamp());
        data.put("updatedAt", FieldValue.serverTimestamp());

        // initialize unreadCounts and lastRead
        Map<String, Object> unread = new HashMap<>();
        Map<String, Object> lastRead = new HashMap<>();
        if (conversation.participants != null) {
            for (String p : conversation.participants) {
                if (p == null) continue;
                unread.put(p, 0);
                lastRead.put(p, FieldValue.serverTimestamp());
            }
        }
        data.put("unreadCounts", unread);
        data.put("lastRead", lastRead);

        db.collection("conversations").add(data)
                .addOnSuccessListener(docRef -> {
                    if (callback != null) callback.onSuccess(docRef.getId());
                })
                .addOnFailureListener(ex -> { if (callback != null) callback.onFailure(ex.getMessage()); });
    }

    public void createConversation(Conversation conversation) { createConversation(conversation, null); }

    public LiveData<List<Message>> getMessages(String conversationId) {
        MutableLiveData<List<Message>> live = new MutableLiveData<>();
        if (conversationId == null) {
            Log.w(TAG, "getMessages called with null conversationId");
            live.postValue(new ArrayList<>());
            return live;
        }
        db.collection("conversations").document(conversationId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) {
                        Log.w(TAG, "getMessages listener failed for conv=" + conversationId + ": " + e.getMessage());
                        live.postValue(new ArrayList<>());
                        return;
                    }
                    List<Message> list = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                            Message m = ds.toObject(Message.class);
                            if (m != null) {
                                // Ensure createdAt is set: prefer field, fallback to snapshot createTime
                                if (m.createdAt == null) {
                                    com.google.firebase.Timestamp ts = ds.getTimestamp("createdAt");
                                    if (ts == null) ts = com.google.firebase.Timestamp.now();
                                    m.createdAt = ts;
                                }
                                list.add(m);
                            }
                        }
                    }
                    live.postValue(list);
                });
        return live;
    }

    public void createMessage(String conversationId, Message message, OperationCallback callback) {
        if (conversationId == null) {
            Log.w(TAG, "createMessage called with null conversationId");
            if (callback != null) callback.onFailure("conversationId null");
            return;
        }
        // write message with server timestamp to avoid client clock issues
        Map<String, Object> msg = new HashMap<>();
        // Use field names consistent with Message.java (senderId/receiverId)
        msg.put("senderId", message.senderId);
        msg.put("receiverId", message.receiverId);
        msg.put("text", message.text);
        msg.put("createdAt", FieldValue.serverTimestamp());

        db.collection("conversations").document(conversationId).collection("messages").add(msg)
                .addOnSuccessListener(docRef -> {
                    Log.i(TAG, "message created in conv=" + conversationId + " id=" + docRef.getId());
                    if (callback != null) callback.onSuccess(docRef.getId());
                    // fetch saved doc to confirm server fields (createdAt) and log for diagnostics
                    docRef.get().addOnSuccessListener(savedDoc -> {
                        if (savedDoc != null && savedDoc.exists()) {
                            com.google.firebase.Timestamp ts = savedDoc.getTimestamp("createdAt");
                            Log.i(TAG, "saved message snapshot id=" + savedDoc.getId() + " text=" + savedDoc.getString("text") + " senderId=" + savedDoc.getString("senderId") + " createdAt(field)=" + ts);
                        } else {
                            Log.w(TAG, "created message doc but could not read it immediately: conv=" + conversationId);
                        }
                    }).addOnFailureListener(ex -> Log.w(TAG, "failed to fetch created message doc: " + (ex != null ? ex.getMessage() : "")));
                })
                .addOnFailureListener(ex -> {
                    Log.w(TAG, "createMessage failed: " + (ex != null ? ex.getMessage() : ""));
                    if (callback != null) callback.onFailure(ex != null ? ex.getMessage() : "unknown");
                });
        // actualizar lastMessage y updatedAt de la conversación
        Map<String, Object> updates = new HashMap<>();
        updates.put("lastMessage", message.text);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        db.collection("conversations").document(conversationId).update(updates)
                .addOnFailureListener(ex -> Log.w(TAG, "update conversation lastMessage failed: " + (ex != null ? ex.getMessage() : "")));
        // incrementar contador de mensajes no leídos para cada participante excepto el remitente
        db.collection("conversations").document(conversationId).get().addOnSuccessListener(doc -> {
            if (doc != null && doc.exists()) {
                List<String> participants = (List<String>) doc.get("participants");
                String sender = message.senderId;
                if (participants != null) {
                    Map<String, Object> inc = new HashMap<>();
                    for (String p : participants) {
                        if (p == null) continue;
                        if (p.equals(sender)) continue;
                        inc.put("unreadCounts." + p, FieldValue.increment(1));
                    }
                    if (!inc.isEmpty()) db.collection("conversations").document(conversationId).update(inc)
                            .addOnFailureListener(ex -> Log.w(TAG, "increment unreadCounts failed: " + (ex != null ? ex.getMessage() : "")));
                }
            } else {
                Log.w(TAG, "createMessage: conversation doc does not exist convId=" + conversationId);
            }
        }).addOnFailureListener(ex -> Log.w(TAG, "get conversation for increment failed: " + (ex != null ? ex.getMessage() : "")));
    }

    // backward-compatible convenience method
    public void createMessage(String conversationId, Message message) { createMessage(conversationId, message, null); }

    // Marcar conversación como leída por un usuario: resetear contador y actualizar lastRead
    public void setConversationRead(String conversationId, String uid) {
        if (conversationId == null || uid == null) return;
        Map<String, Object> updates = new HashMap<>();
        updates.put("unreadCounts." + uid, 0);
        updates.put("lastRead." + uid, com.google.firebase.firestore.FieldValue.serverTimestamp());
        db.collection("conversations").document(conversationId).update(updates);
    }

    // Announcements
    public LiveData<List<Announcement>> getAnnouncements() {
        MutableLiveData<List<Announcement>> live = new MutableLiveData<>();
        db.collection("announcements").orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((querySnapshot, e) -> {
                    if (e != null) { live.postValue(null); return; }
                    List<Announcement> list = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                            Announcement a = ds.toObject(Announcement.class);
                            if (a != null) {
                                // ensure id is set so UI actions (delete/mark read) have the document id
                                a.id = ds.getId();
                                list.add(a);
                            }
                        }
                    }
                    live.postValue(list);
                });
        return live;
    }

    // Obtener todos los usuarios
    public LiveData<List<User>> getAllUsers() {
        MutableLiveData<List<User>> live = new MutableLiveData<>();
        db.collection("users").addSnapshotListener((querySnapshot, e) -> {
            if (e != null) {
                Log.w(TAG, "getAllUsers listener failed: " + e.getMessage());
                live.postValue(null);
                return;
            }
            List<User> list = new ArrayList<>();
            if (querySnapshot != null) {
                for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                    User u = ds.toObject(User.class);
                    if (u == null) u = new User();
                    // asegurar uid y nombre legible
                    if (u.uid == null || u.uid.isEmpty()) u.uid = ds.getId();
                    if (u.name == null || u.name.isEmpty()) {
                        String email = ds.getString("email");
                        u.name = (email != null && !email.isEmpty()) ? email : ds.getId();
                    }
                    list.add(u);
                }
            }
            live.postValue(list);
        });
        return live;
    }

    public void createAnnouncement(Announcement announcement, OperationCallback callback) {
        db.collection("announcements").add(announcement)
                .addOnSuccessListener(docRef -> { if (callback != null) callback.onSuccess(docRef.getId()); })
                .addOnFailureListener(ex -> { if (callback != null) callback.onFailure(ex.getMessage()); });
    }

    public void createAnnouncement(Announcement announcement) { createAnnouncement(announcement, null); }

    // Delete announcement (admin-only expected)
    public void deleteAnnouncement(String announcementId, OperationCallback callback){
        if (announcementId == null){ if (callback!=null) callback.onFailure("announcementId null"); return; }
        db.collection("announcements").document(announcementId).delete()
                .addOnSuccessListener(v -> { if (callback!=null) callback.onSuccess(announcementId); })
                .addOnFailureListener(ex -> { if (callback!=null) callback.onFailure(ex!=null?ex.getMessage():"Error"); });
    }

    // Mark announcement as read by uid: add uid to readBy array
    public void markAnnouncementRead(String announcementId, String uid) {
        if (announcementId == null || uid == null) return;
        Map<String, Object> upd = new HashMap<>();
        upd.put("readBy", FieldValue.arrayUnion(uid));
        db.collection("announcements").document(announcementId).update(upd)
                .addOnSuccessListener(v -> Log.i(TAG, "marked announcement read: " + announcementId + " by " + uid))
                .addOnFailureListener(ex -> Log.w(TAG, "markAnnouncementRead failed: " + (ex != null ? ex.getMessage() : "")));
    }

    // Seed data for initial admin
    public void seedInitialData(String adminUid, String adminEmail) {
        // Crear 2 tareas
        Task t1 = new Task();
        t1.title = "Instalar sensores en planta A";
        t1.description = "Instalar sensores de temperatura y humedad en línea 3";
        t1.status = "open";
        t1.createdBy = adminUid;
        createTask(t1);

        Task t2 = new Task();
        t2.title = "Configurar sistema de alertas";
        t2.description = "Configurar notificaciones y thresholds";
        t2.status = "open";
        t2.createdBy = adminUid;
        createTask(t2);

        // Crear conversación
        List<String> parts = new ArrayList<>();
        parts.add(adminUid);
        Conversation c = new Conversation();
        c.title = "Soporte Planta A";
        c.participants = parts;
        c.lastMessage = "Mensaje de ejemplo";
        createConversation(c);

        // Crear anuncio
        Announcement a = new Announcement("Mantenimiento programado", "Mantenimiento en planta B el viernes 10:00", adminUid);
        createAnnouncement(a);
    }

    public void findConversationBetween(String uidA, String uidB, ConversationFindCallback callback) {
        if (uidA == null || uidB == null) { if (callback != null) callback.onNotFound(); return; }
        // Buscar conversaciones donde participa uidA y luego filtrar por uidB en cliente
        db.collection("conversations").whereArrayContains("participants", uidA).get()
                .addOnSuccessListener(querySnapshot -> {
                    if (querySnapshot == null || querySnapshot.isEmpty()) { if (callback != null) callback.onNotFound(); return; }
                    for (DocumentSnapshot ds : querySnapshot.getDocuments()) {
                        List<String> parts = (List<String>) ds.get("participants");
                        if (parts != null && parts.contains(uidB)) {
                            Conversation c = ds.toObject(Conversation.class);
                            if (c == null) c = new Conversation();
                            c.id = ds.getId();
                            if (callback != null) callback.onFound(ds.getId(), c);
                            return;
                        }
                    }
                    if (callback != null) callback.onNotFound();
                })
                .addOnFailureListener(ex -> {
                    if (callback != null) callback.onError(ex != null ? ex.getMessage() : "Error desconocido");
                });
    }

    // Guardar token FCM en documento de usuario
    public void saveUserFcmToken(String uid, String token) {
        if (uid == null || token == null) return;
        Map<String, Object> upd = new HashMap<>();
        upd.put("fcmToken", token);
        // Use update() to avoid creating a user document from the client (creation is admin-only by rules).
        db.collection("users").document(uid).update(upd)
                .addOnSuccessListener(v -> Log.i(TAG, "FCM token updated for " + uid))
                .addOnFailureListener(ex -> {
                    // Most likely the document does not exist or permission denied.
                    String msg = ex != null ? ex.getMessage() : "";
                    Log.w(TAG, "Failed to update FCM token for " + uid + ": " + msg);
                    // Do NOT attempt to create the document here because create is restricted to admins.
                    // Upstream: ensure user's document exists (created by admin or during registration) before saving token.
                });
    }

    public interface OperationCallback {
        void onSuccess(String docId);
        void onFailure(String error);
    }

    public interface ConversationFindCallback {
        void onFound(String docId, Conversation conversation);
        void onNotFound();
        void onError(String error);
    }
}
