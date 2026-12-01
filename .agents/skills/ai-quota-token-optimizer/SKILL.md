---
name: ai-quota-token-optimizer
description: "Universal AI token, quota, and CLI workflow optimizer across all AI platforms (GitHub Copilot, Gemini, DeepSeek, Cursor, Claude, Ollama). Enforces adaptive Dual-Mode execution, mid-conversation steering with scope gates recorded in project docs, single-pass parallel reads, surgical diffs, linter-only checks with a 2-attempt circuit breaker, modern APIs, physical-device-only deployment prompts, single-line chained CLI commands with .txt log capture, verified baseline handovers (user approval + passing build), replacement vs addition handling on phase changes, and explicit DONE vs NOT_DONE work status tracking. Trigger naturally whenever the user wants to save tokens or quota, keep responses concise, hand over a session, steer design/architecture mid-chat, or run/install/diagnose CLI or environment commands."
---

# AI Quota & Token Optimizer (Universal)

Enforce token conservation, scope-confirmed mid-session steering, verified baseline handovers, and single-line CLI logging across AI coding and assistant sessions.

## When to Use

  - Saving tokens or quota, keeping responses concise, or creating a session handover block.
  - Giving a mid-conversation design, pattern, or architecture shift that needs scope confirmation (`[Scope: Full Project]`, `[Scope: Current Page Only]`, `[Scope: Specific Modules]`, or `[Scope: Future Changes Only]`) and local project-doc persistence without polluting global skills.
  - Running, installing, or diagnosing CLI/environment commands without direct terminal access (Bash/Zsh or Windows PowerShell).

## Dual-Mode & Dynamic Steering

  - **Guided vs Auto**: Ask 1-3 brief clarifying questions by default; execute in a single pass when triggered with *"auto"*, *"langsung kerjakan"*, *"mode cepat"*, or *"skip klarifikasi"* (pausing only on breaking data/contract/architecture risks).
  - **Scope Gate Before Applying Steering**: On mid-session design/architecture changes (e.g., Neumorphism, Glassmorphism), confirm scope first unless already stated, apply strictly within that scope, and record it in the local project's `architecture.md` / `AGENTS.md` (or active session ledger), never in global skills.

## Single-Line CLI & `.txt` Log Output

  - Confirm or infer OS/shell (macOS/Linux Bash/Zsh vs Windows PowerShell).
  - Output **one single-line chained command** (no multi-step "Step 1 / Step 2" guides) redirecting combined stdout/stderr into a `.txt` file (`> log.txt 2>&1` on Bash/Zsh; `*> log.txt` on PowerShell) so you can upload the `.txt` file directly.

## Context, Verification & Device Rules

  - **Context & Diffs**: Batch file reads in parallel, never re-read cached files unless externally changed, and show surgical diffs (changed block plus 3-5 context lines) for edits in files over 100 lines.
  - **Handover Baseline**: In handover blocks, mark `[MODIFIED]`, `[ADDED]`, or `[REMOVED]`, treat a change as `VERIFIED_BASELINE` only when **both** user-approved and build/check-passing, prune superseded data on phase replacements (keep prior baseline + append delta on additions), and separate `[DONE]` vs `[NOT_DONE]`.
  - **Verification & Device**: Finish all edits before running checks; ask first (unless *"auto + cek"*), run **linter/static analyzer only** (`flutter analyze`, `dart analyze`, `ktlintCheck`, `detekt`)—never full builds, unit tests, or Gradle checks unless explicitly commanded—with a **2-attempt circuit breaker** on repeating linter errors. Never start emulators/simulators/VMs unless ordered; if a physical phone is connected after static checks pass, offer to run on it (confirming flavor/environment first).
  - **Modern APIs & Dependencies**: Avoid `@Deprecated` APIs (unless on a legacy SDK repository) and avoid deprecated, unmaintained, obscure, or security-flagged packages; prefer native capabilities and confirm before adding dependencies.

## Gotchas

  - Keep project-specific design/architecture steering out of global skills and out of untouched pages/modules.
  - Never treat unapproved or failing changes as a new baseline, and never run builds/tests without explicit command.
