"""Writes an empty structure template (air only) for GameTests: python -I empty_structure.py <out.nbt> <x> <y> <z>."""
import gzip
import struct
import sys


def name(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def tag_int(key, v):
    return b"\x03" + name(key) + struct.pack(">i", v)


def tag_string(key, v):
    return b"\x08" + name(key) + name(v)


def list_ints(key, values):
    return b"\x09" + name(key) + b"\x03" + struct.pack(">i", len(values)) + b"".join(struct.pack(">i", v) for v in values)


def list_compounds(key, compounds):
    return b"\x09" + name(key) + (b"\x0a" if compounds else b"\x00") + struct.pack(">i", len(compounds)) + b"".join(
        c + b"\x00" for c in compounds)


out, x, y, z = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4])
body = (tag_int("DataVersion", 3465) + list_ints("size", [x, y, z])
        + list_compounds("palette", [tag_string("Name", "minecraft:air")])
        + list_compounds("blocks", []) + list_compounds("entities", []))
root = b"\x0a" + name("") + body + b"\x00"
with gzip.open(out, "wb") as f:
    f.write(root)
