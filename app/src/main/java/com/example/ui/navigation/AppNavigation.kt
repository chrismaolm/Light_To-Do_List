package com.example.ui.navigation

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.local.LocalTaskStore
import com.example.data.model.ThemeMode
import com.example.data.preferences.SearchHistoryStore
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.TaskRepository
import com.example.ui.components.HapticTier
import com.example.ui.components.performHaptic
import com.example.ui.components.rememberReduceMotion
import com.example.ui.screens.ArchiveMode
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TaskArchiveScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TasksViewModel
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class AppTab {
    HOME,
    PROFILE
}

/**
 * Single-activity shell with pure-icon bottom navigation capsule:
 * - Zero text labels (icons only, contentDescription, >= 48dp touch targets, indication = null).
 * - Single persistent shared sliding capsule indicator beneath icons (no per-tab bg fade/flicker).
 * - Double-tapping the currently selected icon scrolls that tab to top & fires 1x CLOCK_TICK haptic,
 *   with ZERO delay on normal single-tap tab switching.
 */
@Composable
fun AppNavigation(
    themePreferences: ThemePreferences,
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    notificationTaskId: String? = null,
    onConsumeNotificationTask: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val scope = rememberCoroutineScope()
    val hasSeenGuide by themePreferences.hasSeenGuideFlow.collectAsStateWithLifecycle(initialValue = true)
    val reduceMotion = rememberReduceMotion()
    val scopeKey = currentUser?.uid ?: LocalTaskStore.LOCAL_OWNER

    var activeTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showArchiveSubScreen by rememberSaveable { mutableStateOf(false) }
    var archiveMode by rememberSaveable { mutableStateOf(ArchiveMode.ALL) }
    var homeScrollToTop by remember { mutableIntStateOf(0) }
    var profileScrollToTop by remember { mutableIntStateOf(0) }

    // Switch to Home automatically when opening a task from a reminder notification
    if (!notificationTaskId.isNullOrBlank()) {
        if (showArchiveSubScreen) showArchiveSubScreen = false
        if (activeTab != AppTab.HOME) activeTab = AppTab.HOME
    }

    // Pressing Back on Profile returns cleanly to Home
    BackHandler(enabled = !showArchiveSubScreen && activeTab != AppTab.HOME) {
        activeTab = AppTab.HOME
    }

    key(scopeKey) {
        val tasksViewModel: TasksViewModel = viewModel(
            key = scopeKey,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    TasksViewModel(
                        appContext = app.applicationContext,
                        repository = TaskRepository(db),
                        localTaskStore = LocalTaskStore(app.applicationContext),
                        searchHistoryStore = SearchHistoryStore(app.applicationContext),
                        currentUserId = currentUser?.uid
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = if (showArchiveSubScreen) "ARCHIVE_SUB" else activeTab.name,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(130))
                    }
                },
                label = "tabContent"
            ) { screenKey ->
                when (screenKey) {
                    AppTab.HOME.name -> TasksScreen(
                        viewModel = tasksViewModel,
                        hasSeenGuide = hasSeenGuide,
                        onDismissGuide = {
                            scope.launch { themePreferences.markGuideSeen() }
                        },
                        scrollToTopTrigger = homeScrollToTop,
                        notificationTaskId = notificationTaskId,
                        onConsumeNotificationTask = onConsumeNotificationTask
                    )

                    "ARCHIVE_SUB" -> TaskArchiveScreen(
                        mode = archiveMode,
                        onModeChange = { archiveMode = it },
                        viewModel = tasksViewModel,
                        onBack = { showArchiveSubScreen = false }
                    )

                    else -> SettingsScreen(
                        user = currentUser,
                        viewModel = tasksViewModel,
                        themeMode = themeMode,
                        onThemeModeSelected = onThemeModeSelected,
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                        onOpenAllTasks = {
                            archiveMode = ArchiveMode.ALL
                            showArchiveSubScreen = true
                        },
                        onOpenCompletedTasks = {
                            archiveMode = ArchiveMode.COMPLETED
                            showArchiveSubScreen = true
                        },
                        scrollToTopTrigger = profileScrollToTop
                    )
                }
            }

            // Floating borderless, shadowless 2-icon bottom navigation capsule (hidden in sub-screen)
            if (!showArchiveSubScreen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PureIconBottomBar(
                        activeTab = activeTab,
                        onTabClick = { tab ->
                            activeTab = tab
                        },
                        onActiveTabDoubleTap = { tab ->
                            when (tab) {
                                AppTab.HOME -> homeScrollToTop++
                                AppTab.PROFILE -> profileScrollToTop++
                            }
                        }
                    )
                }
            }
        }
    }
}

