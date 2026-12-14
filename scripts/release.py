"""Verify a signed candidate and stage the previous stable APK for an Android upgrade test."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

REPO = "thanawutmalirum29-creator/WutOS"
NAME = "WutOS.apk"
BUILD = Path("build")


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def version(name):
    require(re.fullmatch(r"(?:0|[1-9][0-9]{0,7})(?:\.(?:0|[1-9][0-9]{0,7})){2}", name),
            "Expected a numeric version compatible with Update Center")
    return tuple(map(int, name.split(".")))


def inspect(apk, expected_version, cert):
    tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/36.0.0"

    def run(cmd, *args):
        return subprocess.check_output([tools / cmd, *args, apk], text=True)

    require(re.fullmatch("[a-f0-9]{64}", cert), "Missing certificate pin")
    result = run("apksigner", "verify", "--verbose", "--print-certs")
    require(re.findall(r"^Signer #\d+ certificate SHA-256 digest: (\w+)$", result, re.M) == [cert]
            and "CN=WutOS test only" not in result, "Untrusted signing key")
    for scheme in ("v2", "v3"):
        require(re.search(rf"^Verified using {scheme} scheme .*: true$", result, re.M), scheme)
    run("zipalign", "-c", "-p", "4")
    info = run("aapt", "dump", "badging")
    identity = re.search(r"^package: name='dev\.wut\.os' versionCode='([0-9]+)' versionName='([^']+)'", info, re.M)
    require(identity and identity[2] == expected_version and "application-debuggable" not in info
            and "sdkVersion:'26'" in info and "launchable-activity:" in info, "Unexpected WutOS APK")
    return int(identity[1])


def baseline(releases, candidate):
    require(version(candidate) > (0, 1, 1), "Version already used for a preview")
    previous = []
    for release in releases:
        tag = release["tag_name"]
        require(tag != "v" + candidate, "Existing release or draft")
        if release["prerelease"] or release["draft"]:
            continue
        require(release["published_at"] and tag.startswith("v"), "Unknown public release")
        previous.append((version(tag[1:]), tag, release["assets"]))
    if not previous:
        return None
    number, tag, assets = max(previous, key=lambda item: item[0])
    require(number < version(candidate), "Refusing rollback")
    matches = [a for a in assets if a["name"] == NAME]
    require(len(matches) == 1, "Missing or ambiguous previous APK")
    asset = matches[0]
    require(asset["state"] == "uploaded" and 0 < asset["size"] <= 256 * 1024 * 1024
            and asset["browser_download_url"] == f"https://github.com/{REPO}/releases/download/{tag}/{NAME}"
            and re.fullmatch("sha256:[0-9a-f]{64}", asset.get("digest") or ""), "Bad previous asset")
    return tag, asset


def main():
    candidate = os.environ["RELEASE_VERSION"]
    cert = os.environ["RELEASE_CERT"]
    code = inspect(BUILD / NAME, candidate, cert)
    pages = subprocess.check_output(
        ["gh", "api", "--paginate", f"repos/{REPO}/releases?per_page=100", "--jq", ".[] | @json"])
    previous = baseline([json.loads(line) for line in pages.splitlines()], candidate)
    floor = 2
    if previous:
        tag, asset = previous
        path = BUILD / "previous.apk"
        subprocess.run(["gh", "release", "download", tag, "--repo", REPO, "--pattern", NAME,
                        "--output", path], check=True)
        require(path.stat().st_size == asset["size"]
                and hashlib.sha256(path.read_bytes()).hexdigest() == asset["digest"][7:], "Previous APK changed")
        floor = max(floor, inspect(path, tag[1:], cert))
    require(floor < code <= 2100000000, "versionCode must increase")
    print(f"Verified {candidate} ({code}) against code {floor} and signing certificate {cert}")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
        print(f"code={code}", file=out)
        print(f"upgrade={str(bool(previous)).lower()}", file=out)


if __name__ == "__main__":
    main()
