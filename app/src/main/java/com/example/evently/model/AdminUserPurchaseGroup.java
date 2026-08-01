package com.example.evently.model;

public final class AdminUserPurchaseGroup {
    public final String eventId;
    public String title = "", performer = "", category = "", date = "", time = "", venue = "";
    public int quantity;
    public AdminUserPurchaseGroup(String eventId) { this.eventId = eventId; }
}
