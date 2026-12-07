package com.orbit.app.ui.studies

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Course
import com.orbit.app.data.StudyDocument
import com.orbit.app.data.Subject
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.SectionTitle
import com.orbit.app.ui.theme.TagPalette
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun StudiesScreen(onBack: () -> Unit, onOpenSubject: (Long) -> Unit) {
    val app = LocalContext.current.container
    val subjects by app.studies.subjects.collectAsStateWithLifecycle(initialValue = null)
    var creating by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.module_studies)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.studies_new_subject)) },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            val list = subjects ?: return@LazyColumn
            if (list.isEmpty()) item {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.studies_no_subjects)) },
                    leadingContent = { Icon(Icons.Outlined.School, null, tint = MaterialTheme.colorScheme.primary) },
                )
            }
            items(list, key = { it.id }) { s ->
                ListItem(
                    headlineContent = { Text(s.name, style = MaterialTheme.typography.titleMedium) },
                    supportingContent = { Text(countsLine(s.courseCount, s.documentCount)) },
                    leadingContent = { StudyBadge(s.color, s.name) },
                    modifier = Modifier.clickable { onOpenSubject(s.id) },
                )
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }

    if (creating) {
        NameColorNotesDialog(
            title = stringResource(R.string.studies_new_subject),
            initialName = "",
            initialColor = TagPalette[(subjects?.size ?: 0) % TagPalette.size],
            initialNotes = "",
            onDismiss = { creating = false },
            onSave = { name, color, notes ->
                creating = false
                scope.launch { onOpenSubject(app.studies.saveSubject(Subject(name = name, color = color, notes = notes))) }
            },
        )
    }
}

@Composable
fun SubjectScreen(subjectId: Long, onBack: () -> Unit, onOpenCourse: (Long) -> Unit) {
    val app = LocalContext.current.container
    val subject by app.studies.subject(subjectId).collectAsStateWithLifecycle(initialValue = null)
    val courses by app.studies.courses(subjectId).collectAsStateWithLifecycle(initialValue = emptyList())
    val documents by app.studies.subjectDocuments(subjectId).collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberDocumentPicker(subjectId, null, snackbar)
    var editing by rememberSaveable { mutableStateOf(false) }
    var newCourse by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<StudyDocument?>(null) }
    var deletingDoc by remember { mutableStateOf<StudyDocument?>(null) }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    BackHandler(fabOpen) { fabOpen = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    IconButton(onClick = { editing = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.studies_edit)) }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButtonMenu(
                expanded = fabOpen,
                button = {
                    ToggleFloatingActionButton(checked = fabOpen, onCheckedChange = { fabOpen = !fabOpen }) {
                        Icon(
                            if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = null,
                            tint = if (checkedProgress > 0.5f) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                },
            ) {
                FloatingActionButtonMenuItem(
                    onClick = { fabOpen = false; newCourse = true },
                    icon = { Icon(Icons.Outlined.School, null) },
                    text = { Text(stringResource(R.string.studies_new_course)) },
                )
                FloatingActionButtonMenuItem(
                    onClick = { fabOpen = false; picker.launch() },
                    icon = { Icon(Icons.Outlined.NoteAdd, null) },
                    text = { Text(stringResource(R.string.studies_add_documents)) },
                )
            }
        },
    ) { padding ->
        val s = subject
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (s == null) return@LazyColumn
            item {
                StudyHeader(s.color, s.name, s.notes, countsLine(courses.size, documents.size + courses.sumOf { it.documentCount }))
            }
            if (picker.importing) item { ImportingRow() }
            item { SectionTitle(stringResource(R.string.studies_courses)) }
            if (courses.isEmpty()) item { EmptyText(stringResource(R.string.studies_no_courses)) }
            items(courses, key = { "course-${it.id}" }) { c ->
                ListItem(
                    headlineContent = { Text(c.name, style = MaterialTheme.typography.titleMedium) },
                    supportingContent = {
                        Column {
                            if (c.notes.isNotBlank()) Text(c.notes, maxLines = 1)
                            Text(countsLine(null, c.documentCount))
                        }
                    },
                    leadingContent = { StudyBadge(c.color, c.name, size = 40) },
                    modifier = Modifier.clickable { onOpenCourse(c.id) },
                )
            }
            item { SectionTitle(stringResource(R.string.studies_subject_documents)) }
            documentItems(documents, onRename = { renaming = it }, onDelete = { deletingDoc = it })
            item { Spacer(Modifier.height(96.dp)) }
        }
    }

    val s = subject
    if (editing && s != null) {
        NameColorNotesDialog(
            title = stringResource(R.string.studies_edit_subject),
            initialName = s.name, initialColor = s.color, initialNotes = s.notes,
            onDismiss = { editing = false },
            onSave = { name, color, notes ->
                editing = false
                app.appScope.launch { app.studies.saveSubject(s.copy(name = name, color = color, notes = notes)) }
            },
        )
    }
    if (newCourse && s != null) {
        NameColorNotesDialog(
            title = stringResource(R.string.studies_new_course),
            initialName = "", initialColor = s.color, initialNotes = "",
            onDismiss = { newCourse = false },
            onSave = { name, color, notes ->
                newCourse = false
                app.appScope.launch { app.studies.saveCourse(Course(subjectId = s.id, name = name, color = color, notes = notes)) }
            },
        )
    }
    if (confirmDelete && s != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.studies_delete_subject_title)) },
        text = { Text(stringResource(R.string.studies_delete_subject_message, s.name)) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                app.appScope.launch { app.studies.deleteSubject(s) }
                onBack()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
    DocumentDialogs(renaming, deletingDoc, onDismissRename = { renaming = null }, onDismissDelete = { deletingDoc = null })
}

