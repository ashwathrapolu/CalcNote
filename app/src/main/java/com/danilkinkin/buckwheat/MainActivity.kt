package com.danilkinkin.buckwheat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danilkinkin.buckwheat.calculator.*
import com.danilkinkin.buckwheat.keyboard.KeyboardButton
import com.danilkinkin.buckwheat.keyboard.KeyboardButtonType
import com.danilkinkin.buckwheat.ui.BuckwheatTheme
import com.danilkinkin.buckwheat.ui.colorEditor
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val notebook = Notebook(applicationContext)
        setContent {
            val dark = when (notebook.theme) { "Dark" -> true; "Light" -> false; else -> androidx.compose.foundation.isSystemInDarkTheme() }
            BuckwheatTheme(darkTheme = dark, dynamicColor = notebook.dynamic) { NotebookApp(notebook) }
        }
    }
}

@Composable
private fun Glyph(res: Int, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(painterResource(res), contentDescription = label) }
}

@Composable
private fun NotebookApp(book: Notebook) {
    var history by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val block = book.active
    var editingNote by rememberSaveable(block.id) { mutableStateOf(false) }
    fun notify(message: String) { scope.launch { snack.showSnackbar(message) } }
    fun copy(text: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Calculation", text))
        notify("Copied")
    }
    fun share(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        context.startActivity(Intent.createChooser(intent, "Share calculation"))
    }
    BackHandler(history && !editingNote) { history = false }
    BackHandler(editingNote) { editingNote = false }
    val showing = history
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    // Scrollable children keep their normal scrolling. Only unconsumed drag at
    // the appropriate edge is used to switch screens.
    val edgeSwipe = remember(showing, threshold, editingNote) {
        object : NestedScrollConnection {
            private val gesture = HistorySwipe(showing, threshold)
            private var switched = false
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (editingNote || source != NestedScrollSource.UserInput || switched) return Offset.Zero
                if (consumed.y != 0f) gesture.reset()
                if (available.y == 0f) return Offset.Zero
                if (gesture.add(available.y)) {
                    switched = true
                    history = !showing
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                gesture.reset()
                switched = false
                return Velocity.Zero
            }
        }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.surface, contentWindowInsets = WindowInsets.safeDrawing, snackbarHost = { SnackbarHost(snack) }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets)
            .nestedScroll(edgeSwipe)
            .pointerInput(showing, threshold, editingNote) {
                if (editingNote) return@pointerInput
                // Parent drag recognizer handles the toolbar, keypad and
                // other non-scrolling areas; child scrolls win normal drag arbitration.
                val gesture = HistorySwipe(showing, threshold)
                var ready = false
                detectVerticalDragGestures(
                    onDragStart = { gesture.reset(); ready = false },
                    onDragCancel = { gesture.reset(); ready = false },
                    onDragEnd = { if (ready) history = !showing; gesture.reset(); ready = false }
                ) { change, amount ->
                    change.consume()
                    ready = gesture.add(amount)
                }
            }) {
            AnimatedContent(targetState = history, modifier = Modifier.weight(1f),
                transitionSpec = {
                    val direction = if (targetState) -1 else 1
                    (slideInVertically { direction * it } + fadeIn()) togetherWith
                        (slideOutVertically { -direction * it } + fadeOut())
                }, label = "Calculator history") { showingHistory ->
                if (showingHistory) Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(R.drawable.ic_arrow_back, "Back to calculator") { history = false }
                        Text("History", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                        Glyph(R.drawable.ic_settings, "Settings") { settings = true }
                    }
                    Box(Modifier.fillMaxWidth().height(16.dp).clickable { history = false }, contentAlignment = Alignment.Center) {
                        Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                    }
                    Box(Modifier.weight(1f)) {
                        HistoryScreen(book, onOpen = { book.open(it); history = false }, onNew = { book.newBlock(); history = false }, onCopy = ::copy, onShare = ::share)
                    }
                } else CalculatorScreen(block, editingNote = editingNote,
                    onNoteEdit = { editingNote = it }, onNoteChange = { text -> book.update { it.copy(note = text) } },
                    onHistory = { editingNote = false; history = true },
                    onKey = { book.key(it)?.let(::notify) }, onNew = { book.newBlock() }, onEdit = { book.edit(it) }, onRemove = { book.removeLine(it) }, onCopy = ::copy, onShare = ::share)
            }
        }
    }
    if (settings) AlertDialog(onDismissRequest = { settings = false }, title = { Text("Appearance") }, text = {
        Column {
            listOf("System", "Light", "Dark").forEach { mode -> Row(Modifier.fillMaxWidth().clickable { book.settings(mode = mode) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(book.theme == mode, onClick = { book.settings(mode = mode) }); Text(mode) } }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Wallpaper colors", Modifier.weight(1f)); Switch(book.dynamic, onCheckedChange = { book.settings(wallpaper = it) }) }
            Text("Turn off wallpaper colors for the original Buckwheat orange palette.", style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(onClick = { settings = false }) { Text("Done") } })
}

@Composable
private fun CalculatorScreen(block: Block, editingNote: Boolean, onNoteEdit: (Boolean) -> Unit, onNoteChange: (String) -> Unit, onHistory: () -> Unit, onKey: (String) -> Unit, onNew: () -> Unit, onEdit: (Int) -> Unit, onRemove: (Int) -> Unit, onCopy: (String) -> Unit, onShare: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    var lineMenu by remember(block.id) { mutableStateOf(-1) }
    var menu by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    var imeWasVisible by remember(block.id, editingNote) { mutableStateOf(false) }
    fun finishNote() {
        onNoteEdit(false)
        focusManager.clearFocus()
        keyboard?.hide()
    }
    LaunchedEffect(editingNote, imeVisible) {
        if (editingNote && imeVisible) imeWasVisible = true
        if (editingNote && !imeVisible && imeWasVisible) finishNote()
    }
    val listState = rememberLazyListState()
    LaunchedEffect(block.id, block.lines.size) { if (block.lines.isNotEmpty()) listState.scrollToItem(block.lines.lastIndex) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 550.dp
        val keyHeight = (maxHeight * if (compact) .115f else .125f).coerceIn(36.dp, 100.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 16.dp, vertical = 4.dp)) {
                    LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        itemsIndexed(block.lines) { index, line ->
                            Box(Modifier.fillMaxWidth()) {
                                Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { lineMenu = index }.padding(vertical = 6.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(line.expression, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("= ${line.result}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                DropdownMenu(lineMenu == index, { lineMenu = -1 }) {
                                    DropdownMenuItem(text = { Text("Edit calculation") }, onClick = { lineMenu = -1; onEdit(index) })
                                    DropdownMenuItem(text = { Text("Copy result") }, onClick = { lineMenu = -1; onCopy(line.result) })
                                    DropdownMenuItem(text = { Text("Delete calculation") }, onClick = { lineMenu = -1; onRemove(index) })
                                }
                            }
                        }
                    }
                    if (block.editIndex >= 0) Text("Editing calculation ${block.editIndex + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(block.draft.ifBlank { if (block.afterEquals && block.result.isNotEmpty()) "Last result" else " " }, modifier = Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    val display = remember(block.draft, block.result, block.afterEquals) { Calculator.display(block.draft, block.result, block.afterEquals) }
                    val font = when { display.length > 24 -> 21.sp; display.length > 14 -> 30.sp; compact -> 36.sp; else -> 48.sp }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        SelectionContainer { Text(display, modifier = Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true), style = MaterialTheme.typography.displayLarge, fontSize = font, color = MaterialTheme.colorScheme.onSurface, maxLines = 1) }
                    }
                    // Buckwheat-style toolbar immediately below the live result.
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Glyph(R.drawable.ic_clock, "Open history") { if (editingNote) finishNote(); onHistory() }
                        if (!editingNote) Box {
                            IconButton(onClick = { menu = true }) { Text("•••") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("Copy block") }, onClick = { menu = false; onCopy(block.asText()) })
                                DropdownMenuItem(text = { Text("Share block") }, onClick = { menu = false; onShare(block.asText()) })
                            }
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                            InlineNote(note = block.note, editing = editingNote,
                                onStart = { onNoteEdit(true) }, onChange = onNoteChange, onDone = { finishNote() })
                        }
                    }
                }
            }
            if (!editingNote && !imeVisible) {
                val rows = listOf(
                    listOf("AC", "ANS", "%", "÷"),
                    listOf("7", "8", "9", "×"),
                    listOf("4", "5", "6", "−"),
                    listOf("1", "2", "3", "+"),
                    listOf(".", "0", "⌫", "=")
                )
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().height(keyHeight).padding(horizontal = 8.dp)) {
                        row.forEach { k ->
                            val type = when (k) {
                                "=" -> KeyboardButtonType.PRIMARY
                                "AC" -> KeyboardButtonType.TERTIARY
                                "+", "−", "×", "÷", "%", "ANS" -> KeyboardButtonType.SECONDARY
                                else -> KeyboardButtonType.DEFAULT
                            }
                            KeyboardButton(
                                modifier = Modifier.weight(1f).padding(3.dp), type = type,
                                text = if (k == "ANS" || k == "⌫") null else k,
                                icon = when (k) {
                                    "ANS" -> painterResource(R.drawable.ic_answer)
                                    "⌫" -> painterResource(R.drawable.ic_backspace)
                                    else -> null
                                },
                                accessibilityLabel = when (k) { "AC" -> "All clear. Double tap to start a new calculation block"; "⌫" -> "Backspace"; "ANS" -> "Recall previous answer"; else -> null },
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onKey(k)
                                },
                                onLongClick = { if (k == "⌫") onKey("AC") },
                                onDoubleClick = if (k == "AC") ({
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onNew()
                                }) else null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryScreen(book: Notebook, onOpen: (String) -> Unit, onNew: () -> Unit, onCopy: (String) -> Unit, onShare: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var menu by remember { mutableStateOf<String?>(null) }
    var delete by remember { mutableStateOf<String?>(null) }
    val list = book.blocks.filter { it.hasContent || it.pinned }.filter { b -> (filter == "All" || filter == "Pinned" && b.pinned || filter == "Notes" && b.note.isNotBlank()) && (b.asText().contains(query, ignoreCase = true)) }.sortedWith(compareByDescending<Block> { it.pinned }.thenByDescending { it.updated })
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search notes or calculations") }, singleLine = true, shape = CircleShape, leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("All", "Notes", "Pinned").forEach { label -> FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) }) } }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (list.isEmpty()) item { Text(if (query.isBlank()) "No calculation blocks yet." else "No matching blocks.", modifier = Modifier.padding(16.dp)) }
            items(list, key = { it.id }) { b ->
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colorEditor, modifier = Modifier.fillMaxWidth().clickable { onOpen(b.id) }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(b.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Box { TextButton(onClick = { menu = b.id }) { Text("•••") }; DropdownMenu(menu == b.id, { menu = null }) {
                                DropdownMenuItem(text = { Text(if (b.pinned) "Unpin" else "Pin") }, onClick = { menu = null; book.pin(b.id) })
                                DropdownMenuItem(text = { Text("Copy") }, onClick = { menu = null; onCopy(b.asText()) })
                                DropdownMenuItem(text = { Text("Share") }, onClick = { menu = null; onShare(b.asText()) })
                                DropdownMenuItem(text = { Text("Delete block") }, onClick = { menu = null; delete = b.id })
                            } }
                        }
                        Text(b.result.ifBlank { Calculator.preview(b.draft) ?: "—" }, style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${b.lines.size} calculations · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(b.updated))}${if (b.pinned) " · Pinned" else ""}${if (b.draft.isNotBlank()) " · Draft" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("New calculation block") }
    }
    if (delete != null) AlertDialog(onDismissRequest = { delete = null }, title = { Text("Delete this block?") }, text = { Text("Its note and all calculations will be removed.") }, confirmButton = { TextButton(onClick = { delete?.let(book::delete); delete = null }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { delete = null }) { Text("Cancel") } })
}

// Adapted from Buckwheat editor/tagging/CustomTag.kt and CommentEditor.
// Same label icon, 250 ms fade/size morph, and inline Done action; no suggestions.
@OptIn(androidx.compose.animation.ExperimentalAnimationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun InlineNote(note: String, editing: Boolean, onStart: () -> Unit, onChange: (String) -> Unit, onDone: () -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    val requester = remember { FocusRequester() }
    Surface(shape = CircleShape, color = colorEditor, modifier = Modifier.clip(CircleShape)
        .then(if (editing) Modifier else Modifier.clickable(onClick = onStart))) {
        Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_label), contentDescription = if (editing) null else "Add or edit note", modifier = Modifier.width(20.dp).height(44.dp))
            AnimatedContent(targetState = editing, contentAlignment = Alignment.CenterEnd,
                transitionSpec = { (fadeIn(tween(250)) togetherWith fadeOut(tween(250))).using(SizeTransform(clip = false)) },
                label = "Buckwheat inline note") { open ->
                if (open) {
                    TextField(value = note, onValueChange = { if (it.length <= 300 || it.length < note.length) onChange(it) },
                        modifier = Modifier.fillMaxWidth().focusRequester(requester),
                        placeholder = { Text("Add note", maxLines = 1) },
                        trailingIcon = {
                            FilledIconButton(onClick = onDone, modifier = Modifier.padding(end = 4.dp),
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) {
                                Icon(painterResource(R.drawable.ic_apply), contentDescription = "Save note")
                            }
                        },
                        singleLine = true, textStyle = MaterialTheme.typography.bodyLarge, shape = RectangleShape,
                        colors = TextFieldDefaults.colors(focusedContainerColor = colorEditor, unfocusedContainerColor = colorEditor,
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onDone() }))
                    LaunchedEffect(Unit) { requester.requestFocus(); keyboard?.show() }
                } else {
                    Text(note.ifBlank { "Add note" }, modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 8.dp, end = 16.dp),
                        style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
