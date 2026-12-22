#!/usr/bin/env python3
"""Guards the Assistant App Actions wiring.

Checks that res/xml/shortcuts.xml declares OPEN_APP_FEATURE targeting MainActivity, that the
manifest registers it, and that the parameter key is the constant the app reads -- a mismatch
there fails silently at runtime (Assistant simply opens nothing), so it is pinned here.
"""
import pathlib
import sys
import xml.etree.ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
root = pathlib.Path(__file__).resolve().parent.parent
errors = []

xml_path = root / "app/src/main/res/xml/shortcuts.xml"
keys = []
if not xml_path.exists():
    errors.append("missing app/src/main/res/xml/shortcuts.xml")
else:
    capabilities = ET.parse(xml_path).getroot().findall("capability")
    names = [c.get(ANDROID + "name") for c in capabilities]
    if "actions.intent.OPEN_APP_FEATURE" not in names:
        errors.append(f"shortcuts.xml has no OPEN_APP_FEATURE capability (found {names})")
    for cap in capabilities:
        if cap.get(ANDROID + "name") != "actions.intent.OPEN_APP_FEATURE":
            continue
        intent = cap.find("intent")
        if intent is None:
            errors.append("OPEN_APP_FEATURE has no <intent>")
            continue
        if intent.get(ANDROID + "targetPackage") != "com.bloo.bluelink":
            errors.append(f"targetPackage is {intent.get(ANDROID + 'targetPackage')}, expected com.bloo.bluelink")
        target_class = intent.get(ANDROID + "targetClass") or ""
        if not target_class.endswith(".MainActivity"):
            errors.append(f"targetClass is {target_class}, expected ...MainActivity")
        keys = [p.get(ANDROID + "key") for p in intent.findall("parameter")]

manifest = (root / "app/src/main/AndroidManifest.xml").read_text()
if "@xml/shortcuts" not in manifest:
    errors.append("the manifest does not register @xml/shortcuts on MainActivity")

links = (root / "app/src/main/java/com/bloo/bluelink/ui/DeepLinks.kt").read_text()
if 'const val APP_ACTION_FEATURE = "feature"' not in links:
    errors.append("DeepLinks.kt has no APP_ACTION_FEATURE constant")
for key in keys:
    if f'"{key}"' not in links:
        errors.append(f"shortcuts.xml parameter key {key!r} is not read by DeepLinks.kt/MainActivity")

if errors:
    for error in errors:
        print(f"app-actions: FAIL: {error}", file=sys.stderr)
    sys.exit(1)
print(f"app-actions: OK (OPEN_APP_FEATURE -> MainActivity, keys {keys})")
