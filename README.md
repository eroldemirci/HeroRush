# HeroRush

A small portrait hero-defense game for Android, written in Kotlin with Jetpack Compose. No game engine:
everything is drawn on a Compose `Canvas`.

Enemies march down in waves, the hero auto-fires from a magic orb, and you drag left/right to aim.
After each wave you pick one of three perks for the current run. Coins and items you bring back buy
permanent upgrades, so every run makes the next one a bit easier.

- 10-stage chapters with four themes; stage 10 of each chapter is a boss
- 7 run perks (multishot, piercing shots, frost aura, ...)
- Permanent upgrades: attack, defense, attack speed, HP, crit chance, crit damage, coin bonus
- Items in three slots (weapon, armor, ring) with four rarities, item levels and loot drops
- Procedural vector art with squash & stretch, hit flashes, screen shake, particles and coin pickups

## Building

Requirements: JDK 17+ (the one bundled with Android Studio works) and the Android SDK (API 35).

```bash
./gradlew :app:assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew :app:installDebug         # install on a connected device/emulator
./gradlew :app:testDebugUnitTest    # unit tests (JVM, no device needed)
```

On Windows use `gradlew.bat`. If Gradle can't find Java, point `JAVA_HOME` at Android Studio's `jbr` folder.

## Project structure

```
com.herorush.game
├── progression/  game rules: stats, balance formulas, upgrades, items, loot, stages, player profile
├── engine/       fixed-step simulation (GameWorld), pooled entities, spatial grid for collisions
├── render/       Canvas drawing of the world, the hero and the enemies
├── anim/         easing curves
├── perf/         frame-time statistics
├── data/         profile persistence (JSON in SharedPreferences)
└── ui/           ViewModel, menu tabs, game screen, overlays, shared components
```

- `progression/` and `engine/` are plain Kotlin with no Android dependencies, so the rules and the
  simulation are tested on the JVM.
- The menu follows MVVM: screens observe `AppViewModel.profile` (a `StateFlow`), and every change to the
  profile goes through `ProgressionService`, which is made of pure functions.
- The battle screen is a classic game loop: `GameWorld.update()` runs at a fixed 60 Hz step and
  `GameRenderer` draws the current state every frame. The simulation is deterministic for a given seed.
- All balance numbers live in `progression/Balance.kt` and the definition tables (`MetaUpgrades`,
  `ItemCatalog`, `EnemyKind`, `RunPerk`).

## Tests

```bash
./gradlew :app:testDebugUnitTest                                          # everything below except benchmarks
./gradlew :app:testDebugUnitTest -Pbalance --tests "*BalanceSimulation*"  # progression curve report
./gradlew :app:testDebugUnitTest -Pperf --tests "*Benchmark*"             # simulation performance budget
```

The balance test plays the whole meta loop with a simple bot (play the next stage, bank rewards, buy the
cheapest upgrade, equip better items, repeat) and checks that progress stays smooth.

## Performance

Target: a steady 60 fps. Measure on the `benchmark` build type (R8, not debuggable); debug Compose builds
are much slower and their frame times don't mean much.

```powershell
.\gradlew.bat :app:assembleBenchmark
.\scripts\perf\frame-stats.ps1 -Seconds 30     # installs, records while you play, prints gfxinfo + in-game stats
```

The game also logs a line under the `HeroRushPerf` logcat tag every two seconds:

| Field | Meaning |
|---|---|
| `fps`, `avg` | frames per second and average frame time |
| `p95`, `p99` | 95th / 99th percentile frame time (stutter shows up here) |
| `jank` | frames longer than 1.5× the 16.7 ms budget, out of the last 240 |
| `update` | time spent in the simulation per frame |
| `enemies`, `projectiles`, `particles` | active entity counts |

In debug builds the same numbers are shown on screen; tap the stage label in the HUD to toggle them.
