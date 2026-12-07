# Native Karbi LL-Bot (KLIE)

A modular, **zero-hallucination** Android translation and language-learning assistant for **Modern Hills Karbi** (`mjw`), paired with an isolated **IndicTrans2 200M** companion sidecar for **9 Indian languages** and optional post-install **on-device neural TTS** (`Paradee-8M v1.3` and `Indic Tiny TTS`).

---

## Core Guarantees

1. **Zero-Hallucination Hills Karbi (Fail-Closed RBMT)**
   - Every Hills Karbi output is constructed deterministically from **Tier-1 verified lexicon entries**, **verified sentence pairs**, **induced morphological templates**, and **approved SOV grammar rules**.
   - If an input contains out-of-vocabulary concepts that cannot be safely composed, the engine **fails closed** with `"Not able to translate due to lack of data"` and logs the missing lexical gap locally.
   - **No raw third-party textbooks, PDFs, or spreadsheets** are bundled in this repository or the APK—only structured, distilled grammar tables and verified Tier-1 JSON assets.

2. **Strict IndicTrans2 Sidecar Isolation**
   - **English → Hills Karbi** is always the default primary output.
   - Users may optionally enable **one** companion Indic language at a time (`asm_Beng`, `brx_Deva`, `hin_Deva`, `ben_Beng`, `mni_Mtei`, `npi_Deva`, `san_Deva`, `mar_Deva`, `tam_Taml`) without ever altering or polluting the Karbi output.

3. **Lightweight APK + Optional Post-Install Neural Models**
   - The base APK stays compact by downloading large neural models **on demand** into private app storage (`filesDir`), with progress bars and confirmation warnings before removal:
     - **IndicTrans2 En–Indic 200M INT8 ONNX (`218.7 MB`)**: Offline neural translation for all 9 companion Indic languages.
     - **Paradee-8M v1.3 (`8.5 MB`)**: Ultra-fast offline neural TTS (distilled from Kokoro-82M) for Karbi/English/Hindi phonetics with native **Female (`hf_alpha`)** and **Male (`hm_omega`)** voices.
     - **Indic Tiny TTS Assamese (`91 MB`)**: Native offline Assamese Matcha + Vocos neural TTS (`24 kHz`) with both **Female (`as_F`)** and **Male (`as_M`)** voices.

---

## Key Features

- **Offline-First Karbi RBMT Engine**: Multi-clause splitting (`and then`, `therefore`, `but`, `although`, `then`, `so`), English morphology analyzer (`EnglishAnalyzer.kt`), deterministic `Arbiter`, and expandable **"How It Built This"** module trace on every reply.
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
Native-Karbi-LL-Bot-KLIE/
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
   ./gradlew assembleDebug
   ```
   Requires **JDK 17**, **Android SDK 35**, and `minSdk 26`.

---

## Licenses & Attributions

- **IndicTrans2 En–Indic 200M (`ai4bharat/indictrans2-en-indic-dist-200M`)**: MIT License — Copyright © AI4Bharat (see `MIT_LICENSE_INDICTRANS2.txt`).
- **Paradee-8M v1.3 (`sahilmahendrakar/Paradee-8M-v1.3`)**: Apache 2.0 License.
- **Indic Tiny TTS Assamese (`sulabhkatiyar/indic-tiny-tts-assamese`)**: CC-BY-4.0 (acoustic weights) / MIT (runtime & Vocos vocoder).
