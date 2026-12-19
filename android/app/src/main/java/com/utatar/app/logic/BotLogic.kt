package com.utatar.app.logic

import com.utatar.app.models.AttackTarget
import com.utatar.app.models.FarmingSettings
import com.utatar.app.models.PageScanResult
import com.utatar.app.models.ResourceSnapshot
import com.utatar.app.models.RiskLevel
import com.utatar.app.models.TroopType
import com.utatar.app.models.VillageInfo
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Pure Kotlin business logic & JSON parsing helpers, kept free of Android framework classes
 * so everything can be covered by fast JVM unit tests.
 */
object BotLogic {

    /**
     * Android WebView.evaluateJavascript wraps returned strings in JSON quotes.
     * This unwraps a quoted JSON string safely, or returns the raw value if it's already an object/array.
     */
    fun decodeJsResult(raw: String?): String? {
        if (raw == null || raw == "null" || raw == "undefined") return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return try {
            val tok = JSONTokener(trimmed).nextValue()
            when (tok) {
                is String -> tok
                is JSONObject -> tok.toString()
                is JSONArray -> tok.toString()
                else -> trimmed
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    /**
     * Escapes a dynamic string for safe inclusion inside a single-quoted JS literal.
     */
    fun escapeJsString(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }

    /**
     * Checks whether a village passes all configured resource & target filters.
     */
    fun passesResourceFilter(village: VillageInfo, settings: FarmingSettings): Boolean {
        if (village.wood < settings.minWood) return false
        if (village.clay < settings.minClay) return false
        if (village.iron < settings.minIron) return false
        if (village.wheat < settings.minWheat) return false
        if (village.totalResources < settings.minTotalResources) return false

        if (village.distance > settings.maxDistance) return false
        if (village.population > settings.maxPopulation) return false
        if (settings.skipActivePlayers && village.isActive) return false
        if (settings.skipAlliedPlayers && !village.alliance.isNullOrBlank()) return false
        if (village.wallLevel < settings.minWallLevel || village.wallLevel > settings.maxWallLevel) {
            return false
        }
        return true
    }

    /**
     * Computes how many troops to send based on either percentage of available troops or fixed count.
     */
    fun calculateTroopCount(availableTroops: Int, settings: FarmingSettings): Int {
        val rawCount = if (settings.usePercentage) {
            val percentage = settings.troopPercentage.coerceIn(0.0, 100.0)
            ceil(availableTroops * (percentage / 100.0)).toInt()
        } else {
            settings.fixedTroopCount
        }
        return max(
            settings.minTroopsToSend,
            min(settings.maxTroopsToSend, min(availableTroops, rawCount))
        )
    }

    /**
     * Analyzes a village and returns an [AttackTarget] if it qualifies, or null if skipped.
     */
    fun analyzeTarget(village: VillageInfo, settings: FarmingSettings): AttackTarget? {
        if (!passesResourceFilter(village, settings)) return null

        val riskLevel = when {
            village.hasTroops || village.estimatedDefense > 100 -> RiskLevel.HIGH
            village.wallLevel > 3 || village.population > 100 -> RiskLevel.MEDIUM
            village.totalResources > 500 -> RiskLevel.LOW
            else -> RiskLevel.UNKNOWN
        }

        val isSafe = riskLevel == RiskLevel.LOW && !village.hasTroops && !village.isActive
        val baseTroops = max(settings.minTroopsToSend, village.totalResources / 100)
        val recommendedTroops = min(
            settings.maxTroopsToSend,
            baseTroops + if (village.hasTroops) 5 else 0
        )

        return AttackTarget(
            village = village,
            estimatedLoot = village.totalResources,
            riskLevel = riskLevel,
            recommendedTroops = recommendedTroops,
            isSafeToAttack = isSafe
        )
    }

    /**
     * Filters, evaluates, and sorts targets by lowest risk first, then highest loot.
     */
    fun buildAttackTargets(
        villages: List<VillageInfo>,
        settings: FarmingSettings
    ): List<AttackTarget> {
        return villages
            .mapNotNull { analyzeTarget(it, settings) }
            .sortedWith(
                compareBy<AttackTarget> {
                    when (it.riskLevel) {
                        RiskLevel.LOW -> 0
                        RiskLevel.MEDIUM -> 1
                        RiskLevel.UNKNOWN -> 2
                        RiskLevel.HIGH -> 3
                    }
                }.thenByDescending { it.estimatedLoot }
            )
    }

    fun parseResourcesJson(rawResult: String?): ResourceSnapshot? {
        val jsonStr = decodeJsResult(rawResult) ?: return null
        return try {
            val obj = JSONObject(jsonStr)
            ResourceSnapshot(
                wood = obj.optInt("wood", 0),
                clay = obj.optInt("clay", 0),
                iron = obj.optInt("iron", 0),
                wheat = obj.optInt("wheat", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parsePageScanResult(rawResult: String?): PageScanResult? {
        val jsonStr = decodeJsResult(rawResult) ?: return null
        return try {
            val obj = JSONObject(jsonStr)
            val resObj = obj.optJSONObject("resources")
            val resources = ResourceSnapshot(
                wood = resObj?.optInt("wood", 0) ?: 0,
                clay = resObj?.optInt("clay", 0) ?: 0,
                iron = resObj?.optInt("iron", 0) ?: 0,
                wheat = resObj?.optInt("wheat", 0) ?: 0
            )

            val troopsArr = obj.optJSONArray("troops") ?: JSONArray()
            val troops = mutableListOf<TroopType>()
            for (i in 0 until troopsArr.length()) {
                val t = troopsArr.optJSONObject(i) ?: continue
                val id = t.optString("id", "troop_$i")
                val name = t.optString("name", "جندي ${i + 1}")
                val icon = t.optString("icon", "⚔️")
                val maxCount = t.optInt("max", 0)
                val index = t.optInt("index", i)
                val inputName = t.optString("inputName", "")
                troops.add(
                    TroopType(
                        id = id,
                        name = name,
                        icon = icon,
                        max = maxCount,
                        index = index,
                        inputName = inputName,
                        selectedCount = 0
                    )
                )
            }

            val meta = obj.optJSONObject("meta")
            val diagBuilder = StringBuilder()
            diagBuilder.append("URL: ").append(meta?.optString("url", "?") ?: "?").append('\n')
            diagBuilder.append("الموارد: 🌲").append(resources.wood)
                .append(" 🧱").append(resources.clay)
                .append(" ⛏️").append(resources.iron)
                .append(" 🌾").append(resources.wheat).append('\n')
            diagBuilder.append("عدد المدخلات الرقمية: ")
                .append(meta?.optInt("numInputs", 0) ?: 0).append('\n')
            diagBuilder.append("عدد العناصر المكتشفة: ").append(troops.size)

            val samples = meta?.optJSONArray("sampleInputs")
            if (samples != null && samples.length() > 0) {
                diagBuilder.append("\nنماذج حقول:")
                for (i in 0 until min(5, samples.length())) {
                    diagBuilder.append("\n• ").append(samples.optString(i))
                }
            }

            PageScanResult(
                resources = resources,
                troops = troops,
                diagnosticText = diagBuilder.toString()
            )
        } catch (_: Exception) {
            null
        }
    }

    fun parseVillagesJson(rawResult: String?): List<VillageInfo> {
        val jsonStr = decodeJsResult(rawResult) ?: return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            val result = mutableListOf<VillageInfo>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val distance = obj.optDouble("distance", 0.0)
                result.add(
                    VillageInfo(
                        name = obj.optString("name", "قرية غير معروفة"),
                        x = obj.optInt("x", 0),
                        y = obj.optInt("y", 0),
                        distance = (distance * 100.0).roundToInt() / 100.0,
                        population = obj.optInt("population", 0),
                        wood = obj.optInt("wood", 0),
                        clay = obj.optInt("clay", 0),
                        iron = obj.optInt("iron", 0),
                        wheat = obj.optInt("wheat", 0),
                        hasTroops = obj.optBoolean("hasTroops", false),
                        estimatedDefense = obj.optInt("estimatedDefense", 0),
                        wallLevel = obj.optInt("wallLevel", 0),
                        isActive = obj.optBoolean("isActive", false),
                        alliance = obj.optString("alliance", "").ifBlank { null }
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
