package com.t20mcq.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.data.local.entity.McqQuestionEntity
import com.t20mcq.app.data.remote.dto.HomeResponse
import com.t20mcq.app.data.remote.dto.LiveExamDto
import com.t20mcq.app.data.remote.dto.ScorerDto
import com.t20mcq.app.data.repository.AutoSyncStatus
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.EmptyStateCard
import com.t20mcq.app.ui.components.InteractiveMcqCard
import com.t20mcq.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Exact native Kotlin replica of resources/views/web/mobile-home.blade.php:
 * Top Nav (Menu | T20MCQ | Search + Profile)
 * -> Exam Prep (MCQ, Model Test, Live MCQ, Question Bank)
 * -> Study Section (Self Test, Notes, সংশোধনী পোস্ট, Video Section, Blog, Courses)
 * -> Revision (Correct Answer, Incorrect Answer, Skipped Answer, Performance Analysis)
 * -> Today's Live Exams (Red-50 card with Start Now / Locked)
 * -> Top Scorers (Today / Week / Month podium + View Full Merit List)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: T20Repository,
    session: SessionState,
    isOnline: Boolean,
    syncStatus: AutoSyncStatus,
    onNavigate: (String) -> Unit,
    onStartLiveExam: (String) -> Unit,
    onOpenAuth: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val leftDrawerState = rememberDrawerState(DrawerValue.Closed)
    var showProfileSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<McqQuestionEntity>>(emptyList()) }

    val homeData by repository.observeCachedHome().collectAsState(initial = null)
    var scorerTab by remember { mutableIntStateOf(0) } // 0=Today, 1=Week, 2=Month

    val correctCount by repository.observeRevisionCount("CORRECT").collectAsState(initial = 0)
    val incorrectCount by repository.observeRevisionCount("INCORRECT").collectAsState(initial = 0)
    val skippedCount by repository.observeRevisionCount("SKIPPED").collectAsState(initial = 0)
    val offlineMcqs by repository.observeOfflineMcqCount().collectAsState(initial = 0)

    LaunchedEffect(isOnline, session.token, syncStatus.isLiveConnected) {
        if (isOnline) repository.fetchHome()
    }

    LaunchedEffect(searchQuery) {
        searchResults = if (searchQuery.trim().length >= 2) {
            repository.searchOffline(searchQuery.trim())
        } else emptyList()
    }

    // Right Profile Menu (exact replica of showRightMenu in mobile-home.blade.php)
    if (showProfileSheet) {
        ModalBottomSheet(onDismissRequest = { showProfileSheet = false }, containerColor = WebCardWhite) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text("Profile", style = MaterialTheme.typography.titleLarge, color = WebTextGray900)
                Spacer(Modifier.height(12.dp))
                if (session.isLoggedIn) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(WebTileGray100),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (session.user?.name?.firstOrNull() ?: 'U').uppercase(),
                                fontWeight = FontWeight.Bold,
                                color = WebTextGray700
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(session.user?.name.orEmpty(), fontWeight = FontWeight.Bold, color = WebTextGray900)
                                if (session.user?.activeCourses?.isNotEmpty() == true) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(color = WebAmber100, shape = RoundedCornerShape(4.dp)) {
                                        Text("PREMIUM", fontSize = 9.sp, fontWeight = FontWeight.Black, color = WebAmber800, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                    }
                                }
                            }
                            Text(session.user?.email.orEmpty(), fontSize = 12.sp, color = WebTextGray500)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    ProfileMenuItem("Performance Analysis", Icons.Default.BarChart) { showProfileSheet = false; onNavigate("performance") }
                    ProfileMenuItem("Bookmarks (Offline)", Icons.Default.Bookmark) { showProfileSheet = false; onNavigate("bookmarks") }
                    ProfileMenuItem("Courses & Packages", Icons.Default.ShoppingBag) { showProfileSheet = false; onNavigate("courses") }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                repository.logout()
                                showProfileSheet = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WebRed100, contentColor = WebRed600),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text("Log Out", fontWeight = FontWeight.Bold) }
                } else {
                    ProfileMenuItem("Log in (Google / Email / Phone)", Icons.Default.Login) { showProfileSheet = false; onOpenAuth() }
                    ProfileMenuItem("Register New Account", Icons.Default.PersonAdd) { showProfileSheet = false; onOpenAuth() }
                    ProfileMenuItem("Bookmarks (Offline)", Icons.Default.Bookmark) { showProfileSheet = false; onNavigate("bookmarks") }
                }
                Spacer(Modifier.height(12.dp))
                Surface(color = WebBgGray100, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "${syncStatus.label} • $offlineMcqs MCQs synced offline",
                        fontSize = 11.sp,
                        color = WebTextGray500,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = leftDrawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = WebCardWhite,
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.width(300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // Redesigned Drawer Header with Close Icon
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("T20", fontSize = 24.sp, fontWeight = FontWeight.Black, color = WebBlue600)
                                Text("MCQ", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Color(0xFF059669))
                            }
                            Text(
                                text = if (session.isLoggedIn) session.user?.name.orEmpty() else "Exam & Admission Prep",
                                fontSize = 12.sp,
                                color = WebTextGray500
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = WebBgGray100,
                            modifier = Modifier.size(40.dp).clickable { scope.launch { leftDrawerState.close() } }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Close, contentDescription = "Close Menu", tint = WebTextGray800, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = WebBorderGray200)
                    Spacer(Modifier.height(12.dp))

                    DrawerSectionLabel("EXAM PREP")
                    DrawerRow("Home", Icons.Default.Home, WebBlue600, active = true) { scope.launch { leftDrawerState.close() } }
                    DrawerRow("MCQ Practice", Icons.AutoMirrored.Filled.Assignment, WebBlue500) { scope.launch { leftDrawerState.close() }; onNavigate("mcq") }
                    DrawerRow("Model Test", Icons.Default.Description, WebBlue500) { scope.launch { leftDrawerState.close() }; onNavigate("model_tests") }
                    DrawerRow("Live MCQ", Icons.Default.EventAvailable, WebRed600) { scope.launch { leftDrawerState.close() }; onNavigate("live_exams") }
                    DrawerRow("Question Bank", Icons.Default.MenuBook, WebIndigo600) { scope.launch { leftDrawerState.close() }; onNavigate("question_bank") }

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = WebBorderGray200)
                    Spacer(Modifier.height(10.dp))

                    DrawerSectionLabel("STUDY & REVISION")
                    DrawerRow("Self Test (Offline)", Icons.Default.CheckCircleOutline, Color(0xFF059669)) { scope.launch { leftDrawerState.close() }; onNavigate("self_test") }
                    DrawerRow("Study Notes", Icons.Default.Notes, WebCyan500) { scope.launch { leftDrawerState.close() }; onNavigate("notes") }
                    DrawerRow("সংশোধনী পোস্ট", Icons.Default.FactCheck, WebAmber500) { scope.launch { leftDrawerState.close() }; onNavigate("corrections") }
                    DrawerRow("Bookmarks", Icons.Default.Bookmark, WebAmber500) { scope.launch { leftDrawerState.close() }; onNavigate("bookmarks") }
                    DrawerRow("Performance Analysis", Icons.Default.ShowChart, WebCyan500) { scope.launch { leftDrawerState.close() }; onNavigate("performance") }
                    DrawerRow("Video Section", Icons.Default.VideoLibrary, WebRed500) { scope.launch { leftDrawerState.close() }; onNavigate("videos") }
                    DrawerRow("Blog", Icons.Default.RssFeed, WebTextGray700) { scope.launch { leftDrawerState.close() }; onNavigate("blogs") }
                    DrawerRow("Courses", Icons.Default.School, WebIndigo600) { scope.launch { leftDrawerState.close() }; onNavigate("courses") }

                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = WebBgGray100,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (syncStatus.isSyncing) "Syncing Offline Data • ${syncStatus.percent}%" else "Offline Library Ready",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = WebTextGray900
                            )
                            Text(
                                text = "$offlineMcqs MCQs saved on device",
                                fontSize = 11.sp,
                                color = WebTextGray500
                            )
                        }
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                Surface(color = WebCardWhite, shadowElevation = 2.dp) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = { scope.launch { leftDrawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = WebTextGray700)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("T20", fontSize = 22.sp, fontWeight = FontWeight.Black, color = WebBlue600)
                                Text("MCQ", fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color(0xFF059669))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { showSearchBar = !showSearchBar; if (!showSearchBar) searchQuery = "" }) {
                                    Icon(if (showSearchBar) Icons.Default.Close else Icons.Default.Search, contentDescription = "Search", tint = WebTextGray700)
                                }
                                Box {
                                    IconButton(onClick = { showProfileSheet = true }) {
                                        Icon(Icons.Default.AccountCircle, contentDescription = "Profile", tint = WebTextGray700, modifier = Modifier.size(28.dp))
                                    }
                                    if (session.user?.activeCourses?.isNotEmpty() == true) {
                                        Box(
                                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp)
                                                .size(9.dp).clip(CircleShape).background(WebAmber500)
                                        )
                                    }
                                }
                            }
                        }

                        // Offline / Percentage Sync / Error status bar
                        if (!isOnline) {
                            Surface(color = WebAmber100, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.OfflinePin, null, tint = WebAmber800, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Offline Mode • Study MCQs, Notes, Model Tests, Question Bank, Self Test & Archive offline", fontSize = 11.sp, color = WebAmber800, fontWeight = FontWeight.Medium)
                                }
                            }
                        } else if (syncStatus.isSyncing) {
                            Surface(color = Color(0xFFEFF6FF), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(syncStatus.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = WebBlue600)
                                        Text("${syncStatus.percent}%", fontSize = 12.sp, fontWeight = FontWeight.Black, color = WebBlue600)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { (syncStatus.percent.coerceIn(0, 100) / 100f) },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                                        color = WebBlue600,
                                        trackColor = Color(0xFFDBEAFE)
                                    )
                                }
                            }
                        } else if (syncStatus.errorMessage != null) {
                            Surface(color = WebRed50, modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        syncStatus.errorMessage,
                                        fontSize = 11.sp,
                                        color = WebRed600,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    TextButton(onClick = { scope.launch { repository.initializeAndAutoSync(isOnline) } }) {
                                        Text("Retry", fontWeight = FontWeight.Bold, color = WebRed600)
                                    }
                                }
                            }
                        }

                        if (showSearchBar) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search MCQs offline & online...") },
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            },
            containerColor = WebBgGray100
        ) { padding ->
            if (showSearchBar && searchQuery.trim().length >= 2) {
                val pickedMap = remember { mutableStateMapOf<Int, String>() }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    item {
                        Text("Search Results (${searchResults.size})", fontWeight = FontWeight.Bold, color = WebTextGray800, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    if (searchResults.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Nothing found",
                                subtitle = "No questions matched \"$searchQuery\". Try another keyword.",
                                icon = Icons.Default.SearchOff
                            )
                        }
                    }
                    items(searchResults.size) { idx ->
                        val q = searchResults[idx]
                        val picked = pickedMap[q.id]
                        InteractiveMcqCard(
                            index = idx + 1,
                            questionText = q.question, htmlFallback = q.html,
                            option1 = q.answer1, option2 = q.answer2, option3 = q.answer3, option4 = q.answer4,
                            correctAnswer = q.correctAnswer, explanation = q.explanation,
                            selectedOption = picked, revealAnswer = picked != null,
                            isBookmarked = q.isBookmarked,
                            onSelectOption = { opt ->
                                pickedMap[q.id] = opt
                                scope.launch {
                                    repository.recordPracticeAnswer("MCQ", q.id, q.question, q.answer1, q.answer2, q.answer3, q.answer4, q.correctAnswer, opt, q.explanation)
                                }
                            },
                            onToggleBookmark = { scope.launch { repository.toggleBookmark(q.id, q.isBookmarked) } }
                        )
                    }
                }
                return@Scaffold
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Exam Prep Section (Exact replica of mobile-home.blade.php lines 262-283)
                item {
                    SectionCard(title = "Exam Prep") {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            WebGridTile("MCQ", Icons.AutoMirrored.Filled.Assignment, WebBlue500, Modifier.weight(1f)) { onNavigate("mcq") }
                            WebGridTile("Model Test", Icons.Default.Description, WebBlue500, Modifier.weight(1f)) { onNavigate("model_tests") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            WebGridTile("Live MCQ", Icons.Default.PlayCircleOutline, WebBlue500, Modifier.weight(1f)) { onNavigate("live_exams") }
                            WebGridTile("Question Bank", Icons.Default.Inventory2, WebBlue500, Modifier.weight(1f)) { onNavigate("question_bank") }
                        }
                    }
                }

                // 2. Study Section (Exact replica of mobile-home.blade.php lines 285-313)
                item {
                    SectionCard(title = "Study Section") {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            WebGridTile("Self Test", Icons.Default.CheckCircleOutline, WebTextGray500, Modifier.weight(1f)) { onNavigate("self_test") }
                            WebGridTile("Notes", Icons.Default.Description, WebTextGray500, Modifier.weight(1f)) { onNavigate("notes") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            WebGridTile("সংশোধনী পোস্ট", Icons.Default.FactCheck, WebTextGray500, Modifier.weight(1f)) { onNavigate("corrections") }
                            WebGridTile("Video Section", Icons.Default.PlayCircleOutline, WebTextGray500, Modifier.weight(1f)) { onNavigate("videos") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            WebGridTile("Blog", Icons.Default.EditNote, WebTextGray500, Modifier.weight(1f)) { onNavigate("blogs") }
                            WebGridTile("Courses", Icons.Default.MenuBook, WebTextGray500, Modifier.weight(1f)) { onNavigate("courses") }
                        }
                    }
                }

                // 3. Revision Section (Exact replica of mobile-home.blade.php lines 315-335)
                item {
                    SectionCard(title = "Revision") {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            WebGridTile("Correct Answer" + if (correctCount > 0) " ($correctCount)" else "", Icons.Default.PlaylistAddCheck, WebGreen500, Modifier.weight(1f)) { onNavigate("rev_correct") }
                            WebGridTile("Incorrect Answer" + if (incorrectCount > 0) " ($incorrectCount)" else "", Icons.Default.PlaylistRemove, WebRed500, Modifier.weight(1f)) { onNavigate("rev_incorrect") }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            WebGridTile("Skipped Answer" + if (skippedCount > 0) " ($skippedCount)" else "", Icons.Default.History, WebLime500, Modifier.weight(1f)) { onNavigate("rev_skipped") }
                            WebGridTile("Performance Analysis", Icons.Default.ShowChart, WebCyan500, Modifier.weight(1f)) { onNavigate("performance") }
                        }
                    }
                }

                // 4. Today's Live Exams (Exact replica of mobile-home.blade.php lines 337-388)
                val todayExams = homeData?.todayLiveExams.orEmpty()
                if (todayExams.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = WebRed50),
                            border = BorderStroke(1.dp, WebRed100),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(WebRed500))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Today's Live Exams", fontSize = 17.sp, fontWeight = FontWeight.Black, color = WebTextGray900)
                                    }
                                    Text(
                                        "View All",
                                        color = WebRed600,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { onNavigate("live_exams") }
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                todayExams.forEach { exam ->
                                    WebTodayLiveExamCard(
                                        exam = exam,
                                        onStart = { onStartLiveExam(exam.slug) },
                                        onLocked = { onNavigate("courses") }
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                    }
                }

                // 5. Top Scorers (Exact replica of mobile-home.blade.php lines 390-430)
                val topScorers = homeData?.topScorers
                val hasAnyScorers = topScorers != null && (
                    topScorers.daily.isNotEmpty() || topScorers.weekly.isNotEmpty() || topScorers.monthly.isNotEmpty()
                )
                val scorers = when (scorerTab) {
                    0 -> topScorers?.daily.orEmpty()
                    1 -> topScorers?.weekly.orEmpty()
                    else -> topScorers?.monthly.orEmpty()
                }
                if (hasAnyScorers) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, WebAmber100),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.linearGradient(listOf(WebAmber50, WebCardWhite, Color(0xFFEEF2FF))))
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("🏆 Top Scorers", fontSize = 17.sp, fontWeight = FontWeight.Black, color = WebTextGray900)
                                    Surface(shape = RoundedCornerShape(8.dp), color = WebCardWhite, border = BorderStroke(1.dp, WebBorderGray200)) {
                                        Row(modifier = Modifier.padding(3.dp)) {
                                            listOf("Today", "Week", "Month").forEachIndexed { idx, lbl ->
                                                val active = scorerTab == idx
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (active) WebIndigo600 else Color.Transparent,
                                                    modifier = Modifier.clickable { scorerTab = idx }
                                                ) {
                                                    Text(
                                                        lbl,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (active) Color.White else WebTextGray500,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                if (scorers.isEmpty()) {
                                    Text(
                                        "Nothing found for this period yet.",
                                        fontSize = 13.sp,
                                        color = WebTextGray500,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    scorers.forEach { s -> TopScorerRow(s) }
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
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = WebCardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = WebTextGray800)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun WebGridTile(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = WebTileGray100,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = WebTextGray900, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun WebTodayLiveExamCard(exam: LiveExamDto, onStart: () -> Unit, onLocked: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = WebCardWhite,
        border = BorderStroke(1.dp, WebRed50),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("LIVE ALL DAY", fontSize = 11.sp, fontWeight = FontWeight.Black, color = WebRed500)
                Surface(color = WebTextGray900, shape = RoundedCornerShape(6.dp)) {
                    Text("${exam.duration} MIN", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(exam.topic, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WebTextGray900)
            exam.subjectName?.let { Text(it, fontSize = 12.sp, color = WebTextGray500) }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ExamMiniChip("${exam.questionsCount} Qs")
                ExamMiniChip("${exam.marks} Marks")
                ExamMiniChip("Pass: ${exam.passingMarks}")
                if (exam.negativeMarks > 0) ExamMiniChip("-${exam.negativeMarks}%")
            }
            Spacer(Modifier.height(10.dp))
            if (exam.isLocked) {
                Button(
                    onClick = onLocked,
                    colors = ButtonDefaults.buttonColors(containerColor = WebTileGray100, contentColor = WebTextGray500),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Lock, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Locked", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = onStart,
                    colors = ButtonDefaults.buttonColors(containerColor = WebRed600, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (exam.hasAttempted) "Attempted" else "Start Now", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ExamMiniChip(text: String) {
    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFF9FAFB), border = BorderStroke(1.dp, WebBorderGray200)) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WebTextGray700, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

@Composable
private fun TopScorerRow(s: ScorerDto) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = WebCardWhite,
        border = BorderStroke(1.dp, WebBorderGray200),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).background(if (s.rank == 1) WebAmber100 else Color(0xFFE0E7FF)),
                contentAlignment = Alignment.Center
            ) {
                Text("#${s.rank}", fontWeight = FontWeight.Black, fontSize = 12.sp, color = if (s.rank == 1) WebAmber800 else WebIndigo600)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(s.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = WebTextGray900)
                Text("${s.examsAttempted} exams", fontSize = 11.sp, color = WebTextGray500)
            }
            Text(String.format("%.2f pts", s.totalScore), fontWeight = FontWeight.Black, color = WebIndigo600, fontSize = 14.sp)
        }
    }
}

@Composable
private fun DrawerSectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = WebTextGray500,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun DrawerRow(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) Color(0xFFEFF6FF) else Color.Transparent,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                label,
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) WebBlue600 else WebTextGray800
            )
        }
    }
}

@Composable
private fun ProfileMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 11.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = WebBlue600, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 15.sp, color = WebTextGray800)
    }
}
