package com.synco.app.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synco.app.ui.Feedback
import com.synco.app.ui.RColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A keyboard-style button.
 * @param repeat fire repeatedly while held (arrows, backspace, volume…)
 * @param onLongClick optional long-press action (not combined with [repeat])
 */
@Composable
fun KeyButton(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    outlined: Boolean = false,
    repeat: Boolean = false,
    color: Color = RColors.Key,
    corner: Dp = 8.dp,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val click by rememberUpdatedState(onClick)
    val longClick by rememberUpdatedState(onLongClick)
    val shape = RoundedCornerShape(corner)

    Box(
        modifier
            .clip(shape)
            .background(
                when {
                    pressed -> RColors.KeyPressed
                    highlighted -> RColors.Accent.copy(alpha = 0.16f)
                    else -> color
                }
            )
            .border(
                1.dp,
                when {
                    outlined || highlighted -> RColors.Accent
                    color == Color.Transparent || color == RColors.Accent -> Color.Transparent
                    else -> RColors.Divider
                },
                shape,
            )
            .pointerInput(repeat) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    pressed = true
                    Feedback.tap(view)
                    var longFired = false
                    val job: Job? = when {
                        repeat -> {
                            click()
                            scope.launch {
                                delay(380)
                                while (true) { click(); delay(60) }
                            }
                        }
                        longClick != null -> scope.launch {
                            delay(500)
                            longFired = true
                            Feedback.heavy(view)
                            longClick?.invoke()
                        }
                        else -> null
                    }
                    val up = waitForUpOrCancellation()
                    job?.cancel()
                    pressed = false
                    if (up != null && !repeat && !longFired) click()
                }
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
fun KeyLabel(text: String, size: Int = 17, color: Color = RColors.TextPrimary) {
    Text(text, color = color, fontSize = size.sp, maxLines = 1)
}
