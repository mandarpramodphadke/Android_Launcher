package com.ailauncher.presentation.privatespace

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.CloneRules
import com.ailauncher.domain.model.CloneSpaceInfo
import com.ailauncher.domain.model.OtherProfile
import com.ailauncher.domain.model.ProfileApp
import com.ailauncher.domain.model.WorkAppRules
import com.ailauncher.presentation.components.AppIcon
import com.ailauncher.presentation.components.AppListItem

/** APP_CLONES: the clone space (or how to make one) and any other profile's apps. */
@Composable
internal fun ClonesTab(info: CloneSpaceInfo, actions: PrivateSpaceActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val space = info.space
        when {
            !info.checked -> item(contentType = "note") { EmptyNote("Looking for profiles…") }
            space != null -> {
                item(key = "space", contentType = "space") { SpaceCard(space, actions) }
                item(key = "tip", contentType = "note") {
                    Text(
                        "Each clone has its own data, so you can sign in with a second account. Clones show a briefcase badge, and their notifications too. Android may call this a work profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            info.canCreate -> item(key = "intro", contentType = "intro") { IntroCard(actions) }
            info.block != null -> item(key = "block", contentType = "note") { NoteCard(info.block.message) }
        }
        items(info.others, key = { "profile-${it.serial}" }, contentType = { "profile" }) { profile ->
            ProfileCard(profile, actions)
        }
    }
}

@Composable
private fun IntroCard(actions: PrivateSpaceActions) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ContentCopy, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text("Clone apps", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            Text(
                "Run a second copy of an app, such as WhatsApp or Instagram, with another account. AI Launcher keeps the copies in a clone space: a separate profile that Android sets up for it.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Setting it up takes about a minute and shows Android's own work-profile screens. Nothing leaves the phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = actions.onCreateSpace, modifier = Modifier.padding(top = 4.dp)) { Text("Set up clone space") }
        }
    }
}

@Composable
private fun NoteCard(text: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun SpaceCard(space: OtherProfile, actions: PrivateSpaceActions) {
    var menu by remember { mutableStateOf(false) }
    val apps = CloneRules.shown(space, BuildConfig.APPLICATION_ID)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Clone space", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(
                        when {
                            space.paused -> "Paused: clones can't run or notify you"
                            apps.isEmpty() -> "No clones yet"
                            apps.size == 1 -> "1 clone"
                            else -> "${apps.size} clones"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = !space.paused,
                    onCheckedChange = { on -> actions.onPause(space, !on) },
                    modifier = Modifier.semantics { contentDescription = "Clones on" },
                )
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More clone space options") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Give it its own lock") }, onClick = {
                            menu = false
                            actions.onSetLock()
                        })
                        DropdownMenuItem(text = { Text("Delete clone space", color = MaterialTheme.colorScheme.error) }, onClick = {
                            menu = false
                            actions.onDeleteSpace()
                        })
                    }
                }
            }
            if (apps.isNotEmpty()) {
                Spacer(Modifier.size(8.dp))
                ProfileAppGrid(apps, actions, removable = true)
            }
            FilledTonalButton(onClick = actions.onAddClone, modifier = Modifier.padding(top = 12.dp)) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Clone an app")
            }
        }
    }
}

@Composable
private fun ProfileCard(profile: OtherProfile, actions: PrivateSpaceActions) {
    val apps = CloneRules.shown(profile, BuildConfig.APPLICATION_ID)
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(profile.kind.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(
                        if (profile.paused) "Paused" else "${apps.size} app${if (apps.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = !profile.paused,
                    onCheckedChange = { on -> actions.onPause(profile, !on) },
                    modifier = Modifier.semantics { contentDescription = "${profile.kind.title} on" },
                )
            }
            if (BuildConfig.WORK_APPS && WorkAppRules.isWork(profile)) {
                Text(
                    "These apps are also in the app drawer, under Work.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (apps.isNotEmpty()) {
                Spacer(Modifier.size(8.dp))
                ProfileAppGrid(apps, actions, removable = false)
            }
        }
    }
}

@Composable
private fun ProfileAppGrid(apps: List<ProfileApp>, actions: PrivateSpaceActions, removable: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        apps.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { app -> ProfileAppTile(app, actions, removable, Modifier.weight(1f)) }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileAppTile(app: ProfileApp, actions: PrivateSpaceActions, removable: Boolean, modifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val icon by produceState<android.graphics.Bitmap?>(null, app.key) { value = actions.cloneIcon(app) }
    Box(modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .onGloballyPositioned { bounds = it.boundsInRoot() }
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = "Open",
                    onLongClickLabel = "More options",
                    onLongClick = { menu = true },
                    onClick = { actions.onOpenClone(app, bounds) },
                )
                .padding(4.dp),
        ) {
            val bitmap = icon
            if (bitmap != null) {
                Image(bitmap.asImageBitmap(), null, Modifier.size(48.dp))
            } else {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(48.dp)) {
                    Box(contentAlignment = Alignment.Center) { Text(app.label.take(1).uppercase(), style = MaterialTheme.typography.titleMedium) }
                }
            }
            Text(app.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("App info") }, onClick = {
                menu = false
                actions.onCloneInfo(app)
            })
            if (removable) {
                DropdownMenuItem(text = { Text("Remove clone") }, onClick = {
                    menu = false
                    actions.onRemoveClone(app)
                })
            }
        }
    }
}

/** Explains what setting up the clone space does before Android's screens open. */
@Composable
internal fun CloneSetupDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set up the clone space?") },
        text = {
            Text(
                "Android will make a separate profile for clones, the same kind it uses for work apps, with AI Launcher looking after it. " +
                    "You'll see Android's own setup screens, which say \"work profile\".\n\n" +
                    "Your apps, photos and accounts stay as they are. You can delete the clone space, and every clone in it, at any time.",
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Continue") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Picks an app of the main profile to clone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClonePickerSheet(apps: List<AppInfo>, onPick: (AppInfo) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp)) {
            Text("Clone an app", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(
                "Android asks you to confirm each one. Apps that came with the phone switch on in the clone space without a copy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text("Search apps") },
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp).padding(top = 8.dp)) {
                if (shown.isEmpty()) item { EmptyNote(if (apps.isEmpty()) "Every app is cloned already." else "No app matches.") }
                items(shown, key = { it.componentKey }, contentType = { "app" }) { app ->
                    AppListItem(
                        headlineContent = { Text(app.label) },
                        leadingContent = { AppIcon(app, 40.dp) },
                        onClick = { onPick(app) },
                    )
                }
            }
        }
    }
}
