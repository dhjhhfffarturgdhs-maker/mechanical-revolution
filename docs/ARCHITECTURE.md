# Architecture

## Two layers

**Simulation.** `mechanics`, `power`, `physics` and parts of `rail`, `logistics`, `motion`, `redstone` and `aviation` contain no
Minecraft code. They work with plain numbers in SI units, so they can be tested in seconds and survive Minecraft updates.

**Game.** Everything else connects the simulation to blocks, items, players and graphics. The server decides, clients only
show the result. Code that needs graphics lives in `src/client` and can never be loaded by a dedicated server.

## Packages below `dev.mechanicalrevolution`

| Package | Content |
|---|---|
| *(root)* | mod entry point |
| `registry` | all blocks, items, entities, sounds, tags and creative pages; `DecorBlocks` registers families of building blocks, `Deed` gives achievements for what players do |
| `block`, `blockentity`, `item` | behaviour of blocks and items, sorted by subject |
| `mechanics`, `kinetic` | rotation networks and their connection to the world |
| `power` | engines, wheels and generators |
| `machine`, `recipe` | kinds of machines, their windows and recipes |
| `construction` | plans of buildings, rules for copying blocks |
| `logistics`, `fluid` | belts, arms, filters, liquids, search for pipes |
| `warehouse` | orders, stock, parcels and their addresses |
| `motion`, `entity` | structures that leave the grid, collisions, seats, welds |
| `aviation`, `physics` | from blocks to a blueprint, from a blueprint to a simulation, pre-flight check |
| `rail` | rails, routes, position of cars, autopilot, timetables, the way over switches |
| `redstone` | radio channels |
| `network`, `config`, `localization`, `worldgen` | messages, settings, languages, ores |
| `client.*` | windows, rendering, instruments, encyclopedia, language mixin |

## Rotation networks

Parts that are geared together have one common speed, multiplied by a fixed factor for each part. A network therefore has a
single equation of motion, `inertia · acceleration = drive − resistance`, however many shafts it contains. Each tick looks
only at sources and loads. The structure is searched again only where a block changed.

Two parts connect only if both list each other as neighbours, and the gear ratio follows from their radii. A gear loop that
demands two speeds at once is reported as jammed.

Measured here: 20,000 parts in 200 networks take about 0.4 ms per tick (a tick has 50 ms).

## Moving things

`FrameEntity` is a group of blocks with a position and a rotation. It keeps creatures outside of its blocks and carries those
who stand on them. `ContraptionEntity` is moved by a bearing or an actuator, `VehicleEntity` by its driver.

- `AircraftEntity` runs the full simulation of `physics.Aircraft`: every wing, propeller, rotor, gas cell, float and wheel
  contributes a force where it is mounted. Cars and boats use the same simulation. About 0.01 ms per vehicle and tick.
- `TrainEntity` only has one speed for the whole train. A `RailRoute` holds the rails below it and looks up those ahead in
  every tick, `CarPose` puts every car onto its first and last bogie. The locomotive saves all cars; wagons are made again
  after loading, just like seats. With a timetable the `Navigator` searches the shortest way to the next station, and a
  `SwitchYard` makes sure that only one train at a time throws a switch.

The server sends position, speed and turning rate. Clients move their copy on and pull it gently towards the truth.

## Warehouses and assembly lines

Packers and terminals report to a `Warehouse` in every tick, with their number as the channel, just like radio transmitters.
Whoever falls silent is forgotten, so nothing has to be cleaned up. A `StockTerminalBlockEntity` keeps the orders; the packers
ask it for work and take the goods out of the storage behind them in one transaction. A `Stock` counts slots, not
containers, so two packers at one chest do not double it.

An `UnfinishedItem` carries a component with the number of steps behind it. Every step is an ordinary `MachineRecipe` whose input
asks for exactly this number. No machine needs to know that it belongs to a line, and data packs can add lines of their own.

## Languages

`uk_ua.json` and `ru_ru.json` are ordinary Minecraft language files. `ClientLanguageMixin` looks up the mod's texts first in
the language chosen in the settings, so the mod can speak another language than the game.

## Assets

The modules `tools/content_*.py` list every block and item with its texts in both languages. `tools/generate_assets.py` turns them
and the drawings in `*_art.py` and `*_models.py` into textures, models, recipes, tags and loot tables. `tools/guide` holds the
pages and pictures of the encyclopedia, `tools/synthesize_sounds.py` creates the sounds. The results are committed, so
building the mod does not need Python.

`tools/validate.py` compares all of it with the Java code: names, texts, render layers, scenes, and whether every item can be
obtained from ores.
