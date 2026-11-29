"""Real touch evaluation of the mature IME against the existing synthetic editor fixture.
Requires debug-only geometry export. No input text injection and no personal data.
"""
import argparse
import json
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path
import re

PACKAGE="com.zerokeyboard.ime.debug"
IME=PACKAGE+"/com.zerokeyboard.ime.ZeroImeService"
FIXTURE="com.zerokeyboard.ime/.ImeProbeActivity"
MICROPHONE = -233
DISCARD = "discard"
RECORDING = "recording"
STOP = "stop"
SETTINGS = PACKAGE + "/helium314.keyboard.settings.SettingsActivity"
FRESH_TASK_FLAGS = "0x10008000"  # FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK

def adb(*args):
    return subprocess.run(["adb","-s","emulator-5554",*args],check=True,capture_output=True,timeout=45).stdout

def wait(fn, seconds=35):
    end=time.monotonic()+seconds
    last=None
    while time.monotonic()<end:
        try:
            value=fn()
            if value is not None and value is not False:return value
        except (subprocess.SubprocessError,ValueError,ET.ParseError) as e:last=str(e)
        time.sleep(.3)
    raise AssertionError("condition not observed: "+str(last))

def tree():
    adb("shell","uiautomator","dump","/data/local/tmp/zero-mature.xml")
    return ET.fromstring(adb("shell","cat","/data/local/tmp/zero-mature.xml"))

def field(name):
    return next((n for n in tree().iter("node") if n.get("content-desc")==name),None)

def focus(name):
    def find():
        n=field(name)
        if n is None:return None
        bounds=re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",n.get("bounds",""))
        return tuple(map(int,bounds.groups())) if bounds else None
    x1,y1,x2,y2=wait(find)
    adb("shell","input","tap",str((x1+x2)//2),str((y1+y2)//2))
    wait(lambda:(lambda n:n is not None and n.get("focused")=="true")(field(name)))

def geometry():
    return json.loads(adb("shell","run-as",PACKAGE,"cat","files/zero-eval-geometry.json"))

def voice_control(points, name):
    explicit = next((point for point in points if point.get("control") == name), None)
    if explicit is not None:
        return explicit
    # The pinned compiled candidate appends controls after all actual keyboard keys.
    if name == RECORDING:
        return next((point for point in points if point.get("code") == -10002
                     and (point["x"], point["y"]) == (0, 0)), None)
    if name == DISCARD:
        matches = [point for point in points if point.get("code") == -10001]
        return matches[-1] if len(matches) > 1 else None
    return None

def key(code):
    points = geometry()
    if isinstance(code, str):
        return voice_control(points, code)
    return next((v for v in points if v.get("code")==code or (97<=code<=122 and v.get("code")==code-32)),None)

def tap(code):
    k=wait(lambda:key(code))
    adb("shell","input","tap",str(k["x"]),str(k["y"]))
    time.sleep(.35)

def check_text(name,expected):
    wait(lambda:(lambda n:n is not None and n.get("text","").lower()==expected)(field(name)))
    print("PASS editor text",repr(expected),flush=True)

def language(ar):
    expected=ord("ض") if ar else ord("q")
    alternative=ord("q") if ar else ord("ض")
    def found():return key(expected) or key(alternative)
    wait(found)
    if not key(expected):
        if not key(-227):raise AssertionError("required language switch key missing; codes="+str([v.get("code") for v in geometry()]))
        tap(-227)
    wait(lambda:key(expected))

def fresh_editor(seed="qw"):
    # Use a disposable task. Tapping an existing EditText to focus it can also
    # relocate its cursor, which makes suffix assertions ambiguous.
    adb("shell", "am", "start", "-W", "-f", FRESH_TASK_FLAGS, "-n", FIXTURE)
    focus("zero_probe_normal")
    language(False)
    for character in seed:
        tap(ord(character))
    check_text("zero_probe_normal", seed)


def snapshot(out,name):
    (out/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))

def find_node(predicate):
    return next((node for node in tree().iter("node") if predicate(node)), None)

def touch_node(node):
    left, top, right, bottom = bounds(node)
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))

