package com.example.evently.admin;
import android.os.Bundle; import com.example.evently.MainActivity; import com.example.evently.navigation.EventlyDestination;
public final class AdminTicketSalesActivity extends MainActivity { @Override protected void onCreate(Bundle s) { getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.ADMIN_TICKETS); super.onCreate(s); } }
