package com.karbi.llbot.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.karbi.llbot.arbiter.Arbiter
import com.karbi.llbot.data.KarbiRepository
import com.karbi.llbot.memory.GapLogger
import com.karbi.llbot.memory.SessionMemory
import com.karbi.llbot.model.*
import com.karbi.llbot.modules.GrammarComposerModule
import com.karbi.llbot.modules.KlieTemplateModule
import com.karbi.llbot.modules.ScenarioTutorModule
import com.karbi.llbot.modules.VerifiedDialogueModule
import com.karbi.llbot.understanding.EnglishAnalyzer
import com.karbi.llbot.understanding.HybridLlmFrameParser
import com.karbi.llbot.understanding.InputLanguageDetector
import com.karbi.llbot.voice.VoiceBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val languageMode: LanguageMode = LanguageMode.KARBI_FIRST,
    val voiceEnabled: Boolean = false,
    val hybridSmartEnglishEnabled: Boolean = false,
    val geminiApiKey: String = "",
    val activeScenario: String = "Free Chat"
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = KarbiRepository(application)
    private val detector = InputLanguageDetector(repo)
    private val offlineParser = EnglishAnalyzer(repo)
    private val hybridParser = HybridLlmFrameParser()
    private val memory = SessionMemory()
    private val gapLogger = GapLogger()
    private val arbiter = Arbiter(
        repo = repo,
        modules = listOf(
            VerifiedDialogueModule(repo),
            KlieTemplateModule(repo),
            GrammarComposerModule(repo),
            ScenarioTutorModule()
        )
    )
    private val voice = VoiceBridge(application)

    private val clauseConnectors = listOf(
        " and then " to " anke ", " therefore " to " lasi ",
        " but " to " bonta ", " although " to " sita ",
        " then " to " ansi ", " so " to " lasi "
    )

    private val _uiState = MutableStateFlow(
        ChatUiState(
            messages = listOf(
                ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    primaryText = "Kárdom! Neli Native Karbi LL-Bot (3-Layer KLIE).",
                    secondaryText = "Loaded ${repo.tier1Lexicon.size} Tier-1 words, ${repo.verifiedSentences.size} verified sentences & ${repo.klieTemplates.size} KLIE templates. Layer 1 runs 100% offline."
                )
            )
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    fun sendMessage(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return

        val lang = detector.detect(trimmed)
        val userMsg = ChatMessage(UUID.randomUUID().toString(), true, trimmed, detectedTag = lang.name)
        _uiState.update { it.copy(messages = it.messages + userMsg) }

        viewModelScope.launch {
            var reply = translateOffline(trimmed, lang)

            // Layer 2: Optional Hybrid Smart English Parser fallback (ONLY parses English -> MeaningFrame JSON, NEVER outputs Karbi)
            val st = _uiState.value
            if (st.hybridSmartEnglishEnabled && st.geminiApiKey.isNotBlank() && lang != InputLanguage.KARBI &&
                (reply.isFallback || reply.trace.missingTier1Words.isNotEmpty())
            ) {
                val smartFrame = hybridParser.parseToMeaningFrame(trimmed, st.geminiApiKey)
                if (smartFrame != null) {
                    val smartReply = arbiter.decide(smartFrame, memory)
                    if (!smartReply.isFallback) reply = smartReply
                }
            }

            if (reply.isFallback || reply.trace.missingTier1Words.isNotEmpty()) {
                gapLogger.logGap(trimmed, reply.trace.missingTier1Words, reply.trace.rulesApplied.joinToString(", "))
            }
            memory.recordTurn(trimmed, reply.karbiText)

            val (primary, secondary) = when (_uiState.value.languageMode) {
                LanguageMode.ENGLISH_PROMPT -> reply.englishGloss to reply.karbiText
                else -> reply.karbiText to reply.englishGloss
            }
            val botMsg = ChatMessage(UUID.randomUUID().toString(), false, primary, secondary, trace = reply.trace)
            _uiState.update { it.copy(messages = it.messages + botMsg) }
            if (_uiState.value.voiceEnabled) voice.speakEnglish(reply.englishGloss)
        }
    }

    private fun translateOffline(text: String, lang: InputLanguage): BotReply {
        val lower = text.lowercase()
        for ((enConn, kaConn) in clauseConnectors) {
            val idx = lower.indexOf(enConn)
            if (idx > 0) {
                val r1 = arbiter.decide(offlineParser.analyze(text.substring(0, idx).trim(), lang), memory)
                val r2 = arbiter.decide(offlineParser.analyze(text.substring(idx + enConn.length).trim(), lang), memory)
                return BotReply(
                    karbiText = "${r1.karbiText.trimEnd('.')} ${kaConn.trim()} ${r2.karbiText}",
                    englishGloss = text,
                    trace = ModuleTrace(
                        winningModule = "KLIE Multi-Clause",
                        confidence = minOf(r1.trace.confidence, r2.trace.confidence),
                        rulesApplied = (r1.trace.rulesApplied + "Connector (${kaConn.trim()})" + r2.trace.rulesApplied).distinct(),
                        rootsUsed = (r1.trace.rootsUsed + r2.trace.rootsUsed).distinct()
                    )
                )
            }
        }
        return arbiter.decide(offlineParser.analyze(text, lang), memory)
    }

    fun setHybridSmartEnglish(enabled: Boolean, apiKey: String) {
        _uiState.update { it.copy(hybridSmartEnglishEnabled = enabled, geminiApiKey = apiKey.trim()) }
    }

    fun cycleLanguageMode() {
        val next = when (_uiState.value.languageMode) {
            LanguageMode.KARBI_FIRST -> LanguageMode.AUTO
            LanguageMode.AUTO -> LanguageMode.ENGLISH_PROMPT
            LanguageMode.ENGLISH_PROMPT -> LanguageMode.KARBI_FIRST
        }
        _uiState.update { it.copy(languageMode = next) }
    }

    fun toggleVoice() = _uiState.update { it.copy(voiceEnabled = !it.voiceEnabled) }

    fun selectScenario(scenario: String) {
        memory.resetScenario(scenario)
        _uiState.update { it.copy(activeScenario = scenario) }
    }

    override fun onCleared() {
        super.onCleared()
        voice.shutdown()
    }
}
