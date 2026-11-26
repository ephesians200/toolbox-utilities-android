package com.toolbox.utilities.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.toolbox.utilities.data.AppPrefs

/** Returns a haptic trigger that respects the "Haptic feedback" switch in Options. */
@Composable
fun rememberHaptic(): (HapticFeedbackType) -> Unit {
    val ctx = LocalContext.current
    val prefs = remember { AppPrefs.get(ctx) }
    val enabled by prefs.haptics.collectAsState(initial = true)
    val haptic = LocalHapticFeedback.current
    return remember(enabled, haptic) { { type: HapticFeedbackType -> if (enabled) haptic.performHapticFeedback(type) } }
}