def bounds(node):
    coords = tuple(map(int, re.findall(r"\d+", node.get("bounds", ""))))
    assert len(coords) == 4, node.attrib
    return coords

def named(text):
    return find_node(lambda node: text in (node.get("text"), node.get("content-desc")))

def moving_key_smoke(out, checks):
    prefix = field("zero_probe_normal").get("text", "").lower()
    first = wait(lambda: key(ord("q")))
    second = wait(lambda: key(ord("w")))
    adb("shell", "input", "swipe", str(first["x"]), str(first["y"]),
        str(second["x"]), str(second["y"]), "150")
    check_text("zero_probe_normal", prefix + "w")
    snapshot(out, "moving-key")
    checks.append("moving a finger between two keys inserts only the key at release")


def word_delete_smoke(out, checks):
    # The final word has three letters. A three-quarter key swipe must remove
    # the entire word, while preserving the previous mixed-language text.
    prefix = field("zero_probe_normal").get("text", "").lower().rstrip(" ")
    for character in " two":
        tap(ord(character))
    check_text("zero_probe_normal", prefix + " two")
    backspace = wait(lambda: key(-7))
    spacing = abs(wait(lambda: key(ord("w")))["x"] - wait(lambda: key(ord("q")))["x"])
    assert spacing > 0, "letter keys overlap"
    x, y = backspace["x"], backspace["y"]
    adb("shell", "input", "swipe", str(x), str(y), str(x - spacing * 3 // 4), str(y), "180")
    check_text("zero_probe_normal", prefix + " ")
    snapshot(out, "word-drag")
    checks.append("real backspace drag removes one whole word in a mixed-script field")


def adaptive_settings_smoke(out, checks):
    adb("shell", "am", "start", "-W", "-n", SETTINGS)
    wait(lambda: named("Zero Voice & Glide"))
    assert named("Try the keyboard") is None, "phone layout unexpectedly shows tablet preview"
    snapshot(out, "settings-phone")
    try:
        adb("shell", "wm", "size", "1600x2560")
        adb("shell", "wm", "density", "240")
        preview = wait(lambda: named("Try the keyboard"))
        sidebar = wait(lambda: named("Appearance"))
        assert bounds(sidebar)[2] < bounds(preview)[0], "preview is not alongside the category list"
        snapshot(out, "settings-tablet-preview")
        touch_node(sidebar)
        wait(lambda: named("Colors (night)"))
        assert named("Zero Voice & Glide") is not None, "category list disappeared"
        snapshot(out, "settings-tablet-appearance")
        checks.append("phone settings and tablet category/detail panes exposed on Android 13")
    finally:
        adb("shell", "wm", "density", "reset")
        adb("shell", "wm", "size", "reset")

def enable_glide():
    adb("shell", "am", "start", "-W", "-f", FRESH_TASK_FLAGS, "-n", SETTINGS)
    touch_node(wait(lambda: named("Zero Voice & Glide")))
    switch = wait(lambda: named("Enable experimental glide typing"))
    if switch.get("checked") != "true":
        touch_node(switch)
    wait(lambda: (lambda node: node is not None and node.get("checked") == "true")(
        named("Enable experimental glide typing")))
    adb("shell", "input", "keyevent", "BACK")


def glide_smoke(out, checks, port):
    from emulator_touch import swipe_path

    for arabic, word in ((False, "stop"), (True, "سلام")):
        language(arabic)
        locations = [wait(lambda: key(ord(letter))) for letter in word]
        previous = field("zero_probe_normal").get("text")
        swipe_path([(item["x"], item["y"]) for item in locations], port)
        def glide_word_inserted():
            node = field("zero_probe_normal")
            text = "" if node is None else node.get("text", "")
            return text.startswith(previous) and text[len(previous):].casefold().strip() == word

        wait(glide_word_inserted)
        snapshot(out, "glide-arabic" if arabic else "glide-english")
        checks.append(f"emulator sent one continuous gesture and observed the word {word!r} in the editor")


def permission_button(name):
    return find_node(lambda n: n.get("resource-id", "").endswith(":id/" + name))

def voice_smoke(out, checks):
    tap(MICROPHONE)
    deny = wait(lambda: permission_button("permission_deny_button"))
    snapshot(out, "voice-permission")
    touch_node(deny)
    check_text("zero_probe_normal", "qwضa")
    checks.append("microphone requests system permission and denial returns to the editor")

    tap(MICROPHONE)
    touch_node(wait(lambda: permission_button("permission_allow_foreground_only_button")))
    check_text("zero_probe_normal", "qwضa")
    assert key(RECORDING) is None
    tap(MICROPHONE)
    wait(lambda: key(RECORDING), seconds=90)
    discard = wait(lambda: key(DISCARD))
    assert discard["y"] >= wait(lambda: key(ord("q")))["y"], "voice controls escaped the keyboard"
    snapshot(out, "voice-recording")
    tap(DISCARD)
    wait(lambda: key(DISCARD) is None)
    check_text("zero_probe_normal", "qwضa")
    checks.append("bundled model prepares, microphone capture starts on explicit tap and Discard preserves text")

def transcription_smoke(out, checks, wav_path, port):
    from emulator_audio import replay_wav

    tap(MICROPHONE)
    wait(lambda: key(RECORDING), seconds=90)
    started = time.monotonic()
    replay_wav(wav_path, port)
    replay_ended = time.monotonic()
    snapshot(out, "voice-after-replay")
    # Continuous dictation stays open after a pause. Stop using the actual UI
    # control, never interpreting a keyboard key or Processing/Cancel as Stop.
    stop_requested = None
    if key(RECORDING):
        stop_requested = time.monotonic()
        tap(STOP)
    print("Audio replay finished; visible voice state:",
          "processing" if key("processing") else "recording" if key(RECORDING) else "idle", flush=True)
    expected = "what your country can do for you"

    def transcript():
        node = field("zero_probe_normal")
        text = "" if node is None else node.get("text", "").casefold()
        return text if expected in " ".join(re.findall(r"[a-z]+", text)) else None

    inserted = wait(transcript, seconds=180)
    observed = time.monotonic()
    (out / "english-dictation.json").write_text(json.dumps({
        "editor_text": inserted,
        "replay_to_observed_insertion_seconds": round(observed - started, 3),
        "replay_completed_to_observed_insertion_seconds": round(observed - replay_ended, 3),
        "stop_to_observed_insertion_seconds": (
            round(observed - stop_requested, 3) if stop_requested is not None else None
        ),
        "required_phrase": expected,
    }, indent=2))
    snapshot(out, "voice-inserted")
    checks.append("public English WAV decoded through Android microphone and inserted through the IME")

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--candidate",type=Path,required=True);p.add_argument("--fixture",type=Path,required=True);p.add_argument("--out",type=Path,required=True)
    p.add_argument("--english-wav", type=Path)
    p.add_argument("--skip-voice-replay", action="store_true")
    p.add_argument("--adaptive-settings", action="store_true")
    p.add_argument("--functional-gestures", action="store_true")
    p.add_argument("--emulator-grpc-port", type=int, default=8554)
    a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True);result={"checks":[]}
    try:
        adb("install","-r",str(a.fixture));adb("install","-r",str(a.candidate))
        wait(lambda:IME in adb("shell","ime","list","-a","-s").decode())
        adb("shell","ime","enable",IME);adb("shell","ime","set",IME)
        adb("shell","settings","put","secure","show_ime_with_hard_keyboard","1")
        settings_error = None
        if a.adaptive_settings:
            try:
                adaptive_settings_smoke(a.out, result["checks"])
            except Exception as error:
                settings_error = error
                result["settings_error"] = str(error)
                try:
                    snapshot(a.out, "settings-failure")
                except (OSError, subprocess.SubprocessError):
                    pass
        adb("shell","am","start","-W","-n",FIXTURE)
        snapshot(a.out,"fixture-before-focus")
        focus("zero_probe_normal")
        snapshot(a.out,"normal-initial")
        language(False);snapshot(a.out,"english")
        for c in "qwe":tap(ord(c))
        # Some editors start with auto-capitalization. Explicitly distinguish it from missing input.
        wait(lambda:(lambda n:n is not None and n.get("text","").lower()=="qwe")(field("zero_probe_normal")))
        result["checks"].append("three English real touches"); print("PASS English real touches",flush=True)
        tap(-7)
        wait(lambda:(lambda n:n is not None and n.get("text","").lower()=="qw")(field("zero_probe_normal")))
        result["checks"].append("delete real touch"); print("PASS delete real touch",flush=True)
        language(True);snapshot(a.out,"arabic")
        tap(ord("ض"))
        wait(lambda:(lambda n:n is not None and n.get("text","").lower()=="qwض")(field("zero_probe_normal")))
        result["checks"].append("mixed Arabic/English touches"); print("PASS bilingual real touches",flush=True)
        snapshot(a.out,"mixed-text")
        language(False)
        tap(ord("a"))
        wait(lambda:(lambda n:n is not None and n.get("text","").lower()=="qwضa")(field("zero_probe_normal")))
        result["checks"].append("switch back to English")
        voice_error = None
        try:
            voice_smoke(a.out, result["checks"])
            if a.english_wav and not a.skip_voice_replay:
                transcription_smoke(a.out, result["checks"], a.english_wav, a.emulator_grpc_port)
        except Exception as error:
            voice_error = error
            result["voice_error"] = str(error)
            snapshot(a.out, "voice-failure")
        focus("zero_probe_password");snapshot(a.out,"password")
        wait(lambda: key(MICROPHONE) is None)
        result["checks"].append("voice toolbar action hidden in password field")
        if a.functional_gestures:
            focus("zero_probe_private")
            wait(lambda: key(MICROPHONE) is None)
            result["checks"].append("voice hidden in a non-password editor that prohibits personal learning")
            focus("zero_probe_numeric")
            tap(ord("1"))
            check_text("zero_probe_numeric", "1")
            snapshot(a.out, "numeric-keyboard")
            result["checks"].append("numeric editor accepts a real numeric keyboard touch")
            fresh_editor()
            try:
                moving_key_smoke(a.out, result["checks"])
            except Exception as error:
                result["moving_key_error"] = str(error)
                snapshot(a.out, "moving-key-failure")
            fresh_editor()
            try:
                word_delete_smoke(a.out, result["checks"])
            except Exception as error:
                result["word_delete_error"] = str(error)
                snapshot(a.out, "word-drag-failure")
            if a.english_wav:
                try:
                    enable_glide()
                    fresh_editor("qw ")
                    glide_smoke(a.out, result["checks"], a.emulator_grpc_port)
                except Exception as error:
                    result["glide_error"] = str(error)
                    snapshot(a.out, "glide-failure")
            gesture_errors = [result[name] for name in
                              ("moving_key_error", "word_delete_error", "glide_error") if name in result]
            if gesture_errors:
                raise AssertionError(gesture_errors)
        if voice_error is not None:
            raise voice_error
        if settings_error is not None:
            raise settings_error
    except Exception as e:
        result["error"]=str(e)
        if isinstance(e,subprocess.CalledProcessError):result["stderr"]=(e.stderr or b"").decode(errors="replace")[-2000:]
        raise
    finally:
        try:snapshot(a.out,"final")
        except Exception:pass
        try:(a.out/"window.xml").write_bytes(adb("shell","cat","/data/local/tmp/zero-mature.xml"))
        except Exception:pass
        try:
            (a.out/"voice-state-log.txt").write_bytes(
                adb("logcat", "-d", "-v", "threadtime", "-s", "ZeroEvalVoice:I"))
        except (OSError, subprocess.SubprocessError):
            pass
        try:(a.out/"keyboard-geometry.json").write_text(json.dumps(geometry()), encoding="utf-8")
        except (OSError, ValueError, subprocess.SubprocessError):pass
        (a.out/"report.json").write_text(json.dumps(result,ensure_ascii=False,indent=2))
if __name__=="__main__":main()
