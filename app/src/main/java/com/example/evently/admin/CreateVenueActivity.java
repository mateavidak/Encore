package com.example.evently.admin;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.navigation.EventlyDestination;
import com.google.firebase.firestore.FieldValue;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class CreateVenueActivity extends EventlyBaseActivity {
    private boolean saving;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_create_venue);
        applySystemBarPadding(findViewById(R.id.createVenueRoot));
        findViewById(R.id.createVenueBack).setOnClickListener(v -> finish());
        findViewById(R.id.venueSaveButton).setOnClickListener(v -> save());
    }

    private void save() {
        if (saving || auth.getUid() == null) return;
        String name = value(R.id.venueNameInput);
        String address = value(R.id.venueAddressInput);
        String city = value(R.id.venueCityInput);
        String description = value(R.id.venueDescriptionInput);
        int capacity = number(value(R.id.venueCapacityInput));
        if (name.isEmpty() || address.isEmpty() || city.isEmpty() || capacity <= 0) {
            Toast.makeText(this, R.string.venue_required_error, Toast.LENGTH_LONG).show();
            return;
        }
        saving = true;
        buttonState(false);
        String normalizedName = name.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
        firestore.collection("venues").whereEqualTo("normalizedName", normalizedName).limit(1).get()
                .addOnSuccessListener(existing -> {
                    if (!existing.isEmpty()) {
                        saving = false;
                        buttonState(true);
                        ((EditText) findViewById(R.id.venueNameInput)).setError(getString(R.string.venue_name_exists));
                        return;
                    }
                    Map<String,Object> venue = new HashMap<>();
                    venue.put("name", name);
                    venue.put("normalizedName", normalizedName);
                    venue.put("address", address);
                    venue.put("city", city);
                    venue.put("spaceType", selected(R.id.venueOutdoor) ? "outdoor" : "indoor");
                    venue.put("type", selected(R.id.venueStanding) ? "standing" : "seated");
                    venue.put("capacity", capacity);
                    venue.put("description", description);
                    venue.put("createdBy", auth.getUid());
                    venue.put("createdAt", FieldValue.serverTimestamp());
                    venue.put("updatedAt", FieldValue.serverTimestamp());
                    firestore.collection("venues").add(venue)
                            .addOnSuccessListener(document -> {
                                Toast.makeText(this, R.string.venue_saved, Toast.LENGTH_LONG).show();
                                finish();
                            })
                            .addOnFailureListener(error -> failed());
                }).addOnFailureListener(error -> failed());
    }

    private boolean selected(int id) {
        return ((android.widget.RadioButton) findViewById(id)).isChecked();
    }

    private String value(int id) {
        return ((EditText) findViewById(id)).getText().toString().trim();
    }

    private int number(String value) {
        try { return Integer.parseInt(value); }
        catch (Exception ignored) { return 0; }
    }

    private void buttonState(boolean enabled) {
        TextView button = findViewById(R.id.venueSaveButton);
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : .65f);
        button.setText(enabled ? R.string.venue_save : R.string.venue_saving);
    }

    private void failed() {
        saving = false;
        buttonState(true);
        Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_LONG).show();
    }
}
