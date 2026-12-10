package org.openlearntube

import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class StudyTypographyUiTest {
    @Test fun clozeAcceptsSubtitleApostropheAndLineWrapButNotADifferentWord() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val ctx=inst.targetContext.applicationContext
        val db=StudyDb.get(ctx)
        val dao=db.dao()
        val term="don’t\nstop"
        val sentence="Please $term."
        assertEquals(0,runBlocking { dao.cards().first().size })
        val id=runBlocking { dao.save(Card(source=Sample.id,title="Quiz typography fixture",start=3000,end=6000,
            sentence=sentence,lo=7,hi=7+term.length,gloss="",createdDay=today())) }
        val schedule=runBlocking { checkNotNull(dao.schedule(id)) }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val ui=NativeQuizFixtureUi(ctx.packageName)
                it.onActivity(ui::observeActivityWindow)
                // Today may place the Quiz row below a short screen; scroll like a screen reader would.
                ui.reveal("Quiz từ sổ từ")
                ui.click("Quiz từ sổ từ")
                ui.waitForLabel("Please […].")
                ui.type("dont stop")
                ui.click("Kiểm tra");ui.waitForLabel("Chưa đúng. Hãy thử lại.")
                ui.type("Don't stop")
                ui.click("Kiểm tra");ui.waitForLabel("Đúng!")
                ui.type("Don't run")
                ui.click("Kiểm tra");ui.waitForLabel("Chưa đúng. Hãy thử lại.")
                // The revealed sentence shows the subtitle's line break as a space, on one line.
                ui.click("Hiện đáp án");ui.waitForLabel(oneLine(sentence))
            }
            assertEquals(term,runBlocking { dao.card(id)?.word() })
            assertEquals(schedule,runBlocking { dao.schedule(id) })
            db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM ReviewEvent WHERE card=?",arrayOf<Any>(id)).use {
                assertTrue(it.moveToFirst());assertEquals(0,it.getInt(0))
            }
            Log.i("OLT-QuizExercise","typographicVariantAccepted=true spellingAndWordRequired=true originalAndScheduleUnchanged=true")
        } finally {
            runBlocking { dao.delete(id) }
        }
    }
}

/** Drives actual Android accessibility actions without replacing the application's frame clock. */
internal class NativeQuizFixtureUi(private val appPackage:String) {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val automation=instrumentation.uiAutomation
    private val testPackage=instrumentation.context.packageName
    private var observedActivity:MainActivity?=null

