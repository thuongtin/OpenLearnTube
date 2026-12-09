package org.openlearntube

import android.os.Build
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

/**
 * Asks the keyboard not to offer word suggestions for the text fields in [content].
 *
 * A cloze answer field must not let the keyboard predict the missing word. Compose 1.7 has no keyboard option for
 * this ([androidx.compose.foundation.text.KeyboardOptions.autoCorrectEnabled] only drops auto-correct, and a password
 * keyboard type hides the letters), so the editor info is adjusted on its way to the keyboard. The text stays visible
 * and accessibility services still see an ordinary text field.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NoSuggestions(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod(object : PlatformTextInputMethodRequest {
                override fun createInputConnection(outAttributes: EditorInfo): InputConnection =
                    request.createInputConnection(outAttributes).also {
                        outAttributes.inputType = withoutSuggestions(outAttributes.inputType)
                        // Nor should the keyboard learn the answers typed here.
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            outAttributes.imeOptions = outAttributes.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                        }
                    }
            })
        },
        content = content,
    )
}

/**
 * Plain text input types become a visible-password text field without suggestions, auto-correct or auto-complete;
 * other types are left alone.
 *
 * The no-suggestions flag is only a hint, and Gboard 2026 still fills its suggestion strip with it set (checked on an
 * API 36 emulator). Keyboards do drop the strip for the visible-password variation, which keeps every letter on
 * screen. Compose marks a field as a password for accessibility only from its visual transformation, so TalkBack
 * still reads this one as ordinary text.
 */
internal fun withoutSuggestions(inputType: Int): Int {
    if (inputType and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return inputType
    if (inputType and InputType.TYPE_MASK_VARIATION != InputType.TYPE_TEXT_VARIATION_NORMAL) return inputType
    return (inputType or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) and
        (InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE).inv()
}
