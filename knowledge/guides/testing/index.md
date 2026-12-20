---
title: Testing & Verification
summary: Dev testing workflow, author playtest rules, headless server slots and checks, and light/test pack tiers.
kind: router
status: active
updated: 2026-12-20
---

# Testing & Verification

How Faetouched changes are verified — from automated headless servers and test-world runs down to concise author in-game checks.

| Guide | Scope |
|---|---|
| [Dev Loop & Author Playtest Rules](dev-loop-and-author-checks.md) | Reload vs restart matrix, reading game/crash logs, the 4 automation rules, the 9 author check-writing rules, and dev instance settings |
| [Headless Server & Slots](headless-server.md) | Running `tools/headless-test.js`, slots & memory budgets, `--bare`, `--test-world`, `hold`, ID/recipe checks, `trees/` caveat, and runtime traps |
| [Test Pack Tiers](test-packs.md) | Rules for `light`, `test`, and `full` tiers, `reference/testpack-tiers.json`, running `tools/testpack-list.ps1`, and open tier pins |

## Generated Artifacts & Related Lessons

- **Auto-generated mod drop lists:** [Test Pack Drop Lists](../../generated/testpack-drop-lists.md)
- **Suite & headless engineering lessons:** [Suite & Testing Lessons](../../lessons/suite-and-testing.md)
