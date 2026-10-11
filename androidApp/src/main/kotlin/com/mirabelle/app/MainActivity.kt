package com.mirabelle.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mirabelle.shared.auth.HostedAuthRuntime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A fresh browser callback can recreate an activity with saved state after process death.
        // handleCallback clears the consumed URI, so configuration recreation cannot replay it.
        handleCallback(intent)
        setContent { App() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleCallback(intent)
    }

    private fun handleCallback(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.dataString?.let { HostedAuthRuntime.callbacks.trySend(it) }
            intent.data = null
        }
    }
}
