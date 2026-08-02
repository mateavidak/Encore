package com.example.evently;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import com.example.evently.notification.NotificationsActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.HashMap;
import java.util.Map;

public class EventlyMessagingService extends FirebaseMessagingService {
    public static final String CHANNEL_ID = "evently_notifications";

    @Override
    public void onNewToken(String token) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid != null) NotificationRepository.saveDeviceToken(uid, token);
    }

    @Override
    public void onMessageReceived(RemoteMessage message) {
        String title = value(message, "title", "Encore");
        String body = value(message, "body", getString(R.string.notification_default_body));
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
                    getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_HIGH));
        }
        Intent intent = new Intent(this, NotificationsActivity.class)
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
