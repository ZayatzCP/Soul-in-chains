#!/usr/bin/env python3
"""1.51: the mod's advancements - 104 of them in eight tabs, with their Russian and English texts.
Most criteria are the mod's own trigger arcane_artifacts:event (the code fires it with an event key, see
advancement/Achievements); the rest are vanilla triggers.
Run from the repository root: python3 tools/generate_advancements.py"""
import json
import os
import shutil

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
ADV = os.path.join(ROOT, 'data', 'arcane_artifacts', 'advancement')
LANG = os.path.join(ROOT, 'assets', 'arcane_artifacts', 'lang')
NS = 'arcane_artifacts'


def ev(event, min=None, detail=None):
    c = {'event': event}
    if min is not None:
        c['min'] = min
    if detail is not None:
        c['detail'] = detail
    return {'trigger': NS + ':event', 'conditions': c}


def glyph(event, name, min=None):
    return ev(event, min, NS + ':glyph_' + name)


def inv(*items, components=None):
    pred = {'items': [i if ':' in i else NS + ':' + i for i in items]} if items else {}
    if components:
        pred['components'] = components
    return {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [pred]}}


def kill(entity):
    return {'trigger': 'minecraft:player_killed_entity', 'conditions': {'entity': {'type': NS + ':' + entity}}}


def hurt(entity):
    return {'trigger': 'minecraft:player_hurt_entity', 'conditions': {'entity': {'type': NS + ':' + entity}}}


def tame(entity):
    return {'trigger': 'minecraft:tame_animal', 'conditions': {'entity': {'type': NS + ':' + entity}}}


def ride(entity):
    return {'trigger': 'minecraft:started_riding', 'conditions': {'player': {'vehicle': {'type': NS + ':' + entity}}}}


def dim(**kw):
    return {'trigger': 'minecraft:changed_dimension', 'conditions': {k: NS + ':astral' for k in kw}}


def biome(name):
    return {'trigger': 'minecraft:location', 'conditions': {'player': {'location': {'biomes': NS + ':' + name}}}}


def structure(name):
    return {'trigger': 'minecraft:location', 'conditions': {'player': {'location': {'structures': name if ':' in name else NS + ':' + name}}}}


def one(c):
    return {'done': c}, [['done']]


def any_of(**cs):
    return dict(cs), [list(cs)]


def all_of(**cs):
    return dict(cs), [[k] for k in cs]


# tab -> (background texture, rows)
# row: (id, icon, frame, hidden, parent, ru title, ru description, en title, en description, criteria)
TABS = {}

