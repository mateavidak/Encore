package com.example.evently.user;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.home.HomeActivity;
import com.example.evently.model.PurchasePayload;
import com.example.evently.model.SeatZone;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Published event details and entry point into the purchase flow. */
public final class UserEventDetailsActivity extends EventlyBaseActivity {
    private String name;
    private String eventId;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Evently");
        eventId=getIntent().getStringExtra(EventlyDestination.EXTRA_EVENT_ID);
        if(eventId==null||eventId.trim().isEmpty()){finish();return;}
        setContentView(R.layout.activity_user_event_details);
        applySystemBarPadding(findViewById(R.id.userEventDetailsRoot));
        findViewById(R.id.userDetailsBack).setOnClickListener(v->finish());
        findViewById(R.id.navUserDetailsHome).setOnClickListener(v->startActivity(new Intent(this, HomeActivity.class).putExtra(EventlyDestination.EXTRA_USER_NAME,name).putExtra(EventlyDestination.EXTRA_USER_ROLE,"user")));
        findViewById(R.id.navUserDetailsEvents).setOnClickListener(v->open(EventlyDestination.EVENTS));
        findViewById(R.id.navUserDetailsTickets).setOnClickListener(v->open(EventlyDestination.TICKETS));
        findViewById(R.id.navUserDetailsFavorites).setOnClickListener(v->open(EventlyDestination.FAVORITES));
        findViewById(R.id.navUserDetailsProfile).setOnClickListener(v->open(EventlyDestination.PROFILE));
        loadEvent();
    }
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"user");}
    private void loadEvent(){firestore.collection("events").document(eventId).get().addOnSuccessListener(this::bindEvent).addOnFailureListener(e->showError());}
    private void bindEvent(DocumentSnapshot event){
        if(!event.exists()||!EventAvailability.isVisibleForPurchase(event)){open(EventlyDestination.EVENTS);finish();return;}
        bindImage(findViewById(R.id.userDetailsHero),event.getString("imageUri"));
        String title=safeString(event.getString("title"),"Događaj");
        String date=safeString(event.getString("date"),"Datum nije dodat"); String time=safeString(event.getString("time"),"");
        String venue=safeString(event.getString("venueName"),"Lokacija nije dodata"); String city=safeString(event.getString("venueCity"),"");
        ((TextView)findViewById(R.id.userDetailsTitle)).setText(title);
        TextView performer=findViewById(R.id.userDetailsPerformer);String performerValue=event.getString("performer");
        if(performerValue!=null&&!performerValue.trim().isEmpty()){performer.setText(getString(R.string.event_performer_value,performerValue));performer.setVisibility(View.VISIBLE);}
        ((TextView)findViewById(R.id.userDetailsCategory)).setText(localizedCategory(safeString(event.getString("category"),"")));
        ((TextView)findViewById(R.id.userDetailsDate)).setText(getString(R.string.event_date_value,date+(time.isEmpty()?"":", "+time)));
        ((TextView)findViewById(R.id.userDetailsVenue)).setText(getString(R.string.event_location_value,venue+(city.isEmpty()?"":", "+city)));
        ((TextView)findViewById(R.id.userDetailsDescription)).setText(safeString(event.getString("description"),"Opis događaja nije dodat."));
        Object tickets=event.get("tickets"); renderPrices(tickets);
        setupPurchase(title,date,time,venue,tickets,readInt(event.get("soldTickets")),readInt(event.get("venueCapacity")),event.get("occupiedSeats"));
        loadOwnedTickets();
    }
    private void bindImage(ImageView image,String value){image.setScaleType(ImageView.ScaleType.CENTER_CROP);if(value!=null&&!value.trim().isEmpty())image.setImageURI(Uri.parse(value));else{image.setImageResource(R.drawable.create_event_tickets_illustration);int p=dp(42);image.setPadding(p,p,p,p);}}

    @SuppressWarnings("unchecked") private void setupPurchase(String title,String date,String time,String venue,Object value,int sold,int venueCapacity,Object occupiedValue){
        View button=findViewById(R.id.userBuyTicketsButton);if(!(value instanceof Map)){comingSoon(button);return;} Map<String,Object> tickets=(Map<String,Object>)value;String mode=String.valueOf(tickets.get("mode"));
        if("standing".equals(mode)){double price=parsePrice(tickets.get("price"));int ticketCapacity=readInt(tickets.get("capacity"));int capacity=ticketCapacity>0?ticketCapacity:venueCapacity;int available=capacity>0?Math.max(0,capacity-Math.max(0,sold)):9999;button.setOnClickListener(v->LegacyScreenNavigator.openPurchase(this,EventlyDestination.TICKET_PURCHASE,PurchasePayload.standing(eventId,title,date,time,venue,price,available,1),name,"user"));return;}
        if("seated".equals(mode)&&tickets.get("zonePrices") instanceof Map){Map<String,Object> prices=(Map<String,Object>)tickets.get("zonePrices");List<SeatZone> zones=buildZones(Math.max(1,venueCapacity));for(SeatZone zone:zones){Object price=prices.get(zone.key);if(price==null&&zone.key.startsWith("zone_"))price=prices.get("parter");if(price==null&&"vip".equals(zone.key))price=prices.get("VIP");if(price==null&&"parter".equals(zone.key))price=prices.get("Parter");if(price==null&&"balcony".equals(zone.key))price=prices.get("Balkon");zone.price=parsePrice(price);}Set<Integer> occupied=parseOccupied(occupiedValue);button.setOnClickListener(v->LegacyScreenNavigator.openPurchase(this,EventlyDestination.SEAT_SELECTION,PurchasePayload.seatSelection(eventId,title,date,time,venue,Math.max(1,venueCapacity),zones,occupied,new HashSet<>()),name,"user"));return;}
        comingSoon(button);
    }
    private void comingSoon(View button){button.setOnClickListener(v->Toast.makeText(this,R.string.user_event_buy_coming_soon,Toast.LENGTH_SHORT).show());}
    private List<SeatZone> buildZones(int capacity){int rows=Math.max(1,(int)Math.ceil(capacity/16d));List<SeatZone> zones=new ArrayList<>();zones.add(new SeatZone("vip","VIP",1,Math.min(10,rows)));if(rows<=10)return zones;int parterEnd=Math.min(30,rows);zones.add(new SeatZone("parter","Parter",11,parterEnd));if(rows<=30)return zones;int balconyStart=Math.max(31,rows-19),start=31,number=1;while(start<balconyStart){int end=Math.min(start+19,balconyStart-1);zones.add(new SeatZone("zone_"+number,"Zona "+number,start,end));start=end+1;number++;}zones.add(new SeatZone("balcony","Balkon",balconyStart,rows));return zones;}
    private Set<Integer> parseOccupied(Object value){Set<Integer> result=new HashSet<>();if(!(value instanceof List))return result;for(Object item:(List<?>)value){if(item instanceof Number){result.add(((Number)item).intValue());continue;}Matcher m=Pattern.compile("R(\\d+)-S(\\d+)",Pattern.CASE_INSENSITIVE).matcher(String.valueOf(item));if(m.matches())result.add((Integer.parseInt(m.group(1))-1)*16+Integer.parseInt(m.group(2))-1);}return result;}

    @SuppressWarnings("unchecked") private void renderPrices(Object value){LinearLayout list=findViewById(R.id.userDetailsTicketsList);list.removeAllViews();if(!(value instanceof Map)){addPrice(list,getString(R.string.ticket_generic),getString(R.string.ticket_price_missing));return;}Map<String,Object> tickets=(Map<String,Object>)value;if("seated".equals(String.valueOf(tickets.get("mode")))&&tickets.get("zonePrices") instanceof Map){Map<String,Object> prices=(Map<String,Object>)tickets.get("zonePrices");Object definitions=tickets.get("zoneDefinitions");if(definitions instanceof List){for(Object item:(List<?>)definitions){if(!(item instanceof Map))continue;Map<String,Object>d=(Map<String,Object>)item;addPrice(list,getString(R.string.ticket_zone_rows,localizedTicket(clean(d.get("name"))),readInt(d.get("startRow")),readInt(d.get("endRow"))),priceText(prices.get(clean(d.get("key")))));}}else{addPrice(list,localizedTicket("VIP"),priceText(prices.get("vip"),prices.get("VIP")));addPrice(list,localizedTicket("Parter"),priceText(prices.get("parter"),prices.get("Parter")));addPrice(list,localizedTicket("Balkon"),priceText(prices.get("balcony"),prices.get("Balkon")));}}else addPrice(list,getString(R.string.ticket_regular),priceText(tickets.get("price")));}
    private void addPrice(LinearLayout list,String title,String value){LinearLayout row=new LinearLayout(this);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,0,0,dp(9));row.setLayoutParams(p);row.setBackgroundResource(R.drawable.admin_event_card_background);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(16),dp(14),dp(16),dp(14));TextView left=text(title,R.color.evently_ink);left.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));row.addView(left);row.addView(text(value,R.color.evently_purple));list.addView(row);}
    private TextView text(String value,int color){TextView view=new TextView(this);view.setText(value);view.setTextSize(14);view.setTextColor(getColor(color));view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private void loadOwnedTickets(){if(auth.getUid()==null)return;firestore.collection("tickets").whereEqualTo("userId",auth.getUid()).get().addOnSuccessListener(s->{int count=0;for(DocumentSnapshot ticket:s.getDocuments())if(eventId.equals(ticket.getString("eventId")))count+=Math.max(1,readInt(ticket.get("quantity")));if(count>0)showOwned(count);});}
    private void showOwned(int count){TextView message=findViewById(R.id.userOwnedTicketsMessage);String value=getString(R.string.user_event_owned_tickets,count);int start=value.lastIndexOf("ovde");SpannableString text=new SpannableString(value);if(start>=0)text.setSpan(new ClickableSpan(){public void onClick(View widget){open(EventlyDestination.TICKETS);}},start,start+4,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);message.setText(text);message.setMovementMethod(LinkMovementMethod.getInstance());message.setHighlightColor(Color.TRANSPARENT);message.setVisibility(View.VISIBLE);}
    private int readInt(Object value){if(value instanceof Number)return ((Number)value).intValue();try{return Integer.parseInt(clean(value));}catch(Exception e){return 0;}}
    private double parsePrice(Object value){String v=clean(value).replace("RSD","").replace("rsd","").replace(" ","");if(v.contains(","))v=v.replace(".","").replace(",",".");try{return Double.parseDouble(v);}catch(Exception e){return 0;}}
    private String priceText(Object... values){for(Object value:values){String v=clean(value);if(!v.isEmpty()){double amount=parsePrice(v);NumberFormat f=NumberFormat.getNumberInstance(new Locale("sr","RS"));f.setMaximumFractionDigits(2);return f.format(amount)+" RSD";}}return getString(R.string.ticket_price_missing);}
    private String clean(Object value){return value==null?"":String.valueOf(value).trim();}
    private String localizedCategory(String value){if("koncert".equalsIgnoreCase(value)||"concert".equalsIgnoreCase(value))return getString(R.string.category_concert);if("predstava".equalsIgnoreCase(value)||"theatre".equalsIgnoreCase(value))return getString(R.string.category_theatre);if("utakmica".equalsIgnoreCase(value)||"match".equalsIgnoreCase(value))return getString(R.string.category_match);return value;}
    private String localizedTicket(String value){return value==null?"":value;}
    private void showError(){Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();}
}
