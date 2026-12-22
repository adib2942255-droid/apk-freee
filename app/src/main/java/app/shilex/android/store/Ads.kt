package app.shilex.android.store

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** RIN AI ships ad-free with no third-party ad SDKs. */
object Ads {
    fun updateConsent(activity: Activity) = Unit
    fun privacyOptionsRequired(context: Context): Boolean = false
    fun showPrivacyOptions(activity: Activity) = Unit
    fun naturalBreak(activity: Activity, handsFree: Boolean, adFree: Boolean) = Unit

    @Composable
    fun Banner(quiet: Boolean, adFree: Boolean, modifier: Modifier = Modifier) = Unit
}
