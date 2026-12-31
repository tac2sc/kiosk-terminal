# Kiosk Terminal 0.2.0 — upstream requirements

Checked **2026-12-31** against public upstream sources. The release target is
`tac2sc/kiosk-terminal`, **not** a new plugin ID. Neither that repository nor
`kiosk-tmux` appeared in the 112-entry [approved registry][registry] or the
[public index][index] generated 2026-12-30 18:07:01 UTC. This is a point-in-time
uniqueness check, not a reservation, release, submission or approval.

## Authority and compatibility

| Source | Revision checked | What it establishes |
| --- | --- | --- |
| [Kiosk Satellite Plugins][sdk] | `f0289c4299a1b13725a3b5edfe696f59be0a8eb1` (main, Dec 30) | Published SDK **1**, template, docs, catalogue checker, issue workflow and registry. [Hello World v1.22.0][hello] is an example plugin release, not an SDK version or the current checker. |
| [Kiosk Satellite application][app] | `2f7c520d086f2c2d421af3015968afe43fc636dc` (main, Dec 30) | [Plugin Manager][manager] points to the above SDK. The app's [repository client][client], [directory client][directory], [manifest parser][manifest] and [package installer][package] define runtime behavior. |
| [Latest stable app observed: 2026.12.45][stable] | [`d92c3d58aa9dcee4d1cc262584bd737a3bb2fa1d`][stable-src] (Dec 30) | All 23 SDK Java files and the SDK license matched by Git blob ID in both this release and app main. [Upstream parity check][parity] compares the same files. |
| [Supported floor: 2026.12.28][floor] | [`90ec6e88eb4e7e3ef09f81c452714fb8918beb85`][floor-src] (published Dec 20, 21:50:52 UTC, non-draft, non-prerelease) | Keep `minAppVersion: "2026.12.28"` from v0.1.5 and `minAndroidSdk: 24` (Android 7.0). The catalogue's published-version lookup returned no error. |

The [minimum-version rule][minimum] is the oldest supported published app with
**all** APIs and fields used. The checker's generic dashboard floor is
`2026.12.3` (`2026.12.10` for auto rows, list fields on cards or a popup).
It does not infer every Java call. At `.28` the [host bridge][bridge] implements
`publishCardRenderer` and `dataDirectory`, the [renderer host][textures]
delivers touch/resize/frame/destroy callbacks, and the [parser][floor-manifest]
accepts `dashboard.card`, `secret` and numeric `input: "field"`. The full SDK
has since grown; don't infer `.28` support for newer APIs from `apiVersion: 1`.
This verifies the **declared baseline**, not that `.28` introduced these APIs,
that earlier releases work, or that Android/device testing has passed.

## SDK and card contract

- [Manifest][creation]: integer `schemaVersion` and `apiVersion` both `1`;
  lowercase hyphenated `id` (≤64), `name` (≤80), `version` (`0.2.0`, no `v`),
  `description` (≤1,000), `author` and `license` (≤120 each), minimums above,
  `capabilities` and public no-argument `entryClass` implementing `KioskPlugin`.
  Keep `local.kiosktmux.Plugin`, `id: kiosk-tmux` and card key `terminal` so
  saved dashboards still address `plugin:kiosk-tmux/terminal`.
- [Dashboard cards][cards]: declare only `dashboard.card`, with `dashboard.cards`
  (≤16), unique card keys, name, and `template: "cards/terminal.json"` relative
  to `assets/`. Use `texture` with renderer `terminal` and touch enabled. Numeric
  grid dimensions are 1–12. Card settings (≤24) use `name`, unique nonreserved
  `[a-z][a-z0-9_]*` keys up to 32 characters, and typed defaults. They are **not**
  secret storage. A card's `mdi:console` is not the catalogue icon.
