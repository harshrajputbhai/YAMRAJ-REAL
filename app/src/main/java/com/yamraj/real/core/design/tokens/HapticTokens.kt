package com.yamraj.real.core.design.tokens

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView

enum class HapticCue {
    TAB_DETENT,
    TOGGLE_SNAP,
    SLIDER_STEP,
    BUTTON_CONFIRM,
    LOCK_KEYPAD_TAP,
    SHEET_PRESENT
}

object HapticTokens {

    val composeCue: Map<HapticCue, HapticFeedbackType> = mapOf(
        HapticCue.TAB_DETENT to HapticFeedbackType.TextHandleMove,
        HapticCue.TOGGLE_SNAP to HapticFeedbackType.LongPress,
        HapticCue.SLIDER_STEP to HapticFeedbackType.TextHandleMove,
        HapticCue.BUTTON_CONFIRM to HapticFeedbackType.LongPress,
        HapticCue.LOCK_KEYPAD_TAP to HapticFeedbackType.TextHandleMove,
        HapticCue.SHEET_PRESENT to HapticFeedbackType.LongPress
    )

    fun fire(view: View?, cue: HapticCue) {
        if (view == null) return
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            when (cue) {
                HapticCue.TAB_DETENT -> HapticFeedbackConstants.CLOCK_TICK
                HapticCue.TOGGLE_SNAP -> HapticFeedbackConstants.CONFIRM
                HapticCue.SLIDER_STEP -> HapticFeedbackConstants.CLOCK_TICK
                HapticCue.BUTTON_CONFIRM -> HapticFeedbackConstants.CONFIRM
                HapticCue.LOCK_KEYPAD_TAP -> HapticFeedbackConstants.KEYBOARD_TAP
                HapticCue.SHEET_PRESENT -> HapticFeedbackConstants.CONTEXT_CLICK
            }
        } else {
            when (cue) {
                HapticCue.TOGGLE_SNAP, HapticCue.BUTTON_CONFIRM -> HapticFeedbackConstants.VIRTUAL_KEY
                else -> HapticFeedbackConstants.KEYBOARD_TAP
            }
        }
        view.performHapticFeedback(constant)
    }
}

class HapticDispatcher(private val view: View?) {
    fun fire(cue: HapticCue) = HapticTokens.fire(view, cue)
}

@Composable
fun rememberHapticDispatcher(): HapticDispatcher {
    val view = LocalView.current
    return remember(view) { HapticDispatcher(view) }
}

val LocalHaptics = staticCompositionLocalOf<HapticDispatcher> {
    HapticDispatcher(null)
}
