package com.example.evently.security;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;

import com.example.evently.R;
import com.example.evently.SecurityCaptureActivity;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.data.NetworkStatus;
import com.example.evently.model.ScanValidationResult;
import com.example.evently.model.SeatZone;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Source;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SecurityScanActivity extends EventlyBaseActivity {
    private ActivityResultLauncher<ScanOptions> scanner;
    private String name;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        scanner = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() != null) validateTicket(result.getContents());
        });
        setContentView(R.layout.activity_security_scan);
        applySystemBarPadding(findViewById(R.id.securityScanRoot));
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Encore");
        findViewById(R.id.securityScanNavHome).setOnClickListener(v -> open(EventlyDestination.SECURITY_HOME));
        findViewById(R.id.securityScanNavProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        findViewById(R.id.securityScanButton).setOnClickListener(v -> launchScanner());
    }

    private void open(String screen) { LegacyScreenNavigator.open(this, screen, name, "security"); }

    private void launchScanner() {
        ScanOptions options = new ScanOptions();
        options.setPrompt(getString(R.string.security_scan_subtitle)); options.setBeepEnabled(true);
        options.setOrientationLocked(true); options.setCaptureActivity(SecurityCaptureActivity.class);
        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE); scanner.launch(options);
    }

    private void validateTicket(String qr) {
        String[] parts = qr.split("\\|", -1);
        if (parts.length != 3 || !"EVENTLY".equals(parts[0])) { failure(R.string.security_scan_invalid); return; }
        String eventId = parts[1], code = parts[2];
        int separator = code.lastIndexOf('-');
        if (eventId.isEmpty() || separator <= 0 || separator == code.length() - 1) { failure(R.string.security_scan_invalid); return; }
        String ticketId = code.substring(0, separator);
        final int index;
        try { index = Integer.parseInt(code.substring(separator + 1)); }
        catch (NumberFormatException error) { failure(R.string.security_scan_invalid); return; }
        setLoading();
        com.google.firebase.firestore.DocumentReference ticketRef = firestore.collection("tickets").document(ticketId);
        com.google.firebase.firestore.DocumentReference eventRef = firestore.collection("events").document(eventId);
        com.google.firebase.firestore.DocumentReference historyRef = firestore.collection("scanHistory").document(code);
        if (!NetworkStatus.isOnline(this)) {
            validateOffline(eventId, code, ticketId, index, ticketRef, eventRef, historyRef);
            return;
        }
        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot ticket = transaction.get(ticketRef);
            if (!ticket.exists() || !eventId.equals(ticket.getString("eventId"))) throw scanError("not_found");
            int quantity = Math.max(1, integer(ticket.get("quantity")));
            if (index < 0 || index >= quantity) throw scanError("not_found");
            if (!"active".equals(safeString(ticket.getString("status"), "active"))) throw scanError("inactive");
            List<?> scanned = ticket.get("scannedTicketCodes") instanceof List
                    ? (List<?>) ticket.get("scannedTicketCodes") : new ArrayList<>();
            if (scanned.contains(code)) throw scanError("used");
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            if (!event.exists()) throw scanError("not_found");
            Date start = parseDate(event.getString("date"), event.getString("time"));
            if (start == null) throw scanError("time_invalid");
            Date now = new Date();
            if (now.before(new Date(start.getTime() - 30L * 60L * 1000L))) throw scanError("too_early");
            if (!now.before(start)) throw scanError("event_started");
            List<?> labels = ticket.get("seatLabels") instanceof List ? (List<?>) ticket.get("seatLabels") : new ArrayList<>();
            int[] position = parseSeat(index < labels.size() ? String.valueOf(labels.get(index)) : "");
            String section = getString(R.string.ticket_general_admission), row = "—", seat = "—";
            if (position[0] > 0) {
                SeatZone zone = zoneForRow(buildZones(Math.max(1, integer(event.get("venueCapacity")))), position[0]);
                section = zone.name + " " + seatSection(position[1]); row = String.valueOf(position[0]); seat = String.valueOf(position[1]);
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("scannedTicketCodes", FieldValue.arrayUnion(code));
            updates.put("lastScannedAt", FieldValue.serverTimestamp());
            FirebaseUser user = auth.getCurrentUser();
            if (user != null) updates.put("lastScannedBy", user.getUid());
            if (scanned.size() + 1 >= quantity) updates.put("status", "scanned");
            transaction.update(ticketRef, updates); transaction.update(eventRef, "scannedTickets", FieldValue.increment(1));
            Map<String, Object> history = new HashMap<>();
            history.put("securityId", user == null ? "" : user.getUid()); history.put("ticketId", ticketId);
            history.put("ticketCode", code); history.put("eventId", eventId);
            history.put("eventTitle", safeString(ticket.getString("eventTitle"), "Događaj"));
            history.put("section", section); history.put("row", row); history.put("seat", seat);
            history.put("scannedAt", FieldValue.serverTimestamp()); transaction.set(historyRef, history);
            return new ScanValidationResult(section, row, seat);
        }).addOnSuccessListener(this::success).addOnFailureListener(error -> {
            if (isUnavailable(error)) validateOffline(eventId, code, ticketId, index, ticketRef, eventRef, historyRef);
            else handleFailure(error);
        });
    }

    private void validateOffline(String eventId, String code, String ticketId, int index,
                                 com.google.firebase.firestore.DocumentReference ticketRef,
                                 com.google.firebase.firestore.DocumentReference eventRef,
                                 com.google.firebase.firestore.DocumentReference historyRef) {
        ticketRef.get(Source.CACHE).addOnSuccessListener(ticket -> {
            if (!ticket.exists() || !eventId.equals(ticket.getString("eventId"))) { failure(R.string.security_scan_offline_not_cached); return; }
            int quantity = Math.max(1, integer(ticket.get("quantity")));
            if (index < 0 || index >= quantity) { failure(R.string.security_scan_not_found); return; }
            if (!"active".equals(safeString(ticket.getString("status"), "active"))) { failure(R.string.security_scan_inactive); return; }
            List<?> scanned = ticket.get("scannedTicketCodes") instanceof List ? (List<?>) ticket.get("scannedTicketCodes") : new ArrayList<>();
            if (scanned.contains(code)) { failure(R.string.security_scan_used); return; }
            eventRef.get(Source.CACHE).addOnSuccessListener(event -> {
                if (!event.exists()) { failure(R.string.security_scan_offline_not_cached); return; }
                Date start = EventAvailability.parseDate(event.getString("date"), event.getString("time"));
                if (start == null) { failure(R.string.security_scan_time_invalid); return; }
                Date now = new Date();
                if (now.before(new Date(start.getTime() - 30L * 60L * 1000L))) { failure(R.string.security_scan_too_early); return; }
                if (!now.before(start)) { failure(R.string.security_scan_event_started); return; }
                List<?> labels = ticket.get("seatLabels") instanceof List ? (List<?>) ticket.get("seatLabels") : new ArrayList<>();
                int[] position = parseSeat(index < labels.size() ? String.valueOf(labels.get(index)) : "");
                String section = getString(R.string.ticket_general_admission), row = "—", seat = "—";
                if (position[0] > 0) {
                    SeatZone zone = zoneForRow(buildZones(Math.max(1, integer(event.get("venueCapacity")))), position[0]);
                    section = zone.name + " " + seatSection(position[1]); row = String.valueOf(position[0]); seat = String.valueOf(position[1]);
                }
                FirebaseUser user = auth.getCurrentUser();
                Map<String,Object> ticketUpdates = new HashMap<>();
                ticketUpdates.put("scannedTicketCodes", FieldValue.arrayUnion(code));
                ticketUpdates.put("lastScannedAt", FieldValue.serverTimestamp());
                if (user != null) ticketUpdates.put("lastScannedBy", user.getUid());
                if (scanned.size() + 1 >= quantity) ticketUpdates.put("status", "scanned");
                Map<String,Object> history = new HashMap<>();
                history.put("securityId", user == null ? "" : user.getUid()); history.put("ticketId", ticketId);
                history.put("ticketCode", code); history.put("eventId", eventId);
                history.put("eventTitle", safeString(ticket.getString("eventTitle"), "Događaj"));
                history.put("section", section); history.put("row", row); history.put("seat", seat);
                history.put("scannedAt", FieldValue.serverTimestamp());
                com.google.firebase.firestore.WriteBatch batch = firestore.batch();
                batch.update(ticketRef, ticketUpdates);
                batch.update(eventRef, "scannedTickets", FieldValue.increment(1));
                batch.set(historyRef, history);
                ScanValidationResult result = new ScanValidationResult(section, row, seat);
                batch.commit().addOnSuccessListener(unused -> success(result)).addOnFailureListener(this::handleFailure);
            }).addOnFailureListener(error -> failure(R.string.security_scan_offline_not_cached));
        }).addOnFailureListener(error -> failure(R.string.security_scan_offline_not_cached));
    }

    private boolean isUnavailable(Exception error) {
        Throwable value = error;
        while (value != null) {
            if (value instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) value).getCode() == FirebaseFirestoreException.Code.UNAVAILABLE) return true;
            value = value.getCause();
        }
        return false;
    }

    private void setLoading() {
        TextView title = findViewById(R.id.securityScanResultTitle), message = findViewById(R.id.securityScanResultMessage);
        MaterialButton button = findViewById(R.id.securityScanButton);
        title.setVisibility(View.VISIBLE); message.setVisibility(View.VISIBLE); title.setText(R.string.login_loading);
        message.setText(""); button.setEnabled(false);
    }

    private void success(ScanValidationResult result) {
        TextView title = findViewById(R.id.securityScanResultTitle), message = findViewById(R.id.securityScanResultMessage);
        MaterialButton button = findViewById(R.id.securityScanButton);
        title.setText(R.string.security_scan_success); title.setTextColor(getColor(R.color.evently_success));
        message.setText(getString(R.string.security_scan_section, result.section) + "\n"
                + getString(R.string.security_scan_row, result.row) + "\n" + getString(R.string.security_scan_seat, result.seat));
        button.setEnabled(true); button.setText(R.string.security_scan_again);
    }

    private void handleFailure(Exception error) {
        Throwable cause = error; while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
        String code = safeString(error.getMessage(), "") + " " + safeString(cause.getMessage(), "");
        if (code.contains("used")) failure(R.string.security_scan_used);
        else if (code.contains("inactive")) failure(R.string.security_scan_inactive);
        else if (code.contains("not_found")) failure(R.string.security_scan_not_found);
        else if (code.contains("too_early")) failure(R.string.security_scan_too_early);
        else if (code.contains("time_invalid")) failure(R.string.security_scan_time_invalid);
        else if (code.contains("event_started")) failure(R.string.security_scan_event_started);
        else if ((error instanceof FirebaseFirestoreException && ((FirebaseFirestoreException) error).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                || (cause instanceof FirebaseFirestoreException && ((FirebaseFirestoreException) cause).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED))
            failure(R.string.security_scan_permission_error);
        else failure(R.string.security_scan_error);
    }

    private void failure(int messageId) {
        TextView title = findViewById(R.id.securityScanResultTitle), message = findViewById(R.id.securityScanResultMessage);
        MaterialButton button = findViewById(R.id.securityScanButton);
        title.setVisibility(View.VISIBLE); message.setVisibility(View.VISIBLE); title.setText(R.string.security_scan_failed);
        title.setTextColor(getColor(R.color.evently_error)); message.setText(messageId);
        button.setEnabled(true); button.setText(R.string.security_scan_again);
    }

    private FirebaseFirestoreException scanError(String code) { return new FirebaseFirestoreException("scan_" + code, FirebaseFirestoreException.Code.ABORTED); }
    private int integer(Object value) { return value instanceof Number ? ((Number) value).intValue() : 0; }
    private int[] parseSeat(String value) { try { if (!value.matches("R\\d+-S\\d+")) return new int[]{0,0}; String[] p=value.substring(1).split("-S"); return new int[]{Integer.parseInt(p[0]),Integer.parseInt(p[1])}; } catch(Exception e){ return new int[]{0,0}; } }
    private String seatSection(int number) { return number <= 5 ? "A" : number <= 11 ? "B" : "C"; }
    private SeatZone zoneForRow(List<SeatZone> zones, int row) { for (SeatZone z:zones) if(z.containsRow(row)) return z; return zones.get(zones.size()-1); }
    private List<SeatZone> buildZones(int capacity) {
        int rows = Math.max(1, (int) Math.ceil(capacity / 16d));
        List<SeatZone> zones = new ArrayList<>();
        zones.add(new SeatZone("vip", "VIP", 1, Math.min(10, rows)));
        if (rows <= 10) return zones;
        zones.add(new SeatZone("parter", "Parter", 11, Math.min(30, rows)));
        if (rows <= 30) return zones;
        int balconyStart = Math.max(31, rows - 19), start = 31, number = 1;
        while (start < balconyStart) {
            int end = Math.min(start + 19, balconyStart - 1);
            zones.add(new SeatZone("zone_" + number, "Zona " + number, start, end));
            start = end + 1; number++;
        }
        zones.add(new SeatZone("balcony", "Balkon", balconyStart, rows));
        return zones;
    }
    private Date parseDate(String date, String time) { if(date==null)return null; String[] patterns={"dd/MM/yyyy HH:mm","dd.MM.yyyy HH:mm","yyyy-MM-dd HH:mm"}; for(String p:patterns)try{return new SimpleDateFormat(p,Locale.US).parse(date.trim()+" "+safeString(time,"00:00").trim());}catch(Exception ignored){} return null; }
}
