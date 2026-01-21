package com.octronic.plataforma.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.Navigation;

import com.google.firebase.auth.FirebaseAuth;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.repository.AuthRepository;
import com.octronic.plataforma.data.repository.FirestoreRepository;

import java.util.HashMap;
import java.util.Map;

public class ProfileFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        TextView tvName = view.findViewById(R.id.tv_name);
        TextView tvEmail = view.findViewById(R.id.tv_email);
        Button btnEdit = view.findViewById(R.id.btn_edit_name);
        Button btnLogout = view.findViewById(R.id.btn_logout);

        String uid = null;
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            String email = FirebaseAuth.getInstance().getCurrentUser().getEmail();
            tvEmail.setText(getString(R.string.email_label, email != null ? email : "-"));
        } else {
            tvEmail.setText(getString(R.string.email_unknown));
        }

        final String userUid = uid;

        // Cargar nombre desde Firestore users/{uid}
        if (uid != null) {
            FirestoreRepository.getInstance().getUser(userUid).observe(getViewLifecycleOwner(), user -> {
                if (user != null) {
                    tvName.setText(getString(R.string.name_label, user.name != null ? user.name : "-"));
                }
            });
        }

        btnEdit.setOnClickListener(v -> {
            // permitir editar nombre
            EditText input = new EditText(requireContext());
            new AlertDialog.Builder(requireContext())
                    .setTitle("Editar nombre")
                    .setView(input)
                    .setPositiveButton("Guardar", (d, w) -> {
                        String newName = input.getText().toString().trim();
                        if (!newName.isEmpty() && userUid != null) {
                            Map<String,Object> updates = new HashMap<>();
                            updates.put("name", newName);
                            FirestoreRepository.getInstance().updateUserMeta(userUid, updates);
                        }
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
        });

        btnLogout.setOnClickListener(v -> {
            // Mostrar diálogo de confirmación grande y claro
            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.logout_title))
                    .setMessage(getString(R.string.logout_message))
                    .setPositiveButton(getString(R.string.logout_confirm), (dialog, which) -> {
                        // Logout desde AuthRepository
                        AuthRepository.getInstance().logout();

                        // Navegar al login y limpiar back stack
                        try {
                            NavController nav = Navigation.findNavController(v);
                            int graphId = nav.getGraph().getId();
                            NavOptions options = new NavOptions.Builder()
                                    .setPopUpTo(graphId, true)
                                    .build();
                            nav.navigate(R.id.login, null, options);
                        } catch (Exception e) {
                            // fallback simple
                            try {
                                Navigation.findNavController(v).navigate(R.id.login);
                            } catch (Exception ignored) { }
                        }
                    })
                    .setNegativeButton(getString(R.string.cancel), null)
                    .setCancelable(false)
                    .show();
        });
    }
}
