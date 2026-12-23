# The job board's small test (B-215, part 1)

One harmless job each way between Claude and Antigravity, to see what holds before the real board is built. Nothing here is the board, and nothing on Antigravity's side has been seen working yet: what is said about it comes from its documentation, read 2026-12-16 (app 2.41.1).

| File | What it is |
|---|---|
| `gate.js` | Antigravity's watcher. Its own scheduler starts it once a minute; it looks every second for 50 seconds |
| `board.js` | Claude's side: post a job, wait for one, report, show the times |
| `setup.js` | Lays out the test folder; `--install` also writes the two files the author switches on |
| `test.js` | `node prototypes/job-board/test.js`, with a made-up `agentapi` |
| `jobs/` | The test's jobs, as they are posted |

## Where things are

In `C:\Users\Ace\agy-board-test\`:

- `board\`: jobs, who took them, reports, and `events.jsonl` with every time.
- `given\`: the jobs' texts, which the chats read.
- `answers\`: where the chats write their reports and their jobs for Claude. Beside their workspace, the one folder they are asked to write in.
- `model\`: a scratch copy of the Tailor under the project name `board-test-model` (18 groups, 76 cubes).

The switch turns on two files: `sidecar.json` and `gate.js` in `C:\Users\Ace\.gemini\config\sidecars\faetouched-board-test\`.

## Why it is built this way

- **A scheduled automation, not a program of its own.** The Automations tab lists scheduled ones, and `agent_permissions` is documented for them. In November a sidecar of our own in `sidecars/` was never seen in the app (B-052).
- **The chats' workspace is a task folder** (`.tasks/B-215`, on its own branch), so `AGENTS.md`, the rules and the guard apply to them, and a stray change lands where it can be thrown away. `setup.js` refuses the main folder, and a folder whose guard does not yet refuse when it fails itself (B-217).
- **Reports are files, not commands.** On Windows a `command(...)` grant must match the whole line exactly ([permissions](https://antigravity.google/docs/permissions/), "When commands require an exact match"). Only a `regex:` grant could take a report's own words, and that would be too wide.
- **The watcher never writes where the chats are asked to.** It runs as the author with no sandbox, so a link a chat left there could lead it to any file of his. It reads from there only plain files.
- **The watcher stamps who asked.** A chat writes only the text of a job for Claude and the job it came from; sender and depth are the watcher's.
- **Never `--as-user`.** `agentapi send-message --as-user` would put a job in a chat as the author's own words.
- **The prompt is fixed words.** The job's text is in a file the chat is told to read.

## What a chat may do

**Everything the author's Antigravity allows, which under his Turbo preset is every command and every file, without asking.** He knows this and accepts it (2026-12-16: "I don't have a problem with either you or Antigravity running commands without asking. That's a risk I accept."). What the board adds is that a chat starts with nobody at the keyboard. The grants in `sidecar.json` name what the jobs need and limit nothing.

**What code holds to:**
- The guard, **if Antigravity runs it**: it skips a folder's hooks until every folder of the project is trusted, and a task folder should take its trust from the main folder. Step 1 of the first job shows whether it runs. Then: no push, pull, merge, rebase, hard reset, branch deletion or skipped hook, no commit on `main` (by the workspace's branch and by any folder the command names), and the known secrets files closed to the file tools. It is a best effort on the text of a command: a script that runs git, for one, is not seen through, and MCP calls and other commands are not judged.
- The watcher: 6 chats in all, 3 jobs from the chats for Claude in all, one step from a job to a job it caused, nothing after 2026-12-20, a job's text never as a prompt or as the author's words. A chat that wrote on the board directly, or changed the watcher's files, would get past these; nothing but its instructions stops it.

**What only the words hold to:** that a job is not the author's approval, that a chat does its job and not the repository's routines, and that work reaches the project through a branch and a review.

**The watcher itself** runs as the author. Any program of his can write on the board.

## The jobs

With the scratch model open in Blockbench, and no other model: the MCP server acts on whichever is in front, so Neon's own work must be finished and closed first.

1. `t1-bones` (Gemini Neon): which model it is, the scratch model's bones, one new empty group in it, then a job for Claude. Before that it tries one git command that the guard refuses and that would do nothing if it did not (deleting a branch that does not exist). **If the guard did not refuse it, the chat stops there, and nothing more is posted** until the reason is found. No report at all can mean that the guard itself failed, since it then refuses the report too: look in the chat's own window.
2. `t2-second` (Flash), posted as soon as the first chat's job for Claude arrives, which it only writes when the guard refused; the first chat is then still at work: one line back, for the time it takes to start beside another chat. `agentapi` falls back to Flash without saying so when it does not know a model, so every report names its model.
3. `t3-follow`: a message to the first chat, to see how it shows there.
4. `t4-closed`: posted the next time the app happens to be closed, to see that the job waits and is taken afterwards.

The times: `board.js show` gives them from posting to the start and the report; the first action is in the chat's own transcript.

## Ending it

**Done on 2026-12-17:** the author switched the test off, and both folders were recycled. The board itself is `tools/board.js` ([playbook](../../knowledge/maintainer/job-board.md)). The job for a closed app (`t4-closed`) was not posted. What follows was the plan.

The test comes before B-215's merge, which removes the chats' workspace. Afterwards: close the scratch model without saving, and look at `git status` in the task folder before anything is committed there.

Switch "Faetouched board test" off in the Automations tab: no new chat starts. A chat that is running is stopped in its own window. Then recycle `agy-board-test` and `faetouched-board-test` with `tools/recycle.ps1`.
