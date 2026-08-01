package com.example.evently.user;
import android.os.Bundle;
import com.example.evently.MainActivity;
import com.example.evently.navigation.EventlyDestination;
public final class EventTicketsActivity extends MainActivity {
    @Override protected void onCreate(Bundle state) {
        getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.EVENT_TICKETS);
        super.onCreate(state);
    }
}
