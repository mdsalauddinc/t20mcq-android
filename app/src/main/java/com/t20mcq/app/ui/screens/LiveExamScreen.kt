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
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.data.remote.dto.*
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.*
import com.t20mcq.app.ui.theme.*
import com.t20mcq.app.util.ExamGrader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveExamScreen(
    repository: T20Repository,
    session: SessionState,
    isOnline: Boolean,
    initialExamSlug: String? = null,
    onBack: () -> Unit,
    onRequireLogin: () -> Unit,
    onOpenCourses: () -> Unit,
    onGoOfflineStudy: () -> Unit
) {
    BackHandler(onBack = onBack)

    if (!isOnline) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Live MCQ", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
                )
            }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                OnlineOnlyRequiredCard(
                    title = "Internet Required for Live Exams",
                    description = "Live Exams use a real-time competitive timer and Merit List. Connect to internet to join, or continue studying MCQ, Notes, Model Tests, Question Bank & Self Test offline!",
                    onGoOfflineStudy = onGoOfflineStudy
                )
            }
        }
        return
    }

    val scope = rememberCoroutineScope()
    var categories by remember { mutableStateOf<List<LiveExamCategoryDto>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf<LiveExamCategoryDto?>(null) }
    var subjects by remember { mutableStateOf<List<LiveExamSubjectDto>>(emptyList()) }
    var selectedSubject by remember { mutableStateOf<LiveExamSubjectDto?>(null) }
    var examList by remember { mutableStateOf<LiveExamListResponse?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var activeSession by remember { mutableStateOf<StartLiveExamResponse?>(null) }
    var meritView by remember { mutableStateOf<LiveExamMeritResponse?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun beginExam(slug: String) {
        if (!session.isLoggedIn) {
            onRequireLogin()
            return
        }
        scope.launch {
            isLoading = true
            message = null
            when (val res = repository.startLiveExam(slug)) {
                is ApiResult.Success -> activeSession = res.data
                is ApiResult.Error -> message = res.message
            }
            isLoading = false
        }
    }

    fun loadCategories() {
        scope.launch {
            isLoading = true
            message = null
            when (val res = repository.fetchLiveExamCategories()) {
                is ApiResult.Success -> {
                    categories = res.data
                    // If there is only 1 Live Exam category (e.g. লাইভ এডমিশন মডেল টেস্ট), open its subjects directly!
                    if (res.data.size == 1 && selectedCategory == null) {
                        val only = res.data.first()
                        selectedCategory = only
                        when (val subRes = repository.fetchLiveExamSubjects(only.id)) {
                            is ApiResult.Success -> subjects = subRes.data
                            is ApiResult.Error -> message = subRes.message
                        }
                    }
                }
                is ApiResult.Error -> message = res.message
            }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) {
        loadCategories()
    }

    LaunchedEffect(initialExamSlug) {
        if (!initialExamSlug.isNullOrBlank()) beginExam(initialExamSlug)
    }

    activeSession?.let { startResp ->
        LiveExamArenaRunner(
            startData = startResp,
            repository = repository,
            onSubmitted = { msg -> activeSession = null; message = msg },
            onExit = { activeSession = null }
        )
        return
    }

    meritView?.let { m ->
        BackHandler { meritView = null }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Merit List", fontWeight = FontWeight.Bold) },
                    navigationIcon = { IconButton(onClick = { meritView = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
                )
            },
            containerColor = WebBgGray100
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                m.myRank?.let { r ->
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = WebGreen50), shape = RoundedCornerShape(12.dp)) {
                            Text("Your Rank: #$r", fontWeight = FontWeight.Bold, color = Color(0xFF065F46), modifier = Modifier.padding(14.dp))
                        }
                    }
                }
                items(m.meritList, key = { it.rank }) { row ->
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${row.rank}", fontWeight = FontWeight.Bold, color = WebIndigo600, modifier = Modifier.width(40.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(row.name, fontWeight = FontWeight.SemiBold)
                                Text("Correct: ${row.correctAnswers} • Wrong: ${row.wrongAnswers}", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                            }
                            Text("${row.score}", fontWeight = FontWeight.Bold, color = WebGreen500)
                        }
                    }
                }
            }
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedSubject?.name ?: selectedCategory?.name ?: "Live MCQ", fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = {
                        when {
                            selectedSubject != null -> { selectedSubject = null; examList = null }
                            selectedCategory != null -> { selectedCategory = null; subjects = emptyList() }
                            else -> onBack()
                        }
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            message?.let {
                Surface(color = Color(0xFFDBEAFE), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(it, color = WebBlue600, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }

            when {
                isLoading && categories.isEmpty() && subjects.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = WebRed600)
                            Spacer(Modifier.height(10.dp))
                            Text("Loading Live Exams...", color = WebTextGray500)
                        }
                    }
                }

                selectedCategory == null -> {
                    if (categories.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(message ?: "No live exam categories found.", color = WebTextGray700)
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = { loadCategories() }, colors = ButtonDefaults.buttonColors(containerColor = WebRed600)) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(categories, key = { it.id }) { cat ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        selectedCategory = cat
                                        scope.launch {
                                            isLoading = true
                                            message = null
                                            when (val r = repository.fetchLiveExamSubjects(cat.id)) {
                                                is ApiResult.Success -> subjects = r.data
                                                is ApiResult.Error -> message = r.message
                                            }
                                            isLoading = false
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.PlayCircleOutline, null, tint = WebRed600)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(cat.name, style = MaterialTheme.typography.titleMedium)
                                            Text("${cat.todayExamCount} live today", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                        }
                                        Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                    }
                                }
                            }
                        }
                    }
                }

                selectedSubject == null -> {
                    if (subjects.isEmpty() && !isLoading) {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(message ?: "No subjects available.", color = WebTextGray500)
                                Spacer(Modifier.height(10.dp))
                                Button(onClick = {
                                    scope.launch {
                                        isLoading = true
                                        when (val r = repository.fetchLiveExamSubjects(selectedCategory!!.id)) {
                                            is ApiResult.Success -> subjects = r.data
                                            is ApiResult.Error -> message = r.message
                                        }
                                        isLoading = false
                                    }
                                }) { Text("Retry") }
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(subjects, key = { it.id }) { sub ->
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        if (sub.isLocked) {
                                            message = "Subject locked. Purchase a course to unlock."
                                            onOpenCourses()
                                        } else {
                                            selectedSubject = sub
                                            scope.launch {
                                                isLoading = true
                                                message = null
                                                when (val r = repository.fetchLiveExamsList(sub.id)) {
                                                    is ApiResult.Success -> examList = r.data
                                                    is ApiResult.Error -> message = r.message
                                                }
                                                isLoading = false
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                                ) {
                                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.name, style = MaterialTheme.typography.titleMedium)
                                            Text("${sub.todayExamCount} live today", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                        }
                                        if (sub.isLocked) StatusChip("Locked", WebRed100, WebRed600)
                                        else Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val data = examList
                    TabRow(selectedTabIndex = tab, containerColor = WebCardWhite) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Today") })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Routine") })
                        Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Archive") })
                        Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Syllabus") })
                    }
                    if (tab == 3) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            RichHtmlView(html = data?.syllabus ?: "No syllabus uploaded yet.")
                        }
                    } else {
                        val list = when (tab) { 0 -> data?.today.orEmpty(); 1 -> data?.upcoming.orEmpty(); else -> data?.archive.orEmpty() }
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(list, key = { it.id }) { exam ->
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(exam.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${exam.questionsCount} Qs • ${exam.duration} min • ${exam.marks} Marks", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (tab == 0 && !exam.isLocked) {
                                                Button(onClick = { beginExam(exam.slug) }, colors = ButtonDefaults.buttonColors(containerColor = WebRed600)) { Text("Start Now") }
                                            }
                                            if (tab == 2) {
                                                OutlinedButton(onClick = {
                                                    scope.launch {
                                                        when (val r = repository.fetchLiveExamMeritList(exam.slug)) {
                                                            is ApiResult.Success -> meritView = r.data
                                                            is ApiResult.Error -> message = r.message
                                                        }
                                                    }
                                                }) { Text("Merit List") }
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveExamArenaRunner(
    startData: StartLiveExamResponse,
    repository: T20Repository,
    onSubmitted: (String) -> Unit,
    onExit: () -> Unit
) {
    SecureScreenEffect(enabled = true)
    val exam = startData.liveExam ?: return
    val scope = rememberCoroutineScope()
    val totalSec = exam.duration.coerceAtLeast(1) * 60
    var remaining by remember { mutableIntStateOf((totalSec - startData.elapsed).coerceAtLeast(0)) }
    val answers = remember { mutableStateMapOf<Int, String>() }
    var isSubmitting by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }

    fun submit() {
        if (isSubmitting) return
        scope.launch {
            isSubmitting = true
            when (val r = repository.submitLiveExam(exam.id, answers.toMap(), (totalSec - remaining).coerceAtLeast(0))) {
                is ApiResult.Success -> onSubmitted(r.data.message)
                is ApiResult.Error -> { isSubmitting = false }
            }
        }
    }

    LaunchedEffect(Unit) {
        while (remaining > 0 && !isSubmitting) { delay(1000L); remaining-- }
        if (remaining <= 0 && !isSubmitting) submit()
    }

    BackHandler { if (!isSubmitting) confirm = true }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Submit Live Exam?") },
            text = { Text("Answered ${answers.size} of ${startData.questions.size} questions.") },
            confirmButton = { Button(onClick = { confirm = false; submit() }, colors = ButtonDefaults.buttonColors(containerColor = WebRed600)) { Text("Submit") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(exam.topic, maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = {
                    StatusChip(ExamGrader.formatDuration(remaining), WebRed100, WebRed600)
                    Spacer(Modifier.width(6.dp))
                    Button(onClick = { confirm = true }, enabled = !isSubmitting, colors = ButtonDefaults.buttonColors(containerColor = WebRed600)) { Text("Submit") }
                    Spacer(Modifier.width(6.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp)) {
            itemsIndexed(startData.questions, key = { _, q -> q.id }) { idx, q ->
                InteractiveMcqCard(
                    index = idx + 1,
                    questionText = q.question, htmlFallback = q.html,
                    option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                    correctAnswer = null, explanation = null,
                    selectedOption = answers[q.id], revealAnswer = false,
                    onSelectOption = { answers[q.id] = it }
                )
            }
        }
    }
}
