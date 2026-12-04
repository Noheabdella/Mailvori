"""Fail closed on unexpected permissions in aapt2 dump permissions output."""
import re
import sys
from pathlib import Path

PACKAGE = "com.mailvori.android"
# AndroidX Core adds this signature-level permission to the merged manifest.
ALLOWED = {PACKAGE + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}

def validate(output):
    package_seen = False
    for line in output.splitlines():
        line = line.strip()
        if not line:
            continue
        if line == "package: " + PACKAGE:
            if package_seen:
                raise ValueError("duplicate package")
            package_seen = True
            continue
        match = re.fullmatch(r"(uses-permission(?:-sdk-23)?|permission): name='([^']+)'(?:\s+.*)?", line)
        if not match or match.group(2) not in ALLOWED:
            raise ValueError("unexpected permission output: " + line)
    if not package_seen:
        raise ValueError("missing expected package")

if __name__ == "__main__":
    validate(Path(sys.argv[1]).read_text(encoding="utf-8"))
