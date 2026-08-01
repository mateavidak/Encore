package com.example.evently.model;

import java.util.Date;

public final class UserUpcomingTicket {
    public final String eventId;
    public int ticketCount;
    public String title = "", date = "", time = "", venue = "", imageUri;
    public Date eventDate;
    public UserUpcomingTicket(String eventId) { this.eventId = eventId; }
}
