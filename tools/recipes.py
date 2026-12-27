"""Crafting recipes of everything that was added after the first phase. ``g`` is the generator with its helpers."""
from content_decor import COLOURS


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


def extras(g):
    """Redstone devices, containers, equipment and driven wheels."""
    own = g.own
    plate, rod, redstone = "#c:plates/steel", own("steel_rod"), "#c:dusts/redstone"
    shaft, brass = own("steel_shaft"), "#c:plates/brass"

    g.shaped("radio_link", 1, ["  R", " C ", "PUP"], {"R": rod, "C": own("copper_coil"), "P": brass, "U": own("control_unit")}, "redstone",
             unlocked_by=own("control_unit"))
    g.shaped("radio_remote", 1, [" R", "UB", "PP"], {"R": rod, "U": own("control_unit"), "B": "#minecraft:buttons", "P": brass}, "equipment",
             unlocked_by=own("control_unit"))
    g.shaped("timer_relay", 1, ["DGD", "PPP"], {"D": redstone, "G": own("brass_gear"), "P": plate}, "redstone", unlocked_by=own("brass_gear"))
    g.shaped("toggle_latch", 1, ["DCD", "PPP"], {"D": redstone, "C": own("copper_wire"), "P": plate}, "redstone", unlocked_by=own("copper_wire"))
    g.shaped("smooth_lever", 1, [" L ", "DGD", "PPP"], {"L": "minecraft:lever", "D": redstone, "G": own("steel_gear"), "P": plate}, "redstone",
             unlocked_by=own("steel_gear"))
    g.shaped("display_board", 1, ["GGG", "DUD", "PPP"], {"G": "#c:glass_panes", "D": redstone, "U": own("control_unit"), "P": brass}, "redstone",
             unlocked_by=own("control_unit"))
    g.shaped("chute", 2, ["P P", "P P", " P "], {"P": "#c:plates/iron"}, unlocked_by="#c:plates/iron")
    g.shaped("steel_container", 1, ["PPP", "PCP", "PPP"], {"P": plate, "C": own("crate")}, unlocked_by=own("crate"))
    g.shaped("catapult", 1, ["PPP", "GSG", "RCR"], {"P": plate, "G": own("steel_gear"), "S": shaft, "R": rod, "C": own("copper_casing")},
             unlocked_by=own("copper_casing"))
    g.shaped("drive_wheel", 2, ["RRR", "RSR", "RRR"], {"R": own("rubber"), "S": shaft}, unlocked_by=own("rubber"))
    g.shaped("rail_bogie", 1, ["PPP", "SGS", "BRB"], {"P": plate, "S": shaft, "G": own("steel_gear"), "B": "#c:ingots/steel", "R": own("rubber")},
             unlocked_by=own("rubber"))
    g.shaped("coupler", 2, ["PRI"], {"P": plate, "R": rod, "I": "#c:ingots/steel"}, unlocked_by=plate)
    g.shaped("train_station", 1, ["PUP", "DCD", "PDP"], {"P": plate, "U": own("control_unit"), "D": redstone, "C": own("steel_casing")}, "redstone",
             unlocked_by=own("control_unit"))
    g.shaped("goggles", 1, ["LBL", "GBG"], {"L": "#c:leathers", "B": brass, "G": "#c:glass_panes"}, "equipment", unlocked_by=brass)
    g.shaped("reach_extender", 1, [" BG", " RB", "R  "], {"B": brass, "G": own("brass_gear"), "R": rod}, "equipment", unlocked_by=own("brass_gear"))


def works(g):
    """Programs, plans and timetables."""
    own = g.own
    plate, rod, shaft, unit, brass = "#c:plates/steel", own("steel_rod"), own("steel_shaft"), own("control_unit"), "#c:plates/brass"
    g.shaped("sequencer", 1, ["BUB", "SMS", "BCB"], {"B": brass, "U": unit, "S": shaft, "M": own("precision_mechanism"), "C": own("brass_casing")}, "redstone",
             unlocked_by=own("precision_mechanism"))
    g.shaped("filler", 1, ["PTP", "SCS", "PBP"], {"P": "#c:plates/copper", "T": own("steel_pipe"), "S": shaft, "C": own("copper_casing"), "B": "minecraft:bucket"},
             unlocked_by=own("copper_casing"))
    g.shaped("content_sensor", 1, [" L ", "DUD", "PPP"], {"L": "#c:glass_panes", "D": "#c:dusts/redstone", "U": unit, "P": plate}, "redstone", unlocked_by=unit)
    g.shaped("builder", 1, [" MR", "SCS", "PUP"], {"M": own("precision_mechanism"), "R": rod, "S": shaft, "C": own("brass_casing"), "P": plate, "U": unit},
             unlocked_by=own("precision_mechanism"))
    g.shapeless("blueprint", 1, ["minecraft:paper", "minecraft:paper", "#c:dyes/blue", "minecraft:feather"], "equipment", unlocked_by="minecraft:paper")
    g.shapeless("timetable", 1, ["minecraft:paper", "minecraft:clock", rod], "equipment", unlocked_by="minecraft:clock")


