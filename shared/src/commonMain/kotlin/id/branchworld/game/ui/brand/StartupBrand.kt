package id.branchworld.game.ui.brand

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import branchworld.shared.generated.resources.Res
import branchworld.shared.generated.resources.brand_starting
import id.branchworld.game.ui.theme.LocalUi
import id.branchworld.game.ui.theme.Wood
import org.jetbrains.compose.resources.stringResource

/** Covers the initial blank viewport and lets the first available scene show through. */
@Composable
internal fun StartupBrand(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible,
        modifier,
        enter = EnterTransition.None,
        exit = if (LocalUi.current.reducedMotion) ExitTransition.None else fadeOut(tween(280)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(BRAND_SEA).safeDrawingPadding()) {
            val logo = BrandArt.STACKED
            val width = minOf(272.dp, maxWidth * 0.74f)
            Column(
                Modifier.align(Alignment.Center),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BrandLogo(logo, Modifier.width(width).aspectRatio(logo.width / logo.height))
                Text(
                    stringResource(Res.string.brand_starting),
                    color = Wood.PALE_INK,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