TABS['notebook'] = ('minecraft:textures/block/bookshelf.png', [
    ('root', 'writable_book', 't', False, None, 'Почерк неразборчив', 'Возьми Тайный блокнот исследователя',
     'Illegible Handwriting', "Get the Researcher's Secret Notebook", one(inv('researcher_notebook'))),
    ('experiment', 'cartography_table', 't', False, 'root', 'Эксперимент удался', 'Заверши любое исследование на Столе изучения',
     'Experiment Successful', 'Complete any research at the Research Table', one(ev('research_completed', 1))),
    ('graduate', 'bookshelf', 'g', False, 'experiment', 'Аспирант', 'Заверши 10 разных исследований',
     'Graduate Student', 'Complete 10 different researches', one(ev('research_completed', 10))),
    ('all_written', 'enchanted_book', 'c', False, 'graduate', 'Всё записано', 'Заверши все исследования',
     "It's All Written Down", 'Complete every research', one(ev('research_all'))),
    ('rose_gold', 'copper_ingot', 't', False, 'root', 'Розовое — значит тайное', 'Добудь слиток розового золота',
     'Pink Means Secret', 'Get a Rose Gold Ingot', one(inv('rose_gold_ingot'))),
    ('missile', 'fire_charge', 't', False, 'experiment', 'Оно само летит', 'Порази существо Магической ракетой',
     'It Flies by Itself', 'Hit a creature with an Arcane Missile', one(glyph('glyph_hit', 'arcane_missile'))),
    ('cancelled', 'shield', 'g', False, 'missile', 'Отменяется', 'Сбей заклинание или эффект глифом «Отмена»',
     'Cancelled', 'Undo a spell or an effect with the Counterspell glyph', one(ev('counterspell_success'))),
    ('anvil', 'anvil', 't', False, 'missile', 'Сто двадцать килограммов справедливости', 'Убей существо Падением наковальни',
     'A Hundred and Twenty Kilos of Justice', 'Kill a creature with Anvil Drop', one(glyph('glyph_kill', 'anvil_drop'))),
    ('event_horizon', 'ender_eye', 'g', False, 'missile', 'Горизонт событий', 'Держи чёрной дырой 5 существ разом',
     'Event Horizon', 'Hold 5 creatures in a Black Hole at once', one(ev('black_hole_pull', 5))),
    ('meteor', 'magma_cream', 'g', False, 'event_horizon', 'Дождь из неба', 'Скастуй Метеоритный дождь',
     'Rain from the Sky', 'Cast Meteor Shower', one(glyph('glyph_cast', 'meteor_shower'))),
    ('not_me', 'totem_of_undying', 'c', True, 'missile', 'Не я, а он', 'Паразитизм перенаправил смертельный для тебя удар',
     'Not Me, Him', 'Parasitism passed on a blow that would have killed you', one(ev('parasitism_saved'))),
    ('hat', 'leather_helmet', 't', False, 'rose_gold', 'Шляпа знает лучше', 'Шляпа Таинства сработала Эхом',
     'The Hat Knows Best', 'The Mystery Hat echoed a spell for free', one(ev('mystery_hat_echo'))),
    ('full_focus', 'golden_boots', 'g', False, 'hat', 'Полный фокус', 'Надень весь комплект «Фокусировка»',
     'Full Focus', 'Wear the whole Focusing set', one(ev('set_complete', detail='focusing'))),
    ('not_a_drop', 'experience_bottle', 'c', False, 'full_focus', 'Ни капли маны', 'Переживи полный боевой раж Венка манипуляции',
     'Not a Drop of Mana', "Live through the Wreath of Manipulation's whole battle rush", one(ev('wreath_rush_survived'))),
    ('return_to_sender', 'spyglass', 't', False, 'rose_gold', 'Обратно отправителю', 'Мантия отражения вернула снаряд прямо в стрелка',
     'Return to Sender', 'The Mantle of Reflection sent a projectile back into its shooter', one(ev('reflect_hit_owner'))),
    ('four_suits', 'bell', 'g', True, 'rose_gold', 'Четыре масти', 'Собери рядом четырёх игроков с четырьмя оберегами Братства',
     'Four Suits', 'Stand with four players wearing the four Brotherhood charms', one(ev('brotherhood_assembled'))),
])

