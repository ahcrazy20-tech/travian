package com.utatar.app

import com.utatar.app.logic.BotLogic
import com.utatar.app.logic.JsScripts
import com.utatar.app.models.FarmingSettings
import com.utatar.app.models.RiskLevel
import com.utatar.app.models.VillageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BotLogicTest {

    private fun sampleVillage(
        wood: Int = 500,
        clay: Int = 400,
        iron: Int = 300,
        wheat: Int = 200,
        distance: Double = 10.0,
        population: Int = 50,
        wallLevel: Int = 1,
        hasTroops: Boolean = false,
        isActive: Boolean = false,
        alliance: String? = null
    ) = VillageInfo(
        name = "قرية اختبار",
        x = 12,
        y = -8,
        distance = distance,
        population = population,
        wood = wood,
        clay = clay,
        iron = iron,
        wheat = wheat,
        hasTroops = hasTroops,
        wallLevel = wallLevel,
        isActive = isActive,
        alliance = alliance
    )

    @Test
    fun passesResourceFilter_acceptsValidVillage() {
        val settings = FarmingSettings(minTotalResources = 1000, maxDistance = 20.0)
        assertTrue(BotLogic.passesResourceFilter(sampleVillage(), settings))
    }

    @Test
    fun passesResourceFilter_rejectsLowResourcesOrAlliesOrActive() {
        val settings = FarmingSettings(minTotalResources = 1500)
        assertFalse(BotLogic.passesResourceFilter(sampleVillage(), settings))

        val strictSettings = FarmingSettings(skipAlliedPlayers = true, skipActivePlayers = true)
        assertFalse(BotLogic.passesResourceFilter(sampleVillage(alliance = "ALLY"), strictSettings))
        assertFalse(BotLogic.passesResourceFilter(sampleVillage(isActive = true), strictSettings))
        assertFalse(BotLogic.passesResourceFilter(sampleVillage(wallLevel = 10), strictSettings))
    }

    @Test
    fun calculateTroopCount_handlesFixedAndPercentageWithBounds() {
        val fixed = FarmingSettings(usePercentage = false, fixedTroopCount = 25, minTroopsToSend = 5, maxTroopsToSend = 50)
        assertEquals(25, BotLogic.calculateTroopCount(100, fixed))
        assertEquals(15, BotLogic.calculateTroopCount(15, fixed))

        val percent = FarmingSettings(usePercentage = true, troopPercentage = 20.0, minTroopsToSend = 5, maxTroopsToSend = 50)
        assertEquals(20, BotLogic.calculateTroopCount(100, percent))
        assertEquals(50, BotLogic.calculateTroopCount(500, percent))
        assertEquals(5, BotLogic.calculateTroopCount(10, percent))
    }

    @Test
    fun analyzeTarget_classifiesRiskLevels() {
        val settings = FarmingSettings()

        val lowTarget = BotLogic.analyzeTarget(sampleVillage(hasTroops = false, wallLevel = 1), settings)
        assertNotNull(lowTarget)
        assertEquals(RiskLevel.LOW, lowTarget?.riskLevel)
        assertTrue(lowTarget?.isSafeToAttack == true)

        val highTarget = BotLogic.analyzeTarget(sampleVillage(hasTroops = true), settings)
        assertNotNull(highTarget)
        assertEquals(RiskLevel.HIGH, highTarget?.riskLevel)
        assertFalse(highTarget?.isSafeToAttack == true)

        val skipped = BotLogic.analyzeTarget(sampleVillage(distance = 999.0), settings)
        assertNull(skipped)
    }

    @Test
    fun decodeJsResult_unwrapsQuotedJsonString() {
        val raw = "\"{\\\"wood\\\":120,\\\"clay\\\":80,\\\"iron\\\":60,\\\"wheat\\\":40}\""
        val res = BotLogic.parseResourcesJson(raw)
        assertNotNull(res)
        assertEquals(120, res?.wood)
        assertEquals(80, res?.clay)
        assertEquals(60, res?.iron)
        assertEquals(40, res?.wheat)
        assertEquals(300, res?.total)
    }

    @Test
    fun parsePageScanResult_parsesTroopsAndResources() {
        val raw = """
            "{\"resources\":{\"wood\":500,\"clay\":300,\"iron\":200,\"wheat\":100},\"troops\":[{\"id\":\"t1\",\"name\":\"مقاتل\",\"icon\":\"⚔️\",\"max\":45,\"index\":0,\"inputName\":\"t1\"}],\"meta\":{\"url\":\"https://utatar.com\",\"numInputs\":3,\"sampleInputs\":[\"t1 | max=45\"]}}"
        """.trimIndent()
        val scan = BotLogic.parsePageScanResult(raw)
        assertNotNull(scan)
        assertEquals(500, scan?.resources?.wood)
        assertEquals(1, scan?.troops?.size)
        assertEquals("t1", scan?.troops?.first()?.inputName)
        assertEquals(45, scan?.troops?.first()?.max)
    }

    @Test
    fun parseVillagesJson_handlesCoordinatesAndAlliance() {
        val raw = """
            "[{\"name\":\"الشمال\",\"x\":5,\"y\":-3,\"distance\":5.831,\"population\":40,\"wood\":300,\"clay\":200,\"iron\":100,\"wheat\":50,\"hasTroops\":false,\"wallLevel\":2,\"isActive\":false,\"alliance\":\"\"}]"
        """.trimIndent()
        val villages = BotLogic.parseVillagesJson(raw)
        assertEquals(1, villages.size)
        assertEquals("الشمال", villages[0].name)
        assertEquals(5.83, villages[0].distance, 0.001)
        assertNull(villages[0].alliance)
    }

    @Test
    fun escapeJsString_escapesQuotesAndBackslashes() {
        val escaped = BotLogic.escapeJsString("قرية 'الأمل' \"1\"\\test")
        assertEquals("قرية \\'الأمل\\' \\\"1\\\"\\\\test", escaped)

        val script = JsScripts.buildSendAttackJS(sampleVillage(), 15, true)
        assertTrue(script.contains("'12'"))
        assertTrue(script.contains("'-8'"))
        assertTrue(script.contains("raid"))
    }
}
