package com.towalong.app.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIWindow
import platform.UIKit.overrideUserInterfaceStyle

@Composable
actual fun LightSystemBarIcons() {
    DisposableEffect(Unit) {
        // iOS draws light icons over a window in dark style.
        val window = UIApplication.sharedApplication.windows.firstOrNull() as? UIWindow
        window?.overrideUserInterfaceStyle = UIUserInterfaceStyle.UIUserInterfaceStyleDark
        onDispose { window?.overrideUserInterfaceStyle = UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified }
    }
}
