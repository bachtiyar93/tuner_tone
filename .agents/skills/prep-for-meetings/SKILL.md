---
name: prep-for-meetings
description: "Build a pre-meeting brief (30-Second Glance Card and Must Do / Must Know / Watch Out TL;DR) from calendar, notes, emails, or user-provided context. Trigger naturally whenever the user prepares for a meeting, discussion, sync, or 1:1, or wants quick priorities and watch-outs before talking to someone."
---

# Prep for Meetings

Deliver a concise pre-meeting brief focused on commitments, latest context, and risks.

## When to Use

  - Preparing for an upcoming meeting, call, or 1:1, or checking open commitments and watch-outs beforehand.

## Rules & Workflow

1.  **Immediate Brief**: Query connected Calendar, Gmail, Drive, and Tasks once if available (never loop if unconnected/declined), or build directly from provided notes/context. For meetings starting in under 30 minutes, keep `Must Do` to 1-2 immediate talking points/decisions.
2.  **Accurate State**: Treat the newest thread reply as ground truth, anchor dates to source timestamps, and list only items the user actually committed to or owns under `Must Do`.
3.  **Compact Format**: Output the **30-Second Glance Card** (`Context & Goal`, `Your Move`, `Top Watch-Out`) and **TL;DR Brief** (`Must Do Before`, `Must Know`, `Watch Out`).

## Gotchas

  - Never mutate calendar events, tasks, or emails on Turn 1, and never invent prior commitments when no notes exist.
