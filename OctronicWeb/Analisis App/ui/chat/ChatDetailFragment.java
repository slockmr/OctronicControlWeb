package com.octronic.plataforma.ui.chat;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Message;
import com.octronic.plataforma.data.repository.ChatRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;
import android.util.Log;
import android.widget.TextView;

public class ChatDetailFragment extends Fragment {

    private static final String ARG_CONV_ID = "conv_id";
    private static final String ARG_CONV_TITLE = "conv_title";

    private MessageAdapter adapter;
    private String chatId;
    private String myUid;
    private ListenerRegistration messagesListener;

    public static ChatDetailFragment newInstance(String convId, String title) {
        ChatDetailFragment f = new ChatDetailFragment();
        Bundle b = new Bundle();
        b.putString(ARG_CONV_ID, convId);
        b.putString(ARG_CONV_TITLE, title);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_chat_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            chatId = getArguments().getString(ARG_CONV_ID);
            if (chatId == null) chatId = getArguments().getString("chatId");
            String title = getArguments().getString(ARG_CONV_TITLE);
            if (title == null) title = getArguments().getString("title");
            androidx.appcompat.widget.Toolbar tb = view.findViewById(R.id.toolbar_chat);
            tb.setTitle(title != null ? title : "Chat");
        }

        RecyclerView rv = view.findViewById(R.id.rv_messages);
        adapter = new MessageAdapter();
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);
        rv.setClipToPadding(false);

        final View inputContainer = view.findViewById(R.id.input_container);
        // Asegurar que el input esté delante y tenga elevación
        inputContainer.bringToFront();
        inputContainer.setElevation(dpToPx(8));

        // Ajustar insets para que el input no quede tapado por navigation bar
        ViewCompat.setOnApplyWindowInsetsListener(view, (v, insets) -> {
            Insets sys = insets.getInsets(WindowInsetsCompat.Type.navigationBars());
            final int navBar = sys.bottom;
            inputContainer.setPadding(inputContainer.getPaddingLeft(), inputContainer.getPaddingTop(), inputContainer.getPaddingRight(), navBar);
            v.post(() -> recalcBottomPadding(rv, inputContainer));
            return insets;
        });

        final EditText et = view.findViewById(R.id.et_message);
        ImageButton btn = view.findViewById(R.id.btn_send);
        TextView tvEmpty = view.findViewById(R.id.tv_empty_messages);
        myUid = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;

        btn.setOnClickListener(v -> {
            String txt = et.getText().toString().trim();
            if (txt.isEmpty()) return;
            String sender = myUid != null ? myUid : "anon";
            // receiver must be inferred from chatId (two parts)
            String other = null;
            if (chatId != null && sender != null) {
                String[] parts = chatId.split("_");
                if (parts.length == 2) {
                    other = parts[0].equals(sender) ? parts[1] : parts[0];
                }
            }
            Message m = new Message(sender, other, txt);
            // optimistic add
            adapter.addOrUpdate(m);
            et.setText("");
            if (chatId != null) {
                Log.i("ChatDetailFragment", "Sending message to conv=" + chatId + " text=" + txt);
                ChatRepository.getInstance().sendMessage(chatId, m, new ChatRepository.OperationCallback() {
                    @Override public void onSuccess(String id) { Log.i("ChatDetailFragment","Message saved id="+id); }
                    @Override public void onFailure(String error) {
                        Log.w("ChatDetailFragment","Failed to send message: "+error);
                        // Debug toast removed; log remains
                    }
                });
            } else {
                Log.w("ChatDetailFragment", "Attempted to send message but chatId is null");
                // Removed user toast: conversacion no disponible
            }
        });

        // observe messages
        if (chatId != null) {
            attachMessagesListener();
        } else {
            tvEmpty.setVisibility(View.VISIBLE);
            tvEmpty.setText("Conversación no especificada");
            rv.setVisibility(View.GONE);
        }
    }

    private void attachMessagesListener() {
        if (chatId == null) return;
        // listen last 50 messages (repo returns desc => newest-first)
        messagesListener = ChatRepository.getInstance().listenMessages(chatId, 50, new EventListener<QuerySnapshot>() {
            @Override
            public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                if (error != null) { Log.w("ChatDetailFragment","listenMessages error: "+error.getMessage()); return; }
                if (value == null) return;

                // Convert docs (repository returns chronological ASC order: oldest->newest)
                List<DocumentSnapshot> docs = value.getDocuments();

                List<Message> full = new ArrayList<>();
                for (DocumentSnapshot ds : docs) {
                    Message m = ds.toObject(Message.class);
                    if (m == null) continue;
                    m.id = ds.getId();
                    if (m.createdAt == null) {
                        com.google.firebase.Timestamp ts = ds.getTimestamp("createdAt");
                        if (ts == null) ts = com.google.firebase.Timestamp.now();
                        m.createdAt = ts;
                    }
                    if (m.readAt == null) {
                        com.google.firebase.Timestamp r = ds.getTimestamp("readAt");
                        m.readAt = r;
                    }
                    full.add(m);
                }

                adapter.setItems(full);

                // scroll to bottom
                RecyclerView rv = requireView().findViewById(R.id.rv_messages);
                int last = adapter.getItemCount() - 1;
                if (last >= 0) rv.scrollToPosition(last);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // mark as read
        if (chatId != null && myUid != null) ChatRepository.getInstance().markMessagesAsRead(chatId, myUid);
    }

    @Override
    public void onPause() {
        super.onPause();
        if (messagesListener != null) { messagesListener.remove(); messagesListener = null; }
    }

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    private void recalcBottomPadding(RecyclerView rv, View inputContainer) {
        int bottomNavH = 0;
        try {
            View bottomNav = requireActivity().findViewById(R.id.bottom_nav);
            if (bottomNav != null) bottomNavH = bottomNav.getHeight();
        } catch (Exception ignored) {}
        int sysNav = 0;
        try {
            View root = requireActivity().findViewById(android.R.id.content);
            if (root != null) {
                WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(root);
                if (insets != null) sysNav = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            }
        } catch (Exception ignored) {}

        int totalBottom = Math.max(bottomNavH, sysNav);
        inputContainer.setPadding(inputContainer.getPaddingLeft(), inputContainer.getPaddingTop(), inputContainer.getPaddingRight(), totalBottom);
        int inputH = inputContainer.getHeight();
        int extra = dpToPx(8);
        rv.setPadding(rv.getPaddingLeft(), rv.getPaddingTop(), rv.getPaddingRight(), inputH + totalBottom + extra);
    }
}
