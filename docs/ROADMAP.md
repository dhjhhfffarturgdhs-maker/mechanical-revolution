# State of the project

Status words mean exactly this:

- **tested**: covered by tests that run on GitHub after every change, in Minecraft 1.21.11 where the table says so
- **open**: does not exist yet, or has not been checked

A program has tested all this. Nobody has played through the mod from the first shaft to the first flight yet.

## Without Minecraft: tested

406 unit tests, all successful.

| Part | What the tests show |
|---|---|
| Rotation networks | speeds, torque, gear ratios, overload, jams; fast updates agree with a full search |
| Power sources | hand crank, water, wind, steam, combustion, electricity |
| Flight | take-off, circuit and landing, helicopters, airships, damage, roofs, no energy out of nothing |
| Cars and boats | acceleration, brakes, curves, stairs, hills, getting up after a fall |
| Trains | rails, slopes, curves, crossings, brakes, autopilot between stations, the way over switches, timetables |
| Electricity | the way of the sun, yield of fixed and turning panels, accumulators that fill together without losses, hanging wires |
| Cameras | rays through blocks, holes, glass and water, creatures and moving structures, night vision, which monitors form one screen |
| Programmed gearbox | turns end within one degree at 16 to 2048 RPM, errors do not add up over 60 rounds |
| Conveyors, liquids, moving structures | movement, loads of different size that never touch, pressure, collisions of creatures with turning platforms |
| Warehouses | addresses on parcels, the order a player puts together, who hears whose radio |
| Radio, catapult | range and silence, throws that land where they should |
| Settings, languages | broken files, choice of language |
| Encyclopedia | the vehicles in its pictures drive, float and fly |

## In Minecraft: tested

111 tests on a real server build machines and vehicles out of blocks, let them work and look at the result. One of them sets up all
83 pictures of the encyclopedia block by block, and 16 more check that the drives in such pictures turn exactly as painted. In a real
game window a program begins an ordinary world and finds its ores, uses every item, sets up every block by hand and breaks it again,
walks through the settings and the encyclopedia, drives a car, a train and a boat, flies a helicopter, rolls down a runway in an
airplane, rides a lift, watches cameras on a wall of monitors, opens all 42 windows and presses every button in them, saves the
world at the wheel of a car and comes back. All this is done twice: with the source and with the finished file, in the game that
players have. [TESTING.md](TESTING.md) says how to repeat it.

| Phase | Content |
|---|---|
| 1 | ores, metals, casings, tools, languages, settings |
| 2 | shafts, three sizes of cogwheels, chain drives, gearboxes, clutch, brake, reverser, flywheel, controller, sensor, seven power sources, electricity |
| 3 | the first fifteen machines with windows, recipes, animations, sounds |
| 4 | conveyors with curves, slopes and lifts, splitting, sorting, loaders, arms, crates, pipes, pumps, tanks, filters |
| 5 | bearings, actuators, winches, lifts, welding, drills and harvesters that travel along |
| 6 | airplanes, helicopters, airships, seaplanes, cockpit, instruments, damage |
| 7 | encyclopedia with 144 pages, 83 turnable pictures, recipes, search, lessons, help buttons |
| 8 | server settings, limits for effects, sound and particle settings |
| 9 | cars, trucks, boats; radio links, timers, latches, levers, display boards; chutes, containers, catapults; wind that washes, smokes and smelts; goggles, reach extender, radio remote; 130 building blocks |
| 10 | trains on ordinary rails with bogies, couplers, stations that load and unload, autopilot |
| 11 | blueprints and a machine that builds from them, timetables with trains that throw switches themselves, a gearbox with a program, a filling machine, content sensors |
| 12 | warehouses: packers, parcels with addresses, a terminal that takes orders; assembly lines with things that grow step by step, an assembler, recipes for the filling machine; achievements |
| 13 | solar panels, panels that follow the sun, wires between insulators, electric lamp and furnace, screens and packers that need an accumulator; cameras with live pictures, night vision and alarm, monitors that join into walls, a full screen view |

## Open

- A server of its own with several players, and very large factories
- Other mods next to this one, for example those that change how the world is drawn
- Airplanes in the air and airships have only been flown without Minecraft, not yet from inside the cockpit
- Balancing after somebody has really played it
- Trains only run where the world is loaded; they do not load it themselves
- Two trains that meet on a single track both stop. They need a place to pass each other
- Blueprints do not copy the content of chests, item frames, or programs, filters and addresses of machines
- A warehouse only knows storages in the loaded part of the world, at most 256 blocks away, and never loads more of it itself
- The picture of a camera is made by the computer of the player, so the camera has to stand in the part of the world his computer
  has loaded. Moving parts of machines, such as turning shafts, stand still in it, and creatures are simple figures
- Electricity has no voltage and no losses, and cables carry any power
- Anybody who knows the number of a warehouse can order from it. There is no other protection yet
