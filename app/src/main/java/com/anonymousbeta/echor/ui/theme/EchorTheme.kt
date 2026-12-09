
package com.anonymousbeta.echor.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color

enum class EchorPalette(
    val title: String,
    val description: String,
    val accent: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color
) {
    EMERALD(
        "Emerald Protocol",
        "Graphite and electric green",
        Color(0xFF39E75F),
        Color(0xFF090C0A),
        Color(0xFF111713),
        Color(0xFF1B251E)
    ),

    VIOLET(
        "Violet Night",
        "Deep charcoal and violet",
        Color(0xFFA78BFA),
        Color(0xFF0D0B13),
        Color(0xFF171323),
        Color(0xFF272039)
    ),

    ARCTIC(
        "Arctic Blue",
        "Navy and icy blue",
        Color(0xFF38BDF8),
        Color(0xFF09121B),
        Color(0xFF101923),
        Color(0xFF1D2C3B)
    ),

    EMBER(
        "Ember",
        "Dark charcoal and amber",
        Color(0xFFF59E0B),
        Color(0xFF120E0B),
        Color(0xFF1C1512),
        Color(0xFF302219)
    ),

    ROSE(
        "Crimson Rose",
        "Burgundy and muted rose",
        Color(0xFFFB7185),
        Color(0xFF130D11),
        Color(0xFF1C1419),
        Color(0xFF302029)
    )
}

object EchorThemeController {

    private const val PREFS = "echor_preferences"
    private const val THEME_KEY = "selected_palette"

    var selectedPalette by mutableStateOf(EchorPalette.EMERALD)
        private set

    fun load(context: Context) {
        val preferences = context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        )

        val saved = preferences.getString(
            THEME_KEY,
            EchorPalette.EMERALD.name
        )

        selectedPalette = EchorPalette.entries.firstOrNull {
            it.name == saved
        } ?: EchorPalette.EMERALD
    }

    fun select(context: Context, palette: EchorPalette) {
        selectedPalette = palette

        context.getSharedPreferences(
            PREFS,
            Context.MODE_PRIVATE
        ).edit()
            .putString(THEME_KEY, palette.name)
            .apply()
    }
}

@Composable
fun EchorTheme(
    content: @Composable () -> Unit
) {
    val palette = EchorThemeController.selectedPalette

    val scheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = Color(0xFF071008),
        secondary = palette.accent,
        onSecondary = Color(0xFF071008),
        background = palette.background,
        onBackground = Color(0xFFF2F4F2),
        surface = palette.surface,
        onSurface = Color(0xFFF2F4F2),
        surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = Color(0xFFB8C0BA),
        outline = Color(0xFF343D36),
        error = Color(0xFFFF6464)
    )

    MaterialTheme(
        colorScheme = scheme,
        content = content
    )
}
