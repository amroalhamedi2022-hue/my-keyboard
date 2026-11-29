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

## Follow-up on the signed 0.2.4 baseline

Checked the owner APK as package `com.zerokeyboard.ime`, version code 106,
certificate SHA-256
`a0c2454c1ec3b80e0e20def4c94d9e31e8dc52368a589cf7299e97c6ed087afe`.
The baseline already contains Android personal dictionary import, custom
keypress sounds, clipboard reconciliation, drag-to-current-key and word
deletion. The baseline still requires explicitly enabling the geometric glide
decoder in Zero Voice & Glide.

| Area | State | Evidence and limits |
|---|---|---|
| Continuous dictation preparation | Tested with limitations | The decoder thread now opens the verified model while capture starts. Host JNI replay of the public English WAV produced an identical transcript with and without preparation. One run took 1.202 s cold, or 0.032 s preparation plus 1.189 s decode. Cancellation blocked both native entry points. This measures the host bridge only. |
| Mixed-language quality | Tested with limitations | The bundled model remains Tiny. See ASR_BENCHMARK.md for accuracy on Palestinian, read Arabic and synthetic code-switch speech. True streaming composition in the editor remains in development. |
| Glide and personal dictionary | Implemented but untested | The opt-in decoder tolerates a letter-case redraw when letter regions match. There are localized optional trail and personal dictionary controls. Saved words are filtered by language and accessed on the ranking worker, outside password and incognito input. Android settings and insertion still need runtime validation. |
| Runtime probes | Implemented but untested | Android 13 probe opens the real Stop control after WAV replay and tests backspace word selection, moving between keys, and continuous English/Arabic paths. Paths are simulated emulator touches, with human swipe accuracy and Pad 5 geometry still to measure. |
| Gboard layout, clipboard, audio and comprehensive parity | Tested with limitations | Source baseline and public/manual behavior references are available. No physical Pad 5 session in this environment. Keep the acceptance cases above open. |

Preparation, public-API preflight and diff checks passed on the pinned HeliBoard
tree. Host tests passed 17 segmentation and queue cases, 100 interrupted
sessions, 17 glide-admission checks, 11 ASR tool checks and 3 runtime-probe
helper checks. Keep the engineering workflow separate from the signed release
gate.

## Android 13 engineering run 46236917111

The build at `4daafc1` passed package and permission validation and nine
runtime checks. These covered English and Arabic taps, single backspace,
bilingual language switching, phone and two-pane settings, microphone denial
and grant, discard, password-field hiding and local English dictation. The
continuous sample was captured from the emulated microphone and inserted in
the original mixed-script editor. The observed interval was 135.710 s from
replay start and 122.473 s from the Stop request. These end-to-end emulator
numbers include inference and editor polling.

The overall run failed its new gesture checks. Refocusing a populated editor
moved the caret into the sentence. The screenshots showed insertion at that
caret, so the suffix-based moving-key and word-delete assertions could not
verify the gestures. Reopening Settings restored the Appearance screen and
prevented the glide check from enabling the option. The retry starts each
gesture in a fresh synthetic editor, opens the settings root explicitly and
records timestamped voice state transitions without logging user text or
audio. Continue to require Pad 5 and human accuracy evidence.

[Android 13 run and evidence](https://github.com/amroalhamedi2022-hue/my-keyboard/actions/runs/46236917111)

## Android 13 timing run 46238111681

At `7dc710c`, the APK and permission audit passed and the runtime probe recorded
11 successful checks, adding a real numeric tap and microphone suppression
in a non-password editor that prohibits personal learning. The English
audio was again decoded and inserted. The observed Stop-to-insertion
interval was 139.880 s. Device logs put Recording 381 ms and 111 ms after
Preparing in the two sessions. The full audio replay recorded the final text
136.707 s after entering Processing on this x86 emulator. Pad 5 processing
and overall latency still require measurement.

The gesture fixture stopped before sending swipes because Android API 33
rejected its long-form activity flag. The emulator-only retry uses numeric
intent flags and reuses the same APK after verifying its SHA-256 and source
commit. It skips the already measured English WAV replay.

Matched screenshots from run 46236917111 have a toolbar top at y=1452 in
both Arabic and English on the 1080×2400 phone emulator (39.5% bottom region,
including navigation). Compare Pad 5 and Gboard only on the same editor,
language and geometry.

[Android 13 timing artifacts](https://github.com/amroalhamedi2022-hue/my-keyboard/actions/runs/46238111681)

## Gesture verification on Android 13

[Run 46239225901](https://github.com/amroalhamedi2022-hue/my-keyboard/actions/runs/46239225901)
reused the SHA-256-verified APK from `7dc710c` and passed 13 checks. A finger
moving from Q to W appended only W to the editor. A left drag from Backspace
changed `qw two` to `qw `. Single continuous touch paths switched into glide
and inserted `stop` in English and `سلام` in Arabic. The run retained actual
screenshots of both glide results, moving-key insertion, word deletion and
numeric mode. The report's word-delete description said “mixed-script field”.
The actual fixture for that case used English text. Earlier bilingual taps
and JVM mixed-script boundary tests provide separate evidence.

Hand-drawn trajectories, Arabic word deletion on Android, movement while a
key preview is visible, copy/cut and clipboard recovery on Android and
comparisons with the physical Pad 5 remain open. Two scripted words do not
establish general glide accuracy.
