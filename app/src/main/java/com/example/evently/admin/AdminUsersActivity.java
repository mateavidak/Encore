package com.example.evently.admin;
import android.os.Bundle; import com.example.evently.MainActivity; import com.example.evently.navigation.EventlyDestination;
public final class AdminUsersActivity extends MainActivity { @Override protected void onCreate(Bundle s) { getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.ADMIN_USERS); super.onCreate(s); } }
