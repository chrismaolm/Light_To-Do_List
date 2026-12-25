package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ThemeMode
import com.example.reminders.NotificationHelper
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signOut
import com.example.ui.components.ConfirmGlassDialog
import com.example.ui.components.FloatingToastHost
import com.example.ui.components.FloatingToastVariant
import com.example.ui.components.FrostedGlassDialog
import com.example.ui.components.FrostedGlassHost
import com.example.ui.components.HapticTier
import com.example.ui.components.ThemeSegmentedCapsule
import com.example.ui.components.bouncyClickable
import com.example.ui.components.bouncyScale
import com.example.ui.components.jellyOverscroll
import com.example.ui.components.rememberFloatingToastController
import com.example.ui.components.rememberReduceMotion
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.SettingIconTint
import com.google.firebase.auth.FirebaseUser

/**
 * Profile & Settings screen:
 * - Zero redundant page title ("个人"/"设置" removed).
 * - Open transparent header directly over canvas (only allowed 1.5dp light inner border on avatar).
 * - Borderless pure-text + 18dp icon Sign-Out button; borderless text-only Sign-In button for guests.
 * - Scroll up smoothly reveals a compact frosted bar (small avatar + name) without blurring the bar itself.
 * - Pixel-style grouped floating-island settings with dedicated semantic icon colors.
 * - 3-tier theme switcher tucked inside Appearance frosted-glass dialog (no title, no '×').
 */
