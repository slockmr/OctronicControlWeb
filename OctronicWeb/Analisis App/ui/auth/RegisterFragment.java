package com.octronic.plataforma.ui.auth;

import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.User;
import com.octronic.plataforma.data.repository.AuthRepository;
import com.octronic.plataforma.data.repository.FirestoreRepository;

public class RegisterFragment extends Fragment {

    private AuthViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_register, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        EditText etName = view.findViewById(R.id.et_name);
        EditText etEmail = view.findViewById(R.id.et_email);
        EditText etPassword = view.findViewById(R.id.et_password);
        Spinner spinnerRole = view.findViewById(R.id.spinner_role);
        Button btnRegister = view.findViewById(R.id.btn_register);

        // Inicializar spinner con entries y colocar prompt en índice 0
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(requireContext(), R.array.role_entries, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRole.setAdapter(adapter);
        spinnerRole.setSelection(0);

        // Por defecto ocultar hasta validar rol/admin
        btnRegister.setVisibility(View.GONE);

        // Diálogo de carga reutilizable
        AlertDialog loadingDialog = new AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.register_title_loading))
                .setMessage(getString(R.string.register_message_loading))
                .setCancelable(false)
                .create();

        // Verificar que el usuario actual sea admin
        AuthRepository.getInstance().getUserLiveData().observe(getViewLifecycleOwner(), firebaseUser -> {
            if (firebaseUser == null) {
                // No autenticado -> no puede registrar
                btnRegister.setVisibility(View.GONE);
                new AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.access_denied_title))
                        .setMessage(getString(R.string.access_denied_admin_login))
                        .setPositiveButton("OK", (d, i) -> Navigation.findNavController(view).navigateUp())
                        .setCancelable(false)
                        .show();
            } else {
                String uid = firebaseUser.getUid();
                FirestoreRepository.getInstance().getUser(uid).observe(getViewLifecycleOwner(), user -> {
                    if (user != null && "admin".equals(user.role)) {
                        btnRegister.setVisibility(View.VISIBLE);
                    } else {
                        btnRegister.setVisibility(View.GONE);
                        new AlertDialog.Builder(requireContext())
                                .setTitle(getString(R.string.access_denied_title))
                                .setMessage(getString(R.string.access_denied_admin))
                                .setPositiveButton("OK", (d, i) -> Navigation.findNavController(view).navigateUp())
                                .setCancelable(false)
                                .show();
                    }
                });
            }
        });

        btnRegister.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String pass = etPassword.getText().toString();
            int roleIndex = spinnerRole.getSelectedItemPosition();

            // Validaciones antes de crear el usuario: ahora roleIndex == 0 es inválido (prompt)
            if (TextUtils.isEmpty(name) || TextUtils.isEmpty(email) || TextUtils.isEmpty(pass) || roleIndex == 0) {
                new AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.error_field_required))
                        .setMessage(getString(R.string.error_field_required))
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }

            if (pass.length() < 6) {
                new AlertDialog.Builder(requireContext())
                        .setTitle(getString(R.string.error_password_short))
                        .setMessage(getString(R.string.error_password_short))
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }

            // Obtener el rol seleccionado desde role_values
            String[] roleValues = getResources().getStringArray(R.array.role_values);
            String selectedRole = roleValues.length > roleIndex ? roleValues[roleIndex] : "user";

            // Antes de crear el usuario, pedir la contraseña del admin y re-autenticar
            final EditText input = new EditText(requireContext());
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            input.setHint(getString(R.string.admin_password_hint));

            new AlertDialog.Builder(requireContext())
                    .setTitle(getString(R.string.confirm_action_title))
                    .setMessage(getString(R.string.confirm_action_message))
                    .setView(input)
                    .setCancelable(false)
                    .setPositiveButton("Confirmar", (dialogInterface, i) -> {
                        String adminPwd = input.getText().toString();
                        if (TextUtils.isEmpty(adminPwd)) {
                            new AlertDialog.Builder(requireContext())
                                    .setTitle(getString(R.string.password_required_title))
                                    .setMessage(getString(R.string.password_required_message))
                                    .setPositiveButton("OK", null)
                                    .show();
                            return;
                        }

                        // Mostrar loading
                        btnRegister.setEnabled(false);
                        loadingDialog.show();

                        FirebaseUser adminUser = FirebaseAuth.getInstance().getCurrentUser();
                        if (adminUser == null || adminUser.getEmail() == null) {
                            if (loadingDialog.isShowing()) loadingDialog.dismiss();
                            btnRegister.setEnabled(true);
                            new AlertDialog.Builder(requireContext())
                                    .setTitle(getString(R.string.restore_session_error_title))
                                    .setMessage(getString(R.string.restore_session_error_message_prefix))
                                    .setPositiveButton("OK", null)
                                    .show();
                            return;
                        }

                        String adminEmail = adminUser.getEmail();
                        AuthCredential credential = EmailAuthProvider.getCredential(adminEmail, adminPwd);

                        // Re-autenticar admin
                        adminUser.reauthenticate(credential).addOnCompleteListener(reauthTask -> {
                            if (!reauthTask.isSuccessful()) {
                                if (loadingDialog.isShowing()) loadingDialog.dismiss();
                                btnRegister.setEnabled(true);
                                new AlertDialog.Builder(requireContext())
                                        .setTitle(getString(R.string.auth_failed_title))
                                        .setMessage(getString(R.string.auth_failed_message))
                                        .setPositiveButton("OK", null)
                                        .show();
                                return;
                            }

                            // Admin re-autenticado exitosamente. Crear el nuevo usuario en Auth
                            viewModel.register(email, pass, new AuthRepository.Callback() {
                                @Override
                                public void onSuccess() {
                                    // Crear documento en Firestore con el rol seleccionado
                                    String createdUid = AuthRepository.getInstance().getUserLiveData().getValue() != null
                                            ? AuthRepository.getInstance().getUserLiveData().getValue().getUid() : null;

                                    if (createdUid != null) {
                                        User newUser = new User(createdUid, name, email, selectedRole, null);
                                        FirestoreRepository.getInstance().createUserDocument(createdUid, newUser);
                                    }

                                    // Ahora volver a iniciar sesión como admin usando las credenciales que el admin ingresó
                                    AuthRepository.getInstance().login(adminEmail, adminPwd, new AuthRepository.Callback() {
                                        @Override
                                        public void onSuccess() {
                                            if (loadingDialog.isShowing()) loadingDialog.dismiss();
                                            btnRegister.setEnabled(true);

                                            new AlertDialog.Builder(requireContext())
                                                    .setTitle(getString(R.string.register_success_title))
                                                    .setMessage(getString(R.string.register_success_message))
                                                    .setCancelable(false)
                                                    .setPositiveButton("OK", (d, ii) -> {
                                                        // Limpiar formulario
                                                        etName.setText("");
                                                        etEmail.setText("");
                                                        etPassword.setText("");
                                                        spinnerRole.setSelection(0);
                                                    })
                                                    .show();
                                        }

                                        @Override
                                        public void onFailure(String error) {
                                            if (loadingDialog.isShowing()) loadingDialog.dismiss();
                                            btnRegister.setEnabled(true);
                                            new AlertDialog.Builder(requireContext())
                                                    .setTitle(getString(R.string.restore_session_error_title))
                                                    .setMessage(getString(R.string.restore_session_error_message_prefix) + (error != null ? error : ""))
                                                    .setPositiveButton("OK", null)
                                                    .show();
                                        }
                                    });
                                }

                                @Override
                                public void onFailure(String error) {
                                    if (loadingDialog.isShowing()) loadingDialog.dismiss();
                                    btnRegister.setEnabled(true);
                                    new AlertDialog.Builder(requireContext())
                                            .setTitle(getString(R.string.register_error_title))
                                            .setMessage(error != null ? error : "Error desconocido")
                                            .setPositiveButton("OK", null)
                                            .show();
                                }
                            });
                        });

                    })
                    .setNegativeButton(getString(R.string.cancel), (dialogInterface, i) -> {
                        // el admin canceló; no hacer nada
                    })
                    .show();

        });
    }
}
