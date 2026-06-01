#!/usr/bin/env python3
"""
On-device UI helpers for the verify-on-device skill.

Wraps `adb shell uiautomator dump` so the skill can find and tap elements by
text / contentDescription / resource-id without the manual "list → compute
center → click" ceremony per hop.

Usage (single-shot):
    scripts/ui.py <serial> dump                            # JSON dump of visible elements
    scripts/ui.py <serial> summary                         # Categorized TOP/CONTENT/BOTTOM listing
    scripts/ui.py <serial> tap <query>                     # Try text → desc → id, tap first match
    scripts/ui.py <serial> tap-by-id <resource-id>
    scripts/ui.py <serial> tap-by-text <text>              # Falls back to desc if no text match
    scripts/ui.py <serial> tap-by-desc <content-desc>      # Falls back to text if no desc match
    scripts/ui.py <serial> tap-by-coords <x,y>
    scripts/ui.py <serial> long-press <x,y> [--duration-ms]
    scripts/ui.py <serial> double-tap <x,y> [--gap-ms]
    scripts/ui.py <serial> swipe <dir> [--distance N] [--from x,y]
    scripts/ui.py <serial> scroll-to <query>                # Swipe until target visible or list bottom hit
    scripts/ui.py <serial> scroll-to-and-tap <query>        # Same + tap
    scripts/ui.py <serial> press <key>                     # KEYCODE_* / short aliases (paste, move-end, ...)
    scripts/ui.py <serial> keys <key> [<key> ...]          # Send multiple keyevents in one shell call
    scripts/ui.py <serial> type <text> [--submit]
    scripts/ui.py <serial> clear-and-type <query> <text>   # Replace text in an EditText (focus → MOVE_END → DEL ×N → type)
    scripts/ui.py <serial> paste                           # KEYCODE_PASTE at focused field
    scripts/ui.py <serial> paste-newline                   # ENTER then PASTE (default for "append at end")
    scripts/ui.py <serial> focus                           # Print current focused window
    scripts/ui.py <serial> find <query>                    # Locate element(s) without tapping
    scripts/ui.py <serial> wait-for <query> [--timeout-s S]# Poll dump until element appears
    scripts/ui.py <serial> screen                          # Best-effort "where am I" classifier
    scripts/ui.py <serial> screen-size

Multi-step (faster — one shell call drives the whole flow):
    scripts/ui.py <serial> act --script <file|-|inline>    # Line-based DSL; see `act --help`
    scripts/ui.py <serial> route --spec <json>             # Legacy: tap-only chain with `expect`

Orientation / recording:
    scripts/ui.py <serial> orientation-get
    scripts/ui.py <serial> orientation-set <0|1|2|3|portrait|landscape|...>
    scripts/ui.py <serial> record-start <out.mp4> [--max-seconds N] [--size WxH] [--bit-rate N]
    scripts/ui.py <serial> record-stop

Resource id matching is tolerant of the package prefix:
  - `myTestTag` matches `com.evartem.metronavlab.debug:id/myTestTag`
  - `com.evartem.metronavlab.debug:id/myTestTag` also matches

Text/desc matching: exact match first, then case-insensitive substring fallback.

Why this exists: accessibility-based listings expose text / label / identifier,
but Compose testTags do not appear there (unless `testTagsAsResourceId = true`).
`uiautomator dump` exports the full View hierarchy as XML; this script makes the
common operations one-liners and chains them in `act` so an entire verification
flow can be one tool call.
"""

from __future__ import annotations

import argparse
import contextlib
import fcntl
import json
import os
import re
import shlex
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from dataclasses import dataclass, asdict
from pathlib import Path
from typing import Any, Callable


REMOTE_DUMP = "/sdcard/_verify_ui_dump.xml"

SCRIPT_DIR = Path(__file__).resolve().parent
SCREENSHOT_SH = SCRIPT_DIR / "screenshot.sh"


@dataclass
class Element:
    resource_id: str
    text: str
    content_desc: str
    klass: str
    package: str
    bounds: tuple[int, int, int, int]  # x1, y1, x2, y2
    checkable: bool = False
    checked: bool = False

    @property
    def center(self) -> tuple[int, int]:
        x1, y1, x2, y2 = self.bounds
        return (x1 + x2) // 2, (y1 + y2) // 2

    def to_dict(self) -> dict[str, Any]:
        d = asdict(self)
        d["bounds"] = list(self.bounds)
        d["center"] = list(self.center)
        return d


def adb(serial: str, *args: str, check: bool = True) -> subprocess.CompletedProcess:
    cmd = ["adb", "-s", serial, *args]
    return subprocess.run(cmd, check=check, capture_output=True, text=True)


@contextlib.contextmanager
def _dump_lock(serial: str, timeout_s: float = 60.0):
    """Serialize concurrent `uiautomator dump` calls per device serial.

    uiautomator's on-device service handles one dump at a time; two concurrent
    requests against the same serial both hang (observed: foreground + a
    backgrounded `act --expect-poll N` racing through `wait-for`s). This is a
    host-side advisory lock — fail fast with a clear message if the lock is
    held past `timeout_s`."""
    lock_dir = Path(os.environ.get("XDG_RUNTIME_DIR") or "/tmp")
    lock_dir.mkdir(parents=True, exist_ok=True)
    lock_path = lock_dir / f"ui-py-dump-{serial}.lock"
    fd = os.open(str(lock_path), os.O_WRONLY | os.O_CREAT, 0o644)
    deadline = time.monotonic() + timeout_s
    try:
        while True:
            try:
                fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
                break
            except BlockingIOError:
                if time.monotonic() >= deadline:
                    raise RuntimeError(
                        f"another ui.py process is dumping {serial} (lock at "
                        f"{lock_path}). Waited {timeout_s:.0f}s. uiautomator "
                        "can only handle one dump at a time — don't run two "
                        "ui.py commands against the same device concurrently."
                    )
                time.sleep(0.1)
        yield
    finally:
        try:
            fcntl.flock(fd, fcntl.LOCK_UN)
        except Exception:
            pass
        os.close(fd)


def fetch_dump(serial: str) -> str:
    """Run `uiautomator dump`, pull the XML, return its contents.

    Surfaces the upstream "could not get idle state" failure explicitly —
    `uiautomator dump` exits 0 even when it can't capture (because some
    element on screen never stops animating: shimmer, Lottie, infinite
    Compose transition). Without this check the failure manifests as a
    confusing `cat: No such file` downstream.

    Serialized per device serial via `_dump_lock` — concurrent dumps against
    the same device both hang otherwise."""
    with _dump_lock(serial):
        proc = adb(serial, "shell", "uiautomator", "dump", REMOTE_DUMP, check=False)
        combined = (proc.stdout + proc.stderr).strip()
        if "could not get idle state" in combined.lower():
            raise RuntimeError(
                "uiautomator dump failed: device never reached idle state. "
                "Something on screen is continuously animating (shimmer, Lottie, "
                "or infinite Compose transition). `animator_duration_scale=0` only "
                "affects the standard Animator framework — infinite Compose "
                "animations like `rememberInfiniteTransition` keep looping. Take a "
                "screenshot, identify the animating element, navigate away from or "
                "dismiss it, then retry."
            )
        if proc.returncode != 0:
            raise RuntimeError(
                f"uiautomator dump failed (exit {proc.returncode}): {combined or '(no output)'}"
            )

        cat = adb(serial, "shell", "cat", REMOTE_DUMP, check=False)
        if cat.returncode != 0:
            raise RuntimeError(
                f"uiautomator dump wrote no file. Dump command output: {combined or '(none)'}"
            )
        adb(serial, "shell", "rm", REMOTE_DUMP, check=False)
        xml = cat.stdout
        if not xml.lstrip().startswith("<"):
            raise RuntimeError(f"uiautomator dump returned non-XML: {xml[:200]!r}")
        return xml


_BOUNDS_RE = re.compile(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]")


