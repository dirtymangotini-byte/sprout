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
PKG_RELEASE = "com.dirtymangotini.babybook"
MAIN_ACTIVITY_RELEASE = f"{PKG_RELEASE}/.MainActivity"
UI_XML = "/sdcard/sprout-ui.xml"
SHOTS_DIR = os.environ.get("SPROUT_SHOTS_DIR") or "out/screenshots"
ADB = os.environ.get("ADB") or shutil.which("adb") or "adb"
RTL = False


def log(msg):
    print(msg, flush=True)


def adb(*args, timeout=40):
    result = subprocess.run([ADB, *args], capture_output=True, text=True, timeout=timeout)
    return (result.stdout or "") + (result.stderr or "")


def dump_ui(attempts=3):
    local = "/tmp/sprout-ui.xml"
    for attempt in range(attempts):
        try:
            adb("shell", "rm", "-f", UI_XML)
            if os.path.exists(local):
                os.remove(local)
            out = adb("shell", "uiautomator", "dump", UI_XML, timeout=25)
            log(f"dump_ui attempt {attempt+1}: uiautomator -> {out.strip()[:200]}")
            time.sleep(1)
            subprocess.run([ADB, "pull", UI_XML, local], capture_output=True, text=True, timeout=25)
            if os.path.exists(local) and os.path.getsize(local) > 0:
                with open(local, "r", encoding="utf-8", errors="replace") as handle:
                    xml = handle.read()
                idx = xml.find("<?xml")
                if idx >= 0:
                    xml = xml[idx:]
                if "<hierarchy" in xml:
                    log(f"dump_ui attempt {attempt+1}: pull parsed {len(xml)} bytes")
                    return ET.fromstring(xml)
            log(f"dump_ui attempt {attempt+1}: no fresh dump")
        except Exception as exc:
            log(f"dump_ui error: {exc}")
        time.sleep(2)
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


def clickable_containing(cx, cy):
    root = dump_ui()
    if root is None:
        return None
    candidates = []
    for n in root.iter("node"):
        if n.get("clickable") != "true":
            continue
        b = bounds(n)
        if not b:
            continue
        x1, y1, x2, y2 = b
        if x1 <= cx <= x2 and y1 <= cy <= y2:
            candidates.append((n, (x2 - x1) * (y2 - y1)))
    if not candidates:
        return None
    candidates.sort(key=lambda c: c[1])
    return candidates[0][0]


def tap_clickable_for_desc(label, contains=True, index=0):
    root = dump_ui()
    ns = find_nodes(root, desc=label, contains=contains)
    if not ns:
        log(f"tap_clickable_for_desc: content-desc not found '{label}'")
        return False
    node = ns[index]
    c = center(node)
    if not c:
        log(f"tap_clickable_for_desc: no center '{label}'")
        return False
    target = clickable_containing(c[0], c[1])
    if target is None:
        tap_node(node)
        return True
    tap_node(target)
    return True


def tap_clickable_for_text(label, contains=True, index=0):
    root = dump_ui()
    ns = find_nodes(root, text=label, contains=contains)
    if not ns:
        log(f"tap_clickable_for_text: text not found '{label}'")
        return False
    node = ns[index]
    c = center(node)
    if not c:
        log(f"tap_clickable_for_text: no center '{label}'")
        return False
    target = clickable_containing(c[0], c[1])
    if target is None:
        # fall back to tapping the text node itself
        tap_node(node)
        return True
    tap_node(target)
    return True


def tap_clickable_below(label, contains=True, index=0):
    root = dump_ui()
    ns = find_nodes(root, text=label, contains=contains)
    if not ns:
        log(f"tap_clickable_below: text not found '{label}'")
        return False
    node = ns[index]
    lb = bounds(node)
    if not lb:
        return False
    label_bottom = lb[3]
    label_cx = (lb[0] + lb[2]) // 2
    candidates = []
    if root is None:
        return False
    for n in root.iter("node"):
        if n.get("clickable") != "true":
            continue
        b = bounds(n)
        if not b:
            continue
        x1, y1, x2, y2 = b
        if y1 < label_bottom - 5:
            continue
        if not (x1 - 20 <= label_cx <= x2 + 20):
            continue
        candidates.append((n, y1 - label_bottom))
    if not candidates:
        log(f"tap_clickable_below: no clickable below '{label}'")
        return False
    candidates.sort(key=lambda c: c[1])
    tap_node(candidates[0][0])
    return True


