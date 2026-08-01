package com.example.evently.navigation;

import android.app.Activity;
import android.content.Intent;
import com.example.evently.MainActivity;
import com.example.evently.user.UserEventsActivity;
import com.example.evently.user.UserFavoritesActivity;
import com.example.evently.user.UserEventDetailsActivity;
import com.example.evently.user.UserTicketsActivity;
import com.example.evently.user.EventTicketsActivity;
import com.example.evently.user.TicketFullscreenActivity;
import com.example.evently.model.IndividualTicket;
import com.example.evently.model.PurchasePayload;
import com.example.evently.purchase.SeatSelectionActivity;
import com.example.evently.purchase.TicketPurchaseActivity;
import com.example.evently.purchase.PaymentActivity;
import com.example.evently.purchase.PaymentMethodsActivity;

/** Temporary bridge removed as each remaining feature receives its own Activity. */
public final class LegacyScreenNavigator {
    private LegacyScreenNavigator() {}
    public static void open(Activity source, String screen, String name, String role) {
        Class<?> destination = MainActivity.class;
        if (EventlyDestination.EVENTS.equals(screen)) destination = UserEventsActivity.class;
        else if (EventlyDestination.FAVORITES.equals(screen)) destination = UserFavoritesActivity.class;
        else if (EventlyDestination.TICKETS.equals(screen)) destination = UserTicketsActivity.class;
        else if (EventlyDestination.PAYMENT_METHODS.equals(screen)) destination = PaymentMethodsActivity.class;
        source.startActivity(new Intent(source, destination)
                .putExtra(EventlyDestination.EXTRA_SCREEN, screen)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, role));
    }

    public static void openEventDetails(Activity source, String eventId, String name, String role) {
        source.startActivity(new Intent(source, UserEventDetailsActivity.class)
                .putExtra(EventlyDestination.EXTRA_EVENT_ID, eventId)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, role));
    }

    public static void openEventTickets(Activity source, String eventId, String name, String role) {
        source.startActivity(new Intent(source, EventTicketsActivity.class)
                .putExtra(EventlyDestination.EXTRA_EVENT_ID, eventId)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, role));
    }

    public static void openFullscreenTicket(Activity source, IndividualTicket ticket, String name, String role) {
        source.startActivity(new Intent(source, TicketFullscreenActivity.class)
                .putExtra(EventlyDestination.EXTRA_TICKET, ticket)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, role));
    }

    public static void openPurchase(Activity source, String screen, PurchasePayload payload,
                                    String name, String role) {
        Class<?> target = EventlyDestination.SEAT_SELECTION.equals(screen) ? SeatSelectionActivity.class
                : EventlyDestination.TICKET_PURCHASE.equals(screen) ? TicketPurchaseActivity.class
                : PaymentActivity.class;
        source.startActivity(new Intent(source, target)
                .putExtra(EventlyDestination.EXTRA_PURCHASE, payload)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, role));
    }
}
