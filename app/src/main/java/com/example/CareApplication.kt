package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

@dagger.hilt.android.HiltAndroidApp
class CareApplication : Application() {
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.example.i18n.AppLocale.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        com.example.i18n.AppLocale.init(this)
        com.example.notifications.NotificationChannels.createAll(this)
        initFirebaseSafely()
        try {
            if (FirebaseApp.getApps(this).isNotEmpty()) {
                // Crash reports from release builds only.
                com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
                    .isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
            }
        } catch (e: Exception) {
            Log.w("CareApplication", "Crashlytics unavailable: ${e.message}")
        }
        try {
            if (FirebaseApp.getApps(this).isNotEmpty()) AppCheckInstaller.install()
        } catch (e: Exception) {
            Log.e("CareApplication", "Could not install App Check", e)
        }
    }

    private fun initFirebaseSafely() {
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val initialized = try {
                    FirebaseApp.initializeApp(this) != null
                } catch (e: Exception) {
                    false
                }

                if (!initialized && FirebaseApp.getApps(this).isEmpty() && BuildConfig.FIREBASE_API_KEY.isNotBlank()) {
                    val options = FirebaseOptions.Builder()
                        .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                        .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                        .setApiKey(BuildConfig.FIREBASE_API_KEY)
                        .setStorageBucket("${BuildConfig.FIREBASE_PROJECT_ID}.firebasestorage.app")
                        .build()
                    FirebaseApp.initializeApp(this, options)
                    Log.i("CareApplication", "FirebaseApp initialized from BuildConfig")
                }
            }
        } catch (e: Exception) {
            Log.e("CareApplication", "Could not initialize FirebaseApp", e)
        }
    }
}
