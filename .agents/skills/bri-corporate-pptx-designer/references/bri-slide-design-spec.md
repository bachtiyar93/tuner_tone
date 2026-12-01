# BRI Corporate Slide Design Specification

Use these exact layout, color, typography, and component rules when generating slide decks or `python-pptx` scripts based on the corporate template.

## 1. Canvas & Grid
- **Slide Dimensions**: Widescreen 16:9 (`13.333` inches x `7.5` inches).
- **Margins**: Left/Right `0.65` in, Top `0.45` in, Bottom `0.45` in.
- **Background**: Pure White (`#FFFFFF`) on all slides.
- **Right Edge Accent Bar (Cover & Section Divider Slides Only)**: Vertical rectangle on the far right edge (`x = 13.08 in`, `y = 0`, `w = 0.25 in`, `h = 7.5 in`) filled with Sky Blue (`#64B5F6`).

## 2. Corporate Color Palette
- **Primary Navy / BRI Blue**: `#00529C` (Main titles, primary headers, active borders, flow arrows, table headers).
- **Secondary Accent Orange / BRImo Orange**: `#F37021` (Highlight cards, "Baru" pill badges, decision diamonds for new logic, callout border accents).
- **Sky Blue Accent**: `#64B5F6` (Right-edge vertical strip on cover/divider slides).
- **Dark Slate Text**: `#1E293B` (Primary body text, table cell values, dark logo wordmarks).
- **Muted Gray Text**: `#64748B` (Subtitles, footers, page numbers, inactive/existing node text).
- **Soft Blue Tint Fill**: `#EEF5FC` (Primary process cards, table alternating rows, summary banners).
- **Soft Orange Tint Fill**: `#FFF4ED` (New enhancement boxes, "Usulan" comparison cards, warning/confirmation callouts).
- **Soft Neutral Gray Fill**: `#F4F6F9` (Existing/"Sekarang" process nodes, neutral cards).
- **Soft Red/Pink Tint Fill**: `#FDECEC` with Dark Red text `#C62828` (Error states, "Belum eligible" / rejected boxes).
- **Success Green**: `#2E7D32` (Positive "Ya" flow arrows and valid status indicators).
- **Card Border Colors**:
  - Neutral / Existing card border: `#CBD5E1` (`1 pt` solid).
  - Primary / Active card border: `#00529C` (`1.25 pt` solid).
  - Enhancement / New card border: `#F37021` (`1.25 pt` solid).

## 3. Typography
- **Font Family**: Clean Sans-Serif (`Calibri` or `Arial` for universal PowerPoint compatibility; use `Calibri` by default).
- **Cover Title**: `32 pt` Bold, `#00529C`.
- **Cover Subtitle / Division**: `14 pt` Regular/Bold, `#475569`.
- **Section Divider Title**: `28 pt` Bold, `#00529C`, with `16 pt` Regular `#475569` section subtitle below.
- **Content Slide Title**: `22 pt` Bold, `#00529C` (top-left, `x = 0.65 in`, `y = 0.35 in`).
- **Content Slide Subtitle**: `12 pt` Regular, `#475569` (directly under title, `y = 0.78 in`).
- **Card / Section Header**: `13 pt` Bold (`#00529C` for standard/existing, `#C25918` or `#F37021` for new/highlight).
- **Body & Card Text**: `10.5 pt` to `11 pt` Regular, `#1E293B` (line spacing `1.15`).
- **Table Header**: `10.5 pt` Bold, `#FFFFFF` text on `#00529C` fill (or `#00529C` text on `#E2E8F0` fill for compact sub-tables).
- **Table Body**: `10 pt` Regular, `#1E293B`.
- **Footer Text**: `9 pt` Regular, `#64748B` (bottom-left deck title; bottom-right bold page number in `#1E293B`).

