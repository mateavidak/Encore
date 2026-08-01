package com.example.evently;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.HashMap;
import java.util.Map;

/** Firestore contract shared by the UI, FCM receiver and future server automation. */
public final class NotificationRepository {
    private NotificationRepository() {}

    public static void registerCurrentDevice(String uid) {
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> saveDeviceToken(uid, token));
    }

    public static void saveDeviceToken(String uid, String token) {
        if (uid == null || token == null || token.isEmpty()) return;
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("platform", "android");
        data.put("updatedAt", FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("devices").document(token).set(data);
    }

    public static void create(String uid, String type, String title, String body,
                              String eventId, String deterministicId) {
        if (uid == null) return;
        DocumentReference ref = deterministicId == null
                ? FirebaseFirestore.getInstance().collection("notifications").document()
                : FirebaseFirestore.getInstance().collection("notifications").document(deterministicId);
        Map<String, Object> data = new HashMap<>();
        data.put("userId", uid);
        data.put("type", type);
        data.put("title", title);
        data.put("body", body);
        data.put("eventId", eventId == null ? "" : eventId);
        data.put("read", false);
        data.put("createdAt", FieldValue.serverTimestamp());
        if (deterministicId == null) {
            ref.set(data);
        } else {
            ref.get().addOnSuccessListener(existing -> {
                if (!existing.exists()) ref.set(data);
            });
        }
    }
}
