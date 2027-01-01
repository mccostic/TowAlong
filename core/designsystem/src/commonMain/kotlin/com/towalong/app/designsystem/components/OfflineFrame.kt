package com.towalong.app.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong
import io.github.alexzhirkevich.compottie.Compottie
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** Going from one network to another looks for a moment like having none. */
private val GRACE = 2.seconds

/** How long the button shows that it is trying. */
private val TRYING = 2.seconds

/** Whether there is no connection, for what shows that something is on its way. */
internal val LocalOffline = compositionLocalOf { false }

/**
 * [content], covered for as long as [offline] by a screen that says so and offers to try again. What is covered
 * stays as it was, so that nothing filled in is lost. [onRetry] looks at the connection afresh.
 */
@Composable
fun TowAlongOfflineFrame(offline: Boolean, onRetry: () -> Unit, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(offline) {
        if (offline) delay(GRACE)
        shown = offline
    }
    Box(Modifier.fillMaxSize()) {
        // Out of sight, and out of a screen reader's reach.
        Box(if (shown) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalOffline provides shown, content = content)
        }
        if (shown) Offline(onRetry)
    }
}

@Composable
private fun Offline(onRetry: () -> Unit) {
    var trying by remember { mutableStateOf(false) }
    LaunchedEffect(trying) {
        if (trying) {
            delay(TRYING)
            trying = false
        }
    }
    val focus = LocalFocusManager.current
    // Puts away a keyboard left open underneath.
    LaunchedEffect(Unit) { focus.clearFocus() }
    val composition by rememberLottieComposition {
        LottieCompositionSpec.JsonString(Res.readBytes("files/offline.json").decodeToString())
    }
    Column(
        Modifier.fillMaxSize()
            .background(TowAlong.colors.background)
            // Nothing underneath can be pressed through it.
            .pointerInput(Unit) {}
            .safeDrawingPadding()
            .padding(TowAlong.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            rememberLottiePainter(composition, iterations = Compottie.IterateForever),
            contentDescription = null,
            modifier = Modifier.size(200.dp),
        )
        TowAlongText(
            stringResource(Res.string.offline),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            role = TextRole.Title,
            align = TextAlign.Center,
        )
        TowAlongText(stringResource(Res.string.offline_help), muted = true, align = TextAlign.Center)
        TowAlongButton(
            stringResource(Res.string.try_again),
            {
                trying = true
                onRetry()
            },
            loading = trying,
        )
    }
}
