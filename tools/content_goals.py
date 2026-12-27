"""The tree of achievements. It leads through the mod, from the first shaft to the first flight."""

BLOCKS = {}
ITEMS = {}

# id: (parent, icon, frame, title, explanation, needed items). Without items the Java code decides, see Deed.java.
# Several names in one string separated by "|" mean that one of them is enough.
GOALS = {
    "engineer": (None, "guide_book", "task", ("Механічна революція", "Механическая революция"),
                 ("Усе починається з дерева, шестерні та цікавості", "Всё начинается с дерева, шестерни и любопытства"), ["guide_book"]),

    # Rotation and power
    "first_shaft": ("engineer", "wooden_shaft", "task", ("Перший оберт", "Первый оборот"),
                    ("Зробіть дерев'яний вал", "Сделайте деревянный вал"), ["wooden_shaft"]),
    "hand_crank": ("first_shaft", "hand_crank", "task", ("Власними руками", "Своими руками"),
                   ("Зробіть ручну корбу й покрутіть її", "Сделайте ручной ворот и покрутите его"), ["hand_crank"]),
    "cogwheels": ("first_shaft", "wooden_cogwheel", "task", ("Зубець до зубця", "Зубец к зубцу"),
                  ("Зробіть зубчасте колесо. Велике й мале разом змінюють швидкість", "Сделайте зубчатое колесо. Большое и малое вместе меняют скорость"),
                  ["wooden_cogwheel|wooden_large_cogwheel|steel_cogwheel|steel_large_cogwheel"]),
    "water_wheel": ("hand_crank", "water_wheel", "task", ("Хай річка працює", "Пусть река работает"),
                    ("Зробіть водяне колесо", "Сделайте водяное колесо"), ["water_wheel"]),
    "windmill": ("hand_crank", "windmill", "task", ("Вітер у крилах", "Ветер в крыльях"),
                 ("Зробіть вітряк", "Сделайте ветряк"), ["windmill"]),
    "steam_engine": ("water_wheel", "steam_engine", "goal", ("Під тиском", "Под давлением"),
                     ("Зробіть паровий котел і парову машину", "Сделайте паровой котёл и паровую машину"), ["steam_boiler", "steam_engine"]),
    "combustion_engine": ("steam_engine", "combustion_engine", "task", ("Чотири такти", "Четыре такта"),
                          ("Зробіть двигун внутрішнього згоряння", "Сделайте двигатель внутреннего сгорания"), ["combustion_engine"]),
    "electricity": ("steam_engine", "generator", "goal", ("Струм пішов", "Ток пошёл"),
                    ("Зробіть генератор, акумулятор і електродвигун", "Сделайте генератор, аккумулятор и электродвигатель"), ["generator", "accumulator", "electric_motor"]),
    "solar_power": ("electricity", "solar_panel", "task", ("Сонце на службі", "Солнце на службе"),
                    ("Зробіть сонячну панель", "Сделайте солнечную панель"), ["solar_panel"]),
    "overhead_line": ("electricity", "insulator", "task", ("Через річку, через двір", "Через реку, через двор"),
                      ("Зробіть ізолятор і натягніть на нього дріт", "Сделайте изолятор и натяните на него провод"), ["insulator"]),
    "electric_furnace": ("solar_power", "electric_furnace", "goal", ("Піч без вогню", "Печь без огня"),
                         ("Зробіть електропіч", "Сделайте электропечь"), ["electric_furnace"]),
    "cameras": ("solar_power", "camera", "goal", ("Усе під наглядом", "Всё под наблюдением"),
                ("Зробіть камеру спостереження й монітор", "Сделайте камеру наблюдения и монитор"), ["camera", "monitor"]),
    "sequencer": ("cogwheels", "sequencer", "task", ("Рівно чверть оберту", "Ровно четверть оборота"),
                  ("Зробіть програмований редуктор", "Сделайте программируемый редуктор"), ["sequencer"]),

    # Materials
    "brass": ("engineer", "brass_ingot", "task", ("Не все золото, що латунь", "Не всё золото, что латунь"),
              ("Сплавте мідь із цинком", "Сплавьте медь с цинком"), ["brass_ingot"]),
    "steel": ("brass", "steel_ingot", "task", ("Міцніше за залізо", "Крепче железа"), ("Виплавте сталь", "Выплавьте сталь"), ["steel_ingot"]),
    "duralumin": ("steel", "duralumin_ingot", "task", ("Крилатий метал", "Крылатый металл"),
                  ("Здобудьте дюралюміній, з якого будують літаки", "Получите дюралюминий, из которого строят самолёты"), ["duralumin_ingot"]),
    "control_unit": ("steel", "control_unit", "task", ("Думає сама", "Думает сама"),
                     ("Зробіть блок керування для розумних машин", "Сделайте блок управления для умных машин"), ["control_unit"]),
    "precision_mechanism": ("control_unit", "precision_mechanism", "goal", ("Годинникова робота", "Часовая работа"),
                            ("Зберіть точний механізм", "Соберите точный механизм"), ["precision_mechanism"]),

    # Machines
    "first_machine": ("cogwheels", "press", "task", ("Машина замість рук", "Машина вместо рук"),
                      ("Зробіть першу машину: прес, пилу або змішувач", "Сделайте первую машину: пресс, пилу или смеситель"), ["press|saw|mixer"]),
    "crusher": ("first_machine", "crusher", "task", ("Одна руда, два злитки", "Одна руда, два слитка"),
                ("Зробіть дробарку, яка подвоює руду", "Сделайте дробилку, которая удваивает руду"), ["crusher"]),
    "crafter": ("first_machine", "mechanical_crafter", "goal", ("Рецепт на автоматі", "Рецепт на автомате"),
                ("Зробіть механічний складальник, який сам складає речі за зразком", "Сделайте механический сборщик, который сам собирает вещи по образцу"), ["mechanical_crafter"]),
    "assembly_line": ("crafter", "unfinished_mechanism", "goal", ("Крок за кроком", "Шаг за шагом"),
                      ("Запустіть складальну лінію: зробіть будь-який незавершений виріб", "Запустите сборочную линию: сделайте любое незаконченное изделие"),
                      ["unfinished_mechanism|unfinished_control_unit|unfinished_engine"]),
    "builder": ("crafter", "blueprint", "goal", ("Копіювати й вставити", "Копировать и вставить"),
                ("Зробіть креслення та будівельну машину", "Сделайте чертёж и строительную машину"), ["blueprint", "builder"]),

    # Transport
    "conveyor": ("first_machine", "conveyor", "task", ("Усе їде", "Всё едет"), ("Зробіть конвеєр", "Сделайте конвейер"), ["conveyor"]),
    "sorter": ("conveyor", "sorter", "task", ("Порядок на складі", "Порядок на складе"),
               ("Зробіть сортувальник", "Сделайте сортировщик"), ["sorter"]),
    "mechanical_arm": ("conveyor", "mechanical_arm", "goal", ("Третя рука", "Третья рука"),
                       ("Зробіть маніпулятор", "Сделайте манипулятор"), ["mechanical_arm"]),
    "first_order": ("sorter", "parcel", "goal", ("Доставка додому", "Доставка на дом"),
                    ("Замовте щось у терміналі складу", "Закажите что-нибудь в складском терминале"), []),
    "pump": ("conveyor", "mechanical_pump", "task", ("Тече як треба", "Течёт как надо"),
             ("Зробіть насос і труби", "Сделайте насос и трубы"), ["mechanical_pump", "fluid_pipe"]),
    "human_cannonball": ("conveyor", "catapult", "task", ("Людина-ядро", "Человек-ядро"),
                         ("Дайте катапульті підкинути себе", "Дайте катапульте подбросить себя"), []),

    # Movement
    "moving_parts": ("cogwheels", "rotary_bearing", "task", ("Стіни оживають", "Стены оживают"),
                     ("Зробіть поворотну опору або лінійний привід", "Сделайте поворотную опору или линейный привод"), ["rotary_bearing|linear_actuator"]),
    "lift": ("moving_parts", "winch", "task", ("Наступна зупинка — дах", "Следующая остановка — крыша"),
             ("Зробіть лебідку й панель виклику", "Сделайте лебёдку и панель вызова"), ["winch", "lift_caller"]),
    "road_trip": ("moving_parts", "drive_wheel", "goal", ("На власних колесах", "На своих колёсах"),
                  ("Їдьте збудованим авто швидше за 30 км/год протягом 20 секунд", "Едьте на построенном авто быстрее 30 км/ч в течение 20 секунд"), []),
    "train_arrives": ("road_trip", "rail_bogie", "goal", ("За розкладом", "По расписанию"),
                      ("Приїдьте на станцію поїздом, який веде автопілот", "Приедьте на станцию на поезде, который ведёт автопилот"), []),

    # Aviation
    "aircraft_engine": ("moving_parts", "piston_engine", "task", ("Готовність до зльоту", "Готовность к взлёту"),
                        ("Зробіть кабіну й авіадвигун", "Сделайте кабину и авиадвигатель"), ["cockpit", "piston_engine"]),
    "first_flight": ("aircraft_engine", "propeller", "goal", ("Від гвинта!", "От винта!"),
                     ("Протримайтеся в повітрі десять секунд", "Продержитесь в воздухе десять секунд"), []),
    "soft_landing": ("first_flight", "landing_gear", "challenge", ("М'яка посадка", "Мягкая посадка"),
                     ("Після довгого польоту сядьте й нічого не зламайте", "После долгого полёта сядьте и ничего не сломайте"), []),
    "helicopter": ("first_flight", "main_rotor", "goal", ("Угору без розбігу", "Вверх без разбега"),
                   ("Зробіть несний і хвостовий гвинти", "Сделайте несущий и рулевой винты"), ["main_rotor|large_main_rotor", "tail_rotor"]),
    "airship": ("first_flight", "envelope", "goal", ("Легший за повітря", "Легче воздуха"),
                ("Зробіть оболонку для дирижабля", "Сделайте оболочку для дирижабля"), ["envelope"]),
    "jet": ("first_flight", "turbine_engine", "challenge", ("Реактивна тяга", "Реактивная тяга"),
            ("Зробіть газотурбінний двигун", "Сделайте газотурбинный двигатель"), ["turbine_engine"]),
}

ADVANCEMENTS = {f"{name}.{part}": texts for name, (_, _, _, title, explanation, _) in GOALS.items() for part, texts in (("title", title), ("description", explanation))}
