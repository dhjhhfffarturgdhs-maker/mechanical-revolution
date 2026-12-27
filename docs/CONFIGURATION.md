# Configuration

## Personal settings

`config/mechanical_revolution-client.json`. Everything in it can be changed in the game: press **K** or use the button in
the options menu.

| Entry | Values | Default | Meaning |
|---|---|---|---|
| `language` | `auto`, `uk_ua`, `ru_ru` | `auto` | Language of all texts of the mod. `auto` follows the game; for other languages than Russian that means Ukrainian. |
| `itemExplanations` | `true`, `false` | `true` | Short explanation below the name of every item of the mod. |

A wrong value only resets that one entry. If the file cannot be read at all, it is renamed to `….json.broken` and a new one
is created, so nothing is lost.

## For server administrators

Settings for stress limits, wear, fuel use and flight physics exist in the code (`NetworkSettings`, `FlightSettings`), but
nothing in the game uses them before phase 2. They will get a server configuration file then.

Data packs can already change recipes, loot, ore veins and these block tags:

| Tag | Meaning |
|---|---|
| `mechanical_revolution:wrench_rotatable` | blocks the wrench may turn |
| `mechanical_revolution:wrench_pickup` | blocks the wrench picks up while sneaking |
