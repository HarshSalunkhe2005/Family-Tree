package familytree.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The look comes from the bahi, the red cloth-bound books in which India's
 * genealogists write families down: madder cloth, paper slips, cotton thread,
 * and turmeric for marriages and whatever is chosen.
 */
object Ink {
    val Cloth = Color(0xFF8E2618)
    val ClothDark = Color(0xFF6F1A10)
    val Paper = Color(0xFFFFFFFF)
    val PaperShade = Color(0xFFF3ECEA)
    val Text = Color(0xFF2A1310)
    val Muted = Color(0xFF6B5450)
    val Thread = Color(0xFFF0C9BE)
    val Turmeric = Color(0xFFFFC42E)
    val Line = Color(0xFFDCCBC7)
}

private val Mukta = FontFamily(
    Font("fonts/Mukta-Regular.ttf", FontWeight.Normal),
    Font("fonts/Mukta-SemiBold.ttf", FontWeight.SemiBold),
)
val Yatra = FontFamily(Font("fonts/YatraOne-Regular.ttf"))

private fun mukta(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Mukta, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val type = Typography(
    displaySmall = TextStyle(fontFamily = Yatra, fontSize = 34.sp, lineHeight = 42.sp),
    headlineMedium = TextStyle(fontFamily = Yatra, fontSize = 28.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontFamily = Yatra, fontSize = 22.sp, lineHeight = 30.sp),
    titleMedium = mukta(16, 22, FontWeight.SemiBold),
    titleSmall = mukta(15, 20, FontWeight.SemiBold),
    bodyLarge = mukta(16, 24),
    bodyMedium = mukta(15, 22),
    bodySmall = mukta(14, 20),
    labelLarge = mukta(15, 20, FontWeight.SemiBold),
    labelMedium = mukta(14, 18, FontWeight.SemiBold),
    labelSmall = mukta(13, 16, FontWeight.SemiBold),
)

private val colors = lightColorScheme(
    primary = Ink.Cloth, onPrimary = Ink.Paper,
    primaryContainer = Ink.Turmeric, onPrimaryContainer = Ink.Text,
    secondaryContainer = Ink.Turmeric, onSecondaryContainer = Ink.Text,
    background = Ink.Cloth, onBackground = Ink.Paper,
    surface = Ink.Paper, onSurface = Ink.Text,
    surfaceVariant = Ink.PaperShade, onSurfaceVariant = Ink.Muted,
    surfaceContainer = Ink.Paper, surfaceContainerHigh = Ink.Paper, surfaceContainerHighest = Ink.PaperShade,
    outline = Color(0xFF8D7571), outlineVariant = Ink.Line,
    error = Color(0xFFB3170B), onError = Ink.Paper,
)

@Composable
fun FamilyTheme(content: @Composable () -> Unit) = MaterialTheme(colors, typography = type, content = content)

enum class Tone(val back: Color, val text: Color) {
    Main(Ink.Cloth, Ink.Paper),
    Bright(Ink.Turmeric, Ink.Text),
    Plain(Ink.PaperShade, Ink.Text),
    OnCloth(Ink.ClothDark, Ink.Paper),
    Quiet(Color.Transparent, Ink.Cloth),
}

@Composable
fun Press(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Plain,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val size by animateFloatAsState(if (pressed) 0.96f else 1f)
    Button(
        onClick, modifier.heightIn(min = 40.dp).scale(size), enabled, RoundedCornerShape(6.dp),
        ButtonDefaults.buttonColors(
            tone.back, tone.text,
            disabledContainerColor = if (tone == Tone.OnCloth) tone.back else Ink.PaperShade,
            disabledContentColor = if (tone == Tone.OnCloth) Color(0xFFCF9A90) else Color(0xFF857370),
        ),
        elevation = null,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        interactionSource = touch,
        content = content,
    )
}
