package com.example.evently.home;

import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.NotificationRepository;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.HomeEventCardRenderer;
import com.example.evently.ui.NotificationBellController;
import com.example.evently.ui.VinylAnimator;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import androidx.core.app.ActivityCompat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class HomeActivity extends EventlyBaseActivity {
    private ListenerRegistration badgeListener;
    private ObjectAnimator vinylAnimator;
    private String name, role;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Encore");
        role = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_ROLE), "user");
        prepareDeviceNotifications();
        if ("security".equals(role)) {
            LegacyScreenNavigator.open(this, EventlyDestination.SECURITY_HOME, name, role);
            finish(); return;
        }
        setContentView(R.layout.activity_home);
        vinylAnimator = VinylAnimator.start(findViewById(R.id.homeVinyl));
        ((TextView) findViewById(R.id.homeUserName)).setText(name);
        TextView avatar = findViewById(R.id.profileAvatar);
        avatar.setText(name.substring(0, 1).toUpperCase());
        avatar.setOnClickListener(v -> open(EventlyDestination.PROFILE));
        findViewById(R.id.navEvents).setOnClickListener(v -> open(EventlyDestination.EVENTS));
        findViewById(R.id.homeSearch).setOnClickListener(v -> open(EventlyDestination.EVENTS));
        findViewById(R.id.homeTrendingSeeAll).setOnClickListener(v -> open(EventlyDestination.EVENTS));
        findViewById(R.id.homeForYouSeeAll).setOnClickListener(v -> open(EventlyDestination.EVENTS));
        findViewById(R.id.navMyTickets).setOnClickListener(v -> open(EventlyDestination.TICKETS));
        findViewById(R.id.navFavorites).setOnClickListener(v -> open(EventlyDestination.FAVORITES));
        findViewById(R.id.navProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        if (auth.getUid() != null) badgeListener = NotificationBellController.bind(firestore, auth.getUid(),
                findViewById(R.id.homeNotificationButton), findViewById(R.id.homeNotificationBadge),
                v -> open(EventlyDestination.NOTIFICATIONS));
        loadHomeEvents();
        cacheUserTickets();
    }

    private void cacheUserTickets() {
        if (auth.getUid() == null) return;
        firestore.collection("tickets").whereEqualTo("userId", auth.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    for (DocumentSnapshot ticket : snapshot.getDocuments()) {
                        String eventId = ticket.getString("eventId");
                        if (eventId != null && !eventId.trim().isEmpty())
                            firestore.collection("events").document(eventId).get();
                    }
                });
    }

    private void loadHomeEvents() {
        LinearLayout trendingList = findViewById(R.id.homeTrendingList);
        LinearLayout forYouList = findViewById(R.id.homeForYouList);
        trendingList.removeAllViews();
        forYouList.removeAllViews();
        firestore.collection("events").get().addOnSuccessListener(snapshot -> {
            List<DocumentSnapshot> upcoming = new ArrayList<>();
            for (DocumentSnapshot event : snapshot.getDocuments())
                if (EventAvailability.isVisibleForPurchase(event)) upcoming.add(event);
            upcoming.sort(Comparator.comparing(this::eventDate));

            List<DocumentSnapshot> trending = new ArrayList<>(upcoming);
            trending.sort(Comparator.comparingInt(this::soldTickets).reversed().thenComparing(this::eventDate));
            Set<String> trendingIds = new HashSet<>();
            int trendingCount = Math.min(3, trending.size());
            for (int index = 0; index < trendingCount; index++) {
                DocumentSnapshot event = trending.get(index);
                trendingIds.add(event.getId());
                addHomeCard(trendingList, event);
            }

            int forYouCount = 0;
            for (DocumentSnapshot event : upcoming) {
                if (trendingIds.contains(event.getId())) continue;
                addHomeCard(forYouList, event);
                if (++forYouCount == 3) break;
            }
            if (forYouCount == 0 && !upcoming.isEmpty()) {
                for (int index = 0; index < Math.min(3, upcoming.size()); index++) addHomeCard(forYouList, upcoming.get(index));
            }
            if (trendingList.getChildCount() == 0) addEmpty(trendingList);
            if (forYouList.getChildCount() == 0) addEmpty(forYouList);
        }).addOnFailureListener(error -> {
            addEmpty(trendingList);
            addEmpty(forYouList);
            Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_LONG).show();
        });
    }

    private void addHomeCard(LinearLayout list, DocumentSnapshot event) {
        String id = event.getId();
        HomeEventCardRenderer.add(this, list,
                safeString(event.getString("title"), getString(R.string.generic_event)),
                safeString(event.getString("performer"), ""),
                safeString(event.getString("date"), ""),
                safeString(event.getString("time"), ""),
                safeString(event.getString("venueName"), ""),
                event.getString("imageUri"),
                () -> LegacyScreenNavigator.openEventDetails(this, id, name, "user"));
    }

    private java.util.Date eventDate(DocumentSnapshot event) {
        java.util.Date date = EventAvailability.parseDate(event.getString("date"), event.getString("time"));
        return date == null ? new java.util.Date(Long.MAX_VALUE) : date;
    }

    private int soldTickets(DocumentSnapshot event) {
        Object value = event.get("soldTickets");
        if (value instanceof Number) return ((Number) value).intValue();
        try { return Integer.parseInt(String.valueOf(value)); }
        catch (Exception ignored) { return 0; }
    }

    private void addEmpty(LinearLayout list) {
        TextView empty = new TextView(this);
        empty.setText(R.string.user_events_empty);
        empty.setTextColor(getColor(R.color.evently_muted));
        empty.setTextSize(14);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(16), dp(24), dp(16), dp(24));
        empty.setBackgroundResource(R.drawable.admin_event_card_background);
        list.addView(empty);
    }

    private void open(String screen) { LegacyScreenNavigator.open(this, screen, name, role); }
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
