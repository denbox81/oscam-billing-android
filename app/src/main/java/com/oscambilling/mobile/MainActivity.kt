package com.oscambilling.mobile

import android.annotation.SuppressLint
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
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
        "https://cdn.jsdelivr.net/gh/denbox81/oscam-billing-android@main/config.json"

    private val defaultHomeUrl = "http://45.12.214.115:998/login.php"
    private val defaultHost = "45.12.214.115"

    private var homeUrl: String = defaultHomeUrl
    private var panelHost: String = defaultHost
    private var savedLogin: String = ""
    private var savedPass: String = ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefs = getSharedPreferences("oscam_prefs", MODE_PRIVATE)
        homeUrl = prefs.getString("homeUrl", defaultHomeUrl) ?: defaultHomeUrl
        panelHost = prefs.getString("panelHost", defaultHost) ?: defaultHost
        savedLogin = prefs.getString("savedLogin", "") ?: ""
        savedPass = prefs.getString("savedPass", "") ?: ""

        webView = WebView(this)
        setContentView(webView)

        // Мост для сохранения логина/пароля из JavaScript
        webView.addJavascriptInterface(this, "AndroidBridge")

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true

            // Настройки для компактного вида таблицы (как на 2-м скриншоте)
            useWideViewPort = true
            loadWithOverviewMode = true   // сжимать страницу под ширину экрана
            textZoom = 80                 // уменьшить масштаб текста (подберите 75–90)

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

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != null && url.contains("login.php")) {
                    view?.evaluateJavascript(getAutoFillJs(), null)
                }
                view?.evaluateJavascript(getSaveListenerJs(), null)
            }
        }

        loadConfigAndStart(savedInstanceState)
    }

    private fun getAutoFillJs(): String {
        if (savedLogin.isEmpty() || savedPass.isEmpty()) return "void(0);"
        return """
            (function() {
                var u = document.querySelector('input[name="username"]');
                var p = document.querySelector('input[name="password"]');
                if (u && p) {
                    u.value = '${escapeJs(savedLogin)}';
                    p.value = '${escapeJs(savedPass)}';
                    var btn = document.querySelector('button[type="submit"], input[type="submit"]');
                    if (btn) {
                        // btn.click(); // раскомментируйте, если нужен автоматический вход
                    }
                }
            })();
        """.trimIndent()
    }

    private fun getSaveListenerJs(): String {
        return """
            (function() {
                var form = document.querySelector('form');
                if (!form) return;
                form.addEventListener('submit', function() {
                    var u = document.querySelector('input[name="username"]');
                    var p = document.querySelector('input[name="password"]');
                    if (u && p) {
                        AndroidBridge.saveCredentials(u.value, p.value);
                    }
                });
            })();
        """.trimIndent()
    }

    private fun escapeJs(s: String): String {
        return s.replace("\\", "\\\\").replace("'", "\\'").replace("\n", "\\n")
    }

    @JavascriptInterface
    fun saveCredentials(login: String, pass: String) {
        savedLogin = login
        savedPass = pass
        prefs.edit().putString("savedLogin", login).putString("savedPass", pass).apply()
    }

    private fun loadConfigAndStart(savedInstanceState: Bundle?) {
        val executor = Executors.newSingleThreadExecutor()
        val mainHandler = Handler(Looper.getMainLooper())

        executor.execute {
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
                    }
                }
                conn.disconnect()
            } catch (_: Exception) {
                // используем сохранённый/дефолтный адрес
            }

            mainHandler.post {
                if (savedInstanceState == null) {
                    webView.loadUrl(homeUrl)
                } else {
                    webView.restoreState(savedInstanceState)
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
