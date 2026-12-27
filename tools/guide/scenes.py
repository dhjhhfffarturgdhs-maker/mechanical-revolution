"""3D pictures of the encyclopedia.

One block per line: x y z name [properties] [*speed]. Positive x is east, y up, z south. The speed is relative to the first
part and negative when a part turns the other way. ``@parcel`` puts an item on a belt or into a crate, ``@unfinished_engine#3``
one with three steps of an assembly line behind it. Arms of pipes and cables are found automatically. ``~water`` is a block of water. Aircraft are drawn from above, layer by layer, with their nose to the
north.
"""

SCENES = {}


def scene(name, caption, text, turn=0):
    blocks = []
    for line in text.strip().splitlines():
        words = line.split()
        speed, example = 1.0, ""
        if words[-1].startswith("@"):
            example = words.pop()[1:]
        if words[-1].startswith("*"):
            speed = float(words.pop()[1:])
        x, y, z, block = int(words[0]), int(words[1]), int(words[2]), words[3]
        properties = dict(pair.split("=") for pair in words[4].split(",")) if len(words) > 4 else {}
        blocks.append({"at": (x, y, z), "block": block, "properties": properties, "speed": speed, "example": example})
    SCENES[name] = {"caption": caption, "blocks": blocks, "turn": turn}


LETTERS = {"#": "airframe", "C": "cockpit", "S": "passenger_seat", "W": "wing", "a": "aileron", "T": "tailplane", "e": "elevator", "F": "tail_fin",
           "r": "rudder", "E": "piston_engine", "X": "turbine_engine", "p": "propeller", "P": "large_propeller", "M": "main_rotor", "t": "tail_rotor",
           "o": "landing_gear", "=": "landing_skid", "f": "aircraft_tank", "B": "envelope", "R": "red_envelope", "O": "drive_wheel", "u": "pontoon",
           "K": "steel_container", "D": "drill", "h": "red_airframe", "y": "yellow_airframe", "b": "blue_airframe", "w": "white_airframe",
           "g": "rail_bogie", "c": "coupler", "k": "coupler", "|": "minecraft:rail", "m": "minecraft:stone", "x": "train_station"}