@Composable
fun CourseScreen(courseId: Long, onBack: () -> Unit) {
    val app = LocalContext.current.container
    val course by app.studies.course(courseId).collectAsStateWithLifecycle(initialValue = null)
    val subjectFlow = remember(course?.subjectId) { course?.subjectId?.let { app.studies.subject(it) } ?: flowOf(null) }
    val subject by subjectFlow.collectAsStateWithLifecycle(initialValue = null)
    val documents by app.studies.courseDocuments(courseId).collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberDocumentPicker(course?.subjectId, courseId, snackbar)
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<StudyDocument?>(null) }
    var deletingDoc by remember { mutableStateOf<StudyDocument?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    IconButton(onClick = { editing = true }) { Icon(Icons.Outlined.Edit, stringResource(R.string.studies_edit)) }
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { picker.launch() },
                icon = { Icon(Icons.Outlined.NoteAdd, null) },
                text = { Text(stringResource(R.string.studies_add_documents)) },
            )
        },
    ) { padding ->
        val c = course
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (c == null) return@LazyColumn
            item {
                StudyHeader(
                    c.color, c.name, c.notes, countsLine(null, documents.size),
                    overline = subject?.let { stringResource(R.string.studies_in_subject, it.name) },
                )
            }
            if (picker.importing) item { ImportingRow() }
            item { SectionTitle(stringResource(R.string.studies_documents)) }
            documentItems(documents, onRename = { renaming = it }, onDelete = { deletingDoc = it })
            item { Spacer(Modifier.height(96.dp)) }
        }
    }

    val c = course
    if (editing && c != null) {
        NameColorNotesDialog(
            title = stringResource(R.string.studies_edit_course),
            initialName = c.name, initialColor = c.color, initialNotes = c.notes,
            onDismiss = { editing = false },
            onSave = { name, color, notes ->
                editing = false
                app.appScope.launch { app.studies.saveCourse(c.copy(name = name, color = color, notes = notes)) }
            },
        )
    }
    if (confirmDelete && c != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.studies_delete_course_title)) },
        text = { Text(stringResource(R.string.studies_delete_course_message, c.name)) },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                app.appScope.launch { app.studies.deleteCourse(c) }
                onBack()
            }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
    DocumentDialogs(renaming, deletingDoc, onDismissRename = { renaming = null }, onDismissDelete = { deletingDoc = null })
}

@Composable
private fun ImportingRow() {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(stringResource(R.string.studies_adding), style = MaterialTheme.typography.bodyMedium)
        LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}
