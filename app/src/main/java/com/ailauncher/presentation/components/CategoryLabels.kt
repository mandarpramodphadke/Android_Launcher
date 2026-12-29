package com.ailauncher.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ailauncher.BuildConfig
import com.ailauncher.domain.model.AppInfo
import com.ailauncher.domain.model.DetailedCategory
import java.util.Locale

/**
 * DETAILED_CATEGORIES: the detailed category shown for [this] app. An app sorted before 1.35 shows
 * its broad category's usual detailed one until the next sorting pass; null without the flag.
 */
val AppInfo.shownDetailed: DetailedCategory?
    get() = if (BuildConfig.DETAILED_CATEGORIES) detailed ?: category?.let(DetailedCategory::forGroup) else null

/** The category name to show for [this] app: the detailed one with the flag, else the broad one. */
val AppInfo.categoryName: String?
    get() = shownDetailed?.displayName ?: category?.displayName

/** DETAILED_CATEGORIES: picks one of the detailed categories, with a filter for the long list. */
@Composable
fun DetailedCategoryPickerDialog(current: DetailedCategory?, onDismiss: () -> Unit, onPick: (DetailedCategory) -> Unit) {
    val filter = rememberTextFieldState()
    val shown by remember {
        derivedStateOf {
            val q = filter.text.toString().trim().lowercase(Locale.getDefault())
            if (q.isEmpty()) {
                DetailedCategory.entries
            } else {
                DetailedCategory.entries.filter { q in it.displayName.lowercase(Locale.getDefault()) || q in it.examples.lowercase(Locale.getDefault()) }
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Category") },
        text = {
            Column {
                LauncherTextField(
                    state = filter,
                    placeholder = "Find a category",
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(shown, key = { it.name }) { category ->
                        AppListItem(
                            headlineContent = { Text(category.displayName) },
                            supportingContent = { Text(category.examples, maxLines = 1, style = MaterialTheme.typography.bodySmall) },
                            leadingContent = { RadioButton(selected = category == current, onClick = { onPick(category) }) },
                            onClick = { onPick(category) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
