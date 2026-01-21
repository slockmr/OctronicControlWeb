package com.octronic.plataforma.ui.sistemachat;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ServerValue;

import com.octronic.plataforma.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatActivity extends AppCompatActivity {
    RecyclerView rv;
    MensajesAdapter adapter;
    List<Mensajes> lista = new ArrayList<>();
    // set de keys de mensajes ya procesadas para evitar duplicados en UI
    java.util.Set<String> messageKeys = new java.util.HashSet<>();
    // mapa de mensajes por key para reconstruir la lista ordenada de forma fiable
    java.util.Map<String, Mensajes> messagesMap = new java.util.LinkedHashMap<>();
    EditText editMensaje;
    ImageButton btnEnviar;
    String chatId, otherId;
    DatabaseReference chatsRef;
    DatabaseReference usersRef;
    DatabaseReference messageRef; // referencia donde están los mensajes: Chats/{chatId}/mensajes (o messages)
    ChildEventListener messagesListener;
    FirebaseUser fuser;
    boolean initializing = false;

    private static final String TAG = "ChatActivityRTDB";
    private String chosenTimestampField = "timestamp"; // campo a usar para orden

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        Toolbar tb = findViewById(R.id.toolbar_chat);
        rv = findViewById(R.id.rv_messages);
        rv.setLayoutManager(new LinearLayoutManager(this));
        // adapter se inicializará más abajo, después de obtener otherId desde el Intent

        editMensaje = findViewById(R.id.et_message);
        btnEnviar = findViewById(R.id.btn_send);

        fuser = FirebaseAuth.getInstance().getCurrentUser();
        String debugUid = (fuser!=null?fuser.getUid():"null");
        Log.i(TAG, "Current Firebase UID=" + debugUid);
        // toast de debug eliminado

        chatId = getIntent().getStringExtra("chatId");
        otherId = getIntent().getStringExtra("otherId");
        String otherName = getIntent().getStringExtra("otherName");
        if (tb != null) tb.setTitle(otherName != null ? otherName : "Chat");

        // Ahora que tenemos otherId, crear el adapter con el otherId correcto
        adapter = new MensajesAdapter(lista, this, otherId);
        rv.setAdapter(adapter);

        chatsRef = FirebaseDatabase.getInstance().getReference("Chats");
        usersRef = FirebaseDatabase.getInstance().getReference("Users");

        btnEnviar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMessage();
            }
        });

        ensureChatAndLoad();
    }

    // parsea mensajes desde snapshots con nombres de campo variables
    private Mensajes parseMessageFromSnapshot(DataSnapshot mds){
        if (mds==null) return null;
        // intentos con nombres comunes
        String text = null;
        String sender = null;
        Long ts = null;
        Boolean visto = null;

        if (mds.child("mensaje").exists()) text = mds.child("mensaje").getValue(String.class);
        if (text==null && mds.child("message").exists()) text = mds.child("message").getValue(String.class);
        if (text==null && mds.child("text").exists()) text = mds.child("text").getValue(String.class);

        if (mds.child("usuario").exists()) sender = mds.child("usuario").getValue(String.class);
        if (sender==null && mds.child("senderId").exists()) sender = mds.child("senderId").getValue(String.class);
        if (sender==null && mds.child("user").exists()) sender = mds.child("user").getValue(String.class);

        if (mds.child("timestamp").exists()) ts = mds.child("timestamp").getValue(Long.class);
        if (ts==null && mds.child("createdAt").exists()){
            Object o = mds.child("createdAt").getValue();
            if (o instanceof Long) ts = (Long)o;
            else if (o instanceof Double) ts = ((Double)o).longValue();
            else if (o instanceof Map) {
                // server timestamp map case -> ignore
            }
        }
        if (ts==null){
            // try to parse a numeric string
            try{ String s = mds.child("timestamp").getValue(String.class); if (s!=null) ts = Long.parseLong(s); }catch(Exception e){}
        }

        if (mds.child("visto").exists()) visto = mds.child("visto").getValue(Boolean.class);
        if (visto==null) visto = false;

        // as fallback, if direct value is String (legacy), map it
        if (text==null){
            Object v = mds.getValue();
            if (v instanceof String) text = (String)v;
        }

        if (text==null && sender==null && ts==null) return null;

        Mensajes msg = new Mensajes();
        msg.setMensaje(text!=null?text:"" );
        msg.setUsuario(sender!=null?sender:"unknown");
        msg.setTimestamp(ts!=null?ts:System.currentTimeMillis());
        msg.setVisto(visto!=null?visto:false);
        // si el snapshot tiene key, asignarla al objeto (necesario para orden estable)
        try{ String k = mds.getKey(); if (k!=null) msg.setKey(k); }catch(Exception e){}

        // DEBUG: log parsed values
        try{
            String debugSender = msg.getUsuario();
            String debugMyUid = FirebaseAuth.getInstance().getCurrentUser()!=null?FirebaseAuth.getInstance().getCurrentUser().getUid():"null";
            android.util.Log.i(TAG, "parseMessage: mensaje='"+msg.getMensaje()+"' usuario='"+debugSender+"' myUid='"+debugMyUid+"'");
        }catch(Exception e){ }

        // marcar si es propio comparando con el usuario autenticado
        try{
            String myUid = FirebaseAuth.getInstance().getCurrentUser()!=null?FirebaseAuth.getInstance().getCurrentUser().getUid():null;
            if (myUid!=null && sender!=null && (myUid.equals(sender) || sender.contains(myUid))){
                msg.setPropio(true);
            }else{
                msg.setPropio(false);
            }
        }catch(Exception e){ msg.setPropio(false); }

        // Si conocemos el otherId del chat (participante), usarlo para una decisión más fiable
        try{
            if (otherId!=null && msg.getUsuario()!=null){
                // si el mensaje viene del otro participante -> no es propio
                if (otherId.equals(msg.getUsuario())) msg.setPropio(false);
                // si el mensaje viene de mi uid -> es propio
                else{
                    String myUid2 = FirebaseAuth.getInstance().getCurrentUser()!=null?FirebaseAuth.getInstance().getCurrentUser().getUid():null;
                    if (myUid2!=null && myUid2.equals(msg.getUsuario())) msg.setPropio(true);
                }
            }
        }catch(Exception e){ /* ignore */ }

        return msg;
    }

    private void ensureChatAndLoad(){
        if (chatId == null || chatId.isEmpty()){
            try{
                String myUid = fuser!=null?fuser.getUid():null;
                if (myUid!=null && otherId!=null && !otherId.isEmpty()){
                    try{ chatId = com.octronic.plataforma.data.repository.ChatRepository.makeChatId(myUid, otherId); }
                    catch(Exception e){ chatId = chatsRef.push().getKey(); }
                }else{ chatId = chatsRef.push().getKey(); }
            }catch(Exception e){ chatId = chatsRef.push().getKey(); }
        }

        DatabaseReference candidate1 = chatsRef.child(chatId).child("mensajes");
        DatabaseReference candidate2 = chatsRef.child(chatId).child("messages");
        DatabaseReference candidate3 = chatsRef.child(chatId);

        probeCandidate(candidate1, new ProbeCallback(){
            @Override public void onFound(DatabaseReference ref, String timestampField){ selectMessageRef(ref,timestampField); }
            @Override public void onNotFound(){ probeCandidate(candidate2, new ProbeCallback(){
                @Override public void onFound(DatabaseReference ref, String timestampField){ selectMessageRef(ref,timestampField); }
                @Override public void onNotFound(){ probeCandidate(candidate3, new ProbeCallback(){
                    @Override public void onFound(DatabaseReference ref, String timestampField){ selectMessageRef(ref,timestampField); }
                    @Override public void onNotFound(){ selectMessageRef(candidate1, "timestamp"); }
                }); }
            }); }
        });
    }

    interface ProbeCallback { void onFound(DatabaseReference ref, String timestampField); void onNotFound(); }

    private void probeCandidate(DatabaseReference ref, ProbeCallback cb){
        ref.addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener(){
            @Override public void onDataChange(@NonNull DataSnapshot snapshot){
                if (snapshot.exists() && snapshot.hasChildren()){
                    for (DataSnapshot c: snapshot.getChildren()){
                        if (c==null) continue;
                        if (c.child("mensaje").exists() || c.child("message").exists() || c.child("text").exists()){
                            if (c.child("timestamp").exists()) { cb.onFound(ref, "timestamp"); return; }
                            else if (c.child("createdAt").exists()) { cb.onFound(ref, "createdAt"); return; }
                            else { cb.onFound(ref, "timestamp"); return; }
                        }
                        Object val = c.getValue();
                        if (val!=null){ cb.onFound(ref, "timestamp"); return; }
                    }
                }
                cb.onNotFound();
            }
            @Override public void onCancelled(@NonNull DatabaseError error){ cb.onNotFound(); }
        });
    }

    private void selectMessageRef(DatabaseReference ref, String timestampField){
        messageRef = ref;
        chosenTimestampField = (timestampField!=null && !timestampField.isEmpty())?timestampField:"timestamp";
        Log.i(TAG, "Selected messageRef=" + messageRef.toString() + " timestampField="+chosenTimestampField);
        // debug toast removed

        lista.clear();
        messageKeys.clear();
        Query q;
        try{ q = messageRef.orderByChild(chosenTimestampField); }catch(Exception e){ q = messageRef.orderByKey(); }
        initializing = true;
        q.addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener(){
            @Override public void onDataChange(@NonNull DataSnapshot snapAll){
                int loaded = 0;
                StringBuilder raw = new StringBuilder();
                // llenar el mapa con los mensajes leídos
                messagesMap.clear();
                for (DataSnapshot mds : snapAll.getChildren()){
                    String key = mds.getKey();
                    Mensajes m = parseMessageFromSnapshot(mds);
                    if (m!=null && key!=null){
                        messagesMap.put(key,m);
                        messageKeys.add(key);
                        loaded++;
                    }
                    // include parsed info in raw debug output
                    Mensajes parsed = parseMessageFromSnapshot(mds);
                    raw.append(mds.getKey()).append(": ").append(mds.getValue()).append(" | parsed: ");
                    if (parsed!=null){ raw.append("mensaje=").append(parsed.getMensaje()).append(", usuario=").append(parsed.getUsuario()).append(", ts=").append(parsed.getTimestamp()).append(", key=").append(parsed.getKey()).append(", propio=").append(parsed.isPropio()); }
                    raw.append("\n");
                }
                // reconstruir lista ordenada desde el mapa
                lista.clear();
                lista.addAll(messagesMap.values());
                try{
                    java.util.Collections.sort(lista, new java.util.Comparator<Mensajes>(){
                        @Override public int compare(Mensajes a, Mensajes b){
                            long t1 = a!=null? a.getTimestamp():0L;
                            long t2 = b!=null? b.getTimestamp():0L;
                            if (t1 < t2) return -1;
                            if (t1 > t2) return 1;
                            String k1 = a!=null? a.getKey():null;
                            String k2 = b!=null? b.getKey():null;
                            if (k1==null && k2==null) return 0;
                            if (k1==null) return -1;
                            if (k2==null) return 1;
                            return k1.compareTo(k2);
                        }
                    });
                    // DEBUG: log the ordered timestamps and keys
                    try{
                        StringBuilder orderDbg = new StringBuilder();
                        for (int i=0;i<lista.size();i++){
                            Mensajes mm = lista.get(i);
                            orderDbg.append(i).append(" -> ts=").append(mm.getTimestamp()).append(" key=").append(mm.getKey()).append(" msg=").append(mm.getMensaje()).append("\n");
                        }
                        android.util.Log.i(TAG, "Ordered messages:\n" + orderDbg.toString());
                    }catch(Exception ee){ }
                }catch(Exception e){ }
                adapter.notifyDataSetChanged();
                Log.i(TAG, "selectMessageRef: loaded messages count=" + loaded);
                // debug toast removed
                if (!lista.isEmpty()) rv.scrollToPosition(lista.size()-1);
                // ensure views visible
                try{ if (rv!=null) rv.setVisibility(View.VISIBLE); if (editMensaje!=null) editMensaje.setVisibility(View.VISIBLE); if (btnEnviar!=null) btnEnviar.setVisibility(View.VISIBLE);}catch(Exception e){}

                // DEBUG dialog removed - raw snapshot logging disabled in production
                initializing = false;
                attachRealtimeListener();
            }
            @Override public void onCancelled(@NonNull DatabaseError error){ initializing=false; attachRealtimeListener(); }
        });
    }

    private void sendMessage(){
        String txt = editMensaje.getText().toString().trim();
        if (txt.isEmpty()) return;
        String uid = fuser != null ? fuser.getUid() : "anon";
        long now = System.currentTimeMillis();
        Mensajes m = new Mensajes(uid, txt, now, false);

        if (messageRef == null){ messageRef = chatsRef.child(chatId).child("mensajes"); }
        DatabaseReference pushRef = messageRef.push();
        final String pushKey = pushRef.getKey();
        // mark key immediately to avoid duplicate when childAdded fires
        if (pushKey!=null) messageKeys.add(pushKey);
        // asignar la key al objeto local para mantener consistencia
        if (pushKey!=null) m.setKey(pushKey);
        // usar ServerValue.TIMESTAMP para que el servidor ponga el timestamp definitivo
        Map<String,Object> payload = new HashMap<>();
        payload.put("mensaje", txt);
        payload.put("usuario", uid);
        payload.put("visto", false);
        payload.put("timestamp", ServerValue.TIMESTAMP);
        // actualizar mapa local con timestamp provisional (now)
        if (pushKey!=null) messagesMap.put(pushKey, m);
        // reconstruir la lista y notificar
        lista.clear(); lista.addAll(messagesMap.values());
        java.util.Collections.sort(lista, new java.util.Comparator<Mensajes>(){
            @Override public int compare(Mensajes a, Mensajes b){ long t1=a!=null?a.getTimestamp():0; long t2=b!=null?b.getTimestamp():0; if (t1<t2) return -1; if (t1>t2) return 1; String k1=a!=null?a.getKey():null; String k2=b!=null?b.getKey():null; if (k1==null && k2==null) return 0; if (k1==null) return -1; if (k2==null) return 1; return k1.compareTo(k2); }
        });
        adapter.notifyDataSetChanged();
        pushRef.setValue(payload)
             .addOnSuccessListener(new OnSuccessListener<Void>() {
                 @Override
                 public void onSuccess(Void unused) {
                     Log.i(TAG, "Message saved to " + pushRef.toString());
                    // dejamos la entrada local ya añadida (timestamp provisional). Cuando el servidor escriba el timestamp
                    // llegará un onChildChanged con la key y actualizaremos la entrada para reordenarla.
                     editMensaje.setText("");
                     try{
                             final String myUid = fuser!=null?fuser.getUid():null;
                             // resolve both display names (my and other) and then write metadata
                             resolveDisplayName(myUid, new NameCallback(){ @Override public void onName(String myResolved){
                                resolveDisplayName(otherId, new NameCallback(){ @Override public void onName(String otherResolved){
                                    String myNameToWrite = (myResolved!=null && !myResolved.trim().isEmpty())? myResolved : (myUid!=null?myUid:"");
                                    String otherNameToWrite = (otherResolved!=null && !otherResolved.trim().isEmpty())? otherResolved : "";
                                    try{
                                        Map<String,Object> mine = new HashMap<>(); mine.put("chat", chatId); mine.put("usuario", otherNameToWrite);
                                        if (myUid!=null) usersRef.child(myUid).child("id_chats").child(otherId).updateChildren(mine);

                                        Map<String,Object> other = new HashMap<>(); other.put("chat", chatId); other.put("usuario", myNameToWrite);
                                        usersRef.child(otherId).child("id_chats").child(myUid).updateChildren(other);

                                        Map<String, Object> parts = new HashMap<>(); parts.put(myUid, true); parts.put(otherId, true);
                                        chatsRef.child(chatId).child("participants").updateChildren(parts);

                                        Map<String, Object> meta = new HashMap<>(); meta.put("lastMessage", txt); meta.put("lastMessageTime", now);
                                        chatsRef.child(chatId).child("meta").updateChildren(meta);

                                        android.util.Log.i(TAG, "Updated id_chats, participants and meta for chat " + chatId + " (resolveDisplayName)");
                                    }catch(Exception e){ android.util.Log.w(TAG, "Failed to update chat metadata: " + e.getMessage()); }
                                }});
                             }});
                         }catch(Exception e){ Log.w(TAG, "Failed to update chat metadata: " + e.getMessage()); }

                     pushRef.addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                         @Override public void onDataChange(@NonNull DataSnapshot snapshot) { Log.i(TAG, "pushRef value: " + snapshot.getValue()); }
                         @Override public void onCancelled(@NonNull DatabaseError error) { Log.w(TAG, "pushRef read cancelled: " + error.getMessage()); }
                     });

                     messageRef.orderByChild("timestamp").limitToLast(10).addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener() {
                         @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                             StringBuilder sb = new StringBuilder();
                             for (DataSnapshot s: snapshot.getChildren()){ sb.append(s.getKey()).append(":").append(s.getValue()).append("; "); }
                             Log.i(TAG, "last messages: " + sb.toString());
                         }
                         @Override public void onCancelled(@NonNull DatabaseError error) { Log.w(TAG, "last messages read cancelled: " + error.getMessage()); }
                     });
                 }
             })
             .addOnFailureListener(new OnFailureListener() { @Override public void onFailure(@NonNull Exception e) { Log.e(TAG, "Failed to save message: " + e.getMessage()); Toast.makeText(ChatActivity.this, "No se pudo enviar el mensaje", Toast.LENGTH_SHORT).show(); } });
    }

    private void ensureIdChatsEntries(){ }

    private void attachRealtimeListener() {
        if (messageRef == null) return;
        // si ya hay listener, remover
        if (messagesListener != null) {
            try {
                messageRef.removeEventListener(messagesListener);
            } catch (Exception e) {
            }
        }
        messagesListener = new ChildEventListener() {
            @Override
            public void onChildAdded(@NonNull DataSnapshot snapshot, String previousChildName) {
                String key = snapshot!=null?snapshot.getKey():null;
                // si ya procesamos esta key, ignorar (evita duplicados al readjuntar listener)
                if (key!=null && messageKeys.contains(key)){
                    android.util.Log.i(TAG, "onChildAdded: key already processed="+key);
                    return;
                }
                Mensajes m = parseMessageFromSnapshot(snapshot);
                Log.i(TAG, "onChildAdded snapshot.key=" + key + " parsed=" + (m!=null));
                if (m == null) return;
                // insertar manteniendo orden por timestamp
                int idx = 0;
                try{
                    long t = m.getTimestamp();
                    // actualizar mapa y reconstruir lista ordenada
                    if (key!=null) messagesMap.put(key, m);
                    // reconstruir lista
                    lista.clear(); lista.addAll(messagesMap.values());
                    java.util.Collections.sort(lista, new java.util.Comparator<Mensajes>(){
                        @Override public int compare(Mensajes a, Mensajes b){ long t1=a!=null?a.getTimestamp():0; long t2=b!=null?b.getTimestamp():0; if (t1<t2) return -1; if (t1>t2) return 1; String k1=a!=null?a.getKey():null; String k2=b!=null?b.getKey():null; if (k1==null && k2==null) return 0; if (k1==null) return -1; if (k2==null) return 1; return k1.compareTo(k2); }
                    });
                    markIfIncomingRead(snapshot.getRef(), m);
                    if (key!=null) messageKeys.add(key);
                    adapter.notifyDataSetChanged();
                    rv.scrollToPosition(lista.size() - 1);
                }catch(Exception e){
                    // fallback simple
                    if (key!=null) messagesMap.put(key,m);
                    lista.clear(); lista.addAll(messagesMap.values());
                    adapter.notifyDataSetChanged();
                }
                markIfIncomingRead(snapshot.getRef(), m);
             }

             @Override
             public void onChildChanged(@NonNull DataSnapshot snapshot, String previousChildName) {
                String key = snapshot!=null?snapshot.getKey():null;
                if (key==null) return;
                Mensajes m = parseMessageFromSnapshot(snapshot);
                if (m==null) return;
                // actualizar mapa y reconstruir lista ordenada
                messagesMap.put(key, m);
                // rebuild
                lista.clear(); lista.addAll(messagesMap.values());
                java.util.Collections.sort(lista, new java.util.Comparator<Mensajes>(){
                    @Override public int compare(Mensajes a, Mensajes b){ long t1=a!=null?a.getTimestamp():0; long t2=b!=null?b.getTimestamp():0; if (t1<t2) return -1; if (t1>t2) return 1; String k1=a!=null?a.getKey():null; String k2=b!=null?b.getKey():null; if (k1==null && k2==null) return 0; if (k1==null) return -1; if (k2==null) return 1; return k1.compareTo(k2); }
                });
                adapter.notifyDataSetChanged();
                android.util.Log.i(TAG, "onChildChanged: updated key="+key+" reordered list");
             }
             @Override public void onChildRemoved(@NonNull DataSnapshot snapshot) {}
             @Override public void onChildMoved(@NonNull DataSnapshot snapshot, String previousChildName) {}
             @Override public void onCancelled(@NonNull DatabaseError error) {}
         };
         // try listener with ordering, otherwise raw addChildEventListener
         try{
             Query ordered = messageRef.orderByChild(chosenTimestampField);
             ordered.addChildEventListener(messagesListener);
         }catch(Exception e){
             messageRef.addChildEventListener(messagesListener);
         }
     }

    private void markIfIncomingRead(DatabaseReference ref, Mensajes m) {
        String myUid = fuser != null ? fuser.getUid() : null;
        if (myUid == null) return;
        if (!myUid.equals(m.getUsuario()) && !m.isVisto()) { ref.child("visto").setValue(true); }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (messageRef != null && messagesListener != null) {
            try { messageRef.removeEventListener(messagesListener); } catch (Exception e) { }
        }
    }

    private void resolveDisplayName(String uid, NameCallback cb){
        if (uid==null || uid.isEmpty()){ cb.onName(null); return; }
        // primero intentar leer de RTDB
        usersRef.child(uid).child("usuario").addListenerForSingleValueEvent(new com.google.firebase.database.ValueEventListener(){
            @Override public void onDataChange(@NonNull DataSnapshot dsProfile){
                String otherDisplay = null;
                try{
                    if (dsProfile.exists() && dsProfile.getValue()!=null){
                        otherDisplay = dsProfile.getValue(String.class);
                        if (otherDisplay!=null && !otherDisplay.trim().isEmpty()){
                            cb.onName(otherDisplay);
                            return;
                        }
                    }
                }catch(Exception e){ android.util.Log.w(TAG, "Error reading RTDB profile for " + uid + ": " + e.getMessage()); }

                // fallback a Firestore si no se pudo resolver
                com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("users").document(uid).get()
                     .addOnSuccessListener(doc->{
                         String nameFs = null;
                         try{ if (doc!=null && doc.exists() && doc.get("name")!=null) nameFs = doc.get("name").toString(); }catch(Exception ee){}
                         cb.onName(nameFs);
                     }).addOnFailureListener(er->{
                         cb.onName(null);
                     });
            }
            @Override public void onCancelled(@NonNull DatabaseError error){ cb.onName(null); }
        });
    }

    interface NameCallback { void onName(String name); }
}
