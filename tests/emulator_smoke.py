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
        self.live_route = False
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

    def screenshot(self, name):
        # Demo-only screenshots. Never capture the live account screen.
        destination = Path("build/ui-evidence")
        destination.mkdir(parents=True, exist_ok=True)
        png = subprocess.run(["adb", "-s", self.serial, "exec-out", "screencap", "-p"],
                             check=True, capture_output=True, timeout=15).stdout
        if not png.startswith(b"\x89PNG"):
            raise AssertionError("Emulator did not return a PNG")
        (destination / (name + ".png")).write_bytes(png)

    def enter(self, label, value):
        self.tap(label)
        self.adb("shell", "input", "text", value)
        self.adb("shell", "input", "keyevent", "KEYCODE_BACK")

    def folder(self, name):
        self.tap("Menu", True)
        # Small devices may need to scroll the drawer.
        name = "Open " + name + " folder"
        try:
            x, y = self.find(name, seconds=4)
        except AssertionError:
            self.adb("shell", "input", "swipe", "150", "650", "150", "240", "400")
            x, y = self.find(name, seconds=15)
        self.adb("shell", "input", "tap", str(x), str(y))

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
        self.screenshot("00-carbon-default-dark")
        self.tap("Menu", True)
        try:
            x, y = self.find("Settings", True, seconds=3)
        except AssertionError:
            for _ in range(4):
                self.adb("shell", "input", "swipe", "150", "550", "150", "180", "400")
            x, y = self.find("Settings", True)
        self.adb("shell", "input", "tap", str(x), str(y))
        self.expect("Appearance", True)
        self.tap("System", True)
        self.tap("Done", True)
        self.screenshot("01-inbox-light")
        print("PASS clean installation and unified demo inbox", flush=True)

        self.tap("Menu", True)
        self.expect("Add account")
        self.expect("Drafts")
        self.expect("Sent")
        self.screenshot("02-mailbox-drawer")
        self.adb("shell", "input", "keyevent", "KEYCODE_BACK")
        self.expect("Interview invitation")
        self.tap("Select Interview invitation", True)
        self.expect("1 selected", True)
        self.tap("Clear selection", True)
        self.tap("Open message: Interview invitation", True)
        self.expect("Reply", True)
        self.expect("Forward", True)
        self.expect("We would like to schedule an interview with you.")
        self.expect("Archive", True)
        self.expect("Move to trash", True)
        self.tap("Star", True)
        self.expect("Unstar", True)
        self.screenshot("03-reader")
        self.tap("Reply", True)
        self.expect("New message", True)
        self.expect("Re: Interview invitation")
        self.expect("Send", True)
        self.expect("sarah.mitchell@example.invalid")
        self.screenshot("04-composer")
        self.tap("Cc/Bcc", True)
        self.expect("Cc address", True)
        self.expect("Bcc address", True)
        self.screenshot("06-composer-copies")
        self.tap("Cc/Bcc", True)
        self.tap("Save draft", True)
        self.expect("Inbox", True)
        self.folder("Drafts")
        self.expect("Re: Interview invitation")
        self.tap("Re: Interview invitation")
        self.expect("New message", True)
        self.tap("Send", True)
        self.expect("Send demo message?", True)
        self.tap("Send demo", True)
        self.expect("Sent", True)
        self.expect("Re: Interview invitation")
        self.tap("Re: Interview invitation")
        self.expect("Demo only — no email was transmitted.")
        self.tap("Back", True)
        print("PASS reader, reply, draft retention and explicitly simulated send", flush=True)

        self.folder("Inbox")
        self.tap("Open message: Interview invitation", True)
        self.tap("Archive", True)
        self.expect("Inbox", True)
        self.folder("Archive")
        self.tap("Open message: Interview invitation", True)
        self.expect("Restore to Inbox", True)
        self.tap("Restore to Inbox", True)
        self.folder("Inbox")
        self.tap("Open message: Interview invitation", True)
        self.tap("Move to trash", True)
        self.expect("Move to Trash?", True)
        self.tap("Move to Trash", True)
        self.folder("Trash")
        self.tap("Open message: Interview invitation", True)
        self.tap("Restore to Inbox", True)
        self.folder("Inbox")
        self.expect("Interview invitation")
        print("PASS archive, trash confirmation and restore", flush=True)

        self.tap("All accounts", True)
        self.expect("View accounts", True)
        self.expect("alex@example.com")
        self.expect("work@example.org")
        self.tap("Include work@example.org", True)
        self.tap("Include hello@example.net", True)
        self.tap("Apply", True)
        self.expect("1 account", True)
        self.tap("Open message: Interview invitation", True)
        self.expect("Unstar", True)
        pid = self.adb("shell", "pidof", PACKAGE).strip()
        if not pid:
            raise AssertionError("App process missing before configuration change")
        self.set_night(True)
        self.expect("Interview invitation", True)
        self.expect("Unstar", True)
        self.tap("Reply", True)
        self.expect("Re: Interview invitation")
        self.set_night(False)
        self.expect("New message", True)
        self.expect("Re: Interview invitation")
        self.tap("Back", True)
        self.expect("Inbox", True)
        self.expect("1 account", True)
        if self.adb("shell", "pidof", PACKAGE).strip() != pid:
            raise AssertionError("App process unexpectedly restarted during configuration changes")
        print("PASS account selection, reader/star and reply draft survive UI mode changes", flush=True)

        # Sample accounts deliberately share provider message ID "1".
        self.tap("1 account", True)
        self.tap("Include alex@example.com", True)
        self.tap("Include work@example.org", True)
        self.tap("Apply", True)
        self.tap("Open message: New sign-in detected", True)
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
        self.tap("Open message: Interview invitation", True)
        self.expect("Unstar", True)
        self.tap("Back", True)
        print("PASS account-scoped star isolation for duplicate provider IDs", flush=True)

        self.set_night(True)
        self.expect("Inbox", True)
        self.screenshot("05-inbox-dark")
        self.set_night(False)
        self.tap("Menu", True)
        self.live_route = True
        self.tap("Add account", True)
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
        print("PASS live account route and nonsecret form survive recreation", flush=True)
        print("NOT RUN: real network mail, encrypted storage, process-death recovery, "
              "attachments, provider folder mutations, accessibility audit, physical-device visual acceptance.", flush=True)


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
    smoke = Smoke(args.serial)
    try:
        smoke.run(args.apk)
    except Exception:
        if not smoke.live_route:
            try:
                smoke.screenshot("failure")
                smoke.adb("shell", "uiautomator", "dump", DUMP, timeout=12)
                xml = smoke.adb("shell", "cat", DUMP, timeout=10)
                # Only synthetic/demo data is present before entering the live route.
                for node in ET.fromstring(xml).iter("node"):
                    if node.get("package") == PACKAGE:
                        print("DEMO NODE", node.get("text"), node.get("content-desc"), node.get("bounds"), flush=True)
            except Exception as diagnostic:
                print("Demo diagnostic unavailable:", diagnostic, flush=True)
        raise


if __name__ == "__main__":
    main()