def assembly_line(g, unfinished, start, steps, result):
    """Recipes that follow each other. Every step is (machine, part, liquid, ticks); only assemblers need a part.

    The unfinished item carries the number of steps it has behind it, so no machine can do them in the wrong order.
    """
    own = g.own
    for number, (machine, part, liquid, ticks) in enumerate(steps, 1):
        thing = {"item": start} if number == 1 else {"item": own(unfinished), "step": number - 1}
        ingredients = [thing] + ([{"item": part}] if part else [])
        made = {"item": {"id": own(unfinished), "count": 1, "components": {own("assembly_step"): number}}}
        g.machine(machine, f"{unfinished}_{number}", ingredients, [result if number == len(steps) else made], ticks, fluid=liquid)


ASSEMBLY_LINES = {"unfinished_mechanism": 5, "unfinished_control_unit": 5, "unfinished_engine": 6}


def factory(g):
    """Warehouses and assembly lines."""
    own = g.own
    plate, unit, shaft = "#c:plates/steel", own("control_unit"), own("steel_shaft")
    lubricant, water = own("lubricant"), "minecraft:water"
    g.shaped("packer", 1, ["PFP", "UCR", "PFP"], {"P": plate, "F": own("pulp"), "U": unit, "C": own("steel_casing"), "R": own("rubber")}, "redstone",
             unlocked_by=own("steel_casing"))
    g.shaped("stock_terminal", 1, ["GDG", "UCU", "PPP"], {"G": "#c:glass_panes", "D": own("display_board"), "U": unit, "C": own("brass_casing"), "P": "#c:plates/brass"},
             "redstone", unlocked_by=own("display_board"))
    g.shaped("assembler", 1, ["PBP", "SCS", "PUP"], {"P": "#c:plates/brass", "B": own("drill_bit"), "S": shaft, "C": own("brass_casing"), "U": unit},
             unlocked_by=own("brass_casing"))

    lines = {
        "unfinished_mechanism": ("#c:plates/brass", [("assembling", own("brass_gear"), None, 40), ("assembling", "#c:rods/steel", None, 40),
                                                     ("assembling", own("copper_wire"), None, 40), ("filling", None, (lubricant, 50), 30), ("pressing", None, None, 40)],
                                 own("precision_mechanism")),
        # The saw cuts the finished board into three.
        "unfinished_control_unit": ("#c:plates/copper", [("assembling", own("copper_wire"), None, 40), ("assembling", "#c:dusts/redstone", None, 40),
                                                         ("assembling", "#c:gems/quartz", None, 40), ("washing", None, (water, 100), 40), ("sawing", None, None, 40)],
                                    (own("control_unit"), 3)),
        "unfinished_engine": (own("combustion_engine"), [("assembling", "#c:plates/duralumin", None, 60), ("assembling", shaft, None, 60),
                                                         ("assembling", own("rubber"), None, 60), ("filling", None, (lubricant, 100), 40),
                                                         ("assembling", own("copper_coil"), None, 60), ("grinding", None, None, 60)], own("piston_engine")),
    }
    for name, (start, steps, result) in lines.items():
        assert len(steps) == ASSEMBLY_LINES[name]
        assembly_line(g, name, start, steps, result)

    # Simple things for which an assembler is worth its place as well.
    g.machine("assembling", "torch", ["#c:rods/wooden", "#minecraft:coals"], [("minecraft:torch", 6)], 30)
    g.machine("assembling", "redstone_torch", ["#c:rods/wooden", "#c:dusts/redstone"], [("minecraft:redstone_torch", 2)], 30)
    g.machine("assembling", "lantern", ["minecraft:torch", ("minecraft:iron_nugget", 4)], ["minecraft:lantern"], 40)
    g.machine("assembling", "chest_minecart", ["minecraft:minecart", "minecraft:chest"], ["minecraft:chest_minecart"], 40)
    # Pouring something over something.
    for colour in COLOURS:
        g.machine("filling", f"{colour}_concrete", [f"minecraft:{colour}_concrete_powder"], [f"minecraft:{colour}_concrete"], 20, fluid=(water, 100))
    g.machine("filling", "wet_sponge", ["minecraft:sponge"], ["minecraft:wet_sponge"], 30, fluid=(water, 1000))
    g.machine("filling", "mud", ["minecraft:dirt"], ["minecraft:mud"], 20, fluid=(water, 125))


