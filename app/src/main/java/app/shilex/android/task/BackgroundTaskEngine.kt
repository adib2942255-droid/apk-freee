package app.shilex.android.task

import android.content.Context
import android.os.PowerManager
import app.shilex.android.Diag
import app.shilex.android.assistant.VoiceService
import app.shilex.android.control.ControlService
import app.shilex.android.data.Settings
import app.shilex.android.local.ActivityLog
import app.shilex.android.local.ReplyVoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class QueueTaskStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    INTERRUPTED,
}

data class QueuedTask(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val status: QueueTaskStatus = QueueTaskStatus.QUEUED,
    val detail: String = "",
    val retries: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

data class BackgroundEngineStatus(
    val enabled: Boolean = true,
    val running: Boolean = false,
    val accessibilityConnected: Boolean = false,
    val foregroundServiceActive: Boolean = false,
    val ttsReady: Boolean = false,
    val batteryExempt: Boolean = false,
    val activeTaskTitle: String? = null,
    val queueSize: Int = 0,
    val completedCount: Int = 0,
    val recoveredCount: Int = 0,
    val lastError: String? = null,
)

/**
 * RIN AI Background AI Task Engine.
 * Separates background task execution from MainActivity UI lifecycle:
 * - Maintains a coroutine Task Queue with Error Recovery
 * - Coordinates with Accessibility ControlService without floating watermarks
 * - Keeps authorized tasks alive when the UI closes (respecting Android battery & FGS rules)
 */
object BackgroundTaskEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queue = ArrayDeque<QueuedTask>()
    private val tasks = mutableListOf<QueuedTask>()
    private var workerJob: Job? = null

    private val _status = MutableStateFlow(BackgroundEngineStatus())
    val status: StateFlow<BackgroundEngineStatus> = _status.asStateFlow()

    private val _queueSnapshot = MutableStateFlow<List<QueuedTask>>(emptyList())
    val queueSnapshot: StateFlow<List<QueuedTask>> = _queueSnapshot.asStateFlow()

    @Volatile var foregroundServiceActive: Boolean = false
        private set

    fun setForegroundServiceActive(active: Boolean) {
        foregroundServiceActive = active
        _status.update { it.copy(foregroundServiceActive = active) }
    }

    fun refreshSystemStatus(context: Context) {
        val settings = Settings(context)
        val batteryExempt = runCatching {
            context.getSystemService(PowerManager::class.java)
                .isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
        _status.update {
            it.copy(
                enabled = settings.backgroundServiceEnabled,
                accessibilityConnected = ControlService.instance != null,
                foregroundServiceActive = foregroundServiceActive,
                ttsReady = ReplyVoice.engineReady.value,
                batteryExempt = batteryExempt,
            )
        }
    }

    fun start(context: Context) {
        val appContext = context.applicationContext
        Settings(appContext).backgroundServiceEnabled = true
        _status.update { it.copy(enabled = true, running = true, lastError = null) }
        refreshSystemStatus(appContext)
        Diag.i("engine: background task engine started")
    }

    fun stop(context: Context) {
        val appContext = context.applicationContext
        Settings(appContext).backgroundServiceEnabled = false
        workerJob?.cancel()
        workerJob = null
        synchronized(queue) {
            queue.clear()
        }
        _status.update {
            it.copy(
                enabled = false,
                running = false,
                activeTaskTitle = null,
                queueSize = 0,
            )
        }
        VoiceService.stop(appContext)
        Diag.i("engine: background task engine stopped by user")
    }

    fun hasActiveOrQueuedTasks(): Boolean = synchronized(queue) {
        queue.isNotEmpty() || _status.value.activeTaskTitle != null
    }

    /**
     * Enqueues an authorized background task. Avoids unnecessary service restarts and
     * includes automatic transient error recovery.
     */
    fun enqueue(
        context: Context,
        title: String,
        allowRetry: Boolean = true,
        block: suspend () -> String,
    ) {
        val appContext = context.applicationContext
        if (!Settings(appContext).backgroundServiceEnabled) {
            _status.update { it.copy(lastError = "Background service is paused. Tap Start to run tasks.") }
            return
        }
        val task = QueuedTask(title = title)
        synchronized(queue) {
            queue.addLast(task)
            tasks.add(0, task)
            if (tasks.size > 20) tasks.removeAt(tasks.lastIndex)
            _queueSnapshot.value = tasks.toList()
            _status.update { it.copy(running = true, queueSize = queue.size, lastError = null) }
        }
        VoiceService.start(appContext)
        ensureWorker(appContext, allowRetry, block)
    }

    private fun ensureWorker(
        context: Context,
        allowRetry: Boolean,
        block: suspend () -> String,
    ) {
        if (workerJob?.isActive == true) return
        workerJob = scope.launch {
            while (true) {
                val next = synchronized(queue) { queue.removeFirstOrNull() } ?: break
                updateTask(next.id, QueueTaskStatus.RUNNING, "Running…")
                _status.update { it.copy(activeTaskTitle = next.title, queueSize = queueSize()) }
                var attempt = 0
                var done = false
                var lastErr: Throwable? = null
                val maxAttempts = if (allowRetry) 2 else 1
                while (attempt < maxAttempts && !done) {
                    try {
                        val summary = block()
                        updateTask(next.id, QueueTaskStatus.COMPLETED, summary.ifBlank { "Completed" })
                        ActivityLog.add(ActivityLog.Entry(next.title, summary.ifBlank { "Completed" }, local = false))
                        _status.update {
                            it.copy(
                                completedCount = it.completedCount + 1,
                                recoveredCount = if (attempt > 0) it.recoveredCount + 1 else it.recoveredCount,
                            )
                        }
                        done = true
                    } catch (e: CancellationException) {
                        updateTask(next.id, QueueTaskStatus.INTERRUPTED, "Interrupted")
                        throw e
                    } catch (e: Exception) {
                        lastErr = e
                        attempt++
                        if (attempt <= if (allowRetry) 1 else 0) {
                            Diag.w("engine: transient failure on '${next.title}', recovering (${e.javaClass.simpleName})")
                            delay(600L)
                        }
                    }
                }
                if (!done && lastErr != null) {
                    val msg = lastErr.localizedMessage ?: "Task failed"
                    updateTask(next.id, QueueTaskStatus.FAILED, msg)
                    _status.update { it.copy(lastError = msg) }
                }
            }
            _status.update { it.copy(running = false, activeTaskTitle = null, queueSize = 0) }
            VoiceService.stop(context)
        }
    }

    private fun queueSize(): Int = synchronized(queue) { queue.size }

    private fun updateTask(id: String, status: QueueTaskStatus, detail: String) {
        synchronized(queue) {
            val idx = tasks.indexOfFirst { it.id == id }
            if (idx >= 0) {
                tasks[idx] = tasks[idx].copy(status = status, detail = detail)
                _queueSnapshot.value = tasks.toList()
            }
        }
    }
}
