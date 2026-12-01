---
name: adaptive-project-context-reader
description: "Load project context in phases (session start, mid-session topic shift, real-time debugging/edits) and selectively offer targeted files, an all_code.txt bundle command, or local search/indexing options without broad scans on small tasks. Trigger naturally whenever the user starts working on a codebase, switches features/modules mid-session, debugs or edits code, or asks how to read/bundle/index project context efficiently."
---

# Adaptive Project Context Reader

Read only the project context needed for the active task and session phase so token usage stays lean.

## When to Use

  - Starting work on a codebase, shifting features/modules mid-session, or debugging/editing when required files or context bundles are missing.

## Phased Context Workflow

1.  **Check Ambiguity & Phase**: Confirm unclear goals/modules first. Otherwise match the phase:
      - **Session Start**: Map structure, entry points, and architecture lightly before reading deep files.
      - **Mid-Session Shift**: Read only files tied to the new feature/layer/contract and drop stale earlier context.
      - **Real-Time Execution**: Inspect only the exact files, errors, or symbols involved.
2.  **Offer Context Artifacts Selectively**: When sources are missing, propose one best fit plus at most two short alternatives matched to repo scale:
      - **Targeted Files**: Best for focused fixes or single-layer edits.
      - **`all_code.txt` Bundle**: Best for small-to-medium repos or cross-file reviews (excluding build, cache, and dependency folders).
      - **Local Vector/Search Setup**: Best for large repos; note chat cannot persist a local vector DB on its own and offer a local indexing script or symbol search instead.

## Gotchas

  - Never generate `all_code.txt` or vector setups for quick conceptual questions or tiny single-file fixes.