def electric(g):
    """Solar panels, hanging wires and electric machines."""
    own = g.own
    coil, wire, unit, plate = own("copper_coil"), own("copper_wire"), own("control_unit"), "#c:plates/steel"
    g.shaped("solar_cell", 2, ["GGG", "QLQ", "WWW"], {"G": "#c:glass_panes", "Q": "#c:gems/quartz", "L": "#c:gems/lapis", "W": wire}, unlocked_by=wire)
    g.shaped("solar_panel", 1, ["CCC", "PWP"], {"C": own("solar_cell"), "P": "#c:ingots/zinc", "W": coil}, unlocked_by=own("solar_cell"))
    g.shaped("solar_tracker", 1, ["PPP", "RUR", " S "], {"P": own("solar_panel"), "R": own("steel_rod"), "U": unit, "S": own("steel_casing")},
             unlocked_by=own("solar_panel"))
    g.shaped("insulator", 4, ["WNW", " B ", " P "], {"W": wire, "N": "#c:nuggets/brass", "B": "minecraft:brick", "P": "#c:plates/iron"}, unlocked_by=wire)
    g.shaped("electric_lamp", 2, ["GGG", " W ", "PPP"], {"G": "#c:glass_panes", "W": wire, "P": "#c:plates/iron"}, "redstone", unlocked_by=wire)
    g.shaped("camera", 1, ["PPP", "GUC", " R "], {"P": "#c:plates/iron", "G": "#c:glass_panes", "U": unit, "C": coil, "R": own("steel_rod")}, "redstone", unlocked_by=unit)
    g.shaped("monitor", 2, ["PPP", "GUD", "PPP"], {"P": "#c:plates/iron", "G": "#c:glass_panes", "U": unit, "D": "#c:dusts/redstone"}, "redstone", unlocked_by=unit)
    g.shaped("electric_furnace", 1, ["PCP", "CFC", "PUP"], {"P": plate, "C": coil, "F": "minecraft:blast_furnace", "U": unit}, unlocked_by=coil)


def guide(g):
    g.shapeless("guide_book", 1, ["minecraft:book", "#c:ingots/copper"], "equipment", unlocked_by="#c:ingots/copper")


