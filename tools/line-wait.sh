#!/bin/sh
# Sleeps until the first of these jobs of the lean line (tools/line.js) has ended, says so and ends with its exit code.
# One shell in place of a program per job: run it in the background to be woken.
#   sh tools/line-wait.sh <job> [<job>...]        LINE_SCRATCH: another scratch folder (tests)
here=$(dirname "$0")
scratch=${LINE_SCRATCH:-$HOME/faetouched-headless}
dir=$scratch/slots/line
[ $# -gt 0 ] || { echo "line-wait: name a job (node tools/line.js list)" >&2; exit 2; }
for job; do
  [ -f "$dir/$job.json" ] || { echo "line-wait: no job $job (node tools/line.js list)" >&2; exit 2; }
done
while :; do
  for job; do
    if [ -f "$dir/$job.end.json" ]; then
      echo "$job has ended; output: $dir/$job.log"
      tail -n 5 "$dir/$job.log" 2>/dev/null
      code=$(sed -n 's/.*"exit": *\([0-9]*\).*/\1/p' "$dir/$job.end.json" | head -n 1)
      exit "${code:-70}"
    fi
  done
  # A runner that has not written for two minutes is gone: another is started.
  [ -n "$(find "$dir/runner.json" -mmin -2 2>/dev/null)" ] || node "$here/line.js" wake --scratch "$scratch"
  sleep "${LINE_NAP:-15}"
done
