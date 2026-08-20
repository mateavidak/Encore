package com.example.evently.ui;

import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.example.evently.R;

public final class SafeImageLoader {
    private SafeImageLoader() {}

    public static boolean load(ImageView view, String value) {
        if (value == null || value.trim().isEmpty()) return false;
        Glide.with(view)
                .load(value)
                .placeholder(R.drawable.create_event_tickets_illustration)
                .error(R.drawable.create_event_tickets_illustration)
                .centerCrop()
                .into(view);
        return true;
    }
}
