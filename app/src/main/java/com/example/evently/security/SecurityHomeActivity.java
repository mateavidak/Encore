package com.example.evently.security;

import android.animation.ObjectAnimator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.NotificationRepository;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.model.SecurityEventPayload;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.DateFilterDialog;
import com.example.evently.ui.NotificationBellController;
import com.example.evently.ui.UserEventCardRenderer;
import com.example.evently.ui.VinylAnimator;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.List;

public final class SecurityHomeActivity extends EventlyBaseActivity {
    private String name,dateFilter="";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=this::loadEvents;
    private ListenerRegistration badgeListener;
    private ObjectAnimator vinylAnimator;
    @Override protected void onCreate(Bundle state){super.onCreate(state);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Security");setContentView(R.layout.activity_home);((TextView)findViewById(R.id.homeUserName)).setText(name);((TextView)findViewById(R.id.profileAvatar)).setText(name.substring(0,1).toUpperCase());findViewById(R.id.homeBottomNav).setVisibility(View.INVISIBLE);findViewById(R.id.securityHomeBottomNav).setVisibility(View.VISIBLE);findViewById(R.id.profileAvatar).setOnClickListener(v->open(EventlyDestination.PROFILE));findViewById(R.id.securityHomeNavScan).setOnClickListener(v->open(EventlyDestination.SECURITY_SCAN));findViewById(R.id.securityHomeNavProfile).setOnClickListener(v->open(EventlyDestination.PROFILE));if(auth.getUid()!=null){NotificationRepository.registerCurrentDevice(auth.getUid());badgeListener=NotificationBellController.bind(firestore,auth.getUid(),findViewById(R.id.homeNotificationButton),findViewById(R.id.homeNotificationBadge),v->open(EventlyDestination.NOTIFICATIONS));}loadEvents();}
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"security");}
    private void loadEvents(){LinearLayout content=findViewById(R.id.homeMainContent);content.removeAllViews();if(vinylAnimator!=null)vinylAnimator.cancel();content.setPadding(dp(14),content.getPaddingTop(),dp(14),content.getPaddingBottom());handler.removeCallbacks(refresh);TextView heading=text(getString(R.string.security_events_title),25,R.color.evently_ink,true),subtitle=text(getString(R.string.security_events_subtitle),14,R.color.evently_muted,false);subtitle.setPadding(0,dp(6),0,dp(18));content.addView(heading);content.addView(subtitle);FrameLayout vinyl=createVinyl();content.addView(vinyl);vinylAnimator=VinylAnimator.start(vinyl);EditText date=new EditText(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(52));params.setMargins(0,dp(-34),0,dp(18));date.setLayoutParams(params);date.setBackgroundResource(R.drawable.admin_events_search_background);date.setHint(R.string.date_filter_hint);date.setText(dateFilter);date.setFocusable(false);date.setClickable(true);date.setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,R.drawable.ic_calendar_outline,0);date.setCompoundDrawablePadding(dp(12));date.setPadding(dp(16),0,dp(16),0);date.setTextColor(getColor(R.color.evently_ink));date.setHintTextColor(getColor(R.color.evently_muted));date.setOnClickListener(v->DateFilterDialog.show(this,value->{dateFilter=value;loadEvents();}));content.addView(date);firestore.collection("events").get().addOnSuccessListener(snapshot->{if(findViewById(R.id.homeMainContent)!=content)return;List<DocumentSnapshot> events=new ArrayList<>(snapshot.getDocuments());events.sort(Comparator.comparing(d->{java.util.Date parsed=EventAvailability.parseDate(d.getString("date"),d.getString("time"));return parsed==null?new java.util.Date(Long.MAX_VALUE):parsed;}));for(DocumentSnapshot event:events){schedule(event);cacheTickets(event.getId());if(!EventAvailability.isSaleOpen(event)||!"published".equals(event.getString("status"))||!matchesDate(event.getString("date"),event.getString("time")))continue;addCard(content,event);} }).addOnFailureListener(e->Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show());}
    private FrameLayout createVinyl(){
        FrameLayout vinyl=new FrameLayout(this);
        LinearLayout.LayoutParams vinylParams=new LinearLayout.LayoutParams(dp(214),dp(214));
        vinylParams.gravity=android.view.Gravity.CENTER_HORIZONTAL;
        vinyl.setLayoutParams(vinylParams);
        View glow=new View(this);
        FrameLayout.LayoutParams glowParams=new FrameLayout.LayoutParams(dp(194),dp(194),android.view.Gravity.CENTER);
        glow.setLayoutParams(glowParams);
        glow.setBackgroundResource(R.drawable.encore_vinyl_glow_ring);
        ImageView record=new ImageView(this);
        record.setLayoutParams(new FrameLayout.LayoutParams(-1,-1));
        record.setContentDescription(getString(R.string.app_name));
        record.setScaleType(ImageView.ScaleType.FIT_CENTER);
        record.setImageResource(R.drawable.encore_vinyl);
        FrameLayout label=new FrameLayout(this);
        label.setLayoutParams(new FrameLayout.LayoutParams(dp(64),dp(64),android.view.Gravity.CENTER));
        label.setBackgroundResource(R.drawable.encore_record_label_ring);
        ImageView mark=new ImageView(this);
        mark.setLayoutParams(new FrameLayout.LayoutParams(dp(44),dp(44),android.view.Gravity.CENTER));
        mark.setPadding(dp(4),dp(4),dp(4),dp(4));
        mark.setImageResource(R.drawable.ic_encore_record_mark);
        label.addView(mark);
        vinyl.addView(glow);
        vinyl.addView(record);
        vinyl.addView(label);
        return vinyl;
    }
    private void addCard(LinearLayout list,DocumentSnapshot event){String id=event.getId(),title=safeString(event.getString("title"),"Događaj"),date=safeString(event.getString("date"),""),time=safeString(event.getString("time"),""),venue=safeString(event.getString("venueName"),""),performer=safeString(event.getString("performer"),""),imageUri=event.getString("imageUri");int sold=Math.max(0,readInt(event.get("soldTickets")));UserEventCardRenderer.add(this,list,id,title,date,time,venue,performer,imageUri,false,()->LegacyScreenNavigator.openSecurityEvent(this,new SecurityEventPayload(id,title,date,time,venue,performer,sold),name),null);}
    private boolean matchesDate(String date,String time){if(dateFilter.trim().isEmpty())return true;java.util.Date parsed=EventAvailability.parseDate(date,time);if(parsed==null)return false;Calendar c=Calendar.getInstance();c.setTime(parsed);String[] p=dateFilter.replace('.','/').replace('-','/').replace(" ","").split("/");try{if(p.length==3)return c.get(Calendar.DAY_OF_MONTH)==Integer.parseInt(p[0])&&c.get(Calendar.MONTH)+1==Integer.parseInt(p[1])&&c.get(Calendar.YEAR)==Integer.parseInt(p[2]);if(p.length==2)return c.get(Calendar.MONTH)+1==Integer.parseInt(p[0])&&c.get(Calendar.YEAR)==Integer.parseInt(p[1]);return p.length==1&&c.get(Calendar.YEAR)==Integer.parseInt(p[0]);}catch(Exception e){return false;}}
    private void cacheTickets(String eventId){firestore.collection("tickets").whereEqualTo("eventId",eventId).get();}
    private void schedule(DocumentSnapshot event){if(!"scheduled".equals(event.getString("saleStatus")))return;Timestamp start=event.getTimestamp("saleStartsAt");if(start==null)return;long delay=start.toDate().getTime()-System.currentTimeMillis();if(delay>0)handler.postDelayed(refresh,Math.min(delay+250,60_000));}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private int readInt(Object value){if(value instanceof Number)return((Number)value).intValue();try{return Integer.parseInt(String.valueOf(value));}catch(Exception e){return 0;}}
    @Override protected void onDestroy(){handler.removeCallbacks(refresh);if(vinylAnimator!=null)vinylAnimator.cancel();if(badgeListener!=null)badgeListener.remove();super.onDestroy();}
}
