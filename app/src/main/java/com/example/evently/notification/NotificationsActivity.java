package com.example.evently.notification;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.List;

/** Complete in-app notification centre, independent from MainActivity. */
public final class NotificationsActivity extends EventlyBaseActivity {
    private final List<DocumentSnapshot> items = new ArrayList<>();
    private String filter = "all";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_notifications);
        applySystemBarPadding(findViewById(R.id.notificationsRoot));
        findViewById(R.id.notificationsBack).setOnClickListener(v -> finish());
        findViewById(R.id.filterAll).setOnClickListener(v -> selectFilter("all"));
        findViewById(R.id.filterUnread).setOnClickListener(v -> selectFilter("unread"));
        findViewById(R.id.filterRead).setOnClickListener(v -> selectFilter("read"));
        findViewById(R.id.notificationsMarkAll).setOnClickListener(v -> markAllRead());
        selectFilter("all");
        load();
    }

    private void load() {
        if (auth.getUid() == null) { finish(); return; }
        firestore.collection("notifications").whereEqualTo("userId", auth.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    items.clear(); items.addAll(snapshot.getDocuments());
                    items.sort((left, right) -> compareTimestamps(
                            right.getTimestamp("createdAt"), left.getTimestamp("createdAt")));
                    render();
                });
    }

    private int compareTimestamps(Timestamp left, Timestamp right) {
        if (left == null) return right == null ? 0 : -1;
        return right == null ? 1 : left.compareTo(right);
    }

    private void selectFilter(String value) {
        filter = value;
        styleFilter(R.id.filterAll, "all".equals(value));
        styleFilter(R.id.filterUnread, "unread".equals(value));
        styleFilter(R.id.filterRead, "read".equals(value));
        render();
    }

    private void styleFilter(int id, boolean selected) {
        TextView view = findViewById(id);
        if (view == null) return;
        view.setBackgroundResource(selected ? R.drawable.notification_filter_selected
                : R.drawable.notification_filter_unselected);
        view.setTextColor(getColor(selected ? R.color.white : R.color.evently_ink));
    }

    private void render() {
        LinearLayout list = findViewById(R.id.notificationsList);
        if (list == null) return;
        list.removeAllViews();
        int visible = 0;
        for (DocumentSnapshot item : items) {
            boolean read = Boolean.TRUE.equals(item.getBoolean("read"));
            if (("read".equals(filter) && !read) || ("unread".equals(filter) && read)) continue;
            visible++;
            LinearLayout card = new LinearLayout(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, 0, 0, dp(12));
            card.setLayoutParams(params);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(17), dp(15), dp(17), dp(15));
            card.setBackgroundResource(read ? R.drawable.notification_card_background
                    : R.drawable.notification_card_unread_background);
            TextView title = text(safeString(item.getString("title"), "Evently"), 16,
                    R.color.evently_ink, true);
            TextView body = text(safeString(item.getString("body"), ""), 14,
                    R.color.evently_muted, false);
            body.setPadding(0, dp(6), 0, 0);
            Timestamp created = item.getTimestamp("createdAt");
            String relative = created == null ? getString(R.string.notifications_now)
                    : DateUtils.getRelativeTimeSpanString(created.toDate().getTime(),
                    System.currentTimeMillis(), 60_000L).toString();
            TextView time = text(relative, 12, R.color.evently_purple, false);
            time.setPadding(0, dp(9), 0, 0);
            card.addView(title); card.addView(body); card.addView(time);
            card.setOnClickListener(v -> {
                if (!read) item.getReference().update("read", true).addOnSuccessListener(x -> load());
            });
            list.addView(card);
        }
        if (visible == 0) {
            TextView empty = text(getString(R.string.notifications_empty), 15,
                    R.color.evently_muted, false);
            empty.setGravity(Gravity.CENTER); empty.setPadding(0, dp(70), 0, 0); list.addView(empty);
        }
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextSize(size); view.setTextColor(getColor(color));
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private void markAllRead() {
        WriteBatch batch = firestore.batch();
        for (DocumentSnapshot item : items)
            if (!Boolean.TRUE.equals(item.getBoolean("read"))) batch.update(item.getReference(), "read", true);
        batch.commit().addOnSuccessListener(v -> load());
    }
}
