"""Offline checks for the transition from signed artifact to reviewed release."""
import hashlib
from pathlib import Path
import tempfile
import unittest

from scripts.candidate import identity, source
from scripts.release import NAME, REPO


class CandidateTests(unittest.TestCase):
    def setUp(self):
        self.run = dict(id=71, repository={'full_name': REPO}, head_repository={'full_name': REPO},
                        head_branch='main', head_sha='a' * 40, path='.github/workflows/apk.yml',
                        event='workflow_dispatch', status='completed', conclusion='success')
        self.jobs = [dict(name=job, conclusion='success') for job in ('build', 'sign', 'android')]
        self.artifacts = [dict(name='signed-candidate', id=90, expired=False),
                          dict(name='unsigned', id=30, expired=False)]

    def read(self, path):
        return {'actions/runs/71': self.run,
                'actions/runs/71/jobs?filter=latest&per_page=100': dict(total_count=3, jobs=self.jobs),
                'actions/runs/71/artifacts?per_page=100': dict(total_count=2, artifacts=self.artifacts)}[path]

    def test_origin(self):
        self.assertEqual(source('71', 'a' * 40, self.read), 90)
        for invalid in ('', '-1', '0', '71/other', '71\n'):
            self.assertRaises(ValueError, source, invalid, 'a' * 40, self.read)
        for field, wrong in dict(id=8, head_repository={'full_name': 'fork'}, head_sha='b' * 40,
                                 head_branch='feature', repository={'full_name': 'other'},
                                 path='.github/workflows/other.yml', event='pull_request',
                                 conclusion='failure', status='in_progress').items():
            with self.subTest(field=field):
                self.assertRaises(ValueError, source, '71', 'a' * 40, lambda _: dict(self.run, **{field: wrong}))

    def test_requires_signed_android_success_and_unique_artifact(self):
        for job in self.jobs:
            job['conclusion'] = 'skipped'
            self.assertRaises(ValueError, source, '71', 'a' * 40, self.read)
            job['conclusion'] = 'success'
        self.artifacts[0]['expired'] = True
        self.assertRaises(ValueError, source, '71', 'a' * 40, self.read)
        self.artifacts[0]['expired'] = False
        self.artifacts[1]['name'] = 'signed-candidate'
        self.assertRaises(ValueError, source, '71', 'a' * 40, self.read)
        self.artifacts.pop()
        self.assertRaises(ValueError, source, '71', 'a' * 40, self.read)

    def test_exact_reviewed_file_and_strict_identity(self):
        with tempfile.TemporaryDirectory() as temp:
            build = Path(temp)
            digest = hashlib.sha256(b'candidate').hexdigest()
            (build / NAME).write_bytes(b'candidate')
            check = build / (NAME + '.sha256')
            check.write_text(f'{digest}  {NAME}\n')
            claim = build / 'candidate.txt'
            cert = 'f' * 64
            claim.write_text(f'0.2.0\n{cert}\n')
            self.assertEqual(identity(build, digest), ('0.2.0', cert))
            self.assertRaises(ValueError, identity, build, 'c' * 64)
            for bad in ('0.2.0\n' + cert + '\ncode=5', '0.2.0\nabc', '0.2.0-beta\n' + cert):
                claim.write_text(bad)
                self.assertRaises(ValueError, identity, build, digest)
            claim.write_text(f'0.2.0\n{cert}\n')
            (build / NAME).write_bytes(b'modified')
            self.assertRaises(ValueError, identity, build, digest)
            (build / NAME).write_bytes(b'candidate')
            check.write_text(f'{digest}  other.apk\n')
            self.assertRaises(ValueError, identity, build, digest)