def machines(g):
    own, machine = g.own, g.machine
    shaft, steel, plate, redstone = own("steel_shaft"), "#c:ingots/steel", "#c:plates/steel", "#c:dusts/redstone"
    casing, brass_casing, copper_casing = own("steel_casing"), own("brass_casing"), own("copper_casing")
    unit = own("control_unit")

    # Parts by hand. Machines make most of them cheaper.
    g.shapeless("copper_wire", 2, [own("wrench"), "#c:plates/copper"], unlocked_by="#c:plates/copper")
    g.shaped("copper_coil", 2, ["WWW", "WRW", "WWW"], {"W": own("copper_wire"), "R": own("steel_rod")}, name="copper_coil_from_wire",
             unlocked_by=own("copper_wire"))
    g.shaped("steel_pipe", 2, ["PP", "PP"], {"P": plate})
    g.shaped("saw_blade", 1, [" N ", "NPN", " N "], {"N": "#c:nuggets/steel", "P": plate}, unlocked_by=plate)
    g.shaped("drill_bit", 1, [" P ", "PIP", "PRP"], {"P": plate, "I": steel, "R": own("steel_rod")}, unlocked_by=plate)
    g.shaped("control_unit", 1, ["WRW", "GPG", "WQW"], {"W": own("copper_wire"), "R": redstone, "G": "#c:glass_panes",
                                                        "P": "#c:plates/brass", "Q": "#c:gems/quartz"}, "redstone",
             unlocked_by=own("copper_wire"))
    g.shapeless("minecraft:paper", 1, [own("pulp")] * 2, name="paper_from_pulp")

    def frame(name, top, middle, bottom, case, key, unlocked_by=None):
        g.shaped(name, 1, [top, middle, bottom], key | {"C": case}, unlocked_by=unlocked_by or case)

    frame("press", " P ", "SCS", "IBI", copper_casing, {"P": "minecraft:piston", "S": shaft, "I": "#c:ingots/iron", "B": "#c:storage_blocks/iron"})
    frame("saw", " B ", "SCS", "PGP", copper_casing, {"B": own("saw_blade"), "S": shaft, "P": plate, "G": own("steel_gear")}, own("saw_blade"))
    frame("mixer", "GSG", "SCS", "PWP", copper_casing, {"G": own("steel_gear"), "S": shaft, "P": "#c:plates/copper", "W": own("steel_rod")})
    frame("crusher", "P P", "GCG", "SPS", casing, {"P": plate, "G": own("steel_large_cogwheel"), "S": shaft})
    frame("industrial_furnace", "BKB", "SCS", "BFB", casing, {"B": "minecraft:bricks", "K": "minecraft:bucket", "S": shaft, "F": "minecraft:blast_furnace"})
    frame("washing_machine", "PGP", "SCS", "PKP", copper_casing, {"P": "#c:plates/copper", "G": "#c:glass_panes", "S": shaft, "K": own("steel_pipe")})
    frame("centrifuge", "PGP", "SCS", "PRP", casing, {"P": plate, "G": own("brass_gear"), "S": shaft, "R": own("steel_rod")})
    frame("metal_former", "RRR", "SCS", "PGP", casing, {"R": own("steel_rod"), "S": shaft, "P": plate, "G": own("steel_gear")})
    frame("industrial_grinder", " T ", "SCS", "PPP", copper_casing, {"T": "minecraft:grindstone", "S": shaft, "P": plate})
    frame("mechanical_crafter", "GTG", "SCS", "PUP", brass_casing, {"G": own("brass_gear"), "T": "minecraft:crafting_table", "S": shaft,
                                                                   "P": "#c:plates/brass", "U": unit})
    frame("drill", " B ", "PCP", " S ", casing, {"B": own("drill_bit"), "P": plate, "S": shaft}, own("drill_bit"))
    frame("harvester", "BBB", "SCS", "PRP", copper_casing, {"B": own("saw_blade"), "S": shaft, "P": plate, "R": own("steel_rod")}, own("saw_blade"))
    frame("deployer", " H ", "UCU", " S ", brass_casing, {"H": "minecraft:piston", "U": unit, "S": shaft})
    frame("fan", "PPP", "RCR", " S ", copper_casing, {"P": "#c:plates/copper", "R": own("steel_rod"), "S": shaft})

    # Pressing
    for metal in ("iron", "copper", "brass", "steel", "duralumin"):
        machine("pressing", f"{metal}_plate", [f"#c:ingots/{metal}"], [own(f"{metal}_plate")], 60)
    machine("pressing", "paper", [(own("pulp"), 3)], [("minecraft:paper", 2)], 40)
    machine("pressing", "packed_ice", [("minecraft:ice", 4)], ["minecraft:packed_ice"], 80)
    machine("pressing", "blue_ice", [("minecraft:packed_ice", 4)], ["minecraft:blue_ice"], 120)
    machine("pressing", "clay", ["minecraft:mud"], ["minecraft:clay"], 60)
    machine("pressing", "moss_carpet", ["minecraft:moss_block"], [("minecraft:moss_carpet", 3)], 30)

    # Sawing: more planks than by hand
    for wood in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak"):
        machine("sawing", f"{wood}_planks", [f"#minecraft:{wood}_logs"], [(f"minecraft:{wood}_planks", 6)], 50)
    for wood in ("crimson", "warped"):
        machine("sawing", f"{wood}_planks", [f"#minecraft:{wood}_stems"], [(f"minecraft:{wood}_planks", 6)], 50)
    machine("sawing", "bamboo_planks", ["#minecraft:bamboo_blocks"], [("minecraft:bamboo_planks", 3)], 40)
    machine("sawing", "sticks", ["#minecraft:planks"], [("minecraft:stick", 3)], 25)
    machine("sawing", "melon_slices", ["minecraft:melon"], [("minecraft:melon_slice", 9), ("minecraft:melon_seeds", 1, 0.5)], 30)
    machine("sawing", "saw_blade", [(plate, 1)], [own("saw_blade")], 100)
    machine("sawing", "wooden_gear", ["#minecraft:wooden_slabs"], [own("wooden_gear")], 40)

    # Mixing
    machine("mixing", "brass_blend", [("#c:ingots/copper", 3), "#c:ingots/zinc"], [(own("brass_blend"), 5)], 80)
    machine("mixing", "steel_blend", [("#c:ingots/iron", 2), ("#minecraft:coals", 2)], [(own("steel_blend"), 2)], 80)
    machine("mixing", "duralumin_blend", [("#c:ingots/aluminum", 3), "#c:ingots/copper"], [(own("duralumin_blend"), 5)], 100)
    for name, item, count in (("potatoes", "minecraft:potato", 6), ("beetroots", "minecraft:beetroot", 6), ("sugar_cane", "minecraft:sugar_cane", 8),
                              ("kelp", "minecraft:kelp", 8), ("pulp", own("pulp"), 4)):
        machine("mixing", f"biofuel_from_{name}", [(item, count)], [], 160, fluid=("minecraft:water", 250), fluid_result=(own("biofuel"), 250))
    machine("mixing", "rubber", [("minecraft:slime_ball", 2), "#minecraft:coals"], [(own("rubber"), 3)], 120, fluid=(own("lubricant"), 100))
    machine("mixing", "rubber_from_kelp", [("minecraft:dried_kelp", 6), "#minecraft:coals"], [(own("rubber"), 2)], 160,
            fluid=(own("lubricant"), 200))
    machine("mixing", "mud", [("minecraft:dirt", 4)], [("minecraft:mud", 4)], 60, fluid=("minecraft:water", 500))
    machine("mixing", "precision_mechanism", [(own("brass_gear"), 3), own("steel_gear"), "#c:gems/quartz", own("copper_wire")],
            [own("precision_mechanism")], 200, fluid=(own("lubricant"), 250))
    machine("mixing", "control_unit", [(own("copper_wire"), 3), redstone, "#c:plates/brass", "#c:gems/quartz"], [(own("control_unit"), 2)], 160)

    # Crushing doubles metal and turns stone into gravel and sand
    for metal in ("iron", "copper", "gold", "zinc", "bauxite"):
        crushed = own(f"crushed_{metal}")
        machine("crushing", f"{metal}_ore", [f"#c:ores/{metal}"], [(crushed, 2), (crushed, 1, 0.3), ("minecraft:cobblestone", 1, 0.15)], 200)
        machine("crushing", f"raw_{metal}", [f"#c:raw_materials/{metal}"], [crushed, (crushed, 1, 0.4)], 130)
    for name, tag, result, count in (("coal", "#c:ores/coal", "minecraft:coal", 2), ("redstone", "#c:ores/redstone", "minecraft:redstone", 7),
                                     ("lapis", "#c:ores/lapis", "minecraft:lapis_lazuli", 10), ("diamond", "#c:ores/diamond", "minecraft:diamond", 2),
                                     ("emerald", "#c:ores/emerald", "minecraft:emerald", 2), ("quartz", "#c:ores/quartz", "minecraft:quartz", 4)):
        machine("crushing", f"{name}_ore", [tag], [(result, count), (result, 1, 0.3)], 200)
    machine("crushing", "gravel", ["#c:cobblestones"], ["minecraft:gravel"], 80)
    machine("crushing", "sand", ["#c:gravels"], ["minecraft:sand", ("minecraft:flint", 1, 0.2)], 60)
    machine("crushing", "cobblestone", ["#c:stones"], ["minecraft:cobblestone"], 60)
    machine("crushing", "bone_meal", ["minecraft:bone"], [("minecraft:bone_meal", 5), ("minecraft:bone_meal", 1, 0.5)], 40)
    machine("crushing", "blaze_powder", ["#c:rods/blaze"], [("minecraft:blaze_powder", 3), ("minecraft:blaze_powder", 1, 0.5)], 50)
    machine("crushing", "glowstone_dust", ["minecraft:glowstone"], [("minecraft:glowstone_dust", 4)], 40)
    machine("crushing", "clay_balls", ["minecraft:clay"], [("minecraft:clay_ball", 4)], 40)

    # Washing
    water = ("minecraft:water", 250)
    for metal, extra in (("iron", ("minecraft:redstone", 1, 0.25)), ("copper", ("minecraft:clay_ball", 1, 0.25)),
                         ("gold", ("minecraft:quartz", 1, 0.25)), ("zinc", ("minecraft:gunpowder", 1, 0.2))):
        nugget = own("zinc_nugget") if metal == "zinc" else f"minecraft:{metal}_nugget"
        machine("washing", f"{metal}_nuggets", [own(f"crushed_{metal}")], [(nugget, 11), extra], 100, fluid=water)
    machine("washing", "alumina", [own("crushed_bauxite")], [own("alumina"), ("minecraft:iron_nugget", 2, 0.4)], 120, fluid=water)
    machine("washing", "gravel", ["#c:gravels"], [("minecraft:flint", 1, 0.4), ("minecraft:iron_nugget", 1, 0.25), (own("zinc_nugget"), 1, 0.15)], 80, fluid=water)
    machine("washing", "sand", ["#minecraft:sand"], [("minecraft:clay_ball", 1, 0.3), ("minecraft:gold_nugget", 1, 0.1)], 80, fluid=water)
    machine("washing", "wool", ["#minecraft:wool"], ["minecraft:white_wool"], 40, fluid=water)
    machine("washing", "soul_sand", ["minecraft:soul_sand"], [("minecraft:quartz", 2, 0.3), ("minecraft:gold_nugget", 1, 0.1)], 90, fluid=water)

    # Centrifuging
    machine("centrifuging", "lubricant_from_seeds", [("#c:seeds", 6)], [own("pulp")], 120, fluid_result=(own("lubricant"), 100))
    machine("centrifuging", "lubricant_from_sunflower", ["minecraft:sunflower"], [own("pulp")], 100, fluid_result=(own("lubricant"), 150))
    machine("centrifuging", "pulp", [("#minecraft:leaves", 8)], [(own("pulp"), 2)], 80)
    machine("centrifuging", "magma_cream", ["minecraft:magma_cream"], ["minecraft:slime_ball", "minecraft:blaze_powder"], 100)
    machine("centrifuging", "honey", ["minecraft:honey_block"], [("minecraft:sugar", 6), ("minecraft:honeycomb", 1, 0.5)], 100)
    machine("centrifuging", "mud", ["minecraft:mud"], [("minecraft:clay_ball", 2), ("minecraft:dirt", 1, 0.5)], 80, fluid_result=("minecraft:water", 100))

    # Forming
    machine("forming", "steel_rod", [steel], [(own("steel_rod"), 3)], 60)
    machine("forming", "rivets", [own("steel_rod")], [(own("rivets"), 12)], 40)
    machine("forming", "copper_wire", ["#c:ingots/copper"], [(own("copper_wire"), 4)], 50)
    machine("forming", "steel_pipe", [plate], [own("steel_pipe")], 60)
    machine("forming", "iron_bars", ["#c:ingots/iron"], [("minecraft:iron_bars", 4)], 60)
    machine("forming", "steel_shaft", ["#c:storage_blocks/steel"], [(own("steel_shaft"), 27)], 300)
    machine("forming", "iron_chain", [("minecraft:iron_nugget", 4)], ["minecraft:iron_chain"], 60)

    # Grinding
    machine("grinding", "smooth_stone", ["minecraft:stone"], ["minecraft:smooth_stone"], 50)
    machine("grinding", "bone_meal", ["minecraft:bone"], [("minecraft:bone_meal", 6)], 60)
    machine("grinding", "sugar", ["minecraft:sugar_cane"], [("minecraft:sugar", 3)], 30)
    machine("grinding", "string", ["#minecraft:wool"], [("minecraft:string", 4)], 50)
    machine("grinding", "blaze_powder", ["#c:rods/blaze"], [("minecraft:blaze_powder", 4)], 80)
    machine("grinding", "flint", ["#c:gravels"], ["minecraft:flint"], 60)
    machine("grinding", "drill_bit", [(steel, 2)], [own("drill_bit")], 200)
    machine("grinding", "steel_gear", [(plate, 1)], [own("steel_gear")], 80)
    machine("grinding", "brass_gear", ["#c:plates/brass"], [own("brass_gear")], 70)

    # Alloying straight from metal, without a blend
    machine("alloying", "brass_ingot", [("#c:ingots/copper", 3), "#c:ingots/zinc"], [(own("brass_ingot"), 5)], 200)
    machine("alloying", "steel_ingot", [("#c:ingots/iron", 4), ("#minecraft:coals", 2)], [(own("steel_ingot"), 4)], 300)
    machine("alloying", "duralumin_ingot", [("#c:ingots/aluminum", 3), "#c:ingots/copper"], [(own("duralumin_ingot"), 5)], 300)
    machine("alloying", "aluminium_ingot", [(own("alumina"), 2), "#minecraft:coals"], [(own("aluminium_ingot"), 3)], 200)

    # Crushed ore in an ordinary furnace
    for metal in ("iron", "copper", "gold"):
        g.heated(f"minecraft:{metal}_ingot", own(f"crushed_{metal}"), 0.5)
    g.heated("zinc_ingot", own("crushed_zinc"), 0.5)
    g.heated("aluminium_ingot", own("alumina"), 0.8, blast_only=True, time=400)


