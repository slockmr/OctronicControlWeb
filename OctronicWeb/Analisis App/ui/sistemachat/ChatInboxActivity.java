package com.octronic.plataforma.ui.sistemachat;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.octronic.plataforma.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ChatInboxActivity extends AppCompatActivity {
    RecyclerView rv;
    ChatInboxAdapter adapter;
    List<ChatItem> items = new ArrayList<>();
    DatabaseReference usersRef, chatsRef;
    String myUid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat_inbox);
        rv = findViewById(R.id.rv_inbox);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ChatInboxAdapter(items, this);
        rv.setAdapter(adapter);
        myUid = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        usersRef = FirebaseDatabase.getInstance().getReference("Users");
        chatsRef = FirebaseDatabase.getInstance().getReference("Chats");

        loadInbox();
    }

    private void loadInbox(){
        if (myUid == null) return;
        DatabaseReference myChats = usersRef.child(myUid).child("id_chats");
        myChats.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                items.clear();
                for (DataSnapshot ds : snapshot.getChildren()){
                    // cada child key es otherId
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
                        // If 'usuario' stored in id_chats is literally the otherId (uid) then treat it as not a display name.
                        String initialName = null;
                        if (username != null && !username.trim().isEmpty() && !username.equals(otherId)) initialName = username;
                        ChatItem it = new ChatItem(chatId, otherId, initialName != null ? initialName : "");
                        // if initialName is null/empty we will lookup profile fields (RTDB/Firestore) and update row
                        // add to list and fetch last message
                        items.add(it);
                        fetchLastMessageFor(it);

                        // always try to fetch profile Users/{otherId} and update the chat title if a nicer name exists
                        final ChatItem finalIt = it;
                        // only lookup if we don't already have a valid initialName
                        if (initialName == null || initialName.trim().isEmpty()){
                            usersRef.child(otherId).addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener(){
                                @Override public void onDataChange(@androidx.annotation.NonNull com.google.firebase.database.DataSnapshot dsUser){
                                    try{
                                        String candidate = null;
                                        if (dsUser.exists()){
                                            // prefer the RTDB 'usuario' field used in this project
                                            if (dsUser.child("usuario").exists()) candidate = dsUser.child("usuario").getValue(String.class);
                                            if (candidate==null && dsUser.child("name").exists()) candidate = dsUser.child("name").getValue(String.class);
                                            if (candidate==null && dsUser.child("nombre").exists()) candidate = dsUser.child("nombre").getValue(String.class);
                                            if (candidate==null && dsUser.child("displayName").exists()) candidate = dsUser.child("displayName").getValue(String.class);
                                            if (candidate==null && dsUser.child("username").exists()) candidate = dsUser.child("username").getValue(String.class);
                                        }
                                        if (candidate!=null && !candidate.trim().isEmpty() && !candidate.equals(finalIt.userName)){
                                            finalIt.userName = candidate;
                                            int idx = items.indexOf(finalIt);
                                            if (idx >= 0){ try{ adapter.notifyItemChanged(idx); }catch(Exception e){} }
                                            android.util.Log.i("ChatInboxActivity", "Profile lookup RTDB for otherId="+otherId+" candidate="+candidate);
                                        } else {
                                            // try Firestore users collection as fallback (create_admin.js writes 'name')
                                                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                                     .collection("users").document(otherId).get()
                                                     .addOnSuccessListener(doc -> {
                                                         try{
                                                             if (doc != null && doc.exists()){
                                                                 Object n = doc.get("name");
                                                                 String fn = n!=null? n.toString() : null;
                                                                 if (fn!=null && !fn.trim().isEmpty() && !fn.equals(finalIt.userName)){
                                                                     finalIt.userName = fn;
                                                                     int idx = items.indexOf(finalIt);
                                                                     if (idx >= 0){ try{ adapter.notifyItemChanged(idx); }catch(Exception e){} }
                                                                     android.util.Log.i("ChatInboxActivity", "Profile lookup Firestore for otherId="+otherId+" name="+fn);
                                                                     return;
                                                                 }
                                                             }
                                                         }catch(Exception ex){}
                                                         // still no candidate: set friendly fallback
                                                         if (finalIt.userName==null || finalIt.userName.trim().isEmpty()){
                                                             finalIt.userName = "Contacto";
                                                             int idx = items.indexOf(finalIt);
                                                             if (idx >= 0){ try{ adapter.notifyItemChanged(idx); }catch(Exception e){} }
                                                         }
                                                     }).addOnFailureListener(er->{
                                                         android.util.Log.w("ChatInboxActivity","Firestore lookup failed for " + otherId + ": " + er.getMessage());
                                                         if (finalIt.userName==null || finalIt.userName.trim().isEmpty()){
                                                             finalIt.userName = "Contacto";
                                                             int idx = items.indexOf(finalIt);
                                                             if (idx >= 0){ try{ adapter.notifyItemChanged(idx); }catch(Exception e){} }
                                                         }
                                                     });
                                        }
                                     }catch(Exception e){}
                                 }
                                 @Override public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error){}
                             });
                        }
                     }catch (Exception e){
                         Log.w("ChatInboxActivity","Error reading chat item: "+e.getMessage());
                     }
                 }
                adapter.notifyDataSetChanged();
                TextView tvEmpty = findViewById(R.id.tv_empty_inbox);
                if (items.isEmpty()){
                    tvEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText("No hay conversaciones");
                }else tvEmpty.setVisibility(View.GONE);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

            }
        });
    }

    private void fetchLastMessageFor(ChatItem it){
        if (it==null || it.chatId==null) return;
        // first try Chats/{chatId}/mensajes
        DatabaseReference refMens = chatsRef.child(it.chatId).child("mensajes");
        refMens.limitToLast(1).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()){
                    for (DataSnapshot mds: snapshot.getChildren()){
                        Mensajes m = mds.getValue(Mensajes.class);
                        if (m!=null){
                            it.lastMessage = m.getMensaje();
                            it.unreadCount = m.isVisto() ? 0 : 1; // simplificado
                            it.lastTime = formatTime(m.getTimestamp());
                            adapter.notifyDataSetChanged();
                        }
                    }
                }else{
                    // try Chats/{chatId} direct
                    DatabaseReference ref2 = chatsRef.child(it.chatId);
                    ref2.limitToLast(1).addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snap2) {
                            if (snap2.exists()){
                                for (DataSnapshot mds2: snap2.getChildren()){
                                    Mensajes m = mds2.getValue(Mensajes.class);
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
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

            }
        });
    }

    private String formatTime(long ts){
        if (ts<=0) return "";
        try{
            Date d = new Date(ts);
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault());
            return sdf.format(d);
        }catch (Exception e){
            return "";
        }
    }
}
