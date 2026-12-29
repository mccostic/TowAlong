package com.towalong.app.feature.auth

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.components.LightSystemBarIcons
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.theme.TowAlongTheme

private const val SLIDE_MILLIS = 5_000f

internal class Slide(
    val headline: String,
    val scene: Scene,
    val icon: ImageVector,
    val cardTitle: String,
    val cardValue: String,
)

private val slides = listOf(
    Slide("A tow, when you need one", Scene.Loaded, TowAlongIcons.Truck, "Your car", "Safely on board"),
    Slide("Book a truck already heading your way", Scene.Route, TowAlongIcons.Navigation, "Heading to", "Fredericton"),
    Slide("Stuck? Ask for a truck close by", Scene.Nearby, TowAlongIcons.Pin, "Trucks around you", "Request one"),
    Slide("Drive a tow truck? Don't go home empty", Scene.Empty, TowAlongIcons.Check, "Your trip back", "Listed for customers"),
)

/**
 * Stories shown before the first sign-in. Each slide lasts a few seconds; tap the sides to move, hold to
 * pause. Always dark, whatever the system theme, so the artwork and text read the same.
 */
@Composable
fun OnboardingScreen(onJoin: () -> Unit, onSignIn: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var held by remember { mutableStateOf(false) }

    fun show(next: Int) {
        page = next.mod(slides.size)
        progress = 0f
    }

    // Timed by the frame clock rather than an animation, so turning animations off doesn't flick through it.
    LaunchedEffect(page, held) {
        if (held) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (progress < 1f) {
            withFrameMillis {
                progress += (it - last) / SLIDE_MILLIS
                last = it
            }
        }
        show(page + 1)
    }

    LightSystemBarIcons()
    TowAlongTheme(darkTheme = true) {
        Box(Modifier.fillMaxSize().background(TowAlong.colors.background)) {
            Crossfade(page) { SlideArtwork(slides[it].scene, Modifier.fillMaxSize()) }
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            held = true
                            tryAwaitRelease()
                            held = false
                        },
                        onLongPress = {},
                        onTap = { show(if (it.x < size.width / 3) page - 1 else page + 1) },
                    )
                },
            )
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(TowAlong.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Progress(page, progress)
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TowAlongIcon(TowAlongIcons.Truck, null, tint = TowAlong.colors.primary)
                    TowAlongText("TowAlong", role = TextRole.Title)
                }
                TowAlongText(slides[page].headline, role = TextRole.Headline, align = TextAlign.Center)
                Box(Modifier.weight(1f).fillMaxWidth(), BiasAlignment(-1f, -0.45f)) { FloatingCard(slides[page]) }
                TowAlongButton("Join TowAlong", onJoin, Modifier.fillMaxWidth())
                TowAlongButton("I already have an account", onSignIn, Modifier.fillMaxWidth(), variant = ButtonVariant.Ghost)
            }
        }
    }
}

/** One bar per slide: full for those seen, filling for this one. */
@Composable
private fun Progress(page: Int, progress: Float) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(TowAlong.spacing.xs)) {
        slides.indices.forEach { index ->
            val filled = when {
                index < page -> 1f
                index > page -> 0f
                else -> progress.coerceIn(0f, 1f)
            }
            Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f))) {
                Box(Modifier.fillMaxWidth(filled).height(3.dp).background(Color.White))
            }
        }
    }
}

@Composable
private fun FloatingCard(slide: Slide) {
    Row(
        Modifier.clip(RoundedCornerShape(TowAlong.shapes.lg))
            .background(Color.White.copy(alpha = 0.85f))
            .padding(TowAlong.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color.White), Alignment.Center) {
            TowAlongIcon(slide.icon, null, tint = Color(0xFF9A4600))
        }
        Column {
            TowAlongText(slide.cardTitle, role = TextRole.BodySmall, color = Color(0xFF3F3F46))
            TowAlongText(slide.cardValue, role = TextRole.Subtitle, color = Color(0xFF18181B))
        }
    }
}
