package com.example.evently.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.evently.R;

public final class HomeEventCardRenderer {
    private HomeEventCardRenderer() {}

    public static void add(Activity activity, LinearLayout list, String title, String performer,
                           String date, String time, String venue, String imageUri, Runnable open) {
        LinearLayout card = new LinearLayout(activity);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, dp(activity, 132));
        cardParams.setMargins(0, 0, 0, dp(activity, 13));
        card.setLayoutParams(cardParams);
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(activity, 10), dp(activity, 10), dp(activity, 15), dp(activity, 10));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(view -> open.run());

        FrameLayout artwork = new FrameLayout(activity);
        LinearLayout.LayoutParams artworkParams = new LinearLayout.LayoutParams(dp(activity, 134), dp(activity, 112));
        artworkParams.setMargins(0, 0, dp(activity, 12), 0);
        artwork.setLayoutParams(artworkParams);

        ImageView vinyl = new ImageView(activity);
        FrameLayout.LayoutParams vinylParams = new FrameLayout.LayoutParams(dp(activity, 88), dp(activity, 88), Gravity.CENTER_VERTICAL | Gravity.END);
        vinyl.setLayoutParams(vinylParams);
        vinyl.setImageResource(R.drawable.encore_vinyl);

        ImageView cover = new ImageView(activity);
        cover.setLayoutParams(new FrameLayout.LayoutParams(dp(activity, 102), -1, Gravity.START));
        cover.setBackgroundResource(R.drawable.admin_event_thumbnail_background);
        cover.setClipToOutline(true);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (imageUri != null && !imageUri.trim().isEmpty()) cover.setImageURI(Uri.parse(imageUri));
        else {
            cover.setImageResource(R.drawable.create_event_tickets_illustration);
            cover.setPadding(dp(activity, 15), dp(activity, 15), dp(activity, 15), dp(activity, 15));
        }
        artwork.addView(vinyl);
        artwork.addView(cover);

        LinearLayout details = new LinearLayout(activity);
        details.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        details.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = text(activity, title, 17, R.color.evently_ink, true);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        details.addView(titleView);
        if (performer != null && !performer.trim().isEmpty()) details.addView(meta(activity, performer, R.color.evently_purple, true, 6));
        details.addView(meta(activity, date + (time.isEmpty() ? "" : " · " + time), R.color.evently_muted, false, 7));
        details.addView(meta(activity, venue, R.color.evently_muted, false, 5));

        TextView arrow = text(activity, "›", 28, R.color.evently_purple, false);
        arrow.setGravity(Gravity.CENTER);
        arrow.setPadding(dp(activity, 8), 0, 0, 0);
        card.addView(artwork);
        card.addView(details);
        card.addView(arrow, new LinearLayout.LayoutParams(dp(activity, 24), -1));
        list.addView(card);
    }

    private static TextView meta(Activity activity, String value, int color, boolean bold, int top) {
        TextView view = text(activity, value, 12, color, bold);
        view.setSingleLine(true);
        view.setEllipsize(TextUtils.TruncateAt.END);
        view.setPadding(0, dp(activity, top), 0, 0);
        return view;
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
