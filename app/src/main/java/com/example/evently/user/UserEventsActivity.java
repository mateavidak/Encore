package com.example.evently.user;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.home.HomeActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.UserEventCardRenderer;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;

import java.text.DateFormatSymbols;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Event discovery, filtering and favorites, fully independent from MainActivity. */
public final class UserEventsActivity extends EventlyBaseActivity {
    private final Set<String> favoriteIds = new HashSet<>();
    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable scheduledSaleRefresh = this::loadEvents;
    private String name;
    private String selectedCategory = "all";
    private String searchTerm = "";
    private String dateFilter = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Evently");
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
        date.setOnClickListener(v -> showDateFilterChooser(date));
        setupCategory(R.id.userFilterAll,"all");
        setupCategory(R.id.userFilterConcert,"koncert");
        setupCategory(R.id.userFilterTheatre,"predstava");
        setupCategory(R.id.userFilterMatch,"utakmica");
        centerSelectedCategory();
        findViewById(R.id.navUserEventsHome).setOnClickListener(v -> startActivity(new Intent(this, HomeActivity.class)
                .putExtra(EventlyDestination.EXTRA_USER_NAME,name).putExtra(EventlyDestination.EXTRA_USER_ROLE,"user")));
        findViewById(R.id.navUserEventsTickets).setOnClickListener(v -> open(EventlyDestination.TICKETS));
        findViewById(R.id.navUserEventsFavorites).setOnClickListener(v -> open(EventlyDestination.FAVORITES));
        findViewById(R.id.navUserEventsProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        loadFavoriteIds();
    }

    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"user");}
    private void setupCategory(int id,String category){
        TextView chip=findViewById(id); boolean selected=category.equals(selectedCategory);
        chip.setBackgroundResource(selected?R.drawable.admin_events_filter_selected:R.drawable.admin_events_filter_unselected);
        chip.setTextColor(getColor(selected?R.color.white:R.color.evently_ink));
        chip.setOnClickListener(v->{selectedCategory=category;render();});
    }
    private void centerSelectedCategory(){
        HorizontalScrollView scroll=findViewById(R.id.userEventsFilterScroll);
        int id="koncert".equals(selectedCategory)?R.id.userFilterConcert:"predstava".equals(selectedCategory)?R.id.userFilterTheatre:"utakmica".equals(selectedCategory)?R.id.userFilterMatch:R.id.userFilterAll;
        View chip=findViewById(id); scroll.post(()->{int width=scroll.getWidth()-scroll.getPaddingLeft()-scroll.getPaddingRight();scroll.scrollTo(Math.max(0,chip.getLeft()-(width-chip.getWidth())/2),0);});
    }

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
                String category=safeString(d.getString("category"),"Bez kategorije");
                String title=safeString(d.getString("title"),"Događaj bez naziva");
                String venue=safeString(d.getString("venueName"),"Lokacija nije dodata");
                String date=safeString(d.getString("date"),""); String time=safeString(d.getString("time"),"");
                if(!"all".equals(selectedCategory)&&!selectedCategory.equalsIgnoreCase(category))continue;
                if(!matchesSearch(title,category,venue)||!matchesDate(date,time))continue;
                String id=d.getId();
                UserEventCardRenderer.add(this,list,id,title,category,date,time,venue,d.getString("performer"),d.getString("imageUri"),favoriteIds.contains(id),
                        ()->LegacyScreenNavigator.openEventDetails(this,id,name,"user"),heart->toggleFavorite(id,heart));
                count++;
            }
            if(count==0)addEmpty(list);
        }).addOnFailureListener(e->{addEmpty(list);showError();});
    }
    private boolean matchesSearch(String title,String category,String venue){String q=searchTerm.trim().toLowerCase(Locale.ROOT);return q.isEmpty()||title.toLowerCase(Locale.ROOT).contains(q)||category.toLowerCase(Locale.ROOT).contains(q)||venue.toLowerCase(Locale.ROOT).contains(q);}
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

    private void showDateFilterChooser(EditText target){
        String[] choices={getString(R.string.date_filter_day),getString(R.string.date_filter_month),getString(R.string.date_filter_year),getString(R.string.date_filter_clear)};
        new AlertDialog.Builder(this).setTitle(R.string.date_filter_title).setItems(choices,(dialog,which)->{if(which==0)showDayPicker(target);else if(which==1)showMonthPicker(target);else if(which==2)showYearPicker(target,0);else applyDate(target,"");}).show();
    }
    private void showDayPicker(EditText target){Calendar now=Calendar.getInstance();new DatePickerDialog(this,(view,year,month,day)->applyDate(target,String.format(Locale.US,"%02d/%02d/%04d",day,month+1,year)),now.get(Calendar.YEAR),now.get(Calendar.MONTH),now.get(Calendar.DAY_OF_MONTH)).show();}
    private void showMonthPicker(EditText target){String[] source=new DateFormatSymbols(Locale.getDefault()).getMonths();String[] months=new String[12];System.arraycopy(source,0,months,0,12);new AlertDialog.Builder(this).setTitle(R.string.date_filter_month).setItems(months,(d,month)->showYearPicker(target,month+1)).show();}
    private void showYearPicker(EditText target,int month){int current=Calendar.getInstance().get(Calendar.YEAR);String[] years=new String[13];for(int i=0;i<years.length;i++)years[i]=String.valueOf(current-2+i);new AlertDialog.Builder(this).setTitle(R.string.date_filter_year).setItems(years,(d,which)->applyDate(target,month==0?years[which]:String.format(Locale.US,"%02d/%s",month,years[which]))).show();}
    private void applyDate(EditText target,String value){dateFilter=value;target.setText(value);loadEvents();}
    @Override protected void onDestroy(){refreshHandler.removeCallbacks(scheduledSaleRefresh);super.onDestroy();}
}