TABS['living_earth'] = ('minecraft:textures/block/moss_block.png', [
    ('root', 'oak_sapling', 't', False, None, 'Слушай, как растёт трава', 'Добудь любой посох друида',
     'Listen to the Grass Grow', "Get any druid's staff",
     one(inv('druid_staff_roots', 'druid_staff_grove', 'druid_staff_hive', 'druid_staff_sap', 'druid_staff_thorns', 'druid_staff_grand'))),
    ('hold_still', 'vine', 't', False, 'root', 'Не шевелись', 'Опутай существо глифом «Оплетение»',
     'Hold Still', 'Bind a creature with Entangle', one(glyph('glyph_hit', 'entangle'))),
    ('buzzing', 'bee_nest', 't', False, 'root', 'Жужжащий аргумент', 'Ужаль врага Роем пчёл',
     'A Buzzing Argument', 'Sting a foe with Bee Swarm', one(glyph('glyph_hit', 'bee_swarm'))),
    ('five_in_one', 'torchflower', 'g', False, 'hold_still', 'Пять в одном', 'Добудь Посох Пяти Кругов',
     'Five in One', 'Get the Staff of the Five Circles', one(inv('druid_staff_grand'))),
    ('roots_remember', 'mangrove_roots', 'c', True, 'five_in_one', 'Корни помнят', 'Уйди в корни от смертельного удара',
     'The Roots Remember', 'Escape a deadly blow into the roots', one(ev('roots_saved'))),
    ('tea_tail', 'brewing_stand', 't', False, 'root', 'Хвост от чая', 'Добудь зелье с тремя эффектами и больше',
     'The Tail of the Tea', 'Get a potion with three effects or more', one(ev('distiller_brew', 3))),
    ('pocket_earth', 'coarse_dirt', 't', False, 'root', 'Земля в кармане', 'Набери блок в Каменный запас',
     'Earth in the Pocket', 'Take a block into the Stone Hoard', one(ev('hoard_add'))),
    ('full_hoard', 'cobblestone', 'g', False, 'pocket_earth', 'Полный короб', 'Заполни Каменный запас до конца',
     'A Full Hoard', 'Fill the Stone Hoard to the top', one(ev('hoard_full'))),
    ('sit_here', 'iron_bars', 't', False, 'pocket_earth', 'Сиди здесь', 'Запри существо в Каменную клетку',
     'Sit Here', 'Lock a creature in a Stone Cage', one(glyph('glyph_hit', 'stone_cage'))),
    ('kebab', 'pointed_dripstone', 'g', False, 'sit_here', 'Шашлык', 'Нанижи на Каменные копья 3 существ разом',
     'Kebab', 'Skewer 3 creatures with one cast of Stone Lances', one(ev('stone_lances_hit', 3))),
    ('stone_shield', 'shield', 'g', False, 'sit_here', 'Камень не уворачивается', 'Прими Каменным щитом 10 ударов',
     "Stone Doesn't Dodge", 'Take 10 blows on one Stone Shield', one(ev('stone_shield_absorb', 10))),
    ('thousand', 'dispenser', 't', False, 'pocket_earth', 'Тысяча и один', 'Задень одним залпом Тысячи камней 5 существ',
     'A Thousand and One', 'Hit 5 creatures with one Myriad Volley', one(ev('myriad_volley_hit', 5))),
    ('flying', 'feather', 'g', False, 'thousand', 'Летать — это падать красиво', 'Пролети 500 блоков на Каменных крыльях',
     'Flying Is Falling Beautifully', 'Fly 500 blocks on Stone Wings', one(ev('stone_wings_distance', 500))),
    ('charged_dash', 'firework_rocket', 't', False, 'flying', 'Рывок с подзарядом', 'Сделай рывок на крыльях с полным зарядом',
     'A Charged Dash', 'Dash on the wings at full charge', one(ev('wing_dash_full'))),
    ('falling_star', 'heavy_core', 'c', False, 'thousand', 'Падающая звезда', 'Убей Катаклизмом существо больше чем со 100 здоровья',
     'Falling Star', 'Kill a creature with over 100 health with Cataclysm', one(glyph('glyph_kill', 'cataclysm', 101))),
    ('dominion', 'lodestone', 'g', True, 'falling_star', 'Власть над камнем', 'Метни Тысячу камней под Властью над камнем',
     'Dominion over Stone', 'Cast Myriad Volley under Stone Dominion', one(ev('dominion_volley'))),
])

