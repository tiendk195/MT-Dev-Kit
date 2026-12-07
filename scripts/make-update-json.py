#!/usr/bin/env python3
"""Generate the in-app update manifest for an MT Dev Kit release.

Reads versionCode/versionName from app/build.gradle.kts, hashes the built
release APK, and writes the JSON the app's update checker expects.
"""
import argparse
import hashlib
import json
import pathlib
import re


def gradle_value(text: str, key: str) -> str:
    match = re.search(rf'{key}\s*=\s*(\d+|"[^"]*")', text)
    if not match:
        raise SystemExit(f"Could not find {key} in app/build.gradle.kts")
    raw = match.group(1)
    return raw.strip('"')


def extract_changelog(text: str, version: str) -> str:
    """Return the bullet lines of CHANGELOG's `## [<version>]` section."""
    lines = text.splitlines()
    start = None
    for index, line in enumerate(lines):
        if line.strip().lower().startswith(f"## [{version.lower()}]"):
            start = index + 1
            break
    if start is None:
        return ""
    bullets = []
    for line in lines[start:]:
        if line.strip().startswith("## "):
            break
        stripped = line.strip()
        if stripped.startswith("- "):
            bullets.append(stripped[2:])
    return "\n".join(bullets)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True)
    parser.add_argument("--repo", required=True, help="owner/name of this repository")
    parser.add_argument("--tag", required=True)
    parser.add_argument("--out", required=True)
    parser.add_argument("--notes", default="MT Dev Kit release.")
    parser.add_argument("--changelog", default="", help="CHANGELOG.md path; its section for the released version replaces --notes")
    args = parser.parse_args()

    gradle = pathlib.Path("app/build.gradle.kts").read_text(encoding="utf-8")
    version_name = gradle_value(gradle, "versionName")
    notes = args.notes
    if args.changelog:
        section = extract_changelog(pathlib.Path(args.changelog).read_text(encoding="utf-8"), version_name)
        if section:
            notes = section
    apk = pathlib.Path(args.apk)
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()

    manifest = {
        "versionCode": int(gradle_value(gradle, "versionCode")),
        "versionName": version_name,
        "notes": notes,
        "artifacts": {
            "online": {
                "url": f"https://github.com/{args.repo}/releases/download/{args.tag}/{apk.name}",
                "sha256": digest,
                "sizeBytes": apk.stat().st_size,
            }
        },
    }
    pathlib.Path(args.out).write_text(
        json.dumps(manifest, indent=2) + "\n", encoding="utf-8"
    )


if __name__ == "__main__":
    main()