def parse_dump(xml_text: str) -> list[Element]:
    root = ET.fromstring(xml_text)
    out: list[Element] = []
    for node in root.iter("node"):
        bounds_attr = node.attrib.get("bounds", "")
        bm = _BOUNDS_RE.match(bounds_attr)
        if not bm:
            continue
        bounds = (int(bm.group(1)), int(bm.group(2)), int(bm.group(3)), int(bm.group(4)))
        out.append(
            Element(
                resource_id=node.attrib.get("resource-id", ""),
                text=node.attrib.get("text", ""),
                content_desc=node.attrib.get("content-desc", ""),
                klass=node.attrib.get("class", ""),
                package=node.attrib.get("package", ""),
                bounds=bounds,
                checkable=node.attrib.get("checkable", "false") == "true",
                checked=node.attrib.get("checked", "false") == "true",
            )
        )
    return out


def find_by_id(elements: list[Element], rid: str) -> list[Element]:
    """Match exact resource-id, or fall back to `*:id/<rid>` suffix."""
    exact = [e for e in elements if e.resource_id == rid]
    if exact:
        return exact
    suffix = f":id/{rid}"
    return [e for e in elements if e.resource_id.endswith(suffix)]


def find_by_text(elements: list[Element], text: str) -> list[Element]:
    exact = [e for e in elements if e.text == text]
    if exact:
        return exact
    lower = text.lower()
    return [e for e in elements if lower in e.text.lower() and e.text]


def find_by_desc(elements: list[Element], desc: str) -> list[Element]:
    exact = [e for e in elements if e.content_desc == desc]
    if exact:
        return exact
    lower = desc.lower()
    return [e for e in elements if lower in e.content_desc.lower() and e.content_desc]


def find_anywhere(elements: list[Element], query: str) -> tuple[list[Element], str]:
    """Best-of search across text, desc, then id.

    Returns (matches, source) where source is 'text', 'desc', or 'id'. Empty
    matches list means nothing matched anywhere."""
    for source, finder in (("text", find_by_text), ("desc", find_by_desc), ("id", find_by_id)):
        matches = finder(elements, query)
        if matches:
            return matches, source
    return [], ""


def pick_tap_target(matches: list[Element], strategy: str, query: str) -> Element:
    if not matches:
        raise SystemExit(f"No element matched {strategy}={query!r}")
    if len(matches) > 1:
        # Prefer the one with smallest area (typically the leaf element).
        matches.sort(key=lambda e: (e.bounds[2] - e.bounds[0]) * (e.bounds[3] - e.bounds[1]))
    return matches[0]


def tap(serial: str, x: int, y: int) -> None:
    adb(serial, "shell", "input", "tap", str(x), str(y))


def cmd_dump(args: argparse.Namespace) -> int:
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    out = [e.to_dict() for e in elements if e.text or e.content_desc or e.resource_id]
    print(json.dumps(out, indent=2))
    return 0


def cmd_find(args: argparse.Namespace) -> int:
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    q = args.query
    matches = (
        find_by_id(elements, q)
        + find_by_text(elements, q)
        + find_by_desc(elements, q)
    )
    seen: set[tuple[int, int, int, int]] = set()
    deduped = []
    for e in matches:
        if e.bounds in seen:
            continue
        seen.add(e.bounds)
        deduped.append(e.to_dict())
    print(json.dumps(deduped, indent=2))
    return 0 if deduped else 1


def cmd_tap_by_id(args: argparse.Namespace) -> int:
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    target = pick_tap_target(find_by_id(elements, args.id), "id", args.id)
    x, y = target.center
    tap(args.serial, x, y)
    print(json.dumps({"tapped": target.to_dict(), "matched_via": "id"}))
    return 0


def cmd_tap_by_text(args: argparse.Namespace) -> int:
    """Tap by exact-or-substring `text`. Falls back to contentDescription if
    nothing matches `text` — `summary` collapses both into one column, so the
    agent can't always tell which is which. The fallback removes that footgun."""
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    matches = find_by_text(elements, args.text)
    matched_via = "text"
    if not matches:
        matches = find_by_desc(elements, args.text)
        matched_via = "desc-fallback"
    target = pick_tap_target(matches, "text|desc", args.text)
    x, y = target.center
    tap(args.serial, x, y)
    print(json.dumps({"tapped": target.to_dict(), "matched_via": matched_via}))
    return 0


def cmd_tap_by_desc(args: argparse.Namespace) -> int:
    """Tap by contentDescription. Falls back to text if nothing matches."""
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    matches = find_by_desc(elements, args.desc)
    matched_via = "desc"
    if not matches:
        matches = find_by_text(elements, args.desc)
        matched_via = "text-fallback"
    target = pick_tap_target(matches, "desc|text", args.desc)
    x, y = target.center
    tap(args.serial, x, y)
    print(json.dumps({"tapped": target.to_dict(), "matched_via": matched_via}))
    return 0


def cmd_tap(args: argparse.Namespace) -> int:
    """Tap the first element matching <query> in any of text / desc / id."""
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    matches, source = find_anywhere(elements, args.query)
    if not matches:
        raise SystemExit(f"No element matched {args.query!r} in text/desc/id")
    target = pick_tap_target(matches, source, args.query)
    x, y = target.center
    tap(args.serial, x, y)
    print(json.dumps({"tapped": target.to_dict(), "matched_via": source}))
    return 0


def cmd_tap_by_coords(args: argparse.Namespace) -> int:
    """Tap exact device-pixel coordinates. Use when an element has no
    text/contentDescription/resource-id (e.g. the avatar's clickable wrapper)."""
    x, y = _parse_coords(args.coords)
    tap(args.serial, x, y)
    print(json.dumps({"tapped": {"x": x, "y": y}}))
    return 0


def _parse_coords(s: str) -> tuple[int, int]:
    parts = re.split(r"[,\s]+", s.strip())
    if len(parts) != 2:
        raise SystemExit(f"coords must be 'x,y'; got {s!r}")
    return int(parts[0]), int(parts[1])


