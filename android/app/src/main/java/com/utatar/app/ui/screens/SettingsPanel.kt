package com.utatar.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.utatar.app.viewmodel.WebViewModel

@Composable
fun SettingsPanel(
    viewModel: WebViewModel,
    onDismiss: () -> Unit
) {
    val currentURL by viewModel.currentURL.collectAsState()
    val canGoBack by viewModel.canGoBack.collectAsState()
    val canGoForward by viewModel.canGoForward.collectAsState()
    val lastJSResult by viewModel.lastJSResult.collectAsState()

    var customJS by remember { mutableStateOf("") }
    var showConsole by remember { mutableStateOf(false) }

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
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Color(0xFF1A1A1A).copy(alpha = 0.96f))
                .clickable(enabled = false) {}
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⚙️ الإعدادات",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "إغلاق", tint = Color.Gray)
                }
            }

            HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))

            // Navigation controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                NavButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    label = "رجوع",
                    enabled = canGoBack,
                    onClick = { viewModel.goBack() }
                )
                NavButton(
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    label = "تقدم",
                    enabled = canGoForward,
                    onClick = { viewModel.goForward() }
                )
                NavButton(
                    icon = Icons.Filled.Refresh,
                    label = "تحديث",
                    enabled = true,
                    onClick = { viewModel.refresh() }
                )
                NavButton(
                    icon = Icons.Filled.Home,
                    label = "الرئيسية",
                    enabled = true,
                    onClick = { viewModel.loadGame() }
                )
            }

            Text(
                text = "الرابط الحالي: $currentURL",
                color = Color.Gray,
                fontSize = 11.sp
            )

            // JS Console toggle
            Button(
                onClick = { showConsole = !showConsole },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF607D8B))
            ) {
                Text(if (showConsole) "إخفاء كونسول JS" else "فتح كونسول JavaScript")
            }

            if (showConsole) {
                OutlinedTextField(
                    value = customJS,
                    onValueChange = { customJS = it },
                    label = { Text("كود JavaScript") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 4
                )
                Button(
                    onClick = { viewModel.runCustomJS(customJS) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                ) {
                    Text("تنفيذ")
                }
                if (lastJSResult.isNotBlank()) {
                    Text(
                        text = "النتيجة: $lastJSResult",
                        color = Color(0xFF81C784),
                        fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(8.dp)
                    )
                }
            }

            HorizontalDivider(color = Color.Gray.copy(alpha = 0.25f))
            Text("عصر التتار — نسخة Android (Kotlin + Jetpack Compose)", color = Color.LightGray, fontSize = 12.sp)
            Text("• اسحب لأسفل أو اضغط تحديث لإعادة تحميل الصفحة.", color = Color.Gray, fontSize = 11.sp)
            Text("• افتح صفحة الثكنات قبل فحص وتدريب الجنود.", color = Color.Gray, fontSize = 11.sp)
            Text("• افتح الخريطة قبل فحص القرى المجاورة.", color = Color.Gray, fontSize = 11.sp)
        }
    }
}

@Composable
private fun NavButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) Color.White else Color.DarkGray
            )
        }
        Text(
            text = label,
            color = if (enabled) Color.LightGray else Color.DarkGray,
            fontSize = 11.sp
        )
    }
}
