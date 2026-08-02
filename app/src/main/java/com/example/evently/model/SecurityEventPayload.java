package com.example.evently.model;
import java.io.Serializable;
public final class SecurityEventPayload implements Serializable {
    private static final long serialVersionUID = 1L;
    public final String eventId, title, date, time, venue, performer;
    public final int soldTickets;
    public SecurityEventPayload(String eventId, String title, String date, String time,
                                String venue, String performer, int soldTickets) {
        this.eventId = eventId; this.title = title; this.date = date; this.time = time;
        this.venue = venue; this.performer = performer; this.soldTickets = soldTickets;
    }
}
