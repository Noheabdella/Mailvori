#!/usr/bin/env python3
"""Execute prototype user journeys on a disposable Android emulator only.

No real accounts or network mail are used. This deliberately clears ONLY
Mailvori's data on the explicitly selected emulator, after verifying it is
an emulator. Missing UI, boot failure or command failure fails the test.
"""
import argparse
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.mailvori.android"
COMPONENT = PACKAGE + "/.MainActivity"
DUMP = "/data/local/tmp/mailvori-smoke.xml"
BOUNDS = re.compile(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]")


def locate(xml, label, exact=False):
    matches = []
    for node in ET.fromstring(xml).iter("node"):
        if node.get("package") != PACKAGE:
            continue
        values = [node.get("text", ""), node.get("content-desc", "")]
        if not any(v == label if exact else label in v for v in values):
            continue
        match = BOUNDS.fullmatch(node.get("bounds", ""))
        if not match:
            continue
        x1, y1, x2, y2 = map(int, match.groups())
        if x2 > x1 and y2 > y1:
            matches.append(((x2 - x1) * (y2 - y1), (x1 + x2) // 2, (y1 + y2) // 2))
    if not matches:
        return None
    _, x, y = min(matches)
    return x, y


def self_test():
    fixture = ('<hierarchy><node package="com.mailvori.android" '
               'text="Inbox" bounds="[10,20][30,40]"/>'
               '<node package="other.app" text="Inbox" bounds="[0,0][2,2]"/>'
               '</hierarchy>')
    if locate(fixture, "Inbox", True) != (20, 30):
        raise AssertionError("UI selector did not identify the app node")
    if locate(fixture, "missing") is not None:
        raise AssertionError("Missing node was incorrectly found")
    print("PASS selector positive/negative self-test", flush=True)


class Smoke:
    def __init__(self, serial):
        if not re.fullmatch(r"emulator-\d+", serial):
            raise ValueError("Only an explicitly selected emulator is allowed")
        self.serial = serial
        if self.adb("shell", "getprop", "ro.kernel.qemu").strip() != "1":
            if self.adb("shell", "getprop", "ro.boot.qemu").strip() != "1":
                raise RuntimeError("Selected target is not an Android emulator")

    def adb(self, *args, timeout=45):
        proc = subprocess.run(["adb", "-s", self.serial, *args],
                              check=True, capture_output=True,
                              text=True, timeout=timeout)
        return proc.stdout

    def find(self, label, exact=False, seconds=35):
        deadline = time.monotonic() + seconds
        while time.monotonic() < deadline:
            try:
                self.adb("shell", "uiautomator", "dump", DUMP, timeout=12)
                point = locate(self.adb("shell", "cat", DUMP, timeout=10), label, exact)
                if point is not None:
                    return point
            except (subprocess.CalledProcessError, subprocess.TimeoutExpired, ET.ParseError):
                pass
            time.sleep(1)
        raise AssertionError("Expected visible Mailvori UI: " + label)

    def tap(self, label, exact=False):
        x, y = self.find(label, exact)
        self.adb("shell", "input", "tap", str(x), str(y))

    def expect(self, label, exact=False):
        self.find(label, exact)

    def set_night(self, enabled):
        # Configuration change with unchanged screen dimensions. The app has
        # no uiMode configChanges override, so this exercises recreation.
        self.adb("shell", "cmd", "uimode", "night", "yes" if enabled else "no")
        expected = "night" if enabled else "notnight"
        deadline = time.monotonic() + 30
        while time.monotonic() < deadline:
            config = self.adb("shell", "am", "get-config")
            if re.search(r"(?:^|-)" + expected + r"(?:-|\s|$)", config, re.M):
                time.sleep(2)
                return
            time.sleep(1)
        raise AssertionError("Android did not report expected UI mode: " + expected)

    def run(self, apk):
        output = self.adb("install", "-r", str(apk.resolve()), timeout=120)
        if "Success" not in output:
            raise RuntimeError("APK installation did not report success")
        if "Success" not in self.adb("shell", "pm", "clear", PACKAGE):
            raise RuntimeError("Could not clear disposable prototype app state")
        self.set_night(False)
        self.adb("shell", "am", "start", "-W", "-n", COMPONENT)
        self.expect("Inbox", True)
        self.expect("Interview invitation")
        print("PASS clean install, launch and seeded inbox", flush=True)

        self.tap("Interview invitation")
        self.expect("Reply (draft only)")
        self.expect("We would like to schedule an interview with you.")
        self.tap("Star", True)
        self.expect("Unstar", True)
        self.tap("Unstar", True)
        self.expect("Star", True)
        print("PASS reader and star/unstar", flush=True)

        self.tap("Reply (draft only)")
        self.expect("New message", True)
        self.expect("Re: Interview invitation")
        self.tap("Back", True)
        self.expect("Inbox", True)
        print("PASS reply draft and return to inbox", flush=True)

        self.tap("All accounts", True)
        self.expect("View accounts", True)
        self.expect("alex@example.com")
        self.expect("work@example.org")
        self.tap("Cancel", True)
        self.expect("Inbox", True)
        print("PASS account selector and cancel", flush=True)

        self.tap("Compose", True)
        self.expect("New message", True)
        self.tap("Back", True)
        self.expect("Inbox", True)
        print("PASS compose and back navigation", flush=True)
        # Test retained state with a non-default account selection and reader.
        self.tap("All accounts", True)
        self.tap("Include work@example.org", True)
        self.tap("Include hello@example.net", True)
        self.tap("Apply", True)
        self.expect("1 account", True)
        self.tap("Interview invitation")
        self.tap("Star", True)
        self.expect("Unstar", True)
        pid = self.adb("shell", "pidof", PACKAGE).strip()
        if not pid:
            raise AssertionError("App process missing before configuration change")
        self.set_night(True)
        self.expect("Interview invitation", True)
        self.expect("Unstar", True)
        self.tap("Reply (draft only)")
        self.expect("Re: Interview invitation")
        self.set_night(False)
        self.expect("New message", True)
        self.expect("Re: Interview invitation")
        self.tap("Back", True)
        self.expect("Inbox", True)
        self.expect("1 account", True)
        if self.adb("shell", "pidof", PACKAGE).strip() != pid:
            raise AssertionError("App process unexpectedly restarted during configuration changes")
        print("PASS account selection, reader/star and reply draft survive UI-mode changes", flush=True)
        # The seeded Gmail and work messages share provider ID "1".
        # Starred flags must stay separate when switching selected accounts.
        self.tap("1 account", True)
        self.tap("Include alex@example.com", True)
        self.tap("Include work@example.org", True)
        self.tap("Apply", True)
        self.expect("1 account", True)
        self.tap("New sign-in detected")
        self.expect("Star", True)
        self.tap("Star", True)
        self.expect("Unstar", True)
        self.tap("Unstar", True)
        self.expect("Star", True)
        self.tap("Back", True)
        self.tap("1 account", True)
        self.tap("Include work@example.org", True)
        self.tap("Include alex@example.com", True)
        self.tap("Apply", True)
        self.tap("Interview invitation")
        self.expect("Unstar", True)
        print("PASS account-scoped star isolation for duplicate provider IDs", flush=True)
        # Route and nonsecret account form must survive Activity recreation.
        self.tap("Back", True)
        self.tap("Live mail test", True)
        self.expect("Live mail experiment", True)
        self.tap("Email address")
        self.adb("shell", "input", "text", "fixture@example.invalid")
        self.adb("shell", "input", "keyevent", "KEYCODE_BACK")
        self.expect("fixture@example.invalid")
        self.set_night(True)
        self.expect("Live mail experiment", True)
        self.expect("fixture@example.invalid")
        self.set_night(False)
        self.expect("Live mail experiment", True)
        self.expect("fixture@example.invalid")
        if self.adb("shell", "pidof", PACKAGE).strip() != pid:
            raise AssertionError("Process restarted during live-session configuration change")
        print("PASS live session route and account form survive recreation", flush=True)
        print("NOT RUN: real provider auth/sync, sending, persistent drafts, "
              "offline recovery, encryption, attachments, accessibility audit; "
              "prototype features or separate test infrastructure required.", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial")
    parser.add_argument("--apk", type=Path)
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    self_test()
    if args.self_test:
        return
    if not args.serial or not args.apk or not args.apk.is_file():
        parser.error("--serial and an existing --apk are required")
    Smoke(args.serial).run(args.apk)


if __name__ == "__main__":
    main()
