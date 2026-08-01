package com.example.evently;

import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.content.Intent;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.CalendarView;
import android.widget.GridLayout;
import android.widget.AutoCompleteTextView;
import android.widget.ArrayAdapter;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.os.LocaleListCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.app.ActivityCompat;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.Timestamp;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.text.DateFormatSymbols;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.text.NumberFormat;

public class MainActivity extends AppCompatActivity {
    private static final long SPLASH_DURATION_MS = 1400L;
    private static final String PREFS_NAME = "evently_prefs";
    private static final String KEY_REMEMBER_ME = "remember_me";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_REOPEN_SETTINGS = "reopen_settings";
    private static final String KEY_LANGUAGE = "language";
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private SharedPreferences preferences;
    private String currentFirstName = "Evently";
    private String currentUserRole = "user";
    private final Calendar adminCalendar = Calendar.getInstance();
    private int createEventStep = 0;
    private final List<VenueOption> venueOptions = new ArrayList<>();
    private final Map<String, EditText> seatedZonePriceInputs = new LinkedHashMap<>();
    private List<SeatZone> adminSeatZones = new ArrayList<>();
    private final List<SavedPaymentMethod> savedPaymentMethods = new ArrayList<>();
    private SavedPaymentMethod selectedSavedPaymentMethod;
    private final Set<String> favoriteEventIds = new java.util.HashSet<>();
    private VenueOption selectedVenue;
    private Uri selectedEventImageUri;
    private String adminEventsSearchTerm = "";
    private String adminEventsSelectedStatus = "all";
    private String adminEventsDateFilter = "";
    private String adminUsersSearchTerm = "";
    private String userEventsSearchTerm = "";
    private String userEventsSelectedCategory = "all";
    private String userEventsDateFilter = "";
    private String userTicketsDateFilter = "";
    private String securityEventsDateFilter = "";
    private String editingEventId;
    private Uri selectedProfileImageUri;
    private ActivityResultLauncher<String[]> eventImagePickerLauncher;
    private ActivityResultLauncher<String[]> profileImagePickerLauncher;
    private ActivityResultLauncher<ScanOptions> qrScannerLauncher;
    private final Handler saleRefreshHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSaleRefresh;
    private ListenerRegistration notificationBadgeListener;
    private final List<com.google.firebase.firestore.DocumentSnapshot> notificationItems = new ArrayList<>();
    private String notificationFilter = "all";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SharedPreferences startupPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(
                startupPreferences.getString(KEY_LANGUAGE, "sr")));
        AppCompatDelegate.setDefaultNightMode(startupPreferences.getBoolean(KEY_DARK_MODE, false)
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
        setTheme(R.style.Theme_Evently);
        super.onCreate(savedInstanceState);
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        preferences = startupPreferences;
        eventImagePickerLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) {
                return;
            }

            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            selectedEventImageUri = uri;
            updateEventImageUploadState();
        });
        profileImagePickerLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
            if (uri == null) {
                return;
            }

            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            selectedProfileImageUri = uri;
            bindEditProfileImage(uri.toString());
        });
        qrScannerLauncher = registerForActivityResult(new ScanContract(), result -> {
            if (result.getContents() == null) {
                return;
            }
            validateScannedTicket(result.getContents());
        });
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        applySystemBarPadding(findViewById(R.id.main));

        if (preferences.getBoolean(KEY_REOPEN_SETTINGS, false)
                && auth.getCurrentUser() != null) {
            preferences.edit().remove(KEY_REOPEN_SETTINGS).apply();
            restoreSettingsAfterThemeChange(auth.getCurrentUser());
            return;
        }
        new Handler(Looper.getMainLooper()).postDelayed(this::openInitialScreen, SPLASH_DURATION_MS);
    }

    private void restoreSettingsAfterThemeChange(FirebaseUser user) {
        firestore.collection("users").document(user.getUid()).get()
                .addOnSuccessListener(document -> {
                    currentFirstName = safeString(document.getString("firstName"), "Evently");
                    String role = document.getString("role");
                    currentUserRole = "admin".equals(role) || "security".equals(role)
                            ? role : "user";
                    showSettingsScreen();
                })
                .addOnFailureListener(error -> showSettingsScreen());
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
                    if (Boolean.TRUE.equals(document.getBoolean("blocked"))) {
                        auth.signOut();
                        preferences.edit().putBoolean(KEY_REMEMBER_ME, false).apply();
                        Toast.makeText(this, R.string.blocked_account_message, Toast.LENGTH_LONG).show();
                        showLoginScreen();
                        return;
                    }
                    String firstName = document.getString("firstName");
                    String displayName = firstName == null || firstName.isEmpty() ? "Evently" : firstName;
                    String role = document.getString("role");
                    currentUserRole = "admin".equals(role) || "security".equals(role) ? role : "user";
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
        if (!"security".equals(currentUserRole)) {
            currentUserRole = "user";
        }

        TextView userName = findViewById(R.id.homeUserName);
        TextView avatar = findViewById(R.id.profileAvatar);
        userName.setText(firstName);
        avatar.setText(firstName.substring(0, 1).toUpperCase());

        avatar.setOnClickListener(v -> showProfileScreen());
        setupNotificationBell(R.id.homeNotificationButton, R.id.homeNotificationBadge);
        findViewById(R.id.navEvents).setOnClickListener(v -> showUserEventsScreen("all"));
        findViewById(R.id.navMyTickets).setOnClickListener(v -> showUserTicketsScreen());
        findViewById(R.id.navFavorites).setOnClickListener(v -> showUserFavoritesScreen());
        findViewById(R.id.navProfile).setOnClickListener(v -> showProfileScreen());
        if ("security".equals(currentUserRole)) {
            findViewById(R.id.homeBottomNav).setVisibility(View.INVISIBLE);
            findViewById(R.id.securityHomeBottomNav).setVisibility(View.VISIBLE);
            findViewById(R.id.securityHomeNavScan).setOnClickListener(v -> showSecurityScanScreen());
            findViewById(R.id.securityHomeNavProfile).setOnClickListener(v -> showProfileScreen());
            loadSecurityHomeEvents();
        }
        prepareNotifications();
    }

    private void loadSecurityHomeEvents() {
        LinearLayout content = findViewById(R.id.homeMainContent);
        if (content == null) return;
        content.removeAllViews();
        TextView heading = userEventText(getString(R.string.security_events_title),
                25, R.color.white, true);
        TextView subtitle = userEventText(getString(R.string.security_events_subtitle),
                14, R.color.white, false);
        subtitle.setPadding(0, dp(6), 0, dp(18));
        content.addView(heading);
        content.addView(subtitle);
        EditText dateFilter = new EditText(this);
        dateFilter.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(52)));
        dateFilter.setBackgroundResource(R.drawable.admin_events_search_background);
        dateFilter.setHint(R.string.date_filter_hint);
        dateFilter.setText(securityEventsDateFilter);
        dateFilter.setFocusable(false);
        dateFilter.setClickable(true);
        dateFilter.setCompoundDrawablesRelativeWithIntrinsicBounds(
                0, 0, R.drawable.ic_calendar_outline, 0);
        dateFilter.setCompoundDrawablePadding(dp(12));
        dateFilter.setPadding(dp(16), 0, dp(16), 0);
        dateFilter.setTextColor(getColor(R.color.evently_ink));
        dateFilter.setHintTextColor(getColor(R.color.evently_muted));
        dateFilter.setOnClickListener(v -> showCalendarFilterDialog(dateFilter, 2));
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(-1, dp(52));
        filterParams.setMargins(0, 0, 0, dp(18));
        dateFilter.setLayoutParams(filterParams);
        content.addView(dateFilter);
        firestore.collection("events").get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.homeMainContent) != content) return;
                    for (com.google.firebase.firestore.DocumentSnapshot event
                            : sortedEventDocuments(snapshot.getDocuments())) {
                        if (!"published".equals(event.getString("status"))
                                || !isTicketSaleOpen(event)) continue;
                        if (!matchesDateFilter(event.getString("date"), event.getString("time"),
                                securityEventsDateFilter)) continue;
                        addSecurityEventCard(content, event.getId(),
                                safeString(event.getString("title"), "Događaj"),
                                safeString(event.getString("date"), ""),
                                safeString(event.getString("time"), ""),
                                safeString(event.getString("venueName"), ""),
                                safeString(event.getString("performer"), ""),
                                Math.max(0, readInteger(event.get("soldTickets"))));
                    }
                    scheduleNextSaleRefresh(snapshot.getDocuments(),
                            this::loadSecurityHomeEvents, R.id.homeMainContent);
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void addSecurityEventCard(LinearLayout list, String eventId, String title,
                                      String date, String time, String venue, String performer,
                                      int soldTickets) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(13));
        card.setLayoutParams(params);
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        TextView titleView = userEventText(title, 18, R.color.evently_ink, true);
        TextView meta = userEventText(date + (time.isEmpty() ? "" : " • " + time)
                + (venue.isEmpty() ? "" : "\n" + venue), 13, R.color.evently_muted, false);
        meta.setPadding(0, dp(7), 0, 0);
        card.addView(titleView);
        if (!performer.isEmpty()) {
            TextView performerView = userEventText(performer, 13, R.color.evently_purple, true);
            performerView.setPadding(0, dp(6), 0, 0);
            card.addView(performerView);
        }
        card.addView(meta);
        card.setOnClickListener(v -> showSecurityEventDetails(eventId, title,
                date, time, venue, soldTickets));
        list.addView(card);
    }

    private void showSecurityEventDetails(String eventId, String title, String date,
                                          String time, String venue, int soldTickets) {
        setContentView(R.layout.activity_security_event_details);
        applySystemBarPadding(findViewById(R.id.securityEventDetailsRoot));
        ((TextView) findViewById(R.id.securityEventTitle)).setText(title);
        ((TextView) findViewById(R.id.securityEventMeta)).setText(
                date + (time.isEmpty() ? "" : " • " + time)
                        + (venue.isEmpty() ? "" : "\n" + venue));
        findViewById(R.id.securityEventBack).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.securityEventNavHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.securityEventNavScan).setOnClickListener(v -> showSecurityScanScreen());
        findViewById(R.id.securityEventNavProfile).setOnClickListener(v -> showProfileScreen());
        ((TextView) findViewById(R.id.securityEventScanProgress)).setText(
                getString(R.string.security_event_scan_progress, 0, soldTickets));
        loadSecurityEventScans(eventId, soldTickets);
    }

    private void loadSecurityEventScans(String eventId, int soldTickets) {
        FirebaseUser user = auth.getCurrentUser();
        LinearLayout list = findViewById(R.id.securityEventScansList);
        if (user == null || list == null) return;
        firestore.collection("scanHistory")
                .whereEqualTo("eventId", eventId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.securityEventScansList) != list) return;
                    list.removeAllViews();
                    int totalScanned = 0;
                    int ownScanned = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot scan : snapshot.getDocuments()) {
                        if (!eventId.equals(scan.getString("eventId"))) continue;
                        totalScanned++;
                        if (user.getUid().equals(scan.getString("securityId"))) {
                            ownScanned++;
                            addScanHistoryRow(list, scan);
                        }
                    }
                    ((TextView) findViewById(R.id.securityEventScanProgress)).setText(
                            getString(R.string.security_event_scan_progress,
                                    totalScanned, soldTickets));
                    if (ownScanned == 0) {
                        TextView empty = userEventText(getString(R.string.security_event_no_scans),
                                15, R.color.evently_muted, false);
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(18), dp(32), dp(18), dp(32));
                        empty.setBackgroundResource(R.drawable.admin_event_card_background);
                        list.addView(empty);
                    }
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void addScanHistoryRow(LinearLayout list,
                                   com.google.firebase.firestore.DocumentSnapshot scan) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(params);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(17), dp(15), dp(17), dp(15));
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        TextView status = userEventText(getString(R.string.security_scan_success),
                15, R.color.evently_success, true);
        TextView place = userEventText(
                getString(R.string.security_scan_section,
                        safeString(scan.getString("section"), getString(R.string.ticket_general_admission)))
                        + "\n" + getString(R.string.security_scan_row,
                        safeString(scan.getString("row"), "—"))
                        + "  " + getString(R.string.security_scan_seat,
                        safeString(scan.getString("seat"), "—")),
                14, R.color.evently_muted, false);
        place.setPadding(0, dp(7), 0, 0);
        card.addView(status);
        card.addView(place);
        list.addView(card);
    }

    private void showAdminHomeScreen(String firstName) {
        setContentView(R.layout.activity_admin_home);
        currentFirstName = firstName;
        currentUserRole = "admin";

        TextView userName = findViewById(R.id.adminUserName);
        TextView avatar = findViewById(R.id.adminProfileAvatar);
        userName.setText(firstName);
        avatar.setText(firstName.substring(0, 1).toUpperCase());

        avatar.setOnClickListener(v -> showProfileScreen());
        setupNotificationBell(R.id.adminNotificationButton, R.id.adminNotificationBadge);
        findViewById(R.id.navAdminProfile).setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.adminCreateEventAction).setOnClickListener(v -> showCreateEventScreen());
        findViewById(R.id.navAdminEvents).setOnClickListener(v -> showAdminEventsScreen("all"));
        findViewById(R.id.navAdminTickets).setOnClickListener(v -> showAdminTicketSalesScreen());
        findViewById(R.id.navAdminUsers).setOnClickListener(v -> showAdminUsersScreen());
        setupAdminCalendar();
        prepareNotifications();
    }

    private void prepareNotifications() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        NotificationRepository.registerCurrentDevice(user.getUid());
        if (android.os.Build.VERSION.SDK_INT >= 33
                && ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 901);
        }
        reconcileRoleNotifications(user.getUid());
        if (getIntent().getBooleanExtra("open_notifications", false)) {
            getIntent().removeExtra("open_notifications");
            showNotificationsScreen();
        }
    }

    private void setupNotificationBell(int buttonId, int badgeId) {
        View button = findViewById(buttonId);
        TextView badge = findViewById(badgeId);
        if (button == null || badge == null || auth.getCurrentUser() == null) return;
        button.setOnClickListener(v -> showNotificationsScreen());
        if (notificationBadgeListener != null) notificationBadgeListener.remove();
        notificationBadgeListener = firestore.collection("notifications")
                .whereEqualTo("userId", auth.getCurrentUser().getUid())
                .addSnapshotListener((snapshot, error) -> {
                    if (snapshot == null || findViewById(badgeId) != badge) return;
                    int unread = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot item : snapshot.getDocuments())
                        if (!Boolean.TRUE.equals(item.getBoolean("read"))) unread++;
                    badge.setVisibility(unread == 0 ? View.GONE : View.VISIBLE);
                    badge.setText(unread > 9 ? "9+" : String.valueOf(unread));
                });
    }

    private void showNotificationsScreen() {
        setContentView(R.layout.activity_notifications);
        applySystemBarPadding(findViewById(R.id.notificationsRoot));
        notificationFilter = "all";
        findViewById(R.id.notificationsBack).setOnClickListener(v -> returnToRoleHome());
        findViewById(R.id.filterAll).setOnClickListener(v -> setNotificationFilter("all"));
        findViewById(R.id.filterUnread).setOnClickListener(v -> setNotificationFilter("unread"));
        findViewById(R.id.filterRead).setOnClickListener(v -> setNotificationFilter("read"));
        findViewById(R.id.notificationsMarkAll).setOnClickListener(v -> markAllNotificationsRead());
        setNotificationFilter("all");
        loadNotifications();
    }

    private void returnToRoleHome() {
        if ("admin".equals(currentUserRole)) showAdminHomeScreen(currentFirstName);
        else showHomeScreen(currentFirstName);
    }

    private void loadNotifications() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        firestore.collection("notifications").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    notificationItems.clear();
                    notificationItems.addAll(snapshot.getDocuments());
                    notificationItems.sort((a, b) -> {
                        Timestamp at = a.getTimestamp("createdAt"), bt = b.getTimestamp("createdAt");
                        if (at == null) return 1;
                        if (bt == null) return -1;
                        return bt.compareTo(at);
                    });
                    renderNotifications();
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void setNotificationFilter(String filter) {
        notificationFilter = filter;
        styleNotificationFilter(R.id.filterAll, "all".equals(filter));
        styleNotificationFilter(R.id.filterUnread, "unread".equals(filter));
        styleNotificationFilter(R.id.filterRead, "read".equals(filter));
        renderNotifications();
    }

    private void styleNotificationFilter(int id, boolean selected) {
        TextView view = findViewById(id);
        if (view == null) return;
        view.setBackgroundResource(selected ? R.drawable.notification_filter_selected
                : R.drawable.notification_filter_unselected);
        view.setTextColor(getColor(selected ? R.color.white : R.color.evently_ink));
    }

    private void renderNotifications() {
        LinearLayout list = findViewById(R.id.notificationsList);
        if (list == null) return;
        list.removeAllViews();
        int visible = 0;
        for (com.google.firebase.firestore.DocumentSnapshot item : notificationItems) {
            boolean read = Boolean.TRUE.equals(item.getBoolean("read"));
            if (("read".equals(notificationFilter) && !read)
                    || ("unread".equals(notificationFilter) && read)) continue;
            visible++;
            LinearLayout card = new LinearLayout(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, 0, 0, dp(12));
            card.setLayoutParams(params);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(17), dp(15), dp(17), dp(15));
            card.setBackgroundResource(read ? R.drawable.notification_card_background
                    : R.drawable.notification_card_unread_background);
            TextView title = userEventText(safeString(item.getString("title"), "Evently"),
                    16, R.color.evently_ink, true);
            TextView body = userEventText(safeString(item.getString("body"), ""),
                    14, R.color.evently_muted, false);
            body.setPadding(0, dp(6), 0, 0);
            Timestamp created = item.getTimestamp("createdAt");
            TextView time = userEventText(created == null ? getString(R.string.notifications_now)
                    : android.text.format.DateUtils.getRelativeTimeSpanString(created.toDate().getTime(),
                    System.currentTimeMillis(), 60_000L).toString(), 12, R.color.evently_purple, false);
            time.setPadding(0, dp(9), 0, 0);
            card.addView(title); card.addView(body); card.addView(time);
            card.setOnClickListener(v -> {
                if (!read) item.getReference().update("read", true).addOnSuccessListener(x -> loadNotifications());
            });
            list.addView(card);
        }
        if (visible == 0) {
            TextView empty = userEventText(getString(R.string.notifications_empty), 15,
                    R.color.evently_muted, false);
            empty.setGravity(Gravity.CENTER); empty.setPadding(0, dp(70), 0, 0); list.addView(empty);
        }
    }

    private void markAllNotificationsRead() {
        com.google.firebase.firestore.WriteBatch batch = firestore.batch();
        for (com.google.firebase.firestore.DocumentSnapshot item : notificationItems)
            if (!Boolean.TRUE.equals(item.getBoolean("read"))) batch.update(item.getReference(), "read", true);
        batch.commit().addOnSuccessListener(v -> loadNotifications());
    }

    /** Creates deterministic role notifications from the latest Firestore state. */
    private void reconcileRoleNotifications(String uid) {
        if ("admin".equals(currentUserRole) || "security".equals(currentUserRole)) {
            firestore.collection("events").get().addOnSuccessListener(snapshot -> {
                Date now = new Date();
                for (com.google.firebase.firestore.DocumentSnapshot event : snapshot.getDocuments()) {
                    String eventId = event.getId();
                    String title = safeString(event.getString("title"), "Događaj");
                    Date start = parseEventDate(event.getString("date"), event.getString("time"));
                    int sold = Math.max(0, readInteger(event.get("soldTickets")));
                    int capacity = notificationEventCapacity(event);
                    if ("admin".equals(currentUserRole)) {
                        Timestamp sale = event.getTimestamp("saleStartsAt");
                        if (sale != null && !now.before(sale.toDate()))
                            NotificationRepository.create(uid, "sale_started", "Prodaja je počela",
                                    "Počela je prodaja ulaznica za „" + title + "“.", eventId,
                                    uid + "_sale_" + eventId);
                        if (capacity > 0 && sold >= capacity)
                            NotificationRepository.create(uid, "sold_out", "Događaj je rasprodat",
                                    "Sve ulaznice za „" + title + "“ su prodate.", eventId,
                                    uid + "_soldout_" + eventId);
                        if (start != null && !now.before(start)) {
                            int scanned = Math.max(0, readInteger(event.get("scannedTickets")));
                            NotificationRepository.create(uid, "event_started", "Događaj je počeo",
                                    title + ": kupljeno " + sold + "/" + capacity
                                            + ", skenirano " + scanned + "/" + sold + ".", eventId,
                                    uid + "_started_" + eventId);
                        }
                    } else if (start != null) {
                        long minutes = (start.getTime() - now.getTime()) / 60_000L;
                        if (minutes <= 60 && minutes > 30)
                            NotificationRepository.create(uid, "security_prepare", "Priprema za ulazak",
                                    "Do početka događaja „" + title + "“ ostalo je oko sat vremena. Skeniranje počinje za 30 minuta.",
                                    eventId, uid + "_security60_" + eventId);
                        if (minutes <= 30 && minutes >= 0)
                            NotificationRepository.create(uid, "security_scan_open", "Ulazak je otvoren",
                                    "Sada je moguće skeniranje ulaznica za „" + title + "“.",
                                    eventId, uid + "_security30_" + eventId);
                    }
                }
                if ("admin".equals(currentUserRole)) reconcileAdminPurchaseNotifications(uid);
            });
            return;
        }
        reconcileUserNotifications(uid);
    }

    private int notificationEventCapacity(com.google.firebase.firestore.DocumentSnapshot event) {
        Object ticketsObject = event.get("tickets");
        if (ticketsObject instanceof Map) {
            int value = readInteger(((Map<?, ?>) ticketsObject).get("capacity"));
            if (value > 0) return value;
        }
        return Math.max(0, readInteger(event.get("venueCapacity")));
    }

    private void reconcileUserNotifications(String uid) {
        firestore.collection("tickets").whereEqualTo("userId", uid).get().addOnSuccessListener(tickets -> {
            Set<String> purchasedIds = new java.util.HashSet<>();
            List<Task<com.google.firebase.firestore.DocumentSnapshot>> purchasedEventTasks = new ArrayList<>();
            for (com.google.firebase.firestore.DocumentSnapshot ticket : tickets.getDocuments()) {
                String eventId = ticket.getString("eventId");
                if (eventId == null) continue;
                purchasedIds.add(eventId);
                purchasedEventTasks.add(firestore.collection("events").document(eventId).get());
                firestore.collection("events").document(eventId).get().addOnSuccessListener(event -> {
                    if (!event.exists()) return;
                    String title = safeString(event.getString("title"), safeString(ticket.getString("eventTitle"), "Događaj"));
                    String status = safeString(event.getString("status"), "");
                    if ("cancelled".equals(status) || "canceled".equals(status))
                        NotificationRepository.create(uid, "event_cancelled", "Događaj je otkazan",
                                "Događaj „" + title + "“ je otkazan. Otvorite detalje za više informacija.",
                                eventId, uid + "_cancelled_" + eventId);
                    String oldDate = safeString(ticket.getString("eventDate"), "");
                    String oldTime = safeString(ticket.getString("eventTime"), "");
                    String newDate = safeString(event.getString("date"), "");
                    String newTime = safeString(event.getString("time"), "");
                    if (!oldDate.isEmpty() && (!oldDate.equals(newDate) || !oldTime.equals(newTime)))
                        NotificationRepository.create(uid, "event_changed", "Promenjen termin događaja",
                                "Novi termin za „" + title + "“ je " + newDate + " u " + newTime + ".",
                                eventId, uid + "_changed_" + eventId + "_" + Math.abs((newDate + newTime).hashCode()));
                    Date start = parseEventDate(newDate, newTime);
                    if (start != null && android.text.format.DateUtils.isToday(start.getTime()))
                        NotificationRepository.create(uid, "event_today", "Danas: " + title,
                                "Vaš događaj je danas u " + newTime + ", lokacija: "
                                        + safeString(event.getString("venueName"), "biće navedena u detaljima") + ".",
                                eventId, uid + "_today_" + eventId);
                });
            }
            if (!purchasedEventTasks.isEmpty()) {
                Tasks.whenAllSuccess(purchasedEventTasks).addOnSuccessListener(results -> {
                    Map<String, Integer> interests = new HashMap<>();
                    for (Object result : results) {
                        com.google.firebase.firestore.DocumentSnapshot event =
                                (com.google.firebase.firestore.DocumentSnapshot) result;
                        String category = safeString(event.getString("category"), "").toLowerCase(Locale.ROOT);
                        if (!category.isEmpty()) interests.put(category, interests.getOrDefault(category, 0) + 1);
                    }
                    if (interests.isEmpty()) return;
                    String favoriteCategory = java.util.Collections.max(interests.entrySet(),
                            Map.Entry.comparingByValue()).getKey();
                    firestore.collection("events").get().addOnSuccessListener(events -> {
                        com.google.firebase.firestore.DocumentSnapshot newest = null;
                        for (com.google.firebase.firestore.DocumentSnapshot event : events.getDocuments()) {
                            if (purchasedIds.contains(event.getId()) || !"published".equals(event.getString("status"))
                                    || !favoriteCategory.equals(safeString(event.getString("category"), "").toLowerCase(Locale.ROOT))) continue;
                            Timestamp created = event.getTimestamp("createdAt");
                            if (created == null || System.currentTimeMillis() - created.toDate().getTime() > 7L * 24 * 60 * 60 * 1000) continue;
                            if (newest == null || created.compareTo(newest.getTimestamp("createdAt")) > 0) newest = event;
                        }
                        if (newest != null) NotificationRepository.create(uid, "recommendation",
                                "Novi događaj za vas", "Na osnovu vaših kupovina preporučujemo „"
                                        + safeString(newest.getString("title"), "novi događaj") + "“.", newest.getId(),
                                uid + "_recommend_" + newest.getId());
                    });
                });
            }
        });
        firestore.collection("favorites").whereEqualTo("userId", uid).get().addOnSuccessListener(favorites -> {
            for (com.google.firebase.firestore.DocumentSnapshot favorite : favorites.getDocuments()) {
                String eventId = favorite.getString("eventId");
                if (eventId == null) continue;
                firestore.collection("events").document(eventId).get().addOnSuccessListener(event -> {
                    int capacity = notificationEventCapacity(event);
                    int remaining = capacity - Math.max(0, readInteger(event.get("soldTickets")));
                    if (capacity > 0 && remaining > 0 && remaining <= Math.max(5, capacity / 10))
                        NotificationRepository.create(uid, "low_stock", "Još malo ulaznica",
                                "Za „" + safeString(event.getString("title"), "omiljeni događaj")
                                        + "“ ostalo je još samo " + remaining + " ulaznica.", eventId,
                                uid + "_lowstock_" + eventId);
                });
            }
        });
    }

    private void reconcileAdminPurchaseNotifications(String uid) {
        firestore.collection("tickets").get().addOnSuccessListener(tickets -> {
            for (com.google.firebase.firestore.DocumentSnapshot ticket : tickets.getDocuments()) {
                String title = safeString(ticket.getString("eventTitle"), "Događaj");
                int quantity = Math.max(1, readInteger(ticket.get("quantity")));
                Double totalValue = ticket.getDouble("totalPrice");
                double total = totalValue == null ? 0d : totalValue;
                NotificationRepository.create(uid, "ticket_purchase", "Nova kupovina ulaznica",
                        "Kupljeno: " + quantity + " × „" + title + "“, ukupno " + formatRsd(total)
                                + ". Datum: " + safeString(ticket.getString("eventDate"), "—")
                                + " u " + safeString(ticket.getString("eventTime"), "—") + ".",
                        safeString(ticket.getString("eventId"), ""), uid + "_purchase_" + ticket.getId());
            }
        });
    }

    private void showCreateEventScreen() {
        showCreateEventScreen(null);
    }

    private void showCreateEventScreen(String eventId) {
        setContentView(R.layout.activity_create_event);
        applySystemBarPadding(findViewById(R.id.createEventRoot));
        createEventStep = 0;
        editingEventId = eventId;
        selectedVenue = null;
        selectedEventImageUri = null;

        EditText venueSearchInput = findViewById(R.id.venueSearchInput);
        LinearLayout venueList = findViewById(R.id.venueList);
        TextView selectedVenueInfo = findViewById(R.id.selectedVenueInfo);
        setupCategoryDropdown();
        setupPerformerAutocomplete();
        setupEventImageUpload();

        findViewById(R.id.createEventBack).setOnClickListener(v -> {
            if (editingEventId == null) {
                showAdminHomeScreen(currentFirstName);
            } else {
                showAdminEventDetailsScreen(editingEventId);
            }
        });
        findViewById(R.id.createEventPrevious).setOnClickListener(v -> {
            if (createEventStep > 0) {
                createEventStep--;
                showCreateEventStep();
            }
        });
        findViewById(R.id.createEventNext).setOnClickListener(v -> {
            if (!validateCreateEventStep()) {
                Toast.makeText(this, R.string.event_required_message, Toast.LENGTH_SHORT).show();
                return;
            }

            if (createEventStep == 3) {
                saveDraftEvent();
            } else {
                createEventStep++;
                showCreateEventStep();
            }
        });

        venueSearchInput.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                renderVenueList(editable.toString(), venueList, selectedVenueInfo);
            }
        });

        loadVenues(venueList, selectedVenueInfo);
        if (eventId != null) {
            loadDraftForEdit(eventId, venueList, selectedVenueInfo);
        }
        showCreateEventStep();
    }

    private void setupEventImageUpload() {
        findViewById(R.id.eventImageUploadBox).setOnClickListener(v ->
                eventImagePickerLauncher.launch(new String[]{"image/*"})
        );
        updateEventImageUploadState();
    }

    private void updateEventImageUploadState() {
        TextView title = findViewById(R.id.eventImageUploadTitle);
        TextView meta = findViewById(R.id.eventImageUploadMeta);
        if (title == null || meta == null) {
            return;
        }

        if (selectedEventImageUri == null) {
            title.setText(R.string.upload_event_image);
            meta.setText(R.string.upload_event_image_meta);
        } else {
            title.setText(R.string.upload_event_image_selected);
            meta.setText(R.string.upload_event_image_change);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadDraftForEdit(String eventId, LinearLayout venueList, TextView selectedVenueInfo) {
        firestore.collection("events").document(eventId)
                .get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        return;
                    }

                    String status = safeString(document.getString("status"), "draft");
                    if (!"draft".equals(status)) {
                        Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_SHORT).show();
                        showAdminEventDetailsScreen(eventId);
                        return;
                    }

                    ((EditText) findViewById(R.id.eventTitleInput)).setText(safeString(document.getString("title"), ""));
                    ((TextView) findViewById(R.id.eventCategoryInput)).setText(safeString(document.getString("category"), ""));
                    ((AutoCompleteTextView) findViewById(R.id.eventPerformerInput)).setText(
                            safeString(document.getString("performer"), ""), false);
                    updatePerformerFieldVisibility();
                    ((EditText) findViewById(R.id.eventDescriptionInput)).setText(safeString(document.getString("description"), ""));
                    ((EditText) findViewById(R.id.eventDateInput)).setText(safeString(document.getString("date"), ""));
                    ((EditText) findViewById(R.id.eventTimeInput)).setText(safeString(document.getString("time"), ""));

                    String imageUri = document.getString("imageUri");
                    if (imageUri != null && !imageUri.trim().isEmpty()) {
                        selectedEventImageUri = Uri.parse(imageUri);
                        updateEventImageUploadState();
                    }

                    selectedVenue = new VenueOption(
                            safeString(document.getString("venueId"), ""),
                            safeString(document.getString("venueName"), ""),
                            safeString(document.getString("venueType"), "standing"),
                            safeString(document.getString("venueCity"), ""),
                            readInteger(document.get("venueCapacity"))
                    );
                    selectedVenueInfo.setText(getString(R.string.venue_selected,
                            localizedVenueDisplay(selectedVenue)));
                    selectedVenueInfo.setTextColor(getColor(R.color.evently_ink));
                    renderVenueList("", venueList, selectedVenueInfo);
                    updateTicketStep();

                    Object ticketsObject = document.get("tickets");
                    if (ticketsObject instanceof Map) {
                        Map<String, Object> tickets = (Map<String, Object>) ticketsObject;
                        if (selectedVenue.isSeated() && tickets.get("zonePrices") instanceof Map) {
                            Map<String, Object> zonePrices = (Map<String, Object>) tickets.get("zonePrices");
                            bindAdminZonePrices(zonePrices);
                        } else {
                            ((EditText) findViewById(R.id.generalPriceInput)).setText(cleanValue(tickets.get("price")));
                            ((EditText) findViewById(R.id.standingCapacityInput)).setText(cleanValue(tickets.get("capacity")));
                        }
                    }
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private void setupCategoryDropdown() {
        View categorySelector = findViewById(R.id.eventCategorySelector);
        TextView categoryInput = findViewById(R.id.eventCategoryInput);
        View dropdown = findViewById(R.id.eventCategoryDropdown);

        categorySelector.setOnClickListener(v -> toggleCategoryDropdown());
        categoryInput.setOnClickListener(v -> toggleCategoryDropdown());
        setupCategoryOption(R.id.categoryConcertOption, R.string.category_concert);
        setupCategoryOption(R.id.categoryTheatreOption, R.string.category_theatre);
        setupCategoryOption(R.id.categoryMatchOption, R.string.category_match);
        updateCategoryOptionVisibility();
        updatePerformerFieldVisibility();
    }

    private void toggleCategoryDropdown() {
        View dropdown = findViewById(R.id.eventCategoryDropdown);
        boolean shouldOpen = dropdown.getVisibility() != View.VISIBLE;
        updateCategoryOptionVisibility();
        dropdown.setVisibility(shouldOpen ? View.VISIBLE : View.GONE);
    }

    private void setupCategoryOption(int optionId, int labelId) {
        TextView categoryInput = findViewById(R.id.eventCategoryInput);
        View dropdown = findViewById(R.id.eventCategoryDropdown);
        TextView option = findViewById(optionId);
        option.setOnClickListener(v -> {
            categoryInput.setText(labelId);
            updateCategoryOptionVisibility();
            updatePerformerFieldVisibility();
            dropdown.setVisibility(View.GONE);
        });
    }

    private void setupPerformerAutocomplete() {
        AutoCompleteTextView input = findViewById(R.id.eventPerformerInput);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, new ArrayList<>());
        input.setAdapter(adapter);
        input.setThreshold(0);
        input.setOnClickListener(v -> {
            if (adapter.getCount() > 0) input.showDropDown();
            else input.dismissDropDown();
        });
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && adapter.getCount() > 0) input.showDropDown();
            else input.dismissDropDown();
        });
        firestore.collection("performers").get()
                .addOnSuccessListener(snapshot -> {
                    List<String> names = new ArrayList<>();
                    for (com.google.firebase.firestore.DocumentSnapshot performer : snapshot.getDocuments()) {
                        String name = performer.getString("name");
                        if (name != null && !name.trim().isEmpty()) names.add(name.trim());
                    }
                    names.sort(String.CASE_INSENSITIVE_ORDER);
                    adapter.clear();
                    adapter.addAll(names);
                    adapter.notifyDataSetChanged();
                }).addOnFailureListener(error -> {
                    // Slobodan unos ostaje dostupan i kada predlozi nisu učitani.
                });
    }

    private void updatePerformerFieldVisibility() {
        View group = findViewById(R.id.eventPerformerGroup);
        if (group != null) {
            boolean concert = isConcertCategory(selectedCategoryText());
            group.setVisibility(concert ? View.VISIBLE : View.GONE);
            if (!concert) {
                AutoCompleteTextView input = findViewById(R.id.eventPerformerInput);
                if (input != null) {
                    input.dismissDropDown();
                    input.setText("", false);
                }
            }
        }
    }

    private boolean isConcertCategory(String category) {
        String normalized = category == null ? "" : category.trim().toLowerCase(Locale.ROOT);
        return normalized.equals(getString(R.string.category_concert).toLowerCase(Locale.ROOT))
                || normalized.equals("koncert")
                || normalized.equals("concert");
    }

    private void updateCategoryOptionVisibility() {
        String selected = selectedCategoryText();
        updateCategoryOption(R.id.categoryConcertOption, selected);
        updateCategoryOption(R.id.categoryTheatreOption, selected);
        updateCategoryOption(R.id.categoryMatchOption, selected);
    }

    private void updateCategoryOption(int optionId, String selected) {
        TextView option = findViewById(optionId);
        option.setVisibility(option.getText().toString().equals(selected) ? View.GONE : View.VISIBLE);
    }

    private void showCreateEventStep() {
        int[] stepIds = {
                R.id.createEventStepBasic,
                R.id.createEventStepVenue,
                R.id.createEventStepTickets,
                R.id.createEventStepReview
        };
        int[] labelIds = {
                R.string.create_event_step_basic,
                R.string.create_event_step_venue,
                R.string.create_event_step_tickets,
                R.string.create_event_step_review
        };

        for (int i = 0; i < stepIds.length; i++) {
            findViewById(stepIds[i]).setVisibility(i == createEventStep ? View.VISIBLE : View.GONE);
        }

        ((TextView) findViewById(R.id.createEventStepLabel)).setText(labelIds[createEventStep]);
        findViewById(R.id.createEventPrevious).setVisibility(createEventStep == 0 ? View.INVISIBLE : View.VISIBLE);
        TextView nextButton = findViewById(R.id.createEventNext);
        nextButton.setText(createEventStep == 3
                ? R.string.create_event_save_draft
                : R.string.create_event_next);
        nextButton.setCompoundDrawablePadding(dp(8));
        nextButton.setPadding(createEventStep == 3 ? dp(42) : 0, 0, createEventStep == 3 ? dp(24) : 0, 0);
        nextButton.setGravity(Gravity.CENTER);
        nextButton.setCompoundDrawablesWithIntrinsicBounds(
                createEventStep == 3 ? R.drawable.ic_save_draft : 0,
                0,
                0,
                0
        );
        updateCreateEventStepper();

        if (createEventStep == 2) {
            updateTicketStep();
        } else if (createEventStep == 3) {
            updateEventReview();
        }
    }

    private boolean validateCreateEventStep() {
        if (createEventStep == 0) {
            return hasText(R.id.eventTitleInput)
                    && hasText(R.id.eventDescriptionInput)
                    && (!isConcertCategory(selectedCategoryText())
                    || hasText(R.id.eventPerformerInput));
        }

        if (createEventStep == 1) {
            return hasText(R.id.eventDateInput)
                    && hasText(R.id.eventTimeInput)
                    && selectedVenue != null;
        }

        if (createEventStep == 2) {
            if (selectedVenue == null) {
                return false;
            }

            if (selectedVenue.isSeated()) {
                if (seatedZonePriceInputs.isEmpty()) return false;
                for (EditText input : seatedZonePriceInputs.values()) {
                    if (input.getText().toString().trim().isEmpty()) {
                        input.setError(getString(R.string.required_field_error));
                        return false;
                    }
                }
                return true;
            }

            return hasText(R.id.generalPriceInput) && hasText(R.id.standingCapacityInput);
        }

        return true;
    }

    private void updateCreateEventStepper() {
        int[] circleIds = {
                R.id.stepCircleBasic,
                R.id.stepCircleVenue,
                R.id.stepCircleTickets,
                R.id.stepCircleReview
        };
        int[] labelIds = {
                R.id.stepLabelBasic,
                R.id.stepLabelVenue,
                R.id.stepLabelTickets,
                R.id.stepLabelReview
        };

        for (int i = 0; i < circleIds.length; i++) {
            TextView circle = findViewById(circleIds[i]);
            TextView label = findViewById(labelIds[i]);
            boolean active = i == createEventStep;
            circle.setBackgroundResource(active
                    ? R.drawable.create_event_circle_active
                    : R.drawable.create_event_circle_inactive);
            circle.setTextColor(getColor(active ? R.color.white : R.color.evently_ink));
            label.setTextColor(getColor(active ? R.color.evently_purple : R.color.evently_muted));
            label.setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
        }
    }

    private boolean hasText(int inputId) {
        EditText input = findViewById(inputId);
        return input != null && !input.getText().toString().trim().isEmpty();
    }

    private void loadVenues(LinearLayout venueList, TextView selectedVenueInfo) {
        venueOptions.clear();
        firestore.collection("venues")
                .get()
                .addOnSuccessListener(snapshot -> {
                    for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                        String name = document.getString("name");
                        if (name == null || name.trim().isEmpty()) {
                            continue;
                        }

                        String type = document.getString("type");
                        String city = document.getString("city");
                        Long capacity = document.getLong("capacity");
                        venueOptions.add(new VenueOption(
                                document.getId(),
                                name,
                                type == null ? "standing" : type,
                                city == null ? "" : city,
                                capacity == null ? 0 : capacity
                        ));
                    }

                    if (venueOptions.isEmpty()) {
                        addDemoVenues();
                    }
                    renderVenueList("", venueList, selectedVenueInfo);
                })
                .addOnFailureListener(error -> {
                    addDemoVenues();
                    renderVenueList("", venueList, selectedVenueInfo);
                });
    }

    private void addDemoVenues() {
        venueOptions.clear();
        venueOptions.add(new VenueOption("sava-centar", "Sava Centar", "seated", "Beograd", 4000));
        venueOptions.add(new VenueOption("arena-open", "Open Air Arena", "standing", "Beograd", 12000));
        venueOptions.add(new VenueOption("mts-dvorana", "MTS Dvorana", "seated", "Beograd", 1600));
    }

    private void renderVenueList(String query, LinearLayout venueList, TextView selectedVenueInfo) {
        venueList.removeAllViews();
        String normalizedQuery = query == null ? "" : query.trim().toLowerCase();
        int rendered = 0;

        for (VenueOption venue : venueOptions) {
            if (!normalizedQuery.isEmpty()
                    && !venue.name.toLowerCase().contains(normalizedQuery)
                    && !venue.city.toLowerCase().contains(normalizedQuery)) {
                continue;
            }

            LinearLayout row = new LinearLayout(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(0, 0, 0, dp(10));
            row.setLayoutParams(params);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setBackgroundResource(venue == selectedVenue
                    ? R.drawable.admin_action_background
                    : R.drawable.venue_option_background);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));

            TextView name = new TextView(this);
            name.setText(venue.name);
            name.setTextColor(venue == selectedVenue
                    ? Color.WHITE : getColor(R.color.evently_ink));
            name.setTextSize(14);
            name.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView meta = new TextView(this);
            meta.setText(localizedVenueMeta(venue));
            meta.setTextColor(venue == selectedVenue
                    ? Color.WHITE : getColor(R.color.evently_muted));
            meta.setTextSize(12);
            meta.setPadding(0, dp(4), 0, 0);

            row.addView(name);
            row.addView(meta);
            row.setOnClickListener(v -> {
                selectedVenue = venue;
                selectedVenueInfo.setText(getString(R.string.venue_selected, localizedVenueDisplay(venue)));
                selectedVenueInfo.setTextColor(getColor(R.color.evently_ink));
                renderVenueList(query, venueList, selectedVenueInfo);
                updateTicketStep();
            });
            venueList.addView(row);
            rendered++;
        }

        if (rendered == 0) {
            TextView empty = new TextView(this);
            empty.setText(R.string.venue_no_results);
            empty.setTextColor(getColor(R.color.evently_muted));
            empty.setTextSize(13);
            empty.setPadding(0, dp(8), 0, dp(8));
            venueList.addView(empty);
        }
    }

    private void updateTicketStep() {
        TextView info = findViewById(R.id.ticketStepInfo);
        View standingGroup = findViewById(R.id.standingTicketGroup);
        View seatedGroup = findViewById(R.id.seatedTicketGroup);

        if (selectedVenue == null) {
            info.setText(R.string.ticket_select_venue_first);
            standingGroup.setVisibility(View.GONE);
            seatedGroup.setVisibility(View.GONE);
            return;
        }

        info.setText(selectedVenue.isSeated()
                ? R.string.ticket_info_seated : R.string.ticket_info_standing);
        standingGroup.setVisibility(selectedVenue.isSeated() ? View.GONE : View.VISIBLE);
        seatedGroup.setVisibility(selectedVenue.isSeated() ? View.VISIBLE : View.GONE);
        if (selectedVenue.isSeated()) {
            renderAdminSeatZonePriceInputs();
        }
    }

    private void renderAdminSeatZonePriceInputs() {
        LinearLayout group = findViewById(R.id.seatedTicketGroup);
        if (group == null || selectedVenue == null) return;
        Map<String, String> previous = new HashMap<>();
        for (Map.Entry<String, EditText> entry : seatedZonePriceInputs.entrySet()) {
            previous.put(entry.getKey(), entry.getValue().getText().toString());
        }
        group.removeAllViews();
        seatedZonePriceInputs.clear();
        adminSeatZones = buildSeatZones(selectedVenue.capacity);
        for (SeatZone zone : adminSeatZones) {
            EditText input = new EditText(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(54));
            params.setMargins(0, seatedZonePriceInputs.isEmpty() ? 0 : dp(12), 0, 0);
            input.setLayoutParams(params);
            input.setBackgroundResource(R.drawable.create_event_input_background);
            input.setHint(getString(R.string.seat_zone_price_hint,
                    localizedTicketName(zone.name), zone.startRow, zone.endRow));
            input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                    | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
            input.setPadding(dp(16), 0, dp(16), 0);
            input.setTextColor(getColor(R.color.evently_ink));
            input.setHintTextColor(getColor(R.color.evently_muted));
            input.setTextSize(14);
            input.setText(previous.get(zone.key));
            group.addView(input);
            seatedZonePriceInputs.put(zone.key, input);
        }
    }

    private void bindAdminZonePrices(Map<String, Object> prices) {
        for (SeatZone zone : adminSeatZones) {
            EditText input = seatedZonePriceInputs.get(zone.key);
            if (input == null) continue;
            Object value = prices.get(zone.key);
            if (value == null && "vip".equals(zone.key)) value = prices.get("VIP");
            if (value == null && "parter".equals(zone.key)) value = prices.get("Parter");
            if (value == null && "balcony".equals(zone.key)) value = prices.get("Balkon");
            input.setText(cleanValue(value));
        }
    }

    private void updateEventReview() {
        TextView summary = findViewById(R.id.eventReviewSummary);
        String tickets = selectedVenue != null && selectedVenue.isSeated()
                ? adminSeatZonePriceSummary()
                : getString(R.string.review_regular, textOf(R.id.generalPriceInput),
                textOf(R.id.standingCapacityInput));

        String review = getString(R.string.review_summary,
                textOf(R.id.eventTitleInput),
                localizedCategory(selectedCategoryText()),
                textOf(R.id.eventDateInput),
                textOf(R.id.eventTimeInput),
                selectedVenue == null ? "" : localizedVenueDisplay(selectedVenue),
                tickets);
        if (isConcertCategory(selectedCategoryText())) {
            review += "\n" + getString(R.string.event_performer_value,
                    textOf(R.id.eventPerformerInput));
        }
        summary.setText(review);
    }

    private String adminSeatZonePriceSummary() {
        StringBuilder summary = new StringBuilder();
        for (SeatZone zone : adminSeatZones) {
            EditText input = seatedZonePriceInputs.get(zone.key);
            if (summary.length() > 0) summary.append("\n");
            summary.append(getString(R.string.review_zone,
                    localizedTicketName(zone.name), zone.startRow, zone.endRow,
                    input == null ? "" : input.getText().toString().trim()));
        }
        return summary.toString();
    }

    private String textOf(int inputId) {
        EditText input = findViewById(inputId);
        return input == null ? "" : input.getText().toString().trim();
    }

    private String selectedCategoryText() {
        TextView categoryInput = findViewById(R.id.eventCategoryInput);
        return categoryInput == null ? "" : categoryInput.getText().toString().trim();
    }

    private void saveDraftEvent() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || selectedVenue == null) {
            Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_SHORT).show();
            return;
        }

        Map<String, Object> event = new HashMap<>();
        event.put("title", textOf(R.id.eventTitleInput));
        event.put("category", selectedCategoryText());
        String performer = textOf(R.id.eventPerformerInput);
        if (isConcertCategory(selectedCategoryText())) {
            event.put("performer", performer);
            ensurePerformerExists(performer);
        } else if (editingEventId != null) {
            event.put("performer", FieldValue.delete());
        }
        event.put("description", textOf(R.id.eventDescriptionInput));
        event.put("date", textOf(R.id.eventDateInput));
        event.put("time", textOf(R.id.eventTimeInput));
        event.put("status", "draft");
        event.put("venueId", selectedVenue.id);
        event.put("venueName", selectedVenue.name);
        event.put("venueType", selectedVenue.type);
        event.put("venueCity", selectedVenue.city);
        event.put("venueCapacity", selectedVenue.capacity);
        if (selectedEventImageUri != null) {
            event.put("imageUri", selectedEventImageUri.toString());
        }
        event.put("createdBy", user.getUid());
        event.put("updatedAt", FieldValue.serverTimestamp());

        Map<String, Object> tickets = new HashMap<>();
        if (selectedVenue.isSeated()) {
            Map<String, Object> zonePrices = new HashMap<>();
            List<Map<String, Object>> zoneDefinitions = new ArrayList<>();
            for (SeatZone zone : adminSeatZones) {
                EditText input = seatedZonePriceInputs.get(zone.key);
                zonePrices.put(zone.key, input == null ? "" : input.getText().toString().trim());
                Map<String, Object> definition = new HashMap<>();
                definition.put("key", zone.key);
                definition.put("name", zone.name);
                definition.put("startRow", zone.startRow);
                definition.put("endRow", zone.endRow);
                zoneDefinitions.add(definition);
            }
            tickets.put("mode", "seated");
            tickets.put("zonePrices", zonePrices);
            tickets.put("zoneDefinitions", zoneDefinitions);
        } else {
            tickets.put("mode", "standing");
            tickets.put("price", textOf(R.id.generalPriceInput));
            tickets.put("capacity", textOf(R.id.standingCapacityInput));
        }
        event.put("tickets", tickets);

        if (editingEventId == null) {
            event.put("saleStatus", "not_scheduled");
            event.put("createdAt", FieldValue.serverTimestamp());
            firestore.collection("events")
                    .add(event)
                    .addOnSuccessListener(documentReference -> {
                        Toast.makeText(this, R.string.event_saved_draft, Toast.LENGTH_LONG).show();
                        showAdminEventsScreen("draft");
                    })
                    .addOnFailureListener(this::showFriendlyError);
        } else {
            firestore.collection("events").document(editingEventId)
                    .update(event)
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this, R.string.event_saved_draft, Toast.LENGTH_LONG).show();
                        showAdminEventDetailsScreen(editingEventId);
                    })
                    .addOnFailureListener(this::showFriendlyError);
        }
    }

    private void showUserEventsScreen(String selectedCategory) {
        userEventsSelectedCategory = selectedCategory;
        setContentView(R.layout.activity_user_events);
        applySystemBarPadding(findViewById(R.id.userEventsRoot));

        EditText searchInput = findViewById(R.id.userEventsSearchInput);
        searchInput.setText(userEventsSearchTerm);
        searchInput.setSelection(searchInput.length());
        searchInput.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                userEventsSearchTerm = editable.toString();
                loadUserEvents();
            }
        });
        EditText dateFilter = findViewById(R.id.userEventsDateFilter);
        dateFilter.setText(userEventsDateFilter);
        dateFilter.setOnClickListener(v -> showCalendarFilterDialog(dateFilter, false));

        setupUserEventFilter(R.id.userFilterAll, "all");
        setupUserEventFilter(R.id.userFilterConcert, "koncert");
        setupUserEventFilter(R.id.userFilterTheatre, "predstava");
        setupUserEventFilter(R.id.userFilterMatch, "utakmica");
        scrollToSelectedUserEventFilter();
        findViewById(R.id.navUserEventsHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.navUserEventsTickets).setOnClickListener(v -> showUserTicketsScreen());
        findViewById(R.id.navUserEventsFavorites).setOnClickListener(v -> showUserFavoritesScreen());
        findViewById(R.id.navUserEventsProfile).setOnClickListener(v -> showProfileScreen());
        loadFavoriteEventIds(this::loadUserEvents);
    }

    private void setupUserEventFilter(int chipId, String category) {
        TextView chip = findViewById(chipId);
        boolean selected = category.equals(userEventsSelectedCategory);
        chip.setBackgroundResource(selected ? R.drawable.admin_events_filter_selected : R.drawable.admin_events_filter_unselected);
        chip.setTextColor(getColor(selected ? R.color.white : R.color.evently_ink));
        chip.setOnClickListener(v -> showUserEventsScreen(category));
    }

    private void scrollToSelectedUserEventFilter() {
        HorizontalScrollView filterScroll = findViewById(R.id.userEventsFilterScroll);
        int selectedChipId;
        switch (userEventsSelectedCategory) {
            case "koncert":
                selectedChipId = R.id.userFilterConcert;
                break;
            case "predstava":
                selectedChipId = R.id.userFilterTheatre;
                break;
            case "utakmica":
                selectedChipId = R.id.userFilterMatch;
                break;
            default:
                selectedChipId = R.id.userFilterAll;
                break;
        }
        View selectedChip = findViewById(selectedChipId);
        filterScroll.post(() -> {
            int viewportWidth = filterScroll.getWidth()
                    - filterScroll.getPaddingLeft()
                    - filterScroll.getPaddingRight();
            int targetX = Math.max(0,
                    selectedChip.getLeft() - (viewportWidth - selectedChip.getWidth()) / 2);
            filterScroll.scrollTo(targetX, 0);
        });
    }

    private void loadUserEvents() {
        LinearLayout list = findViewById(R.id.userEventsList);
        if (list == null) {
            return;
        }
        list.removeAllViews();
        firestore.collection("events").get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.userEventsList) != list) {
                        return;
                    }
                    int count = 0;
                    List<com.google.firebase.firestore.DocumentSnapshot> documents =
                            sortedEventDocuments(snapshot.getDocuments());
                    for (com.google.firebase.firestore.DocumentSnapshot document : documents) {
                        String status = safeString(document.getString("status"), "draft");
                        String date = safeString(document.getString("date"), "");
                        String time = safeString(document.getString("time"), "");
                        if (!"published".equals(status) || !isTicketSaleOpen(document)
                                || isEventCompleted(date, time)) {
                            continue;
                        }
                        String title = safeString(document.getString("title"), "Događaj bez naziva");
                        String category = safeString(document.getString("category"), "Bez kategorije");
                        String venue = safeString(document.getString("venueName"), "Lokacija nije dodata");
                        if (!"all".equals(userEventsSelectedCategory)
                                && !userEventsSelectedCategory.equalsIgnoreCase(category)) {
                            continue;
                        }
                        if (!matchesUserEventSearch(title, category, venue)) {
                            continue;
                        }
                        if (!matchesDateFilter(date, time, userEventsDateFilter)) {
                            continue;
                        }
                        addUserEventRow(list, document.getId(), title, category, date, time, venue,
                                document.getString("performer"), document.getString("imageUri"), false);
                        count++;
                    }
                    if (count == 0) {
                        addUserEventsEmptyState(list);
                    }
                    scheduleNextSaleRefresh(snapshot.getDocuments(),
                            this::loadUserEvents, R.id.userEventsList);
                })
                .addOnFailureListener(error -> {
                    addUserEventsEmptyState(list);
                    showFriendlyError(error);
                });
    }

    private boolean matchesUserEventSearch(String title, String category, String venue) {
        String term = userEventsSearchTerm == null ? "" : userEventsSearchTerm.trim().toLowerCase(Locale.ROOT);
        return term.isEmpty()
                || title.toLowerCase(Locale.ROOT).contains(term)
                || category.toLowerCase(Locale.ROOT).contains(term)
                || venue.toLowerCase(Locale.ROOT).contains(term);
    }

    private void addUserEventsEmptyState(LinearLayout list) {
        list.removeAllViews();
        TextView empty = new TextView(this);
        empty.setText(R.string.user_events_empty);
        empty.setBackgroundResource(R.drawable.admin_event_card_background);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(20), dp(34), dp(20), dp(34));
        empty.setTextColor(getColor(R.color.evently_muted));
        empty.setTextSize(15);
        list.addView(empty);
    }

    private void loadFavoriteEventIds(Runnable onComplete) {
        favoriteEventIds.clear();
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            onComplete.run();
            return;
        }
        firestore.collection("favorites").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                        String eventId = document.getString("eventId");
                        if (eventId != null) favoriteEventIds.add(eventId);
                    }
                    onComplete.run();
                })
                .addOnFailureListener(error -> onComplete.run());
    }

    private void bindFavoriteIcon(ImageView icon, String eventId) {
        boolean favorite = favoriteEventIds.contains(eventId);
        icon.setImageResource(favorite ? R.drawable.ic_heart_filled : R.drawable.ic_heart);
        icon.setContentDescription(getString(favorite
                ? R.string.favorite_remove : R.string.favorite_add));
    }

    private void toggleFavorite(String eventId, ImageView icon, boolean favoritesPage) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        String documentId = user.getUid() + "_" + eventId;
        if (favoriteEventIds.contains(eventId)) {
            firestore.collection("favorites").document(documentId).delete()
                    .addOnSuccessListener(unused -> {
                        favoriteEventIds.remove(eventId);
                        if (favoritesPage) showUserFavoritesScreen();
                        else bindFavoriteIcon(icon, eventId);
                    })
                    .addOnFailureListener(this::showFriendlyError);
        } else {
            Map<String, Object> favorite = new HashMap<>();
            favorite.put("userId", user.getUid());
            favorite.put("eventId", eventId);
            favorite.put("createdAt", FieldValue.serverTimestamp());
            firestore.collection("favorites").document(documentId).set(favorite)
                    .addOnSuccessListener(unused -> {
                        favoriteEventIds.add(eventId);
                        bindFavoriteIcon(icon, eventId);
                    })
                    .addOnFailureListener(this::showFriendlyError);
        }
    }

    private void showUserFavoritesScreen() {
        setContentView(R.layout.activity_user_favorites);
        applySystemBarPadding(findViewById(R.id.userFavoritesRoot));
        findViewById(R.id.navFavoritesHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.navFavoritesEvents).setOnClickListener(v -> showUserEventsScreen("all"));
        findViewById(R.id.navFavoritesTickets).setOnClickListener(v -> showUserTicketsScreen());
        findViewById(R.id.navFavoritesProfile).setOnClickListener(v -> showProfileScreen());
        loadFavoriteEventIds(this::loadFavoriteEvents);
    }

    private void loadFavoriteEvents() {
        LinearLayout list = findViewById(R.id.userFavoritesList);
        list.removeAllViews();
        if (favoriteEventIds.isEmpty()) {
            addFavoritesEmptyState(list);
            return;
        }
        firestore.collection("events").get().addOnSuccessListener(snapshot -> {
            int count = 0;
            for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                if (!favoriteEventIds.contains(document.getId())) continue;
                String date = safeString(document.getString("date"), "");
                String time = safeString(document.getString("time"), "");
                if (!"published".equals(safeString(document.getString("status"), "draft"))
                        || !isTicketSaleOpen(document)
                        || isEventCompleted(date, time)) continue;
                addUserEventRow(list, document.getId(),
                        safeString(document.getString("title"), "Događaj"),
                        safeString(document.getString("category"), "Bez kategorije"),
                        date, time,
                        safeString(document.getString("venueName"), "Lokacija nije dodata"),
                        document.getString("performer"), document.getString("imageUri"), true);
                count++;
            }
            if (count == 0) addFavoritesEmptyState(list);
            scheduleNextSaleRefresh(snapshot.getDocuments(),
                    this::loadFavoriteEvents, R.id.userFavoritesList);
        }).addOnFailureListener(this::showFriendlyError);
    }

    private void addFavoritesEmptyState(LinearLayout list) {
        TextView empty = userEventText(getString(R.string.favorites_empty), 15,
                R.color.evently_muted, false);
        empty.setBackgroundResource(R.drawable.admin_event_card_background);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(20), dp(34), dp(20), dp(34));
        list.addView(empty);
    }

    private void addUserEventRow(LinearLayout list, String eventId, String title, String category,
                                 String date, String time, String venue, String performer, String imageUri,
                                 boolean favoritesPage) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(14));
        card.setLayoutParams(params);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(12), dp(12), dp(14), dp(12));
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> showUserEventDetailsScreen(eventId));

        ImageView image = new ImageView(this);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(dp(104), dp(116));
        imageParams.setMargins(0, 0, dp(14), 0);
        image.setLayoutParams(imageParams);
        image.setBackgroundResource(R.drawable.admin_event_thumbnail_background);
        image.setClipToOutline(true);
        bindEventImage(image, imageUri, dp(14));

        LinearLayout content = new LinearLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView titleView = userEventText(title, 18, R.color.evently_ink, true);
        titleView.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        ImageView favorite = new ImageView(this);
        favorite.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
        favorite.setPadding(dp(7), dp(7), dp(7), dp(7));
        bindFavoriteIcon(favorite, eventId);
        favorite.setOnClickListener(v -> toggleFavorite(eventId, favorite, favoritesPage));
        titleRow.addView(titleView);
        titleRow.addView(favorite);
        TextView categoryView = userEventText(localizedCategory(category), 13, R.color.evently_purple, true);
        categoryView.setPadding(0, dp(7), 0, 0);
        TextView performerView = null;
        if (performer != null && !performer.trim().isEmpty()) {
            performerView = userEventText(performer, 13, R.color.evently_ink, true);
            performerView.setPadding(0, dp(5), 0, 0);
        }
        TextView dateView = userEventText(date + (time.isEmpty() ? "" : " • " + time), 13, R.color.evently_muted, false);
        dateView.setPadding(0, dp(7), 0, 0);
        TextView venueView = userEventText(venue, 13, R.color.evently_muted, false);
        venueView.setPadding(0, dp(5), 0, 0);
        venueView.setSingleLine(true);
        venueView.setEllipsize(TextUtils.TruncateAt.END);
        content.addView(titleRow);
        content.addView(categoryView);
        if (performerView != null) content.addView(performerView);
        content.addView(dateView);
        content.addView(venueView);
        card.addView(image);
        card.addView(content);
        list.addView(card);
    }

    private TextView userEventText(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(color));
        if (bold) {
            view.setTypeface(null, android.graphics.Typeface.BOLD);
        }
        return view;
    }

    private void showUserEventDetailsScreen(String eventId) {
        setContentView(R.layout.activity_user_event_details);
        applySystemBarPadding(findViewById(R.id.userEventDetailsRoot));
        findViewById(R.id.userDetailsBack).setOnClickListener(v -> showUserEventsScreen(userEventsSelectedCategory));
        findViewById(R.id.navUserDetailsHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.navUserDetailsEvents).setOnClickListener(v -> showUserEventsScreen(userEventsSelectedCategory));
        findViewById(R.id.navUserDetailsTickets).setOnClickListener(v -> showUserTicketsScreen());
        findViewById(R.id.navUserDetailsFavorites).setOnClickListener(v -> showUserFavoritesScreen());
        findViewById(R.id.navUserDetailsProfile).setOnClickListener(v -> showProfileScreen());

        firestore.collection("events").document(eventId).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()
                            || !"published".equals(safeString(document.getString("status"), "draft"))
                            || !isTicketSaleOpen(document)
                            || isEventCompleted(document.getString("date"), document.getString("time"))) {
                        showUserEventsScreen(userEventsSelectedCategory);
                        return;
                    }
                    bindEventImage(findViewById(R.id.userDetailsHero), document.getString("imageUri"), dp(42));
                    ((TextView) findViewById(R.id.userDetailsTitle)).setText(safeString(document.getString("title"), "Događaj"));
                    String performer = document.getString("performer");
                    TextView performerView = findViewById(R.id.userDetailsPerformer);
                    if (performer != null && !performer.trim().isEmpty()) {
                        performerView.setText(getString(R.string.event_performer_value, performer));
                        performerView.setVisibility(View.VISIBLE);
                    }
                    ((TextView) findViewById(R.id.userDetailsCategory)).setText(
                            localizedCategory(safeString(document.getString("category"), "")));
                    String date = safeString(document.getString("date"), "Datum nije dodat");
                    String time = safeString(document.getString("time"), "");
                    ((TextView) findViewById(R.id.userDetailsDate)).setText(
                            getString(R.string.event_date_value,
                                    date + (time.isEmpty() ? "" : ", " + time)));
                    String venue = safeString(document.getString("venueName"), "Lokacija nije dodata");
                    String city = safeString(document.getString("venueCity"), "");
                    ((TextView) findViewById(R.id.userDetailsVenue)).setText(
                            getString(R.string.event_location_value,
                                    venue + (city.isEmpty() ? "" : ", " + city)));
                    ((TextView) findViewById(R.id.userDetailsDescription)).setText(
                            safeString(document.getString("description"), "Opis događaja nije dodat."));
                    Object ticketsObject = document.get("tickets");
                    renderUserTicketPrices(ticketsObject);
                    setupUserBuyTicketsAction(
                            eventId,
                            safeString(document.getString("title"), "Događaj"),
                            date,
                            time,
                            venue,
                            ticketsObject,
                            readInteger(document.get("soldTickets")),
                            readInteger(document.get("venueCapacity")),
                            document.get("occupiedSeats")
                    );
                    loadOwnedTicketsForEvent(eventId);
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    @SuppressWarnings("unchecked")
    private void setupUserBuyTicketsAction(String eventId, String title, String date, String time,
                                           String venue, Object ticketsObject, int sold, int venueCapacity,
                                           Object occupiedSeatsObject) {
        View buyButton = findViewById(R.id.userBuyTicketsButton);
        if (!(ticketsObject instanceof Map)) {
            buyButton.setOnClickListener(v ->
                    Toast.makeText(this, R.string.user_event_buy_coming_soon, Toast.LENGTH_SHORT).show());
            return;
        }
        Map<String, Object> tickets = (Map<String, Object>) ticketsObject;
        String mode = safeString(String.valueOf(tickets.get("mode")), "");
        if ("standing".equals(mode)) {
            double price = parseTicketPrice(tickets.get("price"));
            int ticketCapacity = readInteger(tickets.get("capacity"));
            int capacity = ticketCapacity > 0 ? ticketCapacity : venueCapacity;
            int available = capacity > 0 ? Math.max(0, capacity - Math.max(0, sold)) : 9999;
            buyButton.setOnClickListener(v -> showStandingTicketPurchaseScreen(
                    eventId, title, date, time, venue, price, available));
        } else if ("seated".equals(mode) && tickets.get("zonePrices") instanceof Map) {
            Map<String, Object> zonePrices = (Map<String, Object>) tickets.get("zonePrices");
            List<SeatZone> seatZones = buildSeatZones(Math.max(1, venueCapacity));
            for (SeatZone zone : seatZones) {
                Object value = zonePrices.get(zone.key);
                if (value == null && zone.key.startsWith("zone_")) value = zonePrices.get("parter");
                if (value == null && "vip".equals(zone.key)) value = zonePrices.get("VIP");
                if (value == null && "parter".equals(zone.key)) value = zonePrices.get("Parter");
                if (value == null && "balcony".equals(zone.key)) value = zonePrices.get("Balkon");
                zone.price = parseTicketPrice(value);
            }
            Set<Integer> occupiedSeats = parseOccupiedSeats(occupiedSeatsObject);
            buyButton.setOnClickListener(v -> showSeatSelectionScreen(
                    eventId, title, date, time, venue, Math.max(1, venueCapacity),
                    seatZones, occupiedSeats, new java.util.HashSet<>()));
        } else {
            buyButton.setOnClickListener(v ->
                    Toast.makeText(this, R.string.user_event_buy_coming_soon, Toast.LENGTH_SHORT).show());
        }
    }

    private Set<Integer> parseOccupiedSeats(Object occupiedSeatsObject) {
        Set<Integer> occupied = new java.util.HashSet<>();
        if (!(occupiedSeatsObject instanceof List)) {
            return occupied;
        }
        for (Object value : (List<?>) occupiedSeatsObject) {
            if (value instanceof Number) {
                occupied.add(((Number) value).intValue());
                continue;
            }
            String label = String.valueOf(value);
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("R(\\d+)-S(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                    .matcher(label);
            if (matcher.matches()) {
                int row = Integer.parseInt(matcher.group(1));
                int seat = Integer.parseInt(matcher.group(2));
                occupied.add((row - 1) * 16 + seat - 1);
            }
        }
        return occupied;
    }

    private void showSeatSelectionScreen(String eventId, String title, String date, String time,
                                         String venue, int capacity,
                                         List<SeatZone> seatZones, Set<Integer> occupiedSeats,
                                         Set<Integer> initialSelection) {
        setContentView(R.layout.activity_seat_selection);
        applySystemBarPadding(findViewById(R.id.seatSelectionRoot));
        findViewById(R.id.seatSelectionBack).setOnClickListener(v -> {
            View detail = findViewById(R.id.seatDetailContainer);
            if (detail.getVisibility() == View.VISIBLE) {
                detail.setVisibility(View.GONE);
                findViewById(R.id.venueOverviewContainer).setVisibility(View.VISIBLE);
                ((android.widget.ScrollView) findViewById(R.id.seatSelectionRoot)).scrollTo(0, 0);
            } else {
                showUserEventDetailsScreen(eventId);
            }
        });
        ((TextView) findViewById(R.id.seatSelectionEventTitle)).setText(title);
        SeatMapView seatMap = findViewById(R.id.seatMap);
        Set<Integer> currentSelection = new java.util.HashSet<>();
        seatMap.configure(capacity, occupiedSeats,
                selectedSeats -> {
                    currentSelection.clear();
                    currentSelection.addAll(selectedSeats);
                    renderSelectedSeats(seatMap, selectedSeats, seatZones);
                });
        seatMap.setSelectedSeats(initialSelection);
        VenueOverviewView overviewMap = findViewById(R.id.venueOverviewMap);
        List<String> zoneNames = new ArrayList<>();
        for (SeatZone zone : seatZones) zoneNames.add(zone.name);
        overviewMap.configure(zoneNames, (zoneIndex, sectionIndex) -> {
            SeatZone zone = seatZones.get(zoneIndex);
            seatMap.showRows(zone.startRow, zone.endRow);
            seatMap.showColumns(sectionIndex);
            findViewById(R.id.venueOverviewContainer).setVisibility(View.GONE);
            findViewById(R.id.seatDetailContainer).setVisibility(View.VISIBLE);
            ((TextView) findViewById(R.id.seatZoneHeading)).setText(
                    getString(R.string.seat_section_heading, zone.name,
                            String.valueOf((char) ('A' + sectionIndex))));
            findViewById(R.id.seatDetailContainer).post(() ->
                    ((android.widget.ScrollView) findViewById(R.id.seatSelectionRoot))
                            .scrollTo(0, 0));
        });
        renderSelectedSeats(seatMap, currentSelection, seatZones);
        findViewById(R.id.seatSelectionContinue).setOnClickListener(v -> {
            if (!currentSelection.isEmpty()) {
                showSeatedPaymentScreen(eventId, title, date, time, venue,
                        capacity, seatZones, occupiedSeats, currentSelection);
            }
        });
    }

    private void renderSelectedSeats(SeatMapView seatMap, Set<Integer> selectedSeats,
                                     List<SeatZone> seatZones) {
        LinearLayout list = findViewById(R.id.selectedSeatsList);
        list.removeAllViews();
        TextView continueButton = findViewById(R.id.seatSelectionContinue);
        View totalRow = findViewById(R.id.seatSelectionTotalRow);
        boolean hasSelection = !selectedSeats.isEmpty();
        continueButton.setEnabled(hasSelection);
        continueButton.setAlpha(hasSelection ? 1f : 0.55f);
        totalRow.setVisibility(hasSelection ? View.VISIBLE : View.GONE);

        if (!hasSelection) {
            TextView empty = userEventText(getString(R.string.seat_selected_empty), 14,
                    R.color.evently_muted, false);
            empty.setBackgroundResource(R.drawable.admin_event_card_background);
            empty.setPadding(dp(16), dp(18), dp(16), dp(18));
            list.addView(empty);
            return;
        }

        List<Integer> sortedSeats = new ArrayList<>(selectedSeats);
        sortedSeats.sort(Integer::compareTo);
        double total = 0;
        for (int seatIndex : sortedSeats) {
            int rowNumber = seatMap.rowForSeat(seatIndex);
            SeatZone zone = seatZoneForRow(seatZones, rowNumber);
            total += zone.price;
            addSelectedSeatRow(
                    list,
                    getString(R.string.seat_row_number,
                            rowNumber, seatMap.numberInRow(seatIndex)),
                    zone.name + " " + seatSectionLabel(seatMap.numberInRow(seatIndex)),
                    zone.price
            );
        }
        ((TextView) findViewById(R.id.seatSelectionTotal)).setText(formatRsd(total));
    }

    private void addSelectedSeatRow(LinearLayout list, String seatLabel, String zoneLabel, double price) {
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(params);
        row.setBackgroundResource(R.drawable.admin_event_card_background);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(13), dp(16), dp(13));
        LinearLayout labelColumn = new LinearLayout(this);
        labelColumn.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        labelColumn.setOrientation(LinearLayout.VERTICAL);
        TextView seat = userEventText(seatLabel, 14, R.color.evently_ink, true);
        TextView zone = userEventText(zoneLabel, 12, R.color.evently_muted, false);
        zone.setPadding(0, dp(3), 0, 0);
        labelColumn.addView(seat);
        labelColumn.addView(zone);
        TextView priceView = userEventText(formatRsd(price), 15, R.color.evently_purple, true);
        row.addView(labelColumn);
        row.addView(priceView);
        list.addView(row);
    }

    private SeatZone seatZoneForRow(List<SeatZone> zones, int row) {
        for (SeatZone zone : zones) {
            if (zone.containsRow(row)) return zone;
        }
        return zones.get(zones.size() - 1);
    }

    private String seatSectionLabel(int seatNumber) {
        if (seatNumber <= 5) return "A";
        if (seatNumber <= 11) return "B";
        return "C";
    }

    private void showStandingTicketPurchaseScreen(String eventId, String title, String date, String time,
                                                  String venue, double unitPrice, int available) {
        setContentView(R.layout.activity_user_ticket_purchase);
        applySystemBarPadding(findViewById(R.id.ticketPurchaseRoot));

        findViewById(R.id.ticketPurchaseBack).setOnClickListener(v -> showUserEventDetailsScreen(eventId));
        ((TextView) findViewById(R.id.ticketPurchaseEventTitle)).setText(title);
        ((TextView) findViewById(R.id.ticketPurchaseEventMeta)).setText(
                date + (time.isEmpty() ? "" : " • " + time) + "\n" + venue);
        ((TextView) findViewById(R.id.ticketPurchaseUnitPrice)).setText(formatRsd(unitPrice));

        EditText quantityInput = findViewById(R.id.ticketPurchaseQuantity);
        TextView continueButton = findViewById(R.id.ticketPurchaseContinue);
        continueButton.setOnClickListener(v -> {
            int quantity = readInteger(quantityInput.getText().toString());
            if (quantity >= 1 && quantity <= available) {
                showPaymentScreen(eventId, title, date, time, venue, unitPrice, quantity, available);
            }
        });

        if (available <= 0) {
            quantityInput.setEnabled(false);
            TextView error = findViewById(R.id.ticketPurchaseQuantityError);
            error.setText(R.string.ticket_purchase_sold_out);
            error.setVisibility(View.VISIBLE);
        }

        quantityInput.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                updateStandingTicketSummary(title, unitPrice, available, editable.toString());
            }
        });
    }

    private void updateStandingTicketSummary(String title, double unitPrice, int available, String quantityText) {
        LinearLayout summary = findViewById(R.id.ticketPurchaseSummaryCard);
        TextView error = findViewById(R.id.ticketPurchaseQuantityError);
        TextView continueButton = findViewById(R.id.ticketPurchaseContinue);
        int quantity = readInteger(quantityText);
        boolean valid = quantity >= 1 && quantity <= available;

        error.setVisibility(!quantityText.isEmpty() && !valid ? View.VISIBLE : View.GONE);
        if (!quantityText.isEmpty() && !valid) {
            error.setText(getString(R.string.ticket_purchase_quantity_error, Math.max(0, available)));
        }
        summary.setVisibility(valid ? View.VISIBLE : View.GONE);
        continueButton.setEnabled(valid);
        continueButton.setAlpha(valid ? 1f : 0.55f);
        if (!valid) {
            return;
        }

        ((TextView) findViewById(R.id.ticketPurchaseLineName)).setText(quantity + " × " + title);
        ((TextView) findViewById(R.id.ticketPurchaseLinePrice)).setText(
                quantity + " × " + formatRsd(unitPrice));
        ((TextView) findViewById(R.id.ticketPurchaseTotal)).setText(formatRsd(unitPrice * quantity));
    }

    private double parseTicketPrice(Object value) {
        String price = cleanValue(value)
                .replace("RSD", "")
                .replace("rsd", "")
                .replace(" ", "")
                .trim();
        if (price.isEmpty()) {
            return 0;
        }
        if (price.contains(",")) {
            price = price.replace(".", "").replace(",", ".");
        }
        try {
            return Double.parseDouble(price);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private String formatRsd(double amount) {
        NumberFormat format = NumberFormat.getNumberInstance(new Locale("sr", "RS"));
        format.setMinimumFractionDigits(amount % 1 == 0 ? 0 : 2);
        format.setMaximumFractionDigits(2);
        return format.format(amount) + " RSD";
    }

    private void showPaymentScreen(String eventId, String title, String date, String time, String venue,
                                   double unitPrice, int quantity, int available) {
        setContentView(R.layout.activity_payment);
        applySystemBarPadding(findViewById(R.id.paymentRoot));
        findViewById(R.id.paymentBack).setOnClickListener(v ->
                showStandingTicketPurchaseScreen(eventId, title, date, time, venue, unitPrice, available));
        ((TextView) findViewById(R.id.paymentEventTitle)).setText(title);
        ((TextView) findViewById(R.id.paymentOrderSummary)).setText(
                quantity + " × " + formatRsd(unitPrice));
        ((TextView) findViewById(R.id.paymentTotal)).setText(formatRsd(unitPrice * quantity));
        setupExpiryDateFormatting();
        setupSavedPaymentMethodSelector();

        TextView buyButton = findViewById(R.id.paymentBuyButton);
        buyButton.setOnClickListener(v -> {
            if (!validatePaymentForm()) {
                return;
            }
            buyButton.setEnabled(false);
            buyButton.setAlpha(0.65f);
            buyButton.setText(R.string.payment_processing);
            completeTicketPurchase(eventId, title, date, time, venue, unitPrice, quantity);
        });
    }

    private void showSeatedPaymentScreen(String eventId, String title, String date, String time,
                                         String venue, int capacity, List<SeatZone> seatZones,
                                         Set<Integer> occupiedSeats, Set<Integer> selectedSeats) {
        setContentView(R.layout.activity_payment);
        applySystemBarPadding(findViewById(R.id.paymentRoot));
        Set<Integer> selectionCopy = new java.util.HashSet<>(selectedSeats);
        findViewById(R.id.paymentBack).setOnClickListener(v ->
                showSeatSelectionScreen(eventId, title, date, time, venue, capacity,
                        seatZones, occupiedSeats, selectionCopy));

        List<Integer> sortedSeats = new ArrayList<>(selectionCopy);
        sortedSeats.sort(Integer::compareTo);
        double total = 0;
        StringBuilder seatSummary = new StringBuilder();
        for (int seatIndex : sortedSeats) {
            int row = seatIndex / 16 + 1;
            int number = seatIndex % 16 + 1;
            SeatZone zone = seatZoneForRow(seatZones, row);
            total += zone.price;
            if (seatSummary.length() > 0) seatSummary.append("\n");
            seatSummary.append(getString(R.string.seat_row_number, row, number))
                    .append(" • ").append(zone.name).append(" ")
                    .append(seatSectionLabel(number));
        }
        final double orderTotal = total;
        ((TextView) findViewById(R.id.paymentEventTitle)).setText(title);
        ((TextView) findViewById(R.id.paymentOrderSummary)).setText(
                getString(R.string.my_tickets_quantity, sortedSeats.size())
                        + "\n" + getString(R.string.payment_selected_seats)
                        + "\n" + seatSummary);
        ((TextView) findViewById(R.id.paymentTotal)).setText(formatRsd(orderTotal));
        setupExpiryDateFormatting();
        setupSavedPaymentMethodSelector();

        TextView buyButton = findViewById(R.id.paymentBuyButton);
        buyButton.setOnClickListener(v -> {
            if (!validatePaymentForm()) return;
            buyButton.setEnabled(false);
            buyButton.setAlpha(0.65f);
            buyButton.setText(R.string.payment_processing);
            completeSeatedTicketPurchase(eventId, title, date, time, venue,
                    seatZones, sortedSeats, orderTotal);
        });
    }

    @SuppressWarnings("unchecked")
    private void completeSeatedTicketPurchase(String eventId, String title, String date, String time,
                                              String venue, List<SeatZone> seatZones,
                                              List<Integer> selectedSeats, double totalPrice) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            handlePaymentFailure();
            return;
        }
        com.google.firebase.firestore.DocumentReference eventRef =
                firestore.collection("events").document(eventId);
        com.google.firebase.firestore.DocumentReference ticketRef =
                firestore.collection("tickets").document();
        List<String> seatLabels = new ArrayList<>();
        List<String> seatDescriptions = new ArrayList<>();
        for (int seatIndex : selectedSeats) {
            int row = seatIndex / 16 + 1;
            int number = seatIndex % 16 + 1;
            seatLabels.add("R" + row + "-S" + number);
            seatDescriptions.add(getString(R.string.seat_row_number, row, number));
        }

        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            if (!event.exists() || !"published".equals(event.getString("status"))
                    || isEventCompleted(event.getString("date"), event.getString("time"))) {
                throw new FirebaseFirestoreException("Događaj više nije dostupan.",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            if (!isTicketSaleOpen(event)) {
                throw new FirebaseFirestoreException(getString(R.string.ticket_sale_not_active),
                        FirebaseFirestoreException.Code.ABORTED);
            }
            Map<String, Object> tickets = (Map<String, Object>) event.get("tickets");
            if (tickets == null || !"seated".equals(String.valueOf(tickets.get("mode")))) {
                throw new FirebaseFirestoreException("Pogrešan tip događaja.",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            Set<Integer> currentlyOccupied = parseOccupiedSeats(event.get("occupiedSeats"));
            for (int seat : selectedSeats) {
                if (currentlyOccupied.contains(seat)) {
                    throw new FirebaseFirestoreException("Izabrano mesto je zauzeto.",
                            FirebaseFirestoreException.Code.ABORTED);
                }
            }
            List<String> updatedOccupied = new ArrayList<>();
            Object occupiedObject = event.get("occupiedSeats");
            if (occupiedObject instanceof List) {
                for (Object value : (List<?>) occupiedObject) updatedOccupied.add(String.valueOf(value));
            }
            updatedOccupied.addAll(seatLabels);
            int sold = Math.max(0, readInteger(event.get("soldTickets")));

            Map<String, Object> purchase = new HashMap<>();
            purchase.put("userId", user.getUid());
            purchase.put("eventId", eventId);
            purchase.put("eventTitle", title);
            purchase.put("eventDate", date);
            purchase.put("eventTime", time);
            purchase.put("venueName", venue);
            purchase.put("quantity", selectedSeats.size());
            purchase.put("totalPrice", totalPrice);
            purchase.put("seatLabels", seatLabels);
            purchase.put("seatDescriptions", seatDescriptions);
            purchase.put("status", "active");
            purchase.put("purchasedAt", FieldValue.serverTimestamp());
            transaction.update(eventRef,
                    "soldTickets", sold + selectedSeats.size(),
                    "occupiedSeats", updatedOccupied,
                    "updatedAt", FieldValue.serverTimestamp());
            transaction.set(ticketRef, purchase);
            return null;
        }).addOnSuccessListener(unused -> {
            Toast.makeText(this, R.string.payment_success, Toast.LENGTH_LONG).show();
            handleSuccessfulPurchase();
        }).addOnFailureListener(error -> {
            if (error.getMessage() != null && error.getMessage().contains("zauzeto")) {
                Toast.makeText(this, R.string.payment_seat_unavailable, Toast.LENGTH_LONG).show();
            }
            handlePaymentFailure();
        });
    }

    private boolean validatePaymentForm() {
        EditText holderInput = findViewById(R.id.paymentCardholder);
        EditText cardInput = findViewById(R.id.paymentCardNumber);
        EditText expiryInput = findViewById(R.id.paymentExpiry);
        EditText cvvInput = findViewById(R.id.paymentCvv);
        TextView generalError = findViewById(R.id.paymentError);
        holderInput.setError(null);
        cardInput.setError(null);
        expiryInput.setError(null);
        cvvInput.setError(null);
        generalError.setVisibility(View.GONE);

        String holder = holderInput.getText().toString().trim().replaceAll("\\s+", " ");
        String card = textOf(R.id.paymentCardNumber).replace(" ", "");
        String expiry = textOf(R.id.paymentExpiry).replace("/", "").trim();
        String cvv = textOf(R.id.paymentCvv).trim();

        boolean valid = true;
        View firstInvalid = null;
        if (!holder.matches("\\p{L}+(?:[ '-]\\p{L}+)+")) {
            holderInput.setError(getString(R.string.payment_cardholder_required));
            firstInvalid = holderInput;
            valid = false;
        }
        if (selectedSavedPaymentMethod == null && !card.matches("\\d{16}")) {
            cardInput.setError(getString(R.string.payment_card_number_invalid));
            if (firstInvalid == null) {
                firstInvalid = cardInput;
            }
            valid = false;
        }
        if (!expiry.matches("\\d{4}")) {
            expiryInput.setError(getString(R.string.payment_expiry_invalid));
            if (firstInvalid == null) {
                firstInvalid = expiryInput;
            }
            valid = false;
        } else {
            int month = Integer.parseInt(expiry.substring(0, 2));
            int year = 2000 + Integer.parseInt(expiry.substring(2));
            Calendar now = Calendar.getInstance();
            if (month < 1 || month > 12) {
                expiryInput.setError(getString(R.string.payment_expiry_invalid));
                if (firstInvalid == null) {
                    firstInvalid = expiryInput;
                }
                valid = false;
            } else if (year < now.get(Calendar.YEAR)
                    || (year == now.get(Calendar.YEAR) && month < now.get(Calendar.MONTH) + 1)) {
                expiryInput.setError(getString(R.string.payment_card_expired));
                if (firstInvalid == null) {
                    firstInvalid = expiryInput;
                }
                valid = false;
            }
        }
        if (!cvv.matches("\\d{3}")) {
            cvvInput.setError(getString(R.string.payment_cvv_invalid));
            if (firstInvalid == null) {
                firstInvalid = cvvInput;
            }
            valid = false;
        }
        if (firstInvalid != null) {
            firstInvalid.requestFocus();
        }
        return valid;
    }

    private void setupSavedPaymentMethodSelector() {
        selectedSavedPaymentMethod = null;
        savedPaymentMethods.clear();
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        firestore.collection("paymentMethods").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.savedPaymentSelector) == null) return;
                    for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                        savedPaymentMethods.add(new SavedPaymentMethod(
                                document.getId(),
                                safeString(document.getString("cardholder"), ""),
                                safeString(document.getString("last4"), ""),
                                safeString(document.getString("expiry"), "")
                        ));
                    }
                    if (!savedPaymentMethods.isEmpty()) {
                        findViewById(R.id.savedPaymentSelector).setVisibility(View.VISIBLE);
                        renderSavedPaymentDropdown();
                    }
                });
        findViewById(R.id.savedPaymentSelected).setOnClickListener(v -> {
            View dropdown = findViewById(R.id.savedPaymentDropdown);
            dropdown.setVisibility(dropdown.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        });
    }

    private void renderSavedPaymentDropdown() {
        LinearLayout dropdown = findViewById(R.id.savedPaymentDropdown);
        dropdown.removeAllViews();
        for (SavedPaymentMethod method : savedPaymentMethods) {
            TextView option = savedPaymentOption(method.displayText());
            option.setOnClickListener(v -> selectSavedPaymentMethod(method));
            dropdown.addView(option);
        }
        TextView newCard = savedPaymentOption(getString(R.string.payment_use_new));
        newCard.setTextColor(getColor(R.color.evently_purple));
        newCard.setOnClickListener(v -> selectSavedPaymentMethod(null));
        dropdown.addView(newCard);
    }

    private TextView savedPaymentOption(String label) {
        TextView option = new TextView(this);
        option.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(46)));
        option.setGravity(Gravity.CENTER_VERTICAL);
        option.setPadding(dp(12), 0, dp(12), 0);
        option.setText(label);
        option.setTextColor(getColor(R.color.evently_ink));
        option.setTextSize(14);
        return option;
    }

    private void selectSavedPaymentMethod(SavedPaymentMethod method) {
        selectedSavedPaymentMethod = method;
        EditText holder = findViewById(R.id.paymentCardholder);
        EditText card = findViewById(R.id.paymentCardNumber);
        EditText expiry = findViewById(R.id.paymentExpiry);
        EditText cvv = findViewById(R.id.paymentCvv);
        TextView selected = findViewById(R.id.savedPaymentSelected);
        if (method == null) {
            selected.setText(R.string.payment_choose_saved);
            holder.setText("");
            card.setText("");
            expiry.setText("");
            holder.setEnabled(true);
            card.setEnabled(true);
            expiry.setEnabled(true);
        } else {
            selected.setText(method.displayText());
            holder.setText(method.cardholder);
            card.setText("•••• •••• •••• " + method.last4);
            expiry.setText(method.expiry);
            holder.setEnabled(false);
            card.setEnabled(false);
            expiry.setEnabled(false);
        }
        cvv.setText("");
        findViewById(R.id.savedPaymentDropdown).setVisibility(View.GONE);
    }

    private void setupExpiryDateFormatting() {
        EditText expiryInput = findViewById(R.id.paymentExpiry);
        final boolean[] formatting = {false};
        expiryInput.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                if (formatting[0]) {
                    return;
                }
                String current = editable.toString();
                String digits = current.replaceAll("\\D", "");
                if (digits.length() > 4) {
                    digits = digits.substring(0, 4);
                }
                String formatted = digits.length() > 2
                        ? digits.substring(0, 2) + "/" + digits.substring(2)
                        : digits;
                if (digits.length() == 2 && current.length() == 2) {
                    formatted += "/";
                }
                if (!formatted.equals(current)) {
                    formatting[0] = true;
                    expiryInput.setText(formatted);
                    expiryInput.setSelection(formatted.length());
                    formatting[0] = false;
                }
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void completeTicketPurchase(String eventId, String title, String date, String time,
                                        String venue, double unitPrice, int quantity) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            handlePaymentFailure();
            return;
        }
        com.google.firebase.firestore.DocumentReference eventRef =
                firestore.collection("events").document(eventId);
        com.google.firebase.firestore.DocumentReference ticketRef =
                firestore.collection("tickets").document();

        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            if (!event.exists() || !"published".equals(event.getString("status"))
                    || isEventCompleted(event.getString("date"), event.getString("time"))) {
                throw new FirebaseFirestoreException("Događaj više nije dostupan.",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            if (!isTicketSaleOpen(event)) {
                throw new FirebaseFirestoreException(getString(R.string.ticket_sale_not_active),
                        FirebaseFirestoreException.Code.ABORTED);
            }
            Object ticketsObject = event.get("tickets");
            if (!(ticketsObject instanceof Map)) {
                throw new FirebaseFirestoreException("Podaci o kartama nisu dostupni.",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            Map<String, Object> tickets = (Map<String, Object>) ticketsObject;
            if (!"standing".equals(String.valueOf(tickets.get("mode")))) {
                throw new FirebaseFirestoreException("Pogrešan tip događaja.",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            int capacity = readInteger(tickets.get("capacity"));
            if (capacity <= 0) {
                capacity = readInteger(event.get("venueCapacity"));
            }
            int sold = Math.max(0, readInteger(event.get("soldTickets")));
            if (quantity < 1 || (capacity > 0 && sold + quantity > capacity)) {
                throw new FirebaseFirestoreException("Nema dovoljno slobodnih karata.",
                        FirebaseFirestoreException.Code.ABORTED);
            }

            Map<String, Object> purchase = new HashMap<>();
            purchase.put("userId", user.getUid());
            purchase.put("eventId", eventId);
            purchase.put("eventTitle", title);
            purchase.put("eventDate", date);
            purchase.put("eventTime", time);
            purchase.put("venueName", venue);
            purchase.put("quantity", quantity);
            purchase.put("unitPrice", unitPrice);
            purchase.put("totalPrice", unitPrice * quantity);
            purchase.put("status", "active");
            purchase.put("purchasedAt", FieldValue.serverTimestamp());
            transaction.update(eventRef, "soldTickets", sold + quantity, "updatedAt", FieldValue.serverTimestamp());
            transaction.set(ticketRef, purchase);
            return null;
        }).addOnSuccessListener(unused -> {
            Toast.makeText(this, R.string.payment_success, Toast.LENGTH_LONG).show();
            handleSuccessfulPurchase();
        }).addOnFailureListener(error -> handlePaymentFailure());
    }

    private void handlePaymentFailure() {
        TextView button = findViewById(R.id.paymentBuyButton);
        if (button != null) {
            button.setEnabled(true);
            button.setAlpha(1f);
            button.setText(R.string.payment_buy);
            TextView error = findViewById(R.id.paymentError);
            error.setText(R.string.payment_failed);
            error.setVisibility(View.VISIBLE);
        }
        Toast.makeText(this, R.string.payment_failed, Toast.LENGTH_LONG).show();
    }

    private void handleSuccessfulPurchase() {
        if (selectedSavedPaymentMethod != null) {
            showUserTicketsScreen();
            return;
        }
        String card = textOf(R.id.paymentCardNumber).replace(" ", "");
        String holder = textOf(R.id.paymentCardholder).trim();
        String expiry = textOf(R.id.paymentExpiry).trim();
        String last4 = card.length() >= 4 ? card.substring(card.length() - 4) : "";
        for (SavedPaymentMethod method : savedPaymentMethods) {
            if (method.last4.equals(last4) && method.expiry.equals(expiry)) {
                showUserTicketsScreen();
                return;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.payment_save_question_title)
                .setMessage(R.string.payment_save_question)
                .setPositiveButton(R.string.payment_save_yes,
                        (dialog, which) -> savePaymentMethod(holder, last4, expiry, this::showUserTicketsScreen))
                .setNegativeButton(R.string.payment_save_no,
                        (dialog, which) -> showUserTicketsScreen())
                .setCancelable(false)
                .show();
    }

    private void savePaymentMethod(String holder, String last4, String expiry, Runnable onComplete) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            onComplete.run();
            return;
        }
        Map<String, Object> method = new HashMap<>();
        method.put("userId", user.getUid());
        method.put("cardholder", holder);
        method.put("last4", last4);
        method.put("expiry", expiry);
        method.put("token", UUID.randomUUID().toString());
        method.put("createdAt", FieldValue.serverTimestamp());
        firestore.collection("paymentMethods").add(method)
                .addOnSuccessListener(reference -> {
                    Toast.makeText(this, R.string.payment_method_saved, Toast.LENGTH_SHORT).show();
                    onComplete.run();
                })
                .addOnFailureListener(error -> onComplete.run());
    }

    private void showPaymentMethodsScreen() {
        setContentView(R.layout.activity_payment_methods);
        applySystemBarPadding(findViewById(R.id.paymentMethodsRoot));
        findViewById(R.id.paymentMethodsBack).setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.paymentMethodsAdd).setOnClickListener(v -> showAddPaymentMethodDialog());
        loadPaymentMethodsScreen();
    }

    private void loadPaymentMethodsScreen() {
        LinearLayout list = findViewById(R.id.paymentMethodsList);
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        firestore.collection("paymentMethods").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    list.removeAllViews();
                    if (snapshot.isEmpty()) {
                        TextView empty = userEventText(getString(R.string.payment_methods_empty), 15,
                                R.color.evently_muted, false);
                        empty.setGravity(Gravity.CENTER);
                        empty.setBackgroundResource(R.drawable.admin_event_card_background);
                        empty.setPadding(dp(18), dp(30), dp(18), dp(30));
                        list.addView(empty);
                        return;
                    }
                    for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                        addPaymentMethodCard(list, new SavedPaymentMethod(
                                document.getId(),
                                safeString(document.getString("cardholder"), ""),
                                safeString(document.getString("last4"), ""),
                                safeString(document.getString("expiry"), "")
                        ));
                    }
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private void addPaymentMethodCard(LinearLayout list, SavedPaymentMethod method) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(params);
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(18), dp(16), dp(14), dp(16));
        LinearLayout info = new LinearLayout(this);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        info.setOrientation(LinearLayout.VERTICAL);
        info.addView(userEventText("•••• •••• •••• " + method.last4, 16, R.color.evently_ink, true));
        TextView meta = userEventText(method.cardholder + " • " + method.expiry,
                13, R.color.evently_muted, false);
        meta.setPadding(0, dp(5), 0, 0);
        info.addView(meta);
        TextView delete = userEventText(getString(R.string.payment_method_delete), 13,
                R.color.evently_error, true);
        delete.setPadding(dp(12), dp(10), dp(12), dp(10));
        delete.setOnClickListener(v -> firestore.collection("paymentMethods").document(method.id).delete()
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, R.string.payment_method_deleted, Toast.LENGTH_SHORT).show();
                    loadPaymentMethodsScreen();
                }).addOnFailureListener(this::showFriendlyError));
        card.addView(info);
        card.addView(delete);
        list.addView(card);
    }

    private void showAddPaymentMethodDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);
        EditText holder = dialogInput(getString(R.string.payment_cardholder),
                android.text.InputType.TYPE_CLASS_TEXT);
        EditText card = dialogInput(getString(R.string.payment_card_number),
                android.text.InputType.TYPE_CLASS_NUMBER);
        EditText expiry = dialogInput(getString(R.string.payment_expiry),
                android.text.InputType.TYPE_CLASS_DATETIME);
        form.addView(holder);
        form.addView(card);
        form.addView(expiry);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.payment_methods_add)
                .setView(form)
                .setPositiveButton(R.string.payment_save_yes, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String holderValue = holder.getText().toString().trim();
                    String cardValue = card.getText().toString().replace(" ", "");
                    String expiryValue = expiry.getText().toString().trim();
                    boolean valid = true;
                    if (!holderValue.matches("\\p{L}+(?:[ '-]\\p{L}+)+")) {
                        holder.setError(getString(R.string.payment_cardholder_required));
                        valid = false;
                    }
                    if (!cardValue.matches("\\d{16}")) {
                        card.setError(getString(R.string.payment_card_number_invalid));
                        valid = false;
                    }
                    if (!isFutureExpiry(expiryValue)) {
                        expiry.setError(getString(R.string.payment_expiry_invalid));
                        valid = false;
                    }
                    if (!valid) return;
                    savePaymentMethod(holderValue, cardValue.substring(12), normalizeExpiry(expiryValue), () -> {
                        dialog.dismiss();
                        loadPaymentMethodsScreen();
                    });
                }));
        dialog.show();
    }

    private EditText dialogInput(String hint, int inputType) {
        EditText input = new EditText(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(54));
        params.setMargins(0, dp(10), 0, 0);
        input.setLayoutParams(params);
        input.setBackgroundResource(R.drawable.create_event_input_background);
        input.setHint(hint);
        input.setInputType(inputType);
        input.setPadding(dp(14), 0, dp(14), 0);
        return input;
    }

    private String normalizeExpiry(String value) {
        String digits = value.replaceAll("\\D", "");
        return digits.length() == 4 ? digits.substring(0, 2) + "/" + digits.substring(2) : value;
    }

    private boolean isFutureExpiry(String value) {
        String digits = value.replaceAll("\\D", "");
        if (!digits.matches("\\d{4}")) return false;
        int month = Integer.parseInt(digits.substring(0, 2));
        int year = 2000 + Integer.parseInt(digits.substring(2));
        Calendar now = Calendar.getInstance();
        return month >= 1 && month <= 12
                && (year > now.get(Calendar.YEAR)
                || (year == now.get(Calendar.YEAR) && month >= now.get(Calendar.MONTH) + 1));
    }

    private void showUserTicketsScreen() {
        setContentView(R.layout.activity_user_tickets);
        applySystemBarPadding(findViewById(R.id.userTicketsRoot));
        findViewById(R.id.navTicketsHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.navTicketsEvents).setOnClickListener(v -> showUserEventsScreen("all"));
        findViewById(R.id.navTicketsFavorites).setOnClickListener(v -> showUserFavoritesScreen());
        findViewById(R.id.navTicketsProfile).setOnClickListener(v -> showProfileScreen());
        EditText dateFilter = findViewById(R.id.userTicketsDateFilter);
        dateFilter.setText(userTicketsDateFilter);
        dateFilter.setOnClickListener(v -> showCalendarFilterDialog(dateFilter, true));
        loadUserTickets();
    }

    private void loadUserTickets() {
        LinearLayout list = findViewById(R.id.userTicketsList);
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            addUserTicketsEmptyState(list);
            return;
        }
        firestore.collection("tickets").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    list.removeAllViews();
                    if (snapshot.isEmpty()) {
                        addUserTicketsEmptyState(list);
                        return;
                    }
                    Map<String, UserTicketGroup> groups = new LinkedHashMap<>();
                    for (com.google.firebase.firestore.DocumentSnapshot ticket : snapshot.getDocuments()) {
                        String eventId = safeString(ticket.getString("eventId"), ticket.getId());
                        UserTicketGroup group = groups.get(eventId);
                        if (group == null) {
                            group = new UserTicketGroup();
                            group.eventId = eventId;
                            group.title = safeString(ticket.getString("eventTitle"), "Događaj");
                            group.date = safeString(ticket.getString("eventDate"), "");
                            group.time = safeString(ticket.getString("eventTime"), "");
                            group.venue = safeString(ticket.getString("venueName"), "");
                            groups.put(eventId, group);
                        }
                        group.quantity += Math.max(1, readInteger(ticket.get("quantity")));
                        group.totalPrice += parseTicketPrice(ticket.get("totalPrice"));
                        Object descriptions = ticket.get("seatDescriptions");
                        if (descriptions instanceof List) {
                            for (Object description : (List<?>) descriptions) {
                                String value = String.valueOf(description);
                                if (!group.seatDescriptions.contains(value)) {
                                    group.seatDescriptions.add(value);
                                }
                            }
                        }
                    }
                    List<UserTicketGroup> sortedGroups = new ArrayList<>(groups.values());
                    sortedGroups.sort((first, second) -> compareEventDates(
                            first.date, first.time, second.date, second.time));
                    int rendered = 0;
                    for (UserTicketGroup group : sortedGroups) {
                        if (!matchesDateFilter(group.date, group.time, userTicketsDateFilter)) {
                            continue;
                        }
                        addUserTicketCard(list, group.eventId, group.title, group.date, group.time, group.venue,
                                group.quantity, group.totalPrice, group.seatDescriptions);
                        rendered++;
                    }
                    if (rendered == 0) addUserTicketsEmptyState(list);
                })
                .addOnFailureListener(error -> {
                    addUserTicketsEmptyState(list);
                    showFriendlyError(error);
                });
    }

    private void addUserTicketsEmptyState(LinearLayout list) {
        list.removeAllViews();
        TextView empty = userEventText(getString(R.string.my_tickets_empty), 15, R.color.evently_muted, false);
        empty.setBackgroundResource(R.drawable.admin_event_card_background);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(20), dp(34), dp(20), dp(34));
        list.addView(empty);
    }

    private void addUserTicketCard(LinearLayout list, String eventId, String title, String date, String time,
                                   String venue, int quantity, Object totalValue,
                                   Object seatDescriptionsObject) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(14));
        card.setLayoutParams(params);
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> showEventTicketsScreen(eventId));
        TextView titleView = userEventText(title, 19, R.color.evently_ink, true);
        TextView meta = userEventText(date + (time.isEmpty() ? "" : " • " + time)
                + (venue.isEmpty() ? "" : "\n" + venue), 14, R.color.evently_muted, false);
        meta.setPadding(0, dp(8), 0, 0);
        TextView seatsView = null;
        if (seatDescriptionsObject instanceof List && !((List<?>) seatDescriptionsObject).isEmpty()) {
            StringBuilder seats = new StringBuilder(getString(R.string.payment_selected_seats));
            for (Object description : (List<?>) seatDescriptionsObject) {
                seats.append("\n").append(localizedSeatDescription(String.valueOf(description)));
            }
            seatsView = userEventText(seats.toString(), 13, R.color.evently_muted, false);
            seatsView.setPadding(0, dp(10), 0, 0);
        }
        LinearLayout footer = new LinearLayout(this);
        footer.setPadding(0, dp(16), 0, 0);
        TextView count = userEventText(getString(R.string.my_tickets_quantity, quantity), 14, R.color.evently_purple, true);
        count.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView total = userEventText(formatRsd(parseTicketPrice(totalValue)), 15, R.color.evently_ink, true);
        footer.addView(count);
        footer.addView(total);
        card.addView(titleView);
        card.addView(meta);
        if (seatsView != null) card.addView(seatsView);
        card.addView(footer);
        list.addView(card);
    }

    private void showEventTicketsScreen(String eventId) {
        setContentView(R.layout.activity_event_tickets);
        applySystemBarPadding(findViewById(R.id.eventTicketsRoot));
        findViewById(R.id.eventTicketsBack).setOnClickListener(v -> showUserTicketsScreen());
        firestore.collection("events").document(eventId).get()
                .addOnSuccessListener(event -> {
                    if (!event.exists()) {
                        showUserTicketsScreen();
                        return;
                    }
                    String title = safeString(event.getString("title"), "Događaj");
                    String imageUri = event.getString("imageUri");
                    String venue = safeString(event.getString("venueName"), "Lokacija nije dodata");
                    String city = safeString(event.getString("venueCity"), "");
                    String location = venue + (city.isEmpty() ? "" : ", " + city);
                    int capacity = Math.max(1, readInteger(event.get("venueCapacity")));
                    List<SeatZone> zones = buildSeatZones(capacity);
                    ((TextView) findViewById(R.id.eventTicketsEventTitle)).setText(title);
                    bindEventImage(findViewById(R.id.eventTicketsHero), imageUri, dp(36));
                    loadIndividualTickets(eventId, title, imageUri, location, zones);
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private void loadIndividualTickets(String eventId, String title, String imageUri,
                                       String location, List<SeatZone> zones) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        LinearLayout list = findViewById(R.id.eventTicketsList);
        firestore.collection("tickets").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    list.removeAllViews();
                    int ticketNumber = 1;
                    for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                        if (!eventId.equals(document.getString("eventId"))) continue;
                        int quantity = Math.max(1, readInteger(document.get("quantity")));
                        List<?> labels = document.get("seatLabels") instanceof List
                                ? (List<?>) document.get("seatLabels") : new ArrayList<>();
                        List<?> descriptions = document.get("seatDescriptions") instanceof List
                                ? (List<?>) document.get("seatDescriptions") : new ArrayList<>();
                        List<?> scannedCodes = document.get("scannedTicketCodes") instanceof List
                                ? (List<?>) document.get("scannedTicketCodes") : new ArrayList<>();
                        for (int i = 0; i < quantity; i++) {
                            String label = i < labels.size() ? String.valueOf(labels.get(i)) : "";
                            String description = i < descriptions.size()
                                    ? localizedSeatDescription(String.valueOf(descriptions.get(i)))
                                    : getString(R.string.ticket_general_admission);
                            int[] seatPosition = parseSeatPosition(label);
                            String section = getString(R.string.ticket_general_admission);
                            if (seatPosition[0] > 0) {
                                SeatZone zone = seatZoneForRow(zones, seatPosition[0]);
                                section = zone.name + " " + seatSectionLabel(seatPosition[1]);
                            }
                            IndividualTicket ticket = new IndividualTicket(
                                    eventId, document.getId() + "-" + i, title, imageUri,
                                    section, description, location, ticketNumber++,
                                    scannedCodes.contains(document.getId() + "-" + i)
                            );
                            addIndividualTicketCard(list, ticket);
                        }
                    }
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private int[] parseSeatPosition(String label) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("R(\\d+)-S(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(label);
        if (!matcher.matches()) return new int[]{0, 0};
        return new int[]{
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2))
        };
    }

    private void addIndividualTicketCard(LinearLayout list, IndividualTicket ticket) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(params);
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> showFullscreenTicket(ticket));
        TextView number = userEventText(getString(R.string.ticket_number, ticket.number),
                17, R.color.evently_ink, true);
        TextView section = userEventText(ticket.section, 14, R.color.evently_purple, true);
        section.setPadding(0, dp(8), 0, 0);
        TextView seat = userEventText(ticket.seatDescription, 14, R.color.evently_muted, false);
        seat.setPadding(0, dp(5), 0, 0);
        card.addView(number);
        card.addView(section);
        card.addView(seat);
        if (ticket.scanned) {
            TextView scanned = userEventText(getString(R.string.ticket_scanned),
                    13, R.color.evently_success, true);
            scanned.setPadding(0, dp(9), 0, 0);
            card.addView(scanned);
        }
        list.addView(card);
    }

    private void showFullscreenTicket(IndividualTicket ticket) {
        setContentView(R.layout.activity_ticket_fullscreen);
        applySystemBarPadding(findViewById(R.id.ticketFullscreenRoot));
        findViewById(R.id.ticketFullscreenBack).setOnClickListener(v ->
                showEventTicketsScreen(ticket.eventId));
        bindEventImage(findViewById(R.id.ticketFullscreenHero), ticket.imageUri, dp(36));
        ((TextView) findViewById(R.id.ticketFullscreenTitle)).setText(ticket.eventTitle);
        ((TextView) findViewById(R.id.ticketFullscreenSection)).setText(ticket.section);
        ((TextView) findViewById(R.id.ticketFullscreenSeat)).setText(ticket.seatDescription);
        ((TextView) findViewById(R.id.ticketFullscreenLocation)).setText(
                getString(R.string.ticket_location, ticket.location));
        if (ticket.scanned) {
            ((TextView) findViewById(R.id.ticketFullscreenStatus)).setText(R.string.ticket_scanned);
        }
        ((ImageView) findViewById(R.id.ticketQrCode)).setImageBitmap(
                createQrBitmap("EVENTLY|" + ticket.eventId + "|" + ticket.uniqueCode, 720));
    }

    private Bitmap createQrBitmap(String content, int size) {
        try {
            BitMatrix matrix = new MultiFormatWriter().encode(
                    content, BarcodeFormat.QR_CODE, size, size);
            Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    bitmap.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bitmap;
        } catch (Exception error) {
            return Bitmap.createBitmap(1, 1, Bitmap.Config.RGB_565);
        }
    }

    private boolean matchesDateFilter(String date, String time, String filter) {
        String value = filter == null ? "" : filter.trim();
        if (value.isEmpty()) return true;
        Date parsed = parseEventDate(date, time);
        if (parsed == null) return false;
        String normalized = value.replace(".", "/").replace("-", "/").replace(" ", "");
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(parsed);
        int month = calendar.get(Calendar.MONTH) + 1;
        int year = calendar.get(Calendar.YEAR);
        java.util.regex.Matcher dayMatcher = java.util.regex.Pattern
                .compile("^(\\d{1,2})/(\\d{1,2})/(\\d{4})$")
                .matcher(normalized);
        if (dayMatcher.matches()) {
            return calendar.get(Calendar.DAY_OF_MONTH) == Integer.parseInt(dayMatcher.group(1))
                    && month == Integer.parseInt(dayMatcher.group(2))
                    && year == Integer.parseInt(dayMatcher.group(3));
        }
        if (normalized.matches("\\d{4}")) {
            return year == Integer.parseInt(normalized);
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("^(\\d{1,2})/(\\d{4})$")
                .matcher(normalized);
        return matcher.matches()
                && month == Integer.parseInt(matcher.group(1))
                && year == Integer.parseInt(matcher.group(2));
    }

    private void showCalendarFilterDialog(EditText target, boolean ticketsPage) {
        showCalendarFilterDialog(target, ticketsPage ? 1 : 0);
    }

    private void showCalendarFilterDialog(EditText target, int filterScope) {
        CalendarFilterState state = new CalendarFilterState();
        state.target = target;
        state.filterScope = filterScope;
        state.calendar = Calendar.getInstance();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(12), dp(18), dp(14));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        state.back = userEventText("‹", 32, R.color.evently_ink, true);
        state.back.setGravity(Gravity.CENTER);
        state.back.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        state.title = userEventText("", 19, R.color.evently_ink, true);
        state.title.setGravity(Gravity.CENTER);
        state.title.setLayoutParams(new LinearLayout.LayoutParams(0, dp(44), 1f));
        TextView clear = userEventText(getString(R.string.date_filter_clear),
                13, R.color.evently_purple, true);
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(dp(8), 0, dp(8), 0);
        header.addView(state.back);
        header.addView(state.title);
        header.addView(clear);

        state.content = new LinearLayout(this);
        state.content.setOrientation(LinearLayout.VERTICAL);
        root.addView(header);
        root.addView(state.content);

        state.dialog = new AlertDialog.Builder(this)
                .setView(root)
                .create();
        state.back.setOnClickListener(v -> {
            if (state.level > 0) {
                state.level--;
                renderCalendarFilterLevel(state);
            }
        });
        state.title.setOnClickListener(v -> {
            if (state.level < 2) {
                state.level++;
                renderCalendarFilterLevel(state);
            }
        });
        clear.setOnClickListener(v -> {
            applyDateFilterForScope(target, filterScope, "");
            state.dialog.dismiss();
        });
        renderCalendarFilterLevel(state);
        state.dialog.show();
    }

    private void renderCalendarFilterLevel(CalendarFilterState state) {
        state.content.removeAllViews();
        state.back.setVisibility(state.level == 0 ? View.INVISIBLE : View.VISIBLE);
        if (state.level == 0) {
            String monthName = new DateFormatSymbols(Locale.getDefault())
                    .getMonths()[state.calendar.get(Calendar.MONTH)];
            state.title.setText(monthName + " " + state.calendar.get(Calendar.YEAR) + "  ▴");
            CalendarView calendarView = new CalendarView(this);
            calendarView.setFirstDayOfWeek(Calendar.MONDAY);
            calendarView.setDate(state.calendar.getTimeInMillis(), false, true);
            calendarView.setOnDateChangeListener((view, year, month, day) -> {
                applyDateFilterForScope(state.target, state.filterScope,
                        String.format(Locale.US, "%02d/%02d/%04d", day, month + 1, year));
                state.dialog.dismiss();
            });
            state.content.addView(calendarView,
                    new LinearLayout.LayoutParams(-1, dp(340)));
            return;
        }

        if (state.level == 1) {
            state.title.setText(state.calendar.get(Calendar.YEAR) + "  ▴");
            GridLayout monthsGrid = new GridLayout(this);
            monthsGrid.setColumnCount(3);
            String[] months = new DateFormatSymbols(Locale.getDefault()).getShortMonths();
            for (int month = 0; month < 12; month++) {
                final int selectedMonth = month;
                TextView cell = calendarFilterCell(months[month]);
                cell.setOnClickListener(v -> {
                    state.calendar.set(Calendar.MONTH, selectedMonth);
                    applyDateFilterForScope(state.target, state.filterScope,
                            String.format(Locale.US, "%02d/%04d", selectedMonth + 1,
                                    state.calendar.get(Calendar.YEAR)));
                    state.dialog.dismiss();
                });
                monthsGrid.addView(cell);
            }
            state.content.addView(monthsGrid,
                    new LinearLayout.LayoutParams(-1, dp(280)));
            return;
        }

        state.title.setText(getString(R.string.date_filter_year));
        GridLayout yearsGrid = new GridLayout(this);
        yearsGrid.setColumnCount(3);
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        for (int year = currentYear - 6; year <= currentYear + 14; year++) {
            final int selectedYear = year;
            TextView cell = calendarFilterCell(String.valueOf(year));
            cell.setOnClickListener(v -> {
                applyDateFilterForScope(state.target, state.filterScope,
                        String.valueOf(selectedYear));
                state.dialog.dismiss();
            });
            yearsGrid.addView(cell);
        }
        state.content.addView(yearsGrid,
                new LinearLayout.LayoutParams(-1, dp(390)));
    }

    private TextView calendarFilterCell(String label) {
        TextView cell = userEventText(label, 15, R.color.evently_ink, true);
        cell.setGravity(Gravity.CENTER);
        cell.setBackgroundResource(R.drawable.admin_events_filter_unselected);
        GridLayout.LayoutParams params = new GridLayout.LayoutParams();
        params.width = 0;
        params.height = dp(54);
        params.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
        params.setMargins(dp(4), dp(5), dp(4), dp(5));
        cell.setLayoutParams(params);
        return cell;
    }

    private void showDateFilterChooser(EditText target, boolean ticketsPage) {
        String[] choices = {
                getString(R.string.date_filter_day),
                getString(R.string.date_filter_month),
                getString(R.string.date_filter_year),
                getString(R.string.date_filter_clear)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.date_filter_title)
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) {
                        showExactDayPicker(target, ticketsPage);
                    } else if (which == 1) {
                        showMonthPicker(target, ticketsPage);
                    } else if (which == 2) {
                        showYearPicker(target, ticketsPage, 0);
                    } else {
                        applyDateFilter(target, ticketsPage, "");
                    }
                })
                .show();
    }

    private void showExactDayPicker(EditText target, boolean ticketsPage) {
        Calendar today = Calendar.getInstance();
        new DatePickerDialog(this, (view, year, month, day) ->
                applyDateFilter(target, ticketsPage,
                        String.format(Locale.US, "%02d/%02d/%04d", day, month + 1, year)),
                today.get(Calendar.YEAR), today.get(Calendar.MONTH),
                today.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void showMonthPicker(EditText target, boolean ticketsPage) {
        String[] months = new DateFormatSymbols(
                AppCompatDelegate.getApplicationLocales().isEmpty()
                        ? Locale.getDefault()
                        : Locale.forLanguageTag(
                        AppCompatDelegate.getApplicationLocales().get(0).toLanguageTag()))
                .getMonths();
        String[] visibleMonths = new String[12];
        System.arraycopy(months, 0, visibleMonths, 0, 12);
        new AlertDialog.Builder(this)
                .setTitle(R.string.date_filter_month)
                .setItems(visibleMonths, (dialog, month) ->
                        showYearPicker(target, ticketsPage, month + 1))
                .show();
    }

    private void showYearPicker(EditText target, boolean ticketsPage, int selectedMonth) {
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        String[] years = new String[13];
        for (int i = 0; i < years.length; i++) {
            years[i] = String.valueOf(currentYear - 2 + i);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.date_filter_year)
                .setItems(years, (dialog, which) -> {
                    String year = years[which];
                    String value = selectedMonth == 0
                            ? year
                            : String.format(Locale.US, "%02d/%s", selectedMonth, year);
                    applyDateFilter(target, ticketsPage, value);
                })
                .show();
    }

    private void applyDateFilter(EditText target, boolean ticketsPage, String value) {
        applyDateFilterForScope(target, ticketsPage ? 1 : 0, value);
    }

    private void applyDateFilterForScope(EditText target, int filterScope, String value) {
        target.setText(value);
        if (filterScope == 1) {
            userTicketsDateFilter = value;
            loadUserTickets();
        } else if (filterScope == 0) {
            userEventsDateFilter = value;
            loadUserEvents();
        } else if (filterScope == 2) {
            securityEventsDateFilter = value;
            loadSecurityHomeEvents();
        } else {
            adminEventsDateFilter = value;
            loadAdminEvents(adminEventsSelectedStatus);
        }
    }

    private List<com.google.firebase.firestore.DocumentSnapshot> sortedEventDocuments(
            List<com.google.firebase.firestore.DocumentSnapshot> source) {
        List<com.google.firebase.firestore.DocumentSnapshot> sorted = new ArrayList<>(source);
        sorted.sort((first, second) -> compareEventDates(
                first.getString("date"), first.getString("time"),
                second.getString("date"), second.getString("time")));
        return sorted;
    }

    private int compareEventDates(String firstDate, String firstTime,
                                  String secondDate, String secondTime) {
        Date first = parseEventDate(firstDate, firstTime);
        Date second = parseEventDate(secondDate, secondTime);
        if (first == null && second == null) return 0;
        if (first == null) return 1;
        if (second == null) return -1;
        return first.compareTo(second);
    }

    private void showSecurityScanScreen() {
        if (!"security".equals(currentUserRole)) {
            showHomeScreen(currentFirstName);
            return;
        }
        setContentView(R.layout.activity_security_scan);
        applySystemBarPadding(findViewById(R.id.securityScanRoot));
        findViewById(R.id.securityScanNavHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.securityScanNavProfile).setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.securityScanButton).setOnClickListener(v -> launchQrScanner());
    }

    private void launchQrScanner() {
        ScanOptions options = new ScanOptions();
        options.setPrompt(getString(R.string.security_scan_subtitle));
        options.setBeepEnabled(true);
        options.setOrientationLocked(true);
        options.setCaptureActivity(SecurityCaptureActivity.class);
        options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
        qrScannerLauncher.launch(options);
    }

    private void validateScannedTicket(String qrContent) {
        if (!"security".equals(currentUserRole)) {
            showScanFailure(R.string.security_scan_invalid);
            return;
        }
        String[] parts = qrContent.split("\\|", -1);
        if (parts.length != 3 || !"EVENTLY".equals(parts[0])) {
            showScanFailure(R.string.security_scan_invalid);
            return;
        }
        String eventId = parts[1];
        String uniqueCode = parts[2];
        int separator = uniqueCode.lastIndexOf('-');
        if (eventId.isEmpty() || separator <= 0 || separator == uniqueCode.length() - 1) {
            showScanFailure(R.string.security_scan_invalid);
            return;
        }
        String ticketDocumentId = uniqueCode.substring(0, separator);
        int ticketIndex;
        try {
            ticketIndex = Integer.parseInt(uniqueCode.substring(separator + 1));
        } catch (NumberFormatException error) {
            showScanFailure(R.string.security_scan_invalid);
            return;
        }

        TextView title = findViewById(R.id.securityScanResultTitle);
        TextView message = findViewById(R.id.securityScanResultMessage);
        MaterialButton button = findViewById(R.id.securityScanButton);
        title.setVisibility(View.VISIBLE);
        message.setVisibility(View.VISIBLE);
        title.setText(R.string.login_loading);
        message.setText("");
        button.setEnabled(false);

        com.google.firebase.firestore.DocumentReference ticketRef =
                firestore.collection("tickets").document(ticketDocumentId);
        com.google.firebase.firestore.DocumentReference eventRef =
                firestore.collection("events").document(eventId);
        com.google.firebase.firestore.DocumentReference historyRef =
                firestore.collection("scanHistory").document(uniqueCode);
        final int index = ticketIndex;
        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot ticket = transaction.get(ticketRef);
            if (!ticket.exists() || !eventId.equals(ticket.getString("eventId"))) {
                throw scanException("not_found");
            }
            int quantity = Math.max(1, readInteger(ticket.get("quantity")));
            if (index < 0 || index >= quantity) {
                throw scanException("not_found");
            }
            if (!"active".equals(safeString(ticket.getString("status"), "active"))) {
                throw scanException("inactive");
            }
            List<?> scannedCodes = ticket.get("scannedTicketCodes") instanceof List
                    ? (List<?>) ticket.get("scannedTicketCodes") : new ArrayList<>();
            if (scannedCodes.contains(uniqueCode)) {
                throw scanException("used");
            }
            com.google.firebase.firestore.DocumentSnapshot event = transaction.get(eventRef);
            if (!event.exists()) {
                throw scanException("not_found");
            }
            Date eventStart = parseEventDate(event.getString("date"), event.getString("time"));
            if (eventStart == null) {
                throw scanException("time_invalid");
            }
            Date scanningOpensAt = new Date(eventStart.getTime() - 30L * 60L * 1000L);
            Date now = new Date();
            if (now.before(scanningOpensAt)) {
                throw scanException("too_early");
            }
            if (!now.before(eventStart)) {
                throw scanException("event_started");
            }

            List<?> labels = ticket.get("seatLabels") instanceof List
                    ? (List<?>) ticket.get("seatLabels") : new ArrayList<>();
            String label = index < labels.size() ? String.valueOf(labels.get(index)) : "";
            int[] position = parseSeatPosition(label);
            String sector = getString(R.string.ticket_general_admission);
            String row = "—";
            String seat = "—";
            if (position[0] > 0) {
                int capacity = Math.max(1, readInteger(event.get("venueCapacity")));
                SeatZone zone = seatZoneForRow(buildSeatZones(capacity), position[0]);
                sector = zone.name + " " + seatSectionLabel(position[1]);
                row = String.valueOf(position[0]);
                seat = String.valueOf(position[1]);
            }

            Map<String, Object> updates = new HashMap<>();
            updates.put("scannedTicketCodes", FieldValue.arrayUnion(uniqueCode));
            updates.put("lastScannedAt", FieldValue.serverTimestamp());
            FirebaseUser securityUser = auth.getCurrentUser();
            if (securityUser != null) updates.put("lastScannedBy", securityUser.getUid());
            if (scannedCodes.size() + 1 >= quantity) updates.put("status", "scanned");
            transaction.update(ticketRef, updates);
            transaction.update(eventRef, "scannedTickets", FieldValue.increment(1));

            Map<String, Object> history = new HashMap<>();
            history.put("securityId", securityUser == null ? "" : securityUser.getUid());
            history.put("ticketId", ticketDocumentId);
            history.put("ticketCode", uniqueCode);
            history.put("eventId", eventId);
            history.put("eventTitle", safeString(ticket.getString("eventTitle"), "Događaj"));
            history.put("section", sector);
            history.put("row", row);
            history.put("seat", seat);
            history.put("scannedAt", FieldValue.serverTimestamp());
            transaction.set(historyRef, history);
            return new ScanValidationResult(sector, row, seat);
                }).addOnSuccessListener(this::showScanSuccess)
                .addOnFailureListener(error -> {
                    Throwable cause = error;
                    while (cause.getCause() != null && cause.getCause() != cause) {
                        cause = cause.getCause();
                    }
                    String code = (error.getMessage() == null ? "" : error.getMessage())
                            + " " + (cause.getMessage() == null ? "" : cause.getMessage());
                    if (code != null && code.contains("used")) {
                        showScanFailure(R.string.security_scan_used);
                    } else if (code != null && code.contains("inactive")) {
                        showScanFailure(R.string.security_scan_inactive);
                    } else if (code != null && code.contains("not_found")) {
                        showScanFailure(R.string.security_scan_not_found);
                    } else if (code != null && code.contains("too_early")) {
                        showScanFailure(R.string.security_scan_too_early);
                    } else if (code != null && code.contains("time_invalid")) {
                        showScanFailure(R.string.security_scan_time_invalid);
                    } else if (code != null && code.contains("event_started")) {
                        showScanFailure(R.string.security_scan_event_started);
                    } else if ((error instanceof FirebaseFirestoreException
                            && ((FirebaseFirestoreException) error).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED)
                            || (cause instanceof FirebaseFirestoreException
                            && ((FirebaseFirestoreException) cause).getCode()
                            == FirebaseFirestoreException.Code.PERMISSION_DENIED)) {
                        showScanFailure(R.string.security_scan_permission_error);
                    } else {
                        showScanFailure(R.string.security_scan_error);
                    }
                });
    }

    private FirebaseFirestoreException scanException(String code) {
        return new FirebaseFirestoreException("scan_" + code,
                FirebaseFirestoreException.Code.ABORTED);
    }

    private void showScanSuccess(ScanValidationResult result) {
        TextView title = findViewById(R.id.securityScanResultTitle);
        TextView message = findViewById(R.id.securityScanResultMessage);
        MaterialButton button = findViewById(R.id.securityScanButton);
        if (title == null || message == null || button == null) return;
        title.setText(R.string.security_scan_success);
        title.setTextColor(getColor(R.color.evently_success));
        message.setText(getString(R.string.security_scan_section, result.section)
                + "\n" + getString(R.string.security_scan_row, result.row)
                + "\n" + getString(R.string.security_scan_seat, result.seat));
        button.setEnabled(true);
        button.setText(R.string.security_scan_again);
    }

    private void showScanFailure(int messageResource) {
        TextView title = findViewById(R.id.securityScanResultTitle);
        TextView message = findViewById(R.id.securityScanResultMessage);
        MaterialButton button = findViewById(R.id.securityScanButton);
        if (title == null || message == null || button == null) return;
        title.setVisibility(View.VISIBLE);
        message.setVisibility(View.VISIBLE);
        title.setText(R.string.security_scan_failed);
        title.setTextColor(getColor(R.color.evently_error));
        message.setText(messageResource);
        button.setEnabled(true);
        button.setText(R.string.security_scan_again);
    }

    @SuppressWarnings("unchecked")
    private void renderUserTicketPrices(Object ticketsObject) {
        LinearLayout list = findViewById(R.id.userDetailsTicketsList);
        list.removeAllViews();
        if (!(ticketsObject instanceof Map)) {
            addTicketDetailRowTo(list, getString(R.string.ticket_generic),
                    getString(R.string.ticket_price_missing));
            return;
        }
        Map<String, Object> tickets = (Map<String, Object>) ticketsObject;
        if ("seated".equals(safeString((String) tickets.get("mode"), ""))
                && tickets.get("zonePrices") instanceof Map) {
            Map<String, Object> prices = (Map<String, Object>) tickets.get("zonePrices");
            Object definitionsObject = tickets.get("zoneDefinitions");
            if (definitionsObject instanceof List) {
                for (Object item : (List<?>) definitionsObject) {
                    if (!(item instanceof Map)) continue;
                    Map<String, Object> definition = (Map<String, Object>) item;
                    String key = cleanValue(definition.get("key"));
                    String name = cleanValue(definition.get("name"));
                    int startRow = readInteger(definition.get("startRow"));
                    int endRow = readInteger(definition.get("endRow"));
                    addTicketDetailRowTo(list,
                            getString(R.string.ticket_zone_rows,
                                    localizedTicketName(name), startRow, endRow),
                            priceText(prices.get(key)));
                }
            } else {
                addTicketDetailRowTo(list, localizedTicketName("VIP"), priceText(prices.get("vip"), prices.get("VIP")));
                addTicketDetailRowTo(list, localizedTicketName("Parter"), priceText(prices.get("parter"), prices.get("Parter")));
                addTicketDetailRowTo(list, localizedTicketName("Balkon"), priceText(prices.get("balcony"), prices.get("Balkon")));
            }
        } else {
            addTicketDetailRowTo(list, getString(R.string.ticket_regular), priceText(tickets.get("price")));
        }
    }

    private void addTicketDetailRowTo(LinearLayout list, String title, String value) {
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(9));
        row.setLayoutParams(params);
        row.setBackgroundResource(R.drawable.admin_event_card_background);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView name = userEventText(title, 14, R.color.evently_ink, true);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView price = userEventText(value, 14, R.color.evently_purple, true);
        row.addView(name);
        row.addView(price);
        list.addView(row);
    }

    private void loadOwnedTicketsForEvent(String eventId) {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            return;
        }
        firestore.collection("tickets").whereEqualTo("userId", user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    int count = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot ticket : snapshot.getDocuments()) {
                        if (eventId.equals(ticket.getString("eventId"))) {
                            count += Math.max(1, readInteger(ticket.get("quantity")));
                        }
                    }
                    if (count > 0) {
                        showOwnedTicketsMessage(count);
                    }
                });
    }

    private void showOwnedTicketsMessage(int count) {
        TextView message = findViewById(R.id.userOwnedTicketsMessage);
        if (message == null) {
            return;
        }
        String text = getString(R.string.user_event_owned_tickets, count);
        int start = text.lastIndexOf("ovde");
        SpannableString spannable = new SpannableString(text);
        if (start >= 0) {
            spannable.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    showUserTicketsScreen();
                }
            }, start, start + 4, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        message.setText(spannable);
        message.setMovementMethod(LinkMovementMethod.getInstance());
        message.setHighlightColor(Color.TRANSPARENT);
        message.setVisibility(View.VISIBLE);
    }

    private void showAdminTicketSalesScreen() {
        setContentView(R.layout.activity_admin_ticket_sales);
        applySystemBarPadding(findViewById(R.id.adminTicketSalesRoot));
        findViewById(R.id.adminTicketSalesNavDashboard).setOnClickListener(v ->
                showAdminHomeScreen(currentFirstName));
        findViewById(R.id.adminTicketSalesNavEvents).setOnClickListener(v ->
                showAdminEventsScreen("all"));
        findViewById(R.id.adminTicketSalesNavUsers).setOnClickListener(v -> showAdminUsersScreen());
        findViewById(R.id.adminTicketSalesNavProfile).setOnClickListener(v -> showProfileScreen());
        loadAdminTicketSales();
    }

    private void loadAdminTicketSales() {
        LinearLayout list = findViewById(R.id.adminTicketSalesList);
        if (list == null) return;
        list.removeAllViews();
        firestore.collection("events").get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.adminTicketSalesList) != list) return;
                    List<com.google.firebase.firestore.DocumentSnapshot> events = new ArrayList<>();
                    for (com.google.firebase.firestore.DocumentSnapshot event : snapshot.getDocuments()) {
                        String status = safeString(event.getString("status"), "draft");
                        String saleStatus = safeString(event.getString("saleStatus"), "not_scheduled");
                        if ("draft".equals(status) || "scheduled".equals(saleStatus)
                                || ("published".equals(status) && "active".equals(saleStatus))) {
                            events.add(event);
                        }
                    }
                    events.sort((left, right) -> {
                        Date leftDate = parseEventDate(left.getString("date"), left.getString("time"));
                        Date rightDate = parseEventDate(right.getString("date"), right.getString("time"));
                        if (leftDate == null) return 1;
                        if (rightDate == null) return -1;
                        return leftDate.compareTo(rightDate);
                    });
                    if (events.isEmpty()) {
                        TextView empty = userEventText(getString(R.string.admin_ticket_sales_empty),
                                15, R.color.evently_muted, false);
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(20), dp(48), dp(20), dp(20));
                        list.addView(empty);
                        scheduleNextSaleRefresh(snapshot.getDocuments(),
                                this::loadAdminTicketSales, R.id.adminTicketSalesList);
                        return;
                    }
                    for (com.google.firebase.firestore.DocumentSnapshot event : events) {
                        addAdminTicketSaleCard(list, event);
                    }
                    scheduleNextSaleRefresh(snapshot.getDocuments(),
                            this::loadAdminTicketSales, R.id.adminTicketSalesList);
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private void addAdminTicketSaleCard(LinearLayout list,
                                        com.google.firebase.firestore.DocumentSnapshot event) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(17), dp(18), dp(17));
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, dp(14));
        card.setLayoutParams(cardParams);

        String title = safeString(event.getString("title"), "Događaj");
        String date = safeString(event.getString("date"), "");
        String time = safeString(event.getString("time"), "");
        String venue = safeString(event.getString("venueName"), "");
        String saleStatus = safeString(event.getString("saleStatus"), "not_scheduled");
        boolean active = "published".equals(event.getString("status")) && isTicketSaleOpen(event);
        boolean scheduled = "scheduled".equals(saleStatus) && !active;

        card.addView(userEventText(title, 18, R.color.evently_ink, true));
        TextView meta = userEventText(date + (time.isEmpty() ? "" : " • " + time)
                + (venue.isEmpty() ? "" : "\n" + venue), 13, R.color.evently_muted, false);
        meta.setPadding(0, dp(5), 0, 0);
        card.addView(meta);

        String statusText;
        if (active) {
            statusText = getString(R.string.admin_ticket_sales_active);
        } else if (scheduled) {
            Timestamp timestamp = event.getTimestamp("saleStartsAt");
            statusText = getString(R.string.admin_ticket_sales_scheduled,
                    timestamp == null ? "—" : formatSaleDate(timestamp.toDate()));
        } else {
            statusText = getString(R.string.admin_ticket_sales_draft);
        }
        TextView state = userEventText(statusText, 14,
                active ? R.color.evently_success : R.color.evently_purple, true);
        state.setPadding(0, dp(12), 0, dp(12));
        card.addView(state);

        if (!active) {
            TextView publish = createAdminSaleButton(getString(R.string.admin_ticket_sales_publish_now), true);
            publish.setOnClickListener(v -> publishEventSaleNow(event.getId()));
            card.addView(publish);

            TextView schedule = createAdminSaleButton(getString(scheduled
                    ? R.string.admin_ticket_sales_reschedule
                    : R.string.admin_ticket_sales_schedule), false);
            schedule.setOnClickListener(v -> showSaleSchedulePicker(event));
            card.addView(schedule);

            if (scheduled) {
                TextView cancel = createAdminSaleButton(getString(R.string.admin_ticket_sales_cancel), false);
                cancel.setTextColor(getColor(R.color.evently_error));
                cancel.setOnClickListener(v -> cancelScheduledSale(event.getId()));
                card.addView(cancel);
            }
        }
        list.addView(card);
    }

    private TextView createAdminSaleButton(String label, boolean primary) {
        TextView button = userEventText(label, 14,
                primary ? R.color.white : R.color.evently_purple, true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        params.setMargins(0, dp(7), 0, 0);
        button.setLayoutParams(params);
        button.setGravity(Gravity.CENTER);
        button.setBackgroundResource(primary ? R.drawable.admin_events_primary_button
                : R.drawable.admin_events_search_background);
        return button;
    }

    private boolean isEventReadyForSale(com.google.firebase.firestore.DocumentSnapshot event) {
        Object ticketData = event.get("tickets");
        if (!(ticketData instanceof Map)) return false;
        Map<?, ?> tickets = (Map<?, ?>) ticketData;
        String mode = String.valueOf(tickets.get("mode"));
        if ("standing".equals(mode)) {
            return readInteger(tickets.get("capacity")) > 0
                    && !String.valueOf(tickets.get("price")).trim().isEmpty();
        }
        if ("seated".equals(mode)) {
            Object prices = tickets.get("zonePrices");
            return prices instanceof Map && !((Map<?, ?>) prices).isEmpty();
        }
        return false;
    }

    private void publishEventSaleNow(String eventId) {
        firestore.collection("events").document(eventId).get()
                .addOnSuccessListener(event -> {
                    if (!event.exists() || !isEventReadyForSale(event)) {
                        Toast.makeText(this, R.string.admin_ticket_sales_not_ready, Toast.LENGTH_LONG).show();
                        return;
                    }
                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", "published");
                    updates.put("saleStatus", "active");
                    updates.put("saleStartsAt", FieldValue.serverTimestamp());
                    updates.put("publishedAt", FieldValue.serverTimestamp());
                    updates.put("updatedAt", FieldValue.serverTimestamp());
                    event.getReference().update(updates)
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, R.string.admin_ticket_sales_published,
                                        Toast.LENGTH_SHORT).show();
                                showAdminTicketSalesScreen();
                            })
                            .addOnFailureListener(this::showFriendlyError);
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private void showSaleSchedulePicker(com.google.firebase.firestore.DocumentSnapshot event) {
        if (!isEventReadyForSale(event)) {
            Toast.makeText(this, R.string.admin_ticket_sales_not_ready, Toast.LENGTH_LONG).show();
            return;
        }
        Calendar selected = Calendar.getInstance();
        Timestamp existing = event.getTimestamp("saleStartsAt");
        if (existing != null) selected.setTime(existing.toDate());
        DatePickerDialog dateDialog = new DatePickerDialog(this, (view, year, month, day) -> {
            selected.set(Calendar.YEAR, year);
            selected.set(Calendar.MONTH, month);
            selected.set(Calendar.DAY_OF_MONTH, day);
            TimePickerDialog timeDialog = new TimePickerDialog(this, (timeView, hour, minute) -> {
                selected.set(Calendar.HOUR_OF_DAY, hour);
                selected.set(Calendar.MINUTE, minute);
                selected.set(Calendar.SECOND, 0);
                selected.set(Calendar.MILLISECOND, 0);
                Date eventStart = parseEventDate(event.getString("date"), event.getString("time"));
                if (!selected.getTime().after(new Date())
                        || eventStart == null || !selected.getTime().before(eventStart)) {
                    Toast.makeText(this, R.string.admin_ticket_sales_invalid_time, Toast.LENGTH_LONG).show();
                    return;
                }
                Map<String, Object> updates = new HashMap<>();
                // The document is prepared as published, but remains invisible and
                // cannot be purchased until saleStartsAt is reached.
                updates.put("status", "published");
                updates.put("saleStatus", "scheduled");
                updates.put("saleStartsAt", new Timestamp(selected.getTime()));
                updates.put("saleScheduledAt", FieldValue.serverTimestamp());
                updates.put("updatedAt", FieldValue.serverTimestamp());
                event.getReference().update(updates)
                        .addOnSuccessListener(unused -> {
                            Toast.makeText(this, R.string.admin_ticket_sales_schedule_saved,
                                    Toast.LENGTH_SHORT).show();
                            showAdminTicketSalesScreen();
                        })
                        .addOnFailureListener(this::showFriendlyError);
            }, selected.get(Calendar.HOUR_OF_DAY), selected.get(Calendar.MINUTE), true);
            timeDialog.show();
        }, selected.get(Calendar.YEAR), selected.get(Calendar.MONTH),
                selected.get(Calendar.DAY_OF_MONTH));
        dateDialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000L);
        dateDialog.show();
    }

    private void cancelScheduledSale(String eventId) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "draft");
        updates.put("saleStatus", "not_scheduled");
        updates.put("saleStartsAt", FieldValue.delete());
        updates.put("saleScheduledAt", FieldValue.delete());
        updates.put("updatedAt", FieldValue.serverTimestamp());
        firestore.collection("events").document(eventId).update(updates)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, R.string.admin_ticket_sales_schedule_cancelled,
                            Toast.LENGTH_SHORT).show();
                    showAdminTicketSalesScreen();
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private String formatSaleDate(Date date) {
        return new SimpleDateFormat("dd.MM.yyyy. 'u' HH:mm", Locale.getDefault()).format(date);
    }

    private void showAdminEventsScreen(String selectedStatus) {
        adminEventsSelectedStatus = selectedStatus;
        setContentView(R.layout.activity_admin_events);
        applySystemBarPadding(findViewById(R.id.adminEventsRoot));

        EditText searchInput = findViewById(R.id.adminEventsSearchInput);
        searchInput.setText(adminEventsSearchTerm);
        searchInput.setSelection(searchInput.getText().length());
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adminEventsSearchTerm = s.toString();
                loadAdminEvents(selectedStatus);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        EditText dateFilter = findViewById(R.id.adminEventsDateFilter);
        dateFilter.setText(adminEventsDateFilter);
        dateFilter.setOnClickListener(v -> showCalendarFilterDialog(dateFilter, 3));

        findViewById(R.id.adminEventsCreateButton).setOnClickListener(v -> showCreateEventScreen());

        setupAdminEventFilter(R.id.filterAll, "all", selectedStatus);
        setupAdminEventFilter(R.id.filterPublished, "published", selectedStatus);
        setupAdminEventFilter(R.id.filterDraft, "draft", selectedStatus);
        setupAdminEventFilter(R.id.filterCompleted, "completed", selectedStatus);
        setupAdminEventFilter(R.id.filterArchived, "archived", selectedStatus);
        scrollToSelectedAdminEventFilter(selectedStatus);

        View dashboard = findViewById(R.id.navAdminDashboardFromEvents);
        if (dashboard != null) {
            dashboard.setOnClickListener(v -> showAdminHomeScreen(currentFirstName));
        }
        findViewById(R.id.navAdminEventsProfile).setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.navAdminTicketsFromEvents).setOnClickListener(v -> showAdminTicketSalesScreen());
        findViewById(R.id.navAdminUsersFromEvents).setOnClickListener(v -> showAdminUsersScreen());
        loadAdminEvents(selectedStatus);
    }

    private void setupAdminEventFilter(int chipId, String status, String selectedStatus) {
        TextView chip = findViewById(chipId);
        boolean selected = status.equals(selectedStatus);
        chip.setBackgroundResource(selected ? R.drawable.admin_events_filter_selected : R.drawable.admin_events_filter_unselected);
        chip.setTextColor(getColor(selected ? R.color.white : R.color.evently_ink));
        chip.setOnClickListener(v -> showAdminEventsScreen(status));
    }

    private void scrollToSelectedAdminEventFilter(String selectedStatus) {
        HorizontalScrollView filterScroll = findViewById(R.id.adminEventsFilterScroll);
        int selectedChipId;
        switch (selectedStatus) {
            case "published":
                selectedChipId = R.id.filterPublished;
                break;
            case "draft":
                selectedChipId = R.id.filterDraft;
                break;
            case "completed":
                selectedChipId = R.id.filterCompleted;
                break;
            case "archived":
                selectedChipId = R.id.filterArchived;
                break;
            default:
                selectedChipId = R.id.filterAll;
                break;
        }
        View selectedChip = findViewById(selectedChipId);
        filterScroll.post(() -> {
            int targetX = Math.max(0, selectedChip.getLeft() - dp(8));
            filterScroll.smoothScrollTo(targetX, 0);
        });
    }

    private void loadAdminEvents(String status) {
        LinearLayout list = findViewById(R.id.adminEventsList);
        list.removeAllViews();

        firestore.collection("events")
                .get()
                .addOnSuccessListener(snapshot -> {
                    list.removeAllViews();
                    if (snapshot.isEmpty()) {
                        TextView empty = new TextView(this);
                        empty.setText(R.string.event_empty_state);
                        empty.setBackgroundResource(R.drawable.admin_event_card_background);
                        empty.setTextColor(getColor(R.color.evently_muted));
                        empty.setTextSize(15);
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(18), dp(28), dp(18), dp(28));
                        list.addView(empty);
                        return;
                    }

                    int addedCount = 0;
            for (com.google.firebase.firestore.DocumentSnapshot document
                    : sortedEventDocuments(snapshot.getDocuments())) {
                        String title = safeString(document.getString("title"), "Dogadjaj bez naziva");
                        String category = safeString(document.getString("category"), "Bez kategorije");
                        String date = safeString(document.getString("date"), "Datum nije dodat");
                        String time = safeString(document.getString("time"), "");
                        String venueName = safeString(document.getString("venueName"), "Lokacija nije dodata");
                        String eventStatus = safeString(document.getString("status"), status);
                        if (isEventCompleted(date, time) && !"completed".equals(eventStatus)) {
                            eventStatus = "completed";
                            firestore.collection("events").document(document.getId())
                                    .update("status", "completed", "updatedAt", FieldValue.serverTimestamp())
                                    .addOnFailureListener(this::showFriendlyError);
                        }
                        if (!"all".equals(status) && !status.equals(eventStatus)) {
                            continue;
                        }
                        if (!matchesAdminEventSearch(title, category, venueName)) {
                            continue;
                        }
                        if (!matchesDateFilter(date, time, adminEventsDateFilter)) {
                            continue;
                        }
                        addAdminEventRow(list, document.getId(), title, category, date, time, venueName, document.getString("imageUri"), eventStatus);
                        addedCount++;
                    }

                    if (addedCount == 0) {
                        TextView empty = new TextView(this);
                        empty.setText(R.string.event_empty_state);
                        empty.setBackgroundResource(R.drawable.admin_event_card_background);
                        empty.setTextColor(getColor(R.color.evently_muted));
                        empty.setTextSize(15);
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(18), dp(28), dp(18), dp(28));
                        list.addView(empty);
                    }
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private boolean matchesAdminEventSearch(String title, String category, String venueName) {
        String term = adminEventsSearchTerm == null ? "" : adminEventsSearchTerm.trim().toLowerCase();
        if (term.isEmpty()) {
            return true;
        }
        return title.toLowerCase().contains(term)
                || category.toLowerCase().contains(term)
                || venueName.toLowerCase().contains(term);
    }

    private void ensurePerformerExists(String performerName) {
        String name = performerName == null ? "" : performerName.trim();
        if (name.isEmpty()) return;
        firestore.collection("performers")
                .whereEqualTo("normalizedName", name.toLowerCase(Locale.ROOT))
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.isEmpty()) return;
                    Map<String, Object> performer = new HashMap<>();
                    performer.put("name", name);
                    performer.put("normalizedName", name.toLowerCase(Locale.ROOT));
                    performer.put("createdAt", FieldValue.serverTimestamp());
                    FirebaseUser user = auth.getCurrentUser();
                    if (user != null) performer.put("createdBy", user.getUid());
                    firestore.collection("performers").add(performer)
                            .addOnFailureListener(this::showFriendlyError);
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void showAdminUsersScreen() {
        setContentView(R.layout.activity_admin_users);
        applySystemBarPadding(findViewById(R.id.adminUsersRoot));
        findViewById(R.id.adminUsersNavDashboard).setOnClickListener(v ->
                showAdminHomeScreen(currentFirstName));
        findViewById(R.id.adminUsersNavEvents).setOnClickListener(v ->
                showAdminEventsScreen("all"));
        findViewById(R.id.adminUsersNavTickets).setOnClickListener(v -> showAdminTicketSalesScreen());
        findViewById(R.id.adminUsersNavProfile).setOnClickListener(v -> showProfileScreen());
        EditText search = findViewById(R.id.adminUsersSearch);
        search.setText(adminUsersSearchTerm);
        search.setSelection(search.length());
        search.addTextChangedListener(new SimpleTextWatcher() {
            @Override
            public void afterTextChanged(Editable editable) {
                adminUsersSearchTerm = editable.toString();
                loadAdminUsers();
            }
        });
        loadAdminUsers();
    }

    private void loadAdminUsers() {
        LinearLayout list = findViewById(R.id.adminUsersList);
        if (list == null) return;
        firestore.collection("users").get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.adminUsersList) != list) return;
                    list.removeAllViews();
                    int count = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot user : snapshot.getDocuments()) {
                        if (!"user".equals(safeString(user.getString("role"), "user"))) continue;
                        String firstName = safeString(user.getString("firstName"), "");
                        String lastName = safeString(user.getString("lastName"), "");
                        String name = (firstName + " " + lastName).trim();
                        if (name.isEmpty()) name = "Korisnik";
                        String email = safeString(user.getString("email"), "");
                        String term = adminUsersSearchTerm.trim().toLowerCase(Locale.ROOT);
                        if (!term.isEmpty()
                                && !name.toLowerCase(Locale.ROOT).contains(term)
                                && !email.toLowerCase(Locale.ROOT).contains(term)) continue;
                        addAdminUserCard(list, user.getId(), name, email,
                                Boolean.TRUE.equals(user.getBoolean("blocked")));
                        count++;
                    }
                    if (count == 0) {
                        TextView empty = userEventText(getString(R.string.admin_users_empty),
                                15, R.color.evently_muted, false);
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(18), dp(34), dp(18), dp(34));
                        empty.setBackgroundResource(R.drawable.admin_event_card_background);
                        list.addView(empty);
                    }
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void addAdminUserCard(LinearLayout list, String userId, String name,
                                  String email, boolean blocked) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(13));
        card.setLayoutParams(params);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(17), dp(15), dp(17), dp(15));
        card.setBackgroundResource(R.drawable.admin_event_card_background);

        TextView avatar = userEventText(name.substring(0, 1).toUpperCase(), 19,
                R.color.white, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackgroundResource(R.drawable.home_profile_avatar);
        avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(13), 0, dp(8), 0);
        info.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView nameView = userEventText(name, 17, R.color.evently_ink, true);
        TextView emailView = userEventText(email, 13, R.color.evently_muted, false);
        emailView.setPadding(0, dp(4), 0, 0);
        info.addView(nameView);
        info.addView(emailView);
        TextView status = userEventText(getString(blocked
                        ? R.string.admin_user_blocked : R.string.admin_user_active),
                12, blocked ? R.color.evently_error : R.color.evently_success, true);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(9), dp(6), dp(9), dp(6));
        card.addView(avatar);
        card.addView(info);
        card.addView(status);
        card.setOnClickListener(v -> showAdminUserDetails(userId));
        list.addView(card);
    }

    private void showAdminUserDetails(String userId) {
        setContentView(R.layout.activity_admin_user_details);
        applySystemBarPadding(findViewById(R.id.adminUserDetailsRoot));
        findViewById(R.id.adminUserDetailsBack).setOnClickListener(v -> showAdminUsersScreen());
        firestore.collection("users").document(userId).get()
                .addOnSuccessListener(user -> {
                    if (!user.exists() || findViewById(R.id.adminUserDetailsName) == null) return;
                    String firstName = safeString(user.getString("firstName"), "");
                    String lastName = safeString(user.getString("lastName"), "");
                    String name = (firstName + " " + lastName).trim();
                    if (name.isEmpty()) name = "Korisnik";
                    ((TextView) findViewById(R.id.adminUserDetailsName)).setText(name);
                    ((TextView) findViewById(R.id.adminUserDetailsEmail)).setText(
                            safeString(user.getString("email"), ""));
                    ((TextView) findViewById(R.id.adminUserDetailsInitial)).setText(
                            name.substring(0, 1).toUpperCase());
                    com.google.firebase.Timestamp joined = user.getTimestamp("createdAt");
                    String joinedText = joined == null ? "—" :
                            new SimpleDateFormat("dd.MM.yyyy.", Locale.getDefault())
                                    .format(joined.toDate());
                    ((TextView) findViewById(R.id.adminUserDetailsJoined)).setText(
                            getString(R.string.admin_user_joined, joinedText));
                    String imageUri = user.getString("profileImageUri");
                    if (imageUri != null && !imageUri.trim().isEmpty()) {
                        ImageView image = findViewById(R.id.adminUserDetailsImage);
                        image.setImageURI(Uri.parse(imageUri));
                        image.setVisibility(View.VISIBLE);
                        findViewById(R.id.adminUserDetailsInitial).setVisibility(View.GONE);
                    }
                    boolean blocked = Boolean.TRUE.equals(user.getBoolean("blocked"));
                    bindAdminUserBlockButton(userId, blocked);
                    loadAdminUserPurchaseStats(userId);
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void loadAdminUserPurchaseStats(String userId) {
        firestore.collection("tickets").whereEqualTo("userId", userId).get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.adminUserDetailsTickets) == null) return;
                    int tickets = 0;
                    Set<String> events = new java.util.HashSet<>();
                    Map<String, AdminUserPurchaseGroup> purchases = new LinkedHashMap<>();
                    for (com.google.firebase.firestore.DocumentSnapshot ticket : snapshot.getDocuments()) {
                        int quantity = Math.max(1, readInteger(ticket.get("quantity")));
                        tickets += quantity;
                        String eventId = ticket.getString("eventId");
                        if (eventId != null) {
                            events.add(eventId);
                            AdminUserPurchaseGroup group = purchases.get(eventId);
                            if (group == null) {
                                group = new AdminUserPurchaseGroup(eventId);
                                group.title = safeString(ticket.getString("eventTitle"), "Događaj");
                                group.date = safeString(ticket.getString("eventDate"), "");
                                group.time = safeString(ticket.getString("eventTime"), "");
                                group.venue = safeString(ticket.getString("venueName"), "");
                                purchases.put(eventId, group);
                            }
                            group.quantity += quantity;
                        }
                    }
                    ((TextView) findViewById(R.id.adminUserDetailsTickets)).setText(
                            getString(R.string.admin_user_tickets, tickets));
                    ((TextView) findViewById(R.id.adminUserDetailsEvents)).setText(
                            getString(R.string.admin_user_events, events.size()));
                    loadAdminUserPurchasedEventDetails(purchases);
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void loadAdminUserPurchasedEventDetails(
            Map<String, AdminUserPurchaseGroup> purchases) {
        LinearLayout list = findViewById(R.id.adminUserPurchasedEventsList);
        if (list == null) return;
        list.removeAllViews();
        if (purchases.isEmpty()) {
            TextView empty = userEventText(getString(R.string.admin_user_no_events),
                    14, R.color.evently_muted, false);
            empty.setPadding(dp(16), dp(22), dp(16), dp(22));
            empty.setGravity(Gravity.CENTER);
            empty.setBackgroundResource(R.drawable.admin_event_card_background);
            list.addView(empty);
            return;
        }
        final int[] remaining = {purchases.size()};
        for (AdminUserPurchaseGroup group : purchases.values()) {
            firestore.collection("events").document(group.eventId).get()
                    .addOnSuccessListener(event -> {
                        if (event.exists()) {
                            group.title = safeString(event.getString("title"), group.title);
                            group.performer = safeString(event.getString("performer"), group.title);
                            group.category = safeString(event.getString("category"), "Bez kategorije");
                            group.date = safeString(event.getString("date"), group.date);
                            group.time = safeString(event.getString("time"), group.time);
                            group.venue = safeString(event.getString("venueName"), group.venue);
                        }
                    })
                    .addOnCompleteListener(task -> {
                        remaining[0]--;
                        if (remaining[0] == 0) {
                            renderAdminUserPurchasedEvents(list, purchases.values());
                        }
                    });
        }
    }

    private void renderAdminUserPurchasedEvents(LinearLayout list,
            java.util.Collection<AdminUserPurchaseGroup> purchases) {
        if (findViewById(R.id.adminUserPurchasedEventsList) != list) return;
        list.removeAllViews();
        List<AdminUserPurchaseGroup> sorted = new ArrayList<>(purchases);
        sorted.sort((first, second) -> compareEventDates(
                first.date, first.time, second.date, second.time));
        for (AdminUserPurchaseGroup group : sorted) {
            LinearLayout card = new LinearLayout(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(0, 0, 0, dp(12));
            card.setLayoutParams(params);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(17), dp(16), dp(17), dp(16));
            card.setBackgroundResource(R.drawable.admin_event_card_background);
            TextView title = userEventText(group.title, 18, R.color.evently_ink, true);
            TextView performer = userEventText(
                    getString(R.string.admin_user_event_performer,
                            safeString(group.performer, group.title)),
                    13, R.color.evently_purple, true);
            performer.setPadding(0, dp(6), 0, 0);
            TextView category = userEventText(
                    getString(R.string.admin_user_event_category,
                            safeString(group.category, "Bez kategorije")),
                    13, R.color.evently_muted, false);
            category.setPadding(0, dp(5), 0, 0);
            TextView meta = userEventText(
                    group.date + (group.time.isEmpty() ? "" : " • " + group.time)
                            + (group.venue.isEmpty() ? "" : "\n" + group.venue),
                    13, R.color.evently_muted, false);
            meta.setPadding(0, dp(6), 0, 0);
            TextView count = userEventText(
                    getString(R.string.admin_user_event_tickets, group.quantity),
                    14, R.color.evently_purple, true);
            count.setPadding(0, dp(10), 0, 0);
            card.addView(title);
            card.addView(performer);
            card.addView(category);
            card.addView(meta);
            card.addView(count);
            list.addView(card);
        }
    }

    private void bindAdminUserBlockButton(String userId, boolean blocked) {
        MaterialButton button = findViewById(R.id.adminUserBlockButton);
        button.setText(blocked ? R.string.admin_user_unblock : R.string.admin_user_block);
        button.setBackgroundTintList(ColorStateList.valueOf(getColor(
                blocked ? R.color.evently_success : R.color.evently_error)));
        button.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(blocked ? R.string.admin_user_unblock : R.string.admin_user_block)
                .setMessage(blocked ? R.string.admin_user_unblock : R.string.admin_user_block)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) ->
                        firestore.collection("users").document(userId)
                                .update("blocked", !blocked, "blockedAt",
                                        !blocked ? FieldValue.serverTimestamp() : FieldValue.delete())
                                .addOnSuccessListener(unused -> {
                                    Toast.makeText(this, R.string.admin_user_status_changed,
                                            Toast.LENGTH_SHORT).show();
                                    showAdminUserDetails(userId);
                                }).addOnFailureListener(this::showFriendlyError))
                .show());
    }

    private void showAdminEventDetailsScreen(String eventId) {
        setContentView(R.layout.activity_admin_event_details);
        applySystemBarPadding(findViewById(R.id.adminEventDetailsRoot));

        findViewById(R.id.detailsBackButton).setOnClickListener(v -> showAdminEventsScreen(adminEventsSelectedStatus));
        findViewById(R.id.navAdminDetailsDashboard).setOnClickListener(v -> showAdminHomeScreen(currentFirstName));
        findViewById(R.id.navAdminDetailsEvents).setOnClickListener(v -> showAdminEventsScreen(adminEventsSelectedStatus));
        findViewById(R.id.navAdminDetailsTickets).setOnClickListener(v -> showAdminTicketSalesScreen());
        findViewById(R.id.navAdminDetailsUsers).setOnClickListener(v -> showAdminUsersScreen());
        findViewById(R.id.navAdminDetailsProfile).setOnClickListener(v -> showProfileScreen());

        firestore.collection("events").document(eventId)
                .get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) {
                        showAdminEventsScreen(adminEventsSelectedStatus);
                        return;
                    }

                    String status = safeString(document.getString("status"), "draft");
                    String date = safeString(document.getString("date"), "");
                    String time = safeString(document.getString("time"), "");
                    if (isEventCompleted(date, time) && !"completed".equals(status)) {
                        firestore.collection("events").document(eventId)
                                .update("status", "completed", "updatedAt", FieldValue.serverTimestamp())
                                .addOnSuccessListener(unused -> Toast.makeText(this, R.string.details_completed_auto, Toast.LENGTH_SHORT).show())
                                .addOnFailureListener(this::showFriendlyError);
                        status = "completed";
                    }

                    bindAdminEventDetails(eventId, document, status);
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private void bindAdminEventDetails(String eventId, com.google.firebase.firestore.DocumentSnapshot document, String status) {
        String title = safeString(document.getString("title"), "Dogadjaj bez naziva");
        String category = safeString(document.getString("category"), "Bez kategorije");
        String description = safeString(document.getString("description"), "Opis dogadjaja nije dodat.");
        String date = safeString(document.getString("date"), "Datum nije dodat");
        String time = safeString(document.getString("time"), "");
        String venueName = safeString(document.getString("venueName"), "Lokacija nije dodata");
        String venueCity = safeString(document.getString("venueCity"), "");
        String venueType = safeString(document.getString("venueType"), "");
        String imageUri = document.getString("imageUri");
        String performer = document.getString("performer");

        ImageView hero = findViewById(R.id.detailsHeroImage);
        ImageView poster = findViewById(R.id.detailsPosterImage);
        bindEventImage(hero, imageUri, 0);
        bindEventImage(poster, imageUri, dp(14));

        ((TextView) findViewById(R.id.detailsTitle)).setText(title);
        ((TextView) findViewById(R.id.detailsCategory)).setText(localizedCategory(category));
        ((TextView) findViewById(R.id.detailsDate)).setText(getString(R.string.event_date_value, date + (time.isEmpty() ? "" : ", " + time)));
        ((TextView) findViewById(R.id.detailsVenue)).setText(getString(R.string.event_location_value, venueName));
        ((TextView) findViewById(R.id.detailsDescription)).setText(description);
        ((TextView) findViewById(R.id.detailsDateRowValue)).setText(getString(R.string.event_date_time_value, date + (time.isEmpty() ? "" : ", " + time)));
        ((TextView) findViewById(R.id.detailsLocationRowValue)).setText(getString(R.string.event_location_value, venueName + (venueCity.isEmpty() ? "" : ", " + venueCity)));
        ((TextView) findViewById(R.id.detailsCategoryRowValue)).setText(getString(R.string.event_category_value, localizedCategory(category)));
        TextView performerRow = findViewById(R.id.detailsPerformerRowValue);
        if (performer != null && !performer.trim().isEmpty()) {
            performerRow.setText(getString(R.string.event_performer_value, performer));
            performerRow.setVisibility(View.VISIBLE);
        }
        ((TextView) findViewById(R.id.detailsVenueTypeRowValue)).setText(getString(R.string.event_venue_type_value, venueTypeLabel(venueType)));

        TextView statusView = findViewById(R.id.detailsStatus);
        statusView.setText(statusLabel(status));
        statusView.setBackgroundResource(statusBackground(status));
        statusView.setTextColor(statusTextColor(status));
        setupEventDetailsEditAction(eventId, status);

        int capacity = readInteger(document.get("venueCapacity"));
        int sold = Math.max(0, readInteger(document.get("soldTickets")));
        int percent = capacity > 0 ? Math.min(100, Math.round((sold * 100f) / capacity)) : 0;
        ((TextView) findViewById(R.id.detailsTicketsSold)).setText(sold + " / " + (capacity > 0 ? capacity : 0));
        ((TextView) findViewById(R.id.detailsProgress)).setText(percent + "%");
        ((TextView) findViewById(R.id.detailsRevenue)).setText(safeString(document.getString("revenue"), "0 RSD"));

        Object ticketsObject = document.get("tickets");
        renderEventDetailsTickets(ticketsObject);
        setupEventDetailsActions(eventId, status);
    }

    private void setupEventDetailsEditAction(String eventId, String status) {
        TextView editButton = findViewById(R.id.detailsEditButton);
        boolean canEdit = "draft".equals(status);
        editButton.setEnabled(canEdit);
        editButton.setAlpha(canEdit ? 1f : 0.55f);
        editButton.setOnClickListener(canEdit ? v -> showCreateEventScreen(eventId) : null);
    }

    private void bindEventImage(ImageView imageView, String imageUri, int fallbackPadding) {
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        imageView.setPadding(0, 0, 0, 0);
        if (imageUri != null && !imageUri.trim().isEmpty()) {
            imageView.setImageURI(Uri.parse(imageUri));
        } else {
            imageView.setImageResource(R.drawable.create_event_tickets_illustration);
            imageView.setPadding(fallbackPadding, fallbackPadding, fallbackPadding, fallbackPadding);
        }
    }

    @SuppressWarnings("unchecked")
    private void renderEventDetailsTickets(Object ticketsObject) {
        LinearLayout list = findViewById(R.id.detailsTicketsList);
        list.removeAllViews();
        if (!(ticketsObject instanceof Map)) {
            addTicketDetailRow(list, getString(R.string.ticket_generic), getString(R.string.ticket_price_missing));
            return;
        }

        Map<String, Object> tickets = (Map<String, Object>) ticketsObject;
        String mode = safeString((String) tickets.get("mode"), "");
        if ("seated".equals(mode) && tickets.get("zonePrices") instanceof Map) {
            Map<String, Object> zonePrices = (Map<String, Object>) tickets.get("zonePrices");
            addTicketDetailRow(list, localizedTicketName("VIP"), priceText(zonePrices.get("vip"), zonePrices.get("VIP")));
            addTicketDetailRow(list, localizedTicketName("Parter"), priceText(zonePrices.get("parter"), zonePrices.get("Parter")));
            addTicketDetailRow(list, localizedTicketName("Balkon"), priceText(zonePrices.get("balcony"), zonePrices.get("Balkon")));
            return;
        }

        addTicketDetailRow(list, getString(R.string.ticket_regular), priceText(tickets.get("price")));
        String capacity = safeString(String.valueOf(tickets.get("capacity")), "");
        if (!capacity.isEmpty() && !"null".equals(capacity)) {
            addTicketDetailRow(list, getString(R.string.ticket_capacity), capacity);
        }
    }

    private String priceText(Object... values) {
        for (Object value : values) {
            String text = cleanValue(value);
            if (!text.isEmpty()) {
                return text + " RSD";
            }
        }
        return "0 RSD";
    }

    private String cleanValue(Object... values) {
        for (Object value : values) {
            if (value == null) {
                continue;
            }
            String text = String.valueOf(value).trim();
            if (!text.isEmpty() && !"null".equalsIgnoreCase(text)) {
                return text;
            }
        }
        return "";
    }

    private void addTicketDetailRow(LinearLayout list, String title, String value) {
        LinearLayout row = new LinearLayout(this);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        rowParams.setMargins(0, 0, 0, dp(10));
        row.setLayoutParams(rowParams);
        row.setBackgroundResource(R.drawable.admin_event_card_background);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView name = new TextView(this);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        name.setText(title);
        name.setTextColor(getColor(R.color.evently_ink));
        name.setTextSize(14);
        name.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView price = new TextView(this);
        price.setText(value);
        price.setTextColor(getColor(R.color.evently_purple));
        price.setTextSize(14);
        price.setTypeface(null, android.graphics.Typeface.BOLD);

        row.addView(name);
        row.addView(price);
        list.addView(row);
    }

    private void setupEventDetailsActions(String eventId, String status) {
        TextView publishButton = findViewById(R.id.detailsPublishButton);
        TextView archiveButton = findViewById(R.id.detailsArchiveButton);

        boolean canPublish = "draft".equals(status);
        boolean canArchive = "published".equals(status);
        setDetailsActionState(publishButton, canPublish);
        setDetailsActionState(archiveButton, canArchive);

        publishButton.setOnClickListener(canPublish
                ? v -> updateEventStatus(eventId, "published", R.string.details_published_success)
                : null);
        archiveButton.setOnClickListener(canArchive
                ? v -> updateEventStatus(eventId, "archived", R.string.details_archived_success)
                : null);
    }

    private void setDetailsActionState(TextView button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.72f);
        button.setBackgroundResource(enabled ? R.drawable.admin_events_primary_button : R.drawable.admin_event_details_action_disabled);
        button.setTextColor(getColor(enabled ? R.color.white : R.color.evently_muted));
    }

    private void updateEventStatus(String eventId, String status, int successMessage) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", status);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        if ("published".equals(status)) {
            updates.put("saleStatus", "active");
            updates.put("saleStartsAt", FieldValue.serverTimestamp());
            updates.put("publishedAt", FieldValue.serverTimestamp());
        } else if ("archived".equals(status)) {
            updates.put("saleStatus", "ended");
        }
        firestore.collection("events").document(eventId)
                .update(updates)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
                    showAdminEventDetailsScreen(eventId);
                })
                .addOnFailureListener(this::showFriendlyError);
    }

    private boolean isEventCompleted(String date, String time) {
        Date eventDate = parseEventDate(date, time);
        if (eventDate == null) {
            return false;
        }
        return eventDate.before(new Date());
    }

    private boolean isTicketSaleOpen(
            com.google.firebase.firestore.DocumentSnapshot event) {
        String saleStatus = event.getString("saleStatus");
        // Events created before sale scheduling was introduced remain available.
        if (saleStatus == null || "active".equals(saleStatus)) {
            return true;
        }
        if (!"scheduled".equals(saleStatus)) {
            return false;
        }
        Timestamp startsAt = event.getTimestamp("saleStartsAt");
        return startsAt != null && startsAt.toDate().getTime() <= System.currentTimeMillis();
    }

    private void scheduleNextSaleRefresh(
            List<com.google.firebase.firestore.DocumentSnapshot> events,
            Runnable refresh,
            int requiredViewId) {
        if (pendingSaleRefresh != null) {
            saleRefreshHandler.removeCallbacks(pendingSaleRefresh);
            pendingSaleRefresh = null;
        }
        long now = System.currentTimeMillis();
        long nextStart = Long.MAX_VALUE;
        for (com.google.firebase.firestore.DocumentSnapshot event : events) {
            if (!"scheduled".equals(event.getString("saleStatus"))) continue;
            Timestamp startsAt = event.getTimestamp("saleStartsAt");
            if (startsAt == null) continue;
            long startsAtMillis = startsAt.toDate().getTime();
            if (startsAtMillis > now && startsAtMillis < nextStart) {
                nextStart = startsAtMillis;
            }
        }
        if (nextStart == Long.MAX_VALUE) return;

        pendingSaleRefresh = () -> {
            pendingSaleRefresh = null;
            if (findViewById(requiredViewId) != null) {
                refresh.run();
            }
        };
        saleRefreshHandler.postDelayed(pendingSaleRefresh,
                Math.max(250L, nextStart - now + 250L));
    }

    private Date parseEventDate(String date, String time) {
        String cleanDate = date == null ? "" : date.trim().replace(" ", "");
        String cleanTime = time == null || time.trim().isEmpty() ? "23:59" : time.trim();
        String[] patterns = {"dd.MM.yyyy. HH:mm", "dd.MM.yyyy HH:mm", "dd/MM/yyyy HH:mm", "yyyy-MM-dd HH:mm"};
        for (String pattern : patterns) {
            try {
                return new SimpleDateFormat(pattern, Locale.US).parse(cleanDate + " " + cleanTime);
            } catch (ParseException ignored) {
            }
        }
        return null;
    }

    private int readInteger(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        if (value instanceof String) {
            try {
                return Integer.parseInt(((String) value).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return 0;
    }

    private String venueTypeLabel(String venueType) {
        if ("seated".equals(venueType)) {
            return getString(R.string.venue_seated);
        }
        if ("standing".equals(venueType)) {
            return getString(R.string.venue_standing);
        }
        return "";
    }

    private void addAdminEventRow(LinearLayout list, String eventId, String title, String category, String date, String time, String venueName, String imageUri, String status) {
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, dp(14));
        card.setLayoutParams(params);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(v -> showAdminEventDetailsScreen(eventId));

        ImageView thumbnail = new ImageView(this);
        LinearLayout.LayoutParams thumbnailParams = new LinearLayout.LayoutParams(dp(96), dp(108));
        thumbnailParams.setMargins(0, 0, dp(12), 0);
        thumbnail.setLayoutParams(thumbnailParams);
        thumbnail.setBackgroundResource(R.drawable.admin_event_thumbnail_background);
        thumbnail.setClipToOutline(true);
        thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (imageUri != null && !imageUri.trim().isEmpty()) {
            thumbnail.setImageURI(Uri.parse(imageUri));
        } else {
            thumbnail.setImageResource(R.drawable.create_event_tickets_illustration);
            thumbnail.setPadding(dp(14), dp(14), dp(14), dp(14));
        }

        LinearLayout content = new LinearLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        content.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView titleView = new TextView(this);
        titleView.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        titleView.setText(title);
        titleView.setTextColor(getColor(R.color.evently_ink));
        titleView.setTextSize(18);
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);

        TextView statusView = new TextView(this);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(28)
        );
        statusParams.setMargins(dp(8), 0, 0, 0);
        statusView.setLayoutParams(statusParams);
        statusView.setBackgroundResource(statusBackground(status));
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(dp(10), 0, dp(10), 0);
        statusView.setText(statusLabel(status));
        statusView.setTextColor(statusTextColor(status));
        statusView.setTextSize(12);
        statusView.setTypeface(null, android.graphics.Typeface.BOLD);

        titleRow.addView(titleView);
        titleRow.addView(statusView);

        TextView dateView = new TextView(this);
        dateView.setText(getString(R.string.event_date_value, date + (time.isEmpty() ? "" : ", " + time)));
        dateView.setTextColor(getColor(R.color.evently_muted));
        dateView.setTextSize(13);
        dateView.setPadding(0, dp(6), 0, 0);
        dateView.setSingleLine(true);
        dateView.setEllipsize(TextUtils.TruncateAt.END);

        TextView venueView = new TextView(this);
        venueView.setText(getString(R.string.event_location_value, venueName));
        venueView.setTextColor(getColor(R.color.evently_muted));
        venueView.setTextSize(13);
        venueView.setPadding(0, dp(5), 0, 0);
        venueView.setSingleLine(true);
        venueView.setEllipsize(TextUtils.TruncateAt.END);

        TextView metaView = new TextView(this);
        metaView.setText(getString(R.string.event_category_value, localizedCategory(category)));
        metaView.setTextColor(getColor(R.color.evently_muted));
        metaView.setTextSize(13);
        metaView.setPadding(0, dp(5), 0, 0);
        metaView.setSingleLine(true);
        metaView.setEllipsize(TextUtils.TruncateAt.END);

        TextView metricView = new TextView(this);
        LinearLayout.LayoutParams metricParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
        );
        metricParams.setMargins(0, dp(10), 0, 0);
        metricView.setLayoutParams(metricParams);
        metricView.setBackgroundResource(R.drawable.admin_events_metric_background);
        metricView.setGravity(Gravity.CENTER_VERTICAL);
        metricView.setPadding(dp(12), 0, dp(12), 0);
        metricView.setText(statusMetric(status));
        metricView.setTextColor(metricTextColor(status));
        metricView.setTextSize(13);
        metricView.setTypeface(null, android.graphics.Typeface.BOLD);
        metricView.setSingleLine(true);
        metricView.setEllipsize(TextUtils.TruncateAt.END);

        content.addView(titleRow);
        content.addView(dateView);
        content.addView(venueView);
        content.addView(metaView);
        content.addView(metricView);
        card.addView(thumbnail);
        card.addView(content);
        list.addView(card);
    }

    private int statusBackground(String status) {
        switch (status) {
            case "published":
                return R.drawable.admin_events_status_published;
            case "completed":
                return R.drawable.admin_events_status_completed;
            case "archived":
                return R.drawable.admin_events_status_archived;
            default:
                return R.drawable.admin_events_status_draft;
        }
    }

    private int statusTextColor(String status) {
        switch (status) {
            case "published":
                return Color.parseColor("#087A46");
            case "completed":
            case "archived":
                return Color.parseColor("#5E5685");
            default:
                return Color.parseColor("#B45B00");
        }
    }

    private int metricTextColor(String status) {
        if ("draft".equals(status)) {
            return Color.parseColor("#B45B00");
        }
        return getColor(R.color.evently_ink);
    }

    private String statusMetric(String status) {
        switch (status) {
            case "published":
                return getString(R.string.metric_published);
            case "completed":
                return getString(R.string.metric_completed);
            case "archived":
                return getString(R.string.metric_archived);
            default:
                return getString(R.string.metric_draft);
        }
    }

    private String statusLabel(String status) {
        switch (status) {
            case "published":
                return getString(R.string.status_published);
            case "completed":
                return getString(R.string.status_completed);
            case "archived":
                return getString(R.string.status_archived);
            default:
                return getString(R.string.status_draft);
        }
    }

    private String safeString(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private String localizedCategory(String value) {
        if ("koncert".equalsIgnoreCase(value) || "concert".equalsIgnoreCase(value)) {
            return getString(R.string.category_concert);
        }
        if ("predstava".equalsIgnoreCase(value) || "theatre".equalsIgnoreCase(value)) {
            return getString(R.string.category_theatre);
        }
        if ("utakmica".equalsIgnoreCase(value) || "match".equalsIgnoreCase(value)) {
            return getString(R.string.category_match);
        }
        return value;
    }

    private String localizedTicketName(String value) {
        if ("Regularna karta".equalsIgnoreCase(value) || "Regular ticket".equalsIgnoreCase(value)) {
            return getString(R.string.ticket_regular);
        }
        if ("Parter".equalsIgnoreCase(value) || "Floor".equalsIgnoreCase(value)) {
            return getString(R.string.seat_zone_parter);
        }
        if ("Balkon".equalsIgnoreCase(value) || "Balcony".equalsIgnoreCase(value)) {
            return getString(R.string.seat_zone_balcony);
        }
        return value;
    }

    private String localizedSeatDescription(String value) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?:Red|Row)\\s+(\\d+),\\s*(?:sedište|sediste|seat)\\s+(\\d+)",
                        java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(value);
        if (!matcher.matches()) return value;
        return getString(R.string.seat_row_number,
                Integer.parseInt(matcher.group(1)),
                Integer.parseInt(matcher.group(2)));
    }

    private String localizedVenueMeta(VenueOption venue) {
        return getString(R.string.venue_capacity, venue.city,
                venue.isSeated() ? getString(R.string.venue_seated)
                        : getString(R.string.venue_standing),
                venue.capacity);
    }

    private String localizedVenueDisplay(VenueOption venue) {
        return venue.name + " - " + venue.city + " - "
                + (venue.isSeated() ? getString(R.string.venue_seated)
                : getString(R.string.venue_standing));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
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
        String[] monthNames = new DateFormatSymbols(Locale.getDefault()).getMonths();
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

        FirebaseUser user = auth.getCurrentUser();
        bindUserProfileHeader(user);
        resetUserProfileStats();
        loadUserProfileData(user);
        applyProfileMode();

        findViewById(R.id.profileUserMenuEdit).setOnClickListener(v -> showEditProfileScreen());
        View homeNav = findViewById(R.id.profileNavHome);
        if (homeNav != null) {
            homeNav.setOnClickListener(v -> showHomeScreen(currentFirstName));
        }
        findViewById(R.id.profileNavEvents).setOnClickListener(v -> showUserEventsScreen("all"));
        findViewById(R.id.profileNavTickets).setOnClickListener(v -> showUserTicketsScreen());
        findViewById(R.id.profileNavFavorites).setOnClickListener(v -> showUserFavoritesScreen());
        findViewById(R.id.profileMenuPayment).setOnClickListener(v -> showPaymentMethodsScreen());
        findViewById(R.id.profileMenuSettings).setOnClickListener(v -> showSettingsScreen());
        findViewById(R.id.securityProfileMenuSettings).setOnClickListener(v -> showSettingsScreen());
        findViewById(R.id.adminProfileMenuSettings).setOnClickListener(v -> showSettingsScreen());
        findViewById(R.id.profileViewAllUpcoming).setOnClickListener(v -> {
        });
        findViewById(R.id.logoutButton).setOnClickListener(v -> logoutUser());
    }

    private void applyProfileMode() {
        if ("admin".equals(currentUserRole)) {
            bindAdminProfileMode();
        } else if ("security".equals(currentUserRole)) {
            bindSecurityProfileMode();
        } else {
            bindUserProfileMode();
        }
    }

    private void bindUserProfileMode() {
        findViewById(R.id.profileUpcomingHeader).setVisibility(View.VISIBLE);
        findViewById(R.id.profileUpcomingCard).setVisibility(View.VISIBLE);
        findViewById(R.id.profileUserMenuPrimary).setVisibility(View.VISIBLE);
        findViewById(R.id.profileUserMenuSecondary).setVisibility(View.VISIBLE);
        findViewById(R.id.profileSecurityHistoryCard).setVisibility(View.GONE);
        findViewById(R.id.profileSecurityMenu).setVisibility(View.GONE);
        findViewById(R.id.profileAdminMenuActions).setVisibility(View.GONE);
        findViewById(R.id.profileAdminMenuAccount).setVisibility(View.GONE);
        findViewById(R.id.profileBottomNav).setVisibility(View.VISIBLE);
        findViewById(R.id.adminProfileBottomNav).setVisibility(View.GONE);
        findViewById(R.id.securityProfileBottomNav).setVisibility(View.GONE);
    }

    private void bindAdminProfileMode() {
        findViewById(R.id.profileUpcomingHeader).setVisibility(View.GONE);
        findViewById(R.id.profileUpcomingCard).setVisibility(View.GONE);
        findViewById(R.id.profileUserMenuPrimary).setVisibility(View.GONE);
        findViewById(R.id.profileUserMenuSecondary).setVisibility(View.GONE);
        findViewById(R.id.profileSecurityHistoryCard).setVisibility(View.GONE);
        findViewById(R.id.profileSecurityMenu).setVisibility(View.GONE);
        findViewById(R.id.profileAdminMenuActions).setVisibility(View.VISIBLE);
        findViewById(R.id.profileAdminMenuAccount).setVisibility(View.VISIBLE);
        findViewById(R.id.profileBottomNav).setVisibility(View.INVISIBLE);
        findViewById(R.id.adminProfileBottomNav).setVisibility(View.VISIBLE);
        findViewById(R.id.securityProfileBottomNav).setVisibility(View.GONE);

        ((TextView) findViewById(R.id.profileTier)).setText(R.string.admin_profile_badge);
        ((ImageView) findViewById(R.id.profileTierIcon)).setImageResource(R.drawable.ic_admin_crown);
        ((TextView) findViewById(R.id.profileStatLabelOne)).setText(R.string.admin_profile_stat_events);
        ((TextView) findViewById(R.id.profileStatLabelTwo)).setText(R.string.admin_profile_stat_drafts);
        ((TextView) findViewById(R.id.profileStatLabelThree)).setText(R.string.admin_profile_stat_tickets);
        ((TextView) findViewById(R.id.profileStatLabelFour)).setText(R.string.admin_profile_stat_users);

        findViewById(R.id.adminProfileMenuEvents).setOnClickListener(v -> showAdminEventsScreen("all"));
        findViewById(R.id.adminProfileMenuCreateEvent).setOnClickListener(v -> showCreateEventScreen());
        findViewById(R.id.adminProfileMenuTickets).setOnClickListener(v -> showAdminTicketSalesScreen());
        findViewById(R.id.adminProfileMenuReports).setOnClickListener(v -> Toast.makeText(this, R.string.admin_profile_coming_soon, Toast.LENGTH_SHORT).show());
        findViewById(R.id.adminProfileMenuUsers).setOnClickListener(v -> showAdminUsersScreen());
        findViewById(R.id.adminProfileMenuBlocked).setOnClickListener(v -> Toast.makeText(this, R.string.admin_profile_coming_soon, Toast.LENGTH_SHORT).show());
        findViewById(R.id.adminProfileMenuEdit).setOnClickListener(v -> showEditProfileScreen());
        findViewById(R.id.adminProfileNavDashboard).setOnClickListener(v -> showAdminHomeScreen(currentFirstName));
        findViewById(R.id.adminProfileNavEvents).setOnClickListener(v -> showAdminEventsScreen("all"));
        findViewById(R.id.adminProfileNavTickets).setOnClickListener(v -> showAdminTicketSalesScreen());
        findViewById(R.id.adminProfileNavUsers).setOnClickListener(v -> showAdminUsersScreen());

        loadAdminProfileStats();
    }

    private void bindSecurityProfileMode() {
        findViewById(R.id.profileUpcomingHeader).setVisibility(View.GONE);
        findViewById(R.id.profileUpcomingCard).setVisibility(View.GONE);
        findViewById(R.id.profileUserMenuPrimary).setVisibility(View.GONE);
        findViewById(R.id.profileUserMenuSecondary).setVisibility(View.GONE);
        findViewById(R.id.profileSecurityHistoryCard).setVisibility(View.VISIBLE);
        findViewById(R.id.profileSecurityMenu).setVisibility(View.VISIBLE);
        findViewById(R.id.profileAdminMenuActions).setVisibility(View.GONE);
        findViewById(R.id.profileAdminMenuAccount).setVisibility(View.GONE);
        findViewById(R.id.profileBottomNav).setVisibility(View.INVISIBLE);
        findViewById(R.id.adminProfileBottomNav).setVisibility(View.GONE);
        findViewById(R.id.securityProfileBottomNav).setVisibility(View.VISIBLE);

        ((TextView) findViewById(R.id.profileTier)).setText(R.string.security_profile_badge);
        ((ImageView) findViewById(R.id.profileTierIcon)).setImageResource(R.drawable.ic_security_badge);
        ((TextView) findViewById(R.id.profileStatLabelOne)).setText(R.string.security_profile_stat_events_today);
        ((TextView) findViewById(R.id.profileStatLabelTwo)).setText(R.string.security_profile_stat_scanned);
        ((TextView) findViewById(R.id.profileStatLabelThree)).setText(R.string.security_profile_stat_valid);
        ((TextView) findViewById(R.id.profileStatLabelFour)).setText(R.string.security_profile_stat_denied);

        findViewById(R.id.profileSecurityHistoryCard).setOnClickListener(v -> showSecurityHistoryScreen());
        findViewById(R.id.securityProfileMenuGuide).setOnClickListener(v -> Toast.makeText(this, R.string.admin_profile_coming_soon, Toast.LENGTH_SHORT).show());
        findViewById(R.id.securityProfileMenuEdit).setOnClickListener(v -> showEditProfileScreen());
        findViewById(R.id.securityProfileMenuSettings).setOnClickListener(v -> showSettingsScreen());
        findViewById(R.id.securityProfileMenuHelp).setOnClickListener(v -> Toast.makeText(this, R.string.admin_profile_coming_soon, Toast.LENGTH_SHORT).show());
        findViewById(R.id.securityProfileNavHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.securityProfileNavScan).setOnClickListener(v -> showSecurityScanScreen());
    }

    private void showSettingsScreen() {
        setContentView(R.layout.activity_settings);
        applySystemBarPadding(findViewById(R.id.settingsRoot));
        findViewById(R.id.settingsBack).setOnClickListener(v -> showProfileScreen());

        boolean darkMode = preferences.getBoolean(KEY_DARK_MODE, false);
        SwitchMaterial darkModeSwitch = findViewById(R.id.settingsDarkModeSwitch);
        TextView description = findViewById(R.id.settingsThemeDescription);
        darkModeSwitch.setChecked(darkMode);
        description.setText(darkMode
                ? R.string.settings_dark_active
                : R.string.settings_light_active);
        darkModeSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (checked == preferences.getBoolean(KEY_DARK_MODE, false)) {
                return;
            }
            preferences.edit()
                    .putBoolean(KEY_DARK_MODE, checked)
                    .putBoolean(KEY_REOPEN_SETTINGS, true)
                    .apply();
            AppCompatDelegate.setDefaultNightMode(checked
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO);
        });

        String language = preferences.getString(KEY_LANGUAGE, "sr");
        bindLanguageOption(findViewById(R.id.settingsLanguageSerbian), "sr".equals(language));
        bindLanguageOption(findViewById(R.id.settingsLanguageEnglish), "en".equals(language));
        findViewById(R.id.settingsLanguageSerbian).setOnClickListener(v -> changeLanguage("sr"));
        findViewById(R.id.settingsLanguageEnglish).setOnClickListener(v -> changeLanguage("en"));
    }

    private void bindLanguageOption(TextView option, boolean selected) {
        option.setBackgroundResource(selected
                ? R.drawable.admin_events_filter_selected
                : R.drawable.admin_events_filter_unselected);
        option.setTextColor(selected ? Color.WHITE : getColor(R.color.evently_ink));
    }

    private void changeLanguage(String languageTag) {
        if (languageTag.equals(preferences.getString(KEY_LANGUAGE, "sr"))) return;
        preferences.edit()
                .putString(KEY_LANGUAGE, languageTag)
                .putBoolean(KEY_REOPEN_SETTINGS, true)
                .apply();
        AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(languageTag));
    }

    private void bindUserProfileHeader(FirebaseUser user) {
        TextView userName = findViewById(R.id.profileUserName);
        TextView email = findViewById(R.id.profileEmail);
        TextView avatar = findViewById(R.id.profileScreenAvatar);

        String displayName = currentFirstName == null || currentFirstName.trim().isEmpty() ? "Evently" : currentFirstName;
        userName.setText(displayName);
        avatar.setText(displayName.substring(0, 1).toUpperCase());
        email.setText(user != null && user.getEmail() != null ? user.getEmail() : "");
        if (user != null && user.getPhotoUrl() != null) {
            bindProfileImage(user.getPhotoUrl().toString());
        }
        bindUserTier(0);
    }

    private void bindProfileImage(String imageUri) {
        ImageView image = findViewById(R.id.profileAvatarImage);
        TextView letter = findViewById(R.id.profileScreenAvatar);
        if (image == null || letter == null || imageUri == null || imageUri.trim().isEmpty()) {
            return;
        }
        image.setImageURI(Uri.parse(imageUri));
        image.setVisibility(View.VISIBLE);
        letter.setVisibility(View.GONE);
    }

    private void showEditProfileScreen() {
        setContentView(R.layout.activity_edit_profile);
        applySystemBarPadding(findViewById(R.id.editProfileRoot));

        FirebaseUser user = auth.getCurrentUser();
        selectedProfileImageUri = user != null ? user.getPhotoUrl() : null;
        String displayName = ((TextView) findViewById(R.id.profileUserName)) == null
                ? currentFirstName
                : currentFirstName;

        ((EditText) findViewById(R.id.editProfileNameInput)).setText(displayName);
        ((TextView) findViewById(R.id.editProfileAvatarLetter)).setText(
                displayName == null || displayName.trim().isEmpty() ? "U" : displayName.substring(0, 1).toUpperCase()
        );
        if (selectedProfileImageUri != null) {
            bindEditProfileImage(selectedProfileImageUri.toString());
        }

        if (user != null) {
            firestore.collection("users").document(user.getUid())
                    .get()
                    .addOnSuccessListener(document -> {
                        String firstName = safeString(document.getString("firstName"), currentFirstName);
                        String lastName = safeString(document.getString("lastName"), "");
                        String fullName = (firstName + " " + lastName).trim();
                        if (!fullName.isEmpty()) {
                            ((EditText) findViewById(R.id.editProfileNameInput)).setText(fullName);
                            ((TextView) findViewById(R.id.editProfileAvatarLetter)).setText(firstName.substring(0, 1).toUpperCase());
                        }
                        String profileImageUri = document.getString("profileImageUri");
                        if (profileImageUri != null && !profileImageUri.trim().isEmpty()) {
                            selectedProfileImageUri = Uri.parse(profileImageUri);
                            bindEditProfileImage(profileImageUri);
                        }
                    });
        }

        findViewById(R.id.editProfileBack).setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.editProfileImageButton).setOnClickListener(v ->
                profileImagePickerLauncher.launch(new String[]{"image/*"})
        );
        findViewById(R.id.editProfileSaveButton).setOnClickListener(v -> saveProfileChanges());
    }

    private void bindEditProfileImage(String imageUri) {
        ImageView image = findViewById(R.id.editProfileAvatarImage);
        TextView letter = findViewById(R.id.editProfileAvatarLetter);
        if (image == null || letter == null || imageUri == null || imageUri.trim().isEmpty()) {
            return;
        }
        image.setImageURI(Uri.parse(imageUri));
        image.setVisibility(View.VISIBLE);
        letter.setVisibility(View.GONE);
    }

    private void saveProfileChanges() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            showLoginScreen();
            return;
        }

        EditText nameInput = findViewById(R.id.editProfileNameInput);
        EditText oldPasswordInput = findViewById(R.id.editOldPasswordInput);
        EditText newPasswordInput = findViewById(R.id.editNewPasswordInput);
        EditText confirmPasswordInput = findViewById(R.id.editConfirmPasswordInput);

        String displayName = nameInput.getText().toString().trim();
        String oldPassword = oldPasswordInput.getText().toString();
        String newPassword = newPasswordInput.getText().toString();
        String confirmPassword = confirmPasswordInput.getText().toString();

        if (displayName.isEmpty()) {
            Toast.makeText(this, R.string.required_field_error, Toast.LENGTH_SHORT).show();
            return;
        }

        if (!newPassword.isEmpty() || !confirmPassword.isEmpty()) {
            if (oldPassword.isEmpty()) {
                Toast.makeText(this, R.string.edit_profile_old_password_required, Toast.LENGTH_SHORT).show();
                return;
            }
            if (!newPassword.equals(confirmPassword)) {
                Toast.makeText(this, R.string.confirm_password_error, Toast.LENGTH_SHORT).show();
                return;
            }
            if (!isPasswordValid(newPassword)) {
                Toast.makeText(this, R.string.password_error, Toast.LENGTH_SHORT).show();
                return;
            }
            reauthenticateAndSaveProfile(user, oldPassword, newPassword, displayName);
            return;
        }

        saveProfileData(user, displayName, null);
    }

    private void reauthenticateAndSaveProfile(FirebaseUser user, String oldPassword, String newPassword, String displayName) {
        String email = user.getEmail();
        if (email == null || email.trim().isEmpty()) {
            Toast.makeText(this, R.string.auth_error_generic, Toast.LENGTH_SHORT).show();
            return;
        }

        AuthCredential credential = EmailAuthProvider.getCredential(email, oldPassword);
        user.reauthenticate(credential)
                .addOnSuccessListener(unused -> saveProfileData(user, displayName, newPassword))
                .addOnFailureListener(this::showFriendlyError);
    }

    private void saveProfileData(FirebaseUser user, String displayName, String newPassword) {
        String[] parts = displayName.trim().split("\\s+", 2);
        Map<String, Object> updates = new HashMap<>();
        updates.put("firstName", parts[0]);
        updates.put("lastName", parts.length > 1 ? parts[1] : "");
        updates.put("displayName", displayName);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        if (selectedProfileImageUri != null) {
            updates.put("profileImageUri", selectedProfileImageUri.toString());
        }

        UserProfileChangeRequest.Builder profileBuilder = new UserProfileChangeRequest.Builder()
                .setDisplayName(displayName);
        if (selectedProfileImageUri != null) {
            profileBuilder.setPhotoUri(selectedProfileImageUri);
        }

        user.updateProfile(profileBuilder.build())
                .addOnSuccessListener(profileUnused -> firestore.collection("users").document(user.getUid())
                        .update(updates)
                        .addOnSuccessListener(unused -> {
                            if (newPassword == null) {
                                finishProfileSave(displayName);
                            } else {
                                user.updatePassword(newPassword)
                                        .addOnSuccessListener(passwordUnused -> finishProfileSave(displayName))
                                        .addOnFailureListener(this::showFriendlyError);
                            }
                        })
                        .addOnFailureListener(this::showFriendlyError))
                .addOnFailureListener(this::showFriendlyError);
    }

    private void finishProfileSave(String displayName) {
        currentFirstName = displayName.split("\\s+")[0];
        Toast.makeText(this, R.string.edit_profile_saved, Toast.LENGTH_SHORT).show();
        showProfileScreen();
    }

    private void resetUserProfileStats() {
        ((TextView) findViewById(R.id.profileTicketsCount)).setText("0");
        ((TextView) findViewById(R.id.profileFavoritesCount)).setText("0");
        ((TextView) findViewById(R.id.profileReviewsCount)).setText("0");
        ((TextView) findViewById(R.id.profileUpcomingCount)).setText("0");
        ((TextView) findViewById(R.id.profileUpcomingName)).setText(R.string.profile_no_upcoming_title);
        ((TextView) findViewById(R.id.profileUpcomingMeta)).setText(R.string.profile_no_upcoming_subtitle);
        ((TextView) findViewById(R.id.profileUpcomingTickets)).setText(R.string.profile_no_tickets);
    }

    private void loadUserProfileData(FirebaseUser user) {
        if (user == null) {
            return;
        }

        firestore.collection("users").document(user.getUid())
                .get()
                .addOnSuccessListener(document -> {
                    String firstName = safeString(document.getString("firstName"), currentFirstName);
                    String lastName = safeString(document.getString("lastName"), "");
                    String fullName = (firstName + " " + lastName).trim();
                    if (!fullName.isEmpty()) {
                        currentFirstName = firstName;
                        ((TextView) findViewById(R.id.profileUserName)).setText(fullName);
                        ((TextView) findViewById(R.id.profileScreenAvatar)).setText(firstName.substring(0, 1).toUpperCase());
                    }
                    String email = safeString(document.getString("email"), user.getEmail() == null ? "" : user.getEmail());
                    ((TextView) findViewById(R.id.profileEmail)).setText(email);
                    bindProfileImage(document.getString("profileImageUri"));
                })
                .addOnFailureListener(error -> {
                });

        if ("admin".equals(currentUserRole)) {
            loadAdminProfileStats();
        } else if ("security".equals(currentUserRole)) {
            loadSecurityProfileStats();
        } else {
            loadUserTicketStats(user.getUid());
        }
    }

    private void loadSecurityProfileStats() {
        ((TextView) findViewById(R.id.profileTicketsCount)).setText("0");
        ((TextView) findViewById(R.id.profileFavoritesCount)).setText("0");
        ((TextView) findViewById(R.id.profileReviewsCount)).setText("0");
        ((TextView) findViewById(R.id.profileUpcomingCount)).setText("0");
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        firestore.collection("scanHistory")
                .whereEqualTo("securityId", user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.securityHistoryCount) == null) return;
                    Set<String> eventIds = new java.util.HashSet<>();
                    com.google.firebase.firestore.DocumentSnapshot latest = null;
                    Date latestDate = null;
                    for (com.google.firebase.firestore.DocumentSnapshot scan : snapshot.getDocuments()) {
                        String eventId = scan.getString("eventId");
                        if (eventId != null) eventIds.add(eventId);
                        com.google.firebase.Timestamp timestamp = scan.getTimestamp("scannedAt");
                        if (timestamp != null && (latestDate == null
                                || timestamp.toDate().after(latestDate))) {
                            latestDate = timestamp.toDate();
                            latest = scan;
                        }
                    }
                    ((TextView) findViewById(R.id.profileTicketsCount))
                            .setText(String.valueOf(eventIds.size()));
                    ((TextView) findViewById(R.id.profileFavoritesCount))
                            .setText(String.valueOf(snapshot.size()));
                    ((TextView) findViewById(R.id.profileReviewsCount))
                            .setText(String.valueOf(snapshot.size()));
                    ((TextView) findViewById(R.id.securityHistoryCount))
                            .setText(getString(R.string.security_history_count, snapshot.size()));
                    if (latest != null) {
                        ((TextView) findViewById(R.id.securityHistorySubtitle)).setText(
                                getString(R.string.security_history_latest,
                                        safeString(latest.getString("eventTitle"), "Događaj"),
                                        safeString(latest.getString("section"), "—"),
                                        safeString(latest.getString("row"), "—"),
                                        safeString(latest.getString("seat"), "—")));
                    }
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void showSecurityHistoryScreen() {
        setContentView(R.layout.activity_security_history);
        applySystemBarPadding(findViewById(R.id.securityHistoryRoot));
        findViewById(R.id.securityHistoryBack).setOnClickListener(v -> showProfileScreen());
        findViewById(R.id.securityHistoryNavHome).setOnClickListener(v -> showHomeScreen(currentFirstName));
        findViewById(R.id.securityHistoryNavScan).setOnClickListener(v -> showSecurityScanScreen());
        findViewById(R.id.securityHistoryNavProfile).setOnClickListener(v -> showProfileScreen());
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        LinearLayout list = findViewById(R.id.securityHistoryList);
        firestore.collection("scanHistory")
                .whereEqualTo("securityId", user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (findViewById(R.id.securityHistoryList) != list) return;
                    list.removeAllViews();
                    Map<String, List<com.google.firebase.firestore.DocumentSnapshot>> groups =
                            new LinkedHashMap<>();
                    for (com.google.firebase.firestore.DocumentSnapshot scan : snapshot.getDocuments()) {
                        String eventId = safeString(scan.getString("eventId"), "unknown");
                        if (!groups.containsKey(eventId)) groups.put(eventId, new ArrayList<>());
                        groups.get(eventId).add(scan);
                    }
                    if (groups.isEmpty()) {
                        TextView empty = userEventText(getString(R.string.security_profile_history_empty),
                                15, R.color.evently_muted, false);
                        empty.setGravity(Gravity.CENTER);
                        empty.setPadding(dp(18), dp(34), dp(18), dp(34));
                        empty.setBackgroundResource(R.drawable.admin_event_card_background);
                        list.addView(empty);
                        return;
                    }
                    for (List<com.google.firebase.firestore.DocumentSnapshot> scans : groups.values()) {
                        addSecurityHistoryGroup(list, scans);
                    }
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void addSecurityHistoryGroup(LinearLayout list,
            List<com.google.firebase.firestore.DocumentSnapshot> scans) {
        if (scans.isEmpty()) return;
        LinearLayout card = new LinearLayout(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 0, 0, dp(15));
        card.setLayoutParams(params);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(17), dp(18), dp(17));
        card.setBackgroundResource(R.drawable.admin_event_card_background);
        TextView title = userEventText(
                safeString(scans.get(0).getString("eventTitle"), "Događaj"),
                19, R.color.evently_ink, true);
        TextView count = userEventText(
                getString(R.string.security_history_event_count, scans.size()),
                13, R.color.evently_purple, true);
        count.setPadding(0, dp(5), 0, dp(10));
        card.addView(title);
        card.addView(count);
        for (com.google.firebase.firestore.DocumentSnapshot scan : scans) {
            TextView row = userEventText(
                    "✓ " + safeString(scan.getString("section"), "—")
                            + "  ·  " + getString(R.string.security_scan_row,
                            safeString(scan.getString("row"), "—"))
                            + "  ·  " + getString(R.string.security_scan_seat,
                            safeString(scan.getString("seat"), "—")),
                    14, R.color.evently_muted, false);
            row.setPadding(0, dp(8), 0, dp(8));
            card.addView(row);
        }
        list.addView(card);
    }

    private void showSecurityHistoryDialog() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) return;
        firestore.collection("scanHistory")
                .whereEqualTo("securityId", user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<String> rows = new ArrayList<>();
                    for (com.google.firebase.firestore.DocumentSnapshot scan : snapshot.getDocuments()) {
                        rows.add(safeString(scan.getString("eventTitle"), "Događaj")
                                + "\n" + getString(R.string.security_scan_section,
                                safeString(scan.getString("section"), "—"))
                                + " · " + getString(R.string.security_scan_row,
                                safeString(scan.getString("row"), "—"))
                                + " · " + getString(R.string.security_scan_seat,
                                safeString(scan.getString("seat"), "—")));
                    }
                    if (rows.isEmpty()) rows.add(getString(R.string.security_profile_history_empty));
                    new AlertDialog.Builder(this)
                            .setTitle(R.string.security_profile_history_title)
                            .setItems(rows.toArray(new String[0]), null)
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                }).addOnFailureListener(this::showFriendlyError);
    }

    private void loadAdminProfileStats() {
        firestore.collection("events")
                .get()
                .addOnSuccessListener(snapshot -> {
                    int totalEvents = snapshot.size();
                    int drafts = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot document : snapshot.getDocuments()) {
                        if ("draft".equals(document.getString("status"))) {
                            drafts++;
                        }
                    }
                    ((TextView) findViewById(R.id.profileTicketsCount)).setText(String.valueOf(totalEvents));
                    ((TextView) findViewById(R.id.profileFavoritesCount)).setText(String.valueOf(drafts));
                })
                .addOnFailureListener(error -> {
                });

        firestore.collection("tickets")
                .get()
                .addOnSuccessListener(snapshot ->
                        ((TextView) findViewById(R.id.profileReviewsCount)).setText(String.valueOf(snapshot.size()))
                )
                .addOnFailureListener(error -> {
                });

        firestore.collection("users")
                .get()
                .addOnSuccessListener(snapshot ->
                        ((TextView) findViewById(R.id.profileUpcomingCount)).setText(String.valueOf(snapshot.size()))
                )
                .addOnFailureListener(error -> {
                });
    }

    private void loadUserTicketStats(String userId) {
        firestore.collection("tickets")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    int ticketCount = snapshot.size();
                    Map<String, UserUpcomingTicket> byEvent = new HashMap<>();
                    for (com.google.firebase.firestore.DocumentSnapshot ticket : snapshot.getDocuments()) {
                        String eventId = safeString(ticket.getString("eventId"), ticket.getId());
                        UserUpcomingTicket summary = byEvent.get(eventId);
                        if (summary == null) {
                            summary = new UserUpcomingTicket(eventId);
                            byEvent.put(eventId, summary);
                        }
                        summary.ticketCount += Math.max(1, readInteger(ticket.get("quantity")));
                    }

                    int eventCount = byEvent.size();
                    ((TextView) findViewById(R.id.profileTicketsCount)).setText(String.valueOf(ticketCount));
                    ((TextView) findViewById(R.id.profileUpcomingCount)).setText(String.valueOf(eventCount));
                    bindUserTier(eventCount);
                    loadClosestUpcomingEvent(byEvent);
                })
                .addOnFailureListener(error -> bindUserTier(0));
    }

    private void loadClosestUpcomingEvent(Map<String, UserUpcomingTicket> byEvent) {
        if (byEvent.isEmpty()) {
            return;
        }

        final UserUpcomingTicket[] closest = {null};
        final int[] remaining = {byEvent.size()};
        for (UserUpcomingTicket summary : byEvent.values()) {
            firestore.collection("events").document(summary.eventId)
                    .get()
                    .addOnSuccessListener(document -> {
                        if (document.exists()) {
                            summary.title = safeString(document.getString("title"), "Dogadjaj bez naziva");
                            summary.date = safeString(document.getString("date"), "");
                            summary.time = safeString(document.getString("time"), "");
                            summary.venue = safeString(document.getString("venueName"), "");
                            summary.imageUri = document.getString("imageUri");
                            summary.eventDate = parseEventDate(summary.date, summary.time);
                            if (summary.eventDate != null && !summary.eventDate.before(new Date())
                                    && (closest[0] == null || summary.eventDate.before(closest[0].eventDate))) {
                                closest[0] = summary;
                            }
                        }
                    })
                    .addOnCompleteListener(task -> {
                        remaining[0]--;
                        if (remaining[0] == 0 && closest[0] != null) {
                            bindClosestUpcomingEvent(closest[0]);
                        }
                    });
        }
    }

    private void bindClosestUpcomingEvent(UserUpcomingTicket event) {
        ((TextView) findViewById(R.id.profileUpcomingName)).setText(event.title);
        ((TextView) findViewById(R.id.profileUpcomingMeta)).setText(event.date + (event.time.isEmpty() ? "" : ", " + event.time) + "\n" + event.venue);
        ((TextView) findViewById(R.id.profileUpcomingTickets)).setText(
                getString(R.string.profile_ticket_count, event.ticketCount));
        bindEventImage(findViewById(R.id.profileUpcomingImage), event.imageUri, dp(10));
    }

    private void bindUserTier(int boughtEventCount) {
        TextView tier = findViewById(R.id.profileTier);
        ImageView icon = findViewById(R.id.profileTierIcon);
        if (boughtEventCount >= 50) {
            tier.setText(R.string.profile_tier_platinum);
            icon.setImageResource(R.drawable.ic_tier_platinum);
        } else if (boughtEventCount >= 20) {
            tier.setText(R.string.profile_tier_diamond);
            icon.setImageResource(R.drawable.ic_tier_diamond);
        } else if (boughtEventCount >= 10) {
            tier.setText(R.string.profile_tier_gold);
            icon.setImageResource(R.drawable.ic_tier_gold);
        } else if (boughtEventCount >= 5) {
            tier.setText(R.string.profile_tier_silver);
            icon.setImageResource(R.drawable.ic_tier_silver);
        } else if (boughtEventCount >= 1) {
            tier.setText(R.string.profile_tier_bronze);
            icon.setImageResource(R.drawable.ic_tier_bronze);
        } else {
            tier.setText(R.string.profile_tier_basic);
            icon.setImageResource(R.drawable.ic_tier_basic);
        }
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

        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return getString(R.string.firestore_error_permission_denied);
            }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return getString(R.string.auth_error_network);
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

    private List<SeatZone> buildSeatZones(long capacity) {
        int totalRows = Math.max(1, (int) Math.ceil(capacity / 16d));
        List<SeatZone> zones = new ArrayList<>();
        zones.add(new SeatZone("vip", "VIP", 1, Math.min(10, totalRows)));
        if (totalRows <= 10) return zones;

        int parterEnd = Math.min(30, totalRows);
        zones.add(new SeatZone("parter", "Parter", 11, parterEnd));
        if (totalRows <= 30) return zones;

        int balconyStart = Math.max(31, totalRows - 19);
        int start = 31;
        int zoneNumber = 1;
        while (start < balconyStart) {
            int end = Math.min(start + 19, balconyStart - 1);
            zones.add(new SeatZone("zone_" + zoneNumber, "Zona " + zoneNumber, start, end));
            start = end + 1;
            zoneNumber++;
        }
        zones.add(new SeatZone("balcony", "Balkon", balconyStart, totalRows));
        return zones;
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

    private static class UserUpcomingTicket {
        final String eventId;
        int ticketCount = 0;
        String title = "";
        String date = "";
        String time = "";
        String venue = "";
        String imageUri;
        Date eventDate;

        UserUpcomingTicket(String eventId) {
            this.eventId = eventId;
        }
    }

    private static class UserTicketGroup {
        String eventId = "";
        String title = "";
        String date = "";
        String time = "";
        String venue = "";
        int quantity;
        double totalPrice;
        final List<String> seatDescriptions = new ArrayList<>();
    }

    private static class AdminUserPurchaseGroup {
        final String eventId;
        String title = "";
        String performer = "";
        String category = "";
        String date = "";
        String time = "";
        String venue = "";
        int quantity;

        AdminUserPurchaseGroup(String eventId) {
            this.eventId = eventId;
        }
    }

    private static class IndividualTicket {
        final String eventId;
        final String uniqueCode;
        final String eventTitle;
        final String imageUri;
        final String section;
        final String seatDescription;
        final String location;
        final int number;
        final boolean scanned;

        IndividualTicket(String eventId, String uniqueCode, String eventTitle, String imageUri,
                         String section, String seatDescription, String location, int number,
                         boolean scanned) {
            this.eventId = eventId;
            this.uniqueCode = uniqueCode;
            this.eventTitle = eventTitle;
            this.imageUri = imageUri;
            this.section = section;
            this.seatDescription = seatDescription;
            this.location = location;
            this.number = number;
            this.scanned = scanned;
        }
    }

    private static class ScanValidationResult {
        final String section;
        final String row;
        final String seat;

        ScanValidationResult(String section, String row, String seat) {
            this.section = section;
            this.row = row;
            this.seat = seat;
        }
    }

    private static class CalendarFilterState {
        AlertDialog dialog;
        EditText target;
        TextView back;
        TextView title;
        LinearLayout content;
        Calendar calendar;
        int filterScope;
        int level;
    }

    private static class SeatZone {
        final String key;
        final String name;
        final int startRow;
        final int endRow;
        double price;

        SeatZone(String key, String name, int startRow, int endRow) {
            this.key = key;
            this.name = name;
            this.startRow = startRow;
            this.endRow = endRow;
        }

        boolean containsRow(int row) {
            return row >= startRow && row <= endRow;
        }
    }

    private static class SavedPaymentMethod {
        final String id;
        final String cardholder;
        final String last4;
        final String expiry;

        SavedPaymentMethod(String id, String cardholder, String last4, String expiry) {
            this.id = id;
            this.cardholder = cardholder;
            this.last4 = last4;
            this.expiry = expiry;
        }

        String displayText() {
            return "•••• " + last4 + " • " + expiry;
        }
    }

    private static class VenueOption {
        final String id;
        final String name;
        final String type;
        final String city;
        final long capacity;

        VenueOption(String id, String name, String type, String city, long capacity) {
            this.id = id;
            this.name = name;
            this.type = type;
            this.city = city;
            this.capacity = capacity;
        }

        boolean isSeated() {
            return "seated".equals(type);
        }

        String displayText() {
            String venueType = isSeated() ? "sedenje" : "stajanje";
            String cityLabel = city.isEmpty() ? "" : " - " + city;
            return name + cityLabel + " - " + venueType;
        }

        String metaText() {
            String venueType = isSeated() ? "Raspored sedista" : "Stajanje";
            String capacityText = capacity > 0 ? " - kapacitet " + capacity : "";
            return city + " - " + venueType + capacityText;
        }
    }
}
