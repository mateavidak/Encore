package com.example.evently.navigation;

import android.app.Activity;
import android.content.Intent;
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
import com.example.evently.admin.AdminEventsActivity;
import com.example.evently.admin.AdminTicketSalesActivity;
import com.example.evently.admin.AdminUsersActivity;
import com.example.evently.admin.AdminVenuesActivity;
import com.example.evently.admin.AdminUserDetailsActivity;
import com.example.evently.admin.AdminEventDetailsActivity;
import com.example.evently.admin.CreateEventActivity;
import com.example.evently.security.SecurityHomeActivity;
import com.example.evently.security.SecurityEventDetailsActivity;
import com.example.evently.security.SecurityScanActivity;
import com.example.evently.security.SecurityHistoryActivity;
import com.example.evently.profile.ProfileActivity;
import com.example.evently.profile.EditProfileActivity;
import com.example.evently.profile.SettingsActivity;
import com.example.evently.notification.NotificationsActivity;
import com.example.evently.model.SecurityEventPayload;

public final class LegacyScreenNavigator {
    private LegacyScreenNavigator() {}
    public static void open(Activity source, String screen, String name, String role) {
        Class<?> destination;
        if (EventlyDestination.EVENTS.equals(screen)) destination = UserEventsActivity.class;
        else if (EventlyDestination.FAVORITES.equals(screen)) destination = UserFavoritesActivity.class;
        else if (EventlyDestination.TICKETS.equals(screen)) destination = UserTicketsActivity.class;
        else if (EventlyDestination.PAYMENT_METHODS.equals(screen)) destination = PaymentMethodsActivity.class;
        else if (EventlyDestination.ADMIN_EVENTS.equals(screen)) destination = AdminEventsActivity.class;
        else if (EventlyDestination.ADMIN_TICKETS.equals(screen)) destination = AdminTicketSalesActivity.class;
        else if (EventlyDestination.ADMIN_USERS.equals(screen)) destination = AdminUsersActivity.class;
        else if (EventlyDestination.ADMIN_VENUES.equals(screen)) destination = AdminVenuesActivity.class;
        else if (EventlyDestination.CREATE_EVENT.equals(screen)) destination = CreateEventActivity.class;
        else if (EventlyDestination.SECURITY_HOME.equals(screen)) destination = SecurityHomeActivity.class;
        else if (EventlyDestination.SECURITY_SCAN.equals(screen)) destination = SecurityScanActivity.class;
        else if (EventlyDestination.SECURITY_HISTORY.equals(screen)) destination = SecurityHistoryActivity.class;
        else if (EventlyDestination.PROFILE.equals(screen)) destination = ProfileActivity.class;
        else if (EventlyDestination.EDIT_PROFILE.equals(screen)) destination = EditProfileActivity.class;
        else if (EventlyDestination.SETTINGS.equals(screen)) destination = SettingsActivity.class;
        else if (EventlyDestination.NOTIFICATIONS.equals(screen)) destination = NotificationsActivity.class;
        else throw new IllegalArgumentException("Unsupported destination: " + screen);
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

    public static void openAdminEvents(Activity source, String filter, String name) {
        source.startActivity(new Intent(source, AdminEventsActivity.class)
                .putExtra(EventlyDestination.EXTRA_SELECTED_FILTER, filter)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, "admin"));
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

    public static void openAdminEntity(Activity source, String screen, String entityId, String name) {
        Class<?> target = EventlyDestination.ADMIN_USER_DETAILS.equals(screen)
                ? AdminUserDetailsActivity.class : AdminEventDetailsActivity.class;
        Intent intent = new Intent(source, target)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, "admin");
        if (EventlyDestination.ADMIN_USER_DETAILS.equals(screen))
            intent.putExtra(EventlyDestination.EXTRA_USER_ID, entityId);
        else intent.putExtra(EventlyDestination.EXTRA_EVENT_ID, entityId);
        source.startActivity(intent);
    }

    public static void openCreateEvent(Activity source, String eventId, String name) {
        source.startActivity(new Intent(source, CreateEventActivity.class)
                .putExtra(EventlyDestination.EXTRA_EVENT_ID, eventId)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, "admin"));
    }

    public static void openSecurityEvent(Activity source, SecurityEventPayload event, String name) {
        source.startActivity(new Intent(source, SecurityEventDetailsActivity.class)
                .putExtra(EventlyDestination.EXTRA_SECURITY_EVENT, event)
                .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                .putExtra(EventlyDestination.EXTRA_USER_ROLE, "security"));
    }
}