def logistics(g):
    own = g.own
    shaft, plate, redstone, unit = own("steel_shaft"), "#c:plates/steel", "#c:dusts/redstone", own("control_unit")
    rubber, pipe = own("rubber"), own("steel_pipe")

    # The first belts can be made of leather, rubber gives more.
    g.shaped("conveyor", 4, ["LLL", "SCS"], {"L": "#c:leathers", "S": shaft, "C": own("copper_casing")}, unlocked_by=shaft)
    g.shaped("conveyor", 12, ["RRR", "SCS"], {"R": rubber, "S": shaft, "C": own("copper_casing")}, name="conveyor_from_rubber", unlocked_by=rubber)
    for name, dye in (("splitter", "blue"), ("merger", "green")):
        g.shaped(name, 1, [" D ", "PBP"], {"D": f"#c:dyes/{dye}", "P": plate, "B": own("conveyor")}, unlocked_by=own("conveyor"))
    g.shaped("sorter", 1, [" U ", "PBP"], {"U": unit, "P": "#c:plates/brass", "B": own("conveyor")}, unlocked_by=own("conveyor"))
    g.shaped("loader", 1, ["PHP", "SGS", " P "], {"P": "#c:plates/brass", "H": "minecraft:hopper", "S": shaft, "G": own("brass_gear")},
             unlocked_by=own("conveyor"))
    g.shaped("unloader", 1, ["PHP", "SGS", " P "], {"P": "#c:plates/copper", "H": "minecraft:hopper", "S": shaft, "G": own("brass_gear")},
             unlocked_by=own("conveyor"))
    g.shaped("collector", 1, ["RHR", "SFS", " P "], {"R": rubber, "H": "minecraft:hopper", "S": shaft, "F": own("fan"), "P": plate},
             unlocked_by=own("fan"))
    g.shaped("crate", 1, ["LPL", "P P", "LPL"], {"L": "#minecraft:logs", "P": "#c:plates/iron"}, "building", unlocked_by="#c:plates/iron")
    g.shaped("mechanical_arm", 1, [" RH", "RU ", "MCM"], {"R": own("steel_rod"), "H": "minecraft:hopper", "U": unit, "C": own("brass_casing"),
                                                         "M": own("precision_mechanism")}, unlocked_by=own("precision_mechanism"))

    g.shaped("fluid_pipe", 6, ["PGP"], {"P": pipe, "G": "#c:glass_panes"}, unlocked_by=pipe)
    g.shaped("valve", 1, [" W ", " P "], {"W": "minecraft:lever", "P": own("fluid_pipe")}, "redstone", unlocked_by=own("fluid_pipe"))
    g.shaped("fluid_filter", 1, [" B ", "UPU"], {"B": "minecraft:iron_bars", "U": "#c:nuggets/brass", "P": own("fluid_pipe")},
             unlocked_by=own("fluid_pipe"))
    g.shaped("mechanical_pump", 1, [" G ", "SPS", "KRK"], {"G": own("steel_gear"), "S": shaft, "P": own("fluid_pipe"), "K": "#c:plates/copper",
                                                          "R": rubber}, unlocked_by=own("fluid_pipe"))
    g.shaped("fluid_tank", 1, ["PGP", "G G", "PGP"], {"P": "#c:plates/copper", "G": "#c:glass_panes"}, unlocked_by="#c:plates/copper")
    g.shaped("drum", 1, ["PDP", "P P", "PPP"], {"P": plate, "D": "#c:dyes/blue"}, unlocked_by=plate)
    g.shaped("fluid_distributor", 1, [" P ", "PCP", " P "], {"P": own("fluid_pipe"), "C": own("copper_casing")}, unlocked_by=own("fluid_pipe"))
    g.shaped("power_cable", 12, ["RRR", "WWW", "RRR"], {"R": rubber, "W": own("copper_wire")}, name="power_cable_from_rubber",
             unlocked_by=own("copper_wire"))


