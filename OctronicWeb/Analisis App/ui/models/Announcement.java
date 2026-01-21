package com.octronic.plataforma.data.model;

import com.google.firebase.Timestamp;
import java.util.List;

public class Announcement {
    public String id;
    public String title;
    public String body;
    public String createdBy;
    public Timestamp createdAt;
    public List<String> readBy; // uids que ya leyeron

    public Announcement() {}

    public Announcement(String title, String body, String createdBy) {
        this.title = title;
        this.body = body;
        this.createdBy = createdBy;
        this.createdAt = Timestamp.now();
    }
}
