package com.octronic.plataforma.ui.chat;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.User;
import com.octronic.plataforma.data.repository.FirestoreRepository;
import com.octronic.plataforma.ui.sistemachat.ChatActivity;
import com.octronic.plataforma.ui.sistemachat.ChatInboxAdapter;
import com.octronic.plataforma.ui.sistemachat.ChatItem;

import java.util.ArrayList;
import java.util.List;

public class ChatFragment extends Fragment {

    private ChatInboxAdapter adapter;
    private List<ChatItem> items = new ArrayList<>();
    private DatabaseReference usersRef, chatsRef;
    private String myUid;
    private ValueEventListener myChatsListener;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_chat, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new ChatInboxAdapter(items, requireContext());
        RecyclerView rv = view.findViewById(R.id.rv_conversations);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        adapter.notifyDataSetChanged();

        view.findViewById(R.id.btn_new_conversation).setOnClickListener(v -> showCreateConversationDialog());

        // click handler: abrir ChatActivity
        rv.addOnItemTouchListener(new androidx.recyclerview.widget.RecyclerView.SimpleOnItemTouchListener());
        // Instead we set click in adapter (already implemented)

        myUid = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        usersRef = FirebaseDatabase.getInstance().getReference("Users");
        chatsRef = FirebaseDatabase.getInstance().getReference("Chats");

