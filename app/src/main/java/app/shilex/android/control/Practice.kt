package app.shilex.android.control

/**
 * The voice-control practice screen is open and in front. Only then may label taps ("tap Blue") and
 * Back reach Shilex's own app, so the user can practise on real controls; every tap still goes
 * through [ActionGate] (and no tap runs while Shilex's own Allow card is showing).
 */
object Practice {
    @Volatile var active = false
}
