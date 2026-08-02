package com.example.evently.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.evently.R;

public final class UserEventCardRenderer {
    private static final int CARDS_PER_ROW = 3;

    private UserEventCardRenderer() {}

    public static void add(Activity activity, LinearLayout list, String eventId, String title,
                           String date, String time, String venue, String performer, String imageUri,
                           boolean favorite, Runnable open, java.util.function.Consumer<ImageView> toggle) {
        LinearLayout row = currentRow(activity, list);
        int screenWidth = activity.getResources().getDisplayMetrics().widthPixels;
        int cardWidth = (screenWidth - dp(activity, 40) - dp(activity, 20)) / CARDS_PER_ROW;

        LinearLayout card = new LinearLayout(activity);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(cardWidth, dp(activity, 244));
        cardParams.setMargins(0, 0, dp(activity, 10), dp(activity, 16));
        card.setLayoutParams(cardParams);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(activity, 8), dp(activity, 8), dp(activity, 8), dp(activity, 9));
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(view -> open.run());

        FrameLayout artwork = new FrameLayout(activity);
        artwork.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(activity, 132)));

        ImageView image = new ImageView(activity);
        image.setLayoutParams(new FrameLayout.LayoutParams(-1, -1));
        image.setBackgroundResource(R.drawable.admin_event_thumbnail_background);
        image.setClipToOutline(true);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (imageUri != null && !imageUri.trim().isEmpty()) image.setImageURI(Uri.parse(imageUri));
        else {
            image.setImageResource(R.drawable.create_event_tickets_illustration);
            int padding = dp(activity, 18);
            image.setPadding(padding, padding, padding, padding);
        }

        artwork.addView(image);
        if (toggle != null) {
            ImageView heart = new ImageView(activity);
            FrameLayout.LayoutParams heartParams = new FrameLayout.LayoutParams(dp(activity, 34), dp(activity, 34), Gravity.TOP | Gravity.END);
            heartParams.setMargins(0, dp(activity, 3), dp(activity, 3), 0);
            heart.setLayoutParams(heartParams);
            int heartPadding = dp(activity, 7);
            heart.setPadding(heartPadding, heartPadding, heartPadding, heartPadding);
            heart.setBackgroundResource(R.drawable.notification_bell_background);
            heart.setImageResource(favorite ? R.drawable.ic_heart_filled : R.drawable.ic_heart);
            heart.setContentDescription(activity.getString(favorite ? R.string.favorite_remove : R.string.favorite_add));
            heart.setOnClickListener(view -> toggle.accept(heart));
            artwork.addView(heart);
        }
        card.addView(artwork);

        TextView titleView = text(activity, title, 14, R.color.evently_ink, true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        titleView.setPadding(0, dp(activity, 9), 0, 0);
        card.addView(titleView);

        String artist = performer == null || performer.trim().isEmpty() ? venue : performer;
        TextView performerView = text(activity, artist, 11, R.color.evently_muted, false);
        performerView.setSingleLine(true);
        performerView.setEllipsize(TextUtils.TruncateAt.END);
        performerView.setPadding(0, dp(activity, 4), 0, 0);
        card.addView(performerView);

        TextView dateView = text(activity, date + (time.isEmpty() ? "" : " · " + time), 10, R.color.evently_muted, false);
        dateView.setSingleLine(true);
        dateView.setEllipsize(TextUtils.TruncateAt.END);
        dateView.setPadding(0, dp(activity, 5), 0, 0);
        card.addView(dateView);
        row.addView(card);
    }

    public static void addAdmin(Activity activity, LinearLayout list, String eventId, String title,
                                String date, String time, String venue, String performer, String imageUri,
                                String status, int statusColor, int statusBackground, Runnable open) {
        add(activity, list, eventId, title, date, time, venue, performer, imageUri, false, open, null);
        View rowView = list.getChildAt(list.getChildCount() - 1);
        if (!(rowView instanceof LinearLayout)) return;
        LinearLayout row = (LinearLayout) rowView;
        View cardView = row.getChildAt(row.getChildCount() - 1);
        if (!(cardView instanceof LinearLayout)) return;
        View artworkView = ((LinearLayout) cardView).getChildAt(0);
        if (!(artworkView instanceof FrameLayout)) return;
        TextView badge = text(activity, status, 9, R.color.evently_ink, true);
        FrameLayout.LayoutParams badgeParams = new FrameLayout.LayoutParams(-2, dp(activity, 28), Gravity.TOP | Gravity.END);
        badgeParams.setMargins(0, dp(activity, 4), dp(activity, 4), 0);
        badge.setLayoutParams(badgeParams);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(activity, 8), 0, dp(activity, 8), 0);
        badge.setTextColor(statusColor);
        badge.setBackgroundResource(statusBackground);
        ((FrameLayout) artworkView).addView(badge);
    }

    private static LinearLayout currentRow(Activity activity, LinearLayout list) {
        if (list.getChildCount() > 0) {
            View last = list.getChildAt(list.getChildCount() - 1);
            if (last instanceof LinearLayout && "encore_event_row".equals(last.getTag())
                    && ((LinearLayout) last).getChildCount() < CARDS_PER_ROW) return (LinearLayout) last;
        }
        LinearLayout row = new LinearLayout(activity);
        row.setTag("encore_event_row");
        row.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        row.setOrientation(LinearLayout.HORIZONTAL);
        list.addView(row);
        return row;
    }

    private static TextView text(Activity activity, String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(activity.getColor(color));
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private static int dp(Activity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}
