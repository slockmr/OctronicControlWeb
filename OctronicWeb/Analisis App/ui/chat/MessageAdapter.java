package com.octronic.plataforma.ui.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.Timestamp;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Message;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;
    private final List<Message> items = new ArrayList<>();

    public void setItems(List<Message> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    // Upsert: si existe reemplaza (por id or clientId), si no agrega al final
    public void addOrUpdate(Message m) {
        if (m == null) return;
        int idx = findIndexByIdOrClient(m.id, m.clientId);
        if (idx >= 0) {
            items.set(idx, m);
            notifyItemChanged(idx);
        } else {
            items.add(m);
            notifyItemInserted(items.size()-1);
        }
    }

    // Añadido: método sencillo para añadir mensajes de forma optimista desde UI
    public void addMessage(Message m) {
        if (m == null) return;
        // asignar clientId si no tiene
        if (m.clientId == null) m.clientId = "tmp_" + System.currentTimeMillis();
        // si createdAt es nulo, asignar timestamp cliente para mostrar inmediatamente
        if (m.createdAt == null) m.createdAt = com.google.firebase.Timestamp.now();
        items.add(m);
        notifyItemInserted(items.size()-1);
    }

    // Cuando el servidor devuelve el id del doc, mapea clientId -> id
    public void mapClientIdToServerId(String clientId, String serverId) {
        if (clientId == null || serverId == null) return;
        for (int i = 0; i < items.size(); i++) {
            Message mm = items.get(i);
            if (mm != null && clientId.equals(mm.clientId)) {
                mm.id = serverId;
                mm.clientId = null; // clear temporary id
                notifyItemChanged(i);
                return;
            }
        }
    }

    // Buscar por id de documento o por clientId temporal
    private int findIndexByIdOrClient(String id, String clientId) {
        for (int i = 0; i < items.size(); i++) {
            Message mm = items.get(i);
            if (mm == null) continue;
            if (id != null && id.equals(mm.id)) return i;
            if (clientId != null && clientId.equals(mm.clientId)) return i;
        }
        return -1;
    }

    // Convenience to update readAt only (optimizado)
    public void updateReadAt(String id, Timestamp readAt) {
        int idx = findIndexByIdOrClient(id, null);
        if (idx >= 0) {
            Message mm = items.get(idx);
            mm.readAt = readAt;
            notifyItemChanged(idx);
        }
    }

    @Override
    public int getItemViewType(int position) {
        Message m = items.get(position);
        String me = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : "anon";
        if (m.senderId != null && m.senderId.equals(me)) return TYPE_SENT;
        return TYPE_RECEIVED;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_SENT) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_message_sent, parent, false);
            return new SentVH(v);
        } else {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_message_received, parent, false);
            return new RecVH(v);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message m = items.get(position);
        String time = "";
        if (m.createdAt != null) {
            Date d = m.createdAt.toDate();
            SimpleDateFormat fmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());
            time = fmt.format(d);
        }
        if (holder instanceof SentVH) {
            ((SentVH) holder).txt.setText(m.text);
            ((SentVH) holder).time.setText(time);
            // mostrar estado "Visto" si readAt != null
            if (m.readAt != null) {
                ((SentVH) holder).status.setVisibility(View.VISIBLE);
                ((SentVH) holder).status.setText("Visto");
            } else {
                ((SentVH) holder).status.setVisibility(View.GONE);
            }
        } else if (holder instanceof RecVH) {
            ((RecVH) holder).txt.setText(m.text);
            ((RecVH) holder).time.setText(time);
        }
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class SentVH extends RecyclerView.ViewHolder {
        TextView txt, time, status;
        SentVH(@NonNull View v) { super(v); txt = v.findViewById(R.id.tv_sent_text); time = v.findViewById(R.id.tv_sent_time); status = v.findViewById(R.id.tv_sent_status); }
    }
    static class RecVH extends RecyclerView.ViewHolder {
        TextView txt, time;
        RecVH(@NonNull View v) { super(v); txt = v.findViewById(R.id.tv_received_text); time = v.findViewById(R.id.tv_received_time); }
    }
}
