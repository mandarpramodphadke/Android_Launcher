package com.ailauncher.presentation.privatespace

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.vault.PrivateFile
import com.ailauncher.domain.vault.PrivateFileKind
import com.ailauncher.domain.vault.PrivateFileRules
import com.ailauncher.domain.vault.PrivateFileSort
import com.ailauncher.domain.vault.PrivateFilesState
import com.ailauncher.domain.vault.PrivateImportProgress

/** PRIVATE_FILES: the encrypted photos, videos, audio and documents. */
@Composable
internal fun PrivateFilesTab(state: PrivateFilesState, importing: PrivateImportProgress?, actions: PrivateSpaceActions) {
    when (state) {
        PrivateFilesState.Loading -> EmptyNote("Opening your private files…")
        is PrivateFilesState.Broken -> Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) { Text(state.message, Modifier.padding(16.dp)) }
        is PrivateFilesState.Ready -> FileBrowser(state, importing, actions)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileBrowser(state: PrivateFilesState.Ready, importing: PrivateImportProgress?, actions: PrivateSpaceActions) {
    var kindName by rememberSaveable { mutableStateOf<String?>(null) }
    var sortName by rememberSaveable { mutableStateOf(PrivateFileSort.NEWEST.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val kind = PrivateFileKind.entries.firstOrNull { it.name == kindName }
    val sort = PrivateFileSort.entries.firstOrNull { it.name == sortName } ?: PrivateFileSort.NEWEST
    val counts = remember(state.files) { PrivateFileRules.counts(state.files) }
    val shown = remember(state.files, kind, query, sort) { PrivateFileRules.visible(state.files, kind, query, sort) }
    val selecting = selected.isNotEmpty()
    val selectedFiles = state.files.filter { it.id in selected }
    // Drop ids of files that were deleted or exported.
    if (selected.any { id -> state.files.none { it.id == id } }) selected = selected.filter { id -> state.files.any { it.id == id } }.toSet()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (selecting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 4.dp),
                ) {
                    IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Rounded.Close, "Clear selection") }
                    Text("${selected.size} selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { actions.onExportFiles(selectedFiles, false) }) { Icon(Icons.Rounded.FileDownload, "Save a copy to the phone") }
                    IconButton(onClick = { actions.onExportFiles(selectedFiles, true) }) { Icon(Icons.Rounded.Upload, "Move out to the phone") }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Delete") }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp)) {
                    Text(
                        when (state.files.size) {
                            0 -> "No files yet"
                            1 -> "1 file · ${PrivateFileRules.size(state.usedBytes)}"
                            else -> "${state.files.size} files · ${PrivateFileRules.size(state.usedBytes)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.files.isNotEmpty()) {
                        IconButton(onClick = {
                            searching = !searching
                            if (!searching) query = ""
                        }) { Icon(Icons.Rounded.Search, if (searching) "Close search" else "Search files") }
                        Box {
                            IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort: ${sort.label}") }
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                PrivateFileSort.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        trailingIcon = if (option == sort) ({ Icon(Icons.Rounded.CheckCircle, null) }) else null,
                                        onClick = {
                                            sortName = option.name
                                            sortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (searching && !selecting) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search by name") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (counts.size > 1) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "all") {
                        FilterChip(selected = kind == null, onClick = { kindName = null }, label = { Text("All ${state.files.size}") })
                    }
                    items(counts.entries.toList(), key = { it.key.name }) { (k, count) ->
                        FilterChip(selected = kind == k, onClick = { kindName = if (kind == k) null else k.name }, label = { Text("${k.label} $count") })
                    }
                }
            }
            importing?.let { progress ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Encrypting ${progress.done + 1} of ${progress.total}…", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = { progress.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }
            if (state.files.isEmpty()) {
                FilesIntro()
            } else if (shown.isEmpty()) {
                EmptyNote("No file matches.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(108.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(shown, key = { it.id }, contentType = { if (it.hasThumbnail) "thumb" else "file" }) { file ->
                        FileTile(
                            file = file,
                            selected = file.id in selected,
                            thumbnail = actions.thumbnail,
                            modifier = Modifier.combinedClickable(
                                role = Role.Button,
                                onClickLabel = if (selecting) "Select" else "Open",
                                onLongClickLabel = "Select",
                                onLongClick = { selected = selected + file.id },
                                onClick = {
                                    when {
                                        !selecting -> actions.onOpenFile(file, shown)
                                        file.id in selected -> selected = selected - file.id
                                        else -> selected = selected + file.id
                                    }
                                },
                            ),
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }, contentType = "note") {
                        Text(
                            "Encrypted on this phone only: they aren't in the gallery, backups or phone-to-phone transfers. Move them out before you reset the phone or uninstall AI Launcher.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(4.dp, 12.dp),
                        )
                    }
                }
            }
        }
        if (!selecting) {
            ExtendedFloatingActionButton(
                onClick = actions.onAddFiles,
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("Add files") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
    if (confirmDelete) {
        val count = selected.size
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (count == 1) "Delete this file?" else "Delete $count files?") },
            text = { Text("They are deleted for good: Private Space keeps no other copy.") },
            confirmButton = {
                TextButton(onClick = {
                    actions.onDeleteFiles(selected)
                    selected = emptySet()
                    confirmDelete = false
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun FilesIntro() {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Image, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(12.dp))
        Text("Keep photos, videos and documents private", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(8.dp))
        Text(
            "Files you add are encrypted and stored inside AI Launcher, out of the gallery and other apps. You can open them here, or move them back to the phone at any time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FileTile(
    file: PrivateFile,
    selected: Boolean,
    thumbnail: suspend (PrivateFile) -> android.graphics.Bitmap?,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, file.id, file.hasThumbnail) {
        value = if (file.hasThumbnail) thumbnail(file) else null
    }
    val description = buildString {
        append(file.name)
        append(", ")
        append(file.kind.label.lowercase().removeSuffix("s"))
        file.durationMs?.let { append(", ").append(PrivateFileRules.duration(it)) }
        append(", ").append(PrivateFileRules.size(file.size))
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = description
                this.selected = selected
            }
            .then(modifier),
    ) {
        Box {
            val image = bitmap
            if (image != null) {
                Image(image.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Icon(kindIcon(file.kind), null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(file.name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(PrivateFileRules.size(file.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (file.kind == PrivateFileKind.VIDEO && image != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(6.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
                ) {
                    Icon(Icons.Rounded.PlayCircle, null, Modifier.size(14.dp), tint = Color.White)
                    file.durationMs?.let {
                        Spacer(Modifier.width(2.dp))
                        Text(PrivateFileRules.duration(it), style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
            if (selected) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)))
                Icon(
                    Icons.Rounded.CheckCircle,
                    null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)).size(22.dp),
                )
            }
        }
    }
}

internal fun kindIcon(kind: PrivateFileKind): ImageVector = when (kind) {
    PrivateFileKind.PHOTO -> Icons.Rounded.Image
    PrivateFileKind.VIDEO -> Icons.Rounded.PlayCircle
    PrivateFileKind.AUDIO -> Icons.Rounded.AudioFile
    PrivateFileKind.DOCUMENT -> Icons.Rounded.Description
    PrivateFileKind.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
}
