package com.mirabelle.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mirabelle.app.video.receiveAndroidVideoShare
import com.mirabelle.shared.auth.HostedAuthRuntime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent, savedInstanceState == null)
        setContent { App() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent, true)
    }

    private fun handleIntent(intent: Intent?, acceptShare: Boolean) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                // A browser callback can arrive with saved state after process death.
                intent.dataString?.let { HostedAuthRuntime.callbacks.trySend(it) }
                intent.data = null
            }
            Intent.ACTION_SEND -> {
                setIntent(Intent(this, MainActivity::class.java))
                if (acceptShare) receiveAndroidVideoShare(this, intent)
            }
        }
    }
}
