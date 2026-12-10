package com.ailauncher.presentation.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MemoryCategory
import com.ailauncher.domain.model.MemoryImportance
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** AI_CORE: when a memory is forgotten by itself. */
internal enum class MemoryExpiry(val label: String) {
    KEEP("Keep"),
    NEVER("Never"),
    TODAY("End of today"),
    TOMORROW("End of tomorrow"),
    WEEK("In a week"),
    MONTH("In a month"),
    ;

    /** The new expiry time, or [current] for [KEEP]. */
    fun resolve(current: Long?, today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long? {
        fun endOf(day: LocalDate) = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return when (this) {
            KEEP -> current
            NEVER -> null
            TODAY -> endOf(today)
            TOMORROW -> endOf(today.plusDays(1))
            WEEK -> endOf(today.plusDays(7))
            MONTH -> endOf(today.plusMonths(1))
        }
    }
}

/** "Work · Always · until Tue 24 Nov": what the Saved memories list shows under each memory. */
internal fun memoryDetails(memory: Memory, now: Long = System.currentTimeMillis(), withImportance: Boolean = true): String = buildList {
    add(memory.category.label)
    if (withImportance && memory.importance != MemoryImportance.NORMAL) add(memory.importance.label)
    memory.expiresAt?.let { at ->
        add(if (at <= now) "expired" else "until " + DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())))
    }
}.joinToString(" · ")

/**
 * DAILY_ASSISTANT: why the memory is there and what it does — "Saved Tue 1 Dec · edited Wed 2 Dec
 * · Used when it's relevant".
 */
internal fun memoryProvenance(memory: Memory): String = buildList {
    fun day(millis: Long) = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
    add("Saved " + day(memory.createdAt))
    if (memory.updatedAt - memory.createdAt > EDITED_AFTER_MILLIS) add("edited " + day(memory.updatedAt))
    add(memory.importance.description)
}.joinToString(" · ")

/** A memory changed later than this after it was saved counts as edited. */
private const val EDITED_AFTER_MILLIS = 60_000L

/** Edits one memory: its words, what it is about, how often the assistant gets it, and when it expires. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MemoryEditDialog(memory: Memory, onSave: (Memory) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(memory.text) }
    var category by remember { mutableStateOf(memory.category) }
    var importance by remember { mutableStateOf(memory.importance) }
    var expiry by remember { mutableStateOf(MemoryExpiry.KEEP) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit memory") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(Memory.MAX_LENGTH) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Remember") },
                    supportingText = { Text("${text.length} / ${Memory.MAX_LENGTH}") },
                )
                Label("About")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                    }
                }
                Label("Give it to the assistant")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryImportance.entries.forEach { i ->
                        FilterChip(selected = importance == i, onClick = { importance = i }, label = { Text(i.label) })
                    }
                }
                Text(importance.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Label("Forget it")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryExpiry.entries.filter { it != MemoryExpiry.KEEP || memory.expiresAt != null }.forEach { e ->
                        val label = if (e == MemoryExpiry.KEEP) memoryDetails(memory.copy(category = MemoryCategory.NOTE, importance = MemoryImportance.NORMAL)).substringAfter(" · ") else e.label
                        FilterChip(
                            selected = expiry == e || (e == MemoryExpiry.NEVER && expiry == MemoryExpiry.KEEP && memory.expiresAt == null),
                            onClick = { expiry = e },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank(),
                onClick = {
                    onSave(
                        memory.copy(
                            text = text.trim(),
                            category = category,
                            importance = importance,
                            expiresAt = expiry.resolve(memory.expiresAt),
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 6.dp))
}
