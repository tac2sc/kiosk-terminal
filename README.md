![Kiosk Terminal - Native SSH & Tmux Monitor](docs/banner.svg)

# Kiosk Terminal

**Native SSH & Tmux Monitor for Kiosk Satellite**

[![Release](https://img.shields.io/github/v/release/tac2sc/kiosk-terminal)](https://github.com/tac2sc/kiosk-terminal/releases/latest)
[![Build](https://github.com/tac2sc/kiosk-terminal/actions/workflows/ci.yml/badge.svg)](https://github.com/tac2sc/kiosk-terminal/actions)
[![License](https://img.shields.io/github/license/tac2sc/kiosk-terminal)](LICENSE)

Monitor live tmux sessions directly on your Kiosk Satellite dashboard. Kiosk Terminal connects to remote servers over SSH and renders terminal output using a native Texture Canvas, without a WebView, additional daemon or cloud service.

<p align="center">
  <img src="docs/screenshots/terminal-monitor.png" alt="Live tmux monitoring on Kiosk Satellite" width="100%">
  <br>
  <sub>Live SSH &amp; tmux monitoring on Amazon Echo Show 8 Gen 2</sub>
</p>

## Features

- Native terminal rendering with ANSI 16, 256 and true-color support.
- Monitor up to four configured SSH servers.
- Automatic tmux pane discovery or fixed pane selection.
- Fast pane switching using taps and horizontal swipes.
- Persistent SSH connections with automatic reconnection.
- Fit, Fill and Zoom display modes.
- Configurable font size, weight, stretching and alignment.
- Adjustable refresh interval from 500 ms to 5 seconds.
- SSH host-key verification and destination-bound credentials.
- Read-only terminal monitoring without interfering with active tmux sessions.
- No telemetry, cloud account or Home Assistant integration required.

## Installation

### Requirements

- Kiosk Satellite 2026.12.28 or later.
- Android 7.0 (API 24) or later.
- An accessible SSH server running tmux.

### Install from GitHub

[![Install in Kiosk Satellite](https://kiosksatellite.com/img/badges/plugin-add.svg)](https://kiosksatellite.com/redirect/plugin/?repository=tac2sc/kiosk-terminal)

Alternatively:

1. Open **Settings → Plugin Manager**.
2. Enable plugins.
3. Select **Add plugin** and enter:

   ```
   https://github.com/tac2sc/kiosk-terminal
   ```

4. Select **Preview**, review the plugin and choose **Trust and install**.
5. Enable Kiosk Terminal.

### Community Plugins

Catalogue listing is pending approval.

Once listed, Kiosk Terminal will also be available through **Settings → Plugin Manager → Browse plugins**.

### Install from ZIP

For local development and testing, download the installable ZIP from [GitHub Releases](https://github.com/tac2sc/kiosk-terminal/releases/latest) and use **Plugin Manager → Developer Tools → Install from ZIP**.

Local ZIP installations do not provide the same repository verification as GitHub installations.

## Getting started

### 1. Configure an SSH server

Open the plugin settings and configure one of the four available server slots.

| Setting | Description |
| --- | --- |
| Host | Server IP address or DNS name |
| Port | SSH port, default 22 |
| User | SSH username |
| Password | SSH password |

The remote account must have access to a running tmux server, with `tmux` available on its non-interactive PATH.

Password authentication and simple password-based keyboard-interactive authentication are supported.

Additional authentication methods, including SSH public key authentication, will be added in future releases.

### 2. Add a dashboard card

Open a native dashboard and select **Add card → Kiosk Terminal**.

Choose the configured server slot. Leave the pane field empty for automatic discovery, or enter a specific tmux pane ID, such as `%3`.

Add multiple cards to monitor different servers or individual panes simultaneously.

### 3. Choose a display mode

| Mode | Description |
| --- | --- |
| **Fit** | Preserves terminal proportions and fits the available canvas. |
| **Fill** | Maximizes canvas utilization by adjusting terminal proportions. |
| **Zoom** | Magnifies terminal content and allows panning. |

Fill is particularly useful for dedicated monitoring dashboards where maximizing screen utilization is more important than preserving character proportions.

## Touch controls

| Gesture | Action |
| --- | --- |
| Tap | Next pane |
| Swipe left | Next pane |
| Swipe right | Previous pane |
| Long press (600 ms), then release | Open display settings |
| Drag in Zoom mode | Pan terminal content |

Pane navigation is disabled when a specific pane ID is configured.

The on-card menu provides quick access to Fit, Fill, Zoom and status visibility. Changes made through this menu are temporary.

## Card configuration

| Key | Default | Description |
| --- | --- | --- |
| `server` | `1` | Configured SSH server slot (1-4) |
| `pane` | empty | Automatic discovery or specific pane ID |
| `interval` | `500` | Refresh delay, 500-5000 ms in 500 ms steps |
| `scale` | `fill` | `fit`, `fill` or `zoom` |
| `status` | `false` | Show server and pane information |
| `diagnostic` | `false` | Show rendering diagnostics |
| `font_weight` | `medium` | `normal`, `medium` or `bold` |
| `font_scale` | `100` | Font scale, 50-150% |
| `horizontal_stretch` | `100` | Horizontal stretch, 50-150% |
| `vertical_stretch` | `0` | Mode default or explicit 100-150% |
| `vertical_alignment` | `center` | `top`, `center` or `bottom` |

Automatic Fill height takes precedence over vertical font scaling. The actual refresh period includes SSH and processing latency.

See [example dashboard YAML](examples/dashboard.yaml) for a complete configuration.

Existing `plugin:kiosk-tmux/terminal` cards remain compatible.

## Dashboard layout

Kiosk Terminal scales to the canvas allocated by Kiosk Satellite rather than directly to the physical screen resolution.

For dedicated terminal monitoring on an Echo Show 8 Gen 2, a 12-column, 10-row dashboard is a useful starting point.

If terminal content is clipped at the bottom of the display, reduce the dashboard row count or adjust the card dimensions.

## Security and privacy

Kiosk Terminal communicates directly with the configured SSH server. Terminal snapshots are processed locally, and no telemetry or terminal content is sent to external plugin services.

- SSH host keys are verified using Trust on First Use (TOFU).
- Unexpected host-key changes are rejected.
- Saved passwords are bound to their configured destination.
- Terminal snapshots are cleared when the card is hidden or its SSH source changes.
- Only read-only tmux discovery and capture commands are used.

Verify the SSH server before trusting its host key for the first time.

When changing the host or port of an existing server slot, keep the plugin enabled, clear and save the existing password, update the destination, and then enter the new password.

Read-only monitoring does not restrict the permissions of the remote SSH account. A dedicated account with appropriate permissions is recommended.

Terminal output may contain sensitive information. Protect access to both the dashboard and the remote server.

Passwords are managed by the application's secret settings. This does not constitute an encryption-at-rest guarantee.

See [SECURITY.md](SECURITY.md) for detailed security information and host-key recovery procedures.

## Troubleshooting

### No terminal output

- Verify the SSH host, port and credentials.
- Confirm that tmux is running under the configured account.
- Check that `tmux list-panes -a` works for that account.
- Clear the configured pane ID to enable automatic discovery.

### Connection or authentication errors

Transient connection failures are retried automatically with backoff. Authentication and host-key verification failures require attention.

Check the configured credentials and consult [SECURITY.md](SECURITY.md) before resetting host trust.

### Blank terminal after switching dashboards

Terminal monitoring stops when the card is hidden. Allow time for the SSH connection to be re-established when returning to the dashboard.

### Terminal content is clipped

Adjust the dashboard dimensions or select Fit mode. Use rendering diagnostics if necessary.

### Terminal rendering limitations

Kiosk Terminal is a monitoring client, not a fully interactive terminal emulator. It does not send keystrokes, resize tmux panes or attach to sessions.

Wide-character and grapheme rendering may vary depending on the available fonts.

Maximum supported terminal dimensions are 512 columns and 256 rows, subject to a limit of 32,768 parsed cells.

## Compatibility

| Platform | Support |
| --- | --- |
| Kiosk Satellite | 2026.12.28+ |
| Android | 7.0+ (API 24) |
| Amazon Echo Show 8 Gen 2 | v0.2.0 tested on physical hardware |
| SSH authentication | Password and simple keyboard-interactive |
| Terminal multiplexer | tmux |

## Development

- [Build and release instructions](docs/release.md)
- [Upstream qualification](docs/upstream.md)
- [Security review](docs/security-review.md)
- [Acceptance criteria](docs/acceptance.md)
- [Changelog](CHANGELOG.md)

Bug reports and feature requests are welcome through [GitHub Issues](https://github.com/tac2sc/kiosk-terminal/issues).

## License

Licensed under the [Apache License 2.0](LICENSE).

See [Third-party notices](THIRD_PARTY_NOTICES.md) for bundled dependencies and their respective licenses.

Kiosk Terminal is an independent community plugin and is not an official Kiosk Satellite or tmux product.
