package com.octronic.plataforma.data.repository;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.octronic.plataforma.data.model.User;
import com.octronic.plataforma.util.Constants;

public class AuthRepository {
    private static final String TAG = "AuthRepository";
    private static AuthRepository instance;
    private final FirebaseAuth auth;

    private final MutableLiveData<FirebaseUser> userLiveData = new MutableLiveData<>();

    private AuthRepository() {
        auth = FirebaseAuth.getInstance();
        userLiveData.setValue(auth.getCurrentUser());
        auth.addIdTokenListener((FirebaseAuth.IdTokenListener) firebaseAuth -> userLiveData.postValue(auth.getCurrentUser()));
    }

    public static synchronized AuthRepository getInstance() {
        if (instance == null) instance = new AuthRepository();
        return instance;
    }

    public LiveData<FirebaseUser> getUserLiveData() {
        return userLiveData;
    }

    public void login(String email, String password, Callback callback) {
        // Validación local adicional
        if (email == null || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            callback.onFailure("Email inválido");
            return;
        }
        if (password == null || password.length() < 6) {
            callback.onFailure("Contraseña inválida (mínimo 6 caracteres)");
            return;
        }

        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser current = auth.getCurrentUser();
                        userLiveData.postValue(current);

                        // Si el usuario no tiene documento en Firestore y es el admin inicial, crearlo automáticamente
                        if (current != null) {
                            String uid = current.getUid();
                            FirestoreRepository.getInstance().getUser(uid).observeForever(user -> {
                                if (user == null && Constants.INITIAL_ADMIN_UID.equals(uid)) {
                                    // crear documento admin por defecto
                                    User u = new User(uid, "Admin", current.getEmail(), "admin", null);
                                    FirestoreRepository.getInstance().createUserDocument(uid, u);
                                    // seed data
                                    FirestoreRepository.getInstance().seedInitialData(uid, current.getEmail());
                                    Log.i(TAG, "Admin document auto-created and seeded for uid=" + uid);
                                }
                            });
                        }

                        callback.onSuccess();
                    } else {
                        Log.w(TAG, "login failed", task.getException());
                        callback.onFailure(task.getException() != null ? task.getException().getMessage() : "Unknown error");
                    }
                });
    }

    public void register(String email, String password, Callback callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        userLiveData.postValue(auth.getCurrentUser());
                        callback.onSuccess();
                    } else {
                        Log.w(TAG, "register failed", task.getException());
                        callback.onFailure(task.getException() != null ? task.getException().getMessage() : "Unknown error");
                    }
                });
    }

    public void logout() {
        auth.signOut();
        userLiveData.postValue(null);
    }

    public interface Callback {
        void onSuccess();
        void onFailure(String error);
    }
}
