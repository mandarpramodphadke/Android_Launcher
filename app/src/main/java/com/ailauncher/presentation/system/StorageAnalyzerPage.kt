package com.ailauncher.presentation.system

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.model.DuplicateGroup
import com.ailauncher.domain.model.DuplicateScan
import com.ailauncher.domain.model.FileAccessLevel
import com.ailauncher.domain.model.FileEntry
import com.ailauncher.domain.model.StorageCategory
import com.ailauncher.domain.system.SystemFormat
import com.ailauncher.domain.util.bestEffort
import java.util.Locale

/** SYSTEM_DASHBOARD: where storage goes, the biggest and oldest files, and exact copies. */
@Composable
internal fun StorageAnalyzerPage(system: SystemInfoUiState, padding: PaddingValues, viewModel: StorageAnalyzerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Fresh totals each time the page opens; a duplicate scan stops when the page closes.
    LaunchedEffect(viewModel) { viewModel.refresh() }
    DisposableEffect(viewModel) { onDispose { viewModel.stopRunningScan() } }
    // Android shows its own dialog listing the files; nothing is deleted unless the user agrees there.
    val delete = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { viewModel.afterDelete() }
    val askToDelete: ((List<FileEntry>) -> Unit)? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        { files ->
            bestEffort {
                val request = MediaStore.createDeleteRequest(context.contentResolver, files.map { it.uri.toUri() })
                delete.launch(IntentSenderRequest.Builder(request.intentSender).build())
            }
        }
    } else {
        null
    }
    StorageAnalyzerContent(
        state = state,
        system = system,
        padding = padding,
        onOpen = { open(context, it) },
        onDelete = askToDelete,
        onFindDuplicates = viewModel::findDuplicates,
        onStopScan = viewModel::stopDuplicateScan,
    )
}

/** Stateless, for the screenshot test. */
@Composable
internal fun StorageAnalyzerContent(
    state: StorageAnalyzerUiState,
    system: SystemInfoUiState,
    padding: PaddingValues,
    onOpen: (FileEntry) -> Unit,
    onDelete: ((List<FileEntry>) -> Unit)?,
    onFindDuplicates: () -> Unit,
    onStopScan: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        system.live?.storage?.takeIf { it.isNotEmpty() }?.let { volumes ->
            item(key = "volumes") {
                DashCard("Space") {
                    volumes.forEach { v ->
                        Text(v.name, style = MaterialTheme.typography.labelLarge)
                        LinearProgressIndicator(
                            progress = { v.usedFraction },
                            modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 4.dp),
                            drawStopIndicator = {},
                            gapSize = 0.dp,
                        )
                        Footnote(
                            "${SystemFormat.bytes(v.usedBytes)} used · ${SystemFormat.bytes(v.freeBytes)} free of ${SystemFormat.bytes(v.capacityBytes ?: v.totalBytes)}",
                            Modifier.padding(top = 4.dp, bottom = 8.dp),
                        )
                    }
                    Footnote("Apps, their data and Android itself fill the rest; only your files are broken down below.")
                }
            }
        }
        item(key = "breakdown") { BreakdownCard(state) }
        if (state.largest.isNotEmpty()) {
            item(key = "largest") { FileListCard("Largest files", state.largest, onOpen, onDelete) }
        }
        if (state.old.isNotEmpty()) {
            item(key = "old") { FileListCard("Not changed for a year", state.old, onOpen, onDelete) }
        }
        item(key = "duplicates") { DuplicatesCard(state.duplicates, onFindDuplicates, onStopScan, onOpen, onDelete) }
        item(key = "footer") {
            Footnote(
                if (onDelete != null) {
                    "Nothing is deleted without Android asking you first. Everything here is read on this phone only."
                } else {
                    "Deleting from here needs Android 11 or later; open a file to delete it in its app. Everything is read on this phone only."
                },
            )
        }
    }
}

