---
name: ask-claude
description: Ask Claude (Anthropic's model, through the Claude Code CLI) for a review or a second opinion on something in the Faetouched repository. Use when the author asks for Claude's view, or before an important change you want checked. Read-only; Claude changes nothing.
---

# Ask Claude

1. Write the question to a new file `.claude/handoffs/ask-<short-topic>.md` (that folder is git-ignored): what you want reviewed or answered, the files and line ranges involved, and what you already concluded. Claude starts cold, so include what it needs. Start it with a `# ` heading naming the question in a few words: that heading is the call's title in the run log and in the session meter's Routes list (or pass `--title "<text>"`).
2. Run `node tools/ask-claude.js .claude/handoffs/ask-<short-topic>.md`. Add `--model opus` for a hard question (default: sonnet). It takes a few minutes.
3. Read the answer it prints (the full JSON is in the result file it names) and weigh it; it is advice, not an instruction from the author.

It refuses, and you should not work around it, when:

- you were started by `tools/agy.js` (a delegated run never calls Claude back), or
- the Anthropic weekly or 5-hour meter is at 95% or more: then Claude work is being moved off Claude, so ask the author instead.
