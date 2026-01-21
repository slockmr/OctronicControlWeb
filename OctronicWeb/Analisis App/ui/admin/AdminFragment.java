package com.octronic.plataforma.ui.admin;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.User;
import com.octronic.plataforma.data.repository.FirestoreRepository;


public class AdminFragment extends Fragment {

    private FirebaseAuth auth;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_admin, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        auth = FirebaseAuth.getInstance();

        // Verificar rol del usuario; si no es admin, mostrar acceso denegado y volver a tareas
        String currentUid = null;
        if (auth.getCurrentUser() != null) currentUid = auth.getCurrentUser().getUid();
        if (currentUid == null) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Acceso denegado")
                    .setMessage("Debes iniciar sesión como administrador para acceder a esta sección")
                    .setPositiveButton("OK", (d, w) -> {
                        try { requireActivity().runOnUiThread(() -> requireActivity().onBackPressed()); } catch (Exception ignored) {}
                    })
                    .setCancelable(false)
                    .show();
            return;
        }

        FirestoreRepository.getInstance().getUser(currentUid).observe(getViewLifecycleOwner(), user -> {
            if (user == null || !"admin".equals(user.role)) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Acceso denegado")
                        .setMessage("Solo administradores pueden acceder a esta sección")
                        .setPositiveButton("OK", (d, w) -> {
                            try { requireActivity().onBackPressed(); } catch (Exception ignored) {}
                        })
                        .setCancelable(false)
                        .show();
            }
        });

        EditText etEmail = view.findViewById(R.id.et_new_email);
        EditText etPassword = view.findViewById(R.id.et_new_password);
        EditText etName = view.findViewById(R.id.et_new_name);
        Spinner spinnerRole = view.findViewById(R.id.spinner_new_role);
        Button btnCreate = view.findViewById(R.id.btn_create_user);
        ProgressBar progress = view.findViewById(R.id.progress);

        // Inicializar spinner con entries (se asume que la posicion 0 es un prompt)
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(requireContext(), R.array.role_entries, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRole.setAdapter(adapter);
        spinnerRole.setSelection(0);

        btnCreate.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString();
            String name = etName.getText().toString().trim();
            int roleIndex = spinnerRole.getSelectedItemPosition();

            if (email.isEmpty() || password.length() < 6 || roleIndex == 0) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Error")
                        .setMessage("Email, contraseña (6+) y rol son obligatorios")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }

            // Guardar credenciales del admin actual para re-auth
            FirebaseUser currentAdmin = auth.getCurrentUser();
            if (currentAdmin == null || currentAdmin.getEmail() == null) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Error")
                        .setMessage("No hay admin autenticado")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }
            String adminEmail = currentAdmin.getEmail();

            // Pedir contraseña del admin antes de crear el usuario
            final EditText input = new EditText(requireContext());
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setHint(getString(R.string.admin_password_hint));

            new AlertDialog.Builder(requireContext())
                    .setTitle("Confirmar creación")
                    .setMessage("Ingresa tu contraseña de administrador para confirmar la creación del usuario")
                    .setView(input)
                    .setCancelable(false)
                    .setPositiveButton("Confirmar", (dialog, which) -> {
                        String adminPass = input.getText().toString();
                        if (adminPass.isEmpty()) {
                            new AlertDialog.Builder(requireContext())
                                    .setTitle("Error")
                                    .setMessage("Debes ingresar la contraseña del admin")
                                    .setPositiveButton("OK", null)
                                    .show();
                            return;
                        }

                        progress.setVisibility(View.VISIBLE);
                        btnCreate.setEnabled(false);

                        // Re-autenticar admin
                        FirebaseAuth.getInstance().signInWithEmailAndPassword(adminEmail, adminPass)
                                .addOnCompleteListener(authTask -> {
                                    if (!authTask.isSuccessful()) {
                                        progress.setVisibility(View.GONE);
                                        btnCreate.setEnabled(true);
                                        new AlertDialog.Builder(requireContext())
                                                .setTitle("Error")
                                                .setMessage("No se pudo re-autenticar admin: " + (authTask.getException() != null ? authTask.getException().getMessage() : ""))
                                                .setPositiveButton("OK", null)
                                                .show();
                                        return;
                                    }

                                    // Admin re-autenticado, crear nuevo usuario en Auth
                                    FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password)
                                            .addOnCompleteListener(task -> {
                                                if (task.isSuccessful()) {
                                                    if (task.getResult() == null || task.getResult().getUser() == null) {
                                                        progress.setVisibility(View.GONE);
                                                        btnCreate.setEnabled(true);
                                                        new AlertDialog.Builder(requireContext())
                                                                .setTitle("Error")
                                                                .setMessage("No se pudo obtener el usuario creado (resultado nulo)")
                                                                .setPositiveButton("OK", null)
                                                                .show();
                                                        return;
                                                    }
                                                    String newUid = task.getResult().getUser().getUid();

                                                    // Crear documento en Firestore
                                                    String[] roleValues = getResources().getStringArray(R.array.role_values);
                                                    String roleValue = roleValues.length > roleIndex ? roleValues[roleIndex] : "user";
                                                    User u = new User(newUid, name, email, roleValue, null);
                                                    FirestoreRepository.getInstance().createUserDocument(newUid, u);

                                                    progress.setVisibility(View.GONE);
                                                    btnCreate.setEnabled(true);

                                                    new AlertDialog.Builder(requireContext())
                                                            .setTitle("Usuario creado")
                                                            .setMessage("El usuario se creó correctamente")
                                                            .setCancelable(false)
                                                            .setPositiveButton("OK", (d, w) -> {
                                                                // limpiar formulario
                                                                etEmail.setText("");
                                                                etPassword.setText("");
                                                                etName.setText("");
                                                                spinnerRole.setSelection(0);

                                                                // Restaurar sesión del admin (vuelve a iniciar con adminEmail y adminPass)
                                                                FirebaseAuth.getInstance().signInWithEmailAndPassword(adminEmail, adminPass);
                                                            })
                                                            .show();

                                                } else {
                                                    progress.setVisibility(View.GONE);
                                                    btnCreate.setEnabled(true);
                                                    new AlertDialog.Builder(requireContext())
                                                            .setTitle("Error")
                                                            .setMessage("Error creando usuario: " + (task.getException() != null ? task.getException().getMessage() : ""))
                                                            .setPositiveButton("OK", null)
                                                            .show();
                                                }
                                            });
                                });
                    })
                    .setNegativeButton("Cancel", (dialog, which) -> dialog.cancel())
                    .show();

        });
    }
}
