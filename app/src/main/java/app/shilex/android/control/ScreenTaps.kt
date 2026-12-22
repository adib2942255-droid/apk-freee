package app.shilex.android.control

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.shilex.android.Diag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** One control on screen: where it is and its text, used only to match what the user said. */
data class Target(
    val box: Box,
    /** Text or description; only used to match a name and for the safety check, never logged or sent. */
    val label: String,
    val viewId: String = "",
    val className: String = "",
)

/**
 * "Tap Blue", "tap Send": taps the control of the app in front whose name the user said, through
 * [ControlService.click], so [ActionGate] judges every tap (Send, Call, Delete and the like wait
 * for a person to tap Allow).
 */
class ScreenTaps(private val service: ControlService) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** [reply] is spoken; [askAgain] keeps listening so the user can say it differently. */
    data class Picked(val reply: String, val tapped: Boolean, val askAgain: Boolean = false)

    /** Exactly one control with that name: tapped. Several: the user is asked to say more. None: nothing. */
    fun tapLabel(label: String): Picked {
        val pkg = service.foregroundPackage()
        val gate = ActionGate.navigate(pkg, service.guardPackage(), service.locked())
        if (gate.verdict != ActionGate.Verdict.Allow) return Picked(ActionGate.say(gate).ifEmpty { "I can't tap here." }, false)
        val (targets, nodes) = collect()
        val hits = LabelMatch.find(label, targets.map { it.label })
        Diag.i("tap: label matched ${hits.size}")
        return when (hits.size) {
            0 -> Picked("I can't see \"${ScreenText.shorten(label)}\" here.", false, askAgain = true)
            1 -> tapNode(nodes[hits.first()], label)
            else -> Picked("I see ${hits.size} of those. Say more of its name.", false, askAgain = true)
        }
    }

    private fun tapNode(node: AccessibilityNodeInfo, fallbackName: String): Picked {
        val decision = service.decide(node)
        return when (decision.verdict) {
            ActionGate.Verdict.Allow -> if (service.click(node)) Picked("", true) else Picked("That tap didn't go through.", false)
            ActionGate.Verdict.Refuse -> Picked(ActionGate.say(decision), false)
            ActionGate.Verdict.NeedsApproval -> {
                val key = service.approvalKey(node)
                val what = "Tap \"${ScreenText.shorten(service.labelOf(node).ifEmpty { fallbackName })}\""
                scope.launch {
                    val approval = service.overlay.approve(what, key)
                    if (approval != null) service.click(node, approval)
                }
                Picked(ActionGate.say(decision), false)
            }
        }
    }

    /** Visible actionable controls of the app in front (never password fields), with their nodes. */
    private fun collect(): Pair<List<Target>, List<AccessibilityNodeInfo>> {
        val root = service.appRoot() ?: return emptyList<Target>() to emptyList()
        val pkg = root.packageName?.toString().orEmpty()
        if ((pkg == service.packageName && !Practice.active) || ControlRules.blocked(pkg)) return emptyList<Target>() to emptyList()
        val screen = Rect(0, 0, service.resources.displayMetrics.widthPixels, service.resources.displayMetrics.heightPixels)
        val targets = mutableListOf<Target>()
        val nodes = mutableListOf<AccessibilityNodeInfo>()
        val r = Rect()
        val minSide = MIN_SIDE_DP * service.resources.displayMetrics.density
        fun visit(node: AccessibilityNodeInfo, depth: Int) {
            if (!node.isVisibleToUser || depth > MAX_DEPTH) return
            node.getBoundsInScreen(r)
            if (!r.intersect(screen)) return
            val actionable = node.isClickable || node.isEditable || node.isCheckable || node.isLongClickable
            // The same button seen twice in the full tree counts once.
            val box = Box(r.left.toFloat(), r.top.toFloat(), r.width().toFloat(), r.height().toFloat())
            val duplicate = targets.any { sameSpot(it.box, box) }
            if (actionable && !duplicate && r.width() >= minSide && r.height() >= minSide && !node.isPassword) {
                targets += Target(box, service.labelOf(node), node.viewIdResourceName.orEmpty(), node.className?.toString().orEmpty())
                nodes += node
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let { visit(it, depth + 1) }
        }
        visit(root, 0)
        return targets to nodes
    }

    companion object {
        private const val MIN_SIDE_DP = 16
        private const val MAX_DEPTH = 40

        /** Two boxes covering mostly the same area: one control reported twice. */
        fun sameSpot(a: Box, b: Box): Boolean {
            val w = minOf(a.left + a.width, b.left + b.width) - maxOf(a.left, b.left)
            val h = minOf(a.top + a.height, b.top + b.height) - maxOf(a.top, b.top)
            if (w <= 0 || h <= 0) return false
            return w * h > 0.8f * maxOf(a.width * a.height, b.width * b.height)
        }
    }
}
