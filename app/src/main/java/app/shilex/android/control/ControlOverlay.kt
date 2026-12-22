package app.shilex.android.control

import android.app.KeyguardManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import app.shilex.android.Branding
import app.shilex.android.Diag
import app.shilex.android.task.TaskTracker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Safety-only confirmation prompt for sensitive actions (Send, Call, Delete, Book, Handover).
 * Persistent floating watermarks, listening bubbles, and status strips have been removed so
 * RIN AI never places unwanted decorative overlays on the screen.
 */
class ControlOverlay(private val service: ControlService) {
    private val main = Handler(Looper.getMainLooper())
    private val windows = service.getSystemService(WindowManager::class.java)
    private var card: View? = null

    /** True while an explicit safety Allow card is on screen. */
    @Volatile var confirming = false
        private set

    /** True only after the user explicitly taps Stop during a sensitive handover. */
    @Volatile var stopped = false
        private set

    fun clearStopped() {
        stopped = false
    }

    /** No-op: floating status watermark removed. */
    @Suppress("UNUSED_PARAMETER")
    fun showStrip(text: String, allowStop: Boolean = false) = Unit

    /** No-op: floating active watermark removed. */
    fun showActive() = Unit

    /** No-op: floating listening bubble removed. */
    @Suppress("UNUSED_PARAMETER")
    fun showListening(on: Boolean, text: String = "") = Unit

    private val oneCard = Mutex()
    @Volatile private var pending: CompletableDeferred<Boolean>? = null

    suspend fun approve(what: String, key: String): ActionGate.Approval? =
        if (confirm(what)) ActionGate.grant(key, android.os.SystemClock.elapsedRealtime()) else null

    /** Explicit user confirmation card only for sensitive actions (Send, Call, Delete, Book). */
    suspend fun confirm(what: String): Boolean = oneCard.withLock {
        if (service.getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            Diag.i("control: risky tap cancelled (phone locked)")
            return@withLock false
        }
        val answer = CompletableDeferred<Boolean>().also { pending = it }
        TaskTracker.confirming(what)
        val box = withContext(Dispatchers.Main) {
            confirming = true
            LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(PAD, PAD, PAD, PAD)
                background = GradientDrawable().apply {
                    setColor(Color.rgb(15, 23, 42))
                    cornerRadius = 36f
                    setStroke(3, Color.rgb(34, 211, 238))
                }
                addView(text("${Branding.APP_NAME} confirmation required:", 13f))
                addView(text(what, 17f))
                addView(
                    row(
                        button("Cancel") { answer.complete(false) },
                        button("Allow") { answer.complete(true) },
                    ),
                )
                card = this
                add(this, Gravity.BOTTOM)
            }
        }
        val allowed = try {
            withTimeoutOrNull(CONFIRM_MS) { answer.await() } ?: false
        } finally {
            withContext(NonCancellable + Dispatchers.Main) {
                remove(box)
                if (card === box) card = null
                confirming = false
            }
            pending = null
        }
        Diag.i("control: risky tap ${if (allowed) "allowed" else "cancelled"}")
        TaskTracker.confirmed(allowed)
        allowed
    }

    /** Hands sensitive password/PIN/payment steps to the user. */
    suspend fun handover(what: String): Boolean = oneCard.withLock {
        val answer = CompletableDeferred<Boolean>().also { pending = it }
        val box = withContext(Dispatchers.Main) {
            LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(PAD, PAD / 2, PAD, PAD / 2)
                background = GradientDrawable().apply {
                    setColor(Color.rgb(15, 23, 42))
                    cornerRadius = 36f
                    setStroke(3, Color.rgb(245, 158, 11))
                }
                addView(text("Your turn — ${Branding.ASSISTANT_NAME} waits:", 13f))
                addView(text(what, 16f))
                addView(
                    row(
                        button("Stop") { answer.complete(false) },
                        button("Done") { answer.complete(true) },
                    ),
                )
                card = this
                add(this, Gravity.TOP)
            }
        }
        val done = try {
            withTimeoutOrNull(HANDOVER_MS) { answer.await() } ?: false
        } finally {
            withContext(NonCancellable + Dispatchers.Main) {
                remove(box)
                if (card === box) card = null
            }
            pending = null
        }
        Diag.i("control: handover ${if (done) "done" else "stopped"}")
        done
    }

    fun cancelPending() {
        pending?.complete(false)
    }

    fun hideAll() = main.post {
        remove(card)
        card = null
    }

    private fun add(view: View, gravity: Int) {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT,
        ).apply {
            this.gravity = gravity
            y = 48
        }
        runCatching { windows.addView(view, params) }.onFailure { Diag.w("control: overlay failed") }
    }

    private fun remove(view: View?) {
        if (view?.isAttachedToWindow == true) windows.removeView(view)
    }

    private fun text(value: String, size: Float) = TextView(service).apply {
        text = value
        textSize = size
        setTextColor(Color.WHITE)
        setPadding(8, 8, 8, 8)
    }

    private fun button(label: String, onTap: () -> Unit) = Button(service).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onTap() }
    }

    private fun row(vararg views: View) = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
        setPadding(PAD / 2, 0, PAD / 2, 0)
        setBackgroundColor(Color.argb(230, 15, 23, 42))
        views.forEach(::addView)
    }

    private companion object {
        const val PAD = 32
        const val CONFIRM_MS = 30_000L
        const val HANDOVER_MS = 150_000L
    }
}
