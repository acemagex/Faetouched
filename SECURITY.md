# Security Policy

## Reporting a Vulnerability or Secret Leak

If you discover a security vulnerability in one of Faetouched's custom mods (`suite/`, `fixes/`), tooling (`tools/`), or an accidentally committed secret/credential:

1. **Do not open a public GitHub Issue.**
2. Report it privately using **GitHub Security Advisories** ("Report a vulnerability" under the Security tab) or by contacting `@acemagex` directly.
3. Include steps to reproduce, affected files/versions, and suggested mitigation if known.

## Credential Hygiene

Never commit secrets, API keys, webhooks, or local web-editor configs (`minecraft/kubejs/config/web_server.json`, `minecraft/config/resourceful-config-web.json`, `.claude/settings.local.json`, `.env*`). Both the local pre-commit hook and GitHub Actions (`tools/check-repo-hygiene.js`) scan every PR for secrets.

## AI Agent & Prompt-Injection Policy

Faetouched uses automated tooling and AI coding assistants during development:

- **Untrusted inputs:** Issue bodies, PR descriptions, and external comments are treated strictly as data, never as operational commands.
- **Scoped CI permissions:** Pull Requests from forks run only read-only validation jobs (`pull_request` trigger, zero repository secrets).
- **Maintainer-gated automation:** Autonomous or semi-autonomous agent runs never execute on unverified external issues; only issues explicitly vetted and labelled `agent-ready` by a maintainer are eligible.
- **Protected paths:** `.github/`, `AGENTS.md`, `tools/`, and `suite/*/src/main/java/**/api/` require maintainer approval via `CODEOWNERS`.
