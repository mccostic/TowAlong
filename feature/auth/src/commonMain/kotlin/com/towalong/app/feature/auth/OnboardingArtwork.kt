package com.towalong.app.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import io.github.alexzhirkevich.compottie.Compottie
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import io.github.alexzhirkevich.compottie.rememberLottiePainter
import towalong.feature.auth.generated.resources.Res

/** Each is a file in composeResources/files, so a better animation can replace one without code. */
internal enum class Scene(val file: String) {
    Accepted("towing"),
    Heading("route"),
    Nearby("nearby"),
    Company("pickup"),
}

@Composable
internal fun SlideHero(scene: Scene, modifier: Modifier = Modifier) {
    val composition by rememberLottieComposition {
        LottieCompositionSpec.JsonString(Res.readBytes("files/${scene.file}.json").decodeToString())
    }
    // Decoration: the headline above says what the slide is about.
    Image(
        rememberLottiePainter(composition, iterations = Compottie.IterateForever),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}
