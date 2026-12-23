package com.ailauncher.presentation.spaces

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ailauncher.domain.model.SpaceCandidate
import com.ailauncher.domain.model.SpaceEntry

/** What the phone-space sheet's buttons do. */
data class PhoneSpaceActions(
    val onTry: (SpaceEntry) -> Unit = {},
    val onUse: (SpaceEntry) -> Unit = {},
    val onOpenChosen: () -> Unit = {},
    val onForget: () -> Unit = {},
    val onOpenSecurity: () -> Unit = {},
)

/**
 * PHONE_SPACES (1.31): finds the screens that open the phone maker's private space (vivo's Private
 * space, for example), lets the user try them and keep the one that works.
 */
@Composable
fun PhoneSpaceSheet(onDismiss: () -> Unit, viewModel: PhoneSpaceViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var note by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(viewModel) { viewModel.scan() }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        PhoneSpaceContent(
            state = state,
            note = note,
            actions = PhoneSpaceActions(
                onTry = { entry ->
                    note = if (viewModel.tryOpen(entry)) {
                        "If that opened the space or its password screen, tap Use next to it."
                    } else {
                        "\"${entry.label}\" didn't open on this phone. Try another one."
                    }
                },
                onUse = { entry ->
                    viewModel.use(entry)
                    note = "Done. Your gesture and the AI Launcher folder now open \"${entry.label}\"."
                },
                onOpenChosen = {
                    if (!viewModel.openChosen(state.chosen)) note = "That screen didn't open. Choose another one below."
                },
                onForget = {
                    viewModel.forget()
                    note = null
                },
                onOpenSecurity = {
                    if (!viewModel.openSecuritySettings()) note = "This phone has no security settings page that other apps can open."
                },
            ),
        )
    }
}

/** The sheet's content, without the sheet (also for screenshots and the accessibility check). */
@Composable
fun PhoneSpaceContent(state: PhoneSpaceState, actions: PhoneSpaceActions, modifier: Modifier = Modifier, note: String? = null) {
    LazyColumn(
        modifier = modifier.navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = "title") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SwitchAccount, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(state.title, style = MaterialTheme.typography.titleLarge)
            }
        }
        item(key = "about") {
            Text(
                "This space belongs to your phone's own software. AI Launcher opens a screen that the phone lets other apps " +
                    "open, and the phone asks for its own password there.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
        }
        if (note != null) {
            item(key = "note") {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                ) {
                    Text(note, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                }
            }
        }
        state.chosen?.let { chosen ->
            item(key = "chosen") { ChosenCard(chosen, actions) }
        }
        item(key = "found") {
            Text(
                "Found on this phone",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
        }
        val candidates = state.candidates
        when {
            candidates == null -> item(key = "scanning") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 12.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Looking at this phone…", style = MaterialTheme.typography.bodyMedium)
                }
            }
            candidates.isEmpty() -> item(key = "none") {
                Text(
                    state.maker?.let { "${it.spaceName} doesn't let other apps open it directly on this phone. Open Security & privacy below, then choose Private space." }
                        ?: "Nothing on this phone lets other apps open a private space directly. If the phone has one, it is usually in Security or Privacy settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            else -> items(candidates, key = { it.entry.key }, contentType = { "screen" }) { candidate ->
                CandidateRow(candidate, state, chosen = candidate.entry.key == state.chosen?.key, actions = actions)
            }
        }
        item(key = "security") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button, onClickLabel = "Open", onClick = actions.onOpenSecurity),
            ) {
                Icon(Icons.Rounded.Security, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Open Security & privacy", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Android's security settings, where phones list their private space",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item(key = "tip") {
            Text(
                "Once you choose a screen, open it from the AI Launcher folder, or pick \"Phone's private space\" for a gesture in Settings ▸ Gestures.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun ChosenCard(chosen: SpaceEntry, actions: PhoneSpaceActions) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Opens from your gesture and the AI Launcher folder", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(chosen.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
            Text(chosen.shortName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = actions.onOpenChosen) { Text("Open now") }
                TextButton(onClick = actions.onForget) { Text("Remove") }
            }
        }
    }
}

@Composable
private fun CandidateRow(candidate: SpaceCandidate, state: PhoneSpaceState, chosen: Boolean, actions: PhoneSpaceActions) {
    val entry = candidate.entry
    val source = if (candidate.fromSpaceApp) state.maker?.spaceName ?: "Space app" else "Settings"
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(
                if (candidate.likely) "${entry.label} · likely" else entry.label,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                "$source · ${entry.shortName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = { actions.onTry(entry) }) { Text("Try") }
        if (chosen) {
            Text("In use", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 12.dp))
        } else {
            FilledTonalButton(onClick = { actions.onUse(entry) }) { Text("Use") }
        }
    }
}
