package familytree.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.renderComposeScene
import androidx.compose.ui.unit.Density
import familytree.core.Family
import familytree.core.TreeLayout
import kotlin.math.ceil
import kotlin.math.sqrt
import org.jetbrains.skia.EncodedImageFormat

/** The whole tree as a PNG, twice the screen size where memory allows. */
fun treePicture(family: Family, collapsed: Set<String>): ByteArray {
    val layout = TreeLayout.of(family, collapsed)
    val fits = sqrt(60_000_000f / (layout.width * layout.height))
    val density = minOf(2f, fits, 16_000f / layout.width, 16_000f / layout.height)
    val image = renderComposeScene(ceil(layout.width * density).toInt(), ceil(layout.height * density).toInt(), Density(density)) {
        FamilyTheme {
            Box(Modifier.fillMaxSize().background(Ink.Cloth)) {
                TreeSheet(family, layout, layout.cards.keys, layout.knots, emptyList(), emptySet(), {}, {})
            }
        }
    }
    return image.encodeToData(EncodedImageFormat.PNG)!!.bytes
}
