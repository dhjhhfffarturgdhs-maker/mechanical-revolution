"""Collects the pages of the encyclopedia and its texts (Phase 7)."""
from content_decor import COLOURS, PANES
from content_electric import SOCKETS
from guide import aviation, electric, extras, factory, machines, materials, mechanics, power, transport, tutorials, works
from guide.page import SECTIONS
from guide.scenes import SCENES

BLOCKS = {}
ITEMS = {
    "guide_book": ("Довідник інженера", "Справочник инженера",
                   "Відкриває енциклопедію моду, а на блоці моду — одразу сторінку про нього. Є й окрема клавіша.",
                   "Открывает энциклопедию мода, а на блоке мода — сразу страницу о нём. Есть и отдельная клавиша."),
}
USED_DIRECTLY = {"guide_book"}

# id: (icon, Ukrainian, Russian, pages)
CATEGORIES_OF_GUIDE = {
    "lessons": ("guide_book", "Уроки", "Уроки", [*tutorials.PAGES[:-1], *extras.LESSONS, *works.LESSONS, *factory.LESSONS, *electric.LESSONS, tutorials.PAGES[-1]]),
    "mechanics": ("steel_cogwheel", "Механічні деталі", "Механические детали", [*mechanics.PAGES, *works.MECHANICS, *extras.EQUIPMENT]),
    "power": ("water_wheel", "Джерела енергії", "Источники энергии", power.PAGES),
    "electricity": ("accumulator", "Електрика", "Электричество", electric.PAGES),
    "machines": ("press", "Промислові машини", "Промышленные машины", [*machines.PAGES, *works.MACHINES, *factory.MACHINES]),
    "transport": ("conveyor", "Транспорт", "Транспорт", transport.TRANSPORT),
    "automation": ("mechanical_arm", "Автоматизація", "Автоматизация", [*transport.AUTOMATION, *extras.LOGISTICS, *factory.AUTOMATION, *works.AUTOMATION]),
    "signals": ("radio_link", "Сигнали", "Сигналы", [*extras.SIGNALS, *works.SIGNALS]),
    "fluids": ("fluid_tank", "Рідини", "Жидкости", transport.FLUIDS),
    "vehicles": ("rail_bogie", "Авто та залізниця", "Авто и железная дорога", [*extras.VEHICLES, *works.VEHICLES]),
    "aviation": ("propeller", "Авіація", "Авиация", aviation.PAGES),
    "decoration": ("industrial_lamp", "Декор", "Декор", [*materials.DECORATION, *extras.decoration(COLOURS)]),
    "materials": ("brass_ingot", "Матеріали", "Материалы", materials.MATERIALS),
}
PAGES = [entry | {"category": category} for category, (_, _, _, pages) in CATEGORIES_OF_GUIDE.items() for entry in pages]

GUIDE = {
    "title": ("Енциклопедія інженера", "Энциклопедия инженера"),
    "search": ("Пошук", "Поиск"),
    "nothing_found": ("Нічого не знайдено. Спробуйте коротше слово.", "Ничего не найдено. Попробуйте более короткое слово."),
    "back": ("Назад", "Назад"),
    "turn_hint": ("Потягніть, щоб повернути", "Потяните, чтобы повернуть"),
    "section.purpose": ("Призначення", "Назначение"),
    "section.works": ("Як це працює", "Как это работает"),
    "section.use": ("Як користуватися", "Как пользоваться"),
    "section.connects": ("З чим з'єднується", "С чем соединяется"),
    "section.builds": ("Що можна збудувати", "Что можно построить"),
    "section.mistakes": ("Типові помилки", "Частые ошибки"),
    "section.tips": ("Порада", "Совет"),
    "section.examples": ("Приклади та з'єднання", "Примеры и соединения"),
    "section.numbers": ("Характеристики", "Характеристики"),
    "section.processes": ("Що робить ця машина", "Что делает эта машина"),
    "section.recipes": ("Виготовлення", "Изготовление"),
    "section.no_recipes": ("Цю річ не виготовляють: її добувають або вона є лише в творчому режимі.",
                           "Эту вещь не изготавливают: её добывают или она есть только в творческом режиме."),
    "section.used_in": ("Потрібно для", "Нужно для"),
    "section.related": ("Дивіться також", "Смотрите также"),
    "recipe.bench": ("Верстак", "Верстак"),
    "recipe.furnace": ("Піч", "Печь"),
    "recipe.blast_furnace": ("Плавильна піч", "Плавильная печь"),
    "recipe.stonecutter": ("Каменеріз", "Камнерез"),
    "recipe.fluid": ("%s, мілівідер: %s", "%s, милливёдер: %s"),
    "recipe.chance": ("з імовірністю %s %%", "с вероятностью %s %%"),
    "number.max_rpm": ("Найбільша швидкість: %s об/хв", "Наибольшая скорость: %s об/мин"),
    "number.max_torque": ("Найбільший момент: %s Н·м", "Наибольший момент: %s Н·м"),
    "number.inertia": ("Момент інерції: %s кг·м²", "Момент инерции: %s кг·м²"),
    "number.working_torque": ("Потребує під час роботи: %s Н·м", "Требует во время работы: %s Н·м"),
    "number.teeth": ("Зубців: %s", "Зубьев: %s"),
    "number.mass": ("Маса в літаку: %s кг", "Масса в самолёте: %s кг"),
    "number.electric_use": ("Споживає: %s Вт", "Потребляет: %s Вт"),
    "number.electric_yield": ("Дає на повному сонці: %s Вт", "Даёт на полном солнце: %s Вт"),
    "number.electric_capacity": ("Зберігає: %s кДж", "Хранит: %s кДж"),
}
for _name, (_, _uk, _ru, _) in CATEGORIES_OF_GUIDE.items():
    GUIDE[f"category.{_name}"] = (_uk, _ru)
