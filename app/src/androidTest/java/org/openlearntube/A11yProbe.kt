package org.openlearntube

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.UiAutomation
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Reads what an accessibility service sees: the real AccessibilityNodeInfo tree and the
 * announcements the app sends. Connecting UiAutomation turns accessibility on for the app.
 */
internal class A11yProbe : AutoCloseable {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    val automation:UiAutomation=instrumentation.uiAutomation
    private val spoken=CopyOnWriteArrayList<String>()
    private val sent=CopyOnWriteArrayList<String>()

    init {
        // Dialog windows such as the lookup are separate from the activity window.
        automation.serviceInfo=automation.serviceInfo.apply {
            flags=flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        AnnouncementLog.sink={ sent+=it }
        automation.setOnAccessibilityEventListener { event ->
            if(event.eventType==AccessibilityEvent.TYPE_ANNOUNCEMENT) spoken+=event.text.joinToString("")
        }
        val manager=instrumentation.targetContext.getSystemService(AccessibilityManager::class.java)
        val deadline=SystemClock.elapsedRealtime()+10_000
        while(!manager.isEnabled && SystemClock.elapsedRealtime()<deadline) SystemClock.sleep(50)
        check(manager.isEnabled) { "Accessibility did not turn on for the app" }
    }

    val announcements:List<String> get()=spoken.toList()

    /** Texts the app handed to the platform, whether or not they reached this probe. */
    val sentByApp:List<String> get()=sent.toList()
    fun sentByApp(text:String,from:Int=0)=sent.drop(from).any { it==text }

    /** True once an announcement equal to [text] arrived after the first [from] ones. */
    fun announced(text:String,from:Int=0)=spoken.drop(from).any { it==text }

    fun nodes(timeoutMs:Long=10_000,match:(AccessibilityNodeInfo)->Boolean):List<AccessibilityNodeInfo> {
        val deadline=SystemClock.elapsedRealtime()+timeoutMs
        var found=emptyList<AccessibilityNodeInfo>()
        while(SystemClock.elapsedRealtime()<deadline) {
            if(Build.VERSION.SDK_INT>=33) automation.clearCache()
            found=roots().flatMap { it.descendants().filter(match).toList() }
            if(found.isNotEmpty()) break
            SystemClock.sleep(100)
        }
        return found
    }

    /**
     * Every window root plus the active window. Android 7.0 leaves a window out of the window
     * list until its view root has registered with accessibility, and only rebuilds the list
     * when windows change, so right after accessibility turns on the list can hold only the
     * system bars. The active window is resolved on its own and is always searched.
     */
    private fun roots():List<AccessibilityNodeInfo> {
        val listed=automation.windows.mapNotNull { it.root }
        val active=automation.rootInActiveWindow?.takeIf { a -> listed.none { it.windowId==a.windowId } }
        return listed+listOfNotNull(active)
    }

    /** The windows this probe can read, for failure messages. */
    fun windows():List<String> =
        automation.windows.map { "${it.type}/${it.id}:${it.root?.packageName}" } +
            "active:${automation.rootInActiveWindow?.let { "${it.windowId}:${it.packageName}" }}"

    override fun close() { AnnouncementLog.sink=null; automation.setOnAccessibilityEventListener(null) }
}

internal fun AccessibilityNodeInfo.descendants(depth:Int=0):Sequence<AccessibilityNodeInfo> = sequence {
    yield(this@descendants)
    if(depth<40) for(i in 0 until childCount) getChild(i)?.let { yieldAll(it.descendants(depth+1)) }
}

internal fun AccessibilityNodeInfo.label()=text?.toString() ?: contentDescription?.toString()

internal fun AccessibilityNodeInfo.describe()=
    "$className text=${label()} enabled=$isEnabled click=$isClickable children=$childCount"

/** The unlabelled role node Compose adds under a clickable that merges child semantics. */
internal fun AccessibilityNodeInfo.isEmptyButton()=
    className=="android.widget.Button" && text.isNullOrEmpty() && contentDescription.isNullOrEmpty()
