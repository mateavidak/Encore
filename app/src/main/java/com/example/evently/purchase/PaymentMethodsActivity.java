package com.example.evently.purchase;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.PaymentValidation;
import com.example.evently.model.SavedPaymentMethod;
import com.example.evently.navigation.EventlyDestination;
import com.google.firebase.firestore.FieldValue;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Saved card listing, creation and deletion, independent from MainActivity. */
public final class PaymentMethodsActivity extends EventlyBaseActivity {
    @Override protected void onCreate(Bundle state){super.onCreate(state);setContentView(R.layout.activity_payment_methods);applySystemBarPadding(findViewById(R.id.paymentMethodsRoot));findViewById(R.id.paymentMethodsBack).setOnClickListener(v->finish());findViewById(R.id.paymentMethodsAdd).setOnClickListener(v->showAddDialog());loadMethods();}
    private void loadMethods(){LinearLayout list=findViewById(R.id.paymentMethodsList);if(auth.getUid()==null){addEmpty(list);return;}firestore.collection("paymentMethods").whereEqualTo("userId",auth.getUid()).get().addOnSuccessListener(snapshot->{list.removeAllViews();if(snapshot.isEmpty()){addEmpty(list);return;}for(com.google.firebase.firestore.DocumentSnapshot document:snapshot.getDocuments())addCard(list,new SavedPaymentMethod(document.getId(),safeString(document.getString("cardholder"),""),safeString(document.getString("last4"),""),safeString(document.getString("expiry"),"")));}).addOnFailureListener(e->showError());}
    private void addEmpty(LinearLayout list){list.removeAllViews();TextView empty=text(getString(R.string.payment_methods_empty),15,R.color.evently_muted,false);empty.setGravity(Gravity.CENTER);empty.setBackgroundResource(R.drawable.admin_event_card_background);empty.setPadding(dp(18),dp(30),dp(18),dp(30));list.addView(empty);}
    private void addCard(LinearLayout list,SavedPaymentMethod method){LinearLayout card=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(12));card.setLayoutParams(params);card.setBackgroundResource(R.drawable.admin_event_card_background);card.setGravity(Gravity.CENTER_VERTICAL);card.setPadding(dp(18),dp(16),dp(14),dp(16));LinearLayout info=new LinearLayout(this);info.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));info.setOrientation(LinearLayout.VERTICAL);info.addView(text("•••• •••• •••• "+method.last4,16,R.color.evently_ink,true));TextView meta=text(method.cardholder+" • "+method.expiry,13,R.color.evently_muted,false);meta.setPadding(0,dp(5),0,0);info.addView(meta);TextView delete=text(getString(R.string.payment_method_delete),13,R.color.evently_error,true);delete.setPadding(dp(12),dp(10),dp(12),dp(10));delete.setOnClickListener(v->firestore.collection("paymentMethods").document(method.id).delete().addOnSuccessListener(x->{Toast.makeText(this,R.string.payment_method_deleted,Toast.LENGTH_SHORT).show();loadMethods();}).addOnFailureListener(e->showError()));card.addView(info);card.addView(delete);list.addView(card);}
    private void showAddDialog(){LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(22),dp(8),dp(22),0);EditText holder=input(getString(R.string.payment_cardholder),InputType.TYPE_CLASS_TEXT),card=input(getString(R.string.payment_card_number),InputType.TYPE_CLASS_NUMBER),expiry=input(getString(R.string.payment_expiry),InputType.TYPE_CLASS_DATETIME);form.addView(holder);form.addView(card);form.addView(expiry);AlertDialog dialog=new AlertDialog.Builder(this).setTitle(R.string.payment_methods_add).setView(form).setPositiveButton(R.string.payment_save_yes,null).setNegativeButton(android.R.string.cancel,null).create();dialog.setOnShowListener(v->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x->{String holderValue=holder.getText().toString().trim(),cardValue=card.getText().toString().replace(" ",""),expiryValue=expiry.getText().toString().trim();boolean valid=true;if(!PaymentValidation.validHolder(holderValue)){holder.setError(getString(R.string.payment_cardholder_required));valid=false;}if(!PaymentValidation.validCard(cardValue)){card.setError(getString(R.string.payment_card_number_invalid));valid=false;}if(!PaymentValidation.futureExpiry(expiryValue)){expiry.setError(getString(R.string.payment_expiry_invalid));valid=false;}if(valid)save(holderValue,cardValue.substring(12),PaymentValidation.normalizeExpiry(expiryValue),dialog);}));dialog.show();}
    private EditText input(String hint,int type){EditText input=new EditText(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(54));params.setMargins(0,dp(10),0,0);input.setLayoutParams(params);input.setBackgroundResource(R.drawable.create_event_input_background);input.setHint(hint);input.setInputType(type);input.setPadding(dp(14),0,dp(14),0);return input;}
    private void save(String holder,String last4,String expiry,AlertDialog dialog){if(auth.getUid()==null)return;Map<String,Object> value=new HashMap<>();value.put("userId",auth.getUid());value.put("cardholder",holder);value.put("last4",last4);value.put("expiry",expiry);value.put("token", UUID.randomUUID().toString());value.put("createdAt", FieldValue.serverTimestamp());firestore.collection("paymentMethods").add(value).addOnSuccessListener(r->{Toast.makeText(this,R.string.payment_method_saved,Toast.LENGTH_SHORT).show();dialog.dismiss();loadMethods();}).addOnFailureListener(e->showError());}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private void showError(){Toast.makeText(this,R.string.auth_error_generic,Toast.LENGTH_LONG).show();}
}
