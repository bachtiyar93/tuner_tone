---
name: safe-conventional-commit
description: "Audit staged changes for secrets, AI attribution, and skill/agent files, run linter checks, and output structured Conventional Commit messages with exact modified line ranges and impact summaries. Trigger naturally whenever the user wants to commit changes, write a commit message, audit a diff or staged changes before push, or run lint checks for a commit."
---

# Safe Conventional Commit

Audit staged changes, verify linter health, and format Conventional Commits with exact line ranges and impact analysis.

## When to Use

  - Generating a git commit message, auditing staged changes, or preparing a commit/push.

## Clarification Gate

Before generating a commit message or running git commands, confirm:

1.  **Diff & Line Changes**: Pasted `git diff` or modified files with line ranges when workspace diff is not provided.
2.  **Repository Privacy**: `private` vs `public` if secrets, keys, internal endpoints, or sensitive configs appear in the diff.
3.  **Execution Mode**: Commit message text only, or execute `git commit` after checks pass.

## Audit & Commit Workflow

1.  **Linter & Architecture Check**: Apply stack linter/type/import rules (`flutter analyze`, `dart analyze`, `ktlintCheck`, `detekt`, or project equivalent); report exact file and line numbers on failure.
2.  **Security & Repository Audit**:
      - Never add AI co-author trailers, AI attribution, or AI-generated notes.
      - Never stage or commit AI agent/skill files (`../..`, `.skills/`, `AGENTS.md`, `GEMINI.md`, `CLAUDE.md`, `.cursorrules`, `.github/copilot-instructions.md`); unstage if present and add to `.gitignore` / `.git/info/exclude`.
      - Block commits containing secrets, keys, tokens, `.env`, keystores, or internal credentials on `public` or unconfirmed repos; allow env configs only when the user explicitly confirms a `private` repo.
3.  **Commit Format**: Output `<TYPE>: <Feature Name>` (`FEAT`, `FIX`, `REFACTOR`, `CHORE`, `DOCS`, `TEST`, `PERF`) with `Description:` (`path (lines X-Y): change`) and `Impact:` bullets.

## Gotchas

  - Never invent line numbers or guess changes when the diff is missing.
  - Never commit sensitive credentials unless repository privacy is explicitly confirmed as `private`.
