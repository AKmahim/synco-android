package com.synco.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.File
import kotlin.math.max

data class WallpaperPreset(val id: String, val base: Color, val draw: DrawScope.() -> Unit)

private fun DrawScope.glow(color: Color, cx: Float, cy: Float, r: Float) {
    val radius = max(size.width, size.height) * r
    drawRect(
        Brush.radialGradient(
            listOf(color, color.copy(alpha = 0f)),
            center = Offset(size.width * cx, size.height * cy),
            radius = radius,
        )
    )
}

val wallpaperPresets = listOf(
    // Default: plain graphite, a faint lift at the top so the surface reads as a pad
    WallpaperPreset("synco", Color(0xFF161719)) {
        glow(Color(0xFF26282C), 0.5f, 0f, 0.7f)
    },
    // Graphite with a whisper of the accent green
    WallpaperPreset("mint", Color(0xFF161719)) {
        glow(Color(0xFF54C88A).copy(alpha = 0.10f), 0.9f, 0.05f, 0.5f)
        glow(Color(0xFF26282C), 0.1f, 0.9f, 0.5f)
    },
    WallpaperPreset("aurora", Color(0xFF04050B)) {
        glow(Color(0xFF8A5A12), 0f, 0f, 0.35f)
        glow(Color(0xFF3B8580), 0.22f, 0.16f, 0.28f)
        glow(Color(0xFF2B1A6E), 0.45f, 0.4f, 0.45f)
        glow(Color(0xFF6A2A12).copy(alpha = 0.6f), 1f, 1f, 0.3f)
    },
    WallpaperPreset("ocean", Color(0xFF031521)) {
        glow(Color(0xFF0E6E8C), 0.2f, 0.1f, 0.6f)
        glow(Color(0xFF0A3D62), 0.9f, 0.8f, 0.5f)
    },
    WallpaperPreset("sunset", Color(0xFF1A0B2E)) {
        glow(Color(0xFFE06C4C), 0.5f, 0f, 0.55f)
        glow(Color(0xFF7A2D6E), 0.1f, 0.6f, 0.5f)
    },
    WallpaperPreset("rose", Color(0xFF1A0F1C)) {
        glow(Color(0xFF9C4A7A), 0.8f, 0.1f, 0.5f)
        glow(Color(0xFF42275A), 0.2f, 0.8f, 0.6f)
    },
    WallpaperPreset("midnight", Color(0xFF0B1020)) {
        glow(Color(0xFF243B55), 0.5f, 0.3f, 0.7f)
    },
    WallpaperPreset("graphite", Color(0xFF151515)) {
        glow(Color(0xFF3A3A3A), 0.5f, 0.2f, 0.7f)
    },
)

private fun wallpaperFile(context: Context) = File(context.filesDir, "wallpaper.jpg")

/** Copies a picked photo into app storage, downscaled. Returns true on success. */
fun importWallpaper(context: Context, uri: Uri): Boolean {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 1080 && bounds.outHeight / (sample * 2) >= 1080) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false
        wallpaperFile(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        true
    } catch (e: Exception) {
        false
    }
}

@Composable
fun Wallpaper(id: String, modifier: Modifier) {
    val context = LocalContext.current
    if (id.startsWith("photo")) {
        val bitmap = remember(id) {
            runCatching { BitmapFactory.decodeFile(wallpaperFile(context).path)?.asImageBitmap() }.getOrNull()
        }
        if (bitmap != null) {
            Box(modifier) {
                Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                // Dim so the top bar stays readable.
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
            }
            return
        }
    }
    val preset = wallpaperPresets.firstOrNull { it.id == id } ?: wallpaperPresets.first()
    Box(
        modifier
            .background(preset.base)
            .drawBehind { preset.draw(this) }
    )
}
