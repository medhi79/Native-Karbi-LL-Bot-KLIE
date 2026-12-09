package com.karbi.llbot.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.karbi.llbot.model.AppTheme
import com.karbi.llbot.model.ChatMessage
import com.karbi.llbot.model.SideLanguage
import com.karbi.llbot.model.V7DirectionMode
import com.karbi.llbot.modules.OnnxDownloadState
import com.karbi.llbot.voice.VoiceDownloadState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    val state by viewModel.uiState.collectAsState()
    val onnxState by viewModel.onnxState.collectAsState()
    val paradeeState by viewModel.paradeeState.collectAsState()
    val indicTinyAsState by viewModel.indicTinyAsState.collectAsState()
    var inputText by remember { mutableStateOf("") }
    val context = LocalContext.current
    var showFeedbackDialog by rememberSaveable { mutableStateOf(false) }
    var feedbackDraft by rememberSaveable { mutableStateOf("") }
    var feedbackError by rememberSaveable { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    var showHybridDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showSideLangDialog by remember { mutableStateOf(false) }
    var showRemoveOnnxDialog by remember { mutableStateOf(false) }
    var showRemoveParadeeDialog by remember { mutableStateOf(false) }
    var showRemoveIndicTinyAsDialog by remember { mutableStateOf(false) }
    var apiKeyDraft by remember { mutableStateOf(state.geminiApiKey) }
    var indicUrlDraft by remember { mutableStateOf(state.indicTransUrl) }
    var sideOfflineDraft by remember { mutableStateOf(state.sideOfflineOnly) }
    val listState = rememberLazyListState()
    val quickChips = listOf("I ate rice yesterday.", "Did you remember me?", "Is there school tomorrow", "Where do we eat lunch now.")

    // Neutral matching Header & Footer (white in Day mode, clean dark in Night mode)
    val barColor = MaterialTheme.colorScheme.surface

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.sendMessage(spoken)
            }
        }
    }

    if (showFeedbackDialog) {
        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            title = { Text("Feedback / Suggestion") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Suggest an improvement, report a bug or share a Karbi translation correction.")
                    OutlinedTextField(
                        value = feedbackDraft,
                        onValueChange = { feedbackDraft = it; feedbackError = false },
                        label = { Text("Your suggestion") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8
                    )
                    Text("To: ${FeedbackEmail.RECIPIENT}", style = MaterialTheme.typography.bodySmall)
                    Text("Subject: ${FeedbackEmail.SUBJECT}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Your email app will open with your suggestion. Review it and tap Send there. No chat history is included.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (feedbackError) {
                        Text(
                            "No email app could be opened. Your suggestion is still here; configure an email app or copy your text and send it manually.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = feedbackDraft.isNotBlank(),
                    onClick = {
                        val draft = feedbackDraft.trim()
                        val email = Intent(Intent.ACTION_SENDTO, Uri.parse(FeedbackEmail.mailto(draft)))
                        try {
                            context.startActivity(email)
                            feedbackError = false
                            showFeedbackDialog = false
                            // Keep the draft: opening a mail app does not confirm delivery.
                        } catch (_: ActivityNotFoundException) {
                            feedbackError = true
                        } catch (_: SecurityException) {
                            feedbackError = true
                        }
                    }
                ) { Text("Send feedback") }
            },
            dismissButton = {
                TextButton(onClick = { showFeedbackDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRemoveIndicTinyAsDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveIndicTinyAsDialog = false },
            title = { Text("Remove Assamese Voice?") },
            text = { Text("This will delete the 91 MB Indic Tiny TTS Assamese neural voice (Female & Male) from your device.") },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.deleteIndicTinyAsVoice(); showRemoveIndicTinyAsDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveIndicTinyAsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRemoveParadeeDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveParadeeDialog = false },
            title = { Text("Remove Paradee-8M Voice?") },
            text = { Text("This will delete the 8.5 MB Paradee-8M v1.3 offline Karbi/English voice. The app will fall back to Android TTS.") },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.deleteParadeeVoice(); showRemoveParadeeDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveParadeeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRemoveOnnxDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveOnnxDialog = false },
            title = { Text("Remove Offline ONNX Model?") },
            text = {
                Text(
                    "Warning: This will delete the 219 MB IndicTrans2 offline neural model from your device. You will need to re-download it to translate new sentences offline."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteOnnxModel()
                        showRemoveOnnxDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveOnnxDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSideLangDialog) {
        AlertDialog(
            onDismissRequest = { showSideLangDialog = false },
            title = { Text("Companion Language (Optional)") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "English → Karbi always remains default. Pick one extra language to display side-by-side:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    SideLanguage.entries.forEach { lang ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = state.sideLanguage == lang,
                                onClick = {
                                    viewModel.setSideLanguage(lang, indicUrlDraft)
                                }
                            )
                            TextButton(onClick = {
                                viewModel.setSideLanguage(lang, indicUrlDraft)
                            }) {
                                Text(lang.label)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (sideOfflineDraft) "Mode: Offline Only (Local + Cache)" else "Mode: Auto (Offline + Online Colab)",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = sideOfflineDraft,
                            onCheckedChange = {
                                sideOfflineDraft = it
                                viewModel.setSideLanguage(state.sideLanguage, indicUrlDraft, it)
                            }
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Offline Neural ONNX (All 9 Indic Languages)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    when (val os = onnxState) {
                        is OnnxDownloadState.NotDownloaded -> {
                            Button(
                                onClick = { viewModel.downloadOnnxModel() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Download Offline ONNX Model (219 MB)")
                            }
                        }
                        is OnnxDownloadState.Downloading -> {
                            Text(
                                "Downloading ONNX: ${os.percent}% (${os.downloadedMb} / ${os.totalMb} MB)",
                                style = MaterialTheme.typography.bodySmall
                            )
                            LinearProgressIndicator(
                                progress = { os.percent / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        is OnnxDownloadState.Extracting -> {
                            Text("Extracting ONNX model...", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is OnnxDownloadState.Ready -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Offline ONNX Ready (Active)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(onClick = { showRemoveOnnxDialog = true }) {
                                    Text("Remove (219 MB)")
                                }
                            }
                        }
                        is OnnxDownloadState.Error -> {
                            Text(
                                "Download error: ${os.message}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Button(
                                onClick = { viewModel.downloadOnnxModel() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Retry ONNX Download (219 MB)")
                            }
                        }
                    }
                    Text(
                        "IndicTrans2 200M • MIT License • Copyright (c) AI4Bharat",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(thickness = 0.5.dp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Offline Neural Voices (Optional)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    when (val ps = paradeeState) {
                        is VoiceDownloadState.NotDownloaded -> Button(
                            onClick = { viewModel.downloadParadeeVoice() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Download Karbi Voice (Paradee-8M, 8.5 MB)") }
                        is VoiceDownloadState.Downloading -> {
                            Text("Downloading Paradee-8M: ${ps.percent}% (${ps.downloadedMb}/${ps.totalMb} MB)", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { ps.percent / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        is VoiceDownloadState.Extracting -> {
                            Text("Setting up Paradee-8M...", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is VoiceDownloadState.Ready -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Paradee-8M Ready", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showRemoveParadeeDialog = true }) { Text("Remove (8.5 MB)") }
                        }
                        is VoiceDownloadState.Error -> {
                            Text("Paradee error: ${ps.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            Button(onClick = { viewModel.downloadParadeeVoice() }, modifier = Modifier.fillMaxWidth()) { Text("Retry Paradee-8M (8.5 MB)") }
                        }
                    }
                    when (val asState = indicTinyAsState) {
                        is VoiceDownloadState.NotDownloaded -> Button(
                            onClick = { viewModel.downloadIndicTinyAsVoice() },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Download Assamese Voice (Indic Tiny TTS, 91 MB)") }
                        is VoiceDownloadState.Downloading -> {
                            Text("Downloading Assamese TTS: ${asState.percent}% (${asState.downloadedMb}/${asState.totalMb} MB)", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(progress = { asState.percent / 100f }, modifier = Modifier.fillMaxWidth())
                        }
                        is VoiceDownloadState.Extracting -> {
                            Text("Setting up Assamese TTS...", style = MaterialTheme.typography.bodySmall)
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is VoiceDownloadState.Ready -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Assamese TTS Ready (as_F & as_M)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showRemoveIndicTinyAsDialog = true }) { Text("Remove (91 MB)") }
                        }
                        is VoiceDownloadState.Error -> {
                            Text("Assamese TTS error: ${asState.message}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            Button(onClick = { viewModel.downloadIndicTinyAsVoice() }, modifier = Modifier.fillMaxWidth()) { Text("Retry Assamese TTS (91 MB)") }
                        }
                    }
                    Text(
                        "Paradee-8M v1.3 (Apache 2.0) • Indic Tiny TTS Assamese (CC-BY-4.0 / MIT)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Karbi Voice (Paradee-8M) — Gender & Speed",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(selected = !state.karbiIsMaleVoice, onClick = { viewModel.setKarbiVoiceGender(false) }, label = { Text("Female") })
                        FilterChip(selected = state.karbiIsMaleVoice, onClick = { viewModel.setKarbiVoiceGender(true) }, label = { Text("Male") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0.75f to "0.75x", 0.95f to "0.95x", 1.15f to "1.15x").forEach { (spd, lbl) ->
                            FilterChip(
                                selected = kotlin.math.abs(state.karbiSpeechSpeed - spd) < 0.05f,
                                onClick = { viewModel.setKarbiSpeechSpeed(spd) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Assamese Voice (Indic Tiny TTS: as_F / as_M)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(selected = !state.assameseIsMaleVoice, onClick = { viewModel.setAssameseVoiceGender(false) }, label = { Text("Female") })
                        FilterChip(selected = state.assameseIsMaleVoice, onClick = { viewModel.setAssameseVoiceGender(true) }, label = { Text("Male") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(0.75f to "0.75x", 0.95f to "0.95x", 1.15f to "1.15x").forEach { (spd, lbl) ->
                            FilterChip(
                                selected = kotlin.math.abs(state.assameseSpeechSpeed - spd) < 0.05f,
                                onClick = { viewModel.setAssameseSpeechSpeed(spd) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = indicUrlDraft,
                        onValueChange = { indicUrlDraft = it },
                        label = { Text("IndicTrans2 Colab /translate URL") },
                        placeholder = { Text("https://...trycloudflare.com/translate") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setSideLanguage(state.sideLanguage, indicUrlDraft, sideOfflineDraft)
                    showSideLangDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSideLangDialog = false }) { Text("Close") }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Choose Chat Theme") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AppTheme.entries.forEach { theme ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = state.appTheme == theme,
                                onClick = {
                                    viewModel.setAppTheme(theme)
                                    showThemeDialog = false
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.swatchHex))
                            )
                            Spacer(Modifier.width(8.dp))
                            TextButton(onClick = {
                                viewModel.setAppTheme(theme)
                                showThemeDialog = false
                            }) {
                                Text(theme.label)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Done") }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Chat History?") },
            text = { Text("Are you sure you want to delete all saved messages? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    showClearDialog = false
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showEngineDialog) {
        AlertDialog(
            onDismissRequest = { showEngineDialog = false },
            title = { Text("Translation engine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = state.v7Enabled, onClick = { viewModel.setV7Engine(true) },
                        label = { Text("KLIE V7 • Manual Last-Option") })
                    FilterChip(selected = !state.v7Enabled, onClick = { viewModel.setV7Engine(false) },
                        label = { Text("Original grammar / hybrid engine") })
                    if (state.v7Enabled) {
                        Text("Translation direction", style = MaterialTheme.typography.labelMedium)
                        V7DirectionMode.entries.forEach { mode ->
                            FilterChip(selected = state.v7DirectionMode == mode,
                                onClick = { viewModel.setV7Direction(mode) }, label = { Text(mode.label) })
                        }
                        Text("V7 uses an offline snapshot. Only experimental last-option results display the warning and evidence. Drafts are saved privately for review, never automatically approved.",
                            style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Original engine retains its grammar and optional Smart English processing. Beta: generated replies, companion Indic translations and speech may contain errors.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEngineDialog = false }) { Text("Done") } }
        )
    }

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
        containerColor = barColor,
        topBar = {
            Surface(color = barColor, tonalElevation = 0.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "KLIE LL-BOT",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        val modeLabel = if (state.v7Enabled) "V7" else if (state.hybridSmartEnglishEnabled) "Hybrid" else "Offline"
                        val sideTag = if (state.sideLanguage != SideLanguage.OFF) " • +${state.sideLanguage.shortName}" else ""
                        Text(
                            "$modeLabel • ${if (state.v7Enabled) state.v7DirectionMode.label else state.languageMode.name}$sideTag",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                indicUrlDraft = state.indicTransUrl
                                sideOfflineDraft = state.sideOfflineOnly
                                showSideLangDialog = true
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Translate,
                                contentDescription = "Side Language",
                                modifier = Modifier.size(20.dp),
                                tint = if (state.sideLanguage != SideLanguage.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { showThemeDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Palette, contentDescription = "Change Theme", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { viewModel.toggleDarkMode() }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (state.isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle Day/Night Mode",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { showHybridDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Hybrid Smart English",
                                modifier = Modifier.size(20.dp),
                                tint = if (state.hybridSmartEnglishEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.toggleVoice() }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (state.voiceEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = "Auto Voice Reply",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { showClearDialog = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Chat History", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(state.messages, key = { it.id }) { msg ->
                    MessageBubble(msg = msg, onSpeak = { viewModel.speakText(it) }, onSpeakIndic = { txt, lbl -> viewModel.speakIndicText(txt, lbl) }, onLastOption = { viewModel.useV7LastOption(msg.id) })
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Matching Footer Surface (same clean white/dark color as header)
            Surface(color = barColor, tonalElevation = 0.dp) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item {
                                AssistChip(onClick = { showEngineDialog = true },
                                    label = { Text(if (state.v7Enabled) "Engine: KLIE V7" else "Engine: Original") })
                            }
                            if (state.v7Enabled) {
                                item {
                                    AssistChip(onClick = {
                                        val modes = V7DirectionMode.entries
                                        viewModel.setV7Direction(modes[(state.v7DirectionMode.ordinal + 1) % modes.size])
                                    }, label = { Text(state.v7DirectionMode.label) })
                                }
                            }
                        }
                        TextButton(onClick = {
                            feedbackError = false
                            showFeedbackDialog = true
                        }) {
                            Icon(Icons.Default.Feedback, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Suggestion")
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(quickChips) { chip ->
                            AssistChip(
                                onClick = { viewModel.sendMessage(chip) },
                                label = { Text(chip, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Type or speak...", style = MaterialTheme.typography.bodySmall) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large
                        )
                        Spacer(Modifier.width(4.dp))
                        FilledTonalIconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to translate to Hills Karbi")
                                }
                                runCatching { speechLauncher.launch(intent) }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = "Voice Input", modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        FilledIconButton(
                            onClick = {
                                viewModel.sendMessage(inputText)
                                inputText = ""
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage, onSpeak: (String) -> Unit, onSpeakIndic: (String, String?) -> Unit, onLastOption: () -> Unit) {
    var showTrace by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.widthIn(max = 315.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg.primaryText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (!msg.isUser) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.weight(1f)
                    )
                    if (msg.v7Status != "insufficient_data" && msg.v7Status != "engine_error") IconButton(
                        onClick = { onSpeak(msg.primaryText) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Hear Again",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                msg.secondaryText?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (!msg.sideTranslation.isNullOrBlank() && !msg.sideLangLabel.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${msg.sideLangLabel}: ${msg.sideTranslation}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onSpeakIndic(msg.sideTranslation, msg.sideLangLabel) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = "Hear Side Language",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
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
                if (msg.v7Pipeline != null) {
                    Spacer(Modifier.height(4.dp))
                    val label = if (msg.v7Direction == "karbi-en") "Karbi → English" else "English → Karbi"
                    Text("V7 • $label", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (msg.canUseV7LastOption || msg.v7Running) {
                    OutlinedButton(onClick = onLastOption, enabled = msg.canUseV7LastOption) {
                        Text(if (msg.v7Running) "Translating…" else "Use Last-Option Pipeline")
                    }
                }
                if (msg.v7Pipeline == "LAST_OPTION" && msg.v7Status == "experimental_unverified") {
                    msg.v7Disclaimer?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error)
                    }
                    msg.v7ReviewNote?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
                    msg.v7Explanation?.let { details ->
                        TextButton(onClick = { showTrace = !showTrace }, contentPadding = PaddingValues(0.dp)) {
                            Text(if (showTrace) "Hide explanation" else "How this was translated")
                        }
                        if (showTrace) {
                            androidx.compose.foundation.text.selection.SelectionContainer {
                                Text(details, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
