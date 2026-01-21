package com.octronic.plataforma.ui.chat;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.EditText;
import android.widget.ImageButton;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Message;
import com.octronic.plataforma.data.repository.ChatRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChatActivity extends AppCompatActivity {
    private static final String TAG = "ChatActivity";
    private RecyclerView rv;
    private MessageAdapter adapter;
    private EditText et;
    private ImageButton btn;
    private String chatId;
    private String otherUid;
    private ListenerRegistration messagesListener;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        rv = findViewById(R.id.rv_messages);
        et = findViewById(R.id.et_message);
        btn = findViewById(R.id.btn_send);
        adapter = new MessageAdapter();
        rv.setLayoutManager(new LinearLayoutManager(this));
        rv.setAdapter(adapter);

        // extras: chatId or participants
        chatId = getIntent().getStringExtra("chatId");
        String uid1 = getIntent().getStringExtra("uid1");
        String uid2 = getIntent().getStringExtra("uid2");
        String title = getIntent().getStringExtra("title");
        if (!TextUtils.isEmpty(title)) {
            if (getSupportActionBar() != null) getSupportActionBar().setTitle(title);
        }
        if (chatId == null && uid1 != null && uid2 != null) {
            chatId = ChatRepository.makeChatId(uid1, uid2);
        }
        // infer otherUid
        String me = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (uid1 != null && uid2 != null) {
            otherUid = uid1.equals(me) ? uid2 : uid1;
        }

        btn.setOnClickListener(v -> {
            String text = et.getText().toString().trim();
            if (text.isEmpty()) return;
            Message m = new Message(me, otherUid, text);
            // assign temporary clientId for optimistic UI mapping
            m.clientId = "tmp_" + System.currentTimeMillis();
            adapter.addMessage(m); // optimistic add
            int pos = adapter.getItemCount() - 1;
            if (pos >= 0) rv.scrollToPosition(pos);
            et.setText("");
            ChatRepository.getInstance().getOrCreateChat(chatId, me, otherUid, new ChatRepository.OperationCallback() {
                @Override public void onSuccess(String id) {
                    ChatRepository.getInstance().sendMessage(chatId, m, new ChatRepository.OperationCallback() {
                        @Override public void onSuccess(String serverId) {
                            Log.i(TAG, "message sent id=" + serverId);
                            // map optimistic clientId to server id in adapter
                            adapter.mapClientIdToServerId(m.clientId, serverId);
                            m.clientId = null; m.id = serverId;
                        }
                        @Override public void onFailure(String error) { Log.w(TAG, "send fail: " + error); }
                    });
                }
                @Override public void onFailure(String error) { Log.w(TAG, "could not get/create chat: " + error); }
            });
        });

        loadInitialMessages();
    }

    private void loadInitialMessages() {
        if (chatId == null) return;

        // First, do a one-time fetch to populate UI in case listener arrives slowly or createdAt is null
        ChatRepository.getInstance().loadMoreMessages(chatId, null, 30, new OnSuccessListener<com.google.firebase.firestore.QuerySnapshot>() {
            @Override
            public void onSuccess(com.google.firebase.firestore.QuerySnapshot queryDocumentSnapshots) {
                if (queryDocumentSnapshots == null) return;
                List<Message> list = new ArrayList<>();
                for (DocumentSnapshot ds : queryDocumentSnapshots.getDocuments()) {
                    Message m = ds.toObject(Message.class);
                    if (m == null) continue;
                    if (m.id == null) m.id = ds.getId();
                    if (m.createdAt == null) {
                        com.google.firebase.Timestamp ts = ds.getTimestamp("createdAt");
                        if (ts == null) ts = com.google.firebase.Timestamp.now();
                        m.createdAt = ts;
                    }
                    list.add(m);
                }
                // ensure ascending order by createdAt
                Collections.sort(list, (a,b) -> {
                    if (a.createdAt == null && b.createdAt == null) return 0;
                    if (a.createdAt == null) return -1;
                    if (b.createdAt == null) return 1;
                    return a.createdAt.compareTo(b.createdAt);
                });
                adapter.setItems(list);
                if (adapter.getItemCount() > 0) rv.scrollToPosition(adapter.getItemCount()-1);
            }
        }, new OnFailureListener() {
            @Override
            public void onFailure(@NonNull Exception e) {
                Log.w(TAG, "initial load failed: " + e.getMessage());
            }
        });

        // Attach realtime listener for updates
        messagesListener = ChatRepository.getInstance().listenMessages(chatId, 30, (value, error) -> {
            if (error != null) {
                Log.w(TAG, "listenMessages error: " + error.getMessage());
                return;
            }
            if (value == null) return;

            // Repository now returns chronological ASC order (oldest -> newest). Process directly.
            for (DocumentSnapshot ds : value.getDocuments()) {
                Message m = ds.toObject(Message.class);
                if (m == null) continue;
                if (m.id == null) m.id = ds.getId();
                if (m.createdAt == null) {
                    com.google.firebase.Timestamp ts = ds.getTimestamp("createdAt");
                    if (ts == null) ts = com.google.firebase.Timestamp.now();
                    m.createdAt = ts;
                }
                // upsert into adapter
                adapter.addOrUpdate(m);
            }

            // scroll to bottom
            if (adapter.getItemCount() > 0) rv.scrollToPosition(adapter.getItemCount()-1);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // mark read
        String me = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (chatId != null && me != null) {
            ChatRepository.getInstance().markMessagesAsRead(chatId, me);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (messagesListener != null) messagesListener.remove();
    }
}
