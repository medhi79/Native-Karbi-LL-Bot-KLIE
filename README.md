# Native Karbi LL-Bot (KLIE)

An offline-first, grammar-aware **Hills Karbi (`mjw`) Language Learning & Translation Bot** built natively for Android in **Kotlin + Jetpack Compose**, powered by the **Karbi Linguistic Intelligence Engine (KLIE)**.

---

## Download
Grab the latest ready-to-install Android APK directly from the **[Releases](../../releases/latest)** section (`Native Karbi LL-Bot (KLIE).apk`).

---

## Why KLIE?
Instead of relying on a black-box neural LLM that hallucinates Karbi words or requires millions of parallel sentences, **Native Karbi LL-Bot (KLIE)** models how humans learn a language: studying verified vocabulary, recognizing sentence patterns, and applying explicit school-book Hills Karbi grammar rules to compose and explain brand-new sentences.

### Verified Knowledge Base Included
| Dataset | Count | Role in KLIE |
| :--- | :---: | :--- |
| **Tier-1 Modern Hills Karbi Lexicon** | **1,561** | Active teacher-verified & textbook vocabulary (including *Ne Pi Alam* Class IV & *Karbi Lamtasam*) |
| **Verified Sentences & Dialogues** | **1,221** | Exact & high-similarity verified translations |
| **KLIE Induced Sentence Templates** | **232** | Reusable slot frames auto-extracted from verified sentences |
| **Approved Grammar Rules** | **121** | Hills Karbi *Lamkuru Aron* morphology & syntax rules |
| **Tier-2 Historical Archive (1878)** | **2,744** | Strictly quarantined read-only archive; blocked from active generation |

---

## 3-Layer KLIE Architecture

```text
[User Input: Typing or Voice (Mic)]
                │
                ▼
  ┌────────────────────────────────────────────────────────┐
  │  Layer 1 — Pure Offline Classical English/Karbi Parser │
  │  • Input language detection (English / Karbi / Mixed)  │
  │  • Contraction expansion & silent-e lemmatization      │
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
  │  1. VerifiedDialogueModule  (Exact & >=88% Match)      │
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
  [Hills Karbi Reply + English Gloss + "How It Built This" Trace + Audio]
```

---

## Key Features
* **100% Offline Core:** Instant (<15 ms) translation with zero internet and zero neural weights required.
* **Transparent Grammar Trace:** Expand **"How It Built This"** under any reply to see the winning module, exact roots, and Hills Karbi grammar rules applied.
* **Voice Input & Per-Message Replay:** Speak via the built-in Android Mic button to translate, and tap the speaker icon on any message to hear it again.
* **Persistent Chat History & Day/Night Mode:** Conversations save automatically across sessions (with a confirmation prompt before clearing), with Light and Dark Material 3 themes.
* **Zero Hallucination & Closed-Loop Gap Logging:** Never invents unverified Karbi—stops cleanly and logs missing Tier-1 roots for teacher verification.

---

## Project Structure
* `app/src/main/java/com/karbi/llbot/understanding/` — Language detector, Layer-1 `EnglishAnalyzer`, `KarbiAnalyzer`, and optional Layer-2 `HybridLlmFrameParser`.
* `app/src/main/java/com/karbi/llbot/data/` — `KarbiRepository` loading Tier-1 lexicon, verified sentences, KLIE templates, grammar rules, and quarantined Tier-2 archive.
* `app/src/main/java/com/karbi/llbot/modules/` — Competing reply modules (`VerifiedDialogueModule`, `KlieTemplateModule`, `GrammarComposerModule`, `ScenarioTutorModule`, `FallbackModule`).
* `app/src/main/java/com/karbi/llbot/arbiter/` — Candidate scoring and Tier-1 purity verifier.
* `app/src/main/java/com/karbi/llbot/memory/` — Session memory and `GapLogger`.
* `app/src/main/java/com/karbi/llbot/voice/` — Offline `VoiceBridge` audio playback.
* `app/src/main/java/com/karbi/llbot/ui/` — Jetpack Compose Material 3 interface (`ChatScreen`, `ChatViewModel`).
