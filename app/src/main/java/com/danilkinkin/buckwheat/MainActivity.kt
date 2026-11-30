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
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danilkinkin.buckwheat.calculator.*
import com.danilkinkin.buckwheat.editor.tagging.Tag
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
    var noteDialog by rememberSaveable { mutableStateOf(false) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val block = book.active
    fun notify(message: String) { scope.launch { snack.showSnackbar(message) } }
    fun copy(text: String) {
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Calculation", text))
        notify("Copied")
    }
    fun share(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
        context.startActivity(Intent.createChooser(intent, "Share calculation"))
    }
    BackHandler(history) { history = false }
    Scaffold(containerColor = MaterialTheme.colorScheme.surface, contentWindowInsets = WindowInsets.safeDrawing, snackbarHost = { SnackbarHost(snack) }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (history) "History" else "CalcNote", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                Glyph(if (history) R.drawable.ic_arrow_back else R.drawable.ic_clock, if (history) "Back to calculator" else "Open history") { history = !history }
                Glyph(R.drawable.ic_settings, "Settings") { settings = true }
            }
            val targetHistory = history
            Box(Modifier.fillMaxWidth().height(30.dp).clip(CircleShape).clickable { history = !history }.pointerInput(targetHistory) {
                var distance = 0f
                detectVerticalDragGestures(onDragStart = { distance = 0f }, onDragEnd = { if (distance > 30f) history = true else if (distance < -30f) history = false }) { change, amount -> change.consume(); distance += amount }
            }, contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                    Text(if (history) "Swipe up for calculator" else "Swipe down for history", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AnimatedContent(targetState = history, modifier = Modifier.weight(1f), label = "Calculator history") { showingHistory ->
                if (showingHistory) HistoryScreen(book, onOpen = { book.open(it); history = false }, onNew = { book.newBlock(); history = false }, onCopy = ::copy, onShare = ::share)
                else CalculatorScreen(block, onNote = { noteDialog = true }, onKey = { book.key(it)?.let(::notify) }, onNew = { book.newBlock() }, onEdit = { book.edit(it) }, onRemove = { book.removeLine(it) }, onCopy = ::copy, onShare = ::share)
            }
        }
    }
    if (noteDialog) NoteDialog(block, book.blocks, onDismiss = { noteDialog = false }, onSave = { note, tags -> book.update { it.copy(note = note, tags = tags) }; noteDialog = false })
    if (settings) AlertDialog(onDismissRequest = { settings = false }, title = { Text("Appearance") }, text = {
        Column {
            listOf("System", "Light", "Dark").forEach { mode -> Row(Modifier.fillMaxWidth().clickable { book.settings(mode = mode) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(book.theme == mode, onClick = { book.settings(mode = mode) }); Text(mode) } }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Wallpaper colors", Modifier.weight(1f)); Switch(book.dynamic, onCheckedChange = { book.settings(wallpaper = it) }) }
            Text("Turn off wallpaper colors for the original Buckwheat orange palette.", style = MaterialTheme.typography.bodySmall)
        }
    }, confirmButton = { TextButton(onClick = { settings = false }) { Text("Done") } })
}

@Composable
private fun CalculatorScreen(block: Block, onNote: () -> Unit, onKey: (String) -> Unit, onNew: () -> Unit, onEdit: (Int) -> Unit, onRemove: (Int) -> Unit, onCopy: (String) -> Unit, onShare: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    var lineMenu by remember(block.id) { mutableStateOf(-1) }
    var menu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(block.id, block.lines.size) { if (block.lines.isNotEmpty()) listState.scrollToItem(block.lines.lastIndex) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxHeight < 550.dp
        val keyHeight = (maxHeight * if (compact) .09f else .105f).coerceIn(36.dp, 84.dp)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Surface(color = colorEditor, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(Modifier.padding(if (compact) 8.dp else 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = MaterialTheme.colorScheme.surface, shape = CircleShape, modifier = Modifier.weight(1f).clip(CircleShape).clickable(onClick = onNote)) {
                            Row(Modifier.height(44.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.ic_label), "Edit note", Modifier.size(20.dp)); Spacer(Modifier.width(8.dp))
                                Text(block.note.ifBlank { "Add a note" }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Box { TextButton(onClick = { menu = true }) { Text("•••") }; DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text("Copy block") }, onClick = { menu = false; onCopy(block.asText()) })
                            DropdownMenuItem(text = { Text("Share block") }, onClick = { menu = false; onShare(block.asText()) })
                        } }
                    }
                    if (block.tags.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) { block.tags.forEach { Tag("#$it", onClick = onNote) } }
                    LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (block.lines.isEmpty()) item { Text("Your calculations stay together here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)) }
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
                    val result = remember(block.draft) { Calculator.preview(block.draft) }
                    if (block.editIndex >= 0) Text("Editing calculation ${block.editIndex + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(block.draft.ifBlank { if (block.result.isEmpty()) " " else "Last result" }, modifier = Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    val display = result ?: if (block.draft.isNotBlank()) "…" else block.result.ifBlank { "0" }
                    val font = when { display.length > 24 -> 21.sp; display.length > 14 -> 30.sp; compact -> 36.sp; else -> 48.sp }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        SelectionContainer { Text(display, modifier = Modifier.horizontalScroll(rememberScrollState(), reverseScrolling = true), style = MaterialTheme.typography.displayLarge, fontSize = font, color = MaterialTheme.colorScheme.onSurface, maxLines = 1) }
                    }
                }
            }
            val rows = listOf(listOf("AC", "(", ")", "⌫"), listOf("7", "8", "9", "÷"), listOf("4", "5", "6", "×"), listOf("1", "2", "3", "−"), listOf("±", "0", ".", "+"), listOf("%", "ANS", "="))
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth().height(keyHeight)) {
                    row.forEach { k ->
                        val type = when (k) { "=" -> KeyboardButtonType.PRIMARY; "AC", "⌫" -> KeyboardButtonType.TERTIARY; "+", "−", "×", "÷", "(", ")", "%", "ANS", "±" -> KeyboardButtonType.SECONDARY; else -> KeyboardButtonType.DEFAULT }
                        // Original Buckwheat button, with 6dp gaps reduced slightly for six rows.
                        KeyboardButton(modifier = Modifier.weight(if (k == "=") 2f else 1f).padding(3.dp), type = type, text = k, onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onKey(k) }, onLongClick = { if (k == "⌫") onKey("AC") })
                    }
                }
            }
            FilledTonalButton(onClick = onNew, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("New calculation block") }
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search notes, tags or calculations") }, singleLine = true, shape = CircleShape, leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) })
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
                        if (b.tags.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) { b.tags.forEach { Tag("#$it") { query = it } } }
                    }
                }
            }
        }
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("New calculation block") }
    }
    if (delete != null) AlertDialog(onDismissRequest = { delete = null }, title = { Text("Delete this block?") }, text = { Text("Its note and all calculations will be removed.") }, confirmButton = { TextButton(onClick = { delete?.let(book::delete); delete = null }) { Text("Delete") } }, dismissButton = { TextButton(onClick = { delete = null }) { Text("Cancel") } })
}

@Composable
private fun NoteDialog(block: Block, blocks: List<Block>, onDismiss: () -> Unit, onSave: (String, List<String>) -> Unit) {
    var note by rememberSaveable(block.id) { mutableStateOf(block.note) }
    var tags by rememberSaveable(block.id) { mutableStateOf(block.tags.joinToString(", ")) }
    val suggestions = blocks.sortedByDescending { it.updated }.flatMap { it.tags }.distinct().take(8)
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Note & tags") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("This note belongs to the entire calculation block.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(note, { if (it.length <= 300) note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4)
            OutlinedTextField(tags, { if (it.length <= 300) tags = it }, label = { Text("Tags, separated by commas") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
            if (suggestions.isNotEmpty()) { Text("Recent tags", style = MaterialTheme.typography.labelMedium); Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) { suggestions.forEach { t -> Tag("#$t") { val current = tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }; if (t !in current) tags = (current + t).joinToString(", ") } } } }
        }
    }, confirmButton = { TextButton(onClick = { onSave(note.trim(), tags.split(',').map { it.trim().trimStart('#') }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.take(12)) }) { Text("Save") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
