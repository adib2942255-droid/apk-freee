package app.shilex.android.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.shilex.android.Branding
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.store.Store

/**
 * Settings → Ads and the ad-free pass (Play build), and the usage-statistics choice (all
 * builds). Everything for accessibility is free either way.
 */
@Composable
fun PassSection(assistant: AssistantViewModel) {
    val context = LocalContext.current
    if (Store.ADS) {
        val pass by Store.state.collectAsStateWithLifecycle()
        var message by remember { mutableStateOf<String?>(null) }
        LifecycleResumeEffect(Unit) {
            Store.refresh(context)
            onPauseOrDispose { }
        }
        Section("Ads") {
            InfoRow(
                "Ad-free pass",
                message ?: pass.status.ifEmpty {
                    "${Branding.ASSISTANT_NAME} shows a small ad sometimes on the Activity page, and at most 2 full-screen ads a day. " +
                        "Never while it listens or works, and never when you use it only by voice. Every feature stays free. " +
                        if (com.example.BuildConfig.PLAY_BILLING) {
                            "The pass removes all ads for 12 months" + (pass.price?.let { " for $it" } ?: "") +
                                ". You pay once. It never renews or charges you again."
                        } else {
                            "The ad-free pass is sold in the Google Play version."
                        }
                },
            ) {
                if (pass.canBuy && !pass.pending) {
                    TextButton(onClick = { message = context.activity()?.let(Store::buy) }) {
                        Text(if (pass.adFree) "Add 12 months" else "Buy ${pass.price.orEmpty()}")
                    }
                }
            }
            if (Store.privacyOptionsRequired(context)) {
                InfoRow("Ad privacy choices", "Change your ad choices.") {
                    TextButton(onClick = { context.activity()?.let(Store::showPrivacyOptions) }) { Text("Open") }
                }
            }
        }
    }
    Section("Usage statistics") {
        var consent by remember { mutableStateOf(assistant.analyticsConsent) }
        SwitchRow(
            "Share anonymous usage counts",
            (if (consent == true) "On. " else "Off until you turn it on. ") + "Sends Google (Firebase) only which command ran (like \"Back\"), if it worked and how long it took, " +
                "plus app opens and pass purchases. Never your voice, words, contacts, messages, screen or keys.",
            consent == true,
        ) {
            consent = it
            assistant.analyticsConsent = it
        }
    }
}

private fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
