# KLIE LL-BOT

A modular, offline-first Android translation and language-learning assistant for **Modern Hills Karbi** (`mjw`), paired with an isolated **IndicTrans2 200M** companion sidecar for **9 Indian languages** and optional post-install **on-device neural TTS** (`Paradee-8M v1.3` and `Indic Tiny TTS`).

---

## Translation engines

**KLIE V7** is the default mode in the existing chat (Engine chip). Select the original engine to keep its previous grammar, templates, optional Smart English parser, and tutoring behavior.

- V7 tries only its source-backed default lookup first. If unavailable: `Not able to translate due to lack of data.`
- The **Use Last-Option Pipeline** button appears only after that failure. A successful manual retry displays an experimental, native-speaker-unverified draft, the disclaimer and its actual evidence trace. A failed retry retains the same failure message, without a disclaimer.
- English → Karbi and Karbi → English default lookup are available; experimental generation is English → Karbi only.
- The V7 asset is a finite snapshot of the final Python engine, not a complete language model. Historical and workbook records must not be assumed to be teacher verified. Generated drafts require independent review.
- All existing original-engine source data remains unchanged. Its generated results should also be treated cautiously; deterministic generation does not guarantee linguistic accuracy.
- See [KLIE_V7_INTEGRATION.md](KLIE_V7_INTEGRATION.md) for test details, coverage and update instructions.

## Feedback / suggestions

Tap **Suggestion** next to the engine controls, enter a suggestion, and select **Send feedback**. The default email app opens with the recipient `klie.app.feedback@zohomail.com`, subject `klie ll-bot`, and the suggestion prefilled. The user reviews and sends it in their email app. No chat history, API keys, or device information are attached; no credentials or feedback server are needed. If no email app can open, the draft is retained and an error is shown.

## Other features

1. **Strict IndicTrans2 Sidecar Isolation**
   - The primary translation follows the selected Karbi direction.
   - Users may optionally enable **one** companion Indic language at a time (`asm_Beng`, `brx_Deva`, `hin_Deva`, `ben_Beng`, `mni_Mtei`, `npi_Deva`, `san_Deva`, `mar_Deva`, `tam_Taml`) without ever altering or polluting the Karbi output.

2. **Lightweight APK + Optional Post-Install Neural Models**
   - The base APK stays compact by downloading large neural models **on demand** into private app storage (`filesDir`), with progress bars and confirmation warnings before removal:
     - **IndicTrans2 En–Indic 200M INT8 ONNX (`218.7 MB`)**: Offline neural translation for all 9 companion Indic languages.
     - **Paradee-8M v1.3 (`8.5 MB`)**: Ultra-fast offline neural TTS (distilled from Kokoro-82M) for Karbi/English/Hindi phonetics with native **Female (`hf_alpha`)** and **Male (`hm_omega`)** voices.
     - **Indic Tiny TTS Assamese (`91 MB`)**: Native offline Assamese Matcha + Vocos neural TTS (`24 kHz`) with both **Female (`as_F`)** and **Male (`as_M`)** voices.

---

## Key Features

- **Original offline Karbi RBMT Engine** (select Original in Engine settings): Multi-clause splitting (`and then`, `therefore`, `but`, `although`, `then`, `so`), English morphology analyzer (`EnglishAnalyzer.kt`), deterministic `Arbiter`, and expandable **"How It Built This"** module trace on every reply.
- **9 Companion Indic Languages**: Assamese (`asm_Beng`), Bodo (`brx_Deva`), Hindi (`hin_Deva`), Bengali (`ben_Beng`), Manipuri (`mni_Mtei`), Nepali (`npi_Deva`), Sanskrit (`san_Deva`), Marathi (`mar_Deva`), and Tamil (`tam_Taml`).
- **4-Tier Sidecar Resolution**: Instant offline Assamese dictionary (`2,212+` entries) → offline starter packs → persistent learned cache (`indic_learned_cache.json`) → on-device INT8 ONNX (`OnnxIndicEngine.kt`) → optional Colab/HTTP endpoint.
- **Voice & Accessibility Controls**:
  - **Separate Speech Speed**: Independent `0.75x`, `0.95x`, `1.15x` controls for Karbi and Assamese.
  - **Separate Voice Gender**: Native **Female / Male** voices for both Karbi (`hf_alpha` / `hm_omega`) and Assamese (`as_F` / `as_M`).
  - **Assamese Phonology Fallback**: Never falls back to Bengali (`bn-IN`) for Assamese speech; adapts Assamese phonology (`ৰ`, `ৱ`, `চ/ছ`, `জ/য`, `শ/ষ/স`) when native `as-IN` TTS is unavailable.
- **Customizable UI**: 8 curated themes + Day/Night mode, speech-to-text mic input (`en-IN`), quick-test chips, and persistent local chat history.

---

## Repository Structure

```text
KLIE-LL-BOT/
├── .github/workflows/           # Automated Android APK CI/CD build
├── app/
│   ├── build.gradle.kts         # Jetpack Compose + ONNX Runtime Android 1.32.0
│   └── src/main/
│       ├── assets/              # Structured Tier-1 Karbi JSONs & offline Assamese dictionary
│       └── java/com/karbi/llbot/
│           ├── arbiter/         # Deterministic candidate scoring & fail-closed Arbiter
│           ├── data/            # KarbiRepository (in-memory indexed asset loader)
│           ├── memory/          # SessionMemory & GapLogger
│           ├── model/           # MeaningFrame, LexiconEntry, SideLanguage, AppTheme
│           ├── modules/         # ReplyModules, IndicSidecarClient, OnnxModelManager, OnnxIndicEngine
│           ├── ui/              # ChatScreen, ChatViewModel (Material 3 Compose)
│           ├── understanding/   # InputLanguageDetector, EnglishAnalyzer, KarbiAnalyzer, HybridLlmFrameParser
│           └── voice/           # VoiceBridge, VoiceModelManager, IndicTinyTtsEngine (Paradee-8M + Indic Tiny TTS)
├── ARCHITECTURE.md              # Detailed system & data-flow architecture
├── MIT_LICENSE_INDICTRANS2.txt  # MIT License notice for AI4Bharat IndicTrans2 200M
└── README.md
```

---

## Building the APK

1. **GitHub Actions (Recommended)**: Push to `main`; the included workflow builds and attaches the release/debug APK automatically.
2. **Local / Android Studio**:
   ```bash
   gradle assembleDebug
   ```
   Requires **Gradle 8.7**, **JDK 17**, **Android SDK 35**, and `minSdk 26`.

---

## Licenses & Attributions

- **IndicTrans2 En–Indic 200M (`ai4bharat/indictrans2-en-indic-dist-200M`)**: MIT License — Copyright © AI4Bharat (see `MIT_LICENSE_INDICTRANS2.txt`).
- **Paradee-8M v1.3 (`sahilmahendrakar/Paradee-8M-v1.3`)**: Apache 2.0 License.
- **Indic Tiny TTS Assamese (`sulabhkatiyar/indic-tiny-tts-assamese`)**: CC-BY-4.0 (acoustic weights) / MIT (runtime & Vocos vocoder).
