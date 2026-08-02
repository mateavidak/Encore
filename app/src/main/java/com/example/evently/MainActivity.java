package com.example.evently;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.example.evently.auth.LoginActivity;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.home.AdminHomeActivity;
import com.example.evently.home.HomeActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.security.SecurityHomeActivity;
import com.google.firebase.auth.FirebaseUser;

public final class MainActivity extends EventlyBaseActivity {
    private static final long SPLASH_DURATION_MS = 1400L;
    private static final String KEY_REMEMBER_ME = "remember_me";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_LANGUAGE = "language";
    private static final String KEY_LAST_NAME = "offline_last_name";
    private static final String KEY_LAST_ROLE = "offline_last_role";

    @Override protected void onCreate(Bundle state) {
        SharedPreferences startup = getSharedPreferences(EVENTLY_PREFERENCES, MODE_PRIVATE);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(
                startup.getString(KEY_LANGUAGE, "sr")));
        AppCompatDelegate.setDefaultNightMode(startup.getBoolean(KEY_DARK_MODE, false)
                ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        setTheme(R.style.Theme_Evently);
        super.onCreate(state);
        setContentView(R.layout.activity_main);
        applySystemBarPadding(findViewById(R.id.main));
        new Handler(Looper.getMainLooper()).postDelayed(this::openInitialScreen,
                SPLASH_DURATION_MS);
    }

    private void openInitialScreen() {
        FirebaseUser user = auth.getCurrentUser();
        if (preferences.getBoolean(KEY_REMEMBER_ME, false)
                && user != null && user.isEmailVerified()) {
            loadHome(user);
            return;
        }
        if (user != null) auth.signOut();
        openLogin();
    }

    private void loadHome(FirebaseUser user) {
        firestore.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(profile -> {
                    if (Boolean.TRUE.equals(profile.getBoolean("blocked"))) {
                        auth.signOut();
                        preferences.edit().putBoolean(KEY_REMEMBER_ME, false).apply();
                        Toast.makeText(this, R.string.blocked_account_message,
                                Toast.LENGTH_LONG).show();
                        openLogin();
                        return;
                    }
                    String name = safeString(profile.getString("firstName"), "Encore");
                    String role = safeString(profile.getString("role"), "user");
                    if (!"admin".equals(role) && !"security".equals(role)) role = "user";
                    preferences.edit().putString(KEY_LAST_NAME, name).putString(KEY_LAST_ROLE, role).apply();
                    openHome(name, role);
                })
                .addOnFailureListener(error -> openHome(
                        preferences.getString(KEY_LAST_NAME, "Encore"),
                        preferences.getString(KEY_LAST_ROLE, "user")));
    }

    private void openHome(String name, String role) {
        if (!"admin".equals(role) && !"security".equals(role)) role = "user";
        Class<?> target = "admin".equals(role) ? AdminHomeActivity.class
                : "security".equals(role) ? SecurityHomeActivity.class : HomeActivity.class;
        open(target, name, role);
    }

    private void openLogin() {
        startActivity(new Intent(this, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }

    private void open(Class<?> target, String name, String role) {
        startActivity(new Intent(this, target)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, role)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        finish();
    }
}
