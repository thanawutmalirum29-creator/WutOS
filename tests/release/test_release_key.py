"""Offline release-key tests. GitHub is always mocked."""
import base64
import importlib.util
import json
from pathlib import Path
import secrets
import shutil
import subprocess
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('release_key', ROOT / 'scripts/release-key.py')
key = importlib.util.module_from_spec(spec)
spec.loader.exec_module(key)


class KeyTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.store = Path(directory.name) / 'wutos.p12'
        self.backup = self.store.with_name('restore.p12')

    def test_offline_restore(self):
        password = secrets.token_hex(24).encode()
        pin = key.create(self.store, password)
        self.assertRegex(pin, '^[a-f0-9]{64}$')
        self.assertEqual(self.store.stat().st_mode & 0o777, 0o600)
        with self.assertRaises(ValueError):
            key.create(self.store, password)
        shutil.copy(self.store, self.backup)
        self.assertEqual(key.verify(self.store, self.backup, password)[1], pin)
        with self.assertRaises(subprocess.CalledProcessError):
            key.verify(self.store, self.backup, b'wrong')
        self.backup.write_bytes(b'corrupt')
        with self.assertRaises(ValueError):
            key.verify(self.store, self.backup, password)

    def test_reject_checkout_link_and_exposed_files(self):
        self.store.touch(mode=0o600)
        self.backup.hardlink_to(self.store)
        with self.assertRaises(ValueError):
            key.verify(self.store, self.backup, b'')
        self.backup.unlink()
        self.backup.symlink_to(self.store)
        with self.assertRaises(ValueError):
            key.private_path(self.backup)
        self.store.chmod(0o644)
        with self.assertRaises(ValueError):
            key.private_path(self.store)
        (self.store.parent / '.git').touch()
        with self.assertRaisesRegex(ValueError, 'checkout'):
            key.private_path(self.store)


class ProvisionTests(unittest.TestCase):
    environment = b'{"deployment_branch_policy":{"custom_branch_policies":true}}'
    policy = b'{"total_count":1,"branch_policies":[{"type":"branch","name":"main"}]}'
    empty = b'{"total_count":0,"secrets":[]}'

    def test_create_pin_before_upload_and_only_pass_secrets_via_stdin(self):
        with patch.object(key, 'gh', side_effect=[self.environment, self.policy, self.empty, b'', b'', b'']) as gh:
            key.provision(b'data', b'password', 'a' * 64)
        pin, store, password = gh.call_args_list[-3:]
        self.assertEqual(pin.args[:4], ('api', '--method', 'POST', key.API + '/variables'))
        for call, name, value in [(store, key.STORE, base64.b64encode(b'data')),
                                  (password, key.PASSWORD, b'password')]:
            self.assertEqual(call.args, ('secret', 'set', name, '--env', 'wutos-signing',
                                         '--repo', 'thanawutmalirum29-creator/WutOS'))
            self.assertEqual(call.kwargs, {'data': value})

    def test_stop_on_unsafe_environment_or_existing_secret(self):
        with patch.object(key, 'gh', return_value=b'{}') as gh, self.assertRaises(ValueError):
            key.provision(b'', b'', '')
        self.assertEqual(gh.call_count, 1)
        for policy in (b'{"total_count":0,"branch_policies":[]}', self.policy.replace(b'"branch"', b'"tag"')):
            with patch.object(key, 'gh', side_effect=[self.environment, policy]) as gh, self.assertRaises(ValueError):
                key.provision(b'', b'', '')
            self.assertEqual(gh.call_count, 2)
        for name in (key.STORE, key.PASSWORD):
            existing = json.dumps(dict(total_count=1, secrets=[{'name': name}]))
            with patch.object(key, 'gh', side_effect=[self.environment, self.policy, existing]) as gh, self.assertRaises(ValueError):
                key.provision(b'', b'', '')
            self.assertEqual(gh.call_count, 3)

    def test_existing_pin_or_failed_creation_stops_both_writes(self):
        error = subprocess.CalledProcessError(1, ['gh'])
        with patch.object(key, 'gh', side_effect=[self.environment, self.policy, self.empty, error]) as gh:
            with self.assertRaises(subprocess.CalledProcessError):
                key.provision(b'', b'', '')
        self.assertEqual(gh.call_count, 4)


