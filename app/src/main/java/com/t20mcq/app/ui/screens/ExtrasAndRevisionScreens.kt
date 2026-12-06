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
import com.t20mcq.app.data.local.entity.BlogEntity
import com.t20mcq.app.data.remote.dto.CourseDto
import com.t20mcq.app.data.remote.dto.VideoDto
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.*
import com.t20mcq.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RevisionQuestionsScreen(
    status: String, // "CORRECT", "INCORRECT", "SKIPPED"
    title: String,
    repository: T20Repository,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val itemsList by repository.observeRevisionByStatus(status).collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("$title (${itemsList.size})", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp)) {
            if (itemsList.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Nothing found",
                        subtitle = "No $title questions yet. Practice any MCQ, Model Test, Self Test, or Archive Retake and they will appear here.",
                        icon = Icons.Default.Quiz
                    )
                }
            }
            itemsIndexed(itemsList, key = { _, r -> r.questionKey }) { idx, r ->
                InteractiveMcqCard(
                    index = idx + 1,
                    questionText = r.question, htmlFallback = null,
                    option1 = r.answer1, option2 = r.answer2, option3 = r.answer3, option4 = r.answer4,
                    correctAnswer = r.correctAnswer, explanation = r.explanation,
                    selectedOption = r.selectedAnswer, revealAnswer = true,
                    onSelectOption = {}
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerformanceAnalysisScreen(
    repository: T20Repository,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val attempts by repository.observeOfflineAttempts().collectAsState(initial = emptyList())
    val correctCount by repository.observeRevisionCount("CORRECT").collectAsState(initial = 0)
    val incorrectCount by repository.observeRevisionCount("INCORRECT").collectAsState(initial = 0)
    val skippedCount by repository.observeRevisionCount("SKIPPED").collectAsState(initial = 0)
    val totalAnswered = correctCount + incorrectCount
    val accuracy = if (totalAnswered > 0) (correctCount * 100 / totalAnswered) else 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Performance Analysis", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        PerfStat("Accuracy", "$accuracy%", WebCyan500)
                        PerfStat("Correct", "$correctCount", WebGreen500)
                        PerfStat("Wrong", "$incorrectCount", WebRed500)
                        PerfStat("Skipped", "$skippedCount", WebLime500)
                    }
                }
            }
            item { Text("Recent Exam History (${attempts.size})", fontWeight = FontWeight.Bold, color = WebTextGray800) }
            if (attempts.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Nothing found",
                        subtitle = "Take a Model Test, Self Test, or Archive Retake to see your exam history and analytics here.",
                        icon = Icons.Default.Analytics
                    )
                }
            }
            items(attempts, key = { it.id }) { att ->
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(att.title, fontWeight = FontWeight.SemiBold, color = WebTextGray900)
                            Text("Correct: ${att.correctAnswers} • Wrong: ${att.wrongAnswers} • Skipped: ${att.skippedQuestions}", style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
                        }
                        Text("${att.score} (${att.percentage}%)", fontWeight = FontWeight.Bold, color = WebBlue600)
                    }
                }
            }
        }
    }
}

