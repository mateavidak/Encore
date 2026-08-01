package com.example.evently.security;
import android.os.Bundle; import com.example.evently.MainActivity; import com.example.evently.navigation.EventlyDestination;
public final class SecurityEventDetailsActivity extends MainActivity { @Override protected void onCreate(Bundle s) { getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.SECURITY_EVENT_DETAILS); getIntent().putExtra(EventlyDestination.EXTRA_USER_ROLE, "security"); super.onCreate(s); } }
