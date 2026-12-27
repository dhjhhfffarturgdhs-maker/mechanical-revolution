# Mechanical Revolution

**Механічна революція** · **Механическая революция**

An engineering mod for Minecraft Java Edition 1.21.11 (Fabric): rotating shafts, factories, assembly lines, warehouses that
take orders, electricity from the sun, cameras with live pictures, liquids, moving structures, cars, trains, ships and aircraft
built from blocks. All code, textures, models and sounds are original.

| | |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.141.7+1.21.11 |
| Java | 21 |
| Languages in the game | Ukrainian, Russian |
| Content | 234 blocks, 56 items, 451 recipes, 144 encyclopedia pages, 40 achievements |

**State:** the mod is complete for all planned phases, compiled against the real game and tested in it by a program: every
item, block and window, vehicles, factories, cameras, saving and loading. Nobody has played through it yet, so make a copy of
your worlds first. Read [docs/ROADMAP.md](docs/ROADMAP.md) for what has been checked and what has not.

## Building

You need Java 25 for the build itself and an internet connection. The first build downloads Minecraft, Fabric, Gradle and, if it
is missing, Java 21, with which the mod is compiled. To play you only need Java 21, which Minecraft brings along.

```
./gradlew build          (Windows: gradlew.bat build)
```

The finished mod is `build/libs/mechanical-revolution-0.5.1.jar`. Put it into the `mods` folder together with
Fabric API. The file ending in `-sources.jar` is only for developers.

No computer at hand? Every push to GitHub starts the workflow in `.github/workflows/build.yml`. It builds the JAR; sign in and
download it from the latest run on the *Actions* page. The same run also starts the game, runs all tests and stores
screenshots.

## First steps in the game

- Everybody receives the engineer's handbook. Press **J** while looking at a block of the mod to open its page.
- **K** opens the settings of the mod: language, explanations, sound volume, particles, smoothness of cameras.
- The first machine only needs wood: a hand crank, a wooden shaft and a saw.
- The achievements (**L**) show a way through the mod, from the first shaft to the first flight.

## More

- [CHANGELOG.md](CHANGELOG.md): what is new in each version
- [docs/ROADMAP.md](docs/ROADMAP.md): what exists and how well it has been checked
- [docs/TESTING.md](docs/TESTING.md): automatic tests and a checklist for testing by hand
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): how the code is organised
- [docs/CONFIGURATION.md](docs/CONFIGURATION.md): all settings

No licence has been chosen yet, so `fabric.mod.json` says "All Rights Reserved". Change it there if you want to share the
source.