@Composable
fun SettingsScreen(
    user: FirebaseUser?,
    viewModel: TasksViewModel,
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onAuthSuccess: () -> Unit,
    onOpenAllTasks: () -> Unit,
    onOpenCompletedTasks: () -> Unit,
    scrollToTopTrigger: Int = 0
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val reduceMotion = rememberReduceMotion()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val toastController = rememberFloatingToastController()
    val scrollState = rememberScrollState()

    val collapsePx = remember(density) { with(density) { 64.dp.toPx() } }
    val isHeaderCollapsed by remember {
        derivedStateOf { scrollState.value > collapsePx }
    }
    val collapsedBarAlpha = animateFloatAsState(
        targetValue = if (isHeaderCollapsed) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 200),
        label = "profileCollapsedBarAlpha"
    )

    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            scrollState.animateScrollTo(0)
        }
    }

    val stats = (feedState as? TasksFeedState.Success)?.stats
    val totalCount = stats?.total ?: 0
    val completedCount = stats?.completed ?: 0
    val activeReminderCount = remember(feedState) {
        val now = System.currentTimeMillis()
        (feedState as? TasksFeedState.Success)?.activeTasks?.count {
            (it.dueDateMillis ?: 0L) > now
        } ?: 0
    }
    var notificationsEnabled by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted
        if (granted) {
            NotificationHelper.showReminderNotification(
                context = context,
                taskId = "test_reminder",
                title = context.getString(R.string.test_notification_title),
                triggerAtMillis = System.currentTimeMillis()
            )
            toastController.show(
                context.getString(R.string.test_notification_sent),
                FloatingToastVariant.SUCCESS
            )
        } else {
            toastController.show(
                context.getString(R.string.notification_permission_denied),
                FloatingToastVariant.ERROR
            )
        }
    }

    var showAppearanceDialog by rememberSaveable { mutableStateOf(false) }
    var showClearConfirm by rememberSaveable { mutableStateOf(false) }
    var showSignOutConfirm by rememberSaveable { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val blurActive = showAppearanceDialog || showClearConfirm || showSignOutConfirm

    val themeModeValue = stringResource(
        when (themeMode) {
            ThemeMode.SYSTEM -> R.string.settings_theme_system
            ThemeMode.LIGHT -> R.string.settings_theme_light
            ThemeMode.DARK -> R.string.settings_theme_dark
        }
    )

    val avatarBorderColor = if (semantic.isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.88f)
    }

    val displayName = user?.displayName?.takeIf { it.isNotBlank() }
        ?: stringResource(if (user != null) R.string.settings_no_name else R.string.profile_guest_title)

    FrostedGlassHost(
        blurActive = blurActive,
        content = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                ) {
                    val topInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                        .asPaddingValues().calculateTopPadding()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .jellyOverscroll()
                            .verticalScroll(scrollState)
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = topInset + 12.dp,
                                bottom = 112.dp
                            ),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // OPEN TRANSPARENT HEADER (no card wrapper, no "个人" title)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Transparent)
                                .padding(horizontal = 4.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // ONLY allowed border in the entire app: 1.5dp light inner border on circular avatar
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (user != null) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        CircleShape
                                    )
                                    .border(1.5.dp, avatarBorderColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (user != null) Icons.Rounded.AccountCircle else Icons.Rounded.PersonOutline,
                                    contentDescription = stringResource(R.string.cd_profile),
                                    tint = if (user != null) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = displayName,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (user != null && !user.email.isNullOrBlank()) {
                                    Text(
                                        text = user.email!!,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Trailing borderless pure-text action (Sign In for guest, Sign Out for signed-in)
                            if (user == null) {
                                val signInInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .bouncyScale(signInInteraction, pressedScale = 0.94f)
                                        .clip(AppShapes.Pill)
                                        .bouncyClickable(
                                            enabled = !isSigningIn,
                                            debounceMs = 350L,
                                            hapticTier = HapticTier.CONFIRM,
                                            interactionSource = signInInteraction,
                                            onClick = {
                                                authError = null
                                                isSigningIn = true
                                                onGoogleSignInClicked(
                                                    context = context,
                                                    credentialManager = credentialManager,
                                                    scope = scope,
                                                    onAuthSuccess = {
                                                        isSigningIn = false
                                                        onAuthSuccess()
                                                    },
                                                    onAuthError = { msg ->
                                                        isSigningIn = false
                                                        authError = msg
                                                    },
                                                    onAuthCancelled = {
                                                        isSigningIn = false
                                                    }
                                                )
                                            }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("google_sign_in_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        Text(
                                            text = stringResource(R.string.action_sign_in_google),
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            } else {
                                val signOutInteraction = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .bouncyScale(signOutInteraction, pressedScale = 0.94f)
                                        .clip(AppShapes.Pill)
                                        .bouncyClickable(
                                            debounceMs = 300L,
                                            hapticTier = HapticTier.REJECT,
                                            interactionSource = signOutInteraction,
                                            onClick = { showSignOutConfirm = true }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                        .testTag("sign_out_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.action_sign_out),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = authError != null,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            authError?.let { msg ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AppShapes.Input)
                                        .background(MaterialTheme.colorScheme.errorContainer, AppShapes.Input)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Group 1: All & Completed (borderless floating island, Pixel-style colored icons)
                        SettingsGroupCard {
                            SettingsColoredRow(
                                icon = Icons.Rounded.AllInclusive,
                                iconTint = semantic.settingIcons.allTasks,
                                title = stringResource(R.string.filter_all),
                                trailingValue = totalCount.toString(),
                                showChevron = true,
                                testTag = "profile_all_tasks_row",
                                onClick = onOpenAllTasks
                            )
                            SettingsColoredRow(
                                icon = Icons.Rounded.CheckCircleOutline,
                                iconTint = semantic.settingIcons.completedTasks,
                                title = stringResource(R.string.filter_completed),
                                trailingValue = completedCount.toString(),
                                showChevron = true,
                                testTag = "profile_completed_tasks_row",
                                onClick = onOpenCompletedTasks
                            )
                        }

                        // Group 2: Appearance (3-tier theme switcher dialog) & Notifications
                        SettingsGroupCard {
                            SettingsColoredRow(
                                icon = Icons.Rounded.Palette,
                                iconTint = semantic.settingIcons.appearance,
                                title = stringResource(R.string.settings_appearance),
                                trailingValue = themeModeValue,
                                showChevron = true,
                                testTag = "settings_appearance_row",
                                onClick = { showAppearanceDialog = true }
                            )
                            SettingsColoredRow(
                                icon = if (notificationsEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                iconTint = if (notificationsEnabled) {
                                    semantic.settingIcons.notifications
                                } else {
                                    SettingIconTint(
                                        MaterialTheme.colorScheme.errorContainer,
                                        MaterialTheme.colorScheme.onErrorContainer
                                    )
                                },
                                title = stringResource(R.string.settings_notifications_title),
                                trailingValue = if (notificationsEnabled) {
                                    activeReminderCount.toString()
                                } else {
                                    stringResource(R.string.settings_open_notification_settings)
                                },
                                showChevron = true,
                                testTag = "settings_notification_button",
                                onClick = {
                                    if (notificationsEnabled) {
                                        NotificationHelper.showReminderNotification(
                                            context = context,
                                            taskId = "test_reminder",
                                            title = context.getString(R.string.test_notification_title),
                                            triggerAtMillis = System.currentTimeMillis()
                                        )
                                        toastController.show(
                                            context.getString(R.string.test_notification_sent),
                                            FloatingToastVariant.SUCCESS
                                        )
                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                }
                            )
                        }

                        // Group 3: Cleanup completed
                        SettingsGroupCard {
                            SettingsColoredRow(
                                icon = Icons.Rounded.DeleteSweep,
                                iconTint = semantic.settingIcons.cleanup,
                                title = stringResource(R.string.action_clear_completed),
                                trailingValue = completedCount.toString(),
                                enabled = completedCount > 0,
                                showChevron = true,
                                testTag = "clear_completed_button",
                                onClick = { showClearConfirm = true }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    // Collapsed compact frosted header bar on scroll up (no self-blur, soft translucent island surface)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = collapsedBarAlpha.value }
                            .background(
                                MaterialTheme.colorScheme.background.copy(
                                    alpha = if (semantic.isDark) 0.88f else 0.90f
                                )
                            )
                            .padding(start = 20.dp, end = 20.dp, top = topInset + 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (user != null) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    CircleShape
                                )
                                .border(1.dp, avatarBorderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (user != null) Icons.Rounded.AccountCircle else Icons.Rounded.PersonOutline,
                                contentDescription = null,
                                tint = if (user != null) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FloatingToastHost(
                        controller = toastController,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 86.dp)
                    )
                }
            }
        },
        overlay = {
            // Titleless, close-button-less frosted-glass Appearance dialog housing 3-icon theme capsule
            FrostedGlassDialog(
                visible = showAppearanceDialog,
                onDismiss = { showAppearanceDialog = false }
            ) {
                ThemeSegmentedCapsule(
                    selectedMode = themeMode,
                    onModeSelected = { mode ->
                        onThemeModeSelected(mode)
                    }
                )
            }

            ConfirmGlassDialog(
                visible = showClearConfirm,
                icon = Icons.Rounded.DeleteSweep,
                message = stringResource(R.string.dialog_clear_completed_count, completedCount),
                confirmLabel = stringResource(R.string.action_confirm),
                isDestructive = true,
                onConfirm = {
                    showClearConfirm = false
                    viewModel.clearCompleted()
                },
                onDismiss = { showClearConfirm = false }
            )
            ConfirmGlassDialog(
                visible = showSignOutConfirm,
                icon = Icons.AutoMirrored.Rounded.Logout,
                message = stringResource(R.string.auth_sign_out_message),
                confirmLabel = stringResource(R.string.action_sign_out),
                isDestructive = true,
                onConfirm = {
                    showSignOutConfirm = false
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                onDismiss = { showSignOutConfirm = false }
            )
        }
    )
}

@Composable
private fun SettingsGroupCard(
    content: @Composable () -> Unit
) {
    val semantic = LocalSemanticColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.Card)
            .background(semantic.islandSurface, AppShapes.Card)
            .padding(vertical = 4.dp),
        content = { content() }
    )
}

@Composable
private fun SettingsColoredRow(
    icon: ImageVector,
    iconTint: SettingIconTint,
    title: String,
    trailingValue: String? = null,
    enabled: Boolean = true,
    showChevron: Boolean = false,
    testTag: String,
    onClick: () -> Unit
) {
    val interactionSource = remember(testTag) { MutableInteractionSource() }
    val alpha = if (enabled) 1f else 0.45f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .testTag(testTag)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .clip(AppShapes.CardInner)
            .bouncyClickable(
                enabled = enabled,
                pressedScale = 1f,
                debounceMs = 240L,
                hapticTier = HapticTier.TICK,
                interactionSource = interactionSource,
                onClick = onClick
            )
            .graphicsLayer { this.alpha = alpha }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconTint.container, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint.content,
                modifier = Modifier.size(19.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
