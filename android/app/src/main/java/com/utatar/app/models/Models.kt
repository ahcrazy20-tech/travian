package com.utatar.app.models

import java.util.UUID

/**
 * A troop unit discovered on the current page (e.g. in the barracks).
 */
data class TroopType(
    val id: String,
    val name: String,
    val icon: String,
    val max: Int,
    val index: Int,
    val inputName: String,
    val selectedCount: Int = 0
)

/**
 * Information about a scouted or discovered village.
 */
data class VillageInfo(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val x: Int,
    val y: Int,
    val distance: Double,
    val population: Int,
    val wood: Int,
    val clay: Int,
    val iron: Int,
    val wheat: Int,
    val lastScouted: Long = System.currentTimeMillis(),
    val hasTroops: Boolean = false,
    val estimatedDefense: Int = 0,
    val wallLevel: Int = 0,
    val isActive: Boolean = false,
    val alliance: String? = null
) {
    val totalResources: Int
        get() = wood + clay + iron + wheat

    val isRich: Boolean
        get() = totalResources > 1000
}

enum class RiskLevel(val label: String, val colorHex: Long) {
    LOW("منخفض", 0xFF4CAF50),
    MEDIUM("متوسط", 0xFFFF9800),
    HIGH("عالي", 0xFFF44336),
    UNKNOWN("غير معروف", 0xFF9E9E9E)
}

/**
 * An analyzed attack target derived from a scouted village.
 */
data class AttackTarget(
    val id: String = UUID.randomUUID().toString(),
    val village: VillageInfo,
    val estimatedLoot: Int,
    val riskLevel: RiskLevel,
    val recommendedTroops: Int,
    val isSafeToAttack: Boolean
)

/**
 * User-configurable settings for scouting, filtering, attacking, and retreating.
 */
data class FarmingSettings(
    // Resource filters
    val minWood: Int = 0,
    val minClay: Int = 0,
    val minIron: Int = 0,
    val minWheat: Int = 0,
    val minTotalResources: Int = 500,

    // Troop settings
    val usePercentage: Boolean = false,
    val troopPercentage: Double = 10.0,
    val fixedTroopCount: Int = 10,
    val minTroopsToSend: Int = 5,
    val maxTroopsToSend: Int = 100,

    // Target filters
    val maxDistance: Double = 50.0,
    val maxPopulation: Int = 200,
    val skipActivePlayers: Boolean = true,
    val skipAlliedPlayers: Boolean = true,
    val minWallLevel: Int = 0,
    val maxWallLevel: Int = 5,

    // Attack behavior
    val raidOnly: Boolean = true,
    val autoRetreatOnDanger: Boolean = false,
    val maxAttacksPerHour: Int = 10,
    val minDelayBetweenAttacks: Long = 30L,
    val maxDelayBetweenAttacks: Long = 120L,

    // Spy settings
    val autoSpyBeforeAttack: Boolean = true,
    val spyIntervalMinutes: Int = 15,
    val scanRadius: Int = 10
)

enum class AttackResult(val label: String, val icon: String) {
    PENDING("قيد الانتظار", "⏳"),
    SUCCESS("نجح", "✅"),
    FAILED("فشل", "❌"),
    CANCELLED("ملغي", "🚫")
}

data class AttackRecord(
    val id: String = UUID.randomUUID().toString(),
    val target: String,
    val coordinates: String,
    val time: Long = System.currentTimeMillis(),
    val troopsSent: Int,
    val result: AttackResult,
    val loot: Int = 0
)

data class ResourceSnapshot(
    val wood: Int,
    val clay: Int,
    val iron: Int,
    val wheat: Int
) {
    val total: Int get() = wood + clay + iron + wheat
}

data class PageScanResult(
    val resources: ResourceSnapshot,
    val troops: List<TroopType>,
    val diagnosticText: String
)
