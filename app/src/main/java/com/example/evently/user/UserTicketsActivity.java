package com.example.evently.user;
import android.os.Bundle;
import com.example.evently.MainActivity;
import com.example.evently.navigation.EventlyDestination;
public final class UserTicketsActivity extends MainActivity {
    @Override protected void onCreate(Bundle state) {
        getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.TICKETS);
        super.onCreate(state);
    }
}
