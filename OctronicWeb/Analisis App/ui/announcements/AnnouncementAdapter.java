package com.octronic.plataforma.ui.announcements;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Announcement;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class AnnouncementAdapter extends RecyclerView.Adapter<AnnouncementAdapter.VH> {
    private final List<Announcement> items = new ArrayList<>();
    private OnClickListener listener;
    private OnLongClickListener longClickListener;

    public interface OnClickListener { void onClick(Announcement a); }
    public void setOnClickListener(OnClickListener l) { listener = l; }
    public interface OnLongClickListener { void onLongClick(Announcement a); }
    public void setOnLongClickListener(OnLongClickListener l){ this.longClickListener = l; }

    public void setItems(List<Announcement> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_announcement, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Announcement a = items.get(position);
        holder.title.setText(a.title != null ? a.title : "(sin título)");
        holder.body.setText(a.body != null ? a.body : "");
        if (a.createdAt != null) {
            try {
                Date d = a.createdAt.toDate();
                holder.date.setText(DateFormat.format("dd MMM yyyy HH:mm", d));
            } catch (Exception e) { holder.date.setText(""); }
        } else holder.date.setText("");

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(a);
        });
        holder.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null) { longClickListener.onLongClick(a); return true; }
            return false;
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView title, body, date;
        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tv_ann_title);
            body = itemView.findViewById(R.id.tv_ann_body);
            date = itemView.findViewById(R.id.tv_ann_date);
        }
    }
}
