package `in`.sarthi.guide

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import java.util.ArrayDeque

internal data class TrialControl(val id: String, val label: String, val resource: String, val box: Rect,
                                val role: String, val editable: Boolean, val scrollable: Boolean, val clickable: Boolean = true) {
    val identity get() = resource to label
}
internal data class TrialScreen(val controls: List<TrialControl>, val nodes: Int, val sensitive: Boolean,
                               val fontSlider: Rect? = null, val fontAtMaximum: Boolean = false)

/** Trial data lives in memory. Never read text values of editable fields. */
internal fun readTrialScreen(root: AccessibilityNodeInfo, live: Boolean = false): TrialScreen {
    data class Entry(val node: AccessibilityNodeInfo, val owner: Int?, val depth: Int)
    val queue = ArrayDeque<Entry>()
    queue.add(Entry(root, null, 0))
    val controls = mutableListOf<TrialControl>()
    var nodes = 0
    var fontSlider: Rect? = null
    var fontAtMaximum = false
    val sliders = mutableListOf<Pair<Rect, String>>()
    while (queue.isNotEmpty()) {
        val (node, parent, depth) = queue.removeFirst()
        if (++nodes > 700 || depth > 40 || node.isPassword) return TrialScreen(emptyList(), nodes, true)
        if (!node.isVisibleToUser) continue
        val resource = node.viewIdResourceName.orEmpty()
        val raw = if (node.isEditable) "" else (node.contentDescription ?: node.text)?.toString().orEmpty()
        if (privateScreen.containsMatchIn(raw) || privateScreen.containsMatchIn(resource.substringAfterLast('/'))) {
            return TrialScreen(emptyList(), nodes, true)
        }
        val label = cleanLabel(raw)
        var owner = parent
        val box = Rect().also(node::getBoundsInScreen)
        node.rangeInfo?.let { range ->
            if (live && label.isNotBlank()) sliders.add(box to label)
            if (label.lowercase() in setOf(
                    "font size", "फ़ॉन्ट का आकार", "फॉन्ट का आकार", "फ़ॉन्ट आकार", "फॉन्ट आकार", "எழுத்துரு அளவு",
                )
            ) {
                fontSlider = box
                fontAtMaximum = range.current >= range.max
            }
        }
        if ((node.isClickable || live && (node.isScrollable || node.isEditable)) && node.isEnabled && !box.isEmpty) {
            owner = controls.size
            val role = when {
                node.isEditable -> "text field"
                node.isCheckable -> "toggle"
                else -> "button"
            }
            val name = when {
                live && node.isEditable -> "Text field"
                live && node.isScrollable && label.isBlank() -> "Scrollable area"
                else -> label
            }
            controls.add(TrialControl("n$nodes", name, resource, box, role, node.isEditable, node.isScrollable, node.isClickable))
        } else if (parent != null && controls[parent].label.isBlank() && label.isNotBlank()) {
            controls[parent] = controls[parent].copy(label = label)
        }
        for (i in 0 until node.childCount) node.getChild(i)?.let { queue.add(Entry(it, owner, depth + 1)) }
    }
    val grouped = controls.map { item ->
        val adjuster = item.resource.substringAfterLast('/') in setOf("icon_start_frame", "icon_end_frame")
        val slider = if (adjuster) sliders.singleOrNull { (box, _) -> item.box.centerY() in box.top until box.bottom } else null
        if (slider == null || item.label.isBlank()) item else item.copy(label = "${slider.second} · ${item.label}")
    }
    return TrialScreen(grouped, nodes, false, fontSlider, fontAtMaximum)
}

private val privateScreen = Regex("enter.{0,16}(password|passcode|pin)|confirm.{0,16}(password|pin)|one.time.code|verification.code|cvv|password_entry|पासवर्ड दर्ज|கடவுச்சொல்லை உள்ளிட", RegexOption.IGNORE_CASE)
private val sensitiveDestination = Regex("password|passcode|payment|banking|pin code|पासवर्ड|கடவுச்சொல்", RegexOption.IGNORE_CASE)
private val privateLabel = Regex("[@]|https?://|\\p{Nd}{4,}")
internal fun cleanLabel(value: String): String =
    if (privateLabel.containsMatchIn(value) || sensitiveDestination.containsMatchIn(value)) "" else value.trim().take(64)
