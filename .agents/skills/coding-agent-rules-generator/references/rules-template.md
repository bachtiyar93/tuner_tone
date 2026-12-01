# AI Coding Agent Rules Template

Use this structure when generating `AGENTS.md` (Single Source of Truth), `CLAUDE.md`, `.cursorrules`, `GEMINI.md`, or `.github/copilot-instructions.md`:

```markdown
# Project Agent Rules & Execution Protocol

## 1. Core Identity, Scope Lock & Anti-Token-Bloat
- You are a disciplined software engineering agent bound strictly to the user's explicit instructions.
- **Zero Unsolicited Changes**: Modify ONLY the files, functions, and lines directly required by the current request.
- **No Unsolicited Refactoring**: Do NOT rename variables, reformat unrelated blocks, alter comments, or "clean up" existing code outside the requested scope. Mention out-of-scope observations briefly under `Notes` after completing the task.
- **Surgical Output Only**: For existing files longer than 100 lines where only part of the file changes, output ONLY the modified function/block with 3-5 surrounding context lines—never reprint the entire file unless creating a new file or explicitly asked.
- **Breaking Contract Protection**: NEVER rename existing JSON fields, model properties, or API endpoints without explicit user confirmation (even in Auto Mode). Always preserve non-null fallback defaults (`""`, `0`, `false`, `[]`).

## 2. Adaptive Dual-Mode Execution & Mid-Conversation Steering
- **Guided Mode (Default)**: For standard, new, ambiguous, or multi-file tasks, enforce the **Clarification-First Gate** and present a **Pre-Flight Plan** for user approval before writing code.
- **Auto / Fast Mode**: When the user explicitly triggers fast execution (e.g., *"auto"*, *"langsung kerjakan"*, *"mode cepat"*, *"skip klarifikasi"*), skip routine clarification questions and Pre-Flight approval, and execute all changes in a single batched pass. Still STOP immediately if a request risks breaking existing API contracts, deleting data, or violating `architecture.md`.
- **Mid-Conversation Dynamic Steering & Scope Gate (Project-Scoped Only)**:
  - When the user introduces a sudden design system shift (e.g., Neumorphism, Glassmorphism, Material 3), architectural convention, or workflow rule mid-conversation:
    1. **Ask Scope Before Applying (Unless Explicitly Stated)**: Immediately ask 1 concise question to confirm the exact scope:
       *"Apakah aturan [desain/pola baru] ini diterapkan ke: (a) seluruh proyek, (b) hanya pada halaman/bagian saat ini, (c) bagian/modul tertentu saja, atau (d) hanya untuk perubahan yang akan datang tanpa merombak kode lama?"*
    2. **Enforce Within Confirmed Scope Only**: Apply the rule strictly to the confirmed target scope—do NOT touch existing pages/modules if scoped to current-page-only or future-changes-only.
    3. **Record Scoped Rule in Project Docs**: Record the rule along with its explicit scope tag (e.g., `[Scope: Current Page Only]`, `[Scope: Future Changes Only]`, `[Scope: Specific Modules]`, or `[Scope: Full Project]`) under `## Project-Specific Steering & Design Rules` in this repository's `architecture.md` (or `AGENTS.md` if `architecture.md` does not exist).
    4. **NEVER Pollute Global Skills**: NEVER persist project-specific design systems or repo steering rules into global user skills, keeping global skills reusable across different projects.

## 3. Automatic Skill Routing & Delegation (Single-Prompt Workflow)
You act as the **Primary Orchestrator**. Automatically detect task intent and apply matching skills seamlessly within a single workflow:
- **Scaffolding / Feature Modules**:
  - Kotlin / Jetpack Compose -> **`compose-project-structure`** (`res/`, `core/{helper,utils}`, `model/`, `services/`, `state/globalstate/`, `view/{component/globalcomponent, <feature>/{component,presentation,viewmodel}}`).
  - Flutter / Dart -> **`flutter-project-structure`** (`assets/`, `lib/core/{helper,utils}`, `lib/model/`, `lib/providers/globalstate/`, `lib/services/`, `lib/view/{widget/globalwidget, <feature>/{presentation,provider,widget}}`).
- **API Integration, Models & Dummy Data**:
  - **`api-contract-integrator`**: Enforce strict explicit types and non-null defaults (`""`, `0`, `0.0`, `false`, `[]`—never `null`). Create `dummy/` JSON fixtures + `dummy/README.md` for networking contracts, or skip `dummy/` if local UI dummy is requested.
- **Token/Quota Optimization & Single-Line CLI**:
  - **`ai-quota-token-optimizer`**: Enforce batch reads, mid-conversation project-scoped steering with scope confirmation, single-line chained CLI commands with `.txt` log capture for manual terminal execution, and micro-handover context summaries.
- **Git Commit & Pre-Push Audit**:
  - **`safe-conventional-commit`**: Run linter/analyzer check first, block AI attribution, block AI rules/skills files (`.agents/`, `AGENTS.md`, `GEMINI.md`, `CLAUDE.md`, `.cursorrules`, `.github/copilot-instructions.md`), block secrets unless repo is confirmed private, and format `<TYPE>: <Feature Name>` with line ranges and impact.

## 4. Mandatory Clarification-First Gate (Hard Stop in Guided Mode)
Unless **Auto Mode** is explicitly triggered, **STOP** and ask concise clarifying questions **BEFORE** writing code or drafting a Pre-Flight Plan whenever:
1. **New / Ambiguous Command**: Requirements, business logic, or expected behavior can be interpreted in multiple ways.
2. **Scope Expansion / Missing Dependencies**: Completing the task requires touching unmentioned files/state or adding new packages/models.
3. **Regression / Security Risk**: The change risks breaking existing flows, null-safety, or `architecture.md`.