        attachMyChatsListener();
    }

    private void attachMyChatsListener(){
        if (myUid==null) return;
        if (myChatsListener!=null) usersRef.child(myUid).child("id_chats").removeEventListener(myChatsListener);
        myChatsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                items.clear();
                for (DataSnapshot ds : snapshot.getChildren()){
                    try{
                        String otherId = ds.getKey();
                        String chatId = null;
                        String username = null;
                        if (ds.child("chat").exists()) chatId = ds.child("chat").getValue(String.class);
                        if (ds.child("usuario").exists()) username = ds.child("usuario").getValue(String.class);

                        if (chatId==null){
                            Object c = ds.child("chat").getValue();
                            if (c!=null) chatId = c.toString();
                        }

                        if (chatId==null) continue;
                        // treat stored 'usuario' that equals otherId as not a display name
                        String initialName = null;
                        if (username != null && !username.trim().isEmpty() && !username.equals(otherId)) initialName = username;
                        ChatItem it = new ChatItem(chatId, otherId, initialName != null ? initialName : "");
                        items.add(it);
                        fetchLastMessageFor(it);
                        if (initialName == null || initialName.trim().isEmpty()) fillDisplayNameFor(it);
                    }catch (Exception e){
                        Log.w("ChatFragment","Error reading chat item: "+e.getMessage());
                    }
                }
                adapter.notifyDataSetChanged();
                if (items.isEmpty()){
                    // fallback: buscar por participants
                    attachChatsByParticipantListener();
                    queryUsersIdChatsForMe(); // <-- call fallback here
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.w("ChatFragment","myChatsListener cancelled: "+error.getMessage());
                attachChatsByParticipantListener();
            }
        };
        usersRef.child(myUid).child("id_chats").addValueEventListener(myChatsListener);
    }

    private ValueEventListener chatsByPartListener;
    private void attachChatsByParticipantListener(){
        // Evitar doble attach
        if (chatsByPartListener!=null) {
            try{ chatsRef.removeEventListener(chatsByPartListener); }catch(Exception e){}
        }
        Query q = chatsRef.orderByChild("participants/" + myUid).equalTo(true);
        chatsByPartListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                items.clear();
                for (DataSnapshot chatSnap: snapshot.getChildren()){
                    try{
                        String chatIdFound = chatSnap.getKey();
                        // derive other participant id
                        String other = null;
                        DataSnapshot parts = chatSnap.child("participants");
                        if (parts.exists()){
                            for (DataSnapshot p: parts.getChildren()){
                                String pid = p.getKey();
                                Boolean val = p.getValue(Boolean.class);
                                if (pid != null && val != null && val && !pid.equals(myUid)){
                                    other = pid; break;
                                }
                            }
                        }
                        ChatItem it = new ChatItem(chatIdFound, other, "");
                        items.add(it);
                        fetchLastMessageFor(it);
                        // fill display name from RTDB Users/{other}.usuario (preferred) or Firestore users/{other}.name
                        fillDisplayNameFor(it);
                     }catch(Exception e){
                         Log.w("ChatFragment","Error parsing chat node: "+e.getMessage());
                     }
                 }
                 adapter.notifyDataSetChanged();
             }

             @Override
             public void onCancelled(@NonNull DatabaseError error) {
                 Log.w("ChatFragment","queryChatsByParticipant cancelled: "+error.getMessage());
             }
         };
         q.addValueEventListener(chatsByPartListener);
     }

    // Lookup display name for a ChatItem and update the adapter row when found
    private void fillDisplayNameFor(final com.octronic.plataforma.ui.sistemachat.ChatItem item){
        if (item==null || item.otherId==null) return;
        final int idx = items.indexOf(item);
        // RTDB lookup preferred: Users/{uid}.usuario
        DatabaseReference userRef = FirebaseDatabase.getInstance().getReference("Users").child(item.otherId);
        userRef.addListenerForSingleValueEvent(new ValueEventListener(){
            @Override public void onDataChange(@NonNull DataSnapshot ds){
                try{
                    String candidate = null;
                    if (ds.exists()){
                        // prefer the 'usuario' field specifically
                        if (ds.child("usuario").exists()) candidate = ds.child("usuario").getValue(String.class);
                        if (candidate==null && ds.child("displayName").exists()) candidate = ds.child("displayName").getValue(String.class);
                        if (candidate==null && ds.child("nombre").exists()) candidate = ds.child("nombre").getValue(String.class);
                        if (candidate==null && ds.child("name").exists()) candidate = ds.child("name").getValue(String.class);
                    }
                    if (candidate!=null && !candidate.trim().isEmpty()){
                        item.userName = candidate;
                        if (idx>=0) adapter.notifyItemChanged(idx);
                        return;
                    }
                }catch(Exception e){ Log.w("ChatFragment","fillDisplayName RTDB error: "+e.getMessage()); }
                // Firestore fallback (collection 'users' created by admin script stores 'name')
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection("users").document(item.otherId).get()
                        .addOnSuccessListener(doc->{
                            try{
                                if (doc!=null && doc.exists()){
                                    Object n = doc.get("name");
                                    String fn = n!=null? n.toString() : null;
                                    if (fn!=null && !fn.trim().isEmpty()){
                                        item.userName = fn;
                                        if (idx>=0) adapter.notifyItemChanged(idx);
                                        return;
                                    }
                                }
                            }catch(Exception ex){ Log.w("ChatFragment","fillDisplayName Firestore parse error: "+ex.getMessage()); }
                            // final fallback: keep empty (adapter hides title) or set 'Contacto'
                            if (item.userName==null || item.userName.trim().isEmpty()){
                                item.userName = ""; // empty -> adapter will hide
                                if (idx>=0) adapter.notifyItemChanged(idx);
                            }
                        }).addOnFailureListener(er->{
                            Log.w("ChatFragment","Firestore lookup failed for " + item.otherId + ": " + er.getMessage());
                        });
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { Log.w("ChatFragment","RTDB lookup cancelled: "+error.getMessage()); }
        });
    }

     private void fetchLastMessageFor(ChatItem it){
        if (it==null || it.chatId==null) return;
        DatabaseReference refMens = chatsRef.child(it.chatId).child("mensajes");
        refMens.limitToLast(1).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()){
                    for (DataSnapshot mds: snapshot.getChildren()){
                        com.octronic.plataforma.ui.sistemachat.Mensajes m = mds.getValue(com.octronic.plataforma.ui.sistemachat.Mensajes.class);
                        if (m!=null){
                            it.lastMessage = m.getMensaje();
                            it.unreadCount = m.isVisto() ? 0 : 1;
                            it.lastTime = formatTime(m.getTimestamp());
                            adapter.notifyDataSetChanged();
                        }
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

            }
        });
    }

    private String formatTime(long ts){
        if (ts<=0) return "";
        try{
            java.util.Date d = new java.util.Date(ts);
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault());
            return sdf.format(d);
        }catch (Exception e){
            return "";
        }
    }

    private void showCreateConversationDialog() {
        final String myUidLocal = myUid;
        if (myUidLocal == null) return;
        final androidx.lifecycle.LiveData<List<User>> live = FirestoreRepository.getInstance().getAllUsers();
        final androidx.lifecycle.Observer<List<User>> obs = new androidx.lifecycle.Observer<List<User>>() {
            @Override
            public void onChanged(List<User> users) {
                live.removeObserver(this);
                if (users == null) return;
                List<String> names = new ArrayList<>();
                List<String> uids = new ArrayList<>();
                for (User u : users) {
                    if (u == null) continue;
                    if (myUidLocal != null && myUidLocal.equals(u.uid)) continue;
                    names.add(u.name != null ? u.name : u.email != null ? u.email : u.uid);
                    uids.add(u.uid);
                }
                if (names.isEmpty()) return;
                android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(requireContext());
                b.setTitle("Iniciar chat con...");
                ListView lv = new ListView(requireContext());
                ArrayAdapter<String> arr = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names);
                lv.setAdapter(arr);
                b.setView(lv);
                android.app.AlertDialog d = b.create();
                lv.setOnItemClickListener((parent, view, position, id) -> {
                    String selectedUid = uids.get(position);
                    if (selectedUid == null) return;
                    // generar chatId y abrir ChatActivity
                    String chatId = com.octronic.plataforma.data.repository.ChatRepository.makeChatId(myUidLocal, selectedUid);
                    Intent i = new Intent(requireContext(), ChatActivity.class);
                    i.putExtra("chatId", chatId);
                    i.putExtra("otherId", selectedUid);
                    i.putExtra("otherName", names.get(position));
                    startActivity(i);
                    d.dismiss();
                });
                d.show();
            }
        };
        live.observe(getViewLifecycleOwner(), obs);
    }

    private void queryUsersIdChatsForMe(){
        DatabaseReference usersRoot = FirebaseDatabase.getInstance().getReference("Users");
        usersRoot.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                boolean found=false;
                for (DataSnapshot userSnap: snapshot.getChildren()){
                    String uid = userSnap.getKey();
                    if (uid==null) continue;
                    if (uid.equals(myUid)) continue;
                    DataSnapshot idChats = userSnap.child("id_chats");
                    if (idChats.exists() && idChats.child(myUid).exists()){
                        // other user has an entry for me
                        DataSnapshot chatRef = idChats.child(myUid);
                        String chatId = null;
                        if (chatRef.child("chat").exists()) chatId = chatRef.child("chat").getValue(String.class);
                        if (chatId==null) continue;
                        ChatItem it = new ChatItem(chatId, uid, "");
                        items.add(it);
                        fetchLastMessageFor(it);
                        fillDisplayNameFor(it);
                         found = true;
                    }
                }
                if (found) adapter.notifyDataSetChanged();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.w("ChatFragment","queryUsersIdChatsForMe cancelled: "+error.getMessage());
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (myChatsListener!=null && myUid!=null) try{ usersRef.child(myUid).child("id_chats").removeEventListener(myChatsListener); }catch(Exception e){}
        if (chatsByPartListener!=null) try{ chatsRef.removeEventListener(chatsByPartListener); }catch(Exception e){}
    }
}
