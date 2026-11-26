package com.toolbox.utilities.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** True when the user turned system animations off (Developer options / "Remove animations"). */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/** Springy press feedback + ripple for any tappable card or row. */
fun Modifier.pressScale(onClick: () -> Unit): Modifier = composed {
    val reduce = rememberReduceMotion()
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && !reduce) 0.96f else 1f, spring(dampingRatio = 0.55f, stiffness = 600f), label = "press")
    Modifier
        .graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = src, indication = LocalIndication.current, role = Role.Button, onClick = onClick)
}

/** Fades + slides content in once (about 40 ms per index, capped). Keeps its layout space so nothing jumps. */
@Composable
fun StaggerIn(index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val reduce = rememberReduceMotion()
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!shown) { if (!reduce) delay(index.coerceAtMost(8) * 40L); shown = true }
    }
    val a by animateFloatAsState(if (shown || reduce) 1f else 0f, tween(300), label = "stagger")
    Box(modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 24.dp.toPx() }) { content() }
}

/** A soft light sweep, e.g. over the primary button on the paywall. Apply after clip(). */
fun Modifier.shimmerSweep(): Modifier = composed {
    val reduce = rememberReduceMotion()
    if (reduce) Modifier else {
        val t = rememberInfiniteTransition(label = "shimmer")
        val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "x")
        Modifier.drawWithContent {
            drawContent()
            val start = x * size.width
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                    start = Offset(start, 0f), end = Offset(start + size.width * 0.4f, size.height),
                )
            )
        }
    }
}

/** Placeholder card shown while a tool is running or an on-device model is loading. */
@Composable
fun SkeletonCard(modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val t = rememberInfiniteTransition(label = "skeleton")
    val pulse by t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse")
    val alpha = if (reduce) 0.7f else pulse
    @Composable fun bar(w: Float, h: Int) = Box(
        Modifier.fillMaxWidth(w).height(h.dp).clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f * alpha))
    )
    Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            bar(0.35f, 16); Spacer(Modifier.height(14.dp)); bar(1f, 14); Spacer(Modifier.height(8.dp)); bar(0.8f, 14); Spacer(Modifier.height(8.dp)); bar(0.55f, 14)
        }
    }
}

// ---- Shared-element transitions (tool icon flies from the list row into the tool screen) ----

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedIcon(key: String): Modifier {
    val st = LocalSharedScope.current ?: return this
    val av = LocalAnimScope.current ?: return this
    return with(st) { this@sharedIcon.sharedElement(rememberSharedContentState(key = key), animatedVisibilityScope = av) }
}
