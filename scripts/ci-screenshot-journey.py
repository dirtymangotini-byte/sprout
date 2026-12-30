#!/usr/bin/env python3
"""Drive the Sprout app on an Android emulator and capture screenshots.

Usage: python3 scripts/ci-screenshot-journey.py [path-to-debug-apk]
"""
import os
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "com.dirtymangotini.babybook.debug"
MAIN_ACTIVITY = f"{PKG}/.MainActivity"
UI_XML = "/sdcard/sprout-ui.xml"
SHOTS_DIR = os.environ.get("SPROUT_SHOTS_DIR") or "out/screenshots"
ADB = os.environ.get("ADB") or shutil.which("adb") or "adb"


def log(msg):
    print(msg, flush=True)


def adb(*args, timeout=40):
    result = subprocess.run([ADB, *args], capture_output=True, text=True, timeout=timeout)
    return (result.stdout or "") + (result.stderr or "")


def dump_ui(attempts=6):
    for _ in range(attempts):
        try:
            adb("shell", "uiautomator", "dump", UI_XML, timeout=25)
            xml = adb("exec-out", "cat", UI_XML, timeout=25)
            idx = xml.find("<?xml")
            if idx >= 0:
                xml = xml[idx:]
            if "<hierarchy" in xml:
                return ET.fromstring(xml)
        except Exception as exc:
            log(f"dump_ui error: {exc}")
        time.sleep(1)
    return None


def bounds(n):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds") or "")
    if not m:
        return None
    return tuple(int(x) for x in m.groups())


def center(n):
    b = bounds(n)
    if not b:
        return None
    x1, y1, x2, y2 = b
    return (x1 + x2) // 2, (y1 + y2) // 2


def find_nodes(root, text=None, desc=None, cls=None, contains=True):
    if root is None:
        return []
    out = []
    for n in root.iter("node"):
        t = n.get("text") or ""
        d = n.get("content-desc") or ""
        c = n.get("class") or ""
        ok = True
        if text is not None:
            if contains:
                if text.lower() not in t.lower():
                    ok = False
            else:
                if t.strip().lower() != text.lower():
                    ok = False
        if ok and desc is not None and desc.lower() not in d.lower():
            ok = False
        if ok and cls is not None and cls.lower() not in c.lower():
            ok = False
        if ok:
            out.append(n)
    return out


def tap_node(n):
    c = center(n)
    if not c:
        return False
    adb("shell", "input", "tap", str(c[0]), str(c[1]))
    return True


def tap_text(label, contains=True, index=0):
    root = dump_ui()
    ns = find_nodes(root, text=label, contains=contains)
    if not ns:
        log(f"tap_text: not found '{label}'")
        return False
    tap_node(ns[index])
    return True


def wait_text(label, timeout=15, contains=True):
    deadline = time.time() + timeout
    while time.time() < deadline:
        root = dump_ui()
        if root is not None and find_nodes(root, text=label, contains=contains):
            return root
        time.sleep(1)
    log(f"wait_text: timeout '{label}'")
    return None


def screenshot(name):
    try:
        os.makedirs(SHOTS_DIR, exist_ok=True)
        result = subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True, timeout=30)
        if result.returncode == 0 and result.stdout.startswith(b"\x89PNG"):
            path = os.path.join(SHOTS_DIR, name)
            with open(path, "wb") as handle:
                handle.write(result.stdout)
            log(f"screenshot saved: {path}")
        else:
            log(f"screenshot skipped (no PNG data): {name}")
    except Exception as exc:
        log(f"screenshot failed: {name}: {exc}")


def input_text(text):
    # adb input text uses %s for space
    escaped = text.replace(" ", "%s")
    adb("shell", "input", "text", escaped)
    time.sleep(0.5)


def screen_size():
    out = adb("shell", "wm", "size")
    m = re.search(r"(\d+)x(\d+)", out)
    if m:
        return int(m.group(1)), int(m.group(2))
    return 1080, 2400


def tap_tab(i):
    w, h = screen_size()
    x = w * (2 * i + 1) // 8
    y = h - 120
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1)


