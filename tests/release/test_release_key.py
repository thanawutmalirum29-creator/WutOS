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


if __name__ == '__main__':
    unittest.main()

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
