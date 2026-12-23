package app.live.sanctuary.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Warm Calm Sanctuary design tokens.
 * Every neutral shares a cohesive warm stone/linen undertone — never cold dead grey.
 */
@Immutable
data class LiveColorTokens(
    val canvas: Color,
    val surface: Color,
    val card: Color,
    val well: Color,
    val border: Color,
    val borderSubtle: Color,
    val ink: Color,
    val mutedInk: Color,
    val subtleInk: Color,
    val sage: Color,
    val sageDeep: Color,
    val sageSoft: Color,
    val onSage: Color,
    val ochre: Color,
    val ochreSoft: Color,
    val onOchre: Color,
    val terracotta: Color,
    val terracottaSoft: Color,
    val onTerracotta: Color,
    val isDark: Boolean
)

val LightLiveColors = LiveColorTokens(
    canvas = Color(0xFFF6F2EA),
    surface = Color(0xFFFDFBF7),
    card = Color(0xFFFFFFFF),
    well = Color(0xFFECE6DA),
    border = Color(0xFFDFD7C8),
    borderSubtle = Color(0xFFEBE4D7),
    ink = Color(0xFF1F1D19),
    mutedInk = Color(0xFF575248),
    subtleInk = Color(0xFF5D574C),
    sage = Color(0xFF4A6B53),
    sageDeep = Color(0xFF36523E),
    sageSoft = Color(0xFFE5EEE7),
    onSage = Color(0xFFFDFBF7),
    ochre = Color(0xFF8A5826),
    ochreSoft = Color(0xFFF4E9DC),
    onOchre = Color(0xFFFDFBF7),
    terracotta = Color(0xFFA94A3E),
    terracottaSoft = Color(0xFFF7E4E1),
    onTerracotta = Color(0xFFFDFBF7),
    isDark = false
)

val DarkLiveColors = LiveColorTokens(
    canvas = Color(0xFF11100E),
    surface = Color(0xFF1A1815),
    card = Color(0xFF23201C),
    well = Color(0xFF2B2722),
    border = Color(0xFF36312B),
    borderSubtle = Color(0xFF2D2924),
    ink = Color(0xFFF1ECE2),
    mutedInk = Color(0xFFB3AA9B),
    subtleInk = Color(0xFF9C9385),
    sage = Color(0xFF7DA386),
    sageDeep = Color(0xFF9AC0A3),
    sageSoft = Color(0xFF202E24),
    onSage = Color(0xFF111612),
    ochre = Color(0xFFCFA06B),
    ochreSoft = Color(0xFF31261B),
    onOchre = Color(0xFF1B140C),
    terracotta = Color(0xFFD47A6E),
    terracottaSoft = Color(0xFF341F1D),
    onTerracotta = Color(0xFF1E0F0D),
    isDark = true
)

object LiveSpacing {
    val screenHorizontal = 20.dp
    val screenVertical = 16.dp
    val cardPadding = 16.dp
    val cardGap = 14.dp
    val sectionGap = 24.dp
    val itemGap = 10.dp
    val compactGap = 6.dp
    val minTouchTarget = 48.dp
}

object LiveRadii {
    val card = 20.dp
    val well = 16.dp
    val button = 14.dp
    val chip = 12.dp
    val pill = 999.dp
}
