#!/bin/sh
# Runs cave variants one after another on the headless server: sh prototypes/caves/sweep.sh <name> "<build args>" [<name> "<args>" ...]
# Each: build.js --out local/temp/cave-sweep-<pid>/<name>, then headless-test.js with commands-volume.json (or commands-baseline.json when
# the args hold --cheese, since noise caves change), results in minecraft/local/cave-tests/<name>/.
cd "$(dirname "$0")/../.." || exit 2
WORK="$(pwd)/local/temp/cave-sweep-$$"
mkdir -p "$WORK"
trap 'rm -rf "$WORK"' EXIT
while [ $# -ge 2 ]; do
  name="$1"; args="$2"; shift 2
  out="minecraft/local/cave-tests/$name"
  if [ -e "$out" ]; then echo "$out exists, skipped"; continue; fi
  node prototypes/caves/build.js --out "$WORK/$name" $args || { echo "build failed: $name"; continue; }
  # Other sessions' uncommitted changes (the gases scripts broke startup on 2026-11-21) are left out by
  # headless-test.js itself: it pins every changed tracked file in the pack folders to HEAD and lists them.
  cmds=prototypes/caves/commands-volume.json
  case "$args" in *--zones*) cmds=prototypes/caves/commands-zones.json ;; *--cheese*) cmds=prototypes/caves/commands-baseline.json ;; esac
  case "$name" in surface-*) cmds=prototypes/caves/commands-zones.json ;; esac
  node tools/headless-test.js run --tier full --seed 7637826658531608882 --overlay "$WORK/$name" --commands "$cmds" \
    --collect-dir "$out" --timeout 100 --report "$out-report.md" > "$out.log" 2>&1
  echo "$name: exit $?"
  grep -E "FAIL|\\[cave" "$out.log" | head -5
  node prototypes/caves/report.js "$out" --json "$out/summary.json" | grep -E "^all|^#"
done