def _do_swipe(
    serial: str,
    direction: str,
    distance: int = 800,
    from_coords: tuple[int, int] | None = None,
) -> tuple[int, int, int, int]:
    """Execute a swipe; return the (x1, y1, x2, y2) used. Shared by `swipe`,
    `scroll-to`, and the DSL `swipe` step."""
    if from_coords is not None:
        cx, cy = from_coords
    else:
        w, h = _screen_size(serial)
        cx, cy = w // 2, h // 2
    if direction == "up":
        x1, y1, x2, y2 = cx, cy + distance // 2, cx, cy - distance // 2
    elif direction == "down":
        x1, y1, x2, y2 = cx, cy - distance // 2, cx, cy + distance // 2
    elif direction == "left":
        x1, y1, x2, y2 = cx + distance // 2, cy, cx - distance // 2, cy
    elif direction == "right":
        x1, y1, x2, y2 = cx - distance // 2, cy, cx + distance // 2, cy
    else:
        raise SystemExit(f"direction must be up/down/left/right; got {direction!r}")
    adb(serial, "shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), "300")
    return x1, y1, x2, y2


def cmd_swipe(args: argparse.Namespace) -> int:
    direction = args.direction
    distance = args.distance
    from_coords = _parse_coords(args.from_coords) if args.from_coords else None
    x1, y1, x2, y2 = _do_swipe(args.serial, direction, distance, from_coords)
    print(json.dumps({"swipe": {"direction": direction, "from": [x1, y1], "to": [x2, y2]}}))
    return 0


def _scroll_to(
    serial: str,
    query: str,
    direction: str = "up",
    max_scrolls: int = 10,
    from_coords: tuple[int, int] | None = None,
    settle_s: float = 0.3,
) -> tuple[Element | None, str, int, str]:
    """Scroll the screen until <query> matches an element, or scrolling stops
    making progress, or `max_scrolls` is exhausted.

    `direction="up"` (default) swipes the finger up, which scrolls content
    DOWN, revealing items BELOW the current view — the common case for
    "find item further down a list". Use `"down"` to reveal items above.

    Returns `(element, matched_via, scrolls_used, stop_reason)`. `element` is
    None on failure. `stop_reason` is one of:
      - "found": target appeared
      - "exhausted": no dump-state change after a scroll (list bottom hit)
      - "max_scrolls": ran out of attempts before finding the target

    Progress detection: hash the (bounds, text, desc) tuple of the dump
    between scrolls. Two identical dumps in a row → scrolling didn't move
    anything, bail out instead of burning the budget on no-ops."""
    prev_hash: int | None = None
    for scrolls in range(max_scrolls + 1):
        xml = fetch_dump(serial)
        elements = parse_dump(xml)
        matches, source = find_anywhere(elements, query)
        if matches:
            return pick_tap_target(list(matches), source, query), source, scrolls, "found"

        dump_hash = hash(tuple((e.bounds, e.text, e.content_desc) for e in elements))
        if prev_hash is not None and dump_hash == prev_hash:
            return None, "", scrolls, "exhausted"
        prev_hash = dump_hash

        if scrolls == max_scrolls:
            break
        _do_swipe(serial, direction, from_coords=from_coords)
        time.sleep(settle_s)

    return None, "", max_scrolls, "max_scrolls"


def cmd_scroll_to(args: argparse.Namespace) -> int:
    from_coords = _parse_coords(args.from_coords) if args.from_coords else None
    target, source, scrolls, reason = _scroll_to(
        args.serial, args.query,
        direction=args.direction,
        max_scrolls=args.max_scrolls,
        from_coords=from_coords,
    )
    if not target:
        print(json.dumps({"found": False, "scrolls": scrolls, "stop_reason": reason}))
        return 1
    print(json.dumps({
        "found": True, "scrolls": scrolls, "matched_via": source,
        "element": target.to_dict(),
    }))
    return 0


def cmd_scroll_to_and_tap(args: argparse.Namespace) -> int:
    from_coords = _parse_coords(args.from_coords) if args.from_coords else None
    target, source, scrolls, reason = _scroll_to(
        args.serial, args.query,
        direction=args.direction,
        max_scrolls=args.max_scrolls,
        from_coords=from_coords,
    )
    if not target:
        print(json.dumps({"tapped": False, "scrolls": scrolls, "stop_reason": reason}))
        return 1
    tap(args.serial, *target.center)
    print(json.dumps({
        "tapped": target.to_dict(), "matched_via": source, "scrolls": scrolls,
    }))
    return 0


def _screen_size(serial: str) -> tuple[int, int]:
    proc = adb(serial, "shell", "wm", "size")
    m = re.search(r"(\d+)x(\d+)", proc.stdout)
    if not m:
        raise SystemExit(f"could not parse wm size output: {proc.stdout!r}")
    return int(m.group(1)), int(m.group(2))


# ---------- keycodes ----------

# Short aliases for common keys. Anything not listed here is normalized via
# `_resolve_keycode` — accept any `KEYCODE_X` or bare `X` and prepend the
# prefix. Lowercase / hyphenated forms are accepted (`move-end`, `paste`).
_KEYCODE_ALIASES = {
    "BACK": "KEYCODE_BACK",
    "HOME": "KEYCODE_HOME",
    "ENTER": "KEYCODE_ENTER",
    "VOLUME_UP": "KEYCODE_VOLUME_UP",
    "VOLUME_DOWN": "KEYCODE_VOLUME_DOWN",
    "MENU": "KEYCODE_MENU",
    "RECENT": "KEYCODE_APP_SWITCH",
    "POWER": "KEYCODE_POWER",
    "PASTE": "KEYCODE_PASTE",
    "COPY": "KEYCODE_COPY",
    "CUT": "KEYCODE_CUT",
    "TAB": "KEYCODE_TAB",
    "SPACE": "KEYCODE_SPACE",
    "DEL": "KEYCODE_DEL",
    "BACKSPACE": "KEYCODE_DEL",
    "FORWARD_DEL": "KEYCODE_FORWARD_DEL",
    "MOVE_END": "KEYCODE_MOVE_END",
    "MOVE_HOME": "KEYCODE_MOVE_HOME",
    "DPAD_UP": "KEYCODE_DPAD_UP",
    "DPAD_DOWN": "KEYCODE_DPAD_DOWN",
    "DPAD_LEFT": "KEYCODE_DPAD_LEFT",
    "DPAD_RIGHT": "KEYCODE_DPAD_RIGHT",
}


def _resolve_keycode(name: str) -> str:
    """Accept any of: `BACK`, `back`, `move-end`, `KEYCODE_MOVE_END`. Returns
    the canonical `KEYCODE_*` form. No allowlist — anything that looks like a
    valid Android keycode is passed through; `adb shell input keyevent` rejects
    garbage on its own."""
    key = name.strip().replace("-", "_").upper()
    if key in _KEYCODE_ALIASES:
        return _KEYCODE_ALIASES[key]
    if key.startswith("KEYCODE_"):
        return key
    return f"KEYCODE_{key}"


def cmd_press(args: argparse.Namespace) -> int:
    keycode = _resolve_keycode(args.key)
    adb(args.serial, "shell", "input", "keyevent", keycode)
    print(json.dumps({"pressed": keycode}))
    return 0


def cmd_keys(args: argparse.Namespace) -> int:
    """Send a sequence of keyevents in a single `adb shell` call.

    Each `input keyevent` is ~300-500ms on physical devices; chaining them in
    one shell session shaves real time off recipes like MOVE_END + ENTER +
    PASTE."""
    codes = [_resolve_keycode(k) for k in args.keys]
    # `input` accepts multiple keycodes in a single invocation.
    adb(args.serial, "shell", "input", "keyevent", *codes)
    print(json.dumps({"pressed": codes}))
    return 0


def cmd_paste(args: argparse.Namespace) -> int:
    """KEYCODE_PASTE at the currently focused field. Fails silently (from
    Android's side) if the field doesn't support paste."""
    adb(args.serial, "shell", "input", "keyevent", "KEYCODE_PASTE")
    print(json.dumps({"pressed": "KEYCODE_PASTE"}))
    return 0


def cmd_paste_newline(args: argparse.Namespace) -> int:
    """ENTER then PASTE at the focused field — the default for "append at end
    of a multi-line body field". The user's earlier feedback: pasting at the
    end of a body almost always means **on a new line** unless explicitly
    inlined."""
    adb(args.serial, "shell", "input", "keyevent", "KEYCODE_ENTER", "KEYCODE_PASTE")
    print(json.dumps({"pressed": ["KEYCODE_ENTER", "KEYCODE_PASTE"]}))
    return 0


def cmd_type(args: argparse.Namespace) -> int:
    """Type into the focused field. Use after tapping a TextField.

    IME caveat: `adb shell input text` writes through the active IME, so
    Gboard's autocapitalize / autocorrect can mutate the input (e.g. lowercase
    `bought` → `Bought` at sentence start). If exact text matters, switch the
    IME to a deterministic one (e.g. `adb shell ime set <id>`) before typing,
    or send each char as a discrete keyevent."""
    text = args.text
    encoded = _encode_for_input(text)
    adb(args.serial, "shell", "input", "text", encoded)
    if args.submit:
        adb(args.serial, "shell", "input", "keyevent", "KEYCODE_ENTER")
    print(json.dumps({"typed": text, "submitted": bool(args.submit)}))
    return 0


def _clear_and_type(serial: str, query: str, new_text: str) -> dict[str, Any]:
    """Replace existing text in an EditText. Shared by CLI and act DSL.

    Locates the field via text/desc/id, taps to focus, jumps to end-of-text
    with MOVE_END, sends one DEL per existing character (plus a small buffer),
    then types the new text. CTRL_A select-all is unreliable on Android — this
    is the reliable replace recipe."""
    xml = fetch_dump(serial)
    elements = parse_dump(xml)
    matches, source = find_anywhere(elements, query)
    if not matches:
        raise SystemExit(f"No element matched {query!r}")
    target = pick_tap_target(list(matches), source, query)
    existing_len = len(target.text)
    del_count = max(20, existing_len + 10)
    tap(serial, *target.center)
    adb(serial, "shell", "input", "keyevent", "KEYCODE_MOVE_END")
    adb(serial, "shell", "input", "keyevent", *(["KEYCODE_DEL"] * del_count))
    adb(serial, "shell", "input", "text", _encode_for_input(new_text))
    return {
        "matched_via": source,
        "target": target.to_dict(),
        "existing_chars": existing_len,
        "del_count": del_count,
        "typed": new_text,
    }


def cmd_clear_and_type(args: argparse.Namespace) -> int:
    print(json.dumps(_clear_and_type(args.serial, args.query, args.text)))
    return 0


def cmd_focus(args: argparse.Namespace) -> int:
    """Print the current focused window — replaces the easy-to-mistype
    `dumpsys window | grep mCurrentFocus` line."""
    proc = adb(args.serial, "shell", "dumpsys", "window")
    lines = [
        line.strip()
        for line in proc.stdout.splitlines()
        if "mCurrentFocus" in line or "mFocusedApp" in line
    ]
    print("\n".join(lines) if lines else "(no focus info found)")
    return 0 if lines else 1


def cmd_wait_for(args: argparse.Namespace) -> int:
    """Poll the dump until <query> appears in text / desc / id, or timeout."""
    deadline = time.monotonic() + args.timeout_s
    attempts = 0
    last_exc: Exception | None = None
    while time.monotonic() < deadline:
        attempts += 1
        try:
            xml = fetch_dump(args.serial)
        except Exception as e:
            # Keep polling — could be a transient "not idle" — but remember
            # the last failure so a final timeout can name the real cause.
            last_exc = e
            time.sleep(0.5)
            continue
        elements = parse_dump(xml)
        matches, source = find_anywhere(elements, args.query)
        if matches:
            target = pick_tap_target(list(matches), source, args.query)
            print(json.dumps({
                "found": True, "attempts": attempts, "matched_via": source,
                "element": target.to_dict(),
            }))
            return 0
        time.sleep(0.5)
    payload: dict[str, Any] = {"found": False, "attempts": attempts}
    if last_exc is not None:
        payload["last_dump_error"] = f"{type(last_exc).__name__}: {last_exc}"
    print(json.dumps(payload))
    return 1


# ---------- screen classifier ----------

def cmd_screen(args: argparse.Namespace) -> int:
    """Best-effort "where am I" snapshot. Pulls:
      - foreground Activity (`dumpsys activity activities`)
      - TOP-region elements from the summary (signature for the current screen)
      - BOTTOM-region elements (often a bottom nav or persistent toolbar)

    No automatic screen classification — the agent matches these signals
    against the app's known screens manually. The point is to make "where am I"
    a single cheap call instead of "summary + dumpsys + grep". """
    # Activity. Newer Android omits `mResumedActivity:` from `dumpsys activity
    # activities`; `mCurrentFocus` from `dumpsys window` is more reliable.
    win_proc = adb(args.serial, "shell", "dumpsys", "window", check=False)
    m = re.search(r"mCurrentFocus=Window\{\S+\s\S+\s([\w.]+/[\w.]+)\}", win_proc.stdout)
    activity = m.group(1) if m else None

    # Elements.
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    screen_h = max((e.bounds[3] for e in elements), default=2000)
    top_cutoff = 350
    bottom_cutoff = screen_h - 300

    def label(e: Element) -> str:
        return e.text or e.content_desc or e.resource_id.split("/")[-1] or "?"

    top = [label(e) for e in elements
           if (e.text or e.content_desc) and e.bounds[3] <= top_cutoff]
    bottom = [label(e) for e in elements
              if (e.text or e.content_desc) and e.bounds[1] >= bottom_cutoff]
    print(json.dumps({
        "activity": activity,
        "top": top,
        "bottom": bottom,
    }, indent=2))
    return 0


# ---------- legacy route (tap-only chain with expect) ----------

def cmd_route(args: argparse.Namespace) -> int:
    """Chain multiple taps with target-presence verification between hops.

    See `act` for a more general DSL (taps + type + keys + paste + expect).
    Kept for backwards compatibility with existing scripts."""
    spec = _load_spec(args.spec)
    if not isinstance(spec, list):
        print("spec must be a JSON array of hop objects", file=sys.stderr)
        return 2
    results: list[dict[str, Any]] = []
    for i, hop in enumerate(spec, 1):
        by = hop.get("by")
        value = hop.get("value")
        if by not in {"id", "text", "desc", "coords"} or not value:
            print(f"hop {i}: invalid spec {hop!r}", file=sys.stderr)
            return 2
        if by == "coords":
            cx, cy = _parse_coords(value)
            tap(args.serial, cx, cy)
            hop_result: dict[str, Any] = {
                "hop": i, "by": by, "value": value,
                "status": "tapped", "tapped": {"x": cx, "y": cy},
            }
            expect = hop.get("expect")
            if expect:
                ok = _poll_for_text(args.serial, expect, max_attempts=args.expect_poll)
                hop_result["expect"] = expect
                hop_result["expect_visible"] = ok
                if not ok:
                    results.append(hop_result)
                    print(json.dumps({"results": results}, indent=2))
                    return 1
            results.append(hop_result)
            continue

        xml = fetch_dump(args.serial)
        elements = parse_dump(xml)
        finder = {"id": find_by_id, "text": find_by_text, "desc": find_by_desc}[by]
        matches = finder(elements, value)
        if not matches:
            results.append({"hop": i, "by": by, "value": value, "status": "not_found"})
            print(json.dumps({"results": results}, indent=2))
            return 1
        target = pick_tap_target(matches, by, value)
        tap(args.serial, *target.center)
        hop_result = {
            "hop": i, "by": by, "value": value,
            "status": "tapped", "tapped": target.to_dict(),
        }
        expect = hop.get("expect")
        if expect:
            ok = _poll_for_text(args.serial, expect, max_attempts=args.expect_poll)
            hop_result["expect"] = expect
            hop_result["expect_visible"] = ok
            if not ok:
                results.append(hop_result)
                print(json.dumps({"results": results}, indent=2))
                return 1
        results.append(hop_result)
    print(json.dumps({"results": results}, indent=2))
    return 0


def _load_spec(spec_arg: str) -> Any:
    if spec_arg == "-":
        return json.load(sys.stdin)
    if spec_arg.startswith("[") or spec_arg.startswith("{"):
        return json.loads(spec_arg)
    return json.loads(Path(spec_arg).read_text())


def _poll_for_text(serial: str, text: str, max_attempts: int = 10) -> bool:
    """Used by `route`; `act`'s expect uses `find_anywhere` (text/desc/id)."""
    for _ in range(max_attempts):
        time.sleep(0.5)
        try:
            xml = fetch_dump(serial)
        except Exception:
            continue
        if find_by_text(parse_dump(xml), text):
            return True
    return False


def _poll_for_any(
    serial: str, query: str, max_attempts: int = 10
) -> tuple[bool, Exception | None]:
    """Like `_poll_for_text` but searches text/desc/id.

    Returns `(visible, last_exception)`. Polling treats `fetch_dump` errors as
    transient (could be a momentary "not idle" or ADB blip), so it keeps
    retrying — but it preserves the most recent exception so the caller can
    surface the actual ADB / idle error on timeout instead of a generic
    "not visible" message."""
    last_exc: Exception | None = None
    for _ in range(max_attempts):
        time.sleep(0.5)
        try:
            xml = fetch_dump(serial)
        except Exception as e:
            last_exc = e
            continue
        matches, _ = find_anywhere(parse_dump(xml), query)
        if matches:
            return True, None
    return False, last_exc


# ---------- act: line-based DSL for multi-step flows ----------

_ACT_HELP = """\
Line-based DSL for chaining taps / type / keys / paste / expect / wait.
One command per line, `#` for comments, blank lines allowed. Each argument is
shlex-split, so quote multi-word strings: `tap-by-text "Done editing"`.

Commands:
  tap <query>                    # try text → desc → id
  tap-by-text <text>             # falls back to desc
  tap-by-desc <desc>             # falls back to text
  tap-by-id <rid>
  tap-by-coords <x,y>
  type <text>
  clear-and-type <query> <new>   # Replace existing text: focus → MOVE_END → DEL ×N → type
  key <key>                      # KEYCODE_X / aliases (paste, move-end, …)
  press <key>                    # alias for `key`
  keys <key1> <key2> ...
  paste                          # alias for `key paste`
  paste-newline                  # ENTER then PASTE — default for "append at end"
  back                           # alias for `key back`
  enter                          # alias for `key enter`
  expect <query>                 # poll text/desc/id; fail if not seen in --expect-poll
  wait-for <query>               # alias for expect
  sleep <seconds>                # blind delay (last resort)
  screenshot <path>              # invoke screenshot.sh
  swipe <direction> [distance]
  scroll-to <query>              # swipe up until <query> is visible (or list bottom)
  scroll-to-and-tap <query>      # same + tap the matched element
  long-press <x,y> [duration_ms]
  done                           # explicit no-op terminator (clarity)

Failures (tap target missing / expect timeout) stop the script and report
the failing line.
"""


def cmd_act(args: argparse.Namespace) -> int:
    """Run a multi-step script in one shell call. See `act --help` for syntax."""
    if args.script == "-":
        raw = sys.stdin.read()
    elif args.script.startswith("\n") or "\n" in args.script.strip("\n"):
        # Heuristic: multi-line content → inline script.
        raw = args.script
    elif Path(args.script).exists():
        raw = Path(args.script).read_text()
    else:
        raw = args.script  # single-line inline

    lines = []
    for raw_line in raw.splitlines():
        stripped = raw_line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        try:
            tokens = shlex.split(stripped)
        except ValueError as e:
            return _act_fail(stripped, f"shlex error: {e}", [], 0)
        if tokens:
            lines.append((stripped, tokens))

    results: list[dict[str, Any]] = []
    for i, (raw_line, tokens) in enumerate(lines, 1):
        cmd = tokens[0]
        rest = tokens[1:]
        try:
            entry = _act_step(args.serial, cmd, rest, args.expect_poll)
        except _ActFail as e:
            return _act_fail(raw_line, e.reason, results, i)
        entry["step"] = i
        entry["line"] = raw_line
        results.append(entry)
        if args.verbose:
            print(json.dumps(entry), file=sys.stderr, flush=True)
    print(json.dumps({"status": "ok", "steps": len(results), "results": results}, indent=2))
    return 0


class _ActFail(Exception):
    def __init__(self, reason: str):
        super().__init__(reason)
        self.reason = reason


def _act_fail(line: str, reason: str, results: list[dict[str, Any]], step: int) -> int:
    payload = {
        "status": "failed",
        "failed_step": step,
        "failed_line": line,
        "reason": reason,
        "steps_completed": len(results),
        "results": results,
    }
    print(json.dumps(payload, indent=2))
    return 1


def _act_step(serial: str, cmd: str, rest: list[str], expect_poll: int) -> dict[str, Any]:
    """Execute one step. Raises `_ActFail` on stop-the-script errors."""
    if cmd in {"tap", "tap-any"}:
        _expect_argc(cmd, rest, 1)
        xml = fetch_dump(serial)
        matches, source = find_anywhere(parse_dump(xml), rest[0])
        if not matches:
            raise _ActFail(f"tap {rest[0]!r}: no match in text/desc/id")
        t = pick_tap_target(list(matches), source, rest[0])
        tap(serial, *t.center)
        return {"cmd": cmd, "matched_via": source, "tapped": t.to_dict()}

    if cmd == "tap-by-text":
        _expect_argc(cmd, rest, 1)
        xml = fetch_dump(serial)
        elements = parse_dump(xml)
        matches = find_by_text(elements, rest[0]) or find_by_desc(elements, rest[0])
        if not matches:
            raise _ActFail(f"tap-by-text {rest[0]!r}: no match in text or desc")
        t = pick_tap_target(matches, "text|desc", rest[0])
        tap(serial, *t.center)
        return {"cmd": cmd, "tapped": t.to_dict()}

    if cmd == "tap-by-desc":
        _expect_argc(cmd, rest, 1)
        xml = fetch_dump(serial)
        elements = parse_dump(xml)
        matches = find_by_desc(elements, rest[0]) or find_by_text(elements, rest[0])
        if not matches:
            raise _ActFail(f"tap-by-desc {rest[0]!r}: no match in desc or text")
        t = pick_tap_target(matches, "desc|text", rest[0])
        tap(serial, *t.center)
        return {"cmd": cmd, "tapped": t.to_dict()}

    if cmd == "tap-by-id":
        _expect_argc(cmd, rest, 1)
        xml = fetch_dump(serial)
        matches = find_by_id(parse_dump(xml), rest[0])
        if not matches:
            raise _ActFail(f"tap-by-id {rest[0]!r}: no match")
        t = pick_tap_target(matches, "id", rest[0])
        tap(serial, *t.center)
        return {"cmd": cmd, "tapped": t.to_dict()}

    if cmd == "tap-by-coords":
        _expect_argc(cmd, rest, 1)
        x, y = _parse_coords(rest[0])
        tap(serial, x, y)
        return {"cmd": cmd, "tapped": {"x": x, "y": y}}

    if cmd == "type":
        _expect_argc(cmd, rest, 1)
        adb(serial, "shell", "input", "text", _encode_for_input(rest[0]))
        return {"cmd": cmd, "typed": rest[0]}

    if cmd == "clear-and-type":
        _expect_argc(cmd, rest, 2)
        result = _clear_and_type(serial, rest[0], rest[1])
        return {"cmd": cmd, **result}

    if cmd in {"key", "press"}:
        _expect_argc(cmd, rest, 1)
        kc = _resolve_keycode(rest[0])
        adb(serial, "shell", "input", "keyevent", kc)
        return {"cmd": cmd, "pressed": kc}

    if cmd == "keys":
        if not rest:
            raise _ActFail("keys: expected at least one keycode")
        kcs = [_resolve_keycode(k) for k in rest]
        adb(serial, "shell", "input", "keyevent", *kcs)
        return {"cmd": cmd, "pressed": kcs}

    if cmd == "paste":
        adb(serial, "shell", "input", "keyevent", "KEYCODE_PASTE")
        return {"cmd": cmd, "pressed": "KEYCODE_PASTE"}

    if cmd == "paste-newline":
        adb(serial, "shell", "input", "keyevent", "KEYCODE_ENTER", "KEYCODE_PASTE")
        return {"cmd": cmd, "pressed": ["KEYCODE_ENTER", "KEYCODE_PASTE"]}

    if cmd == "back":
        adb(serial, "shell", "input", "keyevent", "KEYCODE_BACK")
        return {"cmd": cmd, "pressed": "KEYCODE_BACK"}

    if cmd == "enter":
        adb(serial, "shell", "input", "keyevent", "KEYCODE_ENTER")
        return {"cmd": cmd, "pressed": "KEYCODE_ENTER"}

    if cmd in {"expect", "wait-for"}:
        _expect_argc(cmd, rest, 1)
        ok, last_exc = _poll_for_any(serial, rest[0], max_attempts=expect_poll)
        if not ok:
            reason = f"{cmd} {rest[0]!r}: not visible after {expect_poll * 0.5:.1f}s"
            if last_exc is not None:
                reason += f" (last dump error: {type(last_exc).__name__}: {last_exc})"
            raise _ActFail(reason)
        return {"cmd": cmd, "visible": True, "query": rest[0]}

    if cmd == "sleep":
        _expect_argc(cmd, rest, 1)
        secs = float(rest[0])
        time.sleep(secs)
        return {"cmd": cmd, "slept_s": secs}

    if cmd == "screenshot":
        _expect_argc(cmd, rest, 1)
        if not SCREENSHOT_SH.exists():
            raise _ActFail(f"screenshot.sh not found at {SCREENSHOT_SH}")
        proc = subprocess.run(
            [str(SCREENSHOT_SH), serial, rest[0]],
            capture_output=True, text=True,
        )
        if proc.returncode != 0:
            raise _ActFail(f"screenshot failed: {(proc.stderr or proc.stdout).strip()}")
        return {"cmd": cmd, "saved": rest[0]}

    if cmd == "swipe":
        if not rest:
            raise _ActFail("swipe: expected direction")
        direction = rest[0]
        if direction not in {"up", "down", "left", "right"}:
            raise _ActFail(f"swipe: bad direction {direction!r}")
        distance = int(rest[1]) if len(rest) > 1 else 800
        _do_swipe(serial, direction, distance=distance)
        return {"cmd": cmd, "direction": direction}

    if cmd in {"scroll-to", "scroll-to-and-tap"}:
        _expect_argc(cmd, rest, 1)
        target, source, scrolls, reason = _scroll_to(serial, rest[0])
        if not target:
            raise _ActFail(
                f"{cmd} {rest[0]!r}: not found after {scrolls} scroll(s) ({reason})"
            )
        result: dict[str, Any] = {
            "cmd": cmd, "matched_via": source, "scrolls": scrolls,
            "element": target.to_dict(),
        }
        if cmd == "scroll-to-and-tap":
            tap(serial, *target.center)
            result["tapped"] = True
        return result

    if cmd == "long-press":
        _expect_argc(cmd, rest, 1)
        x, y = _parse_coords(rest[0])
        duration = int(rest[1]) if len(rest) > 1 else 800
        adb(serial, "shell", "input", "swipe",
            str(x), str(y), str(x), str(y), str(duration))
        return {"cmd": cmd, "at": [x, y], "duration_ms": duration}

    if cmd == "done":
        return {"cmd": cmd}

    raise _ActFail(f"unknown command {cmd!r} — see `act --help`")


def _expect_argc(cmd: str, rest: list[str], n: int) -> None:
    if len(rest) < n:
        raise _ActFail(f"{cmd}: expected {n} argument(s), got {len(rest)}")


# ---------- IME visibility detection ----------

def _ime_state(serial: str) -> dict[str, Any]:
    """Detect whether the soft keyboard (IME) is currently shown.

    Returns `{"shown": bool, "top_y": int | None}`. `top_y` is the device-pixel
    y coordinate where the IME's top edge sits — elements with `bounds.top >=
    top_y` are visually occluded by the keyboard even though they're still
    present in the uiautomator dump.

    Detection sources:
      - Boolean: `dumpsys input_method | grep mInputShown=true`. The IME
        framework's authoritative signal; reliable across Android versions.
      - Bound: `dumpsys window` exposes the IME control's `mInsetsHint=
        Insets{...,bottom=N}` where N is the IME height in pixels. Combined
        with screen height we get `top_y = screen_h - N`.

    Best-effort: if either dumpsys call fails or the regex misses, we degrade
    to `{"shown": False, "top_y": None}` (or `{"shown": True, "top_y": None}`
    when the boolean said yes but bounds didn't parse). The caller is expected
    to handle each case."""
    try:
        ime_proc = adb(serial, "shell", "dumpsys", "input_method", check=False)
        ime_out = ime_proc.stdout
    except Exception:
        return {"shown": False, "top_y": None}
    if "mInputShown=true" not in ime_out:
        return {"shown": False, "top_y": None}

    top_y: int | None = None
    try:
        win_proc = adb(serial, "shell", "dumpsys", "window", check=False)
        win_out = win_proc.stdout
        # The IME's InsetsSourceControl reports the keyboard's height in pixels
        # as `mInsetsHint=Insets{left=0, top=0, right=0, bottom=N}`. We want
        # the entry tagged `mType=ime`; other inset sources (statusBars,
        # navigationBars) also have InsetsHint but with different mType.
        for m in re.finditer(
            r"mType=ime\b[^\n]*?mInsetsHint=Insets\{[^}]*bottom=(\d+)",
            win_out,
        ):
            inset_h = int(m.group(1))
            if inset_h > 0:
                sw, sh = _screen_size(serial)
                top_y = sh - inset_h
                break
    except Exception:
        pass

    return {"shown": True, "top_y": top_y}


# ---------- summary: region-categorized elements ----------

def cmd_summary(args: argparse.Namespace) -> int:
    """Compact per-region listing of visible elements. Cuts the dump down to the
    handful of lines the agent actually needs to read.

    Each line is prefixed with the matched-field tag (`t:` text, `d:` desc,
    `i:` resource-id) so the agent picks the right `tap-by-*` primitive on
    first try. With the new fallback behaviour (tap-by-text → desc), the tag is
    advisory rather than load-bearing — but it still saves a round trip when
    you're scanning by eye."""
    xml = fetch_dump(args.serial)
    elements = parse_dump(xml)
    screen_h = max((e.bounds[3] for e in elements), default=2000)
    top_cutoff = 350
    bottom_cutoff = screen_h - 300

    # IME visibility: uiautomator's dump returns ALL elements in the app's view
    # tree, even those covered by the keyboard. Without this signal an agent
    # taps a row visible-in-dump that is in reality occluded — the tap hits the
    # keyboard (inserting a stray key into the focused field) AND lands on the
    # row's z-stacked-below sibling, neither outcome correct. Banner up top,
    # `(behind-IME)` suffix per row when we know the IME's top y.
    ime = _ime_state(args.serial)

    # Collect labelless checkable elements (Compose Switch / Checkbox surface as
    # bare `android.view.View` nodes with `checkable="true"` and no text/desc).
    # We pair each by y-band onto the labeled row it belongs to so the summary
    # can suffix "[ON]" / "[OFF]" without showing the bare toggle as a separate
    # mystery row.
    bare_toggles = [
        e for e in elements
        if e.checkable and not (e.text or e.content_desc or _useful_id(e.resource_id))
    ]

    def find_paired_toggle(label: Element) -> Element | None:
        lx_center = (label.bounds[0] + label.bounds[2]) // 2
        ly_center = (label.bounds[1] + label.bounds[3]) // 2
        for t in bare_toggles:
            ty_center = (t.bounds[1] + t.bounds[3]) // 2
            # Same row (y-band ±60px) AND toggle is to the right of the label.
            if abs(ty_center - ly_center) <= 60 and t.bounds[0] > lx_center:
                return t
        return None

    top: list[Element] = []
    bottom: list[Element] = []
    content: list[Element] = []
    for e in elements:
        if not (e.text or e.content_desc or _useful_id(e.resource_id)):
            continue
        if e.bounds[3] <= top_cutoff:
            top.append(e)
        elif e.bounds[1] >= bottom_cutoff:
            bottom.append(e)
        else:
            content.append(e)

    def render(region: str, items: list[Element]) -> None:
        if not items:
            return
        print(f"== {region} ({len(items)}) ==")
        for e in items:
            if e.text:
                tag, label = "t", e.text
            elif e.content_desc:
                tag, label = "d", e.content_desc
            else:
                tag, label = "i", e.resource_id.split("/")[-1]
            cx, cy = e.center
            if e.checkable:
                suffix = f"  [{'ON' if e.checked else 'OFF'}]"
            else:
                paired = find_paired_toggle(e)
                if paired:
                    tx, ty = paired.center
                    # The label's center is shown as (cx,cy) on this line, but tapping
                    # the label has been observed to silently miss (Compose row's
                    # clickable region doesn't always cover the TextView bounds).
                    # The Switch's center is the reliable tap target — surface it so
                    # the agent uses tap-by-coords there instead of tap-by-text on
                    # the label.
                    suffix = f"  [{'ON' if paired.checked else 'OFF'}]  toggle:({tx},{ty})"
                else:
                    suffix = ""
            if ime["shown"] and ime["top_y"] is not None and e.bounds[1] >= ime["top_y"]:
                suffix += "  (behind-IME)"
            print(f"  {tag}: ({cx},{cy})  {label}{suffix}")
        print()

    if ime["shown"]:
        if ime["top_y"] is not None:
            print(
                f"== IME UP (top y={ime['top_y']}) — rows with y >= {ime['top_y']} "
                "are occluded by the keyboard; tap them and you hit the keyboard "
                "instead. Dismiss with `back` first. ==\n"
            )
        else:
            print(
                "== IME UP — soft keyboard is visible; rows below the visible UI "
                "area may be occluded. Dismiss with `back` before tapping. ==\n"
            )

    render("TOP", top)
    render("CONTENT", content)
    render("BOTTOM", bottom)
    return 0


def _useful_id(rid: str) -> bool:
    if not rid:
        return False
    if rid in {"android:id/content"} or rid.endswith(":id/action_bar_root"):
        return False
    return True


# ---------- input encoding ----------

def _encode_for_input(text: str) -> str:
    """Encode text for `adb shell input text`.

    Two concerns layered on each other:
    - Android's `input text` reads `%s` as a space; everything else is sent
      literally. URL-style `%XX` is NOT decoded — only the `%s` convention is
      supported.
    - `adb shell <args>` concatenates the args and runs them through the
      device's `/system/bin/sh`, so shell metacharacters in the text (`;`,
      `&`, `|`, `$`, backticks, etc.) WILL be interpreted on the device side.
      Wrap the encoded payload in single quotes and escape nested single
      quotes to keep the device shell from splitting commands.

    Non-ASCII delivery still depends on the device's keyboard layout."""
    encoded = text.replace(" ", "%s")
    encoded = encoded.replace("'", "'\\''")
    return f"'{encoded}'"


# ---------- orientation ----------

_ORIENTATION_LABELS = {
    0: "portrait",
    1: "landscape",
    2: "reverse-portrait",
    3: "reverse-landscape",
}
_ORIENTATION_BY_LABEL = {v: k for k, v in _ORIENTATION_LABELS.items()}


def _orientation_label(n: int) -> str:
    return _ORIENTATION_LABELS.get(n, f"unknown({n})")


def _parse_orientation(s: str) -> int:
    s = s.strip().lower()
    if s in {"0", "1", "2", "3"}:
        return int(s)
    if s in _ORIENTATION_BY_LABEL:
        return _ORIENTATION_BY_LABEL[s]
    raise SystemExit(
        f"orientation must be 0|1|2|3 or one of {sorted(_ORIENTATION_BY_LABEL)}; got {s!r}"
    )


def cmd_orientation_get(args: argparse.Namespace) -> int:
    """On a fresh emulator image `user_rotation` may be unset → `settings get`
    returns the literal "null". Default to 0 (portrait) and mark `unset: true`
    so the caller can tell explicit-portrait apart from never-configured."""
    proc = adb(args.serial, "shell", "settings", "get", "system", "user_rotation")
    raw = proc.stdout.strip()
    unset = raw in {"", "null"}
    if unset:
        n = 0
    else:
        try:
            n = int(raw)
        except ValueError:
            raise SystemExit(f"could not parse user_rotation: {raw!r}")
    payload = {"rotation": n, "label": _orientation_label(n)}
    if unset:
        payload["unset"] = True
    print(json.dumps({"orientation": payload}))
    return 0


def cmd_orientation_set(args: argparse.Namespace) -> int:
    n = _parse_orientation(args.rotation)
    adb(args.serial, "shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb(args.serial, "shell", "settings", "put", "system", "user_rotation", str(n))
    print(json.dumps({"orientation": {
        "rotation": n,
        "label": _orientation_label(n),
        "auto_rotate_disabled": True,
    }}))
    return 0


# ---------- gestures ----------

def cmd_long_press(args: argparse.Namespace) -> int:
    x, y = _parse_coords(args.coords)
    duration = args.duration_ms
    adb(args.serial, "shell", "input", "swipe",
        str(x), str(y), str(x), str(y), str(duration))
    print(json.dumps({"long_press": {"x": x, "y": y, "duration_ms": duration}}))
    return 0


def cmd_double_tap(args: argparse.Namespace) -> int:
    x, y = _parse_coords(args.coords)
    gap_ms = args.gap_ms
    tap(args.serial, x, y)
    time.sleep(gap_ms / 1000)
    tap(args.serial, x, y)
    print(json.dumps({"double_tap": {"x": x, "y": y, "gap_ms": gap_ms}}))
    return 0


def cmd_screen_size(args: argparse.Namespace) -> int:
    w, h = _screen_size(args.serial)
    print(json.dumps({"screen_size": {"width": w, "height": h}}))
    return 0


# ---------- screen recording ----------

def _record_state_path() -> Path:
    base = os.environ.get("XDG_CACHE_HOME") or str(Path.home() / ".cache")
    return Path(base) / "metronavlab-verify-on-device" / "record-state.json"


def cmd_record_start(args: argparse.Namespace) -> int:
    state_path = _record_state_path()
    if state_path.exists():
        raise SystemExit(
            f"recording already in progress (state file: {state_path}); "
            "run `record-stop` first or delete the state file"
        )

    max_seconds = args.max_seconds
    remote_path = f"/sdcard/_verify_record_{int(time.time())}.mp4"

    cmd = ["screenrecord", "--time-limit", str(max_seconds)]
    if args.size:
        cmd.extend(["--size", args.size])
    if args.bit_rate:
        cmd.extend(["--bit-rate", str(args.bit_rate)])
    cmd.append(remote_path)

    subprocess.Popen(
        ["adb", "-s", args.serial, "shell", *cmd],
        start_new_session=True,
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )

    device_pid: int | None = None
    for _ in range(30):
        time.sleep(0.1)
        proc = adb(args.serial, "shell", "pidof", "screenrecord", check=False)
        pid_str = proc.stdout.strip().split()
        if pid_str:
            device_pid = int(pid_str[0])
            break
    if device_pid is None:
        raise SystemExit("screenrecord did not start on device within 3s")

    state = {
        "serial": args.serial,
        "device_pid": device_pid,
        "remote_path": remote_path,
        "output_path": args.output_path,
        "max_seconds": max_seconds,
    }
    state_path.parent.mkdir(parents=True, exist_ok=True)
    state_path.write_text(json.dumps(state))

    print(json.dumps({"record": {
        "status": "started",
        "remote_path": remote_path,
        "output_path": args.output_path,
        "max_seconds": max_seconds,
    }}))
    return 0


def cmd_record_stop(args: argparse.Namespace) -> int:
    state_path = _record_state_path()
    if not state_path.exists():
        raise SystemExit(f"no recording in progress (no state file at {state_path})")
    state = json.loads(state_path.read_text())
    serial = state["serial"]

    adb(serial, "shell", "kill", "-INT", str(state["device_pid"]), check=False)

    for _ in range(60):
        time.sleep(0.1)
        proc = adb(serial, "shell", "pidof", "screenrecord", check=False)
        if not proc.stdout.strip():
            break

    out_path = Path(state["output_path"])
    out_path.parent.mkdir(parents=True, exist_ok=True)
    adb(serial, "pull", state["remote_path"], str(out_path))
    adb(serial, "shell", "rm", state["remote_path"], check=False)
    state_path.unlink()

    size_bytes = out_path.stat().st_size if out_path.exists() else 0
    print(json.dumps({"record": {
        "status": "stopped",
        "output_path": str(out_path),
        "size_bytes": size_bytes,
    }}))
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="On-device UI helpers (uiautomator-backed)")
    parser.add_argument("serial", help="adb device serial")
    sub = parser.add_subparsers(dest="command", required=True)

    sub.add_parser("dump", help="JSON dump of visible elements").set_defaults(func=cmd_dump)

    p = sub.add_parser("find", help="Locate by id, text, or contentDescription")
    p.add_argument("query")
    p.set_defaults(func=cmd_find)

    p = sub.add_parser("tap", help="Tap first match across text → desc → id")
    p.add_argument("query")
    p.set_defaults(func=cmd_tap)

    p = sub.add_parser("tap-by-id", help="Tap by Compose testTag / Android resource-id")
    p.add_argument("id")
    p.set_defaults(func=cmd_tap_by_id)

    p = sub.add_parser("tap-by-text", help="Tap by text; falls back to contentDescription")
    p.add_argument("text")
    p.set_defaults(func=cmd_tap_by_text)

    p = sub.add_parser("tap-by-desc", help="Tap by contentDescription; falls back to text")
    p.add_argument("desc")
    p.set_defaults(func=cmd_tap_by_desc)

    p = sub.add_parser("tap-by-coords", help='Tap exact pixel coords ("x,y"). For labelless icons.')
    p.add_argument("coords")
    p.set_defaults(func=cmd_tap_by_coords)

    p = sub.add_parser("long-press", help='Long-press at "x,y" for --duration-ms.')
    p.add_argument("coords")
    p.add_argument("--duration-ms", type=int, default=800)
    p.set_defaults(func=cmd_long_press)

    p = sub.add_parser("double-tap", help='Double-tap at "x,y" with --gap-ms between taps.')
    p.add_argument("coords")
    p.add_argument("--gap-ms", type=int, default=60)
    p.set_defaults(func=cmd_double_tap)

    p = sub.add_parser("swipe", help="Swipe in a direction; defaults to screen-center origin.")
    p.add_argument("direction", choices=["up", "down", "left", "right"])
    p.add_argument("--distance", type=int, default=800)
    p.add_argument("--from", dest="from_coords", help='Origin "x,y" (default: center).')
    p.set_defaults(func=cmd_swipe)

    def _add_scroll_args(parser: argparse.ArgumentParser) -> None:
        parser.add_argument("query", help="Target text / desc / id substring.")
        parser.add_argument("--direction", choices=["up", "down", "left", "right"],
                            default="up",
                            help='Swipe direction. "up" reveals items below (default).')
        parser.add_argument("--max-scrolls", type=int, default=10,
                            help="Maximum scroll attempts before giving up (default 10).")
        parser.add_argument("--from", dest="from_coords",
                            help='Swipe origin "x,y" — use to scroll inside a specific '
                                 'container (e.g. inside a bottom sheet whose scrim covers '
                                 'the screen center).')

    p = sub.add_parser(
        "scroll-to",
        help="Swipe until the target appears in text/desc/id, or scrolling stops making progress.",
    )
    _add_scroll_args(p)
    p.set_defaults(func=cmd_scroll_to)

    p = sub.add_parser(
        "scroll-to-and-tap",
        help="Same as scroll-to, then tap the matched element. The high-value combo for list items.",
    )
    _add_scroll_args(p)
    p.set_defaults(func=cmd_scroll_to_and_tap)

    p = sub.add_parser(
        "press",
        help="Press a key. Accepts KEYCODE_X, bare X, or short aliases "
             "(paste, move-end, copy, tab, space, ...).",
    )
    p.add_argument("key")
    p.set_defaults(func=cmd_press)

    p = sub.add_parser(
        "keys",
        help="Send multiple keyevents in a single adb call.",
    )
    p.add_argument("keys", nargs="+")
    p.set_defaults(func=cmd_keys)

    sub.add_parser("paste", help="KEYCODE_PASTE at the focused field.").set_defaults(func=cmd_paste)
    sub.add_parser(
        "paste-newline",
        help='ENTER then PASTE. Default for "append at end of body" — the lesson '
             "from a previous run where pasting inline ran the highlight into the body text.",
    ).set_defaults(func=cmd_paste_newline)

    p = sub.add_parser("type", help="Type text into the focused field.")
    p.add_argument("text")
    p.add_argument("--submit", action="store_true",
                   help="Press ENTER after typing (e.g. to submit a search field).")
    p.set_defaults(func=cmd_type)

    p = sub.add_parser(
        "clear-and-type",
        help="Replace existing text in an EditText (focus → MOVE_END → DEL ×N → type).",
    )
    p.add_argument("query", help="Field locator (text / desc / id substring).")
    p.add_argument("text", help="New text to replace the existing content with.")
    p.set_defaults(func=cmd_clear_and_type)

    sub.add_parser("screen-size",
                   help="Print device screen size in pixels.").set_defaults(func=cmd_screen_size)

    sub.add_parser("orientation-get",
                   help="Print current user_rotation as {0..3} + label.").set_defaults(
                       func=cmd_orientation_get)

    p = sub.add_parser("orientation-set",
                       help="Set user_rotation. Always disables auto-rotate.")
    p.add_argument("rotation",
                   help="0|1|2|3 or portrait|landscape|reverse-portrait|reverse-landscape")
    p.set_defaults(func=cmd_orientation_set)

    p = sub.add_parser("record-start",
                       help="Start screenrecord. Writes a state file; pair with `record-stop`.")
    p.add_argument("output_path", help="Local output path for the .mp4")
    p.add_argument("--max-seconds", type=int, default=180,
                   help="Hard cap (Android maxes out at 180s per recording).")
    p.add_argument("--size", help='Recording size, e.g. "720x1280".')
    p.add_argument("--bit-rate", type=int, help="Bit rate in bits/s.")
    p.set_defaults(func=cmd_record_start)

    sub.add_parser("record-stop",
                   help="Stop the recording started by `record-start`.").set_defaults(
                       func=cmd_record_stop)

    p = sub.add_parser(
        "focus",
        help="Print mCurrentFocus / mFocusedApp.",
    )
    p.set_defaults(func=cmd_focus)

    p = sub.add_parser(
        "wait-for",
        help="Poll the dump until <query> appears in text / desc / id.",
    )
    p.add_argument("query")
    p.add_argument("--timeout-s", type=float, default=5.0,
                   help="Polling deadline in seconds (default 5).")
    p.set_defaults(func=cmd_wait_for)

    p = sub.add_parser(
        "screen",
        help='"Where am I" snapshot — current Activity + TOP + BOTTOM regions.',
    )
    p.set_defaults(func=cmd_screen)

    p = sub.add_parser(
        "route",
        help='[legacy] Chain taps with `expect` per hop. Use `act` for new scripts.',
    )
    p.add_argument("--spec", required=True, help='Inline JSON, file path, or "-" for stdin')
    p.add_argument("--expect-poll", type=int, default=10,
                   help="Poll attempts (×0.5s) for each `expect` (default 10 = ~5s).")
    p.set_defaults(func=cmd_route)

    p = sub.add_parser(
        "act",
        help="Multi-step DSL: tap / type / keys / paste / expect / wait / screenshot.",
        epilog=_ACT_HELP,
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    p.add_argument("--script", required=True,
                   help='Path to a script file, "-" for stdin, or inline script text.')
    p.add_argument("--expect-poll", type=int, default=10,
                   help="Poll attempts (×0.5s) per `expect` (default 10 = ~5s).")
    p.add_argument("--verbose", action="store_true",
                   help="Emit per-step JSON to stderr as the script runs.")
    p.set_defaults(func=cmd_act)

    p = sub.add_parser(
        "summary",
        help="Compact TOP/CONTENT/BOTTOM listing with t:/d:/i: tags per row.",
    )
    p.set_defaults(func=cmd_summary)

    args = parser.parse_args()
    try:
        return args.func(args)
    except subprocess.CalledProcessError as e:
        print(f"adb error: {e.stderr}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
