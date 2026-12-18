# SamFonts Studio — Dynamic Variable Font Engine for One UI

SamFonts Studio turns **any static `.ttf` / `.otf` font** into a **6-axis dynamic OpenType Variable Font** right on your Samsung Galaxy device and lets you customize every style axis in real time before installing it to One UI.

## Features
- **Static → Dynamic Variable Font Synthesizer (On-Device Python + `fontTools`)**:
  - Automatically converts static `.ttf` and `.otf` (CFF) fonts into true multi-axis Variable Fonts (`fvar`, `gvar`, `STAT`) with 6 live axes:
    - **Weight (`wght`)** `100–900`
    - **Width (`wdth`)** `75–125`
    - **Grade (`GRAD`)** `-50–150` (weight shift without text reflow)
    - **Italic (`ital`)** `0–1` (smooth 0°–12° oblique shear)
    - **Roundness (`ROND`)** `0–100` (quadratic corner filleting with zero point-count mismatch)
    - **Optical size (`opsz`)** `8–144`
- **Native Variable Font Support**: Loads existing variable fonts (One UI Sans Flex, Roboto Flex, Google Sans Flex, etc.) and exposes all native `fvar` axes directly.
- **One UI Sans Flex Playground UI**: True-Black AMOLED `#000000` UI, 60/120 fps live preview via `Typeface.Builder.setFontVariationSettings()`, quick-style preset chips (*Thin 9*, *Wide rounded italic*, *Narrow rounded italic*, *Page title*, *List press*, *Mobile tab*), **Reset axes**, and **Copy CSS**.
- **Two Export Modes**:
  1. **Recalibrated Variable Font (Recommended for One UI)**: Bakes your custom width, roundness, grade, italic, and optical size while keeping `wght` dynamic with your chosen default weight.
  2. **Baked Static Font**: Locks all system weights to your exact slider configuration.
- **One UI FlipFont APK Builder & Installer**: Generates a 4-byte-aligned, V1+V2+V3 signed Samsung FlipFont APK on-device (`apksig` + BouncyCastle) and installs via Root or PackageInstaller, or saves `.ttf` directly to `Downloads/SamFonts/`.

## Build
GitHub Actions (`.github/workflows/build-apk.yml`) automatically compiles the FlipFont template via `aapt2`, bundles Chaquopy Python 3.11 + `fonttools`, and outputs `SamFonts-Studio-v1.0.0.apk` on every push to `main`.
