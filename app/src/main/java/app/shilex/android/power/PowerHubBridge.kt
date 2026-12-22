package app.shilex.android.power

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lightweight navigation bus letting voice commands or any Home layout open the A-to-Z Power Hub. */
object PowerHubBridge {
    private val _activeTab = MutableStateFlow<PowerTab?>(null)
    val activeTab: StateFlow<PowerTab?> = _activeTab.asStateFlow()

    fun open(tab: PowerTab = PowerTab.Controls) {
        _activeTab.value = tab
    }

    fun close() {
        _activeTab.value = null
    }
}
