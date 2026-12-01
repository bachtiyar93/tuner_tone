---
name: api-contract-integrator
description: "Generate API contracts, strict non-null Kotlin or Dart models, networking services, and dummy JSON fixtures with usage docs (or local UI mock data when requested), using non-null defaults (\"\", 0, 0.0, false, []) instead of null. Trigger naturally whenever the user works with endpoints, APIs, JSON/cURL/OpenAPI payloads, DTOs/models, networking layers, or mock/dummy data in Kotlin or Dart."
---

# API Contract Integrator

Create typed API contracts, null-safe models, networking services, and dummy JSON fixtures without `null` defaults or `Any`/`dynamic` types.

## When to Use

  - Integrating endpoints, parsing JSON/cURL/OpenAPI into Kotlin or Dart models, or creating networking/local mock data.

## Clarification Gate

Before generating models, services, JSON fixtures, or contract docs, confirm:

1.  **Tech Stack**: Kotlin (Jetpack Compose) or Dart (Flutter).
2.  **Dummy Mode**: Networking dummy (`dummy/*.json` + `dummy/README.md`) or local UI dummy (in-memory only, no `dummy/` folder).
3.  **Endpoint & Payload**: HTTP method, path, and request/response fields or sample JSON.

Skip only if required parameters are given and immediate generation is requested (*"langsung buat"* / *"skip klarifikasi"*).

## Non-Null & Workflow Rules

  - **Strict Types & Non-Null Defaults**: Never use `Any` or `dynamic`, and never use `null` for empty fields. Coalesce incoming nulls to `""` (`String`), `0` (`Int`/`Long`), `0.0` (`Double`/`Float`), `false` (`Boolean`), `[]` (`List`), or an empty nested model instance.
  - **Networking Dummy Mode**: Create `dummy/*.json` fixtures and `dummy/README.md` (purpose, endpoint spec, field/default table, mock interceptor wiring and switch to live API) plus `model/` and `services/` code.
  - **Local Dummy Mode**: Output in-memory Kotlin/Dart mock data directly and omit the `dummy/` folder and contract docs.

## Gotchas

  - Verify zero nullable defaults or `null` values in generated JSON fixtures and model fallbacks.
