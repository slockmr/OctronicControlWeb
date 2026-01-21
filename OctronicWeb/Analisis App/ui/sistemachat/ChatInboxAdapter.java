package com.octronic.plataforma.ui.sistemachat;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.octronic.plataforma.R;

import java.util.List;

public class ChatInboxAdapter extends RecyclerView.Adapter<ChatInboxAdapter.ViewHolder> {
    List<ChatItem> items;
    Context ctx;

    public ChatInboxAdapter(List<ChatItem> items, Context ctx){
        this.items = items;
        this.ctx = ctx;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // use improved item layout if available
        int layoutId = R.layout.item_conversation_improved;
        View v = LayoutInflater.from(ctx).inflate(layoutId, parent, false);
        // Force the title color immediately to avoid theme overrides on some devices
        try{
            android.view.View tv = v.findViewById(R.id.tv_conv_title);
            if (tv instanceof TextView){
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    try{ ((TextView)tv).setForceDarkAllowed(false); }catch(Exception e){}
                }
                ((TextView)tv).setTextColor(android.graphics.Color.parseColor("#FF9800")); }
        }catch(Exception e){}
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ChatItem it = items.get(position);
        boolean hasName = it.userName != null && !it.userName.trim().isEmpty();
        if (hasName) {
            String titleText = it.userName;
            holder.title.setText(titleText);
            // asegurar color visible en temas oscuros: forzar color naranja
            int orange = Color.parseColor("#FF9800");
            holder.title.setTextColor(orange);
            holder.title.setVisibility(View.VISIBLE);
            holder.title.setAlpha(1f);
            holder.title.setTypeface(holder.title.getTypeface(), android.graphics.Typeface.BOLD);
            android.util.Log.i("ChatInboxAdapter", "onBind: title='"+titleText+"' color="+String.format("#%06X", (0xFFFFFF & orange))+" position="+position);
        } else {
            // hide title if username not yet available (don't show raw otherId)
            holder.title.setVisibility(View.GONE);
            android.util.Log.i("ChatInboxAdapter", "onBind: no username yet for otherId='"+it.otherId+"' position="+position);
        }
        holder.sub.setText(it.lastMessage != null ? it.lastMessage : "");
        holder.time.setText(it.lastTime != null ? it.lastTime : "");
        // avatar placeholder - in future can load with Glide/Picasso
        try{ holder.avatar.setImageResource(android.R.drawable.sym_def_app_icon); }catch(Exception e){}
        if (it.unreadCount > 0) {
            holder.badge.setVisibility(View.VISIBLE);
            holder.badge.setText(String.valueOf(it.unreadCount));
        } else {
            holder.badge.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            Intent i = new Intent(ctx, ChatActivity.class);
            i.putExtra("chatId", it.chatId);
            i.putExtra("otherId", it.otherId);
            i.putExtra("otherName", it.userName);
            ctx.startActivity(i);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder{
        TextView title, sub, badge, time;
        android.widget.ImageView avatar;
        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tv_conv_title);
            sub = itemView.findViewById(R.id.tv_conv_sub);
            badge = itemView.findViewById(R.id.tv_conv_badge);
            time = itemView.findViewById(R.id.tv_conv_time);
            avatar = itemView.findViewById(R.id.iv_avatar);
        }
    }
}
