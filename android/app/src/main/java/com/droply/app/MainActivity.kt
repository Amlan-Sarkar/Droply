package com.droply.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import com.droply.app.data.DroplyPreferences
import com.droply.app.ui.screens.MainScreen
import com.droply.app.ui.theme.DroplyAppTheme

class MainActivity : ComponentActivity() {

    private val sharedUrlState = mutableStateOf<String?>(null)

    private val requestNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DroplyPreferences.init(this)

        handleIncomingIntent(intent)

        setContent {
            val settings by DroplyPreferences.settings.collectAsState()
            DroplyAppTheme(themeMode = settings.themeMode) {
                MainScreen(
                    sharedUrl = sharedUrlState.value,
                    onSharedUrlConsumed = {
                        sharedUrlState.value = null
                    }
                )
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val url = extractUrlFromIntent(intent)
        if (!url.isNullOrBlank()) {
            sharedUrlState.value = url
        }
    }

    private fun extractUrlFromIntent(intent: Intent): String? {
        intent.dataString?.let { data ->
            cleanUrl(data)?.let { return it }
        }
        if (intent.action == Intent.ACTION_SEND) {
            intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
                cleanUrl(text)?.let { return it }
            }
        }
        val clipData = intent.clipData
        if (clipData != null && clipData.itemCount > 0) {
            for (i in 0 until clipData.itemCount) {
                val item = clipData.getItemAt(i)
                val text = item.text?.toString() ?: item.uri?.toString()
                if (!text.isNullOrBlank()) {
                    cleanUrl(text)?.let { return it }
                }
            }
        }
        return null
    }

    internal companion object {
        fun cleanUrl(raw: String): String? {
            val urlRegex = Regex("""https?://[^\s"'<>]+""")
            val match = urlRegex.find(raw) ?: return null
            var url = match.value.trim()
            while (url.isNotEmpty() && url.last() in ".,;!?)]>\"'") {
                url = url.substring(0, url.length - 1)
            }
            return if (url.startsWith("http://") || url.startsWith("https://")) url else null
        }
    }
}
