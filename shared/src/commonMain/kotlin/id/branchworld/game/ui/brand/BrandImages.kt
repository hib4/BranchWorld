package id.branchworld.game.ui.brand

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.branchworld_title
import org.jetbrains.compose.resources.stringResource

@Composable
fun rememberBrandPainter(artwork: BrandArtwork): Painter {
    val vector = remember(artwork) {
        ImageVector.Builder("BranchWorld", artwork.width.dp, artwork.height.dp, artwork.width, artwork.height).apply {
            for (layer in artwork.layers) {
                group(scaleX = layer.scale, scaleY = layer.scale, translationX = layer.x, translationY = layer.y) {
                    addPath(
                        pathData = addPathNodes(layer.pathData),
                        pathFillType = if (layer.evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
                        fill = when (val paint = layer.paint) {
                            is BrandPaint.Solid -> SolidColor(paint.colour)

                            is BrandPaint.LinearGradient ->
                                Brush.linearGradient(listOf(paint.first, paint.last), paint.start, paint.end)
                        },
                    )
                }
            }
        }.build()
    }
    return rememberVectorPainter(vector)
}

@Composable
internal fun BrandLogo(artwork: BrandArtwork, modifier: Modifier = Modifier) {
    Image(
        rememberBrandPainter(artwork),
        contentDescription = stringResource(Res.string.branchworld_title),
        modifier = modifier,
    )
}

@Composable
internal fun BrandMarkImage(modifier: Modifier = Modifier) {
    Image(rememberBrandPainter(BrandArt.MARK), contentDescription = null, modifier = modifier)
}
