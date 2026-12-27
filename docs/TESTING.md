# Testing

## Automatic tests

| Command | What it checks | Needs |
|---|---|---|
| `python3 tools/validate.py` | assets, recipes, assembly lines, achievements, translations, loot, render layers, renderers, sockets for cables, encyclopedia, whether every item can be obtained | Python 3 |
| `./gradlew test` | everything that works without Minecraft: networks, engines, vehicles, trains, pictures of cameras, settings | Java 25 |
| `./gradlew runGameTest` | blocks, machines, assembly line, conveyors, warehouses, electricity, cameras, liquids, devices, moving structures, aircraft and trains on a real server | Java 25 |
| `./gradlew runClientGameTest` | what a player sees and does in a real game window, with screenshots | Java 25 and a display |
| `./gradlew runFinishedMod` | the same with the finished file in the game that players have, not in the one for developers | Java 25 and a display |

`./gradlew build` includes the unit tests and the server tests. On a computer without a display the last two commands work with
`xvfb-run -a -s "-screen 0 1280x720x24"` in front of them.

The tests in the game window, in this order:

- *Wild*: begins an ordinary world with mountains and caves, looks for the ores and for the handbook. All other tests use a flat
  meadow
- *Hand*: uses every item in the air and on the ground, sets up every block by hand and breaks it again
- *Settings* and *Guide*: both languages, the settings, pages and pictures of the encyclopedia
- *Showroom*: all blocks side by side and the finished machines and vehicles
- *Camera*: a wall of monitors, the window, the full screen, night vision
- *Vehicle*: the check before the start, then a car, a helicopter, a train, an airplane on its runway and a boat with the keys of a
  player
- *Lift*: rides up, down and up again; the player must not fall, get stuck or get hurt, and never lose the ground under his feet
- *Save*: leaves a world with every block and a warehouse at the wheel of a car, comes back and compares
- *Window*: clicks every block, takes a picture of each window and presses every button in it
- *Server*: the windows, cameras and a car on a server of its own. It only runs with `-Pminecraft_eula=true`, because
  starting such a server means agreeing to the [EULA of Minecraft](https://aka.ms/MinecraftEULA)

Fabric can keep the messages of server and client in step during these tests. That is switched off in `build.gradle`: the server
would wait for every picture before it loads chunks and then have no time left for them. Where pictures are drawn slowly, without
a graphics card, worlds would never open. So tests have to wait a few ticks for an answer from the other side.

On GitHub the job *jar* runs first and also prints the finished file as text into its log; *tests*, *pictures* and *finished* follow.
The pictures are printed in the same way. This helps where the logs can be read but the files cannot be downloaded.

Unit tests worth knowing about:

- *incrementalUpdatesMatchAFullSearch* makes thousands of random block changes and compares the fast network code with a
  slow, simple search.
- *nothingGainsEnergyWithoutAnEngine* throws random vehicles through the air and fails if one of them ever gains energy.
- *trainerFliesAFullCircuitFromTakeOffToLanding* flies a small aircraft from the runway into the air and back.
- *turnsEndWhereTheyShould* couples a heavy bearing to a motor and checks the final angle at ten speeds.
- *throwsSwitchesIntoASidingAndBack* finds a way over switches, throws them and then drives along it.
- *waitingLoadsNeverTouchEvenWhereTwoBeltsMeet* sends small items and boxes over three belts that keep stopping.
- *shuttlesBetweenStations* lets the autopilot run a train to and fro for four minutes and checks where it stops.
- *neighboursAgree* builds random walls of monitors and checks that every monitor belongs to exactly one screen.
- *directionsAlongAxesAndCornersAreSafe* sends rays through the edges of a closed room; none may escape.
- *picturesShowVehiclesThatWork* reads the vehicles out of the pictures of the encyclopedia and sends them through the
  pre-flight check.
- *roofsStopHelicopters* climbs into roofs of different thickness and has to stay below them.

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
12. A content sensor behind a chest with a lamp in front of it. Turn its rule round with the wrench.

**Movement**

13. A door with a linear actuator, a lift with a winch and call panels on two floors. Stand on the lift while it moves.
14. The car of lesson 11: drive over stairs, park it, check that all blocks are back.
15. The train of lesson 13 on a track with a curve and a slope. Switch the autopilot on, let a station load it. Save and
    leave while it runs, then come back.
16. The airplane of lesson 9: take off, fly a circle, land. Then crash one on purpose.

**Building and planning**

17. Copy a small house with the blueprint, turn round by a quarter and let the building machine set up the copy from a chest.
18. Leave out one material. The window has to name it, and the work has to go on once it is there.
19. Two stations with names behind a switch, a timetable with both. The train has to throw the switch itself.
20. A programmed gearbox in front of a rotary bearing: 360 degrees forward, a pause, 360 degrees back.

**Warehouse and assembly line**

21. Two chests with a packer each, a belt in front of them, at its end an unpacker with a chest. Order things from both chests at
    the terminal. They arrive in parcels, the list shows less, nothing is lost.
22. A second unpacker with an address and a sorter in front of it that knows a parcel with this address.
23. The assembly line of lesson 16. Point at an unfinished mechanism: the hint names the next machine. Put a finished step into
    the wrong machine by hand: it must refuse it.
24. Open the achievements. The tree starts with the handbook, its background is riveted steel, and flying ten seconds counts.

**Electricity**

25. Two solar panels, an accumulator, a lamp. The four lights on the accumulator follow its charge, the tachometer names income,
    consumption and the remaining time. Take the accumulator away: the lamp goes out within a second.
26. `/time set` to morning, noon, evening and midnight in front of a solar tracker. The panel follows the sun and never jumps.
27. Two insulators on both sides of a river, a wire between them. It has to hang smoothly from both sides and disappear when one
    end is broken. The wire comes back as items.
28. An electric furnace with iron ore between two hoppers. Its wires glow only while it works.
29. A packer, a terminal and a display board without a cable: their screens stay black, and the terminal says why.

**Cameras**

30. A camera on a wall and a monitor in the same network. The picture has to look like the real place: textures the right way up,
    colours of grass and water, light of torches. Walk through the picture yourself.
31. Pull at the picture, zoom with the wheel, open the full screen and leave it with the button and with Escape. The hand must not
    be visible, and afterwards everything has to look as before.
32. Midnight without lamps: the picture turns green and animals shine.
33. Six monitors as a rectangle show one picture without gaps. Add a seventh beside them.
34. An alarm for monsters with a redstone lamp next to the camera. Glass between them does not matter, a wall does.
35. Ten monitors with ten cameras in view: the frame rate must hardly change. Try the slider in the settings.

**Several players**

36. Dedicated server with `./gradlew runServer`. One player drives, one rides along, one watches from the ground. All must see
    the same thing. Let two players use the same machine at once.
