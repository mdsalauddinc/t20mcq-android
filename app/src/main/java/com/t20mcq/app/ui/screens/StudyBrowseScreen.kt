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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t20mcq.app.data.local.entity.*
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.EmptyStateCard
import com.t20mcq.app.ui.components.InteractiveMcqCard
import com.t20mcq.app.ui.components.RichHtmlView
import com.t20mcq.app.ui.components.StatusChip
import com.t20mcq.app.ui.theme.*
import com.t20mcq.app.util.HtmlHelper
import kotlinx.coroutines.launch

enum class StudyMode { MCQ, NOTES, QUESTION_BANK }

/**
 * 100% Automatic Offline Study Browser — NO manual "Save Offline" buttons.
 * All unlocked MCQs, Notes & Question Banks open instantly from local Room SQLite.
 */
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

    var searchQuery by remember(mode) { mutableStateOf("") }
    var showAllAnswers by remember(mode) { mutableStateOf(false) }
    var lockToast by remember(mode) { mutableStateOf<String?>(null) }
    val selectedOptionMap = remember(mode) { mutableStateMapOf<Int, String>() }

    fun handleBack() {
        lockToast = null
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

    val title = when {
        selectedChapter != null -> selectedChapter!!.name
        selectedQb != null -> selectedQb!!.name
        selectedSubject != null -> selectedSubject!!.name
        selectedCategory != null -> selectedCategory!!.name
        mode == StudyMode.MCQ -> "MCQ"
        mode == StudyMode.NOTES -> "Notes"
        else -> "Question Bank"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = ::handleBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if ((selectedChapter != null && mode == StudyMode.MCQ) || selectedQb != null) {
                        TextButton(onClick = { showAllAnswers = !showAllAnswers }) {
                            Text(if (showAllAnswers) "Hide Ans" else "Show Ans", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            lockToast?.let {
                Surface(color = WebAmber100, modifier = Modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(10.dp)) {
                    Text(it, color = WebAmber800, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }

            when {
                selectedCategory == null -> {
                    if (categories.isEmpty()) {
                        EmptyStateCard(
                            title = "Nothing found",
                            subtitle = if (isOnline) "No categories synced yet. Tap Refresh to load from t20mcq.com." else "Connect to internet once to download categories for offline study.",
                            icon = Icons.Default.FolderOff,
                            actionLabel = if (isOnline) "Refresh" else null,
                            onAction = if (isOnline) { { scope.launch { repository.initializeAndAutoSync(true) } } } else null
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(categories, key = { it.id }) { cat ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { selectedCategory = cat },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Folder, null, tint = WebBlue500)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cat.name, style = MaterialTheme.typography.titleMedium, color = WebTextGray900)
                                            cat.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
                                        }
                                        Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                    }
                                }
                            }
                        }
                    }
                }

                mode == StudyMode.QUESTION_BANK && selectedQb == null -> {
                    val qbs by repository.observeQuestionBanks(selectedCategory!!.id).collectAsState(initial = emptyList())
                    if (qbs.isEmpty()) {
                        EmptyStateCard(
                            title = "Nothing found",
                            subtitle = "No Question Banks found under ${selectedCategory!!.name}.",
                            icon = Icons.Default.MenuBook
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(qbs, key = { it.id }) { qb ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (qb.isLocked) {
                                            lockToast = "Locked Question Bank. Purchase a course to unlock."
                                            onOpenCourses()
                                        } else {
                                            selectedQb = qb
                                            scope.launch { repository.ensureQuestionBankLoaded(qb.id, isOnline) }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(qb.name, style = MaterialTheme.typography.titleMedium, color = WebTextGray900)
                                            Text("${qb.questionCount} Questions", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                        }
                                        if (qb.isLocked) StatusChip("Locked", WebRed100, WebRed600)
                                        else Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                    }
                                }
                            }
                        }
                    }
                }

                mode == StudyMode.QUESTION_BANK && selectedQb != null -> {
                    val questions by repository.observeQuestionBankQuestions(selectedQb!!.id).collectAsState(initial = emptyList())
                    val filtered = remember(questions, searchQuery) {
                        if (searchQuery.isBlank()) questions
                        else questions.filter { HtmlHelper.toPlainText(it.question).contains(searchQuery, ignoreCase = true) }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search questions...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            title = "Nothing found",
                            subtitle = if (searchQuery.isNotBlank()) "No questions match \"$searchQuery\"." else "No questions available in this Question Bank yet.",
                            icon = Icons.Default.Quiz
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp)) {
                            itemsIndexed(filtered, key = { _, q -> q.id }) { idx, q ->
                                val picked = selectedOptionMap[q.id]
                                InteractiveMcqCard(
                                    index = idx + 1,
                                    questionText = q.question, htmlFallback = q.html,
                                    option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                                    correctAnswer = q.correctAnswer, explanation = q.explanation,
                                    selectedOption = picked, revealAnswer = showAllAnswers || picked != null,
                                    onSelectOption = { opt ->
                                        selectedOptionMap[q.id] = opt
                                        scope.launch {
                                            repository.recordPracticeAnswer("QB", q.id, q.question, q.answer1, q.answer2, q.answer3, q.answer4, q.correctAnswer, opt, q.explanation)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                selectedSubject == null -> {
                    val subFlow = remember(mode, selectedCategory!!.id) {
                        if (mode == StudyMode.MCQ) repository.observeMcqSubjects(selectedCategory!!.id)
                        else repository.observeNotesSubjects(selectedCategory!!.id)
                    }
                    val subjects by subFlow.collectAsState(initial = emptyList())
                    if (subjects.isEmpty()) {
                        EmptyStateCard(
                            title = "Nothing found",
                            subtitle = "No subjects found in ${selectedCategory!!.name}.",
                            icon = Icons.Default.MenuBook
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(subjects, key = { it.id }) { sub ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable { selectedSubject = sub },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.MenuBook, null, tint = WebBlue500)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.name, style = MaterialTheme.typography.titleMedium, color = WebTextGray900)
                                            sub.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
                                        }
                                        Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                    }
                                }
                            }
                        }
                    }
                }

                selectedChapter == null -> {
                    val chFlow = remember(mode, selectedSubject!!.id) {
                        if (mode == StudyMode.MCQ) repository.observeMcqChapters(selectedSubject!!.id)
                        else repository.observeNotesChapters(selectedSubject!!.id)
                    }
                    val chapters by chFlow.collectAsState(initial = emptyList())
                    if (chapters.isEmpty()) {
                        EmptyStateCard(
                            title = "Nothing found",
                            subtitle = "No chapters available in ${selectedSubject!!.name} yet.",
                            icon = Icons.Default.MenuBook
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(chapters, key = { it.id }) { ch ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (ch.isLocked) {
                                            lockToast = "This chapter is locked. Enroll in a course to unlock."
                                            onOpenCourses()
                                        } else {
                                            selectedChapter = ch
                                            scope.launch { repository.ensureChapterLoaded(ch.id, isOnline) }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ch.name, style = MaterialTheme.typography.titleMedium, color = WebTextGray900)
                                            val countLabel = if (mode == StudyMode.MCQ) "${ch.mcqCount} MCQs" else "${ch.notesCount} Notes"
                                            Text(countLabel, style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                        }
                                        if (ch.isLocked) StatusChip("Locked", WebRed100, WebRed600)
                                        else Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                    }
                                }
                            }
                        }
                    }
                }

                mode == StudyMode.MCQ -> {
                    val questions by repository.observeMcqQuestions(selectedChapter!!.id).collectAsState(initial = emptyList())
                    val filtered = remember(questions, searchQuery) {
                        if (searchQuery.isBlank()) questions
                        else questions.filter { HtmlHelper.toPlainText(it.question).contains(searchQuery, ignoreCase = true) }
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search chapter MCQs...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                    if (filtered.isEmpty()) {
                        EmptyStateCard(
                            title = "Nothing found",
                            subtitle = if (searchQuery.isNotBlank()) "No MCQs matched \"$searchQuery\"." else "No MCQs available in this chapter yet.",
                            icon = Icons.Default.Quiz
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp)) {
                            itemsIndexed(filtered, key = { _, q -> q.id }) { idx, q ->
                                val picked = selectedOptionMap[q.id]
                                InteractiveMcqCard(
                                    index = idx + 1,
                                    questionText = q.question, htmlFallback = q.html,
                                    option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                                    correctAnswer = q.correctAnswer, explanation = q.explanation,
                                    selectedOption = picked, revealAnswer = showAllAnswers || picked != null,
                                    isBookmarked = q.isBookmarked,
                                    onSelectOption = { opt ->
                                        selectedOptionMap[q.id] = opt
                                        scope.launch {
                                            repository.recordPracticeAnswer("MCQ", q.id, q.question, q.answer1, q.answer2, q.answer3, q.answer4, q.correctAnswer, opt, q.explanation)
                                        }
                                    },
                                    onToggleBookmark = { scope.launch { repository.toggleBookmark(q.id, q.isBookmarked) } }
                                )
                            }
                        }
                    }
                }

                else -> {
                    val notes by repository.observeNotesByChapter(selectedChapter!!.id).collectAsState(initial = emptyList())
                    if (notes.isEmpty()) {
                        EmptyStateCard(
                            title = "No notes found",
                            subtitle = "No study notes have been added to this chapter yet.",
                            icon = Icons.Default.Description
                        )
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(notes, key = { it.id }) { note ->
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(note.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WebTextGray900)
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
