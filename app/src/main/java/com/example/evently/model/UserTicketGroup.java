package com.example.evently.model;

import java.util.ArrayList;
import java.util.List;

public final class UserTicketGroup {
    public String eventId = "", title = "", date = "", time = "", venue = "";
    public int quantity;
    public double totalPrice;
    public final List<String> seatDescriptions = new ArrayList<>();
}
