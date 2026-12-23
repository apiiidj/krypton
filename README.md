# Krypton

A single-jar Fabric client mod for Minecraft **1.21.11**: Meteor Client with a curated set of
addons bundled in, behind a custom Material 3 click GUI.

## Opening the menu

- **Right Ctrl** (rebindable in Options → Controls → Krypton), or **Right Shift** like usual.
- One floating card per category: drag by the header, collapse with the chevron or a right-click,
  scroll with the wheel. Left-click a module to toggle it, right-click to expand its settings,
  middle-click to bind a key.
- The search field at the top filters modules by name, alias and (for longer queries) description.
  Matching ignores case, spaces, dashes and word order, so `base finder` finds RTPBaseFinder.
  Typing just works while the menu is open; Backspace edits, Esc clears.
- The bottom bar jumps to the other screens (Config, GUI, HUD, Friends, Macros, Profiles),
  cycles the accent colour, or resets the layout. Ctrl+wheel zooms the whole menu.
- Every tab — Baritone, Config, GUI, HUD, Friends, Macros, Profiles and OpSec — opens a
  **Krypton-styled screen** (same settings and actions, our interface, searchable and
  scrollable). Only OpSec's Accounts tab and the HUD drag-editor canvas jump to their
  original screens.
- The **Baritone tab** is a control panel: automine (blocks + quantity), go to coordinates
  or a block, farm, follow, explore, autobuild from a schematic file (`.schem` / `.litematic`),
  and a big Stop button — with a live status line showing the running process. All Baritone
  settings sit below it.
- **Active Modules** (Krypton category, on by default) is an always-on HUD list of every
  module you currently have enabled.
- Everything reads Krypton: the title screen (Krypton wordmark, Material 3 buttons, no
  Meteor/Glazed branding, no `meteorclient.com` splash), the server list ("Krypton Servers"
  with Krypton-styled buttons), the window title, and chat feedback — messages are prefixed
  `[Krypton]`, never `[Meteor]`.
- Positions, accent and zoom are remembered in `config/krypton/gui.json`.

## What's inside

Everything below ships jar-in-jar inside `krypton-1.0.0.jar`, byte-for-byte the upstream releases
(pinned URLs + SHA-256 in `build.gradle.kts`):

| Mod | Version |
| --- | --- |
| Meteor Client | 1.21.11-86 (snapshot maven) |
| Baritone (Meteor fork) | 1.21.11-SNAPSHOT |
| Fabric API | 0.141.7+1.21.11 |
| OpSec | 1.1.7.1 |
| Glazed | 17.2 |
| Meteor Rejects | 0.3 |
| Meteorist | 1.21.11-2 |
| Nerv Printer | 1.21.11 |
| Asteroide | 0.2.4 |
| Villager Roller | 1.4.18+mc1.21.11 |
| MixinSquared | 0.3.7-beta.1, MixinExtras (via Fabric Loader) |

Deliberately **not** included:

- **MeteorAdditions** — crashes on launch on this MC/Loader combination (it registers its creative
  tab too late; the registry is already frozen). Verified in a minimal dev environment.
- **Trouser-Streak** — no license.
- **Nora Tweaks** — sends telemetry.
- **MeteorPlus** — registers its own items into the game registry, which didn't fit the bundle.

## OpSec is always on

Krypton forces OpSec's protections on at the settings-getter level, so neither `config/opsec.json`
nor the OpSec screen can turn them off (the forced switches are greyed out with an explanation):

- Spoof as vanilla (implies *all* custom payload channels blocked), pack-cache isolation,
  local pack URL blocking, mod shader stripping, key-resolution/translation protection,
  fake default keybinds, Meteor Fix, telemetry disabled.
- Krypton also breaks `exploitpreventer` in its mod metadata, which silently drops Glazed's nested
  copy — OpSec would otherwise stand down and let ExploitPreventer take over.
- Meteor Rejects' `.kick shutdown` (which powers off the computer) is disabled.
- The tamper-warning screen is suppressed: OpSec is nested, so its hash check would only ever
  compare against the wrong file.

## Building

```sh
./gradlew build          # produces build/libs/krypton-1.0.0.jar
./gradlew runScreenTest  # launches the client and screenshots the GUI tour into run-screen-test/screenshots/
```

The build needs JDK 25 (Fabric Loom 1.19.7; the mod itself targets Java 21 bytecode) and downloads
the pinned upstream jars at configuration time — they are never committed. CI (`build.yml`) builds
the jar, runs the scripted GUI tour under Xvfb and uploads `krypton-build` artifacts.

Dev runs load the same bundle. Because Loom drops nested jars of file dependencies in dev, the few
libraries the addons link eagerly (NetherPathfinder, Java-WebSocket, java-spotify-api,
seedcrackerx-api) and the Fabric API modules OpSec uses are declared as dev-only runtime
dependencies in `build.gradle.kts`; they are *not* in the released jar.

## Notes on Glazed

Glazed is © its author under an All Rights Reserved license. Krypton does not copy or modify its
code: CI downloads the official release jar from Glazed's GitHub releases, verifies its SHA-256 and
bundles it unchanged. If you fork this project, keep that mechanism (or ask Glazed's author) rather
than vendoring the jar.

## License

GPL-3.0-only for Krypton's own code (see the bundled mod metadata). The bundled mods remain under
their own licenses.
