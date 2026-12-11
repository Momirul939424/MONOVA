# MONOVA — Premium Android Launcher + Theme Platform
*YOUR PHONE. YOUR AESTHETIC. YOUR IDENTITY.*

Native Kotlin / Jetpack Compose / Material 3 launcher. Package `com.monova.launcher`, minSdk 29, targetSdk 36.

## Status (read this first)
Source code, tests, scripts and CI are written, but **this project has not been compiled or run yet**
(it was generated in a sandbox with no Android SDK, Gradle or network). Expect to fix a few compile errors on the
first CI run. See `docs/LIMITATIONS.md` for the honest list.

## Modules
| Module | Type | Contents |
|---|---|---|
| `:engine` | pure Kotlin/JVM | Theme model, JSON codec, validator, applier, grid placement logic (unit-tested with plain JUnit) |
| `:app` | Android | Launcher (`launcher/`), Studio UI (`feature/`), Room + DataStore (`data/`, `core/`), icon/font engine (`engine/`) |

Layers inside `:app` (`com.monova.launcher.*`): `core` (settings, ViewModel, Compose theme) · `data` (Room) ·
`launcher` (HOME activity, grid, drawer, dock, folders, AppWidgetHost, built-in widgets) · `feature` (Studio tabs) · `engine`.
These are packages, not separate Gradle modules.

## What is implemented
- Real HOME launcher (`LauncherActivity`, HOME + DEFAULT intent filter), multi-page grid, dock, app drawer with search,
  folders (drop app on app), drag & drop, long-press edit mode, persistent layout (Room), gestures (swipe up/down, double tap).
- Apps via `LauncherApps` (no QUERY_ALL_APPS); live add/remove callbacks.
- 18 theme presets in 6 collections (`app/src/main/assets/themes/*.json`), import/export/validation, apply, live preview.
- Widgets: real `AppWidgetHost` (bind + configure flow) plus built-in Clock, Date, Weather (manual), Battery, Calendar, Music (media keys).
- Studio: Home, Explore, Editor (Quick/Advanced), My Themes, Profile.

## Build
```
./scripts/check-environment.sh
./scripts/verify-project.sh
./scripts/build-debug.sh      # builds locally only if a real toolchain exists, else explains the GitHub Actions route
```
See `TERMUX_GUIDE.md`.
