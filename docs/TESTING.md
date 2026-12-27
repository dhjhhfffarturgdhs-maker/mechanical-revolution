# Testing

## Automatic tests

| Command | What it checks | Needs |
|---|---|---|
| `python3 tools/validate.py` | assets, recipes, translations, loot, render layers, encyclopedia, whether every item can be obtained | Python 3 |
| `./gradlew test` | everything that works without Minecraft: networks, engines, vehicles, trains, settings | Java 21 |
| `./gradlew runGameTest` | blocks, machines, conveyors, liquids, devices, moving structures, aircraft and trains on a real server | Java 21 |
| `./gradlew runClientGameTest` | language switch, settings, encyclopedia and screenshots of all blocks in a real client | Java 21 and a display |

`./gradlew build` includes the unit tests and the server tests.

Unit tests worth knowing about:

- *incrementalUpdatesMatchAFullSearch* makes thousands of random block changes and compares the fast network code with a
  slow, simple search.
- *nothingGainsEnergyWithoutAnEngine* throws random vehicles through the air and fails if one of them ever gains energy.
- *trainerFliesAFullCircuitFromTakeOffToLanding* flies a small aircraft from the runway into the air and back.
- *shuttlesBetweenStations* lets the autopilot run a train to and fro for four minutes and checks where it stops.
- *picturesShowVehiclesThatWork* reads the vehicles out of the pictures of the encyclopedia and sends them through the
  pre-flight check.

## By hand

Start a test world with `./gradlew runClient`.

**Basics**

1. Creative inventory: two pages of the mod, no block or item with a purple and black texture.
2. Press **K**, choose Russian. Names and explanations change at once, the rest of the game does not. Try both sliders.
3. Press **J** while looking at different blocks: the page about that block opens. Turn a picture with the mouse.
4. Wrench: click a machine with a window. It must turn or switch, not open its window. Sneak and click to pick it up.
5. New world: find zinc ore below Y 56 and bauxite between Y 40 and 120.

**Machines**

6. Hand crank, wooden shaft, saw: cut logs into planks. Add a second and a third machine until the network stalls.
7. Conveyor with a curve and a slope, a sorter, a crate at the end. Nothing may vanish or double.
8. Fan, one block of water in front of it, a belt behind the water: gravel on the belt is washed. The same with lava and ore.
9. Pump, pipes, tank, valve. Limit the flow of the pump in its window.

**Signals**

10. Two radio links on channel 5, the second one switched to receiving with the wrench. Click one with the remote control and
    hold its button.
11. A timer relay as delay and as clock, a latch behind a button, a display board on a machine.

**Movement**

12. A door with a linear actuator, a lift with a winch and call panels on two floors. Stand on the lift while it moves.
13. The car of lesson 11: drive over stairs, park it, check that all blocks are back.
14. The train of lesson 13 on a track with a curve and a slope. Switch the autopilot on, let a station load it. Save and
    leave while it runs, then come back.
15. The airplane of lesson 9: take off, fly a circle, land. Then crash one on purpose.

**Several players**

16. Dedicated server with `./gradlew runServer`. One player drives, one rides along, one watches from the ground. All must see
    the same thing. Let two players use the same machine at once.
