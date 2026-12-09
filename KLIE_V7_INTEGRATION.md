# KLIE LL-BOT — V7 integration
Base GitHub commit: e3bf11906e855a06065c46e50ea070752039fabb (main, repository supplied by the user).
Source engine: KLIE_V7_FINAL_20261209_121941.zip.

## What's new
- Existing Compose chat has V7 as the default engine; the Engine chip switches back to the original grammar/hybrid/tutor engine.
- Auto or explicit English → Karbi / Karbi → English direction, saved in preferences.
- Exact failure text, per-message manual last-option button, no warning on default or failed retry.
- Experimental result displays the source-generated disclaimer and expandable evidence trace; failed attempts never acquire the warning.
- Retry updates the original result bubble, retains its side-language output, and works on saved eligible failure messages.
- Experimental drafts stay pending in app-private `filesDir/klie_pending_fallback.jsonl`; they are not automatically approved or used in default translation. Clearing chat history does not delete this separate review log.
- The app label and release APK name are KLIE LL-BOT. The package/application ID is unchanged (`com.karbi.llbot`); existing installs also require matching signing keys to accept updates.
- Existing voice, side-language models, theme choices, mic input, previous grammar code and original assets remain intact.

## Scope and limits
The V7 Android asset is losslessly gzip-compressed; it is decompressed locally. The V7 Android data is a finite snapshot produced by probing the exported Python engine: 2,848 unambiguous lexical keys across both directions, 186 review keys (including conflicts), and 8,425 experimental English input keys including punctuation variants. These counts are not counts of native-speaker-validated sentences. Unknown/unsupported inputs abstain. V7 doesn't implement dynamic Python grammar induction or experimental reverse generation. Original engine retains broader existing grammar behavior as a distinct selectable mode; it is not silently invoked when V7 fails.

## Try the chat
1. Engine: KLIE V7; direction: English → Karbi.
2. Enter `Water`. Output: `Lang`; no manual button and no disclaimer.
3. Enter `I will drink tea.`. Default shows the failure text and a button. Tap **Use Last-Option Pipeline**. Draft: `Ne cha-pat jun ji`; warning and evidence appear.
4. Enter `I will explain everything when I return home.`. After the manual retry the failure persists without experimental warning.
5. Select Karbi → English and enter `Ne school dam bom`. Output: `I am going to school.`.
6. Switch Engine to Original and verify original features and settings.

## Tests
- `python tools/klie_v7/verify_snapshot.py`: checks 62 original regression cases and 8,425 fallback entries.
- `tools/klie_v7/KlieEngineCheck.kt`: actual Kotlin engine and chat model JVM smoke/regression harness; uses the Kotlin 2.0.20 compiler, kotlin-stdlib, Android API stub jar and JVM org.json dependency. All 62 regression cases, all 8,425 experimental keys, reverse/auto direction, logging and manual eligibility passed.
- Full APK build has not yet been verified; local dependency resolution prevented completing the final Gradle build. Android Studio/GitHub Actions and on-device testing remain necessary.
- Android build command: `gradle :app:assembleDebug` (Gradle 8.7, JDK 17 recommended, Android SDK 35). The existing release workflow builds automatically on pushes to main.

## Refresh after native-speaker review
Keep your Colab Python engine and SQLite backup. On a copy of the final Python directory:
```bash
python tools/klie_v7/build_android_assets.py /path/to/KLIE_Python /tmp/klie-v7-export
gzip -n -9 -c /tmp/klie-v7-export/klie_runtime.json > app/src/main/assets/klie_runtime.json.gz
cp /tmp/klie-v7-export/klie_expected.json tools/klie_v7/
python tools/klie_v7/verify_snapshot.py
```
Review intentional changes in the frozen expected.json first; do not substitute generated translations for teacher-reviewed evidence.

## Feedback / Suggestion smoke test
- Tap **Suggestion** beside the engine controls. Verify the recipient and subject in the dialog.
- Empty or whitespace-only suggestions cannot be submitted.
- Enter a multiline English/Karbi correction with punctuation and tap **Send feedback**. Verify your email app opens with the exact recipient, subject and message; confirm sending yourself.
- Cancel the email and reopen the suggestion dialog; the draft remains editable.
- If no email app is configured, the app displays an error and retains the draft.
- `tools/klie_v7/FeedbackEmailCheck.kt` JVM check passed for exact addresses/subject, multiline Unicode, blank input and safe encoding of URI delimiters.
- Actual email-client handoff and delivery still require an Android device; no test email has been sent.
