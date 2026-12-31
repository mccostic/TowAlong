package com.towalong.app.feature.auth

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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.components.LightSystemBarIcons
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.theme.TowAlongTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

private const val SLIDE_MILLIS = 5_000f

internal class Slide(val headline: StringResource, val supporting: StringResource, val scene: Scene)

private val slides = listOf(
    Slide(Res.string.slide_accepted_title, Res.string.slide_accepted_body, Scene.Accepted),
    Slide(Res.string.slide_heading_title, Res.string.slide_heading_body, Scene.Heading),
    Slide(Res.string.slide_nearby_title, Res.string.slide_nearby_body, Scene.Nearby),
    Slide(Res.string.slide_company_title, Res.string.slide_company_body, Scene.Company),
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
                Modifier.fillMaxSize().safeDrawingPadding()
                    .padding(horizontal = TowAlong.spacing.xl, vertical = TowAlong.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
            ) {
                Progress(page, progress)
                Brand()
                val slide = slides[page]
                TowAlongText(stringResource(slide.headline), role = TextRole.Display)
                TowAlongText(stringResource(slide.supporting), muted = true)
                // Keyed, so each slide's cards make their entrance again.
                key(page) { SlideHero(slide.scene, Modifier.weight(1f).fillMaxWidth()) }
                TowAlongButton(stringResource(Res.string.join), onJoin, Modifier.fillMaxWidth(), size = ButtonSize.Large)
                TowAlongButton(
                    stringResource(Res.string.have_account),
                    onSignIn,
                    Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Ghost,
                )
            }
        }
    }
}

@Composable
private fun Brand() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(TowAlong.shapes.md)).background(TowAlong.colors.primary),
            Alignment.Center,
        ) {
            TowAlongIcon(TowAlongIcons.Truck, null, size = 20.dp, tint = TowAlong.colors.onPrimary)
        }
        TowAlongText("TowAlong", role = TextRole.Subtitle)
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
