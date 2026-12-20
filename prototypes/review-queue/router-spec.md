# Spec for claude-mods: model-router records review-queue verdicts

Status: proposed (B-048, 2026-11-23). Not built: claude-mods is edited only in `D:\Modding\claude-mods`, never from Faetouched. Optional; the queue works without it.

## Why

Faetouched's review queue (`tools/review-queue.js`, playbook `knowledge/playbooks/task-branches.md`) stores PASS and FAIL in `.git/faetouched-review/events.jsonl`, written by the reviewer subagent through `node tools/review-queue.js record`. The merge gate trusts that file. A main session could run `record PASS` itself; the tool only checks that the entry is claimed, not who claims it. Today's commit gate doesn't have this gap, because the router records a review from the reviewer agent's own finish, which a session can't fake.

## What the router would do

1. When a `model-router:reviewer` agent finishes, look for a first line of its task prompt or its reply naming a queue job: `REVIEW-QUEUE JOB <40-hex hash>` (the brief `next` prints starts with that line, and the reviewer quotes it).
2. Take the verdict from the reply's own `PASS` or `FAIL` line (the shape the reviewer prompt already asks for), and the numbered findings after it.
3. Append one line to `<git common dir>/faetouched-review/events.jsonl` (the folder named in `.claude/routing.json` key `reviewQueue.dir`, relative to the git common dir of the `Repository:` line), under the same lock (`mkdir <dir>/lock`, stale after 30 s):
   `{"type":"result","hash":"<hash>","verdict":"PASS|FAIL","findings":"<text>","by":"router","agent":"<agent id>","at":"<ISO time>"}`
4. Record nothing for a reviewer resumed with SendMessage (as for the commit gate).

## Faetouched's side, once the router does this

- `review-queue.js` gains a setting (`.claude/review-queue.json`: `{ "trust": "router" }`): only results with `"by":"router"` count; `record` becomes a no-op that prints "the router records this".
- The reviewer brief drops the `record` step.
- `tools/test-review-queue.js` gets a case where a `record` by hand doesn't clear a commit.

## Open questions

- Does the router see the subagent's task prompt at finish, or only the reply? If only the reply, the brief must ask the reviewer to quote the job line.
- Which session id to store, for the owning session's notification.
