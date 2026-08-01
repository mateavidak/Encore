package com.example.evently.user;

import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.SeatZones;
import com.example.evently.model.IndividualTicket;
import com.example.evently.model.SeatZone;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** All individual tickets owned by the user for one event. */
public final class EventTicketsActivity extends EventlyBaseActivity {
    private String name,eventId;
    @Override protected void onCreate(Bundle state){super.onCreate(state);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Evently");eventId=getIntent().getStringExtra(EventlyDestination.EXTRA_EVENT_ID);if(eventId==null){finish();return;}setContentView(R.layout.activity_event_tickets);applySystemBarPadding(findViewById(R.id.eventTicketsRoot));findViewById(R.id.eventTicketsBack).setOnClickListener(v->finish());loadEvent();}
    private void loadEvent(){firestore.collection("events").document(eventId).get().addOnSuccessListener(event->{if(!event.exists()){finish();return;}String title=safeString(event.getString("title"),"Događaj");String image=event.getString("imageUri");String venue=safeString(event.getString("venueName"),"Lokacija nije dodata");String city=safeString(event.getString("venueCity"),"");((TextView)findViewById(R.id.eventTicketsEventTitle)).setText(title);bindImage(findViewById(R.id.eventTicketsHero),image);loadTickets(title,image,venue+(city.isEmpty()?"":", "+city),SeatZones.build(Math.max(1,readInt(event.get("venueCapacity")))));}).addOnFailureListener(e->showError());}
    private void bindImage(ImageView view,String value){view.setScaleType(ImageView.ScaleType.CENTER_CROP);if(value!=null&&!value.trim().isEmpty())view.setImageURI(Uri.parse(value));else{view.setImageResource(R.drawable.create_event_tickets_illustration);int p=dp(36);view.setPadding(p,p,p,p);}}
    private void loadTickets(String title,String image,String location,List<SeatZone> zones){if(auth.getUid()==null)return;LinearLayout list=findViewById(R.id.eventTicketsList);firestore.collection("tickets").whereEqualTo("userId",auth.getUid()).get().addOnSuccessListener(snapshot->{list.removeAllViews();int number=1;for(DocumentSnapshot document:snapshot.getDocuments()){if(!eventId.equals(document.getString("eventId")))continue;int quantity=Math.max(1,readInt(document.get("quantity")));List<?> labels=document.get("seatLabels") instanceof List?(List<?>)document.get("seatLabels"):new ArrayList<>();List<?> descriptions=document.get("seatDescriptions") instanceof List?(List<?>)document.get("seatDescriptions"):new ArrayList<>();List<?> scanned=document.get("scannedTicketCodes") instanceof List?(List<?>)document.get("scannedTicketCodes"):new ArrayList<>();for(int i=0;i<quantity;i++){String label=i<labels.size()?String.valueOf(labels.get(i)):"";String description=i<descriptions.size()?localizedSeat(String.valueOf(descriptions.get(i))):getString(R.string.ticket_general_admission);int[] position=parsePosition(label);String section=getString(R.string.ticket_general_admission);if(position[0]>0)section=SeatZones.forRow(zones,position[0]).name+" "+SeatZones.section(position[1]);String code=document.getId()+"-"+i;addCard(list,new IndividualTicket(eventId,code,title,image,section,description,location,number++,scanned.contains(code)));}}}).addOnFailureListener(e->showError());}
    private void addCard(LinearLayout list,IndividualTicket ticket){LinearLayout card=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(12));card.setLayoutParams(params);card.setBackgroundResource(R.drawable.admin_event_card_background);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(18),dp(16),dp(18),dp(16));card.setClickable(true);card.setFocusable(true);card.setOnClickListener(v->LegacyScreenNavigator.openFullscreenTicket(this,ticket,name,"user"));card.addView(text(getString(R.string.ticket_number,ticket.number),17,R.color.evently_ink,true));TextView section=text(ticket.section,14,R.color.evently_purple,true);section.setPadding(0,dp(8),0,0);card.addView(section);TextView seat=text(ticket.seatDescription,14,R.color.evently_muted,false);seat.setPadding(0,dp(5),0,0);card.addView(seat);if(ticket.scanned){TextView scanned=text(getString(R.string.ticket_scanned),13,R.color.evently_success,true);scanned.setPadding(0,dp(9),0,0);card.addView(scanned);}list.addView(card);}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private int[] parsePosition(String value){Matcher matcher=Pattern.compile("R(\\d+)-S(\\d+)",Pattern.CASE_INSENSITIVE).matcher(value);return matcher.matches()?new int[]{Integer.parseInt(matcher.group(1)),Integer.parseInt(matcher.group(2))}:new int[]{0,0};}
    private String localizedSeat(String value){Matcher matcher=Pattern.compile("(?:Red|Row)\\s+(\\d+),\\s*(?:sedište|sediste|seat)\\s+(\\d+)",Pattern.CASE_INSENSITIVE).matcher(value);return matcher.matches()?getString(R.string.seat_row_number,Integer.parseInt(matcher.group(1)),Integer.parseInt(matcher.group(2))):value;}
    private int readInt(Object value){if(value instanceof Number)return((Number)value).intValue();try{return Integer.parseInt(String.valueOf(value));}catch(Exception e){return 0;}}
    private void showError(){Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();}
}
