"""Reverses an mcp-srg.srg file into srg-to-mcp, for mixin refmaps of mods in the dev run.
Usage: python -I srg_to_mcp.py <mcp-srg.srg> <out.srg>"""
import sys

out = []
with open(sys.argv[1], encoding="utf-8") as f:
    for line in f:
        parts = line.split()
        if not parts:
            continue
        kind, rest = parts[0], parts[1:]
        if kind in ("CL:", "FD:", "PK:"):
            out.append(f"{kind} {rest[1]} {rest[0]}")
        elif kind == "MD:":
            out.append(f"{kind} {rest[2]} {rest[3]} {rest[0]} {rest[1]}")
with open(sys.argv[2], "w", encoding="utf-8") as f:
    f.write("\n".join(out) + "\n")
