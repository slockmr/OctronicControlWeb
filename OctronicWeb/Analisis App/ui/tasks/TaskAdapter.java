package com.octronic.plataforma.ui.tasks;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Task;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.VH> {
    private final List<Task> items = new ArrayList<>();
    private OnItemClickListener listener;
    private OnItemLongClickListener longClickListener;

    public interface OnItemClickListener {
        void onItemClick(Task task);
    }
    public interface OnItemLongClickListener { void onItemLongClick(Task task); }

    public void setOnItemClickListener(OnItemClickListener l) { this.listener = l; }
    public void setOnItemLongClickListener(OnItemLongClickListener l){ this.longClickListener = l; }

    public void setItems(List<Task> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    // Inserción optimista: añade al inicio y notifica al adapter
    public void addItemAtTop(Task t) {
        items.add(0, t);
        notifyItemInserted(0);
    }

    // Actualiza id temporal por id real
    public void updateItemId(String tempId, String realId) {
        for (int i = 0; i < items.size(); i++) {
            Task it = items.get(i);
            if (it.id != null && it.id.equals(tempId)) {
                it.id = realId;
                notifyItemChanged(i);
                return;
            }
        }
    }

    public void removeById(String id) {
        for (int i = 0; i < items.size(); i++) {
            Task it = items.get(i);
            if (it.id != null && it.id.equals(id)) {
                items.remove(i);
                notifyItemRemoved(i);
                return;
            }
        }
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        Task t = items.get(position);
        holder.title.setText(t.title != null ? t.title : "(sin título)");
        holder.desc.setText(t.description != null ? t.description : "");

        if (t.createdAt != null) {
            // createdAt puede ser Timestamp de Firebase; formatear a fecha legible
            try {
                Date d = t.createdAt.toDate();
                CharSequence fmt = DateFormat.format("dd MMM yyyy HH:mm", d);
                holder.date.setText(fmt);
            } catch (Exception e) {
                holder.date.setText("");
            }
        } else {
            holder.date.setText("");
        }
        // pintar si está completada
        try{
            if (t.status != null && t.status.equalsIgnoreCase("done")){
                holder.itemView.setBackgroundColor(android.graphics.Color.parseColor("#DFF0D8")); // light green
            } else {
                // transparent/default
                holder.itemView.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            }
        }catch(Exception e){ holder.itemView.setBackgroundColor(android.graphics.Color.TRANSPARENT); }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class VH extends RecyclerView.ViewHolder implements View.OnClickListener {
        TextView title, desc, date;
        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tv_task_title);
            desc = itemView.findViewById(R.id.tv_task_desc);
            date = itemView.findViewById(R.id.tv_task_date);
            itemView.setOnClickListener(this);
            itemView.setOnLongClickListener(v -> {
                int pos = getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION && longClickListener != null) {
                    longClickListener.onItemLongClick(items.get(pos));
                    return true;
                }
                return false;
            });
        }

        @Override
        public void onClick(View v) {
            int pos = getAdapterPosition();
            if (pos != RecyclerView.NO_POSITION && listener != null) {
                listener.onItemClick(items.get(pos));
            }
        }
    }
}
