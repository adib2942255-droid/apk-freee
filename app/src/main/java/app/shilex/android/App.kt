package app.shilex.android

import android.app.Application

/**
 * Starts the diagnostic log file before any screen, service or receiver runs.
 */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Diag.start(DiagFile(filesDir))
        // Ads and billing (Play build) and statistics: failures here never stop anything else.
        runCatching { app.shilex.android.store.Store.start(this) }
        runCatching { app.shilex.android.data.UsageStats.applyConsent(this) }
    }
}
