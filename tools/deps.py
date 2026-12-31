"""Verified Linux x86-64 toolchain and test inputs. Never trust an extracted cache."""
import hashlib
import os
from pathlib import Path
import shutil
import tarfile
import tempfile
import urllib.request
import zipfile

SDK = 'f0289c4299a1b13725a3b5edfe696f59be0a8eb1'
ANDROID = 'https://dl.google.com/android/repository/'
MAVEN = 'https://repo.maven.apache.org/maven2/'
JSCH = 'jsch-2.28.10.jar'
PINS = {
    'sdk.zip': (f'https://codeload.github.com/jxlarrea/kiosk-satellite-plugins/zip/{SDK}',
                '73112d6d75d3a5ea37bc2957eb59fb609b851eac247bb15f79f988a7c1bc7dd2'),
    'java.tar.gz': ('https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/'
                    'OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz',
                    'bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e'),
    'platform-35_r02.zip': (ANDROID + 'platform-35_r02.zip',
                            '0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0'),
    'platform-24_r02.zip': (ANDROID + 'platform-24_r02.zip',
                            'f268f5945c6ece7ea95c1c252067280854d2a20da924e22ae4720287df8bdbc9'),
    'build-tools_r35_linux.zip': (ANDROID + 'build-tools_r35_linux.zip',
                                  'bd3a4966912eb8b30ed0d00b0cda6b6543b949d5ffe00bea54c04c81e1561d88'),
    JSCH: (MAVEN + 'com/github/mwiede/jsch/2.28.10/' + JSCH,
           'df69bf8c042e9335fdd11542eab6f27413105f4b9789c56f0ffaf5c72a2abc38'),
}
TEST_LIBS = []
for group, name, version, digest in [
    ('org/apache/sshd', 'sshd-common', '2.21.0', 'ecd7784170b9f984186e39353b7e3bc020be137a37996ecb2671e292e46a0fbe'),
    ('org/apache/sshd', 'sshd-core', '2.21.0', '1a6f6340cbe052877c873c986b8849178bdf1ff53d2437bd6fe2a2cbf92b719f'),
    ('org/slf4j', 'slf4j-api', '2.0.17', '7b751d952061954d5abfed7181c1f645d336091b679891591d63329c622eb832'),
    ('org/slf4j', 'slf4j-nop', '2.0.17', '3716f83649ec66161a2edefd4f49df34d1dd1c51cdcf941996c6987260f0a829'),
]:
    jar = f'{name}-{version}.jar'
    PINS[jar] = (f'{MAVEN}{group}/{name}/{version}/{jar}', digest)
    TEST_LIBS.append(jar)


def verify(path, digest):
    with path.open('rb') as stream:
        if hashlib.file_digest(stream, 'sha256').hexdigest() != digest:
            raise SystemExit(f'SHA-256 mismatch: {path.name}')


def prepare(tmp):
    cache = Path(os.environ.get('KIOSK_CACHE', '.local')).resolve()
    cache.mkdir(parents=True, exist_ok=True)
    for name, (url, digest) in PINS.items():
        path = cache / name
        if not path.exists():
            with tempfile.TemporaryDirectory(dir=cache) as work:
                part = Path(work) / name
                with urllib.request.urlopen(url, timeout=120) as src, part.open('wb') as out:
                    shutil.copyfileobj(src, out)
                verify(part, digest)
                part.replace(path)
        verify(path, digest)
    print(f'SHA-256: {len(PINS)} pinned inputs PASS; SDK {SDK}')
    with tarfile.open(cache / 'java.tar.gz') as archive:
        archive.extractall(tmp, filter='data')
    jdk = tmp / 'jdk-21.0.13.1+2'
    with zipfile.ZipFile(cache / 'sdk.zip') as archive:
        archive.extractall(tmp)
    for name, member, output in [('platform-35_r02.zip', 'android-35/android.jar', 'android.jar'),
                                 ('platform-24_r02.zip', 'android-7.0/android.jar', 'api24.jar'),
                                 ('build-tools_r35_linux.zip', 'android-15/lib/d8.jar', 'd8.jar')]:
        with zipfile.ZipFile(cache / name) as archive:
            (tmp / output).write_bytes(archive.read(member))
    # javac needs the lambda bootstrap signatures before D8 desugars lambdas.
    with zipfile.ZipFile(jdk / 'jmods/java.base.jmod') as archive:
        for path in archive.namelist():
            if path.startswith(('classes/java/lang/invoke/', 'classes/jdk/internal/javac/')):
                archive.extract(path, tmp / 'bootstrap')
    return cache, jdk / 'bin', tmp / f'kiosk-satellite-plugins-{SDK}'
