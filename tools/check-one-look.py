#!/usr/bin/env python3
"""Keep every screen on the shared design system.

The app has four corners (BlooShapes.kt), one floating glass (GlassSurface), one card (GlassCard / PebbleShell), one inner panel
(innerGlassPanel / tonePanel), one button family (Morph*) and one tile (DsTileGrid). Screens drifted from them one hand-rolled corner,
tint or Material button at a time, so making one outside the design system fails the build.

Exit 1 and print each offender. A file listed in ALLOWED says why it may.
"""
import re
import sys
from pathlib import Path

APP = [Path("app/src/main/java"), Path("app/src/sideload/java"), Path("app/src/play/java")]
UI = Path("uicommon/src/main/java")
WEAR = Path("wear/src/main/java")

RULES = {
    "corner": (re.compile(r"\b(?:Absolute)?(?:RoundedCornerShape|CutCornerShape)\(|\bCircleShape\b"),
               "use CardShape, PanelShape, SmallShape or PillShape (movingCorner for one in motion)"),
    "glass": (re.compile(r"\b(?:hazeBlur|hazeGlass|appGlassEffect)\("),
              "use GlassSurface to float, GlassCard to stand on the page, innerGlassPanel inside a card"),
    "edge": (re.compile(r"\.(?:shadow|dropShadow|border)\("),
             "the shared surfaces draw their own rim and shadow (glassShadow for something lifted)"),
    "panel": (re.compile(r"\.background\((?:color = )?(?:panelColor\(|(?:MaterialTheme\.colorScheme|scheme)\.(?:\w+Container|surfaceVariant)\))"),
              "use innerGlassPanel for a group, tonePanel for a fact or a notice"),
    "text size": (re.compile(r"\bMaterialTheme\.typography\b|\bfontSize = [0-9]"),
                  "use a DsText role, or FigureTextStyle, HeadingTextStyle, PrimaryTextStyle, SecondaryTextStyle, SmallTextStyle"),
    "text swap": (re.compile(r"\bAnimatedContent\(\s*(?:targetState = )?\w*(?:[tT]ext|[lL]abel|[tT]itle|[sS]tatus)\b(?! =)"),
                  "text rolls by itself when it changes (SlotRoll)"),
    "bare text": (re.compile(r"(?<![\w.])(?:androidx\.compose\.material3\.|androidx\.compose\.foundation\.text\.|androidx\.wear\.compose\.material3\.)?(?:Text|BasicText)\(|\bmaterial3\.Text\("),
                  "use RevealText, DsText or the roll's own text (see SlotRoll): every text rolls when it changes"),
    "wear text": (re.compile(r"\bBasicText\(|\b(?:androidx\.wear\.compose\.)?material3\.Text\("),
                  "use the watch's Text in WearText.kt, which rolls when it changes"),
    "motion": (re.compile(r"\b(?:tween|spring)(?:<\w+>)?\("),
               "use BlooMotion.current: arrive, leave, settle, morph, follow, appear, vanish, or cross for the whole screen"),
    "component": (re.compile(
        r"\bmaterial3\.(?:Button|TextButton|OutlinedButton|FilledTonalButton|ElevatedButton|ToggleButton|IconButton|FilledIconButton"
        r"|Card|ElevatedCard|OutlinedCard|Switch|Slider|Checkbox|RadioButton|AlertDialog|FilterChip|AssistChip|Text)\b"),
        "use the app's own (DsButton, Morph*, DsToggle, BlooSlider, DsSegmented, DsTileGrid, DsText, GlassAlertDialog)"),
}

ALLOWED = {
    # A drawing of the widget being set up, in the launcher's own colours, and the ring round the car picked for it.
    "WidgetPreview.kt": {"panel"},
    "WidgetConfigParts.kt": {"edge", "panel"},
    # Corners read from an animation at draw time, between two of the app's.
    "ExpandableMap.kt": {"corner"},
    "MapBarCard.kt": {"corner"},
    # The car's name, charge and range, which grow between a small and a large size as the car opens.
    "Hero.kt": {"text size"},
    "HeroMorphReadout.kt": {"text size"},
    "HeroReadout.kt": {"text size"},
    "HeroVisual.kt": {"text size"},
    # The unlock button's endless pulse, and the first-run deck's one-time finish.
    "Guard.kt": {"motion"},
    "Onboarding.kt": {"motion"},
    # The text roll itself, and the one wrapper on the watch that puts it under Wear's own text.
    "RevealText.kt": {"bare text"},
    "WiggleText.kt": {"bare text"},
    "WearText.kt": {"bare text"},
    # A home-screen widget is drawn by the launcher from Glance's own text, which cannot animate.
    "BlooWidget.kt": {"bare text"},
    "BlooStripWidget.kt": {"bare text"},
    "WidgetParts.kt": {"bare text"},
    # Loads the animation classes ahead of the first frame; animates nothing.
    "BlooApplication.kt": {"motion"},
    # Scrolls the page at a fixed speed to measure it.
    "PerfBench.kt": {"motion"},
    # What shows through the map: its marker for several cars, and the ground under a map still loading.
    "CarMap.kt": {"panel"},
    "LocationPebble.kt": {"panel"},
}
# Where the design system itself builds shapes and glass.
UI_CORNERS = {"BlooShapes.kt", "PebbleShell.kt", "ButtonCluster.kt", "MorphButtonCore.kt"}
UI_GLASS = {"GlassSurface.kt", "GlassRefraction.kt", "GlassChrome.kt"}

COMMENT = re.compile(r"^\s*(?://|\*|/\*)")


def scan(root, rules, allowed):
    bad = 0
    for path in sorted(root.rglob("*.kt")) if root.exists() else []:
        for n, line in enumerate(path.read_text().splitlines(), 1):
            if COMMENT.match(line):
                continue
            for name in rules:
                pattern, advice = RULES[name]
                if pattern.search(line) and name not in allowed(path.name):
                    print(f"{path}:{n}: hand-rolled {name}: {line.strip()[:110]}\n    {advice}")
                    bad += 1
    return bad


CRASH = Path("app/src/main/java/com/bloo/bluelink/CrashActivity.kt")


def crash_screen():
    """The crash screen must open whatever broke, so it uses no Compose and nothing of the design system."""
    bad = [l for l in CRASH.read_text().splitlines() if re.match(r"import (androidx\.compose|com\.bloo\.uicommon)", l)]
    for line in bad:
        print(f"{CRASH}: the crash screen may not lean on what can crash: {line}")
    return len(bad)


def main():
    bad = sum(scan(root, RULES, lambda f: ALLOWED.get(f, set())) for root in APP)
    bad += scan(UI, ["corner"], lambda f: {"corner"} if f in UI_CORNERS else set())
    bad += scan(UI, ["glass"], lambda f: {"glass"} if f in UI_GLASS else set())
    bad += scan(UI, ["bare text"], lambda f: {"bare text"} if f in {"RevealText.kt", "WiggleText.kt", "Ds.kt"} else set())
    bad += scan(WEAR, ["corner", "wear text"], lambda f: {"wear text"} if f == "WearText.kt" else set())
    bad += crash_screen()
    print("one look: ok" if not bad else f"one look: {bad} hand-rolled")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
