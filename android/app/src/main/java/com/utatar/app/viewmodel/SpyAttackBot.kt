package com.utatar.app.viewmodel

import android.app.Application
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.utatar.app.logic.BotLogic
import com.utatar.app.logic.JsScripts
import com.utatar.app.models.AttackRecord
import com.utatar.app.models.AttackResult
import com.utatar.app.models.AttackTarget
import com.utatar.app.models.FarmingSettings
import com.utatar.app.models.VillageInfo
import com.utatar.app.notifications.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

/**
 * Android ViewModel port of iOS SpyAttackBot.swift.
 */
class SpyAttackBot(application: Application) : AndroidViewModel(application) {

    private var webView: WebView? = null
    private var scoutingJob: Job? = null
    private var autoAttackJob: Job? = null
    private var incomingMonitorJob: Job? = null
    private var hourlyResetJob: Job? = null

    private val _isScouting = MutableStateFlow(false)
    val isScouting: StateFlow<Boolean> = _isScouting.asStateFlow()

    private val _isAutoAttacking = MutableStateFlow(false)
    val isAutoAttacking: StateFlow<Boolean> = _isAutoAttacking.asStateFlow()

    private val _scoutedVillages = MutableStateFlow<List<VillageInfo>>(emptyList())
    val scoutedVillages: StateFlow<List<VillageInfo>> = _scoutedVillages.asStateFlow()

    private val _attackTargets = MutableStateFlow<List<AttackTarget>>(emptyList())
    val attackTargets: StateFlow<List<AttackTarget>> = _attackTargets.asStateFlow()

    private val _attackHistory = MutableStateFlow<List<AttackRecord>>(emptyList())
    val attackHistory: StateFlow<List<AttackRecord>> = _attackHistory.asStateFlow()

    private val _farmingSettings = MutableStateFlow(FarmingSettings())
    val farmingSettings: StateFlow<FarmingSettings> = _farmingSettings.asStateFlow()

    private val _statusMessage = MutableStateFlow("جاهز للتجسس والهجوم")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _attacksThisHour = MutableStateFlow(0)
    val attacksThisHour: StateFlow<Int> = _attacksThisHour.asStateFlow()

    private val _lastScanTime = MutableStateFlow<Long?>(null)
    val lastScanTime: StateFlow<Long?> = _lastScanTime.asStateFlow()

    init {
        startHourlyResetTimer()
    }

    fun attachWebView(wv: WebView) {
        webView = wv
    }

    fun updateSettings(transform: (FarmingSettings) -> FarmingSettings) {
        _farmingSettings.value = transform(_farmingSettings.value)
        recomputeTargets()
    }

    fun startScouting() {
        if (_isScouting.value) return
        _isScouting.value = true
        _statusMessage.value = "🔍 جاري البحث عن القرى..."
        scoutingJob?.cancel()
        scoutingJob = viewModelScope.launch {
            while (isActive && _isScouting.value) {
                scoutNearbyVillages()
                val minutes = _farmingSettings.value.spyIntervalMinutes.coerceAtLeast(1)
                delay(minutes * 60_000L)
            }
        }
    }

    fun stopScouting() {
        _isScouting.value = false
        scoutingJob?.cancel()
        scoutingJob = null
        _statusMessage.value = "⏹️ تم إيقاف التجسس"
    }

    fun scoutNearbyVillages() {
        evaluateJS(JsScripts.scoutNearbyVillagesJS) { raw ->
            val found = BotLogic.parseVillagesJson(raw)
            _lastScanTime.value = System.currentTimeMillis()
            if (found.isEmpty()) {
                _statusMessage.value = "لم يتم العثور على قرى في الصفحة الحالية (افتح الخريطة)."
                return@evaluateJS
            }
            val merged = _scoutedVillages.value.toMutableList()
            found.forEach { village ->
                val idx = merged.indexOfFirst { it.x == village.x && it.y == village.y }
                if (idx >= 0) {
                    merged[idx] = village
                } else {
                    merged.add(village)
                }
            }
            _scoutedVillages.value = merged
            recomputeTargets()
            _statusMessage.value = "✅ تم فحص ${merged.size} قرية | الأهداف المناسبة: ${_attackTargets.value.size}"
        }
    }

    fun scanVillageDetails() {
        evaluateJS(JsScripts.scanVillageDetailsJS) { raw ->
            val decoded = BotLogic.decodeJsResult(raw) ?: return@evaluateJS
            try {
                val obj = JSONObject(decoded)
                val info = VillageInfo(
                    name = "القرية الحالية",
                    x = 0,
                    y = 0,
                    distance = 0.0,
                    population = 0,
                    wood = obj.optInt("wood", 0),
                    clay = obj.optInt("clay", 0),
                    iron = obj.optInt("iron", 0),
                    wheat = obj.optInt("wheat", 0),
                    wallLevel = obj.optInt("wallLevel", 0)
                )
                _statusMessage.value =
                    "📊 السور: ${info.wallLevel} | الموارد: ${info.totalResources}"
            } catch (_: Exception) {
                _statusMessage.value = "تعذر تحليل تفاصيل القرية."
            }
        }
    }

