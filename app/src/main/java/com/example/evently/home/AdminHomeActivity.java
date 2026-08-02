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
import java.text.DateFormatSymbols;
import java.util.Calendar;
import java.util.Locale;

public final class AdminHomeActivity extends EventlyBaseActivity {
    private final Calendar calendar = Calendar.getInstance();
    private ListenerRegistration badgeListener;
    private String name;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_admin_home);
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Evently");
        prepareDeviceNotifications();
        ((TextView) findViewById(R.id.adminUserName)).setText(name);
        TextView avatar = findViewById(R.id.adminProfileAvatar);
        avatar.setText(name.substring(0, 1).toUpperCase());
        avatar.setOnClickListener(v -> open(EventlyDestination.PROFILE));
        findViewById(R.id.navAdminProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        findViewById(R.id.adminCreateEventAction).setOnClickListener(v -> open(EventlyDestination.CREATE_EVENT));
        findViewById(R.id.navAdminEvents).setOnClickListener(v -> open(EventlyDestination.ADMIN_EVENTS));
        findViewById(R.id.navAdminTickets).setOnClickListener(v -> open(EventlyDestination.ADMIN_TICKETS));
        findViewById(R.id.navAdminUsers).setOnClickListener(v -> open(EventlyDestination.ADMIN_USERS));
        setupCalendar();
        if (auth.getUid() != null) badgeListener = NotificationBellController.bind(firestore, auth.getUid(),
                findViewById(R.id.adminNotificationButton), findViewById(R.id.adminNotificationBadge),
                v -> open(EventlyDestination.NOTIFICATIONS));
    }

    private void open(String screen) { LegacyScreenNavigator.open(this, screen, name, "admin"); }
    private void prepareDeviceNotifications() {
        if (auth.getUid() != null) NotificationRepository.registerCurrentDevice(auth.getUid());
        if (android.os.Build.VERSION.SDK_INT >= 33 && ActivityCompat.checkSelfPermission(this,
                android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 901);
    }
    private void setupCalendar() {
        calendar.set(Calendar.DAY_OF_MONTH, 1); updateCalendar();
        findViewById(R.id.adminCalendarPrevious).setOnClickListener(v -> { calendar.add(Calendar.MONTH, -1); updateCalendar(); });
        findViewById(R.id.adminCalendarNext).setOnClickListener(v -> { calendar.add(Calendar.MONTH, 1); updateCalendar(); });
    }
    private void updateCalendar() {
        int month = calendar.get(Calendar.MONTH), year = calendar.get(Calendar.YEAR);
        ((TextView) findViewById(R.id.adminCalendarTitle)).setText(new DateFormatSymbols(Locale.getDefault()).getMonths()[month] + " " + year);
        int firstDay = calendar.get(Calendar.DAY_OF_WEEK);
        int firstCell = firstDay == Calendar.SUNDAY ? 6 : firstDay - Calendar.MONDAY;
        int days = calendar.getActualMaximum(Calendar.DAY_OF_MONTH);
        for (int i = 1; i <= 42; i++) {
            TextView cell = findViewById(getResources().getIdentifier("adminCalendarDay" + i, "id", getPackageName()));
            int day = i - firstCell;
            if (day < 1 || day > days) { cell.setText(""); cell.setAlpha(.35f); cell.setBackgroundResource(R.drawable.admin_calendar_day_background); cell.setTextColor(getColor(R.color.evently_muted)); }
            else { cell.setText(String.valueOf(day)); cell.setAlpha(1f); boolean event = day == 10 || day == 12 || day == 16 || day == 20 || day == 27;
                cell.setBackgroundResource(event ? R.drawable.admin_calendar_event_day_background : R.drawable.admin_calendar_day_background);
                cell.setTextColor(getColor(event ? R.color.white : R.color.evently_muted)); }
        }
    }
    @Override protected void onDestroy() { if (badgeListener != null) badgeListener.remove(); super.onDestroy(); }
}
