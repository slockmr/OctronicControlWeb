package com.octronic.plataforma.ui.sistemachat;

import android.content.Context;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.octronic.plataforma.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MensajesAdapter extends RecyclerView.Adapter<MensajesAdapter.viewHolderAdapter> {
    List<Mensajes> mensajesList;
    Context context;
    public static final int MENSAJE_RIGHT=1;
    public static final int MENSAJE_LEFT =0;
    FirebaseUser fuser;
    String otherId; // el uid del otro participante (si está disponible)

    private static final String TAG = "MensajesAdapter";

    public MensajesAdapter(List<Mensajes> mensajesList, Context context, String otherId) {
        this.mensajesList = mensajesList;
        this.context = context;
        this.otherId = otherId;
        this.fuser = FirebaseAuth.getInstance().getCurrentUser();
    }

    @NonNull
    @Override
    public viewHolderAdapter onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType==MENSAJE_RIGHT){
            View view= LayoutInflater.from(context).inflate(R.layout.mensaje_derecha,parent,false);
            return new viewHolderAdapter(view);
        }else {
            View view= LayoutInflater.from(context).inflate(R.layout.mensaje_izquierda,parent,false);
            return new viewHolderAdapter(view);

        }
    }

    @Override
    public void onBindViewHolder(@NonNull viewHolderAdapter holder, int position) {
        Mensajes mensajes= mensajesList.get(position);
        if (holder.tvText!=null) holder.tvText.setText(mensajes.getMensaje());
        if (holder.tvTime!=null) holder.tvTime.setText(formatTime(mensajes.getTimestamp()));

        // determinar si es recibido según el tipo de item (LEFT)
        boolean isReceived = getItemViewType(position) == MENSAJE_LEFT;

        // color según visto: si mensaje es recibido y visto true -> gris; si recibido and not visto -> negro
        if (isReceived){
            int color = mensajes.isVisto() ? ContextCompat.getColor(context, android.R.color.darker_gray) : ContextCompat.getColor(context, android.R.color.black);
            if (holder.tvText!=null) holder.tvText.setTextColor(color);
        } else {
            // para mensajes propios, dejamos el color definido por el layout (generalmente blanco)
        }

    }

    @Override
    public int getItemCount() {

        return mensajesList.size();
    }

    public class viewHolderAdapter extends RecyclerView.ViewHolder {
        TextView tvText;
        TextView tvTime;
        boolean isReceived = false;

        public viewHolderAdapter(@NonNull View itemView) {
            super(itemView);
            // buscar los ids usados en los layouts mensaje_derecha/mensaje_izquierda
            tvText = itemView.findViewById(R.id.txt_mensaje);
            tvTime = itemView.findViewById(R.id.txt_time);
            // no dependemos de ids diferentes para determinar recibido; eso se hace en onBindViewHolder
        }
    }

    @Override
    public int getItemViewType(int position) {
        // Decide side strictly comparing message.usuario with current user's uid
        try{
            Mensajes m = mensajesList.get(position);
            String msgUser = (m != null) ? m.getUsuario() : null;
            FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
            String myUid = current != null ? current.getUid() : null;
            // normalize
            if (msgUser!=null) msgUser = msgUser.trim();
            if (myUid!=null) myUid = myUid.trim();
            boolean isMine = (myUid != null && msgUser != null && myUid.equals(msgUser));
            android.util.Log.i(TAG, "getItemViewType pos="+position+" myUid="+myUid+" msgUser="+msgUser+" isMine="+isMine);
            return isMine ? MENSAJE_RIGHT : MENSAJE_LEFT;
        }catch(Exception e){
            android.util.Log.w(TAG, "getItemViewType error: "+e.getMessage());
             return MENSAJE_LEFT;
         }
     }

    private String formatTime(long ts){
        if (ts<=0) return "";
        try{
            Date d = new Date(ts);
            SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
            return sdf.format(d);
        }catch (Exception e){
            return "";
        }
    }

    // util: añadir mensaje y notificar
    public void addMessage(Mensajes m){
        mensajesList.add(m);
        notifyItemInserted(mensajesList.size()-1);
    }

}
