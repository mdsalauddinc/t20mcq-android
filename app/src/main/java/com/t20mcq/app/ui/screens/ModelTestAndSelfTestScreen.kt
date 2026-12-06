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
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.InteractiveMcqCard
import com.t20mcq.app.ui.components.OfflineStatusBanner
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
    var activeDurationMin by remember { mutableIntStateOf(20) }
    var activeQuestions by remember { mutableStateOf<List<QuestionDto>>(emptyList()) }
    var isBusy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(categories.isEmpty(), isOnline) {
        if (categories.isEmpty() && isOnline) {
            isBusy = true
            repository.syncCatalog()
            isBusy = false
        }
    }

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
            onExit = {
                activeExamTitle = null
                activeQuestions = emptyList()
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedCategory?.name ?: "Model Tests (Offline Ready)") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedCategory != null) selectedCategory = null else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OfflineStatusBanner(isOnline = isOnline, isSyncing = isBusy, onSyncNow = {})
            message?.let {
                Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }

            if (selectedCategory == null) {
                if (categories.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (isOnline) "Tap below to sync Model Tests catalog."
                                else "Connect once to download Model Tests for offline use.",
                                color = SlateMuted
                            )
                            if (isOnline) {
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = {
                                    scope.launch {
                                        isBusy = true
                                        val res = repository.syncCatalog()
                                        isBusy = false
                                        if (res is ApiResult.Error) message = res.message
                                    }
                                }) { Text("Sync Now") }
                            }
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
                                    Icon(Icons.Default.Assignment, contentDescription = null, tint = NavyPrimary)
                                    Spacer(Modifier.width(12.dp))
                                    Text(cat.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = SlateMuted)
                                }
                            }
                        }
                    }
                }
            } else {
                val tests by repository.observeModelTests(selectedCategory!!.id).collectAsState(initial = emptyList())
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tests, key = { it.id }) { mt ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (mt.isLocked) {
                                    message = "Locked Model Test. Purchase a course to unlock."
                                    onOpenCourses()
                                    return@clickable
                                }
                                scope.launch {
                                    isBusy = true
                                    message = null
                                    var (_, localQs) = repository.getLocalModelTest(mt.id)
                                    if (localQs.isEmpty() && isOnline) {
                                        when (val dl = repository.downloadModelTestForOffline(mt.id)) {
                                            is ApiResult.Success -> localQs = dl.data
                                            is ApiResult.Error -> message = dl.message
                                        }
                                    }
                                    isBusy = false
                                    if (localQs.isEmpty()) {
                                        message = if (isOnline) "No questions in this model test." else "Download this Model Test once when online."
                                    } else {
                                        activeExamId = mt.id
                                        activeExamTitle = mt.name
                                        activeDurationMin = mt.duration.coerceAtLeast(1)
                                        activeQuestions = localQs.map {
                                            QuestionDto(it.id, null, it.modelTestId, null, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html)
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mt.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(4.dp))
                                    Text("${mt.questionCount} Qs • ${mt.marks} Marks • ${mt.duration} min", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                                when {
                                    mt.isLocked -> StatusChip("Locked", ErrorContainer, ErrorRed)
                                    mt.isDownloaded -> StatusChip("Offline Ready", EmeraldContainer, Color(0xFF065F46))
                                    isOnline -> IconButton(onClick = {
                                        scope.launch {
                                            isBusy = true
                                            val res = repository.downloadModelTestForOffline(mt.id)
                                            isBusy = false
                                            message = when (res) {
                                                is ApiResult.Success -> "Saved ${mt.name} offline!"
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
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelfTestBuilderScreen(
    repository: T20Repository,
    isOnline: Boolean,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val downloadedChapters by repository.observeDownloadedChapters().collectAsState(initial = emptyList())
    val downloadedQbs by repository.observeDownloadedQuestionBanks().collectAsState(initial = emptyList())

    val pickedChapterIds = remember { mutableStateListOf<Int>() }
    val pickedQbIds = remember { mutableStateListOf<Int>() }
    var questionCount by remember { mutableIntStateOf(20) }
    var durationMin by remember { mutableIntStateOf(15) }
    var negative25 by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var generatedQuestions by remember { mutableStateOf<List<QuestionDto>>(emptyList()) }

    if (generatedQuestions.isNotEmpty()) {
        OfflineTimedExamRunner(
            title = "Custom Self Test (${generatedQuestions.size} Qs)",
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

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Offline Self Test Builder") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OfflineStatusBanner(isOnline = isOnline, isSyncing = false, onSyncNow = {})
                Text(
                    "Build a random timed exam 100% offline from any downloaded MCQ chapters or Question Banks.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
            }

            if (downloadedChapters.isEmpty() && downloadedQbs.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("No Offline Topics Downloaded Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Open MCQ Practice or Question Bank and tap the download icon on any chapters/subjects while online. Then you can generate unlimited Self Tests here anytime without internet!",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                    }
                }
            } else {
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Test Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            Text("Questions: $questionCount")
                            Slider(value = questionCount.toFloat(), onValueChange = { questionCount = it.toInt() }, valueRange = 5f..100f, steps = 18)
                            Text("Time Limit: $durationMin minutes")
                            Slider(value = durationMin.toFloat(), onValueChange = { durationMin = it.toInt() }, valueRange = 5f..60f, steps = 10)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Negative Marking (-25%)")
                                Switch(checked = negative25, onCheckedChange = { negative25 = it })
                            }
                        }
                    }
                }

                if (downloadedChapters.isNotEmpty()) {
                    item { Text("Downloaded MCQ Chapters", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(downloadedChapters, key = { it.id }) { ch ->
                        val checked = pickedChapterIds.contains(ch.id)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (checked) pickedChapterIds.remove(ch.id) else pickedChapterIds.add(ch.id)
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                if (it) pickedChapterIds.add(ch.id) else pickedChapterIds.remove(ch.id)
                            })
                            Column {
                                Text(ch.name, style = MaterialTheme.typography.bodyLarge)
                                Text("${ch.mcqCount} MCQs", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    }
                }

                if (downloadedQbs.isNotEmpty()) {
                    item { Text("Downloaded Question Banks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(downloadedQbs, key = { it.id }) { qb ->
                        val checked = pickedQbIds.contains(qb.id)
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (checked) pickedQbIds.remove(qb.id) else pickedQbIds.add(qb.id)
                            }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                if (it) pickedQbIds.add(qb.id) else pickedQbIds.remove(qb.id)
                            })
                            Column {
                                Text(qb.name, style = MaterialTheme.typography.bodyLarge)
                                Text("${qb.questionCount} Qs", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                        }
                    }
                }

                errorMsg?.let { err ->
                    item { Text(err, color = MaterialTheme.colorScheme.error) }
                }

                item {
                    Button(
                        onClick = {
                            if (pickedChapterIds.isEmpty() && pickedQbIds.isEmpty()) {
                                errorMsg = "Select at least one chapter or question bank."
                                return@Button
                            }
                            scope.launch {
                                errorMsg = null
                                val qs = repository.generateOfflineSelfTest(pickedChapterIds.toList(), pickedQbIds.toList(), questionCount)
                                if (qs.isEmpty()) {
                                    errorMsg = "No questions found in selected topics."
                                } else {
                                    generatedQuestions = qs
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start Offline Self Test", fontWeight = FontWeight.Bold)
                    }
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
    var showConfirmSubmit by remember { mutableStateOf(false) }

    fun submitNow() {
        if (gradeResult != null) return
        scope.launch {
            val timeTaken = (totalSeconds - remainingSeconds).coerceAtLeast(0)
            gradeResult = repository.gradeAndSaveOfflineAttempt(
                type = type,
                refId = refId,
                title = title,
                questions = questions,
                selectedAnswers = answers.toMap(),
                negativeMarksPct = negativeMarksPct,
                timeTakenSeconds = timeTaken
            )
        }
    }

    LaunchedEffect(gradeResult) {
        while (gradeResult == null && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds--
        }
        if (gradeResult == null && remainingSeconds <= 0) {
            submitNow()
        }
    }

    BackHandler {
        if (gradeResult != null) onExit() else showConfirmSubmit = true
    }

    if (showConfirmSubmit) {
        AlertDialog(
            onDismissRequest = { showConfirmSubmit = false },
            title = { Text("Submit Exam?") },
            text = { Text("Answered ${answers.size} of ${questions.size} questions. Ready to view your score?") },
            confirmButton = {
                Button(onClick = { showConfirmSubmit = false; submitNow() }) { Text("Submit") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSubmit = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit")
                    }
                },
                actions = {
                    if (gradeResult == null) {
                        StatusChip(
                            text = ExamGrader.formatDuration(remainingSeconds),
                            containerColor = if (remainingSeconds < 60) ErrorContainer else NavyContainer,
                            contentColor = if (remainingSeconds < 60) ErrorRed else NavyPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { showConfirmSubmit = true }) { Text("Submit") }
                        Spacer(Modifier.width(8.dp))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            gradeResult?.let { res ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = NavyPrimary)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("Exam Completed!", color = Color(0xFF34D399), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Score: ${res.score} / ${res.totalQuestions} (${res.percentage}%)",
                                color = Color.White,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Correct: ${res.correct}  •  Wrong: ${res.wrong}  •  Skipped: ${res.skipped}",
                                color = Color(0xFFCBD5E1),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(res.feedbackMessage, color = Color.White, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            itemsIndexed(questions, key = { _, q -> q.id }) { idx, q ->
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
                    selectedOption = answers[q.id],
                    revealAnswer = gradeResult != null,
                    onSelectOption = { opt ->
                        if (gradeResult == null) answers[q.id] = opt
                    }
                )
            }
        }
    }
}
