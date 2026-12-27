# Testing

## Automatic tests

| Command | What it checks | Needs |
|---|---|---|
| `python3 tools/validate.py` | assets, recipes, translations, loot, whether every item can be obtained | Python 3 |
| `./gradlew test` | rotation network, power sources, flight physics, settings file | Java 21 |
| `./gradlew runGameTest` | blocks, recipes, wrench and lamp on a real server | Java 21 |
| `./gradlew runClientGameTest` | language switch and settings screen in a real client | Java 21 and a display |

`./gradlew build` includes the unit tests and the server tests.

Unit tests worth knowing about:

- *incrementalUpdatesMatchAFullSearch* makes thousands of random block changes and compares the fast network code with a
  slow, simple search.
- *nothingGainsEnergyWithoutAnEngine* throws random vehicles through the air and fails if one of them ever gains energy.
- *trainerFliesAFullCircuitFromTakeOffToLanding* flies a small aircraft from the runway into the air and back.

## By hand: phase 1

Start a test world with `./gradlew runClient`.

1. Creative inventory: the page *Механічна революція* shows 26 items and 20 blocks, none with a purple and black texture.
2. Press **K** or open *Options*: choose Russian. Names and explanations change at once, the rest of the game does not.
3. Choose *Як у грі* and set the game to English: the mod shows Ukrainian texts, never `item.mechanical_revolution…`.
4. Survival: craft a forge hammer, then put it on a crafting table with three iron ingots. You get two plates, hear the
   hammer, and the hammer stays in the grid with one use less.
5. Wrench: turn a lattice beam, move a grate up and down, switch a lamp to inverted mode. Sneak and click to pick a block up.
6. Place a lamp on a wall, floor and ceiling and power it with a lever.
7. New world: find zinc ore below Y 56 and bauxite between Y 40 and 120.
8. Dedicated server: start with `./gradlew runServer`, join, repeat steps 4 to 6.
