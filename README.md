# SamFonts Studio — Dynamic Variable Font Engine for One UI 9.5

SamFonts Studio turns **any static `.ttf` / `.otf` font** into an **8-axis dynamic OpenType Variable Font** right on your Samsung Galaxy device and lets you customize every style axis in real time before applying it to One UI 9.5.

## Features
- **Static → Dynamic Variable Font Synthesizer (On-Device Python + `fontTools`)**:
  - Automatically converts static `.ttf` and `.otf` (CFF) fonts into true multi-axis Variable Fonts (`fvar`, `gvar`, `STAT`) with 8 live axes:
    - **Weight (`wght`)** `100–900`
    - **Width (`wdth`)** `75–125`
    - **Grade (`GRAD`)** `-50–150` (weight shift without text reflow)
    - **Italic (`ital`)** `0–1` (smooth oblique shear)
    - **Roundness (`ROND`)** `0–100` (quadratic corner filleting)
    - **Optical size (`opsz`)** `8–144`
    - **Tracking (`TRCK`)** `-100–200` (letter spacing)
    - **Contrast (`CNTR`)** `-50–100` (stroke contrast)
  - Automatic Unicode `cmap` repair for symbol-encoded / Mac-only fonts.
  - Per-file synthesized variable font caching (SHA-256 keyed) for instant reopening.
  - Unicode script & currency coverage analyzer (ASCII, Extended Latin, `₹`, `tnum`, Devanagari, Tamil, Telugu).
- **One UI 9.5 UI Overhaul**:
  - True-Black AMOLED `#000000` design system with softer 26dp/18dp containers, translucent frosted floating pill bottom bar, Samsung One UI Blue accent, collapsing viewing-area headers, and tabular-numeral (`tnum`) slider readouts with double-tap reset.
  - **Studio Contextual Workspace**: Sticky live preview canvas with **Playground**, **One UI 9.5 Mockup** (Lock Screen Clock, Quick Panel, WhatsApp Regular/Bold, Settings), and **Side-by-Side Compare** modes; editable specimen presets; Undo/Redo stack; independent Bold weight slider + Weight Ladder; LRU-cached `Typeface` rendering.
  - **My Fonts & Library**: Pinned favorite installed fonts, inline **Tune in Studio** / **Reset** actions on the hero card, compact 2-column import strip, and All/Recent library filters.
- **Foldable & DeX Support (`androidx.window`)**:
  - **Cover / Compact (`< 600dp`)**: Single-column One UI layout with frosted floating pill bottom bar.
  - **Unfolded / Expanded / Book Mode (`≥ 600dp`)**: Left Navigation Rail, **2-pane Studio** (pinned preview + mockup left, independent sliders right), **List–Detail My Fonts**, and **2-column Library grid**, respecting separating hinge bounds.
  - **Flex Mode / Tabletop (Half-Opened Horizontal Hinge)**: Live preview & mockup snapped to the top display half, tactile editing console on the bottom half.
  - **Cover vs. Main Width Toggle** inside Studio's One UI 9.5 Mockup to test line wrapping on both screens before applying.
- **Two Export Modes**:
  1. **Baked Static Font (Recommended for One UI)**: Locks Regular & Bold to exact slider weights with zero-delta `wght` lock to prevent faux-bolding.
  2. **Recalibrated Variable Font**: Keeps dynamic weights on top of your custom axes & universal scale/line-height/tracking tuning.
- **One UI FlipFont APK Builder & Root Installer**: Generates a 4-byte-aligned, V1+V2+V3 signed Samsung FlipFont APK on-device (`apksig` + BouncyCastle) and applies via Root or PackageInstaller, or saves `.ttf` to `Downloads/SamFonts/`.

## Build
GitHub Actions (`.github/workflows/build-apk.yml`) automatically compiles the FlipFont template via `aapt2`, bundles Chaquopy Python 3.11 + `fonttools`, and outputs the APK on every push to `main`.