def aircraft(name, caption, layers, turn=0):
    """layers: (height, z of the first row, rows)."""
    blocks = []
    for y, first, *rows in layers:
        for row, line in enumerate(rows):
            for column, letter in enumerate(line):
                if letter == " ":
                    continue
                block = LETTERS[letter]
                if block.endswith(("airframe", "envelope", "_tank", ":stone")):
                    properties = {}
                elif block == "minecraft:rail":
                    properties = {"shape": "north_south"}
                elif block == "train_station":
                    properties = {"mode": "load", "lit": "true"}
                elif letter == "k":
                    properties = {"facing": "south"}
                elif block == "tail_rotor":
                    properties = {"facing": "east"}
                elif block in ("main_rotor", "turbine_engine") and letter in "MX":
                    properties = {"facing": "up"}
                else:
                    properties = {"facing": "north"}
                blocks.append({"at": (column - len(line) // 2, y, first + row), "block": block, "properties": properties, "speed": 1.0, "example": ""})
    SCENES[name] = {"caption": caption, "blocks": blocks, "turn": turn}


# ---------------------------------------------------------------------------------------------------- mechanics

scene("shaft_line", ("Один вал крутить прес і пилу", "Один вал крутит пресс и пилу"), """
0 0 0 electric_motor facing=east
1 0 0 steel_shaft axis=x
2 0 0 press facing=south
3 0 0 steel_shaft axis=x
4 0 0 saw facing=south
""")
scene("gears_small", ("Однакові колеса: та сама швидкість, зворотний напрямок", "Одинаковые колёса: та же скорость, обратное направление"), """
0 0 0 electric_motor facing=east
1 0 0 steel_small_cogwheel axis=x
1 1 0 steel_small_cogwheel axis=x *-1
2 1 0 steel_shaft axis=x *-1
3 1 0 steel_shaft axis=x *-1
""")
scene("gears_ratio", ("Мале крутить середнє навскіс: удвічі повільніше, удвічі сильніше", "Малое крутит среднее наискосок: вдвое медленнее, вдвое сильнее"), """
0 0 0 electric_motor facing=east
1 0 0 steel_small_cogwheel axis=x
1 1 1 steel_cogwheel axis=x *-0.5
2 1 1 steel_shaft axis=x *-0.5
3 1 1 press facing=south *-0.5
""")
scene("gears_large", ("Мале й велике через один блок: утричі повільніше", "Малое и большое через один блок: втрое медленнее"), """
0 0 0 electric_motor facing=east
1 0 0 steel_small_cogwheel axis=x
1 2 0 steel_large_cogwheel axis=x *-0.3333
2 2 0 steel_shaft axis=x *-0.3333
3 2 0 crusher facing=south *-0.3333
""")
scene("chain", ("Стовпець ланцюгових передач дає привід на кожен поверх", "Столбец цепных передач даёт привод на каждый этаж"), """
0 0 0 electric_motor facing=east
1 0 0 chain_drive axis=x
1 1 0 chain_drive axis=x
1 2 0 chain_drive axis=x
2 0 0 steel_shaft axis=x
2 1 0 steel_shaft axis=x
2 2 0 steel_shaft axis=x
3 0 0 press facing=south
3 2 0 saw facing=south
""")
scene("flywheel_line", ("Маховик між двигуном і пресом", "Маховик между двигателем и прессом"), """
0 0 0 electric_motor facing=east
1 0 0 steel_shaft axis=x
2 0 0 flywheel axis=x
3 0 0 steel_shaft axis=x
4 0 0 press facing=south
""")
scene("gearbox_line", ("Передача 1:4 робить із швидкого мотора сильний привід", "Передача 1:4 делает из быстрого мотора сильный привод"), """
0 0 0 electric_motor facing=east
1 0 0 gearbox facing=east,gear=0
2 0 0 steel_shaft axis=x *0.25
3 0 0 crusher facing=south *0.25
""")
scene("corner", ("Редуктор повертає обертання вгору та вбік", "Редуктор поворачивает вращение вверх и вбок"), """
0 0 0 electric_motor facing=east
1 0 0 steel_shaft axis=x
2 0 0 angle_gearbox axis=z *-1
2 1 0 steel_shaft axis=y
2 2 0 fan facing=up
3 0 0 steel_shaft axis=x *-1
4 0 0 saw facing=south *-1
""")
scene("clutch_line", ("Поки є сигнал, прес стоїть, а пила працює", "Пока есть сигнал, пресс стоит, а пила работает"), """
0 0 0 electric_motor facing=east
1 0 0 saw facing=south
2 0 0 clutch facing=east,powered=true
2 -1 0 minecraft:redstone_block
3 0 0 steel_shaft axis=x *0
4 0 0 press facing=south *0
""")
scene("reverser_line", ("Із сигналом передній вал крутиться назад", "С сигналом передний вал крутится назад"), """
0 0 0 electric_motor facing=east
1 0 0 steel_shaft axis=x
2 0 0 reverser facing=east,powered=true
2 -1 0 minecraft:redstone_block
3 0 0 steel_shaft axis=x *-1
4 0 0 linear_actuator facing=up *-1
""")
scene("brake_line", ("Один сигнал від'єднує ділянку й одразу зупиняє її", "Один сигнал отсоединяет участок и сразу останавливает его"), """
0 0 0 electric_motor facing=east
1 0 0 clutch facing=east,powered=true
2 0 0 brake facing=east,powered=true *0
1 -1 0 minecraft:redstone_block
2 -1 0 minecraft:redstone_block
3 0 0 flywheel axis=x *0
4 0 0 crusher facing=south *0
""")
scene("controller_line", ("Регулятор між вітряком і конвеєром", "Регулятор между ветряком и конвейером"), """
0 0 0 electric_motor facing=east *0.5
1 0 0 speed_controller facing=east *0.5
2 0 0 steel_shaft axis=x
3 0 0 conveyor facing=south,shape=straight
3 0 1 conveyor facing=south,shape=straight
3 0 2 conveyor facing=south,shape=straight
""")
scene("sensor_line", ("Лампа показує, що вал крутиться", "Лампа показывает, что вал крутится"), """
0 0 0 electric_motor facing=east
1 0 0 rotation_sensor facing=east
1 1 0 industrial_lamp facing=up,lit=true
2 0 0 steel_shaft axis=x
3 0 0 press facing=south
""")

# -------------------------------------------------------------------------------------------------------- power

scene("crank_press", ("Перший цех: корба крутить пилу", "Первый цех: рукоятка крутит пилу"), """
0 0 0 hand_crank facing=west
1 0 0 wooden_shaft axis=x
2 0 0 saw facing=south
""")
scene("water_wheel", ("Вода падає на лопаті збоку, велике колесо прискорює вал", "Вода падает на лопасти сбоку, большое колесо ускоряет вал"), """
0 1 0 water_wheel axis=x
0 2 1 ~water
0 1 1 ~water
0 0 1 ~water
0 0 0 ~water
0 0 -1 ~water
1 1 0 steel_large_cogwheel axis=x
1 3 0 steel_small_cogwheel axis=x *-3
2 3 0 steel_shaft axis=x *-3
3 3 0 saw facing=south *-3
""")
scene("windmill", ("Вітряк на вежі, вал іде всередину", "Ветряк на башне, вал идёт внутрь"), """
0 3 0 windmill facing=south
0 3 -1 wooden_shaft axis=z
0 2 -1 timber_casing
0 1 -1 timber_casing
0 0 -1 timber_casing
0 2 0 timber_casing
0 1 0 timber_casing
0 0 0 timber_casing
""")
scene("steam_plant", ("Котел живить парову машину, вона крутить генератор", "Котёл питает паровую машину, она крутит генератор"), """
0 0 0 steam_boiler facing=south
1 0 0 steam_engine facing=south
2 0 0 gearbox facing=east,gear=5
3 0 0 generator facing=west *4
4 0 0 accumulator facing=south,charge=2
0 1 0 fluid_pipe
0 2 0 fluid_tank
""")
scene("engine_line", ("Двигун, понижувальна передача й дробарка", "Двигатель, понижающая передача и дробилка"), """
0 0 0 combustion_engine facing=east
1 0 0 gearbox facing=east,gear=0
2 0 0 steel_shaft axis=x *0.25
3 0 0 crusher facing=south *0.25
0 1 0 fluid_tank
""")
scene("power_grid", ("Генератор, акумулятор, кабель і мотор", "Генератор, аккумулятор, кабель и мотор"), """
0 0 0 steel_shaft axis=x
1 0 0 generator facing=west
2 0 0 accumulator facing=south,charge=3
3 0 0 power_cable
4 0 0 power_cable
4 1 0 power_cable
5 1 0 electric_motor facing=east
6 1 0 steel_shaft axis=x
7 1 0 press facing=south
""")
scene("solar_field", ("Поле панелей заряджає акумулятор, лампа бере струм із нього", "Поле панелей заряжает аккумулятор, лампа берёт ток из него"), """
0 0 0 solar_panel
1 0 0 solar_panel
2 0 0 solar_panel
0 0 1 solar_panel
1 0 1 solar_panel
2 0 1 solar_panel
3 0 1 power_cable
4 0 1 accumulator facing=south,charge=3
5 0 1 power_cable
6 0 1 power_cable
6 1 1 power_cable
6 2 1 electric_lamp automatic=false,facing=up,lit=true
""")
scene("tracker_scene", ("Трекери повертаються за сонцем", "Трекеры поворачиваются за солнцем"), """
0 0 0 solar_tracker
1 0 0 power_cable
2 0 0 solar_tracker
3 0 0 power_cable
4 0 0 accumulator facing=south,charge=4
""")
scene("wire_line", ("Дріт іде через річку від акумулятора до електропечі", "Провод идёт через реку от аккумулятора к электропечи"), """
0 0 0 accumulator facing=south,charge=3
0 1 0 insulator facing=up
2 0 0 ~water
2 0 1 ~water
3 0 0 ~water
3 0 1 ~water
4 0 0 steel_truss axis=y
4 1 0 steel_truss axis=y
4 2 0 insulator facing=up
5 0 0 ~water
5 0 1 ~water
6 0 0 ~water
6 0 1 ~water
8 0 0 electric_furnace facing=south,lit=true
8 1 0 insulator facing=up
""")
scene("camera_scene", ("Камера оглядає двір, монітор показує картинку", "Камера осматривает двор, монитор показывает картинку"), """
0 0 0 accumulator facing=south,charge=3
1 0 0 power_cable
2 0 0 power_cable
2 1 0 power_cable
2 2 0 camera facing=up,powered=false,running=true
-1 0 0 power_cable
-1 1 0 power_cable
-2 0 0 brass_casing
-2 1 0 monitor facing=south,running=true
""")
scene("furnace_scene", ("Електропіч плавить залізо і віддає злитки вперед", "Электропечь плавит железо и отдаёт слитки вперёд"), """
0 0 0 accumulator facing=south,charge=3
1 0 0 power_cable
2 0 0 electric_furnace facing=south,lit=true
2 1 0 minecraft:hopper
2 2 0 crate facing=south @minecraft:raw_iron
2 0 1 conveyor facing=south,shape=straight @minecraft:iron_ingot
2 0 2 conveyor facing=south,shape=straight @minecraft:iron_ingot
2 0 3 crate facing=south @minecraft:iron_ingot
""")

# ----------------------------------------------------------------------------------------------------- machines

scene("press_line", ("Лійка подає злитки, пластини їдуть далі", "Воронка подаёт слитки, пластины едут дальше"), """
0 0 0 steel_shaft axis=x
1 0 0 press facing=south
1 1 0 minecraft:hopper
1 0 1 conveyor facing=south,shape=straight
1 0 2 conveyor facing=south,shape=straight
1 0 3 crate facing=south
""")
scene("saw_tree", ("Пила стоїть упритул до стовбура", "Пила стоит вплотную к стволу"), """
0 0 0 steel_shaft axis=x
1 0 0 saw facing=south
1 0 1 minecraft:oak_log
1 1 1 minecraft:oak_log
1 2 1 minecraft:oak_log
1 3 1 minecraft:oak_leaves
0 3 1 minecraft:oak_leaves
2 3 1 minecraft:oak_leaves
1 3 0 minecraft:oak_leaves
1 3 2 minecraft:oak_leaves
1 4 1 minecraft:oak_leaves
""", turn=70)
scene("mixer_pipes", ("Насос дає змішувачу воду, готове пальне йде в бак", "Насос даёт смесителю воду, готовое топливо идёт в бак"), """
0 0 0 ~water
1 0 0 mechanical_pump facing=east
2 0 0 mixer facing=south
3 0 0 mechanical_pump facing=east
4 0 0 fluid_tank
2 1 0 minecraft:hopper
""")
scene("crusher_line", ("Руда йде в дробарку, потім у мийку", "Руда идёт в дробилку, потом в мойку"), """
0 0 0 crusher facing=south
0 1 0 minecraft:hopper
0 0 1 conveyor facing=south,shape=straight
0 0 2 conveyor facing=south,shape=straight
0 0 3 washing_machine facing=south
-1 0 0 steel_shaft axis=x
-1 0 3 steel_shaft axis=x
1 0 3 mechanical_pump facing=west
2 0 3 ~water
""")
scene("furnace_line", ("Два завантажувачі дають печі залізо й вугілля", "Два загрузчика дают печи железо и уголь"), """
2 0 0 industrial_furnace facing=south
1 0 0 loader facing=east
0 0 0 crate facing=south
3 0 0 loader facing=west
4 0 0 crate facing=south
2 0 1 conveyor facing=south,shape=straight
2 0 2 crate facing=south
""")
scene("washer_line", ("Насос біля озера живить мийну машину", "Насос у озера питает моечную машину"), """
0 0 0 ~water
1 0 0 mechanical_pump facing=east
2 0 0 fluid_pipe
3 0 0 fluid_pipe
4 0 0 washing_machine facing=south
4 0 1 crate facing=south
""")
scene("crafter_line", ("Складальник бере деталі з конвеєра", "Сборщик берёт детали с конвейера"), """
0 0 0 conveyor facing=east,shape=straight
1 0 0 conveyor facing=east,shape=straight
2 0 0 mechanical_crafter facing=east
3 0 0 crate facing=south
2 0 -1 steel_shaft axis=z
""")
scene("drill_wall", ("Бур видобуває камінь і віддає його назад у ящик", "Бур добывает камень и отдаёт его назад в ящик"), """
0 1 0 steel_shaft axis=x
1 1 0 drill facing=east
2 1 0 minecraft:stone
2 0 0 minecraft:stone
2 2 0 minecraft:stone
2 1 1 minecraft:stone
2 0 1 minecraft:stone
1 0 0 minecraft:hopper
1 -1 0 crate facing=south
""")
scene("harvester_field", ("Комбайн збирає поле п'ять на сім", "Комбайн собирает поле пять на семь"), """
2 1 0 harvester facing=south
1 1 0 steel_shaft axis=x
0 0 1 minecraft:farmland
1 0 1 minecraft:farmland
2 0 1 minecraft:farmland
3 0 1 minecraft:farmland
4 0 1 minecraft:farmland
0 0 2 minecraft:farmland
1 0 2 minecraft:farmland
2 0 2 minecraft:farmland
3 0 2 minecraft:farmland
4 0 2 minecraft:farmland
0 1 1 minecraft:wheat age=7
1 1 1 minecraft:wheat age=7
2 1 1 minecraft:wheat age=7
3 1 1 minecraft:wheat age=7
4 1 1 minecraft:wheat age=7
0 1 2 minecraft:wheat age=7
1 1 2 minecraft:wheat age=7
2 1 2 minecraft:wheat age=7
3 1 2 minecraft:wheat age=7
4 1 2 minecraft:wheat age=7
""", turn=170)
scene("deployer_wall", ("Рука ставить блоки перед собою", "Рука ставит блоки перед собой"), """
0 0 0 steel_shaft axis=x
1 0 0 deployer facing=east
3 0 0 minecraft:stone
1 1 0 minecraft:hopper
""")
scene("fan_wind", ("Вентилятор піднімає все, що над ним", "Вентилятор поднимает всё, что над ним"), """
0 0 0 steel_shaft axis=x
1 0 0 angle_gearbox axis=z *-1
1 1 0 fan facing=up
1 3 0 steel_grate half=bottom
0 3 0 steel_grate half=bottom
2 3 0 steel_grate half=bottom
""")

scene("fan_wash", ("Вітер крізь воду миє предмети на конвеєрі", "Ветер сквозь воду моет предметы на конвейере"), """
0 0 0 steel_shaft axis=x
1 0 0 fan facing=east
2 0 0 ~water
3 0 -1 conveyor facing=south,shape=straight
3 0 0 conveyor facing=south,shape=straight
3 0 1 conveyor facing=south,shape=straight
3 0 2 crate facing=south
2 -1 0 concrete_panel
1 0 1 concrete_panel
2 0 1 concrete_panel
2 0 -1 concrete_panel
""")

# ---------------------------------------------------------------------------------------- transport and automation

scene("conveyor_line", ("Поворот утворюється сам", "Поворот образуется сам"), """
0 0 0 conveyor facing=east,shape=straight
1 0 0 conveyor facing=east,shape=straight
2 0 0 conveyor facing=south,shape=right
2 0 1 conveyor facing=south,shape=straight
2 0 2 crate facing=south
0 0 -1 steel_shaft axis=z
0 0 -2 electric_motor facing=south
""")
scene("conveyor_slope", ("Гайковий ключ робить із конвеєра підйом", "Гаечный ключ делает из конвейера подъём"), """
0 0 0 conveyor facing=east,shape=straight
1 0 0 conveyor facing=east,shape=rising
2 1 0 conveyor facing=east,shape=rising
3 2 0 conveyor facing=east,shape=straight
4 2 0 conveyor facing=east,shape=straight
""")
scene("splitter_merger", ("Потік ділиться на три преси й знову збирається", "Поток делится на три пресса и снова собирается"), """
0 0 2 conveyor facing=east,shape=straight
1 0 2 splitter facing=east
1 0 1 conveyor facing=north,shape=straight
1 0 3 conveyor facing=south,shape=straight
2 0 2 press facing=east
1 0 0 conveyor facing=east,shape=right
2 0 0 press facing=east
1 0 4 conveyor facing=east,shape=left
2 0 4 press facing=east
3 0 0 conveyor facing=south,shape=right
3 0 1 conveyor facing=south,shape=straight
3 0 2 merger facing=east
3 0 4 conveyor facing=north,shape=left
3 0 3 conveyor facing=north,shape=straight
4 0 2 crate facing=south
""")
scene("sorter_line", ("Вибране їде прямо, решта — вбік", "Выбранное едет прямо, остальное — вбок"), """
0 0 0 conveyor facing=east,shape=straight
1 0 0 sorter facing=east
2 0 0 conveyor facing=east,shape=straight
3 0 0 crate facing=south
1 0 1 conveyor facing=south,shape=straight
1 0 2 crate facing=south
""")
scene("loader_line", ("Завантажувач бере з ящика, розвантажувач складає в інший", "Загрузчик берёт из ящика, разгрузчик складывает в другой"), """
0 0 0 crate facing=south
1 0 0 loader facing=east
2 0 0 conveyor facing=east,shape=straight
3 0 0 conveyor facing=east,shape=straight
4 0 0 unloader facing=east
5 0 0 crate facing=south
""")
scene("arm_scene", ("Маніпулятор переносить предмети з ящика в печі", "Манипулятор переносит предметы из ящика в печи"), """
2 0 2 mechanical_arm facing=south
1 0 2 steel_shaft axis=x
0 0 0 crate facing=south
4 0 0 minecraft:furnace facing=south
4 0 2 minecraft:furnace facing=west
4 0 4 minecraft:furnace facing=west
""")
scene("bearing_gate", ("Опора на стіні тримає ворота з балок", "Опора на стене держит ворота из балок"), """
0 0 0 rotary_bearing facing=up
0 -1 0 creative_motor facing=up
0 1 0 steel_truss axis=y
1 1 0 steel_truss axis=x
2 1 0 steel_truss axis=x
0 2 0 steel_truss axis=y
1 2 0 steel_truss axis=x
2 2 0 steel_truss axis=x
-1 0 0 minecraft:redstone_block
""")
scene("actuator_door", ("Привід відсуває стіну, вал заходить збоку", "Привод отодвигает стену, вал заходит сбоку"), """
0 0 0 linear_actuator facing=south
-1 0 0 steel_shaft axis=x
0 0 1 steel_truss axis=y
0 1 1 steel_truss axis=y
1 0 1 steel_truss axis=y
1 1 1 steel_truss axis=y
-1 0 1 steel_truss axis=y
-1 1 1 steel_truss axis=y
""")
scene("lift", ("Лебідка, платформа й панелі виклику на поверхах", "Лебёдка, платформа и панели вызова на этажах"), """
1 6 1 winch facing=south
0 6 1 steel_shaft axis=x
0 0 0 steel_truss axis=x
1 0 0 steel_truss axis=x
2 0 0 steel_truss axis=x
0 0 1 steel_truss axis=x
1 0 1 steel_truss axis=x
2 0 1 steel_truss axis=x
0 0 2 steel_truss axis=x
1 0 2 steel_truss axis=x
2 0 2 steel_truss axis=x
1 1 0 passenger_seat facing=south
3 1 1 lift_caller facing=south,powered=false
3 4 1 lift_caller facing=south,powered=false
3 0 1 riveted_steel
3 3 1 riveted_steel
""")

# ------------------------------------------------------------------------------------------------------ liquids

scene("pump_line", ("Насос бере воду з озера й тисне її в бак", "Насос берёт воду из озера и давит её в бак"), """
0 0 0 ~water
1 0 0 mechanical_pump facing=east
1 0 -1 steel_shaft axis=z
2 0 0 fluid_pipe
3 0 0 fluid_pipe
3 1 0 fluid_pipe
3 2 0 fluid_tank
""")
scene("valve_filter", ("Фільтри розводять дві рідини по баках", "Фильтры разводят две жидкости по бакам"), """
0 0 0 mechanical_pump facing=east
1 0 0 valve open=true
2 0 0 fluid_pipe
2 0 1 fluid_filter
2 0 2 fluid_tank
2 0 -1 fluid_filter
2 0 -2 fluid_tank
""")
scene("tank_tower", ("Три баки працюють як один, розподільник ділить потік", "Три бака работают как один, распределитель делит поток"), """
0 0 0 fluid_tank
0 1 0 fluid_tank
0 2 0 fluid_tank
1 0 0 mechanical_pump facing=east
2 0 0 fluid_distributor
3 0 0 washing_machine facing=south
2 0 1 mixer facing=south
2 0 -1 combustion_engine facing=north
""")

# ----------------------------------------------------------------------------------------------------- aviation

FUSELAGE = (0, -4, "p", "E", "f", "#", "C", "#", "#", "#", "#", "#")
aircraft("engine_propeller", ("Бак, двигун і гвинт на одній лінії", "Бак, двигатель и винт на одной линии"), [(0, 0, "p", "E", "f", "#")])
aircraft("trainer_1", ("Фюзеляж: гвинт, двигун, бак, корпус, кабіна, п'ять блоків хвоста", "Фюзеляж: винт, двигатель, бак, корпус, кабина, пять блоков хвоста"),
         [FUSELAGE])
aircraft("trainer_2", ("Крила: два ряди по п'ять блоків з кожного боку, на кінцях заднього ряду елерони",
                       "Крылья: два ряда по пять блоков с каждой стороны, на концах заднего ряда элероны"),
         [(0, -4, "     p     ", "     E     ", "     f     ", "WWWWW#WWWWW", "aaWWWCWWWaa", "     #     ", "     #     ", "     #     ", "     #     ",
           "     #     ")])
TRAINER = [(0, -4, "     p     ", "     E     ", "     f     ", "WWWWW#WWWWW", "aaWWWCWWWaa", "     #     ", "     #     ", "     #     ", "   TT#TT   ",
            "   ee#ee   "), (1, 4, "F", "r"), (2, 4, "F", "r")]
aircraft("trainer_3", ("Хвіст: стабілізатори, керма висоти, кіль і кермо напрямку", "Хвост: стабилизаторы, рули высоты, киль и руль направления"), TRAINER)
aircraft("trainer", ("Готовий навчальний літак на трьох колесах", "Готовый учебный самолёт на трёх колёсах"),
         TRAINER + [(-1, -3, " o ", "   ", "   ", "o o")], turn=150)
aircraft("helicopter", ("Гелікоптер: турбіна під несним гвинтом, хвостовий гвинт на балці", "Вертолёт: турбина под несущим винтом, рулевой винт на балке"),
         [(0, -2, "C", "#", "#", "#", "#", "#", "#", "#", "Ft"), (1, -2, "f", "#", "X"), (2, 0, "M"), (-1, -1, "= =", "###", "= =")], turn=30)


def _airship():
    layers = [(0, -3, "  #  ", " #C# ", "p#f#p", "E###E", "  #  "), (-1, -2, "o o", "   ", "   ", " o "), (1, -2, " # ", "   ", "   ", " # ")]
    for y in range(2, 7):
        shell = y in (2, 6)
        rows = []
        for row in range(13):
            end = row in (0, 12)
            rows.append(" BBBBB " if shell and end else "RRRRRRR" if y == 4 else "BBBBBBB" if shell or end else "B     B")
        layers.append((y, -6, *rows))
    return layers + [(4, 7, "TT #F# TT", "ee  r  ee"), (5, 7, "F", "r"), (3, 7, "F", "r")]


aircraft("airship", ("Дирижабль: порожнистий балон і гондола з двома двигунами", "Дирижабль: полый баллон и гондола с двумя двигателями"), _airship(), turn=150)

# ------------------------------------------------------------------------------------------- vehicles and boats

CAR = [(0, -2, "hEh", "hfh", "hCh", "hhh", "hSh")]
aircraft("car_body", ("Днище: двигун, бак, кабіна й крісло", "Днище: двигатель, бак, кабина и кресло"), CAR, turn=150)
aircraft("car", ("Чотири ведучі колеса під кутами", "Четыре ведущих колеса под углами"), CAR + [(-1, -2, "O O", "   ", "   ", "   ", "O O")], turn=150)
aircraft("miner", ("Бурова вантажівка: два бури й чотири контейнери", "Буровой грузовик: два бура и четыре контейнера"),
         [(0, -3, "D D", "yCy", "yEy", "yfy", "yyy", "yyy"), (1, 1, "K K", "K K"), (-1, -2, "O O", "   ", "   ", "   ", "O O")], turn=150)
DECK = (0, -3, " w ", "wCw", "wSw", "wfw", "www", " w ")
aircraft("boat_deck", ("Палуба з вузьким носом і кормою", "Палуба с узкими носом и кормой"), [DECK], turn=150)
aircraft("boat", ("Поплавці під палубою, двигун і гвинт на кормі", "Поплавки под палубой, двигатель и винт на корме"),
         [DECK, (1, 1, "E", "p"), (-1, -3, "u u", "u u", "   ", "   ", "u u", "u u")], turn=150)

LOCOMOTIVE = [(0, -4, "bbb", "bgb", "bbb", "bbb", "bgb", "bbb", " k "), (1, -3, "bEb", "bfb", "bCb", "bbb")]
WAGON = [(0, 4, " c ", "yyy", "ygy", "yyy", "yyy", "ygy", "yyy"), (1, 6, "KKK", "KKK", "KKK", "KKK")]
aircraft("locomotive", ("Локомотив: два візки на рейках, двигун, бак, кабіна й зчіпка позаду", "Локомотив: две тележки на рельсах, двигатель, бак, кабина и сцепка сзади"),
         LOCOMOTIVE + [(-1, -5, *(" | ",) * 9)], turn=65)
aircraft("train", ("Поїзд на станції: між зчіпками рівно один блок", "Поезд на станции: между сцепками ровно один блок"),
         LOCOMOTIVE + WAGON + [(-1, -5, *(" | ",) * 17), (-2, -5, "   ", "   ", " x ", *("   ",) * 14)], turn=70)
scene("station_scene", ("Станція лежить під рейкою й бере вантаж із ящика внизу", "Станция лежит под рельсом и берёт груз из ящика внизу"), """
-2 0 0 minecraft:stone
-1 0 0 minecraft:stone
0 0 0 train_station lit=true,mode=load
1 0 0 minecraft:stone
2 0 0 minecraft:stone
-2 1 0 minecraft:rail shape=east_west
-1 1 0 minecraft:rail shape=east_west
0 1 0 minecraft:rail shape=east_west
1 1 0 minecraft:rail shape=east_west
2 1 0 minecraft:rail shape=east_west
0 -1 0 crate facing=south
""")

# ---------------------------------------------------------------------------------------- signals and new logistics

scene("chute_line", ("Предмети падають з ящика просто в прес", "Предметы падают из ящика прямо в пресс"), """
0 3 0 crate facing=south
0 2 0 chute powered=false
0 1 0 chute powered=false
0 0 0 press facing=south
-1 0 0 steel_shaft axis=x
0 0 1 conveyor facing=south,shape=straight
0 0 2 conveyor facing=south,shape=straight
""")
scene("catapult_line", ("Конвеєр подає, катапульта кидає в контейнер", "Конвейер подаёт, катапульта бросает в контейнер"), """
-2 1 0 conveyor facing=east,shape=straight
-1 1 0 conveyor facing=east,shape=straight
-2 0 0 industrial_bricks
-1 0 0 industrial_bricks
0 0 0 catapult facing=east
0 0 -1 steel_shaft axis=z
0 0 -2 electric_motor facing=south
5 0 0 chute powered=false
5 -1 0 steel_container facing=south
""")
scene("radio_scene", ("Ліворуч передавач, праворуч приймач і лампа", "Слева передатчик, справа приёмник и лампа"), """
0 0 0 minecraft:redstone_block
0 1 0 radio_link facing=south,inverted=false,power=15
4 0 0 riveted_steel
4 1 0 radio_link facing=south,inverted=true,power=15
5 0 0 riveted_steel
5 1 0 industrial_lamp facing=up,lit=true
""")
scene("timer_scene", ("Лампа горить ще дві секунди після сигналу", "Лампа горит ещё две секунды после сигнала"), """
0 0 0 concrete_tiles
1 0 0 concrete_tiles
2 0 0 concrete_tiles
0 1 0 minecraft:redstone_block
1 1 0 timer_relay facing=east,inverted=false,lit=true,powered=true
2 1 0 industrial_lamp facing=up,lit=true
""")
scene("board_scene", ("Табло показує швидкість дробарки", "Табло показывает скорость дробилки"), """
0 0 0 electric_motor facing=east
1 0 0 crusher facing=north
1 0 1 display_board facing=south,running=true
2 0 0 steel_shaft axis=x
0 0 1 power_cable
-1 0 1 accumulator facing=south,charge=3
""", turn=-20)

# --------------------------------------------------------------------------------------------------- decoration

scene("bricks_scene", ("Котельня з димарем", "Котельная с дымовой трубой"), """
0 0 -1 industrial_bricks
1 0 -1 industrial_bricks
2 0 -1 industrial_bricks
0 1 -1 industrial_bricks
1 1 -1 industrial_bricks
2 1 -1 industrial_bricks
0 2 -1 industrial_bricks_slab type=bottom
1 2 -1 industrial_bricks_slab type=bottom
2 2 -1 industrial_bricks_slab type=bottom
3 0 -1 sooty_bricks
3 1 -1 sooty_bricks
3 2 -1 sooty_bricks
3 3 -1 sooty_bricks
3 4 -1 sooty_bricks_slab type=bottom
2 0 0 steam_boiler facing=south
0 0 0 industrial_bricks_stairs facing=north,half=bottom,shape=straight
1 0 0 industrial_bricks_stairs facing=north,half=bottom,shape=straight
""")
scene("concrete_scene", ("Підлога з плитки та стіна з панелей", "Пол из плитки и стена из панелей"), """
0 0 0 concrete_tiles
1 0 0 concrete_tiles
2 0 0 concrete_tiles
0 0 1 concrete_tiles
1 0 1 concrete_tiles
2 0 1 concrete_tiles
0 1 0 concrete_panel
1 1 0 concrete_panel
2 1 0 concrete_panel
0 2 0 concrete_panel
1 2 0 concrete_panel
2 2 0 concrete_panel
0 0 2 concrete_tiles_stairs facing=north,half=bottom,shape=straight
1 0 2 concrete_tiles_stairs facing=north,half=bottom,shape=straight
2 0 2 concrete_tiles_stairs facing=north,half=bottom,shape=straight
""")
scene("roof_scene", ("Дах із мідної луски", "Крыша из медной чешуи"), """
0 0 0 riveted_steel
1 0 0 riveted_steel
2 0 0 riveted_steel
0 1 1 copper_tiles_stairs facing=north,half=bottom,shape=straight
1 1 1 copper_tiles_stairs facing=north,half=bottom,shape=straight
2 1 1 copper_tiles_stairs facing=north,half=bottom,shape=straight
0 1 0 copper_tiles
1 1 0 copper_tiles
2 1 0 copper_tiles
0 1 -1 copper_tiles_stairs facing=south,half=bottom,shape=straight
1 1 -1 copper_tiles_stairs facing=south,half=bottom,shape=straight
2 1 -1 copper_tiles_stairs facing=south,half=bottom,shape=straight
0 2 0 copper_tiles_slab type=bottom
1 2 0 copper_tiles_slab type=bottom
2 2 0 copper_tiles_slab type=bottom
""")
scene("glass_scene", ("Блоки та шибки поруч", "Блоки и панели рядом"), """
0 0 0 steel_casing
1 0 0 industrial_glass_pane
2 0 0 industrial_glass_pane
3 0 0 steel_casing
0 1 0 steel_casing
1 1 0 industrial_glass_pane
2 1 0 industrial_glass_pane
3 1 0 steel_casing
4 0 0 brass_glass
4 1 0 brass_glass
""")
scene("ironwork_scene", ("Двері, драбина з люком, сітка та прути", "Дверь, лестница с люком, сетка и прутья"), """
0 0 0 riveted_steel
0 1 0 riveted_steel
1 0 0 steel_door facing=south,half=lower,hinge=left,open=false
1 1 0 steel_door facing=south,half=upper,hinge=left,open=false
2 0 0 riveted_steel
2 1 0 riveted_steel
0 0 1 steel_ladder facing=south
0 1 1 steel_ladder facing=south
0 2 1 steel_trapdoor facing=south,half=bottom,open=false
3 0 0 mesh_fence
4 0 0 mesh_fence
5 0 0 steel_bars
6 0 0 steel_bars
""")
_colours = ("white", "light_gray", "gray", "black", "brown", "red", "orange", "yellow", "lime", "green", "cyan", "light_blue", "blue", "purple", "magenta", "pink")
scene("painted_scene", ("Шістнадцять кольорів корпусу", "Шестнадцать цветов корпуса"),
      "\n".join(f"{index % 4} {3 - index // 4} 0 {colour}_airframe" for index, colour in enumerate(_colours)))

# ---------------------------------------------------------------------------------------------------- tutorials

scene("factory_1", ("Дробарка подвоює руду", "Дробилка удваивает руду"), """
0 0 0 crate facing=south
1 0 0 loader facing=east
2 0 0 crusher facing=east
2 0 -1 steel_shaft axis=z
""")
scene("factory_2", ("Подрібнений метал миється й плавиться без вашої участі", "Измельчённый металл моется и плавится без вашего участия"), """
0 0 0 crate facing=south
1 0 0 loader facing=east
2 0 0 crusher facing=east
3 0 0 conveyor facing=east,shape=straight
4 0 0 washing_machine facing=east
5 0 0 conveyor facing=east,shape=straight
6 0 0 industrial_furnace facing=east
7 0 0 conveyor facing=east,shape=straight
8 0 0 crate facing=south
2 0 -1 steel_shaft axis=z
4 0 -1 steel_shaft axis=z
6 0 -1 steel_shaft axis=z
4 1 0 fluid_pipe
4 2 0 fluid_tank
""")

# ------------------------------------------------------------------------------------ programs, plans, timetables

scene("sequencer_line", ("Редуктор повертає ворота рівно на чверть оберту", "Редуктор поворачивает ворота ровно на четверть оборота"), """
0 0 0 electric_motor facing=east
1 0 0 steel_shaft axis=x
2 0 0 sequencer facing=east,lit=true
2 -1 0 minecraft:redstone_block
3 0 0 steel_shaft axis=x
4 0 0 rotary_bearing facing=east
5 0 0 steel_truss axis=y
5 1 0 steel_truss axis=y
5 2 0 steel_truss axis=y
5 -1 0 steel_truss axis=y
""")
scene("filler_line", ("Порожні відра їдуть із ящика й повертаються повними", "Пустые вёдра едут из ящика и возвращаются полными"), """
-3 0 0 crate facing=south
-2 0 0 loader facing=east
-1 0 0 conveyor facing=east,shape=straight *-1
0 0 0 filler facing=east
0 1 0 fluid_pipe
0 2 0 fluid_tank
-2 0 -1 steel_small_cogwheel axis=z
-1 0 -1 steel_small_cogwheel axis=z *-1
0 0 -1 steel_small_cogwheel axis=z
1 0 -1 steel_small_cogwheel axis=z *-1
0 0 -2 electric_motor facing=south
1 0 0 conveyor facing=east,shape=straight *-1
2 0 0 crate facing=south
""")
scene("sensor_scene", ("Датчик стежить за баком і вмикає лампу", "Датчик следит за баком и включает лампу"), """
0 0 0 fluid_tank
0 1 0 fluid_tank
1 0 0 content_sensor facing=east,inverted=false,lit=true
2 0 0 industrial_lamp facing=up,lit=true
1 -1 0 concrete_panel
2 -1 0 concrete_panel
0 -1 0 concrete_panel
""")
scene("builder_scene", ("Машина зводить стіну, матеріал бере з контейнера", "Машина возводит стену, материал берёт из контейнера"), """
0 0 0 builder facing=south
0 0 -1 steel_container facing=south
-1 0 0 steel_shaft axis=x
-2 0 0 electric_motor facing=east
3 0 0 industrial_bricks
4 0 0 industrial_bricks
5 0 0 industrial_bricks
6 0 0 industrial_bricks
3 1 0 industrial_bricks
4 1 0 industrial_glass
5 1 0 industrial_glass
6 1 0 industrial_bricks
3 2 0 industrial_bricks
4 2 0 industrial_bricks
""")
scene("switch_scene", ("Стрілка веде поїзд на вільну колію станції", "Стрелка ведёт поезд на свободный путь станции"), """
-4 0 0 minecraft:rail shape=east_west
-3 0 0 minecraft:rail shape=south_west
-2 0 0 minecraft:rail shape=east_west
-1 0 0 minecraft:rail shape=east_west
0 0 0 minecraft:rail shape=east_west
1 0 0 minecraft:rail shape=east_west
2 0 0 minecraft:rail shape=east_west
3 0 0 minecraft:rail shape=east_west
4 0 0 minecraft:rail shape=east_west
-3 0 1 minecraft:rail shape=north_south
-3 0 2 minecraft:rail shape=north_east
-2 0 2 minecraft:rail shape=east_west
-1 0 2 minecraft:rail shape=east_west
0 0 2 minecraft:rail shape=east_west
1 0 2 minecraft:rail shape=east_west
2 0 2 minecraft:rail shape=east_west
3 0 2 minecraft:rail shape=east_west
4 0 2 minecraft:rail shape=east_west
0 -1 0 train_station lit=true,mode=unload
0 -1 2 train_station lit=false,mode=load
""")

# ----------------------------------------------------------------------------------------- warehouses, assembly lines

scene("warehouse_scene", ("Пакувальники відправляють замовлене, приймач розкладає його в ящик", "Упаковщики отправляют заказанное, приёмник раскладывает его в ящик"), """
0 0 -2 crate facing=south @copper_plate
0 0 -1 packer facing=south,unpacking=false,running=true
1 0 -2 accumulator facing=south,charge=4
1 0 -1 power_cable
2 0 -2 crate facing=south @steel_gear
2 0 -1 packer facing=south,unpacking=false,running=true
3 0 -1 power_cable
4 0 -1 power_cable
4 1 -1 insulator facing=up
-1 0 0 conveyor facing=east,shape=straight @parcel
0 0 0 conveyor facing=east,shape=straight @parcel
1 0 0 conveyor facing=east,shape=straight @parcel
2 0 0 conveyor facing=east,shape=straight @parcel
3 0 0 conveyor facing=east,shape=straight @parcel
4 0 0 packer facing=west,unpacking=true,running=true
5 0 0 crate facing=south @copper_plate
3 0 2 stock_terminal facing=south,lit=true,running=true
4 0 2 power_cable
4 1 2 insulator facing=up
""")
scene("assembly_scene", ("Пластина стає точним механізмом за п'ять кроків", "Пластина становится точным механизмом за пять шагов"), """
-1 0 0 conveyor facing=east,shape=straight @brass_plate
0 0 0 assembler facing=east
0 1 0 minecraft:hopper
0 2 0 crate facing=south @brass_gear
1 0 0 conveyor facing=east,shape=straight @unfinished_mechanism#1
2 0 0 assembler facing=east
2 1 0 minecraft:hopper
2 2 0 crate facing=south @steel_rod
3 0 0 conveyor facing=east,shape=straight @unfinished_mechanism#2
4 0 0 assembler facing=east
4 1 0 minecraft:hopper
4 2 0 crate facing=south @copper_wire
5 0 0 conveyor facing=east,shape=straight @unfinished_mechanism#3
6 0 0 filler facing=east
6 1 0 fluid_pipe
6 2 0 fluid_tank
7 0 0 conveyor facing=east,shape=straight @unfinished_mechanism#4
8 0 0 press facing=east
9 0 0 conveyor facing=east,shape=straight @precision_mechanism
0 0 -1 steel_shaft axis=z
2 0 -1 steel_shaft axis=z
4 0 -1 steel_shaft axis=z
6 0 -1 steel_shaft axis=z
8 0 -1 steel_shaft axis=z
""")
