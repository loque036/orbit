package com.orbit.app.ui.studies

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.StudyDocument
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.contentColorFor
import com.orbit.app.ui.theme.TagPalette
import java.time.Instant
import java.time.ZoneId
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ColorChoices(selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TagPalette.forEach { c ->
            val isSelected = c == selected
            Box(
                Modifier
                    .size(36.dp)
                    .background(Color(c), CircleShape)
                    .then(if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                    .clickable { onSelect(c) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) Icon(Icons.Filled.Check, null, tint = contentColorFor(Color(c)), modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Name, colour and notes: the same fields for a subject and a course. */
@Composable
fun NameColorNotesDialog(
    title: String,
    initialName: String,
    initialColor: Int,
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (name: String, color: Int, notes: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    var notes by rememberSaveable { mutableStateOf(initialNotes) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.studies_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.notes)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.tag_color), style = MaterialTheme.typography.labelLarge)
                ColorChoices(color) { color = it }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), color, notes.trim()) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The coloured shape used for a subject or course in lists and headers. */
@Composable
fun StudyBadge(color: Int, label: String, size: Int = 44) {
    val bg = Color(color)
    Box(
        Modifier.size(size.dp).background(bg, MaterialShapes.Cookie7Sided.toShape()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.trim().take(1).uppercase(),
            color = contentColorFor(bg),
            style = if (size >= 56) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        )
    }
}

/** Header card with the item's colour, name, notes and a summary line. */
@Composable
fun StudyHeader(color: Int, name: String, notes: String, summary: String, overline: String? = null) {
    val bg = Color(color)
    val fg = contentColorFor(bg)
    Column(
        Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(28.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        overline?.let { Text(it, color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.labelLarge) }
        Text(name, color = fg, style = MaterialTheme.typography.headlineMedium)
        Text(summary, color = fg.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
        if (notes.isNotBlank()) {
            Text(notes, color = fg, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

private fun documentIcon(mime: String, name: String): ImageVector {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when {
        mime == "application/pdf" || ext == "pdf" -> Icons.Outlined.PictureAsPdf
        mime.startsWith("image/") -> Icons.Outlined.Image
        mime.startsWith("video/") -> Icons.Outlined.VideoFile
        mime.startsWith("audio/") -> Icons.Outlined.AudioFile
        "presentation" in mime || ext in setOf("ppt", "pptx", "odp", "key") -> Icons.Outlined.Slideshow
        "spreadsheet" in mime || "excel" in mime || ext in setOf("xls", "xlsx", "ods", "csv") -> Icons.Outlined.TableChart
        "word" in mime || "text" in mime || ext in setOf("doc", "docx", "odt", "txt", "md", "rtf") -> Icons.Outlined.Description
        else -> Icons.AutoMirrored.Outlined.InsertDriveFile
    }
}

/**
 * Copies the document to the cache under its own name, so the app that opens or receives it sees
 * "Notes.pdf" and not the internal file name. Returns null if the stored file is gone.
 */
private suspend fun shareableUri(context: Context, doc: StudyDocument): Uri? = withContext(Dispatchers.IO) {
    val source = context.container.studies.file(doc)
    if (!source.exists()) return@withContext null
    val ext = source.extension
    var name = doc.name.replace(Regex("[\\/:*?\"<>|]"), "_").trim().ifEmpty { "document" }
    if (ext.isNotEmpty() && !name.endsWith(".$ext", ignoreCase = true)) name += ".$ext"
    val dir = File(context.cacheDir, "shared/${doc.id}").apply { deleteRecursively(); mkdirs() }
    val copy = File(dir, name)
    source.copyTo(copy, overwrite = true)
    FileProvider.getUriForFile(context, "${context.packageName}.files", copy)
}

/** Opens the document in another app, or shares it, depending on [share]. */
fun launchDocument(context: Context, scope: CoroutineScope, doc: StudyDocument, share: Boolean) {
    scope.launch {
        val uri = shareableUri(context, doc)
        if (uri == null) {
            Toast.makeText(context, R.string.studies_file_missing, Toast.LENGTH_SHORT).show()
            return@launch
        }
        if (share) {
            val send = Intent(Intent.ACTION_SEND)
                .setType(doc.mimeType)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, doc.name))
        } else {
            val view = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, doc.mimeType)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                context.startActivity(view)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.studies_no_viewer, Toast.LENGTH_SHORT).show()
            }
        }
    }
}

/** A launcher for picking any number of files of any type, plus whether a copy is in progress. */
class DocumentPicker(val launch: () -> Unit, val importing: Boolean)

@Composable
fun rememberDocumentPicker(subjectId: Long?, courseId: Long?, snackbar: SnackbarHostState): DocumentPicker {
    val context = LocalContext.current
    val app = context.container
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val subject = subjectId ?: return@rememberLauncherForActivityResult
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        importing = true
        scope.launch {
            val failed = app.studies.importDocuments(subject, courseId, uris)
            importing = false
            if (failed > 0) {
                snackbar.showSnackbar(context.resources.getQuantityString(R.plurals.studies_import_failed, failed, failed))
            }
        }
    }
    return DocumentPicker(launch = { launcher.launch(arrayOf("*/*")) }, importing = importing)
}

/** Adds the documents list to a LazyColumn, with open, share, rename and delete. */
fun LazyListScope.documentItems(
    documents: List<StudyDocument>,
    onRename: (StudyDocument) -> Unit,
    onDelete: (StudyDocument) -> Unit,
) {
    if (documents.isEmpty()) item(key = "no-docs") { EmptyText(stringResource(R.string.studies_no_documents)) }
    items(documents, key = { "doc-${it.id}" }) { doc -> DocumentRow(doc, onRename, onDelete) }
}

@Composable
private fun DocumentRow(doc: StudyDocument, onRename: (StudyDocument) -> Unit, onDelete: (StudyDocument) -> Unit) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val added = Instant.ofEpochMilli(doc.addedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    ListItem(
        headlineContent = { Text(doc.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(Formatter.formatShortFileSize(context, doc.sizeBytes) + " · " + stringResource(R.string.studies_added_on, Fmt.mediumDate(added)))
        },
        leadingContent = {
            Box(
                Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(documentIcon(doc.mimeType, doc.name), null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        },
        trailingContent = {
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.studies_more)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.studies_open)) },
                        leadingIcon = { Icon(Icons.Outlined.OpenInNew, null) },
                        onClick = { menu = false; launchDocument(context, scope, doc, share = false) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.studies_share)) },
                        leadingIcon = { Icon(Icons.Outlined.Share, null) },
                        onClick = { menu = false; launchDocument(context, scope, doc, share = true) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.studies_rename)) },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                        onClick = { menu = false; onRename(doc) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                        onClick = { menu = false; onDelete(doc) },
                    )
                }
            }
        },
        modifier = Modifier.clickable { launchDocument(context, scope, doc, share = false) },
    )
}

