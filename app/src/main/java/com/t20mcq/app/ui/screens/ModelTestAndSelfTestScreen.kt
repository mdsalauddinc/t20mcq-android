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
import com.t20mcq.app.data.local.entity.CategoryEntity
import com.t20mcq.app.data.remote.dto.QuestionDto
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.EmptyStateCard
import com.t20mcq.app.ui.components.InteractiveMcqCard
import com.t20mcq.app.ui.components.StatusChip
import com.t20mcq.app.ui.theme.*
import com.t20mcq.app.util.ExamGrader
import com.t20mcq.app.util.LocalGradeResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelTestsScreen(
    repository: T20Repository,
    isOnline: Boolean,
    onBack: () -> Unit,
    onOpenCourses: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val categories by repository.observeModelTestCategories().collectAsState(initial = emptyList())
    var selectedCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var activeExamTitle by remember { mutableStateOf<String?>(null) }
    var activeExamId by remember { mutableIntStateOf(0) }
    var activeDurationMin by remember { mutableIntStateOf(15) }
    var activeQuestions by remember { mutableStateOf<List<QuestionDto>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }

    BackHandler {
        if (selectedCategory != null) selectedCategory = null else onBack()
    }

    if (activeExamTitle != null && activeQuestions.isNotEmpty()) {
        OfflineTimedExamRunner(
            title = activeExamTitle!!,
            type = "MODEL_TEST",
            refId = activeExamId,
            questions = activeQuestions,
            durationMinutes = activeDurationMin,
            negativeMarksPct = 0,
            repository = repository,
            onExit = { activeExamTitle = null; activeQuestions = emptyList() }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedCategory?.name ?: "Model Test", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (selectedCategory != null) selectedCategory = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            notice?.let {
                Surface(color = WebAmber100, modifier = Modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(10.dp)) {
                    Text(it, color = WebAmber800, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }
            if (selectedCategory == null) {
                if (categories.isEmpty()) {
                    EmptyStateCard(
                        title = "Nothing found",
                        subtitle = "No Model Tests available yet.",
                        icon = Icons.Default.Description,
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
                                    Icon(Icons.Default.Description, null, tint = WebBlue500)
                                    Spacer(Modifier.width(12.dp))
                                    Text(cat.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                }
                            }
                        }
                    }
                }
            } else {
                val tests by repository.observeModelTests(selectedCategory!!.id).collectAsState(initial = emptyList())
                if (tests.isEmpty()) {
                    EmptyStateCard(
                        title = "Nothing found",
                        subtitle = "No Model Tests found in ${selectedCategory!!.name}.",
                        icon = Icons.Default.Description
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(tests, key = { it.id }) { mt ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (mt.isLocked) {
                                        notice = "Locked Model Test. Enroll in a course to unlock."
                                        onOpenCourses()
                                        return@clickable
                                    }
                                    scope.launch {
                                        repository.ensureModelTestLoaded(mt.id, isOnline)
                                        val (_, qs) = repository.getLocalModelTest(mt.id)
                                        if (qs.isEmpty()) {
                                            notice = if (isOnline) "Nothing found in this model test." else "Connect once to sync this model test."
                                        } else {
                                            activeExamId = mt.id
                                            activeExamTitle = mt.name
                                            activeDurationMin = mt.duration.coerceAtLeast(1)
                                            activeQuestions = qs.map {
                                                QuestionDto(it.id, null, it.modelTestId, null, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html)
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                            ) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mt.name, style = MaterialTheme.typography.titleMedium, color = WebTextGray900)
                                        Text("${mt.questionCount} Qs • ${mt.marks} Marks • ${mt.duration} min", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                    }
                                    if (mt.isLocked) StatusChip("Locked", WebRed100, WebRed600)
                                    else StatusChip("Start", Color(0xFFDBEAFE), WebBlue600)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfTestBuilderScreen(
    repository: T20Repository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val chapters by repository.observeReadyChapters().collectAsState(initial = emptyList())
    val qbs by repository.observeReadyQuestionBanks().collectAsState(initial = emptyList())

    val pickedChapters = remember { mutableStateListOf<Int>() }
    val pickedQbs = remember { mutableStateListOf<Int>() }
    var questionCount by remember { mutableIntStateOf(15) }
    var durationMin by remember { mutableIntStateOf(15) }
    var negative25 by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var generatedQuestions by remember { mutableStateOf<List<QuestionDto>>(emptyList()) }

    BackHandler(onBack = onBack)

    if (generatedQuestions.isNotEmpty()) {
        OfflineTimedExamRunner(
            title = "Self Test (${generatedQuestions.size} Qs)",
            type = "SELF_TEST",
            refId = 0,
            questions = generatedQuestions,
            durationMinutes = durationMin,
            negativeMarksPct = if (negative25) 25 else 0,
            repository = repository,
            onExit = { generatedQuestions = emptyList() }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Self Test", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Build Your Own Self Test (Works 100% Offline)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Text("Questions: $questionCount", color = WebTextGray700)
                        Slider(value = questionCount.toFloat(), onValueChange = { questionCount = it.toInt() }, valueRange = 5f..50f, steps = 8)
                        Text("Duration: $durationMin minutes", color = WebTextGray700)
                        Slider(value = durationMin.toFloat(), onValueChange = { durationMin = it.toInt() }, valueRange = 5f..60f, steps = 10)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Negative Marking (-25%)", color = WebTextGray800)
                            Switch(checked = negative25, onCheckedChange = { negative25 = it })
                        }
                    }
                }
            }

            if (chapters.isEmpty() && qbs.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Nothing found",
                        subtitle = "No synced chapters or question banks are ready yet. Connect once to download topics for offline Self Tests.",
                        icon = Icons.Default.FolderOff
                    )
                }
            }

            if (chapters.isNotEmpty()) {
                item { Text("Select MCQ Chapters", fontWeight = FontWeight.Bold, color = WebTextGray800) }
                items(chapters, key = { it.id }) { ch ->
                    val checked = pickedChapters.contains(ch.id)
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = WebCardWhite),
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (checked) pickedChapters.remove(ch.id) else pickedChapters.add(ch.id)
                        }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { if (it) pickedChapters.add(ch.id) else pickedChapters.remove(ch.id) })
                            Column {
                                Text(ch.name, style = MaterialTheme.typography.bodyLarge, color = WebTextGray900)
                                Text("${ch.mcqCount} MCQs", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                            }
                        }
                    }
                }
            }

            if (qbs.isNotEmpty()) {
                item { Text("Select Question Banks", fontWeight = FontWeight.Bold, color = WebTextGray800) }
                items(qbs, key = { it.id }) { qb ->
                    val checked = pickedQbs.contains(qb.id)
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = WebCardWhite),
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (checked) pickedQbs.remove(qb.id) else pickedQbs.add(qb.id)
                        }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = checked, onCheckedChange = { if (it) pickedQbs.add(qb.id) else pickedQbs.remove(qb.id) })
                            Column {
                                Text(qb.name, style = MaterialTheme.typography.bodyLarge, color = WebTextGray900)
                                Text("${qb.questionCount} Qs", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                            }
                        }
                    }
                }
            }

            errorMsg?.let { item { Text(it, color = WebRed600) } }

            item {
                Button(
                    onClick = {
                        if (pickedChapters.isEmpty() && pickedQbs.isEmpty()) {
                            errorMsg = "Please select at least one chapter or question bank."
                            return@Button
                        }
                        scope.launch {
                            errorMsg = null
                            val qs = repository.generateOfflineSelfTest(pickedChapters.toList(), pickedQbs.toList(), questionCount)
                            if (qs.isEmpty()) errorMsg = "No questions available in selected topics."
                            else generatedQuestions = qs
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Generate & Start Self Test", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineTimedExamRunner(
    title: String,
    type: String,
    refId: Int,
    questions: List<QuestionDto>,
    durationMinutes: Int,
    negativeMarksPct: Int,
    repository: T20Repository,
    onExit: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val totalSeconds = durationMinutes * 60
    var remainingSeconds by remember { mutableIntStateOf(totalSeconds) }
    val answers = remember { mutableStateMapOf<Int, String>() }
    var gradeResult by remember { mutableStateOf<LocalGradeResult?>(null) }
    var showConfirm by remember { mutableStateOf(false) }

    fun submitNow() {
        if (gradeResult != null) return
        scope.launch {
            val timeTaken = (totalSeconds - remainingSeconds).coerceAtLeast(0)
            gradeResult = repository.gradeAndSaveOfflineAttempt(
                type, refId, title, questions, answers.toMap(), negativeMarksPct, timeTaken
            )
        }
    }

    LaunchedEffect(gradeResult) {
        while (gradeResult == null && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (gradeResult == null && remainingSeconds <= 0) submitNow()
    }

    BackHandler {
        if (gradeResult != null) onExit() else showConfirm = true
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Submit Exam?") },
            text = { Text("Answered ${answers.size} of ${questions.size} questions. Ready to see your result?") },
            confirmButton = { Button(onClick = { showConfirm = false; submitNow() }) { Text("Submit") } },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (gradeResult != null) onExit() else showConfirm = true }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit")
                    }
                },
                actions = {
                    if (gradeResult == null) {
                        StatusChip(
                            text = ExamGrader.formatDuration(remainingSeconds),
                            bg = if (remainingSeconds < 60) WebRed100 else Color(0xFFDBEAFE),
                            fg = if (remainingSeconds < 60) WebRed600 else WebBlue600
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(onClick = { showConfirm = true }, colors = ButtonDefaults.buttonColors(containerColor = WebBlue600)) { Text("Submit") }
                        Spacer(Modifier.width(6.dp))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp)) {
            gradeResult?.let { res ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = WebIndigo600)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Exam Completed!", color = Color(0xFFA7F3D0), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text("Score: ${res.score} / ${res.totalQuestions} (${res.percentage}%)", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(6.dp))
                            Text("Correct: ${res.correct} • Wrong: ${res.wrong} • Skipped: ${res.skipped}", color = Color(0xFFE0E7FF))
                            Spacer(Modifier.height(6.dp))
                            Text(res.feedbackMessage, color = Color.White, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            itemsIndexed(questions, key = { _, q -> q.id }) { idx, q ->
                InteractiveMcqCard(
                    index = idx + 1,
                    questionText = q.question, htmlFallback = q.html,
                    option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                    correctAnswer = q.correctAnswer, explanation = q.explanation,
                    selectedOption = answers[q.id], revealAnswer = gradeResult != null,
                    onSelectOption = { opt -> if (gradeResult == null) answers[q.id] = opt }
                )
            }
        }
    }
}
