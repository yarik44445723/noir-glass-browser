package com.noir.glassbrowser

import android.app.AlertDialog
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.*
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.net.URLEncoder

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var urlInput: EditText
    private lateinit var progressBar: ProgressBar
    private var isGrayscale = true
    private var searchEngine = "yandex"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#121214")
        window.navigationBarColor = Color.parseColor("#121214")

        val prefs = getSharedPreferences("noir_prefs", Context.MODE_PRIVATE)
        isGrayscale = prefs.getBoolean("grayscale", true)
        searchEngine = prefs.getString("engine", "yandex") ?: "yandex"

        // Корневой контейнер
        val root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#121214")) }

        // WebView (Chromium)
        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        }
        applyFilter()
        root.addView(webView, FrameLayout.LayoutParams(-1, -1))

        // Индикатор загрузки
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressDrawable.setColorFilter(Color.parseColor("#E4E4E7"), PorterDuff.Mode.SRC_IN)
        }
        root.addView(progressBar, FrameLayout.LayoutParams(-1, 8))

        // Плавающая панель "Матовое стекло" снизу
        val glassPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 16, 24, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC1E1E22")) // Полупрозрачный графит
                cornerRadius = 64f
                setStroke(2, Color.parseColor("#4DFFFFFF")) // Стеклянный блик по краю
            }
            elevation = 16f
        }

        fun makeGlassBtn(label: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                textSize = 18f
                setTextColor(Color.parseColor("#F4F4F5"))
                gravity = Gravity.CENTER
                setPadding(24, 12, 24, 12)
                setOnClickListener { onClick() }
            }
        }

        val btnBack = makeGlassBtn("←") { if (webView.canGoBack()) webView.goBack() }
        val btnForward = makeGlassBtn("→") { if (webView.canGoForward()) webView.goForward() }

        urlInput = EditText(this).apply {
            hint = "Поиск в Яндексе или адрес..."
            setHintTextColor(Color.parseColor("#8E8E93"))
            setTextColor(Color.parseColor("#FFFFFF"))
            textSize = 14f
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            setPadding(32, 16, 32, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#26FFFFFF")) // Светлое матовое стекло
                cornerRadius = 48f
            }
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_GO) { loadQuery(text.toString()); true } else false
            }
        }

        val btnSettings = makeGlassBtn("⚙") { showSettingsDialog() }

        glassPanel.addView(btnBack)
        glassPanel.addView(btnForward)
        glassPanel.addView(urlInput, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(12, 0, 12, 0) })
        glassPanel.addView(btnSettings)

        val panelParams = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(28, 0, 28, 36)
        }
        root.addView(glassPanel, panelParams)
        setContentView(root)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(v: WebView?, url: String?) { urlInput.setText(url) }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView?, p: Int) {
                progressBar.progress = p
                progressBar.visibility = if (p == 100) View.GONE else View.VISIBLE
            }
        }

        webView.loadUrl("https://ya.ru")
    }

    private fun applyFilter() {
        if (isGrayscale) {
            val cm = ColorMatrix().apply { setSaturation(0f) }
            val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
            webView.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
        } else {
            webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
    }

    private fun loadQuery(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        val url = if (q.startsWith("http://") || q.startsWith("https://")) q
        else if (q.contains(".") && !q.contains(" ")) "https://$q"
        else {
            val encoded = URLEncoder.encode(q, "UTF-8")
            if (searchEngine == "yandex") "https://yandex.ru"
            else "https://duckduckgo.com"
        }
        webView.loadUrl(url)
    }

    private fun showSettingsDialog() {
        val prefs = getSharedPreferences("noir_prefs", Context.MODE_PRIVATE)
        val items = arrayOf(
            "Черно-белый режим: ${if (isGrayscale) "ВКЛ" else "ВЫКЛ"}",
            "Поисковик: ${if (searchEngine == "yandex") "Яндекс" else "DuckDuckGo"}",
            "Очистить кэш и историю",
            "Обновить страницу"
        )
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("Настройки NOIR Glass")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> {
                        isGrayscale = !isGrayscale
                        prefs.edit().putBoolean("grayscale", isGrayscale).apply()
                        applyFilter()
                    }
                    1 -> {
                        searchEngine = if (searchEngine == "yandex") "ddg" else "yandex"
                        prefs.edit().putString("engine", searchEngine).apply()
                        Toast.makeText(this, "Выбран: ${if (searchEngine == "yandex") "Яндекс" else "DuckDuckGo"}", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        webView.clearCache(true)
                        webView.clearHistory()
                        Toast.makeText(this, "Кэш очищен", Toast.LENGTH_SHORT).show()
                    }
                    3 -> webView.reload()
                }
            }.show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}
