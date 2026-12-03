# Native Karbi LL-Bot (KLIE)

An offline-first, grammar-aware **Hills Karbi (`mjw`) Language Learning & Translation Bot** built natively for Android in **Kotlin + Jetpack Compose**, powered by the **Karbi Linguistic Intelligence Engine (KLIE)** and offline **[Paradee-8M v1.3](https://huggingface.co/sahilmahendrakar/Paradee-8M-v1.3)** neural voice synthesis.

---

## Download
Grab the latest ready-to-install Android APK directly from the **[Releases](../../releases/latest)** page (`Native Karbi LL-Bot (KLIE).apk`). Every push to `main` automatically builds and publishes a new versioned `v1.0.<build>` release with the offline Paradee-8M voice model pre-bundled.

---

## Why KLIE?
Instead of relying on a black-box neural LLM that hallucinates Karbi words or requires millions of parallel sentences, **Native Karbi LL-Bot (KLIE)** models how humans learn a language: studying verified vocabulary, recognizing sentence patterns, and applying explicit school-book Hills Karbi grammar rules to compose and explain brand-new sentences.

### Verified Knowledge Base Included
| Dataset | Count | Role in KLIE |
| :--- | :---: | :--- |
| **Tier-1 Modern Hills Karbi Lexicon** | **1,582** | Active teacher-verified & textbook vocabulary (*Ne Pi Alam* Class IV, *Karbi Lamtasam*, *Hunmili* School Grammar, *Lamchor*) with `/`, `,`, `;` synonym indexing and 2-word noun phrases (`goat meat` → `bi'ok`) |
| **Verified Sentences & Dialogues** | **1,214** | Exact & high-similarity verified translations |
| **KLIE Induced Sentence Templates** | **232** | Reusable slot frames auto-extracted from verified sentences |
| **Approved Grammar Rules** | **121** | Hills Karbi *Lamkuru Aron* morphology & syntax rules |
| **Tier-2 Historical Archive (1878)** | **2,744** | Strictly quarantined read-only archive; blocked from active generation |

---

## 3-Layer KLIE + Offline Voice Architecture

```text
[User Input: Typing or Voice (Mic)]
                │
                ▼
  ┌────────────────────────────────────────────────────────┐
  │  Layer 1 — Pure Offline Classical English/Karbi Parser │
  │  • Input language detection (English / Karbi / Mixed)  │
  │  • Contraction expansion & silent-e lemmatization      │
  │  • 2-word Tier-1 phrase matching (objects, subjects,   │
  │    from/for/by/with clauses)                           │
  │  • Extracts MeaningFrame (Subject, Verb, Object,       │
  │    Tense/Aspect, Mood, Polarity, Modals, Prepositions) │
  └──────────────────────────┬─────────────────────────────┘
                             │ (Only if enabled & Layer 1 misses)
                             ▼
  ┌────────────────────────────────────────────────────────┐
  │  Layer 2 — Optional Hybrid Smart English Parser        │
  │  • Parses messy, typo-heavy, or idiomatic English      │
  │    strictly into MeaningFrame JSON                     │
  │  • NEVER outputs or invents Karbi words                │
  └──────────────────────────┬─────────────────────────────┘
                             │
                             ▼
  ┌────────────────────────────────────────────────────────┐
  │  Layer 3 — Deterministic KLIE Karbi Realizer & Arbiter │
  │  1. VerifiedDialogueModule  (Exact, >=88%, Tier-1)     │
  │  2. KlieTemplateModule      (232 Induced Frames)       │
  │  3. GrammarComposerModule   (SVO -> SOV, -lo/-bom/-ji, │
  │     onset-reduplicated negation, -ri prohibitive,      │
  │     ne-/nang-/a- possessives, classifiers, along/arlo/ │
  │     aphan/pen/pensi, multi-clause lapen/anke/bonta)    │
  │  4. ScenarioTutorModule & Honest Fallback + Gap Logger │
  │  • Arbiter enforces Tier-1 purity (blocks Tier-2)      │
  └──────────────────────────┬─────────────────────────────┘
                             │
                             ▼
  ┌────────────────────────────────────────────────────────┐
  │  Offline Neural Voice Layer (VoiceBridge)              │
  │  • Deterministic Hills Karbi -> Kokoro IPA phonemizer  │
  │    (ph/th/kh, ng, ch, glottal stops, pure vowels)      │
  │  • Paradee-8M v1.3 int8 ONNX (8.5 MB, 24 kHz, hf_alpha)│
  │    running locally via ONNX Runtime Android            │
  │  • Automatic Android TextToSpeech fallback             │
  └──────────────────────────┬─────────────────────────────┘
                             │
                             ▼
  [Hills Karbi Reply + English Gloss + "How It Built This" Trace + Audio]
```

---

## Key Features
* **100% Offline Translation & Voice:** Deterministic KLIE translation (<15 ms, zero LLM hallucination) paired with local **Paradee-8M v1.3** ONNX speech synthesis (24 kHz, no internet required).
* **Transparent Grammar Trace:** Expand **"How It Built This"** under any reply to inspect the winning module, Tier-1 roots, and Hills Karbi grammar rules applied.
* **Voice Input & Per-Message Audio Replay:** Speak via the Mic button to translate, and tap the speaker icon on any chat bubble to hear it again.
* **8 Chat Themes + Day/Night Mode:** Choose from **Karbi Hills**, **Indigo Classic**, **Warm Terracotta**, **Ocean Teal**, **Sunset Amber**, **Royal Plum**, **Rose Blossom**, and **Slate Minimal**—applied cleanly to the chat conversation while keeping a matching white/dark header and footer and a slim bottom composer.
* **Persistent Chat History & Safe Clearing:** Conversations save automatically across sessions with a confirmation dialog before clearing.
* **Zero Hallucination & Closed-Loop Gap Logging:** Never invents unverified Karbi—stops cleanly and logs missing Tier-1 roots for teacher verification.

---

## Project Structure
* `app/src/main/java/com/karbi/llbot/understanding/` — Language detector, Layer-1 `EnglishAnalyzer` (with 2-word phrase matching), `KarbiAnalyzer`, and optional Layer-2 `HybridLlmFrameParser`.
* `app/src/main/java/com/karbi/llbot/data/` — `KarbiRepository` loading Tier-1 lexicon (`/`, `,`, `;` gloss indexing), verified sentences, KLIE templates, grammar rules, and quarantined Tier-2 archive.
* `app/src/main/java/com/karbi/llbot/modules/` — Competing reply modules (`VerifiedDialogueModule`, `KlieTemplateModule`, `GrammarComposerModule`, `ScenarioTutorModule`, `FallbackModule`).
* `app/src/main/java/com/karbi/llbot/arbiter/` — Candidate scoring and Tier-1 purity verifier.
* `app/src/main/java/com/karbi/llbot/memory/` — Session memory and `GapLogger`.
* `app/src/main/java/com/karbi/llbot/voice/` — Offline `VoiceBridge` running **Paradee-8M v1.3** via ONNX Runtime + Karbi-to-IPA phonemizer with Android TTS fallback.
* `app/src/main/java/com/karbi/llbot/ui/` — Jetpack Compose Material 3 interface (`ChatScreen`, `ChatViewModel`) with 8 chat themes, Day/Night toggle, voice input, and persistent history.
* `.github/workflows/build-apk.yml` — Automated GitHub Actions pipeline that downloads `paradee_int8.onnx` + `config.json`, compiles the Android APK, and publishes a versioned **Latest** release.
