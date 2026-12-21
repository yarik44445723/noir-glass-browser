package com.noir.glassbrowser

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.os.Environment
import android.webkit.*
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.net.URLEncoder

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NoirGlassBrowserApp()
        }
    }
}

@Composable
fun NoirGlassBrowserApp() {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var isHomeScreen by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf("") }
    var progress by remember { mutableIntStateOf(0) }
    var isVpnActive by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val vpnLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isVpnActive = true
            context.startService(Intent(context, NoirVpnService::class.java))
            Toast.makeText(context, "VPN подключён", Toast.LENGTH_SHORT).show()
        }
    }

    fun executeSearch(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        focusManager.clearFocus()

        val targetUrl = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://ya.ru{URLEncoder.encode(trimmed, "UTF-8")}"
        }

        currentUrl = targetUrl
        isHomeScreen = false
        webViewRef?.loadUrl(targetUrl)
    }

    val glassBrush = Brush.verticalGradient(
        colors = listOf(Color(0xCC1E293B), Color(0xCC0F172A))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060911))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Верхняя стеклянная панель
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(glassBrush)
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                cursorBrush = SolidColor(Color(0xFF38BDF8)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { executeSearch(searchQuery) }),
                decorationBox = { innerTextField ->
                    if (searchQuery.isEmpty()) {
                        Text("Поиск в Яндексе или URL...", color = Color(0xFF94A3B8), fontSize = 15.sp)
                    }
                    innerTextField()
                },
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = {
                    if (!isVpnActive) {
                        val intent = VpnService.prepare(context)
                        if (intent != null) vpnLauncher.launch(intent)
                        else {
                            isVpnActive = true
                            context.startService(Intent(context, NoirVpnService::class.java))
                            Toast.makeText(context, "VPN подключён", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        isVpnActive = false
                        context.stopService(Intent(context, NoirVpnService::class.java))
                        Toast.makeText(context, "VPN отключён", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "VPN",
                    tint = if (isVpnActive) Color(0xFF38BDF8) else Color(0xFF64748B)
                )
            }
        }

        if (progress in 1..99 && !isHomeScreen) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = Color(0xFF38BDF8),
                trackColor = Color.Transparent
            )
        }

        // Основная область с плавной анимацией переключения
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // WebView
            androidx.compose.animation.AnimatedVisibility(
                visible = !isHomeScreen,
                enter = fadeIn(tween(350)) + scaleIn(initialScale = 0.96f, animationSpec = tween(350)),
                exit = fadeOut(tween(250))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false

                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrEmpty()) {
                                        currentUrl = url
                                        searchQuery = url
                                    }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                                val req = DownloadManager.Request(Uri.parse(url)).apply {
                                    setMimeType(mimeType)
                                    addRequestHeader("User-Agent", userAgent)
                                    val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
                                    setTitle(name)
                                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                                }
                                (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                                Toast.makeText(ctx, "Загрузка началась", Toast.LENGTH_SHORT).show()
                            }
                            webViewRef = this
                            if (currentUrl.isNotEmpty()) loadUrl(currentUrl)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Стартовый экран с поиском Яндекса по центру
            androidx.compose.animation.AnimatedVisibility(
                visible = isHomeScreen,
                enter = fadeIn(tween(350)) + slideInVertically(initialOffsetY = { 40 }),
                exit = fadeOut(tween(250))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "NOIR GLASS",
                        color = Color.White,

