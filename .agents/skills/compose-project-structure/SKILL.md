---
name: compose-project-structure
description: "Scaffold and organize modular Kotlin Jetpack Compose projects and feature modules using app/src/main/res/ and <pkg>/{core/{helper,utils},model,services,state/globalstate,view/{component/globalcomponent,<feature>/{component,presentation,viewmodel}}}. Trigger naturally whenever the user starts a Kotlin or Jetpack Compose project, adds a Compose screen/ViewModel/component/state, or asks where to place Android/Compose files and folders."
---

# Compose Project Structure

Generate standardized Kotlin Jetpack Compose folder layouts, `mkdir -p` commands, and feature modules.

## When to Use

  - Scaffolding a new Kotlin/Compose project or adding a feature module (`component`, `presentation`, `viewmodel`).
  - Placing files across `res`, `core`, `model`, `services`, `state`, or `view`.

## Clarification Gate

Before outputting trees, shell commands, or code, confirm:

1.  **Target & Names**: New project (Project Name + package `com.xxx.yyy`) or new feature (`<feature_name>`).
2.  **Deliverables**: Folder tree and `mkdir -p` only, or also starter Kotlin files and agent rule files.
3.  **Initial Features**: Feature folders to create under `view/` (e.g., `splash`, `login`, `home`).

Skip only if required parameters are provided and immediate generation is requested (*"langsung buat"* / *"skip klarifikasi"*).

## Standard Layout & Responsibilities

``` text
app/src/main/
├── res/{drawable,font,values}/
└── java/<package_path>/
    ├── core/{helper,utils}/
    ├── model/
    ├── services/
    ├── state/globalstate/
    └── view/
        ├── component/globalcomponent/
        └── <feature_name>/{component,presentation,viewmodel}/
```

  - `res/`: Drawables, fonts, strings, colors, and XML themes (`../../../app/src/main/assets` for raw JSON/files).
  - `core/{helper,utils}`: Extensions, formatters, validators, Material 3 theme files, and constants.
  - `model/`: Data classes, DTOs, and serialization models.
  - `services/`: Retrofit APIs, Room DBs, DataStore, and SDK wrappers.
  - `state/globalstate/`: App-wide reactive state (`StateFlow` / `CompositionLocal`).
  - `view/component/globalcomponent/`: Stateless composables reused across 2 or more features.
  - `view/<feature_name>/`: Feature-isolated `presentation/` (screen + route entry), `viewmodel/` (`ViewModel` + `UiState`), and `component/` (stateless feature-only composables).

## Gotchas

  - Keep composables in `globalcomponent/` and `<feature>/component/` stateless; inject `ViewModel` at the `presentation/` screen level.
  - Keep `res/` under `../../../app/src/main/res` and do not add unrequested `domain/` or `data/` layers.
