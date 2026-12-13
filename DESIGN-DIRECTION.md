# Design direction v1.0: "Board and stream"

Replaces the THRESHOLD demo direction (removed with the demo code, see DECISIONS D-100). Evidence is native Robolectric renders in `design/captures/`.

## The idea
The triage nurse at the door needs to see two things at once: **where patients are going** (the routes) and **the next decision** (one question). The app is built on that split.

1. **The board (Home).** Start column (Start triage, Critical now, today's count) and a route board. Each route is a tile with a colour spine on the logical-start edge, its glyph, a live count and a tap-to-cycle status (open / busy / closed). Recent cases run as a strip below.
2. **The stream (Triage).** One question card at a time, about 70% of the width. A live panel beside it shows the **proposed route** changing as answers arrive (colour morph and a spring), the precautions picked up so far, and the answer trail (tap to change).
3. **The result.** A route hero fills from the icon outward with the route colour (circular reveal). It holds the name, location, precaution chips and a stats bar (time, questions, route status). Instructions, precautions and the "why" appear beside it. Confirming draws a check; the nurse starts the next case or goes home (auto-return is optional).

## Grammar
- **Geometry:** 4dp grid; corner radius is an admin token (default 22dp; small items 60% of it); 48dp minimum targets, 56dp minimum option tiles on phones.
- **Colour:** six theme presets (Night ward, Clinical day, Emerald, Sand, Graphite contrast, Indigo) plus admin overrides. Route colours belong to the protocol and are editable. Text on colour uses `onColor()`, and small coloured text uses `readable()` for contrast.
- **Non-colour cues:** route glyphs, route names, check marks on selections, a dot plus a word for status, and "Unknown" as a distinct answer.
- **Type:** Janna LT (owner-provided, not committed) with a system fallback; Western digits in both languages; text size is an admin token (85–140%) on top of system font scaling.
- **Short screens** (height < 560dp): compact header, tiles with name, count and status in one block, a scrolling option grid, and an icon-only admin rail.

## Motion (element level, not page level)
See `design/TRANSITIONS.md`. Motion is on by default even when the system animator scale is 0 (D-105). Admins can choose Always, Follow system or Reduced.
