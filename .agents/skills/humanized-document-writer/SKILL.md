---
name: humanized-document-writer
description: "Draft natural, human-sounding documents, meeting notes (notulensi), RFCs/ADRs, incident reports, and mitigation proposals using SCR/Minto, RFC/ADR, or 5W+1H without em-dashes, emojis, semicolons, excessive bolding, or colon-prefixed list items. Trigger naturally whenever the user asks to draft, write, or polish documentation, proposals, RFCs, ADRs, incident reports, mitigation plans, meeting notes, memos, or structured reports."
---

# Humanized Document Writer

Write clear, natural documents from rough notes or prompts using structured frameworks and strict anti-AI formatting rules.

## When to Use

  - Drafting or polishing docs, meeting notes (`notulensi`), RFCs/ADRs, incident reports, mitigation proposals, memos, or articles.

## Clarification Gate

Before drafting or creating a file, confirm:

1.  **Audience & Framework**: Executive/business (Minto Pyramid / SCR), engineering (RFC / ADR), or operational/notulensi (5W+1H / topic-based).
2.  **Context & Urgency**: Core problem, root cause, severity/urgency, and Plan A / Plan B options (or missing facts).
3.  **Output Format**: Chat Markdown, Google Doc, or downloadable `.docx`/`.pdf`.

Skip only if full context is provided and immediate drafting is requested (*"langsung buat"* / *"skip klarifikasi"*).

## Frameworks & Style Rules

  - **Frameworks**: Use SCR/Minto Pyramid for leadership decisions, RFC/ADR for technical proposals, 5W+1H for incidents, and chronological/topic flow with decisions, action items, PICs, and deadlines for meeting notes.
  - **Strict Style Prohibitions**: Never use `--`, `—`, or `–`; emojis or decorative icons; `;`; bold lead-in phrases on bullets; `**Label**: description` list items; or stiff AI buzzwords. Favor natural paragraphs and short lists (max 3-5 items).
  - **Verified Facts & Sources**: Use verified current data and exact active exchange rates with dates; never guess unverified figures, and append a clean reference list at the end when external sources are used.

## Gotchas

  - Rewrite `- **Label**: detail` list items as plain natural sentences without bolding or colons, including inside reference lists.
