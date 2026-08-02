package com.example.evently.model;

public final class ScanValidationResult {
    public final String section, row, seat;
    public ScanValidationResult(String section, String row, String seat) {
        this.section = section; this.row = row; this.seat = seat;
    }
}
