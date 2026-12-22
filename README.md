# Kith 2.0

A free, open-source dual-mode Android desktop environment & launcher built with Jetpack Compose.

- **Landscape — macOS-inspired Desktop:** Translucent menu bar with Kith menu, Window tiling menu (`Tile Left`, `Tile Right`, `Center`, `Cascade`, `Minimize All`), **Spaces 1–3** workspace switcher, Control Center popover, Spotlight command palette, floating draggable/resizable multi-windows with drag-to-edge snap previews & traffic lights, Launchpad grid, and a floating glass Dock with a minimized-window tray.
- **Portrait — Minimal Mobile UI:** Calm, thumb-friendly home screen centered gracefully on phones and portrait tablets, editorial hero clock, compact system glance card, 4-column workspace launcher, bottom-search app drawer, floating glass capsule dock, and smooth full-canvas app sheets.

## Built-in Apps & Systems
- **Wallpapers & Personalization:** Import custom images from storage/gallery with EXIF orientation handling, memory-safe downsampling, live preview, drag-to-pan positioning, zoom (`1×–2.6×`), Fill/Fit scaling, scrim dimming, 6 accent colors, and 4 procedural themes (**Sequoia**, **Kitsune**, **Aurora**, **Obsidian**).
- **Terminal (`TerminalEngine.kt`):** Multi-tab persistent interactive Android shell backed by `/system/bin/sh` with live streaming output, interactive `stdin` raw mode, `^C` interrupt/restart, `^D` EOF, live `COLUMNS`/`LINES` resizing, persistent history, selectable output, Kitsune ASCII art (`neofetch` / `art` / `banner`), and honest Android tool capability probing.
  - *Note:* Runs Android's `/system/bin/sh` (toybox/mksh). Full GNU/Linux packages (`apt`/`pkg`/`sudo`) require a separate Linux userland such as Termux.
- **Files (`Rootfile.kt`):** Dark Finder-style explorer with async I/O (`Dispatchers.IO`), sidebar (desktop) / filter pills (portrait), live filter, sort (Name/Date/Size), List & Grid views, rename/delete/new folder, copy path, and direct Codehub editing.
- **Codehub (`Codehub.kt`):** Multi-language syntax-highlighted editor (Python, Kotlin/Java, JS/TS, Shell, JSON/YAML/XML) with async I/O, undo stack, word-wrap toggle, persistent file sidebar, export, font scaling, autosave indicator, and quick coding keys.

## Brand Assets
Master SVG logo files live in [`brand/`](brand/) alongside Android adaptive & monochrome icons in `app/src/main/res/`.

## Build
Requires JDK 17, Android SDK 34 (`platforms;android-34`, `build-tools;34.0.0`), and Gradle 8.7+.

```bash
gradle assembleDebug --no-daemon
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`
