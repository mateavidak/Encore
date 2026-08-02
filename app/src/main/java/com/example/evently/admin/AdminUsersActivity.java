package com.example.evently.admin;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.home.AdminHomeActivity;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.Locale;

/** Admin user search and account list, independent from MainActivity. */
public final class AdminUsersActivity extends EventlyBaseActivity {
    private String name,search="";
    @Override protected void onCreate(Bundle state){super.onCreate(state);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Admin");setContentView(R.layout.activity_admin_users);applySystemBarPadding(findViewById(R.id.adminUsersRoot));findViewById(R.id.adminUsersNavDashboard).setOnClickListener(v->startActivity(new Intent(this, AdminHomeActivity.class).putExtra(EventlyDestination.EXTRA_USER_NAME,name).putExtra(EventlyDestination.EXTRA_USER_ROLE,"admin")));findViewById(R.id.adminUsersNavEvents).setOnClickListener(v->open(EventlyDestination.ADMIN_EVENTS));findViewById(R.id.adminUsersNavTickets).setOnClickListener(v->open(EventlyDestination.ADMIN_TICKETS));findViewById(R.id.adminUsersNavProfile).setOnClickListener(v->open(EventlyDestination.PROFILE));EditText input=findViewById(R.id.adminUsersSearch);input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){}public void afterTextChanged(Editable value){search=value.toString();loadUsers();}});loadUsers();}
    private void open(String screen){LegacyScreenNavigator.open(this,screen,name,"admin");}
    private void loadUsers(){LinearLayout list=findViewById(R.id.adminUsersList);firestore.collection("users").get().addOnSuccessListener(snapshot->{if(findViewById(R.id.adminUsersList)!=list)return;list.removeAllViews();int count=0;String term=search.trim().toLowerCase(Locale.ROOT);for(DocumentSnapshot user:snapshot.getDocuments()){if(!"user".equals(safeString(user.getString("role"),"user")))continue;String first=safeString(user.getString("firstName"),""),last=safeString(user.getString("lastName"),""),display=(first+" "+last).trim(),email=safeString(user.getString("email"),"");if(display.isEmpty())display="Korisnik";if(!term.isEmpty()&&!display.toLowerCase(Locale.ROOT).contains(term)&&!email.toLowerCase(Locale.ROOT).contains(term))continue;addCard(list,user.getId(),display,email,Boolean.TRUE.equals(user.getBoolean("blocked")));count++;}if(count==0)addEmpty(list);}).addOnFailureListener(e->Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show());}
    private void addCard(LinearLayout list,String id,String display,String email,boolean blocked){LinearLayout card=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(13));card.setLayoutParams(params);card.setOrientation(LinearLayout.HORIZONTAL);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(17),dp(15),dp(17),dp(15));card.setBackgroundResource(R.drawable.admin_event_card_background);TextView avatar=text(display.substring(0,1).toUpperCase(),19,R.color.white,true);avatar.setGravity(Gravity.CENTER);avatar.setBackgroundResource(R.drawable.home_profile_avatar);avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(52),dp(52)));LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(dp(13),0,dp(8),0);info.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));info.addView(text(display,17,R.color.evently_ink,true));TextView emailView=text(email,13,R.color.evently_muted,false);emailView.setPadding(0,dp(4),0,0);info.addView(emailView);TextView status=text(getString(blocked?R.string.admin_user_blocked:R.string.admin_user_active),12,blocked?R.color.evently_error:R.color.evently_success,true);status.setGravity(Gravity.CENTER);status.setPadding(dp(9),dp(6),dp(9),dp(6));card.addView(avatar);card.addView(info);card.addView(status);card.setOnClickListener(v->LegacyScreenNavigator.openAdminEntity(this,EventlyDestination.ADMIN_USER_DETAILS,id,name));list.addView(card);}
    private void addEmpty(LinearLayout list){TextView empty=text(getString(R.string.admin_users_empty),15,R.color.evently_muted,false);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(18),dp(34),dp(18),dp(34));empty.setBackgroundResource(R.drawable.admin_event_card_background);list.addView(empty);}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
}
