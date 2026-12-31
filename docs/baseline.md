# v0.1.5 intake — 2026-12-31

The supplied `kiosk-tmux-0.1.5-source.zip` was extracted to an ignored workspace. Its 13 project files matched the local import `cff9a95` byte for byte. Two additional files matched the untracked build and test logs. The original branch, ZIP, loose JAR, old build helper and logs are retained locally, not in the public branch. The public history starts with the supplied source, tests, assets, manifest, README and license, without the personal author metadata, binary dependency or non-standalone builder. These hashes identify the inputs; they are not a signature or evidence of who created them.

| Input | SHA-256 |
| --- | --- |
| Source ZIP | `89abf621f0d8728c8448868e5b88b8da44e37766e90440c4fbea2a60fe994d68` |
| Original manifest | `100ba496f8dd697c55c5002970afb01f8ecb222b41da6d82fc9a0fc9562c2a62` |
| Original license | `004118b499910cad8ab3e956f422a42921a4648f0c0d7ad4652558afcade2955` |
| `build-deps.py` | `aabcef0156a0f3ed9f4e910355b8e1b9d224d660b6b64a72ef062fa30e507ac7` |
| JSch 2.28.9 JAR | `c474d2eaebc8b7d9ff019d9bec37ede5d8d9a102ceae5fcec39b79cee0402c98` |
| `build.log` | `2800edd439bed387825e0ff1c65b8d209f96c882334ce3ca6d02d8c47aaba971` |
| `test.log` | `94f8d568a9c1dfd91d00aa961b22c7a368a0ad2ac38cf387c88151d213e3ad3d` |

The historical log reports a plugin ZIP hash of `15d233d8b678d147f7089e4732080b3beac2224c00ae0db0e27d54f41ec7a0fb`. That installable ZIP, the former SDK tree, original toolchain versions, screenshots and branding were **not supplied**. No prior device behavior was inferred from the logs. The new banner and icon are original vector designs, not screenshots.

## Implementation

SDK 1 manifest, Android 24, minimum app 2026.12.28, `dashboard.card` only. The Java `local.kiosktmux.Plugin` factory owned one scheduled worker per texture card. It opened password/keyboard-interactive JSch sessions and executed `list-panes` and `capture-pane`. `Trust` pinned one raw host key fingerprint per lowercased host and port. `Ansi` parsed SGR and drew individual cells on the Canvas; `Geometry` calculated the two scale factors and pan. The texture JSON projects the eleven card settings into renderer arguments. Four groups of host/user/secret password/port settings are separate from card arguments. The [README](../README.md) describes the retained schema and supplied Echo Show observation.

The original builder required Python, a JDK supporting `--release 8`, an external plugin SDK source tree, `android_sdk`, `plugin_manifest` and `plugin_assets` Python helpers, Android platform JAR and D8. The SDK and helpers were missing; the path depended on where the script was placed. The archive cannot reproduce the old ZIP by itself. It included Apache-2.0 plus three permissive JAR notices. The new release retains these terms, with a separate root Apache license and packaged notices.

The supplied test log reports 972 geometry, five ANSI and five TOFU checks. The extracted baseline sources and tests were independently compiled with Temurin 21.0.13.1+2 targeting Java 8, the pinned SDK, API 35 and the original JAR. All three counts passed on the JVM. This did not exercise SSH, SDK callbacks, Android classes in use, gestures, Unicode widths or physical rendering. See the [review](security-review.md) for the resulting fixes.
