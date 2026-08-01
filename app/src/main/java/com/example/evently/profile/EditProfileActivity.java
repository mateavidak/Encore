package com.example.evently.profile;
import android.os.Bundle; import com.example.evently.MainActivity; import com.example.evently.navigation.EventlyDestination;
public final class EditProfileActivity extends MainActivity { @Override protected void onCreate(Bundle s) { getIntent().putExtra(EventlyDestination.EXTRA_SCREEN, EventlyDestination.EDIT_PROFILE); super.onCreate(s); } }
