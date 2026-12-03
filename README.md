# Native Karbi LL-Bot

Offline-first, symbolic + compositional Hills Karbi (mjw) Language Learning Bot built natively in **Kotlin + Jetpack Compose**.

- **App / Repo Name:** `Native Karbi LL-Bot`
- **Launcher Icon Label:** `Karbi LL-Bot`
- **Architecture:** Zero neural weights, zero Python runtime on Android, zero internet required.
  - `understanding/` — Input language detector, deterministic English `MeaningFrame` analyzer, and Karbi root/affix analyzer.
  - `data/` — Loads Tier-1 Modern Hills Karbi Lexicon (active), Tier-2 Historical Archive (quarantined), Verified Sentence Bank, and Approved Grammar Rules from `assets/`.
  - `memory/` — Session topic/scenario, pronoun/entity tracking, and turn history.
  - `modules/` — Competing reply modules (`VerifiedDialogueModule`, `GrammarComposerModule`, `ScenarioTutorModule`, `FallbackModule`).
  - `arbiter/` — Scores candidates (`Exact Match > Verified Dialogue > Compositional Grammar > Guided Scenario > Honest Fallback`), enforces Tier-1 purity, and outputs a learner-friendly `ModuleTrace`.
  - `voice/` — Offline audio & speech hooks (Android `SpeechRecognizer` / `TextToSpeech`, teacher-recorded clips, and future `sherpa-onnx` plug-in).
  - `ui/` — Jetpack Compose Material 3 chat UI (Karbi-first, English-second bubbles + collapsible "How It Built This" trace + quick-action chips).

## Getting Started
1. Open this folder in **Android Studio** (or build via Gradle / GitHub Actions).
2. Replace the sample entries in `app/src/main/assets/*.json` with your full exported Tier-1 lexicon, Tier-2 historical archive, verified sentences, and grammar rules.
3. Run `./gradlew assembleDebug` to build the APK and install it side-by-side with your existing apps.

## Build APK Without Android Studio (GitHub Actions)
1. Create a new GitHub repository (e.g. `Native-Karbi-LL-Bot-KLIE`).
2. Upload all files inside this folder (including the hidden `.github/workflows/build-apk.yml` folder) to the `main` branch.
3. Open the **Actions** tab on GitHub -> click **Build Native Karbi LL-Bot (KLIE) APK** -> download **`Native-Karbi-LL-Bot-KLIE-APK`** (unzip and install `app-debug.apk` on your Android phone).
