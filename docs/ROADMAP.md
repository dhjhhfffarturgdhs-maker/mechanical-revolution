# Roadmap

Status words mean exactly this:

- **tested**: compiled and covered by tests that ran successfully
- **written**: the code exists and was checked against the signatures of Minecraft 1.21.11, but it has not yet been compiled
  against the real game or run in it
- **open**: does not exist yet

## Phase 1: project, basic content, languages

| Part | Status |
|---|---|
| Gradle project, Fabric metadata, automatic build | written |
| 20 blocks: ores, metal blocks, casings, construction blocks, lamp | written |
| 26 items: raw materials, alloys, parts, forge hammer, wrench | written |
| Ore generation for zinc and bauxite | written |
| 55 recipes with unlocking, loot tables, common tags | written, checked by `tools/validate.py` |
| Textures, 3D models, sounds | done, previews in this folder |
| Ukrainian and Russian texts, language selector, settings screen | written; file handling and language choice tested |
| In-game tests | written |

## Prepared for later phases

These parts do not depend on Minecraft. They are finished on their own but **not connected to any block yet**.

| Part | For phase | Status |
|---|---|---|
| Rotation network: speed, torque, inertia, gear ratios, stress, overload protection, wear, jams, clutches | 2 | tested |
| Hand crank, water wheel, wind, windmill, steam boiler and engine, combustion engine, electric motor, generator | 2 | tested |
| Flight physics: wings, propellers, helicopter rotors, gas cells, landing gear, balance, damage, stabilisation | 6 | tested |

## Open

| Phase | Content |
|---|---|
| 2 | Shafts, cogwheels in three sizes, gearboxes, clutch, brake, flywheel, speed controller, sensor, all power sources as blocks |
| 3 | Fifteen industrial machines with recipes and interfaces |
| 4 | Conveyors, sorting, mechanical arms, storage, pipes, tanks, pumps |
| 5 | Moving structures, elevators, doors, collisions |
| 6 | Aircraft parts, assembly, cockpit, instruments |
| 7 | Encyclopedia, tutorials, help buttons |
| 8 | Multiplayer and performance tests, balancing, polish |