TABS['chains'] = ('minecraft:textures/block/polished_blackstone_bricks.png', [
    ('root', 'soul_torch', 't', False, None, 'Огонёк на привязи', 'Поймай душу существа',
     'A Wisp on a Leash', "Catch a creature's soul", one(ev('soul_caught'))),
    ('lantern', 'soul_lantern', 't', False, 'root', 'Свет в фонаре', 'Помести душу в Фонарь душ',
     'Light in the Lantern', 'Put a soul in the Soul Lantern', one(ev('soul_stored'))),
    ('collector', 'chest', 'g', False, 'lantern', 'Коллекционер', 'Поймай души всех восьми типов',
     'Collector', 'Catch souls of all eight kinds', one(ev('soul_types', 8))),
    ('great_soul', 'nether_star', 'g', False, 'lantern', 'Великая душа', 'Поймай душу силы 3',
     'A Great Soul', 'Catch a soul of strength 3', one(ev('soul_caught', 3))),
    ('overseer', 'bell', 'g', False, 'lantern', 'Надзиратель', 'Получи ранг Надзирателя',
     'Overseer', 'Reach the rank of Overseer', one(ev('rank', 2))),
    ('come_here', 'lead', 't', False, 'root', 'Иди сюда', 'Притяни цепью существо издалека (больше 12 блоков)',
     'Come Here', 'Pull a creature from over 12 blocks away with a chain', one(ev('chain_pull', 13))),
    ('stop', 'piston', 'g', True, 'come_here', 'Стой, кому говорят', 'Скуй контрапцию Create',
     'Stop, I Said', 'Shackle a Create contraption', one(ev('contraption_shackled'))),
    ('anchor', 'chain', 'c', True, 'stop', 'Бросить якорь', 'Удержи корабль Aeronautics оковами 5 секунд',
     'Drop Anchor', 'Hold an Aeronautics ship in shackles for 5 seconds', one(ev('ship_held', 100))),
    ('first_dead', 'bone', 't', False, 'overseer', 'Мой первый мертвец', 'Подними слугу',
     'My First Dead Man', 'Raise a servant', one(ev('servant_raised'))),
    ('full_staff', 'skeleton_skull', 'g', False, 'first_dead', 'Полный штат', 'Держи слуг пяти разных видов',
     'A Full Staff', 'Keep servants of five different kinds', one(ev('servants_kinds', 5))),
    ('eternal', 'wither_skeleton_skull', 'g', False, 'first_dead', 'Вечная служба', 'Сделай слугу вечным',
     'Eternal Service', 'Make a servant eternal', one(ev('servant_eternal'))),
    ('shovel', 'iron_shovel', 't', False, 'root', 'Лопата и совесть', 'Раскопай могилу',
     'A Shovel and a Conscience', 'Dig up a grave', one(ev('grave_dug'))),
    ('keymaster', 'trial_key', 'c', False, 'overseer', 'Ключник', 'Убей Тюремщика и стань Владыкой цепей',
     'Keymaster', 'Slay the Jailer and become a Chainlord', all_of(jailer=kill('jailer'), rank=ev('rank', 3))),
    ('throne', 'polished_blackstone_bricks', 'g', False, 'keymaster', 'Цепи на троне', 'Призови Заточённого Короля',
     'Chains on the Throne', 'Summon the Imprisoned King', one(ev('king_summoned'))),
    ('crown', 'golden_helmet', 'c', False, 'throne', 'Корону снимите', 'Убей Заточённого Короля',
     'Remove the Crown', 'Slay the Imprisoned King', one(kill('imprisoned_king'))),
    ('sun_burns', 'spider_eye', 'g', True, 'overseer', 'Ещё немного — и солнце жжётся', 'Набери 50 Порчи',
     'A Little More and the Sun Burns', 'Reach 50 Corruption', one(ev('corruption', 50))),
    ('no_way_back', 'dragon_head', 'c', True, 'sun_burns', 'Пути назад нет', 'Стань Личем',
     'No Way Back', 'Become a Lich', one(ev('became_lich'))),
])

