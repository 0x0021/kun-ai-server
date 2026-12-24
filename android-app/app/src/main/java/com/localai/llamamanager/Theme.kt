package com.localai.llamamanager

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

data class AccentOption(val key: String, val name: String, val darkColor: Color, val lightColor: Color)

val ACCENTS = listOf(
    AccentOption("blue", "深海蓝", Color(0xFF4F8BFF), Color(0xFF2563EB)),
    AccentOption("green", "翡翠绿", Color(0xFF34D399), Color(0xFF059669)),
    AccentOption("purple", "星云紫", Color(0xFFA78BFA), Color(0xFF7C3AED)),
    AccentOption("orange", "暖阳橙", Color(0xFFFB923C), Color(0xFFEA580C)),
    AccentOption("cyan", "青瓷青", Color(0xFF22D3EE), Color(0xFF0891B2))
)

data class AppPalette(
    val bg: Color,
    val cardBg: Color,
    val fieldBg: Color,
    val logBg: Color,
    val cardBorder: Color,
    val primary: Color,
    val onPrimary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textMain: Color,
    val textSub: Color,
    val logText: Color,
    val warnBg: Color,
    val codeText: Color,
    val kwError: Color,
    val kwWarn: Color,
    val kwEvent: Color,
    val kwPerf: Color,
    val kwSearch: Color,
    val sourceColors: Map<String, Color>
)

object ThemeController {
    private const val PREFS = "ui_theme_prefs"
    private const val KEY_MODE = "theme_mode"     // auto / light / dark
    private const val KEY_ACCENT = "theme_accent" // blue / green / purple / orange / cyan

    var mode by mutableStateOf("auto")
    var accent by mutableStateOf("blue")
    var systemDark by mutableStateOf(true)

    val isDark: Boolean
        get() = when (mode) {
            "dark" -> true
            "light" -> false
            else -> systemDark
        }

    val palette: AppPalette
        get() = buildPalette(accent, isDark)

    fun init(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val m = sp.getString(KEY_MODE, "auto") ?: "auto"
        val a = sp.getString(KEY_ACCENT, "blue") ?: "blue"
        mode = if (m in listOf("auto", "light", "dark")) m else "auto"
        accent = if (ACCENTS.any { it.key == a }) a else "blue"
    }

    fun setMode(context: Context, m: String) {
        mode = m
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, m).apply()
    }

    fun setAccent(context: Context, a: String) {
        accent = a
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACCENT, a).apply()
    }
}

private fun buildPalette(accentKey: String, dark: Boolean): AppPalette {
    val spec = ACCENTS.firstOrNull { it.key == accentKey } ?: ACCENTS[0]
    return if (dark) {
        val p = spec.darkColor
        AppPalette(
            bg = lerp(Color(0xFF0F1117), p, 0.035f),
            cardBg = lerp(Color(0xFF1A1E28), p, 0.055f),
            fieldBg = lerp(Color(0xFF141822), p, 0.045f),
            logBg = lerp(Color(0xFF11141C), p, 0.035f),
            cardBorder = lerp(Color(0xFF2A3142), p, 0.16f),
            primary = p,
            onPrimary = if (accentKey == "orange" || accentKey == "cyan") Color(0xFF1A1206) else Color.White,
            success = Color(0xFF4ADE80),
            warning = Color(0xFFFBBF24),
            danger = Color(0xFFF87171),
            textMain = Color(0xFFE8ECF4),
            textSub = Color(0xFF98A2B8),
            logText = Color(0xFFD5DCE8),
            warnBg = Color(0xFF3A2318),
            codeText = Color(0xFFC8D6E5),
            kwError = Color(0xFFFF6B6B),
            kwWarn = Color(0xFFFFB74D),
            kwEvent = Color(0xFF4ADE80),
            kwPerf = Color(0xFF7CC4FF),
            kwSearch = Color(0xFFFFE066),
            sourceColors = mapOf(
                "service" to Color(0xFF8AB4FF),
                "watchdog" to Color(0xFFC792EA),
                "server-opencl" to Color(0xFF7CE0C3),
                "server-turnip" to Color(0xFF7CC4FF),
                "server-cpu" to Color(0xFFFFCC80),
                "boot" to Color(0xFFA5D6A7)
            )
        )
    } else {
        val p = spec.lightColor
        AppPalette(
            bg = lerp(Color(0xFFF4F6FA), p, 0.03f),
            cardBg = Color(0xFFFFFFFF),
            fieldBg = lerp(Color(0xFFF3F5FA), p, 0.035f),
            logBg = Color(0xFFFAFBFD),
            cardBorder = lerp(Color(0xFFDCE2EC), p, 0.16f),
            primary = p,
            onPrimary = Color.White,
            success = Color(0xFF16A34A),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textMain = Color(0xFF172033),
            textSub = Color(0xFF5B6578),
            logText = Color(0xFF253047),
            warnBg = Color(0xFFFEF3C7),
            codeText = Color(0xFF1F2A3D),
            kwError = Color(0xFFDC2626),
            kwWarn = Color(0xFFB45309),
            kwEvent = Color(0xFF15803D),
            kwPerf = Color(0xFF0369A1),
            kwSearch = Color(0xFFB45309),
            sourceColors = mapOf(
                "service" to Color(0xFF1D4ED8),
                "watchdog" to Color(0xFF7E22CE),
                "server-opencl" to Color(0xFF0F766E),
                "server-turnip" to Color(0xFF0369A1),
                "server-cpu" to Color(0xFFC2410C),
                "boot" to Color(0xFF15803D)
            )
        )
    }
}

val Bg: Color get() = ThemeController.palette.bg
val CardBg: Color get() = ThemeController.palette.cardBg
val FieldBg: Color get() = ThemeController.palette.fieldBg
val LogBg: Color get() = ThemeController.palette.logBg
val CardBorder: Color get() = ThemeController.palette.cardBorder
val Primary: Color get() = ThemeController.palette.primary
val Success: Color get() = ThemeController.palette.success
val Warning: Color get() = ThemeController.palette.warning
val Danger: Color get() = ThemeController.palette.danger
val TextMain: Color get() = ThemeController.palette.textMain
val TextSub: Color get() = ThemeController.palette.textSub

val AppColors: ColorScheme
    get() {
        val p = ThemeController.palette
        val base = if (ThemeController.isDark) darkColorScheme(
            primary = p.primary, onPrimary = p.onPrimary,
            background = p.bg, surface = p.cardBg,
            onBackground = p.textMain, onSurface = p.textMain, error = p.danger
        ) else lightColorScheme(
            primary = p.primary, onPrimary = p.onPrimary,
            background = p.bg, surface = p.cardBg,
            onBackground = p.textMain, onSurface = p.textMain, error = p.danger
        )
        return base.copy(
            surfaceVariant = p.fieldBg,
            onSurfaceVariant = p.textSub,
            surfaceContainerLowest = p.bg,
            surfaceContainerLow = p.cardBg,
            surfaceContainer = p.cardBg,
            surfaceContainerHigh = p.fieldBg,
            surfaceContainerHighest = p.fieldBg,
            outline = p.cardBorder,
            outlineVariant = p.cardBorder,
            onPrimary = p.onPrimary
        )
    }
