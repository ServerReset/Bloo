#!/usr/bin/env python3
"""Split a `dumpsys gfxinfo <pkg> framestats` capture into per-phase costs.

Usage:
    adb shell dumpsys gfxinfo com.bloo.bluelink.bench framestats > fs.txt
    python3 tools/framestats.py fs.txt

Reads the ---PROFILEDATA--- CSV that Android writes (one row per frame), and
prints the phase sums the perf notes quote: where a frame's time goes between
the input event and the frame being completed. Rows whose columns are not all
integers (Android writes some rows partly empty) are skipped, and the trailing
empty column is trimmed -- both quirks were real in Pixel captures.

The `total` line sums IntendedVsync to FrameCompleted per frame; it can read
negative when the platform's vsync accounting wraps, which is why the phase
sums, not the total, are what a capture should be judged by.
"""
import re
import statistics
import sys

PHASES = {
    "input": ("HandleInputStart", "AnimationStart"),
    "animation": ("AnimationStart", "PerformTraversalsStart"),
    "measure/layout": ("PerformTraversalsStart", "DrawStart"),
    "draw": ("DrawStart", "SyncQueued"),
    "sync": ("SyncQueued", "SyncStart"),
    "issue": ("SyncStart", "IssueDrawCommandsStart"),
    "gpu": ("IssueDrawCommandsStart", "FrameCompleted"),
}


def rows(text):
    lines = text.splitlines()
    try:
        i = lines.index("---PROFILEDATA---")
    except ValueError:
        return [], {}
    header = [p.strip() for p in lines[i + 1].split(",")]
    while header and header[-1] == "":
        header.pop()
    out = []
    for line in lines[i + 2:]:
        parts = [p.strip() for p in line.split(",")]
        while parts and parts[-1] == "":
            parts.pop()
        if len(parts) != len(header) or not all(re.fullmatch(r"-?\d+", p) for p in parts):
            continue
        out.append([int(x) for x in parts])
    return out, {name: k for k, name in enumerate(header)}


def main(path):
    frames, idx = rows(open(path, encoding="utf-8", errors="replace").read())
    if not frames:
        print("no frame rows (is this a framestats capture?)")
        return 1

    def ms(r, a, b):
        return (r[idx[b]] - r[idx[a]]) / 1e6

    totals = [ms(r, "IntendedVsync", "FrameCompleted") for r in frames]
    print("frames %d  total p50 %.1f  max %.1f" % (
        len(frames), statistics.median(totals), max(totals)))
    for name, (a, b) in PHASES.items():
        d = [max(ms(r, a, b), 0) for r in frames]
        print("%-14s sum %8.1f  p50 %6.1f  max %7.1f" % (
            name, sum(d), statistics.median(d), max(d)))
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1]))
