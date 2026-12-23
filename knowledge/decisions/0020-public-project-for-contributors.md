---
title: "0020 A Public Project Built for Contributors and Agents"
summary: Why Faetouched is public, what that asks of docs, tracking and tooling, and why personal automation stays off on contributors' machines.
kind: decision
status: active
updated: 2026-12-22
covers:
  - CONTRIBUTING.md
  - .claude/settings.json
  - tools/maintainer.js
relates_to:
  - knowledge/decisions/0018-knowledge-v2-fractal-architecture.md
  - knowledge/decisions/0019-equal-agent-parity.md
---

# 0020 A Public Project Built for Contributors and Agents

## Context

Until 2026-12-19 Faetouched was a private repository run by one person and their agents. Work was tracked in a local file, and months of appended notes made pages hard to read. The author's reasons for changing that, in their own words (2026-12-19 and 2026-12-20):

- **Contribution and tracking:** "to allow people to easily provide contributions and track what needs done and is being worked on by a well-made github page", "optimized for other AI agents to interface with well", and "robust and feels good to use".
- **Readable knowledge:** "cleaner, human and agent parseable, consistent, and useful", instead of "a disparate mess of jumbled files with outdated clutter".
- **An open book:** "I have no problem with story/spoiler files being public... if it is relevant to what people want to contribute to, it should be public." Choices that were changed or reverted count too, as long as they are "structured to not interfere with anything", because "a history of choices and changes will be accessible".
- **No favoured tool:** "Our systems should be robust no matter which tools either is using."
- **Checks that last:** tools "that can be run as necessary, both now and in the future, to check that rules and standards are being followed well".

## Decision

- **Outsiders come first.** A change to rules, docs or tools is judged by whether a stranger, or a stranger's agent, can clone the repository and work without private context.
- **Tracking must be true.** GitHub Issues and the Project board show what is open, claimed and ready. A label or link that is wrong is a defect.
- **Open by default.** Design, story, decisions, reverted choices and maintainer guides are public. Only secrets, personal paths and personal logs stay out.
- **The past is kept, apart from the present.** Live pages describe now; history lives in `knowledge/archive/` and stays findable, labelled as history.
- **Personal automation is opt-in.** Shared hooks that depend on the maintainer's machine or private plugins do nothing unless that clone ran `git config faetouched.maintainer true` (`tools/maintainer.js`). Private plugins are enabled in the maintainer's user settings, never in the shared `.claude/settings.json`.
- **A rule worth keeping gets a check** in `tools/verify.js` or CI where one is practical.

## Consequences

- Contributors get the pack's own hooks (the KubeJS lint) and no messages about plugins they cannot install.
- The maintainer sets the opt-in once per clone. If it is lost, the personal hooks go quiet; `node tools/maintainer.js` shows the state.
- Story and art remain under `LICENSE-ASSETS`: readable by all, not free to reuse elsewhere.

## Revisit If

- Contributors need something that is still maintainer-only, or the volume of outside pull requests calls for required reviews.