def motion(g):
    own = g.own
    shaft, plate, unit = own("steel_shaft"), "#c:plates/steel", own("control_unit")
    g.shaped("rotary_bearing", 1, ["PGP", "GCG", " S "], {"P": plate, "G": own("steel_gear"), "C": own("steel_casing"), "S": shaft},
             unlocked_by=own("steel_casing"))
    g.shaped("linear_actuator", 1, [" I ", "SCS", "PGP"], {"I": "minecraft:piston", "S": shaft, "C": own("steel_casing"), "P": plate,
                                                           "G": own("steel_gear")}, unlocked_by=own("steel_casing"))
    g.shaped("winch", 1, ["PRP", "SCS", " I "], {"P": plate, "R": "minecraft:lead", "S": shaft, "C": own("steel_casing"), "I": "#c:ingots/iron"},
             unlocked_by=own("steel_casing"))
    g.shaped("lift_caller", 1, [" B ", "PUP", " P "], {"B": "#minecraft:buttons", "P": "#c:plates/brass", "U": unit}, "redstone", unlocked_by=unit)
    g.shaped("welder", 1, [" WR", "WU ", "P  "], {"W": own("copper_wire"), "R": own("steel_rod"), "U": unit, "P": plate}, "equipment", unlocked_by=unit)


