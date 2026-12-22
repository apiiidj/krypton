#!/usr/bin/env python3
"""Upload files as unreferenced git blobs and announce their SHAs as annotations.

Nothing is committed: the blobs are only reachable by SHA through the REST API, which
lets logs and screenshots be read back without artifact storage.

Usage: ci_report.py FILE [FILE ...]
"""
import base64
import json
import os
import sys
import urllib.request


def upload(path: str) -> str:
    with open(path, "rb") as handle:
        payload = {"content": base64.b64encode(handle.read()).decode(), "encoding": "base64"}
    request = urllib.request.Request(
        f"{os.environ['GITHUB_API_URL']}/repos/{os.environ['GITHUB_REPOSITORY']}/git/blobs",
        data=json.dumps(payload).encode(),
        headers={
            "Authorization": f"Bearer {os.environ['GITHUB_TOKEN']}",
            "Accept": "application/vnd.github+json",
        },
        method="POST",
    )
    with urllib.request.urlopen(request) as response:
        return json.load(response)["sha"]


def main() -> None:
    entries = []
    for path in sys.argv[1:]:
        if not os.path.isfile(path):
            continue
        try:
            entries.append(f"{upload(path)} {os.path.getsize(path)} {os.path.basename(path)}")
        except Exception as error:  # reporting must never fail the build
            entries.append(f"upload-failed {path}: {error}")
    if entries:
        print("::notice title=ci-blobs::" + "%0A".join(entries))


if __name__ == "__main__":
    main()
