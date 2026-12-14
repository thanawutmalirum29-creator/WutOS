#!/usr/bin/env python3
"""Fetch only Wut Browser's independently signed, public stable APK for Cuttlefish."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import urllib.request

REPO = 'thanawutmalirum29-creator/Wut-Browser'
CERT = 'ed720ec7c91be313ee8ea4bc401e82aa1229abacd2353de7ebea0f49164aed71'
BASELINE = 'f6f43b64e6b72125a3cb1258d91ad94797913534bb5a7e34a2e24249b400284d'
PACKAGE = 'dev.wut.browser'


def require(condition, message):
    if not condition:
        raise ValueError(message)


def version_tuple(name):
    require(re.fullmatch(r'(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)', name), 'Invalid stable version')
    return tuple(map(int, name.split('.')))


def select(release):
    require(not release['draft'] and not release['prerelease'] and release['published_at'], 'Not stable')
    tag = release['tag_name']
    require(tag.startswith('v'), 'Expected a version tag')
    name = tag[1:]
    require(version_tuple(name) >= (0, 1, 8), 'Earlier than the audited baseline')
    filename = f'wut-browser-{name}.apk'
    items = [a for a in release['assets'] if a['name'] == filename and a['state'] == 'uploaded']
    require(len(items) == 1, 'Expected a single universal APK')
    item = items[0]
    url = f'https://github.com/{REPO}/releases/download/{tag}/{filename}'
    require(item['browser_download_url'] == url, 'Unexpected release origin')
    require(0 < item['size'] <= 256 * 1024 * 1024, 'Unexpected asset size')
    require(re.fullmatch(r'sha256:[0-9a-f]{64}', item.get('digest') or ''), 'Missing GitHub asset digest')
    sha = item['digest'][7:]
    require(name != '0.1.8' or sha == BASELINE, 'Baseline changed')
    return name, url, sha, item['size']


def get(url):
    req = urllib.request.Request(url, headers={'User-Agent': 'WutOS-release-verifier/1'})
    token = os.environ.get("WUT_RELEASE_READ_TOKEN")
    if token and url.startswith(f"https://api.github.com/repos/{REPO}/releases/"):
        # Shared CI addresses exhaust the anonymous API quota. Never forward this to an asset host.
        req.add_unredirected_header("Authorization", "Bearer " + token)
    stream = urllib.request.urlopen(req, timeout=90)
    require(stream.geturl().startswith('https://'), 'HTTPS required')
    return stream


def inspect(tools, apk):
    def run(command, *args):
        return subprocess.check_output([str(tools / command), *args, str(apk)], text=True)
    signature = run('apksigner', 'verify', '--print-certs')
    require(re.findall(r'^Signer #\d+ certificate SHA-256 digest: (\w+)$', signature, re.M) == [CERT],
            'Unexpected signer. Review upstream rotation before changing the trust anchor.')
    run('zipalign', '-c', '-p', '4')
    info = run('aapt', 'dump', 'badging')
    app = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'", info, re.M)
    require(app and app[1] == PACKAGE and 'application-debuggable' not in info, 'Not a release of Wut Browser')
    sdk = re.search(r"^sdkVersion:'(\d+)'", info, re.M)
    require(sdk and int(sdk[1]) <= 37 and 'launchable-activity:' in info, 'Incompatible with this image')
    require("native-code:" not in info or "'x86_64'" in info.split("native-code:")[-1].splitlines()[0],
            'Missing x86_64 support')
    return app[3], int(app[2])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--tag', help='Pin a stable release for reproducible builds, e.g. v0.1.8')
    args = parser.parse_args()
    if args.tag:
        require(args.tag.startswith('v') and version_tuple(args.tag[1:]) >= (0, 1, 8), 'Invalid tag')
    endpoint = 'tags/' + args.tag if args.tag else 'latest'
    with get(f'https://api.github.com/repos/{REPO}/releases/{endpoint}') as source:
        name, url, expected, size = select(json.loads(source.read(2 * 1024 * 1024)))
    require(not args.tag or args.tag == 'v' + name, 'Tag mismatch')
    sdk = os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT']
    tools = Path(sdk) / 'build-tools/36.0.0'
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.output.parent) as folder:
        apk = Path(folder) / 'browser.apk'
        digest = hashlib.sha256()
        with get(url) as source, apk.open('wb') as out:
            while chunk := source.read(262144):
                require(out.tell() + len(chunk) <= size, 'Oversize APK')
                digest.update(chunk)
                out.write(chunk)
        require(apk.stat().st_size == size and digest.hexdigest() == expected, 'Digest or size mismatch')
        version, code = inspect(tools, apk)
        require(name == version and (code == 9 if version == '0.1.8' else code > 9), 'Version mismatch')
        if args.output.exists():
            old, previous = inspect(tools, args.output)
            require(code > previous and version_tuple(name) > version_tuple(old) or
                    code == previous and hashlib.sha256(args.output.read_bytes()).hexdigest() == expected,
                    'Refusing downgrade or reuse of an existing version code')
        apk.replace(args.output)
    print(json.dumps(dict(package=PACKAGE, version=name, code=code, sha256=expected, signer=CERT, source=url)))


if __name__ == '__main__':
    main()
