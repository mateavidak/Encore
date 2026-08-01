package com.example.evently.navigation;

import android.app.Activity;
import android.content.Intent;
import com.example.evently.MainActivity;

/** Temporary bridge removed as each remaining feature receives its own Activity. */
public final class LegacyScreenNavigator {
    private LegacyScreenNavigator() {}
    public static void open(Activity source, String screen, String name, String role) {
        source.startActivity(new Intent(source, MainActivity.class)
                .putExtra(EventlyDestination.EXTRA_SCREEN, screen)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, role));
    }
}
