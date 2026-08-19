package com.example.evently.auth;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.NetworkStatus;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.firestore.FirebaseFirestoreException;

abstract class AuthActivity extends EventlyBaseActivity {
    protected final boolean requireOnline() {
        if (NetworkStatus.isOnline(this)) return true;
        Toast.makeText(this, R.string.offline_action_requires_internet, Toast.LENGTH_LONG).show();
        return false;
    }
    protected final void showFriendlyError(Exception error) {
        Toast.makeText(this, friendlyError(error), Toast.LENGTH_LONG).show();
    }

    protected final String friendlyError(Exception error) {
        if (error instanceof FirebaseAuthException) {
            switch (((FirebaseAuthException) error).getErrorCode()) {
                case "ERROR_INVALID_EMAIL": return getString(R.string.auth_error_invalid_email);
                case "ERROR_USER_NOT_FOUND":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL": return getString(R.string.auth_error_invalid_credentials);
                case "ERROR_EMAIL_ALREADY_IN_USE": return getString(R.string.auth_error_email_exists);
                case "ERROR_WEAK_PASSWORD": return getString(R.string.auth_error_weak_password);
                case "ERROR_TOO_MANY_REQUESTS": return getString(R.string.auth_error_too_many_requests);
                case "ERROR_NETWORK_REQUEST_FAILED": return getString(R.string.auth_error_network);
                case "ERROR_USER_DISABLED": return getString(R.string.auth_error_user_disabled);
                default: break;
            }
        }
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                return getString(R.string.firestore_error_permission_denied);
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE)
                return getString(R.string.auth_error_network);
        }
        return getString(R.string.auth_error_generic);
    }

    protected final boolean validateRequired(EditText input, TextInputLayout layout) {
        boolean valid = !input.getText().toString().trim().isEmpty();
        layout.setError(valid ? null : getString(R.string.required_field_error));
        return valid;
    }

    protected final boolean validateEmail(EditText input, TextInputLayout layout) {
        String email = input.getText().toString().trim();
        if (email.isEmpty()) { layout.setError(getString(R.string.required_field_error)); return false; }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { layout.setError(getString(R.string.email_error)); return false; }
        layout.setError(null); return true;
    }

    protected final boolean validatePasswordMatch(EditText password, EditText confirmation, TextInputLayout layout) {
        String confirmed = confirmation.getText().toString();
        if (confirmed.isEmpty()) { layout.setError(getString(R.string.required_field_error)); return false; }
        if (!password.getText().toString().equals(confirmed)) { layout.setError(getString(R.string.confirm_password_error)); return false; }
        layout.setError(null); return true;
    }

    protected final int passwordScore(String password) {
        int score = 0;
        if (password.length() >= 14) score++;
        if (password.matches(".*[a-z].*")) score++;
        if (password.matches(".*[A-Z].*")) score++;
        if (password.matches(".*\\d.*")) score++;
        if (password.matches(".*[^a-zA-Z0-9].*")) score++;
        return score;
    }

    protected final void updatePasswordStrength(String password, ProgressBar bar, TextView label) {
        int score = passwordScore(password), color, text;
        if (password.isEmpty()) { color = getColor(R.color.evently_muted); text = R.string.password_strength_empty; }
        else if (score < 3) { color = getColor(R.color.evently_error); text = R.string.password_strength_weak; }
        else if (score < 5) { color = Color.rgb(180, 138, 240); text = R.string.password_strength_good; }
        else { color = getColor(R.color.evently_success); text = R.string.password_strength_strong; }
        bar.setProgress(score * 20);
        bar.setProgressTintList(ColorStateList.valueOf(color));
        label.setText(password.isEmpty() ? getString(R.string.password_rules) : getString(text));
        label.setTextColor(color);
    }
}
