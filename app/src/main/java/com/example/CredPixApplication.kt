package com.example

import android.app.Application
import android.content.Context
import com.example.util.CrashLogStore

/**
 * Installs CrashLogStore at the earliest possible point in the process lifecycle
 * so crashes in ContentProviders (FirebaseInitProvider, androidx.startup) or
 * MainActivity initialization are captured for on-device diagnostics.
 */
class CredPixApplication : Application() {
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        CrashLogStore.install(base)
    }
}
