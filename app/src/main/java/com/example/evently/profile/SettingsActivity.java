package com.example.evently.profile;
import android.os.Bundle; import com.example.evently.MainActivity; import com.example.evently.navigation.EventlyDestination;
public final class SettingsActivity extends MainActivity { @Override protected void onCreate(Bundle s) { getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.SETTINGS); super.onCreate(s); } }
