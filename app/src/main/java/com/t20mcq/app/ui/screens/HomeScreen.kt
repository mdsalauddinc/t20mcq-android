package com.t20mcq.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.data.remote.dto.HomeResponse
import com.t20mcq.app.data.remote.dto.LiveExamDto
import com.t20mcq.app.data.remote.dto.ScorerDto
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.components.OfflineStatusBanner
import com.t20mcq.app.ui.components.StatusChip
import com.t20mcq.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    repository: T20Repository,
    session: SessionState,
    isOnline: Boolean,
    onNavigate: (String) -> Unit,
    onStartLiveExam: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var homeData by remember { mutableStateOf<HomeResponse?>(null) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncMessage by remember { mutableStateOf<String?>(null) }
    var scorerTab by remember { mutableIntStateOf(0) }

    val offlineMcqCount by repository.observeOfflineMcqCount().collectAsState(initial = 0)
    val offlineNotesCount by repository.observeOfflineNotesCount().collectAsState(initial = 0)
    val offlineQbCount by repository.observeOfflineQbQuestionCount().collectAsState(initial = 0)

    LaunchedEffect(isOnline, session.token) {
        if (isOnline) {
            when (val res = repository.fetchHome()) {
                is ApiResult.Success -> homeData = res.data
                is ApiResult.Error -> Unit
            }
            // Keep offline catalog fresh whenever online
            if (session.lastSyncedAt == null) {
                isSyncing = true
                repository.syncCatalog()
                isSyncing = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NavyPrimary)
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (session.isLoggedIn) "স্বাগতম, ${session.user?.name}" else "T20MCQ Preparation",
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "আপনার পূর্ণাঙ্গ ভর্তি ও বোর্ড প্রস্তুতি — অনলাইন ও অফলাইনে",
                                color = Color(0xFFCBD5E1),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                if (!isOnline) {
                                    syncMessage = "Connect to internet to refresh catalog."
                                } else {
                                    scope.launch {
                                        isSyncing = true
                                        syncMessage = null
                                        val res = repository.syncCatalog()
                                        repository.syncBlogsForOffline()
                                        repository.fetchHome().let { if (it is ApiResult.Success) homeData = it.data }
                                        isSyncing = false
                                        syncMessage = when (res) {
                                            is ApiResult.Success -> "Catalog synced! Ready for offline downloads."
                                            is ApiResult.Error -> res.message
                                        }
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Sync")
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Offline Storage Summary Pill
                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.OfflinePin, contentDescription = null, tint = Color(0xFF34D399), modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Saved Offline: $offlineMcqCount MCQs • $offlineNotesCount Notes • $offlineQbCount QB",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            OfflineStatusBanner(isOnline = isOnline, isSyncing = isSyncing, onSyncNow = {})
            syncMessage?.let { msg ->
                Text(
                    msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }

        // Quick Module Grid (All website modules)
        item {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Study Modules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleCard("MCQ Practice", "Offline Ready", Icons.Default.Quiz, NavyPrimary, Modifier.weight(1f)) { onNavigate("mcq") }
                    ModuleCard("Notes", "Offline Ready", Icons.Default.MenuBook, EmeraldSecondary, Modifier.weight(1f)) { onNavigate("notes") }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleCard("Model Tests", "Offline Exam", Icons.Default.Assignment, Color(0xFF2563EB), Modifier.weight(1f)) { onNavigate("model_tests") }
                    ModuleCard("Question Bank", "Offline Ready", Icons.Default.LibraryBooks, Color(0xFF7C3AED), Modifier.weight(1f)) { onNavigate("question_bank") }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleCard("Self Test", "Custom Offline", Icons.Default.Tune, Color(0xFF0D9488), Modifier.weight(1f)) { onNavigate("self_test") }
                    ModuleCard("Live Exams", "Online Arena", Icons.Default.Timer, AmberTertiary, Modifier.weight(1f)) { onNavigate("live_exams") }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    ModuleCard("Courses", "Online Purchase", Icons.Default.ShoppingBag, Color(0xFFDC2626), Modifier.weight(1f)) { onNavigate("courses") }
                    ModuleCard("Videos & Blog", "Classes & Tips", Icons.Default.PlayCircle, Color(0xFF475569), Modifier.weight(1f)) { onNavigate("extras") }
                }
            }
        }

        // Today's Live Exams
        val todayExams = homeData?.todayLiveExams.orEmpty()
        if (todayExams.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today's Live Exams", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { onNavigate("live_exams") }) { Text("View All") }
                }
            }
            items(todayExams) { exam ->
                TodayLiveExamCard(exam = exam, onClick = {
                    if (!exam.isLocked) onStartLiveExam(exam.slug) else onNavigate("courses")
                })
            }
        }

        // Top Scorers Podium
        val scorers = when (scorerTab) {
            0 -> homeData?.topScorers?.daily.orEmpty()
            1 -> homeData?.topScorers?.weekly.orEmpty()
            else -> homeData?.topScorers?.monthly.orEmpty()
        }
        if (homeData != null) {
            item {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Top Scorers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    TabRow(selectedTabIndex = scorerTab) {
                        Tab(selected = scorerTab == 0, onClick = { scorerTab = 0 }, text = { Text("Yesterday") })
                        Tab(selected = scorerTab == 1, onClick = { scorerTab = 1 }, text = { Text("This Week") })
                        Tab(selected = scorerTab == 2, onClick = { scorerTab = 2 }, text = { Text("This Month") })
                    }
                    Spacer(Modifier.height(10.dp))
                    if (scorers.isEmpty()) {
                        Text("No published scores yet for this period.", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
                    } else {
                        scorers.forEach { s ->
                            ScorerRow(s)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TodayLiveExamCard(exam: LiveExamDto, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip("LIVE • ${exam.duration} MIN", EmeraldContainer, Color(0xFF065F46))
                if (exam.isLocked) {
                    StatusChip("Locked (Paid)", ErrorContainer, ErrorRed)
                } else if (exam.hasAttempted) {
                    StatusChip("Attempted", NavyContainer, NavyPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(exam.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            exam.subjectName?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${exam.questionsCount} Qs • ${exam.marks} Marks • Pass ${exam.passingMarks}" +
                    if (exam.negativeMarks > 0) " • -${exam.negativeMarks}% Neg" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ScorerRow(scorer: ScorerDto) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (scorer.rank == 1) AmberContainer else NavyContainer),
                contentAlignment = Alignment.Center
            ) {
                Text("#${scorer.rank}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(scorer.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                Text("${scorer.examsAttempted} exams", fontSize = 11.sp, color = SlateMuted)
            }
            Text(
                text = String.format("%.2f pts", scorer.totalScore),
                fontWeight = FontWeight.Bold,
                color = EmeraldSecondary
            )
        }
    }
}