@Composable
private fun PerfStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = WebTextGray500)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(repository: T20Repository, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val bookmarks by repository.observeBookmarkedMcqs().collectAsState(initial = emptyList())
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bookmarked MCQs (${bookmarks.size})", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp)) {
            if (bookmarks.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No bookmarks yet",
                        subtitle = "Tap the bookmark icon on any MCQ while practicing to save it for quick offline revision.",
                        icon = Icons.Default.BookmarkBorder
                    )
                }
            }
            itemsIndexed(bookmarks, key = { _, q -> q.id }) { idx, q ->
                InteractiveMcqCard(
                    index = idx + 1,
                    questionText = q.question, htmlFallback = q.html,
                    option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                    correctAnswer = q.correctAnswer, explanation = q.explanation,
                    selectedOption = null, revealAnswer = true, isBookmarked = q.isBookmarked,
                    onSelectOption = {},
                    onToggleBookmark = { scope.launch { repository.toggleBookmark(q.id, q.isBookmarked) } }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CorrectionsScreen(repository: T20Repository, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val posts by repository.observeCorrectionPosts().collectAsState(initial = emptyList())
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("সংশোধনী পোস্ট", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (posts.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Nothing found",
                        subtitle = "এখনো কোনো সংশোধনী পোস্ট প্রকাশ করা হয়নি।",
                        icon = Icons.Default.FactCheck
                    )
                }
            }
            items(posts, key = { it.id }) { p ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        p.examTopic?.let { StatusChip(it, WebAmber100, WebAmber800); Spacer(Modifier.height(6.dp)) }
                        Text(p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        RichHtmlView(html = p.body.orEmpty())
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlogsScreen(repository: T20Repository, onBack: () -> Unit) {
    val blogs by repository.observeBlogs().collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<BlogEntity?>(null) }

    BackHandler { if (selected != null) selected = null else onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(selected?.title ?: "Blog", maxLines = 1, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { if (selected != null) selected = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        if (selected != null) {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
                item {
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(selected!!.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            RichHtmlView(html = selected!!.body.orEmpty())
                        }
                    }
                }
            }
        } else if (blogs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                EmptyStateCard(
                    title = "Nothing found",
                    subtitle = "No blog articles synced yet.",
                    icon = Icons.Default.Article
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(blogs, key = { it.id }) { b ->
                    Card(modifier = Modifier.fillMaxWidth().clickable { selected = b }, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(b.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            b.createdAt?.let { Text(it.take(10), style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideosScreen(repository: T20Repository, isOnline: Boolean, onBack: () -> Unit, onGoOfflineStudy: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var videos by remember { mutableStateOf<List<VideoDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            isLoading = true; errMsg = null
            when (val r = repository.fetchVideos()) {
                is ApiResult.Success -> videos = r.data
                is ApiResult.Error -> errMsg = r.message
            }
            isLoading = false
        }
    }

    LaunchedEffect(isOnline) { if (isOnline) load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Video Section", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        if (!isOnline) {
            Box(modifier = Modifier.padding(padding)) {
                OnlineOnlyRequiredCard("Internet Required for Videos", "Connect to internet to stream video classes, or study MCQs & Notes offline!", onGoOfflineStudy)
            }
        } else if (isLoading && videos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WebBlue600)
            }
        } else if (videos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                EmptyStateCard(
                    title = "Nothing found",
                    subtitle = errMsg ?: "No videos available yet.",
                    icon = Icons.Default.VideoLibrary,
                    actionLabel = "Retry",
                    onAction = { load() }
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(videos, key = { it.id }) { v ->
                    Card(modifier = Modifier.fillMaxWidth().clickable { openUrlInCustomTab(context, v.videoUrl) }, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PlayCircleFilled, null, tint = WebRed600, modifier = Modifier.size(38.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(v.title, style = MaterialTheme.typography.titleMedium)
                                v.subjectName?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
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
fun CoursesScreen(repository: T20Repository, isOnline: Boolean, onBack: () -> Unit, onGoOfflineStudy: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var courses by remember { mutableStateOf<List<CourseDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var errMsg by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            isLoading = true; errMsg = null
            when (val r = repository.fetchCourses()) {
                is ApiResult.Success -> courses = r.data
                is ApiResult.Error -> errMsg = r.message
            }
            isLoading = false
        }
    }

    LaunchedEffect(isOnline) { if (isOnline) load() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Courses", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        if (!isOnline) {
            Box(modifier = Modifier.padding(padding)) {
                OnlineOnlyRequiredCard(
                    title = "Internet Required for Course Purchase",
                    description = "Connect to the internet to browse packages and complete secure bKash / Nagad enrollment. Your synced MCQs, Notes, Model Tests & Self Tests work offline!",
                    onGoOfflineStudy = onGoOfflineStudy
                )
            }
        } else if (isLoading && courses.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = WebBlue600)
            }
        } else if (courses.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                EmptyStateCard(
                    title = "Nothing found",
                    subtitle = errMsg ?: "No active courses available right now.",
                    icon = Icons.Default.School,
                    actionLabel = "Retry",
                    onAction = { load() }
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(courses, key = { it.id }) { c ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = WebCardWhite)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(c.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (c.isEnrolled) StatusChip("Enrolled", WebGreen50, Color(0xFF065F46))
                            }
                            c.subtitle?.let { Spacer(Modifier.height(4.dp)); Text(it, style = MaterialTheme.typography.bodySmall, color = WebTextGray500) }
                            Spacer(Modifier.height(8.dp))
                            c.feature1?.let { Text("✓ $it", style = MaterialTheme.typography.bodySmall, color = WebTextGray700) }
                            c.feature2?.let { Text("✓ $it", style = MaterialTheme.typography.bodySmall, color = WebTextGray700) }
                            c.feature3?.let { Text("✓ $it", style = MaterialTheme.typography.bodySmall, color = WebTextGray700) }
                            Spacer(Modifier.height(10.dp))
                            val price = c.salePrice ?: c.price
                            Text("৳${price.toInt()} • ${c.validity} days", style = MaterialTheme.typography.titleLarge, color = WebBlue600, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { openUrlInCustomTab(context, c.purchaseUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) { Text("Enroll with bKash / Nagad") }
                        }
                    }
                }
            }
        }
    }
}
