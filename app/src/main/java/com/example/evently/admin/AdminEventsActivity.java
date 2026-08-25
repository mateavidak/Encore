package com.example.evently.admin;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.data.EventCategories;
import com.example.evently.home.AdminHomeActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.DateFilterDialog;
import com.example.evently.ui.UserEventCardRenderer;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class AdminEventsActivity extends EventlyBaseActivity {
    private String name,status,search="",dateFilter="",categoryFilter="all";
    @Override protected void onCreate(Bundle state){super.onCreate(state);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Admin");status=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_SELECTED_FILTER),"all");render();}
    private void render(){setContentView(R.layout.activity_admin_events);applySystemBarPadding(findViewById(R.id.adminEventsRoot));EditText input=findViewById(R.id.adminEventsSearchInput);input.setText(search);input.setSelection(input.length());input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void afterTextChanged(Editable e){}public void onTextChanged(CharSequence s,int start,int before,int count){search=s.toString();loadEvents();}});EditText date=findViewById(R.id.adminEventsDateFilter);date.setText(dateFilter);date.setOnClickListener(v->DateFilterDialog.show(this,value->{dateFilter=value;date.setText(value);loadEvents();}));findViewById(R.id.adminEventsCreateButton).setOnClickListener(v->LegacyScreenNavigator.openCreateEvent(this,null,name));chip(R.id.filterAll,"all");chip(R.id.filterPublished,"published");chip(R.id.filterDraft,"draft");chip(R.id.filterCompleted,"completed");chip(R.id.filterArchived,"archived");centerChip();findViewById(R.id.navAdminDashboardFromEvents).setOnClickListener(v->startActivity(new Intent(this, AdminHomeActivity.class).putExtra(EventlyDestination.EXTRA_USER_NAME,name).putExtra(EventlyDestination.EXTRA_USER_ROLE,"admin")));findViewById(R.id.navAdminEventsProfile).setOnClickListener(v->open(EventlyDestination.PROFILE));findViewById(R.id.navAdminTicketsFromEvents).setOnClickListener(v->open(EventlyDestination.ADMIN_TICKETS));findViewById(R.id.navAdminUsersFromEvents).setOnClickListener(v->open(EventlyDestination.ADMIN_USERS));loadEvents();}
    private void setupCategoryFilter(){AutoCompleteTextView input=findViewById(R.id.adminEventsCategoryFilter);String[] labels=EventCategories.labels(this,true);input.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,labels));input.setText(labels[EventCategories.positionOf(categoryFilter,true)],false);input.setOnItemClickListener((parent,view,position,id)->{categoryFilter=EventCategories.fromPosition(position,true);loadEvents();});input.setOnClickListener(v->input.showDropDown());}
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"admin");}
    private void chip(int id,String value){TextView chip=findViewById(id);boolean selected=value.equals(status);chip.setBackgroundResource(selected?R.drawable.admin_events_filter_selected:R.drawable.admin_events_filter_unselected);chip.setTextColor(getColor(selected?R.color.white:R.color.evently_ink));chip.setOnClickListener(v->{status=value;render();});}
    private void centerChip(){setupCategoryFilter();int id="published".equals(status)?R.id.filterPublished:"draft".equals(status)?R.id.filterDraft:"completed".equals(status)?R.id.filterCompleted:"archived".equals(status)?R.id.filterArchived:R.id.filterAll;HorizontalScrollView scroll=findViewById(R.id.adminEventsFilterScroll);View selected=findViewById(id);scroll.post(()->scroll.smoothScrollTo(Math.max(0,selected.getLeft()-dp(8)),0));}
    private void loadEvents(){LinearLayout list=findViewById(R.id.adminEventsList);if(list==null)return;list.removeAllViews();firestore.collection("events").get().addOnSuccessListener(snapshot->{if(findViewById(R.id.adminEventsList)!=list)return;List<DocumentSnapshot> events=new ArrayList<>(snapshot.getDocuments());events.sort(Comparator.comparing(d->{java.util.Date parsed=EventAvailability.parseDate(d.getString("date"),d.getString("time"));return parsed==null?new java.util.Date(Long.MAX_VALUE):parsed;}));int count=0;for(DocumentSnapshot event:events){String title=safeString(event.getString("title"),"Događaj bez naziva"),performer=safeString(event.getString("performer"),""),date=safeString(event.getString("date"),"Datum nije dodat"),time=safeString(event.getString("time"),""),venue=safeString(event.getString("venueName"),"Lokacija nije dodata"),eventStatus=safeString(event.getString("status"),"draft");java.util.Date start=EventAvailability.parseDate(date,time);if(start!=null&&start.before(new java.util.Date())&&!"completed".equals(eventStatus)&&!"archived".equals(eventStatus)){eventStatus="completed";event.getReference().update("status","completed","updatedAt",FieldValue.serverTimestamp());}if(!"all".equals(status)&&!status.equals(eventStatus))continue;if(!matchesCategory(event.getString("category"))||!matchesSearch(title,venue,performer,event.getString("category"))||!matchesDate(date,time))continue;addCard(list,event.getId(),title,performer,date,time,venue,event.getString("imageUri"),eventStatus);count++;}if(count==0)addEmpty(list);}).addOnFailureListener(e->{addEmpty(list);Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();});}
    private boolean matchesSearch(String title,String venue,String performer,String category){String value=search.trim().toLowerCase(Locale.ROOT);return value.isEmpty()||title.toLowerCase(Locale.ROOT).contains(value)||venue.toLowerCase(Locale.ROOT).contains(value)||performer.toLowerCase(Locale.ROOT).contains(value)||EventCategories.label(this,category).toLowerCase(Locale.ROOT).contains(value);}
    private boolean matchesCategory(String category){return "all".equals(categoryFilter)||categoryFilter.equals(EventCategories.normalize(category));}
    private boolean matchesDate(String date,String time){if(dateFilter.trim().isEmpty())return true;java.util.Date parsed=EventAvailability.parseDate(date,time);if(parsed==null)return false;Calendar c=Calendar.getInstance();c.setTime(parsed);String[] p=dateFilter.replace('.','/').replace('-','/').replace(" ","").split("/");try{if(p.length==3)return c.get(Calendar.DAY_OF_MONTH)==Integer.parseInt(p[0])&&c.get(Calendar.MONTH)+1==Integer.parseInt(p[1])&&c.get(Calendar.YEAR)==Integer.parseInt(p[2]);if(p.length==2)return c.get(Calendar.MONTH)+1==Integer.parseInt(p[0])&&c.get(Calendar.YEAR)==Integer.parseInt(p[1]);return p.length==1&&c.get(Calendar.YEAR)==Integer.parseInt(p[0]);}catch(Exception e){return false;}}
    private void addEmpty(LinearLayout list){TextView empty=new TextView(this);empty.setText(R.string.event_empty_state);empty.setBackgroundResource(R.drawable.admin_event_card_background);empty.setTextColor(getColor(R.color.evently_muted));empty.setTextSize(15);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(18),dp(28),dp(18),dp(28));list.addView(empty);}
    private void addCard(LinearLayout list,String id,String title,String performer,String date,String time,String venue,String imageUri,String eventStatus){UserEventCardRenderer.addAdmin(this,list,id,title,date,time,venue,performer,imageUri,statusLabel(eventStatus),statusColor(eventStatus),statusBackground(eventStatus),()->LegacyScreenNavigator.openAdminEntity(this,EventlyDestination.ADMIN_EVENT_DETAILS,id,name));}
    private TextView meta(String value,int top){TextView view=text(value,13,R.color.evently_muted,false);view.setPadding(0,dp(top),0,0);view.setSingleLine(true);view.setEllipsize(TextUtils.TruncateAt.END);return view;}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor((color>>>24)==0x7f?getColor(color):color);if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private int statusBackground(String value){if("published".equals(value))return R.drawable.admin_events_status_published;if("completed".equals(value))return R.drawable.admin_events_status_completed;if("archived".equals(value))return R.drawable.admin_events_status_archived;return R.drawable.admin_events_status_draft;}
    private int statusColor(String value){if("published".equals(value))return Color.parseColor("#087A46");if("completed".equals(value)||"archived".equals(value))return Color.parseColor("#5E5685");return Color.parseColor("#B45B00");}
    private String statusLabel(String value){if("published".equals(value))return getString(R.string.status_published);if("completed".equals(value))return getString(R.string.status_completed);if("archived".equals(value))return getString(R.string.status_archived);return getString(R.string.status_draft);}
    private String statusMetric(String value){if("published".equals(value))return getString(R.string.metric_published);if("completed".equals(value))return getString(R.string.metric_completed);if("archived".equals(value))return getString(R.string.metric_archived);return getString(R.string.metric_draft);}
}
