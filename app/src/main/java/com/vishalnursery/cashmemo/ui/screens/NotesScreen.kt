@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.vishalnursery.cashmemo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vishalnursery.cashmemo.data.local.DraftStore
import com.vishalnursery.cashmemo.data.local.NoteFormDraft
import com.vishalnursery.cashmemo.data.local.TodoFormDraft
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.CustomerProfile
import com.vishalnursery.cashmemo.domain.model.GeneralNote
import com.vishalnursery.cashmemo.domain.model.TodoFilter
import com.vishalnursery.cashmemo.domain.model.TodoPriority
import com.vishalnursery.cashmemo.domain.model.TodoTask
import com.vishalnursery.cashmemo.domain.util.DateUtils
import com.vishalnursery.cashmemo.ui.components.CompactCard
import com.vishalnursery.cashmemo.ui.components.CompactChip
import com.vishalnursery.cashmemo.ui.components.CompactSearchBar
import com.vishalnursery.cashmemo.ui.components.CompactStickyHeaderContainer
import com.vishalnursery.cashmemo.ui.components.CompactTabHeader
import com.vishalnursery.cashmemo.ui.components.DiscardChangesConfirmDialog
import com.vishalnursery.cashmemo.ui.components.DraftRestoredChip
import com.vishalnursery.cashmemo.ui.components.OverscrollLazyColumn
import com.vishalnursery.cashmemo.ui.components.PagerTabSync
import com.vishalnursery.cashmemo.ui.components.ScaleSafeSplitRow
import com.vishalnursery.cashmemo.ui.components.SectionLabel
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import com.vishalnursery.cashmemo.ui.viewmodel.NotesUiState
import kotlinx.coroutines.launch

internal data class ClassifiedTodos(
    val overdue: List<TodoTask> = emptyList(),
    val today: List<TodoTask> = emptyList(),
    val tomorrow: List<TodoTask> = emptyList(),
    val upcoming: List<TodoTask> = emptyList(),
    val noDue: List<TodoTask> = emptyList(),
    val done: List<TodoTask> = emptyList(),
    val overdueIds: Set<String> = emptySet()
)

