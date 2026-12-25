package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.reminders.NotificationHelper
import com.example.ui.components.rememberReduceMotion
import com.example.ui.navigation.AppNavigation
import com.example.ui.theme.QingDanTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    private var pendingNotificationTaskId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannel(this)
        pendingNotificationTaskId = extractTaskId(intent)

        // Read persisted theme synchronously on cold start so frame 1 never flashes wrong polarity
        val themePreferences = ThemePreferences(this)
        val initialThemeMode = runBlocking {
            runCatching { themePreferences.readInitialThemeMode() }.getOrDefault(ThemeMode.SYSTEM)
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val themeMode by themePreferences.themeModeFlow.collectAsStateWithLifecycle(
                initialValue = initialThemeMode
            )
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val reduceMotion = rememberReduceMotion()
            val scope = rememberCoroutineScope()

            LaunchedEffect(effectiveDark) {
                val style = if (effectiveDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
            }

            QingDanTheme(
                themeMode = themeMode,
                reduceMotion = reduceMotion
            ) {
                AppNavigation(
                    themePreferences = themePreferences,
                    themeMode = themeMode,
                    onThemeModeSelected = { next ->
                        scope.launch { themePreferences.setThemeMode(next) }
                    },
                    notificationTaskId = pendingNotificationTaskId,
                    onConsumeNotificationTask = { pendingNotificationTaskId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractTaskId(intent)?.let { pendingNotificationTaskId = it }
    }

    private fun extractTaskId(intent: Intent?): String? =
        intent?.getStringExtra(NotificationHelper.EXTRA_TASK_ID)?.takeIf { it.isNotBlank() }
}
