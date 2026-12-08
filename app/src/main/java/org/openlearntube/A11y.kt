package org.openlearntube

import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.requestFocus
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

/** Input focus of one button, kept so its semantics can still report and request focus. */
@Stable internal class ButtonFocus {
    val requester=FocusRequester()
    var focused by mutableStateOf(false)
}

/**
 * Puts a Material button's role, label and enabled state on the button node itself.
 *
 * When a clickable node with a role merges child semantics, Compose adds an unlabelled child
 * node that carries only the role. Android exposes it as an `android.widget.Button` that is
 * always enabled, so TalkBack can land on an empty "Button" even under a disabled action.
 * Clearing the button's own semantics removes that node and its text child. Material's click,
 * role and disabled state are cleared too, so they are set again here. Modifiers placed before
 * this one (test tags, state descriptions, selection) are applied after the clear and survive.
 */
internal fun Modifier.buttonSemantics(
    label:String,
    enabled:Boolean,
    focus:ButtonFocus,
    role:Role=Role.Button,
    /** A second visible line, such as a result's channel, read after the label. */
    detail:String?=null,
    onClick:()->Unit,
):Modifier = focusRequester(focus.requester)
    .onFocusChanged { focus.focused=it.isFocused }
    .clearAndSetSemantics {
        this.role=role
        if(detail.isNullOrBlank()) text=AnnotatedString(label)
        else set(SemanticsProperties.Text,listOf(AnnotatedString(label),AnnotatedString(detail)))
        onClick { if(enabled) onClick(); enabled }
        if(enabled) {
            focused=focus.focused
            requestFocus { focus.requester.requestFocus(); true }
        } else disabled()
    }

/**
 * Speaks a one-off result to the active screen reader.
 *
 * A polite live region does not work for these events in Compose: TalkBack only speaks a
 * content change whose source node is itself a live region, and Compose sources a newly shown
 * node or a changed child at another node. This platform call is deprecated on API 36 in favour
 * of live regions and pane titles for that reason, but remains the only reliable route here.
 */
internal fun View.announce(text:String) {
    if(text.isBlank())return
    @Suppress("DEPRECATION") announceForAccessibility(text)
}

/** Lets instrumentation pin touch exploration without enabling a real screen reader. */
internal object ScreenReader {
    var touchExplorationOverride by mutableStateOf<Boolean?>(null)
}

/** True while a screen reader such as TalkBack explores the screen by touch. */
@Composable internal fun touchExplorationEnabled():Boolean {
    val ctx=LocalContext.current
    val manager=remember(ctx) { ctx.getSystemService(AccessibilityManager::class.java) }
    var enabled by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled==true) }
    DisposableEffect(manager) {
        val listener=AccessibilityManager.TouchExplorationStateChangeListener { enabled=it }
        manager?.addTouchExplorationStateChangeListener(listener)
        enabled=manager?.isTouchExplorationEnabled==true
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return ScreenReader.touchExplorationOverride ?: enabled
}

/** Spoken after the learner widens or narrows the looked-up phrase. */
internal fun phraseAnnouncement(term:String,firstGloss:String?):String =
    "$term. " + (firstGloss?.takeIf(String::isNotBlank) ?: NO_ENTRY)

internal const val NO_ENTRY="Chưa có mục từ. Bạn có thể ghi nghĩa riêng hoặc chỉ lưu câu."
internal const val LOOKUP_CLOSED="Đã đóng bảng tra từ."
