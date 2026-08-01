package com.example.evently.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** Immutable-enough navigation data for the ticket purchase flow. */
public final class PurchasePayload implements Serializable {
    private static final long serialVersionUID = 1L;
    public String mode, eventId, title, date, time, venue;
    public double unitPrice, totalPrice;
    public int quantity, available;
    public int capacity;
    public ArrayList<SeatZone> seatZones = new ArrayList<>();
    public ArrayList<Integer> selectedSeats = new ArrayList<>();
    public ArrayList<Integer> occupiedSeats = new ArrayList<>();

    public static PurchasePayload seatSelection(String eventId, String title, String date, String time,
                                                String venue, int capacity, List<SeatZone> zones,
                                                java.util.Set<Integer> occupied, java.util.Set<Integer> selected) {
        PurchasePayload value = base("seat_selection", eventId, title, date, time, venue);
        value.capacity = capacity; value.seatZones.addAll(zones);
        value.occupiedSeats.addAll(occupied); value.selectedSeats.addAll(selected); return value;
    }

    public static PurchasePayload standing(String eventId, String title, String date, String time,
                                           String venue, double unitPrice, int available, int quantity) {
        PurchasePayload value = base("standing", eventId, title, date, time, venue);
        value.unitPrice = unitPrice; value.available = available; value.quantity = quantity;
        return value;
    }

    public static PurchasePayload seated(String eventId, String title, String date, String time,
                                         String venue, List<SeatZone> zones, List<Integer> seats, double total) {
        PurchasePayload value = base("seated", eventId, title, date, time, venue);
        value.seatZones.addAll(zones); value.selectedSeats.addAll(seats); value.totalPrice = total;
        return value;
    }

    private static PurchasePayload base(String mode, String eventId, String title, String date,
                                        String time, String venue) {
        PurchasePayload value = new PurchasePayload();
        value.mode = mode; value.eventId = eventId; value.title = title; value.date = date;
        value.time = time; value.venue = venue; return value;
    }
}
