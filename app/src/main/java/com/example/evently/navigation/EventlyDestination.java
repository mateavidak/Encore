package com.example.evently.navigation;

/** Stable destination and Intent-extra contract used while screens move to separate activities. */
public final class EventlyDestination {
    private EventlyDestination() {}

    public static final String EXTRA_USER_NAME = "evently.user_name";
    public static final String EXTRA_USER_ROLE = "evently.user_role";
    public static final String EXTRA_EVENT_ID = "evently.event_id";
    public static final String EXTRA_SELECTED_FILTER = "evently.selected_filter";
    public static final String EXTRA_EDIT_MODE = "evently.edit_mode";
    public static final String EXTRA_OPEN_NOTIFICATIONS = "open_notifications";
}
