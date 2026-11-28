# Functional parity acceptance — owner feedback 2026-11-29

This is a function-first milestone. Keep the pinned HeliBoard core, offline AR/EN only, current package and signing identity, no forced autocorrection. Defer cosmetic glass/theme engine until functional gates pass. Do not label a feature complete without matching runtime evidence.

## Source changes in this batch
- 3cdb2f83: segmented live preview enabled by default for unset preferences, 700 ms silence default, editor insertion separates adjacent letter/digit words.
- 24b633ab: settings use matching defaults and describe automatic language detection honestly.
- 3810a445: live rounded glide trail, historical touch admission, bounded resampling of long gestures.
- 44b751f7: swipe-backspace selects complete Unicode word spans using BreakIterator; moving back shrinks selection; regular backspace unchanged. 18 isolated JVM boundary cases passed locally (English, Arabic, mixed, whitespace, emoji, absent and truncated context). Not an Android integration test.

## Required runtime acceptance
| Area | Test and gate |
|---|---|
| Voice live | Actual first and repeated taps open mic in editor; permission grant/deny, pause/stop/discard, live text in editor rather than panel only; no dropped/duplicated words, editor switch and private fields safe. |
| Voice performance | Real Pad 5 cold/warm first partial, final latency, real-time factor, sustained speech, CPU, RAM, thermal. Compare Gboard on identical utterances; report timing, not guesses. |
| Mixed speech | Palestinian Arabic, MSA, English, mixed within sentence and within a clause, numbers and names, silence/noise. Score WER/CER by language and code-switch boundaries; compare streaming-capable open models and quantized Whisper. Auto-language is not proof of code-switch accuracy. |
| Glide | Arabic and English traced words, short/repeated letters, nearby keys, quick consecutive gestures, candidate selection, path accuracy, visible trail, taps vs swipe vs long press, release/cancellation and latency. Keep experimental until measured. |
| Delete gesture | Hold then drag along number row, extend by words, reverse to reduce selected words, release to delete; single delete/repeat unchanged; Arabic, English, mixed, diacritics, emoji, editor without surrounding text, RTL and selection state. |
| Touch/key preview | Move finger between keys before release, highlight and popup follow current key; long-press alternatives/secondary symbols, popup cancellation, simultaneous shift and tap, rapid typing, pointer down/up, no stuck highlights. |
| Layout | Reproduce functional Gboard key layout/geometry from owner screenshots and real side-by-side tests: Arabic/English, number row, symbols, punctuation, emoji, action keys, phone/tablet portrait/landscape, split/floating/one-hand, resize. Use actual screenshots; defer decorative styling. |
| Settings | One coherent route from app and IME, shared preferences observed by live IME, volume/haptic/preview/long press/glide/delete/clipboard/language, no duplicate contradictory toggles; preserve explicit preferences on upgrade. |
| Audio | Independent licensed sound with Samsung-like short click and separate space/delete; test actual speaker, volume and latency; no proprietary asset copying. |
| Dictionary | Import user-exported Gboard personal dictionary via SAF, ZIP/text validation and limits, language routing, shortcuts, duplicates, preview and rollback; do not promise access to inaccessible private learned Gboard database. Test suggestions and glide use imported words. |
| Clipboard | Observe copy/cut while active/default IME, deduplicate text, pins, retention settings, deletion, sensitive/password protection; images only through legitimate URI access, no broad media permission. |
| Remaining | Suggestions, capitalization, correction toggle, emoji search/recent, toolbar reordering, selection/cursor, rich editors, numeric/password/email/URL actions, multi-touch, gestures, backup/migration, offline permission audit, cold launch and same-signature upgrade. |

## Release gate
No new APK produced in this batch; no whole-device test was performed. Use one deliberate candidate build when the coherent functional batch and expanded probes are ready. Verify physical tablet behavior and signing certificate before owner delivery. The current preview only shows partial dictation in the voice panel, not true live editor insertion. No Gboard APK installed or reverse-engineered here; public behavior comparison and clean-room independent implementations only.