- [Plugin settings][creation] (≤50) use `key`, `title`, `type`, `default`.
  Use top-level `secret` with explicit `""` default for passwords. Masking in
  management interfaces is not encryption; `configure` receives actual values.
  Use numeric `input: "field"` for ports 1–65535; sliders allow only 10,000
  steps. Keep compatible keys and types on upgrades.
- [Lifecycle][lifecycle] and [texture callbacks][texture]: serial plugin worker
  and separate render thread; a thrown error or three-second timeout can disable
  the plugin. Publish the factory in `start`, use one renderer per card, apply
  complete settings in `configure`, keep SSH off both callback threads and
  release work on `onDestroy`/`stop`. Frames are requested, CPU-limited and
  suspended off screen. Handle a null canvas, redraw the whole surface when
  available and always post a locked canvas. [Live Cards][live] is the official
  texture example, distinct from an approved catalogue submission.
- Plugins run in the application's process without sandbox isolation. Capabilities
  describe SDK access, not a network firewall. [Plugin storage][manager] survives
  updates but is local, not part of export or fleet sync. Clearing storage or
  uninstalling deletes local files, including any saved SSH trust records.

## Repository, README, images and licensing

Follow [Submit your plugin][policy] and the [submission form][form], not just
what the automated checker can read.

- One plugin per public, active GitHub repository. Include all source (`src/`),
  build inputs/instructions, root `LICENSE` recognized by GitHub, root
  `kiosk-satellite-plugin.json` and root `README.md`. Use a descriptive name,
  not a third-party brand alone. Document prerequisites, purpose, settings,
  limitations and data flows. For this card explain the configured SSH endpoints,
  authentication, tmux reads, displayed content, local trust, reset implications
  and any other destinations. Do not imply sandboxing or endorsement.
- Include **Installation → Community Plugins (Recommended)**, the official button
  below, and **Manual** (Enable Plugins → Add plugin → repository URL → Preview
  → Trust and install → enable the plugin). Describe Browse/search as conditional
  until listed. The [button instructions][button] apply before submission even
  though the getting-started guide mentions adding it after listing.

  ```markdown
  [![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=tac2sc/kiosk-terminal)
  ```

- **Icon:** optional; otherwise a generic icon appears. `"icon": "icon.png"`
  refers to `assets/icon.png`, a 256 × 256 PNG ≤256 KiB. Use original artwork;
  no Kiosk Satellite logo or unrelated marks. Upstream also allows an unmodified
  connected service logo with a non-affiliation disclosure, subject to objection.
- **Screenshots:** no mandatory count, dimensions, screenshot field or separate
  release asset in the submission policy, form or [checker][checker] for a card.
  README images must resolve over HTTPS; relative Markdown paths under `docs/`
  work from the tagged revision and avoid adding to the ZIP. HTML is sanitized
  or limited in the app. For this project use only publishable, sanitized images
  without credentials, host identifiers or private terminal output. Label demos
  or mockups; never present them as device test evidence. These last safeguards
  are project guidance, not additional catalogue checks.
