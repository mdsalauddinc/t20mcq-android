package com.t20mcq.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t20mcq.app.data.local.entity.*
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.InteractiveMcqCard
import com.t20mcq.app.ui.components.OfflineStatusBanner
import com.t20mcq.app.ui.components.RichHtmlView
import com.t20mcq.app.ui.components.StatusChip
import com.t20mcq.app.ui.theme.*
import com.t20mcq.app.util.HtmlHelper
import kotlinx.coroutines.launch

enum class StudyMode { MCQ, NOTES, QUESTION_BANK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyBrowseScreen(
    mode: StudyMode,
    repository: T20Repository,
    isOnline: Boolean,
    onBack: () -> Unit,
    onOpenCourses: () -> Unit
) {
    val scope = rememberCoroutineScope()

    val categoriesFlow = remember(mode) {
        when (mode) {
            StudyMode.MCQ -> repository.observeMcqCategories()
            StudyMode.NOTES -> repository.observeNotesCategories()
            StudyMode.QUESTION_BANK -> repository.observeQuestionBankCategories()
        }
    }
    val categories by categoriesFlow.collectAsState(initial = emptyList())

    var selectedCategory by remember(mode) { mutableStateOf<CategoryEntity?>(null) }
    var selectedSubject by remember(mode) { mutableStateOf<SubjectEntity?>(null) }
    var selectedChapter by remember(mode) { mutableStateOf<ChapterEntity?>(null) }
    var selectedQb by remember(mode) { mutableStateOf<QuestionBankEntity?>(null) }

    var isBusy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showAllAnswers by remember { mutableStateOf(false) }
    val selectedOptionMap = remember { mutableStateMapOf<Int, String>() }

    // Sync catalog automatically if empty & online
    LaunchedEffect(categories.isEmpty(), isOnline) {
        if (categories.isEmpty() && isOnline) {
            isBusy = true
            repository.syncCatalog()
            isBusy = false
        }
    }

    val title = when {
        selectedChapter != null -> selectedChapter!!.name
        selectedQb != null -> selectedQb!!.name
        selectedSubject != null -> selectedSubject!!.name
        selectedCategory != null -> selectedCategory!!.name
        mode == StudyMode.MCQ -> "MCQ Practice"
        mode == StudyMode.NOTES -> "Study Notes"
        else -> "Question Bank"
    }

    fun handleBack() {
        statusBanner = null
        searchQuery = ""
        selectedOptionMap.clear()
        when {
            selectedChapter != null -> selectedChapter = null
            selectedQb != null -> selectedQb = null
            selectedSubject != null -> selectedSubject = null
            selectedCategory != null -> selectedCategory = null
            else -> onBack()
        }
    }

    BackHandler(onBack = ::handleBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = ::handleBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if ((selectedChapter != null && mode == StudyMode.MCQ) || selectedQb != null) {
                        TextButton(onClick = { showAllAnswers = !showAllAnswers }) {
                            Text(if (showAllAnswers) "Hide Ans" else "Show Ans")
                        }
                    }
                    if (isOnline && selectedCategory == null) {
                        IconButton(onClick = {
                            scope.launch {
                                isBusy = true
                                repository.syncCatalog()
                                isBusy = false
                                statusBanner = "Catalog updated."
                            }
                        }) {
                            Icon(Icons.Default.Sync, contentDescription = "Sync")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OfflineStatusBanner(isOnline = isOnline, isSyncing = isBusy, onSyncNow = {})
            statusBanner?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            when {
                // 1. Category List
                selectedCategory == null -> {
                    if (categories.isEmpty()) {
                        EmptySyncPrompt(isOnline = isOnline) {
                            scope.launch {
                                isBusy = true
                                val res = repository.syncCatalog()
                                isBusy = false
                                if (res is ApiResult.Error) statusBanner = res.message
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(categories, key = { it.id }) { cat ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { selectedCategory = cat },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Folder, contentDescription = null, tint = NavyPrimary)
                                        Spacer(Modifier.width(12.dp))
                                        Text(cat.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = SlateMuted)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2A. Question Bank List (Category -> Question Banks)
                mode == StudyMode.QUESTION_BANK && selectedQb == null -> {
                    val qbs by repository.observeQuestionBanks(selectedCategory!!.id).collectAsState(initial = emptyList())
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(qbs, key = { it.id }) { qb ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (qb.isLocked) {
                                        statusBanner = "Locked Question Bank. Purchase a course to unlock."
                                        onOpenCourses()
                                    } else {
                                        selectedQb = qb
                                        if (!qb.isDownloaded && isOnline) {
                                            scope.launch {
                                                isBusy = true
                                                val res = repository.downloadQuestionBankForOffline(qb.id)
                                                isBusy = false
                                                if (res is ApiResult.Error) statusBanner = res.message
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(qb.name, style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(4.dp))
                                        Text("${qb.questionCount} Questions", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    when {
                                        qb.isLocked -> StatusChip("Locked", ErrorContainer, ErrorRed)
                                        qb.isDownloaded -> StatusChip("Offline Ready", EmeraldContainer, Color(0xFF065F46))
                                        isOnline -> IconButton(onClick = {
                                            scope.launch {
                                                isBusy = true
                                                val res = repository.downloadQuestionBankForOffline(qb.id)
                                                isBusy = false
                                                statusBanner = when (res) {
                                                    is ApiResult.Success -> "Saved ${res.data} questions offline!"
                                                    is ApiResult.Error -> res.message
                                                }
                                            }
                                        }) {
                                            Icon(Icons.Default.DownloadForOffline, contentDescription = "Download", tint = NavyPrimary)
                                        }
                                        else -> StatusChip("Not Downloaded", AmberContainer, AmberTertiary)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2B. Question Bank Questions Reader (Offline-first)
                mode == StudyMode.QUESTION_BANK && selectedQb != null -> {
                    val questions by repository.observeQuestionBankQuestions(selectedQb!!.id).collectAsState(initial = emptyList())
                    val filtered = remember(questions, searchQuery) {
                        if (searchQuery.isBlank()) questions
                        else questions.filter {
                            HtmlHelper.toPlainText(it.question).contains(searchQuery, ignoreCase = true)
                        }
                    }
                    SearchFieldRow(searchQuery) { searchQuery = it }
                    if (filtered.isEmpty()) {
                        EmptyOfflineContent(isOnline, isBusy) {
                            scope.launch {
                                isBusy = true
                                val res = repository.downloadQuestionBankForOffline(selectedQb!!.id)
                                isBusy = false
                                if (res is ApiResult.Error) statusBanner = res.message
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp)) {
                            itemsIndexed(filtered, key = { _, q -> q.id }) { idx, q ->
                                val picked = selectedOptionMap[q.id]
                                InteractiveMcqCard(
                                    index = idx + 1,
                                    questionText = q.question,
                                    htmlFallback = q.html,
                                    option1 = q.answer1,
                                    option2 = q.answer2,
                                    option3 = q.answer3,
                                    option4 = q.answer4,
                                    correctAnswer = q.correctAnswer,
                                    explanation = q.explanation,
                                    selectedOption = picked,
                                    revealAnswer = showAllAnswers || picked != null,
                                    onSelectOption = { opt -> selectedOptionMap[q.id] = opt }
                                )
                            }
                        }
                    }
                }

                // 3. Subject List (MCQ / Notes)
                selectedSubject == null -> {
                    val subFlow = remember(mode, selectedCategory!!.id) {
                        if (mode == StudyMode.MCQ) repository.observeMcqSubjects(selectedCategory!!.id)
                        else repository.observeNotesSubjects(selectedCategory!!.id)
                    }
                    val subjects by subFlow.collectAsState(initial = emptyList())
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(subjects, key = { it.id }) { sub ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { selectedSubject = sub },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Book, contentDescription = null, tint = EmeraldSecondary)
                                    Spacer(Modifier.width(12.dp))
                                    Text(sub.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    if (isOnline) {
                                        IconButton(onClick = {
                                            scope.launch {
                                                isBusy = true
                                                statusBanner = "Downloading ${sub.name} for offline..."
                                                val res = repository.downloadSubjectForOffline(sub.id)
                                                isBusy = false
                                                statusBanner = when (res) {
                                                    is ApiResult.Success -> "Downloaded ${sub.name} (${res.data} items saved offline)!"
                                                    is ApiResult.Error -> res.message
                                                }
                                            }
                                        }) {
                                            Icon(Icons.Default.DownloadForOffline, contentDescription = "Download Subject", tint = NavyPrimary)
                                        }
                                    }
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = SlateMuted)
                                }
                            }
                        }
                    }
                }

                // 4. Chapter List (MCQ / Notes)
                selectedChapter == null -> {
                    val chFlow = remember(mode, selectedSubject!!.id) {
                        if (mode == StudyMode.MCQ) repository.observeMcqChapters(selectedSubject!!.id)
                        else repository.observeNotesChapters(selectedSubject!!.id)
                    }
                    val chapters by chFlow.collectAsState(initial = emptyList())
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(chapters, key = { it.id }) { ch ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (ch.isLocked) {
                                        statusBanner = "This chapter is locked. Purchase a course to unlock."
                                        onOpenCourses()
                                    } else {
                                        selectedChapter = ch
                                        if (!ch.isDownloaded && isOnline) {
                                            scope.launch {
                                                isBusy = true
                                                val res = repository.downloadChapterForOffline(ch.id)
                                                isBusy = false
                                                if (res is ApiResult.Error) statusBanner = res.message
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ch.name, style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(4.dp))
                                        val countLabel = if (mode == StudyMode.MCQ) "${ch.mcqCount} MCQs" else "${ch.notesCount} Notes"
                                        Text(countLabel, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    when {
                                        ch.isLocked -> StatusChip("Locked", ErrorContainer, ErrorRed)
                                        ch.isDownloaded -> StatusChip("Offline", EmeraldContainer, Color(0xFF065F46))
                                        isOnline -> IconButton(onClick = {
                                            scope.launch {
                                                isBusy = true
                                                val res = repository.downloadChapterForOffline(ch.id)
                                                isBusy = false
                                                statusBanner = when (res) {
                                                    is ApiResult.Success -> "Saved ${ch.name} offline!"
                                                    is ApiResult.Error -> res.message
                                                }
                                            }
                                        }) {
                                            Icon(Icons.Default.DownloadForOffline, contentDescription = "Save Offline", tint = NavyPrimary)
                                        }
                                        else -> StatusChip("Need Sync", AmberContainer, AmberTertiary)
                                    }
                                }
                            }
                        }
                    }
                }

                // 5A. MCQ Questions Reader (100% Offline!)
                mode == StudyMode.MCQ -> {
                    val questions by repository.observeMcqQuestions(selectedChapter!!.id).collectAsState(initial = emptyList())
                    val filtered = remember(questions, searchQuery) {
                        if (searchQuery.isBlank()) questions
                        else questions.filter {
                            HtmlHelper.toPlainText(it.question).contains(searchQuery, ignoreCase = true)
                        }
                    }
                    SearchFieldRow(searchQuery) { searchQuery = it }
                    if (filtered.isEmpty()) {
                        EmptyOfflineContent(isOnline, isBusy) {
                            scope.launch {
                                isBusy = true
                                val res = repository.downloadChapterForOffline(selectedChapter!!.id)
                                isBusy = false
                                if (res is ApiResult.Error) statusBanner = res.message
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp)) {
                            itemsIndexed(filtered, key = { _, q -> q.id }) { idx, q ->
                                val picked = selectedOptionMap[q.id]
                                InteractiveMcqCard(
                                    index = idx + 1,
                                    questionText = q.question,
                                    htmlFallback = q.html,
                                    option1 = q.answer1,
                                    option2 = q.answer2,
                                    option3 = q.answer3,
                                    option4 = q.answer4,
                                    correctAnswer = q.correctAnswer,
                                    explanation = q.explanation,
                                    selectedOption = picked,
                                    revealAnswer = showAllAnswers || picked != null,
                                    isBookmarked = q.isBookmarked,
                                    onSelectOption = { opt -> selectedOptionMap[q.id] = opt },
                                    onToggleBookmark = {
                                        scope.launch { repository.toggleBookmark(q.id, q.isBookmarked) }
                                    }
                                )
                            }
                        }
                    }
                }

                // 5B. Notes Reader (100% Offline!)
                else -> {
                    val notes by repository.observeNotesByChapter(selectedChapter!!.id).collectAsState(initial = emptyList())
                    if (notes.isEmpty()) {
                        EmptyOfflineContent(isOnline, isBusy) {
                            scope.launch {
                                isBusy = true
                                val res = repository.downloadChapterForOffline(selectedChapter!!.id)
                                isBusy = false
                                if (res is ApiResult.Error) statusBanner = res.message
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(notes, key = { it.id }) { note ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(10.dp))
                                        RichHtmlView(html = note.html.orEmpty())
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchFieldRow(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search questions offline...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
private fun EmptySyncPrompt(isOnline: Boolean, onSync: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(48.dp), tint = SlateMuted)
            Spacer(Modifier.height(10.dp))
            Text(
                if (isOnline) "Tap below to sync your study catalog." else "Connect to internet once to download your catalog for offline study.",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMuted
            )
            if (isOnline) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onSync) { Text("Sync Catalog Now") }
            }
        }
    }
}

@Composable
private fun EmptyOfflineContent(isOnline: Boolean, isBusy: Boolean, onDownload: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        if (isBusy) {
            CircularProgressIndicator()
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.OfflinePin, contentDescription = null, modifier = Modifier.size(48.dp), tint = SlateMuted)
                Spacer(Modifier.height(10.dp))
                Text(
                    if (isOnline) "No questions loaded yet. Tap Download to save for offline use."
                    else "Not saved offline yet. Download this chapter once when online.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
                if (isOnline) {
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onDownload) { Text("Download Now") }
                }
            }
        }
    }
}
