package com.example.evently.auth;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import com.example.evently.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

public final class ForgotPasswordActivity extends AuthActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_forgot_password);
        applySystemBarPadding(findViewById(R.id.forgotPasswordRoot));
        EditText email = findViewById(R.id.resetEmailInput);
        TextInputLayout layout = findViewById(R.id.resetEmailLayout);
        MaterialButton button = findViewById(R.id.resetPasswordButton);
        findViewById(R.id.backToLoginLink).setOnClickListener(v -> finish());
        button.setOnClickListener(v -> {
            if (!requireOnline()) return;
            if (!validateEmail(email, layout)) return;
            button.setEnabled(false); button.setText(R.string.reset_password_loading);
            auth.sendPasswordResetEmail(email.getText().toString().trim())
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this, R.string.reset_password_success, Toast.LENGTH_LONG).show();
                        finish();
                    }).addOnFailureListener(error -> {
                        button.setEnabled(true); button.setText(R.string.reset_password_button); showFriendlyError(error);
                    });
        });
    }
}
