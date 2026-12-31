#!/usr/bin/env python3
"""Checks that a test inside the app cannot do: phone restart, lock with the phone code, full erase.

Drives the debug app through adb on an emulator set to English. Exits non-zero on failure.
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

APP = "io.github.davidbouyssel.gratitude"
ALARM = f"{APP}.DAILY_REMINDER"


def adb(*args, check=True, timeout=120):
    result = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=timeout)
    if check and result.returncode != 0:
        raise SystemExit(f"adb {' '.join(args)} failed: {result.stdout}{result.stderr}")
    return result.stdout


def screen():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml", check=False)
    text = adb("shell", "cat", "/sdcard/ui.xml", check=False)
    try:
        return ET.fromstring(text[text.index("<?xml"):])
    except (ValueError, ET.ParseError):
        return ET.Element("empty")


def find(label):
    for node in screen().iter("node"):
        if label in (node.get("text"), node.get("content-desc")):
            left, top, right, bottom = map(int, re.findall(r"\d+", node.get("bounds")))
            if bottom > top:
                return (left + right) // 2, (top + bottom) // 2
    return None


def scroll_down():
    """Slowly, by a third of the screen, so that nothing is skipped whatever the screen size."""
    width, height = map(int, re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))[-1])
    x = str(width // 2)
    adb("shell", "input", "swipe", x, str(height * 2 // 3), x, str(height // 3), "800")


def tap(label, scroll=False, attempts=20):
    for _ in range(attempts):
        position = find(label)
        if position:
            adb("shell", "input", "tap", *map(str, position))
            time.sleep(1)
            return
        if scroll:
            scroll_down()
        time.sleep(1)
    texts = [n.get("text") for n in screen().iter("node") if n.get("text")]
    raise SystemExit(f"FAILED: '{label}' is not on screen. Found: {texts}")


def wait_until(description, condition, timeout=90, details=lambda: ""):
    end = time.time() + timeout
    while time.time() < end:
        if condition():
            print(f"OK: {description}")
            return
        time.sleep(2)
    raise SystemExit(f"FAILED: {description} {details()}")


def files():
    return adb("shell", "run-as", APP, "find", ".", "-type", "f", check=False)


def planned_alarms():
    # Only the pending list: dumpsys also keeps past alarms, in statistics and in a history of removed ones.
    pending = re.split(r"(?i)removal history|alarm stats", adb("shell", "dumpsys", "alarm"))[0]
    return [line.strip() for line in pending.splitlines() if ALARM in line and "tag=" in line]


def alarm_planned():
    return bool(planned_alarms())


def boot_finished():
    return adb("shell", "getprop", "sys.boot_completed", check=False).strip() == "1"


def start_app():
    adb("shell", "input", "keyevent", "82")
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")


QUESTION = "What are you grateful for today?"
PIN = "2468"


def type_pin():
    time.sleep(4)
    adb("shell", "input", "text", PIN)
    adb("shell", "input", "keyevent", "66")
    time.sleep(3)


def check_lock():
    """Uses the phone code: an emulator has no real fingerprint."""
    adb("shell", "locksettings", "set-pin", PIN)
    try:
        start_app()
        tap("Settings")
        tap("Lock the app", scroll=True)
        type_pin()
        adb("shell", "am", "force-stop", APP)
        start_app()
        time.sleep(4)
        if find(QUESTION):
            raise SystemExit("FAILED: the locked app shows the journal")
        print("OK: the locked app hides the journal")
        type_pin()
        wait_until("the phone code opens the app", lambda: find(QUESTION) is not None)
    finally:
        adb("shell", "locksettings", "clear", "--old", PIN, check=False)


def main():
    adb("install", "-r", "-g", "app/build/outputs/apk/debug/app-debug.apk")
    start_app()
    tap("Settings")
    tap("Daily reminder")
    wait_until("turning the reminder on plans an alarm", alarm_planned)
    wait_until("the encrypted journal and its key exist", lambda: "journal.db" in files() and "journal.db.key" in files())

    adb("reboot")
    time.sleep(10)
    adb("wait-for-device", timeout=300)
    wait_until("the phone has restarted", boot_finished, timeout=300)
    wait_until("the reminder is planned again after a restart, without opening the app", alarm_planned, timeout=180)

    check_lock()

    tap("Settings")
    tap("Erase everything", scroll=True)
    tap("I understand that nothing can be recovered", scroll=True)
    tap("Erase everything now", scroll=True)
    wait_until("erasing leaves no journal, key or settings", lambda: not re.search(r"journal|settings", files()))
    wait_until("erasing cancels the reminder", lambda: not alarm_planned(), details=planned_alarms)
    wait_until("the app has closed", lambda: not adb("shell", "pidof", APP, check=False).strip())

    start_app()
    wait_until("the app starts again, empty and unlocked", lambda: find(QUESTION) is not None)


if __name__ == "__main__":
    sys.exit(main())
