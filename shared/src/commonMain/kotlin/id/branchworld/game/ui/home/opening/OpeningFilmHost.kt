package id.branchworld.game.ui.home.opening

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import branchworld.shared.generated.resources.*
import id.branchworld.game.domain.onboarding.OpeningBeat
import id.branchworld.game.domain.onboarding.OpeningFilm
import id.branchworld.game.domain.onboarding.OpeningFilmState
import id.branchworld.game.platform.sound.WorldSound
import id.branchworld.game.ui.brand.BrandArt
import id.branchworld.game.ui.brand.BrandLogo
import id.branchworld.game.ui.components.Block
import id.branchworld.game.ui.components.BlockSize
import id.branchworld.game.ui.theme.LocalUi
import id.branchworld.game.ui.theme.Wood
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The opening film's words and controls over the living island: each beat's line set in the film's lower third, a
 * labelled Skip, and a tap, click, Space, Enter or → for the next beat. The island itself is filmed by the viewport
 * from [OpeningFilmPlayer.shot]. The clock runs only while [running] (the view is drawn and the app in front), and
 * [onSee] is called once the film counts as seen. Reduce Motion holds each shot still and dissolves between them.
 */
@Composable
internal fun BoxScope.OpeningFilmHost(player: OpeningFilmPlayer, running: Boolean, onSee: () -> Unit) {
    val film = player.film ?: return
    val currentOnSee by rememberUpdatedState(onSee)
    val seen = OpeningFilm.seen(film)
    LaunchedEffect(seen, film.take) { if (seen) currentOnSee() }
    LaunchedEffect(running, film.take, film.finished) {
        if (!running || player.film?.finished != false) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (player.film?.finished == false) {
            val now = withFrameNanos { it }
            val step = ((now - last) / 1e9f).coerceIn(0f, MAX_STEP_SECONDS)
            last = now
            player.film = player.film?.let { OpeningFilm.tick(it, step) }
        }
    }
    if (film.finished) return
    val reduced = LocalUi.current.reducedMotion
    DawnWash(film)
    Veil(film, reduced)
    if (!film.telling) return
    val focus = remember { FocusRequester() }
    val continueLabel = stringResource(Res.string.opening_continue)
    Box(
        Modifier.matchParentSize()
            .focusRequester(focus)
            .focusable()
            .onKeyEvent {
                val advance = it.key == Key.Spacebar || it.key == Key.Enter || it.key == Key.DirectionRight
                if (advance && it.type == KeyEventType.KeyUp) player.next()
                advance
            }
            .pointerInput(player) { detectTapGestures { player.next() } }
            .semantics {
                contentDescription = continueLabel
                onClick(continueLabel) {
                    player.next()
                    true
                }
            },
    )
    LaunchedEffect(focus) { focus.requestFocus() }
    Caption(film, reduced)
    Block(
        stringResource(Res.string.opening_skip),
        player::skip,
        Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(16.dp),
        size = BlockSize.Compact,
        sound = WorldSound.UiSelect,
    )
}

/**
 * The dawn the film rises out of, held until the island is drawn and lifted as the first shot begins. Under Reduce
 * Motion, the sky also closes briefly over each cut between still shots.
 */
@Composable
private fun BoxScope.Veil(film: OpeningFilmState, reduced: Boolean) {
    // The clock stands still until the view is drawn, so the dawn holds until then.
    val opening = if (film.beat == OpeningBeat.Beginning && !film.skipped) {
        1f - smooth(film.elapsed / RISE_SECONDS)
    } else {
        0f
    }
    val cut = if (reduced && film.telling && film.beat != OpeningBeat.Beginning) {
        1f - smooth(film.elapsed / CUT_SECONDS)
    } else {
        0f
    }
    val closing = if (reduced && film.telling && film.beat != OpeningBeat.Awaits) {
        smooth((film.elapsed - (film.seconds - CUT_SECONDS)) / CUT_SECONDS)
    } else {
        0f
    }
    val alpha = maxOf(opening, cut, closing)
    if (alpha <= 0f) return
    val sky = if (opening > 0f) {
        Brush.verticalGradient(0f to DAWN_HIGH, 0.6f to DAWN_VEIL, 1f to DAWN_LOW)
    } else {
        Brush.verticalGradient(0f to DAY_VEIL, 1f to DAY_VEIL)
    }
    Box(Modifier.matchParentSize().alpha(alpha).background(sky))
}

