package com.example.evently.purchase;
import android.os.Bundle;
import com.example.evently.MainActivity;
import com.example.evently.navigation.EventlyDestination;
public final class PaymentMethodsActivity extends MainActivity {
    @Override protected void onCreate(Bundle state) {
        getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.PAYMENT_METHODS);
        super.onCreate(state);
    }
}
