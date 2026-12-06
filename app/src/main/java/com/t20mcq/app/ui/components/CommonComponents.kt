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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.t20mcq.app.BuildConfig
import com.t20mcq.app.ui.theme.EmeraldContainer
import com.t20mcq.app.ui.theme.EmeraldSecondary
import com.t20mcq.app.ui.theme.ErrorContainer
import com.t20mcq.app.ui.theme.ErrorRed
import com.t20mcq.app.ui.theme.AmberContainer
import com.t20mcq.app.ui.theme.AmberTertiary
import com.t20mcq.app.util.HtmlHelper

fun openUrlInCustomTab(context: Context, url: String) {
    runCatching {
        val intent = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
        intent.launchUrl(context, Uri.parse(url))
    }
}

@Composable
fun SecureScreenEffect(enabled: Boolean = true) {
    val context = LocalContext.current
    DisposableEffect(enabled) {
        val window = (context as? Activity)?.window
        if (enabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

@Composable
fun OfflineStatusBanner(
    isOnline: Boolean,
    isSyncing: Boolean,
    onSyncNow: () -> Unit
) {
    if (!isOnline) {
        Surface(
            color = AmberContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.CloudOff, contentDescription = null, tint = AmberTertiary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Offline Mode Active",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFF78350F)
                    )
                    Text(
                        "Downloaded MCQs, Notes, Model Tests, Question Bank & Self Tests work without internet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF92400E)
                    )
                }
            }
        }
    } else if (isSyncing) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun OnlineOnlyRequiredCard(
    title: String,
    description: String,
    onGoOfflineStudy: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.WifiOff,
                    contentDescription = null,
                    tint = AmberTertiary,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onGoOfflineStudy != null) {
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onGoOfflineStudy) {
                        Icon(Icons.Default.OfflinePin, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Study Offline Instead")
                    }
                }
            }
        }
    }
}

@Composable
fun RichHtmlView(
    html: String,
    modifier: Modifier = Modifier
) {
    if (!HtmlHelper.hasRichHtml(html)) {
        Text(
            text = HtmlHelper.toPlainText(html),
            style = MaterialTheme.typography.bodyLarge,
            modifier = modifier
        )
        return
    }

    val wrappedHtml = remember(html) {
        """
        <!DOCTYPE html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0" />
        <style>
          body { font-family: sans-serif; font-size: 15px; line-height: 1.6; color: #0F172A; margin: 0; padding: 4px; background: transparent; }
          img { max-width: 100%; height: auto; border-radius: 8px; }
          table { width: 100%; border-collapse: collapse; margin: 8px 0; }
          th, td { border: 1px solid #CBD5E1; padding: 6px; text-align: left; }
          th { background: #E2E8F0; }
        </style>
        </head>
        <body>$html</body>
        </html>
        """.trimIndent()
    }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                settings.loadsImagesAutomatically = true
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(BuildConfig.WEB_BASE_URL, wrappedHtml, "text/html", "UTF-8", null)
        },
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$index",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    RichHtmlView(html = qContent, modifier = Modifier.weight(1f))
                }
                if (isBookmarked != null && onToggleBookmark != null) {
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Bookmark",
                            tint = if (isBookmarked) AmberTertiary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            options.forEachIndexed { idx, (key, rawText) ->
                if (rawText.isNullOrBlank()) return@forEachIndexed
                val isSelected = selectedOption == key
                val isCorrect = correctAnswer?.trim() == key

                val bgColor = when {
                    revealAnswer && isCorrect -> EmeraldContainer
                    revealAnswer && isSelected && !isCorrect -> ErrorContainer
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.background
                }
                val borderColor = when {
                    revealAnswer && isCorrect -> EmeraldSecondary
                    revealAnswer && isSelected && !isCorrect -> ErrorRed
                    isSelected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { onSelectOption(key) },
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(borderColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = labels.getOrElse(idx) { key },
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = HtmlHelper.toPlainText(rawText),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (revealAnswer && isCorrect) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSecondary, modifier = Modifier.size(18.dp))
                        } else if (revealAnswer && isSelected && !isCorrect) {
                            Icon(Icons.Default.Cancel, contentDescription = null, tint = ErrorRed, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (revealAnswer && !explanation.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmeraldContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "ব্যাখ্যা / Explanation",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF065F46)
                        )
                        Spacer(Modifier.height(4.dp))
                        RichHtmlView(html = explanation)
                    }
                }
            }
        }
    }
}

@Composable
fun StatusChip(text: String, containerColor: Color, contentColor: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
