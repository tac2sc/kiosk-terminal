Kiosk Tmux 0.1.1: TOFU update. First negotiated host key is automatically persisted per host and port in plugin data. Changed keys or storage errors are rejected; retries stop until configuration changes or plugin restarts. Verify a changed key independently before clearing plugin data (clears all trust records). Existing 0.1.0 fingerprints are not migrated. First connection is not independently authenticated. Fullscreen rendering unchanged. Android runtime not tested.

0.1.2: edge-to-edge within texture, fit/fill/zoom, status toggle, swipe and long press. Host modal chrome not controlled by card SDK. Device testing pending.

## 0.1.3
Fit and legacy Fill use identical uniform scaling, centered within the smaller of the SDK surface and actual Canvas bounds. Zoom intentionally clips and supports panning. Card scale is used unless a local gesture overrides it; changing the card scale clears that override. SSH and TOFU unchanged. Geometry tests are JVM arithmetic tests, not Android rendering tests. Host modal chrome remains outside plugin control.

## 0.1.4
Fill auto stretches vertically to available Canvas height; Fit remains proportional by default. Card settings: vertical_stretch (0 = mode default, otherwise 100–150), horizontal_stretch (50–150), font_scale (50–150), vertical_alignment (top/center/bottom), font_weight (normal/medium/bold). Fit/Fill clamp dimensions to avoid clipping; Zoom intentionally clips. Auto vertical overrides vertical font scaling. Medium uses a small outline stroke. Host close button and SSH transport unchanged. Android device rendering not tested.
