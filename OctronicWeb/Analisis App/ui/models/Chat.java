package com.octronic.plataforma.data.model;

import com.google.firebase.Timestamp;
import java.util.List;

public class Chat {
    public String id;
    public List<String> participants; // two uids
    public String lastMessage;
    public Timestamp lastMessageAt;
    public String lastMessageSenderId;
    public Timestamp createdAt;

    public Chat() {}

    public Chat(List<String> participants) {
        this.participants = participants;
        this.createdAt = Timestamp.now();
    }
}

