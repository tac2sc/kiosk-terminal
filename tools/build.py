#!/usr/bin/env python3
"""Test, compile and validate a deterministic Kiosk Satellite release."""
import argparse
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

import deps

ROOT = Path(__file__).resolve().parents[1]
NAME = 'kiosk-satellite-plugin.json'


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def archive(entries):
    # STORE avoids depending on a particular system zlib version.
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, 'w') as out:
        for path, data in sorted(entries.items()):
            info = zipfile.ZipInfo(path, (2020, 1, 1, 0, 0, 0))
            info.external_attr = 0o100644 << 16
            out.writestr(info, data)
    return buf.getvalue()


def compile_and_test(tmp, cache, java, sdk, api):
    android, sdk_classes, classes, tests = [tmp / s for s in ('android.jar', 'sdk', 'plugin', 'tests')]
    javac = [java / 'javac', '-Xlint:-options', '-encoding', 'UTF-8', '-proc:none']

    def compile_tree(src, dest, cp, flags=('--release', '8')):
        subprocess.run([*javac, *flags, '-cp', os.pathsep.join(map(str, cp)), '-d', dest,
                        *sorted(Path(src).rglob('*.java'))], check=True)

    compile_tree(sdk / 'sdk/src', sdk_classes, [android])
    notices = Path('THIRD_PARTY_NOTICES.md').read_bytes()
    with zipfile.ZipFile(cache / deps.JSCH) as ssh:
        for path in ssh.namelist():
            if path.startswith('com/jcraft/jsch/') and path.endswith('.class'):
                ssh.extract(path, classes)
            if path.startswith('META-INF/LICENSE'):
                require(ssh.read(path) in notices, 'Missing notice: ' + path)
    require(Path('LICENSE').read_bytes() == (sdk / 'LICENSE').read_bytes(), 'Expected Apache-2.0')
    # Check the plugin's own API references separately from the production compile.
    compile_tree('src', tmp / 'floor', [sdk_classes, classes],
                 ['-source', '8', '-target', '8', '-bootclasspath', f'{tmp}/api24.jar:{tmp}/bootstrap/classes'])
    compile_tree('src', classes, [android, sdk_classes, classes])
    print('API 24 source check, Java 8 compilation, license notices PASS')
    cp = [classes, sdk_classes, android, *(cache / jar for jar in deps.TEST_LIBS)]
    compile_tree('tests', tests, cp, ['--release', '21'])
    for test in sorted(Path('tests').glob('*Test.java')):
        subprocess.run([java / 'java', '-ea', f'-Djava.io.tmpdir={tmp}', '-cp',
                        os.pathsep.join(map(str, [tests, *cp])), 'local.kiosktmux.' + test.stem],
                       timeout=60, check=True)
    dex = tmp / 'dex'
    dex.mkdir()
    subprocess.run([java / 'java', '-cp', tmp / 'd8.jar', 'com.android.tools.r8.D8',
                    '--min-api', str(api), '--lib', android, '--classpath', sdk_classes,
                    '--output', dex, *sorted(classes.rglob('*.class'))], check=True)
    code = (dex / 'classes.dex').read_bytes()
    require(b'Llocal/kiosktmux/Plugin;' in code and b'Lcom/jcraft/jsch/Session;' in code,
            'Missing plugin or transport in DEX')
    require(list(dex.glob('*.dex')) == [dex / 'classes.dex'], 'Unexpected multidex')
    print('D8:', len(code), 'bytes')
    return archive({'classes.dex': code})


