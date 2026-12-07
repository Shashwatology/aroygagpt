package org.aarogya.edge.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class AarogyaColors(
    val ivory: Color,
    val paper: Color,
    val parchment: Color,
    val forest: Color,
    val onForest: Color,
    val olive: Color,
    val oliveSoft: Color,
    val sageSoft: Color,
    val ink: Color,
    val muted: Color,
    val hairline: Color,
    val alertBg: Color,
    val alertBorder: Color,
    val alertInk: Color,
    val warnBg: Color,
)

private val LightPalette = AarogyaColors(
    ivory = Color(0xFFFAF7F0),
    paper = Color(0xFFFFFDF8),
    parchment = Color(0xFFF1ECE0),
    forest = Color(0xFF164234),
    onForest = Color(0xFFFFFFFF),
    olive = Color(0xFF5E6B47),
    oliveSoft = Color(0xFFE6EAD9),
    sageSoft = Color(0xFFDCE6DD),
    ink = Color(0xFF1B241E),
    muted = Color(0xFF525C54),
    hairline = Color(0xFFD7D2C5),
    alertBg = Color(0xFFFDF0F0),
    alertBorder = Color(0xFF9E2A2B),
    alertInk = Color(0xFF6B1415),
    warnBg = Color(0xFFF9EFE0),
)

private val DarkPalette = AarogyaColors(
    ivory = Color(0xFF101915),
    paper = Color(0xFF16221C),
    parchment = Color(0xFF1E2D26),
    forest = Color(0xFF9CC5B0),
    onForest = Color(0xFF0E261E),
    olive = Color(0xFFB4BF96),
    oliveSoft = Color(0xFF283526),
    sageSoft = Color(0xFF21352C),
    ink = Color(0xFFF0EDE4),
    muted = Color(0xFFB7C0B8),
    hairline = Color(0xFF2E3E36),
    alertBg = Color(0xFF331819),
    alertBorder = Color(0xFFE58B8B),
    alertInk = Color(0xFFFADADA),
    warnBg = Color(0xFF31281B),
)

private val HighContrastLightPalette = LightPalette.copy(
    ivory = Color(0xFFFFFFFF),
    paper = Color(0xFFFFFFFF),
    parchment = Color(0xFFF2F2EC),
    forest = Color(0xFF0B2E22),
    ink = Color(0xFF000000),
    muted = Color(0xFF263029),
    hairline = Color(0xFF4F5A52),
)

private val HighContrastDarkPalette = DarkPalette.copy(
    ivory = Color(0xFF000000),
    paper = Color(0xFF0C120F),
    parchment = Color(0xFF18221D),
    forest = Color(0xFFBBE6CE),
    ink = Color(0xFFFFFFFF),
    muted = Color(0xFFE0E6E1),
    hairline = Color(0xFF7D8C83),
)

val LocalAarogyaColors = staticCompositionLocalOf { LightPalette }

@Composable
fun AarogyaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    largeReading: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = when {
        darkTheme && highContrast -> HighContrastDarkPalette
        darkTheme -> DarkPalette
        highContrast -> HighContrastLightPalette
        else -> LightPalette
    }
    val scale = if (largeReading) 1.14f else 1.0f
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.forest,
            onPrimary = palette.onForest,
            secondary = palette.olive,
            secondaryContainer = palette.oliveSoft,
            onSecondaryContainer = palette.ink,
            background = palette.ivory,
            surface = palette.paper,
            surfaceContainer = palette.parchment,
            onBackground = palette.ink,
            onSurface = palette.ink,
            outline = palette.hairline,
        )
    } else {
        lightColorScheme(
            primary = palette.forest,
            onPrimary = palette.onForest,
            secondary = palette.olive,
            secondaryContainer = palette.oliveSoft,
            onSecondaryContainer = palette.ink,
            background = palette.ivory,
            surface = palette.paper,
            surfaceContainer = palette.parchment,
            onBackground = palette.ink,
            onSurface = palette.ink,
            outline = palette.hairline,
        )
    }
    val typography = Typography(
        headlineLarge = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal,
            fontSize = (30 * scale).sp,
            lineHeight = (40 * scale).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal,
            fontSize = (24 * scale).sp,
            lineHeight = (33 * scale).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Medium,
            fontSize = (20 * scale).sp,
            lineHeight = (28 * scale).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16 * scale).sp,
            lineHeight = (24 * scale).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = (16 * scale).sp,
            lineHeight = (25 * scale).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = (14.5 * scale).sp,
            lineHeight = (22.5 * scale).sp,
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = (12.5 * scale).sp,
            lineHeight = (19 * scale).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = (13.5 * scale).sp,
            lineHeight = (20 * scale).sp,
        ),
    )
    CompositionLocalProvider(LocalAarogyaColors provides palette) {
        MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
    }
}

@Composable
fun EditorialHeading(text: String, modifier: Modifier = Modifier) {
    val c = LocalAarogyaColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.headlineLarge,
        color = c.ink,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
fun SectionCaption(text: String, modifier: Modifier = Modifier) {
    val c = LocalAarogyaColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = c.muted,
        modifier = modifier,
    )
}

@Composable
fun QuietPanel(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalAarogyaColors.current.paper,
    borderColor: Color = LocalAarogyaColors.current.hairline,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun StatusPill(text: String, accent: Boolean = false) {
    val c = LocalAarogyaColors.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (accent) c.sageSoft else c.oliveSoft,
        border = BorderStroke(1.dp, c.hairline),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = c.ink,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
fun ScreenColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}
