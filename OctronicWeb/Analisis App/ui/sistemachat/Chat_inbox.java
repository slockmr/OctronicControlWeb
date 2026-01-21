/*
 DISABLED: archivo de referencia `sistemachat/Chat_inbox.java` deshabilitado.
 Este archivo proviene de otro proyecto y fue compartido solo como referencia.
 Para evitar errores de compilación en este proyecto lo he desactivado temporalmente.
 Si necesitas volver a usar el código original, restaura el archivo desde tu copia de seguridad
 o mueve el código original fuera de `src/main/java`.
*/

//package com.slproyects.dirtme;
//
//import android.content.Intent;
//import android.os.Bundle;
//import android.view.View;
//import android.view.WindowManager;
//import android.widget.Button;
//import android.widget.EditText;
//
//import androidx.annotation.NonNull;
//import androidx.appcompat.app.AppCompatActivity;
//import androidx.recyclerview.widget.LinearLayoutManager;
//import androidx.recyclerview.widget.RecyclerView;
//
//import com.google.firebase.auth.FirebaseAuth;
//import com.google.firebase.database.DataSnapshot;
//import com.google.firebase.database.DatabaseError;
//import com.google.firebase.database.DatabaseReference;
//import com.google.firebase.database.FirebaseDatabase;
//import com.google.firebase.database.ValueEventListener;
//
//import java.util.ArrayList;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//
//public class Chat_inbox extends AppCompatActivity {
//    private DatabaseReference databaseReference;
//    List<Mensajes> ListaMensajes;
//    String id_perfil, id_propio,id_chat,usuario,ciudad,activa;
//    EditText mensaje;
//    Button enviar;
//    Bundle datos;
//    RecyclerView rvMensajes;
//    FirebaseAuth mAuth;
//    MensajesAdapter adaptador;
//    FirebaseDatabase data=FirebaseDatabase.getInstance();
//    DatabaseReference  reference=data.getReference("Chats");
//    DatabaseReference ref=data.getReference("Users");
//
//
//    @Override
//    protected void onCreate(Bundle savedInstanceState) {
//        super.onCreate(savedInstanceState);
//        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
//        setContentView(R.layout.activity_chat);
//        datos = getIntent().getExtras();
//        id_propio = mAuth.getInstance().getCurrentUser().getUid();
//        id_perfil = datos.getString("id");
//        usuario = datos.getString("usuario");
//        ciudad=datos.getString("ciudad");
//        activa=datos.getString("membresia");
//        mensaje = findViewById(R.id.edit_mensaje_chat);
//        enviar = findViewById(R.id.btn_enviar_chat);
//        databaseReference = FirebaseDatabase.getInstance().getReference();
//        VerificarChat();
//
//
//                enviar.setOnClickListener(new View.OnClickListener() {
//                    @Override
//                    public void onClick(View v) {
//                        if (activa.equals("si")){
//                            String texto=mensaje.getText().toString();
//                            if(!(texto.equals(""))){
//                                AgregarChat();
//
//                            }
//
//                        }else{
//                            Intent i = new Intent(Chat_inbox.this, MostrarAnuncio.class);
//                            startActivity(i);
//                        }
//
//                        //
//                    }
//
//        });
//
//    }
//
//    public void VerificarChat(){
//        final FirebaseDatabase database=FirebaseDatabase.getInstance();
//        DatabaseReference myref=database.getReference("Users").child(id_propio).child("id_chats");
//        myref.addListenerForSingleValueEvent(new ValueEventListener() {
//            @Override
//            public void onDataChange(@NonNull DataSnapshot snapshot) {
//                String value=snapshot.child(id_perfil).getKey();
//
//                if(snapshot.exists()){
//                    if(value.equals(id_perfil)){
//                        id_chat chat= snapshot.child(id_perfil).getValue(id_chat.class);
//
//                        final FirebaseDatabase database=FirebaseDatabase.getInstance();
//                        id_chat=chat.getChat();
//
//                        DatabaseReference ref = database.getReference("Chats");
//                        MostrarMensajes(id_chat);
//
//                    }
//                }
//            }
//
//            @Override
//            public void onCancelled(@NonNull DatabaseError error) {
//
//            }
//        });
//
//        }
//    public void AgregarChat(){
//
//        final FirebaseDatabase database=FirebaseDatabase.getInstance();
//        DatabaseReference myref=database.getReference("Users").child(id_propio).child("id_chats");
//
//        myref.addListenerForSingleValueEvent(new ValueEventListener() {
//            @Override
//            public void onDataChange(@NonNull DataSnapshot snapshot) {
//                String value=snapshot.child(id_perfil).getKey();
//
//                if(snapshot.exists()){
//                    if(value.equals(id_perfil)){
//
//                        id_chat chat= snapshot.child(id_perfil).getValue(id_chat.class);
//
//
//                       final FirebaseDatabase database=FirebaseDatabase.getInstance();
//
//                        id_chat=chat.getChat();
//
//
//                        DatabaseReference ref = database.getReference("Chats");
//                        Map<String, Object> man = new HashMap<>();
//                        man.put("usuario", id_propio);
//                        man.put("mensaje", mensaje.getText().toString());
//                        ref.child(id_chat).push().setValue(man);
//                        MostrarMensajes(id_chat);
//                        mensaje.setText("");
//
//                    }else{
//                        NuevoChat();
//
//                    }
//
//                }else{
//                    NuevoChat();
//                }
//
//            }
//
//            @Override
//            public void onCancelled(@NonNull DatabaseError error) {
//
//            }
//        });
//
//    }
//
//    public void NuevoChat() {
//
//        final FirebaseDatabase database = FirebaseDatabase.getInstance();
//        DatabaseReference myref = database.getReference("Users");
//        DatabaseReference ref = database.getReference();
//
//        //AGREGAMOS EL ID CHAT EN NUESTRO PERFIL
//        String id_chat = myref.child("Users").child(id_propio).child("id_chats").push().getKey();
//        Map<String, Object> map = new HashMap<>();
//        map.put("usuario", usuario);
//        map.put("id_perfil",id_perfil);
//        map.put("ciudad", ciudad);
//        map.put("chat", id_chat);
//        myref.child(id_propio).child("id_chats").child(id_perfil).setValue(map);
//
//
//        //AGREGAMOS EL ID CHAT EN EL PERFIL
//        Map<String, Object> men = new HashMap<>();
//        men.put("usuario", usuario);
//        men.put("id_perfil",id_propio);
//        men.put("ciudad", ciudad);
//        men.put("chat", id_chat);
//        myref.child(id_perfil).child("id_chats").child(id_propio).setValue(men);
//
//
//        //CREAMOS LA SALA DE CHAT
//        Map<String, Object> man = new HashMap<>();
//        man.put("usuario", id_propio);
//        man.put("mensaje", mensaje.getText().toString());
//        ref.child("Chats").child(id_chat).push().setValue(man);
//        MostrarMensajes(id_chat);
//
//    }
//
//    public void MostrarMensajes(String id_chat){
//
//        rvMensajes=findViewById(R.id.rvMensajes);
//        rvMensajes.setHasFixedSize(true);
//        final ArrayList<Mensajes> MensajesArrayList;
//        ListaMensajes= new ArrayList<Mensajes>();
//        LinearLayoutManager LinenearLayoutManager=new LinearLayoutManager(this);
//        LinenearLayoutManager.setStackFromEnd(true);
//        rvMensajes.setLayoutManager(LinenearLayoutManager);
//        ListaMensajes= new ArrayList<>();
//        adaptador= new MensajesAdapter(ListaMensajes,this);
//        rvMensajes.setAdapter(adaptador);
//        LeerMensajes(id_chat);
//
//    }
//
//    private void LeerMensajes(String id_chat) {
//
//
//        reference.child(id_chat).child("mensajes").addListenerForSingleValueEvent(new ValueEventListener() {
//            @Override
//            public void onDataChange(@NonNull DataSnapshot snapshot) {
//                if (snapshot.exists()){
//                    ListaMensajes.removeAll(ListaMensajes);
//                    for(DataSnapshot dataSnapshot: snapshot.getChildren()){
//                        Mensajes mensaje= dataSnapshot.getValue(Mensajes.class);
//                        ListaMensajes.add(mensaje);
//                        setScroll();
//                    }
//                    adaptador.notifyDataSetChanged();
//                }
//            }
//
//            private void setScroll() {
//                rvMensajes.scrollToPosition(adaptador.getItemCount()-1);
//            }
//
//            @Override
//            public void onCancelled(@NonNull DatabaseError error) {
//
//            }
//        });
//
//    }
//
//
//}
