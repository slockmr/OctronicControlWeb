package com.octronic.plataforma.ui.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Conversation;

import java.util.ArrayList;
import java.util.List;

public class ConversationAdapter extends RecyclerView.Adapter<ConversationAdapter.VH> {
    private final List<Conversation> items = new ArrayList<>();
    private OnClickListener listener;

    public interface OnClickListener {
        void onClick(Conversation c);
    }

    public void setOnClickListener(OnClickListener l) { listener = l; }

    public void setItems(List<Conversation> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_conversation, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Conversation c = items.get(position);
        holder.title.setText(c.title != null ? c.title : "(sin título)");
        holder.subtitle.setText(c.lastMessage != null ? c.lastMessage : "");
        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(c);
        });

        // mostrar badge con unreadCounts para el usuario actual
        String uid = FirebaseAuth.getInstance().getCurrentUser() != null ? FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (uid != null && c.unreadCounts != null) {
            Long count = c.unreadCounts.get(uid);
            if (count != null && count > 0) {
                holder.badge.setText(String.valueOf(count));
                holder.badge.setVisibility(View.VISIBLE);
            } else holder.badge.setVisibility(View.GONE);
        } else holder.badge.setVisibility(View.GONE);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView title, subtitle, badge;
        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tv_conv_title);
            subtitle = itemView.findViewById(R.id.tv_conv_sub);
            badge = itemView.findViewById(R.id.tv_conv_badge);
        }
    }
}
