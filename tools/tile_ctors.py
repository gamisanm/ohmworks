"""Gives every block entity constructor the position and state 1.20 requires, in place.

A constructor Name(args) of a block entity class becomes Name(BlockPos pos, BlockState state, args); its
super(...) or this(...) call gets pos and state first. A class that extends BlockEntity itself passes the
type its block makes: super(ModContent.typeFor(state), pos, state). Idempotent.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "src" / "main" / "java" / "mods" / "ohmworks"
CLASS = re.compile(r'\bclass (\w+)(?:<[^>]*>)?\s+extends\s+([\w.]+)')


def tile_classes(files):
    extends = {}
    for text in files.values():
        for name, parent in CLASS.findall(text):
            extends[name] = parent.rsplit(".", 1)[-1]
    tiles = {"BlockEntity"}
    changed = True
    while changed:
        changed = False
        for name, parent in extends.items():
            if parent in tiles and name not in tiles:
                tiles.add(name)
                changed = True
    tiles.discard("BlockEntity")
    return tiles, extends


def body_start(text, brace):
    """Index after the opening brace and any blank space."""
    i = brace + 1
    while i < len(text) and text[i] in " \t\r\n":
        i += 1
    return i


def fix(text, tiles, extends):
    out = []
    last = 0
    ctor = re.compile(r'(\n[ \t]*(?:public |protected |private )?)(\w+)\(([^()]*)\)\s*\{')
    for m in ctor.finditer(text):
        name, params = m.group(2), m.group(3).strip()
        if name not in tiles or params.startswith("BlockPos pos, BlockState state"):
            continue
        if not re.search(rf'\bclass {name}\b', text):
            continue
        new_params = "BlockPos pos, BlockState state" + (", " + params if params else "")
        out.append(text[last:m.start()])
        out.append(f"{m.group(1)}{name}({new_params}) {{")
        last = m.end()
        start = body_start(text, m.end() - 1)
        call = re.match(r'(super|this)\(', text[start:])
        out.append(text[last:start])
        last = start
        if call:
            out.append(call.group(0))
            close = text[start + len(call.group(0))] == ")"
            parent = extends.get(name)
            if call.group(1) == "super" and parent == "BlockEntity":
                out.append("ModContent.typeFor(state), pos, state" + ("" if close else ", "))
            else:
                out.append("pos, state" + ("" if close else ", "))
            last = start + len(call.group(0))
        else:
            indent = re.search(r'[ \t]*$', text[:start]).group(0)
            parent = extends.get(name)
            first = "super(ModContent.typeFor(state), pos, state);" if parent == "BlockEntity" else "super(pos, state);"
            out.append(first + "\n" + indent)
    out.append(text[last:])
    text = "".join(out)
    for imp in ("import net.minecraft.core.BlockPos;", "import net.minecraft.world.level.block.state.BlockState;",
                "import mods.ohmworks.ModContent;"):
        cls = imp.rsplit(".", 1)[1].rstrip(";")
        if re.search(rf'\b{cls}\b', text) and imp not in text and not text.startswith("package mods.ohmworks;"):
            text = re.sub(r'^(package [\w.]+;\n)', r'\1\n' + imp + "\n", text, count=1, flags=re.M)
    return text


def main():
    files = {p: p.read_text(encoding="utf-8") for p in ROOT.rglob("*.java")}
    tiles, extends = tile_classes(files)
    print("block entity classes:", len(tiles))
    changed = 0
    for path, text in files.items():
        new = fix(text, tiles, extends)
        if new != text:
            path.write_text(new, encoding="utf-8")
            changed += 1
    missing = []
    for path, text in files.items():
        for name, parent in CLASS.findall(text):
            if name in tiles and not re.search(rf'\n[ \t]*(?:public |protected |private )?{name}\(', text):
                missing.append(f"{path.name}:{name}")
    print(f"changed {changed} files; without a constructor: {', '.join(missing) or 'none'}")


if __name__ == "__main__":
    sys.exit(main())
