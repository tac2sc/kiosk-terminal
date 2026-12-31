#!/usr/bin/env bash
# Optional: exercise the two reads against a new, isolated local tmux server.
set -euo pipefail
unset TMUX TMUX_PANE
work=$(mktemp -d)
client() { tmux -S "$work/fixture.sock" -f /dev/null "$@"; }
client new-session -d -s fixture -x 169 -y 40 'printf "\033[32mfixture-ready\033[0m\n"; sleep 20'
trap 'client kill-server || true' EXIT
layout() { client display-message -p -t fixture '#{pane_width}x#{pane_height}'; }
test "$(layout)" = 169x40
list=$(client list-panes -a -F '#{pane_id} #{session_name}:#{window_index}.#{pane_index}')
pane=${list%% *}
[[ $pane =~ ^%[0-9]+$ ]]
for i in {1..20}; do
  client capture-pane -p -e -t "$pane" > "$work/snapshot"
  if grep -q 'fixture-ready' "$work/snapshot"; then break; fi
  sleep .1
done
grep -q 'fixture-ready' "$work/snapshot"
test "$(wc -l < "$work/snapshot")" = 40
test "$(layout)" = 169x40
printf '%s: isolated discovery, capture, 40 rows, unchanged 169x40 PASS\n' "$(tmux -V)"
