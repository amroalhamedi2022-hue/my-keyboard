"""Produce a deterministic Zero candidate from the pinned upstream checkout.
Never touch the original app or private signing key. Fail on unexpected source drift.
"""
import argparse
import re
import subprocess
from pathlib import Path
import shutil
import xml.etree.ElementTree as ET

PIN = "f8ec91a982835911cc224fa99434c3396d4cd562"
PACKAGE = "com.zerokeyboard.ime"
NS = "{http://schemas.android.com/apk/res/android}"
VERSION_CODE = 106
VERSION_NAME = "0.2.4-functional-preview"

def replace(path, before, after, count=1):
    text = path.read_text(encoding="utf-8")
    if text.count(before) != count:
        raise ValueError(f"unexpected source match count: {path.name}: {before[:70]!r}")
    path.write_text(text.replace(before, after), encoding="utf-8")

def prepare(upstream, zero):
    assert subprocess.check_output(["git","-C",str(upstream),"rev-parse","HEAD"],text=True).strip()==PIN
    app = upstream / "app"
    java = app / "src/main/java/helium314/keyboard/latin"
    gradle = app / "build.gradle.kts"
    for before,after in [
        ('applicationId = "helium314.keyboard"','applicationId = "com.zerokeyboard.ime"'),
        ('minSdk = 21','minSdk = 29'),
        ('versionCode = 3603',f'versionCode = {VERSION_CODE}'),
        ('versionName = "3.6"',f'versionName = "{VERSION_NAME}"'),
        ('listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")','listOf("arm64-v8a", "x86_64")'),
    ]:
        replace(gradle,before,after)
    manifest = app / "src/main/AndroidManifest.xml"
    replace(manifest,'android:name="LatinIME"','android:name="com.zerokeyboard.ime.ZeroImeService"')
    replace(manifest,'android:allowBackup="true"','android:allowBackup="false"')
    # Public Android SDK cannot construct a CE context from a DE-default app.
    # Use ordinary credential-protected application storage, as Alpha01/02 did.
    replace(manifest,'android:defaultToDeviceProtectedStorage="true"','android:defaultToDeviceProtectedStorage="false"')
    replace(manifest,'android:directBootAware="true"','android:directBootAware="false"',2)
    replace(manifest,'    <uses-permission android:name="android.permission.READ_CONTACTS" />\n','')
    # A delayed package/boot/locale broadcast can arrive while SettingsActivity is visible.
    # Let Android manage the process lifecycle for the installed, user-facing app.
    replace(manifest, '        <receiver android:name="SystemBroadcastReceiver"\n                android:exported="true">',
            '        <receiver android:name="SystemBroadcastReceiver"\n                android:exported="false">')
    receiver = java / "SystemBroadcastReceiver.java"
    for import_line in (
        "import android.os.Process;\n",
        "import android.view.inputmethod.InputMethodManager;\n",
        "import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils;\n",
    ):
        replace(receiver, import_line, "")
    replace(receiver, """
        // The process that hosts this broadcast receiver is invoked and remains alive even after
        // 1) the package has been re-installed,
        // 2) the device has just booted,
        // 3) a new user has been created.
        // There is no good reason to keep the process alive if this IME isn't a current IME.
        final InputMethodManager imm = (InputMethodManager)
                context.getSystemService(Context.INPUT_METHOD_SERVICE);
        // Called to check whether this IME has been triggered by the current user or not
        final boolean isInputMethodManagerValidForUserOfThisProcess =
                !imm.getInputMethodList().isEmpty();
        final boolean isCurrentImeOfCurrentUser = isInputMethodManagerValidForUserOfThisProcess
                && UncachedInputMethodManagerUtils.isThisImeCurrent(context, imm);
        if (!isCurrentImeOfCurrentUser) {
            final int myPid = Process.myPid();
            Log.i(TAG, "Killing my process: pid=" + myPid);
            Process.killProcess(myPid);
        }
""", "")
    # Keep label resource references: WelcomeWizard previously read labelRes, which is zero for literal labels.
    replace(app/"src/main/res/values/donottranslate.xml",'<string name="english_ime_name" translatable="false">HeliBoard</string>','<string name="english_ime_name" translatable="false">Zero Keyboard</string>')
    replace(app/"src/main/res/values/strings.xml",'<string name="ime_settings">HeliBoard Settings</string>','<string name="ime_settings">Zero Keyboard Settings</string>')
    wizard=app/"src/main/java/helium314/keyboard/settings/WelcomeWizard.kt"
    replace(wizard,"val appName = stringResource(ctx.applicationInfo.labelRes)",'val appName = ctx.applicationInfo.loadLabel(ctx.packageManager).toString().ifBlank { "Zero Keyboard" }')
    wrapper = app / "src/main/java/com/zerokeyboard/ime/ZeroImeService.java"
    wrapper.parent.mkdir(parents=True,exist_ok=True)
    wrapper.write_text("""// SPDX-License-Identifier: GPL-3.0-only
package com.zerokeyboard.ime;
/** Keep Android's existing IME component identity across the engine change. */
public final class ZeroImeService extends helium314.keyboard.latin.LatinIME {}
""",encoding="utf-8")
    # Share the existing editor and plain-text policies with the mature clipboard.
    shutil.copy2(zero/"app/src/main/java/com/zerokeyboard/ime/EditorPolicy.java", wrapper.parent/"EditorPolicy.java")
    for qualifier in ("values", "values-ar"):
        shutil.copy2(zero / "research/rebase/res" / qualifier / "zero_strings.xml",
                     app / "src/main/res" / qualifier / "zero_strings.xml")
    (wrapper.parent/"tools").mkdir(exist_ok=True)
    shutil.copy2(zero/"app/src/main/java/com/zerokeyboard/ime/tools/ClipboardHistory.java",
                 wrapper.parent/"tools/ClipboardHistory.java")
    # Gboard-style word selection on backspace drag; ordinary tap/repeat remains upstream.
    delete_listener = app / "src/main/java/helium314/keyboard/keyboard/KeyboardActionListenerImpl.kt"
    replace(delete_listener, """    private fun actualSteps(steps: Int): Int {
        var actualSteps = 0
        // corrected steps to avoid splitting chars belonging to the same codepoint
        if (steps > 0) {
            val text = connection.getSelectedText(0) ?: return steps
            loopOverCodePoints(text) { cp, charCount ->
                actualSteps += charCount
                actualSteps >= steps
            }
        } else {
            val text = connection.getTextBeforeCursor(-steps * 4, 0) ?: return steps
            loopOverCodePointsBackwards(text) { cp, charCount ->
                actualSteps -= charCount
                actualSteps <= steps
            }
        }
        return actualSteps
    }""",
            """    private fun actualSteps(steps: Int): Int {
        if (steps == 0) return 0
        // Read text on the selected side only. Never guess offsets when the
        // host editor does not expose surrounding text.
        val source = if (steps > 0) connection.getSelectedText(0)
            else connection.getTextBeforeCursor(4096, 0)
        val text = source?.toString() ?: return 0
        if (text.isEmpty()) return 0
        val iterator = java.text.BreakIterator.getWordInstance(java.util.Locale.ROOT)
        iterator.setText(text)
        val forward = steps > 0
        var pos = if (forward) 0 else text.length
        val origin = pos
        fun isWord(a: Int, b: Int): Boolean =
            text.substring(a, b).codePoints().anyMatch { Character.isLetterOrDigit(it) }
        repeat(kotlin.math.abs(steps.coerceIn(-32, 32))) {
            // Move one complete word per gesture step, including intervening
            // separators. Returning the finger shrinks the selection again.
            while (true) {
                val next = if (forward) iterator.following(pos) else iterator.preceding(pos)
                if (next == java.text.BreakIterator.DONE) break
                val word = isWord(minOf(pos, next), maxOf(pos, next))
                pos = next
                if (word) break
            }
            if (forward) {
                while (pos < text.length) {
                    val next = iterator.following(pos)
                    if (next == java.text.BreakIterator.DONE || isWord(pos, next)) break
                    pos = next
                }
            }
        }
        // A bounded context may start in the middle of a very long word.
        if (!forward && pos == 0 && text.length == 4096 && connection.expectedSelectionStart > 4096)
            return 0
        return pos - origin
    }""")
    replace(delete_listener, "        if (start > end) return", "        if (start < 0 || start > end || actualSteps == 0) return")
    # Ordinary single-finger drags follow the current key.
    pointer = app / "src/main/java/helium314/keyboard/keyboard/PointerTracker.java"
    replace(pointer, "mIsAllowedDraggingFinger = sParams.mKeySelectionByDraggingFinger",
            "mIsAllowedDraggingFinger = sParams.mKeySelectionByDraggingFinger || getActivePointerTrackerCount() <= 1")
    replace(pointer, """            // Delete slider
            int steps = (x - mStartX) / sPointerStep;""",
            """            // Word delete slider: one word per half-key of movement.
            final int wordStep = Math.max(sPointerStep, mKeyboard.mMostCommonKeyWidth / 2);
            int steps = (x - mStartX) / wordStep;""")
    replace(pointer, """                mStartX += steps * sPointerStep;
                sListener.onMoveDeletePointer(steps);""",
            """                mStartX += steps * wordStep;
                sListener.onMoveDeletePointer(steps);""")
    replace(pointer, "if (mInHorizontalSwipe && currentKey.getCode() == KeyCode.DELETE)",
            "if (mInHorizontalSwipe && currentKey != null && currentKey.getCode() == KeyCode.DELETE)")
    # User-initiated SAF import from the existing personal dictionary screen.
    shutil.copy2(zero / "research/rebase/dictionary/GboardImport.java", wrapper.parent / "tools/GboardImport.java")
    personal = app / "src/main/java/helium314/keyboard/settings/screens/PersonalDictionaryScreen.kt"
    replace(personal, "import android.content.ContentResolver\n",
            """import android.content.ContentResolver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import com.zerokeyboard.ime.tools.GboardImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
""")
    replace(personal, "    val words = getAll(locale, ctx)", """    val words = getAll(locale, ctx)
    val scope = rememberCoroutineScope()
    val arabic = ctx.resources.configuration.locales[0].language == "ar"
    fun tr(en: String, ar: String) = if (arabic) ar else en
    var pendingImport by remember { mutableStateOf<List<GboardImport.Entry>?>(null) }
    var importBusy by remember { mutableStateOf(false) }
    var importMessage by remember { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && !importBusy) {
            importBusy = true
            scope.launch {
                try {
                    pendingImport = withContext(Dispatchers.IO) {
                        ctx.contentResolver.openInputStream(uri)?.use { GboardImport.read(it) }
                            ?: throw java.io.IOException("File unavailable")
                    }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) {
                    importMessage = tr("Unsupported or damaged dictionary.", "ملف القاموس غير مدعوم أو تالف.")
                } finally { importBusy = false }
            }
        }
    }
    pendingImport?.let { entries ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(tr("Import Gboard dictionary", "استيراد قاموس Gboard")) },
            text = { Text(tr("${entries.size} eligible entries. Existing words will not be overwritten.", "${entries.size} كلمة مؤهلة. لن يتم استبدال الكلمات الموجودة.")) },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(tr("Cancel", "إلغاء")) } },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    importBusy = true
                    scope.launch {
                        try {
                            val counts = withContext(Dispatchers.IO) {
                                var added = 0
                                var skipped = 0
                                var failed = 0
                                for (entry in entries) {
                                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                    val targetLocale = entry.languageTag.takeIf { it.isNotEmpty() }?.let { Locale.forLanguageTag(it) }
                                    try {
                                        if (doesWordExist(entry.word, targetLocale, ctx)) skipped++
                                        else {
                                            UserDictionary.Words.addWord(ctx, entry.word, 250, entry.shortcut, targetLocale)
                                            if (doesWordExist(entry.word, targetLocale, ctx)) added++ else failed++
                                        }
                                    } catch (e: Exception) { failed++ }
                                }
                                Triple(added, skipped, failed)
                            }
                            importMessage = tr("Added ${counts.first}; existing ${counts.second}; failed ${counts.third}.", "تمت إضافة ${counts.first}؛ موجودة سابقًا ${counts.second}؛ تعذرت ${counts.third}.")
                        } finally { importBusy = false }
                    }
                }) { Text(tr("Import", "استيراد")) }
            }
        )
    }
    importMessage?.let { message ->
        AlertDialog(onDismissRequest = { importMessage = null },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { importMessage = null }) { Text(tr("OK", "حسنًا")) } })
    }""")
    replace(personal, "import kotlinx.coroutines.launch\n", "import kotlinx.coroutines.launch\nimport kotlinx.coroutines.ensureActive\n")
    replace(personal, "                Text(stringResource(R.string.edit_personal_dictionary))",
            """                Text(stringResource(R.string.edit_personal_dictionary))
                TextButton(enabled = !importBusy, onClick = {
                    importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "text/plain", "text/tab-separated-values"))
                }) { Text(tr("Import Gboard dictionary", "استيراد قاموس Gboard")) }""")
    clipboard = java / "ClipboardHistoryManager.kt"
    replace(clipboard, "import android.text.InputType\n", "")
    replace(clipboard, "import android.text.TextUtils\n", "")
    replace(clipboard, "import helium314.keyboard.latin.common.isValidNumber\n", "")
    replace(clipboard, "import helium314.keyboard.latin.utils.InputTypeUtils\n",
            "import com.zerokeyboard.ime.EditorPolicy\nimport com.zerokeyboard.ime.tools.ClipboardHistory\nimport helium314.keyboard.latin.utils.prefs\n")
    replace(clipboard,
            "    private fun fetchPrimaryClip() {\n        val clipData = clipboardManager.primaryClip ?: return",
            """    fun allowsClipboardHistory() = allowsClipboardPreview(latinIME.currentInputEditorInfo)

    private fun allowsClipboardPreview(editorInfo: EditorInfo?) =
        EditorPolicy.from(editorInfo).allowPersonalization && !latinIME.mSettings.current.mIncognitoModeEnabled

    private fun fetchPrimaryClip() {
        if (!allowsClipboardHistory()) return
        val clipData = clipboardManager.primaryClip ?: return
        if (ClipboardManagerCompat.getClipSensitivity(clipData.description) == true) return""")
    replace(clipboard, """        if (clipData.itemCount == 0 || clipData.description?.hasMimeType("text/*") == false) return
        clipData.getItemAt(0)?.let { clipItem ->
            val timeStamp = ClipboardManagerCompat.getClipTimestamp(clipData)
            val content = clipItem.coerceToText(latinIME)
            if (TextUtils.isEmpty(content)) return
            clipboardDao?.addClip(timeStamp, false, content.toString())
        }""",
            """        if (clipData.itemCount == 0 || clipData.description?.hasMimeType("text/*") == false) return
        val timeStamp = ClipboardManagerCompat.getClipTimestamp(clipData)
        // Reopening history must not restore the primary clip that existed when
        // the user explicitly cleared Zero's saved clips.
        val lastClear = latinIME.prefs().getLong(ClipboardHistory.LAST_CLEAR_TIME, 0)
        val retention = latinIME.mSettings.current.mClipboardHistoryRetentionTime
        if (!ClipboardHistory.canCaptureAt(timeStamp, lastClear, System.currentTimeMillis(), retention)) return
        for (index in 0 until minOf(clipData.itemCount, 16)) {
            val content = clipData.getItemAt(index).text?.toString() ?: continue
            if (!ClipboardHistory.acceptable(content, false)) continue
            clipboardDao?.addClip(timeStamp, false, content)
        }""")
    # Reconcile clipboard when history opens, without reviving expired entries.
    replace(clipboard, "    fun prepareClipboardHistory() = clipboardDao?.clearOldClips(true)",
            """    fun prepareClipboardHistory() {
        if (!allowsClipboardHistory()) return
        if (latinIME.mSettings.current.mClipboardHistoryEnabled) fetchPrimaryClip()
        clipboardDao?.clearOldClips(true)
    }""")
    replace(clipboard, """    private fun isClipSensitive(inputType: Int): Boolean {
        ClipboardManagerCompat.getClipSensitivity(clipboardManager.primaryClip?.description)?.let { return it }
        return InputTypeUtils.isPasswordInputType(inputType)
    }

""", "")
    replace(clipboard, "        if (!latinIME.mSettings.current.mSuggestClipboardContent) return null",
            "        if (!allowsClipboardPreview(editorInfo) || !latinIME.mSettings.current.mSuggestClipboardContent) return null")
    replace(clipboard, "        val clipItem = clipData.getItemAt(0) ?: return null",
            """        if (ClipboardManagerCompat.getClipSensitivity(clipData.description) == true) return null
        val clipItem = clipData.getItemAt(0) ?: return null""")
    replace(clipboard, """        val content = clipItem.coerceToText(latinIME)
        if (TextUtils.isEmpty(content)) return null
        val inputType = editorInfo?.inputType ?: InputType.TYPE_NULL
        if (InputTypeUtils.isNumberInputType(inputType) && !content.isValidNumber()) return null""",
            """        val content = clipItem.text?.toString() ?: return null
        if (!ClipboardHistory.acceptable(content, false)) return null""")
    replace(clipboard, """        textView.text = (if (isClipSensitive(inputType)) "*".repeat(content.length) else content)
            .take(200) // truncate displayed text for performance reasons""",
            """        textView.text = content.take(200)""")
    replace(clipboard, "        textView.setOnClickListener {",
            """        textView.setOnClickListener {
            if (!allowsClipboardHistory()) return@setOnClickListener""")
    replace(clipboard, "fun getHistorySize() = clipboardDao?.count() ?: 0",
            "fun getHistorySize() = if (allowsClipboardHistory()) clipboardDao?.count() ?: 0 else 0")
    replace(clipboard, "fun getHistoryEntry(position: Int) = clipboardDao?.getAt(position)",
            "fun getHistoryEntry(position: Int) = if (allowsClipboardHistory()) clipboardDao?.getAt(position) else null")
    replace(clipboard, "fun getHistoryEntryContent(id: Long) = clipboardDao?.get(id)",
            "fun getHistoryEntryContent(id: Long) = if (allowsClipboardHistory()) clipboardDao?.get(id) else null")
    replace(clipboard, "        clipboardDao?.togglePinned(id)",
            "        if (allowsClipboardHistory()) clipboardDao?.togglePinned(id)")
    clipboard_dao = java / "database/ClipboardDao.kt"
    replace(clipboard_dao, "cache[existingIndex].timeStamp == timestamp",
            "cache[existingIndex].timeStamp >= timestamp")
    replace(clipboard_dao, "        val rowId = db.writableDatabase.insert(TABLE, null, cv)",
            """        val rowId = db.writableDatabase.insert(TABLE, null, cv)
        if (rowId == -1L) return""")
    replace(clipboard_dao, "    fun isPinned(index: Int) = cache[index].isPinned",
            "    fun isPinned(index: Int) = cache.getOrNull(index)?.isPinned")
    replace(clipboard_dao, "    fun getAt(index: Int) = cache[index]",
            "    fun getAt(index: Int) = cache.getOrNull(index)")
    replace(clipboard_dao, "    fun get(id: Long) = cache.first { it.id == id }",
            "    fun get(id: Long) = cache.firstOrNull { it.id == id }")
    replace(clipboard_dao, "        val entry = cache.first { it.id == id }",
            "        val entry = get(id) ?: return")
    replace(clipboard_dao, """    fun clear() {
        if (count() == 0) return
        cache.clear()
        listener?.onClipsRemoved(0, count())
        db.writableDatabase.delete(TABLE, null, null)
    }""", """    fun clear() {
        val previousCount = count()
        db.writableDatabase.delete(TABLE, null, null)
        cache.clear()
        if (previousCount > 0) listener?.onClipsRemoved(0, previousCount)
    }""")
    preferences = app / "src/main/java/helium314/keyboard/settings/screens/PreferencesScreen.kt"
    replace(preferences, "import androidx.compose.material3.Surface\n", """import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.zerokeyboard.ime.tools.ClipboardHistory
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.preferences.Preference
""")
    replace(preferences, """        if (clipboardHistoryEnabled) Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST else null
""", """        if (clipboardHistoryEnabled) Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST else null,
        "zero_delete_saved_clips"
""")
    replace(preferences, "    Setting(context, Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST,",
            """    Setting(context, "zero_delete_saved_clips", R.string.zero_delete_saved_clips) { setting ->
        val context = LocalContext.current
        val confirm = rememberSaveable { mutableStateOf(false) }
        Preference(name = setting.title, onClick = { confirm.value = true })
        if (confirm.value) ConfirmationDialog(
            onDismissRequest = { confirm.value = false },
            onConfirmed = {
                ClipboardDao.getInstance(context)?.let {
                    it.clear()
                    context.prefs().edit()
                        .putLong(ClipboardHistory.LAST_CLEAR_TIME, System.currentTimeMillis()).apply()
                }
            },
            title = { Text(setting.title) },
            content = { Text(stringResource(R.string.zero_delete_saved_clips_message)) },
            confirmButtonText = stringResource(R.string.delete)
        )
    },
    Setting(context, Settings.PREF_CLIPBOARD_HISTORY_PINNED_FIRST,""")
    keyboard = app / "src/main/java/helium314/keyboard/keyboard"
    switcher = keyboard / "KeyboardSwitcher.java"
    replace(switcher, """    @Override
    public void setClipboardKeyboard() {""",
            """    @Override
    public boolean canShowClipboardHistory() {
        return mLatinIME.getClipboardHistoryManager().allowsClipboardHistory();
    }

    @Override
    public void setClipboardKeyboard() {
        if (!canShowClipboardHistory()) return;""")
    history_view = keyboard / "clipboard/ClipboardHistoryView.kt"
    replace(history_view, "        keyboardActionListener.onTextInput(clipContent?.text)",
            "        clipContent?.let { keyboardActionListener.onTextInput(it.text) }")
    clip_adapter = keyboard / "clipboard/ClipboardAdapter.kt"
    replace(clip_adapter, "keyEventListener.onKeyDown(view.tag as Long)",
            "(view.tag as? Long)?.let(keyEventListener::onKeyDown)")
    replace(clip_adapter, "keyEventListener.onKeyUp(view.tag as Long)",
            "(view.tag as? Long)?.let(keyEventListener::onKeyUp)")
    replace(clip_adapter, "            clipboardHistoryManager?.toggleClipPinned(view.tag as Long)",
            "            val id = view.tag as? Long ?: return false\n            clipboardHistoryManager?.toggleClipPinned(id)")
    state = keyboard / "internal/KeyboardState.kt"
    replace(state, "        fun setClipboardKeyboard()",
            "        fun canShowClipboardHistory(): Boolean\n        fun setClipboardKeyboard()")
    replace(state, "    private fun setClipboardKeyboard() {",
            """    private fun setClipboardKeyboard() {
        if (!mSwitchActions.canShowClipboardHistory()) return""")
    # Generate original short key clicks; never copy OEM assets.
    import math
    import random
    import struct
    import wave
    sound_dir = app / "src/main/res/raw"
    sound_dir.mkdir(parents=True, exist_ok=True)
    for name, freq, duration, seed in (
        ("zero_key_click", 1650, 0.026, 101),
        ("zero_space_click", 930, 0.034, 102),
        ("zero_delete_click", 1220, 0.030, 103),
        ("zero_enter_click", 780, 0.036, 104),
    ):
        rng = random.Random(seed)
        frames = bytearray()
        count = int(24000 * duration)
        for i in range(count):
            t = i / 24000
            envelope = min(1.0, i / 12) * math.exp(-t * 175) * min(1.0, (count-i)/24)
            tone = 0.5 * math.sin(2*math.pi*freq*t) + 0.15 * math.sin(2*math.pi*freq*1.7*t)
            noise = 0.35 * (rng.random()*2-1)
            frames += struct.pack("<h", int(16000 * envelope * (tone+noise)))
        with wave.open(str(sound_dir / (name+".wav")), "wb") as wav:
            wav.setnchannels(1); wav.setsampwidth(2); wav.setframerate(24000); wav.writeframes(frames)
    feedback = java / "AudioAndHapticFeedbackManager.java"
    replace(feedback, "    private AudioManager mAudioManager;",
            """    private AudioManager mAudioManager;
    private android.media.SoundPool zeroSounds;
    private final java.util.Set<Integer> zeroReady = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private int zeroKey, zeroSpace, zeroDelete, zeroEnter;""")
    replace(feedback, "        mVibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);",
            """        mVibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        if (zeroSounds == null) {
            try {
                zeroSounds = new android.media.SoundPool.Builder().setMaxStreams(4)
                    .setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
                zeroSounds.setOnLoadCompleteListener((pool, sample, status) -> {
                    if (status == 0) zeroReady.add(sample);
                });
                zeroKey = zeroSounds.load(context, R.raw.zero_key_click, 1);
                zeroSpace = zeroSounds.load(context, R.raw.zero_space_click, 1);
                zeroDelete = zeroSounds.load(context, R.raw.zero_delete_click, 1);
                zeroEnter = zeroSounds.load(context, R.raw.zero_enter_click, 1);
            } catch (RuntimeException ignored) {
                if (zeroSounds != null) zeroSounds.release();
                zeroSounds = null; zeroReady.clear();
            }
        }""")
    replace(feedback, "        mAudioManager.playSoundEffect(sound, mSettingsValues.mKeypressSoundVolume);",
            """        final int sample = switch (code) {
            case KeyCode.DELETE -> zeroDelete;
            case Constants.CODE_ENTER -> zeroEnter;
            case Constants.CODE_SPACE -> zeroSpace;
            default -> zeroKey;
        };
        final float requested = mSettingsValues.mKeypressSoundVolume;
        final float volume = requested < 0 ? 0.19f : Math.min(1f, requested);
        if (zeroSounds != null && zeroReady.contains(sample)) {
            if (zeroSounds.play(sample, volume, volume, 1, 0, 1f) != 0) return;
        }
        mAudioManager.playSoundEffect(sound, requested);""")
    defaults = java / "settings/Defaults.kt"
    for key,value in {
        "PREF_AUTO_CORRECTION":"false","PREF_SUGGEST_CLIPBOARD_CONTENT":"false",
        "PREF_ENABLE_CLIPBOARD_HISTORY":"false","PREF_SHOW_LANGUAGE_SWITCH_KEY":"true","PREF_SHOW_EMOJI_KEY":"true",
        "PREF_GESTURE_INPUT":"false","PREF_ALWAYS_INCOGNITO_MODE":"false",
        "PREF_KEY_USE_PERSONALIZED_DICTS":"false",
        "PREF_USE_CONTACTS":"false",
        # Owner's Gboard reference: clean key faces, always-visible digits,
        # suggestions without forced correction, and no double-space period.
        "PREF_SHOW_NUMBER_ROW":"true","PREF_SHOW_HINTS":"false",
        "PREF_KEY_USE_DOUBLE_SPACE_PERIOD":"false","PREF_SOUND_ON":"true"
    }.items():
        source=defaults.read_text(encoding="utf-8")
        source,n=re.subn(r"(?m)^(\s*const val "+key+r" = )(?:true|false)$",lambda m:m[1]+value,source)
        if n!=1: raise ValueError("unexpected default: "+key)
        defaults.write_text(source,encoding="utf-8")
    replace(defaults, "const val PREF_KEYPRESS_SOUND_VOLUME = -0.01f", "const val PREF_KEYPRESS_SOUND_VOLUME = 0.19f")
    replace(defaults, "var PREF_POPUP_ON = true", "val PREF_POPUP_ON = true")
    replace(defaults, """        val dm = context.resources.displayMetrics
        val px600 = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 600f, dm)
        PREF_POPUP_ON = dm.widthPixels >= px600 || dm.heightPixels >= px600""",
            """        PREF_KEYBOARD_HEIGHT_SCALE[0] =
            if (context.resources.configuration.smallestScreenWidthDp >= 600) 0.82f else 1.0f""")
    replace(defaults, "import android.util.TypedValue\n", "")
    for key, old, new in [
        ("PREF_THEME_STYLE", "STYLE_MATERIAL", "STYLE_ROUNDED"),
        ("PREF_THEME_COLORS", "THEME_LIGHT", "THEME_ZERO_LIGHT"),
        ("PREF_THEME_COLORS_NIGHT", "THEME_DARK", "THEME_ZERO_DARK"),
    ]:
        replace(defaults, f"const val {key} = KeyboardTheme.{old}",
                f"const val {key} = KeyboardTheme.{new}")
    theme = keyboard / "KeyboardTheme.kt"
    replace(theme, '        const val THEME_LIGHT = "light"',
            '''        const val THEME_ZERO_LIGHT = "zero_glass_light"
        const val THEME_ZERO_DARK = "zero_glass_dark"
        const val THEME_LIGHT = "light"''')
    replace(theme, '            if (!isNight) THEME_LIGHT else null, THEME_DARK,',
            '''            if (!isNight) THEME_ZERO_LIGHT else null, THEME_ZERO_DARK,
            if (!isNight) THEME_LIGHT else null, THEME_DARK,''')
    replace(theme, "                THEME_LIGHT -> DefaultColors(",
            '''                THEME_ZERO_LIGHT -> DefaultColors(
                    themeStyle, hasBorders, 0xFF2256B5.toInt(), 0xFFE9EEF7.toInt(),
                    0xFFFAFCFF.toInt(), 0xFFD6E3F7.toInt(), 0xFFF9FBFF.toInt(),
                    0xFF19283D.toInt(), 0xFF4B5B71.toInt(),
                    keyboardBackground = backgroundImage
                )
                THEME_ZERO_DARK -> DefaultColors(
                    themeStyle, hasBorders, 0xFF9EC3FF.toInt(), 0xFF121A29.toInt(),
                    0xFF26344A.toInt(), 0xFF30486B.toInt(), 0xFF243752.toInt(),
                    0xFFF2F6FF.toInt(), 0xFFB7C6DF.toInt(),
                    keyboardBackground = backgroundImage
                )
                THEME_LIGHT -> DefaultColors(''')
    source=defaults.read_text(encoding="utf-8")
    source,n=re.subn(r'(?m)^    const val PREF_ADDITIONAL_SUBTYPES = .*?\n            .*?\n            .*?$', '    const val PREF_ADDITIONAL_SUBTYPES = ""',source)
    if n!=1: raise ValueError("additional subtype defaults changed")
    defaults.write_text(source,encoding="utf-8")
    subtype=java/"utils/SubtypeSettings.kt"
    replace(subtype,"getResourceSubtypes(resources).forEach {",'getResourceSubtypes(resources).filter { it.locale().language in setOf("ar", "en") }.forEach {')
    replace(subtype,"additionalSubtypes.addAll(subtypes)",'additionalSubtypes.addAll(subtypes.filter { it.locale().language in setOf("ar", "en") })')
    replace(subtype,"    fun addEnabledSubtype(prefs: SharedPreferences, newSubtype: InputMethodSubtype) {",'    fun addEnabledSubtype(prefs: SharedPreferences, newSubtype: InputMethodSubtype) {\n        if (newSubtype.locale().language !in setOf("ar", "en")) return')
    source=subtype.read_text(encoding="utf-8")
    start=source.index("        val subtypes = systemLocales.mapNotNull")
    end=source.index("        return systemSubtypes",start)
    source=source[:start]+'''        systemSubtypes.add(resourceSubtypesByLocale[Locale.US]!!.first())
        val arabic = resourceSubtypesByLocale.entries.firstOrNull { it.key.language == "ar" }?.value?.firstOrNull()
        if (arabic != null) systemSubtypes.add(arabic)
'''+source[end:]
    subtype.write_text(source,encoding="utf-8")
    # The upstream globe visibility checks explicitly enabled subtypes (fallback=false).
    # Seed both languages even when the preference is empty or only one was enabled.
    replace(subtype,"            enabledSubtypes.add(subtype)\n        }\n    }",'''            enabledSubtypes.add(subtype)
        }
        enabledSubtypes.removeAll { it.locale().language !in setOf("ar", "en") }
        for (language in listOf("en", "ar")) {
            if (enabledSubtypes.none { it.locale().language == language }) {
                val fallback = if (language == "en") resourceSubtypesByLocale[Locale.US]?.firstOrNull()
                    else resourceSubtypesByLocale.entries.firstOrNull { it.key.language == language }?.value?.firstOrNull()
                checkNotNull(fallback) { "Zero required language missing: $language" }
                enabledSubtypes.add(fallback)
            }
        }
    }

    fun seedZeroLanguages(context: Context) {
        reloadEnabledSubtypes(context)
        val prefs = context.prefs()
        val value = createPrefSubtypes(enabledSubtypes.map { it.toSettingsSubtype() })
        if (prefs.getString(Settings.PREF_ENABLED_SUBTYPES, "") != value) {
            prefs.edit { putString(Settings.PREF_ENABLED_SUBTYPES, value) }
        }
    }''')
    appClass = java/"App.kt"
    replace(appClass,"        AppUpgrade.checkVersionUpgrade(this)","        AppUpgrade.checkVersionUpgrade(this)\n        SubtypeSettings.seedZeroLanguages(this)")
    # Keep upstream data schema version independent of Zero's smaller APK version.
    upgrade = java/"AppUpgrade.kt"
    replace(upgrade,"BuildConfig.VERSION_CODE","3603",2)
    jni=java/"utils/JniUtils.java"
    source=jni.read_text(encoding="utf-8")
    start=source.index("    static {")
    end=source.index("    private JniUtils()",start)
    source=source[:start]+'''    static {
        // Zero: never load proprietary or user-imported executable libraries.
        System.loadLibrary(JNI_LIB_NAME);
        sHaveGestureLib = false;
    }

'''+source[end:]
    jni.write_text(source,encoding="utf-8")
    # Block upstream shortcut IME dispatch until our reviewed local voice bridge is ready.
    ime=java/"LatinIME.java"
    replace(ime,'            mRichImm.switchToShortcutIme(this);','            return;')
    attr=java/"InputAttributes.java"
    replace(attr,'mShouldShowVoiceInputKey = !noMicrophone;','mShouldShowVoiceInputKey = false;')
    replace(attr, "            mNoLearning = false;\n            return;",
            "            mNoLearning = true;\n            return;")
    replace(attr, """        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            mNoLearning = (editorInfo.imeOptions & EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0;
        else
            mNoLearning = false;""",
            """        mNoLearning = !com.zerokeyboard.ime.EditorPolicy.from(editorInfo).allowPersonalization;""")
    replace(attr, """        return editorInfo.inputType == mInputType && mEditorInfo != null
                && (mEditorInfo.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII) == (editorInfo.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII);""",
            """        return editorInfo.inputType == mInputType && mEditorInfo != null
                && mNoLearning == (!com.zerokeyboard.ime.EditorPolicy.from(editorInfo).allowPersonalization)
                && java.util.Objects.equals(mEditorInfo.privateImeOptions, editorInfo.privateImeOptions)
                && (mEditorInfo.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII) == (editorInfo.imeOptions & EditorInfo.IME_FLAG_FORCE_ASCII);""")
    logic = java / "inputlogic/InputLogic.java"
    replace(logic, """        if (settingsValues.mIncognitoModeEnabled) {
            // still adjust confidences, otherwise incognito input fields can be very annoying when wrong language is active
            mDictionaryFacilitator.adjustConfidences(word, wasAutoCapitalized);
            return;
        }""", """        if (settingsValues.mIncognitoModeEnabled) return;""")
    # Disable the upstream in-app and logcat logger. Native/direct logs still need review.
    log=java/"utils/Log.kt"
    source=log.read_text(encoding="utf-8")
    source=re.sub(r"(?m)^        (?:log\(LogLine|android\.util\.Log\.).*$","        // Zero: no keyboard event logging.",source)
    log.write_text(source,encoding="utf-8")
    # Preserve prior app files and voice models: no destructive migration.
    # Copy the voice integration source into a separate staged module, not the candidate APK yet.
    staged=upstream/"zero-staged-voice"
    shutil.copytree(zero/"app/src/main/java/com/zerokeyboard/ime/voice",staged/"java/com/zerokeyboard/ime/voice")
    shutil.copytree(zero/"app/src/main/cpp",staged/"cpp")
    # Build-time source license and exact provenance accompany this candidate.
    (upstream/"ZERO-PROVENANCE.txt").write_text(
        "Zero Keyboard engine evaluation\nUpstream HeliBoard commit "+PIN+
        "\nGPL-3.0-only derivative; retain upstream notices and complete corresponding source.\n"
        "Zero changes: package/component identity, two-language restriction, privacy defaults, no external voice or proprietary glide.\n"
        "Staged Zero voice code is not built or active in this candidate.\n",encoding="utf-8")
    root=ET.parse(manifest).getroot()
    permissions={n.get(NS+"name") for n in root.findall("uses-permission")}
    assert "android.permission.INTERNET" not in permissions
    assert "android.permission.READ_CONTACTS" not in permissions
    assert root.find("application").get(NS+"allowBackup")=="false"
    assert root.find("application").get(NS+"label")=="@string/english_ime_name"
    assert "stringResource(ctx.applicationInfo.labelRes)" not in wizard.read_text()
    assert root.find("application").get(NS+"defaultToDeviceProtectedStorage")=="false"
    assert root.find("application").get(NS+"directBootAware")=="false"
    assert any(n.get(NS+"name")==PACKAGE+".ZeroImeService" for n in root.findall("application/service"))
    print("Prepared pinned mature core candidate; voice staged, not integrated; no signing key used.")

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("upstream",type=Path)
    parser.add_argument("zero",type=Path)
    args=parser.parse_args()
    prepare(args.upstream.resolve(),args.zero.resolve())
