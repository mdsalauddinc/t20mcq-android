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
import coil.compose.AsyncImage
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.data.local.entity.BlogEntity
import com.t20mcq.app.data.remote.dto.CourseDto
import com.t20mcq.app.data.remote.dto.UserDashboardResponse
import com.t20mcq.app.data.remote.dto.VideoDto
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.*
import com.t20mcq.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesScreen(
    repository: T20Repository,
    isOnline: Boolean,
    onGoOfflineStudy: () -> Unit
) {
    if (!isOnline) {
        OnlineOnlyRequiredCard(
            title = "Internet Required for Course Purchase",
            description = "Connect to the internet to browse packages and complete secure bKash / Nagad course enrollment. Your already-downloaded chapters remain accessible offline!",
            onGoOfflineStudy = onGoOfflineStudy
        )
        return
    }

    val context = LocalContext.current
    var courses by remember { mutableStateOf<List<CourseDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        when (val res = repository.fetchCourses()) {
            is ApiResult.Success -> courses = res.data
            is ApiResult.Error -> errorMsg = res.message
        }
        isLoading = false
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Courses & Packages") }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }

            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(courses, key = { it.id }) { course ->
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            course.thumbnail?.let { thumb ->
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = course.title,
                                    modifier = Modifier.fillMaxWidth().height(160.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(course.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                if (course.isEnrolled) StatusChip("Enrolled", EmeraldContainer, Color(0xFF065F46))
                            }
                            course.subtitle?.let {
                                Spacer(Modifier.height(4.dp))
                                Text(it, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                            }
                            Spacer(Modifier.height(8.dp))
                            val effectivePrice = course.salePrice ?: course.price
                            Text(
                                text = "৳${effectivePrice.toInt()} • ${course.validity} days validity",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldSecondary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { openUrlInCustomTab(context, course.purchaseUrl) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (course.isEnrolled) "View / Renew on t20mcq.com" else "Enroll with bKash / Nagad")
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
fun VideosAndBlogScreen(
    repository: T20Repository,
    isOnline: Boolean,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) } // 0=Blogs (Offline Ready), 1=Videos (Online)
    val blogs by repository.observeBlogs().collectAsState(initial = emptyList())
    var selectedBlog by remember { mutableStateOf<BlogEntity?>(null) }
    var videos by remember { mutableStateOf<List<VideoDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            isLoading = true
            repository.syncBlogsForOffline()
            when (val v = repository.fetchVideos()) {
                is ApiResult.Success -> videos = v.data
                is ApiResult.Error -> Unit
            }
            isLoading = false
        }
    }

    selectedBlog?.let { b ->
        BackHandler { selectedBlog = null }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(b.title, maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = { selectedBlog = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp)) {
                item {
                    Text(b.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    RichHtmlView(html = b.body.orEmpty())
                }
            }
        }
        return
    }

    BackHandler(onBack = onBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Videos & Blog") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isOnline) {
                        IconButton(onClick = {
                            scope.launch {
                                isLoading = true
                                repository.syncBlogsForOffline()
                                isLoading = false
                            }
                        }) { Icon(Icons.Default.Sync, contentDescription = "Sync Blogs") }
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Blog (Offline)") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Videos (Online)") })
            }
            if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

            if (tab == 0) {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (blogs.isEmpty()) {
                        item { Text("Sync once while online to read blog articles offline.", color = SlateMuted) }
                    }
                    items(blogs, key = { it.id }) { blog ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { selectedBlog = blog },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(blog.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                blog.createdAt?.let { Text(it.take(10), style = MaterialTheme.typography.bodySmall, color = SlateMuted) }
                            }
                        }
                    }
                }
            } else {
                if (!isOnline) {
                    OnlineOnlyRequiredCard(
                        title = "Internet Needed for Video Lectures",
                        description = "Switch to the Blog tab or Study tab to continue learning offline!"
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(videos, key = { it.id }) { v ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { openUrlInCustomTab(context, v.videoUrl) },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PlayCircleFilled, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(40.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(v.title, style = MaterialTheme.typography.titleMedium)
                                        v.subjectName?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = SlateMuted) }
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
fun ProfileAndHistoryScreen(
    repository: T20Repository,
    session: SessionState,
    isOnline: Boolean,
    onOpenLogin: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var dashboard by remember { mutableStateOf<UserDashboardResponse?>(null) }
    val offlineAttempts by repository.observeOfflineAttempts().collectAsState(initial = emptyList())
    val bookmarks by repository.observeBookmarkedMcqs().collectAsState(initial = emptyList())
    var subTab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Offline History, 2=Bookmarks

    LaunchedEffect(isOnline, session.isLoggedIn) {
        if (isOnline && session.isLoggedIn) {
            when (val r = repository.fetchUserDashboard()) {
                is ApiResult.Success -> dashboard = r.data
                is ApiResult.Error -> Unit
            }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Student Profile") }) }) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Header Card
            Card(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = NavyPrimary)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    if (session.isLoggedIn) {
                        Text(session.user?.name.orEmpty(), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(session.user?.email.orEmpty(), color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        val activeCourses = session.user?.activeCourses.orEmpty()
                        Text(
                            text = if (activeCourses.isEmpty()) "Free Plan (First 2 chapters unlocked)" else "Active Courses: ${activeCourses.size}",
                            color = Color(0xFF34D399),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { scope.launch { repository.logout() } },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text("Sign Out")
                        }
                    } else {
                        Text("Guest Mode", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Sign in with your t20mcq.com account to unlock purchased courses & Live Exams.", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = onOpenLogin) { Text("Login / Register") }
                    }
                }
            }

            TabRow(selectedTabIndex = subTab) {
                Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("Dashboard") })
                Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Offline Tests") })
                Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("Bookmarks (${bookmarks.size})") })
            }

            when (subTab) {
                0 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val perf = dashboard?.performance
                        if (perf != null) {
                            item {
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                        StatItem("Live Exams", "${perf.totalExams}")
                                        StatItem("Avg %", "${perf.averageScore}%")
                                        StatItem("Best %", "${perf.highestScore}%")
                                    }
                                }
                            }
                        }
                        val recent = dashboard?.recentExams.orEmpty()
                        if (recent.isNotEmpty()) {
                            item { Text("Recent Live Exams", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                            items(recent, key = { it.id }) { att ->
                                Card(shape = RoundedCornerShape(12.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(att.topic, fontWeight = FontWeight.SemiBold)
                                            Text("${att.subjectName} • ${att.liveAt}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                        }
                                        Text("${att.score}/${att.totalQuestions}", fontWeight = FontWeight.Bold, color = EmeraldSecondary)
                                    }
                                }
                            }
                        } else {
                            item {
                                Text(
                                    if (!session.isLoggedIn) "Sign in to view your synced Live Exam performance."
                                    else if (!isOnline) "Connect to internet to refresh online Live Exam stats. Check 'Offline Tests' tab for local test history!"
                                    else "No Live Exams taken yet.",
                                    color = SlateMuted
                                )
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (offlineAttempts.isEmpty()) {
                            item { Text("No offline Model Tests or Self Tests taken yet.", color = SlateMuted) }
                        }
                        items(offlineAttempts, key = { it.id }) { att ->
                            Card(shape = RoundedCornerShape(12.dp)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(att.title, fontWeight = FontWeight.SemiBold)
                                        Text("Correct: ${att.correctAnswers} • Wrong: ${att.wrongAnswers} • Skipped: ${att.skippedQuestions}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                                    }
                                    Text("${att.score} (${att.percentage}%)", fontWeight = FontWeight.Bold, color = NavyPrimary)
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp)) {
                        if (bookmarks.isEmpty()) {
                            item { Text("Bookmark any MCQ while practicing to revise it offline here!", color = SlateMuted) }
                        }
                        itemsIndexed(bookmarks, key = { _, q -> q.id }) { idx, q ->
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
                                selectedOption = null,
                                revealAnswer = true,
                                isBookmarked = q.isBookmarked,
                                onSelectOption = {},
                                onToggleBookmark = { scope.launch { repository.toggleBookmark(q.id, q.isBookmarked) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = NavyPrimary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
    }
}
