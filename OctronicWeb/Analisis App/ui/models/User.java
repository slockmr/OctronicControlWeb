package com.octronic.plataforma.data.model;

import com.google.firebase.Timestamp;

import java.util.List;

public class User {
    public String uid;
    public String name;
    public String email;
    public String role; // "admin" | "supervisor" | "employee"
    public String departmentId;
    public boolean active = true;
    public List<String> fcmTokens;
    public String fcmToken;
    public Timestamp createdAt;

    public User() {}

    public User(String uid, String name, String email, String role, String departmentId) {
        this.uid = uid;
        this.name = name;
        this.email = email;
        this.role = role;
        this.departmentId = departmentId;
        this.active = true;
    }
}
