package com.ailauncher.presentation.system

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ailauncher.domain.system.ReportFormat

/**
 * SYSTEM_DASHBOARD: what the diagnostic report contains, and its format. "Save" opens Android's
 * file picker; the report is written only to the file the user creates there.
 */
@Composable
internal fun DiagnosticReportDialog(onSave: (ReportFormat) -> Unit, onDismiss: () -> Unit) {
    var format by rememberSaveable { mutableStateOf(ReportFormat.TEXT) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Summarize, null) },
        title = { Text("Diagnostic report") },
        text = {
            Column {
                Text(
                    "Everything on this page (device, Android version, battery, memory, storage, processor, display, network and " +
                        "sensors) in one file, for a repair shop or a support forum.\n\n" +
                        "It has no account, phone number, serial number, apps, files, messages or location, and it is saved only " +
                        "where you choose. Nothing is uploaded.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Column(Modifier.selectableGroup().padding(top = 8.dp)) {
                    ReportFormat.entries.forEach { option ->
                        Row(
                            Modifier.fillMaxWidth().selectable(selected = option == format, role = Role.RadioButton, onClick = { format = option }).padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = option == format, onClick = null)
                            Text(option.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(format) }) { Text("Save…") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
