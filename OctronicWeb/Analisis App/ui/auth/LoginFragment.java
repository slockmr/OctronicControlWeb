package com.octronic.plataforma.ui.auth;

import android.app.AlertDialog;
import android.os.Bundle;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.User;
import com.octronic.plataforma.data.repository.AuthRepository;
import com.octronic.plataforma.data.repository.FirestoreRepository;

public class LoginFragment extends Fragment {

    private AuthViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_login, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        EditText etEmail = view.findViewById(R.id.et_email);
        EditText etPassword = view.findViewById(R.id.et_password);
        Button btnLogin = view.findViewById(R.id.btn_login);
        Button btnGoRegister = view.findViewById(R.id.btn_go_register);

        // Por defecto ocultar el botón hasta conocer rol
        btnGoRegister.setVisibility(View.GONE);

        // Observa el usuario Firebase y consulta su documento en Firestore para obtener role
        AuthRepository.getInstance().getUserLiveData().observe(getViewLifecycleOwner(), firebaseUser -> {
            if (firebaseUser == null) {
                btnGoRegister.setVisibility(View.GONE);
            } else {
                String uid = firebaseUser.getUid();
                FirestoreRepository.getInstance().getUser(uid).observe(getViewLifecycleOwner(), new Observer<User>() {
                    @Override
                    public void onChanged(User user) {
                        if (user != null && "admin".equals(user.role)) {
                            btnGoRegister.setVisibility(View.VISIBLE);
                        } else {
                            btnGoRegister.setVisibility(View.GONE);
                        }
                    }
                });
            }
        });

        btnLogin.setOnClickListener(v -> {
            String email = etEmail.getText().toString().trim();
            String pass = etPassword.getText().toString();

            // Validación local: formato de email y password mínimo 6
            if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Email inválido")
                        .setMessage("Por favor ingresa un email válido")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }
            if (pass == null || pass.length() < 6) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Contraseña inválida")
                        .setMessage("La contraseña debe tener al menos 6 caracteres")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }

            viewModel.login(email, pass, new AuthRepository.Callback() {
                @Override
                public void onSuccess() {
                    // Navegar directamente a la sección de tareas
                    try {
                        Navigation.findNavController(view).navigate(R.id.tasks);
                    } catch (Exception e) {
                        // fallback: no bloquear si falla
                    }
                }

                @Override
                public void onFailure(String error) {
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Error de autenticación")
                            .setMessage(error != null ? error : "Error al iniciar sesión")
                            .setPositiveButton("OK", null)
                            .show();
                }
            });
        });

        btnGoRegister.setOnClickListener(v -> Navigation.findNavController(view).navigate(R.id.action_login_to_register));
    }
}
