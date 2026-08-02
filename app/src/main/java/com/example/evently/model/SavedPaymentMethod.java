package com.example.evently.model;

public final class SavedPaymentMethod {
    public final String id;
    public final String cardholder;
    public final String last4;
    public final String expiry;

    public SavedPaymentMethod(String id, String cardholder, String last4, String expiry) {
        this.id = id; this.cardholder = cardholder; this.last4 = last4; this.expiry = expiry;
    }

    public String displayText() { return "•••• " + last4 + " • " + expiry; }
}
