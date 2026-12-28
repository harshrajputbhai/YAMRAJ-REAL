package com.yamraj.real.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamraj.real.core.db.NoteRecord
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.HapticKind
import com.yamraj.real.core.design.LocalYamrajConfig
import com.yamraj.real.core.design.LocalYamrajController
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.yamrajSurface
import com.yamraj.real.ui.components.YamrajChip
import com.yamraj.real.ui.components.YamrajPrimaryButton
import com.yamraj.real.ui.components.YamrajSectionCard
import com.yamraj.real.ui.components.YamrajTopBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NOTE_TAGS = listOf("General", "Systems", "Idea", "Work", "Study")
private val NOTE_COLORS = listOf(
    0xFF22C55E.toInt(),
    0xFF2563EB.toInt(),
    0xFF38BDF8.toInt(),
    0xFFA855F7.toInt(),
    0xFFF59E0B.toInt(),
    0xFFEF4444.toInt()
)

@Composable
fun NotesScreen(
    db: YamrajDb,
    onBack: () -> Unit,
    onCountChanged: (Int) -> Unit
) {
    val config = LocalYamrajConfig.current
    val ctrl = LocalYamrajController.current
    val scope = rememberCoroutineScope()

    var notes by remember { mutableStateOf<List<NoteRecord>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteRecord?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<NoteRecord?>(null) }

    suspend fun reload() {
        val loaded = withContext(Dispatchers.IO) { db.getAllNotes(searchQuery) }
        val total = withContext(Dispatchers.IO) { db.countNotes() }
        notes = loaded
        onCountChanged(total)
    }

    LaunchedEffect(searchQuery) {
        reload()
    }

    val dateFmt = remember { SimpleDateFormat("dd MMM • HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .padding(bottom = 100.dp)
    ) {
        YamrajTopBar(
            title = "Notes",
            subtitle = "${notes.size} offline SQLite note${if (notes.size == 1) "" else "s"}",
            onBack = onBack,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(config.accentColor), CircleShape)
                        .clickable {
                            ctrl.haptic(HapticKind.CLICK)
                            editingNote = null
                            showEditor = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = YamrajIcons.Plus,
                        contentDescription = "New Note",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search notes or tags...", color = Color(config.textMuted)) },
            leadingIcon = { Icon(YamrajIcons.Search, null, tint = Color(config.textSecondary), modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        YamrajIcons.Close,
                        contentDescription = "Clear",
                        tint = Color(config.textSecondary),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { searchQuery = "" }
                    )
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(config.buttonRadiusDp.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(config.accentColor),
                unfocusedBorderColor = Color(config.borderColor),
                focusedTextColor = Color(config.textPrimary),
                unfocusedTextColor = Color(config.textPrimary),
                focusedContainerColor = Color(config.surfaceColor),
                unfocusedContainerColor = Color(config.surfaceColor)
            )
        )

        Spacer(Modifier.height(12.dp))

        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(YamrajIcons.Notes, null, tint = Color(config.textMuted), modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (searchQuery.isBlank()) "No notes saved yet" else "No matching notes",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(config.textPrimary)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap + to create an offline SQLite note.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(config.textSecondary)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    val tagColor = Color(note.colorArgb)
                    YamrajSectionCard(
                        padding = 14.dp,
                        accentHighlight = note.isPinned,
                        modifier = Modifier.clickable {
                            ctrl.haptic(HapticKind.TICK)
                            editingNote = note
                            showEditor = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .background(tagColor, CircleShape)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(config.textPrimary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    imageVector = YamrajIcons.Pin,
                                    contentDescription = "Pin",
                                    tint = if (note.isPinned) Color(config.accentColor) else Color(config.textMuted),
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clickable {
                                            ctrl.haptic(HapticKind.CLICK)
                                            scope.launch {
                                                withContext(Dispatchers.IO) {
                                                    db.toggleNotePin(note.id, !note.isPinned)
                                                }
                                                reload()
                                            }
                                        }
                                )
                                Icon(
                                    imageVector = YamrajIcons.Trash,
                                    contentDescription = "Delete",
                                    tint = Color(config.textMuted),
                                    modifier = Modifier
                                        .size(19.dp)
                                        .clickable {
                                            ctrl.haptic(HapticKind.WARNING)
                                            deleteCandidate = note
                                        }
                                )
                            }
                        }
                        if (note.body.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = note.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(config.textSecondary),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = note.tag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = tagColor
                            )
                            Text(
                                text = dateFmt.format(Date(note.updatedAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(config.textMuted)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        NoteEditorDialog(
            initial = editingNote,
            onDismiss = { showEditor = false },
            onSave = { id, title, body, tag, color, pinned ->
                showEditor = false
                scope.launch {
                    withContext(Dispatchers.IO) {
                        db.upsertNote(id, title, body, tag, color, pinned)
                    }
                    ctrl.haptic(HapticKind.SUCCESS)
                    ctrl.notifyToast(if (id == null) "Note saved" else "Note updated")
                    reload()
                }
            }
        )
    }

    val pendingDelete = deleteCandidate
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = Color(config.surfaceElevated),
            title = { Text("Delete note?", color = Color(config.textPrimary)) },
            text = { Text("\"${pendingDelete.title}\" will be permanently removed from local SQLite.", color = Color(config.textSecondary)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteCandidate = null
                    scope.launch {
                        withContext(Dispatchers.IO) { db.deleteNote(pendingDelete.id) }
                        ctrl.notifyToast("Note deleted")
                        reload()
                    }
                }) { Text("Delete", color = Color(config.dangerColor)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel", color = Color(config.textSecondary))
                }
            }
        )
    }
}

@Composable
private fun NoteEditorDialog(
    initial: NoteRecord?,
    onDismiss: () -> Unit,
    onSave: (Long?, String, String, String, Int, Boolean) -> Unit
) {
    val config = LocalYamrajConfig.current
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var tag by remember { mutableStateOf(initial?.tag ?: "General") }
    var colorArgb by remember { mutableIntStateOf(initial?.colorArgb ?: NOTE_COLORS.first()) }
    var pinned by remember { mutableStateOf(initial?.isPinned ?: false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .imePadding()
                .yamrajSurface(config, shape = RoundedCornerShape(24.dp), elevated = true)
                .padding(18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (initial == null) "New Note" else "Edit Note",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(config.textPrimary)
                )
                YamrajChip(
                    label = if (pinned) "Pinned" else "Pin",
                    selected = pinned,
                    leadingIcon = YamrajIcons.Pin,
                    onClick = { pinned = !pinned }
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(120) },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(config.accentColor),
                    unfocusedBorderColor = Color(config.borderColor),
                    focusedTextColor = Color(config.textPrimary),
                    unfocusedTextColor = Color(config.textPrimary)
                )
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text("Write note...") },
                minLines = 5,
                maxLines = 10,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(config.accentColor),
                    unfocusedBorderColor = Color(config.borderColor),
                    focusedTextColor = Color(config.textPrimary),
                    unfocusedTextColor = Color(config.textPrimary)
                )
            )
            Spacer(Modifier.height(12.dp))
            Text("Tag", style = MaterialTheme.typography.labelLarge, color = Color(config.textSecondary))
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NOTE_TAGS.forEach { t ->
                    YamrajChip(label = t, selected = tag == t, onClick = { tag = t })
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NOTE_COLORS.forEach { col ->
                    val sel = col == colorArgb
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(col), CircleShape)
                            .border(
                                BorderStroke(if (sel) 2.5.dp else 1.dp, if (sel) Color.White else Color.Transparent),
                                CircleShape
                            )
                            .clickable { colorArgb = col }
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                YamrajPrimaryButton("Cancel", onDismiss, outlined = true, modifier = Modifier.weight(1f))
                YamrajPrimaryButton(
                    text = "Save",
                    icon = YamrajIcons.Save,
                    onClick = { onSave(initial?.id, title, body, tag, colorArgb, pinned) },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}
