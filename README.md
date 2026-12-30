<img src="src/main/resources/assets/dynamicnature/icon.png" width="128" align="right" alt="">

# Dynamic Nature

Four seasons, living weather, tornadoes, body temperature and built-in shaders for Minecraft 1.21.11 on Fabric.

| | Українська | Русский |
|---|---|---|
| Installing and playing | [Посібник гравця](docs/uk/guide.md) | [Руководство игрока](docs/ru/guide.md) |
| How the code works and how to extend it | [Як влаштований мод](docs/uk/code.md) | [Как устроен мод](docs/ru/code.md) |

## What it does

- **Seasons** with slow transitions, coloured leaves and grass, falling leaves, snow that piles up and melts, freezing water, slower crops in cold and drought. Length and calendar are configurable.
- **15 kinds of weather** that grow out of each other and depend on season, biome, temperature, humidity, pressure and wind.
- **Storm cells** that approach, pass over you and move on, with lightning, distant thunder and dark, low clouds.
- **Tornadoes from EF0 to EF5** as real entities with a computed funnel, a wind field, whirling debris and configurable destruction. By default they only break plants.
- **Body temperature** from season, biome, height, time, weather, wind, wetness, clothes and nearby fires. Fur clothes, a straw hat and a pocket weather station.
- **Built-in shaders** (key `Y`) that need no Iris: shadows of blocks and leaves, waves and reflections, puddles, soft clouds that follow the weather, mist with light rays, rainbow, northern lights, glow and seasonal colours. Three quality levels, and every effect has its own switch.
- **Settings menu** (key `I`), a small display (key `U`), the command `/dn`, and texts in Ukrainian, Russian and English. Example settings files are in [docs/config](docs/config).
- **Multiplayer:** the server decides, clients continue the same formulas between small packets.

## Installing

| | |
|---|---|
| Minecraft | 1.21.11 |
| Fabric Loader | 0.19.2 or newer |
| Fabric API | for 1.21.11 |
| Java | 21 |

Put `dynamicnature-fabric-1.21.11-1.0.1.jar` and [Fabric API](https://modrinth.com/mod/fabric-api) into the folder `mods`. On a server, the server and every player need both.

**Playing with a friend:** both need the same files. Open your world with `Esc` → **Open to LAN** → **Start LAN World**. In the same network the friend finds it under **Multiplayer**. For friends elsewhere, the host adds [e4mc](https://modrinth.com/mod/e4mc), which writes an address for **Direct Connection** into the chat. The guides explain it step by step: [українською](docs/uk/guide.md), [по-русски](docs/ru/guide.md).

### New in 1.0.1

- A tornado carries players for as long as its wind is strong enough. Before, each of its hits stopped the flight, and a server threw out whoever flew longer than four seconds.
- `/dn tornado spawn` and `/dn weather tornado` create the tornado near whoever types the command, and not near a random player.
- A tornado that leaves the simulated part of the world dies there. Before, it froze and stood in the landscape.
- On an overloaded server the storms of the other players no longer run ahead and jump back.
- Storms stop with `/tick freeze`.

## Building the JAR

```
gradlew build
```

The JAR appears in `build/libs`. Gradle itself has to run with Java 25; Java 21 for the mod is downloaded if it is missing.
Without a computer, push the project to GitHub: `.github/workflows/build.yml` builds the JAR there and tests it.

## How it is tested

Every push runs these tests on GitHub:

- **Without the game:** unit tests for calendar, weather, storms, tornado wind and path, temperature, the sync between server and client, the settings files, and the maths of light and shadow.
- **On a real server:** all commands, a winter and a summer, `/time add`, a tornado, all recipes, tags and loot files.
- **With two players:** two real games, one opens its world to the network and the other joins. Both must see the same season, weather, storms and tornado, on an overloaded server as well. Also tested: body temperature and language of each player, who may use the commands, the settings of the host, a flight in a tornado, far apart, one in the Nether, leaving and coming back.
- **In a real game window with the finished JAR:** the menu in three languages, every weather, the three keys, freezing with and without fur clothes, a tornado, the Nether, the End, a dedicated server, and pictures of an ordinary world through a year, each without and with the built-in shaders.
- **Together with other mods:** the newest Sodium, Iris and e4mc and the mod Mechanical Revolution, the first two and the last also with two players. The built-in shaders work with Sodium, but without shadows. They step aside for a shader pack and come back afterwards.

The game window on GitHub has no graphics card. So **not tested** are the frame rate and the drivers of NVIDIA, AMD and Intel, the big shader packs, more than two players, and joining over the internet through e4mc.

## Limits you should know

- **Built-in shaders:** only blocks throw shadows, creatures keep the round shadow of Minecraft. Lamps glow but throw no shadows. Water mirrors what is on the screen and otherwise the sky.
- **Shader packs of Iris:** the built-in shaders pause while a shader pack is active, and the mod switches to simple effects. It does not control shader packs.
- **Leaves on trees do not sway.** Grass, flowers and crops lean with the wind, but they are redrawn in steps when the wind changes, not in every frame.
- **Cherry, azalea and pale oak** have fixed colours in their textures and keep them in autumn.

## Licence

[MIT](LICENSE). All textures and sounds were made for this mod.
