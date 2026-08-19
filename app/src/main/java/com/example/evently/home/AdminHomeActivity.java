package com.example.evently.home;

import android.animation.ObjectAnimator;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;

import com.example.evently.NotificationRepository;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.NotificationBellController;
import com.example.evently.ui.VinylAnimator;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AdminHomeActivity extends EventlyBaseActivity {
    private ListenerRegistration badgeListener;
    private ObjectAnimator vinylAnimator;
    private final List<DocumentSnapshot> events = new ArrayList<>();
    private String name;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_admin_home);
        vinylAnimator = VinylAnimator.start(findViewById(R.id.adminHomeVinyl));
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Admin");
        prepareDeviceNotifications();
        ((TextView) findViewById(R.id.adminGreeting)).setText(getString(R.string.admin_home_greeting, name));
        TextView avatar = findViewById(R.id.adminProfileAvatar);
        avatar.setText(name.substring(0, 1).toUpperCase());
        avatar.setOnClickListener(v -> open(EventlyDestination.PROFILE));
        findViewById(R.id.navAdminProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        findViewById(R.id.adminCreateEventAction).setOnClickListener(v -> open(EventlyDestination.CREATE_EVENT));
        findViewById(R.id.adminViewMoreEvents).setOnClickListener(v -> open(EventlyDestination.ADMIN_EVENTS));
        findViewById(R.id.navAdminEvents).setOnClickListener(v -> open(EventlyDestination.ADMIN_EVENTS));
        findViewById(R.id.navAdminTickets).setOnClickListener(v -> open(EventlyDestination.ADMIN_TICKETS));
        findViewById(R.id.navAdminUsers).setOnClickListener(v -> open(EventlyDestination.ADMIN_USERS));
        if (auth.getUid() != null) badgeListener = NotificationBellController.bind(firestore, auth.getUid(),
                findViewById(R.id.adminNotificationButton), findViewById(R.id.adminNotificationBadge),
                v -> open(EventlyDestination.NOTIFICATIONS));
        loadDashboard();
    }

    private void loadDashboard() {
        firestore.collection("events").get().addOnSuccessListener(snapshot -> {
            events.clear();
            events.addAll(snapshot.getDocuments());
            events.sort(Comparator.comparing(event -> {
                java.util.Date date = EventAvailability.parseDate(event.getString("date"), event.getString("time"));
                return date == null ? new java.util.Date(Long.MAX_VALUE) : date;
            }));
            updateStats();
            renderEvents();
        }).addOnFailureListener(error -> Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_LONG).show());
    }

    private void updateStats() {
        int published = 0, drafts = 0, archived = 0;
        for (DocumentSnapshot event : events) {
            String status = status(event);
            if ("published".equals(status)) published++;
            else if ("draft".equals(status)) drafts++;
            else if ("archived".equals(status)) archived++;
        }
        setText(R.id.adminStatAll, String.valueOf(events.size()));
        setText(R.id.adminStatPublished, String.valueOf(published));
        setText(R.id.adminStatDrafts, String.valueOf(drafts));
        setText(R.id.adminStatArchived, String.valueOf(archived));
    }

    private void renderEvents() {
        LinearLayout list = findViewById(R.id.adminDashboardEventsList);
        list.removeAllViews();
        int shown = 0;
        java.util.Date now = new java.util.Date();
        for (DocumentSnapshot event : events) {
            String status = status(event);
            java.util.Date eventDate = EventAvailability.parseDate(event.getString("date"), event.getString("time"));
            if (eventDate == null || eventDate.before(now) || "completed".equals(status) || "archived".equals(status)) continue;
            addEventCard(list, event, status);
            if (++shown == 3) break;
        }
        if (shown == 0) {
            TextView empty = text(getString(R.string.admin_home_no_upcoming_events), 14, R.color.evently_muted, false);
            empty.setBackgroundResource(R.drawable.admin_event_card_background);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(16), dp(30), dp(16), dp(30));
            list.addView(empty);
        }
    }

    private void addEventCard(LinearLayout list, DocumentSnapshot event, String status) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.setMargins(0, 0, 0, dp(13));
        card.setLayoutParams(cardParams);
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(10), dp(10), dp(12), dp(10));
        card.setOnClickListener(v -> LegacyScreenNavigator.openAdminEntity(this,
                EventlyDestination.ADMIN_EVENT_DETAILS, event.getId(), name));

        FrameLayout artwork = new FrameLayout(this);
        LinearLayout.LayoutParams artworkParams = new LinearLayout.LayoutParams(dp(138), dp(118));
        artworkParams.setMargins(0, 0, dp(12), 0);
        artwork.setLayoutParams(artworkParams);

        ImageView record = new ImageView(this);
        FrameLayout.LayoutParams recordParams = new FrameLayout.LayoutParams(dp(94), dp(94), Gravity.CENTER_VERTICAL | Gravity.END);
        record.setLayoutParams(recordParams);
        record.setAlpha(0.92f);
        record.setImageResource(R.drawable.encore_vinyl);

        ImageView image = new ImageView(this);
        FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(dp(104), dp(118), Gravity.START | Gravity.CENTER_VERTICAL);
        image.setLayoutParams(imageParams);
        image.setBackgroundResource(R.drawable.admin_event_thumbnail_background);
        image.setClipToOutline(true);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        String imageUri = event.getString("imageUri");
        if (imageUri != null && !imageUri.trim().isEmpty()) image.setImageURI(Uri.parse(imageUri));
        else {
            image.setImageResource(R.drawable.create_event_tickets_illustration);
            int padding = dp(16);
            image.setPadding(padding, padding, padding, padding);
        }

        artwork.addView(record);
        artwork.addView(image);

        LinearLayout content = new LinearLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(safeString(event.getString("title"), getString(R.string.generic_event)), 17, R.color.evently_ink, true);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        TextView badge = text(statusLabel(status), 10, statusColor(status), true);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(8), dp(5), dp(8), dp(5));
        badge.setBackgroundResource(statusBackground(status));
        titleRow.addView(title);
        titleRow.addView(badge);
        content.addView(titleRow);

        String performer = safeString(event.getString("performer"), "");
        if (!performer.isEmpty()) content.addView(meta(performer, 5));
        String date = safeString(event.getString("date"), "");
        String time = safeString(event.getString("time"), "");
        content.addView(meta(date + (time.isEmpty() ? "" : " · " + time), 6));
        content.addView(meta(safeString(event.getString("venueName"), ""), 4));

        int sold = readInt(event.get("soldTickets"));
        int capacity = readInt(event.get("venueCapacity"));
        TextView soldText = text(getString(R.string.admin_home_sold, sold, Math.max(capacity, sold)), 12, R.color.evently_ink, false);
        soldText.setPadding(0, dp(9), 0, dp(3));
        content.addView(soldText);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(Math.max(1, capacity));
        progress.setProgress(Math.min(sold, Math.max(1, capacity)));
        progress.setProgressTintList(getColorStateList(R.color.evently_purple));
        progress.setProgressBackgroundTintList(getColorStateList(R.color.evently_light_lavender));
        progress.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(6)));
        content.addView(progress);
        card.addView(artwork);
        card.addView(content);
        list.addView(card);
    }

    private TextView meta(String value, int top) {
        TextView view = text(value, 12, R.color.evently_muted, false);
        view.setPadding(0, dp(top), 0, 0);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(color));
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private String status(DocumentSnapshot event) {
        return safeString(event.getString("status"), "draft");
    }

    private int statusBackground(String value) {
        if ("published".equals(value)) return R.drawable.admin_events_status_published;
        if ("completed".equals(value)) return R.drawable.admin_events_status_completed;
        if ("archived".equals(value)) return R.drawable.admin_events_status_archived;
        return R.drawable.admin_events_status_draft;
    }

    private String statusLabel(String value) {
        if ("published".equals(value)) return getString(R.string.filter_published);
        if ("completed".equals(value)) return getString(R.string.filter_completed);
        if ("archived".equals(value)) return getString(R.string.filter_archived);
        return getString(R.string.filter_draft);
    }

    private int statusColor(String value) {
        if ("published".equals(value)) return R.color.evently_success;
        if ("archived".equals(value)) return R.color.evently_error;
        if ("completed".equals(value)) return R.color.evently_muted;
        return R.color.evently_purple;
    }

    private int readInt(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value)); }
        catch (Exception ignored) { return 0; }
    }

    private void setText(int id, String value) { ((TextView) findViewById(id)).setText(value); }
    private void open(String screen) { LegacyScreenNavigator.open(this, screen, name, "admin"); }

    private void prepareDeviceNotifications() {
        if (auth.getUid() != null) NotificationRepository.registerCurrentDevice(auth.getUid());
        if (android.os.Build.VERSION.SDK_INT >= 33 && ActivityCompat.checkSelfPermission(this,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 901);
    }

    @Override protected void onDestroy() {
        if (vinylAnimator != null) vinylAnimator.cancel();
        if (badgeListener != null) badgeListener.remove();
        super.onDestroy();
    }
}