- **License:** the [SDK, template and tools][sdk-license] are Apache-2.0. The
  [application license][app-license] is CC BY-NC-ND 4.0; the [independent plugin
  permission][exception] permits separately distributed SDK plugins under their
  own license, not copying app implementation or acquiring trademark rights.
  Keep this project's Apache-2.0 declaration and license, retain required
  attribution and modification notices, and carry dependency notices including
  [JSch's redistribution terms](../THIRD_PARTY_NOTICES.md) in the distribution.
  A non-null GitHub license field does not check those obligations.

## Stable release and package checks

[Publishing guide][publish] · [release workflow][workflow] · [builder][builder]
· [asset rules][assets] · [catalogue checker][checker]

1. Tag the reviewed source, README, images and workflow together as `v0.2.0`.
   GitHub's **latest stable release** is used, not a branch, bare tag, draft,
   prerelease or Actions artifact. Upstream builds on `release: published` or
   an explicit retry against an existing release tag. It uses Ubuntu 24.04,
   Python 3, Temurin 21, Android platform 35 and build-tools 35.0.0, tests first,
   then strips the optional `v` for `--version`. This is the reference workflow,
   not a checker requirement for those exact runner versions.
2. Compile against the SDK only; the host supplies it. The template uses Java 8
   bytecode and D8 with the manifest minimum API. Integrate runtime dependencies
   explicitly. `plugin.jar` contains only nonempty `classes.dex` and optional
   `classes2.dex`, `classes3.dex`, etc., with DEX headers. No `.class`, SDK copy,
   nested dependency JARs, resources or native libraries in this JAR.
3. For this code plugin the ZIP root holds `kiosk-satellite-plugin.json`,
   `plugin.jar`, `LICENSE` and permitted `assets/` files. The card template must
   be a JSON object ≤64 KiB. No enclosing folder, directory entries, duplicate
   names, loose checksum or extra root files. At most 512 files; **each** of ZIP
   bytes, total uncompressed ZIP entries and total expanded DEX is ≤4 MiB.
4. Attach exactly one of each required file from **one** workflow build using
   `${{ github.token }}` with `contents: write`. GitHub must report `uploaded`
   and `github-actions[bot]` (Bot, ID `41898282`) for all three; hand or personal
   token uploads fail. These checks establish uploader and integrity, not build
   attestation. Publish a new version for changed bytes.

| Required GitHub release asset | Check |
| --- | --- |
| `kiosk-satellite-plugin.json` | ≤32 KiB, exact copy of the generated manifest in the ZIP; no release URL or checksum fields needed. |
| `kiosk-tmux-0.2.0.zip` | Derived from manifest ID and version, **not** repository name. Downloaded SHA-256 must equal both the checksum and GitHub's `sha256:` asset digest. |
| `kiosk-tmux-0.2.0.zip.sha256` | ≤1 KiB; one line: 64 lowercase hexadecimal digits, two spaces, `kiosk-tmux-0.2.0.zip`. |

`README.md` is read separately (≤128 KiB). The [checker][checker] resolves the
release tag to a commit; the [app client][client] reads `refs/tags/<tag>`
directly. Never move a published tag. Default branch edits alone do not change
the preview. The preview expires after 15 minutes; installation rechecks the ZIP
and reviewed manifest. [Developer ZIP installs][install] do not qualify as
repository releases, do not receive repository update checks and cannot replace
a GitHub install in place.

## Checks performed and accepted precedents

- Verified the pinned `tools/community_plugins.py` SHA-256:
  `c673d45acba431549445c0beb9d34db71bdebbcd8e3b26ed28f83b7b71c2a248`.
  `validate_manifest` passed for imported `cff9a95` and the 0.2.0 working
  manifest inspected (SHA-256 `b304c9a494d0cd688050a9b65d1e411cb63f4e9e271243d213c9ed2b60acf992`).
  `app_version_for_index` returned `2026.12.28` for both. The candidate icon
  header measured 256 × 256, 14,745 bytes. Repeat checks on the final bytes.
- Ran the pinned checker's read-only `check_plugin` against these three approved
  Java dashboard cards. All passed; ZIP digests matched the `status: ok` index
  entries. The full **new submission** check intentionally rejects already
  listed repositories. These examples are evidence of practice, not overrides
  of current upstream policy.

| Reviewed release and tagged source | Acceptance evidence | Relevant practice |
| --- | --- | --- |
| [Power Forecast Graph v1.0.0](https://github.com/sneat/kiosk-satellite-power-forecast-graph/releases/tag/v1.0.0) · [d75a0bf](https://github.com/sneat/kiosk-satellite-power-forecast-graph/blob/d75a0bfd1f117a6c405b55eab4db1ee75b7acc9a/README.md) | [#125](https://github.com/jxlarrea/kiosk-satellite-plugins/issues/125) · [registry commit](https://github.com/jxlarrea/kiosk-satellite-plugins/commit/9e56baa93678e2666e8d287685e7daa93b660a0d) | Relative `docs/` images with example data, install button, settings and privacy. |
| [3D Printer v0.1.1](https://github.com/jquatier/kiosk-satellite-3d-printer/releases/tag/v0.1.1) · [d065a8f](https://github.com/jquatier/kiosk-satellite-3d-printer/blob/d065a8f2d55cd72d9adeea848869397dfec77385/README.md) | [#126](https://github.com/jxlarrea/kiosk-satellite-plugins/issues/126) · [registry commit](https://github.com/jxlarrea/kiosk-satellite-plugins/commit/2db469d82c049858f201c5d5541349c46d73e1ab) | Repository name differs from package ID `printer-3d`; explicit data destinations and separate card/plugin settings. |
| [Crono Thermostat Card 0.2.3](https://github.com/danielebuso/kiosk-satellite-crono-thermostat/releases/tag/0.2.3) · [48dbb36](https://github.com/danielebuso/kiosk-satellite-crono-thermostat/blob/48dbb36bd1f2fc1f69b7e564af8dc63a65fd9d01/README.md) | [#127 review](https://github.com/jxlarrea/kiosk-satellite-plugins/issues/127#issuecomment-8182065839) · [registry commit](https://github.com/jxlarrea/kiosk-satellite-plugins/commit/03a13f99975647dea105380c39131df36658c36c) | 0.2.2 passed automation; reviewer required English defaults before approval. 0.2.3 also identifies its simulated screenshots. |

## Remaining gates for the owner

1. Before release, run local tests, the pinned checker's `validate_manifest`
   and `validate_package` on release-shaped bytes, verify identical manifests
   and the checksum, and test the actual plugin on the supported host. None of
   those substitutes for a real GitHub release or maintainer review.
2. **Only after authorized publication**, refresh the upstream checkout and
   registry and run from the SDK repository:

   ```sh
   python3 tools/community_plugins.py check https://github.com/tac2sc/kiosk-terminal
   ```

   The eight reported gates are public licensed repository, stable Actions assets,
   SDK 1 manifest, published compatible app floor, package/checksum, tagged README,
   ownership and registry uniqueness. CLI `check` clears the owner result; the
   real issue checks the submitter. README contents, license compliance and
   truthful disclosures also require human review.
3. After a pass, the repository owner (or public organization member) uses the
   [Submit a plugin issue][submit], **not a registry PR**, supplying the repository
   URL, optional notes and confirmations of authorship/maintenance, complete
   source, no hidden or harmful behavior and disclosed destinations. The
   [workflow][review] posts results; edit the issue after fixing failures. A
   maintainer must review and approve; the bot rechecks, updates the registry
   and closes the issue. A green check alone is not admission.
4. Confirm the correct ID/version in the [directory][site] and Plugin Manager →
   Browse plugins after its next refresh (twice daily; kiosk cache up to an hour).
   Later stable updates are picked up without resubmission, not auto-installed.
   Invalid releases or a private/archived repository can lose visibility.

No Kiosk Terminal release, live submission check, catalogue issue or listing is
claimed by this qualification.

[sdk]: https://github.com/jxlarrea/kiosk-satellite-plugins/tree/f0289c4299a1b13725a3b5edfe696f59be0a8eb1
[hello]: https://github.com/jxlarrea/kiosk-satellite-plugins/releases/tag/v1.22.0
[registry]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/community/plugins.json
[index]: https://kiosksatellite.com/plugins/index.json
[site]: https://kiosksatellite.com/plugins/
[app]: https://github.com/jxlarrea/kiosk-satellite/tree/2f7c520d086f2c2d421af3015968afe43fc636dc
[manager]: https://github.com/jxlarrea/kiosk-satellite/blob/2f7c520d086f2c2d421af3015968afe43fc636dc/docs/plugins.md
[client]: https://github.com/jxlarrea/kiosk-satellite/blob/2f7c520d086f2c2d421af3015968afe43fc636dc/app/lib/managers/plugins/plugin_repository.dart#L167-L357
[directory]: https://github.com/jxlarrea/kiosk-satellite/blob/2f7c520d086f2c2d421af3015968afe43fc636dc/app/lib/managers/plugins/plugin_directory.dart
[manifest]: https://github.com/jxlarrea/kiosk-satellite/blob/2f7c520d086f2c2d421af3015968afe43fc636dc/app/android/app/src/main/kotlin/me/jxl/kiosk_satellite/plugins/PluginManifest.kt
[package]: https://github.com/jxlarrea/kiosk-satellite/blob/2f7c520d086f2c2d421af3015968afe43fc636dc/app/android/app/src/main/kotlin/me/jxl/kiosk_satellite/plugins/PluginPackage.kt
[stable]: https://github.com/jxlarrea/kiosk-satellite/releases/tag/2026.12.45
[stable-src]: https://github.com/jxlarrea/kiosk-satellite/commit/d92c3d58aa9dcee4d1cc262584bd737a3bb2fa1d
[floor]: https://github.com/jxlarrea/kiosk-satellite/releases/tag/2026.12.28
[floor-src]: https://github.com/jxlarrea/kiosk-satellite/commit/90ec6e88eb4e7e3ef09f81c452714fb8918beb85
[bridge]: https://github.com/jxlarrea/kiosk-satellite/blob/90ec6e88eb4e7e3ef09f81c452714fb8918beb85/app/android/app/src/main/kotlin/me/jxl/kiosk_satellite/plugins/PluginBridge.kt#L644-L748
[textures]: https://github.com/jxlarrea/kiosk-satellite/blob/90ec6e88eb4e7e3ef09f81c452714fb8918beb85/app/android/app/src/main/kotlin/me/jxl/kiosk_satellite/plugins/PluginCardTextures.kt
[floor-manifest]: https://github.com/jxlarrea/kiosk-satellite/blob/90ec6e88eb4e7e3ef09f81c452714fb8918beb85/app/android/app/src/main/kotlin/me/jxl/kiosk_satellite/plugins/PluginManifest.kt
[app-license]: https://github.com/jxlarrea/kiosk-satellite/blob/2f7c520d086f2c2d421af3015968afe43fc636dc/LICENSE
[exception]: https://github.com/jxlarrea/kiosk-satellite/blob/2f7c520d086f2c2d421af3015968afe43fc636dc/PLUGIN-EXCEPTION.md
[policy]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/README.md#submit-your-plugin
[button]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/README.md#add-an-install-button
[form]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/.github/ISSUE_TEMPLATE/submit-plugin.yml
[submit]: https://github.com/jxlarrea/kiosk-satellite-plugins/issues/new?template=submit-plugin.yml
[review]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/.github/workflows/community-plugins.yml
[workflow]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/.github/workflows/build.yml
[creation]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/docs/creating-plugins.md
[minimum]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/docs/creating-plugins.md#minimum-kiosk-satellite-version
[lifecycle]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/docs/creating-plugins.md#lifecycle
[publish]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/docs/creating-plugins.md#repository-and-release
[install]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/docs/installing-plugins.md
[cards]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/docs/dashboard-cards.md
[texture]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/docs/dashboard-cards.md#texture-cards
[live]: https://github.com/jxlarrea/kiosk-satellite-plugins/tree/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/examples/live-cards
[sdk-license]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/LICENSE
[checker]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/tools/community_plugins.py
[parity]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/tools/check-sdk.py
[builder]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/tools/build.py
[assets]: https://github.com/jxlarrea/kiosk-satellite-plugins/blob/f0289c4299a1b13725a3b5edfe696f59be0a8eb1/tools/plugin_assets.py
