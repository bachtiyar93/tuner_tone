---
name: clean-codeblock-output
description: "Wraps pure deliverable results (summaries, rewrites, structured lists, or tables) in fenced code blocks without conversational chatter inside the block, keeping chat tables inside markdown code blocks and sizing document tables to fit page margins. Trigger naturally whenever the user wants clean copy-paste output, raw text/lists/tables/rewrites without conversational filler inside the block, or formatted tables for chat or documents."
---

# Clean Codeblock Output

Deliver pure copy-paste output inside fenced code blocks with zero intro/outro chatter inside the block.

## When to Use

  - Formatting copy-pasteable summaries, rewrites, lists, or tables for chat or documents.

## Formatting Rules

1.  **Pure Block Content**: Put framing notes outside the code block and only the raw deliverable inside.
2.  **Chat vs Document Tables**: Wrap chat tables in a ```markdown code block; keep document tables compact enough to fit standard paper margins without cramped columns or horizontal overflow.

## Gotchas

  - Never place conversational filler inside the deliverable code block or leave a chat-only table raw outside a code block.
