package com.example.evently;

import android.app.Application;
import android.content.pm.ApplicationInfo;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreSettings;

public final class EncoreApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        FirebaseAppCheck appCheck = FirebaseAppCheck.getInstance();
        boolean debug = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        appCheck.installAppCheckProviderFactory(debug
                ? DebugAppCheckProviderFactory.getInstance()
                : PlayIntegrityAppCheckProviderFactory.getInstance());
        FirebaseFirestoreSettings settings = new FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .setCacheSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                .build();
        FirebaseFirestore.getInstance().setFirestoreSettings(settings);
    }
}
