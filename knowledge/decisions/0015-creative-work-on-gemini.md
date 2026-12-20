---
type: Decision
title: 0015 Creative work on Gemini Neon XHigh
description: Work with no ground truth that wants creative taste (story and dialogue, a second opinion on proposals built from layers of creative decisions, true art drafts once a placeholder is tested) goes first to Gemini 4 Neon XHigh through tools/agy.js creative; when its quota runs out the session stops and the author decides on a fallback.
tags: [workflow, models, antigravity, art, writing]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-25T19:43:05Z }
files: [../../tools/agy.js, ../../tools/test-agy.js, ../../.claude/agy-routes.json, ../../.claude/routing-policy.md, ../../AGENTS.md]
---

# Context

Claude does the pack's engineering well: code, IDs, numbers, checks against dumps and the game. Some work has no such check. Whether dialogue sounds right, whether a layered design is memorable, whether a model reads well: only the author's eye can judge these. The author wants a second model with a higher level of creative taste for that kind of work. Gemini 4 Neon is already set up through Antigravity ([model routing](/maintainer/model-routing.md), "Antigravity (Google)"). In the B-054 Blockbench benchmark, both Neon runs at each effort met every hard rule.

# Decision

The author's call, 2026-11-25 (B-066). **Gemini 4 Neon at XHigh effort (`gemini-4-neon-xhigh`) is the first choice for work with no ground truth.** The test: if a script, a dump or the game can say the result is right, the work stays on Claude; if only the author's eye can, it goes to Gemini.

- **Creative writing:** story, dialogue, lore, quest and flavour text, in batches (`creative writer`). Names and one-off short lines stay with Claude: a longer think changes little there, and the author can easily change them.
- **A second opinion on proposals built from layers of creative decisions** (`creative critic`): when Claude is about to present the author with a whole system of creative choices ("here is the design, build as proposed?"), Gemini critiques it first and Claude revises. Simple choices put to the author, even subjective ones ("should this sub-biome go in that host?", "should this creature react to gases?"), need no second opinion. Technical plans still go to the analyst.
- **True art drafts** (`creative artist`, slice 2, not built yet): art that only needs to be there for first implementation and testing stays with Claude as placeholders. Once a thing is tested and ready to run in the pack, Neon makes a true draft (Blockbench model, texture, animation), and the author works from it: tweaking the geometry and painting over the textures. Final art stays the author's.
- **Mixed tasks are split** by what each part needs: Claude writes the files, formats and IDs, and Gemini writes the words or makes the art.
- **Briefs give context and criteria, not direction:** a brief carries everything Gemini needs to know and every requirement, and Gemini picks its own direction (voice, palette, mood). Its preamble tells it to read the knowledge base where relevant.
- **When the Gemini quota runs out, stop:** the run exits 5 with a `QUOTA:` line, and the session notifies the author, who decides whether there is a fallback. Never fall back to Claude unasked.

# Consequences

- `node tools/agy.js creative <writer|critic> <brief.md>` runs a read-only Gemini run, not gated on Claude's meter. The reply is the deliverable, in fixed sections, and the Claude session places or weighs it. The `creative` route in `.claude/agy-routes.json` sets the model (Neon XHigh) and a 45-minute default timeout.
- `artist` refuses until slice 2. It needs the Blockbench MCP inside a guarded agy run: `call_mcp_tool`, which `tools/agy-guard.js` doesn't allow, and its own Blockbench copy. B-054's `bench-guard.js` (`prototypes/blockbench-bench/` on `task/B-054`) is the model for that.
- Every agy command (`run`, `reddit`, `creative`) now detects agy's quota error, an `AGY_ERROR` line with `RESOURCE_EXHAUSTED` or code 429, and exits 5. `runs` shows these as `quota`.
- `AGENTS.md`'s art rule allows true drafts from Neon. Placeholders stay script-made, and final art and sounds stay the author's.
- XHigh is slow: a B-054 Neon XHigh Blockbench run took about 26 minutes, against 17 at High. Creative runs are worth starting early and in batches.

# Revisit if

- The author's efficacy benchmark for Antigravity (B-051's plan) shows another model or effort does creative work better per unit of quota.
- Gemini's quota runs out often enough that the author sets a standing fallback.