TABS['cult'] = ('minecraft:textures/block/deepslate.png', [
    ('root', 'calcite', 't', False, None, 'Не наступай на линии', 'Проведи мелом черту',
     "Don't Step on the Lines", 'Draw a line in chalk', one(ev('chalk_drawn'))),
    ('sigil', 'glass', 't', False, 'root', 'Узнал себя в зеркале', 'Площадка узнала сигил, начерченный повёрнутым или отражённым',
     'Saw Myself in the Mirror', 'The site knew a sigil you drew turned or mirrored', one(ev('sigil_recognized'))),
    ('circle_closed', 'candle', 'g', False, 'root', 'Круг замкнулся', 'Начни обряд у Сердца круга',
     'The Circle Is Closed', 'Begin a rite at the Heart of the Circle', one(ev('rite_started'))),
    ('places', 'firework_star', 'g', False, 'circle_closed', 'Все по местам', 'Заверши обряд вчетвером и больше',
     'Everyone in Place', 'Complete a rite with four or more taking part', one(ev('rite_full_circle'))),
    ('no_line_missed', 'book', 't', False, 'circle_closed', 'Ни строки мимо', 'Прочти обряд Чтецом без единого промаха',
     'Not a Line Missed', 'Read a rite as the Reader without a single miss', one(ev('rite_reader_clean'))),
    ('candle_kept', 'lantern', 't', False, 'circle_closed', 'Свеча не погасла', 'Заверши обряд, не дав погаснуть ни одной свече',
     'The Candle Stayed Lit', 'Complete a rite with no candle going out', one(ev('rite_candles_kept'))),
    ('perfection', 'amethyst_shard', 'c', False, 'places', 'Совершенство', 'Заверши обряд на ступени «Совершенный»',
     'Perfection', 'Complete a Perfect rite', one(ev('rite_tier', detail='PERFECT'))),
    ('too_late', 'clock', 't', True, 'circle_closed', 'Опоздали', 'Призванные пришли враждебными: обряд не закрыли вовремя',
     'Too Late', 'The summoned came hostile: the rite was not closed in time', one(ev('rite_late'))),
    ('specimen', 'saddle', 'g', False, 'circle_closed', 'Ценный экземпляр', 'Поймай в Ритуальную клетку существо вместе с наездником',
     'A Valuable Specimen', 'Catch a creature with its rider in a Rite Cage', one(ev('cage_caught_rider'))),
    ('iron_for_iron', 'carved_pumpkin', 't', False, 'circle_closed', 'Железом за железо', 'Проведи обряд «Призыв Стража»',
     'Iron for Iron', 'Perform the Summoning of the Guardian', one(ev('rite_completed', detail='summon_guardian'))),
    ('something_wrong', 'soul_sand', 't', True, 'iron_for_iron', 'Что-то тут не так', 'После обряда осквернилась земля',
     'Something Is Wrong Here', 'The ground was defiled after a rite', one(ev('corruption_spread'))),
    ('cleaning', 'golden_carrot', 'g', False, 'something_wrong', 'Генеральная уборка', 'Проведи обряд «Очищение»',
     'Spring Cleaning', 'Perform the Cleansing', one(ev('rite_completed', detail='cleanse'))),
    ('alchemy', 'gold_ingot', 'g', False, 'circle_closed', 'Алхимия на коленке', 'Проведи обряд «Трансмутация металла»',
     'Kitchen Alchemy', 'Perform the Transmutation of Metal', one(ev('rite_completed', detail='transmute_metal'))),
    ('own_blood', 'red_dye', 't', True, 'circle_closed', 'Своя кровь', 'Заверши обряд с сигилом Крови в поле',
     'Own Blood', 'Complete a rite with the Blood sigil in the field', one(ev('rite_blood'))),
    ('vestments', 'black_banner', 'g', False, 'circle_closed', 'Облачение', 'Надень всё Облачение сектанта',
     'Vestments', "Wear all of the Cultist's vestments", one(ev('set_complete', detail='cultist'))),
    ('above_sky', 'ender_eye', 'c', False, 'perfection', 'Выше неба', 'Проведи обряд «Вознесение»',
     'Above the Sky', 'Perform the Ascension', one(ev('rite_completed', detail='ascend'))),
])

