package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp

class PharmaSimApp : Application() {
    override fun onCreate() {
        super.onCreate()
        isFirebaseReady = try {
            val existing = FirebaseApp.getApps(this)
            if (existing.isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(this) != null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firebase initialization skipped or config missing: ${e.message}")
            false
        }
    }

    companion object {
        private const val TAG = "PharmaSimApp"

        @Volatile
        var isFirebaseReady: Boolean = false
            private set
    }
}