def aviation(g):
    own = g.own
    sheet, rod, shaft, unit = "#c:plates/duralumin", "#c:rods/steel", own("steel_shaft"), own("control_unit")
    hull, rivets, rubber = own("airframe"), own("rivets"), own("rubber")
    plane = dict(category="equipment", unlocked_by=own("duralumin_plate"))
    g.shaped("airframe", 8, ["PRP", "RTR", "PRP"], {"P": sheet, "R": rivets, "T": own("steel_truss")}, "building", unlocked_by=own("duralumin_plate"))
    g.shaped("airframe_stairs", 4, ["A  ", "AA ", "AAA"], {"A": hull}, "building")
    g.shaped("airframe_slab", 6, ["AAA"], {"A": hull}, "building")
    g.shaped("aircraft_window", 4, [" G ", "GAG", " G "], {"G": "#c:glass_panes", "A": hull}, "building", unlocked_by=hull)
    g.shaped("passenger_seat", 1, ["L  ", "LLL", "R R"], {"L": "#c:leathers", "R": rod}, "building")
    g.shaped("cockpit", 1, ["GUG", "TST", "AAA"], {"G": "#c:glass_panes", "U": unit, "T": own("tachometer"), "S": own("passenger_seat"), "A": hull}, **plane)
    g.shaped("wing", 4, ["PPP", "RSR", "PPP"], {"P": sheet, "R": rivets, "S": rod}, **plane)
    g.shaped("aileron", 2, ["WRW", " G "], {"W": own("wing"), "R": rod, "G": own("brass_gear")}, **plane)
    g.shaped("tailplane", 4, ["PPP", "RSR"], {"P": sheet, "R": rivets, "S": rod}, **plane)
    g.shaped("elevator", 2, ["TRT", " G "], {"T": own("tailplane"), "R": rod, "G": own("brass_gear")}, **plane)
    g.shaped("tail_fin", 4, ["PR", "PS", "PR"], {"P": sheet, "R": rivets, "S": rod}, **plane)
    g.shaped("rudder", 2, ["FRF", " G "], {"F": own("tail_fin"), "R": rod, "G": own("brass_gear")}, **plane)
    g.shaped("piston_engine", 1, ["PSP", "PEP", "RUR"], {"P": sheet, "S": shaft, "E": own("combustion_engine"), "R": rubber, "U": unit}, **plane)
    g.shaped("turbine_engine", 1, ["PMP", "SES", "PFP"], {"P": sheet, "M": own("precision_mechanism"), "S": shaft, "E": own("piston_engine"),
                                                         "F": own("fan")}, category="equipment", unlocked_by=own("piston_engine"))
    g.shaped("propeller", 1, ["P  ", " S ", "  P"], {"P": sheet, "S": shaft}, **plane)
    g.shaped("large_propeller", 1, [" P ", " S ", "PGP"], {"P": sheet, "S": shaft, "G": own("brass_gear")}, **plane)
    g.shaped("main_rotor", 1, ["PPP", "GSG", " S "], {"P": sheet, "G": own("steel_gear"), "S": shaft}, **plane)
    g.shaped("large_main_rotor", 1, ["PPP", "PMP", "GSG"], {"P": sheet, "M": own("precision_mechanism"), "G": own("steel_gear"), "S": shaft}, **plane)
    g.shaped("tail_rotor", 1, ["P ", "SG", "P "], {"P": sheet, "S": shaft, "G": own("brass_gear")}, **plane)
    g.shaped("landing_gear", 2, [" S ", "RSR", " R "], {"R": rubber, "S": rod}, **plane)
    g.shaped("landing_skid", 2, ["S S", "PPP"], {"S": rod, "P": sheet}, **plane)
    g.shaped("pontoon", 2, ["S S", "PRP", "PPP"], {"S": rod, "P": sheet, "R": rubber}, **plane)
    g.shaped("aircraft_tank", 1, ["PIP", "PTP", "PRP"], {"P": sheet, "I": own("steel_pipe"), "T": own("fluid_tank"), "R": rubber}, **plane)
    g.shaped("envelope", 8, ["WWW", "WRW", "WWW"], {"W": "#minecraft:wool", "R": rubber}, "building", unlocked_by=rubber)
    for colour in ("red", "yellow", "blue"):
        g.shaped(f"{colour}_envelope", 8, ["EEE", "EDE", "EEE"], {"E": own("envelope"), "D": f"#c:dyes/{colour}"}, "building", unlocked_by=own("envelope"))
