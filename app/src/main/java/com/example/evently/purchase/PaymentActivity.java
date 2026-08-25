package com.example.evently.purchase;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.BuildConfig;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.data.NetworkStatus;
import com.example.evently.data.RsdFormatter;
import com.example.evently.data.SeatZones;
import com.example.evently.model.PurchasePayload;
import com.example.evently.model.SeatZone;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.stripe.android.PaymentConfiguration;
import com.stripe.android.paymentsheet.PaymentSheet;
import com.stripe.android.paymentsheet.PaymentSheetResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PaymentActivity extends EventlyBaseActivity {
    private static final String TAG = "EventlyStripe";
    private static final String STATE_PURCHASE_REQUEST_ID = "purchaseRequestId";
    private final FirebaseFunctions functions = FirebaseFunctions.getInstance("europe-west1");
    private PurchasePayload payload;
    private PaymentSheet paymentSheet;
    private String name, role, purchaseRequestId, paymentIntentId;
    private boolean purchaseInProgress;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        payload = (PurchasePayload) getIntent().getSerializableExtra(EventlyDestination.EXTRA_PURCHASE);
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Encore");
        role = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_ROLE), "user");
        purchaseRequestId = state == null ? UUID.randomUUID().toString()
                : safeString(state.getString(STATE_PURCHASE_REQUEST_ID), UUID.randomUUID().toString());
        if (payload == null) { finish(); return; }
        setContentView(R.layout.activity_payment);
        applySystemBarPadding(findViewById(R.id.paymentRoot));
        paymentSheet = new PaymentSheet(this, this::onPaymentSheetResult);
        if (BuildConfig.DEBUG) functions.useEmulator("10.0.2.2", 5001);
        bindSummary();
        findViewById(R.id.paymentBack).setOnClickListener(v -> finish());
        findViewById(R.id.paymentBuyButton).setOnClickListener(v -> startStripePayment());
    }

    private void bindSummary() {
        ((TextView) findViewById(R.id.paymentEventTitle)).setText(payload.title);
        if ("seated".equals(payload.mode)) {
            List<Integer> seats = new ArrayList<>(payload.selectedSeats);
            seats.sort(Integer::compareTo);
            StringBuilder summary = new StringBuilder(getString(R.string.my_tickets_quantity, seats.size()))
                    .append("\n").append(getString(R.string.payment_selected_seats));
            double total = 0;
            for (int index : seats) {
                int row = index / 16 + 1, number = index % 16 + 1;
                SeatZone zone = SeatZones.forRow(payload.seatZones, row);
                total += zone.price;
                summary.append("\n").append(getString(R.string.seat_row_number, row, number))
                        .append(" • ").append(zone.name).append(" ").append(SeatZones.section(number));
            }
            payload.totalPrice = total;
            ((TextView) findViewById(R.id.paymentOrderSummary)).setText(summary.toString());
            ((TextView) findViewById(R.id.paymentTotal)).setText(RsdFormatter.format(total));
        } else {
            ((TextView) findViewById(R.id.paymentOrderSummary)).setText(
                    payload.quantity + " × " + RsdFormatter.format(payload.unitPrice));
            ((TextView) findViewById(R.id.paymentTotal)).setText(
                    RsdFormatter.format(payload.unitPrice * payload.quantity));
        }
    }

    private void startStripePayment() {
        if (!NetworkStatus.isOnline(this)) {
            Toast.makeText(this, R.string.offline_purchase_requires_internet, Toast.LENGTH_LONG).show();
            return;
        }
        if (purchaseInProgress || auth.getCurrentUser() == null) return;
        setProcessing(true);
        Map<String, Object> request = new HashMap<>();
        request.put("eventId", payload.eventId);
        request.put("purchaseRequestId", purchaseRequestId);
        request.put("quantity", payload.quantity);
        request.put("selectedSeats", new ArrayList<>(payload.selectedSeats));
        request.put("totalPrice", orderTotal());
        request.put("userId", auth.getUid());
        functions.getHttpsCallable("createStripePayment").call(request)
                .addOnSuccessListener(result -> {
                    Object raw = result.getData();
                    if (!(raw instanceof Map)) { failure(R.string.payment_failed); return; }
                    Map<?, ?> data = (Map<?, ?>) raw;
                    String clientSecret = value(data.get("clientSecret"));
                    String publishableKey = value(data.get("publishableKey"));
                    paymentIntentId = value(data.get("paymentIntentId"));
                    if (!publishableKey.startsWith("pk_test_") || clientSecret.isEmpty() || paymentIntentId.isEmpty()) {
                        failure(R.string.payment_test_configuration_error);
                        return;
                    }
                    PaymentConfiguration.init(getApplicationContext(), publishableKey);
                    PaymentSheet.Configuration configuration = new PaymentSheet.Configuration.Builder(
                            getString(R.string.payment_test_merchant))
                            .allowsDelayedPaymentMethods(false)
                            .build();
                    paymentSheet.presentWithPaymentIntent(clientSecret, configuration);
                })
                .addOnFailureListener(this::functionFailure);
    }

    private void onPaymentSheetResult(PaymentSheetResult result) {
        if (result instanceof PaymentSheetResult.Completed) {
            finalizePurchase();
        } else if (result instanceof PaymentSheetResult.Canceled) {
            setProcessing(false);
            Toast.makeText(this, R.string.payment_canceled, Toast.LENGTH_SHORT).show();
        } else if (result instanceof PaymentSheetResult.Failed) {
            Log.e(TAG, "Stripe PaymentSheet failed", ((PaymentSheetResult.Failed) result).getError());
            failure(R.string.payment_failed);
        }
    }

    private void finalizePurchase() {
        if (paymentIntentId == null || paymentIntentId.isEmpty()) { failure(R.string.payment_failed); return; }
        Map<String, Object> request = new HashMap<>();
        request.put("paymentIntentId", paymentIntentId);
        request.put("userId", auth.getUid());
        functions.getHttpsCallable("finalizeStripePayment").call(request)
                .addOnSuccessListener(result -> {
                    if (BuildConfig.DEBUG) finalizeLocalDemoTicket();
                    else success();
                })
                .addOnFailureListener(this::functionFailure);
    }

    private double orderTotal() {
        return "seated".equals(payload.mode) ? payload.totalPrice : payload.unitPrice * payload.quantity;
    }

    private void finalizeLocalDemoTicket() {
        if ("seated".equals(payload.mode)) purchaseSeatedDemo(); else purchaseStandingDemo();
    }

    @SuppressWarnings("unchecked")
    private void purchaseStandingDemo() {
        DocumentReference eventRef = firestore.collection("events").document(payload.eventId);
        DocumentReference ticketRef = purchaseReference();
        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            com.google.firebase.firestore.DocumentSnapshot existing = transaction.get(ticketRef);
            if (existing.exists()) return true;
            if (!EventAvailability.isVisibleForPurchase(event)) throw aborted("EVENT_UNAVAILABLE");
            Object value = event.get("tickets");
            if (!(value instanceof Map) || !"standing".equals(String.valueOf(((Map<?, ?>) value).get("mode")))) throw aborted("INVALID_TICKET_MODE");
            Map<String, Object> tickets = (Map<String, Object>) value;
            int capacity = readInt(tickets.get("capacity"));
            if (capacity <= 0) capacity = readInt(event.get("venueCapacity"));
            int sold = Math.max(0, readInt(event.get("soldTickets")));
            if (payload.quantity < 1 || (capacity > 0 && sold + payload.quantity > capacity)) throw aborted("SOLD_OUT");
            Map<String, Object> purchase = basePurchase();
            purchase.put("quantity", payload.quantity);
            purchase.put("unitPrice", payload.unitPrice);
            purchase.put("totalPrice", payload.unitPrice * payload.quantity);
            transaction.update(eventRef, "soldTickets", sold + payload.quantity, "updatedAt", FieldValue.serverTimestamp());
            transaction.set(ticketRef, purchase);
            return false;
        }).addOnSuccessListener(v -> success()).addOnFailureListener(this::demoPurchaseFailure);
    }

    private void purchaseSeatedDemo() {
        DocumentReference eventRef = firestore.collection("events").document(payload.eventId);
        DocumentReference ticketRef = purchaseReference();
        List<Integer> seats = new ArrayList<>(payload.selectedSeats);
        seats.sort(Integer::compareTo);
        List<String> labels = new ArrayList<>(), descriptions = new ArrayList<>();
        for (int index : seats) {
            int row = index / 16 + 1, number = index % 16 + 1;
            labels.add("R" + row + "-S" + number);
            descriptions.add(getString(R.string.seat_row_number, row, number));
        }
        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            com.google.firebase.firestore.DocumentSnapshot existing = transaction.get(ticketRef);
            if (existing.exists()) return true;
            if (!EventAvailability.isVisibleForPurchase(event)) throw aborted("EVENT_UNAVAILABLE");
            Set<Integer> occupied = parseOccupied(event.get("occupiedSeats"));
            for (int seat : seats) if (occupied.contains(seat)) throw aborted("SEAT_ALREADY_TAKEN");
            List<String> updated = new ArrayList<>();
            if (event.get("occupiedSeats") instanceof List)
                for (Object item : (List<?>) event.get("occupiedSeats")) updated.add(String.valueOf(item));
            updated.addAll(labels);
            int sold = Math.max(0, readInt(event.get("soldTickets")));
            int capacity = readInt(event.get("venueCapacity"));
            if (capacity > 0 && sold + seats.size() > capacity) throw aborted("SOLD_OUT");
            Map<String, Object> purchase = basePurchase();
            purchase.put("quantity", seats.size());
            purchase.put("totalPrice", payload.totalPrice);
            purchase.put("seatLabels", labels);
            purchase.put("seatDescriptions", descriptions);
            transaction.update(eventRef, "soldTickets", sold + seats.size(), "occupiedSeats", updated, "updatedAt", FieldValue.serverTimestamp());
            transaction.set(ticketRef, purchase);
            return false;
        }).addOnSuccessListener(v -> success()).addOnFailureListener(this::demoPurchaseFailure);
    }

    private DocumentReference purchaseReference() {
        return firestore.collection("tickets").document(auth.getUid() + "_" + purchaseRequestId);
    }

    private Map<String, Object> basePurchase() {
        Map<String, Object> value = new HashMap<>();
        value.put("purchaseRequestId", purchaseRequestId);
        value.put("userId", auth.getUid());
        value.put("eventId", payload.eventId);
        value.put("eventTitle", payload.title);
        value.put("eventDate", payload.date);
        value.put("eventTime", payload.time);
        value.put("venueName", payload.venue);
        value.put("status", "active");
        value.put("paymentProvider", "stripe_test_local");
        value.put("stripePaymentIntentId", paymentIntentId);
        value.put("paymentStatus", "paid");
        value.put("purchasedAt", FieldValue.serverTimestamp());
        return value;
    }

    private FirebaseFirestoreException aborted(String text) {
        return new FirebaseFirestoreException(text, FirebaseFirestoreException.Code.ABORTED);
    }

    private void demoPurchaseFailure(Exception error) {
        Log.e(TAG, "Local demo ticket creation failed", error);
        functionFailure(error);
    }

    private Set<Integer> parseOccupied(Object value) {
        Set<Integer> result = new HashSet<>();
        if (!(value instanceof List)) return result;
        for (Object item : (List<?>) value) {
            if (item instanceof Number) { result.add(((Number) item).intValue()); continue; }
            Matcher matcher = Pattern.compile("R(\\d+)-S(\\d+)", Pattern.CASE_INSENSITIVE).matcher(String.valueOf(item));
            if (matcher.matches()) result.add((Integer.parseInt(matcher.group(1)) - 1) * 16 + Integer.parseInt(matcher.group(2)) - 1);
        }
        return result;
    }

    private int readInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value)); } catch (Exception ignored) { return 0; }
    }

    private void functionFailure(Exception error) {
        Log.e(TAG, "Stripe test purchase failed", error);
        String message = error.getMessage() == null ? "" : error.getMessage();
        if (message.contains("SEAT_ALREADY_TAKEN")) { failure(R.string.payment_seat_unavailable); return; }
        if (message.contains("SOLD_OUT")) { failure(R.string.ticket_purchase_sold_out); return; }
        if (message.contains("EVENT_UNAVAILABLE")) { failure(R.string.ticket_sale_not_active); return; }
        if (message.contains("test key") || message.contains("not configured")) {
            failure(R.string.payment_test_configuration_error); return;
        }
        failure(R.string.payment_failed);
    }

    private void success() {
        Toast.makeText(this, R.string.payment_test_success, Toast.LENGTH_LONG).show();
        LegacyScreenNavigator.open(this, EventlyDestination.TICKETS, name, role);
        finish();
    }

    private void failure(int message) {
        setProcessing(false);
        TextView error = findViewById(R.id.paymentError);
        error.setText(message);
        error.setVisibility(View.VISIBLE);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void setProcessing(boolean processing) {
        purchaseInProgress = processing;
        TextView button = findViewById(R.id.paymentBuyButton);
        button.setEnabled(!processing);
        button.setAlpha(processing ? .65f : 1f);
        button.setText(processing ? R.string.payment_processing : R.string.payment_open_test_checkout);
        if (processing) findViewById(R.id.paymentError).setVisibility(View.GONE);
    }

    private String value(Object value) { return value == null ? "" : String.valueOf(value); }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString(STATE_PURCHASE_REQUEST_ID, purchaseRequestId);
        super.onSaveInstanceState(state);
    }
}
