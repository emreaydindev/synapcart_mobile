package com.neilb.synapcart

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.neilb.synapcart.util.PriceAlertNotifications
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SynapCartApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PriceAlertNotifications.createChannel(this)
        // Without google-services.json there is no Firebase app and nothing is reported.
        if (FirebaseApp.getApps(this).isNotEmpty()) {
            FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
        }
    }
}
