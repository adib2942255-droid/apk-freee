package app.shilex.android

import android.Manifest
import android.app.KeyguardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import app.shilex.android.assistant.AssistantViewModel
import app.shilex.android.assistant.VoiceSession
import app.shilex.android.control.ControlSession
import app.shilex.android.data.Settings
import app.shilex.android.task.BackgroundTaskEngine
import app.shilex.android.ui.ShilexApp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val assistant: AssistantViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ShilexApp(assistant) }
        if (savedInstanceState == null) listenIfAsked(intent)
        lifecycleScope.launch {
            ControlSession.active.collect { on ->
                if (on) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
        }
        lifecycleScope.launch {
            app.shilex.android.tools.SelfCloseSignal.events.collect {
                finishAndRemoveTask()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        listenIfAsked(intent)
    }

    override fun onStart() {
        super.onStart()
        VoiceSession.get(this).screenVisible = true
        BackgroundTaskEngine.refreshSystemStatus(this)
    }

    // Leaving the screen does NOT terminate active Accessibility or BackgroundTaskEngine tasks.
    override fun onStop() {
        super.onStop()
        VoiceSession.get(this).screenVisible = false
    }

    private fun listenIfAsked(intent: Intent?) {
        val assist = intent?.action == Intent.ACTION_ASSIST
        val launched = intent?.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
        if (!assist && !(launched && Settings(this).listenOnOpen)) return
        listenNow(if (assist) "opened as assistant" else "opened with listen-on-open")
    }

    private fun listenNow(why: String) {
        val micAllowed = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        Diag.i("session: $why (mic allowed=$micAllowed)")
        if (!micAllowed) return
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!keyguard.isKeyguardLocked) {
            assistant.start()
            return
        }
        Diag.i("session: phone locked, asking to unlock first")
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = assistant.start()
            },
        )
    }
}
