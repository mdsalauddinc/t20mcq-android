package com.t20mcq.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.unit.sp
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.data.local.entity.LiveExamEntity
import com.t20mcq.app.data.local.entity.LiveExamQuestionEntity
import com.t20mcq.app.data.local.entity.LiveExamSubjectEntity
import com.t20mcq.app.data.remote.dto.QuestionDto
import com.t20mcq.app.data.remote.dto.StartLiveExamResponse
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.*
import com.t20mcq.app.ui.theme.*
import com.t20mcq.app.util.ExamGrader
import com.t20mcq.app.util.LocalGradeResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Offline-First Live MCQ Screen:
 * - Works 100% OFFLINE for: Subjects, Routine, Archive (/result, /merit-list, /retake ->
 *   Start Exam, ⏳ Time Remaining:, Submit Answers), Favourites (Fav), and Syllabus!
 * - ONLY attending Today's active Live Exam (and Login/Register) requires internet.
 */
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
    val scope = rememberCoroutineScope()
    val subjects by repository.observeLiveExamSubjects().collectAsState(initial = emptyList())

    var selectedSubject by remember { mutableStateOf<LiveExamSubjectEntity?>(null) }
    var tab by remember { mutableIntStateOf(0) } // 0=Live, 1=Routine, 2=Archive, 3=Fav, 4=Syllabus

    var activeLiveSession by remember { mutableStateOf<StartLiveExamResponse?>(null) }
    var archiveResultExam by remember { mutableStateOf<LiveExamEntity?>(null) }
    var archiveMeritExam by remember { mutableStateOf<LiveExamEntity?>(null) }
    var archiveRetakeExam by remember { mutableStateOf<LiveExamEntity?>(null) }

    var isBusy by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var showOnlineRequiredDialog by remember { mutableStateOf(false) }

    fun beginTodayLiveExam(slug: String) {
        if (!isOnline) {
            showOnlineRequiredDialog = true
            return
        }
        if (!session.isLoggedIn) {
            onRequireLogin()
            return
        }
        scope.launch {
            isBusy = true
            statusBanner = null
            when (val res = repository.startLiveExam(slug)) {
                is ApiResult.Success -> activeLiveSession = res.data
                is ApiResult.Error -> statusBanner = res.message
            }
            isBusy = false
        }
    }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            isBusy = true
            repository.refreshLiveExamCatalogIfOnline(true)
            isBusy = false
        }
    }

    LaunchedEffect(initialExamSlug) {
        if (!initialExamSlug.isNullOrBlank()) {
            beginTodayLiveExam(initialExamSlug)
        }
    }

    if (showOnlineRequiredDialog) {
        AlertDialog(
            onDismissRequest = { showOnlineRequiredDialog = false },
            icon = { Icon(Icons.Default.WifiOff, null, tint = WebRed600) },
            title = { Text("Internet Required for Live Exam") },
            text = {
                Text("Attending Today's Live Exam requires an active internet connection.\n\nRoutine, Archive (Result, Merit List & Retake), Favourites, and Syllabus all work 100% offline!")
            },
            confirmButton = {
                Button(onClick = { showOnlineRequiredDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = WebBlue600)) {
                    Text("OK")
                }
            }
        )
    }

    // 1. Online Today's Live Exam Arena (FLAG_SECURE protected)
    activeLiveSession?.let { startData ->
        OnlineLiveExamRunner(
            startData = startData,
            repository = repository,
            onSubmitted = { msg -> activeLiveSession = null; statusBanner = msg },
            onExit = { activeLiveSession = null }
        )
        return
    }

    // 2. Offline Archive Result Screen (/result)
    archiveResultExam?.let { exam ->
        ArchiveResultOfflineScreen(
            exam = exam,
            repository = repository,
            isOnline = isOnline,
            onBack = { archiveResultExam = null }
        )
        return
    }

    // 3. Offline Archive Merit List Screen (/merit-list)
    archiveMeritExam?.let { exam ->
        ArchiveMeritOfflineScreen(
            exam = exam,
            repository = repository,
            isOnline = isOnline,
            onBack = { archiveMeritExam = null }
        )
        return
    }

    // 4. Offline Archive Retake Screen (/retake -> Start Exam -> ⏳ Time Remaining: -> Submit Answers)
    archiveRetakeExam?.let { exam ->
        ArchiveRetakeOfflineScreen(
            exam = exam,
            repository = repository,
            isOnline = isOnline,
            onBack = { archiveRetakeExam = null }
        )
        return
    }

    BackHandler {
        if (selectedSubject != null) {
            selectedSubject = null
            statusBanner = null
        } else {
            onBack()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selectedSubject?.name ?: "Live MCQ", fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectedSubject != null) {
                            selectedSubject = null
                            statusBanner = null
                        } else {
                            onBack()
                        }
                    }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (!isOnline) {
                        StatusChip("Offline", WebAmber100, WebAmber800)
                        Spacer(Modifier.width(8.dp))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = WebRed600)
            statusBanner?.let {
                Surface(color = Color(0xFFDBEAFE), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text(it, color = WebBlue600, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                }
            }

            if (selectedSubject == null) {
                if (subjects.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                if (isBusy) {
                                    CircularProgressIndicator(color = WebRed600)
                                    Spacer(Modifier.height(10.dp))
                                    Text("Loading Live MCQ Subjects...", color = WebTextGray500)
                                } else {
                                    Text(
                                        if (isOnline) "Tap Refresh to load Live MCQ subjects."
                                        else "Connect once while online to sync Live MCQ Routine, Archive & Syllabus for offline use.",
                                        color = WebTextGray700
                                    )
                                    if (isOnline) {
                                        Spacer(Modifier.height(12.dp))
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    isBusy = true
                                                    repository.refreshLiveExamCatalogIfOnline(true)
                                                    isBusy = false
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = WebRed600)
                                        ) { Text("Refresh Now") }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(subjects, key = { it.id }) { sub ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (sub.isLocked) {
                                        statusBanner = "Subject locked. Enroll in a course to unlock."
                                        onOpenCourses()
                                    } else {
                                        selectedSubject = sub
                                        tab = 0
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = WebCardWhite)
                            ) {
                                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlayCircleOutline, null, tint = if (sub.isLocked) WebTextGray500 else WebRed600)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sub.name, style = MaterialTheme.typography.titleMedium, color = WebTextGray900)
                                        Text("${sub.todayExamCount} live today • Routine & Archive offline", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                    }
                                    if (sub.isLocked) StatusChip("Locked", WebRed100, WebRed600)
                                    else Icon(Icons.Default.ChevronRight, null, tint = WebTextGray500)
                                }
                            }
                        }
                    }
                }
            } else {
                val sub = selectedSubject!!
                val todayList by repository.observeTodayLiveExams(sub.id).collectAsState(initial = emptyList())
                val routineList by repository.observeLiveExamRoutine(sub.id).collectAsState(initial = emptyList())
                val archiveList by repository.observeArchiveLiveExams(sub.id).collectAsState(initial = emptyList())
                val favList by repository.observeFavouriteLiveExamQuestions(sub.id).collectAsState(initial = emptyList())

                ScrollableTabRow(
                    selectedTabIndex = tab,
                    containerColor = WebCardWhite,
                    edgePadding = 8.dp
                ) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Live (${todayList.size})") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Routine (${routineList.size})") })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Archive (${archiveList.size})") })
                    Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Fav (${favList.size})") })
                    Tab(selected = tab == 4, onClick = { tab = 4 }, text = { Text("Syllabus") })
                }

                when (tab) {
                    // 0. TODAY'S LIVE EXAMS (Attending requires internet!)
                    0 -> {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (todayList.isEmpty()) {
                                item {
                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                        Text("No live exam scheduled for today in this subject. Check Routine or practice Archive offline!", color = WebTextGray500, modifier = Modifier.padding(18.dp))
                                    }
                                }
                            }
                            items(todayList, key = { it.id }) { exam ->
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            StatusChip("LIVE TODAY • ${exam.duration} MIN", WebRed50, WebRed600)
                                            if (exam.hasAttempted) StatusChip("Attempted", WebGreen50, Color(0xFF065F46))
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(exam.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        exam.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
                                        Spacer(Modifier.height(6.dp))
                                        Text("${exam.questionsCount} Qs • ${exam.marks} Marks • Pass: ${exam.passingMarks}" + if (exam.negativeMarks > 0) " • -${exam.negativeMarks}%" else "", style = MaterialTheme.typography.bodySmall, color = WebTextGray700)
                                        Spacer(Modifier.height(10.dp))
                                        if (exam.isLocked) {
                                            Button(onClick = onOpenCourses, colors = ButtonDefaults.buttonColors(containerColor = WebTileGray100, contentColor = WebTextGray500), modifier = Modifier.fillMaxWidth()) {
                                                Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Locked (Paid)")
                                            }
                                        } else if (!exam.hasAttempted) {
                                            Button(
                                                onClick = { beginTodayLiveExam(exam.slug) },
                                                colors = ButtonDefaults.buttonColors(containerColor = WebRed600),
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text(if (isOnline) "Start Exam (Online)" else "Start Exam (Internet Required)", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. ROUTINE (100% OFFLINE!)
                    1 -> {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (routineList.isEmpty()) {
                                item {
                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                        Text("No upcoming exams in the routine yet.", color = WebTextGray500, modifier = Modifier.padding(18.dp))
                                    }
                                }
                            }
                            items(routineList, key = { it.id }) { exam ->
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        StatusChip("Date: ${exam.liveAt}", Color(0xFFDBEAFE), WebBlue600)
                                        Spacer(Modifier.height(6.dp))
                                        Text(exam.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        exam.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
                                        Spacer(Modifier.height(4.dp))
                                        Text("${exam.marks} Marks • ${exam.duration} min • Pass: ${exam.passingMarks}", style = MaterialTheme.typography.bodySmall, color = WebTextGray700)
                                    }
                                }
                            }
                        }
                    }

                    // 2. ARCHIVE: Result, Merit List & Retake (ALL 100% OFFLINE!)
                    2 -> {
                        LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (archiveList.isEmpty()) {
                                item {
                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                        Text("No archived exams yet in this subject.", color = WebTextGray500, modifier = Modifier.padding(18.dp))
                                    }
                                }
                            }
                            items(archiveList, key = { it.id }) { exam ->
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(exam.liveAt, style = MaterialTheme.typography.labelSmall, color = WebTextGray500)
                                            if (exam.isArchiveSynced) StatusChip("Offline Ready", WebGreen50, Color(0xFF065F46))
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(exam.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${exam.questionsCount} Qs • ${exam.duration} min • ${exam.marks} Marks" + if (exam.negativeMarks > 0) " • -${exam.negativeMarks}%" else "", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                                        Spacer(Modifier.height(10.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                            OutlinedButton(
                                                onClick = { archiveResultExam = exam },
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                            ) { Text("Result", fontSize = 12.sp) }

                                            OutlinedButton(
                                                onClick = { archiveMeritExam = exam },
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                            ) { Text("Merit List", fontSize = 12.sp) }

                                            Button(
                                                onClick = { archiveRetakeExam = exam },
                                                colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                                                modifier = Modifier.weight(1f),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                                            ) { Text("Retake", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. FAVOURITES (100% OFFLINE!)
                    3 -> {
                        LazyColumn(contentPadding = PaddingValues(14.dp)) {
                            if (favList.isEmpty()) {
                                item {
                                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                        Text("No favourite questions yet. Tap the bookmark icon on any Archive Result or Retake question to save it here for offline revision!", color = WebTextGray500, modifier = Modifier.padding(18.dp))
                                    }
                                }
                            }
                            itemsIndexed(favList, key = { _, q -> q.id }) { idx, q ->
                                InteractiveMcqCard(
                                    index = idx + 1,
                                    questionText = q.question, htmlFallback = q.html,
                                    option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                                    correctAnswer = q.correctAnswer, explanation = q.explanation,
                                    selectedOption = q.userAnswer, revealAnswer = true, isBookmarked = q.isFavourite,
                                    onSelectOption = {},
                                    onToggleBookmark = { scope.launch { repository.toggleLiveExamFavourite(q.id, q.isFavourite) } }
                                )
                            }
                        }
                    }

                    // 4. SYLLABUS (100% OFFLINE!)
                    else -> {
                        LazyColumn(contentPadding = PaddingValues(14.dp)) {
                            item {
                                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text("Syllabus — ${sub.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(10.dp))
                                        RichHtmlView(html = sub.syllabus?.takeIf { it.isNotBlank() } ?: "No syllabus uploaded yet for this subject.")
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
private fun ArchiveResultOfflineScreen(
    exam: LiveExamEntity,
    repository: T20Repository,
    isOnline: Boolean,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val questions by repository.observeLiveExamQuestions(exam.id).collectAsState(initial = emptyList())
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(exam.id, isOnline) {
        if (!exam.isArchiveSynced && isOnline) {
            loading = true
            repository.ensureLiveExamArchiveLoaded(exam.id, true)
            loading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Result • ${exam.topic}", maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        if (loading && questions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WebBlue600)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp)) {
                if (exam.hasAttempted && exam.attemptScore != null) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = WebIndigo600), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Your Official Result", color = Color(0xFFA7F3D0), fontWeight = FontWeight.Bold)
                                Text("Score: ${exam.attemptScore} / ${exam.marks}", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                                Text("Correct: ${exam.attemptCorrect ?: 0} • Wrong: ${exam.attemptWrong ?: 0} • Skipped: ${exam.attemptSkipped ?: 0}", color = Color(0xFFE0E7FF))
                            }
                        }
                    }
                }
                if (questions.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                            Text(
                                if (isOnline) "No questions found for this archived exam."
                                else "This archive exam hasn't finished syncing offline yet. Connect once to sync it.",
                                color = WebTextGray500,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                }
                itemsIndexed(questions, key = { _, q -> q.id }) { idx, q ->
                    InteractiveMcqCard(
                        index = idx + 1,
                        questionText = q.question, htmlFallback = q.html,
                        option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                        correctAnswer = q.correctAnswer, explanation = q.explanation,
                        selectedOption = q.userAnswer, revealAnswer = true, isBookmarked = q.isFavourite,
                        onSelectOption = {},
                        onToggleBookmark = { scope.launch { repository.toggleLiveExamFavourite(q.id, q.isFavourite) } }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveMeritOfflineScreen(
    exam: LiveExamEntity,
    repository: T20Repository,
    isOnline: Boolean,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val rows by repository.observeLiveExamMeritRows(exam.id).collectAsState(initial = emptyList())
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(exam.id, isOnline) {
        if (!exam.isArchiveSynced && isOnline) {
            loading = true
            repository.ensureLiveExamArchiveLoaded(exam.id, true)
            loading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Merit List • ${exam.topic}", maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        if (loading && rows.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WebBlue600)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val myRow = rows.firstOrNull { it.isMe }
                if (myRow != null) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = WebGreen50), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("🏆 Your Position: #${myRow.rank} (Score: ${myRow.score})", fontWeight = FontWeight.Bold, color = Color(0xFF065F46), modifier = Modifier.padding(14.dp))
                        }
                    }
                }
                if (rows.isEmpty()) {
                    item {
                        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                            Text("No merit list entries available yet for this exam.", color = WebTextGray500, modifier = Modifier.padding(18.dp))
                        }
                    }
                }
                items(rows, key = { it.rowKey }) { r ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = if (r.isMe) Color(0xFFEFF6FF) else WebCardWhite),
                        border = if (r.isMe) BorderStroke(1.dp, WebBlue500) else null
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${r.rank}", fontWeight = FontWeight.Black, color = WebIndigo600, modifier = Modifier.width(42.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.name, fontWeight = FontWeight.SemiBold, color = WebTextGray900)
                                Text("Correct: ${r.correctAnswers} • Wrong: ${r.wrongAnswers}", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                            }
                            Text("${r.score}", fontWeight = FontWeight.Bold, color = WebGreen500)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full 100% OFFLINE Archive Retake Exam Screen:
 * Intro Card -> "Start Exam" button -> Live "⏳ Time Remaining: MM:SS" countdown -> "Submit Answers" -> Instant Result & Review!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveRetakeOfflineScreen(
    exam: LiveExamEntity,
    repository: T20Repository,
    isOnline: Boolean,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val questions by repository.observeLiveExamQuestions(exam.id).collectAsState(initial = emptyList())
    var loading by remember { mutableStateOf(false) }
    var examStarted by remember { mutableStateOf(false) }

    val totalSeconds = exam.duration.coerceAtLeast(1) * 60
    var remainingSeconds by remember(exam.id) { mutableIntStateOf(totalSeconds) }
    val selectedAnswers = remember(exam.id) { mutableStateMapOf<Int, String>() }
    var gradeResult by remember(exam.id) { mutableStateOf<LocalGradeResult?>(null) }
    var showConfirmSubmit by remember { mutableStateOf(false) }

    LaunchedEffect(exam.id, isOnline) {
        if (!exam.isArchiveSynced && isOnline) {
            loading = true
            repository.ensureLiveExamArchiveLoaded(exam.id, true)
            loading = false
        }
    }

    fun submitAnswers() {
        if (gradeResult != null) return
        scope.launch {
            val dtoList = questions.map {
                QuestionDto(it.id, null, null, null, it.question, it.answer1, it.answer2, it.answer3, it.answer4, it.correctAnswer, it.explanation, it.title, it.html)
            }
            gradeResult = repository.gradeAndSaveOfflineAttempt(
                type = "ARCHIVE_RETAKE",
                refId = exam.id,
                title = "Retake: ${exam.topic}",
                questions = dtoList,
                selectedAnswers = selectedAnswers.toMap(),
                negativeMarksPct = exam.negativeMarks,
                timeTakenSeconds = (totalSeconds - remainingSeconds).coerceAtLeast(0)
            )
        }
    }

    LaunchedEffect(examStarted, gradeResult) {
        if (examStarted && gradeResult == null) {
            while (remainingSeconds > 0 && gradeResult == null) {
                delay(1000L)
                remainingSeconds--
            }
            if (remainingSeconds <= 0 && gradeResult == null) submitAnswers()
        }
    }

    BackHandler {
        if (examStarted && gradeResult == null) showConfirmSubmit = true else onBack()
    }

    if (showConfirmSubmit) {
        AlertDialog(
            onDismissRequest = { showConfirmSubmit = false },
            title = { Text("Submit Answers?") },
            text = { Text("You answered ${selectedAnswers.size} of ${questions.size} questions. Ready to check your score?") },
            confirmButton = {
                Button(onClick = { showConfirmSubmit = false; submitAnswers() }, colors = ButtonDefaults.buttonColors(containerColor = WebBlue600)) {
                    Text("Submit Answers")
                }
            },
            dismissButton = { TextButton(onClick = { showConfirmSubmit = false }) { Text("Keep Answering") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Retake • ${exam.topic}", maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (examStarted && gradeResult == null) showConfirmSubmit = true else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Sticky countdown timer bar when exam is running
            if (examStarted && gradeResult == null) {
                Surface(color = if (remainingSeconds < 60) WebRed50 else Color(0xFFEFF6FF), shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⏳ Time Remaining: ${ExamGrader.formatDuration(remainingSeconds)}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = if (remainingSeconds < 60) WebRed600 else WebBlue600
                        )
                        Button(
                            onClick = { showConfirmSubmit = true },
                            colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                            shape = RoundedCornerShape(8.dp)
                        ) { Text("Submit Answers", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }

            if (loading && questions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = WebBlue600)
                }
            } else if (!examStarted) {
                // Pre-Exam Start Card ("Start Exam" — works 100% offline!)
                Box(modifier = Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(22.dp)) {
                            StatusChip("ARCHIVE RETAKE • OFFLINE READY", WebGreen50, Color(0xFF065F46))
                            Spacer(Modifier.height(10.dp))
                            Text(exam.topic, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            exam.description?.let { Spacer(Modifier.height(4.dp)); Text(it, style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
                            Spacer(Modifier.height(14.dp))
                            Text("• Questions: ${questions.size.takeIf { it > 0 } ?: exam.questionsCount}", color = WebTextGray800)
                            Text("• Duration: ${exam.duration} Minutes", color = WebTextGray800)
                            Text("• Marks: ${exam.marks} (Pass: ${exam.passingMarks})", color = WebTextGray800)
                            if (exam.negativeMarks > 0) Text("• Negative Marking: -${exam.negativeMarks}%", color = WebRed600, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = {
                                    if (questions.isNotEmpty()) {
                                        remainingSeconds = totalSeconds
                                        selectedAnswers.clear()
                                        gradeResult = null
                                        examStarted = true
                                    }
                                },
                                enabled = questions.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (questions.isNotEmpty()) "Start Exam" else "Syncing Questions...", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(14.dp)) {
                    gradeResult?.let { res ->
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = WebIndigo600), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Text("Retake Completed! (Offline Graded)", color = Color(0xFFA7F3D0), fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text("Score: ${res.score} / ${res.totalQuestions} (${res.percentage}%)", color = Color.White, style = MaterialTheme.typography.headlineMedium)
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
                            selectedOption = selectedAnswers[q.id],
                            revealAnswer = gradeResult != null,
                            isBookmarked = if (gradeResult != null) q.isFavourite else null,
                            onSelectOption = { opt -> if (gradeResult == null) selectedAnswers[q.id] = opt },
                            onToggleBookmark = if (gradeResult != null) {
                                { scope.launch { repository.toggleLiveExamFavourite(q.id, q.isFavourite) } }
                            } else null
                        )
                    }

                    if (gradeResult == null && questions.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { showConfirmSubmit = true },
                                colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Submit Answers", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnlineLiveExamRunner(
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
            title = { Text("Submit Answers?") },
            text = { Text("Answered ${answers.size} of ${startData.questions.size} questions.") },
            confirmButton = { Button(onClick = { confirm = false; submit() }, colors = ButtonDefaults.buttonColors(containerColor = WebRed600)) { Text("Submit Answers") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(exam.topic, maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onExit) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Surface(color = WebRed50, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⏳ Time Remaining: ${ExamGrader.formatDuration(remaining)}", fontWeight = FontWeight.ExtraBold, color = WebRed600)
                    Button(onClick = { confirm = true }, enabled = !isSubmitting, colors = ButtonDefaults.buttonColors(containerColor = WebRed600)) {
                        Text("Submit Answers", fontSize = 12.sp)
                    }
                }
            }
            LazyColumn(contentPadding = PaddingValues(14.dp)) {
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
}
