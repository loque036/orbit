package com.orbit.app.ui.diary

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.DiaryEntry
import com.orbit.app.data.DiaryPhoto
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.DatePickerModal
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.compose.runtime.mutableStateOf as state

val MOODS = listOf("😞", "🙁", "😐", "🙂", "😄")

@Composable
fun moodLabel(mood: Int): String = stringResource(
    when (mood) {
        1 -> R.string.mood_1
        2 -> R.string.mood_2
        3 -> R.string.mood_3
        4 -> R.string.mood_4
        else -> R.string.mood_5
    }
)

@Composable
fun DiaryListScreen(onBack: () -> Unit, onOpen: (LocalDate) -> Unit) {
    val app = LocalContext.current.container
    val entries by app.diary.entries.collectAsStateWithLifecycle(initialValue = emptyList())
    val counts by app.diary.photoCounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val countById = remember(counts) { counts.associate { it.entryId to it.count } }
    val lockOn by app.prefs.diaryLock.collectAsStateWithLifecycle()
    val activity = LocalActivity.current as FragmentActivity
    val canLock = remember { DiaryAuth.available(activity) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var pickDate by rememberSaveable { mutableStateOf(false) }

    val shown = if (query.isBlank()) entries else entries.filter { it.text.contains(query.trim(), ignoreCase = true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (searching) TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.diary_search)) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) else Text(stringResource(R.string.module_diary), fontWeight = FontWeight.SemiBold)
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(if (searching) Icons.Filled.Close else Icons.Outlined.Search, stringResource(R.string.diary_search))
                    }
                    IconButton(onClick = { pickDate = true }) { Icon(Icons.Outlined.CalendarMonth, stringResource(R.string.diary_other_day)) }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onOpen(LocalDate.now()) },
                icon = { Icon(Icons.Filled.Edit, null) },
                text = { Text(stringResource(R.string.diary_write_today)) },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (lockOn && !canLock) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Warning, null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.diary_no_lock_available), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (shown.isEmpty()) item {
                EmptyText(stringResource(if (query.isBlank()) R.string.diary_empty else R.string.diary_no_results))
            }
            items(shown, key = { it.id }) { e -> DiaryCard(e, countById[e.id] ?: 0) { onOpen(e.localDate) } }
        }
    }
    if (pickDate) DatePickerModal(LocalDate.now(), onDismiss = { pickDate = false }) { onOpen(it) }
}

@Composable
private fun DiaryCard(entry: DiaryEntry, photos: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Fmt.fullDate(entry.localDate),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (photos > 0) {
                    Icon(Icons.Outlined.Image, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(" $photos", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                }
                entry.mood?.let { Text(MOODS[it - 1], style = MaterialTheme.typography.titleLarge) }
            }
            if (entry.text.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    entry.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

class DiaryEditorViewModel(private val app: AppContainer, val date: LocalDate) : ViewModel() {
    var text by state("")
        private set
    var mood by state<Int?>(null)
        private set
    var loaded by state(false)
        private set

    private var entry: DiaryEntry? = null
    private val mutex = Mutex()
    private var saveJob: Job? = null
    private val entryId = MutableStateFlow(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    val photos = entryId.flatMapLatest { if (it == 0L) flowOf(emptyList()) else app.diary.photos(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            app.diary.getByDate(date)?.let { e ->
                entry = e
                text = e.text
                mood = e.mood
                entryId.value = e.id
            }
            loaded = true
        }
    }

    fun updateText(value: String) {
        text = value
        saveJob?.cancel()
        saveJob = viewModelScope.launch { delay(600); save() }
    }

    fun updateMood(value: Int?) {
        mood = value
        app.appScope.launch { save() }
    }

    /** Creates the entry if needed and returns its id. */
    private suspend fun save(): Long = mutex.withLock {
        val saved = app.diary.save((entry ?: DiaryEntry(date = date.toEpochDay())).copy(text = text, mood = mood))
        entry = saved
        entryId.value = saved.id
        saved.id
    }

    fun addPhotos(context: android.content.Context, uris: List<android.net.Uri>) {
        app.appScope.launch {
            val id = save()
            uris.forEach { uri -> Photos.import(context, uri)?.let { app.diary.addPhoto(id, it) } }
        }
    }

    fun deletePhoto(photo: DiaryPhoto) {
        app.appScope.launch { app.diary.deletePhoto(photo) }
    }

    fun delete() {
        saveJob?.cancel()
        val e = entry
        entry = null
        text = ""
        mood = null
        app.appScope.launch { mutex.withLock { e?.let { app.diary.delete(it) } } }
    }

    override fun onCleared() {
        saveJob?.cancel()
        val snapshotText = text
        val snapshotMood = mood
        app.appScope.launch {
            mutex.withLock {
                val e = entry
                val empty = snapshotText.isBlank() && snapshotMood == null
                when {
                    e == null && empty -> Unit
                    e != null && empty && app.diary.photoCount(e.id) == 0 -> app.diary.delete(e)
                    else -> entry = app.diary.save((e ?: DiaryEntry(date = date.toEpochDay())).copy(text = snapshotText, mood = snapshotMood))
                }
            }
        }
    }
}

@Composable
fun DiaryEditorScreen(date: LocalDate, onBack: () -> Unit) {
    val context = LocalContext.current
    val vm = appViewModel(key = "diary-$date") { DiaryEditorViewModel(it, date) }
    val photos by vm.photos.collectAsStateWithLifecycle()
    var viewing by remember { mutableStateOf<DiaryPhoto?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val app = context.container
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) vm.addPhotos(context.applicationContext, uris)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(Fmt.relativeDay(context, date), style = MaterialTheme.typography.titleLarge)
                        Text(Fmt.fullDate(date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()),
        ) {
            Text(
                stringResource(R.string.diary_how_was_day),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                MOODS.forEachIndexed { i, emoji ->
                    val value = i + 1
                    val selected = vm.mood == value
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(if (selected) MaterialShapes.Cookie7Sided.toShape() else CircleShape)
                                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { vm.updateMood(if (selected) null else value) },
                            contentAlignment = Alignment.Center,
                        ) { Text(emoji, style = MaterialTheme.typography.headlineSmall) }
                        Text(
                            moodLabel(value),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Surface(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(88.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(Icons.Outlined.AddPhotoAlternate, null)
                            Text(stringResource(R.string.diary_add_photo), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                items(photos, key = { it.id }) { p ->
                    val img by rememberImage(app.diary.photoFile(p), 256)
                    Box(
                        Modifier.size(88.dp).clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { viewing = p },
                    ) {
                        img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }

            TextField(
                value = vm.text,
                onValueChange = vm::updateText,
                enabled = vm.loaded,
                placeholder = { Text(stringResource(R.string.diary_placeholder)) },
                textStyle = MaterialTheme.typography.bodyLarge,
                minLines = 12,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(48.dp))
        }
    }

    viewing?.let { p -> PhotoViewer(app.diary.photoFile(p), onClose = { viewing = null }, onDelete = { vm.deletePhoto(p); viewing = null }) }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.diary_delete_title)) },
        text = { Text(stringResource(R.string.cant_undo)) },
        confirmButton = {
            TextButton(onClick = { confirmDelete = false; vm.delete(); onBack() }) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PhotoViewer(file: java.io.File, onClose: () -> Unit, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            val img by rememberImage(file, 2048)
            img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            Row(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                IconButton(onClick = { confirm = true }) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete), tint = Color.White) }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, stringResource(R.string.close), tint = Color.White) }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.diary_delete_photo_title)) },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
    )
}
