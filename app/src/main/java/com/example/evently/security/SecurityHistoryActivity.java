package com.example.evently.security;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Security user's scan history, independent from MainActivity. */
public final class SecurityHistoryActivity extends EventlyBaseActivity {
    private String name;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_security_history);
        applySystemBarPadding(findViewById(R.id.securityHistoryRoot));
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Evently");
        findViewById(R.id.securityHistoryBack).setOnClickListener(v -> finish());
        findViewById(R.id.securityHistoryNavHome).setOnClickListener(v -> open(EventlyDestination.SECURITY_HOME));
        findViewById(R.id.securityHistoryNavScan).setOnClickListener(v -> open(EventlyDestination.SECURITY_SCAN));
        findViewById(R.id.securityHistoryNavProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        loadHistory();
    }

    private void open(String screen) { LegacyScreenNavigator.open(this, screen, name, "security"); }

    private void loadHistory() {
        if (auth.getUid() == null) return;
        LinearLayout list = findViewById(R.id.securityHistoryList);
        firestore.collection("scanHistory").whereEqualTo("securityId", auth.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    list.removeAllViews();
                    Map<String, List<DocumentSnapshot>> groups = new LinkedHashMap<>();
                    for (DocumentSnapshot scan : snapshot.getDocuments()) {
                        String eventId = safeString(scan.getString("eventId"), "unknown");
                        if (!groups.containsKey(eventId)) groups.put(eventId, new ArrayList<>());
                        groups.get(eventId).add(scan);
                    }
                    if (groups.isEmpty()) { addEmpty(list); return; }
                    for (List<DocumentSnapshot> scans : groups.values()) addGroup(list, scans);
                }).addOnFailureListener(error ->
                        Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_LONG).show());
    }

    private void addEmpty(LinearLayout list) {
        TextView empty = text(getString(R.string.security_profile_history_empty), 15,
                R.color.evently_muted, false);
        empty.setGravity(Gravity.CENTER); empty.setPadding(dp(18), dp(34), dp(18), dp(34));
        empty.setBackgroundResource(R.drawable.admin_event_card_background); list.addView(empty);
    }

    private void addGroup(LinearLayout list, List<DocumentSnapshot> scans) {
        if (scans.isEmpty()) return;
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(15)); card.setLayoutParams(params);
        card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(18), dp(17), dp(18), dp(17));
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.addView(text(safeString(scans.get(0).getString("eventTitle"), "Događaj"),
                19, R.color.evently_ink, true));
        TextView count = text(getString(R.string.security_history_event_count, scans.size()),
                13, R.color.evently_purple, true);
        count.setPadding(0, dp(5), 0, dp(10)); card.addView(count);
        for (DocumentSnapshot scan : scans) {
            TextView row = text("✓ " + safeString(scan.getString("section"), "—")
                    + "  ·  " + getString(R.string.security_scan_row, safeString(scan.getString("row"), "—"))
                    + "  ·  " + getString(R.string.security_scan_seat, safeString(scan.getString("seat"), "—")),
                    14, R.color.evently_muted, false);
            row.setPadding(0, dp(8), 0, dp(8)); card.addView(row);
        }
        list.addView(card);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size);
        view.setTextColor(getColor(color)); if (bold) view.setTypeface(null, Typeface.BOLD); return view;
    }
}
