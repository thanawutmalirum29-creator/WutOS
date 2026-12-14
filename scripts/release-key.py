#!/usr/bin/env python3
"""Create, check or provision the WutOS release key on a trusted Linux workstation."""
import argparse
import base64
import getpass
import hashlib
import json
import os
from pathlib import Path
import stat
import subprocess
import sys
import tempfile
import warnings
from urllib.parse import quote

REPO = 'thanawutmalirum29-creator/WutOS'
ENVIRONMENT = 'wutos-signing'
API = f'repos/{REPO}/environments/{ENVIRONMENT}'
STORE = 'WUT_KEYSTORE_B64'
PASSWORD = 'WUT_STORE_PASSWORD'
PIN = 'WUT_CERT_SHA256'


def require(condition, message):
    if not condition:
        raise ValueError(message)


def private_path(path, *, new=False):
    directory = path.parent.resolve(strict=True)
    path = directory / path.name
    for parent in (directory, *directory.parents):
        require(not (parent / '.git').exists(), 'Choose a location outside any Git checkout.')
    info = directory.stat()
    require(info.st_uid == os.getuid() and not info.st_mode & 0o077,
            'Use your own private directory (mode 0700).')
    require(path.suffix == '.p12' and not path.is_symlink(), 'Expected a .p12 file without symlinks.')
    if new:
        require(not path.exists(), 'Refusing to replace an existing file.')
    else:
        info = path.stat()
        require(stat.S_ISREG(info.st_mode) and info.st_uid == os.getuid() and not info.st_mode & 0o077,
                'Use your own private keystore file (mode 0600).')
    return path


def keytool(path, password, *args):
    # The password goes through a pipe. Capture and discard tool diagnostics on failure.
    command = ['keytool', *args, '-keystore', str(path), '-alias', 'wutos',
               '-storetype', 'PKCS12', '-storepass:file', '/dev/stdin']
    return subprocess.run(command, input=password + b'\n', capture_output=True, check=True).stdout


def fingerprint(path, password):
    # Sign a local request to exercise private-key recovery. Never submit the request.
    keytool(path, password, '-certreq')
    return hashlib.sha256(keytool(path, password, '-exportcert')).hexdigest()


def create(path, password):
    path = private_path(path, new=True)
    with tempfile.TemporaryDirectory(dir=path.parent) as temp:
        generated = Path(temp) / 'wutos.p12'
        keytool(generated, password, '-genkeypair', '-keyalg', 'RSA', '-keysize', '4096',
                '-validity', '18250', '-dname', 'CN=WutOS APK Edition')
        generated.chmod(0o600)
        pin = fingerprint(generated, password)
        os.link(generated, path)  # Atomic and fails even if another process created the file.
    return pin


def verify(path, backup, password):
    path, backup = private_path(path), private_path(backup)
    require(not path.samefile(backup), 'Supply a separate backup copy.')
    data = path.read_bytes()
    require(data == backup.read_bytes(), 'Restore mismatch. Check both files before proceeding.')
    return data, fingerprint(backup, password)


def gh(*args, data=b''):
    env = dict(os.environ, GH_HOST='github.com', GH_PROMPT_DISABLED='1')
    env.pop('GH_DEBUG', None)
    return subprocess.run(['gh', *args], input=data, env=env, capture_output=True, check=True).stdout


def audit(store, backup=None):
    # A failed/partial inventory must never be treated as an empty inventory.
    default = Path.home() / '.local/share/wutos/wutos.p12'
    for path in (store, default, backup):
        if path is None:
            continue
        try:
            path.lstat()
        except FileNotFoundError:
            continue
        raise ValueError('Store or backup already exists. Recover and verify it instead of creating a key.')
    require(not any(os.environ.get(k) for k in (STORE, PASSWORD, PIN, 'WUT_KEYSTORE')),
            'Signing configuration detected. Check the existing key first.')

    def inventory(endpoint, group):
        response = json.loads(gh('api', f'repos/{REPO}/{endpoint}?per_page=100',
                                 '--jq', '{total_count, names: [.' + group + '[].name]}'))
        names = response['names']
        require(isinstance(names, list) and len(names) == response['total_count']
                and all(isinstance(n, str) and n for n in names),
                'Incomplete GitHub inventory. Review all pages before proceeding.')
        return names

    def check_scope(scope):
        for group in ('secrets', 'variables'):
            names = inventory(scope + '/' + group, group)
            require(not {STORE, PASSWORD, PIN, 'WUT_KEYSTORE', 'WUT_ALIAS', 'WUT_KEY_PASSWORD'}
                    .intersection(name.upper() for name in names),
                    'Signing configuration found on GitHub. Recover it before any changes.')

    check_scope('actions')
    for env in inventory('environments', 'environments'):
        check_scope('environments/' + quote(env, safe=''))
    pages = gh('api', '--paginate', f'repos/{REPO}/releases?per_page=100',
               '--jq', '[.[] | {draft, prerelease}]').splitlines()
    require(pages, 'Could not check release history.')
    for page in pages:
        releases = json.loads(page)
        require(isinstance(releases, list) and all(r['prerelease'] is True and r['draft'] is False
                for r in releases), 'An existing draft or stable release needs manual verification.')
    print('No known signing entries found. Check offline copies and other maintainers too.')