TABS['poor_magic'] = ('minecraft:textures/block/spruce_planks.png', [
    ('root', 'flint_and_steel', 't', False, None, 'Диплом не спрашивают', 'Выстрели из револьвера или обреза',
     'No Diploma Required', 'Fire a revolver or a sawn-off', one(ev('gun_fired'))),
    ('caliber', 'spectral_arrow', 't', False, 'root', 'Заклинание калибра .45', 'Попади в существо магическим патроном',
     'A .45 Calibre Spell', 'Hit a creature with a magic round', one(ev('gun_fired_magic'))),
    ('workshop', 'smithing_table', 't', False, 'root', 'Мастерская Фаррадея', 'Забери с оружейного верстака ствол с деталями',
     "Farraday's Workshop", "Take a gun fitted with parts off Farraday's bench", one(ev('gun_assembled'))),
    ('two_hands', 'crossbow', 'g', False, 'workshop', 'Две руки — два аргумента', 'Выстрели с двух рук',
     'Two Hands, Two Arguments', 'Fire two guns at once', one(ev('gun_dual_fire'))),
    ('free_shot', 'gunpowder', 'g', False, 'two_hands', 'Патрон не кончился', 'Выстрели, не потратив патрон, в комплекте «Бедная магия»',
     'The Round Is Still There', 'Fire without spending a round in the Poor Magic set', one(ev('free_shot'))),
    ('tech_magic', 'observer', 'c', True, 'free_shot', 'Техника и магия', 'Попади пулей в игрока на корабле Aeronautics',
     'Tech and Magic', 'Shoot a player standing on an Aeronautics ship', one(ev('gun_hit_on_ship'))),
])

TABS['catto'] = ('minecraft:textures/block/orange_wool.png', [
    ('root', 'cod', 't', False, None, 'Кис-кис', 'Привяжи к себе Котто',
     'Here, Kitty', 'Bond with a Catto', one(ev('catto_bonded'))),
    ('talked', 'name_tag', 't', False, 'root', 'Мы поговорили', 'Дай Котто имя',
     'We Had a Talk', 'Give your Catto a name', one(ev('catto_named'))),
    ('sombrero', 'leather_helmet', 'g', False, 'talked', 'Кот в сомбреро', 'Одень Котто: и голову, и тело',
     'Cat in a Sombrero', 'Dress your Catto, head and body', one(ev('catto_dressed'))),
    ('working_cat', 'fishing_rod', 'g', False, 'talked', 'Рабочий кот', 'Котто выполнил 50 заданий',
     'A Working Cat', 'Your Catto did 50 tasks', one(ev('catto_task_done', 50))),
    ('dream_guard', 'iron_sword', 'c', False, 'working_cat', 'Страж моих снов', 'Котто убил врага, пока у тебя меньше трети здоровья',
     'Guardian of My Dreams', 'Your Catto slew a foe while you were below a third of your health', one(ev('catto_rescue'))),
    ('cattoville', 'bell', 't', False, 'root', 'Котовиль', 'Найди в деревне ларёк Котто',
     'Cattoville', 'Find a Catto stall in a village', one(ev('catto_village_seen'))),
])