class AuditTests(unittest.TestCase):
    empty = b'{"total_count":0,"names":[]}'
    environment = b'{"total_count":1,"names":["wutos-signing"]}'
    previews = b'[{"draft":false,"prerelease":true}]'

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.path = Path(directory.name) / 'wutos.p12'
        for change in (patch.object(Path, 'home', return_value=self.path.parent),
                       patch.dict('os.environ', {}, clear=True)):
            change.start()
            self.addCleanup(change.stop)

    def test_only_reads_names_and_release_flags(self):
        with patch.object(key, 'gh', side_effect=[self.empty, self.empty, self.environment,
                                                self.empty, self.empty, self.previews]) as gh:
            key.audit(self.path)
        self.assertEqual(gh.call_count, 6)
        for call in gh.call_args_list:
            self.assertEqual(call.args[0], 'api')
            self.assertIn('--jq', call.args)
            self.assertNotIn('--method', call.args)
            self.assertFalse(call.kwargs)

    def test_refuses_local_store_and_backup_without_reading_them(self):
        self.path.touch()
        with patch.object(key, 'gh') as gh:
            with self.assertRaises(ValueError):
                key.audit(self.path)
            with self.assertRaises(ValueError):
                key.audit(self.path.with_name('other.p12'), self.path)
            gh.assert_not_called()

    def test_rejects_partial_or_existing_state_and_any_stable_or_draft(self):
        present = b'{"total_count":1,"names":["wut_cert_sha256"]}'
        for replies in ([present], [self.empty, present], [b'{"total_count":101,"names":[]}'],
                        [self.empty, self.empty, self.environment, present],
                        [self.empty, self.empty, self.environment, self.empty, present],
                        [self.empty] * 3 + [b'[{"draft":true,"prerelease":true}]'],
                        [self.empty] * 3 + [self.previews + b'\n[{"draft":false,"prerelease":false}]']):
            with patch.object(key, 'gh', side_effect=replies), self.assertRaises(ValueError):
                key.audit(self.path)

    def test_denied_api_never_prompts_or_generates(self):
        error = subprocess.CalledProcessError(1, ['gh'])
        with patch('sys.argv', ['release-key.py', 'create', str(self.path)]), \
                patch.object(key, 'gh', side_effect=error), patch.object(key, 'create') as create, \
                patch.object(key.getpass, 'getpass') as prompt, self.assertRaises(subprocess.CalledProcessError):
            key.main()
        create.assert_not_called()
        prompt.assert_not_called()


