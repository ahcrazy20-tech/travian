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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.utatar.app.models.TroopType
import com.utatar.app.viewmodel.WebViewModel

@Composable
fun AutomationPanel(
    viewModel: WebViewModel,
    onDismiss: () -> Unit
) {
    val isAutomationEnabled by viewModel.isAutomationEnabled.collectAsState()
    val autoCollect by viewModel.autoCollectResources.collectAsState()
    val autoBuild by viewModel.autoBuild.collectAsState()
    val autoTrain by viewModel.autoTrainTroops.collectAsState()
    val notifyAttack by viewModel.notifyOnAttack.collectAsState()
    val notifyFull by viewModel.notifyOnFullStorage.collectAsState()

    val wood by viewModel.woodCount.collectAsState()
    val clay by viewModel.clayCount.collectAsState()
    val iron by viewModel.ironCount.collectAsState()
    val wheat by viewModel.wheatCount.collectAsState()

    val troops by viewModel.discoveredTroops.collectAsState()
    val scanMessage by viewModel.lastScanMessage.collectAsState()
    val diagnostic by viewModel.pageDiagnostic.collectAsState()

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
                .heightIn(max = 620.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Color(0xFF1A1A1A).copy(alpha = 0.96f))
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🤖 مساعد الأوتوماتك",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.Gray)
                }
            }

            HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))

            // Master toggle
            AutomationToggleRow(
                title = "تفعيل المساعد",
                subtitle = if (isAutomationEnabled) "يعمل كل 30 ثانية" else "متوقف",
                checked = isAutomationEnabled,
                onCheckedChange = { viewModel.toggleAutomation() }
            )

            // Resources card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ResourceBadge("🌲", "خشب", wood)
                ResourceBadge("🧱", "طين", clay)
                ResourceBadge("⛏️", "حديد", iron)
                ResourceBadge("🌾", "قمح", wheat)
            }

            // Feature toggles
            AutomationToggleRow(
                title = "جمع الموارد تلقائياً",
                subtitle = "يضغط أزرار الجمع المتاحة",
                checked = autoCollect,
                onCheckedChange = viewModel::setAutoCollectResources
            )
            AutomationToggleRow(
                title = "البناء والترقية التلقائية",
                subtitle = "يبحث عن زر الترقية المتاح",
                checked = autoBuild,
                onCheckedChange = viewModel::setAutoBuild
            )
            AutomationToggleRow(
                title = "تدريب الجنود التلقائي",
                subtitle = "يدرب الأعداد المحددة بالأسفل",
                checked = autoTrain,
                onCheckedChange = viewModel::setAutoTrainTroops
            )
            AutomationToggleRow(
                title = "تنبيه عند الهجوم",
                subtitle = "إشعار فوري عند رصد هجوم",
                checked = notifyAttack,
                onCheckedChange = viewModel::setNotifyOnAttack
            )
            AutomationToggleRow(
                title = "تنبيه امتلاء المخزن",
                subtitle = "إشعار عند امتلاء السعة",
                checked = notifyFull,
                onCheckedChange = viewModel::setNotifyOnFullStorage
            )

            // Quick actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.collectGameState() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                ) {
                    Text("تحديث الموارد", fontSize = 12.sp)
                }
                Button(
                    onClick = { viewModel.inspectPage() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9C27B0))
                ) {
                    Text("فحص الجنود", fontSize = 12.sp)
                }
            }

            Text(
                text = scanMessage,
                color = Color(0xFFFFD54F),
                fontSize = 12.sp
            )

            if (troops.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    troops.forEach { troop ->
                        TroopRow(
                            troop = troop,
                            onChange = { count -> viewModel.updateTroopSelection(troop.id, count) }
                        )
                    }
                    Button(
                        onClick = { viewModel.trainSelectedTroops() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Text("⚔️ تدريب الجنود المحددين")
                    }
                }
            }

            if (diagnostic.isNotBlank()) {
                Text(
                    text = diagnostic,
                    color = Color.LightGray,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(10.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AutomationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.Gray, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ResourceBadge(emoji: String, label: String, amount: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 16.sp)
        Text(amount.toString(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.Gray, fontSize = 10.sp)
    }
}

@Composable
private fun TroopRow(
    troop: TroopType,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("${troop.icon} ${troop.name}", color = Color.White, fontSize = 13.sp)
            if (troop.max > 0) {
                Text("الحد الأقصى: ${troop.max}", color = Color.Gray, fontSize = 11.sp)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { onChange((troop.selectedCount - 1).coerceAtLeast(0)) }
            ) {
                Text("-")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = troop.selectedCount.toString(),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = { onChange(troop.selectedCount + 1) }
            ) {
                Text("+")
            }
        }
    }
}
