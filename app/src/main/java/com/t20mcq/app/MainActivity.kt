package com.t20mcq.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.t20mcq.app.data.local.SessionState
import com.t20mcq.app.ui.screens.*
import com.t20mcq.app.ui.theme.T20McqTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as T20McqApplication

        setContent {
            T20McqTheme {
                T20McqRootApp(app)
            }
        }
    }
}

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun T20McqRootApp(app: T20McqApplication) {
    val session by app.repository.sessionFlow.collectAsState(initial = SessionState())
    val isOnline by app.networkMonitor.isOnline.collectAsState()

    var currentRoute by remember { mutableStateOf("home") }
    var showAuthScreen by remember { mutableStateOf(false) }
    var pendingLiveExamSlug by remember { mutableStateOf<String?>(null) }

    val bottomTabs = listOf(
        NavTab("home", "Home", Icons.Default.Home),
        NavTab("mcq", "Study", Icons.Default.MenuBook),
        NavTab("live_exams", "Live", Icons.Default.Timer),
        NavTab("courses", "Courses", Icons.Default.ShoppingBag),
        NavTab("profile", "Profile", Icons.Default.Person)
    )

    if (showAuthScreen) {
        BackHandler { showAuthScreen = false }
        AuthScreen(
            repository = app.repository,
            isOnline = isOnline,
            onAuthSuccess = { showAuthScreen = false },
            onContinueAsGuest = { showAuthScreen = false }
        )
        return
    }

    BackHandler(enabled = currentRoute != "home") {
        pendingLiveExamSlug = null
        currentRoute = "home"
    }

    val isMainTab = bottomTabs.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (isMainTab) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                pendingLiveExamSlug = null
                                currentRoute = tab.route
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (currentRoute) {
                "home" -> HomeScreen(
                    repository = app.repository,
                    session = session,
                    isOnline = isOnline,
                    onNavigate = { target ->
                        pendingLiveExamSlug = null
                        currentRoute = target
                    },
                    onStartLiveExam = { slug ->
                        pendingLiveExamSlug = slug
                        currentRoute = "live_exams"
                    }
                )

                "mcq" -> StudyBrowseScreen(
                    mode = StudyMode.MCQ,
                    repository = app.repository,
                    isOnline = isOnline,
                    onBack = { currentRoute = "home" },
                    onOpenCourses = { currentRoute = "courses" }
                )

                "notes" -> StudyBrowseScreen(
                    mode = StudyMode.NOTES,
                    repository = app.repository,
                    isOnline = isOnline,
                    onBack = { currentRoute = "home" },
                    onOpenCourses = { currentRoute = "courses" }
                )

                "question_bank" -> StudyBrowseScreen(
                    mode = StudyMode.QUESTION_BANK,
                    repository = app.repository,
                    isOnline = isOnline,
                    onBack = { currentRoute = "home" },
                    onOpenCourses = { currentRoute = "courses" }
                )

                "model_tests" -> ModelTestsScreen(
                    repository = app.repository,
                    isOnline = isOnline,
                    onBack = { currentRoute = "home" },
                    onOpenCourses = { currentRoute = "courses" }
                )

                "self_test" -> SelfTestBuilderScreen(
                    repository = app.repository,
                    isOnline = isOnline,
                    onBack = { currentRoute = "home" }
                )

                "live_exams" -> LiveExamScreen(
                    repository = app.repository,
                    session = session,
                    isOnline = isOnline,
                    initialExamSlug = pendingLiveExamSlug,
                    onRequireLogin = { showAuthScreen = true },
                    onOpenCourses = { currentRoute = "courses" },
                    onGoOfflineStudy = { currentRoute = "mcq" }
                )

                "courses" -> CoursesScreen(
                    repository = app.repository,
                    isOnline = isOnline,
                    onGoOfflineStudy = { currentRoute = "mcq" }
                )

                "extras" -> VideosAndBlogScreen(
                    repository = app.repository,
                    isOnline = isOnline,
                    onBack = { currentRoute = "home" }
                )

                "profile" -> ProfileAndHistoryScreen(
                    repository = app.repository,
                    session = session,
                    isOnline = isOnline,
                    onOpenLogin = { showAuthScreen = true }
                )
            }
        }
    }
}