private val NavTabWidth = 60.dp
private val NavTabHeight = 48.dp
private val NavTabSpacing = 8.dp
private val NavSliderEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val NavColorEaseOut = CubicBezierEasing(0f, 0f, 0.2f, 1f)

@Composable
private fun PureIconBottomBar(
    activeTab: AppTab,
    onTabClick: (AppTab) -> Unit,
    onActiveTabDoubleTap: (AppTab) -> Unit
) {
    val semantic = LocalSemanticColors.current
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current

    val barBg = if (semantic.isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
    } else {
        semantic.islandSurface.copy(alpha = 0.90f)
    }
    val sliderColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)

    val items = listOf(
        Triple(AppTab.HOME, Icons.Rounded.Checklist, stringResource(R.string.cd_nav_home)),
        Triple(AppTab.PROFILE, Icons.Rounded.PersonOutline, stringResource(R.string.cd_nav_profile))
    )

    val targetIndex = items.indexOfFirst { it.first == activeTab }.coerceAtLeast(0)
    val stepPx = with(density) { (NavTabWidth + NavTabSpacing).toPx() }
    val sliderIndex by animateFloatAsState(
        targetValue = targetIndex.toFloat(),
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 240,
            easing = NavSliderEasing
        ),
        label = "navSliderIndex"
    )

    // Outer floating capsule container
    Box(
        modifier = Modifier
            .clip(AppShapes.Pill)
            .background(barBg, AppShapes.Pill)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        // Layer 0: Single persistent shared sliding pill indicator (never destroyed, constant color)
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(width = NavTabWidth, height = NavTabHeight)
                .graphicsLayer {
                    translationX = sliderIndex * stepPx
                }
                .clip(AppShapes.Pill)
                .background(sliderColor, AppShapes.Pill)
        )

        // Layer 1: Transparent icon buttons with indication = null (zero ripple / gray flash)
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(NavTabSpacing),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (tab, icon, label) ->
                key(tab) {
                    PureIconNavItem(
                        tab = tab,
                        icon = icon,
                        contentDescription = label,
                        isSelected = activeTab == tab,
                        reduceMotion = reduceMotion,
                        onSelect = { onTabClick(tab) },
                        onDoubleTap = { onActiveTabDoubleTap(tab) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PureIconNavItem(
    tab: AppTab,
    icon: ImageVector,
    contentDescription: String,
    isSelected: Boolean,
    reduceMotion: Boolean,
    onSelect: () -> Unit,
    onDoubleTap: () -> Unit
) {
    val view = LocalView.current
    var lastTapMs by remember(tab) { mutableLongStateOf(0L) }
    val interactionSource = remember(tab) { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val iconScale by animateFloatAsState(
        targetValue = if (isPressed && !reduceMotion) 0.90f else 1f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 110, easing = NavColorEaseOut),
        label = "navIconScale"
    )
    val tint by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 150, easing = NavColorEaseOut),
        label = "navTint"
    )

    // Transparent hit area: no background, no ripple, no focus/hover gray overlay
    Box(
        modifier = Modifier
            .size(width = NavTabWidth, height = NavTabHeight)
            .testTag("nav_tab_${tab.name.lowercase()}")
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = {
                    val now = SystemClock.elapsedRealtime()
                    if (isSelected) {
                        if (now - lastTapMs in 40L..340L) {
                            performHaptic(view, HapticTier.TICK)
                            lastTapMs = 0L
                            onDoubleTap()
                        } else {
                            lastTapMs = now
                        }
                    } else {
                        performHaptic(view, HapticTier.TICK)
                        lastTapMs = now
                        onSelect()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(23.dp)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
        )
    }
}
