package com.example.evently.admin;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.home.AdminHomeActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AdminVenuesActivity extends EventlyBaseActivity {
    private String name;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Admin");
        setContentView(R.layout.activity_admin_venues);
        applySystemBarPadding(findViewById(R.id.adminVenuesRoot));
        findViewById(R.id.adminVenuesAdd).setOnClickListener(v ->
                startActivity(new Intent(this, CreateVenueActivity.class)
                        .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                        .putExtra(EventlyDestination.EXTRA_USER_ROLE, "admin")));
        findViewById(R.id.adminVenuesNavDashboard).setOnClickListener(v -> startActivity(new Intent(this, AdminHomeActivity.class)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name).putExtra(EventlyDestination.EXTRA_USER_ROLE, "admin")));
        findViewById(R.id.adminVenuesNavEvents).setOnClickListener(v -> open(EventlyDestination.ADMIN_EVENTS));
        findViewById(R.id.adminVenuesNavTickets).setOnClickListener(v -> open(EventlyDestination.ADMIN_TICKETS));
        findViewById(R.id.adminVenuesNavUsers).setOnClickListener(v -> open(EventlyDestination.ADMIN_USERS));
        findViewById(R.id.adminVenuesNavProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadVenues();
    }

    private void loadVenues() {
        LinearLayout list = findViewById(R.id.adminVenuesList);
        list.removeAllViews();
        firestore.collection("venues").get().addOnSuccessListener(snapshot -> {
            List<DocumentSnapshot> venues = new ArrayList<>(snapshot.getDocuments());
            venues.sort(Comparator.comparing(v -> safeString(v.getString("name"), ""), String.CASE_INSENSITIVE_ORDER));
            if (venues.isEmpty()) { addEmpty(list); return; }
            for (DocumentSnapshot venue : venues) addCard(list, venue);
        }).addOnFailureListener(error -> Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_LONG).show());
    }

    private void addCard(LinearLayout list, DocumentSnapshot venue) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(13));
        card.setLayoutParams(params);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.addView(text(safeString(venue.getString("name"), getString(R.string.missing_event_location)), 18, R.color.evently_ink, true));
        String address = safeString(venue.getString("address"), "");
        String city = safeString(venue.getString("city"), "");
        if (!address.isEmpty() || !city.isEmpty()) {
            TextView location = text(address.isEmpty() ? city : city.isEmpty() ? address : getString(R.string.admin_venue_address_value, address, city), 13, R.color.evently_muted, false);
            location.setPadding(0, dp(6), 0, 0);
            card.addView(location);
        }
        String space = "outdoor".equals(venue.getString("spaceType")) ? getString(R.string.venue_space_outdoor) : getString(R.string.venue_space_indoor);
        String layout = "standing".equals(venue.getString("type")) ? getString(R.string.venue_layout_standing) : getString(R.string.venue_layout_seated);
        TextView types = text(space + " • " + layout, 13, R.color.evently_purple, true);
        types.setPadding(0, dp(9), 0, 0);
        card.addView(types);
        long capacity = venue.getLong("capacity") == null ? 0 : venue.getLong("capacity");
        TextView capacityView = text(getString(R.string.admin_venue_capacity, capacity), 13, R.color.evently_muted, false);
        capacityView.setPadding(0, dp(6), 0, 0);
        card.addView(capacityView);
        list.addView(card);
    }

    private void addEmpty(LinearLayout list) {
        TextView empty = text(getString(R.string.admin_venues_empty), 15, R.color.evently_muted, false);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(18), dp(34), dp(18), dp(34));
        empty.setBackgroundResource(R.drawable.admin_event_card_background);
        list.addView(empty);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(color));
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private void open(String screen) {
        LegacyScreenNavigator.open(this, screen, name, "admin");
    }
}
