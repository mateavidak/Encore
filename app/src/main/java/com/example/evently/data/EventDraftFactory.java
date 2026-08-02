package com.example.evently.data;

import com.example.evently.model.SeatZone;
import com.example.evently.model.VenueOption;
import com.google.firebase.firestore.FieldValue;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Creates the Firestore payload for the create/edit event flow. */
public final class EventDraftFactory {
    private EventDraftFactory() {}

    public static Map<String, Object> create(String title, String category, String performer,
                                             String description, String date, String time,
                                             String imageUri, VenueOption venue, String userId,
                                             boolean newEvent, List<SeatZone> zones,
                                             Map<String, String> zonePrices,
                                             String regularPrice, String standingCapacity) {
        Map<String, Object> event = new HashMap<>();
        event.put("title", title);
        event.put("category", category);
        if (performer != null && !performer.trim().isEmpty()) event.put("performer", performer.trim());
        else if (!newEvent) event.put("performer", FieldValue.delete());
        event.put("description", description);
        event.put("date", date);
        event.put("time", time);
        event.put("status", "draft");
        event.put("venueId", venue.id);
        event.put("venueName", venue.name);
        event.put("venueType", venue.type);
        event.put("venueCity", venue.city);
        event.put("venueCapacity", venue.capacity);
        if (imageUri != null && !imageUri.trim().isEmpty()) event.put("imageUri", imageUri);
        event.put("createdBy", userId);
        event.put("updatedAt", FieldValue.serverTimestamp());

        Map<String, Object> tickets = new HashMap<>();
        if (venue.isSeated()) {
            tickets.put("mode", "seated");
            tickets.put("zonePrices", new HashMap<>(zonePrices));
            List<Map<String, Object>> definitions = new ArrayList<>();
            for (SeatZone zone : zones) {
                Map<String, Object> definition = new HashMap<>();
                definition.put("key", zone.key);
                definition.put("name", zone.name);
                definition.put("startRow", zone.startRow);
                definition.put("endRow", zone.endRow);
                definitions.add(definition);
            }
            tickets.put("zoneDefinitions", definitions);
        } else {
            tickets.put("mode", "standing");
            tickets.put("price", regularPrice);
            tickets.put("capacity", standingCapacity);
        }
        event.put("tickets", tickets);
        if (newEvent) {
            event.put("saleStatus", "not_scheduled");
            event.put("createdAt", FieldValue.serverTimestamp());
        }
        return event;
    }
}