TABS['abyss'] = (NS + ':textures/block/astral_snow.png', [
    ('root', 'snow_block', 'g', True, None, 'Целостное мгновение', 'Попади в Белую Бездну',
     'A Whole Moment', 'Enter the White Abyss', one(dim(to=1))),
    ('silence', 'map', 't', False, 'root', 'Тишина', 'Пробудь в Бездне 10 минут подряд',
     'Silence', 'Stay in the Abyss for 10 minutes straight', one(ev('astral_time', 12000))),
    ('was_here', 'written_book', 't', True, 'root', 'Я был здесь', 'Подбери забытую вещь из снега Бездны',
     'I Was Here', 'Pick up a forgotten thing from the snow of the Abyss', one(ev('forgotten_item'))),
    ('dont_look', 'carved_pumpkin', 't', True, 'root', 'Не смотри', 'Наблюдатель исчез от твоего взгляда',
     "Don't Look", 'A Watcher vanished under your gaze', one(ev('watcher_gazed'))),
    ('monolith', 'ladder', 'g', False, 'root', 'До самого неба', 'Встань на вершину монолита Бездны',
     'Up to the Sky', 'Stand on top of an Abyss monolith', one(ev('monolith_top'))),
    ('one_of_a_kind', 'barrel', 'g', True, 'silence', 'Он один такой', 'Увидь Сборщика',
     'One of a Kind', 'Lay eyes on the Drifter', one(ev('drifter_seen'))),
    ('he_started', 'wooden_sword', 't', False, 'one_of_a_kind', 'Он первый начал', 'Ударь Сборщика',
     'He Started It', 'Hit the Drifter', one(hurt('drifter'))),
    ('bag', 'decorated_pot', 'g', False, 'he_started', 'Что у тебя в мешке?', 'Сборщик применил против тебя три разных фокуса',
     "What's in the Bag?", 'The Drifter used three different tricks on you', one(ev('drifter_trick', 3))),
    ('own_fault', 'gravel', 't', True, 'he_started', 'Сам виноват', 'Получи блоком, который Сборщик подобрал за тобой',
     'Your Own Fault', 'Get hit by a block the Drifter picked up after you', one(ev('drifter_own_block'))),
    ('junk_dealer', 'shulker_box', 'c', False, 'bag', 'Барахольщик', 'Убей Сборщика',
     'Junk Dealer', 'Slay the Drifter', one(kill('drifter'))),
    ('return_ticket', 'ender_pearl', 't', False, 'root', 'Обратный билет', 'Вернись из Белой Бездны',
     'A Return Ticket', 'Come back from the White Abyss', one(dim(**{'from': 1}))),
])

TABS['world'] = ('minecraft:textures/block/mossy_cobblestone.png', [
    ('root', 'compass', 't', False, None, 'Не всё магия', 'Найди грибные пещеры, склеп, Темницу душ или деревню мицелиноидов',
     'Not Everything Is Magic', 'Find the mushroom caves, a crypt, a soul dungeon or a mycelinoid village',
     any_of(caves=biome('mushroom_caves'), crypt=structure('crypt'), dungeon=structure('soul_dungeon'), village=structure('mycelinoid_village'))),
    ('diplomacy', 'red_mushroom', 't', False, 'root', 'Грибная дипломатия', 'Зайди в деревню мицелиноидов',
     'Mushroom Diplomacy', 'Walk into a mycelinoid village', one(structure('mycelinoid_village'))),
    ('spore_exchange', 'emerald', 't', False, 'diplomacy', 'Обмен спорами', 'Поторгуйся с грибушкой',
     'A Spore Exchange', 'Barter with a Gribushka', one(ev('gribushka_barter'))),
    ('pip_yes', 'red_mushroom_block', 't', True, 'diplomacy', 'Пип, это было «да»', 'Пройди рядом с Мухоморидом, и он тебя не тронет',
     'Pip, That Was a Yes', 'Walk past an Amanitoid without it attacking you', one(ev('amanitoid_passed'))),
    ('elbow', 'milk_bucket', 't', False, 'diplomacy', 'Чихай в локоть', 'Переживи споровую инфекцию',
     'Sneeze into Your Elbow', 'Live through a spore infection', one(ev('spore_infection_survived'))),
    ('firefly', 'glow_berries', 't', False, 'root', 'Светлячок на поводке', 'Приручи Огонёк чащи',
     'A Firefly on a Leash', 'Tame a Thicket Light', one(tame('thicket_light'))),
    ('set_free', 'iron_bars', 'g', False, 'firefly', 'На волю', 'Разбей клетку с огоньком',
     'Set Free', 'Break a cage with a light in it', one(ev('light_freed'))),
    ('rainbow', 'glass_bottle', 'c', False, 'set_free', 'Радуга в банках', 'Собери банки с огоньками всех пяти цветов',
     'A Rainbow in Jars', 'Collect jarred lights of all five colours', one(ev('light_jars', 5))),
    ('glitters', 'iron_pickaxe', 't', False, 'root', 'Всё, что блестит', 'Добудь необработанное серебро',
     'All That Glitters', 'Get raw silver', one(inv('raw_silver'))),
    ('silvered', 'anvil', 't', False, 'glitters', 'Посеребрено', 'Посеребри оружие на наковальне',
     'Silvered', 'Silver a weapon at an anvil', one(inv(components={NS + ':silvered': True}))),
    ('offended', 'rotten_flesh', 't', False, 'glitters', 'Пахнет обидой', 'Добудь мертвячью кожу',
     'Smells of Offence', 'Get deadskin', one(inv('deadskin'))),
    ('no_stake', 'stick', 'g', False, 'silvered', 'Осиновый кол не понадобился', 'Убей Упыря серебром, не дав ему рассыпаться мышами',
     'No Stake Needed', 'Kill a Vampire with silver before it turns to bats', one(ev('vampire_silver_kill'))),
    ('wound', 'bone', 'g', False, 'silvered', 'Рана не затянется', 'Убей Оборотня в полнолуние',
     "The Wound Won't Close", 'Kill a Werewolf on a full moon night', one(ev('werewolf_full_moon_kill'))),
    ('dinner', 'beef', 't', True, 'silvered', 'Кушать подано', 'Отвлеки Гуля падалью, которую ты выбросил',
     'Dinner Is Served', 'Distract a Ghoul with carrion you threw', one(ev('ghoul_distracted'))),
    ('hunter', 'zombie_head', 'c', False, 'no_stake', 'Охотник на нечисть', 'Убей серебром Упыря, Оборотня и Гуля',
     'Hunter of the Unclean', 'Kill a Vampire, a Werewolf and a Ghoul with silver',
     all_of(vampire=ev('silver_kill', detail=NS + ':vampire'), werewolf=ev('silver_kill', detail=NS + ':werewolf'),
            ghoul=ev('silver_kill', detail=NS + ':ghoul'))),
    ('saddles', 'saddle', 'g', False, 'root', 'Всем по седлу', 'Прокатись на метле, моховом лосе и железном коне',
     'A Saddle for Everyone', 'Ride a broom, a moss elk and an iron horse',
     all_of(broom=ride('flying_broom'), elk=ride('moss_elk'), horse=ride('iron_horse'))),
])

