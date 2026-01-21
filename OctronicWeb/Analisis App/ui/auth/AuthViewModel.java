package com.octronic.plataforma.ui.auth;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseUser;
import com.octronic.plataforma.data.repository.AuthRepository;

public class AuthViewModel extends ViewModel {
    private final AuthRepository repo = AuthRepository.getInstance();

    public LiveData<FirebaseUser> getUser() {
        return repo.getUserLiveData();
    }

    public void login(String email, String pass, AuthRepository.Callback callback) {
        repo.login(email, pass, callback);
    }

    public void register(String email, String pass, AuthRepository.Callback callback) {
        repo.register(email, pass, callback);
    }

    public void logout() { repo.logout(); }
}

