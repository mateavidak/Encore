package com.example.evently.security;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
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
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.List;

/** Security event dashboard and date filtering, independent from MainActivity. */
public final class SecurityHomeActivity extends EventlyBaseActivity {
    private String name,dateFilter="";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=this::loadEvents;
    private ListenerRegistration badgeListener;
    @Override protected void onCreate(Bundle state){super.onCreate(state);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Security");setContentView(R.layout.activity_home);((TextView)findViewById(R.id.homeUserName)).setText(name);((TextView)findViewById(R.id.profileAvatar)).setText(name.substring(0,1).toUpperCase());findViewById(R.id.homeBottomNav).setVisibility(View.INVISIBLE);findViewById(R.id.securityHomeBottomNav).setVisibility(View.VISIBLE);findViewById(R.id.profileAvatar).setOnClickListener(v->open(EventlyDestination.PROFILE));findViewById(R.id.securityHomeNavScan).setOnClickListener(v->open(EventlyDestination.SECURITY_SCAN));findViewById(R.id.securityHomeNavProfile).setOnClickListener(v->open(EventlyDestination.PROFILE));if(auth.getUid()!=null){NotificationRepository.registerCurrentDevice(auth.getUid());badgeListener=NotificationBellController.bind(firestore,auth.getUid(),findViewById(R.id.homeNotificationButton),findViewById(R.id.homeNotificationBadge),v->open(EventlyDestination.NOTIFICATIONS));}loadEvents();}
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"security");}
    private void loadEvents(){LinearLayout content=findViewById(R.id.homeMainContent);content.removeAllViews();handler.removeCallbacks(refresh);TextView heading=text(getString(R.string.security_events_title),25,R.color.white,true),subtitle=text(getString(R.string.security_events_subtitle),14,R.color.white,false);subtitle.setPadding(0,dp(6),0,dp(18));content.addView(heading);content.addView(subtitle);EditText date=new EditText(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(52));params.setMargins(0,0,0,dp(18));date.setLayoutParams(params);date.setBackgroundResource(R.drawable.admin_events_search_background);date.setHint(R.string.date_filter_hint);date.setText(dateFilter);date.setFocusable(false);date.setClickable(true);date.setCompoundDrawablesRelativeWithIntrinsicBounds(0,0,R.drawable.ic_calendar_outline,0);date.setCompoundDrawablePadding(dp(12));date.setPadding(dp(16),0,dp(16),0);date.setTextColor(getColor(R.color.evently_ink));date.setHintTextColor(getColor(R.color.evently_muted));date.setOnClickListener(v->DateFilterDialog.show(this,value->{dateFilter=value;loadEvents();}));content.addView(date);firestore.collection("events").get().addOnSuccessListener(snapshot->{if(findViewById(R.id.homeMainContent)!=content)return;List<DocumentSnapshot> events=new ArrayList<>(snapshot.getDocuments());events.sort(Comparator.comparing(d->{java.util.Date parsed=EventAvailability.parseDate(d.getString("date"),d.getString("time"));return parsed==null?new java.util.Date(Long.MAX_VALUE):parsed;}));for(DocumentSnapshot event:events){schedule(event);if(!EventAvailability.isSaleOpen(event)||!"published".equals(event.getString("status"))||!matchesDate(event.getString("date"),event.getString("time")))continue;addCard(content,event);} }).addOnFailureListener(e->Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show());}
    private void addCard(LinearLayout list,DocumentSnapshot event){String id=event.getId(),title=safeString(event.getString("title"),"Događaj"),date=safeString(event.getString("date"),""),time=safeString(event.getString("time"),""),venue=safeString(event.getString("venueName"),""),performer=safeString(event.getString("performer"),"");int sold=Math.max(0,readInt(event.get("soldTickets")));LinearLayout card=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(13));card.setLayoutParams(params);card.setBackgroundResource(R.drawable.admin_event_card_background);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(18),dp(16),dp(18),dp(16));card.addView(text(title,18,R.color.evently_ink,true));if(!performer.isEmpty()){TextView value=text(performer,13,R.color.evently_purple,true);value.setPadding(0,dp(6),0,0);card.addView(value);}TextView meta=text(date+(time.isEmpty()?"":" • "+time)+(venue.isEmpty()?"":"\n"+venue),13,R.color.evently_muted,false);meta.setPadding(0,dp(7),0,0);card.addView(meta);card.setOnClickListener(v->LegacyScreenNavigator.openSecurityEvent(this,new SecurityEventPayload(id,title,date,time,venue,performer,sold),name));list.addView(card);}
    private boolean matchesDate(String date,String time){if(dateFilter.trim().isEmpty())return true;java.util.Date parsed=EventAvailability.parseDate(date,time);if(parsed==null)return false;Calendar c=Calendar.getInstance();c.setTime(parsed);String[] p=dateFilter.replace('.','/').replace('-','/').replace(" ","").split("/");try{if(p.length==3)return c.get(Calendar.DAY_OF_MONTH)==Integer.parseInt(p[0])&&c.get(Calendar.MONTH)+1==Integer.parseInt(p[1])&&c.get(Calendar.YEAR)==Integer.parseInt(p[2]);if(p.length==2)return c.get(Calendar.MONTH)+1==Integer.parseInt(p[0])&&c.get(Calendar.YEAR)==Integer.parseInt(p[1]);return p.length==1&&c.get(Calendar.YEAR)==Integer.parseInt(p[0]);}catch(Exception e){return false;}}
    private void schedule(DocumentSnapshot event){if(!"scheduled".equals(event.getString("saleStatus")))return;Timestamp start=event.getTimestamp("saleStartsAt");if(start==null)return;long delay=start.toDate().getTime()-System.currentTimeMillis();if(delay>0)handler.postDelayed(refresh,Math.min(delay+250,60_000));}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private int readInt(Object value){if(value instanceof Number)return((Number)value).intValue();try{return Integer.parseInt(String.valueOf(value));}catch(Exception e){return 0;}}
    @Override protected void onDestroy(){handler.removeCallbacks(refresh);if(badgeListener!=null)badgeListener.remove();super.onDestroy();}
}
