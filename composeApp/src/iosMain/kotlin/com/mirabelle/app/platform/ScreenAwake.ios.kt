package com.mirabelle.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import platform.UIKit.UIApplication

private var awakeUsers = 0
private var previousIdleState = false

@Composable
actual fun KeepScreenAwake() {
    DisposableEffect(Unit) {
        if (awakeUsers++ == 0) {
            previousIdleState = UIApplication.sharedApplication.idleTimerDisabled
            UIApplication.sharedApplication.idleTimerDisabled = true
        }
        onDispose {
            if (--awakeUsers == 0)
                UIApplication.sharedApplication.idleTimerDisabled = previousIdleState
        }
    }
}
