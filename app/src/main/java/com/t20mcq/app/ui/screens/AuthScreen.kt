package com.t20mcq.app.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.t20mcq.app.BuildConfig
import com.t20mcq.app.data.repository.ApiResult
import com.t20mcq.app.data.repository.T20Repository
import com.t20mcq.app.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    repository: T20Repository,
    isOnline: Boolean,
    isDemoMode: Boolean,
    onAuthSuccess: () -> Unit,
    onBack: () -> Unit
) {
    var isRegister by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var referral by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showGoogleOAuthSheet by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    BackHandler {
        if (showGoogleOAuthSheet) showGoogleOAuthSheet = false else onBack()
    }

    if (showGoogleOAuthSheet) {
        GoogleOAuthDialogScreen(
            onCookiesCaptured = { cookies ->
                showGoogleOAuthSheet = false
                scope.launch {
                    isLoading = true
                    errorMsg = null
                    if (isDemoMode) {
                        repository.loginDemoStudent()
                        isLoading = false
                        onAuthSuccess()
                    } else {
                        when (val res = repository.exchangeGoogleCookies(cookies)) {
                            is ApiResult.Success -> {
                                repository.initializeAndAutoSync(isOnline)
                                isLoading = false
                                onAuthSuccess()
                            }
                            is ApiResult.Error -> {
                                isLoading = false
                                errorMsg = res.message
                            }
                        }
                    }
                }
            },
            onClose = { showGoogleOAuthSheet = false }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isRegister) "Register — T20MCQ" else "Sign In — T20MCQ", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        },
        containerColor = WebBgGray100
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("T20MCQ", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = WebBlue600)
            Spacer(Modifier.height(4.dp))
            Text(
                "One account for t20mcq.com Website & Android App",
                style = MaterialTheme.typography.bodySmall,
                color = WebTextGray500
            )
            Spacer(Modifier.height(18.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = WebCardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Real Sign in with Google button (exact same as website!)
                    OutlinedButton(
                        onClick = {
                            if (!isOnline) {
                                errorMsg = "Connect to the internet for Sign in with Google."
                            } else {
                                showGoogleOAuthSheet = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, WebBorderGray200),
                        colors = ButtonDefaults.outlinedButtonColors(containerColor = WebCardWhite, contentColor = WebTextGray900)
                    ) {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = WebRed600)
                        Spacer(Modifier.width(10.dp))
                        Text("Continue with Google", fontWeight = FontWeight.Bold)
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = WebBorderGray200)
                        Text("  or use Email / Mobile  ", fontSize = 12.sp, color = WebTextGray500)
                        HorizontalDivider(modifier = Modifier.weight(1f), color = WebBorderGray200)
                    }
                    Spacer(Modifier.height(14.dp))

                    TabRow(selectedTabIndex = if (isRegister) 1 else 0, containerColor = WebCardWhite) {
                        Tab(selected = !isRegister, onClick = { isRegister = false; errorMsg = null }, text = { Text("Login") })
                        Tab(selected = isRegister, onClick = { isRegister = true; errorMsg = null }, text = { Text("Register") })
                    }

                    Spacer(Modifier.height(14.dp))

                    if (isRegister) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    OutlinedTextField(
                        value = identifier,
                        onValueChange = { identifier = it },
                        label = { Text("Email or Mobile (01XXXXXXXXX)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (isRegister) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = { Text("Confirm Password") },
                            singleLine = true,
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = referral,
                            onValueChange = { referral = it },
                            label = { Text("Referral Code (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    errorMsg?.let { err ->
                        Spacer(Modifier.height(10.dp))
                        Text(err, color = WebRed600, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (!isOnline) {
                                errorMsg = "Internet is required to sign in or register."
                                return@Button
                            }
                            scope.launch {
                                isLoading = true
                                errorMsg = null
                                val res = if (isRegister) {
                                    repository.register(name, identifier, password, confirmPassword, referral)
                                } else {
                                    repository.login(identifier, password)
                                }
                                if (res is ApiResult.Success) {
                                    repository.initializeAndAutoSync(true)
                                    isLoading = false
                                    onAuthSuccess()
                                } else if (res is ApiResult.Error) {
                                    isLoading = false
                                    errorMsg = res.message
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = WebBlue600)
                    ) {
                        if (isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text(if (isRegister) "Create Account" else "Sign In", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (isDemoMode) {
                Spacer(Modifier.height(14.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = WebAmber50),
                    border = BorderStroke(1.dp, WebAmber100)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Testing Mode (Before cPanel Upload)", fontWeight = FontWeight.Bold, color = WebAmber800, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Tap below to log in as a Demo Student and test all logged-in features right away!",
                            fontSize = 12.sp,
                            color = WebAmber800
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                scope.launch {
                                    repository.loginDemoStudent()
                                    onAuthSuccess()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WebIndigo600),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("1-Tap Demo Student Login")
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoogleOAuthDialogScreen(
    onCookiesCaptured: (String) -> Unit,
    onClose: () -> Unit
) {
    var captured by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sign in with Google") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WebCardWhite)
            )
        }
    ) { padding ->
        AndroidView(
            modifier = Modifier.fillMaxSize().padding(padding).background(Color.White),
            factory = { ctx ->
                WebView(ctx).apply {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = WebSettings.getDefaultUserAgent(ctx)
                        .replace("; wv)", ")")
                        .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")

                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (url == null || captured) return
                            // Once Google redirects back to t20mcq.com (past /auth/redirect/google), capture Laravel cookies!
                            val isBackOnSite = (url.startsWith("${BuildConfig.WEB_BASE_URL}/") &&
                                !url.contains("/auth/redirect/") &&
                                !url.contains("/user/login"))
                            if (isBackOnSite) {
                                cm.flush()
                                val cookieStr = cm.getCookie(BuildConfig.WEB_BASE_URL).orEmpty()
                                if (cookieStr.isNotBlank()) {
                                    captured = true
                                    onCookiesCaptured(cookieStr)
                                }
                            }
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            return false
                        }
                    }
                    loadUrl("${BuildConfig.WEB_BASE_URL}/auth/redirect/google")
                }
            }
        )
    }
}
