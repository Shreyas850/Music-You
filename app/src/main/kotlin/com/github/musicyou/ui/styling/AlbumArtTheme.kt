package com.github.musicyou.ui.styling

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette

/** Holds the artwork-derived palette for the whole app. */
object AlbumArtThemeState {
    val colors: MutableState<AlbumArtColors?> = mutableStateOf(null)

    fun update(colors: AlbumArtColors?) {
        this.colors.value = colors
    }
}

/** Colors extracted from the currently playing album artwork. */
@Immutable
data class AlbumArtColors(
    val dominant: Color,
    val vibrant: Color,
    val muted: Color,
    val onDominant: Color,
    val onVibrant: Color,
    val onMuted: Color
)

/** Extracts a small palette from [bitmap] using AndroidX Palette. */
fun extractAlbumArtColors(bitmap: Bitmap): AlbumArtColors {
    // Palette only works on software bitmaps and throws on some malformed inputs; fall back to
    // the default palette instead of crashing the player.
    val palette = runCatching {
        val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bitmap.config == Bitmap.Config.HARDWARE
        ) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            bitmap
        }
        Palette.from(source ?: bitmap).clearFilters().generate()
    }.getOrNull()

    fun swatchColor(swatch: Palette.Swatch?, fallback: Int): Color =
        Color(swatch?.rgb ?: fallback)

    fun swatchTextColor(swatch: Palette.Swatch?, fallback: Int): Color =
        Color(swatch?.titleTextColor ?: fallback)

    val dominant = palette?.dominantSwatch
    val vibrant = palette?.vibrantSwatch ?: palette?.darkVibrantSwatch ?: dominant
    val muted = palette?.mutedSwatch ?: palette?.lightMutedSwatch ?: dominant

    return AlbumArtColors(
        dominant = swatchColor(dominant, 0xFF445E91.toInt()),
        vibrant = swatchColor(vibrant, 0xFF445E91.toInt()),
        muted = swatchColor(muted, 0xFF575E71.toInt()),
        onDominant = swatchTextColor(dominant, 0xFFFFFFFF.toInt()),
        onVibrant = swatchTextColor(vibrant, 0xFFFFFFFF.toInt()),
        onMuted = swatchTextColor(muted, 0xFFFFFFFF.toInt())
    )
}

/** Builds a Material 3 color scheme from album artwork colors. */
fun albumArtColorScheme(colors: AlbumArtColors, darkTheme: Boolean): ColorScheme {
    val primary = colors.vibrant
    val secondary = colors.muted
    val tertiary = colors.dominant

    // blend(base, other, keep): 1 = pure base, 0 = pure other
    val surface = if (darkTheme) blend(primary, Color.Black, 0.10f) else blend(primary, Color.White, 0.06f)

    return if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = colors.onVibrant,
            primaryContainer = blend(primary, Color.Black, 0.65f),
            onPrimaryContainer = blend(primary, Color.White, 0.25f),
            secondary = secondary,
            onSecondary = colors.onMuted,
            secondaryContainer = blend(secondary, Color.Black, 0.65f),
            onSecondaryContainer = blend(secondary, Color.White, 0.25f),
            tertiary = tertiary,
            onTertiary = colors.onDominant,
            tertiaryContainer = blend(tertiary, Color.Black, 0.65f),
            onTertiaryContainer = blend(tertiary, Color.White, 0.25f),
            surface = surface,
            background = surface,
            surfaceVariant = blend(primary, Color.Black, 0.20f),
            onSurface = blend(primary, Color.White, 0.10f),
            onBackground = blend(primary, Color.White, 0.10f),
            onSurfaceVariant = blend(primary, Color.White, 0.30f),
            surfaceContainer = blend(primary, Color.Black, 0.12f),
            surfaceContainerHigh = blend(primary, Color.Black, 0.15f),
            surfaceContainerHighest = blend(primary, Color.Black, 0.18f),
            surfaceContainerLow = blend(primary, Color.Black, 0.08f),
            surfaceContainerLowest = blend(primary, Color.Black, 0.04f),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = colors.onVibrant,
            primaryContainer = blend(primary, Color.White, 0.20f),
            onPrimaryContainer = blend(primary, Color.Black, 0.20f),
            secondary = secondary,
            onSecondary = colors.onMuted,
            secondaryContainer = blend(secondary, Color.White, 0.20f),
            onSecondaryContainer = blend(secondary, Color.Black, 0.20f),
            tertiary = tertiary,
            onTertiary = colors.onDominant,
            tertiaryContainer = blend(tertiary, Color.White, 0.20f),
            onTertiaryContainer = blend(tertiary, Color.Black, 0.20f),
            surface = surface,
            background = surface,
            surfaceVariant = blend(primary, Color.White, 0.15f),
            onSurface = blend(primary, Color.Black, 0.15f),
            onBackground = blend(primary, Color.Black, 0.15f),
            onSurfaceVariant = blend(primary, Color.Black, 0.35f),
            surfaceContainer = blend(primary, Color.White, 0.10f),
            surfaceContainerHigh = blend(primary, Color.White, 0.15f),
            surfaceContainerHighest = blend(primary, Color.White, 0.20f),
            surfaceContainerLow = blend(primary, Color.White, 0.06f),
            surfaceContainerLowest = Color.White,
        )
    }
}

internal fun blend(base: Color, other: Color, primaryWeight: Float): Color {
    val weight = primaryWeight.coerceIn(0f, 1f)
    return Color(
        red = base.red * weight + other.red * (1f - weight),
        green = base.green * weight + other.green * (1f - weight),
        blue = base.blue * weight + other.blue * (1f - weight),
        alpha = 1f
    )
}

