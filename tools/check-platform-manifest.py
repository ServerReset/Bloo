#!/usr/bin/env python3
"""Pin the platform declarations Bloo tablet / foldable / ChromeOS scaling relies on.

These are manifest and theme facts, invisible to the Kotlin compiler and to every
unit test, and each one fails silently in a different way if it regresses:

  - android:enableOnBackInvokedCallback="true": predictive back. The default for
    this attribute changed across Android 14/15/16 targetSdk rules; explicit is
    the only stable spelling, and without it the BackHandlers (onboarding,
    search, expanded map) lose the system predictive dispatch.
  - android.hardware.touchscreen required="false": without it Play filters Bloo
    out on keyboard-only Chromebooks/desktop devices (the platform default is
    required=true), even though Bloo drives fine from keyboard/trackpad/mouse.
  - resizeableActivity="true" on MainActivity: without it ChromeOS/Android
    freeform windows cannot resize the app properly.
  - bloo:// VIEW/BROWSABLE filter: without it bloo://car/<vin> and
    bloo://settings links from a browser/chat/other app (ChromeOS included)
    cannot reach the app at all.
  - NO screenOrientation lock and NO maxAspectRatio: on large screens
    (smallest-width >= 600dp) Android 16 ignores orientation/aspect-ratio
    restrictions for targetSdk 36 apps anyway, and declaring them only breaks
    the resize/rotation relayout the wide garage columns depend on.
  - values-v31 splash attributes: without them Android 12+ shows the system
    default splash presentation instead of the app surface colour and icon.
  - NO jniLibs exclusion of x86_64 in the sideload release variant: an
    arm64-only APK on an x86_64 device (Chromebook, emulator) falls back to
    Berberis ARM translation and segfaults in native code at launch.

Exit 1 and print each missing declaration, so restoring it is mechanical.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
V31_THEME = ROOT / "app/src/main/res/values-v31/themes.xml"


def strip_comments(xml: str) -> str:
    """Drop <!-- ... --> so prose mentioning an attribute cannot satisfy (or trip) a check."""
    return re.sub(r"<!--.*?-->", "", xml, flags=re.S)


def main() -> int:
    bad = []

    manifest = MANIFEST.read_text(encoding="utf-8")
    live = strip_comments(manifest)

    def need(pattern, what):
        if not re.search(pattern, live):
            bad.append(f"{MANIFEST.relative_to(ROOT)}: missing {what}")

    def forbid(pattern, what):
        if re.search(pattern, live):
            bad.append(f"{MANIFEST.relative_to(ROOT)}: forbidden {what}")

    need(r'android:enableOnBackInvokedCallback\s*=\s*"true"', "predictive back opt-in (enableOnBackInvokedCallback)")
    need(
        r'<uses-feature[^>]*android:name\s*=\s*"android\.hardware\.touchscreen"[^>]*android:required\s*=\s*"false"',
        "touchscreen-optional uses-feature (ChromeOS/keyboard-only devices)",
    )
    need(
        r'android:name\s*=\s*"\.MainActivity"[^>]*android:resizeableActivity\s*=\s*"true"',
        "resizeableActivity on MainActivity (ChromeOS/freeform windows)",
    )
    need(r'android:scheme\s*=\s*"bloo"', "bloo:// deep-link VIEW filter (car/settings routes)")
    need(r'android:autoVerify\s*=\s*"true"', "HTTPS app-link autoVerify filter")
    need(r'android:host\s*=\s*"lordreset\.duckdns\.org"', "HTTPS app-link host (assetlinks.json served from the portal)")
    forbid(r"android:screenOrientation\s*=", "screenOrientation lock (ignored on large screens, breaks relayout)")
    forbid(r"android:maxAspectRatio\s*=", "maxAspectRatio (ignored on large screens, breaks relayout)")

    if not V31_THEME.exists():
        bad.append("app/src/main/res/values-v31/themes.xml: missing Android 12+ splash theme")
    else:
        theme = strip_comments(V31_THEME.read_text(encoding="utf-8"))
        for attr in ("windowSplashScreenBackground", "windowSplashScreenAnimatedIcon"):
            if f"android:{attr}" not in theme:
                bad.append(f"app/src/main/res/values-v31/themes.xml: missing android:{attr}")

    build_gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    if "lib/x86_64/**" in build_gradle:
        bad.append(
            "app/build.gradle.kts: jniLibs excludes x86_64 (sideload release must ship x86_64 "
            "for Chromebooks/emulators; arm64-only falls back to Berberis translation and crashes)"
        )

    # --- the share / open-with surface (the app as a target and a source) ---
    share_src = (ROOT / "app/src/main/java/com/bloo/bluelink/ui/ShareIntake.kt").read_text(encoding="utf-8")
    links_src = (ROOT / "app/src/main/java/com/bloo/bluelink/ui/DeepLinks.kt").read_text(encoding="utf-8")
    mimes = set(re.findall(r'android:mimeType="([^"]+)"', live))
    for mime in ("image/*", "application/json", "text/json", "text/plain"):
        if mime not in mimes:
            bad.append(f"share surface: no {mime} data filter (the app is no longer offered for it)")
    for code_type in ('"application/json"', '"text/json"'):
        if code_type not in share_src:
            bad.append(f"share surface: ShareIntake.kt no longer knows {code_type}, which the manifest advertises")
    if 'startsWith("image/")' not in share_src:
        bad.append("share surface: ShareIntake.kt no longer accepts image/*, which the manifest advertises")
    if "fun acceptsOpenWith" not in share_src:
        bad.append("share surface: the Open with Bloo rule (acceptsOpenWith) is gone")
    if "fun Modifier.shareDropTarget" not in share_src:
        bad.append("share surface: the file drop target (shareDropTarget) is gone")
    if ".shareDropTarget(vm)" not in (ROOT / "app/src/main/java/com/bloo/bluelink/ui/Screens.kt").read_text(encoding="utf-8"):
        bad.append("share surface: the app root no longer accepts dropped files")
    if "fun sharedTextLink" not in links_src:
        bad.append("share surface: shared text links are no longer parsed")

    if bad:
        print("platform manifest check FAILED:")
        for line in bad:
            print("  " + line)
        return 1
    print("platform manifest check ok")
    return 0


if __name__ == "__main__":
    sys.exit(main())
