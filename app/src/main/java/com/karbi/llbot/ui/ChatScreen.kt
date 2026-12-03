package com.karbi.llbot.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.karbi.llbot.model.ChatMessage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    val state by viewModel.uiState.collectAsState()
    var inputText by remember { mutableStateOf("") }
    var showHybridDialog by remember { mutableStateOf(false) }
    var apiKeyDraft by remember { mutableStateOf(state.geminiApiKey) }
    val quickChips = listOf("I ate rice yesterday.", "Did you remember me?", "Is there school tomorrow", "Where do we eat lunch now.")

    if (showHybridDialog) {
        AlertDialog(
            onDismissRequest = { showHybridDialog = false },
            title = { Text("Layer 2: Hybrid Smart English") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Optional fallback for messy or idiomatic English. Only parses English to JSON — KLIE still builds 100% of the Hills Karbi offline.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        label = { Text("Gemini API Key (Optional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setHybridSmartEnglish(apiKeyDraft.isNotBlank(), apiKeyDraft)
                    showHybridDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.setHybridSmartEnglish(false, "")
                    showHybridDialog = false
                }) { Text("Offline Only") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Native Karbi LL-Bot (KLIE)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val modeLabel = if (state.hybridSmartEnglishEnabled) "3-Layer Hybrid" else "100% Offline KLIE"
                        Text("$modeLabel • Tier-1 • ${state.activeScenario}", style = MaterialTheme.typography.labelSmall)
                    }
                },
                actions = {
                    IconButton(onClick = { showHybridDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Hybrid Smart English Settings",
                            tint = if (state.hybridSmartEnglishEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { viewModel.cycleLanguageMode() }) {
                        Text(state.languageMode.name.replace("_", " "))
                    }
                    IconButton(onClick = { viewModel.toggleVoice() }) {
                        Icon(
                            imageVector = if (state.voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = "Toggle Voice"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(state.messages, key = { it.id }) { msg -> MessageBubble(msg) }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickChips) { chip ->
                    AssistChip(onClick = { viewModel.sendMessage(chip) }, label = { Text(chip) })
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Type in Karbi or English...") },
                    singleLine = true
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(onClick = { viewModel.sendMessage(inputText); inputText = "" }) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    var showTrace by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = msg.primaryText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (!msg.isUser) FontWeight.SemiBold else FontWeight.Normal
                )
                msg.secondaryText?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                msg.trace?.let { trace ->
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { showTrace = !showTrace }, contentPadding = PaddingValues(0.dp)) {
                        Text(
                            if (showTrace) "Hide How It Built This" else "How It Built This (${trace.winningModule})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (showTrace) {
                        Text(
                            text = buildString {
                                if (trace.rulesApplied.isNotEmpty()) appendLine("Rules: ${trace.rulesApplied.joinToString(", ")}")
                                if (trace.rootsUsed.isNotEmpty()) appendLine("Roots: ${trace.rootsUsed.joinToString(", ")}")
                                if (trace.missingTier1Words.isNotEmpty()) append("Missing Tier-1: ${trace.missingTier1Words.joinToString(", ")}")
                            }.trim(),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
