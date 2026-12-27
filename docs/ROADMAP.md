# State of the project

Status words mean exactly this:

- **tested**: compiled and covered by tests that ran successfully
- **written**: the code exists, was compiled against stand-ins that carry the names and signatures of Minecraft 1.21.11, and its
  data was checked by `tools/validate.py`. It has **not** been compiled against the real game and nobody has seen it run
- **open**: does not exist yet

The reason is simple: the place where this was written had no access to the servers of Mojang and Fabric. The first real
build will tell which signatures the stand-ins got wrong. Expect some errors there, and some in the first launch.

## Without Minecraft: tested

404 unit tests, all successful.

| Part | What the tests show |
|---|---|
| Rotation networks | speeds, torque, gear ratios, overload, jams; fast updates agree with a full search |
| Power sources | hand crank, water, wind, steam, combustion, electricity |
| Flight | take-off, circuit and landing, helicopters, airships, damage, no energy out of nothing |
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

## In Minecraft: written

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

- The first build against the real game, and everything it brings to light
- Tests with several players and with large factories on a real server
- Balancing after somebody has really played it
- Trains only run where the world is loaded; they do not load it themselves
- Two trains that meet on a single track both stop. They need a place to pass each other
- Blueprints do not copy the content of chests, item frames, or programs, filters and addresses of machines
- A warehouse only knows storages in the loaded part of the world, at most 256 blocks away, and never loads more of it itself
- The picture of a camera is made by the computer of the player, so the camera has to stand in the part of the world his computer
  has loaded. Moving parts of machines, such as turning shafts, stand still in it, and creatures are simple figures
- Electricity has no voltage and no losses, and cables carry any power
- Anybody who knows the number of a warehouse can order from it. There is no other protection yet
