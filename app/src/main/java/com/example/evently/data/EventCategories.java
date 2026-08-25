package com.example.evently.data;

import android.content.Context;
import com.example.evently.R;

public final class EventCategories {
    public static final String CONCERT = "concert";
    public static final String PLAY = "play";
    public static final String MATCH = "match";

    private EventCategories() {}

    public static String[] values() {
        return new String[]{CONCERT, PLAY, MATCH};
    }

    public static String normalize(String value) {
        if (PLAY.equals(value) || MATCH.equals(value) || CONCERT.equals(value)) return value;
        return CONCERT;
    }

    public static String label(Context context, String value) {
        switch (normalize(value)) {
            case PLAY: return context.getString(R.string.event_category_play);
            case MATCH: return context.getString(R.string.event_category_match);
            default: return context.getString(R.string.event_category_concert);
        }
    }

    public static String[] labels(Context context, boolean includeAll) {
        String[] labels = new String[includeAll ? 4 : 3];
        int offset = 0;
        if (includeAll) {
            labels[0] = context.getString(R.string.event_category_all);
            offset = 1;
        }
        String[] values = values();
        for (int i = 0; i < values.length; i++) labels[i + offset] = label(context, values[i]);
        return labels;
    }

    public static String fromPosition(int position, boolean includeAll) {
        if (includeAll && position == 0) return "all";
        int index = position - (includeAll ? 1 : 0);
        return values()[Math.max(0, Math.min(index, values().length - 1))];
    }

    public static int positionOf(String value, boolean includeAll) {
        if (includeAll && "all".equals(value)) return 0;
        String normalized = normalize(value);
        String[] values = values();
        for (int i = 0; i < values.length; i++) if (values[i].equals(normalized)) return i + (includeAll ? 1 : 0);
        return includeAll ? 0 : 0;
    }
}