/**
 * The film's dawn grade: a warm band where the sea meets the sky, strongest over the first shot and gone once the
 * island's own morning light has come up. Colour only; it never moves.
 */
@Composable
private fun BoxScope.DawnWash(film: OpeningFilmState) {
    val strength = when {
        !film.telling -> 0f
        film.beat == OpeningBeat.Beginning -> 1f - 0.35f * smooth(film.elapsed / film.seconds)
        film.beat == OpeningBeat.Life -> 0.65f * (1f - smooth(film.elapsed / WASH_FADE_SECONDS))
        else -> 0f
    }
    if (strength <= 0f) return
    Box(
        Modifier.matchParentSize().alpha(strength).background(
            Brush.verticalGradient(
                0f to DAWN_GLOW.copy(alpha = 0.10f),
                0.30f to DAWN_GLOW.copy(alpha = 0.30f),
                0.46f to DAWN_GLOW.copy(alpha = 0.38f),
                0.62f to DAWN_GLOW.copy(alpha = 0.12f),
                1f to Color.Transparent,
            ),
        ),
    )
}

/** The beat's words in the film's lower third, over a soft shade that comes and goes with them. */
@Composable
private fun BoxScope.Caption(film: OpeningFilmState, reduced: Boolean) {
    val words = film.beat.words()
    val heading = stringResource(words.title)
    val body = stringResource(words.body)
    val out = 1f - smooth((film.elapsed - (film.beat.seconds - FADE_OUT_LEAD)) / FADE_OUT_SECONDS)
    val headingIn = smooth((film.elapsed - HEADING_AT) / FADE_IN_SECONDS)
    val bodyIn = smooth((film.elapsed - BODY_AT) / FADE_IN_SECONDS)
    val shade = (maxOf(headingIn, 0f) * out).coerceIn(0f, 1f)
    Box(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(SHADE_HEIGHT).alpha(shade)
            .background(Brush.verticalGradient(0f to Color.Transparent, 1f to CAPTION_SHADE)),
    )
    BoxWithConstraints(Modifier.matchParentSize().safeDrawingPadding()) {
        val portrait = maxHeight > maxWidth
        val wide = maxWidth >= WIDE
        val rise = with(LocalDensity.current) { RISE.toPx() }
        val logoWidth = minOf((maxWidth - 48.dp).coerceAtLeast(1.dp), if (wide) 360.dp else 255.dp)
        Column(
            Modifier.align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp)
                .padding(bottom = maxHeight * (if (portrait) 0.16f else 0.11f))
                .widthIn(max = if (wide) 720.dp else 560.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (film.beat == OpeningBeat.Choices) {
                ForkingLine(
                    if (reduced) 1f else smooth((film.elapsed - FORK_AT) / FORK_SECONDS),
                    Modifier.size(132.dp, 34.dp).alpha(headingIn * out),
                )
                Spacer(Modifier.height(10.dp))
            }
            val headingModifier = Modifier.alpha(headingIn * out).graphicsLayer {
                translationY = if (reduced) 0f else rise * (1f - headingIn)
            }.semantics { heading() }
            if (film.beat == OpeningBeat.Awaits) {
                val logo = BrandArt.STACKED
                BrandLogo(logo, headingModifier.width(logoWidth).aspectRatio(logo.width / logo.height))
            } else {
                Text(
                    heading,
                    headingModifier,
                    color = Wood.PALE_INK,
                    style = captionStyle(
                        if (wide) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                    ),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                body,
                Modifier.alpha(bodyIn * out).graphicsLayer {
                    translationY = if (reduced) 0f else rise * (1f - bodyIn)
                },
                color = Wood.PALE_INK.copy(alpha = 0.94f),
                style = captionStyle(MaterialTheme.typography.bodyLarge),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** A line drawn by hand that grows and then forks in two: one world, two possible stories. */
@Composable
private fun ForkingLine(progress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
        val mid = size.height / 2
        val trunk = (progress / TRUNK_SHARE).coerceIn(0f, 1f)
        val split = size.width * 0.42f
        drawLine(Wood.PALE_INK, Offset(0f, mid), Offset(split * trunk, mid), stroke.width, StrokeCap.Round)
        val reach = ((progress - TRUNK_SHARE) / (1f - TRUNK_SHARE)).coerceIn(0f, 1f)
        if (reach <= 0f) return@Canvas
        for (side in listOf(-1f, 1f)) {
            val end = Offset(split + (size.width - split) * reach, mid + side * (mid - 3.dp.toPx()) * reach)
            val path = Path().apply {
                moveTo(split, mid)
                quadraticTo(split + (end.x - split) * 0.5f, mid, end.x, end.y)
            }
            drawPath(path, Wood.PALE_INK, style = stroke)
            if (reach >= 1f) drawCircle(Wood.PALE_INK, 3.5.dp.toPx(), end)
        }
    }
}

private class BeatWords(val title: StringResource, val body: StringResource)

private fun OpeningBeat.words() = when (this) {
    OpeningBeat.Beginning -> BeatWords(Res.string.opening_beginning_title, Res.string.opening_beginning_body)
    OpeningBeat.Life -> BeatWords(Res.string.opening_life_title, Res.string.opening_life_body)
    OpeningBeat.Choices -> BeatWords(Res.string.opening_choices_title, Res.string.opening_choices_body)
    OpeningBeat.Awaits -> BeatWords(Res.string.branchworld_title, Res.string.opening_awaits_title)
}

/** Film lettering: the theme's own type, lifted off the island by a soft walnut shadow. */
private fun captionStyle(base: TextStyle) = base.copy(shadow = Shadow(CAPTION_SHADOW, Offset(0f, 2f), 14f))

private fun smooth(value: Float): Float {
    val t = value.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** The longest step the film's clock takes in one frame, so a stall never skips a beat's words. */
private const val MAX_STEP_SECONDS = 0.1f

/** How long the dawn takes to lift off the first shot. */
private const val RISE_SECONDS = 1.6f

/** How long the sky takes to close or open over a cut when motion is reduced. */
private const val CUT_SECONDS = 0.4f

/** When a beat's heading and then its body begin to appear, and how long each takes. */
private const val HEADING_AT = 0.6f
private const val BODY_AT = 1.5f
private const val FADE_IN_SECONDS = 0.9f

/** How long before a beat ends its words begin to leave, and how long they take. */
private const val FADE_OUT_LEAD = 0.9f
private const val FADE_OUT_SECONDS = 0.8f

/** When the forking line begins to draw, how long it takes, and how much of it is the trunk before the fork. */
private const val FORK_AT = 0.3f
private const val FORK_SECONDS = 2.4f
private const val TRUNK_SHARE = 0.45f

/** How long the dawn grade takes to clear once life has come to the island. */
private const val WASH_FADE_SECONDS = 2.8f

/** How far the words rise as they appear. */
private val RISE = 8.dp

/** From this width the headings take the larger size. */
private val WIDE = 600.dp

/** The share of the screen the caption's shade covers, from the bottom. */
private const val SHADE_HEIGHT = 0.46f

private val CAPTION_SHADE = Color(0x8C201208)
private val CAPTION_SHADOW = Color(0xB3201208)

/** The pre-dawn sky the film rises from: deep lilac above, warming toward the first shot's horizon. */
private val DAWN_HIGH = Color(0xFF5E6788)
private val DAWN_VEIL = Color(0xFF8C8AA6)
private val DAWN_LOW = Color(0xFFC9A79A)

/** The warm light of the dawn grade, low on the horizon. */
private val DAWN_GLOW = Color(0xFFFFB38A)

/** The day sky that closes over a cut when motion is reduced. */
private val DAY_VEIL = Color(0xFFBEE3DC)
