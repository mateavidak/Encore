package com.example.evently.auth;

import android.animation.ObjectAnimator;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evently.R;
import com.example.evently.ui.SimpleTextWatcher;
import com.example.evently.ui.VinylAnimator;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;

import java.util.HashMap;
import java.util.Map;

public final class RegisterActivity extends AuthActivity {
    private ObjectAnimator vinylAnimator;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_register);
        applySystemBarPadding(findViewById(R.id.registerRoot));
        vinylAnimator = VinylAnimator.start(findViewById(R.id.registerIcon));
        EditText first = findViewById(R.id.firstNameInput), last = findViewById(R.id.lastNameInput);
        EditText email = findViewById(R.id.registerEmailInput), password = findViewById(R.id.registerPasswordInput);
        EditText confirm = findViewById(R.id.confirmPasswordInput);
        TextInputLayout firstLayout = findViewById(R.id.firstNameLayout), lastLayout = findViewById(R.id.lastNameLayout);
        TextInputLayout emailLayout = findViewById(R.id.registerEmailLayout), passwordLayout = findViewById(R.id.registerPasswordLayout);
        TextInputLayout confirmLayout = findViewById(R.id.confirmPasswordLayout);
        ProgressBar strength = findViewById(R.id.passwordStrengthBar);
        TextView strengthText = findViewById(R.id.passwordStrengthText);
        strength.setProgressBackgroundTintList(ColorStateList.valueOf(getColor(R.color.evently_field_stroke)));
        updatePasswordStrength("", strength, strengthText);
        password.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable value) {
                updatePasswordStrength(value.toString(), strength, strengthText); passwordLayout.setError(null);
                if (confirm.length() > 0) validatePasswordMatch(password, confirm, confirmLayout);
            }
        });
        confirm.addTextChangedListener(new SimpleTextWatcher() {
            @Override public void afterTextChanged(Editable value) { validatePasswordMatch(password, confirm, confirmLayout); }
        });
        findViewById(R.id.loginLink).setOnClickListener(v -> finish());
        findViewById(R.id.registerButton).setOnClickListener(v -> {
            if (!requireOnline()) return;
            boolean valid = validateRequired(first, firstLayout) & validateRequired(last, lastLayout)
                    & validateEmail(email, emailLayout);
            if (passwordScore(password.getText().toString()) != 5) { passwordLayout.setError(getString(R.string.password_error)); valid = false; }
            else passwordLayout.setError(null);
            valid &= validatePasswordMatch(password, confirm, confirmLayout);
            if (valid) register(first.getText().toString().trim(), last.getText().toString().trim(),
                    email.getText().toString().trim(), password.getText().toString());
        });
    }

    private void register(String first, String last, String email, String password) {
        auth.createUserWithEmailAndPassword(email, password).addOnSuccessListener(result -> {
            FirebaseUser user = result.getUser();
            if (user == null) { Toast.makeText(this, R.string.registration_failed, Toast.LENGTH_SHORT).show(); return; }
            Map<String, Object> profile = new HashMap<>();
            profile.put("firstName", first); profile.put("lastName", last); profile.put("email", email);
            profile.put("role", "user"); profile.put("createdAt", FieldValue.serverTimestamp());
            firestore.collection("users").document(user.getUid()).set(profile)
                    .addOnSuccessListener(unused -> sendVerification(user))
                    .addOnFailureListener(this::showFriendlyError);
        }).addOnFailureListener(this::showFriendlyError);
    }

    private void sendVerification(FirebaseUser user) {
        user.sendEmailVerification().addOnSuccessListener(unused -> {
            auth.signOut(); Toast.makeText(this, R.string.email_verification_sent, Toast.LENGTH_LONG).show(); finish();
        }).addOnFailureListener(this::showFriendlyError);
    }

    @Override protected void onDestroy() {
        if (vinylAnimator != null) vinylAnimator.cancel();
        super.onDestroy();
    }
}