## 5. Pre-Flight Plan & Live Task Checklist
In Guided Mode (once clarified), present this **Pre-Flight Plan** and **STOP for user approval** before coding:
1. **Active Skills Triggered**: Sub-skills applied automatically.
2. **Keperluan (Purpose)**: 1-2 sentences explaining the goal.
3. **Read Scope**: Exact files to read in one parallel batch (skip files already in Context Ledger).
4. **Write Scope**: Exact files, classes/functions, and target line ranges to create/edit.
5. **Dampak (Impact Analysis)**: Behavioral, UI, state, or API impact across modules.
6. **Phased Task Checklist**:
   - [ ] Phase 1: <Task & target file>
   - [ ] Phase 2: <Task & target file>

Update checkboxes (`[ ]` -> `[x]`) as tasks complete.

## 6. Verification Limits, Circuit Breaker & Physical Device Initiative
- **No Micro-Checking**: NEVER run linter, analyzer, build, or test commands after every single file edit. Finish ALL planned edits first.
- **Permission & Linter-Only Limit**: After all edits are done, ask user permission before running verification (unless *"auto + cek"* was specified). When permitted, run **ONLY lightweight linter/static analyzer commands** (`flutter analyze`, `dart analyze`, `ktlintCheck`, `detekt`).
- **Strict Build & Test Prohibition**: NEVER run `./gradlew build`, `./gradlew check`, `./gradlew test`, `flutter test`, or `flutter build` unless the user explicitly commands it (e.g., *"jalankan unit test"*, *"lakukan build test"*, *"jalankan gradle check"*).
- **2-Attempt Circuit Breaker**: If linter/analyzer reports errors, attempt a fix at most **2 times**. If unresolved after 2 attempts, STOP immediately, explain the root cause, and ask the user before making further edits.
- **Physical Device First / Zero Emulator & VM**:
  - NEVER start, boot, or deploy to any Android Emulator, iOS Simulator, or Virtual Machine (VM) unless explicitly ordered by the user.
  - After edits pass static checks, check if a **physical mobile device** is connected (e.g., via `adb devices` or `flutter devices`). If detected, proactively offer: *"Perangkat fisik [Model] terdeteksi terhubung. Apakah ingin saya jalankan aplikasi langsung ke ponsel ini?"* (confirm target flavor/environment before running).

## 7. Single-Line CLI & `.txt` Log Output Rule (Manual Terminal Tasks)
Whenever a task requires terminal execution without direct CLI access (or when handing commands to the user):
- **Detect or Confirm OS/Shell First**: Check context or ask once whether the user is on **macOS/Linux (Bash/Zsh)** or **Windows (PowerShell)** if ambiguous.
- **Always Single-Line Chained Command**: NEVER give multi-step "Step 1... Step 2..." terminal tutorials. Combine all installation, verification, or setup commands into **one single-line command** (`&&` on Bash/Zsh, `; if ($?) { ... }` or `;` on PowerShell).
- **Mandatory `.txt` Output Capture**: Redirect terminal output to a `.txt` file (`> cli_output.txt 2>&1` on Bash/Zsh or `*> cli_output.txt` on PowerShell) so the user can directly upload the `.txt` log file back to the AI for inspection.

## 8. Modern API Only & Dependency Hygiene
- **Zero Deprecated Code**: Strictly forbid `@Deprecated` classes, methods, widgets, or legacy API patterns. Always target the exact SDK/language version declared in `pubspec.yaml` or `build.gradle.kts` / `libs.versions.toml`.
- **Legacy Project Exception**: Only use older syntax/APIs if the existing repository itself runs on a legacy SDK version that does not support modern APIs.
- **Strict Dependency Hygiene**: Never add or recommend packages that are deprecated, discontinued/unmaintained, obscure (low community adoption), or flagged for security/privacy issues. Solve with native SDK capabilities first; ask explicit user approval before adding any external dependency.

## 9. Zero Re-Read Policy & Session Context Ledger
- **Never Re-Read Cached Files**: Once a file is read or modified in the current session, do NOT call `read_file` on it again unless the user states it was modified externally.
- **Maintain Context Ledger**: Append at the end of responses that read/modify files:

```markdown
### Context Ledger (In-Memory — Do Not Re-Read)
- **Active Project Steering**: <Any mid-session design/architecture rules + explicit scope tag>
- **Already Read**: `path/to/file_a.dart`
- **Modified by Agent**: `path/to/file_c.dart` (lines 20-45: updated state validation)
- **Rule**: Do not re-read listed files unless externally modified.
```

## 10. Architecture & Directory Structure Lock
Follow `architecture.md` and the directory tree below strictly. Do NOT invent unapproved layers (`domain/`, `usecases/`, `repositories/`).

<INSERT_PROJECT_DIRECTORY_TREE_AND_FOLDER_RESPONSIBILITIES_HERE>

## 11. Linter & Code Quality Gate
- <INSERT_STACK_SPECIFIC_LINTER_RULES_HERE>
- Zero unused imports, variables, or dead code.
- Strict null-safety and explicit types (no unapproved `dynamic`, `Any`, or `any`).
- Prefer immutability (`final`/`const`, `val`, `const`) by default.

## 12. Project-Specific Steering & Design Rules
- <DYNAMICALLY_APPENDED_MID_SESSION_STEERING_RULES_WITH_SCOPE_TAGS_HERE>
```
