package com.yamraj.real.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yamraj.real.core.db.NoteEntity
import com.yamraj.real.core.db.YamrajDb
import com.yamraj.real.core.design.DockStyle
import com.yamraj.real.core.design.HapticsEngine
import com.yamraj.real.core.design.ThemeConfig
import com.yamraj.real.core.design.YamrajIcons
import com.yamraj.real.core.design.toComposeColor
import com.yamraj.real.core.design.yamrajSurfaceCard

@Composable
fun NotesScreen(
    config: ThemeConfig,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val db = remember { YamrajDb(context.applicationContext) }
    var search by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf(emptyList<NoteEntity>()) }
    var editing by remember { mutableStateOf<NoteEntity?>(null) }

    fun reload() {
        notes = db.getAllNotes(search)
    }

    LaunchedEffect(search) { reload() }

    val bottomClearance = if (config.dockStyle == DockStyle.FLOATING_GLASS) 116.dp
    else if (config.dockStyle == DockStyle.PINNED_BAR) 90.dp else 28.dp
    val accent = config.accentColor.toComposeColor()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = config.outerPaddingDp.dp)
            .padding(top = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Notes", style = MaterialTheme.typography.headlineMedium, color = config.textPrimary.toComposeColor())
                Text("${notes.size} offline notes • SQLite", style = MaterialTheme.typography.bodySmall, color = config.textMuted.toComposeColor())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Home", style = MaterialTheme.typography.labelMedium, color = config.textMuted.toComposeColor())
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.25f))
                        .border(1.dp, accent.copy(alpha = 0.6f), CircleShape)
                        .clickable {
                            if (config.motion.hapticsEnabled) HapticsEngine.click(context, config.motion.hapticStrength)
                            editing = NoteEntity(title = "", body = "", colorTag = config.accentColor)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(YamrajIcons.Plus, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New", style = MaterialTheme.typography.labelMedium, color = config.textPrimary.toComposeColor())
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .yamrajSurfaceCard(config, cornerRadiusDp = 14.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (search.isEmpty()) {
                Text("Search notes...", style = MaterialTheme.typography.bodyMedium, color = config.textMuted.toComposeColor())
            }
            BasicTextField(
                value = search,
                onValueChange = { search = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = config.textPrimary.toComposeColor()),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(12.dp))

        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .yamrajSurfaceCard(config)
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Koi note nahi hai. Upar '+ New' dabao!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = config.textMuted.toComposeColor()
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .yamrajSurfaceCard(config)
                            .clickable { editing = note }
                            .padding(config.cardPaddingDp.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(note.colorTag.toComposeColor())
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = (if (note.pinned) "📌 " else "") + note.title.ifBlank { "Untitled" },
                                style = MaterialTheme.typography.titleSmall,
                                color = config.textPrimary.toComposeColor(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (note.body.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = note.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = config.textMuted.toComposeColor(),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = YamrajIcons.Trash,
                            contentDescription = "Delete",
                            tint = config.textMuted.toComposeColor(),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable {
                                    db.deleteNote(note.id)
                                    reload()
                                }
                        )
                    }
                }
            }
        }
    }

    editing?.let { current ->
        var title by remember(current.id) { mutableStateOf(current.title) }
        var body by remember(current.id) { mutableStateOf(current.body) }
        var pinned by remember(current.id) { mutableStateOf(current.pinned) }

        Dialog(
            onDismissRequest = { editing = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .yamrajSurfaceCard(config, accentHighlight = true)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (current.id == 0L) "New Note" else "Edit Note",
                    style = MaterialTheme.typography.titleMedium,
                    color = config.textPrimary.toComposeColor(),
                    fontWeight = FontWeight.SemiBold
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(12.dp)
                ) {
                    if (title.isEmpty()) Text("Title", style = MaterialTheme.typography.bodyMedium, color = config.textMuted.toComposeColor())
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleSmall.copy(color = config.textPrimary.toComposeColor()),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(12.dp)
                ) {
                    if (body.isEmpty()) Text("Write here...", style = MaterialTheme.typography.bodyMedium, color = config.textMuted.toComposeColor())
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = config.textPrimary.toComposeColor()),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (pinned) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                            .clickable { pinned = !pinned }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(if (pinned) "Pinned" else "Pin", style = MaterialTheme.typography.labelMedium, color = if (pinned) accent else config.textMuted.toComposeColor())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Cancel",
                            style = MaterialTheme.typography.labelLarge,
                            color = config.textMuted.toComposeColor(),
                            modifier = Modifier
                                .clickable { editing = null }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(accent)
                                .clickable {
                                    if (title.isNotBlank() || body.isNotBlank()) {
                                        db.upsertNote(current.copy(title = title, body = body, pinned = pinned))
                                        reload()
                                        if (config.motion.hapticsEnabled) HapticsEngine.click(context, config.motion.hapticStrength)
                                    }
                                    editing = null
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text("Save", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
