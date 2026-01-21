package com.octronic.plataforma.data.repository;

import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.octronic.plataforma.data.model.Chat;
import com.octronic.plataforma.data.model.Message;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatRepository {
    private static final String TAG = "ChatRepository";
    private static ChatRepository instance;
    private final FirebaseFirestore db;

    private ChatRepository() {
        db = FirebaseFirestore.getInstance();
    }

    public static synchronized ChatRepository getInstance() {
        if (instance == null) instance = new ChatRepository();
        return instance;
    }

    // Deterministic chatId (uid1_uid2)
    public static String makeChatId(String uid1, String uid2) {
        if (uid1 == null || uid2 == null) return null;
        return uid1.compareTo(uid2) < 0 ? uid1 + "_" + uid2 : uid2 + "_" + uid1;
    }

    public void getOrCreateChat(String chatId, String uid1, String uid2, OperationCallback callback) {
        if (chatId == null) {
            if (callback != null) callback.onFailure("chatId null");
            return;
        }
        DocumentReference ref = db.collection("chats").document(chatId);
        ref.get().addOnSuccessListener(doc -> {
            if (doc != null && doc.exists()) {
                Log.i(TAG, "chat exists=" + chatId);
                if (callback != null) callback.onSuccess(chatId);
            } else {
                Map<String, Object> data = new HashMap<>();
                List<String> parts = new ArrayList<>();
                parts.add(uid1);
                parts.add(uid2);
                data.put("participants", parts);
                data.put("lastMessage", null);
                data.put("lastMessageAt", FieldValue.serverTimestamp());
                data.put("lastMessageSenderId", null);
                data.put("createdAt", FieldValue.serverTimestamp());
                ref.set(data).addOnSuccessListener(v -> {
                    Log.i(TAG, "chat created=" + chatId);
                    if (callback != null) callback.onSuccess(chatId);
                }).addOnFailureListener(e -> {
                    Log.w(TAG, "create chat failed: " + e.getMessage());
                    if (callback != null) callback.onFailure(e.getMessage());
                });
            }
        }).addOnFailureListener(e -> { if (callback != null) callback.onFailure(e.getMessage()); });
    }

    public void sendMessage(@NonNull String chatId, @NonNull Message message, OperationCallback callback) {
        if (chatId == null || message == null) { if (callback != null) callback.onFailure("null"); return; }
        Map<String, Object> m = new HashMap<>();
        m.put("senderId", message.senderId);
        m.put("receiverId", message.receiverId);
        m.put("text", message.text);
        m.put("type", message.type != null ? message.type : "text");
        m.put("createdAt", FieldValue.serverTimestamp());
        m.put("readAt", null);

        db.collection("chats").document(chatId).collection("messages").add(m)
                .addOnSuccessListener(docRef -> {
                    Log.i(TAG, "sent msg id=" + docRef.getId());
                    if (callback != null) callback.onSuccess(docRef.getId());
                    // update chat meta
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("lastMessage", message.text);
                    updates.put("lastMessageAt", FieldValue.serverTimestamp());
                    updates.put("lastMessageSenderId", message.senderId);
                    db.collection("chats").document(chatId).update(updates)
                            .addOnSuccessListener(a -> Log.i(TAG, "chat meta updated for " + chatId))
                            .addOnFailureListener(e -> Log.w(TAG, "update chat meta failed: " + e.getMessage()));
                })
                .addOnFailureListener(e -> { Log.w(TAG, "sendMessage failed: " + e.getMessage()); if (callback != null) callback.onFailure(e.getMessage()); });
    }

    // Listener for messages realtime (initially loads last 'limit' messages).
    // Return messages in chronological order (ASC) using limitToLast to grab the most recent 'limit' messages.
    public ListenerRegistration listenMessages(String chatId, int limit, com.google.firebase.firestore.EventListener<QuerySnapshot> listener) {
        if (chatId == null) return null;
        Query q = db.collection("chats").document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(limit);
        // Wrap listener to add diagnostics logging
        return q.addSnapshotListener((value, error) -> {
            if (error != null) {
                Log.w(TAG, "listenMessages error for chat=" + chatId + " : " + error.getMessage());
            } else if (value != null) {
                Log.d(TAG, "listenMessages snapshot for chat=" + chatId + " docs=" + value.size());
            } else {
                Log.d(TAG, "listenMessages snapshot null for chat=" + chatId);
            }
            listener.onEvent(value, error);
        });
    }

    // new: listen chats where user is participant
    public ListenerRegistration listenChatsForUser(String uid, com.google.firebase.firestore.EventListener<QuerySnapshot> listener) {
        if (uid == null) return null;
        Query q = db.collection("chats").whereArrayContains("participants", uid).orderBy("lastMessageAt", Query.Direction.DESCENDING);
        return q.addSnapshotListener(listener);
    }

    // mark messages as read where receiverId==currentUid and readAt==null
    public void markMessagesAsRead(String chatId, String currentUid) {
        if (chatId == null || currentUid == null) return;
        db.collection("chats").document(chatId).collection("messages")
                .whereEqualTo("receiverId", currentUid).whereEqualTo("readAt", null)
                .get().addOnSuccessListener(qs -> {
                    if (qs == null || qs.isEmpty()) return;
                    com.google.firebase.firestore.WriteBatch batch = db.batch();
                    for (DocumentSnapshot ds : qs.getDocuments()) {
                        batch.update(ds.getReference(), "readAt", FieldValue.serverTimestamp());
                    }
                    batch.commit().addOnSuccessListener(v -> Log.i(TAG, "marked read for uid=" + currentUid)).addOnFailureListener(e -> Log.w(TAG, "mark read failed: " + e.getMessage()));
                }).addOnFailureListener(e -> Log.w(TAG, "markMessagesAsRead query failed: " + e.getMessage()));
    }

    // pagination: load older messages before oldestSnapshot (inclusive/exclusive handled by calling code)
    public void loadMoreMessages(String chatId, DocumentSnapshot lastLoadedSnapshot, int limit, OnSuccessListener<QuerySnapshot> onSuccess, OnFailureListener onFailure) {
        if (chatId == null) { if (onFailure != null) onFailure.onFailure(new Exception("chatId null")); return; }
        // Use ASC ordering for chronological pages. We load the last 'limit' messages before the oldest loaded snapshot.
        Query baseAsc = db.collection("chats").document(chatId).collection("messages").orderBy("createdAt", Query.Direction.ASCENDING);
        Query q;
        if (lastLoadedSnapshot != null) {
            // load older messages: endBefore the oldest loaded snapshot, then limitToLast to get previous page in chronological order
            q = baseAsc.endBefore(lastLoadedSnapshot).limitToLast(limit);
        } else {
            q = baseAsc.limitToLast(limit);
        }
        q.get().addOnSuccessListener(onSuccess).addOnFailureListener(onFailure);
    }

    public interface OperationCallback { void onSuccess(String id); void onFailure(String error); }
}
