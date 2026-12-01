---
name: coding-agent-rules-generator
description: "Generate concise AI coding agent rules (AGENTS.md and 1-line IDE wrappers) that route to project-structure, api-contract-integrator, safe-conventional-commit, and ai-quota-token-optimizer with strict typing, immutability, and explicit scope gates. Trigger naturally whenever the user wants agent instructions, rules files, or project guidelines for AI coding tools (such as AGENTS.md, GEMINI.md, CLAUDE.md, .cursorrules, or Copilot instructions)."
---

# Coding Agent Rules Generator

Generate concise primary orchestrator rules (`AGENTS.md` plus lightweight IDE wrappers) that route tasks to specialized skills while enforcing stack architecture, strict typing, and execution guardrails.

## When to Use

  - Creating or updating `AGENTS.md`, `CLAUDE.md`, `GEMINI.md`, `.cursorrules`, or `.github/copilot-instructions.md`.
  - Routing multi-skill workflows across scaffolding, API contracts, commits, and token optimization.

## Clarification Gate

Before generating rule files, ask concise questions to confirm:

1.  **Tech Stack**: Flutter (Dart), Kotlin (Jetpack Compose), or other stack.
2.  **Rule Files**: `AGENTS.md` as source of truth with 1-line wrappers (`GEMINI.md`, `CLAUDE.md`, `.cursorrules`, `.github/copilot-instructions.md`), or a single specific file.
3.  **Existing Configs**: Any `architecture.md` or linter configs (`analysis_options.yaml`, `detekt.yml`, `.eslintrc`) to include.

Skip only if all details are specified and immediate generation is requested (*"langsung buat"* / *"skip klarifikasi"*).

## Default Rules & Routing

  - **Sub-Skill Routing**: Map scaffolding to `flutter-project-structure` / `compose-project-structure`, API/JSON/dummy tasks to `api-contract-integrator`, token/handover/CLI/steering limits to `ai-quota-token-optimizer`, copy-paste/table formatting to `clean-codeblock-output`, and git commits/audits to `safe-conventional-commit`.
  - **Architecture Defaults**:
      - Flutter: `assets/` at root; `lib/core/{helper,utils}`, `lib/model/`, `lib/providers/globalstate/`, `lib/services/`, `lib/view/{widget/globalwidget,<feature>/{presentation,provider,widget}}`.
      - Compose: `../../../app/src/main/res`; `<pkg>/{core/{helper,utils},model,services,state/globalstate,view/{component/globalcomponent,<feature>/{component,presentation,viewmodel}}}`.
      - General: Isolate `core/`, `models/`, `services/`, `state/`, and `view/` by feature.
  - **Code & Execution Standards**: Enforce strict non-null/non-dynamic types, immutability by default, zero unused imports/dead code, modern non-deprecated APIs, dependency approval before adding packages, linter-only checks (2-attempt circuit breaker), physical-device-first run policy (no emulator/VM unless ordered), single-line `.txt`-logged CLI commands, scope-gated mid-session steering in project docs, and token/handover rules from `ai-quota-token-optimizer`.

## Workflow

1.  Confirm stack, target files, and existing configs via the Clarification Gate.
2. Read `references/rules-template.md` via `skills:get_skill_resources` when available and apply provided configs or defaults.
3.  Output copy-paste-ready rule files under 320 lines in fenced code blocks and note any default assumptions used.

## Gotchas

  - Keep rules binary and verifiable (no vague "keep code clean" lines).
  - Do not repeat full `ai-quota-token-optimizer` procedures verbatim; reference it and keep only the routing and stack rules.
