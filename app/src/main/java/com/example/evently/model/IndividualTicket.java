package com.example.evently.model;

public final class IndividualTicket implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public final String eventId, uniqueCode, eventTitle, imageUri, section, seatDescription, location;
    public final int number;
    public final boolean scanned;
    public IndividualTicket(String eventId, String uniqueCode, String eventTitle, String imageUri,
                            String section, String seatDescription, String location, int number, boolean scanned) {
        this.eventId = eventId; this.uniqueCode = uniqueCode; this.eventTitle = eventTitle;
        this.imageUri = imageUri; this.section = section; this.seatDescription = seatDescription;
        this.location = location; this.number = number; this.scanned = scanned;
    }
}
