package com.towalong.app.feature.drive

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.compottie.Compottie
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import towalong.feature.drive.generated.resources.Res

private val ARTWORK_WIDTH = 220.dp

/** The truck asleep for the night, for a company that has switched itself off. */
@Composable
internal fun OffDutyArtwork() {
    val composition by rememberLottieComposition {
        LottieCompositionSpec.JsonString(Res.readBytes("files/offduty.json").decodeToString())
    }
    // Decoration: the words below say what being off means. It keeps its space while the file is read.
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Image(
            rememberLottiePainter(composition, iterations = Compottie.IterateForever),
            contentDescription = null,
            modifier = Modifier.width(ARTWORK_WIDTH).aspectRatio(360f / 300f),
        )
    }
}
