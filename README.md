
![Kiosk Terminal — Native SSH & Tmux Monitor](docs/banner.svg)

# Kiosk Terminal

**Native SSH & Tmux Monitor** · v0.2.0

Watch live tmux panes on a native Kiosk Satellite dashboard. The card reads snapshots over SSH, renders ANSI colors on a Texture Canvas and scales to the space you give it. It never attaches to or resizes a session, sends keystrokes or uses a WebView. No Home Assistant integration, extra daemon or cloud account is required.

<p align="center">
  <img src="docs/screenshots/terminal-monitor.png" alt="Live tmux monitoring on Kiosk Satellite" width="100%">
  <br>
  <sub>Live SSH &amp; tmux monitoring on Echo Show 8 Gen 2</sub>
</p>

## Installation

### Community Plugins (Recommended)

The button requires a published stable release. Once accepted in [Community Plugins](https://kiosksatellite.com/plugins/), search for **Kiosk Terminal** under **Settings → Plugin Manager → Browse plugins**. This candidate does not imply catalogue approval.

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=tac2sc/kiosk-terminal)

### Manual

1. Use Kiosk Satellite **2026.12.28+**, Android **7.0 / API 24+**. In **Settings → Plugin Manager** turn on **Enable Plugins**.
2. Choose **Add plugin**, paste `https://github.com/tac2sc/kiosk-terminal` and choose **Preview**.
3. Review the source and permissions, then **Trust and install** and enable the plugin. Plugins run inside the app, not in isolation.

For pre-release testing only, use **Plugin Manager → Developer Tools → Install from ZIP** with `kiosk-tmux-0.2.0.zip`, not the source ZIP. Local installs are not verified GitHub installs. Do not uninstall to change source without planning for loss of settings and host trust.

## Connect a host

Use a dedicated account on a trusted SSH server. The account needs a running tmux server and `tmux` on the non-interactive PATH. Support is for password authentication, including simple password-style keyboard-interactive prompts. 
Additional authentication methods, including SSH public key authentication, will be added in future releases.

1. With the card off screen, open the plugin settings. Fill one of four server slots: **host** (DNS name or IP only), **port** (22 by default), **user**, **password** (secret field). The keys are `host1`, `port1`, `user1`, `password1` through slot `4`. Settings can save individually. Enter the destination and user **before** saving the password. To repoint a password-bearing slot, leave the plugin enabled with the card off screen, explicitly clear the password and let that change save, change host/port, then enter the new server’s password. A host or port change without an observed clear pauses the slot, even after restart.
2. Check the endpoint carefully. **Trust on first use (TOFU) cannot authenticate the first server independently.** Enroll only on a network where you can trust that first connection. A different key for the same host and port is rejected. See [trust and recovery](SECURITY.md) before clearing anything.
3. In a native dashboard choose **Add card → Kiosk Terminal**. Select the slot. Leave the pane blank for automatic discovery or enter a pane ID such as `%3` (including the percent sign).

The plugin resolves configured hosts and sends the SSH username, authentication material and two read-only tmux commands to the selected SSH server. It receives pane IDs, labels and screen text, including anything sensitive in view. It keeps host-key fingerprints and slot-to-destination digests in local plugin storage and snapshots in memory. There is no telemetry or other plugin service. **Read-only describes this client, not the account's permissions.** Use a dedicated account and protect the display. The app manages secret settings; this is not an encryption-at-rest guarantee.

## Card settings and gestures

Existing `plugin:kiosk-tmux/terminal` cards and the plugin ID `kiosk-tmux` are unchanged. [Dashboard YAML](examples/dashboard.yaml) shows a 12-column, 10-row example. Duplicate the card and change `server` to monitor another host. Never put passwords in dashboard YAML.

| Key | Default | Meaning |
| --- | --- | --- |
| `server` | `1` | Slot 1–4 in plugin settings |
| `pane` | empty | Discover panes or pin `%` plus 1–10 digits |
| `interval` | `500` | Delay after a successful refresh, 500–5000 ms in 500 ms steps; scheduling and network time add latency |
| `scale` | `fill` | `fit` preserves proportions by default; `fill` stretches vertically to the available height; `zoom` magnifies 1.6× and may crop |
| `status` | `false` | Reserve a header showing host and pane label; failure messages are still visible in the body |
| `diagnostic` | `false` | Draw canvas, grid, scale and status information over the first row |
| `font_weight` | `medium` | `normal`, `medium` (light outline), `bold` |
| `font_scale` | `100` | 50–150%; automatic Fill height overrides vertical font scale |
| `horizontal_stretch` | `100` | 50–150% |
| `vertical_stretch` | `0` | Mode default; explicit 100–150%. Legacy values 1–99 count as 100 |
| `vertical_alignment` | `center` | `top`, `center`, `bottom` where space remains |

Tap to advance; swipe left/right to go forward/back. An explicit pane disables cycling. In Zoom, drag to pan instead. Hold for 600 ms then release to open the on-card menu; tap the upper third-width choices for Fit, Fill or Zoom, or the lower half to toggle status. Gesture choices are temporary: changing card arguments or recreating the card restores card settings. Fit and Fill cap both axes to prevent grid overflow; these controls never resize tmux. Kiosk Satellite controls the close button.

### Dashboard sizing

On the **previous build**, an Echo Show 8 Gen 2 (1280 × 800) at **10 grid rows** provided a 1280 × 746 Canvas. A 169 × 40 grid in Fill showed all rows with status off (approximately `sx=0.6305`, `sy=0.7949`). **12 grid rows** produced a 1280 × 895 Canvas and visible clipping. The card fits its Canvas, not the physical screen. Reduce dashboard rows if the host allocates more height than is visible. These are observations, not device presets or a v0.2.0 hardware test.

## Troubleshooting

- **No data:** check the slot, SSH port, password, network and non-interactive `tmux list-panes -a` as that user. Pane IDs change when panes are recreated. Clear the pane setting to rediscover. Missing or inaccessible panes share a generic error with network failures to avoid revealing remote text.
- **Disconnected:** transient failures retry with backoff. Recognized authentication or trust failures pause; correct the affected source settings or restart after investigation. If a slot remains paused, explicitly clear its password while the plugin is enabled and save a new password after checking the destination. For changed keys or storage failures follow [SECURITY.md](SECURITY.md), not repeated resets.
- **Blank after switching views:** frames stop when hidden; allow time for a new connection. If needed re-open the dashboard. Some servers require algorithms unavailable on older Android providers. Do not disable host verification.
- **Large or misaligned panes:** limit the amount displayed; maximum 256 rows, 512 columns, 32,768 parsed cells, 512 KiB per capture and 64 KiB for discovery. The card supports SGR 16/256/RGB colors, not interactive terminal emulation. Wide-character and grapheme widths are approximate and font-dependent. Diagnostic text deliberately covers content.

## Build and release

See [building and publishing](docs/release.md), [upstream qualification](docs/upstream.md), [review](docs/security-review.md), [acceptance gates](docs/acceptance.md) and [changes](CHANGELOG.md). Licensed under [Apache-2.0](LICENSE); [third-party notices](THIRD_PARTY_NOTICES.md) are included in the installable package. This is an independent plugin, not an official Kiosk Satellite or tmux product.
