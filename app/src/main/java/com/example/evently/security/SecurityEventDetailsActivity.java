package com.example.evently.security;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.model.SecurityEventPayload;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.firestore.DocumentSnapshot;

/** Scan progress and the current security user's scan history for one event. */
public final class SecurityEventDetailsActivity extends EventlyBaseActivity {
    private SecurityEventPayload event;
    private String name;
    @Override protected void onCreate(Bundle state){super.onCreate(state);event=(SecurityEventPayload)getIntent().getSerializableExtra(EventlyDestination.EXTRA_SECURITY_EVENT);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Security");if(event==null){finish();return;}setContentView(R.layout.activity_security_event_details);applySystemBarPadding(findViewById(R.id.securityEventDetailsRoot));((TextView)findViewById(R.id.securityEventTitle)).setText(event.title);((TextView)findViewById(R.id.securityEventMeta)).setText(event.date+(event.time.isEmpty()?"":" • "+event.time)+(event.venue.isEmpty()?"":"\n"+event.venue));((TextView)findViewById(R.id.securityEventScanProgress)).setText(getString(R.string.security_event_scan_progress,0,event.soldTickets));findViewById(R.id.securityEventBack).setOnClickListener(v->finish());findViewById(R.id.securityEventNavHome).setOnClickListener(v->open(EventlyDestination.SECURITY_HOME));findViewById(R.id.securityEventNavScan).setOnClickListener(v->open(EventlyDestination.SECURITY_SCAN));findViewById(R.id.securityEventNavProfile).setOnClickListener(v->open(EventlyDestination.PROFILE));loadScans();}
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"security");}
    private void loadScans(){LinearLayout list=findViewById(R.id.securityEventScansList);if(auth.getUid()==null)return;firestore.collection("scanHistory").whereEqualTo("eventId",event.eventId).get().addOnSuccessListener(snapshot->{list.removeAllViews();int total=0,own=0;for(DocumentSnapshot scan:snapshot.getDocuments()){if(!event.eventId.equals(scan.getString("eventId")))continue;total++;if(auth.getUid().equals(scan.getString("securityId"))){own++;addRow(list,scan);}}((TextView)findViewById(R.id.securityEventScanProgress)).setText(getString(R.string.security_event_scan_progress,total,event.soldTickets));if(own==0)addEmpty(list);}).addOnFailureListener(e->Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show());}
    private void addRow(LinearLayout list,DocumentSnapshot scan){LinearLayout card=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(12));card.setLayoutParams(params);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(17),dp(15),dp(17),dp(15));card.setBackgroundResource(R.drawable.admin_event_card_background);card.addView(text(getString(R.string.security_scan_success),15,R.color.evently_success,true));TextView place=text(getString(R.string.security_scan_section,safeString(scan.getString("section"),getString(R.string.ticket_general_admission)))+"\n"+getString(R.string.security_scan_row,safeString(scan.getString("row"),"—"))+"  "+getString(R.string.security_scan_seat,safeString(scan.getString("seat"),"—")),14,R.color.evently_muted,false);place.setPadding(0,dp(7),0,0);card.addView(place);list.addView(card);}
    private void addEmpty(LinearLayout list){TextView empty=text(getString(R.string.security_event_no_scans),15,R.color.evently_muted,false);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(18),dp(32),dp(18),dp(32));empty.setBackgroundResource(R.drawable.admin_event_card_background);list.addView(empty);}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
}
