package com.octronic.plataforma.ui.sistemachat;

public class ChatItem {
    public String chatId;
    public String otherId;
    public String userName;
    public String lastMessage;
    public String lastTime;
    public int unreadCount;

    public ChatItem(){}

    public ChatItem(String chatId, String otherId, String userName) {
        this.chatId = chatId;
        this.otherId = otherId;
        this.userName = userName;
    }
}