def provision(data, password, pin):
    # No environment creation or policy changes. Never fall back to repository secrets.
    environment = json.loads(gh('api', API))
    branch_rule = environment.get('deployment_branch_policy') or {}
    require(branch_rule.get('custom_branch_policies') is True,
            'Enable selected branches and tags for wutos-signing.')
    policies = json.loads(gh('api', API + '/deployment-branch-policies'))
    require(policies['total_count'] == 1 and
            [(p['type'], p['name']) for p in policies['branch_policies']] == [('branch', 'main')],
            'Restrict wutos-signing to the main branch only before provisioning.')
    secrets = json.loads(gh('api', API + '/secrets?per_page=100'))
    require(secrets['total_count'] == len(secrets['secrets']) and
            not {STORE, PASSWORD}.intersection(s['name'].upper() for s in secrets['secrets']),
            'Cannot rule out existing signing secrets. Check the environment manually.')
    # POST creates the public pin only if absent, reserving the environment before either
    # secret is written. After any partial failure, stop for manual recovery.
    gh('api', '--method', 'POST', API + '/variables', '-f', f'name={PIN}', '-f', f'value={pin}')
    for name, value in [(STORE, base64.b64encode(data)), (PASSWORD, password)]:
        gh('secret', 'set', name, '--env', ENVIRONMENT, '--repo', REPO, data=value)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest='action', required=True)
    check = commands.add_parser('audit', help='Read-only check for prior signing material')
    check.add_argument('store', type=Path, nargs='?', default=Path.home() / '.local/share/wutos/wutos.p12')
    check.add_argument('backup', type=Path, nargs='?')
    for action in ('create', 'verify', 'provision'):
        command = commands.add_parser(action)
        command.add_argument('store', type=Path)
        if action != 'create':
            command.add_argument('backup', type=Path)
    args = parser.parse_args()
    os.umask(0o077)
    warnings.simplefilter('error', getpass.GetPassWarning)
    if args.action == 'audit':
        audit(args.store, args.backup)
        return
    if args.action == 'create':
        audit(args.store)
        require(input('Checked offline backups and other maintainers? Type CREATE to continue: ')
                == 'CREATE', 'Canceled.')
    password = getpass.getpass('PKCS12 password: ')
    require(24 <= len(password) <= 128 and password.isascii() and password.isprintable()
            and ' ' not in password, 'Use 24–128 printable ASCII characters without spaces.')
    if args.action == 'create':
        require(password == getpass.getpass('Repeat password: '), 'Passwords differ.')
        pin = create(args.store, password.encode())
    else:
        data, pin = verify(args.store, args.backup, password.encode())
    print('WutOS certificate SHA-256', pin)
    if args.action == 'provision':
        require(input(f'Type {ENVIRONMENT} to provision {REPO}: ') == ENVIRONMENT, 'Canceled.')
        provision(data, password.encode(), pin)
        print('Provisioned', REPO, ENVIRONMENT)


if __name__ == '__main__':
    try:
        main()
    except (ValueError, OSError, KeyError, TypeError, getpass.GetPassWarning, EOFError) as error:
        sys.exit(str(error))
    except subprocess.CalledProcessError as error:
        if error.cmd[0] == 'gh':
            sys.exit('GitHub check or write failed. Do not create a replacement key. See docs/signing.md.')
        sys.exit('Key operation failed. Check the password and original store. See docs/signing.md.')
