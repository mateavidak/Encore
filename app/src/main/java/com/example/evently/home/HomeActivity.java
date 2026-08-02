package com.example.evently.home;

import android.os.Bundle;
import android.widget.TextView;
import com.example.evently.R;
import com.example.evently.NotificationRepository;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.NotificationBellController;
import com.google.firebase.firestore.ListenerRegistration;
import androidx.core.app.ActivityCompat;

public final class HomeActivity extends EventlyBaseActivity {
    private ListenerRegistration badgeListener;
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
        ((TextView) findViewById(R.id.homeUserName)).setText(name);
        TextView avatar = findViewById(R.id.profileAvatar);
        avatar.setText(name.substring(0, 1).toUpperCase());
        avatar.setOnClickListener(v -> open(EventlyDestination.PROFILE));
        findViewById(R.id.navEvents).setOnClickListener(v -> open(EventlyDestination.EVENTS));
        findViewById(R.id.homeSearch).setOnClickListener(v -> open(EventlyDestination.EVENTS));
        findViewById(R.id.navMyTickets).setOnClickListener(v -> open(EventlyDestination.TICKETS));
        findViewById(R.id.navFavorites).setOnClickListener(v -> open(EventlyDestination.FAVORITES));
        findViewById(R.id.navProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        if (auth.getUid() != null) badgeListener = NotificationBellController.bind(firestore, auth.getUid(),
                findViewById(R.id.homeNotificationButton), findViewById(R.id.homeNotificationBadge),
                v -> open(EventlyDestination.NOTIFICATIONS));
    }

    private void open(String screen) { LegacyScreenNavigator.open(this, screen, name, role); }
    private void prepareDeviceNotifications() {
        if (auth.getUid() != null) NotificationRepository.registerCurrentDevice(auth.getUid());
        if (android.os.Build.VERSION.SDK_INT >= 33 && ActivityCompat.checkSelfPermission(this,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 901);
    }
    @Override protected void onDestroy() { if (badgeListener != null) badgeListener.remove(); super.onDestroy(); }
}
