package com.ailauncher.presentation.model

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.ai.CheckResult
import com.ailauncher.domain.ai.CompatibilityCheck
import com.ailauncher.domain.ai.ModelImportCheck

/**
 * CUSTOM_MODELS (1.37): what a picked `.gguf` file is and how well it suits this phone, before
 * it is copied. Import stays possible after warnings ("Import anyway"), not for files that can't
 * chat on their own or don't fit in storage.
 */
@Composable
fun ModelImportDialog(preview: ImportPreview, onImport: () -> Unit, onDismiss: () -> Unit) {
    when (preview) {
        ImportPreview.Reading -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Checking the model…") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Reading what the file says about itself. Nothing is copied yet.", style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
        is ImportPreview.Failed -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Can't import this file") },
            text = { Text(preview.message, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
        is ImportPreview.Ready -> ReadyDialog(preview.check, onImport, onDismiss)
    }
}

@Composable
private fun ReadyDialog(check: ModelImportCheck, onImport: () -> Unit, onDismiss: () -> Unit) {
    val warned = check.checks.any { it.result != CheckResult.OK }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(check.title) },
        text = { ModelImportCheckContent(check, Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) },
        confirmButton = {
            if (check.canImport) TextButton(onClick = onImport) { Text(if (warned) "Import anyway" else "Import") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (check.canImport) "Cancel" else "Close") } },
    )
}

/** The dialog's body: the file's facts, each check, and what importing does. */
@Composable
fun ModelImportCheckContent(check: ModelImportCheck, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Large text: each label above its value, so neither breaks inside a word.
        val stacked = LocalDensity.current.fontScale > 1.3f
        Column(verticalArrangement = Arrangement.spacedBy(if (stacked) 6.dp else 2.dp)) {
            check.facts.forEach { (label, value) ->
                if (stacked) {
                    Column {
                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Row {
                        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(112.dp))
                        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        check.checks.forEach { CheckRow(it) }
        Text(
            if (check.canImport) {
                "The file is copied into the launcher; the original stays where it is. You can switch back to a built-in model at any time."
            } else {
                "This file can't be used as the assistant."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CheckRow(check: CompatibilityCheck) {
    val (icon, tint, result) = when (check.result) {
        CheckResult.OK -> Triple(Icons.Rounded.CheckCircle, MaterialTheme.colorScheme.primary, "OK")
        CheckResult.WARNING -> Triple(Icons.Rounded.Warning, MaterialTheme.colorScheme.tertiary, "Warning")
        CheckResult.PROBLEM -> Triple(Icons.Rounded.Block, MaterialTheme.colorScheme.error, "Problem")
    }
    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "$result: ${check.name}. ${check.detail}" }, verticalAlignment = Alignment.Top) {
        Icon(icon, null, Modifier.padding(top = 1.dp).size(18.dp), tint = tint)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(check.name, style = MaterialTheme.typography.labelLarge)
            Text(check.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
