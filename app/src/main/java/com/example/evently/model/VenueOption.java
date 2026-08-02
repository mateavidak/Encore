package com.example.evently.model;

public final class VenueOption {
    public final String id;
    public final String name;
    public final String type;
    public final String city;
    public final long capacity;

    public VenueOption(String id, String name, String type, String city, long capacity) {
        this.id = id; this.name = name; this.type = type; this.city = city; this.capacity = capacity;
    }

    public boolean isSeated() { return "seated".equals(type); }

    public String displayText() {
        return name + (city.isEmpty() ? "" : " - " + city) + " - " + (isSeated() ? "sedenje" : "stajanje");
    }

    public String metaText() {
        return city + " - " + (isSeated() ? "Raspored sedista" : "Stajanje")
                + (capacity > 0 ? " - kapacitet " + capacity : "");
    }
}
