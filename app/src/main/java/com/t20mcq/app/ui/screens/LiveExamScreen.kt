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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.t20mcq.app.BuildConfig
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
    onRequireLogin: () -> Unit,
    onOpenCourses: () -> Unit,
    onGoOfflineStudy: () -> Unit
) {
    if (!isOnline) {
        OnlineOnlyRequiredCard(
            title = "Internet Required for Live Exams",
            description = "Live Exams use a real-time server timer and competitive Merit List. Please connect to the internet to join a Live Exam—or study your downloaded MCQs, Notes, Model Tests & Self Tests offline!",
            onGoOfflineStudy = onGoOfflineStudy
        )
        return
    }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var categories by remember { mutableStateOf<List<LiveExamCategoryDto>>(emptyList()) }
    var selectedCategory by remember { mutableStateOf<LiveExamCategoryDto?>(null) }
    var subjects by remember { mutableStateOf<List<LiveExamSubjectDto>>(emptyList()) }
    var selectedSubject by remember { mutableStateOf<LiveExamSubjectDto?>(null) }
    var examList by remember { mutableStateOf<LiveExamListResponse?>(null) }
    var listTab by remember { mutableIntStateOf(0) } // 0=Today, 1=Upcoming, 2=Archive, 3=Syllabus

    var activeSession by remember { mutableStateOf<StartLiveExamResponse?>(null) }
    var resultView by remember { mutableStateOf<LiveExamResultResponse?>(null) }
    var meritView by remember { mutableStateOf<LiveExamMeritResponse?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun beginLiveExam(slug: String) {
        if (!session.isLoggedIn) {
            onRequireLogin()
            return
        }
        scope.launch {
            isLoading = true
            message = null
            when (val res = repository.startLiveExam(slug)) {
                is ApiResult.Success -> {
                    if (res.data.liveExam?.isHtml == true) {
                        openUrlInCustomTab(context, "${BuildConfig.WEB_BASE_URL}/live-exam/$slug")
                    } else {
                        activeSession = res.data
                    }
                }
                is ApiResult.Error -> message = res.message
            }
            isLoading = false
        }
    }

    LaunchedEffect(initialExamSlug) {
        if (!initialExamSlug.isNullOrBlank()) {
            beginLiveExam(initialExamSlug)
        }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        when (val res = repository.fetchLiveExamCategories()) {
            is ApiResult.Success -> categories = res.data
            is ApiResult.Error -> message = res.message
        }
        isLoading = false
    }

    // Active Live Exam Runner (Protected with FLAG_SECURE)
    activeSession?.let { startResp ->
        LiveExamArenaRunner(
            startData = startResp,
            repository = repository,
            onSubmitted = { submitMsg ->
                activeSession = null
                message = submitMsg
            },
            onExit = { activeSession = null }
        )
        return
    }

    // Result & Answer Review Screen
    resultView?.let { res ->
        BackHandler { resultView = null }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(res.liveExam?.topic ?: "Exam Result", maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = { resultView = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
                item {
                    if (!res.published) {
                        Card(colors = CardDefaults.cardColors(containerColor = AmberContainer), shape = RoundedCornerShape(14.dp)) {
                            Text(
                                "Result will be published tomorrow after the Live Exam day ends.",
                                modifier = Modifier.padding(16.dp),
                                color = Color(0xFF78350F)
                            )
                        }
                    } else {
                        res.attempt?.let { att ->
                            Card(colors = CardDefaults.cardColors(containerColor = NavyPrimary), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text("Official Score: ${att.score}", color = Color(0xFF34D399), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Correct: ${att.correctAnswers} • Wrong: ${att.wrongAnswers} • Skipped: ${att.skippedQuestions}",
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                }
                itemsIndexed(res.questions, key = { _, q -> q.id }) { idx, q ->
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
                        selectedOption = res.userAnswers[q.id.toString()],
                        revealAnswer = true,
                        onSelectOption = {}
                    )
                }
            }
        }
        return
    }

    // Merit List Screen
    meritView?.let { m ->
        BackHandler { meritView = null }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Merit List") },
                    navigationIcon = {
                        IconButton(onClick = { meritView = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!m.published) {
                    item {
                        Text("Merit list publishes the day after the exam.", color = SlateMuted)
                    }
                } else {
                    m.myRank?.let { rank ->
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = EmeraldContainer), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Text("Your Merit Position: #$rank", modifier = Modifier.padding(14.dp), fontWeight = FontWeight.Bold, color = Color(0xFF065F46))
                            }
                        }
                    }
                    items(m.meritList, key = { it.rank }) { row ->
                        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("#${row.rank}", fontWeight = FontWeight.Bold, color = NavyPrimary, modifier = Modifier.width(42.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(row.name, fontWeight = FontWeight.SemiBold)
                                    Text("Correct: ${row.correctAnswers} • Wrong: ${row.wrongAnswers}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                }
                                Text("${row.score}", fontWeight = FontWeight.Bold, color = EmeraldSecondary)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    BackHandler(enabled = selectedCategory != null || selectedSubject != null) {
        message = null
        if (selectedSubject != null) {
            selectedSubject = null
            examList = null
        } else {
            selectedCategory = null
            subjects = emptyList()
        }
    }

    // Browse Live Exam Categories -> Subjects -> Exam List
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(selectedSubject?.name ?: selectedCategory?.name ?: "Live Exams (Online)", maxLines = 1)
                },
                navigationIcon = {
                    if (selectedCategory != null || selectedSubject != null) {
                        IconButton(onClick = {
                            message = null
                            if (selectedSubject != null) {
                                selectedSubject = null
                                examList = null
                            } else {
                                selectedCategory = null
                                subjects = emptyList()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            message?.let {
                Surface(color = NavyContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(it, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = NavyPrimary)
                }
            }

            when {
                selectedCategory == null -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(categories, key = { it.id }) { cat ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedCategory = cat
                                    scope.launch {
                                        isLoading = true
                                        when (val r = repository.fetchLiveExamSubjects(cat.id)) {
                                            is ApiResult.Success -> subjects = r.data
                                            is ApiResult.Error -> message = r.message
                                        }
                                        isLoading = false
                                    }
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Timer, contentDescription = null, tint = AmberTertiary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${cat.todayExamCount} live today", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = SlateMuted)
                                }
                            }
                        }
                    }
                }

                selectedSubject == null -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(subjects, key = { it.id }) { sub ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (sub.isLocked) {
                                        message = "Subject locked. Purchase a course to unlock live exams."
                                        onOpenCourses()
                                    } else {
                                        selectedSubject = sub
                                        scope.launch {
                                            isLoading = true
                                            when (val r = repository.fetchLiveExamsList(sub.id)) {
                                                is ApiResult.Success -> examList = r.data
                                                is ApiResult.Error -> message = r.message
                                            }
                                            isLoading = false
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sub.name, style = MaterialTheme.typography.titleMedium)
                                        Text("${sub.todayExamCount} live today", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    if (sub.isLocked) StatusChip("Locked", ErrorContainer, ErrorRed)
                                    else Icon(Icons.Default.ChevronRight, contentDescription = null, tint = SlateMuted)
                                }
                            }
                        }
                    }
                }

                else -> {
                    val data = examList
                    TabRow(selectedTabIndex = listTab) {
                        Tab(selected = listTab == 0, onClick = { listTab = 0 }, text = { Text("Today") })
                        Tab(selected = listTab == 1, onClick = { listTab = 1 }, text = { Text("Routine") })
                        Tab(selected = listTab == 2, onClick = { listTab = 2 }, text = { Text("Archive") })
                        Tab(selected = listTab == 3, onClick = { listTab = 3 }, text = { Text("Syllabus") })
                    }

                    if (listTab == 3) {
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            if (data?.syllabus.isNullOrBlank()) {
                                Text("No syllabus published yet.", color = SlateMuted)
                            } else {
                                RichHtmlView(html = data!!.syllabus!!)
                            }
                        }
                    } else {
                        val itemsList = when (listTab) {
                            0 -> data?.today.orEmpty()
                            1 -> data?.upcoming.orEmpty()
                            else -> data?.archive.orEmpty()
                        }
                        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (itemsList.isEmpty()) {
                                item { Text("No exams in this section.", color = SlateMuted) }
                            }
                            items(itemsList, key = { it.id }) { exam ->
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(exam.liveAt, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                                            if (exam.isLocked) StatusChip("Locked", ErrorContainer, ErrorRed)
                                            else if (exam.hasAttempted) StatusChip("Attempted", EmeraldContainer, Color(0xFF065F46))
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(exam.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${exam.questionsCount} Qs • ${exam.duration} min • ${exam.marks} Marks" +
                                                if (exam.negativeMarks > 0) " • -${exam.negativeMarks}% Neg" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateMuted
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (listTab == 0 && !exam.isLocked && !exam.hasAttempted) {
                                                Button(onClick = { beginLiveExam(exam.slug) }) { Text("Begin Exam") }
                                            }
                                            if (listTab == 2) {
                                                OutlinedButton(onClick = {
                                                    if (!session.isLoggedIn) {
                                                        onRequireLogin()
                                                    } else {
                                                        scope.launch {
                                                            isLoading = true
                                                            when (val r = repository.fetchLiveExamResult(exam.slug)) {
                                                                is ApiResult.Success -> resultView = r.data
                                                                is ApiResult.Error -> message = r.message
                                                            }
                                                            isLoading = false
                                                        }
                                                    }
                                                }) { Text("Result & Qs") }
                                                OutlinedButton(onClick = {
                                                    scope.launch {
                                                        isLoading = true
                                                        when (val r = repository.fetchLiveExamMeritList(exam.slug)) {
                                                            is ApiResult.Success -> meritView = r.data
                                                            is ApiResult.Error -> message = r.message
                                                        }
                                                        isLoading = false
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
    // Prevent screenshots & screen recording during Live Exams
    SecureScreenEffect(enabled = true)

    val exam = startData.liveExam ?: return
    val scope = rememberCoroutineScope()
    val totalSeconds = (exam.duration.coerceAtLeast(1)) * 60
    var remainingSeconds by remember { mutableIntStateOf((totalSeconds - startData.elapsed).coerceAtLeast(0)) }
    val answers = remember { mutableStateMapOf<Int, String>() }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var confirmDialog by remember { mutableStateOf(false) }

    fun doSubmit() {
        if (isSubmitting) return
        scope.launch {
            isSubmitting = true
            errorMsg = null
            val timeTaken = (totalSeconds - remainingSeconds).coerceAtLeast(0)
            when (val res = repository.submitLiveExam(exam.id, answers.toMap(), timeTaken)) {
                is ApiResult.Success -> onSubmitted(res.data.message)
                is ApiResult.Error -> {
                    errorMsg = res.message
                    isSubmitting = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        while (remainingSeconds > 0 && !isSubmitting) {
            delay(1000L)
            remainingSeconds--
        }
        if (remainingSeconds <= 0 && !isSubmitting) {
            doSubmit()
        }
    }

    BackHandler {
        if (!isSubmitting) confirmDialog = true
    }

    if (confirmDialog) {
        AlertDialog(
            onDismissRequest = { confirmDialog = false },
            title = { Text("Submit Live Exam?") },
            text = { Text("Answered ${answers.size} of ${startData.questions.size} questions. Once submitted, you cannot retake this Live Exam.") },
            confirmButton = {
                Button(onClick = { confirmDialog = false; doSubmit() }) { Text("Confirm Submit") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDialog = false }) { Text("Keep Answering") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(exam.topic, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    StatusChip(
                        text = ExamGrader.formatDuration(remainingSeconds),
                        containerColor = if (remainingSeconds < 60) ErrorContainer else NavyContainer,
                        contentColor = if (remainingSeconds < 60) ErrorRed else NavyPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { confirmDialog = true }, enabled = !isSubmitting) {
                        Text(if (isSubmitting) "..." else "Submit")
                    }
                    Spacer(Modifier.width(8.dp))
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            errorMsg?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(12.dp))
            }
            if (startData.questions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No questions found for this live exam.", color = SlateMuted)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp)) {
                    itemsIndexed(startData.questions, key = { _, q -> q.id }) { idx, q ->
                        InteractiveMcqCard(
                            index = idx + 1,
                            questionText = q.question,
                            htmlFallback = q.html,
                            option1 = q.answer1,
                            option2 = q.answer2,
                            option3 = q.answer3,
                            option4 = q.answer4,
                            correctAnswer = null,
                            explanation = null,
                            selectedOption = answers[q.id],
                            revealAnswer = false,
                            onSelectOption = { opt -> answers[q.id] = opt }
                        )
                    }
                }
            }
        }
    }
}
