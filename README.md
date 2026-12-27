# Mechanical Revolution

**Механічна революція** · **Механическая революция**

An engineering mod for Minecraft Java Edition 1.21.11 (Fabric). All code, textures, models and sounds are original.

| | |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.141.7+1.21.11 |
| Java | 21 |
| Languages in the game | Ukrainian, Russian |

The project is built in phases. What works today and what is still missing is listed in [docs/ROADMAP.md](docs/ROADMAP.md).

## Building

You need Java 21 and an internet connection. The first build downloads Minecraft, Fabric and Gradle.

```
./gradlew build          (Windows: gradlew.bat build)
```

The finished mod is `build/libs/mechanical-revolution-0.1.0.jar`. Put it into the `mods` folder together with
Fabric API. The file ending in `-sources.jar` is only for developers.

No computer at hand? Push the project to a GitHub repository. The workflow in `.github/workflows/build.yml` builds the
JAR there; download it from the latest run on the *Actions* page.

## More

- [docs/ROADMAP.md](docs/ROADMAP.md): state of every phase
- [docs/TESTING.md](docs/TESTING.md): automatic tests and a checklist for testing by hand
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md): how the code is organised
- [docs/CONFIGURATION.md](docs/CONFIGURATION.md): all settings

No licence has been chosen yet, so `fabric.mod.json` says "All Rights Reserved". Change it there if you want to share the
source.
