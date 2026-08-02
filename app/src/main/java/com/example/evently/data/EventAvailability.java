package com.example.evently.data;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class EventAvailability {
    private EventAvailability() {}
    public static boolean isVisibleForPurchase(DocumentSnapshot event) {
        if (!"published".equals(event.getString("status")) || !isSaleOpen(event)) return false;
        Date start = parseDate(event.getString("date"), event.getString("time"));
        return start == null || start.after(new Date());
    }
    public static boolean isSaleOpen(DocumentSnapshot event) {
        String status = event.getString("saleStatus");
        if (status == null || "active".equals(status)) return true;
        if (!"scheduled".equals(status)) return false;
        Timestamp start = event.getTimestamp("saleStartsAt");
        return start != null && start.toDate().getTime() <= System.currentTimeMillis();
    }
    public static Date parseDate(String date, String time) {
        if (date == null) return null;
        String value = date.trim() + " " + (time == null || time.trim().isEmpty() ? "00:00" : time.trim());
        for (String pattern : new String[]{"dd/MM/yyyy HH:mm", "dd.MM.yyyy. HH:mm", "dd.MM.yyyy HH:mm", "yyyy-MM-dd HH:mm"})
            try { return new SimpleDateFormat(pattern, Locale.US).parse(value); } catch (Exception ignored) {}
        return null;
    }
}