def tap_clickable_scrolling(label, contains=True, attempts=4, by_desc=False):
    for _ in range(attempts):
        found = tap_clickable_for_desc(label, contains=contains) if by_desc else tap_clickable_for_text(label, contains=contains)
        if found:
            return True
        w, h = screen_size()
        adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.72)), str(w // 2), str(int(h * 0.32)), "400")
        time.sleep(1.5)
    return False


def wait_text(label, timeout=15, contains=True):
    deadline = time.time() + timeout
    while time.time() < deadline:
        root = dump_ui()
        if root is not None and find_nodes(root, text=label, contains=contains):
            return root
        time.sleep(1)
    log(f"wait_text: timeout '{label}'")
    return None


def save_ui(name):
    try:
        root = dump_ui()
        if root is not None:
            os.makedirs(SHOTS_DIR, exist_ok=True)
            with open(os.path.join(SHOTS_DIR, name + ".xml"), "w") as handle:
                handle.write(ET.tostring(root, encoding="unicode"))
            log(f"ui dump saved: {name}.xml")
    except Exception as exc:
        log(f"save_ui failed: {name}: {exc}")



def find_later_node(root):
    if root is None:
        return None
    for label in ("Later", "لاحقًا"):
        ns = find_nodes(root, text=label, contains=False)
        if ns:
            return ns[0]
    return None


def dismiss_update_dialog(shot=None, timeout=5):
    """Dismiss the start-up update prompt if it is shown. Return True when it was shown."""
    deadline = time.time() + timeout
    root = None
    while time.time() < deadline:
        candidate = dump_ui()
        if find_later_node(candidate) is not None:
            root = candidate
            break
        time.sleep(1)
    if root is None:
        log("update dialog: not shown")
        return False
    if shot:
        time.sleep(1)
        screenshot(shot)
        save_ui(shot.replace(".png", ""))
        root = dump_ui() or root
    node = find_later_node(root)
    if node is not None:
        c = center(node)
        target = clickable_containing(c[0], c[1]) if c else None
        tap_node(target or node)
    time.sleep(1.5)
    log("update dialog: dismissed with Later")
    return True


def tap_clickable_containing_text(label, contains=False, index=0):
    root = dump_ui()
    ns = find_nodes(root, text=label, contains=contains)
    if not ns:
        log(f"tap_clickable_containing_text: not found '{label}'")
        return False
    node = ns[index]
    c = center(node)
    if not c:
        return False
    target = clickable_containing(c[0], c[1])
    return tap_node(target or node)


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
    global RTL
    if RTL:
        labels = ["اليوم", "الدفتر الأحمر", "النمو", "الإعدادات"]
    else:
        labels = ["today", "red book", "growth", "settings"]
    label = labels[i]
    w, h = screen_size()
    root = dump_ui()
    target_c = None
    if root is not None:
        for n in root.iter("node"):
            t = (n.get("text") or "").strip()
            if t.lower() != label.lower():
                continue
            c = center(n)
            if c is None or c[1] < int(h * 0.8):
                continue
            target_c = c
            break
    if target_c is not None:
        clickable = clickable_containing(target_c[0], target_c[1])
        if clickable is not None:
            log(f"tap_tab({i}) rtl={RTL}: tapping clickable for '{label}'")
            tap_node(clickable)
        else:
            log(f"tap_tab({i}) rtl={RTL}: no clickable, tapping coords {target_c}")
            adb("shell", "input", "tap", str(target_c[0]), str(target_c[1]))
    else:
        ii = (3 - i) if RTL else i
        x = w * (2 * ii + 1) // 8
        y = h - 120
        log(f"tap_tab({i}) fallback coords x={x} y={y}")
        adb("shell", "input", "tap", str(x), str(y))
    time.sleep(1)


def install_and_launch(apk):
    out = adb("install", "-r", "-g", apk, timeout=120)
    log(f"install output: {out.strip()}")
    adb("shell", "pm", "clear", PKG)
    time.sleep(5)
    adb("logcat", "-c")
    for _ in range(3):
        adb("shell", "input", "keyevent", "4")
        time.sleep(0.5)
    adb("shell", "input", "keyevent", "3")
    time.sleep(2)
    for attempt in range(3):
        log(f"launch attempt {attempt+1}")
        out = adb("shell", "am", "start", "-W", "-n", MAIN_ACTIVITY, timeout=30)
        log(f"am start -W output: {out.strip()}")
        time.sleep(8)
        cur = adb("shell", "dumpsys", "activity", "activities")
        if PKG in cur:
            break
        out = adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1", timeout=30)
        log(f"monkey output: {out.strip()}")
        time.sleep(8)
        cur = adb("shell", "dumpsys", "activity", "activities")
        if PKG in cur:
            break
    time.sleep(4)
    lc = adb("logcat", "-d", timeout=60)
    # write full logcat to file for artifact
    try:
        os.makedirs(SHOTS_DIR, exist_ok=True)
        with open(os.path.join(SHOTS_DIR, "_logcat_full.txt"), "w") as handle:
            handle.write(lc)
    except Exception as exc:
        log(f"write logcat failed: {exc}")
    keywords = ("babybook", "AndroidRuntime", "FATAL", "Exception", "Error", "UnsatisfiedLink",
                "Caused by", "sqlcipher", "SQLite", "Room", "keystore", "KeyStore")
    relevant = [ln for ln in lc.splitlines() if any(k.lower() in ln.lower() for k in keywords)]
    filtered = "\n".join(relevant[-200:])
    log("filtered logcat:\n" + filtered)
    try:
        with open(os.path.join(SHOTS_DIR, "_logcat_filtered.txt"), "w") as handle:
            handle.write(filtered)
    except Exception as exc:
        log(f"write filtered failed: {exc}")
    cur = adb("shell", "dumpsys", "activity", "activities")
    try:
        with open(os.path.join(SHOTS_DIR, "_dumpsys.txt"), "w") as handle:
            handle.write(cur)
    except Exception as exc:
        log(f"write dumpsys failed: {exc}")
    if PKG not in cur:
        log("APP NOT IN FOREGROUND after launch")
        return False
    log("app appears in foreground activity list")
    return True


def relaunch():
    adb("shell", "input", "keyevent", "3")
    time.sleep(1)
    adb("shell", "am", "force-stop", PKG)
    time.sleep(2)
    for attempt in range(3):
        log(f"relaunch attempt {attempt+1}")
        out = adb("shell", "am", "start", "-W", "-n", MAIN_ACTIVITY, timeout=30)
        log(f"am start -W output: {out.strip()}")
        time.sleep(8)
        cur = adb("shell", "dumpsys", "activity", "activities")
        if PKG in cur:
            log("relaunch: app in foreground")
            return True
        out = adb("shell", "monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1", timeout=30)
        log(f"monkey output: {out.strip()}")
        time.sleep(8)
        cur = adb("shell", "dumpsys", "activity", "activities")
        if PKG in cur:
            log("relaunch: app in foreground after monkey")
            return True
    log("relaunch: FAILED to bring app to foreground")
    return False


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
    if not install_and_launch(apk):
        log("aborting journey: app did not launch")
        sys.exit(1)
    wait_text("date of birth", 25)
    screenshot("01_onboarding.png")
    save_ui("ui_01_onboarding")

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
    # dismiss the on-screen keyboard so taps land on the form, not the keys
    adb("shell", "input", "keyevent", "4")
    time.sleep(1)

    # select sex: male (enables growth charts)
    tap_clickable_for_text("male")
    time.sleep(0.5)

    # date of birth: tap the clickable field button (second 'not set' value;
    # the first 'not set' is the sex 'not specified' chip)
    tap_clickable_for_text("not set", contains=False, index=1)
    time.sleep(2)
    save_ui("ui_dob_open")
    # select day 15
    tap_text("15")
    time.sleep(1)
    save_ui("ui_dob_after15")
    tap_text("save")
    time.sleep(1)
    save_ui("ui_dob_after_save")

    # region: tap the clickable chip containing the label
    tap_clickable_for_text("england (uk)")
    time.sleep(0.5)

    # scroll down to reveal submit button
    w, h = screen_size()
    adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.75)), str(w // 2), str(int(h * 0.25)), "400")
    time.sleep(1)
    adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.75)), str(w // 2), str(int(h * 0.25)), "400")
    time.sleep(1)
    # submit
    tap_text("add child")
    time.sleep(5)
    save_ui("ui_01b_after_submit")

    # 2. Today. On a preview build with an older build number the start-up update
    # prompt is offered straight away. Take its screenshot and dismiss it with Later.
    dismiss_update_dialog(timeout=14)
    wait_text("today", 20)
    sleep_seconds = 2
    time.sleep(sleep_seconds)
    screenshot("02_today.png")
    save_ui("ui_02_today")

    # quick log screen (opens from the Today Add button)
    if not tap_clickable_scrolling("add", by_desc=True):
        log("aborting: Today Add button not found")
        sys.exit(1)
    if not wait_text("add to today", 15):
        log("aborting: Quick log screen did not open")
        sys.exit(1)
    time.sleep(1)
    screenshot("03_today_quick_log.png")
    save_ui("ui_03_quick_log")
    tap_clickable_for_text("go back")
    time.sleep(2)

    # 3. Red book
    tap_tab(1)
    time.sleep(2)
    wait_text("immunisations", 15)
    screenshot("04_redbook.png")
    save_ui("ui_04_redbook")

    # record screens
    for label, slug in [("immunisations", "immunisations"),
                        ("screening and checks", "screening"),
                        ("reviews", "reviews"),
                        ("milestones", "milestones")]:
        if slug in ("reviews", "milestones"):
            w, h = screen_size()
            adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.7)), str(w // 2), str(int(h * 0.3)), "400")
            time.sleep(1)
        tap_clickable_for_text(label)
        time.sleep(3)
        wait_text("go back", 15)
        screenshot(f"05_records_{slug}.png")
        tap_clickable_for_text("go back")
        time.sleep(2)

    # 4. Growth
    tap_tab(2)
    time.sleep(2)
    save_ui("ui_after_tab2")
    wait_text("growth", 15)
    screenshot("06_growth.png")
    save_ui("ui_06_growth")

    # 5. Settings main page and one group page
    tap_tab(3)
    time.sleep(2)
    save_ui("ui_after_tab3")
    wait_text("settings", 15)
    screenshot("07_settings.png")
    save_ui("ui_07_settings")
    tap_clickable_for_text("language")
    wait_text("Español", 15)
    time.sleep(1)
    screenshot("13_settings_language.png")
    save_ui("ui_13_settings_language")
    tap_clickable_for_text("go back")
    time.sleep(2)

    # Carer sharing: open Share and backup, then the pairing screen, show a code, then cancel.
    if tap_clickable_for_text("share and backup"):
        time.sleep(1)
        if wait_text("share and backup", 10):
            tap_clickable_for_text("share and backup")
            time.sleep(1)
            wait_text("share and backup", 10)
            time.sleep(1)
            if tap_clickable_scrolling("pair with another phone"):
                time.sleep(1)
                if tap_clickable_scrolling("show a code"):
                    if wait_text("waiting for the other phone", 12):
                        time.sleep(1)
                        screenshot("08_carer_sharing.png")
                        save_ui("ui_08_carer_sharing")
                        tap_clickable_scrolling("cancel pairing")
                    else:
                        log("carer sharing host did not reach the waiting state")
                        save_ui("ui_08_carer_sharing_state")
        time.sleep(1)
    # Return to the settings home page without depending on scroll position.
    for _ in range(5):
        root = dump_ui()
        if root is not None and find_nodes(root, text="updates", contains=False):
            break
        adb("shell", "input", "keyevent", "4")
        time.sleep(1)
    time.sleep(1)

    # Updates page: the manual check button, then in-app download and installer
    tap_clickable_scrolling("updates")
    wait_text("check for updates", 15)
    time.sleep(1)
    screenshot("22_settings_updates.png")
    save_ui("ui_22_settings_updates")
    adb("shell", "appops", "set", PKG, "REQUEST_INSTALL_PACKAGES", "allow")
    root = dump_ui()
    check_nodes = find_nodes(root, text="check for updates", contains=False)
    log(f"check for updates nodes: {len(check_nodes)}")
    if check_nodes:
        c = center(check_nodes[-1])
        target = clickable_containing(c[0], c[1]) if c else None
        tap_node(target or check_nodes[-1])
    time.sleep(2)
    if wait_text("download and install", 20, contains=True):
        save_ui("ui_25_update_prompt")
        tap_clickable_containing_text("download and install", contains=True)
        if wait_text("install update", 150, contains=False):
            time.sleep(1)
            save_ui("ui_25_update_downloaded")
            tap_clickable_containing_text("install update", contains=False)
            time.sleep(5)
            save_ui("ui_26_update_installer")
            # Tap Install in the Android installer, if the button is shown.
            root = dump_ui()
            install_nodes = find_nodes(root, text="install", contains=False) if root is not None else []
            log(f"installer nodes named install: {len(install_nodes)}")
            if install_nodes:
                c = center(install_nodes[-1])
                target = clickable_containing(c[0], c[1]) if c else None
                tap_node(target or install_nodes[-1])
                time.sleep(6)
                root = dump_ui()
                anyway = find_nodes(root, text="install anyway", contains=True) if root is not None else []
                if anyway:
                    c = center(anyway[0])
                    target = clickable_containing(c[0], c[1]) if c else None
                    tap_node(target or anyway[0])
                    time.sleep(8)
            installed_path = adb("shell", "pm", "path", "com.dirtymangotini.babybook").strip()
            log(f"UPDATE INSTALL RESULT package path: {installed_path}")
            try:
                with open(os.path.join(SHOTS_DIR, "_update_install_result.txt"), "w") as handle:
                    handle.write(installed_path + "\n")
            except Exception as exc:
                log(f"write update result failed: {exc}")
            save_ui("ui_after_update_install")
        else:
            log("update download did not reach Install update in time")
    else:
        log("update prompt with Download and install was not shown")

    talkback_check()

    # 6. 200% text scale (English)
    adb("shell", "settings", "put", "system", "font_scale", "2.0")
    time.sleep(1)
    if not relaunch():
        log("aborting: relaunch failed at 2x scale")
        sys.exit(1)
    time.sleep(4)
    dismiss_update_dialog(timeout=8)
    wait_text("today", 15)
    time.sleep(1)
    save_ui("ui_11_large_text_today")
    if not tap_clickable_scrolling("add", by_desc=True):
        log("aborting: large text Today Add button not found")
        sys.exit(1)
    if not wait_text("add to today", 15):
        log("aborting: large text Quick log screen did not open")
        sys.exit(1)
    time.sleep(1)
    save_ui("ui_17_large_text_quick_log")
    tap_clickable_for_text("go back")
    time.sleep(2)
    tap_tab(1)
    time.sleep(2)
    save_ui("ui_18_large_text_redbook")
    tap_tab(2)
    time.sleep(3)
    save_ui("ui_12_large_text_growth")
    tap_tab(3)
    time.sleep(2)
    wait_text("settings", 15)
    save_ui("ui_19_large_text_settings")
    tap_clickable_scrolling("language")
    wait_text("Español", 15)
    time.sleep(1)
    save_ui("ui_20_large_text_settings_language")
    tap_clickable_for_text("go back")
    time.sleep(2)

    # 7. RTL via in-app Arabic language switch
    adb("shell", "settings", "put", "system", "font_scale", "1.0")
    time.sleep(1)
    if not relaunch():
        log("aborting: relaunch failed before RTL")
        sys.exit(1)
    time.sleep(4)
    dismiss_update_dialog(timeout=8)
    # ensure we are on settings, then open the language group page
    tap_tab(3)
    time.sleep(2)
    wait_text("settings", 15)
    save_ui("ui_rtl_settings_before_switch")
    tap_clickable_for_text("language")
    wait_text("Español", 15)
    time.sleep(1)
    ok = tap_clickable_scrolling("العربية")
    log(f"tap Arabic result: {ok}")
    time.sleep(10)
    global RTL
    RTL = True
    if not relaunch():
        time.sleep(4)
    time.sleep(4)
    dismiss_update_dialog(timeout=8)
    wait_text("اليوم", 15)
    time.sleep(1)

    # Arabic Today
    save_ui("ui_rtl_today")
    if not tap_clickable_scrolling("إضافة", by_desc=True):
        log("aborting: RTL Today Add button not found")
        sys.exit(1)
    if not wait_text("إضافة إلى اليوم", 15):
        log("aborting: RTL Quick log screen did not open")
        sys.exit(1)
    time.sleep(1)
    save_ui("ui_14_rtl_quick_log")
    tap_clickable_for_text("رجوع")
    time.sleep(2)
    # Arabic Red book
    tap_tab(1)
    time.sleep(2)
    save_ui("ui_15_rtl_redbook")
    # Arabic Growth
    tap_tab(2)
    time.sleep(2)
    save_ui("ui_rtl_growth")
    # Arabic Settings main page and language page
    tap_tab(3)
    time.sleep(2)
    save_ui("ui_rtl_settings")
    tap_clickable_for_text("اللغة")
    wait_text("العربية", 15)
    time.sleep(1)
    save_ui("ui_16_rtl_settings_language")

    # 8. Release APK smoke check: install the shrunk release build and open onboarding.
    release_apk = sys.argv[2] if len(sys.argv) > 2 else None
    if release_apk:
        log("=== release smoke ===")
        adb("shell", "settings", "put", "system", "font_scale", "1.0")
        out = adb("install", "-r", "-g", release_apk, timeout=120)
        log(f"release install output: {out.strip()}")
        adb("shell", "pm", "clear", PKG_RELEASE)
        time.sleep(3)
        adb("logcat", "-c")
        out = adb("shell", "am", "start", "-W", "-n", MAIN_ACTIVITY_RELEASE, timeout=30)
        log(f"release start output: {out.strip()}")
        time.sleep(6)
        cur = adb("shell", "dumpsys", "activity", "activities")
        if PKG_RELEASE not in cur:
            log("release smoke failed: app not in foreground")
            sys.exit(1)
        if not wait_text("calm place", 25):
            log("release smoke failed: onboarding title not found")
            sys.exit(1)
        lc = adb("logcat", "-d", timeout=60)
        relevant = [
            ln for ln in lc.splitlines()
            if any(k.lower() in ln.lower() for k in ("AndroidRuntime", "FATAL", "babybook", "SQLite", "Room"))
        ]
        try:
            with open(os.path.join(SHOTS_DIR, "_release_logcat.txt"), "w") as handle:
                handle.write("\n".join(relevant[-200:]))
        except Exception as exc:
            log(f"write release logcat failed: {exc}")
        log("release smoke ok: onboarding visible")
        adb("shell", "am", "force-stop", PKG_RELEASE)

    log("=== journey complete ===")

if __name__ == "__main__":
    main()
