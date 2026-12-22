package app.shilex.android.control

/**
 * Floating screen-chip indicator disabled per RIN AI design: no persistent decorative overlay or
 * floating watermark is ever shown over other apps. Service status is surfaced transparently inside
 * RIN AI and its standard Android foreground notification when active.
 */
class ActiveIndicator(@Suppress("UNUSED_PARAMETER") private val service: ControlService) {
    fun show() = Unit
    fun hide() = Unit
}
