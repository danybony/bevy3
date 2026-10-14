package not.really.bevy2.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Shapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// MD3 Expressive corner scale: medium 12 → 16, large 16 → 20 (large-increased),
// extraLarge 28 → 32 (extra-large-increased).
val BevyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** The [MaterialShapes] the app uses, as Compose [Shape]s (`toShape()` remembers the conversion). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object ExpressiveShapes {
    val Cookie: Shape @Composable get() = MaterialShapes.Cookie9Sided.toShape()
    val Cookie4: Shape @Composable get() = MaterialShapes.Cookie4Sided.toShape()
    val Sunny: Shape @Composable get() = MaterialShapes.Sunny.toShape()
    val SoftBurst: Shape @Composable get() = MaterialShapes.SoftBurst.toShape()
    val Clover: Shape @Composable get() = MaterialShapes.Clover4Leaf.toShape()
    val Pentagon: Shape @Composable get() = MaterialShapes.Pentagon.toShape()
    val Gem: Shape @Composable get() = MaterialShapes.Gem.toShape()
}
