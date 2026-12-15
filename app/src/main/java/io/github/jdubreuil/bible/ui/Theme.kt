package io.github.jdubreuil.bible.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import io.github.jdubreuil.bible.data.ParallelKind

/**
 * Couleurs inspirées des manuscrits enluminés (comme l'app iPhone et la version web) :
 * bleu lapis pour les bandeaux, or pour les initiales, rouge « rubrique » pour les numéros de verset.
 */
@Immutable
data class BibleColors(
    val lapis: Color,
    val lapisDeep: Color,
    val gold: Color,
    val goldLight: Color,
    val rubric: Color,
    val vellum: Color,
    val mist: Color,
    val onLapis: Color,
    /** Liens et boutons : lapis en mode clair, or en mode sombre. */
    val accent: Color,
    val selection: Color,
    val highlight: Color,
    val parallel: Color,
    val quote: Color,
    val divergence: Color,
)

private val Light = BibleColors(
    lapis = Color(0xFF1D3A75), lapisDeep = Color(0xFF142A57), gold = Color(0xFFB8901F), goldLight = Color(0xFFE2C45C),
    rubric = Color(0xFFA3241F), vellum = Color(0xFFFFFDF9), mist = Color(0xFFE8ECF3), onLapis = Color(0xFFF4F1E8),
    accent = Color(0xFF1D3A75), selection = Color(0xFFFBEEC2), highlight = Color(0x99F6D97A),
    parallel = Color(0xFF2C7A55), quote = Color(0xFF2A63A8), divergence = Color(0xFFA3241F),
)

private val Dark = BibleColors(
    lapis = Color(0xFF223F7C), lapisDeep = Color(0xFF0D1A38), gold = Color(0xFFD9B64A), goldLight = Color(0xFFECD27E),
    rubric = Color(0xFFE57F6A), vellum = Color(0xFF171D2C), mist = Color(0xFF0D1A38), onLapis = Color(0xFFF4F1E8),
    accent = Color(0xFFECD27E), selection = Color(0xFF3A3418), highlight = Color(0x995E4C12),
    parallel = Color(0xFF6FCF9B), quote = Color(0xFF86B4EC), divergence = Color(0xFFF08A72),
)

val LocalBibleColors = staticCompositionLocalOf { Light }

/** Accès aux couleurs : BibleTheme.colors.lapis… */
object BibleTheme {
    val colors: BibleColors
        @Composable get() = LocalBibleColors.current
}

fun BibleColors.kind(kind: ParallelKind): Color = when (kind) {
    ParallelKind.PARALLEL -> parallel
    ParallelKind.QUOTE -> quote
    ParallelKind.DIVERGENCE -> divergence
}

@Composable
fun BibleTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val c = if (dark) Dark else Light
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.goldLight, onPrimary = Color(0xFF1B1608), secondary = c.goldLight,
            background = c.mist, surface = c.mist, surfaceContainer = c.vellum, surfaceContainerLow = c.vellum,
            primaryContainer = c.lapis, onPrimaryContainer = c.onLapis,
        )
    } else {
        lightColorScheme(
            primary = c.lapis, onPrimary = c.onLapis, secondary = c.lapis,
            background = c.mist, surface = c.mist, surfaceContainer = c.vellum, surfaceContainerLow = c.vellum,
            primaryContainer = c.selection, onPrimaryContainer = Color(0xFF23211D), onSurface = Color(0xFF23211D),
        )
    }
    CompositionLocalProvider(LocalBibleColors provides c) {
        MaterialTheme(colorScheme = scheme) {
            Surface(color = MaterialTheme.colorScheme.background, content = content)
        }
    }
}

/** Texte dont la première lettre est une grande initiale dorée (ouverture de chapitre, verset du jour). */
fun textWithInitial(text: String, fontSize: Float, initialColor: Color): AnnotatedString = buildAnnotatedString {
    val index = text.indexOfFirst { it.isLetter() }
    if (index < 0) {
        append(text)
        return@buildAnnotatedString
    }
    append(text.substring(0, index))
    withStyle(SpanStyle(color = initialColor, fontSize = (fontSize * 2.6f).sp, fontFamily = FontFamily.Serif)) {
        append(text[index])
    }
    append(text.substring(index + 1))
}
