package com.example.evently.model;

public final class SeatZone implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    public final String key;
    public final String name;
    public final int startRow;
    public final int endRow;
    public double price;

    public SeatZone(String key, String name, int startRow, int endRow) {
        this.key = key; this.name = name; this.startRow = startRow; this.endRow = endRow;
    }

    public boolean containsRow(int row) { return row >= startRow && row <= endRow; }
}
