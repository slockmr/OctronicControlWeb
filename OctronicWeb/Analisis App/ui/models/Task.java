package com.octronic.plataforma.data.model;

import com.google.firebase.Timestamp;
import java.util.List;

public class Task {
    public String id;
    public String title;
    public String description;
    public List<String> assignees;
    public List<String> notes; // notas agregadas por usuarios
    public Timestamp dueDate;
    public String priority;
    public String status;
    public String createdBy;
    public Timestamp createdAt;
    public Timestamp updatedAt;
    public String departmentId;

    public Task() {}
}
