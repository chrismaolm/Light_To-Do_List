package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.TaskDraft
import com.example.domain.TaskDomain
import com.example.ui.components.CompactFilterBar
import com.example.ui.components.CompactFilterOption
import com.example.ui.components.ConfirmGlassDialog
import com.example.ui.components.FeedbackIconButton
import com.example.ui.components.FeedbackPillButton
import com.example.ui.components.FloatingToastHost
import com.example.ui.components.FloatingToastVariant
import com.example.ui.components.FrostedGlassHost
import com.example.ui.components.HapticTier
import com.example.ui.components.ReminderPickerGlassDialog
import com.example.ui.components.SwipeableTaskItem
import com.example.ui.components.TaskDetailGlassDialog
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.TaskListSkeleton
import com.example.ui.components.bouncyClickable
import com.example.ui.components.bouncyScale
import com.example.ui.components.jellyOverscroll
import com.example.ui.components.rememberFloatingToastController
import com.example.ui.components.rememberReduceMotion
import com.example.ui.theme.AppShapes
import com.example.ui.theme.LocalSemanticColors
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

enum class HomeFilter {
    ACTIVE,
    REMINDERS,
    TODAY
}

@OptIn(ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
fun TasksScreen(
    viewModel: TasksViewModel,
    hasSeenGuide: Boolean,
    onDismissGuide: () -> Unit,
    scrollToTopTrigger: Int = 0,
    notificationTaskId: String? = null,
    onConsumeNotificationTask: () -> Unit = {}
) {
    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()

    val toastController = rememberFloatingToastController()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val reduceMotion = rememberReduceMotion()
    val undoLabel = stringResource(R.string.action_undo)
    val semantic = LocalSemanticColors.current

    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editorDraft by remember { mutableStateOf(TaskDraft()) }
    var revealedTaskId by remember { mutableStateOf<String?>(null) }
    var detailTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeleteTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var reminderTargetTaskId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeFilter by rememberSaveable { mutableStateOf(HomeFilter.ACTIVE) }

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    var hasImeBeenVisible by remember(isSearchActive) { mutableStateOf(false) }
    var searchHeaderHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val searchFocusRequester = remember { FocusRequester() }

    val isImeVisible = WindowInsets.isImeVisible

    val exitSearch: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        searchQuery = ""
        debouncedQuery = ""
        isSearchActive = false
    }

    val openNewTaskEditor: () -> Unit = {
        revealedTaskId = null
        if (!hasSeenGuide) onDismissGuide()
        editorDraft = TaskDraft()
        showEditor = true
    }

    // Debounced live filtering (200ms)
    LaunchedEffect(Unit) {
        snapshotFlow { searchQuery }
            .debounce(200L)
            .distinctUntilChanged()
            .collect { debouncedQuery = it.trim() }
    }

    // Single-Back exits search cleanly when keyboard drops from visible -> hidden
    LaunchedEffect(isSearchActive, isImeVisible) {
        if (!isSearchActive) {
            hasImeBeenVisible = false
            return@LaunchedEffect
        }
        if (isImeVisible) {
            hasImeBeenVisible = true
        } else if (hasImeBeenVisible) {
            exitSearch()
        }
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            delay(100L)
            try {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) {
            }
        }
    }

    val successState = feedState as? TasksFeedState.Success
    val allTasks = successState?.allTasks.orEmpty()
    val remainingCount = successState?.activeTasks?.size ?: 0
    val reminderCount = remember(successState) {
        successState?.activeTasks?.count { it.dueDateMillis != null } ?: 0
    }
    val todayCount = remember(successState) {
        val now = System.currentTimeMillis()
        successState?.activeTasks?.count { task ->
            val createdMs = task.createdAt?.toDate()?.time
            val dueMs = task.dueDateMillis
            (dueMs != null && TaskDomain.isSameDay(dueMs, now)) ||
                (createdMs != null && TaskDomain.isSameDay(createdMs, now))
        } ?: 0
    }

    val detailTask = remember(allTasks, detailTaskId) {
        detailTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
    }
    val pendingDeleteTask = remember(allTasks, pendingDeleteTaskId) {
        pendingDeleteTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
    }
    val reminderTargetTask = remember(allTasks, reminderTargetTaskId) {
        reminderTargetTaskId?.let { id -> allTasks.firstOrNull { it.id == id } }
    }

    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 36
        }
    }
    val collapseAnim by animateFloatAsState(
        targetValue = if (isScrolled && !isSearchActive) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 200),
        label = "homeHeaderCollapse"
    )

    // Double-tap active bottom-nav icon -> scroll to top
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > 0) {
            if (listState.firstVisibleItemIndex > 12) {
                listState.scrollToItem(8)
            }
            listState.animateScrollToItem(0)
        }
    }

    // Open task detail dialog when tapping a reminder notification
    LaunchedEffect(notificationTaskId, feedState) {
        if (!notificationTaskId.isNullOrBlank() && feedState is TasksFeedState.Success) {
            val matched = (feedState as TasksFeedState.Success).allTasks.firstOrNull {
                it.id == notificationTaskId
            }
            if (matched != null) {
                detailTaskId = matched.id
            }
            onConsumeNotificationTask()
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            revealedTaskId = null
        }
    }

    val anyOverlayOpen = showEditor || detailTask != null || pendingDeleteTask != null || reminderTargetTask != null
    if (isSearchActive && !anyOverlayOpen) {
        BackHandler(onBack = exitSearch)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            val message = if (event.countArg != null) {
                context.getString(event.messageRes, event.countArg)
            } else {
                context.getString(event.messageRes)
            }
            val variant = when (event.messageRes) {
                R.string.error_write_failed -> FloatingToastVariant.ERROR
                R.string.snackbar_added,
                R.string.snackbar_saved,
                R.string.snackbar_completed,
                R.string.snackbar_reminder_scheduled -> FloatingToastVariant.SUCCESS
                else -> FloatingToastVariant.CAPSULE
            }
            val undoTask = event.undoTask
            toastController.show(
                message = message,
                variant = variant,
                actionLabel = if (undoTask != null) undoLabel else null,
                onAction = undoTask?.let { t -> { viewModel.undoDelete(t) } }
            )
        }
    }

    val filterOptions = listOf(
        CompactFilterOption(HomeFilter.ACTIVE, stringResource(R.string.filter_active), remainingCount),
        CompactFilterOption(HomeFilter.REMINDERS, stringResource(R.string.filter_reminders), reminderCount),
        CompactFilterOption(HomeFilter.TODAY, stringResource(R.string.filter_today), todayCount)
    )

    FrostedGlassHost(
        blurActive = anyOverlayOpen,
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
                        .imePadding()
                ) {
                    val topInset = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
                        .asPaddingValues().calculateTopPadding()
                    // Balanced top spacing:
                    // - topInset + 4dp poise above title row (48dp) + filter bar (48dp touch / 28dp visible chip bottom at +90dp)
                    // - List starts at topInset + 108dp -> crisp 18dp visual gap below filter chip (8dp grid friendly)
                    val expandedTopPadding = topInset + 108.dp
                    val fallbackSearchTopPadding = topInset + if (searchQuery.isBlank() && searchHistory.isNotEmpty()) {
                        178.dp
                    } else {
                        74.dp
                    }
                    val measuredSearchTopPadding = if (searchHeaderHeightPx > 0) {
                        with(density) { searchHeaderHeightPx.toDp() } + 8.dp
                    } else {
                        fallbackSearchTopPadding
                    }
                    val searchTopPadding = maxOf(topInset + 72.dp, measuredSearchTopPadding)

                    when (val state = feedState) {
                        is TasksFeedState.Loading -> {
                            TaskListSkeleton(
                                modifier = Modifier.padding(top = expandedTopPadding)
                            )
                        }

                        is TasksFeedState.Error -> {
                            ErrorStateView(
                                message = stringResource(R.string.error_load_title),
                                onRetry = viewModel::retry
                            )
                        }

                        is TasksFeedState.Success -> {
                            val filteredByTab = remember(state.activeTasks, activeFilter) {
                                val now = System.currentTimeMillis()
                                when (activeFilter) {
                                    HomeFilter.ACTIVE -> state.activeTasks
                                    HomeFilter.REMINDERS -> state.activeTasks.filter { it.dueDateMillis != null }
                                    HomeFilter.TODAY -> state.activeTasks.filter { task ->
                                        val createdMs = task.createdAt?.toDate()?.time
                                        val dueMs = task.dueDateMillis
                                        (dueMs != null && TaskDomain.isSameDay(dueMs, now)) ||
                                            (createdMs != null && TaskDomain.isSameDay(createdMs, now))
                                    }
                                }
                            }
                            val displayedTasks = remember(filteredByTab, isSearchActive, debouncedQuery) {
                                if (!isSearchActive || debouncedQuery.isEmpty()) {
                                    filteredByTab
                                } else {
                                    state.activeTasks.filter { task ->
                                        task.title.contains(debouncedQuery, ignoreCase = true) ||
                                            task.notes.contains(debouncedQuery, ignoreCase = true)
                                    }
                                }
                            }

                            when {
                                displayedTasks.isEmpty() && isSearchActive && debouncedQuery.isNotEmpty() -> {
                                    EmptySearchView(
                                        query = debouncedQuery,
                                        onTapBlank = exitSearch,
                                        modifier = Modifier.padding(top = searchTopPadding)
                                    )
                                }

                                displayedTasks.isEmpty() -> {
                                    val emptyTopModifier = Modifier.padding(
                                        top = if (isSearchActive) searchTopPadding else expandedTopPadding
                                    )
                                    when (activeFilter) {
                                        HomeFilter.ACTIVE -> EmptyTasksView(
                                            onCreateClick = openNewTaskEditor,
                                            onTapBlank = {
                                                if (isSearchActive) exitSearch()
                                                else if (!hasSeenGuide) onDismissGuide()
                                            },
                                            modifier = emptyTopModifier
                                        )
                                        HomeFilter.REMINDERS -> EmptyFilteredView(
                                            icon = Icons.Rounded.Alarm,
                                            label = stringResource(R.string.empty_reminders_title),
                                            onTapBlank = { if (isSearchActive) exitSearch() },
                                            modifier = emptyTopModifier
                                        )
                                        HomeFilter.TODAY -> EmptyFilteredView(
                                            icon = Icons.Rounded.Today,
                                            label = stringResource(R.string.home_empty_today),
                                            onTapBlank = { if (isSearchActive) exitSearch() },
                                            modifier = emptyTopModifier
                                        )
                                    }
                                }

                                else -> {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .jellyOverscroll()
                                            .then(
                                                if (isSearchActive) {
                                                    Modifier.clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null,
                                                        onClick = exitSearch
                                                    )
                                                } else Modifier
                                            )
                                            .testTag("tasks_list"),
                                        contentPadding = PaddingValues(
                                            start = 16.dp,
                                            end = 16.dp,
                                            top = if (isSearchActive) searchTopPadding else expandedTopPadding,
                                            bottom = 116.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (isSearchActive && debouncedQuery.isNotEmpty()) {
                                            item(key = "search_result_count") {
                                                Text(
                                                    text = stringResource(
                                                        R.string.search_result_count,
                                                        displayedTasks.size
                                                    ),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        items(
                                            items = displayedTasks,
                                            key = { it.id },
                                            contentType = { "task_card" }
                                        ) { task ->
                                            SwipeableTaskItem(
                                                task = task,
                                                isRevealed = revealedTaskId == task.id,
                                                onRevealChange = { reveal ->
                                                    revealedTaskId = if (reveal) task.id
                                                    else if (revealedTaskId == task.id) null
                                                    else revealedTaskId
                                                },
                                                onToggleComplete = {
                                                    revealedTaskId = null
                                                    viewModel.toggleComplete(task)
                                                },
                                                onClick = {
                                                    revealedTaskId = null
                                                    if (isSearchActive && debouncedQuery.isNotEmpty()) {
                                                        viewModel.recordSearchQuery(debouncedQuery)
                                                    }
                                                    detailTaskId = task.id
                                                },
                                                onEdit = {
                                                    revealedTaskId = null
                                                    editorDraft = TaskDraft(
                                                        id = task.id,
                                                        title = task.title,
                                                        notes = task.notes,
                                                        category = task.parsedCategory,
                                                        priority = task.parsedPriority,
                                                        dueDateMillis = task.dueDateMillis,
                                                        starred = false,
                                                        completed = task.completed
                                                    )
                                                    showEditor = true
                                                },
                                                onRequestReminder = {
                                                    revealedTaskId = null
                                                    reminderTargetTaskId = task.id
                                                },
                                                onRequestDelete = {
                                                    revealedTaskId = null
                                                    pendingDeleteTaskId = task.id
                                                },
                                                onSwipeStart = {
                                                    if (revealedTaskId != task.id) revealedTaskId = null
                                                },
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sticky micro-frosted top bar:
                    // - Expanded: 「轻单」 + remaining count anchor, compact「搜索 + 新建」action group, 8dp gap, CompactFilterBar.
                    // - Scrolled: smoothly collapses into a crisp single-row translucent frosted bar with soft bottom fade.
                    val stickyBackdrop = MaterialTheme.colorScheme.background
                    val barAlpha = if (isSearchActive) 0.97f else 0.88f * collapseAnim
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                if (isSearchActive && size.height > 0) {
                                    searchHeaderHeightPx = size.height
                                }
                            }
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to stickyBackdrop.copy(alpha = barAlpha),
                                        0.90f to stickyBackdrop.copy(alpha = barAlpha),
                                        1f to Color.Transparent
                                    )
                                )
                            )
                            .padding(
                                top = topInset + 4.dp,
                                bottom = if (isSearchActive) 8.dp else 0.dp
                            )
                    ) {
                        if (!isSearchActive) {
                            // Row 1: Brand anchor 「轻单」 + remaining count + compact「搜索 + 新建」group
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 8.dp, top = 0.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        fontSize = (26f - 7f * collapseAnim).sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.3).sp,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (successState != null) {
                                        Text(
                                            text = if (collapseAnim > 0.55f) {
                                                remainingCount.toString()
                                            } else {
                                                stringResource(R.string.home_remaining_count, remainingCount)
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(top = (2f * (1f - collapseAnim)).dp)
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FeedbackIconButton(
                                        icon = Icons.Rounded.Search,
                                        contentDescription = stringResource(R.string.cd_search),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        iconSize = 22.dp,
                                        onClick = {
                                            revealedTaskId = null
                                            if (!hasSeenGuide) onDismissGuide()
                                            isSearchActive = true
                                        },
                                        modifier = Modifier.testTag("home_search_button")
                                    )
                                    FeedbackIconButton(
                                        icon = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.cd_add_task),
                                        tint = MaterialTheme.colorScheme.primary,
                                        iconSize = 24.dp,
                                        onClick = openNewTaskEditor,
                                        modifier = Modifier.testTag("add_task_fab")
                                    )
                                }
                            }

                            // Compact filter bar tightly below title (8dp gap); smoothly folds on scroll
                            AnimatedVisibility(
                                visible = !isScrolled,
                                enter = if (reduceMotion) fadeIn(tween(0))
                                else expandVertically(tween(180)) + fadeIn(tween(160)),
                                exit = if (reduceMotion) fadeOut(tween(0))
                                else shrinkVertically(tween(150)) + fadeOut(tween(120))
                            ) {
                                CompactFilterBar(
                                    options = filterOptions,
                                    selected = activeFilter,
                                    onSelect = { activeFilter = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 16.dp, top = 0.dp)
                                )
                            }
                        } else {
                            // Borderless pure-color floating-island search input + persisted search history
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(AppShapes.Pill)
                                        .background(semantic.islandSurface, AppShapes.Pill)
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FeedbackIconButton(
                                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_back),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        iconSize = 21.dp,
                                        onClick = exitSearch,
                                        modifier = Modifier.testTag("home_search_back_button")
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 2.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                            keyboardActions = KeyboardActions(
                                                onSearch = {
                                                    if (searchQuery.isNotBlank()) {
                                                        viewModel.recordSearchQuery(searchQuery)
                                                    }
                                                    keyboardController?.hide()
                                                    focusManager.clearFocus()
                                                }
                                            ),
                                            decorationBox = { inner ->
                                                if (searchQuery.isEmpty()) {
                                                    Text(
                                                        text = stringResource(R.string.field_search_hint),
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.58f)
                                                    )
                                                }
                                                inner()
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(searchFocusRequester)
                                                .testTag("home_search_input")
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        FeedbackIconButton(
                                            icon = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            iconSize = 18.dp,
                                            onClick = { searchQuery = "" }
                                        )
                                    }
                                }

                                AnimatedVisibility(
                                    visible = searchQuery.isBlank() && searchHistory.isNotEmpty(),
                                    enter = if (reduceMotion) fadeIn(tween(0))
                                    else expandVertically(tween(180)) + fadeIn(tween(150)),
                                    exit = if (reduceMotion) fadeOut(tween(0))
                                    else shrinkVertically(tween(140)) + fadeOut(tween(100))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(AppShapes.Card)
                                            .background(semantic.islandSurface, AppShapes.Card)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.History,
                                                contentDescription = stringResource(R.string.search_history_title),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            val clearInteraction = remember { MutableInteractionSource() }
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .bouncyScale(clearInteraction, pressedScale = 0.94f)
                                                    .clip(AppShapes.Pill)
                                                    .bouncyClickable(
                                                        debounceMs = 200L,
                                                        hapticTier = HapticTier.TICK,
                                                        interactionSource = clearInteraction,
                                                        onClick = { viewModel.clearSearchHistory() }
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    .testTag("search_history_clear_button"),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.search_history_clear),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            searchHistory.forEach { term ->
                                                val chipInteraction = remember(term) { MutableInteractionSource() }
                                                val removeInteraction = remember(term) { MutableInteractionSource() }
                                                Row(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .bouncyScale(chipInteraction, pressedScale = 0.95f)
                                                        .clip(AppShapes.Pill)
                                                        .background(
                                                            MaterialTheme.colorScheme.surfaceContainerHigh,
                                                            AppShapes.Pill
                                                        )
                                                        .bouncyClickable(
                                                            debounceMs = 180L,
                                                            hapticTier = HapticTier.TICK,
                                                            interactionSource = chipInteraction,
                                                            onClick = {
                                                                searchQuery = term
                                                                viewModel.recordSearchQuery(term)
                                                                keyboardController?.hide()
                                                                focusManager.clearFocus()
                                                            }
                                                        )
                                                        .padding(start = 12.dp, end = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = term,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier
                                                            .widthIn(max = 150.dp)
                                                            .padding(vertical = 6.dp)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .size(28.dp)
                                                            .clip(AppShapes.Pill)
                                                            .bouncyClickable(
                                                                debounceMs = 180L,
                                                                hapticTier = HapticTier.TICK,
                                                                interactionSource = removeInteraction,
                                                                onClickLabel = stringResource(R.string.cd_remove_history),
                                                                onClick = {
                                                                    viewModel.removeSearchHistoryItem(term)
                                                                }
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Close,
                                                            contentDescription = stringResource(R.string.cd_remove_history),
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // First-run lightweight non-blocking guide bubble (persisted via DataStore)
                    AnimatedVisibility(
                        visible = !hasSeenGuide && !isSearchActive && feedState is TasksFeedState.Success,
                        enter = fadeIn(tween(220)),
                        exit = fadeOut(tween(180)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 86.dp)
                    ) {
                        val guideInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .bouncyScale(guideInteraction, pressedScale = 0.96f)
                                .clip(AppShapes.Pill)
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                    AppShapes.Pill
                                )
                                .bouncyClickable(
                                    debounceMs = 180L,
                                    hapticTier = HapticTier.TICK,
                                    interactionSource = guideInteraction,
                                    onClick = onDismissGuide
                                )
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .testTag("first_run_guide_bubble"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.guide_hint),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // Borderless, shadowless adaptive FloatingToastHost (max 85% width, max 2 concurrent)
                    FloatingToastHost(
                        controller = toastController,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(bottom = 86.dp)
                    )
                }
            }
        },
        overlay = {
            TaskEditorSheet(
                visible = showEditor,
                initialDraft = editorDraft,
                isSaving = isSaving,
                onDismiss = { showEditor = false },
                onSubmit = { draft ->
                    viewModel.saveDraft(draft) {
                        showEditor = false
                    }
                }
            )
            TaskDetailGlassDialog(
                task = detailTask,
                onDismiss = { detailTaskId = null },
                onToggleComplete = { task ->
                    viewModel.toggleComplete(task)
                },
                onEdit = { task ->
                    detailTaskId = null
                    editorDraft = TaskDraft(
                        id = task.id,
                        title = task.title,
                        notes = task.notes,
                        category = task.parsedCategory,
                        priority = task.parsedPriority,
                        dueDateMillis = task.dueDateMillis,
                        starred = false,
                        completed = task.completed
                    )
                    showEditor = true
                },
                onRequestDelete = { task ->
                    detailTaskId = null
                    pendingDeleteTaskId = task.id
                },
                onChangeReminder = { task, millis ->
                    viewModel.updateReminder(task, millis)
                }
            )
            ReminderPickerGlassDialog(
                visible = reminderTargetTask != null,
                currentMillis = reminderTargetTask?.dueDateMillis,
                onSelectReminder = { millis ->
                    reminderTargetTask?.let { viewModel.updateReminder(it, millis) }
                },
                onDismiss = { reminderTargetTaskId = null }
            )
            ConfirmGlassDialog(
                visible = pendingDeleteTask != null,
                icon = Icons.Rounded.DeleteOutline,
                message = stringResource(R.string.dialog_delete_message),
                confirmLabel = stringResource(R.string.action_delete),
                isDestructive = true,
                onConfirm = {
                    val target = pendingDeleteTask
                    pendingDeleteTaskId = null
                    if (target != null) {
                        viewModel.deleteTask(target)
                    }
                },
                onDismiss = { pendingDeleteTaskId = null }
            )
        }
    )
}

@Composable
private fun EmptySearchView(
    query: String,
    onTapBlank: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .jellyOverscroll()
            .verticalScroll(rememberScrollState())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapBlank
            )
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, AppShapes.Pill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SearchOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.empty_search_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "“$query”",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyFilteredView(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onTapBlank: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .jellyOverscroll()
            .verticalScroll(rememberScrollState())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapBlank
            )
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(AppShapes.Pill)
                .background(semantic.islandSurface, AppShapes.Pill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyTasksView(
    onCreateClick: () -> Unit,
    onTapBlank: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .jellyOverscroll()
            .verticalScroll(rememberScrollState())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTapBlank
            )
            .padding(horizontal = 36.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.56f)
                .widthIn(max = 220.dp)
                .aspectRatio(4f / 3f)
                .clip(AppShapes.Card)
                .background(semantic.islandSurface, AppShapes.Card)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_tasks_1797695128397),
                contentDescription = stringResource(R.string.empty_active_title),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                alpha = if (semantic.isDark) 0.72f else 0.96f
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.empty_active_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        FeedbackPillButton(
            onClick = onCreateClick,
            modifier = Modifier.testTag("empty_create_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.action_new_one),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ErrorStateView(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .jellyOverscroll()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(AppShapes.Pill)
                .background(MaterialTheme.colorScheme.errorContainer, AppShapes.Pill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        FeedbackPillButton(
            onClick = onRetry,
            modifier = Modifier.testTag("retry_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.action_retry),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
