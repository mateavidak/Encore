package com.example.evently.ui;

import android.view.View;
import android.widget.TextView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

public final class NotificationBellController {
    private NotificationBellController() {}
    public static ListenerRegistration bind(FirebaseFirestore store, String uid, View button,
                                            TextView badge, View.OnClickListener click) {
        button.setOnClickListener(click);
        return store.collection("notifications").whereEqualTo("userId", uid)
                .addSnapshotListener((snapshot, error) -> {
                    if (snapshot == null) return;
                    int unread = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot item : snapshot.getDocuments())
                        if (!Boolean.TRUE.equals(item.getBoolean("read"))) unread++;
                    badge.setVisibility(unread == 0 ? View.GONE : View.VISIBLE);
                    badge.setText(unread > 9 ? "9+" : String.valueOf(unread));
                });
    }
}
