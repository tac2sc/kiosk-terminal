# Changelog

## 0.2.0 — Kiosk Terminal (release candidate)

- New name, icon, banner and catalogue metadata. Retains `kiosk-tmux`, `plugin:kiosk-tmux/terminal`, the entry class, all four settings slots, card defaults and the v0.1.5 host-key record format.
- Prevent a saved slot password from automatically following host or port edits. Clear it with the plugin enabled before changing the destination. Pause on explicit SSH authentication disconnects.
- Bounded worker pool, visibility timeout, cancellation, stale-result protection, classified failures and reconnect backoff. API 24-compatible Base64 and strict raw-key TOFU. Updated JSch 2.28.9 → 2.28.10.
- Off-thread ANSI parsing, control filtering, width estimates, ASCII run batching, same-size surface redraw and explicit vertical stretching in Zoom. Limits and Unicode caveats are in the README.
- Pinned SDK and toolchain, release checks, regression tests and publication instructions. Recheck the card on your device before broad deployment. No catalogue approval is implied.

## 0.1.5 — Kiosk Tmux

Supplied source baseline with native Canvas sizing, SSH pane capture, diagnostics and gestures. Earlier 0.1.x versions introduced TOFU, scaling and font controls. See [baseline evidence](docs/baseline.md).
