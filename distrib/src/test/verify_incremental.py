#!/usr/bin/env python3
# Copyright (c) 2026 YOFC IOT and others
# SPDX-License-Identifier: EPL-2.0
"""Exercise both Maven copy steps in a disposable checkout of the local HEAD."""

import argparse
import hashlib
import io
import os
from pathlib import Path
import subprocess
import tarfile
import tempfile
import time
import zipfile


ROOT = Path(__file__).resolve().parents[3]
PROVIDER = 'org.eclipse.kura.container.orchestration.provider'


def nested_jars(bundle):
    with zipfile.ZipFile(io.BytesIO(bundle)) as jar:
        return {name: hashlib.sha256(jar.read(name)).hexdigest()
                for name in jar.namelist() if name.endswith('.jar')}


def check(name, actual, expected):
    different = sorted(k for k in actual.keys() | expected.keys() if actual.get(k) != expected.get(k))
    if different:
        raise RuntimeError(f'{name} mismatched dependencies: {different}')


def exercise(repo, cache):
    provider = repo / 'bundles' / PROVIDER
    staging = repo / 'distrib/target/plugins'
    command = ['mvn', '-B', '-ntp', f'-Dmaven.repo.local={cache}', '-DskipTests=false',
               '-Dmaven.test.skip=false', 'package']
    subprocess.run(command, cwd=repo, check=True)
    private = list((provider / 'target/classes').glob('*.jar'))
    expected = {p.name: hashlib.sha256(p.read_bytes()).hexdigest() for p in private}
    staged = list(staging.glob('*.jar'))
    if not private or not staged:
        raise RuntimeError('Missing private dependencies or Debian staging directory')
    for deb in (repo / 'distrib/target/deb').glob('*.deb'):
        deb.unlink()

    # Replace files rather than writing through possible links into the Maven cache.
    future = time.time() + 86400
    for path in private + staged:
        path.unlink()
        with zipfile.ZipFile(path, 'x') as jar:
            jar.writestr('stale', b'previous build')
        os.utime(path, (future, future))

    subprocess.run(command, cwd=repo, check=True)
    bundle, = (provider / 'target').glob(f'{PROVIDER}-*.jar')
    check('bundle', nested_jars(bundle.read_bytes()), expected)
    dp, = (repo / 'dp/target').glob('*.dp')
    with zipfile.ZipFile(dp) as package:
        name, = [n for n in package.namelist() if n.startswith(PROVIDER + '_') and n.endswith('.jar')]
        check('dp', nested_jars(package.read(name)), expected)

    deb, = (repo / 'distrib/target/deb').glob('*.deb')
    payload = subprocess.check_output(['ar', 'p', str(deb), 'data.tar.gz'])
    with tarfile.open(fileobj=io.BytesIO(payload), mode='r:gz') as package:
        installed = {Path(m.name).name: package.extractfile(m).read()
                     for m in package if m.isfile() and m.name.endswith('.jar')}
    check('deb', nested_jars(installed[bundle.name]), expected)
    for path in staged:
        built, = repo.glob(f'bundles/*/target/{path.name}')
        if installed.get(path.name) != built.read_bytes():
            raise RuntimeError(f'Missing or stale bundle in deb: {path.name}')
    print(f'Incremental build verified {len(expected)} private JARs and {len(installed)} installed bundles')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--maven-repo', type=Path, default=Path.home() / '.m2/repository')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory(prefix='kura-container-test-') as work:
        checkout = Path(work) / 'kura-container'
        subprocess.run(['git', 'clone', '-q', '--local', '--shared', str(ROOT), str(checkout)], check=True)
        exercise(checkout, args.maven_repo.expanduser().resolve())
