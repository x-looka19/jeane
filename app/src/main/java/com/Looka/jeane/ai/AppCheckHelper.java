package com.Looka.jeane.ai;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;
import com.Looka.jeane.BuildConfig;
import com.google.firebase.FirebaseApp;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory;

/**
 * Configures Firebase App Check before any UI or Firebase AI operation.
 * Pure Java, no lambdas.
 */
public final class AppCheckHelper {

    private static final String TAG = "AppCheckInit";

    // App Check contract keys required by Firebase SDK and runtime harness.
    private static final String DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN";
    private static final String DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store.";
    private static final String DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET";
    private static final String RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key";

    private AppCheckHelper() {}

    public static void configureAppCheck(Context context, Intent intent) {
        try {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context);
            }

            if (BuildConfig.DEBUG) {
                String debugToken = intent != null
                    ? intent.getStringExtra(DEBUG_TOKEN_EXTRA)
                    : null;

                if (debugToken != null && !debugToken.isEmpty()) {
                    String persistenceKey = FirebaseApp.getInstance().getPersistenceKey();
                    SharedPreferences prefs = context.getSharedPreferences(
                        DEBUG_STORE_PREFIX + persistenceKey,
                        Context.MODE_PRIVATE
                    );
                    // Must use synchronous commit() before DebugAppCheckProviderFactory reads it.
                    prefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit();
                    Log.d(TAG, "App Check debug secret configured successfully.");
                } else {
                    Log.w(TAG, "No debug token found in Intent extra.");
                }

                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                );
                Log.d(TAG, "DebugAppCheckProviderFactory installed.");
            } else {
                int resId = context.getResources().getIdentifier(
                    RECAPTCHA_SITE_KEY_RES,
                    "string",
                    context.getPackageName()
                );
                if (resId != 0) {
                    String siteKey = context.getString(resId);
                    if (siteKey != null && siteKey.trim().length() > 0) {
                        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                        );
                        Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.");
                    } else {
                        Log.e(TAG, "recaptcha_site_key resource string is blank.");
                    }
                } else {
                    Log.e(TAG, "recaptcha_site_key string resource not found in package.");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize Firebase App Check", e);
        }
    }
}
