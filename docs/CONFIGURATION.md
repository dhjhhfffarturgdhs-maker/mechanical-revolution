# Configuration

Both files lie in the folder `config` and are created at the first start. A wrong value only resets that one entry. If a file
cannot be read at all, it is renamed to `….json.broken` and a new one is created, so nothing is lost.

## Personal settings

`mechanical_revolution-client.json`. Everything in it can be changed in the game: press **K** or use the button in the options
menu.

| Entry | Values | Default | Meaning |
|---|---|---|---|
| `language` | `auto`, `uk_ua`, `ru_ru` | `auto` | Language of all texts of the mod. `auto` follows the game; for other languages than Russian that means Ukrainian. |
| `itemExplanations` | `true`, `false` | `true` | Short explanation below the name of every item of the mod. |
| `tiltCamera` | `true`, `false` | `true` | The view leans together with the aircraft. |
| `machineVolume` | 0 to 100 | 100 | Volume of machines, engines and vehicles in percent. |
| `particles` | 0 to 100 | 100 | Share of the sparks, steam and smoke that is shown. |
| `cameraSmoothness` | 0 to 100 | 50 | Time the pictures of cameras may take: 50 means 2.5 of the 50 milliseconds of a tick. 0 stops them. |

## Rules of the server

`mechanical_revolution-server.json`. Read when the game starts. In single player the same file applies.

| Entry | Range | Default | Meaning |
|---|---|---|---|
| `machineSpeed` | 0.1 to 20 | 1 | How fast machines process things at the same RPM. |
| `powerGeneration` | 0.1 to 20 | 1 | Torque of all power sources and yield of solar panels. |
| `stressLimit` | 0.2 to 10 | 1 | How much torque shafts and gears withstand. |
| `fuelConsumption` | 0 to 20 | 1 | Fuel use of engines, boilers and vehicles. 0 means none. |
| `conveyorSpeed` | 0.1 to 5 | 1 | Speed of belts at the same RPM. |
| `fluidFlow` | 0.1 to 10 | 1 | Amount of liquid pumps move. |
| `effectRange` | 0 to 64 | 32 | Distance in blocks in which players hear and see machines. 0 switches the messages off. |
| `maxContraptionBlocks` | 1 to 4096 | 512 | Largest structure for bearings, actuators and winches. |
| `maxAircraftBlocks` | 8 to 4096 | 1024 | Largest vehicle; for trains the largest single car. |
| `aircraftLift` | 0.1 to 10 | 1 | Lift of wings and rotors. |
| `aircraftDrag` | 0 to 10 | 1 | Air resistance of vehicles. |
| `aircraftGravity` | 0.1 to 3 | 1 | Gravity for vehicles. |
| `aircraftMaxSpeed` | 10 to 120 | 60 | Highest speed of vehicles in m/s. |
| `trainSpeed` | 2 to 25 | 20 | Highest speed of trains in m/s on straight track. |
| `overloadProtection` | `true`, `false` | `true` | Overloaded networks switch off for a moment instead of wearing out. |
| `partsBreak` | `true`, `false` | `true` | Worn shafts and gears break. |
| `crashDamage` | `true`, `false` | `true` | Crashes damage vehicles and hurt their crew. |
| `electronicsNeedPower` | `true`, `false` | `true` | Packers, terminals, display boards, cameras and monitors have to be connected to a charged accumulator. Cameras and monitors need a cable between them in any case. |

## Data packs

Recipes, loot and ore veins can be changed by data packs, and so can these block tags:

| Tag | Meaning |
|---|---|
| `mechanical_revolution:wrench_rotatable` | blocks the wrench may turn |
| `mechanical_revolution:wrench_pickup` | blocks the wrench picks up while sneaking |
| `mechanical_revolution:frames` | blocks that hold together in moving structures without welding |
| `mechanical_revolution:aircraft_hull` | blocks that count as light hull of a vehicle |
| `mechanical_revolution:immovable` | blocks nothing may move |
| `mechanical_revolution:electric` | blocks with a socket for power cables |

### Assembly lines of your own

Every step is an ordinary machine recipe. The unfinished item carries the number of steps it has behind it in the component
`mechanical_revolution:assembly_step`, and an ingredient asks for that number with `step`. This is the second step of the line for
precision mechanisms, `data/mechanical_revolution/recipe/assembling/unfinished_mechanism_2.json`:

```json
{
  "type": "mechanical_revolution:assembling",
  "ticks": 40,
  "ingredients": [
    {"item": "mechanical_revolution:unfinished_mechanism", "step": 1},
    {"item": "#c:rods/steel"}
  ],
  "results": [
    {"item": {"id": "mechanical_revolution:unfinished_mechanism", "count": 1, "components": {"mechanical_revolution:assembly_step": 2}}}
  ]
}
```

An assembler puts the first ingredient into its upper slot and the second one into the lower slot. Recipes of the type
`mechanical_revolution:filling` need one item and a `fluid` with `id` and `millibuckets`. All other machines can take a step as well.
