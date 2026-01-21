package com.octronic.plataforma.data.model;

import com.google.firebase.Timestamp;
import java.util.List;
import java.util.Map;

public class Conversation {
    public String id;
    public String title;
    public List<String> participants;
    public String lastMessage;
    public Timestamp updatedAt;
    public Map<String, Long> unreadCounts;
    public Map<String, Timestamp> lastRead;

    public Conversation() {}

    public Conversation(String id, String title, List<String> participants, String lastMessage) {
        this.id = id;
        this.title = title;
        this.participants = participants;
        this.lastMessage = lastMessage;
        this.updatedAt = Timestamp.now();
    }
}
