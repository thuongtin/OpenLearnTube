#!/usr/bin/env python3
"""Convert a private, quiescent, already extracted app snapshot to a local OLTR v1 document."""
import argparse
import hashlib
import math
import os
from pathlib import Path
import sqlite3
import struct
import sys

TABLES = [
    ("Bookmark", "id,title", "ss", "id"),
    ("Lesson", "id,title,position,opened", "ssii", "id"),
    ("CaptionTrack", "source,language,auto,format", "ssis", "source,language"),
    ("Cue", "source,language,ordinal,start,end,text", "ssiiis", "source,language,ordinal"),
    ("Card", "id,source,title,start,end,sentence,lo,hi,gloss,createdDay", "issiisiisi", "id"),
    ("ReviewState", "card,due,streak,days,ease,revision", "iiiidi", "card"),
    ("ReviewEvent", "id,card,revision,quality,day,at", "iiiiii", "id"),
    ("OfflinePack", "source,kind,directory,title", "ssss", "source,kind"),
]
LIMIT = 4 * 1024 * 1024
HEADER = b"OLTR\x01\x02"


def require(ok):
    if not ok:
        raise ValueError("Unsupported snapshot")


def convert(root, output):
    # Only these known non-learning system files and SQLite sidecars may be omitted.
    allowed = {"databases/study.db", "databases/study.db-wal", "databases/study.db-shm",
               "files/profileinstaller_profileWrittenFor_lastUpdateTime.dat","files/profileInstalled"}
    require(root.is_dir() and not root.is_symlink())
    for f in root.rglob("*"):
        require(not f.is_symlink())
        if not f.is_dir():
            require(f.is_file() and f.relative_to(root).as_posix() in allowed)
    db = sqlite3.connect((root/"databases/study.db").resolve().as_uri()+"?mode=ro", uri=True)
    try:
        db.execute("PRAGMA trusted_schema=OFF")
        db.execute("BEGIN")
        require(db.execute("PRAGMA user_version").fetchone() == (2,))
        require(db.execute("SELECT identity_hash FROM room_master_table WHERE id=42").fetchone()
                == ("ae459a6d96fea250671f0e1f0f18642f",))
        require(db.execute("PRAGMA integrity_check(1)").fetchall() == [("ok",)])
        require(db.execute("PRAGMA foreign_key_check").fetchone() is None)
        names = {r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
        models = {t[0] for t in TABLES}
        require(models <= names <= models | {"android_metadata", "room_master_table", "sqlite_sequence"})
        require(db.execute("SELECT 1 FROM sqlite_master WHERE type IN ('view','trigger') LIMIT 1").fetchone() is None)
        body = bytearray()
        counts = []
        for table, cols, types, order in TABLES:
            require([c[1] for c in db.execute("PRAGMA table_info("+table+")")] == cols.split(","))
            n, = db.execute("SELECT count(*) FROM "+table).fetchone()
            counts.append(n)
            require(sum(counts) <= 20000 and (table != "OfflinePack" or n == 0))
            body.extend(struct.pack(">i", n))
            for values in db.execute("SELECT "+cols+" FROM "+table+" ORDER BY "+order):
                for kind, val in zip(types, values, strict=True):
                    if kind == "s":
                        require(type(val) is str and len(val) <= 65536)
                        b = val.encode("utf-8")
                        require(len(b) <= 65536)
                        body.extend(struct.pack(">i", len(b)) + b)
                    elif kind == "i":
                        require(type(val) is int)
                        body.extend(struct.pack(">q", val))
                    else:
                        require(type(val) is float and math.isfinite(val))
                        body.extend(struct.pack(">d", val))
                    require(len(body) <= LIMIT)
    finally:
        db.close()
    digest = hashlib.sha256(body).digest()
    fd = os.open(output, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    try:
        with os.fdopen(fd, "wb") as f:
            f.write(HEADER + digest + body)
    except BaseException:
        output.unlink()
        raise
    return counts, digest.hex()


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("private_snapshot", type=Path)
    cli.add_argument("new_document", type=Path)
    args = cli.parse_args()
    try:
        counts, checksum = convert(args.private_snapshot, args.new_document)
    except (ValueError, OSError, sqlite3.Error, OverflowError):
        sys.exit("Conversion refused; check snapshot format, unsupported items, limits and output path.")
    print("Tables:", ",".join(f"{t[0]}={n}" for t,n in zip(TABLES, counts)), "\nSHA-256:", checksum)
