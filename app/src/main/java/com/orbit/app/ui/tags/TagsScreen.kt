package com.orbit.app.ui.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Tag
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.contentColorFor
import com.orbit.app.ui.theme.TagPalette
import kotlinx.coroutines.launch

@Composable
fun TagsScreen(onBack: () -> Unit) {
    val app = LocalContext.current.container
    val tags by app.repo.tags.collectAsStateWithLifecycle(initialValue = emptyList())
    var editing by remember { mutableStateOf<Tag?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Tag?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tags)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, stringResource(R.string.new_tag)) }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (tags.isEmpty()) item { EmptyText(stringResource(R.string.no_tags_yet)) }
            items(tags, key = { it.id }) { tag ->
                ListItem(
                    headlineContent = { Text(tag.name) },
                    leadingContent = {
                        Box(Modifier.size(36.dp).background(Color(tag.color), MaterialShapes.Cookie6Sided.toShape()))
                    },
                    trailingContent = {
                        IconButton(onClick = { deleting = tag }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                    },
                    modifier = Modifier.clickable { editing = tag },
                )
            }
        }
    }

    if (creating || editing != null) {
        TagDialog(
            tag = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { t -> app.appScope.launch { app.repo.saveTag(t) }; creating = false; editing = null },
        )
    }
    deleting?.let { tag ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_tag_title)) },
            text = { Text(stringResource(R.string.delete_tag_message, tag.name)) },
            confirmButton = {
                TextButton(onClick = { app.appScope.launch { app.repo.deleteTag(tag) }; deleting = null }) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun TagDialog(tag: Tag?, onDismiss: () -> Unit, onSave: (Tag) -> Unit) {
    var name by rememberSaveable { mutableStateOf(tag?.name ?: "") }
    var color by rememberSaveable { mutableStateOf(tag?.color ?: TagPalette[5]) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (tag == null) R.string.new_tag else R.string.edit_tag)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.tag_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.tag_color), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TagPalette.forEach { c ->
                        val selected = c == color
                        Box(
                            Modifier
                                .size(36.dp)
                                .background(Color(c), CircleShape)
                                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = c },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Filled.Check, null, tint = contentColorFor(Color(c)), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = { onSave((tag ?: Tag(name = "", color = color)).copy(name = name.trim(), color = color)) },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

