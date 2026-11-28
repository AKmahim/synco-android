package com.synco.app.ui

import android.media.AudioManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.synco.app.R
import com.synco.app.SyncoApplication

/** Synco palette: neutral graphite surfaces, 1 px borders and a single green accent. */
object Palette {
    val Base = Color(0xFF161719)        // app background
    val Surface = Color(0xFF202225)     // cards, panels
    val Raised = Color(0xFF27292D)      // keys / buttons sitting on a surface
    val Border = Color(0xFF34363A)      // 1 px borders, dividers
    val Text = Color(0xFFEDEEF0)        // primary text
    val TextMuted = Color(0xFF9A9DA3)   // secondary text, idle icons
    val Accent = Color(0xFF54C88A)      // the one accent colour
    val AccentPressed = Color(0xFF45B077)
    val OnAccent = Color(0xFF0F1A14)    // text/icons on the accent
    val Danger = Color(0xFFE5534B)      // destructive actions, alerts
}

/** Semantic roles used throughout the UI, mapped onto [Palette]. */
object RColors {
    val Background = Palette.Base
    val SectionHeader = Palette.Base
    val Row = Palette.Surface
    val Divider = Palette.Border
    val Panel = Palette.Surface
    val Toolbar = Palette.Base
    val Key = Palette.Raised
    val KeyPressed = Color(0xFF32353A)
    val MouseButton = Palette.Raised
    val Accent = Palette.Accent
    val AccentLight = Palette.AccentPressed
    val Success = Palette.Accent
    val TextPrimary = Palette.Text
    val TextSecondary = Palette.TextMuted
    val Danger = Palette.Danger
    val IconMuted = Color(0xFF8B8E94)
}

/** Inter (variable font, bundled in res/font). Licence: assets/licenses/Inter-OFL.txt */
@OptIn(ExperimentalTextApi::class)
val Inter = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    }
)

private val typography = Typography().let { t ->
    fun TextStyle.inter() = copy(fontFamily = Inter)
    Typography(
        displayLarge = t.displayLarge.inter(), displayMedium = t.displayMedium.inter(), displaySmall = t.displaySmall.inter(),
        headlineLarge = t.headlineLarge.inter(), headlineMedium = t.headlineMedium.inter(), headlineSmall = t.headlineSmall.inter(),
        titleLarge = t.titleLarge.inter(), titleMedium = t.titleMedium.inter(), titleSmall = t.titleSmall.inter(),
        bodyLarge = t.bodyLarge.inter(), bodyMedium = t.bodyMedium.inter(), bodySmall = t.bodySmall.inter(),
        labelLarge = t.labelLarge.inter(), labelMedium = t.labelMedium.inter(), labelSmall = t.labelSmall.inter(),
    )
}

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(10.dp),
)

private val scheme = darkColorScheme(
    primary = Palette.Accent,
    onPrimary = Palette.OnAccent,
    primaryContainer = Color(0xFF1F3A2B),
    onPrimaryContainer = Palette.Text,
    secondary = Palette.Accent,
    onSecondary = Palette.OnAccent,
    tertiary = Palette.Accent,
    background = Palette.Base,
    surface = Palette.Surface,
    surfaceVariant = Palette.Raised,
    onBackground = Palette.Text,
    onSurface = Palette.Text,
    onSurfaceVariant = Palette.TextMuted,
    surfaceContainerLowest = Palette.Base,
    surfaceContainerLow = Palette.Surface,
    surfaceContainer = Palette.Surface,
    surfaceContainerHigh = Palette.Surface,
    surfaceContainerHighest = Palette.Raised,
    outline = Palette.Border,
    outlineVariant = Palette.Border,
    error = Palette.Danger,
)

@Composable
fun SyncoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes) {
        // Plain Text() calls outside Material components also get Inter.
        ProvideTextStyle(TextStyle(fontFamily = Inter), content)
    }
}

/** Haptic + optional click sound, honouring the user's settings. */
object Feedback {
    fun tap(view: View) {
        val s = SyncoApplication.settings
        if (s.haptics.value) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (s.tapSounds.value) {
            view.context.getSystemService(AudioManager::class.java)
                ?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.6f)
        }
    }

    fun heavy(view: View) {
        if (SyncoApplication.settings.haptics.value) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}
