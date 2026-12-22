#!/usr/bin/env python3
"""Print a file as GitHub Actions annotations so it can be read through the REST API.

Usage: annotate.py LEVEL TITLE FILE [--base64] [--tail] [--max-chunks N]
"""
import base64
import sys

CHUNK = 60000


def escape(text: str) -> str:
    return text.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")


def main() -> None:
    args = sys.argv[1:]
    as_base64 = "--base64" in args
    keep_tail = "--tail" in args
    max_chunks = 9
    if "--max-chunks" in args:
        max_chunks = int(args[args.index("--max-chunks") + 1])
    level, title, path = args[0], args[1], args[2]

    with open(path, "rb") as handle:
        raw = handle.read()
    text = base64.b64encode(raw).decode() if as_base64 else raw.decode("utf-8", "replace")

    pieces = [text[i:i + CHUNK] for i in range(0, len(text), CHUNK)] or [""]
    if len(pieces) > max_chunks:
        pieces = pieces[-max_chunks:] if keep_tail else pieces[:max_chunks]

    for index, piece in enumerate(pieces):
        print(f"::{level} title={title} [{index + 1}/{len(pieces)}]::{escape(piece)}")


if __name__ == "__main__":
    main()
