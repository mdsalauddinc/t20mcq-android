package com.t20mcq.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.app.DownloadManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.t20mcq.app.offline.OfflineWebCache
import com.t20mcq.app.offline.RoutePolicy
import com.t20mcq.app.util.NetworkMonitor
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var progressBar: ProgressBar
    private lateinit var offlineBanner: LinearLayout
    private lateinit var offlineBannerText: TextView
    private lateinit var btnOpenSavedOffline: TextView
    private lateinit var fabSaveOffline: ExtendedFloatingActionButton

    private lateinit var networkMonitor: NetworkMonitor
    private lateinit var offlineCache: OfflineWebCache

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermissionRequest: PermissionRequest? = null
    private var popupDialog: Dialog? = null
    private var isSavingChapter = false
    private var lastBackPressMillis = 0L

    // Clean Chrome Mobile User-Agent (no "; wv" token so Google Sign-In works
    // and t20mcq.com serves its exact web.mobile-home mobile layout).
    private val mobileChromeUserAgent: String by lazy {
        val defaultUa = WebSettings.getDefaultUserAgent(this)
        val cleaned = defaultUa
            .replace("; wv)", ")")
            .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        if (cleaned.contains("Mobile", ignoreCase = true) && cleaned.contains("Android", ignoreCase = true)) {
            cleaned
        } else {
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.6778.200 Mobile Safari/537.36"
        }
    }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback
        filePathCallback = null
        if (callback == null) return@registerForActivityResult

        if (result.resultCode != Activity.RESULT_OK || result.data == null) {
            callback.onReceiveValue(null)
            return@registerForActivityResult
        }

        val data = result.data!!
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        }
        data.data?.let { uris.add(it) }
        callback.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val req = pendingWebPermissionRequest
        pendingWebPermissionRequest = null
        if (req != null) {
            if (granted) req.grant(req.resources) else req.deny()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        progressBar = findViewById(R.id.progressBar)
        offlineBanner = findViewById(R.id.offlineBanner)
        offlineBannerText = findViewById(R.id.offlineBannerText)
        btnOpenSavedOffline = findViewById(R.id.btnOpenSavedOffline)
        fabSaveOffline = findViewById(R.id.fabSaveOffline)

        networkMonitor = NetworkMonitor(this)
        offlineCache = OfflineWebCache(this)

        configureWebView(webView)
        setupSwipeRefresh()
        setupOfflineUi()
        setupBackNavigation()

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            loadInitialPage()
        }
    }

    private fun loadInitialPage() {
        val homeUrl = "${BuildConfig.SITE_URL}/"
        if (networkMonitor.checkCurrentConnectivity() || offlineCache.hasCachedUrl(homeUrl)) {
            webView.loadUrl(homeUrl)
        } else {
            showOfflineLibraryInWebView(homeUrl, onlineOnlyBlocked = false)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(target: WebView) {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(target, true)

        target.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = mobileChromeUserAgent
        }

        target.webViewClient = T20WebViewClient()
        target.webChromeClient = T20WebChromeClient()

        target.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            handleFileDownload(url, userAgent, contentDisposition, mimetype)
        })
    }

    private fun setupSwipeRefresh() {
        swipeRefresh.setColorSchemeColors(0xFF0F294A.toInt(), 0xFF059669.toInt())
        swipeRefresh.setOnChildScrollUpCallback { _, _ -> webView.scrollY > 0 }
        swipeRefresh.setOnRefreshListener {
            if (networkMonitor.checkCurrentConnectivity()) {
                webView.reload()
            } else {
                swipeRefresh.isRefreshing = false
                Toast.makeText(this, "You are offline. Showing saved content.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupOfflineUi() {
        btnOpenSavedOffline.setOnClickListener {
            showOfflineLibraryInWebView(webView.url ?: "${BuildConfig.SITE_URL}/", onlineOnlyBlocked = false)
        }

        fabSaveOffline.setOnClickListener {
            val currentUrl = webView.url ?: return@setOnClickListener
            if (isSavingChapter) return@setOnClickListener
            if (!networkMonitor.checkCurrentConnectivity()) {
                Toast.makeText(this, "Connect to internet to download this chapter.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            isSavingChapter = true
            fabSaveOffline.text = "Saving..."
            fabSaveOffline.isEnabled = false
            val pageTitle = webView.title

            lifecycleScope.launch {
                val savedCount = offlineCache.saveFullChapterOffline(
                    startUrl = currentUrl,
                    pageTitle = pageTitle,
                    userAgent = mobileChromeUserAgent,
                    onProgress = { n ->
                        runOnUiThread {
                            fabSaveOffline.text = "Saved $n pg..."
                        }
                    }
                )
                isSavingChapter = false
                fabSaveOffline.isEnabled = true
                if (savedCount > 0) {
                    fabSaveOffline.text = "Saved ($savedCount pg)"
                    Toast.makeText(
                        this@MainActivity,
                        "Saved $savedCount page(s) for offline study!",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    fabSaveOffline.text = "Save Offline"
                    Toast.makeText(this@MainActivity, "Could not save this page offline.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        lifecycleScope.launch {
            networkMonitor.isOnline.collectLatest { online ->
                offlineBanner.visibility = if (online) View.GONE else View.VISIBLE
                if (!online) {
                    val count = offlineCache.getSavedPagesCount()
                    offlineBannerText.text = "Offline Mode • $count saved page(s) ready"
                    fabSaveOffline.visibility = View.GONE
                } else {
                    updateSaveFabVisibility(webView.url)
                }
            }
        }
    }

    private fun updateSaveFabVisibility(url: String?) {
        val show = networkMonitor.checkCurrentConnectivity() && RoutePolicy.isPaginatedStudyPage(url)
        fabSaveOffline.visibility = if (show) View.VISIBLE else View.GONE
        if (show && !isSavingChapter) {
            fabSaveOffline.text = if (url != null && offlineCache.hasCachedUrl(url)) "Save All Pages" else "Save Offline"
        }
    }

    private fun updateScreenshotProtection(url: String?) {
        if (RoutePolicy.isLiveExamRoute(url)) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun showOfflineLibraryInWebView(requestedUrl: String, onlineOnlyBlocked: Boolean) {
        val html = offlineCache.buildOfflineHtml(requestedUrl, onlineOnlyBlocked)
        webView.loadDataWithBaseURL(
            "${BuildConfig.SITE_URL}/offline-library",
            html,
            "text/html",
            "UTF-8",
            null
        )
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (popupDialog?.isShowing == true) {
                    popupDialog?.dismiss()
                    popupDialog = null
                    return
                }
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    val now = System.currentTimeMillis()
                    if (now - lastBackPressMillis < 2000L) {
                        finish()
                    } else {
                        lastBackPressMillis = now
                        Toast.makeText(this@MainActivity, "Press back again to exit T20MCQ", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        })
    }

    private fun handleFileDownload(
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimetype: String
    ) {
        runCatching {
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimetype)
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrBlank()) addRequestHeader("Cookie", cookies)
                addRequestHeader("User-Agent", userAgent)
                val filename = URLUtil.guessFileName(url, contentDisposition, mimetype)
                setTitle(filename)
                setDescription("Downloading from T20MCQ...")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
            }
            val dm = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(this, "Downloading file to Downloads folder...", Toast.LENGTH_SHORT).show()
        }.onFailure {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            val intent = if (url.startsWith("intent://")) {
                Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
            }
            startActivity(intent)
        }.onFailure {
            Toast.makeText(this, "No app found to open this link.", Toast.LENGTH_SHORT).show()
        }
    }

    private inner class T20WebViewClient : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()

            // Handle tel:, mailto:, whatsapp:, intent:, etc.
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                openExternalUrl(url)
                return true
            }

            // When offline, block online-only routes cleanly with branded notice
            if (!networkMonitor.checkCurrentConnectivity() && RoutePolicy.isOnlineOnlyRoute(url)) {
                showOfflineLibraryInWebView(url, onlineOnlyBlocked = true)
                return true
            }

            // Keep t20mcq.com, Google Sign-In, Facebook Sign-In, bKash & Nagad inside app
            if (RoutePolicy.isAllowedInWebView(url)) {
                return false
            }

            // External links (YouTube, Facebook page, WhatsApp channel, etc.) open externally
            openExternalUrl(url)
            return true
        }

        override fun shouldInterceptRequest(
            view: WebView,
            request: WebResourceRequest
        ): WebResourceResponse? {
            val url = request.url.toString()

            // Clear private offline cache whenever student submits POST /logout
            if (RoutePolicy.isLogoutRoute(url)) {
                offlineCache.clearAll()
                return null
            }

            // When online, let WebView run 100% natively (cookies, CSRF, Google Sign-In, Live Exams, Payments)
            if (networkMonitor.checkCurrentConnectivity()) {
                return null
            }

            if (!request.method.equals("GET", ignoreCase = true)) {
                return null
            }

            if (!RoutePolicy.isSiteHost(url)) {
                return null
            }

            if (request.isForMainFrame) {
                if (RoutePolicy.isOnlineOnlyRoute(url)) {
                    return offlineCache.buildOfflineNoticeResponse(url, onlineOnlyBlocked = true)
                }
                return offlineCache.getCachedWebResource(url)
                    ?: offlineCache.buildOfflineNoticeResponse(url, onlineOnlyBlocked = false)
            }

            // Subresources (CSS, JS, images, fonts) served from disk when offline
            return offlineCache.getCachedWebResource(url)
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
            super.onPageStarted(view, url, favicon)
            progressBar.visibility = View.VISIBLE
            updateScreenshotProtection(url)
            updateSaveFabVisibility(url)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            super.onPageFinished(view, url)
            swipeRefresh.isRefreshing = false
            progressBar.visibility = View.GONE
            CookieManager.getInstance().flush()
            updateScreenshotProtection(url)
            updateSaveFabVisibility(url)

            if (url.isNullOrBlank()) return

            // If user logged out, clear private cached pages so paid content doesn't stay unlocked
            if (RoutePolicy.isLogoutRoute(url)) {
                offlineCache.clearAll()
                return
            }

            // Auto-mirror every visited study page & its assets in the background for offline mode
            if (networkMonitor.checkCurrentConnectivity() && RoutePolicy.isCacheablePage(url)) {
                val pageTitle = view.title
                lifecycleScope.launch {
                    offlineCache.mirrorPageWithAssets(url, pageTitle, mobileChromeUserAgent)
                }
            }
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError
        ) {
            super.onReceivedError(view, request, error)
            if (request.isForMainFrame) {
                swipeRefresh.isRefreshing = false
                progressBar.visibility = View.GONE
                val url = request.url.toString()
                if (!networkMonitor.checkCurrentConnectivity()) {
                    showOfflineLibraryInWebView(url, onlineOnlyBlocked = RoutePolicy.isOnlineOnlyRoute(url))
                }
            }
        }
    }

    private inner class T20WebChromeClient : WebChromeClient() {

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            progressBar.progress = newProgress
            progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
        }

        // File uploads (receipts, profile photo, homework, OMR image)
        override fun onShowFileChooser(
            webView: WebView?,
            filePathCallback: ValueCallback<Array<Uri>>?,
            fileChooserParams: FileChooserParams?
        ): Boolean {
            this@MainActivity.filePathCallback?.onReceiveValue(null)
            this@MainActivity.filePathCallback = filePathCallback

            val intent = runCatching { fileChooserParams?.createIntent() }.getOrNull()
                ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
            return try {
                fileChooserLauncher.launch(intent)
                true
            } catch (_: Exception) {
                this@MainActivity.filePathCallback = null
                false
            }
        }

        // Camera permission for t20mcq.com OMR Scanner (/omr/scan)
        override fun onPermissionRequest(request: PermissionRequest?) {
            if (request == null) return
            val needsCamera = request.resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)
            if (!needsCamera) {
                request.grant(request.resources)
                return
            }
            if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                request.grant(request.resources)
            } else {
                pendingWebPermissionRequest = request
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        // Handle Google / Facebook OAuth popups seamlessly with shared cookies
        override fun onCreateWindow(
            view: WebView?,
            isDialog: Boolean,
            isUserGesture: Boolean,
            resultMsg: Message?
        ): Boolean {
            val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
            val popupWebView = WebView(this@MainActivity)
            configureWebView(popupWebView)

            val dialog = Dialog(this@MainActivity, android.R.style.Theme_DeviceDefault_Light_NoActionBar_Fullscreen)
            dialog.setContentView(
                popupWebView,
                ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            dialog.setOnDismissListener {
                popupWebView.destroy()
                if (popupDialog == dialog) popupDialog = null
            }

            popupWebView.webChromeClient = object : WebChromeClient() {
                override fun onCloseWindow(window: WebView?) {
                    dialog.dismiss()
                }
            }
            popupWebView.webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(v: WebView, req: WebResourceRequest): Boolean {
                    val url = req.url.toString()
                    if (RoutePolicy.isSiteHost(url)) {
                        // Return OAuth callback directly to main WebView & close popup
                        dialog.dismiss()
                        webView.loadUrl(url)
                        return true
                    }
                    return false
                }
            }

            popupDialog?.dismiss()
            popupDialog = dialog
            dialog.show()
            transport.webView = popupWebView
            resultMsg.sendToTarget()
            return true
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onDestroy() {
        popupDialog?.dismiss()
        networkMonitor.unregister()
        webView.destroy()
        super.onDestroy()
    }
}
