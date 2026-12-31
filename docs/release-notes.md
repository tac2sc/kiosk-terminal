# Kiosk Terminal v0.2.0 — Native SSH & Tmux Monitor

Monitor live tmux snapshots on native Kiosk Satellite dashboards. Choose one of four SSH hosts, swipe through panes or pin a pane ID, and adjust Fit, Fill, Zoom, colors and text sizing without altering the remote session.

Kiosk Tmux is now **Kiosk Terminal**. Existing dashboards and saved v0.1.5 host pins remain compatible in place. Verify existing server slots before upgrading. To repoint a slot, explicitly clear its password with the plugin enabled, edit host and port, then set a new password. This release improves reconnect and hidden-card behavior, rejects changed keys before login, bounds snapshot processing and redraws recreated surfaces. It requires Kiosk Satellite 2026.12.28 or later and Android API 24 or later.

Use Plugin Manager to review and install. Local ZIP installations have different update and trust behavior. Before switching installation source, review SECURITY.md: uninstalling removes trust data. First connections require a trusted network. No interactive shell, MFA flow or remote resize. Unicode widths are approximate; Zoom may intentionally crop.
