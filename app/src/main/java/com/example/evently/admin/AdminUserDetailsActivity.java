package com.example.evently.admin;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.model.AdminUserPurchaseGroup;
import com.example.evently.navigation.EventlyDestination;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Admin account details, purchase history and blocking controls. */
public final class AdminUserDetailsActivity extends EventlyBaseActivity {
    private String userId;
    @Override protected void onCreate(Bundle state){super.onCreate(state);userId=getIntent().getStringExtra(EventlyDestination.EXTRA_USER_ID);if(userId==null){finish();return;}setContentView(R.layout.activity_admin_user_details);applySystemBarPadding(findViewById(R.id.adminUserDetailsRoot));findViewById(R.id.adminUserDetailsBack).setOnClickListener(v->finish());loadUser();}
    private void loadUser(){firestore.collection("users").document(userId).get().addOnSuccessListener(user->{if(!user.exists()){finish();return;}String first=safeString(user.getString("firstName"),""),last=safeString(user.getString("lastName"),""),name=(first+" "+last).trim();if(name.isEmpty())name="Korisnik";((TextView)findViewById(R.id.adminUserDetailsName)).setText(name);((TextView)findViewById(R.id.adminUserDetailsEmail)).setText(safeString(user.getString("email"),""));((TextView)findViewById(R.id.adminUserDetailsInitial)).setText(name.substring(0,1).toUpperCase());String joined=user.getTimestamp("createdAt")==null?"—":new SimpleDateFormat("dd.MM.yyyy.",Locale.getDefault()).format(user.getTimestamp("createdAt").toDate());((TextView)findViewById(R.id.adminUserDetailsJoined)).setText(getString(R.string.admin_user_joined,joined));String imageUri=user.getString("profileImageUri");if(imageUri!=null&&!imageUri.trim().isEmpty()){ImageView image=findViewById(R.id.adminUserDetailsImage);image.setImageURI(Uri.parse(imageUri));image.setVisibility(View.VISIBLE);findViewById(R.id.adminUserDetailsInitial).setVisibility(View.GONE);}bindBlock(Boolean.TRUE.equals(user.getBoolean("blocked")));loadPurchases();}).addOnFailureListener(e->showError());}
    private void loadPurchases(){firestore.collection("tickets").whereEqualTo("userId",userId).get().addOnSuccessListener(snapshot->{int count=0;Set<String> events=new HashSet<>();Map<String,AdminUserPurchaseGroup> groups=new LinkedHashMap<>();for(DocumentSnapshot ticket:snapshot.getDocuments()){int quantity=Math.max(1,readInt(ticket.get("quantity")));count+=quantity;String eventId=ticket.getString("eventId");if(eventId==null)continue;events.add(eventId);AdminUserPurchaseGroup group=groups.get(eventId);if(group==null){group=new AdminUserPurchaseGroup(eventId);group.title=safeString(ticket.getString("eventTitle"),"Događaj");group.date=safeString(ticket.getString("eventDate"),"");group.time=safeString(ticket.getString("eventTime"),"");group.venue=safeString(ticket.getString("venueName"),"");groups.put(eventId,group);}group.quantity+=quantity;}((TextView)findViewById(R.id.adminUserDetailsTickets)).setText(getString(R.string.admin_user_tickets,count));((TextView)findViewById(R.id.adminUserDetailsEvents)).setText(getString(R.string.admin_user_events,events.size()));loadEventDetails(groups);}).addOnFailureListener(e->showError());}
    private void loadEventDetails(Map<String,AdminUserPurchaseGroup> groups){LinearLayout list=findViewById(R.id.adminUserPurchasedEventsList);list.removeAllViews();if(groups.isEmpty()){addEmpty(list);return;}int[] remaining={groups.size()};for(AdminUserPurchaseGroup group:groups.values())firestore.collection("events").document(group.eventId).get().addOnSuccessListener(event->{if(event.exists()){group.title=safeString(event.getString("title"),group.title);group.performer=safeString(event.getString("performer"),group.title);group.category=safeString(event.getString("category"),"Bez kategorije");group.date=safeString(event.getString("date"),group.date);group.time=safeString(event.getString("time"),group.time);group.venue=safeString(event.getString("venueName"),group.venue);}}).addOnCompleteListener(task->{if(--remaining[0]==0)renderEvents(list,groups);});}
    private void renderEvents(LinearLayout list,Map<String,AdminUserPurchaseGroup> groups){list.removeAllViews();List<AdminUserPurchaseGroup> sorted=new ArrayList<>(groups.values());sorted.sort((a,b)->{java.util.Date first=EventAvailability.parseDate(a.date,a.time),second=EventAvailability.parseDate(b.date,b.time);if(first==null&&second==null)return 0;if(first==null)return 1;if(second==null)return-1;return first.compareTo(second);});for(AdminUserPurchaseGroup group:sorted){LinearLayout card=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(12));card.setLayoutParams(params);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(17),dp(16),dp(17),dp(16));card.setBackgroundResource(R.drawable.admin_event_card_background);card.addView(text(group.title,18,R.color.evently_ink,true));TextView performer=text(getString(R.string.admin_user_event_performer,safeString(group.performer,group.title)),13,R.color.evently_purple,true);performer.setPadding(0,dp(6),0,0);card.addView(performer);TextView category=text(getString(R.string.admin_user_event_category,safeString(group.category,"Bez kategorije")),13,R.color.evently_muted,false);category.setPadding(0,dp(5),0,0);card.addView(category);TextView meta=text(group.date+(group.time.isEmpty()?"":" • "+group.time)+(group.venue.isEmpty()?"":"\n"+group.venue),13,R.color.evently_muted,false);meta.setPadding(0,dp(6),0,0);card.addView(meta);TextView quantity=text(getString(R.string.admin_user_event_tickets,group.quantity),14,R.color.evently_purple,true);quantity.setPadding(0,dp(10),0,0);card.addView(quantity);list.addView(card);}}
    private void addEmpty(LinearLayout list){TextView empty=text(getString(R.string.admin_user_no_events),14,R.color.evently_muted,false);empty.setPadding(dp(16),dp(22),dp(16),dp(22));empty.setGravity(Gravity.CENTER);empty.setBackgroundResource(R.drawable.admin_event_card_background);list.addView(empty);}
    private void bindBlock(boolean blocked){MaterialButton button=findViewById(R.id.adminUserBlockButton);button.setText(blocked?R.string.admin_user_unblock:R.string.admin_user_block);button.setBackgroundTintList(ColorStateList.valueOf(getColor(blocked?R.color.evently_success:R.color.evently_error)));button.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(blocked?R.string.admin_user_unblock:R.string.admin_user_block).setMessage(blocked?R.string.admin_user_unblock:R.string.admin_user_block).setNegativeButton(android.R.string.cancel,null).setPositiveButton(android.R.string.ok,(d,w)->firestore.collection("users").document(userId).update("blocked",!blocked,"blockedAt",!blocked?FieldValue.serverTimestamp():FieldValue.delete()).addOnSuccessListener(x->{Toast.makeText(this,R.string.admin_user_status_changed,Toast.LENGTH_SHORT).show();loadUser();}).addOnFailureListener(e->showError())).show());}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private int readInt(Object value){if(value instanceof Number)return((Number)value).intValue();try{return Integer.parseInt(String.valueOf(value));}catch(Exception e){return 0;}}
    private void showError(){Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();}
}
