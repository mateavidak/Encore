package com.example.evently.purchase;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.EventAvailability;
import com.example.evently.data.NetworkStatus;
import com.example.evently.data.RsdFormatter;
import com.example.evently.data.SeatZones;
import com.example.evently.model.PurchasePayload;
import com.example.evently.model.SavedPaymentMethod;
import com.example.evently.model.SeatZone;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestoreException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PaymentActivity extends EventlyBaseActivity {
    private static final String STATE_PURCHASE_REQUEST_ID = "purchaseRequestId";
    private PurchasePayload payload;
    private String name,role;
    private String purchaseRequestId;
    private boolean purchaseInProgress;
    private final List<SavedPaymentMethod> savedMethods=new ArrayList<>();
    private SavedPaymentMethod selectedMethod;
    @Override protected void onCreate(Bundle state){super.onCreate(state);payload=(PurchasePayload)getIntent().getSerializableExtra(EventlyDestination.EXTRA_PURCHASE);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Encore");role=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_ROLE),"user");purchaseRequestId=state==null?UUID.randomUUID().toString():safeString(state.getString(STATE_PURCHASE_REQUEST_ID),UUID.randomUUID().toString());if(payload==null){finish();return;}setContentView(R.layout.activity_payment);applySystemBarPadding(findViewById(R.id.paymentRoot));bindSummary();setupExpiry();setupSavedMethods();findViewById(R.id.paymentBack).setOnClickListener(v->finish());findViewById(R.id.paymentBuyButton).setOnClickListener(v->purchase());}
    private void bindSummary(){((TextView)findViewById(R.id.paymentEventTitle)).setText(payload.title);if("seated".equals(payload.mode)){List<Integer> seats=new ArrayList<>(payload.selectedSeats);seats.sort(Integer::compareTo);StringBuilder summary=new StringBuilder(getString(R.string.my_tickets_quantity,seats.size())).append("\n").append(getString(R.string.payment_selected_seats));double total=0;for(int index:seats){int row=index/16+1,number=index%16+1;SeatZone zone=SeatZones.forRow(payload.seatZones,row);total+=zone.price;summary.append("\n").append(getString(R.string.seat_row_number,row,number)).append(" • ").append(zone.name).append(" ").append(SeatZones.section(number));}payload.totalPrice=total;((TextView)findViewById(R.id.paymentOrderSummary)).setText(summary.toString());((TextView)findViewById(R.id.paymentTotal)).setText(RsdFormatter.format(total));}else{((TextView)findViewById(R.id.paymentOrderSummary)).setText(payload.quantity+" × "+RsdFormatter.format(payload.unitPrice));((TextView)findViewById(R.id.paymentTotal)).setText(RsdFormatter.format(payload.unitPrice*payload.quantity));}}
    private void purchase(){if(!NetworkStatus.isOnline(this)){Toast.makeText(this,R.string.offline_purchase_requires_internet,Toast.LENGTH_LONG).show();return;}if(purchaseInProgress||!validate())return;purchaseInProgress=true;TextView button=findViewById(R.id.paymentBuyButton);button.setEnabled(false);button.setAlpha(.65f);button.setText(R.string.payment_processing);if("seated".equals(payload.mode))purchaseSeated();else purchaseStanding();}
    @SuppressWarnings("unchecked")
    private void purchaseStanding() {
        if (auth.getCurrentUser() == null) { failure(R.string.payment_failed); return; }
        DocumentReference eventRef = firestore.collection("events").document(payload.eventId);
        DocumentReference ticketRef = purchaseReference();
        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            com.google.firebase.firestore.DocumentSnapshot existing = transaction.get(ticketRef);
            if (existing.exists()) return true;
            if (!EventAvailability.isVisibleForPurchase(event)) throw aborted("EVENT_UNAVAILABLE");
            Object value = event.get("tickets");
            if (!(value instanceof Map) || !"standing".equals(String.valueOf(((Map<?, ?>) value).get("mode")))) throw aborted("INVALID_TICKET_MODE");
            Map<String,Object> tickets = (Map<String,Object>) value;
            int capacity = readInt(tickets.get("capacity"));
            if (capacity <= 0) capacity = readInt(event.get("venueCapacity"));
            int sold = Math.max(0, readInt(event.get("soldTickets")));
            if (payload.quantity < 1 || (capacity > 0 && sold + payload.quantity > capacity)) throw aborted("SOLD_OUT");
            Map<String,Object> purchase = basePurchase();
            purchase.put("quantity", payload.quantity);
            purchase.put("unitPrice", payload.unitPrice);
            purchase.put("totalPrice", payload.unitPrice * payload.quantity);
            transaction.update(eventRef, "soldTickets", sold + payload.quantity, "updatedAt", FieldValue.serverTimestamp());
            transaction.set(ticketRef, purchase);
            return false;
        }).addOnSuccessListener(v -> success()).addOnFailureListener(this::purchaseFailure);
    }
    @SuppressWarnings("unchecked")
    private void purchaseSeated() {
        if (auth.getCurrentUser() == null) { failure(R.string.payment_failed); return; }
        DocumentReference eventRef = firestore.collection("events").document(payload.eventId);
        DocumentReference ticketRef = purchaseReference();
        List<Integer> seats = new ArrayList<>(payload.selectedSeats);
        seats.sort(Integer::compareTo);
        List<String> labels = new ArrayList<>(), descriptions = new ArrayList<>();
        for (int index : seats) {
            int row = index / 16 + 1, number = index % 16 + 1;
            labels.add("R" + row + "-S" + number);
            descriptions.add(getString(R.string.seat_row_number, row, number));
        }
        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            com.google.firebase.firestore.DocumentSnapshot existing = transaction.get(ticketRef);
            if (existing.exists()) return true;
            if (!EventAvailability.isVisibleForPurchase(event)) throw aborted("EVENT_UNAVAILABLE");
            Object value = event.get("tickets");
            if (!(value instanceof Map) || !"seated".equals(String.valueOf(((Map<?, ?>) value).get("mode")))) throw aborted("INVALID_TICKET_MODE");
            Set<Integer> occupied = parseOccupied(event.get("occupiedSeats"));
            for (int seat : seats) if (occupied.contains(seat)) throw aborted("SEAT_ALREADY_TAKEN");
            List<String> updated = new ArrayList<>();
            if (event.get("occupiedSeats") instanceof List) for (Object item : (List<?>) event.get("occupiedSeats")) updated.add(String.valueOf(item));
            updated.addAll(labels);
            int sold = Math.max(0, readInt(event.get("soldTickets")));
            int capacity = readInt(event.get("venueCapacity"));
            if (capacity > 0 && sold + seats.size() > capacity) throw aborted("SOLD_OUT");
            Map<String,Object> purchase = basePurchase();
            purchase.put("quantity", seats.size());
            purchase.put("totalPrice", payload.totalPrice);
            purchase.put("seatLabels", labels);
            purchase.put("seatDescriptions", descriptions);
            transaction.update(eventRef, "soldTickets", sold + seats.size(), "occupiedSeats", updated, "updatedAt", FieldValue.serverTimestamp());
            transaction.set(ticketRef, purchase);
            return false;
        }).addOnSuccessListener(v -> success()).addOnFailureListener(this::purchaseFailure);
    }
    private FirebaseFirestoreException aborted(String text){return new FirebaseFirestoreException(text,FirebaseFirestoreException.Code.ABORTED);}
    private DocumentReference purchaseReference(){return firestore.collection("tickets").document(auth.getUid()+"_"+purchaseRequestId);}
    private Map<String,Object> basePurchase(){Map<String,Object> value=new HashMap<>();value.put("purchaseRequestId",purchaseRequestId);value.put("userId",auth.getUid());value.put("eventId",payload.eventId);value.put("eventTitle",payload.title);value.put("eventDate",payload.date);value.put("eventTime",payload.time);value.put("venueName",payload.venue);value.put("status","active");value.put("purchasedAt",FieldValue.serverTimestamp());return value;}
    private void purchaseFailure(Exception error){Log.e("EventlyPurchase","Purchase failed",error);String message=error.getMessage()==null?"":error.getMessage();if(message.contains("SEAT_ALREADY_TAKEN")){failure(R.string.payment_seat_unavailable);return;}if(message.contains("SOLD_OUT")){failure(R.string.ticket_purchase_sold_out);return;}if(message.contains("EVENT_UNAVAILABLE")){failure(R.string.ticket_sale_not_active);return;}if(error instanceof FirebaseFirestoreException){FirebaseFirestoreException.Code code=((FirebaseFirestoreException)error).getCode();if(code==FirebaseFirestoreException.Code.UNAVAILABLE){failure(R.string.offline_purchase_requires_internet);return;}if(code==FirebaseFirestoreException.Code.PERMISSION_DENIED){failure(R.string.payment_permission_denied);return;}if(code==FirebaseFirestoreException.Code.ABORTED){failure(R.string.payment_busy);return;}}failure(R.string.payment_failed);}
    private Set<Integer> parseOccupied(Object value){Set<Integer> result=new HashSet<>();if(!(value instanceof List))return result;for(Object item:(List<?>)value){if(item instanceof Number){result.add(((Number)item).intValue());continue;}Matcher matcher=Pattern.compile("R(\\d+)-S(\\d+)",Pattern.CASE_INSENSITIVE).matcher(String.valueOf(item));if(matcher.matches())result.add((Integer.parseInt(matcher.group(1))-1)*16+Integer.parseInt(matcher.group(2))-1);}return result;}
    private boolean validate(){EditText holder=findViewById(R.id.paymentCardholder),card=findViewById(R.id.paymentCardNumber),expiry=findViewById(R.id.paymentExpiry),cvv=findViewById(R.id.paymentCvv);holder.setError(null);card.setError(null);expiry.setError(null);cvv.setError(null);findViewById(R.id.paymentError).setVisibility(View.GONE);String holderText=holder.getText().toString().trim().replaceAll("\\s+"," "),cardText=card.getText().toString().replace(" ",""),expiryText=expiry.getText().toString().replace("/","").trim(),cvvText=cvv.getText().toString().trim();boolean valid=true;View first=null;if(!holderText.matches("\\p{L}+(?:[ '-]\\p{L}+)+")){holder.setError(getString(R.string.payment_cardholder_required));first=holder;valid=false;}if(selectedMethod==null&&!cardText.matches("\\d{16}")){card.setError(getString(R.string.payment_card_number_invalid));if(first==null)first=card;valid=false;}if(!validExpiry(expiryText)){expiry.setError(getString(expiryText.matches("\\d{4}")?R.string.payment_card_expired:R.string.payment_expiry_invalid));if(first==null)first=expiry;valid=false;}if(!cvvText.matches("\\d{3}")){cvv.setError(getString(R.string.payment_cvv_invalid));if(first==null)first=cvv;valid=false;}if(first!=null)first.requestFocus();return valid;}
    private boolean validExpiry(String value){if(!value.matches("\\d{4}"))return false;int month=Integer.parseInt(value.substring(0,2)),year=2000+Integer.parseInt(value.substring(2));Calendar now=Calendar.getInstance();return month>=1&&month<=12&&(year>now.get(Calendar.YEAR)||(year==now.get(Calendar.YEAR)&&month>=now.get(Calendar.MONTH)+1));}
    private void setupExpiry(){EditText input=findViewById(R.id.paymentExpiry);boolean[] formatting={false};input.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){}public void afterTextChanged(Editable editable){if(formatting[0])return;String current=editable.toString(),digits=current.replaceAll("\\D","");if(digits.length()>4)digits=digits.substring(0,4);String value=digits.length()>2?digits.substring(0,2)+"/"+digits.substring(2):digits;if(digits.length()==2&&current.length()==2)value+="/";if(!value.equals(current)){formatting[0]=true;input.setText(value);input.setSelection(value.length());formatting[0]=false;}}});}
    private void setupSavedMethods(){selectedMethod=null;if(auth.getUid()==null)return;findViewById(R.id.savedPaymentSelected).setOnClickListener(v->{View dropdown=findViewById(R.id.savedPaymentDropdown);dropdown.setVisibility(dropdown.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);});firestore.collection("paymentMethods").whereEqualTo("userId",auth.getUid()).get().addOnSuccessListener(snapshot->{savedMethods.clear();for(com.google.firebase.firestore.DocumentSnapshot document:snapshot.getDocuments())savedMethods.add(new SavedPaymentMethod(document.getId(),safeString(document.getString("cardholder"),""),safeString(document.getString("last4"),""),safeString(document.getString("expiry"),"")));if(!savedMethods.isEmpty()){findViewById(R.id.savedPaymentSelector).setVisibility(View.VISIBLE);renderDropdown();}});}
    private void renderDropdown(){LinearLayout dropdown=findViewById(R.id.savedPaymentDropdown);dropdown.removeAllViews();for(SavedPaymentMethod method:savedMethods){TextView option=option(method.displayText());option.setOnClickListener(v->select(method));dropdown.addView(option);}TextView fresh=option(getString(R.string.payment_use_new));fresh.setTextColor(getColor(R.color.evently_purple));fresh.setOnClickListener(v->select(null));dropdown.addView(fresh);}
    private TextView option(String value){TextView view=new TextView(this);view.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(46)));view.setGravity(Gravity.CENTER_VERTICAL);view.setPadding(dp(12),0,dp(12),0);view.setText(value);view.setTextColor(getColor(R.color.evently_ink));view.setTextSize(14);return view;}
    private void select(SavedPaymentMethod method){selectedMethod=method;EditText holder=findViewById(R.id.paymentCardholder),card=findViewById(R.id.paymentCardNumber),expiry=findViewById(R.id.paymentExpiry),cvv=findViewById(R.id.paymentCvv);TextView selected=findViewById(R.id.savedPaymentSelected);if(method==null){selected.setText(R.string.payment_choose_saved);holder.setText("");card.setText("");expiry.setText("");holder.setEnabled(true);card.setEnabled(true);expiry.setEnabled(true);}else{selected.setText(method.displayText());holder.setText(method.cardholder);card.setText("•••• •••• •••• "+method.last4);expiry.setText(method.expiry);holder.setEnabled(false);card.setEnabled(false);expiry.setEnabled(false);}cvv.setText("");findViewById(R.id.savedPaymentDropdown).setVisibility(View.GONE);}
    private void success(){Toast.makeText(this,R.string.payment_success,Toast.LENGTH_LONG).show();if(selectedMethod!=null){openTickets();return;}String card=((EditText)findViewById(R.id.paymentCardNumber)).getText().toString().replace(" ",""),holder=((EditText)findViewById(R.id.paymentCardholder)).getText().toString().trim(),expiry=((EditText)findViewById(R.id.paymentExpiry)).getText().toString().trim(),last4=card.length()>=4?card.substring(card.length()-4):"";for(SavedPaymentMethod method:savedMethods)if(method.last4.equals(last4)&&method.expiry.equals(expiry)){openTickets();return;}new AlertDialog.Builder(this).setTitle(R.string.payment_save_question_title).setMessage(R.string.payment_save_question).setPositiveButton(R.string.payment_save_yes,(d,w)->saveMethod(holder,last4,expiry)).setNegativeButton(R.string.payment_save_no,(d,w)->openTickets()).setCancelable(false).show();}
    private void saveMethod(String holder,String last4,String expiry){Map<String,Object> value=new HashMap<>();value.put("userId",auth.getUid());value.put("cardholder",holder);value.put("last4",last4);value.put("expiry",expiry);value.put("token",UUID.randomUUID().toString());value.put("createdAt",FieldValue.serverTimestamp());firestore.collection("paymentMethods").add(value).addOnSuccessListener(r->{Toast.makeText(this,R.string.payment_method_saved,Toast.LENGTH_SHORT).show();openTickets();}).addOnFailureListener(e->openTickets());}
    private void openTickets(){LegacyScreenNavigator.open(this,EventlyDestination.TICKETS,name,role);finish();}
    private void failure(int message){purchaseInProgress=false;TextView button=findViewById(R.id.paymentBuyButton);button.setEnabled(true);button.setAlpha(1);button.setText(R.string.payment_buy);TextView error=findViewById(R.id.paymentError);error.setText(message);error.setVisibility(View.VISIBLE);Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    @Override protected void onSaveInstanceState(Bundle state){state.putString(STATE_PURCHASE_REQUEST_ID,purchaseRequestId);super.onSaveInstanceState(state);}
    private int readInt(Object value){if(value instanceof Number)return((Number)value).intValue();try{return Integer.parseInt(String.valueOf(value));}catch(Exception e){return 0;}}
}