FRAMES = {'t': 'task', 'g': 'goal', 'c': 'challenge'}
REWARDS = {('notebook', 'all_written'): 500, ('abyss', 'junk_dealer'): 500, ('chains', 'crown'): 500}


def write(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write('\n')


def main():
    if os.path.isdir(ADV):
        shutil.rmtree(ADV)
    langs = {'ru_ru': {}, 'en_us': {}}
    total = 0
    for tab, (background, rows) in TABS.items():
        ids = {r[0] for r in rows}
        for (aid, icon, frame, hidden, parent, ru_t, ru_d, en_t, en_d, (criteria, req)) in rows:
            key = 'advancements.%s.%s.%s' % (NS, tab, aid)
            display = {
                'icon': {'id': 'minecraft:' + icon},
                'title': {'translate': key + '.title'},
                'description': {'translate': key + '.description'},
                'frame': FRAMES[frame],
                'show_toast': True,
                'announce_to_chat': True,
                'hidden': hidden,
            }
            data = {}
            if parent is None:
                display['background'] = background
            else:
                assert parent in ids, (tab, aid, parent)
                data['parent'] = '%s:%s/%s' % (NS, tab, parent)
            data['display'] = display
            data['criteria'] = criteria
            data['requirements'] = req
            if frame == 'c':
                data['rewards'] = {'experience': REWARDS.get((tab, aid), 250)}
            write(os.path.join(ADV, tab, aid + '.json'), data)
            langs['ru_ru'][key + '.title'] = ru_t
            langs['ru_ru'][key + '.description'] = ru_d
            langs['en_us'][key + '.title'] = en_t
            langs['en_us'][key + '.description'] = en_d
            total += 1
    for lang, entries in langs.items():
        path = os.path.join(LANG, lang + '.json')
        with open(path) as f:
            data = json.load(f)
        data = {k: v for k, v in data.items() if not k.startswith('advancements.%s.' % NS)}
        data.update(entries)
        write(path, data)
    print('advancements:', total)


if __name__ == '__main__':
    main()
