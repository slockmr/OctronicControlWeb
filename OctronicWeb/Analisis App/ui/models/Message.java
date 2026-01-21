package com.octronic.plataforma.data.model;

import com.google.firebase.Timestamp;

public class Message {
    public String id;
    public String clientId; // temporary client id for optimistic UI mapping
    public String senderId;
    public String receiverId;
    public String text;
    public Timestamp createdAt;
    public Timestamp readAt;
    public String type; // e.g. "text"

    public Message() {}

    public Message(String senderId, String receiverId, String text) {
        this.senderId = senderId;
        this.receiverId = receiverId;
        this.text = text;
        this.type = "text";
        // createdAt will be set by serverTimestamp in Firestore
    }

    // Convenience constructor used by some UI code: only senderId + text (receiver can be filled later)
    public Message(String senderId, String text) {
        this.senderId = senderId;
        this.text = text;
        this.type = "text";
    }
}