## 4. Header & Footer Placement (Content Slides)
- **Top-Left Header**: Co-brand mark (`Danantara Indonesia` text block or logo placeholder at `x = 0.65 in`, `y = 0.25 in`).
- **Top-Right Header**: Corporate brand mark (`BRI` icon + `Bank Rakyat Indonesia` subtitle aligned right at `x = 11.2 in`, `y = 0.25 in`).
- **Bottom Footer**:
  - Left (`x = 0.65 in`, `y = 7.12 in`): Presentation title (e.g., `Requirement BRILink: Pengembangan di BRImo`) in `9 pt` `#64748B`.
  - Right (`x = 12.4 in`, `y = 7.12 in`): Slide number in `9.5 pt` Bold `#1E293B`.

## 5. Slide Archetypes

### Archetype A: Cover Slide (Slide 1)
- **Left Column (`x = 0.75 in` to `5.8 in`)**:
  - Top-left (`y = 0.55 in`): `Danantara Indonesia` wordmark.
  - Center-left (`y = 2.6 in`): Main Title (`32 pt` Bold `#00529C`), Division Name (`Digital Retail Banking (DRB)`), Entity (`PT. Bank Rakyat Indonesia (Persero) Tbk`), and Date (`(Month Year)`).
  - Bottom-left (`y = 6.2 in`): `BRI` logo + `Bank Rakyat Indonesia`.
- **Right Column (`x = 6.0 in` to `12.8 in`)**:
  - Pure `#FFFFFF` canvas with the corporate building visual on the right accented by a rounded-rectangle blue outline (`#00529C`, `3 pt` border, corner radius `0.35 in`) behind the upper-right focal area, plus the `#64B5F6` vertical strip on the far right edge (`x = 13.08 in`, `w = 0.25 in`).

### Archetype B: Section Divider Slide
- **Left Column (`x = 0.75 in` to `5.8 in`)**:
  - Center-left (`y = 3.0 in`): Deck main title in `#00529C` (`26 pt` Bold) + horizontal thin divider line + Section name (`16 pt` Regular `#334155`).
  - Bottom-left (`y = 6.2 in`): `BRI` logo mark.
- **Right Column**: Pure `#FFFFFF` canvas with the same rounded-blue-framed building visual motif and `#64B5F6` right-edge strip.

### Archetype C: Process & Vision Flow Diagram Slide
- **Nodes**: Rounded rectangles (`corner_radius = 0.08 in`) with soft pastel fills (`#EEF5FC` for standard steps, `#F4F6F9` for existing steps, `#FFF4ED` with `#F37021` border for new steps, `#FDECEC` for error/ineligible states) and diamond shapes (`#00529C` outline or `#F37021` solid fill) for decision points.
- **Status Pill Badge**: Small rounded pill (`w = 0.65 in`, `h = 0.24 in`, `#F37021` fill, white `8.5 pt` bold text `Baru`) overlapping the top-right border of new process cards.
- **Bottom Summary Strip**: Full-width rounded banner (`y = 6.35 in`, `#FFF4ED` fill, `#FBD38D` border) summarizing the main focus in plain, natural sentences.

### Archetype D: As-Is vs To-Be Comparison Slide
- **Two-Column Split**:
  - Left (`Kondisi sekarang` / `Sekarang (as-is)`): Neutral gray header & cards (`#F4F6F9`), highlighting current limitations.
  - Right (`Usulan (to-be)`): Soft blue (`#EEF5FC`) and orange-accented (`#FFF4ED`) cards showing the proposed workflow with numbered circle badges (`1`, `2`, `3` in `#00529C` circles) and `Baru` pills.

### Archetype E: Structured Table & Technical Spec Slide
- **Left/Main Area**: Clean grid table with `#00529C` header row, `1 pt` `#CBD5E1` cell borders, alternating `#FFFFFF` / `#F8FAFC` rows, and bold key values (`00`, `AI`, status codes).
- **Right/Bottom Callout Cards**: 2 to 3 stacked rounded cards (`#F4F6F9` for neutral info, `#EEF5FC` for consistency rules, `#FFF4ED` for items needing confirmation).
