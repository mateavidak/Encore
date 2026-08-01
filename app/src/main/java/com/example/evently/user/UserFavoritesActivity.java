package com.example.evently.user;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.UserEventCardRenderer;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Complete favorites screen and CRUD, independent from MainActivity. */
public final class UserFavoritesActivity extends EventlyBaseActivity {
    private final Set<String> favorites = new HashSet<>();
    private String name;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); setContentView(R.layout.activity_user_favorites);
        applySystemBarPadding(findViewById(R.id.userFavoritesRoot));
        name = safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME), "Evently");
        findViewById(R.id.navFavoritesHome).setOnClickListener(v -> openHome());
        findViewById(R.id.navFavoritesEvents).setOnClickListener(v -> open(EventlyDestination.EVENTS));
        findViewById(R.id.navFavoritesTickets).setOnClickListener(v -> open(EventlyDestination.TICKETS));
        findViewById(R.id.navFavoritesProfile).setOnClickListener(v -> open(EventlyDestination.PROFILE));
        loadFavoriteIds();
    }
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"user");}
    private void openHome(){startActivity(new android.content.Intent(this,com.example.evently.home.HomeActivity.class)
            .putExtra(EventlyDestination.EXTRA_USER_NAME,name).putExtra(EventlyDestination.EXTRA_USER_ROLE,"user"));}
    private void loadFavoriteIds() {
        if(auth.getUid()==null)return;
        firestore.collection("favorites").whereEqualTo("userId",auth.getUid()).get().addOnSuccessListener(s->{
            favorites.clear(); for(DocumentSnapshot d:s.getDocuments()){String id=d.getString("eventId");if(id!=null)favorites.add(id);} loadEvents();
        }).addOnFailureListener(e->showError());
    }
    private void loadEvents() {
        LinearLayout list=findViewById(R.id.userFavoritesList); list.removeAllViews();
        if(favorites.isEmpty()){addEmpty(list);return;}
        firestore.collection("events").get().addOnSuccessListener(s->{int count=0;
            for(DocumentSnapshot d:s.getDocuments()){
                if(!favorites.contains(d.getId())||!EventAvailability.isVisibleForPurchase(d))continue;
                String id=d.getId();
                UserEventCardRenderer.add(this,list,id,safeString(d.getString("title"),"Događaj"),
                        safeString(d.getString("category"),"Bez kategorije"),safeString(d.getString("date"),""),
                        safeString(d.getString("time"),""),safeString(d.getString("venueName"),"Lokacija nije dodata"),
                        d.getString("performer"),d.getString("imageUri"),true,
                        ()->LegacyScreenNavigator.openEventDetails(this,id,name,"user"),heart->toggle(id,heart)); count++;
            } if(count==0)addEmpty(list);
        }).addOnFailureListener(e->showError());
    }
    private void toggle(String eventId, ImageView heart) {
        if(auth.getUid()==null)return; String documentId=auth.getUid()+"_"+eventId;
        if(favorites.contains(eventId)) firestore.collection("favorites").document(documentId).delete()
                .addOnSuccessListener(v->{favorites.remove(eventId);loadEvents();}).addOnFailureListener(e->showError());
        else {Map<String,Object> data=new HashMap<>();data.put("userId",auth.getUid());data.put("eventId",eventId);data.put("createdAt", FieldValue.serverTimestamp());
            firestore.collection("favorites").document(documentId).set(data).addOnSuccessListener(v->{favorites.add(eventId);heart.setImageResource(R.drawable.ic_heart_filled);}).addOnFailureListener(e->showError());}
    }
    private void addEmpty(LinearLayout list){TextView e=new TextView(this);e.setText(R.string.favorites_empty);e.setTextSize(15);e.setTextColor(getColor(R.color.evently_muted));e.setGravity(Gravity.CENTER);e.setPadding(dp(20),dp(34),dp(20),dp(34));e.setBackgroundResource(R.drawable.admin_event_card_background);list.addView(e);}
    private void showError(){Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();}
}