def install_and_launch(apk):
    out = adb("install", "-r", "-g", apk, timeout=120)
    log(f"install output: {out.strip()}")
    adb("shell", "pm", "clear", PKG)
    out = adb("shell", "am", "start", "-n", MAIN_ACTIVITY)
    log(f"am start output: {out.strip()}")
    time.sleep(5)
    # verify foreground
    time.sleep(3)
    lc = adb("logcat", "-d", timeout=40)
    relevant = [ln for ln in lc.splitlines() if ("babybook" in ln.lower() or "AndroidRuntime" in ln or "FATAL" in ln or "UnsatisfiedLink" in ln or "Caused by" in ln)]
    log("filtered logcat:\n" + "\n".join(relevant[-80:]))
    cur = adb("shell", "dumpsys", "activity", "activities")
    if PKG not in cur:
        log("APP NOT IN FOREGROUND after launch")
    else:
        log("app appears in foreground activity list")


def talkback_check():
    root = dump_ui()
    if root is None:
        log("TalkBack check: no UI dump")
        return
    unlabeled = 0
    total = 0
    for n in root.iter("node"):
        clickable = n.get("clickable") == "true"
        if not clickable:
            continue
        total += 1
        t = (n.get("text") or "").strip()
        d = (n.get("content-desc") or "").strip()
        if not t and not d:
            unlabeled += 1
    log(f"TalkBack check: {unlabeled} of {total} clickable nodes have no text/content-desc")


def main():
    apk = sys.argv[1] if len(sys.argv) > 1 else "app/build/outputs/apk/debug/app-debug.apk"
    log(f"=== Sprout screenshot journey: {apk} ===")
    os.makedirs(SHOTS_DIR, exist_ok=True)

    # 1. Fresh install + onboarding
    install_and_launch(apk)
    wait_text("add child", 25)
    screenshot("01_onboarding.png")

    # Fill onboarding form
    root = dump_ui()
    edits = find_nodes(root, cls="EditText")
    if edits:
        tap_node(edits[0]); time.sleep(0.5)
        input_text("Mango")
    root = dump_ui()
    edits = find_nodes(root, cls="EditText")
    if len(edits) >= 2:
        tap_node(edits[1]); time.sleep(0.5)
        input_text("Test")
    root = dump_ui()
    edits = find_nodes(root, cls="EditText")
    if len(edits) >= 3:
        tap_node(edits[2]); time.sleep(0.5)
        input_text("Child")

    # date of birth
    tap_text("date of birth")
    time.sleep(2)
    # select day 15
    tap_text("15")
    time.sleep(0.5)
    tap_text("save")
    time.sleep(1)

    # region
    tap_text("england (uk)")
    time.sleep(0.5)

    # submit
    tap_text("add child")
    time.sleep(5)

    # 2. Today
    wait_text("add", 20)
    screenshot("02_today.png")

    # quick log
    tap_text("wet", contains=True)
    time.sleep(2)
    screenshot("03_today_quick_log.png")

    # 3. Red book
    tap_tab(1)
    time.sleep(2)
    wait_text("immunisations", 15)
    screenshot("04_redbook.png")

    # record screens
    for label, slug in [("immunisations", "immunisations"),
                        ("screening and checks", "screening"),
                        ("reviews", "reviews"),
                        ("milestones", "milestones")]:
        tap_text(label)
        time.sleep(3)
        wait_text("go back", 15)
        screenshot(f"05_records_{slug}.png")
        tap_text("go back")
        time.sleep(2)

    # 4. Growth
    tap_tab(2)
    time.sleep(2)
    wait_text("growth", 15)
    screenshot("06_growth.png")

    # 5. Settings
    tap_tab(3)
    time.sleep(2)
    wait_text("settings", 15)
    screenshot("07_settings.png")

    talkback_check()

    # 6. 200% text scale (English)
    adb("shell", "settings", "put", "system", "font_scale", "2.0")
    time.sleep(1)
    adb("shell", "am", "force-stop", PKG)
    time.sleep(2)
    adb("shell", "am", "start", "-n", MAIN_ACTIVITY)
    time.sleep(6)
    wait_text("add", 20)
    screenshot("11_large_text_today.png")
    tap_tab(2)
    time.sleep(2)
    screenshot("12_large_text_growth.png")

    # 7. RTL via Arabic language (last; no switch back needed)
    adb("shell", "settings", "put", "system", "font_scale", "1.0")
    time.sleep(1)
    tap_tab(3)
    time.sleep(2)
    tap_text("العربية")
    time.sleep(5)
    screenshot("08_rtl_settings.png")
    tap_tab(0)
    time.sleep(2)
    screenshot("09_rtl_today.png")
    tap_tab(2)
    time.sleep(2)
    screenshot("10_rtl_growth.png")

    log("=== journey complete ===")


if __name__ == "__main__":
    main()
