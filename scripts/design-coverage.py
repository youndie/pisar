#!/usr/bin/env python3
"""B-27: every built state that has a design reference has a screenshot fixture.

    python3 scripts/design-coverage.py

A state counts when its screen document (docs/screens/*.md) ticks it in section 1 - `- [x] **State:**`,
the state exists in the code - and names its reference in the `design:` block. Its fixture is a
`@ViddikScreenshot(group = ..., name = ...)` in the app's tests whose `<group>_<name>` is that reference's
stem, the name viddikDesignParity pairs them by. A state that is not built yet needs no fixture; the item
that builds it ticks it, and from then on this check holds it. Stage 5's exit - every designed state has
a passing screenshot test - is this list growing to every state, with viddikVerify green over it.

Exits 1 and names each state that lacks its fixture.
"""
import pathlib
import re
import sys

import yaml

ROOT = pathlib.Path(__file__).resolve().parent.parent
SCREENS = ROOT / "docs" / "screens"
TESTS = ROOT / "app" / "src" / "test"

ANNOTATION = re.compile(r"@ViddikScreenshot\(([^)]*)\)", re.S)
ARGUMENT = re.compile(r'\b(group|name)\s*=\s*"([^"]*)"')
TICKED = re.compile(r"^\s*- \[x\] \*\*`?([A-Za-z0-9]+)`?:?\*\*", re.M)


def stem(group: str, name: str) -> str:
    """viddik's file stem: `<group>_<name>`, anything outside [A-Za-z0-9_.-] as `_`."""
    return re.sub(r"[^A-Za-z0-9_.-]", "_", f"{group}_{name}" if group else name)


def fixtures() -> dict:
    found = {}
    for source in TESTS.rglob("*.kt"):
        for annotation in ANNOTATION.finditer(source.read_text(encoding="utf-8")):
            args = dict(ARGUMENT.findall(annotation.group(1)))
            if "name" in args:
                found[stem(args.get("group", ""), args["name"])] = source.relative_to(ROOT)
    return found


def frontmatter(text: str) -> dict:
    if not text.startswith("---\n"):
        return {}
    return yaml.safe_load(text[4 : text.index("\n---", 4)]) or {}


def main() -> int:
    have = fixtures()
    missing, held = [], 0
    for doc in sorted(SCREENS.glob("*.md")):
        text = doc.read_text(encoding="utf-8")
        design = frontmatter(text).get("design") or {}
        states = {str(k).lower(): v for k, v in (design.get("states") or {}).items()}
        for state in TICKED.findall(text):
            reference = states.get(state.lower())
            if reference is None:
                continue
            if reference in have:
                held += 1
            else:
                missing.append(f"{doc.relative_to(ROOT)}: {state} is built and has the reference {reference}, but no fixture")
    if missing:
        print("\n".join(missing), file=sys.stderr)
        print(f"design coverage: {len(missing)} built state(s) without a screenshot fixture", file=sys.stderr)
        return 1
    print(f"design coverage: {held} built state(s) with a reference, each with its fixture")
    return 0


if __name__ == "__main__":
    sys.exit(main())
