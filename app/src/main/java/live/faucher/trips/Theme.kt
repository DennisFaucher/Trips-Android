package live.faucher.trips

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palette lifted from the PWA's style.css.
object Pwa {
    val bg = Color(0xFFEEE7D0)
    val panel = Color(0xFFFBF7E9)
    val panel2 = Color(0xFFF1EAD4)
    val border = Color(0xFF8C8068)
    val text = Color(0xFF28251F)
    val muted = Color(0xFF6D6658)
    val accent = Color(0xFFC52219)
    val accentDark = Color(0xFF8F1712)
    val cream = Color(0xFFFFF8E6)
    val green = Color(0xFF47613E)
    val amber = Color(0xFF946315)
    val red = Color(0xFFA91E18)
    val blue = Color(0xFF315E68)
    val dotted = Color(0xFFB8AD95)
}

private val scheme = lightColorScheme(
    primary = Pwa.accent, onPrimary = Pwa.cream,
    secondary = Pwa.blue, onSecondary = Pwa.cream,
    tertiary = Pwa.green,
    background = Pwa.bg, onBackground = Pwa.text,
    surface = Pwa.panel, onSurface = Pwa.text,
    surfaceVariant = Pwa.panel2, onSurfaceVariant = Pwa.muted,
    surfaceTint = Color.Transparent,
    surfaceContainerHigh = Pwa.panel, surfaceContainerHighest = Pwa.panel2,
    surfaceContainerLow = Pwa.panel, surfaceContainer = Pwa.panel, surfaceContainerLowest = Pwa.panel,
    outline = Pwa.border, outlineVariant = Pwa.dotted,
    error = Pwa.red, onError = Pwa.cream,
)

private val serif = FontFamily.Serif
private val typography = Typography(
    headlineLarge = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp),
    headlineMedium = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = serif, fontWeight = FontWeight.Bold, fontSize = 17.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.8.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp), small = RoundedCornerShape(2.dp),
    medium = RoundedCornerShape(3.dp), large = RoundedCornerShape(3.dp), extraLarge = RoundedCornerShape(3.dp),
)

@Composable
fun TripsTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes, content = content)
}

/** Cream panel with thin tan border; `accentTop` adds the PWA's red top rule. */
@Composable
fun Panel(modifier: Modifier = Modifier, accentTop: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(3.dp)
    Column(
        modifier
            .shadow(2.dp, shape)
            .background(Pwa.panel, shape)
            .border(1.dp, Pwa.border, shape)
            .then(if (accentTop) Modifier.drawBehind { drawRect(Pwa.accent, size = androidx.compose.ui.geometry.Size(size.width, 4.dp.toPx())) } else Modifier)
            .padding(start = 16.dp, end = 16.dp, top = if (accentTop) 20.dp else 14.dp, bottom = 14.dp),
        content = content,
    )
}

@Composable
fun Eyebrow(text: String) =
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = Pwa.accent)

/** Outlined small-caps tag, like the PWA's .item-type. */
@Composable
fun TypeTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
        color = Color(0xFF5E5547),
        modifier = modifier.border(1.dp, Color(0xFFB6A88C)).padding(horizontal = 6.dp, vertical = 3.dp),
    )
}

enum class BadgeKind { SCHEDULED, ACTIVE, DONE, WARN, BAD }

@Composable
fun Badge(text: String, kind: BadgeKind) {
    val (bg, fg, bd) = when (kind) {
        BadgeKind.SCHEDULED -> Triple(Color(0xFFECE7D8), Color(0xFF575144), Pwa.border)
        BadgeKind.ACTIVE -> Triple(Color(0xFFDCE8E8), Color(0xFF244B54), Pwa.blue)
        BadgeKind.DONE -> Triple(Color(0xFFE2E9D8), Color(0xFF354D2F), Pwa.green)
        BadgeKind.WARN -> Triple(Color(0xFFF2E5C9), Color(0xFF70490D), Pwa.amber)
        BadgeKind.BAD -> Triple(Color(0xFFF1DCD4), Color(0xFF7F1A14), Pwa.red)
    }
    Text(
        text.uppercase(), color = fg, style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.background(bg, RoundedCornerShape(2.dp)).border(1.dp, bd, RoundedCornerShape(2.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Red underlined text button, like .ghost in the PWA. */
@Composable
fun GhostButton(text: String, onClick: () -> Unit) =
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
        Text(text, color = Pwa.accent, style = MaterialTheme.typography.bodyMedium.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline))
    }

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier,
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Pwa.accent, contentColor = Pwa.cream),
        border = BorderStroke(1.dp, Color(0xFF941B14)),
    ) { Text(text.uppercase(), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp)) }

@Composable
fun BarButton(text: String, onClick: () -> Unit) =
    TextButton(onClick = onClick, colors = ButtonDefaults.textButtonColors(contentColor = Pwa.cream)) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }

@Composable
fun DottedDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).drawBehind {
        drawLine(Pwa.dotted, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())))
    })
}

@Composable
fun SectionHeading(text: String) {
    Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(Pwa.border))
    }
}

/** Red app bar with the PWA's dark-red bottom rule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PwaTopBar(title: String, serifCaps: Boolean = false, navigation: @Composable () -> Unit = {}, actions: @Composable RowScope.() -> Unit = {}) {
    Column {
        TopAppBar(
            title = {
                Text(
                    if (serifCaps) title.uppercase() else title,
                    style = if (serifCaps) MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.2.sp) else MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
            },
            navigationIcon = navigation, actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Pwa.accent, titleContentColor = Pwa.cream),
        )
        Box(Modifier.fillMaxWidth().height(3.dp).background(Pwa.accentDark))
    }
}
