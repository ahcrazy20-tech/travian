package com.utatar.app.viewmodel

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.utatar.app.logic.BotLogic
import com.utatar.app.logic.JsScripts
import com.utatar.app.models.TroopType
import com.utatar.app.notifications.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Android ViewModel port of iOS WebViewModel.swift.
 */
class WebViewModel(application: Application) : AndroidViewModel(application) {

    private var webView: WebView? = null
    private var automationJob: Job? = null

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _currentURL = MutableStateFlow(JsScripts.GAME_URL)
    val currentURL: StateFlow<String> = _currentURL.asStateFlow()

    private val _canGoBack = MutableStateFlow(false)
    val canGoBack: StateFlow<Boolean> = _canGoBack.asStateFlow()

    private val _canGoForward = MutableStateFlow(false)
    val canGoForward: StateFlow<Boolean> = _canGoForward.asStateFlow()

    private val _showAlert = MutableStateFlow(false)
    val showAlert: StateFlow<Boolean> = _showAlert.asStateFlow()

    private val _alertMessage = MutableStateFlow("")
    val alertMessage: StateFlow<String> = _alertMessage.asStateFlow()

    // Automation flags
    private val _isAutomationEnabled = MutableStateFlow(false)
    val isAutomationEnabled: StateFlow<Boolean> = _isAutomationEnabled.asStateFlow()

    private val _autoCollectResources = MutableStateFlow(false)
    val autoCollectResources: StateFlow<Boolean> = _autoCollectResources.asStateFlow()

    private val _autoBuild = MutableStateFlow(false)
    val autoBuild: StateFlow<Boolean> = _autoBuild.asStateFlow()

    private val _autoTrainTroops = MutableStateFlow(false)
    val autoTrainTroops: StateFlow<Boolean> = _autoTrainTroops.asStateFlow()

    private val _notifyOnAttack = MutableStateFlow(true)
    val notifyOnAttack: StateFlow<Boolean> = _notifyOnAttack.asStateFlow()

    private val _notifyOnFullStorage = MutableStateFlow(true)
    val notifyOnFullStorage: StateFlow<Boolean> = _notifyOnFullStorage.asStateFlow()

    // Resources
    private val _woodCount = MutableStateFlow(0)
    val woodCount: StateFlow<Int> = _woodCount.asStateFlow()

    private val _clayCount = MutableStateFlow(0)
    val clayCount: StateFlow<Int> = _clayCount.asStateFlow()

    private val _ironCount = MutableStateFlow(0)
    val ironCount: StateFlow<Int> = _ironCount.asStateFlow()

    private val _wheatCount = MutableStateFlow(0)
    val wheatCount: StateFlow<Int> = _wheatCount.asStateFlow()

    // Troops & diagnostics
    private val _discoveredTroops = MutableStateFlow<List<TroopType>>(emptyList())
    val discoveredTroops: StateFlow<List<TroopType>> = _discoveredTroops.asStateFlow()

    private val _lastScanMessage = MutableStateFlow("افتح صفحة الثكنات واضغط فحص لاكتشاف الجنود.")
    val lastScanMessage: StateFlow<String> = _lastScanMessage.asStateFlow()

    private val _pageDiagnostic = MutableStateFlow("")
    val pageDiagnostic: StateFlow<String> = _pageDiagnostic.asStateFlow()

    private val _lastJSResult = MutableStateFlow("")
    val lastJSResult: StateFlow<String> = _lastJSResult.asStateFlow()

    fun attachWebView(wv: WebView) {
        webView = wv
        updateNavigationState()
    }

    fun updateLoadingState(loading: Boolean, url: String?) {
        _isLoading.value = loading
        if (!url.isNullOrBlank()) {
            _currentURL.value = url
        }
        updateNavigationState()
    }

    fun updateNavigationState() {
        webView?.let {
            _canGoBack.value = it.canGoBack()
            _canGoForward.value = it.canGoForward()
        }
    }

    fun loadGame() {
        webView?.loadUrl(JsScripts.GAME_URL)
    }

    fun refresh() {
        webView?.reload()
    }

    fun goBack(): Boolean {
        val wv = webView ?: return false
        return if (wv.canGoBack()) {
            wv.goBack()
            updateNavigationState()
            true
        } else {
            false
        }
    }

    fun goForward() {
        webView?.let {
            if (it.canGoForward()) {
                it.goForward()
                updateNavigationState()
            }
        }
    }

    fun dismissAlert() {
        _showAlert.value = false
    }

    fun showMessage(message: String) {
        _alertMessage.value = message
        _showAlert.value = true
    }

    fun onAttackDetected(count: Int) {
        if (_notifyOnAttack.value) {
            NotificationHelper.sendNotification(
                getApplication(),
                "⚔️ تحذير هجوم!",
                "تم رصد $count تنبيه/هجوم على الصفحة!"
            )
        }
    }

    fun setAutoCollectResources(enabled: Boolean) {
        _autoCollectResources.value = enabled
    }

    fun setAutoBuild(enabled: Boolean) {
        _autoBuild.value = enabled
    }