internal fun classifyTodos(
    todos: List<TodoTask>,
    todayEpochDay: Long
): ClassifiedTodos {
    if (todos.isEmpty()) return ClassifiedTodos()
    val overdue = ArrayList<TodoTask>()
    val today = ArrayList<TodoTask>()
    val tomorrow = ArrayList<TodoTask>()
    val upcoming = ArrayList<TodoTask>()
    val noDue = ArrayList<TodoTask>()
    val done = ArrayList<TodoTask>()
    val overdueIds = HashSet<String>()

    for (task in todos) {
        if (task.isDone) {
            done.add(task)
        } else if (task.dueDate.isBlank()) {
            noDue.add(task)
        } else {
            val day = DateUtils.parseDdMmYyyyEpochDay(task.dueDate)
            when {
                day != null && day < todayEpochDay -> {
                    overdue.add(task)
                    overdueIds.add(task.id)
                }
                day != null && day == todayEpochDay -> today.add(task)
                day != null && day == todayEpochDay + 1L -> tomorrow.add(task)
                else -> upcoming.add(task)
            }
        }
    }

    return ClassifiedTodos(
        overdue = overdue,
        today = today,
        tomorrow = tomorrow,
        upcoming = upcoming,
        noDue = noDue,
        done = done,
        overdueIds = overdueIds
    )
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NotesScreen(
    notesState: NotesUiState,
    customers: List<CustomerProfile>,
    pendingOrders: List<CashMemo>,
    notesTab: Int = 0,
    onNotesTabChange: (Int) -> Unit = {},
    draftStore: DraftStore? = null,
    onSearchQueryChange: (String) -> Unit,
    onTodoFilterChange: (TodoFilter) -> Unit,
    onSaveNote: (GeneralNote) -> Unit,
    onTogglePinNote: (GeneralNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onSaveTodo: (TodoTask) -> Unit,
    onToggleTodoDone: (TodoTask) -> Unit,
    onDeleteTodo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = notesTab.coerceIn(0, 1)) { 2 }
    val coroutineScope = rememberCoroutineScope()

    PagerTabSync(
        pagerState = pagerState,
        targetTab = notesTab,
        onTargetTabChange = onNotesTabChange
    )

    val initialNoteDraft = remember(draftStore) { draftStore?.readNoteForm() }
    val initialTodoDraft = remember(draftStore) { draftStore?.readTodoForm() }

    var editingNoteId by rememberSaveable { mutableStateOf(initialNoteDraft?.editingNoteId) }
    var isNoteEditorOpen by rememberSaveable { mutableStateOf(initialNoteDraft != null) }
    var noteDraftRestored by rememberSaveable { mutableStateOf(initialNoteDraft != null) }

    var editingTodoId by rememberSaveable { mutableStateOf(initialTodoDraft?.editingTodoId) }
    var isTodoEditorOpen by rememberSaveable { mutableStateOf(initialTodoDraft != null) }
    var todoDraftRestored by rememberSaveable { mutableStateOf(initialTodoDraft != null) }

    var pendingDeleteNote by remember { mutableStateOf<GeneralNote?>(null) }
    var pendingDeleteTodo by remember { mutableStateOf<TodoTask?>(null) }

    if (isNoteEditorOpen) {
        val noteTarget = editingNoteId?.let { id -> notesState.notes.firstOrNull { it.id == id } }
        NoteEditorDialog(
            initial = noteTarget,
            customers = customers,
            restoredDraft = if (noteDraftRestored) initialNoteDraft else null,
            onDraftChange = { t, b, cid, cname, pinned ->
                draftStore?.scheduleSaveNoteForm(
                    NoteFormDraft(
                        editingNoteId = editingNoteId,
                        title = t,
                        body = b,
                        customerId = cid,
                        customerName = cname,
                        isPinned = pinned
                    )
                )
            },
            onDismiss = {
                draftStore?.clearNoteForm()
                noteDraftRestored = false
                isNoteEditorOpen = false
                editingNoteId = null
            },
            onSave = { saved ->
                onSaveNote(saved)
                draftStore?.clearNoteForm()
                noteDraftRestored = false
                isNoteEditorOpen = false
                editingNoteId = null
            }
        )
    }

    if (isTodoEditorOpen) {
        val todoTarget = editingTodoId?.let { id -> notesState.todos.firstOrNull { it.id == id } }
        TodoEditorDialog(
            initial = todoTarget,
            customers = customers,
            pendingOrders = pendingOrders,
            restoredDraft = if (todoDraftRestored) initialTodoDraft else null,
            onDraftChange = { t, dd, pr, cid, cname ->
                draftStore?.scheduleSaveTodoForm(
                    TodoFormDraft(
                        editingTodoId = editingTodoId,
                        title = t,
                        dueDate = dd,
                        priorityName = pr.name,
                        customerId = cid,
                        customerName = cname
                    )
                )
            },
            onDismiss = {
                draftStore?.clearTodoForm()
                todoDraftRestored = false
                isTodoEditorOpen = false
                editingTodoId = null
            },
            onSave = { saved ->
                onSaveTodo(saved)
                draftStore?.clearTodoForm()
                todoDraftRestored = false
                isTodoEditorOpen = false
                editingTodoId = null
            }
        )
    }

    pendingDeleteNote?.let { note ->
        AlertDialog(
            onDismissRequest = { pendingDeleteNote = null },
            title = { Text("Delete Note?") },
            text = { Text("Remove \"${note.title.ifBlank { "Untitled Note" }}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteNote(note.id)
                    pendingDeleteNote = null
                }) {
                    Text("Delete", color = NurseryColors.DueRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteNote = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteTodo?.let { task ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTodo = null },
            title = { Text("Delete Task?") },
            text = { Text("Remove \"${task.title}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteTodo(task.id)
                    pendingDeleteTodo = null
                }) {
                    Text("Delete", color = NurseryColors.DueRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTodo = null }) { Text("Cancel") }
            }
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sticky header matching History compact density
        CompactStickyHeaderContainer {
            CompactTabHeader(
                tabs = listOf(
                    "General Notes (${notesState.totalNotesCount})",
                    "To-Do (${notesState.pendingTodosCount})"
                ),
                selectedIndex = pagerState.currentPage,
                onSelectTab = { idx ->
                    coroutineScope.launch { pagerState.animateScrollToPage(idx) }
                }
            )

            CompactSearchBar(
                query = notesState.searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = if (pagerState.currentPage == 0) "Search notes or customer..." else "Search tasks or date...",
                modifier = Modifier.padding(
                    horizontal = CompactTokens.SearchOuterHorizontalPadding,
                    vertical = CompactTokens.SearchOuterVerticalPadding
                )
            )
        }

        val todayDay = DateUtils.todayEpochDay()
        val classifiedTodos = remember(notesState.todos, todayDay) {
            classifyTodos(notesState.todos, todayDay)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                if (page == 0) {
                    OverscrollLazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (notesState.notes.isEmpty()) {
                            item(key = "notes_empty") {
                                Box(
                                    modifier = Modifier.fillParentMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No general notes yet. Tap + to create one.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NurseryColors.MutedInk
                                    )
                                }
                            }
                        } else {
                            items(notesState.notes, key = { it.id }) { note ->
                                NoteCard(
                                    note = note,
                                    onClick = {
                                        editingNoteId = note.id
                                        noteDraftRestored = false
                                        isNoteEditorOpen = true
                                    },
                                    onTogglePin = { onTogglePinNote(note) },
                                    onDelete = { pendingDeleteNote = note }
                                )
                            }
                        }
                    }
                } else {
                    OverscrollLazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 80.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "todo_filters") {
                            val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
                            val chipsContent: @Composable () -> Unit = {
                                TodoFilter.entries.forEach { filter ->
                                    val label = if (filter == TodoFilter.OVERDUE && notesState.overdueTodosCount > 0) {
                                        "${filter.label} (${notesState.overdueTodosCount})"
                                    } else {
                                        filter.label
                                    }
                                    CompactChip(
                                        label = label,
                                        selected = notesState.todoFilter == filter,
                                        onClick = { onTodoFilterChange(filter) }
                                    )
                                }
                            }
                            if (isLargeScale) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    chipsContent()
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(CompactTokens.ChipGap),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    chipsContent()
                                }
                            }
                        }

                        if (notesState.todos.isEmpty()) {
                            item(key = "todo_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillParentMaxWidth()
                                        .padding(vertical = 72.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No tasks match your filter. Tap + to add one.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = NurseryColors.MutedInk
                                    )
                                }
                            }
                        } else {
                            fun addSection(keyPrefix: String, title: String, color: Color, tasks: List<TodoTask>) {
                                if (tasks.isEmpty()) return
                                item(key = "${keyPrefix}_hdr") {
                                    Text(
                                        text = "$title (${tasks.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = color,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                items(tasks, key = { it.id }) { task ->
                                    TodoCard(
                                        task = task,
                                        isOverdue = classifiedTodos.overdueIds.contains(task.id),
                                        onToggleDone = { onToggleTodoDone(task) },
                                        onClick = {
                                            editingTodoId = task.id
                                            todoDraftRestored = false
                                            isTodoEditorOpen = true
                                        },
                                        onDelete = { pendingDeleteTodo = task }
                                    )
                                }
                            }

                            addSection("overdue", "Overdue", NurseryColors.DueRed, classifiedTodos.overdue)
                            addSection("today", "Today", NurseryColors.BotanicalGreen, classifiedTodos.today)
                            addSection("tomorrow", "Tomorrow", NurseryColors.WarningHeader, classifiedTodos.tomorrow)
                            addSection("upcoming", "Upcoming", NurseryColors.Maroon, classifiedTodos.upcoming)
                            addSection("nodue", "No Due Date", NurseryColors.MutedInk, classifiedTodos.noDue)
                            addSection("done", "Completed", NurseryColors.MutedInk, classifiedTodos.done)
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    if (pagerState.currentPage == 0) {
                        editingNoteId = null
                        noteDraftRestored = false
                        isNoteEditorOpen = true
                    } else {
                        editingTodoId = null
                        todoDraftRestored = false
                        isTodoEditorOpen = true
                    }
                },
                containerColor = NurseryColors.Maroon,
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = if (pagerState.currentPage == 0) "New Note" else "New Task"
                )
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: GeneralNote,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val actionSize = if (isLargeScale) CompactTokens.ScaledIconButtonSize else CompactTokens.CompactIconButtonSize
    val iconSize = if (isLargeScale) CompactTokens.ScaledActionIconSize else CompactTokens.CompactActionIconSize

    CompactCard(
        containerColor = if (note.isPinned) NurseryColors.MaroonLight.copy(alpha = 0.25f) else NurseryColors.PaperSurface,
        borderColor = if (note.isPinned) NurseryColors.Maroon.copy(alpha = 0.45f) else NurseryColors.OutlineSoft,
        onClick = onClick
    ) {
        ScaleSafeSplitRow(
            leading = {
                Text(
                    text = note.title.ifBlank { "Untitled Note" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = NurseryColors.InkDark,
                    maxLines = if (isLargeScale) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onTogglePin, modifier = Modifier.size(actionSize)) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = if (note.isPinned) "Unpin Note" else "Pin Note",
                            tint = if (note.isPinned) NurseryColors.Maroon else NurseryColors.MutedInk,
                            modifier = Modifier
                                .size(iconSize)
                                .rotate(if (note.isPinned) 0f else 45f)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(actionSize)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete Note",
                            tint = NurseryColors.DueRed,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }
        )

        if (note.customerName.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = NurseryColors.BotanicalGreenLight
            ) {
                Text(
                    text = note.customerName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NurseryColors.BotanicalGreen,
                    maxLines = if (isLargeScale) 2 else 1,
                    softWrap = isLargeScale,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        if (note.body.isNotBlank()) {
            Text(
                text = note.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isLargeScale) 5 else 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodoCard(
    task: TodoTask,
    isOverdue: Boolean,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
    val actionSize = if (isLargeScale) CompactTokens.ScaledIconButtonSize else CompactTokens.CompactIconButtonSize
    val iconSize = if (isLargeScale) CompactTokens.ScaledActionIconSize else CompactTokens.CompactActionIconSize

    val priorityBg = when (task.priority) {
        TodoPriority.HIGH -> NurseryColors.DueRedContainer
        TodoPriority.MEDIUM -> NurseryColors.WarningSoft
        TodoPriority.LOW -> NurseryColors.BotanicalGreenLight
    }
    val priorityColor = when (task.priority) {
        TodoPriority.HIGH -> NurseryColors.DueRed
        TodoPriority.MEDIUM -> NurseryColors.WarningHeader
        TodoPriority.LOW -> NurseryColors.BotanicalGreen
    }

    CompactCard(
        borderColor = if (isOverdue) NurseryColors.DueRed.copy(alpha = 0.45f) else NurseryColors.OutlineSoft,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 5.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = task.isDone,
                onCheckedChange = { onToggleDone() },
                colors = CheckboxDefaults.colors(checkedColor = NurseryColors.BotanicalGreen)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (task.isDone) NurseryColors.MutedInk else NurseryColors.InkDark,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = if (isLargeScale) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = priorityBg
                    ) {
                        Text(
                            text = task.priority.label,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = priorityColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                    if (task.dueDate.isNotBlank()) {
                        Text(
                            text = if (isOverdue) "Overdue: ${task.dueDate}" else task.dueDate,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Normal,
                            color = if (isOverdue) NurseryColors.DueRed else NurseryColors.MutedInk,
                            maxLines = if (isLargeScale) 2 else 1
                        )
                    }
                    if (task.customerName.isNotBlank()) {
                        Text(
                            text = "• ${task.customerName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NurseryColors.BotanicalGreen,
                            maxLines = if (isLargeScale) 2 else 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(actionSize)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete Task",
                    tint = NurseryColors.DueRed,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    initial: GeneralNote?,
    customers: List<CustomerProfile>,
    restoredDraft: NoteFormDraft? = null,
    onDraftChange: (String, String, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onDismiss: () -> Unit,
    onSave: (GeneralNote) -> Unit
) {
    val origTitle = initial?.title ?: ""
    val origBody = initial?.body ?: ""
    val origCustomerId = initial?.customerId ?: ""
    val origCustomerName = initial?.customerName ?: ""
    val origPinned = initial?.isPinned ?: false

    var title by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.title ?: origTitle)
    }
    var body by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.body ?: origBody)
    }
    var customerId by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.customerId ?: origCustomerId)
    }
    var customerName by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.customerName ?: origCustomerName)
    }
    var isPinned by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.isPinned ?: origPinned)
    }
    var showCustomerSuggestions by remember { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }

    val isDirty = title != origTitle || body != origBody || customerName != origCustomerName || isPinned != origPinned
    val canSave = title.isNotBlank() || body.isNotBlank()

    LaunchedEffect(title, body, customerId, customerName, isPinned) {
        if (isDirty) {
            onDraftChange(title, body, customerId, customerName, isPinned)
        }
    }

    fun requestClose() {
        if (isDirty || restoredDraft != null) showDiscardDialog = true else onDismiss()
    }

    DiscardChangesConfirmDialog(
        visible = showDiscardDialog,
        onKeepEditing = { showDiscardDialog = false },
        onDiscard = {
            showDiscardDialog = false
            onDismiss()
        }
    )

    val customerMatches = remember(customerName, customers) {
        val q = customerName.trim().lowercase()
        if (q.isBlank()) emptyList()
        else customers.filter {
            it.name.lowercase().contains(q) || it.phoneNumber.lowercase().contains(q)
        }.take(5)
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler { requestClose() }
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            color = NurseryColors.CreamBackground
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = NurseryColors.PaperSurface,
                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ScaleSafeSplitRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        leading = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(onClick = ::requestClose) {
                                    Icon(Icons.Default.Close, contentDescription = "Close")
                                }
                                Text(
                                    text = if (initial == null) "New Note" else "Edit Note",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        trailing = {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val prefix = "${DateUtils.todayDdMmYyyy()} — "
                                        body = if (body.isBlank()) prefix else "${body.trimEnd()}\n$prefix"
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 34.dp)
                                ) {
                                    Text("+ Date Line", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(
                                    onClick = { isPinned = !isPinned },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        Icons.Default.PushPin,
                                        contentDescription = if (isPinned) "Unpin" else "Pin",
                                        tint = if (isPinned) NurseryColors.Maroon else NurseryColors.MutedInk,
                                        modifier = Modifier.rotate(if (isPinned) 0f else 45f)
                                    )
                                }
                                Button(
                                    onClick = {
                                        val base = initial ?: GeneralNote()
                                        onSave(
                                            base.copy(
                                                title = title,
                                                body = body,
                                                customerId = customerId,
                                                customerName = customerName,
                                                isPinned = isPinned
                                            )
                                        )
                                    },
                                    enabled = canSave,
                                    colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 36.dp)
                                ) {
                                    Text("Save", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DraftRestoredChip(
                        visible = restoredDraft != null,
                        onDiscard = onDismiss
                    )

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = {
                            customerName = it
                            customerId = ""
                            showCustomerSuggestions = true
                        },
                        label = { Text("Customer (Optional)") },
                        singleLine = true,
                        trailingIcon = {
                            if (customerName.isNotBlank()) {
                                IconButton(onClick = {
                                    customerName = ""
                                    customerId = ""
                                    showCustomerSuggestions = false
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Customer", modifier = Modifier.size(16.dp))
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (showCustomerSuggestions && customerMatches.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NurseryColors.PaperSurface,
                            border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(4.dp)) {
                                customerMatches.forEach { cust ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                customerId = cust.id
                                                customerName = cust.name
                                                showCustomerSuggestions = false
                                            }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(cust.name, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        if (cust.phoneNumber.isNotBlank()) {
                                            Text(cust.phoneNumber, fontSize = 12.sp, color = NurseryColors.MutedInk)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Note Details") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 360.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun TodoEditorDialog(
    initial: TodoTask?,
    customers: List<CustomerProfile>,
    pendingOrders: List<CashMemo>,
    restoredDraft: TodoFormDraft? = null,
    onDraftChange: (String, String, TodoPriority, String, String) -> Unit = { _, _, _, _, _ -> },
    onDismiss: () -> Unit,
    onSave: (TodoTask) -> Unit
) {
    val origTitle = initial?.title ?: ""
    val origDueDate = initial?.dueDate ?: ""
    val origPriority = initial?.priority ?: TodoPriority.MEDIUM
    val origCustomerId = initial?.customerId ?: ""
    val origCustomerName = initial?.customerName ?: ""

    var title by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.title ?: origTitle)
    }
    var dueDate by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.dueDate ?: origDueDate)
    }
    var priorityName by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.priorityName ?: origPriority.name)
    }
    var priority = TodoPriority.entries.firstOrNull { it.name == priorityName } ?: TodoPriority.MEDIUM
    var customerId by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.customerId ?: origCustomerId)
    }
    var customerName by rememberSaveable(initial?.id, restoredDraft?.savedAtMs) {
        mutableStateOf(restoredDraft?.customerName ?: origCustomerName)
    }
    var showCustomerSuggestions by remember { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }

    val isDirty = title != origTitle ||
        dueDate != origDueDate ||
        priority != origPriority ||
        customerName != origCustomerName

    LaunchedEffect(title, dueDate, priorityName, customerId, customerName) {
        if (isDirty) {
            onDraftChange(title, dueDate, priority, customerId, customerName)
        }
    }

    fun requestDismiss() {
        if (isDirty || restoredDraft != null) showDiscardConfirm = true else onDismiss()
    }

    DiscardChangesConfirmDialog(
        visible = showDiscardConfirm,
        onKeepEditing = { showDiscardConfirm = false },
        onDiscard = {
            showDiscardConfirm = false
            onDismiss()
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.parseDdMmYyyyUtcMillis(dueDate) ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dueDate = DateUtils.formatUtcMillisDdMmYyyy(millis)
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    val customerMatches = remember(customerName, customers) {
        val q = customerName.trim().lowercase()
        if (q.isBlank()) emptyList()
        else customers.filter {
            it.name.lowercase().contains(q) || it.phoneNumber.lowercase().contains(q)
        }.take(4)
    }

    AlertDialog(
        onDismissRequest = { requestDismiss() },
        title = { Text(if (initial == null) "New Task" else "Edit Task", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DraftRestoredChip(
                    visible = restoredDraft != null,
                    onDiscard = onDismiss
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Description *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = NurseryColors.MutedInk)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TodoPriority.entries.forEach { p ->
                        CompactChip(
                            label = p.label,
                            selected = priority == p,
                            onClick = { priorityName = p.name },
                            modifier = Modifier
                                .weight(1f, fill = true)
                                .defaultMinSize(minWidth = 84.dp)
                        )
                    }
                }

                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    color = NurseryColors.PaperSurface,
                    border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 46.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Due Date (Optional)", style = MaterialTheme.typography.labelSmall, color = NurseryColors.MutedInk)
                            Text(
                                text = dueDate.ifBlank { "Tap to pick date" },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (dueDate.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (dueDate.isNotBlank()) NurseryColors.InkDark else NurseryColors.MutedInk
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (dueDate.isNotBlank()) {
                                IconButton(onClick = { dueDate = "" }, modifier = Modifier.size(44.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear Due Date", modifier = Modifier.size(16.dp))
                                }
                            }
                            Icon(Icons.Default.CalendarToday, contentDescription = "Pick Due Date", tint = NurseryColors.Maroon, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = customerName,
                    onValueChange = {
                        customerName = it
                        customerId = ""
                        showCustomerSuggestions = true
                    },
                    label = { Text("Customer (Optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (showCustomerSuggestions && customerMatches.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NurseryColors.PaperSurface,
                        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            customerMatches.forEach { cust ->
                                Text(
                                    text = cust.name,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            customerId = cust.id
                                            customerName = cust.name
                                            showCustomerSuggestions = false
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                if (initial == null && pendingOrders.isNotEmpty()) {
                    val isLargeScale = LocalAppFontScale.current >= CompactTokens.LARGE_SCALE_THRESHOLD
                    Text(
                        text = "Quick Reminder From Pending Order",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NurseryColors.Maroon
                    )
                    val reminderContent: @Composable () -> Unit = {
                        pendingOrders.take(8).forEach { order ->
                            CompactChip(
                                selected = false,
                                onClick = {
                                    val cName = order.customerName.trim()
                                    title = if (cName.isNotBlank()) {
                                        "Follow up Order #${order.memoNumber} ($cName)"
                                    } else {
                                        "Follow up Order #${order.memoNumber}"
                                    }
                                    customerName = cName
                                    dueDate = order.dueDate
                                    priorityName = TodoPriority.HIGH.name
                                },
                                label = "#${order.memoNumber} ${order.customerName.ifBlank { "Order" }}"
                            )
                        }
                    }
                    if (isLargeScale) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            reminderContent()
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            reminderContent()
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val base = initial ?: TodoTask()
                    onSave(
                        base.copy(
                            title = title.trim(),
                            dueDate = dueDate.trim(),
                            priority = priority,
                            customerId = customerId,
                            customerName = customerName.trim()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon)
            ) {
                Text("Save Task")
            }
        },
        dismissButton = {
            TextButton(onClick = { requestDismiss() }) { Text("Cancel") }
        }
    )
}
