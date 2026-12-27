# Architecture

## Two layers

**Simulation.** `mechanics`, `power` and `physics` contain no Minecraft code. They work with plain numbers in SI units, so
they can be tested in seconds and survive Minecraft updates.

**Game.** Everything else connects the simulation to blocks, items, players and graphics. The server decides, clients only
show the result. Code that needs graphics lives in `src/client` and can never be loaded by a dedicated server.

## Packages below `dev.mechanicalrevolution`

| Package | Content |
|---|---|
| *(root)* | mod entry point |
| `registry` | all blocks, items, sounds, tags and the creative page |
| `block`, `item`, `util` | block and item behaviour, turning blocks |
| `worldgen` | ore generation |
| `config`, `localization` | settings file, choice of language |
| `mechanics` | rotation networks |
| `power` | engines, wheels and generators |
| `physics` | flight simulation |
| `client`, `client.gui`, `client.localization`, `client.render`, `client.mixin` | screens, texts, rendering |

Packages for machines, recipes, fluids, automation, contraptions, aviation, networking and the guidebook are added together
with their content.

## Rotation networks

Parts that are geared together have one common speed, multiplied by a fixed factor for each part. A network therefore has a
single equation of motion, `inertia · acceleration = drive − resistance`, however many shafts it contains. Each tick looks
only at sources and loads. The structure is searched again only where a block changed.

Two parts connect only if both list each other as neighbours, and the gear ratio follows from their radii. A gear loop that
demands two speeds at once is reported as jammed.

Measured here: 20,000 parts in 200 networks take about 0.4 ms per tick (a tick has 50 ms).

## Flight

A vehicle is a rigid body. Every wing, propeller, rotor, gas cell and wheel contributes a force where it is mounted; the sums
move and turn the vehicle. The stabilisation only moves the same control surfaces the pilot has.

Measured here: about 0.01 ms per aircraft and tick, with four physics steps in each tick.

## Languages

`uk_ua.json` and `ru_ru.json` are ordinary Minecraft language files. `ClientLanguageMixin` looks up the mod's texts first in
the language chosen in the settings, so the mod can speak another language than the game.

## Assets

`tools/content.py` lists every block and item with its texts in both languages. `tools/generate_assets.py` turns that list
and the drawings in `pixelart.py` and `models.py` into textures, models, recipes, tags and loot tables.
`tools/synthesize_sounds.py` creates the sounds. The results are committed, so building the mod does not need Python.
