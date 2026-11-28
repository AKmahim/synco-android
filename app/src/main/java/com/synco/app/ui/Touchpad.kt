package com.synco.app.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.synco.app.SyncoApplication
import com.synco.app.net.RemoteClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Pointer speed curve: slow movements stay precise, fast flicks cover the screen. */
private fun accelerate(dpDelta: Offset, tracking: Float): Offset {
    val base = 0.8f + tracking * 2.4f
    val magnitude = dpDelta.getDistance()
    val factor = base * (1f + min(magnitude / 6f, 2.5f) * 0.6f)
    return dpDelta * factor
}

private fun scrollFactor(speed: Float) = 1.2f + speed * 6f

/**
 * The trackpad surface.
 *  - 1 finger: move · tap = left click · tap then hold+move = drag
 *  - 2 fingers: scroll · tap = right click
 *  - 3 fingers: swipe up = Mission Control, down = App Exposé, left/right = switch Space · tap = middle click
 */
@Composable
fun Touchpad(modifier: Modifier, mods: ModifierState) {
    val settings = SyncoApplication.settings
    val tracking = settings.trackingSpeed.value
    val scrollSpeed = settings.scrollSpeed.value
    val natural = settings.naturalScroll.value
    val view = LocalView.current

    // Remembered across gestures for tap-and-drag detection.
    val lastTap = remember { longArrayOf(0L) }
    val lastTapPos = remember { arrayOf(Offset.Zero) }

    Box(
        modifier.pointerInput(tracking, scrollSpeed, natural) {
            val slop = viewConfiguration.touchSlop
            val dens = density
            awaitEachGesture {
                val first = awaitFirstDown(requireUnconsumed = false)
                val t0 = first.uptimeMillis
                var tEnd = t0
                var maxPointers = 1
                var travel = 0f
                var dragging = false
                val tapThenHold = t0 - lastTap[0] < 300 &&
                    (first.position - lastTapPos[0]).getDistance() < 60 * dens
                var three = Offset.Zero
                var threeFired = false

                while (true) {
                    val event = awaitPointerEvent()
                    val active = event.changes.filter { it.pressed }
                    maxPointers = max(maxPointers, active.size)
                    tEnd = event.changes.maxOf { it.uptimeMillis }

                    when {
                        active.size == 1 && maxPointers == 1 -> {
                            val d = active[0].positionChange()
                            travel += d.getDistance()
                            if (tapThenHold && !dragging && travel > slop) {
                                dragging = true
                                RemoteClient.mouse("l", "down", mods.active(), clickCount = 1)
                            }
                            if (d != Offset.Zero) {
                                val m = accelerate(d / dens, tracking)
                                RemoteClient.move(m.x, m.y)
                            }
                        }

                        active.size == 2 -> {
                            val d = active.map { it.positionChange() }.reduce { a, b -> a + b } / 2f
                            travel += d.getDistance()
                            if (d != Offset.Zero) {
                                val k = scrollFactor(scrollSpeed) * if (natural) 1f else -1f
                                RemoteClient.scroll(d.x / dens * k, d.y / dens * k)
                            }
                        }

                        active.size >= 3 -> {
                            val d = active.map { it.positionChange() }.reduce { a, b -> a + b } / active.size.toFloat()
                            travel += d.getDistance()
                            three += d / dens
                            if (!threeFired && (abs(three.x) > 50 || abs(three.y) > 50)) {
                                threeFired = true
                                val action = if (abs(three.y) > abs(three.x)) {
                                    if (three.y < 0) "missioncontrol" else "appexpose"
                                } else {
                                    if (three.x < 0) "spaceright" else "spaceleft"
                                }
                                RemoteClient.system(action)
                                Feedback.tap(view)
                            }
                        }
                    }
                    event.changes.forEach { it.consume() }
                    if (event.changes.none { it.pressed }) break
                }

                val duration = tEnd - t0
                if (dragging) {
                    RemoteClient.mouse("l", "up", mods.active())
                    mods.consume()
                } else if (travel < slop * 1.5f && duration < 300) {
                    when (maxPointers) {
                        1 -> {
                            RemoteClient.mouse("l", "click", mods.active())
                            lastTap[0] = tEnd
                            lastTapPos[0] = first.position
                        }
                        2 -> RemoteClient.mouse("r", "click", mods.active())
                        else -> RemoteClient.mouse("m", "click", mods.active())
                    }
                    mods.consume()
                    Feedback.tap(view)
                }
            }
        }
    )
}

/** The vertical "one-hand slider" for scrolling, with tap/hold arrows at each end. */
@Composable
fun ScrollStrip(modifier: Modifier) {
    val settings = SyncoApplication.settings
    val scrollSpeed = settings.scrollSpeed.value
    val natural = settings.naturalScroll.value
    val dens = LocalDensity.current.density

    Column(
        modifier
            .fillMaxHeight()
            .width(56.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0.02f), Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0.02f))
                )
            )
            .pointerInput(scrollSpeed, natural) {
                awaitEachGesture {
                    awaitFirstDown()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        val d = change.positionChange()
                        if (d.y != 0f) {
                            val k = scrollFactor(scrollSpeed) * 1.4f * if (natural) 1f else -1f
                            RemoteClient.scroll(0f, d.y / dens * k)
                        }
                        change.consume()
                        if (!change.pressed) break
                    }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RepeatArrow(Icons.Filled.KeyboardArrowUp) { RemoteClient.scroll(0f, 40f) }
        Spacer(Modifier.weight(1f))
        RepeatArrow(Icons.Filled.KeyboardArrowDown) { RemoteClient.scroll(0f, -40f) }
    }
}

@Composable
private fun RepeatArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, onStep: () -> Unit) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    Box(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .size(56.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    Feedback.tap(view)
                    onStep()
                    val job: Job = scope.launch {
                        delay(350)
                        while (true) { onStep(); delay(50) }
                    }
                    waitForUpOrCancellation()
                    job.cancel()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = Palette.TextMuted)
    }
}

/** Hold to move the pointer by tilting the phone (gyroscope). */
@Composable
fun GyroButton(modifier: Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val tracking = SyncoApplication.settings.trackingSpeed.value
    var active by remember { mutableStateOf(false) }
    val sensorManager = remember { context.getSystemService(SensorManager::class.java) }
    val gyro = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE) } ?: return

    val listener = remember(tracking) {
        object : SensorEventListener {
            var lastTs = 0L
            override fun onSensorChanged(e: SensorEvent) {
                if (lastTs != 0L) {
                    val dt = (e.timestamp - lastTs) / 1_000_000_000f
                    val k = (500f + tracking * 900f) * dt
                    // Yaw (z) moves horizontally, pitch (x) vertically.
                    RemoteClient.move(-e.values[2] * k, -e.values[0] * k)
                }
                lastTs = e.timestamp
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
    }

    Box(
        modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(if (active) Palette.Accent else Palette.Surface.copy(alpha = 0.85f))
            .pointerInput(listener) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    active = true
                    Feedback.tap(view)
                    listener.lastTs = 0L
                    sensorManager?.registerListener(listener, gyro, SensorManager.SENSOR_DELAY_GAME)
                    waitForUpOrCancellation()
                    sensorManager?.unregisterListener(listener)
                    active = false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.ScreenRotation, "Gyro mouse", tint = if (active) Palette.OnAccent else Palette.Text)
    }
}
