package com.example.evently.core;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.example.evently.R;
import com.example.evently.data.NetworkStatus;

public abstract class EventlyBaseActivity extends AppCompatActivity {
    protected static final String EVENTLY_PREFERENCES = "evently_prefs";
    protected FirebaseAuth auth;
    protected FirebaseFirestore firestore;
    protected SharedPreferences preferences;
    private boolean offlineNoticeShown;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        preferences = getSharedPreferences(EVENTLY_PREFERENCES, MODE_PRIVATE);
    }

    @Override protected void onResume() {
        super.onResume();
        if (!NetworkStatus.isOnline(this) && !offlineNoticeShown) {
            offlineNoticeShown = true;
            Toast.makeText(this, R.string.offline_mode_active, Toast.LENGTH_LONG).show();
        } else if (NetworkStatus.isOnline(this)) offlineNoticeShown = false;
    }

    protected final void applySystemBarPadding(View rootView) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            boolean persistentNavigation = hasPersistentBottomNavigation(view.getId());
            view.setPadding(persistentNavigation ? 0 : bars.left, bars.top,
                    persistentNavigation ? 0 : bars.right,
                    persistentNavigation ? 0 : bars.bottom);
            return insets;
        });
    }

    private boolean hasPersistentBottomNavigation(int rootId) {
        return rootId == R.id.profileRoot
                || rootId == R.id.userEventsRoot
                || rootId == R.id.userFavoritesRoot
                || rootId == R.id.userTicketsRoot
                || rootId == R.id.userEventDetailsRoot
                || rootId == R.id.adminEventsRoot
                || rootId == R.id.adminEventDetailsRoot
                || rootId == R.id.adminTicketSalesRoot
                || rootId == R.id.adminUsersRoot
                || rootId == R.id.adminVenuesRoot
                || rootId == R.id.createEventRoot
                || rootId == R.id.securityScanRoot
                || rootId == R.id.securityHistoryRoot
                || rootId == R.id.securityEventDetailsRoot;
    }

    protected final int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    protected final String safeString(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }
}