    fun setAutoTrainTroops(enabled: Boolean) {
        _autoTrainTroops.value = enabled
    }

    fun setNotifyOnAttack(enabled: Boolean) {
        _notifyOnAttack.value = enabled
    }

    fun setNotifyOnFullStorage(enabled: Boolean) {
        _notifyOnFullStorage.value = enabled
    }

    fun toggleAutomation() {
        val next = !_isAutomationEnabled.value
        _isAutomationEnabled.value = next
        if (next) {
            startAutomationLoop()
        } else {
            stopAutomationLoop()
        }
    }

    private fun startAutomationLoop() {
        automationJob?.cancel()
        automationJob = viewModelScope.launch {
            while (isActive && _isAutomationEnabled.value) {
                runAutomationCycle()
                delay(30_000L)
            }
        }
    }

    private fun stopAutomationLoop() {
        automationJob?.cancel()
        automationJob = null
    }

    fun runAutomationCycle() {
        collectGameState()
        if (_autoCollectResources.value) {
            executeAutoCollect()
        }
        if (_autoBuild.value) {
            executeAutoBuild()
        }
        if (_autoTrainTroops.value) {
            trainSelectedTroops()
        }
        if (_notifyOnAttack.value) {
            checkIncomingAttacks()
        }
        if (_notifyOnFullStorage.value) {
            checkFullStorage()
        }
    }

    fun collectGameState() {
        evaluateJS(JsScripts.collectResourcesJS) { raw ->
            BotLogic.parseResourcesJson(raw)?.let { res ->
                _woodCount.value = res.wood
                _clayCount.value = res.clay
                _ironCount.value = res.iron
                _wheatCount.value = res.wheat
            }
        }
    }

    fun executeAutoCollect() {
        evaluateJS(JsScripts.autoCollectJS) {
            collectGameState()
        }
    }

    fun executeAutoBuild() {
        evaluateJS(JsScripts.autoBuildJS) {
            collectGameState()
        }
    }

    fun detectTroops() {
        evaluateJS(JsScripts.detectTroopsAndStateJS) { raw ->
            val scan = BotLogic.parsePageScanResult(raw)
            if (scan == null) {
                _lastScanMessage.value = "تعذر قراءة الصفحة. تأكد إن اللعبة محمّلة بالكامل."
                return@evaluateJS
            }
            _woodCount.value = scan.resources.wood
            _clayCount.value = scan.resources.clay
            _ironCount.value = scan.resources.iron
            _wheatCount.value = scan.resources.wheat
            _discoveredTroops.value = scan.troops
            _pageDiagnostic.value = scan.diagnosticText

            _lastScanMessage.value = if (scan.troops.isEmpty()) {
                "لم نجد مدخلات جنود واضحة. افتح صفحة الثكنات ثم اضغط فحص."
            } else {
                "لقينا ${scan.troops.size} نوع! اختار وحدّد العدد."
            }
        }
    }

    fun inspectPage() {
        detectTroops()
    }

    fun updateTroopSelection(troopId: String, count: Int) {
        _discoveredTroops.value = _discoveredTroops.value.map { troop ->
            if (troop.id == troopId) {
                val clamped = if (troop.max > 0) count.coerceIn(0, troop.max) else count.coerceAtLeast(0)
                troop.copy(selectedCount = clamped)
            } else {
                troop
            }
        }
    }

    fun trainSelectedTroops() {
        val selected = _discoveredTroops.value
            .filter { it.selectedCount > 0 && it.inputName.isNotBlank() }
            .map { it.inputName to it.selectedCount }

        if (selected.isEmpty()) {
            _lastScanMessage.value = "حدّد عدد جندي واحد على الأقل قبل التدريب."
            return
        }

        val js = JsScripts.buildTrainTroopsJS(selected)
        evaluateJS(js) { raw ->
            _lastScanMessage.value = "تم إرسال أمر التدريب (${selected.size} نوع)."
            _lastJSResult.value = BotLogic.decodeJsResult(raw) ?: "done"
        }
    }

    private fun checkIncomingAttacks() {
        evaluateJS(JsScripts.checkAttacksJS) { raw ->
            if (raw == "true") {
                onAttackDetected(1)
            }
        }
    }

    private fun checkFullStorage() {
        evaluateJS(JsScripts.checkStorageFullJS) { raw ->
            if (raw == "true") {
                NotificationHelper.sendNotification(
                    getApplication(),
                    "📦 المخزن ممتلئ!",
                    "أحد المخازن وصل للحد الأقصى، استخدم الموارد الآن."
                )
            }
        }
    }

    fun runCustomJS(script: String) {
        if (script.isBlank()) return
        evaluateJS(script) { raw ->
            _lastJSResult.value = BotLogic.decodeJsResult(raw) ?: "null"
        }
    }

    private fun evaluateJS(script: String, onResult: ((String?) -> Unit)? = null) {
        val wv = webView ?: return
        wv.post {
            wv.evaluateJavascript(script) { value ->
                onResult?.invoke(value)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopAutomationLoop()
        webView = null
    }
}
