package com.utatar.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.utatar.app.models.AttackRecord
import com.utatar.app.models.AttackTarget
import com.utatar.app.models.VillageInfo
import com.utatar.app.viewmodel.SpyAttackBot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SpyAttackPanel(
    bot: SpyAttackBot,
    onDismiss: () -> Unit
) {
    val isScouting by bot.isScouting.collectAsState()
    val isAutoAttacking by bot.isAutoAttacking.collectAsState()
    val villages by bot.scoutedVillages.collectAsState()
    val targets by bot.attackTargets.collectAsState()
    val history by bot.attackHistory.collectAsState()
    val status by bot.statusMessage.collectAsState()
    val attacksThisHour by bot.attacksThisHour.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Color(0xFF1A1A1A).copy(alpha = 0.96f))
                .clickable(enabled = false) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🕵️ بوت التجسس والهجوم",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(onClick = { showSettings = !showSettings }) {
                        Icon(Icons.Filled.Settings, contentDescription = "إعدادات الفارم", tint = Color(0xFF2196F3))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.Gray)
                    }
                }
            }

            // Status bar
            Text(
                text = "$status  |  هجمات الساعة: $attacksThisHour",
                color = Color(0xFFFFD54F),
                fontSize = 12.sp
            )

            // Main control buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { if (isScouting) bot.stopScouting() else bot.startScouting() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isScouting) Color(0xFFE53935) else Color(0xFF2196F3)
                    )
                ) {
                    Text(if (isScouting) "إيقاف التجسس" else "بدء التجسس", fontSize = 12.sp)
                }
                Button(
                    onClick = { if (isAutoAttacking) bot.stopAutoAttack() else bot.startAutoAttack() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isAutoAttacking) Color(0xFFE53935) else Color(0xFFFF9800)
                    )
                ) {
                    Text(if (isAutoAttacking) "إيقاف الهجوم" else "هجوم تلقائي", fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { bot.scoutNearbyVillages() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) {
                    Text("فحص الخريطة الآن", fontSize = 12.sp)
                }
                Button(
                    onClick = { bot.scanVillageDetails() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9C27B0))
                ) {
                    Text("فحص القرية الحالية", fontSize = 12.sp)
                }
            }

            if (showSettings) {
                FarmingSettingsSection(bot = bot)
            } else {
                // Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TabPill("الأهداف (${targets.size})", selectedTab == 0) { selectedTab = 0 }
                    TabPill("القرى (${villages.size})", selectedTab == 1) { selectedTab = 1 }
                    TabPill("السجل (${history.size})", selectedTab == 2) { selectedTab = 2 }
                }

                HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (selectedTab) {
                        0 -> {
                            if (targets.isEmpty()) {
                                Text("لا توجد أهداف مطابقة للفلاتر حالياً.", color = Color.Gray, fontSize = 13.sp)
                            } else {
                                targets.forEach { target ->
                                    TargetRow(target = target, onAttack = { bot.sendAttackManually(target) })
                                }
                            }
                        }

                        1 -> {
                            if (villages.isEmpty()) {
                                Text("لم يتم رصد قرى بعد.", color = Color.Gray, fontSize = 13.sp)
                            } else {
                                villages.forEach { village ->
                                    VillageRow(village = village)
                                }
                            }
                        }

                        2 -> {
                            if (history.isEmpty()) {
                                Text("لا يوجد سجل هجمات بعد.", color = Color.Gray, fontSize = 13.sp)
                            } else {
                                history.forEach { record ->
                                    AttackRecordRow(record = record)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun TabPill(title: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF2196F3).copy(alpha = 0.25f) else Color.Transparent)
    ) {
        Text(
            text = title,
            color = if (selected) Color(0xFF64B5F6) else Color.Gray,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun TargetRow(target: AttackTarget, onAttack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${target.village.name} (${target.village.x}|${target.village.y})",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "الموارد: ${target.estimatedLoot} | المخاطرة: ${target.riskLevel.label} | مقترح: ${target.recommendedTroops}",
                color = Color(target.riskLevel.colorHex),
                fontSize = 11.sp
            )
        }
        Button(
            onClick = onAttack,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF5722))
        ) {
            Text("هجوم", fontSize = 12.sp)
        }
    }
}