def build(tmp, version):
    cache, java, sdk = deps.prepare(tmp)
    sys.path.insert(0, str(sdk / 'tools'))
    import community_plugins as official
    from plugin_manifest import build_manifest
    from plugin_assets import asset_files

    raw = build_manifest(Path(NAME), version)
    m = json.loads(raw)
    require(raw == Path(NAME).read_bytes(), 'Version/tag or manifest formatting mismatch')
    official.validate_manifest(m)
    require(not any(entry['id'] == m['id'] and entry['repository'].lower() != 'tac2sc/kiosk-terminal'
                    for entry in official.load_list()), 'Plugin ID taken in pinned catalogue')
    require(official.app_version_for_index(m) == m['minAppVersion'] == '2026.12.28', 'App floor mismatch')
    require(m['id'] == 'kiosk-tmux' and m['capabilities'] == ['dashboard.card'] and m['minAndroidSdk'] == 24,
            'ID, permissions or platform changed')
    card, = m['dashboard']['cards']
    template = json.loads(Path('assets/cards/terminal.json').read_bytes())
    require(card['key'] == template['renderer'] == 'terminal' and template['touch'] and template['type'] == 'texture',
            'Card contract changed')
    expected = {f'{key}{n}': (kind, default) for n in range(1, 5) for key, kind, default in
                [('host', 'string', ''), ('user', 'string', ''), ('password', 'secret', ''), ('port', 'number', 22)]}
    require({s['key']: (s['type'], s['default']) for s in m['settings']} == expected, 'Server schema changed')
    defaults = {s['key']: s['default'] for s in card['settings']}
    require(defaults == dict(server=1, pane='', interval=500, scale='fill', status=False, vertical_stretch=0,
                             horizontal_stretch=100, font_scale=100, vertical_alignment='center',
                             font_weight='medium', diagnostic=False), 'Dashboard defaults changed')
    require(template['args'] == {k: f'=config.{k} ?? ' + json.dumps(v).replace('"', "'") for k, v in defaults.items()},
            'Template and card defaults differ')
    jar = compile_and_test(tmp, cache, java, sdk, m['minAndroidSdk'])
    assets = {name: path.read_bytes() for name, path in asset_files(ROOT)}
    require(set(assets) == {'assets/cards/terminal.json', 'assets/icon.png'}, 'Unexpected assets')
    license_bytes = Path('LICENSE').read_bytes() + b'\n' + Path('THIRD_PARTY_NOTICES.md').read_bytes()
    package = archive({NAME: raw, 'plugin.jar': jar, 'LICENSE': license_bytes, **assets})
    official.validate_package(package, m)
    with zipfile.ZipFile(io.BytesIO(package)) as z:
        require(z.testzip() is None and z.read(NAME) == raw, 'Package integrity failure')
    readme = Path('README.md').read_bytes()
    require(len(readme) <= 131072 and b'## Installation' in readme and
            b'https://kiosksatellite.com/redirect/plugin/?repository=tac2sc/kiosk-terminal' in readme,
            'Check README and installation button')
    print('Official manifest & package validators, schema compatibility, README and CRC PASS')
    return raw, package, f"{m['id']}-{m['version']}.zip"


def main():
    os.chdir(ROOT)
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--version', default=json.loads(Path(NAME).read_bytes())['version'])
    parser.add_argument('--source', action='store_true', help='Also archive a clean Git checkout')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as work:
        raw, package, name = build(Path(work), args.version)
    dist = Path('dist')
    dist.mkdir(exist_ok=True)
    files = {NAME: raw, name: package}
    if args.source:
        require(not subprocess.check_output(['git', 'status', '--porcelain']), 'Source needs a clean Git checkout')
        paths = subprocess.check_output(['git', 'ls-files', '-z']).decode().strip('\0').split('\0')
        prefix = f'kiosk-terminal-{args.version}'
        files[prefix + '-source.zip'] = archive({f'{prefix}/{p}': Path(p).read_bytes() for p in paths})
    sums = []
    for filename, data in files.items():
        (dist / filename).write_bytes(data)
        line = f'{hashlib.sha256(data).hexdigest()}  {filename}\n'
        print(line, end='')
        sums.append(line)
        if filename.endswith('.zip'):
            (dist / (filename + '.sha256')).write_text(line)
    (dist / 'SHA256SUMS').write_text(''.join(sums))


if __name__ == '__main__':
    main()
