package com.t20mcq.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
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

@Composable
private fun T20McqRootApp(app: T20McqApplication) {
    val session by app.repository.sessionFlow.collectAsState(initial = SessionState())
    val isOnline by app.networkMonitor.isOnline.collectAsState()
    val syncStatus by app.repository.syncStatus.collectAsState()

    var currentRoute by remember { mutableStateOf("home") }
    var pendingLiveSlug by remember { mutableStateOf<String?>(null) }

    // AUTOMATICALLY seed Demo Data (before cPanel upload) or auto-sync full offline DB (once mobile-api is live!)
    LaunchedEffect(isOnline, session.token) {
        app.repository.initializeAndAutoSync(isOnline)
    }

    BackHandler(enabled = currentRoute != "home") {
        pendingLiveSlug = null
        currentRoute = "home"
    }

    when (currentRoute) {
        "home" -> HomeScreen(
            repository = app.repository,
            session = session,
            isOnline = isOnline,
            syncStatus = syncStatus,
            onNavigate = { target -> pendingLiveSlug = null; currentRoute = target },
            onStartLiveExam = { slug -> pendingLiveSlug = slug; currentRoute = "live_exams" },
            onOpenAuth = { currentRoute = "auth" }
        )

        "auth" -> AuthScreen(
            repository = app.repository,
            isOnline = isOnline,
            isDemoMode = session.isDemoMode,
            onAuthSuccess = { currentRoute = "home" },
            onBack = { currentRoute = "home" }
        )

        "mcq" -> StudyBrowseScreen(StudyMode.MCQ, app.repository, onBack = { currentRoute = "home" }, onOpenCourses = { currentRoute = "courses" })
        "notes" -> StudyBrowseScreen(StudyMode.NOTES, app.repository, onBack = { currentRoute = "home" }, onOpenCourses = { currentRoute = "courses" })
        "question_bank" -> StudyBrowseScreen(StudyMode.QUESTION_BANK, app.repository, onBack = { currentRoute = "home" }, onOpenCourses = { currentRoute = "courses" })
        "model_tests" -> ModelTestsScreen(app.repository, onBack = { currentRoute = "home" }, onOpenCourses = { currentRoute = "courses" })
        "self_test" -> SelfTestBuilderScreen(app.repository, onBack = { currentRoute = "home" })

        "live_exams" -> LiveExamScreen(
            repository = app.repository,
            session = session,
            isOnline = isOnline,
            initialExamSlug = pendingLiveSlug,
            onBack = { pendingLiveSlug = null; currentRoute = "home" },
            onRequireLogin = { currentRoute = "auth" },
            onOpenCourses = { currentRoute = "courses" },
            onGoOfflineStudy = { currentRoute = "mcq" }
        )

        "rev_correct" -> RevisionQuestionsScreen("CORRECT", "Correct Answer", app.repository, onBack = { currentRoute = "home" })
        "rev_incorrect" -> RevisionQuestionsScreen("INCORRECT", "Incorrect Answer", app.repository, onBack = { currentRoute = "home" })
        "rev_skipped" -> RevisionQuestionsScreen("SKIPPED", "Skipped Answer", app.repository, onBack = { currentRoute = "home" })
        "performance" -> PerformanceAnalysisScreen(app.repository, onBack = { currentRoute = "home" })
        "bookmarks" -> BookmarksScreen(app.repository, onBack = { currentRoute = "home" })
        "corrections" -> CorrectionsScreen(app.repository, onBack = { currentRoute = "home" })
        "blogs" -> BlogsScreen(app.repository, onBack = { currentRoute = "home" })
        "videos" -> VideosScreen(app.repository, isOnline, onBack = { currentRoute = "home" }, onGoOfflineStudy = { currentRoute = "mcq" })
        "courses" -> CoursesScreen(app.repository, isOnline, onBack = { currentRoute = "home" }, onGoOfflineStudy = { currentRoute = "mcq" })
    }
}