@Composable
private fun VillageRow(village: VillageInfo) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(12.dp)
    ) {
        Text(
            "${village.name} (${village.x}|${village.y}) — مسافة ${village.distance}",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            "🌲${village.wood} 🧱${village.clay} ⛏️${village.iron} 🌾${village.wheat} | سور: ${village.wallLevel}",
            color = Color.LightGray,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun AttackRecordRow(record: AttackRecord) {
    val formatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${record.result.icon} ${record.target} ${record.coordinates}",
                color = Color.White,
                fontSize = 13.sp
            )
            Text(
                "${formatter.format(Date(record.time))} | جنود: ${record.troopsSent} | غنيمة: ${record.loot}",
                color = Color.Gray,
                fontSize = 11.sp
            )
        }
        Text(record.result.label, color = Color(0xFFFFD54F), fontSize = 11.sp)
    }
}

@Composable
private fun FarmingSettingsSection(bot: SpyAttackBot) {
    val settings by bot.farmingSettings.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp)
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("⚙️ إعدادات الفلترة والهجوم", color = Color.White, fontWeight = FontWeight.Bold)

        Text("أقل إجمالي موارد: ${settings.minTotalResources}", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = settings.minTotalResources.toFloat(),
            onValueChange = { v -> bot.updateSettings { it.copy(minTotalResources = v.toInt()) } },
            valueRange = 0f..5000f
        )

        Text("أقصى مسافة: ${settings.maxDistance.toInt()}", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = settings.maxDistance.toFloat(),
            onValueChange = { v -> bot.updateSettings { it.copy(maxDistance = v.toDouble()) } },
            valueRange = 5f..100f
        )

        Text("أقصى هجمات في الساعة: ${settings.maxAttacksPerHour}", color = Color.LightGray, fontSize = 12.sp)
        Slider(
            value = settings.maxAttacksPerHour.toFloat(),
            onValueChange = { v -> bot.updateSettings { it.copy(maxAttacksPerHour = v.toInt()) } },
            valueRange = 1f..60f
        )

        SettingSwitch("تخطي اللاعبين النشطين", settings.skipActivePlayers) { checked ->
            bot.updateSettings { it.copy(skipActivePlayers = checked) }
        }
        SettingSwitch("تخطي أعضاء التحالف", settings.skipAlliedPlayers) { checked ->
            bot.updateSettings { it.copy(skipAlliedPlayers = checked) }
        }
        SettingSwitch("إغارة فقط (Raid)", settings.raidOnly) { checked ->
            bot.updateSettings { it.copy(raidOnly = checked) }
        }
        SettingSwitch("استخدام نسبة مئوية للجنود", settings.usePercentage) { checked ->
            bot.updateSettings { it.copy(usePercentage = checked) }
        }
        if (settings.usePercentage) {
            Text("نسبة الجنود: ${settings.troopPercentage.toInt()}%", color = Color.LightGray, fontSize = 12.sp)
            Slider(
                value = settings.troopPercentage.toFloat(),
                onValueChange = { v -> bot.updateSettings { it.copy(troopPercentage = v.toDouble()) } },
                valueRange = 1f..100f
            )
        } else {
            Text("عدد الجنود الثابت: ${settings.fixedTroopCount}", color = Color.LightGray, fontSize = 12.sp)
            Slider(
                value = settings.fixedTroopCount.toFloat(),
                onValueChange = { v -> bot.updateSettings { it.copy(fixedTroopCount = v.toInt()) } },
                valueRange = 1f..200f
            )
        }
        SettingSwitch("الهروب التلقائي عند الخطر", settings.autoRetreatOnDanger) { checked ->
            bot.updateSettings { it.copy(autoRetreatOnDanger = checked) }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
