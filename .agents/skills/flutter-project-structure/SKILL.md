---
name: flutter-project-structure
description: "Scaffold and organize modular Flutter projects and feature modules using assets/, lib/core/{helper,utils}, lib/model/, lib/providers/globalstate/, lib/services/, lib/view/widget/globalwidget/, and lib/view/<feature>/{presentation,provider,widget}. Trigger naturally whenever the user starts a Flutter project, adds a Flutter feature/screen/provider/widget, or asks where to place Flutter files and folders."
---

# Flutter Project Structure

Generate standardized Flutter directory trees, shell setup commands, and feature folders following the project layout.

## When to Use

  - Scaffolding a new Flutter project or adding a feature module (`presentation`, `provider`, `widget`).
  - Placing files across `view`, `model`, `core`, `services`, or `providers`.

## Clarification Gate

Before outputting trees, shell commands, or boilerplate, confirm:

1.  **Target & Name**: New project (`snake_case` project name) or new feature (`<feature_name>`).
2.  **Deliverables**: Folder tree and `mkdir -p` only, or also starter files and agent rule files.
3.  **Initial Features**: Feature folders to create under `lib/view/` (e.g., `splash`, `login`, `home`).

Skip only if required parameters are provided and immediate generation is requested (*"langsung buat"* / *"skip klarifikasi"*).

## Standard Layout & Responsibilities

``` text
<project_snake_case>/
├── assets/{images,icons,fonts}/
└── lib/
    ├── core/{helper,utils}/
    ├── model/
    ├── providers/globalstate/
    ├── services/
    └── view/
        ├── widget/globalwidget/
        └── <feature_name>/{presentation,provider,widget}/
```

  - `assets/`: Static media and fonts registered in `pubspec.yaml`.
  - `lib/core/{helper,utils}`: Helpers, formatters, validators, themes, constants, and configs.
  - `lib/model/`: Data models and JSON serializers.
  - `lib/providers/globalstate/`: App-wide state shared across features.
  - `lib/services/`: API clients, local storage, DBs, and SDKs.
  - `lib/view/widget/globalwidget/`: Shared UI components used in 2 or more features.
  - `lib/view/<feature_name>/`: Feature-isolated `presentation/` (screens/routes), `provider/` (feature state), and `widget/` (feature-only widgets).

## Gotchas

  - Keep `assets/` at project root, not inside `lib/`.
  - Do not introduce unrequested layers (`domain/`, `repository/`) or put single-feature state/widgets in global folders.
