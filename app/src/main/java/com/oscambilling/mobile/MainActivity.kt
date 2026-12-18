package com.oscambilling.mobile

import android.annotation.SuppressLint
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private lateinit var prefs: SharedPreferences

    private val configUrl =
        "https://raw.githubusercontent.com/denbox81/oscam-billing-android/main/config.json"

    private val defaultHomeUrl = "http://45.12.214.115:998/login.php"
    private val defaultHost = "45.12.214.115"

    private var homeUrl: String = defaultHomeUrl
    private var panelHost: String = defaultHost

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefs = getSharedPreferences("oscam_prefs", MODE_PRIVATE)
        homeUrl = prefs.getString("homeUrl", defaultHomeUrl) ?: defaultHomeUrl
        panelHost = prefs.getString("panelHost", defaultHost) ?: defaultHost

        webView = WebView(this)
        setContentView(webView)

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                return if (uri.host == panelHost) {
                    false
                } else {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    } catch (_: Exception) {
                        Toast.makeText(this@MainActivity, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show()
                    }
                    true
                }
            }
        }

        loadConfigAndStart(savedInstanceState)
    }

    private fun loadConfigAndStart(savedInstanceState: Bundle?) {
        val executor = Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())

        executor.execute {
            var fetched = false
            try {
                val url = URL(configUrl)
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.requestMethod = "GET"
                conn.connect()

                if (conn.responseCode in 200..299) {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(text)
                    val newUrl = json.optString("url", "")
                    val newHost = json.optString("host", "")
                    if (newUrl.isNotEmpty() && newHost.isNotEmpty()) {
                        homeUrl = newUrl
                        panelHost = newHost
                        prefs.edit()
                            .putString("homeUrl", homeUrl)
                            .putString("panelHost", panelHost)
                            .apply()
                        fetched = true
                    }
                }
                conn.disconnect()
            } catch (_: Exception) {
                // нет сети или ошибка — используем сохранённый/дефолтный адрес
            }

            mainHandler.post {
                if (savedInstanceState == null) {
                    webView.loadUrl(homeUrl)
                } else {
                    webView.restoreState(savedInstanceState)
                }
                if (!fetched) {
                    // можно показать уведомление, если нужно
                }
            }
        }
    }

    @Deprecated("Deprecated in Android API, retained for compatibility")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else super.onBackPressed()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::webView.isInitialized) webView.saveState(outState)
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}
