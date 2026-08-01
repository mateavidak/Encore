package com.example.evently.profile;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.google.android.material.switchmaterial.SwitchMaterial;

/** Owns settings UI and preferences without depending on MainActivity. */
public final class SettingsActivity extends EventlyBaseActivity {
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_LANGUAGE = "language";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);
        applySystemBarPadding(findViewById(R.id.settingsRoot));
        findViewById(R.id.settingsBack).setOnClickListener(v -> finish());
        boolean dark = preferences.getBoolean(KEY_DARK_MODE, false);
        SwitchMaterial darkSwitch = findViewById(R.id.settingsDarkModeSwitch);
        TextView description = findViewById(R.id.settingsThemeDescription);
        darkSwitch.setChecked(dark);
        description.setText(dark ? R.string.settings_dark_active : R.string.settings_light_active);
        darkSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (checked == preferences.getBoolean(KEY_DARK_MODE, false)) return;
            preferences.edit().putBoolean(KEY_DARK_MODE, checked).apply();
            AppCompatDelegate.setDefaultNightMode(checked
                    ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });
        String language = preferences.getString(KEY_LANGUAGE, "sr");
        bindLanguage(findViewById(R.id.settingsLanguageSerbian), "sr".equals(language));
        bindLanguage(findViewById(R.id.settingsLanguageEnglish), "en".equals(language));
        findViewById(R.id.settingsLanguageSerbian).setOnClickListener(v -> changeLanguage("sr"));
        findViewById(R.id.settingsLanguageEnglish).setOnClickListener(v -> changeLanguage("en"));
    }

    private void bindLanguage(TextView option, boolean selected) {
        option.setBackgroundResource(selected ? R.drawable.admin_events_filter_selected
                : R.drawable.admin_events_filter_unselected);
        option.setTextColor(selected ? Color.WHITE : getColor(R.color.evently_ink));
    }

    private void changeLanguage(String language) {
        if (language.equals(preferences.getString(KEY_LANGUAGE, "sr"))) return;
        preferences.edit().putString(KEY_LANGUAGE, language).apply();
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language));
    }
}
