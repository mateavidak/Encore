package com.example.evently.auth;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import com.example.evently.home.AdminHomeActivity;
import com.example.evently.home.HomeActivity;
import com.example.evently.security.SecurityHomeActivity;
import com.example.evently.R;
import com.example.evently.data.NetworkStatus;
import com.example.evently.data.OfflineSession;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.ui.VinylAnimator;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;

public final class LoginActivity extends AuthActivity {
    private static final String KEY_REMEMBER_ME = "remember_me";
    private ObjectAnimator vinylAnimator;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_login);
        applySystemBarPadding(findViewById(R.id.loginRoot));
        vinylAnimator = VinylAnimator.start(findViewById(R.id.loginIcon));
        EditText email = findViewById(R.id.emailInput), password = findViewById(R.id.passwordInput);
        TextInputLayout emailLayout = findViewById(R.id.emailLayout), passwordLayout = findViewById(R.id.passwordLayout);
        View rememberRow = findViewById(R.id.rememberMeRow);
        ImageView indicator = findViewById(R.id.rememberMeIndicator);
        MaterialButton button = findViewById(R.id.loginButton);
        if (auth.getCurrentUser() != null && auth.getCurrentUser().getEmail() != null)
            email.setText(auth.getCurrentUser().getEmail());
        boolean[] remember = {preferences.getBoolean(KEY_REMEMBER_ME, false)};
        indicator.setSelected(remember[0]);
        rememberRow.setOnClickListener(v -> { remember[0] = !remember[0]; indicator.setSelected(remember[0]); });
        findViewById(R.id.forgotPassword).setOnClickListener(v -> startActivity(new Intent(this, ForgotPasswordActivity.class)));
        findViewById(R.id.registerLink).setOnClickListener(v -> startActivity(new Intent(this, RegisterActivity.class)));
        button.setOnClickListener(v -> {
            if (!validateEmail(email, emailLayout) | !validateRequired(password, passwordLayout)) return;
            String enteredEmail = email.getText().toString().trim();
            String enteredPassword = password.getText().toString();
            if (!NetworkStatus.isOnline(this)) {
                loginOffline(enteredEmail, enteredPassword, remember[0], button);
                return;
            }
            button.setEnabled(false); button.setText(R.string.login_loading);
            auth.signInWithEmailAndPassword(enteredEmail, enteredPassword)
                    .addOnSuccessListener(result -> handleLogin(result.getUser(), enteredPassword, remember[0], button))
                    .addOnFailureListener(error -> { reset(button); showFriendlyError(error); });
        });
    }

    private void loginOffline(String email, String password, boolean remember, MaterialButton button) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || !user.isEmailVerified()
                || !OfflineSession.canLogin(preferences, email, user.getUid(), password)) {
            Toast.makeText(this, R.string.offline_login_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        preferences.edit().putBoolean(KEY_REMEMBER_ME, remember).apply();
        openHome(OfflineSession.name(preferences), OfflineSession.role(preferences));
    }

    private void handleLogin(FirebaseUser user, String password, boolean remember, MaterialButton button) {
        if (user == null) { reset(button); Toast.makeText(this, R.string.login_failed, Toast.LENGTH_SHORT).show(); return; }
        if (!user.isEmailVerified()) { auth.signOut(); reset(button); Toast.makeText(this, R.string.email_not_verified_error, Toast.LENGTH_LONG).show(); return; }
        OfflineSession.remember(preferences, user.getEmail(), user.getUid(), password,
                OfflineSession.name(preferences), OfflineSession.role(preferences));
        firestore.collection("users").document(user.getUid()).get().addOnSuccessListener(profile -> {
            if (Boolean.TRUE.equals(profile.getBoolean("blocked"))) {
                OfflineSession.clear(preferences);
                auth.signOut(); preferences.edit().putBoolean(KEY_REMEMBER_ME, false).apply(); reset(button);
                Toast.makeText(this, R.string.blocked_account_message, Toast.LENGTH_LONG).show(); return;
            }
            preferences.edit().putBoolean(KEY_REMEMBER_ME, remember).apply();
            String role = safeString(profile.getString("role"), "user");
            String name = safeString(profile.getString("firstName"), "Encore");
            OfflineSession.updateProfile(preferences, name, role);
            openHome(name, role);
        }).addOnFailureListener(error -> { reset(button); showFriendlyError(error); });
    }

    private void openHome(String name, String role) {
        Class<?> target = "admin".equals(role) ? AdminHomeActivity.class
                : "security".equals(role) ? SecurityHomeActivity.class : HomeActivity.class;
        Intent intent = new Intent(this, target)
                    .putExtra(EventlyDestination.EXTRA_USER_ROLE, role)
                    .putExtra(EventlyDestination.EXTRA_USER_NAME, name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void reset(MaterialButton button) { button.setEnabled(true); button.setText(R.string.login_button); }

    @Override protected void onDestroy() {
        if (vinylAnimator != null) vinylAnimator.cancel();
        super.onDestroy();
    }
}
