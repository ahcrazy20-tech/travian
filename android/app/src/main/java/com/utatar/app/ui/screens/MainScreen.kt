package com.utatar.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.utatar.app.ui.components.WebViewContainer
import com.utatar.app.viewmodel.SpyAttackBot
import com.utatar.app.viewmodel.WebViewModel

@Composable
fun MainScreen(
    viewModel: WebViewModel,
    spyBot: SpyAttackBot
) {
    val isLoading by viewModel.isLoading.collectAsState()
    val isAutomationEnabled by viewModel.isAutomationEnabled.collectAsState()
    val isScouting by spyBot.isScouting.collectAsState()
    val isAutoAttacking by spyBot.isAutoAttacking.collectAsState()
    val showAlert by viewModel.showAlert.collectAsState()
    val alertMessage by viewModel.alertMessage.collectAsState()

    var showAutomationPanel by remember { mutableStateOf(false) }
    var showSpyPanel by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Main Game WebView
        WebViewContainer(
            viewModel = viewModel,
            spyBot = spyBot,
            modifier = Modifier.fillMaxSize()
        )

        // Loading indicator
        if (isLoading) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = Color.White)
                    Text("جاري تحميل اللعبة...", color = Color.White, fontSize = 14.sp)
                }
            }
        }

        // Floating Action Buttons
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Spy & Attack Bot button
            FloatingActionButton(
                onClick = { showSpyPanel = true },
                shape = CircleShape,
                containerColor = if (isScouting || isAutoAttacking) Color(0xFFFF9800) else Color(0xFF9C27B0),
                contentColor = Color.White,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(Icons.Filled.Visibility, contentDescription = "بوت التجسس والهجوم")
            }

            // Automation button
            FloatingActionButton(
                onClick = { showAutomationPanel = true },
                shape = CircleShape,
                containerColor = if (isAutomationEnabled) Color(0xFF4CAF50) else Color(0xFF2196F3),
                contentColor = Color.White,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(Icons.Filled.Bolt, contentDescription = "مساعد الأوتوماتك")
            }

            // Settings button
            FloatingActionButton(
                onClick = { showSettings = true },
                shape = CircleShape,
                containerColor = Color.Black.copy(alpha = 0.75f),
                contentColor = Color.White,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(Icons.Filled.Settings, contentDescription = "الإعدادات")
            }
        }

        // Modal overlays
        if (showAutomationPanel) {
            AutomationPanel(
                viewModel = viewModel,
                onDismiss = { showAutomationPanel = false }
            )
        }

        if (showSpyPanel) {
            SpyAttackPanel(
                bot = spyBot,
                onDismiss = { showSpyPanel = false }
            )
        }

        if (showSettings) {
            SettingsPanel(
                viewModel = viewModel,
                onDismiss = { showSettings = false }
            )
        }

        if (showAlert) {
            AlertDialog(
                onDismissRequest = { viewModel.dismissAlert() },
                title = { Text("تنبيه") },
                text = { Text(alertMessage) },
                confirmButton = {
                    TextButton(onClick = { viewModel.dismissAlert() }) {
                        Text("موافق")
                    }
                }
            )
        }
    }
}
