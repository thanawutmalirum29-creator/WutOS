#!/usr/bin/env python3
"""Fail on unexpected privileges, exports, dependencies or missing translations."""
import re
from pathlib import Path
from xml.etree import ElementTree as ET
import importlib.util
import json

app = Path('apps/launcher')
manifest = ET.parse(app / 'AndroidManifest.xml')
ns = '{http://schemas.android.com/apk/res/android}'
perms = {x.get(ns + 'name').removeprefix('android.permission.') for x in manifest.findall('uses-permission')}
assert perms == {'ACCESS_NETWORK_STATE', 'USE_BIOMETRIC', 'INTERNET', 'REQUEST_INSTALL_PACKAGES',
                 'POST_NOTIFICATIONS', 'RECEIVE_BOOT_COMPLETED'}, perms
application = manifest.find('application')
assert application.get(ns + 'usesCleartextTraffic') == 'false'
assert application.get(ns + 'allowBackup') == 'false'
exports = {x.get(ns + 'name'): x.get(ns + 'permission') for x in application if x.get(ns + 'exported') == 'true'}
assert exports == {'.HomeActivity': None, '.WutKeyboard': 'android.permission.BIND_INPUT_METHOD',
                   '.UpdateJob': 'android.permission.BIND_JOB_SERVICE'}, exports
assert not any(p for p in app.rglob('*') if p.suffix in {'.jar','.aar','.so','.keystore','.jks','.p12'})
for path in app.rglob('*.java'):
    text = path.read_text()
    if not path.name.startswith('Update'):
        assert not re.search(r'(openConnection\(|java\.net\.(URL|Socket)|HttpURLConnection|android\.app\.DownloadManager)', text), path
    if path.name.startswith(('Keyboard','WutKeyboard')):
        assert not re.search(r'android\.util\.Log|System\.out|\.getPrimaryClip\(|Update(Source|Job)|android\.webkit', text), path
for path in Path('.github/workflows').glob('*.yml'):
    for action in re.findall(r'uses:\s*(\S+)', path.read_text()):
        assert re.search(r'@[0-9a-f]{40}$', action), action
for path in (app / 'res/values').glob('*.xml'):
    def names(folder):
        file = app / 'res' / folder / path.name
        return {x.get('name'): len(x) for x in ET.parse(file).getroot()
                if x.tag in ('string', 'string-array','plurals') and x.get('translatable') != 'false'} if file.exists() else {}
    assert names('values') == names('values-th'), path

spec = importlib.util.spec_from_file_location('browser', 'scripts/browser-release.py')
browser = importlib.util.module_from_spec(spec)
spec.loader.exec_module(browser)
url = f'https://github.com/{browser.REPO}/releases/download/v0.1.8/wut-browser-0.1.8.apk'
asset = dict(name='wut-browser-0.1.8.apk', state='uploaded', size=12964301,
             browser_download_url=url, digest='sha256:' + browser.BASELINE)
base = dict(draft=False, prerelease=False, published_at='2026-12-13', tag_name='v0.1.8', assets=[asset])
assert browser.select(base)[2] == browser.BASELINE
for bad in [dict(prerelease=True), dict(draft=True), dict(tag_name='v0.1.7'),
            dict(assets=[asset, asset]), dict(assets=[dict(asset, browser_download_url=url+'?x')]),
            dict(assets=[dict(asset, digest='sha256:'+'0'*64)])]:
    try:
        browser.select(dict(base, **bad))
    except ValueError:
        continue
    raise AssertionError('Invalid release accepted')
policy = (app/'src/dev/wut/os/UpdatePolicy.java').read_text()
assert browser.CERT in policy and browser.BASELINE in policy
print('Manifest, dependency, keyboard, locale and stable release checks passed.')
