#!/usr/bin/env python3
"""Cut a release: read the version, run the suite, build the signed APK, tag, ship it.

    python scripts/release.py                    # release the version in .version
    python scripts/release.py 2026.11.28.01      # write .version first, then release
    python scripts/release.py --dry-run          # show the plan, change nothing

Versions are YYYY.MM.DD.XX — the calendar date plus a per-day build counter that
starts at 00 — matching the coins repo. .version is the source of truth: bump it
before releasing (the argument form does it for you). versionCode is
year*1000000 + month*10000 + day*100 + build, so it rises with every release.
The release APK must be signed: signing needs release.keystore and
keystore.properties at the repo root. Pushes main and the tag, then creates a
GitHub release named after the version with saudagar-<version>.apk attached.
"""

import argparse
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
GRADLE_FILE = ROOT / "app" / "build.gradle.kts"
VERSION_FILE = ROOT / ".version"
APK_BUILT = ROOT / "app" / "build" / "outputs" / "apk" / "release" / "app-release.apk"


def run(cmd, check=True, capture=False):
    print("+", " ".join(str(c) for c in cmd))
    result = subprocess.run(
        [str(c) for c in cmd],
        cwd=ROOT,
        capture_output=capture,
        text=capture,
    )
    if check and result.returncode != 0:
        if capture:
            print(result.stdout)
            print(result.stderr, file=sys.stderr)
        sys.exit(f"command failed: {' '.join(str(c) for c in cmd)}")
    return result


def parse_version(text):
    match = re.fullmatch(r"(\d{4})\.(\d{2})\.(\d{2})\.(\d{2})", text)
    if not match:
        sys.exit(f"version must be YYYY.MM.DD.XX, got {text!r}")
    year, month, day, build = (int(part) for part in match.groups())
    if not 1 <= month <= 12 or not 1 <= day <= 31 or build > 99:
        sys.exit("bad date or build counter in version")
    return year, month, day, build


def version_code(year, month, day, build):
    code = year * 1_000_000 + month * 10_000 + day * 100 + build
    if code > 2_147_483_647:
        sys.exit("computed versionCode overflows Android's range")
    return code


def file_version():
    if not VERSION_FILE.exists():
        sys.exit(f"no {VERSION_FILE.name} — create it as YYYY.MM.DD.XX or pass the version")
    return VERSION_FILE.read_text().strip()


def current_version():
    source = GRADLE_FILE.read_text()
    code = re.search(r"versionCode = (\d+)", source)
    name = re.search(r'versionName = "([^"]+)"', source)
    if not code or not name:
        sys.exit("could not read versionCode/versionName from app/build.gradle.kts")
    return int(code.group(1)), name.group(1)


def bump_version(version, code):
    VERSION_FILE.write_text(version + "\n")
    source = GRADLE_FILE.read_text()
    source = re.sub(r"versionCode = \d+", f"versionCode = {code}", source, count=1)
    source = re.sub(r'versionName = "[^"]+"', f'versionName = "{version}"', source, count=1)
    GRADLE_FILE.write_text(source)


def previous_tag():
    result = run(["git", "tag", "--sort=-v:refname"], capture=True)
    tags = result.stdout.split()
    return tags[0] if tags else None


def release_notes(version, since_tag):
    log = run(
        ["git", "log", "--format=- %s", f"{since_tag}..HEAD"] if since_tag else
        ["git", "log", "--format=- %s", "-20"],
        capture=True,
    )
    commits = log.stdout.strip() or "- Maintenance release"
    lines = [
        f"Saudagar {version}: an offline trading game of trains and cities, India 2000.",
        "",
        "Sideload the attached APK — no ads, no permissions, no network.",
        "",
        "### Changes",
        "",
        commits,
    ]
    if since_tag:
        lines.append("")
        lines.append(f"Full history: {since_tag}...v{version}")
    return "\n".join(lines)


def sdk_dir():
    local = ROOT / "local.properties"
    if local.exists():
        for line in local.read_text().splitlines():
            if line.startswith("sdk.dir="):
                return Path(line.split("=", 1)[1])
    return Path.home() / "Library" / "Android" / "sdk"


def apk_is_signed(apk):
    tools = sdk_dir() / "build-tools"
    candidates = sorted(tools.glob("*/apksigner"), reverse=True) if tools.exists() else []
    apksigner = candidates[0] if candidates else "apksigner"
    result = subprocess.run(
        [str(apksigner), "verify", "--print-certs", str(apk)],
        capture_output=True,
        text=True,
    )
    return result.returncode == 0 and "Signer #1 certificate" in result.stdout


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("version", nargs="?", help="YYYY.MM.DD.XX — written to .version first")
    parser.add_argument("--dry-run", action="store_true", help="show the plan and stop")
    parser.add_argument(
        "--allow-unsigned", action="store_true",
        help="ship the APK even if no signing key was found (updates will not install over signed copies)",
    )
    args = parser.parse_args()

    version = args.version or file_version()
    year, month, day, build = parse_version(version)
    code = version_code(year, month, day, build)
    old_code, old_name = current_version()
    if code <= old_code:
        sys.exit(f"version {version} (code {code}) must beat the current {old_name} (code {old_code})")

    tag = f"v{version}"
    if run(["git", "rev-parse", "-q", "--verify", f"refs/tags/{tag}"],
           check=False, capture=True).returncode == 0:
        sys.exit(f"tag {tag} already exists — bump the build counter in .version")
    out_dir = ROOT / "build" / "releases"
    apk = out_dir / f"saudagar-{version}.apk"
    since = previous_tag()
    dirty = run(["git", "status", "--porcelain"], capture=True).stdout.strip()
    print(f"plan: {old_name} (code {old_code}) -> {version} (code {code}), tag {tag}")
    print(f"      apk -> {apk}, release on GitHub, notes since {since or 'the start'}")
    if args.dry_run:
        return
    if dirty:
        sys.exit("worktree is dirty — commit or stash before releasing")
    run(["git", "fetch", "--tags"])

    print("\n== tests ==")
    run(["./gradlew", "test"])
    bump_version(version, code)
    print("\n== build ==")
    run(["./gradlew", ":app:assembleRelease"])
    if not APK_BUILT.exists():
        sys.exit(f"expected {APK_BUILT}")
    if not apk_is_signed(APK_BUILT):
        if not args.allow_unsigned:
            sys.exit(
                "the APK is unsigned — release.keystore/keystore.properties are missing or "
                "misread. Refusing to ship an update no signed copy can install over "
                "(pass --allow-unsigned to ship anyway)",
            )
        print("warning: shipping an unsigned APK")
    out_dir.mkdir(parents=True, exist_ok=True)
    apk.write_bytes(APK_BUILT.read_bytes())

    print("\n== tag and push ==")
    run(["git", "add", str(GRADLE_FILE.relative_to(ROOT)), str(VERSION_FILE.relative_to(ROOT))])
    run(["git", "commit", "-m", f"Saudagar {version}"])
    run(["git", "tag", tag])
    run(["git", "push", "origin", "main", tag])

    print("\n== GitHub release ==")
    notes = release_notes(version, since)
    run([
        "gh", "release", "create", tag, str(apk),
        "--title", f"Saudagar {version}",
        "--notes", notes,
    ])
    print(f"\nshipped {tag} — {apk} is attached to the release and kept locally too")


if __name__ == "__main__":
    main()
