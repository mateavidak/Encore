package com.example.evently.purchase;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.RsdFormatter;
import com.example.evently.model.PurchasePayload;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;

/** Standing-ticket quantity and order summary, independent from MainActivity. */
public final class TicketPurchaseActivity extends EventlyBaseActivity {
    private PurchasePayload payload;
    private String name,role;
    @Override protected void onCreate(Bundle state){super.onCreate(state);payload=(PurchasePayload)getIntent().getSerializableExtra(EventlyDestination.EXTRA_PURCHASE);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Evently");role=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_ROLE),"user");if(payload==null){finish();return;}setContentView(R.layout.activity_user_ticket_purchase);applySystemBarPadding(findViewById(R.id.ticketPurchaseRoot));bind();}
    private void bind(){findViewById(R.id.ticketPurchaseBack).setOnClickListener(v->finish());((TextView)findViewById(R.id.ticketPurchaseEventTitle)).setText(payload.title);((TextView)findViewById(R.id.ticketPurchaseEventMeta)).setText(payload.date+(payload.time.isEmpty()?"":" • "+payload.time)+"\n"+payload.venue);((TextView)findViewById(R.id.ticketPurchaseUnitPrice)).setText(RsdFormatter.format(payload.unitPrice));EditText quantity=findViewById(R.id.ticketPurchaseQuantity);TextView button=findViewById(R.id.ticketPurchaseContinue);button.setOnClickListener(v->{int selected=readInt(quantity.getText().toString());if(selected<1||selected>payload.available)return;PurchasePayload next=PurchasePayload.standing(payload.eventId,payload.title,payload.date,payload.time,payload.venue,payload.unitPrice,payload.available,selected);LegacyScreenNavigator.openPurchase(this,EventlyDestination.PAYMENT,next,name,role);});if(payload.available<=0){quantity.setEnabled(false);TextView error=findViewById(R.id.ticketPurchaseQuantityError);error.setText(R.string.ticket_purchase_sold_out);error.setVisibility(View.VISIBLE);}quantity.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){}public void afterTextChanged(Editable value){updateSummary(value.toString());}});}
    private void updateSummary(String value){LinearLayout summary=findViewById(R.id.ticketPurchaseSummaryCard);TextView error=findViewById(R.id.ticketPurchaseQuantityError);TextView button=findViewById(R.id.ticketPurchaseContinue);int quantity=readInt(value);boolean valid=quantity>=1&&quantity<=payload.available;error.setVisibility(!value.isEmpty()&&!valid?View.VISIBLE:View.GONE);if(!value.isEmpty()&&!valid)error.setText(getString(R.string.ticket_purchase_quantity_error,Math.max(0,payload.available)));summary.setVisibility(valid?View.VISIBLE:View.GONE);button.setEnabled(valid);button.setAlpha(valid?1f:.55f);if(!valid)return;((TextView)findViewById(R.id.ticketPurchaseLineName)).setText(quantity+" × "+payload.title);((TextView)findViewById(R.id.ticketPurchaseLinePrice)).setText(quantity+" × "+RsdFormatter.format(payload.unitPrice));((TextView)findViewById(R.id.ticketPurchaseTotal)).setText(RsdFormatter.format(payload.unitPrice*quantity));}
    private int readInt(String value){try{return Integer.parseInt(value.trim());}catch(Exception error){return 0;}}
}