    fun startAutoAttack() {
        if (_isAutoAttacking.value) return
        _isAutoAttacking.value = true
        _statusMessage.value = "⚔️ تم تفعيل الهجوم التلقائي"

        autoAttackJob?.cancel()
        autoAttackJob = viewModelScope.launch {
            while (isActive && _isAutoAttacking.value) {
                val settings = _farmingSettings.value
                if (_attacksThisHour.value >= settings.maxAttacksPerHour) {
                    _statusMessage.value = "⏸️ وصلنا للحد الأقصى للهجمات في الساعة (${settings.maxAttacksPerHour})"
                    delay(60_000L)
                    continue
                }

                val target = _attackTargets.value.firstOrNull { it.isSafeToAttack }
                    ?: _attackTargets.value.firstOrNull()

                if (target != null) {
                    executeAttackOnTarget(target)
                } else {
                    _statusMessage.value = "⏳ لا توجد أهداف مناسبة حالياً..."
                }

                val minDelay = settings.minDelayBetweenAttacks.coerceAtLeast(10L)
                val maxDelay = settings.maxDelayBetweenAttacks.coerceAtLeast(minDelay)
                val delaySec = Random.nextLong(minDelay, maxDelay + 1L)
                delay(delaySec * 1000L)
            }
        }

        if (_farmingSettings.value.autoRetreatOnDanger) {
            startIncomingMonitor()
        }
    }

    fun stopAutoAttack() {
        _isAutoAttacking.value = false
        autoAttackJob?.cancel()
        autoAttackJob = null
        incomingMonitorJob?.cancel()
        incomingMonitorJob = null
        _statusMessage.value = "⏹️ تم إيقاف الهجوم التلقائي"
    }

    fun sendAttackManually(target: AttackTarget) {
        executeAttackOnTarget(target)
    }

    private fun executeAttackOnTarget(target: AttackTarget) {
        val settings = _farmingSettings.value
        evaluateJS(JsScripts.getAvailableTroopsJS) { rawCount ->
            val available = rawCount?.trim()?.toIntOrNull() ?: settings.fixedTroopCount
            val countToSend = BotLogic.calculateTroopCount(
                availableTroops = if (available > 0) available else settings.fixedTroopCount,
                settings = settings
            )

            val attackJS = JsScripts.buildSendAttackJS(
                village = target.village,
                troopsCount = countToSend,
                raidOnly = settings.raidOnly
            )

            evaluateJS(attackJS) { resultRaw ->
                val decoded = BotLogic.decodeJsResult(resultRaw)
                val submitted = try {
                    JSONObject(decoded ?: "{}").optBoolean("submitted", false)
                } catch (_: Exception) {
                    false
                }

                val record = AttackRecord(
                    target = target.village.name,
                    coordinates = "(${target.village.x}|${target.village.y})",
                    troopsSent = countToSend,
                    result = if (submitted) AttackResult.SUCCESS else AttackResult.PENDING,
                    loot = target.estimatedLoot
                )
                _attackHistory.value = listOf(record) + _attackHistory.value.take(49)
                _attacksThisHour.value += 1
                _statusMessage.value =
                    "⚔️ تم إرسال $countToSend جندي إلى ${target.village.name}"

                NotificationHelper.sendNotification(
                    getApplication(),
                    "⚔️ هجوم مرسل",
                    "${target.village.name} (${target.village.x}|${target.village.y}) - $countToSend جندي"
                )
            }
        }
    }

    private fun startIncomingMonitor() {
        incomingMonitorJob?.cancel()
        incomingMonitorJob = viewModelScope.launch {
            while (isActive && _isAutoAttacking.value && _farmingSettings.value.autoRetreatOnDanger) {
                evaluateJS(JsScripts.checkAttacksJS) { raw ->
                    if (raw == "true") {
                        evaluateJS(JsScripts.executeRetreatJS)
                        NotificationHelper.sendNotification(
                            getApplication(),
                            "🛡️ هروب تلقائي!",
                            "تم رصد هجوم قادم وتم تفعيل محاولة الهروب."
                        )
                    }
                }
                delay(15_000L)
            }
        }
    }

    private fun startHourlyResetTimer() {
        hourlyResetJob?.cancel()
        hourlyResetJob = viewModelScope.launch {
            while (isActive) {
                delay(3_600_000L)
                _attacksThisHour.value = 0
            }
        }
    }

    private fun recomputeTargets() {
        _attackTargets.value = BotLogic.buildAttackTargets(
            villages = _scoutedVillages.value,
            settings = _farmingSettings.value
        )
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
        scoutingJob?.cancel()
        autoAttackJob?.cancel()
        incomingMonitorJob?.cancel()
        hourlyResetJob?.cancel()
        webView = null
    }
}
