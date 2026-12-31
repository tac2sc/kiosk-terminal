# Build and publication runbook

## Build locally

Use a clean Linux x86-64 checkout, Python 3.12+ with the standard library, Bash, Git and `sha256sum`. Review the Android SDK terms and ensure you may use the toolchain. The first run fetches ~420 MB. `tools/deps.py` locks the SDK commit, Temurin 21.0.13.1+2, Android 24 and 35 revision 2, Build Tools 35.0.0, JSch 2.28.10 and test-only MINA SSHD 2.21.0 / SLF4J 2.0.17. Every archive is SHA-256 checked before extraction. The default ignored download cache is `.local/`; set `KIOSK_CACHE` to an absolute directory for offline reuse. Corrupt or regenerated upstream archives must be investigated, not blindly re-pinned.

```bash
python3 tools/build.py                         # working tree, tests and installable ZIP
bash tests/tmux-smoke.sh                       # optional isolated local tmux fixture
bash tools/verify.sh 0.2.0                     # clean Git checkout; also builds source ZIP
(cd dist && sha256sum --check SHA256SUMS)
```

The verifier compiles SDK interfaces separately, checks plugin references against Android 24 (plus JDK bootstrap signatures for lambdas), compiles Java 8 against Android 35, tests the same JSch base classes used by D8, and runs the pinned official `validate_manifest` and `validate_package`. The loopback test needs permission to listen on an ephemeral local port. The JVM doubles live only under `tests/`. The SDK is not included in the DEX. ZIP entries use stable ordering, fixed modes and timestamps and no compression for byte stability. The verifier makes a second clean build from the source ZIP and compares the three release assets. `--version` must match the version committed in the manifest. Increment it before tagging a new version.

The source ZIP is a local deliverable, not a second plugin or a required GitHub asset. From the unpacked source root run `python3 tools/build.py` without `--source`. Only the manifest, plugin ZIP and its single-line checksum go to GitHub via Actions. Keep `dist/`, cache, historical logs, imported branch and local evidence private.

## Publication — requires separate explicit approval

These commands are **not part of the build**. Before proceeding, confirm rights, device smoke results, advisory review, repository ownership, Actions availability, and that the target is public and empty or compatible with a normal fast-forward. Do not force-push or push all branches. The public candidate lives on `public-v0.2.0`; local `main` is a private import. If the target does not yet exist, the owner must first create the empty public `tac2sc/kiosk-terminal` repository without starter files. If it exists and already contains private history, stop and resolve that separately before exposing it.

```bash
set -euo pipefail
test "$(gh api user --jq .login)" = tac2sc
test "$(git branch --show-current)" = public-v0.2.0
test -z "$(git status --porcelain)"
test "$(git remote get-url --push origin)" = https://github.com/tac2sc/kiosk-terminal.git
git log --format='%h %an <%ae> %s' HEAD
git ls-remote origin refs/heads/main refs/tags/v0.2.0
bash tools/verify.sh 0.2.0
gh repo edit tac2sc/kiosk-terminal --description 'Live tmux terminal monitoring over SSH on native Kiosk Satellite dashboards, with ANSI colors, auto-scaling and multi-host support.'
git push --no-follow-tags origin HEAD:refs/heads/main
# Wait for Candidate checks on this commit before continuing.
gh run list --repo tac2sc/kiosk-terminal --workflow ci.yml --commit "$(git rev-parse HEAD)"
git tag v0.2.0 HEAD
git push --no-follow-tags origin refs/tags/v0.2.0
gh release create v0.2.0 --repo tac2sc/kiosk-terminal --verify-tag --latest --title 'Kiosk Terminal v0.2.0' --notes-file docs/release-notes.md
gh run list --repo tac2sc/kiosk-terminal --workflow build.yml
```

Wait for **Release** to finish. It uses `github.token`, not a PAT, and the GitHub Actions bot attaches all three assets. Never attach files manually. The workflow fetches the public event commit by exact SHA and refuses to overwrite assets. Retry only when no assets were uploaded. For partial uploads stop and independently verify existing bytes and uploader before planning recovery; publish a new version for different bytes. Confirm uploader, hashes, tagged README, GitHub license detection and install via Preview. Then check the **current** upstream rules:

```bash
gh release view v0.2.0 --repo tac2sc/kiosk-terminal --json assets,tagName,isDraft,isPrerelease
review_dir=$(mktemp -d)
git clone --depth 1 https://github.com/jxlarrea/kiosk-satellite-plugins.git "$review_dir/sdk"
python3 "$review_dir/sdk/tools/community_plugins.py" check https://github.com/tac2sc/kiosk-terminal
```

Only with separate approval and a clean live check, submit [the prepared issue](submission.md) from the owning account. Catalogue review is not automatic. See [qualification](upstream.md).
