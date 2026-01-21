package com.octronic.plataforma.ui.announcements;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Announcement;
import com.octronic.plataforma.data.model.User;
import com.octronic.plataforma.data.repository.AuthRepository;
import com.octronic.plataforma.data.repository.FirestoreRepository;

import java.util.List;

public class AnnouncementsFragment extends Fragment {

    private AnnouncementAdapter adapter;
    private boolean isAdmin = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_announcements, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new AnnouncementAdapter();
        RecyclerView rv = view.findViewById(R.id.rv_announcements);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        // long-press to delete (admin only) - use cached isAdmin
        adapter.setOnLongClickListener(a -> {
            if (!isAdmin) return;
            if (a == null || a.id == null) return;
            new AlertDialog.Builder(requireContext())
                    .setTitle("Eliminar anuncio")
                    .setMessage("¿Eliminar este anuncio? Esta acción no se puede deshacer.")
                    .setPositiveButton("Eliminar", (d, w) -> {
                        FirestoreRepository.getInstance().deleteAnnouncement(a.id, new FirestoreRepository.OperationCallback() {
                            @Override public void onSuccess(String docId) { }
                            @Override public void onFailure(String error) { new AlertDialog.Builder(requireContext()).setTitle("Error").setMessage(error).setPositiveButton("OK", null).show(); }
                        });
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
        });

        View btnNew = view.findViewById(R.id.btn_new_announcement);
        btnNew.setOnClickListener(v -> showCreateDialog());

        // Mostrar/ocultar botón según rol (cachear isAdmin)
        btnNew.setVisibility(View.GONE);
        AuthRepository.getInstance().getUserLiveData().observe(getViewLifecycleOwner(), firebaseUser -> {
            if (firebaseUser == null) { isAdmin = false; btnNew.setVisibility(View.GONE); return; }
            String uid = firebaseUser.getUid();
            FirestoreRepository.getInstance().getUser(uid).observe(getViewLifecycleOwner(), (User user) -> {
                if (user != null && "admin".equals(user.role)) {
                    isAdmin = true;
                    btnNew.setVisibility(View.VISIBLE);
                } else {
                    isAdmin = false;
                    btnNew.setVisibility(View.GONE);
                }
            });
        });

        loadAnnouncements();
    }

    private void loadAnnouncements() {
        FirestoreRepository.getInstance().getAnnouncements().observe(getViewLifecycleOwner(), (List<Announcement> list) -> {
            adapter.setItems(list);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        // asignar click handler para marcar como leído
        adapter.setOnClickListener(a -> {
            // mostrar detalle y marcar como leído
            String myUid = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
            new AlertDialog.Builder(requireContext())
                    .setTitle(a.title != null ? a.title : "Anuncio")
                    .setMessage(a.body != null ? a.body : "")
                    .setPositiveButton("OK", (d, w) -> {
                        if (myUid != null) FirestoreRepository.getInstance().markAnnouncementRead(a.id, myUid);
                    })
                    .show();
        });
    }

    private void showCreateDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(requireContext());
        b.setTitle("Nuevo anuncio");
        final EditText title = new EditText(requireContext());
        title.setHint("Título");
        final EditText body = new EditText(requireContext());
        body.setHint("Cuerpo");
        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.addView(title);
        layout.addView(body);
        b.setView(layout);
        b.setPositiveButton("Crear", (d,w) -> {
            String t = title.getText().toString().trim();
            String bd = body.getText().toString().trim();
            if (t.isEmpty() || bd.isEmpty()) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Error")
                        .setMessage("Título y cuerpo son obligatorios")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }
            Announcement a = new Announcement(t, bd, null);
            FirestoreRepository.getInstance().createAnnouncement(a);
        });
        b.setNegativeButton("Cancelar", (d,w) -> d.dismiss());
        b.show();
    }
}
