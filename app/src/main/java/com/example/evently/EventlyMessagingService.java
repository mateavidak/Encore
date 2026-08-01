package com.example.evently;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.HashMap;
import java.util.Map;

/** Receives FCM messages and mirrors them into the in-app notification centre. */
public class EventlyMessagingService extends FirebaseMessagingService {
    public static final String CHANNEL_ID = "evently_notifications";

    @Override
    public void onNewToken(String token) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid != null) NotificationRepository.saveDeviceToken(uid, token);
    }

    @Override
    public void onMessageReceived(RemoteMessage message) {
        String title = value(message, "title", "Evently");
        String body = value(message, "body", "Imate novo obaveštenje.");
        String type = value(message, "type", "general");
        String eventId = value(message, "eventId", "");
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid != null) {
            NotificationRepository.create(uid, type, title, body, eventId, null);
        }
        showSystemNotification(title, body);
    }

    private String value(RemoteMessage message, String key, String fallback) {
        String value = message.getData().get(key);
        if (value == null && message.getNotification() != null) {
            if ("title".equals(key)) value = message.getNotification().getTitle();
            if ("body".equals(key)) value = message.getNotification().getBody();
        }
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void showSystemNotification(String title, String body) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                    "Evently obaveštenja", NotificationManager.IMPORTANCE_HIGH));
        }
        Intent intent = new Intent(this, MainActivity.class)
                .putExtra("open_notifications", true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.notify((int) System.currentTimeMillis(), new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_bell)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build());
    }
}
