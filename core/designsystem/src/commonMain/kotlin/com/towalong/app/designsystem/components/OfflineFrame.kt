package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.towalong.app.designsystem.theme.TowAlong
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** Going from one network to another looks for a moment like having none. */
private val GRACE = 2.seconds

/** Whether there is no connection, for what shows that something is on its way. */
internal val LocalOffline = compositionLocalOf { false }

/** [content], with a bar above it for as long as [offline]: every screen says so, whatever it is waiting for. */
@Composable
fun TowAlongOfflineFrame(offline: Boolean, content: @Composable () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(offline) {
        if (offline) delay(GRACE)
        shown = offline
    }
    Column(Modifier.fillMaxSize()) {
        if (shown) {
            TowAlongText(
                stringResource(Res.string.offline),
                Modifier.fillMaxWidth()
                    .background(TowAlong.colors.warningMuted)
                    .statusBarsPadding()
                    .padding(TowAlong.spacing.sm)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                role = TextRole.Label,
                align = TextAlign.Center,
            )
        }
        // The bar has taken the status bar's room, so what is below doesn't leave it again.
        Box(Modifier.weight(1f).then(if (shown) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
            CompositionLocalProvider(LocalOffline provides shown, content = content)
        }
    }
}
