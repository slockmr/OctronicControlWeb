package com.octronic.plataforma.ui;

import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Observer;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.User;
import com.octronic.plataforma.data.repository.AuthRepository;
import com.octronic.plataforma.data.repository.FirestoreRepository;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        NavHostFragment navHostFragment = (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        final NavController navController = navHostFragment.getNavController();
        final BottomNavigationView bottomNav = findViewById(R.id.bottom_nav);
        NavigationUI.setupWithNavController(bottomNav, navController);

        // Log: destino cuando cambia (no Toast)
        navController.addOnDestinationChangedListener(new NavController.OnDestinationChangedListener() {
            @Override
            public void onDestinationChanged(NavController controller, NavDestination destination, Bundle arguments) {
                Log.d(TAG, "Destino cambiado: " + destination.getId() + " (" + destination.getLabel() + ")");
            }
        });

        // Flag para manejar primera navegación post-login
        final boolean[] initialNavigationDone = new boolean[]{false};

        // Observa el estado del usuario y muestra/oculta el bottom nav
        AuthRepository.getInstance().getUserLiveData().observe(this, new Observer<FirebaseUser>() {
            @Override
            public void onChanged(FirebaseUser user) {
                if (user == null) {
                    bottomNav.setVisibility(View.GONE);
                } else {
                    bottomNav.setVisibility(View.VISIBLE);
                    if (!initialNavigationDone[0]) {
                        try {
                            // Seleccionar el item 'tasks' en el bottom nav para que NavigationUI lo maneje
                            bottomNav.post(() -> bottomNav.setSelectedItemId(R.id.tasks));
                        } catch (Exception e) {
                            Log.w(TAG, "Error selecting tasks item", e);
                        }
                        initialNavigationDone[0] = true;
                    }

                    // Comprobar rol para mostrar u ocultar Admin
                    String uid = user.getUid();
                    FirestoreRepository.getInstance().getUser(uid).observe(MainActivity.this, new Observer<User>() {
                        @Override
                        public void onChanged(User userDoc) {
                            boolean isAdmin = userDoc != null && "admin".equals(userDoc.role);
                            try {
                                bottomNav.getMenu().findItem(R.id.admin).setVisible(isAdmin);
                            } catch (Exception e) {
                                Log.w(TAG, "Error adjusting admin menu visibility", e);
                            }
                        }
                    });

                    // Observers para badges: conversaciones unread, tareas pendientes y anuncios no leídos
                    final String currentUid = uid;

                    // Obtener token FCM y guardarlo en Firestore para este usuario
                    com.google.firebase.messaging.FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            String token = task.getResult();
                            if (token != null) {
                                FirestoreRepository.getInstance().saveUserFcmToken(currentUid, token);
                            }
                        } else {
                            Log.w(TAG, "getToken failed: " + (task.getException() != null ? task.getException().getMessage() : "null"));
                        }
                    });

                    // Unread messages total: sumar unreadCounts en cada conversación
                    FirestoreRepository.getInstance().getConversationsForUser(currentUid).observe(MainActivity.this, convs -> {
                         int totalUnread = 0;
                         if (convs != null) {
                             for (com.octronic.plataforma.data.model.Conversation cc : convs) {
                                 if (cc != null && cc.unreadCounts != null && currentUid != null) {
                                     Long v = cc.unreadCounts.get(currentUid);
                                     if (v != null) totalUnread += v.intValue();
                                 }
                             }
                         }
                         // actualizar badge en bottom nav (chats)
                         try {
                             if (totalUnread > 0) bottomNav.getOrCreateBadge(R.id.chat).setNumber(totalUnread);
                             else { if (bottomNav.getBadge(R.id.chat) != null) bottomNav.removeBadge(R.id.chat); }
                         } catch (Exception ignored) {}
                     });

                    // Pending tasks count for current user (assigned and not done)
                    FirestoreRepository.getInstance().getOpenTasks().observe(MainActivity.this, tasks -> {
                        int pending = 0;
                        if (tasks != null) {
                            for (com.octronic.plataforma.data.model.Task t : tasks) {
                                if (t != null && t.assignees != null && currentUid != null && t.assignees.contains(currentUid)) pending++;
                            }
                        }
                        try {
                            if (pending > 0) bottomNav.getOrCreateBadge(R.id.tasks).setNumber(pending);
                            else { if (bottomNav.getBadge(R.id.tasks) != null) bottomNav.removeBadge(R.id.tasks); }
                        } catch (Exception ignored) {}
                    });

                    // Announcements unread count (client-side count where readBy does not contain uid)
                    FirestoreRepository.getInstance().getAnnouncements().observe(MainActivity.this, anns -> {
                        int unread = 0;
                        if (anns != null) {
                            for (com.octronic.plataforma.data.model.Announcement a : anns) {
                                if (a != null) {
                                    if (a.readBy == null || (currentUid != null && !a.readBy.contains(currentUid))) unread++;
                                }
                            }
                        }
                        try {
                            if (unread > 0) bottomNav.getOrCreateBadge(R.id.announcements).setNumber(unread);
                            else { if (bottomNav.getBadge(R.id.announcements) != null) bottomNav.removeBadge(R.id.announcements); }
                        } catch (Exception ignored) {}
                    });

                }
            }
        });

        // ...existing code... (no manual listener)
    }
}
