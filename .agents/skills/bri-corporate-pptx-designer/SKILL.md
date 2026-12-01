---
name: bri-corporate-pptx-designer
description: "Create BRI corporate presentation slides, slide decks, and PPTX decks modeled on the BRI / Danantara Indonesia template (#FFFFFF canvas, #00529C navy, #F37021 orange, #64B5F6 right-edge bar on cover/dividers, BRI building motif, Calibri typography, As-Is vs To-Be flow diagrams, Baru pills, tables, and footers) with humanized prose free of em-dashes, emojis, semicolons, excessive bolding, or colon-prefixed list items. Trigger naturally whenever the user asks to make BRI slides, presentations, pitch/comparison decks, or PPT/PPTX materials from flows, specs, comparisons, or notes."
---

# BRI Corporate PPTX Designer

Build BRI / Danantara Indonesia styled `.pptx` decks and presentation layouts using clean, natural prose that follow the attached BRI presentation template design.

## When to Use

  - Creating slides, decks, or `.pptx` files styled after the BRI / Danantara Indonesia presentation template from flows, specs, comparisons, or notes.
  - Any request asking for BRI slides, BRI presentations, or BRI decks even when paired with detailed comparisons, technical stacks, or broad requirements.

## Clarification Gate

Before writing `python-pptx` code or generating slides, confirm:

1.  **Topic & Flow**: Title, main flow (As-Is vs To-Be, journey, tables), and core points.
2.  **Audience & Depth**: Executive summary vs product/engineering detail.
3.  **Assets & Length**: Brand assets/reference files to include and target slide count.

Skip only if full specs are given and immediate creation is requested (*"langsung buat"* / *"skip klarifikasi"*).

## Visual & Writing Rules

  - Read `references/bri-slide-design-spec.md` via `skills:get_skill_resources` before coding (`13.333 x 7.5` in widescreen, `#FFFFFF` background, `#00529C` navy, `#F37021` orange, `#64B5F6` right-edge accent bar on cover and divider slides, `Calibri`, flat shapes with `shadow.inherit = False`).
  - Match the BRI template visual design across slides:
      - **Cover & Section Dividers**: Pure white canvas with `#64B5F6` vertical strip on the far right edge, `Danantara Indonesia` and `BRI Bank Rakyat Indonesia` branding, `#00529C` bold title, optional metadata/section subtitle, and right-side BRI building/tower visual with a rounded `#00529C` border frame accent.
      - **Content Slides**: Pure white canvas, `Danantara Indonesia` top-left header, `BRI Bank Rakyat Indonesia` top-right header, `#00529C` title, flow diagrams or As-Is vs To-Be layouts with orange `Baru` badges, clean tables, soft callout banners (`#FFF4ED` / `#EEF5FC` / `#F4F6F9`), and bottom footer with deck title on the left and page number on the right.
  - Enforce humanized copy: no `--`, `—`, or `–`; no emojis/decorative icons; no `;`; no bold lead-in bullets or `**Label**: text` list items; keep cards to 1-3 short lines (`10.5 pt`) and cite current verified data in a closing `Sumber Referensi` slide when external facts are used.

## Workflow

1.  Confirm requirements via the Clarification Gate.
2. Load `references/bri-slide-design-spec.md` and plan archetypes (Cover, Section Dividers, Flow, Comparison, Table, Backlog).
3.  Generate `.pptx` via `python-pptx` (or matching slide deck layout), audit all slide text against the writing rules, and summarize the output.

## Gotchas

  - Never cram dense prose onto one card; split complex flows across vision and detail slides.
  - Tune `shape.adjustments[0]` (`0.04`-`0.06` for cards, `0.5` for `Baru` pills) and disable default shape shadows.
