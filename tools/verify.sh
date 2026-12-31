#!/usr/bin/env bash
# Build from the clean checkout, then from its source archive without Git or build outputs.
set -euo pipefail
cd "$(dirname "$0")/.."
version=${1:?expected release version, without v}
export KIOSK_CACHE=${KIOSK_CACHE:-"$PWD/.local"}
python3 -u tools/build.py --version "$version" --source
(cd dist && sha256sum --check SHA256SUMS)
python3 - "$version" <<'PY'
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile

version = sys.argv[1]
name = f'kiosk-terminal-{version}'
with tempfile.TemporaryDirectory() as work:
    with zipfile.ZipFile(f'dist/{name}-source.zip') as source:
        source.extractall(work)
    root = Path(work) / name
    subprocess.run([sys.executable, '-u', 'tools/build.py', '--version', version], cwd=root, check=True)
    for file in ['kiosk-satellite-plugin.json', f'kiosk-tmux-{version}.zip', f'kiosk-tmux-{version}.zip.sha256']:
        path = Path('dist') / file
        if path.read_bytes() != (root / path).read_bytes():
            raise SystemExit(f'Non-reproducible: {file}')
print('Isolated source ZIP rebuild: all three release assets byte-identical PASS')
PY
