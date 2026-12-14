"""Bind an explicit hardware QA digest to the protected APK Edition run on this main revision."""
import hashlib
import json
import os
import re
import subprocess
import sys

from scripts import release
from scripts.release import BUILD, NAME, REPO, require


def source(run_id, sha, read):
    require(re.fullmatch('[1-9][0-9]{0,18}', run_id), 'Expected the candidate run ID')
    path = f'actions/runs/{run_id}'
    run = read(path)
    require(run['id'] == int(run_id) and run['repository']['full_name'] == REPO
            and run['head_repository']['full_name'] == REPO and run['head_branch'] == 'main'
            and run['head_sha'] == sha and run['path'] == '.github/workflows/apk.yml'
            and run['event'] == 'workflow_dispatch' and run['status'] == 'completed'
            and run['conclusion'] == 'success', 'Expected a successful APK Edition dispatch on this main')
    jobs = read(path + '/jobs?filter=latest&per_page=100')
    require(jobs['total_count'] == len(jobs['jobs']) and
            sorted((j['name'], j['conclusion']) for j in jobs['jobs']) ==
            [('android', 'success'), ('build', 'success'), ('sign', 'success')],
            'Build, signing and Android checks must all have passed')
    artifacts = read(path + '/artifacts?per_page=100')
    found = [a for a in artifacts['artifacts'] if a['name'] == 'signed-candidate']
    require(artifacts['total_count'] == len(artifacts['artifacts']) and len(found) == 1
            and found[0]['expired'] is False and type(found[0]['id']) is int and found[0]['id'] > 0,
            'Expected one retained signed candidate')
    return found[0]['id']


def identity(build, tested):
    require(re.fullmatch('[0-9a-f]{64}', tested)
            and hashlib.sha256((build / NAME).read_bytes()).hexdigest() == tested
            and (build / (NAME + '.sha256')).read_bytes() == f'{tested}  {NAME}\n'.encode(),
            'Candidate must match the exact APK tested on hardware')
    version, cert = (build / 'candidate.txt').read_text(encoding='ascii').splitlines()
    release.version(version)
    require(re.fullmatch('[0-9a-f]{64}', cert), 'Bad signing fingerprint')
    return version, cert


def read(path):
    return json.loads(subprocess.check_output(['gh', 'api', f'repos/{REPO}/{path}']))


def main(action):
    with open(os.environ['GITHUB_OUTPUT'], 'a', encoding='utf-8') as output:
        if action == 'source':
            artifact = source(os.environ['RUN_ID'], os.environ['GITHUB_SHA'], read)
            print(f'artifact={artifact}', file=output)
        elif action == 'verify':
            version, cert = identity(BUILD, os.environ['TESTED_SHA256'])
            os.environ.update(RELEASE_VERSION=version, RELEASE_CERT=cert)
            # Re-check the signer, APK and current release history just before promotion.
            release.main()
            print(f'version={version}', file=output)
            print(f'cert={cert}', file=output)
        else:
            raise ValueError('Use source or verify')


if __name__ == '__main__':
    main(sys.argv[1])
