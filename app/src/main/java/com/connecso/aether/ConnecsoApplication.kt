package com.connecso.aether

import android.app.Application
import com.connecso.aether.data.InstalledApps
import java.io.File

class ConnecsoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        migrateBrandStorageNames()
        InstalledApps.registerPackageChanges(this)
    }

    /** Keep settings and update state when the internal product namespace changes. */
    private fun migrateBrandStorageNames() {
        val dataStore = File(filesDir, "datastore")
        listOf("settings", "updates", "address").forEach { store ->
            moveIfNeeded(
                File(dataStore, "whiteaesther_$store.preferences_pb"),
                File(dataStore, "connecso_$store.preferences_pb"),
            )
        }
        moveIfNeeded(
            File(File(applicationInfo.dataDir, "shared_prefs"), "whiteaesther_locale.xml"),
            File(File(applicationInfo.dataDir, "shared_prefs"), "connecso_locale.xml"),
        )
    }

    private fun moveIfNeeded(source: File, target: File) {
        if (!source.isFile || target.exists()) return
        target.parentFile?.mkdirs()
        if (!source.renameTo(target)) {
            runCatching { source.copyTo(target, overwrite = false) }
        }
    }
}