for _name, _scene in SCENES.items():
    GUIDE[f"scene.{_name}"] = _scene["caption"]
for _page in PAGES:
    if _page["title"]:
        GUIDE[f"page.{_page['name']}.title"] = _page["title"]
    for _section, _texts in _page["sections"].items():
        GUIDE[f"page.{_page['name']}.{_section}"] = _texts
    for _number, _step in enumerate(_page["steps"], 1):
        GUIDE[f"page.{_page['name']}.step{_number}"] = _step[:2]

KEYS = {"guide": ("Енциклопедія інженера", "Энциклопедия инженера")}
SAME_IN_BOTH = {"5. Ваша фабрика", "Вал", "Уроки", "Транспорт", "Декор", "Назад", "Характеристики", "Верстак", "Цинк", "Латунь", "Сталь", "Бетон"}


def used_scenes():
    return {name for entry in PAGES for name in entry["scenes"]} | {step[2] for entry in PAGES for step in entry["steps"] if len(step) > 2}


def _block(name):
    return name if ":" in name else f"mechanical_revolution:{name}"


def connected(blocks):
    """Adds the arms of pipes and cables, which the game would calculate by itself."""
    places = {tuple(entry["at"]): entry for entry in blocks}
    sides = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
    pipes = {"fluid_pipe", "valve", "fluid_filter"}
    tanks = {"fluid_tank", "drum", "fluid_distributor", "aircraft_tank", "steam_boiler", "combustion_engine", "mixer", "washing_machine", "centrifuge"}
    for entry in blocks:
        if entry["block"] not in pipes | {"power_cable", *PANES}:
            continue
        for side, (dx, dy, dz) in sides.items():
            x, y, z = entry["at"]
            other = places.get((x + dx, y + dy, z + dz))
            if not other:
                continue
            if entry["block"] in PANES:
                if not dy:
                    entry["properties"][side] = "true"  # Our scenes only put full blocks or other panes beside them.
                continue
            if entry["block"] == "power_cable":
                joined = other["block"] in SOCKETS and (other["block"] != "insulator" or sides[other["properties"]["facing"]] == (dx, dy, dz))
            elif other["block"] == "mechanical_pump":
                front = sides[other["properties"]["facing"]]
                joined = front in ((dx, dy, dz), (-dx, -dy, -dz))
            else:
                joined = other["block"] in pipes | tanks
            entry["properties"][side] = "true" if joined else "false"
    return blocks


def library():
    """The file the game reads."""
    return {
        "categories": [{"id": name, "icon": _block(icon)} for name, (icon, _, _, _) in CATEGORIES_OF_GUIDE.items()],
        "pages": [{"id": entry["name"], "category": entry["category"], "icon": _block(entry["icon"]), "titled": bool(entry["title"]),
                   "items": [_block(item) for item in entry["items"]], "sections": list(entry["sections"]),
                   "steps": [step[2] if len(step) > 2 else "" for step in entry["steps"]], "scenes": entry["scenes"], "related": entry["related"]}
                  for entry in PAGES],
        "scenes": {name: {"turn": entry["turn"], "blocks": [
            [*block["at"], block["block"] if block["block"].startswith("~") else _block(block["block"]),
             ",".join(f"{key}={value}" for key, value in sorted(block["properties"].items())), round(block["speed"], 4),
             *([_block(block["example"])] if block["example"] else [])]
            for block in connected(entry["blocks"])]} for name, entry in SCENES.items()},
    }
