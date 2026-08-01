package com.example.evently.user;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.home.HomeActivity;
import com.example.evently.model.UserTicketGroup;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.DateFilterDialog;
import com.google.firebase.firestore.DocumentSnapshot;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Purchased-ticket groups, filtering and navigation, independent from MainActivity. */
public final class UserTicketsActivity extends EventlyBaseActivity {
    private String name;
    private String dateFilter="";
    @Override protected void onCreate(Bundle state){super.onCreate(state);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Evently");setContentView(R.layout.activity_user_tickets);applySystemBarPadding(findViewById(R.id.userTicketsRoot));findViewById(R.id.navTicketsHome).setOnClickListener(v->startActivity(new Intent(this, HomeActivity.class).putExtra(EventlyDestination.EXTRA_USER_NAME,name).putExtra(EventlyDestination.EXTRA_USER_ROLE,"user")));findViewById(R.id.navTicketsEvents).setOnClickListener(v->open(EventlyDestination.EVENTS));findViewById(R.id.navTicketsFavorites).setOnClickListener(v->open(EventlyDestination.FAVORITES));findViewById(R.id.navTicketsProfile).setOnClickListener(v->open(EventlyDestination.PROFILE));EditText date=findViewById(R.id.userTicketsDateFilter);date.setOnClickListener(v->DateFilterDialog.show(this,value->{dateFilter=value;date.setText(value);loadTickets();}));loadTickets();}
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"user");}
    private void loadTickets(){LinearLayout list=findViewById(R.id.userTicketsList);if(auth.getUid()==null){addEmpty(list);return;}firestore.collection("tickets").whereEqualTo("userId",auth.getUid()).get().addOnSuccessListener(snapshot->{list.removeAllViews();Map<String,UserTicketGroup> groups=new LinkedHashMap<>();for(DocumentSnapshot ticket:snapshot.getDocuments()){String eventId=safeString(ticket.getString("eventId"),ticket.getId());UserTicketGroup group=groups.get(eventId);if(group==null){group=new UserTicketGroup();group.eventId=eventId;group.title=safeString(ticket.getString("eventTitle"),"Događaj");group.date=safeString(ticket.getString("eventDate"),"");group.time=safeString(ticket.getString("eventTime"),"");group.venue=safeString(ticket.getString("venueName"),"");groups.put(eventId,group);}group.quantity+=Math.max(1,readInt(ticket.get("quantity")));group.totalPrice+=parsePrice(ticket.get("totalPrice"));Object descriptions=ticket.get("seatDescriptions");if(descriptions instanceof List)for(Object item:(List<?>)descriptions){String value=String.valueOf(item);if(!group.seatDescriptions.contains(value))group.seatDescriptions.add(value);}}
            List<UserTicketGroup> sorted=new ArrayList<>(groups.values());sorted.sort((a,b)->{java.util.Date first=EventAvailability.parseDate(a.date,a.time),second=EventAvailability.parseDate(b.date,b.time);if(first==null&&second==null)return 0;if(first==null)return 1;if(second==null)return-1;return first.compareTo(second);});int count=0;for(UserTicketGroup group:sorted){if(!matchesDate(group.date,group.time))continue;addCard(list,group);count++;}if(count==0)addEmpty(list);
        }).addOnFailureListener(e->{addEmpty(list);Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();});}
    private void addCard(LinearLayout list,UserTicketGroup group){LinearLayout card=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(14));card.setLayoutParams(params);card.setBackgroundResource(R.drawable.admin_event_card_background);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(18),dp(18),dp(18),dp(18));card.setClickable(true);card.setFocusable(true);card.setOnClickListener(v->LegacyScreenNavigator.openEventTickets(this,group.eventId,name,"user"));TextView title=text(group.title,19,R.color.evently_ink,true);TextView meta=text(group.date+(group.time.isEmpty()?"":" • "+group.time)+(group.venue.isEmpty()?"":"\n"+group.venue),14,R.color.evently_muted,false);meta.setPadding(0,dp(8),0,0);card.addView(title);card.addView(meta);if(!group.seatDescriptions.isEmpty()){StringBuilder seats=new StringBuilder(getString(R.string.payment_selected_seats));for(String description:group.seatDescriptions)seats.append("\n").append(localizedSeat(description));TextView seatView=text(seats.toString(),13,R.color.evently_muted,false);seatView.setPadding(0,dp(10),0,0);card.addView(seatView);}LinearLayout footer=new LinearLayout(this);footer.setPadding(0,dp(16),0,0);TextView quantity=text(getString(R.string.my_tickets_quantity,group.quantity),14,R.color.evently_purple,true);quantity.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));footer.addView(quantity);footer.addView(text(formatRsd(group.totalPrice),15,R.color.evently_ink,true));card.addView(footer);list.addView(card);}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private void addEmpty(LinearLayout list){list.removeAllViews();TextView empty=text(getString(R.string.my_tickets_empty),15,R.color.evently_muted,false);empty.setBackgroundResource(R.drawable.admin_event_card_background);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(34),dp(20),dp(34));list.addView(empty);}
    private boolean matchesDate(String date,String time){if(dateFilter.trim().isEmpty())return true;java.util.Date parsed=EventAvailability.parseDate(date,time);if(parsed==null)return false;Calendar c=Calendar.getInstance();c.setTime(parsed);String[] p=dateFilter.replace('.','/').replace('-','/').replace(" ","").split("/");try{if(p.length==3)return c.get(Calendar.DAY_OF_MONTH)==Integer.parseInt(p[0])&&c.get(Calendar.MONTH)+1==Integer.parseInt(p[1])&&c.get(Calendar.YEAR)==Integer.parseInt(p[2]);if(p.length==2)return c.get(Calendar.MONTH)+1==Integer.parseInt(p[0])&&c.get(Calendar.YEAR)==Integer.parseInt(p[1]);return p.length==1&&c.get(Calendar.YEAR)==Integer.parseInt(p[0]);}catch(Exception e){return false;}}
    private String localizedSeat(String value){Matcher m=Pattern.compile("(?:Red|Row)\\s+(\\d+),\\s*(?:sedište|sediste|seat)\\s+(\\d+)",Pattern.CASE_INSENSITIVE).matcher(value);return m.matches()?getString(R.string.seat_row_number,Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2))):value;}
    private int readInt(Object value){if(value instanceof Number)return((Number)value).intValue();try{return Integer.parseInt(String.valueOf(value));}catch(Exception e){return 0;}}
    private double parsePrice(Object value){String text=value==null?"":String.valueOf(value).replace("RSD","").replace("rsd","").replace(" ","").trim();if(text.contains(","))text=text.replace(".","").replace(",",".");try{return Double.parseDouble(text);}catch(Exception e){return 0;}}
    private String formatRsd(double amount){NumberFormat format=NumberFormat.getNumberInstance(new Locale("sr","RS"));format.setMinimumFractionDigits(amount%1==0?0:2);format.setMaximumFractionDigits(2);return format.format(amount)+" RSD";}
}
