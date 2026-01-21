package com.octronic.plataforma.ui.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Message;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MessagesAdapter extends ListAdapter<Message, RecyclerView.ViewHolder> {
    private static final int TYPE_SENT = 1;
    private static final int TYPE_RECEIVED = 2;

    protected MessagesAdapter() {
        super(DIFF_CALLBACK);
    }

    private static final DiffUtil.ItemCallback<Message> DIFF_CALLBACK = new DiffUtil.ItemCallback<Message>() {
        @Override
        public boolean areItemsTheSame(@NonNull Message oldItem, @NonNull Message newItem) {
            return oldItem.id != null && oldItem.id.equals(newItem.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Message oldItem, @NonNull Message newItem) {
            if (oldItem == null || newItem == null) return false;
            if (oldItem.readAt == null && newItem.readAt != null) return false;
            if (oldItem.text == null && newItem.text == null) return true;
            return oldItem.text != null && oldItem.text.equals(newItem.text);
        }
    };

    @Override
    public int getItemViewType(int position) {
        Message m = getItem(position);
        String me = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : "";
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
        Message m = getItem(position);
        String time = "";
        if (m.createdAt != null) {
            Date d = m.createdAt.toDate();
            SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.getDefault());
            time = fmt.format(d);
        }
        if (holder instanceof SentVH) {
            ((SentVH) holder).txt.setText(m.text);
            ((SentVH) holder).time.setText(time);
            ((SentVH) holder).status.setText(m.readAt != null ? "Visto" : "Enviado");
        } else if (holder instanceof RecVH) {
            ((RecVH) holder).txt.setText(m.text);
            ((RecVH) holder).time.setText(time);
        }
    }

    static class SentVH extends RecyclerView.ViewHolder {
        TextView txt, time, status;
        SentVH(@NonNull View v) { super(v); txt = v.findViewById(R.id.tv_sent_text); time = v.findViewById(R.id.tv_sent_time); status = v.findViewById(R.id.tv_sent_status); }
    }
    static class RecVH extends RecyclerView.ViewHolder {
        TextView txt, time;
        RecVH(@NonNull View v) { super(v); txt = v.findViewById(R.id.tv_received_text); time = v.findViewById(R.id.tv_received_time); }
    }
}

