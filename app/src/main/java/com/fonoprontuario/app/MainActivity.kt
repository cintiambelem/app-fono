package com.fonoprontuario.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.fonoprontuario.app.ui.FonoApp
import com.fonoprontuario.app.ui.FonoTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val requestedSessionId = MutableStateFlow<Long?>(null)
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            readRequestedSession(intent)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        val container = (application as FonoApplication).container
        setContent {
            FonoTheme { FonoApp(container, requestedSessionId) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        readRequestedSession(intent)
    }

    private fun readRequestedSession(intent: Intent) {
        requestedSessionId.value = intent.getLongExtra(EXTRA_SESSION_ID, 0L).takeIf { it != 0L }
    }

    companion object {
        const val EXTRA_SESSION_ID = "session_id"
    }
}
