package com.example.evently.core;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

/** Shared infrastructure for every Evently screen. Contains no feature UI logic. */
public abstract class EventlyBaseActivity extends AppCompatActivity {
    protected static final String EVENTLY_PREFERENCES = "evently_prefs";
    protected FirebaseAuth auth;
    protected FirebaseFirestore firestore;
    protected SharedPreferences preferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        preferences = getSharedPreferences(EVENTLY_PREFERENCES, MODE_PRIVATE);
    }

    protected final void applySystemBarPadding(View rootView) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }

    protected final int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    protected final String safeString(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }
}
