package com.t20mcq.app.ui.components

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.view.WindowManager
import android.webkit.WebView
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.t20mcq.app.BuildConfig
import com.t20mcq.app.ui.theme.*
import com.t20mcq.app.util.HtmlHelper

fun openUrlInCustomTab(context: Context, url: String) {
    runCatching {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(url))
    }
}

@Composable
fun SecureScreenEffect(enabled: Boolean = true) {
    val context = LocalContext.current
    DisposableEffect(enabled) {
        val window = (context as? Activity)?.window
        if (enabled) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
fun StatusChip(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    title: String = "Nothing found",
    subtitle: String = "There is no data available here right now.",
    icon: ImageVector = Icons.Default.Inbox,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = WebCardWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(56.dp).clip(CircleShape).background(WebBgGray100),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = WebTextGray500, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WebTextGray900, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = WebTextGray500, textAlign = TextAlign.Center)
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onAction,
                        colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                        shape = RoundedCornerShape(10.dp)
                    ) { Text(actionLabel, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun FirstStartupDownloadScreen(
    percent: Int,
    statusLabel: String,
    onContinueInBackground: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WebBgGray100)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = WebCardWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("T20", fontSize = 30.sp, fontWeight = FontWeight.Black, color = WebBlue600)
                    Text("MCQ", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color(0xFF059669))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Setting Up Offline Study Data",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = WebTextGray900
                )
                Spacer(Modifier.height(22.dp))

                // Big Percentage Ring + Number
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(120.dp)) {
                    CircularProgressIndicator(
                        progress = { (percent.coerceIn(0, 100) / 100f) },
                        modifier = Modifier.fillMaxSize(),
                        color = WebBlue600,
                        trackColor = WebBorderGray200,
                        strokeWidth = 9.dp
                    )
                    Text(
                        text = "$percent%",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        color = WebBlue600
                    )
                }

                Spacer(Modifier.height(18.dp))

                LinearProgressIndicator(
                    progress = { (percent.coerceIn(0, 100) / 100f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = WebBlue600,
                    trackColor = WebBorderGray200
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WebTextGray700,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Downloading MCQs, Notes, Archive & Syllabus so you can study offline anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WebTextGray500,
                    textAlign = TextAlign.Center
                )

                if (onContinueInBackground != null && percent >= 25) {
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = onContinueInBackground) {
                        Text("Start Studying While Downloading →", fontWeight = FontWeight.Bold, color = WebBlue600)
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineOnlyRequiredCard(
    title: String,
    description: String,
    onGoOfflineStudy: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier.fillMaxSize().background(WebBgGray100).padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = WebCardWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.WifiOff, contentDescription = null, tint = WebRed600, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(12.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = WebTextGray900)
                Spacer(Modifier.height(8.dp))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = WebTextGray500)
                if (onGoOfflineStudy != null) {
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onGoOfflineStudy,
                        colors = ButtonDefaults.buttonColors(containerColor = WebBlue600),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Continue Offline Study")
                    }
                }
            }
        }
    }
}

@Composable
fun RichHtmlView(html: String, modifier: Modifier = Modifier) {
    if (!HtmlHelper.hasRichHtml(html)) {
        Text(text = HtmlHelper.toPlainText(html), style = MaterialTheme.typography.bodyLarge, color = WebTextGray900, modifier = modifier)
        return
    }
    val wrapped = remember(html) {
        """
        <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
        <style>
          body{font-family:sans-serif;font-size:15px;line-height:1.65;color:#111827;margin:0;padding:2px;background:transparent;}
          img{max-width:100%;height:auto;border-radius:8px;}
          h3{font-size:16px;color:#1E3A8A;margin:10px 0 6px;}
          ul,ol{padding-left:20px;margin:6px 0;}
          table{width:100%;border-collapse:collapse;margin:8px 0;}
          th,td{border:1px solid #D1D5DB;padding:6px;}
        </style></head><body>$html</body></html>
        """.trimIndent()
    }
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        update = { it.loadDataWithBaseURL(BuildConfig.WEB_BASE_URL, wrapped, "text/html", "UTF-8", null) },
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun InteractiveMcqCard(
    index: Int,
    questionText: String?,
    htmlFallback: String?,
    option1: String?,
    option2: String?,
    option3: String?,
    option4: String?,
    correctAnswer: String?,
    explanation: String?,
    selectedOption: String?,
    revealAnswer: Boolean,
    isBookmarked: Boolean? = null,
    onSelectOption: (String) -> Unit,
    onToggleBookmark: (() -> Unit)? = null
) {
    val options = listOf("1" to option1, "2" to option2, "3" to option3, "4" to option4)
    val labels = listOf("ক", "খ", "গ", "ঘ")
    val qContent = questionText?.takeIf { it.isNotBlank() } ?: htmlFallback.orEmpty()

    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = WebCardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(15.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(0xFFDBEAFE)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$index", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WebBlue600)
                }
                Spacer(Modifier.width(10.dp))
                RichHtmlView(html = qContent, modifier = Modifier.weight(1f))
                if (isBookmarked != null && onToggleBookmark != null) {
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) WebAmber500 else WebTextGray500
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            options.forEachIndexed { idx, (key, rawText) ->
                if (rawText.isNullOrBlank()) return@forEachIndexed
                val isSelected = selectedOption == key
                val isCorrect = correctAnswer?.trim() == key

                val bg = when {
                    revealAnswer && isCorrect -> WebGreen50
                    revealAnswer && isSelected && !isCorrect -> WebRed50
                    isSelected -> Color(0xFFEFF6FF)
                    else -> WebTileGray100
                }
                val border = when {
                    revealAnswer && isCorrect -> WebGreen500
                    revealAnswer && isSelected && !isCorrect -> WebRed500
                    isSelected -> WebBlue500
                    else -> WebBorderGray200
                }

                Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onSelectOption(key) },
                    shape = RoundedCornerShape(10.dp),
                    color = bg,
                    border = BorderStroke(1.dp, border)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(24.dp).clip(CircleShape).background(border.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(labels.getOrElse(idx) { key }, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = WebTextGray900)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(HtmlHelper.toPlainText(rawText), style = MaterialTheme.typography.bodyMedium, color = WebTextGray900, modifier = Modifier.weight(1f))
                        if (revealAnswer && isCorrect) {
                            Icon(Icons.Default.CheckCircle, null, tint = WebGreen500, modifier = Modifier.size(18.dp))
                        } else if (revealAnswer && isSelected && !isCorrect) {
                            Icon(Icons.Default.Cancel, null, tint = WebRed500, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (revealAnswer && !explanation.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFECFDF5), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("ব্যাখ্যা (Explanation)", style = MaterialTheme.typography.labelLarge, color = Color(0xFF065F46))
                        Spacer(Modifier.height(4.dp))
                        RichHtmlView(html = explanation)
                    }
                }
            }
        }
    }
}
