package com.utatar.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.utatar.app.logic.JsScripts
import com.utatar.app.viewmodel.SpyAttackBot
import com.utatar.app.viewmodel.WebViewModel
import org.json.JSONObject

private class GameObserverBridge(
    private val viewModel: WebViewModel
) {
    @JavascriptInterface
    fun postMessage(rawJson: String) {
        try {
            val obj = JSONObject(rawJson)
            when (obj.optString("type")) {
                "attackDetected" -> viewModel.onAttackDetected(obj.optInt("count", 1))
                "alert" -> {
                    val msg = obj.optString("message", "")
                    if (msg.isNotBlank()) viewModel.showMessage(msg)
                }
            }
        } catch (_: Exception) {
            // Ignore malformed JS bridge payloads
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewContainer(
    viewModel: WebViewModel,
    spyBot: SpyAttackBot,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadsImagesAutomatically = true
                    mediaPlaybackRequiresUserGesture = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    setSupportMultipleWindows(true)
                    javaScriptCanOpenWindowsAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    userAgentString = JsScripts.MOBILE_USER_AGENT
                }

                addJavascriptInterface(GameObserverBridge(viewModel), "AndroidGameObserver")

                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        viewModel.updateLoadingState(true, url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        viewModel.updateLoadingState(false, url)
                        view?.evaluateJavascript(JsScripts.pageMonitorJS, null)
                        if (viewModel.isAutomationEnabled.value) {
                            viewModel.collectGameState()
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            viewModel.updateLoadingState(false, view?.url)
                            viewModel.showMessage(
                                "خطأ في تحميل الصفحة: ${error?.description ?: "غير معروف"}"
                            )
                        }
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: Message?
                    ): Boolean {
                        val hit = view?.hitTestResult
                        val url = hit?.extra
                        if (!url.isNullOrBlank()) {
                            view.loadUrl(url)
                        }
                        return false
                    }

                    override fun onJsAlert(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?
                    ): Boolean {
                        if (!message.isNullOrBlank()) {
                            viewModel.showMessage(message)
                        }
                        result?.confirm()
                        return true
                    }
                }

                viewModel.attachWebView(this)
                spyBot.attachWebView(this)
                loadUrl(JsScripts.GAME_URL)
            }
        }
    )
}
