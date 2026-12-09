# System Architecture — KLIE LL-BOT

This document describes the internal architecture, inference pipelines, and strict isolation boundaries of **KLIE LL-BOT**.

---

## 1. High-Level Pipeline

The chat now defaults to the separate V7 offline snapshot, with explicit direction selection or auto detection.
A default lookup either succeeds or returns the exact failure message. Only a user tap invokes the final experimental lookup.
A successful draft carries a warning and evidence trace; failed attempts carry neither.
Review drafts are stored locally and never enter the default lookup automatically.
The existing original grammar engine is still selectable. The diagram below describes that original route.

```text
User Input (Text / Mic)
        │
        ▼
InputLanguageDetector ──► Detects ENGLISH / KARBI / MIXED
        │
        ├──────────────────────────────────────────────────────────┐
        ▼ (Primary Path: Hills Karbi RBMT — Original Mode)         ▼ (Optional Isolated Sidecar)
EnglishAnalyzer / KarbiAnalyzer                            IndicSidecarClient
        │                                                          │
        ▼                                                          ├─► 1. offline_assamese.json (2,212+ entries)
MeaningFrame (SOV, Tense, Polarity, Aspect, Modals)                ├─► 2. indic_offline_packs.json
        │                                                          ├─► 3. indic_learned_cache.json
        ▼                                                          ├─► 4. OnnxIndicEngine (218.7 MB INT8 ONNX)
Arbiter (4 Deterministic Modules)                                  └─► 5. Optional Online Colab Endpoint
  1. VerifiedDialogueModule                                        │
  2. KlieTemplateModule                                            ▼
  3. GrammarComposerModule                                 Side Translation + TTS (Indic Tiny TTS / Android)
  4. ScenarioTutorModule
        │
        ├──► Valid Karbi Output + ModuleTrace ("How It Built This")
        └──► Missing Tier-1 Lexical Root ──► Fail-Closed Abstention + GapLogger
```

---

## 2. Primary Karbi RBMT Engine (Fail-Closed)

The Karbi translation path never uses a generative neural decoder for Karbi output, but deterministic rules are not a guarantee of linguistic accuracy:

1. **Clause Decomposition (`ChatViewModel.kt`)**: Splits compound English sentences on verified connectors (`and then` → `anke`, `therefore` → `lasi`, `but` → `bonta`, `although` → `sita`, `then` → `ansi`, `so` → `lasi`) and translates each clause independently.
2. **Morphological & Frame Analysis (`EnglishAnalyzer.kt`)**: Extracts subject, object, recipient, location, postpositions, tense/aspect (`SIMPLE`, `COMPLETED_PAST`, `PRESENT_PERFECT`, `PAST_CONTINUOUS`, `PROGRESSIVE`, `FUTURE`), mood (`STATEMENT`, `YES_NO_QUESTION`, `WH_QUESTION`, `IMPERATIVE`), and polarity (`POSITIVE`, `NEGATIVE`) into a `MeaningFrame`.
3. **Optional Hybrid English Parser (`HybridLlmFrameParser.kt`)**: When enabled by the user with their own API key, parses idiomatic English into a `MeaningFrame` JSON **only**—Karbi surface generation still runs 100% deterministically through the offline `Arbiter`.
4. **Arbiter & Module Trace (`Arbiter.kt`, `ReplyModules.kt`)**: Ranks candidates across verified dialogues, induced templates, and SOV grammar composition. Every response attaches a `ModuleTrace` listing the winning module, rules applied, and roots used.
5. **Quarantine & Gap Logging (`GapLogger.kt`)**: Unverified Tier-2 items are kept strictly quarantined in `tier2_historical_archive.json` and are never promoted automatically.

---

## 3. Isolated IndicTrans2 Sidecar (`OnnxIndicEngine.kt`)

When a companion language (`SideLanguage != OFF`) is selected:

1. **Model Management (`OnnxModelManager.kt`)**: Downloads `indictrans2_en_indic_int8_onnx.zip` (`218.7 MB`) on demand into `filesDir/indic_onnx/`, verifies `encoder_int8.onnx`, `decoder_int8.onnx`, `model.SRC`, `dict.SRC.json`, and `dict.TGT.json`, and removes the temporary archive.
2. **Pre-Tokenization & SentencePiece BPE**:
   - Normalizes input with **NFKC** and **Moses-style punctuation separation** (so punctuation like `.` and `?` never glues to words).
   - Prepends `eng_Latn <tgt_lang>` language tags.
   - Parses `model.SRC` (`ModelProto` binary protobuf) in pure Kotlin without native JNI dependencies and runs **greedy BPE pair merging** mapped to `dict.SRC.json`.
3. **ONNX Runtime Inference**:
   - Executes `encoder_int8.onnx` (`input_ids`, `attention_mask` → `encoder_hidden_states`).
   - Runs a greedy autoregressive loop on `decoder_int8.onnx` (`decoder_input_ids`, `encoder_hidden_states`, `encoder_attention_mask` → `logits`) up to `eos_token_id` or 64 tokens.
4. **Script Post-Processing**:
   - IndicTrans2 emits unified Devanagari internally for most Indic targets; `OnnxIndicEngine.kt` transliterates Devanagari output back to **Assamese** (`asm_Beng`, including `ৰ` and `ৱ`), **Bengali** (`ben_Beng`), or **Tamil** (`tam_Taml`), and cleans punctuation spacing.
   - Every successful translation is persisted to `filesDir/indic_learned_cache.json` for instant future offline lookup.

---

## 4. Neural & System Voice Architecture (`VoiceBridge.kt`, `VoiceModelManager.kt`)

| Target Language | Primary (If Downloaded) | Fallback 1 | Fallback 2 |
| :--- | :--- | :--- | :--- |
| **Hills Karbi / English** | **Paradee-8M v1.3** (`8.5 MB` INT8 ONNX, 24 kHz, Karbi→IPA phonemizer, `hf_alpha` Female / `hm_omega` Male) | Android `TextToSpeech` (`en-IN`) | Android `TextToSpeech` (`en-US`) |
| **Assamese (`asm_Beng`)** | **Indic Tiny TTS Assamese** (`91 MB` 3-graph Matcha+Vocos ONNX, 24 kHz, native `as_F` Female / `as_M` Male) | Android `TextToSpeech` (`as-IN`) | Assamese-phonology Devanagari adaptation via `hi-IN` (never `bn-IN`) |
| **Other Indic Languages** | Android `TextToSpeech` (locale-matched: `hi-IN`, `bn-IN`, `mr-IN`, `ta-IN`, `ne-NP`, `sa-IN`) | Android `TextToSpeech` (`hi-IN`) | — |

- Separate **Speech Speed (`0.75x`, `0.95x`, `1.15x`)** and **Voice Gender (`Female` / `Male`)** controls for Karbi and Assamese are persisted in `SharedPreferences` and applied natively to Paradee-8M, Indic Tiny TTS (`as_F`/`as_M` + `length_scale`), and Android `TextToSpeech`.
- Deleting any downloaded neural model requires explicit confirmation via an `AlertDialog` warning.