@Composable
private fun BreakdownCard(state: StorageAnalyzerUiState) {
    DashCard("Your files") {
        val breakdown = state.breakdown
        when {
            state.loading && breakdown == null -> Footnote("Counting files…")
            state.access == FileAccessLevel.NONE -> Footnote("Allow photos, videos and audio (or all files) in Settings ▸ AI tools & permissions to see where your storage goes.")
            breakdown == null || breakdown.categories.isEmpty() -> Footnote("No files found.")
            else -> {
                BigValue(SystemFormat.bytes(breakdown.totalBytes), "in ${count(breakdown.totalFiles)} files")
                Spacer(Modifier.height(10.dp))
                StackedBar(breakdown.categories.map { it.bytes.toFloat() to categoryColor(it.category) })
                Spacer(Modifier.height(8.dp))
                breakdown.categories.forEach { usage ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(categoryColor(usage.category), CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Text(usage.category.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text("${SystemFormat.bytes(usage.bytes)} · ${count(usage.files)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (breakdown.downloadsFiles > 0) InfoRow("In Downloads", "${SystemFormat.bytes(breakdown.downloadsBytes)} · ${count(breakdown.downloadsFiles)} files")
                if (state.access == FileAccessLevel.MEDIA_ONLY) {
                    Footnote("Only photos, videos and audio are counted. Allow all files access to include documents, archives and the rest.", Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun categoryColor(category: StorageCategory): Color {
    val scheme = MaterialTheme.colorScheme
    return when (category) {
        StorageCategory.IMAGES -> scheme.primary
        StorageCategory.VIDEOS -> scheme.tertiary
        StorageCategory.AUDIO -> scheme.secondary
        StorageCategory.DOCUMENTS -> scheme.primary.copy(alpha = 0.55f)
        StorageCategory.ARCHIVES -> scheme.tertiary.copy(alpha = 0.55f)
        StorageCategory.APPS -> scheme.error.copy(alpha = 0.7f)
        StorageCategory.OTHER -> scheme.outline
    }
}

@Composable
private fun FileListCard(title: String, files: List<FileEntry>, onOpen: (FileEntry) -> Unit, onDelete: ((List<FileEntry>) -> Unit)?) {
    DashCard(title) { files.forEach { FileRow(it, onOpen, onDelete) } }
}

@Composable
private fun FileRow(file: FileEntry, onOpen: (FileEntry) -> Unit, onDelete: ((List<FileEntry>) -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(file.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(SystemFormat.bytes(file.sizeBytes), file.relativePath?.trimEnd('/')).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = { onOpen(file) }) { Text("Open") }
        if (onDelete != null) TextButton(onClick = { onDelete(listOf(file)) }) { Text("Delete") }
    }
}

@Composable
private fun DuplicatesCard(
    scan: DuplicateScan?,
    onFind: () -> Unit,
    onStop: () -> Unit,
    onOpen: (FileEntry) -> Unit,
    onDelete: ((List<FileEntry>) -> Unit)?,
) {
    DashCard("Duplicate files") {
        when (scan) {
            null -> {
                Footnote("Finds exact copies of files over 1 MB: files of the same size are read and compared on this phone.")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onFind) { Text("Find duplicates") }
            }
            is DuplicateScan.Checking -> {
                LinearProgressIndicator(
                    progress = { if (scan.total > 0) scan.done.toFloat() / scan.total else 0f },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    drawStopIndicator = {},
                    gapSize = 0.dp,
                )
                Footnote("Comparing ${scan.done} of ${scan.total} files…", Modifier.padding(top = 6.dp))
                TextButton(onClick = onStop) { Text("Stop") }
            }
            is DuplicateScan.Done -> {
                if (scan.groups.isEmpty()) {
                    Footnote("No copies found among ${scan.checked} files that share a size.")
                } else {
                    val wasted = scan.groups.sumOf { it.wastedBytes }
                    BigValue(SystemFormat.bytes(wasted), "in extra copies · ${scan.groups.size} files with copies")
                    Spacer(Modifier.height(8.dp))
                    scan.groups.take(15).forEach { group -> DuplicateRow(group, onOpen, onDelete) }
                }
                if (scan.skippedLarge > 0) Footnote("${scan.skippedLarge} files over 2 GB were not compared.", Modifier.padding(top = 4.dp))
                if (scan.access == FileAccessLevel.MEDIA_ONLY) Footnote("Only photos, videos and audio were checked.", Modifier.padding(top = 4.dp))
                OutlinedButton(onClick = onFind, modifier = Modifier.padding(top = 8.dp)) { Text("Check again") }
            }
        }
    }
}

@Composable
private fun DuplicateRow(group: DuplicateGroup, onOpen: (FileEntry) -> Unit, onDelete: ((List<FileEntry>) -> Unit)?) {
    val keep = group.files.first()
    val extra = group.files.drop(1)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text("${group.files.size} copies of ${keep.name}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "${SystemFormat.bytes(group.sizeBytes)} each · " + group.files.mapNotNull { it.relativePath?.trimEnd('/') }.distinct().joinToString(", "),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row {
            TextButton(onClick = { onOpen(keep) }) { Text("Open") }
            // The oldest copy is kept; Android lists the others before deleting them.
            if (onDelete != null) TextButton(onClick = { onDelete(extra) }) { Text(if (extra.size == 1) "Delete the copy" else "Delete ${extra.size} copies") }
        }
    }
}

private fun count(n: Int): String = String.format(Locale.getDefault(), "%,d", n)

private fun open(context: Context, file: FileEntry) {
    val view = Intent(Intent.ACTION_VIEW)
        .setDataAndType(file.uri.toUri(), file.mimeType ?: "*/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    bestEffort { context.startActivity(view) }
}
