package com.example.evently;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private static final long SPLASH_DURATION_MS = 1400L;
    private static final String PREFS_NAME = "evently_prefs";
    private static final String KEY_REMEMBER_ME = "remember_me";
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private SharedPreferences preferences;
    private String currentFirstName = "Evently";
    private final Calendar adminCalendar = Calendar.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.Theme_Evently);
        super.onCreate(savedInstanceState);
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        preferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        applySystemBarPadding(findViewById(R.id.main));

        new Handler(Looper.getMainLooper()).postDelayed(this::openInitialScreen, SPLASH_DURATION_MS);
    }

    private void openInitialScreen() {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (preferences.getBoolean(KEY_REMEMBER_ME, false) && currentUser != null && currentUser.isEmailVerified()) {
            loadHomeForUser(currentUser);
            return;
        }

        if (currentUser != null && !preferences.getBoolean(KEY_REMEMBER_ME, false)) {
            auth.signOut();
        }

        showLoginScreen();
    }

    private void showLoginScreen() {
        setContentView(R.layout.activity_login);
        applySystemBarPadding(findViewById(R.id.loginRoot));

        EditText emailInput = findViewById(R.id.emailInput);
        EditText passwordInput = findViewById(R.id.passwordInput);
        TextInputLayout emailLayout = findViewById(R.id.emailLayout);
        TextInputLayout passwordLayout = findViewById(R.id.passwordLayout);
        View rememberMeRow = findViewById(R.id.rememberMeRow);
        ImageView rememberMeIndicator = findViewById(R.id.rememberMeIndicator);
        MaterialButton loginButton = findViewById(R.id.loginButton);

        boolean[] rememberMe = {preferences.getBoolean(KEY_REMEMBER_ME, false)};
        updateRememberMeIndicator(rememberMeIndicator, rememberMe[0]);
        rememberMeRow.setOnClickListener(v -> {
            rememberMe[0] = !rememberMe[0];
            updateRememberMeIndicator(rememberMeIndicator, rememberMe[0]);
        });

        findViewById(R.id.forgotPassword).setOnClickListener(v -> showForgotPasswordScreen());
        findViewById(R.id.registerLink).setOnClickListener(v -> showRegisterScreen());
        loginButton.setOnClickListener(v -> {
            boolean valid = true;
            valid &= validateEmail(emailInput, emailLayout);
            valid &= validateRequired(passwordInput, passwordLayout);

            if (valid) {
                loginButton.setEnabled(false);
                loginButton.setText(R.string.login_loading);
                loginUser(
                        emailInput.getText().toString().trim(),
                        passwordInput.getText().toString(),
                        rememberMe[0],
                        loginButton
                );
            }
        });
    }

    private void updateRememberMeIndicator(ImageView indicator, boolean checked) {
        indicator.setSelected(checked);
    }

    private void loginUser(String email, String password, boolean rememberMe, MaterialButton loginButton) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    if (authResult.getUser() == null) {
                        resetLoginButton(loginButton);
                        Toast.makeText(this, R.string.login_failed, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    FirebaseUser user = authResult.getUser();
                    if (!user.isEmailVerified()) {
                        auth.signOut();
                        resetLoginButton(loginButton);
                        Toast.makeText(this, R.string.email_not_verified_error, Toast.LENGTH_LONG).show();
                        return;
                    }

                    preferences.edit().putBoolean(KEY_REMEMBER_ME, rememberMe).apply();
                    loadHomeForUser(user);
                })
                .addOnFailureListener(error -> {
                    resetLoginButton(loginButton);
                    showFriendlyError(error);
                });
    }

    private void resetLoginButton(MaterialButton loginButton) {
        loginButton.setEnabled(true);
        loginButton.setText(R.string.login_button);
    }

    private void loadHomeForUser(FirebaseUser user) {
        firestore.collection("users")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String firstName = document.getString("firstName");
                    String displayName = firstName == null || firstName.isEmpty() ? "Evently" : firstName;
                    String role = document.getString("role");
                    if ("admin".equals(role)) {
                        showAdminHomeScreen(displayName);
                    } else {
                        showHomeScreen(displayName);
                    }
                })
                .addOnFailureListener(error -> showHomeScreen("Evently"));
    }

    private void showForgotPasswordScreen() {
        setContentView(R.layout.activity_forgot_password);
        applySystemBarPadding(findViewById(R.id.forgotPasswordRoot));

        EditText emailInput = findViewById(R.id.resetEmailInput);
        TextInputLayout emailLayout = findViewById(R.id.resetEmailLayout);
        MaterialButton resetButton = findViewById(R.id.resetPasswordButton);

        findViewById(R.id.backToLoginLink).setOnClickListener(v -> showLoginScreen());
        resetButton.setOnClickListener(v -> {
            if (validateEmail(emailInput, emailLayout)) {
                resetButton.setEnabled(false);
                resetButton.setText(R.string.reset_password_loading);
                sendPasswordReset(emailInput.getText().toString().trim(), resetButton);
            }
        });
    }

    private void sendPasswordReset(String email, MaterialButton resetButton) {
        auth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> {
                    resetButton.setEnabled(true);
                    resetButton.setText(R.string.reset_password_button);
                    Toast.makeText(this, R.string.reset_password_success, Toast.LENGTH_LONG).show();
                    showLoginScreen();
                })
                .addOnFailureListener(error -> {
                    resetButton.setEnabled(true);
                    resetButton.setText(R.string.reset_password_button);
                    showFriendlyError(error);
                });
    }

    private void showHomeScreen(String firstName) {
        setContentView(R.layout.activity_home);
        currentFirstName = firstName;

        TextView userName = findViewById(R.id.homeUserName);
        TextView avatar = findViewById(R.id.profileAvatar);
        userName.setText(firstName);
        avatar.setText(firstName.substring(0, 1).toUpperCase());

        avatar.setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.navProfile).setOnClickListener(v -> showProfileScreen());
    }

    private void showAdminHomeScreen(String firstName) {
        setContentView(R.layout.activity_admin_home);
        currentFirstName = firstName;

        TextView userName = findViewById(R.id.adminUserName);
        TextView avatar = findViewById(R.id.adminProfileAvatar);
        userName.setText(firstName);
        avatar.setText(firstName.substring(0, 1).toUpperCase());

        avatar.setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.navAdminProfile).setOnClickListener(v -> showProfileScreen());
        setupAdminCalendar();
    }

    private void setupAdminCalendar() {
        adminCalendar.set(Calendar.DAY_OF_MONTH, 1);
        updateAdminCalendar();

        findViewById(R.id.adminCalendarPrevious).setOnClickListener(v -> {
            adminCalendar.add(Calendar.MONTH, -1);
            updateAdminCalendar();
        });

        findViewById(R.id.adminCalendarNext).setOnClickListener(v -> {
            adminCalendar.add(Calendar.MONTH, 1);
            updateAdminCalendar();
        });
    }

    private void updateAdminCalendar() {
        String[] monthNames = {
                "Januar", "Februar", "Mart", "April", "Maj", "Jun",
                "Jul", "Avgust", "Septembar", "Oktobar", "Novembar", "Decembar"
        };
        int month = adminCalendar.get(Calendar.MONTH);
        int year = adminCalendar.get(Calendar.YEAR);
        TextView title = findViewById(R.id.adminCalendarTitle);
        title.setText(monthNames[month] + " " + year);

        Calendar visibleMonth = (Calendar) adminCalendar.clone();
        int firstDayOfWeek = visibleMonth.get(Calendar.DAY_OF_WEEK);
        int firstCell = firstDayOfWeek == Calendar.SUNDAY ? 6 : firstDayOfWeek - Calendar.MONDAY;
        int daysInMonth = visibleMonth.getActualMaximum(Calendar.DAY_OF_MONTH);

        for (int i = 1; i <= 42; i++) {
            int cellId = getResources().getIdentifier("adminCalendarDay" + i, "id", getPackageName());
            TextView dayCell = findViewById(cellId);
            int day = i - firstCell;

            if (day < 1 || day > daysInMonth) {
                dayCell.setText("");
                dayCell.setAlpha(0.35f);
                dayCell.setBackgroundResource(R.drawable.admin_calendar_day_background);
                dayCell.setTextColor(getColor(R.color.evently_muted));
                continue;
            }

            dayCell.setText(String.valueOf(day));
            dayCell.setAlpha(1f);
            if (hasAdminEventOnDay(day)) {
                dayCell.setBackgroundResource(R.drawable.admin_calendar_event_day_background);
                dayCell.setTextColor(getColor(R.color.white));
            } else {
                dayCell.setBackgroundResource(R.drawable.admin_calendar_day_background);
                dayCell.setTextColor(getColor(R.color.evently_muted));
            }
        }
    }

    private boolean hasAdminEventOnDay(int day) {
        return day == 10 || day == 12 || day == 16 || day == 20 || day == 27;
    }

    private void showProfileScreen() {
        setContentView(R.layout.activity_profile);
        applySystemBarPadding(findViewById(R.id.profileRoot));

        TextView userName = findViewById(R.id.profileUserName);
        TextView avatar = findViewById(R.id.profileScreenAvatar);
        userName.setText(currentFirstName);
        avatar.setText(currentFirstName.substring(0, 1).toUpperCase());

        findViewById(R.id.logoutButton).setOnClickListener(v -> logoutUser());
    }

    private void logoutUser() {
        preferences.edit().putBoolean(KEY_REMEMBER_ME, false).apply();
        auth.signOut();
        showLoginScreen();
    }

    private void showRegisterScreen() {
        setContentView(R.layout.activity_register);
        applySystemBarPadding(findViewById(R.id.registerRoot));

        EditText firstNameInput = findViewById(R.id.firstNameInput);
        EditText lastNameInput = findViewById(R.id.lastNameInput);
        EditText emailInput = findViewById(R.id.registerEmailInput);
        EditText passwordInput = findViewById(R.id.registerPasswordInput);
        EditText confirmPasswordInput = findViewById(R.id.confirmPasswordInput);
        TextInputLayout firstNameLayout = findViewById(R.id.firstNameLayout);
        TextInputLayout lastNameLayout = findViewById(R.id.lastNameLayout);
        TextInputLayout emailLayout = findViewById(R.id.registerEmailLayout);
        TextInputLayout passwordLayout = findViewById(R.id.registerPasswordLayout);
        TextInputLayout confirmPasswordLayout = findViewById(R.id.confirmPasswordLayout);
        ProgressBar strengthBar = findViewById(R.id.passwordStrengthBar);
        TextView strengthText = findViewById(R.id.passwordStrengthText);

        strengthBar.setProgressBackgroundTintList(ColorStateList.valueOf(getColor(R.color.evently_field_stroke)));
        updatePasswordStrength("", strengthBar, strengthText);

        passwordInput.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                updatePasswordStrength(editable.toString(), strengthBar, strengthText);
                passwordLayout.setError(null);
                if (confirmPasswordInput.length() > 0) {
                    validatePasswordMatch(passwordInput, confirmPasswordInput, confirmPasswordLayout);
                }
            }
        });

        confirmPasswordInput.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                validatePasswordMatch(passwordInput, confirmPasswordInput, confirmPasswordLayout);
            }
        });

        findViewById(R.id.loginLink).setOnClickListener(v -> showLoginScreen());
        findViewById(R.id.registerButton).setOnClickListener(v -> {
            boolean valid = true;
            valid &= validateRequired(firstNameInput, firstNameLayout);
            valid &= validateRequired(lastNameInput, lastNameLayout);
            valid &= validateEmail(emailInput, emailLayout);

            if (!isPasswordValid(passwordInput.getText().toString())) {
                passwordLayout.setError(getString(R.string.password_error));
                valid = false;
            } else {
                passwordLayout.setError(null);
            }

            valid &= validatePasswordMatch(passwordInput, confirmPasswordInput, confirmPasswordLayout);

            if (valid) {
                registerUser(
                        firstNameInput.getText().toString().trim(),
                        lastNameInput.getText().toString().trim(),
                        emailInput.getText().toString().trim(),
                        passwordInput.getText().toString()
                );
            }
        });
    }

    private void registerUser(String firstName, String lastName, String email, String password) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    if (authResult.getUser() == null) {
                        Toast.makeText(this, R.string.registration_failed, Toast.LENGTH_SHORT).show();
                        return;
                    }

                    FirebaseUser user = authResult.getUser();
                    String userId = user.getUid();
                    Map<String, Object> userProfile = new HashMap<>();
                    userProfile.put("firstName", firstName);
                    userProfile.put("lastName", lastName);
                    userProfile.put("email", email);
                    userProfile.put("role", "user");
                    userProfile.put("createdAt", FieldValue.serverTimestamp());

                    firestore.collection("users")
                            .document(userId)
                            .set(userProfile)
                            .addOnSuccessListener(unused -> sendEmailVerification(user))
                            .addOnFailureListener(error -> showFriendlyError(error));
                })
                .addOnFailureListener(error -> showFriendlyError(error));
    }

    private void sendEmailVerification(FirebaseUser user) {
        user.sendEmailVerification()
                .addOnSuccessListener(unused -> {
                    auth.signOut();
                    Toast.makeText(this, R.string.email_verification_sent, Toast.LENGTH_LONG).show();
                    showLoginScreen();
                })
                .addOnFailureListener(error -> showFriendlyError(error));
    }

    private void showFriendlyError(Exception error) {
        Toast.makeText(this, getFriendlyErrorMessage(error), Toast.LENGTH_LONG).show();
    }

    private String getFriendlyErrorMessage(Exception error) {
        if (error instanceof FirebaseAuthException) {
            String errorCode = ((FirebaseAuthException) error).getErrorCode();
            switch (errorCode) {
                case "ERROR_INVALID_EMAIL":
                    return getString(R.string.auth_error_invalid_email);
                case "ERROR_USER_NOT_FOUND":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL":
                    return getString(R.string.auth_error_invalid_credentials);
                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return getString(R.string.auth_error_email_exists);
                case "ERROR_WEAK_PASSWORD":
                    return getString(R.string.auth_error_weak_password);
                case "ERROR_TOO_MANY_REQUESTS":
                    return getString(R.string.auth_error_too_many_requests);
                case "ERROR_NETWORK_REQUEST_FAILED":
                    return getString(R.string.auth_error_network);
                case "ERROR_USER_DISABLED":
                    return getString(R.string.auth_error_user_disabled);
                default:
                    break;
            }
        }

        return getString(R.string.auth_error_generic);
    }

    private boolean validateRequired(EditText input, TextInputLayout layout) {
        if (input.getText().toString().trim().isEmpty()) {
            layout.setError(getString(R.string.required_field_error));
            return false;
        }

        layout.setError(null);
        return true;
    }

    private boolean validateEmail(EditText input, TextInputLayout layout) {
        String email = input.getText().toString().trim();
        if (email.isEmpty()) {
            layout.setError(getString(R.string.required_field_error));
            return false;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            layout.setError(getString(R.string.email_error));
            return false;
        }

        layout.setError(null);
        return true;
    }

    private boolean validatePasswordMatch(EditText passwordInput, EditText confirmPasswordInput, TextInputLayout confirmPasswordLayout) {
        String password = passwordInput.getText().toString();
        String confirmedPassword = confirmPasswordInput.getText().toString();

        if (confirmedPassword.isEmpty()) {
            confirmPasswordLayout.setError(getString(R.string.required_field_error));
            return false;
        }

        if (!password.equals(confirmedPassword)) {
            confirmPasswordLayout.setError(getString(R.string.confirm_password_error));
            return false;
        }

        confirmPasswordLayout.setError(null);
        return true;
    }

    private void updatePasswordStrength(String password, ProgressBar strengthBar, TextView strengthText) {
        int score = getPasswordScore(password);
        int progress = score * 20;
        int color;
        int label;

        if (password.isEmpty()) {
            color = getColor(R.color.evently_muted);
            label = R.string.password_strength_empty;
        } else if (score < 3) {
            color = getColor(R.color.evently_error);
            label = R.string.password_strength_weak;
        } else if (score < 5) {
            color = Color.rgb(180, 138, 240);
            label = R.string.password_strength_good;
        } else {
            color = getColor(R.color.evently_success);
            label = R.string.password_strength_strong;
        }

        strengthBar.setProgress(progress);
        strengthBar.setProgressTintList(ColorStateList.valueOf(color));
        strengthText.setText(password.isEmpty() ? getString(R.string.password_rules) : getString(label));
        strengthText.setTextColor(color);
    }

    private int getPasswordScore(String password) {
        int score = 0;

        if (password.length() >= 14) {
            score++;
        }
        if (password.matches(".*[a-z].*")) {
            score++;
        }
        if (password.matches(".*[A-Z].*")) {
            score++;
        }
        if (password.matches(".*\\d.*")) {
            score++;
        }
        if (password.matches(".*[^a-zA-Z0-9].*")) {
            score++;
        }

        return score;
    }

    private boolean isPasswordValid(String password) {
        return getPasswordScore(password) == 5;
    }

    private void applySystemBarPadding(View rootView) {
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    private abstract static class SimpleTextWatcher implements TextWatcher {
        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }
    }
}