/** Rename and delete dialogs for a document; show them by setting the matching state. */
@Composable
fun DocumentDialogs(
    renaming: StudyDocument?,
    deleting: StudyDocument?,
    onDismissRename: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    val app = LocalContext.current.container
    renaming?.let { doc ->
        var name by rememberSaveable(doc.id) { mutableStateOf(doc.name) }
        AlertDialog(
            onDismissRequest = onDismissRename,
            title = { Text(stringResource(R.string.studies_rename)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.studies_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    app.appScope.launch { app.studies.renameDocument(doc, name.trim()) }
                    onDismissRename()
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = onDismissRename) { Text(stringResource(R.string.cancel)) } },
        )
    }
    deleting?.let { doc ->
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.studies_delete_document_title)) },
            text = { Text(stringResource(R.string.studies_delete_document_message, doc.name)) },
            confirmButton = {
                TextButton(onClick = {
                    app.appScope.launch { app.studies.deleteDocument(doc) }
                    onDismissDelete()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = onDismissDelete) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
fun countsLine(courses: Int?, documents: Int): String = listOfNotNull(
    courses?.let { pluralStringResource(R.plurals.studies_course_count, it, it) },
    pluralStringResource(R.plurals.studies_document_count, documents, documents),
).joinToString(" · ")
