package com.forge.charts

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * The phone app is the Forge Charts mobile site itself.
 * https://forgechart.ir/charts/ already is the mobile view, so the WebView
 * shows that page instead of a second, different layout.
 *
 * Android 15 draws the app edge to edge. The site's top and bottom bars only
 * clear the status bar and the navigation bar when the WebView is laid out in
 * the space between them, and that space has to follow inset changes.
 */
class MainActivity : ComponentActivity() {
    private lateinit var root: FrameLayout
    private lateinit var web: WebView
    private lateinit var error: TextView
    private lateinit var retry: Button

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        root = FrameLayout(this)
        root.setBackgroundColor(CHART_BG)
        web = WebView(this)
        web.setBackgroundColor(CHART_BG)
        root.addView(
            web,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        error = TextView(this).apply {
            text = "Forge Charts could not load. Check the connection and try again."
            setTextColor(Color.parseColor("#d1d4dc"))
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            visibility = android.view.View.GONE
        }
        retry = Button(this).apply {
            text = "Retry"
            visibility = android.view.View.GONE
            setOnClickListener { loadHome() }
        }
        root.addView(
            error,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
        root.addView(
            retry,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM,
            ).apply { bottomMargin = 48 },
        )
        setContentView(root)
        applySystemBarInsets()

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = false
            textZoom = 100
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = userAgentString.replace("; wv", "")
        }
        web.addJavascriptInterface(ChromeBridge(), "ForgeChrome")
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                showError(false)
                view?.evaluateJavascript(CHROME_WATCH, null)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) showError(true)
            }
        }
        web.setDownloadListener { url, _, _, _, _ ->
            web.loadUrl(url)
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (web.canGoBack()) web.goBack() else finish()
                }
            },
        )

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState)
        } else {
            loadHome()
        }
    }

    /**
     * Keep the page between the status bar and the navigation bar, including
     * the display cutout and the keyboard. Padding is applied on the root so
     * the WebView's viewport is exactly the space the chart can use.
     */
    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.requestApplyInsets(root)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    private fun loadHome() {
        showError(false)
        web.loadUrl(HOME)
    }

    private fun showError(failed: Boolean) {
        val visibility = if (failed) android.view.View.VISIBLE else android.view.View.GONE
        error.visibility = visibility
        retry.visibility = visibility
    }

    private fun applyPageColor(value: String) {
        val color = parseCssColor(value) ?: return
        root.setBackgroundColor(color)
        web.setBackgroundColor(color)
        val light = ColorUtils.calculateLuminance(color) > 0.5
        WindowInsetsControllerCompat(window, root).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }

    private inner class ChromeBridge {
        @JavascriptInterface
        fun onColor(value: String) {
            runOnUiThread { applyPageColor(value) }
        }
    }

    companion object {
        const val HOME = "https://forgechart.ir/charts/"
        private val CHART_BG = Color.parseColor("#131722")

        private val CHROME_WATCH = """
            (function(){
              if (window.__forgeChromeWatch) return;
              window.__forgeChromeWatch = true;
              function report(){
                try {
                  var nodes = [document.body, document.documentElement, document.getElementById('root')];
                  var c = '';
                  for (var i = 0; i < nodes.length; i++) {
                    if (!nodes[i]) continue;
                    var bg = getComputedStyle(nodes[i]).backgroundColor;
                    if (bg && bg !== 'rgba(0, 0, 0, 0)' && bg !== 'transparent') { c = bg; break; }
                  }
                  if (c && window.ForgeChrome) ForgeChrome.onColor(c);
                } catch (e) {}
              }
              report();
              var obs = new MutationObserver(report);
              if (document.documentElement) {
                obs.observe(document.documentElement, {attributes:true, attributeFilter:['class','style','data-theme']});
              }
              if (document.body) {
                obs.observe(document.body, {attributes:true, attributeFilter:['class','style']});
              }
            })();
        """.trimIndent()

        private fun parseCssColor(raw: String?): Int? {
            if (raw.isNullOrBlank()) return null
            val value = raw.trim().trim('"')
            if (value.startsWith("#")) {
                return runCatching { Color.parseColor(value) }.getOrNull()
            }
            val match = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)""").find(value) ?: return null
            val (r, g, b) = match.destructured
            return Color.rgb(r.toInt(), g.toInt(), b.toInt())
        }
    }
}
