"""Crafting recipes of everything that was added after the first phase. ``g`` is the generator with its helpers."""


def power(g):
    own, planks, stick = g.own, "#minecraft:planks", "#c:rods/wooden"
    shaft, steel, redstone = own("steel_shaft"), "#c:ingots/steel", "#c:dusts/redstone"
    plate = "#c:plates/steel"

    g.shaped("wooden_shaft", 8, ["#", "#"], {"#": "#minecraft:logs"})
    g.shapeless("wooden_small_cogwheel", 1, [own("wooden_gear"), own("wooden_shaft")])
    g.shaped("wooden_cogwheel", 1, [" P ", "PCP", " P "], {"P": planks, "C": own("wooden_small_cogwheel")},
             unlocked_by=own("wooden_small_cogwheel"))
    g.shaped("wooden_large_cogwheel", 1, ["PPP", "PCP", "PPP"], {"P": planks, "C": own("wooden_cogwheel")},
             unlocked_by=own("wooden_cogwheel"))
    g.shaped("steel_shaft", 4, ["R", "I", "R"], {"R": own("steel_rod"), "I": steel})
    g.shapeless("steel_small_cogwheel", 1, [own("steel_gear"), shaft])
    g.shaped("steel_cogwheel", 1, [" P ", "PCP", " P "], {"P": plate, "C": own("steel_small_cogwheel")},
             unlocked_by=own("steel_small_cogwheel"))
    g.shaped("steel_large_cogwheel", 1, ["PPP", "PCP", "PPP"], {"P": plate, "C": own("steel_cogwheel")},
             unlocked_by=own("steel_cogwheel"))
    g.shaped("chain_drive", 2, ["NNN", "NCN", "NNN"], {"N": "#c:nuggets/steel", "C": own("steel_small_cogwheel")},
             unlocked_by=own("steel_small_cogwheel"))
    g.shaped("flywheel", 1, ["IPI", "PSP", "IPI"], {"I": steel, "P": plate, "S": shaft}, unlocked_by=shaft)
    g.shaped("gearbox", 1, [" G ", "SCS", " G "], {"G": own("brass_gear"), "S": shaft, "C": own("steel_casing")},
             unlocked_by=own("steel_casing"))
    g.shaped("angle_gearbox", 1, ["GSG", "SCS", "GSG"], {"G": own("steel_gear"), "S": shaft, "C": own("copper_casing")},
             unlocked_by=shaft)
    for name, part in (("clutch", own("copper_coil")), ("reverser", own("steel_gear")), ("brake", "#c:plates/iron")):
        g.shaped(name, 1, [" R ", "SCS", " P "], {"R": redstone, "S": shaft, "P": part, "C": own("copper_casing")}, "redstone",
                 unlocked_by=shaft)
    g.shaped("speed_controller", 1, ["GRG", "SCS", "GQG"], {"G": own("brass_gear"), "R": redstone, "S": shaft,
                                                            "Q": "#c:gems/quartz", "C": own("brass_casing")}, "redstone",
             unlocked_by=own("brass_casing"))
    g.shaped("rotation_sensor", 1, [" R ", "SCS", " Q "], {"R": redstone, "S": shaft, "Q": "#c:gems/quartz",
                                                           "C": own("steel_casing")}, "redstone", unlocked_by=shaft)
    g.shaped("tachometer", 1, [" G ", "PQP", " R "], {"G": "#c:glass_panes", "P": "#c:plates/brass", "Q": "#c:gems/quartz",
                                                      "R": stick}, "equipment", unlocked_by="#c:plates/brass")

    g.shaped("hand_crank", 1, ["PPP", "W  "], {"P": planks, "W": own("wooden_shaft")}, unlocked_by=own("wooden_shaft"))
    g.shaped("water_wheel", 1, ["SSS", "SCS", "SSS"], {"S": "#minecraft:wooden_slabs", "C": own("wooden_large_cogwheel")},
             unlocked_by=own("wooden_large_cogwheel"))
    g.shaped("sail", 2, ["KWW", "KWW", "KWW"], {"K": stick, "W": "#minecraft:wool"}, unlocked_by="#minecraft:wool")
    g.shaped("windmill", 1, [" G ", "PCP", "PSP"], {"G": own("wooden_gear"), "P": planks, "C": own("timber_casing"),
                                                    "S": own("wooden_shaft")}, unlocked_by=own("timber_casing"))
    g.shaped("steam_boiler", 1, ["PPP", "P P", "BFB"], {"P": "#c:plates/copper", "B": "minecraft:brick", "F": "minecraft:furnace"},
             unlocked_by="#c:plates/copper")
    g.shaped("steam_engine", 1, ["PIP", "PCP", "SFS"], {"P": "#c:plates/copper", "I": "minecraft:piston", "C": own("copper_casing"),
                                                        "S": shaft, "F": own("steel_gear")}, unlocked_by=own("copper_casing"))
    g.shaped("combustion_engine", 1, ["PIP", "ICI", "RSR"], {"P": plate, "I": "minecraft:piston", "C": own("steel_casing"),
                                                             "R": own("rivets"), "S": shaft}, unlocked_by=own("steel_casing"))
    g.shaped("electric_motor", 1, [" K ", "KCK", " S "], {"K": own("copper_coil"), "C": own("steel_casing"), "S": shaft},
             unlocked_by=own("copper_coil"))
    g.shaped("generator", 1, ["KBK", "KCK", " S "], {"K": own("copper_coil"), "B": "#c:plates/brass", "C": own("steel_casing"),
                                                     "S": shaft}, unlocked_by=own("copper_coil"))
    g.shaped("accumulator", 1, ["KRK", "ZPZ", "ZPZ"], {"K": own("copper_coil"), "R": redstone, "Z": "#c:ingots/zinc",
                                                       "P": "#c:plates/copper"}, unlocked_by=own("copper_coil"))
    g.shaped("power_cable", 6, ["WWW", "CCC", "WWW"], {"W": "#minecraft:wool", "C": "#c:ingots/copper"},
             unlocked_by=own("copper_coil"))
