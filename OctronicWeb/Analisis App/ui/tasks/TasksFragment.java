package com.octronic.plataforma.ui.tasks;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.Timestamp;
import com.octronic.plataforma.R;
import com.octronic.plataforma.data.model.Task;
import com.octronic.plataforma.data.repository.FirestoreRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TasksFragment extends Fragment {

    private TaskAdapter adapter;
    private boolean isAdmin = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_tasks, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        adapter = new TaskAdapter();
        RecyclerView rv = view.findViewById(R.id.rv_tasks);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        // manejar clicks en items para ver detalles y acciones
        adapter.setOnItemClickListener(task -> openTaskDetailDialog(task));

        // Long-click: if admin and task is completed (done), allow deletion
        adapter.setOnItemLongClickListener(task -> {
            if (!isAdmin) return; // only admin can delete
            if (task == null || task.status == null || !"done".equalsIgnoreCase(task.status)) return; // only completed
            new AlertDialog.Builder(requireContext())
                    .setTitle("Eliminar tarea")
                    .setMessage("¿Eliminar tarea completada? Esta acción es irreversible.")
                    .setPositiveButton("Eliminar", (d, w) -> {
                        FirestoreRepository.getInstance().deleteTask(task.id, new FirestoreRepository.OperationCallback() {
                            @Override public void onSuccess(String docId) { /* UI will update from listener */ }
                            @Override public void onFailure(String error) { new AlertDialog.Builder(requireContext()).setTitle("Error").setMessage(error).setPositiveButton("OK", null).show(); }
                        });
                    })
                    .setNegativeButton("Cancelar", null)
                    .show();
        });

        View btnNew = view.findViewById(R.id.btn_new_task);
        // por defecto oculto; solo se mostrará si el usuario es admin
        btnNew.setVisibility(View.GONE);
        // comprobar rol
        com.google.firebase.auth.FirebaseUser fu = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if (fu != null) {
            String uid = fu.getUid();
            com.octronic.plataforma.data.repository.FirestoreRepository.getInstance().getUser(uid).observe(getViewLifecycleOwner(), user -> {
                if (user != null && "admin".equals(user.role)) {
                    isAdmin = true;
                    btnNew.setVisibility(View.VISIBLE);
                    btnNew.setOnClickListener(v -> showCreateTaskDialog());
                } else {
                    isAdmin = false;
                    btnNew.setVisibility(View.GONE);
                }
            });
        }

        loadTasks();
    }

    private void loadTasks() {
        // Cargar tareas según rol
        String myUid = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        if (myUid == null) {
            adapter.setItems(new ArrayList<>());
            return;
        }
        FirestoreRepository.getInstance().getUser(myUid).observe(getViewLifecycleOwner(), user -> {
            if (user != null && "admin".equals(user.role)) {
                // admin ve todas las tareas (incluyendo las completadas); pinta las completadas en verde
                FirestoreRepository.getInstance().getTasks().observe(getViewLifecycleOwner(), tasks -> {
                    if (tasks != null) {
                        android.util.Log.i("TasksFragment", "getTasks observer -> count=" + tasks.size());
                        StringBuilder sb = new StringBuilder();
                        for (Task tt: tasks) { if (tt!=null) sb.append(tt.id).append(":").append(tt.status).append("; "); }
                        android.util.Log.d("TasksFragment", "tasks statuses: " + sb.toString());
                        adapter.setItems(tasks);
                    } else android.util.Log.w("TasksFragment", "getTasks returned null (listener error)");
                });
            } else {
                // usuario normal ve solo tareas asignadas a él
                FirestoreRepository.getInstance().getOpenTasksForUser(myUid).observe(getViewLifecycleOwner(), tasks -> {
                    if (tasks != null) {
                        android.util.Log.i("TasksFragment", "getOpenTasksForUser observer -> count=" + tasks.size());
                        adapter.setItems(tasks);
                    } else android.util.Log.w("TasksFragment", "getOpenTasksForUser returned null (listener error) for uid=" + myUid);
                });
            }
        });
    }

    private void showCreateTaskDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Nueva tarea");

        LinearLayout layout = new LinearLayout(requireContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        final EditText inputTitle = new EditText(requireContext());
        inputTitle.setHint("Título");
        final EditText inputDesc = new EditText(requireContext());
        inputDesc.setHint("Descripción");
        layout.addView(inputTitle);
        layout.addView(inputDesc);

        // Si el usuario es admin le permitimos seleccionar un asignado
        String myUid = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null ? com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid() : null;
        final List<String> selectedAssignees = new ArrayList<>();
        FirestoreRepository.getInstance().getUser(myUid).observe(getViewLifecycleOwner(), user -> {
            boolean isAdmin = user != null && "admin".equals(user.role);
            if (isAdmin) {
                // añadir selector de usuarios
                final EditText assigneeView = new EditText(requireContext());
                assigneeView.setHint("Seleccione asignado (se abrirá lista)");
                assigneeView.setFocusable(false);
                assigneeView.setOnClickListener(v -> {
                    // mostrar lista de usuarios
                    FirestoreRepository.getInstance().getAllUsers().observe(getViewLifecycleOwner(), users -> {
                        if (users == null) return;
                        List<String> names = new ArrayList<>();
                        List<String> uids = new ArrayList<>();
                        for (com.octronic.plataforma.data.model.User u : users) {
                            if (u == null) continue;
                            names.add(u.name != null ? u.name : u.email != null ? u.email : u.uid);
                            uids.add(u.uid);
                        }
                        AlertDialog.Builder b = new AlertDialog.Builder(requireContext());
                        b.setTitle("Selecciona usuario");
                        ListView lv = new ListView(requireContext());
                        ArrayAdapter<String> arr = new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names);
                        lv.setAdapter(arr);
                        AlertDialog d = b.setView(lv).create();
                        lv.setOnItemClickListener((parent, v2, pos, id) -> {
                            String chosenName = names.get(pos);
                            String chosenUid = uids.get(pos);
                            selectedAssignees.clear();
                            selectedAssignees.add(chosenUid);
                            assigneeView.setText(chosenName);
                            d.dismiss();
                        });
                        d.show();
                    });
                });
                layout.addView(assigneeView);
            }
        });

        builder.setView(layout);
        builder.setPositiveButton("Crear", (dialog, which) -> {
            String title = inputTitle.getText().toString().trim();
            String desc = inputDesc.getText().toString().trim();
            if (title.isEmpty()) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Error")
                        .setMessage("Título requerido")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }
            Task t = new Task();
            // generar id temporal usando timestamp
            String tempId = "temp-" + System.currentTimeMillis();
            t.id = tempId;
            t.title = title;
            t.description = desc;
            t.status = "open";
            // asignados si el admin seleccionó
            if (!selectedAssignees.isEmpty()) t.assignees = new ArrayList<>(selectedAssignees);
            t.createdAt = Timestamp.now();

            // Inserción optimista en UI
            adapter.addItemAtTop(t);

            FirestoreRepository.getInstance().createTask(t, new FirestoreRepository.OperationCallback() {
                @Override
                public void onSuccess(String docId) {
                    // reconciliar id temporal con id real
                    adapter.updateItemId(tempId, docId);
                }

                @Override
                public void onFailure(String error) {
                    // quitar item temporal y mostrar error
                    adapter.removeById(tempId);
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Error")
                            .setMessage("Error creando tarea: " + error)
                            .setPositiveButton("OK", null)
                            .show();
                }
            });
        });
        builder.setNegativeButton("Cancelar", (d, w) -> d.dismiss());
        builder.show();
    }

    private void openTaskDetailDialog(Task task) {
        String currentUid = null;
        if (com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        final String userUid = currentUid; // copia final para uso dentro de lambdas

        // función para construir y mostrar el dialog (usando vista personalizada para permitir botón 'Agregar nota')
        java.util.function.Consumer<Boolean> showDialog = (isAdmin) -> {
            AlertDialog.Builder b = new AlertDialog.Builder(requireContext());
            b.setTitle(task.title != null ? task.title : "Tarea");

            // vista personalizada: mensaje + botón Agregar nota
            LinearLayout content = new LinearLayout(requireContext());
            content.setOrientation(LinearLayout.VERTICAL);
            final EditText messageView = new EditText(requireContext());
            messageView.setKeyListener(null); // read-only
            StringBuilder msg = new StringBuilder();
            msg.append(task.description != null ? task.description : "");
            msg.append("\n\nEstado: ").append(task.status != null ? task.status : "");
            if (task.assignees != null && !task.assignees.isEmpty()) msg.append("\nAsignados: ").append(task.assignees.toString());
            if (task.notes != null && !task.notes.isEmpty()) msg.append("\n\nNotas:\n").append(task.notes.toString());
            messageView.setText(msg.toString());
            content.addView(messageView);

            if (userUid != null) {
                android.widget.Button btnAddNote = new android.widget.Button(requireContext());
                btnAddNote.setText("Agregar nota");
                btnAddNote.setOnClickListener(v -> {
                    EditText noteInput = new EditText(requireContext());
                    new AlertDialog.Builder(requireContext())
                            .setTitle("Agregar nota")
                            .setView(noteInput)
                            .setPositiveButton("Agregar", (dd, ww) -> {
                                String note = noteInput.getText().toString().trim();
                                if (!note.isEmpty()) {
                                    Map<String, Object> updates = new HashMap<>();
                                    updates.put("notes", com.google.firebase.firestore.FieldValue.arrayUnion(note));
                                    FirestoreRepository.getInstance().updateTask(task.id, updates, new FirestoreRepository.OperationCallback() {
                                        @Override
                                        public void onSuccess(String docId) { }
                                        @Override
                                        public void onFailure(String error) { new AlertDialog.Builder(requireContext()).setTitle("Error").setMessage(error).setPositiveButton("OK", null).show(); }
                                    });
                                }
                            })
                            .setNegativeButton("Cancelar", null)
                            .show();
                });
                content.addView(btnAddNote);
            }

            b.setView(content);

            // NOTA: ya no mostramos 'Aceptar tarea'. Los usuarios pueden marcar como completada.
            // Si el usuario es asignado, mostramos la opción de completar.
            if (userUid != null && task.assignees != null && task.assignees.contains(userUid) && (task.status == null || !"done".equalsIgnoreCase(task.status))) {
                b.setNegativeButton("Marcar como completada", (d, w) -> {
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", "done");
                    FirestoreRepository.getInstance().updateTask(task.id, updates, new FirestoreRepository.OperationCallback() {
                        @Override public void onSuccess(String docId) { }
                        @Override public void onFailure(String error) { new AlertDialog.Builder(requireContext()).setTitle("Error").setMessage(error).setPositiveButton("OK", null).show(); }
                    });
                });
            }

            b.setPositiveButton("Cerrar", (d, w) -> d.dismiss());
            b.show();
        };

        if (userUid == null) {
            showDialog.accept(false);
            return;
        }

        FirestoreRepository.getInstance().getUser(userUid).observe(getViewLifecycleOwner(), user -> {
            boolean isAdmin = user != null && "admin".equals(user.role);
            showDialog.accept(isAdmin);
        });
    }

    // Hook adapter long click to allow admin to delete completed tasks
    // This code should be wired when creating the adapter in onViewCreated
}
