package com.example.evently.ui;

import android.app.Activity;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.evently.R;

public final class UserEventCardRenderer {
    private UserEventCardRenderer() {}
    public static void add(Activity a, LinearLayout list, String eventId, String title, String category,
                           String date, String time, String venue, String performer, String imageUri,
                           boolean favorite, Runnable open, java.util.function.Consumer<ImageView> toggle) {
        int d = (int) a.getResources().getDisplayMetrics().density;
        java.util.function.IntUnaryOperator dp = v -> Math.round(v * a.getResources().getDisplayMetrics().density);
        LinearLayout card = new LinearLayout(a); LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1,-2);
        cp.setMargins(0,0,0,dp.applyAsInt(14)); card.setLayoutParams(cp); card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL); card.setPadding(dp.applyAsInt(12),dp.applyAsInt(12),dp.applyAsInt(14),dp.applyAsInt(12));
        card.setBackgroundResource(R.drawable.admin_event_card_background); card.setClickable(true); card.setFocusable(true);
        card.setOnClickListener(v -> open.run());
        ImageView image = new ImageView(a); LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp.applyAsInt(104),dp.applyAsInt(116));
        ip.setMargins(0,0,dp.applyAsInt(14),0); image.setLayoutParams(ip); image.setBackgroundResource(R.drawable.admin_event_thumbnail_background);
        image.setClipToOutline(true); image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (imageUri != null && !imageUri.trim().isEmpty()) image.setImageURI(Uri.parse(imageUri));
        else { image.setImageResource(R.drawable.create_event_tickets_illustration); int p=dp.applyAsInt(14); image.setPadding(p,p,p,p); }
        LinearLayout content = new LinearLayout(a); content.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f)); content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout titleRow = new LinearLayout(a); titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = text(a,title,18,R.color.evently_ink,true); titleView.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
        titleView.setSingleLine(true); titleView.setEllipsize(TextUtils.TruncateAt.END);
        ImageView heart = new ImageView(a); heart.setLayoutParams(new LinearLayout.LayoutParams(dp.applyAsInt(38),dp.applyAsInt(38)));
        int hp=dp.applyAsInt(7); heart.setPadding(hp,hp,hp,hp); heart.setImageResource(favorite?R.drawable.ic_heart_filled:R.drawable.ic_heart);
        heart.setContentDescription(a.getString(favorite?R.string.favorite_remove:R.string.favorite_add)); heart.setOnClickListener(v -> toggle.accept(heart));
        titleRow.addView(titleView); titleRow.addView(heart); content.addView(titleRow);
        TextView cat=text(a,localizedCategory(a,category),13,R.color.evently_purple,true); cat.setPadding(0,dp.applyAsInt(7),0,0); content.addView(cat);
        if (performer != null && !performer.trim().isEmpty()) { TextView pv=text(a,performer,13,R.color.evently_ink,true); pv.setPadding(0,dp.applyAsInt(5),0,0); content.addView(pv); }
        TextView dv=text(a,date+(time.isEmpty()?"":" • "+time),13,R.color.evently_muted,false); dv.setPadding(0,dp.applyAsInt(7),0,0); content.addView(dv);
        TextView vv=text(a,venue,13,R.color.evently_muted,false); vv.setPadding(0,dp.applyAsInt(5),0,0); vv.setSingleLine(true); vv.setEllipsize(TextUtils.TruncateAt.END); content.addView(vv);
        card.addView(image); card.addView(content); list.addView(card);
    }
    private static TextView text(Activity a,String value,int size,int color,boolean bold){TextView v=new TextView(a);v.setText(value);v.setTextSize(size);v.setTextColor(a.getColor(color));if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    private static String localizedCategory(Activity a,String v){if("koncert".equalsIgnoreCase(v)||"concert".equalsIgnoreCase(v))return a.getString(R.string.category_concert);if("predstava".equalsIgnoreCase(v)||"theatre".equalsIgnoreCase(v))return a.getString(R.string.category_theatre);if("utakmica".equalsIgnoreCase(v)||"match".equalsIgnoreCase(v))return a.getString(R.string.category_match);return v;}
}
