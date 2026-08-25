package com.example.evently.user;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import com.example.evently.home.HomeActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.DateFilterDialog;
import com.example.evently.ui.UserEventCardRenderer;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class UserEventsActivity extends EventlyBaseActivity {
    private final Set<String> favoriteIds = new HashSet<>();
    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable scheduledSaleRefresh = this::loadEvents;
    private String name;
    private String searchTerm = "";
    private String dateFilter = "";
    private String categoryFilter = "all";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Encore");
        render();
    }

    private void render() {
        setContentView(R.layout.activity_user_events);
        applySystemBarPadding(findViewById(R.id.userEventsRoot));
        EditText search = findViewById(R.id.userEventsSearchInput);
        search.setText(searchTerm);
        search.setSelection(search.length());
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){}
            public void afterTextChanged(android.text.Editable value){searchTerm=value.toString();loadEvents();}
        });
        EditText date = findViewById(R.id.userEventsDateFilter);
        date.setText(dateFilter);
        date.setOnClickListener(v -> DateFilterDialog.show(this,value->applyDate(date,value)));
        setupCategoryFilter();
        findViewById(R.id.navUserEventsHome).setOnClickListener(v -> startActivity(new Intent(this, HomeActivity.class)
                .putExtra(EventlyDestination.EXTRA_USER_NAME,name).putExtra(EventlyDestination.EXTRA_USER_ROLE,"user")));
        findViewById(R.id.navUserEventsTickets).setOnClickListener(v -> open(EventlyDestination.TICKETS));
        findViewById(R.id.navUserEventsFavorites).setOnClickListener(v -> open(EventlyDestination.FAVORITES));
        findViewById(R.id.navUserEventsProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        loadFavoriteIds();
    }

    private void setupCategoryFilter(){AutoCompleteTextView input=findViewById(R.id.userEventsCategoryFilter);String[] labels=EventCategories.labels(this,true);input.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_dropdown_item_1line,labels));input.setText(labels[EventCategories.positionOf(categoryFilter,true)],false);input.setOnItemClickListener((parent,view,position,id)->{categoryFilter=EventCategories.fromPosition(position,true);loadEvents();});input.setOnClickListener(v->input.showDropDown());}
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"user");}
    private void loadFavoriteIds(){
        if(auth.getUid()==null){loadEvents();return;}
        firestore.collection("favorites").whereEqualTo("userId",auth.getUid()).get().addOnSuccessListener(s->{
            favoriteIds.clear(); for(DocumentSnapshot d:s.getDocuments()){String id=d.getString("eventId");if(id!=null)favoriteIds.add(id);} loadEvents();
        }).addOnFailureListener(e->loadEvents());
    }
    private void loadEvents(){
        LinearLayout list=findViewById(R.id.userEventsList); if(list==null)return; list.removeAllViews();
        refreshHandler.removeCallbacks(scheduledSaleRefresh);
        firestore.collection("events").get().addOnSuccessListener(s->{
            if(findViewById(R.id.userEventsList)!=list)return;
            List<DocumentSnapshot> events=new ArrayList<>(s.getDocuments());
            events.sort(Comparator.comparing(d->{java.util.Date value=EventAvailability.parseDate(d.getString("date"),d.getString("time"));return value==null?new java.util.Date(Long.MAX_VALUE):value;}));
            int count=0;
            for(DocumentSnapshot d:events){
                scheduleSaleRefresh(d);
                if(!EventAvailability.isVisibleForPurchase(d))continue;
                String title=safeString(d.getString("title"),getString(R.string.unnamed_event));
                String venue=safeString(d.getString("venueName"),getString(R.string.missing_event_location));
                String date=safeString(d.getString("date"),""); String time=safeString(d.getString("time"),"");
                if(!matchesCategory(d.getString("category"))||!matchesSearch(title,venue,d.getString("performer"),d.getString("category"))||!matchesDate(date,time))continue;
                String id=d.getId();
                UserEventCardRenderer.add(this,list,id,title,date,time,venue,d.getString("performer"),d.getString("imageUri"),favoriteIds.contains(id),
                        ()->LegacyScreenNavigator.openEventDetails(this,id,name,"user"),heart->toggleFavorite(id,heart));
                count++;
            }
            if(count==0)addEmpty(list);
        }).addOnFailureListener(e->{addEmpty(list);showError();});
    }
    private boolean matchesSearch(String title,String venue,String performer,String category){String q=searchTerm.trim().toLowerCase(Locale.ROOT);return q.isEmpty()||title.toLowerCase(Locale.ROOT).contains(q)||venue.toLowerCase(Locale.ROOT).contains(q)||(performer!=null&&performer.toLowerCase(Locale.ROOT).contains(q))||EventCategories.label(this,category).toLowerCase(Locale.ROOT).contains(q);}
    private boolean matchesCategory(String category){return "all".equals(categoryFilter)||categoryFilter.equals(EventCategories.normalize(category));}
    private boolean matchesDate(String date,String time){
        if(dateFilter.trim().isEmpty())return true; java.util.Date parsed=EventAvailability.parseDate(date,time);if(parsed==null)return false;
        Calendar c=Calendar.getInstance();c.setTime(parsed);String n=dateFilter.replace('.', '/').replace('-', '/').replace(" ","");String[] p=n.split("/");
        try{if(p.length==3)return c.get(Calendar.DAY_OF_MONTH)==Integer.parseInt(p[0])&&c.get(Calendar.MONTH)+1==Integer.parseInt(p[1])&&c.get(Calendar.YEAR)==Integer.parseInt(p[2]);if(p.length==2)return c.get(Calendar.MONTH)+1==Integer.parseInt(p[0])&&c.get(Calendar.YEAR)==Integer.parseInt(p[1]);return p.length==1&&c.get(Calendar.YEAR)==Integer.parseInt(p[0]);}catch(NumberFormatException e){return false;}
    }
    private void scheduleSaleRefresh(DocumentSnapshot d){
        if(!"scheduled".equals(d.getString("saleStatus")))return; Timestamp at=d.getTimestamp("saleStartsAt");if(at==null)return;
        long delay=at.toDate().getTime()-System.currentTimeMillis();if(delay>0)refreshHandler.postDelayed(scheduledSaleRefresh,Math.min(delay+250,60_000));
    }

    private void toggleFavorite(String eventId,ImageView heart){
        if(auth.getUid()==null)return; String documentId=auth.getUid()+"_"+eventId;
        if(favoriteIds.contains(eventId))firestore.collection("favorites").document(documentId).delete().addOnSuccessListener(v->{favoriteIds.remove(eventId);heart.setImageResource(R.drawable.ic_heart);heart.setContentDescription(getString(R.string.favorite_add));}).addOnFailureListener(e->showError());
        else{Map<String,Object> data=new HashMap<>();data.put("userId",auth.getUid());data.put("eventId",eventId);data.put("createdAt", FieldValue.serverTimestamp());firestore.collection("favorites").document(documentId).set(data).addOnSuccessListener(v->{favoriteIds.add(eventId);heart.setImageResource(R.drawable.ic_heart_filled);heart.setContentDescription(getString(R.string.favorite_remove));}).addOnFailureListener(e->showError());}
    }
    private void addEmpty(LinearLayout list){list.removeAllViews();TextView view=new TextView(this);view.setText(R.string.user_events_empty);view.setBackgroundResource(R.drawable.admin_event_card_background);view.setGravity(Gravity.CENTER);view.setPadding(dp(20),dp(34),dp(20),dp(34));view.setTextColor(getColor(R.color.evently_muted));view.setTextSize(15);list.addView(view);}
    private void showError(){Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();}

    private void applyDate(EditText target,String value){dateFilter=value;target.setText(value);loadEvents();}
    @Override protected void onDestroy(){refreshHandler.removeCallbacks(scheduledSaleRefresh);super.onDestroy();}
}