    private fun externalRootCategory(packageName:String?):String {
        // This probe is only for the disposable UI-test guest. Never emit
        // external package identities, node text, content descriptions or screenshots.
        val ime=runCatching {
            Settings.Secure.getString(instrumentation.targetContext.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')
        }.getOrNull()
        return when {
            packageName==null -> "unknown-owner"
            packageName==testPackage -> "test-runner"
            packageName==ime -> "ime"
            packageName=="android" -> "framework"
            packageName=="com.android.systemui" -> "system-ui"
            packageName=="com.google.android.apps.messaging" -> "google-messages"
            packageName in setOf("com.android.launcher","com.android.launcher2","com.android.launcher3",
                "com.google.android.launcher","com.google.android.googlequicksearchbox",
                "com.google.android.apps.nexuslauncher") -> "launcher"
            else -> "other"
        }
    }

    fun observeActivityWindow(activity:MainActivity) {
        observedActivity=activity
    }

    // Capture at failure only, with a bound even if the main thread is unresponsive.
    private fun activityEvidence():String {
        val activity=observedActivity ?: return "activity=unobserved"
        val ready=CountDownLatch(1)
        var state="activity=unavailable"
        val main=Handler(Looper.getMainLooper())
        if(!main.post {
            try {
                state="activity=${activity.lifecycle.currentState} focus=${activity.hasWindowFocus()}"
            } finally {
                ready.countDown()
            }
        }) return state
        return try {
            if(ready.await(350,TimeUnit.MILLISECONDS)) state else "activity=unresponsive"
        } catch(_:InterruptedException) {
            Thread.currentThread().interrupt()
            "activity=interrupted"
        }
    }
    private fun activeRoot():AccessibilityNodeInfo? {
        if(android.os.Build.VERSION.SDK_INT>=33) automation.clearCache()
        return automation.rootInActiveWindow
    }

    private fun walk(n:AccessibilityNodeInfo,depth:Int=0):Sequence<AccessibilityNodeInfo> = sequence {
        yield(n)
        if(depth<20) for(i in 0 until n.childCount) n.getChild(i)?.let{yieldAll(walk(it,depth+1))}
    }

    private fun nodes()=activeRoot()?.takeIf { it.packageName?.toString()==appPackage }
        ?.let { walk(it).filter { node -> node.isVisibleToUser } } ?: emptySequence()

    private fun matches(node:AccessibilityNodeInfo,label:String)=
        listOfNotNull(node.text,node.contentDescription).any{it.toString()==label}

    private fun <T:Any> await(label:String,evidence:()->String={""},read:()->T?):T {
        val end=SystemClock.elapsedRealtime()+10_000
        do {
            read()?.let { return it }
            SystemClock.sleep(45)
        } while(SystemClock.elapsedRealtime()<end)
        throw AssertionError("Native quiz condition not met: $label"+evidence())
    }

    fun waitForLabel(label:String)=await(label){nodes().singleOrNull { matches(it,label) }}

    /**
     * Scrolls the page through accessibility actions until [label] is on screen. Each scroll settles
     * before the next read, and the sweep runs forward and then back once, because a scroll still in
     * flight can carry the row past the viewport.
     */
    fun reveal(label:String) {
        await("window before revealing $label"){ nodes().firstOrNull() }
        for(direction in listOf(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD,AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
            for(step in 0 until 8) {
                if(nodes().any { matches(it,label) })return
                val scroller=nodes().firstOrNull { n -> n.actionList.any { it.id==direction } } ?: break
                if(!scroller.performAction(direction))break
                SystemClock.sleep(420)
            }
        }
        await("revealed $label"){ nodes().firstOrNull { matches(it,label) } }
    }

    fun click(label:String) {
        var evidence=""
        var targetPolls=0
        var testPolls=0
        var otherPolls=0
        var missingPolls=0
        var lastForeignPackage:String?=null
        val node=await("enabled action $label",{
            evidence+" [polls(target=$targetPolls,test=$testPolls,other=$otherPolls,none=$missingPolls) ${activityEvidence()} lastForeign=${externalRootCategory(lastForeignPackage)}]"
        }){
            val root=activeRoot()
            val rootPackage=root?.packageName?.toString()
            when {
                root==null -> {
                    missingPolls++
                    evidence=" [root=none]"
                    null
                }
                rootPackage!=appPackage -> {
                    // Track the test runner separately without exposing any other owner or node.
                    if(rootPackage==testPackage) testPolls++ else otherPolls++
                    lastForeignPackage=rootPackage
                    evidence=" [root=other]"
                    null
                }
                else -> {
                    targetPolls++
                    val scope=Rect().also(root::getBoundsInScreen)
                    val matching=walk(root).filter { matches(it,label) }.toList()
                    val visible=matching.filter { it.isVisibleToUser }
                    val actions=visible.mapNotNull { target ->
                        generateSequence(target){it.parent}.take(6).firstOrNull { n ->
                            n.isEnabled && n.isClickable && n.actionList.any { it.id==AccessibilityNodeInfo.ACTION_CLICK }
                        }
                    }.distinct()
                    evidence=" [root=target bounds=${scope.width()}x${scope.height()} matching=${matching.size}"+
                        " visible=${visible.size} enabledActions=${actions.size}]"
                    actions.singleOrNull()
                }
            }
        }
        assertTrue("Android rejected action $label"+evidence,node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }

    fun type(value:String) {
        fun field()=nodes().singleOrNull{it.isEnabled && it.isEditable &&
            it.actionList.any{act->act.id==AccessibilityNodeInfo.ACTION_SET_TEXT}}
        val editor=await("answer editor"){field()}
        val args=Bundle().apply{putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)}
        assertTrue("Android rejected answer edit",editor.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))
        await("answer edit displayed"){field()?.takeIf{it.text?.toString()==value}}
    }
}