class SetupTests(unittest.TestCase):
    def setUp(self):
        root = tempfile.TemporaryDirectory()
        self.addCleanup(root.cleanup)
        self.home = Path(root.name)
        self.disk = self.home / 'offline'
        self.disk.mkdir()
        self.store = self.home / '.local/share/wutos/wutos.p12'
        self.copy = self.disk / 'wutos/wutos.p12'
        for change in (patch.object(Path, 'home', return_value=self.home),
                       patch.dict('os.environ', {}, clear=True),
                       patch('builtins.print'),
                       patch('sys.stdin.isatty', return_value=True),
                       patch('sys.stderr.isatty', return_value=True)):
            change.start()
            self.addCleanup(change.stop)

    def test_initial_setup_and_verified_retry(self):
        clean = [AuditTests.empty] * 3 + [AuditTests.previews]
        present = [AuditTests.empty] * 2 + [AuditTests.environment] + [AuditTests.empty] * 2 + [
            AuditTests.previews]
        safe = [ProvisionTests.environment, ProvisionTests.policy]
        upload = safe + [ProvisionTests.empty, b'', b'', b'']
        password = secrets.token_hex(24)
        replies = [b'true'] + clean * 2 + [b'', b''] + upload
        with patch.object(key, 'gh', side_effect=replies) as gh, \
                patch.object(key, 'check_disk', return_value=5), \
                patch.object(key.getpass, 'getpass', return_value=password), \
                patch('builtins.input', side_effect=['CREATE', key.ENVIRONMENT]):
            key.setup(self.disk)
        put, rule = gh.call_args_list[-8:-6]
        self.assertEqual(put.args[:4], ('api', '--method', 'PUT', key.API))
        self.assertEqual(json.loads(put.kwargs['data']), {'deployment_branch_policy': {
            'custom_branch_policies': True, 'protected_branches': False}})
        self.assertIn('type=branch', rule.args)
        self.assertIn('name=main', rule.args)
        self.assertEqual(self.copy.read_bytes(), self.store.read_bytes())
        self.assertEqual(self.copy.stat().st_mode & 0o777, 0o600)
        self.assertFalse(self.copy.samefile(self.store))
        self.assertEqual(gh.call_args_list[-2].kwargs['data'], base64.b64encode(self.copy.read_bytes()))
        with self.assertRaises(ValueError):
            key.backup_once(self.store, self.copy)
        # A previous setup that stopped before reserving the pin can reuse the same pair.
        replies = [b'true'] + present + safe + present + upload
        with patch.object(key, 'gh', side_effect=replies) as gh, \
                patch.object(key, 'check_disk', return_value=5), patch.object(key, 'create') as create, \
                patch.object(key.getpass, 'getpass', return_value=password), \
                patch('builtins.input', side_effect=[key.ENVIRONMENT]):
            key.setup(self.disk)
        create.assert_not_called()
        self.assertFalse(any('PUT' in call.args for call in gh.call_args_list))

    def test_requires_owner_terminal_and_clean_inventory(self):
        for replies in ([b'false'], [b'true', b'{"total_count":5,"names":[]}'],
                        [b'true'] + [AuditTests.empty] * 2 + [AuditTests.environment] +
                        [AuditTests.empty] * 2 + [AuditTests.previews, b'{}']):
            with patch.object(key, 'gh', side_effect=replies), self.assertRaises(ValueError):
                key.setup(self.disk)
            self.assertFalse(self.store.parent.exists())
        with patch.dict('os.environ', {'CI': 'true'}), patch.object(key, 'gh') as gh, \
                self.assertRaises(ValueError):
            key.setup(self.disk)
        gh.assert_not_called()

    def test_unmounted_local_and_swapped_disks(self):
        self.store.parent.mkdir(parents=True)
        with patch.object(Path, 'is_mount', return_value=False), self.assertRaises(ValueError):
            key.check_disk(self.disk, self.store, self.copy)
        with patch.object(Path, 'is_mount', return_value=True), self.assertRaises(ValueError):
            key.check_disk(self.disk, self.store, self.copy)
        with patch.object(key, 'gh', return_value=b'true'), patch.object(key, 'check_remote', return_value=[]), \
                patch.object(key, 'check_disk', side_effect=[4, 5]), patch.object(key, 'read_password'), \
                patch('builtins.input', return_value='CREATE'), self.assertRaisesRegex(ValueError, 'disk changed'):
            key.setup(self.disk)
        self.assertFalse(self.store.exists())

    def test_backup_without_original_and_remote_race(self):
        self.copy.parent.mkdir(mode=0o700)
        self.copy.touch(mode=0o600)
        with patch.object(key, 'gh', return_value=b'true') as gh, patch.object(key, 'check_remote', return_value=[]), \
                patch.object(key, 'check_disk', return_value=5), self.assertRaisesRegex(ValueError, 'Restore'):
            key.setup(self.disk)
        self.assertFalse(self.store.exists())
        self.store.touch(mode=0o600)
        with patch.object(key, 'gh', return_value=b'true') as gh, \
                patch.object(key, 'check_remote', side_effect=[[], ValueError('changed')]), \
                patch.object(key, 'check_disk', return_value=5), patch.object(key, 'read_password'), \
                patch.object(key, 'verify', return_value=(b'', 'a' * 64)), \
                patch('builtins.input', return_value=key.ENVIRONMENT), self.assertRaisesRegex(ValueError, 'changed'):
            key.setup(self.disk)
        self.assertEqual(gh.call_count, 1)


if __name__ == '__main__':
    unittest.main()
