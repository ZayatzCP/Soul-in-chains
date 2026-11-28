#!/usr/bin/env python3
"""1.46: silver - textures, models, block states, loot, recipes, tags, the ore in the caves, the Tanning Vat and Deadskin,
and the Cultist's vestments (silver) and the Shackled's gear (iron, chains and deadskin).
Run from the repository root: python3 tools/generate_silver.py"""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'arcane_artifacts')
D = os.path.join(ROOT, 'data', 'arcane_artifacts')
C = os.path.join(ROOT, 'data', 'c')
MC = os.path.join(ROOT, 'data', 'minecraft')
NS = 'arcane_artifacts'


def hexc(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


SILVER = {'o': hexc('#3E4450'), 'd': hexc('#7F8896'), 'm': hexc('#B7BFCB'), 'l': hexc('#E4E9F0'), 'w': hexc('#FFFFFF')}


def w(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write('\n')


def sprite(rows, pal, name, folder='item'):
    img = Image.new('RGBA', (16, 16))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in pal:
                img.putpixel((x, y), pal[ch])
    path = os.path.join(A, 'textures', folder, name + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def textures():
    sprite(['................', '................', '................', '................', '................',
            '......oooooo....', '....oolllllmo...', '...olllllmmmdo..', '..olmmmmmmmddo..', '..oddmmmmmddo...',
            '...oodddddoo....', '.....ooooo......', '................', '................', '................', '................'],
           SILVER, 'silver_ingot')
    sprite(['................', '................', '................', '................', '................', '................',
            '......ooo.......', '.....olllo......', '....olmmmdo.....', '....odmmddo.....', '.....oddoo......', '......oo........',
            '................', '................', '................', '................'], SILVER, 'silver_nugget')
    raw = dict(SILVER)
    raw.update({'s': hexc('#9C8F7A'), 't': hexc('#6E6352')})
    sprite(['................', '................', '................', '.....ooo........', '....omlmoo......', '...omllmmdo.....',
            '..olmsmmdmdo....', '..omsstmmmdo....', '..odmmtmsmddo...', '...odmmmsmdo....', '....oddmddo.....', '.....ooooo......',
            '................', '................', '................', '................'], raw, 'raw_silver')
    sprite(['................', '................', '................', '................', '.........l......', '......l.........',
            '.....lml..w.....', '....lmmmml......', '...lmmmmmmml....', '..lmmmdmmmmmd...', '..dmmmmmdmmdd...', '...ddddddddd....',
            '................', '................', '................', '................'], SILVER, 'silver_dust')
    blade = dict(SILVER)
    blade.update({'h': hexc('#5A3A22'), 'g': hexc('#2B2F38'), 'b': hexc('#C9A86A')})
    sprite(['.............oo.', '............olo.', '...........olmo.', '..........olmo..', '.........olmo...', '........olmo....',
            '.......olmo.....', '......olmo......', '..b..olmo.......', '...bolmo........', '....bmo.........', '...hbb..........',
            '..hh..b.........', '.hh.............', 'gh..............', '................'], blade, 'silver_sword')
    sprite(['................', '................', '................', '................', '.........oo.....', '........olo.....',
            '.......olmo.....', '......olmo......', '.....olmo.......', '..b.olmo........', '...bmo..........', '..hbb...........',
            '.hh..b..........', 'gh..............', '................', '................'], blade, 'silver_dagger')
    arrow = dict(SILVER)
    arrow.update({'s': hexc('#7A5A36'), 'f': hexc('#EDEDED'), 'r': hexc('#B53A2E')})
    sprite(['................', '................', '..........ll....', '..........lmo...', '.........smmo....', '........s.o......',
            '.......s........', '......s.........', '.....s..........', '..f.s...........', '..fs............', '.ffr............',
            '.f..............', '................', '................', '................'], arrow, 'silver_arrow')
    skin = {'o': hexc('#3B3324'), 'd': hexc('#5E5236'), 'm': hexc('#7C6D45'), 'l': hexc('#968650'), 'g': hexc('#5F7340')}
    sprite(['................', '................', '................', '...ooooooooo....', '..olllmllmlmo...', '..olmmlgmmllo...',
            '..olmdmmlmmlo...', '...omlmmglmlo...', '...omllmmdmo....', '..omlmdmlmmlo...', '..oldmmlmgmlo...', '..ommlmmdmmo....',
            '...ooommmooo....', '......ooo.......', '................', '................'], skin, 'deadskin')
    r = random.Random(46)
    # ores: a transparent overlay of silver flecks laid over stone / deepslate
    for name, spots in (('silver_ore_overlay', 7), ('deepslate_silver_ore_overlay', 6)):
        img = Image.new('RGBA', (16, 16))
        for _ in range(spots):
            x, y = r.randrange(1, 14), r.randrange(1, 14)
            for dx, dy, c in ((0, 0, 'l'), (1, 0, 'm'), (0, 1, 'm'), (1, 1, 'd'), (-1, 0, 'o'), (0, -1, 'o')):
                if 0 <= x + dx < 16 and 0 <= y + dy < 16:
                    img.putpixel((x + dx, y + dy), SILVER[c])
        img.save(os.path.join(A, 'textures', 'block', name + '.png'))
    for name, base in (('silver_block', '#C3CAD5'), ('raw_silver_block', '#A8A08E')):
        img = Image.new('RGBA', (16, 16))
        b = hexc(base)
        for y in range(16):
            for x in range(16):
                d = r.randint(-8, 8)
                edge = 22 if x in (0, 15) or y in (0, 15) else 0
                img.putpixel((x, y), tuple(max(0, min(255, b[i] + d - edge)) for i in range(3)) + (255,))
        img.save(os.path.join(A, 'textures', 'block', name + '.png'))
    # the Tanning Vat: dark staves bound with iron, a brine of rot and a clear water
    def tile(name, fn):
        img = Image.new('RGBA', (16, 16))
        for y in range(16):
            for x in range(16):
                img.putpixel((x, y), fn(x, y))
        img.save(os.path.join(A, 'textures', 'block', name + '.png'))

    wood = lambda x, y: (hexc('#4E3526') if x % 4 == 0 else hexc('#6B4A33')) if y not in (2, 3, 12, 13) else hexc('#5B5F66')
    tile('tanning_vat_side', wood)
    tile('tanning_vat_top', lambda x, y: hexc('#5B5F66') if x in (0, 1, 14, 15) or y in (0, 1, 14, 15) else (0, 0, 0, 0))
    tile('tanning_vat_bottom', lambda x, y: hexc('#3E2A1E'))
    tile('tanning_vat_inner', lambda x, y: hexc('#3A281C') if x % 4 else hexc('#2E2016'))
    tile('tanning_vat_water', lambda x, y: tuple(c + r.randint(-6, 6) for c in (52, 96, 150)) + (220,))
    tile('tanning_vat_brine', lambda x, y: tuple(c + r.randint(-8, 8) for c in (86, 98, 52)) + (235,))


def models():
    for name, base in (('silver_ore', 'minecraft:block/stone'), ('deepslate_silver_ore', 'minecraft:block/deepslate')):
        faces = lambda t: {d: {'texture': t, 'cullface': d} for d in ('north', 'south', 'east', 'west', 'up', 'down')}
        w(os.path.join(A, 'models', 'block', name + '.json'), {
            'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
            'textures': {'base': base, 'overlay': f'{NS}:block/{name}_overlay', 'particle': base},
            'elements': [{'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces('#base')},
                         {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': faces('#overlay')}]})
    for name in ('silver_block', 'raw_silver_block'):
        w(os.path.join(A, 'models', 'block', name + '.json'), {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/{name}'}})
    for name in ('silver_ore', 'deepslate_silver_ore', 'silver_block', 'raw_silver_block'):
        w(os.path.join(A, 'blockstates', name + '.json'), {'variants': {'': {'model': f'{NS}:block/{name}'}}})
        w(os.path.join(A, 'models', 'item', name + '.json'), {'parent': f'{NS}:block/{name}'})
    vat = {'side': f'{NS}:block/tanning_vat_side', 'top': f'{NS}:block/tanning_vat_top', 'bottom': f'{NS}:block/tanning_vat_bottom',
           'inside': f'{NS}:block/tanning_vat_inner', 'particle': f'{NS}:block/tanning_vat_side'}
    w(os.path.join(A, 'models', 'block', 'tanning_vat.json'), {'parent': 'minecraft:block/cauldron', 'render_type': 'minecraft:cutout', 'textures': vat})
    for liquid, tex in ((1, 'water'), (2, 'brine')):
        w(os.path.join(A, 'models', 'block', f'tanning_vat_{tex}.json'), {'parent': 'minecraft:block/template_cauldron_full', 'render_type': 'minecraft:translucent',
                                                                          'textures': dict(vat, content=f'{NS}:block/tanning_vat_{tex}')})
    w(os.path.join(A, 'blockstates', 'tanning_vat.json'), {'variants': {
        'liquid=0': {'model': f'{NS}:block/tanning_vat'}, 'liquid=1': {'model': f'{NS}:block/tanning_vat_water'},
        'liquid=2': {'model': f'{NS}:block/tanning_vat_brine'}}})
    w(os.path.join(A, 'models', 'item', 'tanning_vat.json'), {'parent': f'{NS}:block/tanning_vat'})
    for name in ('raw_silver', 'silver_ingot', 'silver_nugget', 'silver_dust', 'deadskin', 'silver_arrow'):
        w(os.path.join(A, 'models', 'item', name + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/{name}'}})
    for name in ('silver_sword', 'silver_dagger'):
        w(os.path.join(A, 'models', 'item', name + '.json'), {'parent': 'minecraft:item/handheld', 'textures': {'layer0': f'{NS}:item/{name}'}})


def loot():
    def ore(name, drop):
        w(os.path.join(D, 'loot_table', 'blocks', name + '.json'), {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [{
            'type': 'minecraft:alternatives', 'children': [
                {'type': 'minecraft:item', 'name': f'{NS}:{name}', 'conditions': [{'condition': 'minecraft:match_tool', 'predicate': {
                    'predicates': {'minecraft:enchantments': [{'enchantments': 'minecraft:silk_touch', 'levels': {'min': 1}}]}}}]},
                {'type': 'minecraft:item', 'name': drop, 'functions': [
                    {'function': 'minecraft:apply_bonus', 'enchantment': 'minecraft:fortune', 'formula': 'minecraft:ore_drops'},
                    {'function': 'minecraft:explosion_decay'}]}]}]}]})
    ore('silver_ore', f'{NS}:raw_silver')
    ore('deepslate_silver_ore', f'{NS}:raw_silver')
    for name in ('silver_block', 'raw_silver_block', 'tanning_vat'):
        w(os.path.join(D, 'loot_table', 'blocks', name + '.json'), {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0,
            'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}'}], 'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})


def shaped(name, pattern, key, out, count=1):
    w(os.path.join(D, 'recipe', name + '.json'), {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pattern,
                                                  'key': {k: ({'tag': v[1:]} if v.startswith('#') else {'item': v}) for k, v in key.items()},
                                                  'result': {'count': count, 'id': out}})


def shapeless(name, items, out, count=1):
    w(os.path.join(D, 'recipe', name + '.json'), {'type': 'minecraft:crafting_shapeless', 'category': 'misc',
                                                  'ingredients': [({'tag': v[1:]} if v.startswith('#') else {'item': v}) for v in items],
                                                  'result': {'count': count, 'id': out}})


def recipes():
    S, N, R = f'{NS}:silver_ingot', f'{NS}:silver_nugget', f'{NS}:raw_silver'
    for kind, t in (('smelting', 200), ('blasting', 100)):
        for src, tag in (('raw_silver', f'{NS}:raw_silver'), ('silver_ore', f'#c:ores/silver')):
            w(os.path.join(D, 'recipe', f'silver_ingot_from_{src}_{kind}.json'), {'type': f'minecraft:{kind}', 'category': 'misc',
                'ingredient': {'tag': tag[1:]} if tag.startswith('#') else {'item': tag}, 'result': {'count': 1, 'id': S}, 'experience': 0.7, 'cookingtime': t})
    shaped('silver_block', ['SSS', 'SSS', 'SSS'], {'S': S}, f'{NS}:silver_block')
    shapeless('silver_ingot_from_block', [f'{NS}:silver_block'], S, 9)
    shaped('raw_silver_block', ['RRR', 'RRR', 'RRR'], {'R': R}, f'{NS}:raw_silver_block')
    shapeless('raw_silver_from_block', [f'{NS}:raw_silver_block'], R, 9)
    shaped('silver_ingot_from_nuggets', ['NNN', 'NNN', 'NNN'], {'N': N}, S)
    shapeless('silver_nugget', [S], N, 9)
    shapeless('silver_dust', [S, 'minecraft:flint'], f'{NS}:silver_dust', 2)
    shaped('silver_sword', [' S ', ' S ', ' T '], {'S': S, 'T': 'minecraft:stick'}, f'{NS}:silver_sword')
    shaped('silver_dagger', ['S', 'T'], {'S': S, 'T': 'minecraft:stick'}, f'{NS}:silver_dagger')
    shaped('silver_arrow', ['N', 'T', 'F'], {'N': N, 'T': 'minecraft:stick', 'F': 'minecraft:feather'}, f'{NS}:silver_arrow', 4)
    shaped('tanning_vat', ['B B', 'PCP', 'PPP'], {'B': 'minecraft:bone', 'P': '#minecraft:planks', 'C': 'minecraft:cauldron'}, f'{NS}:tanning_vat')
    # the Cultist's vestments: silver
    shaped('cult_mask', ['SSS', 'SAS', ' B '], {'S': S, 'A': f'{NS}:amethyst_dust', 'B': 'minecraft:bone_block'}, f'{NS}:cult_mask')
    shaped('cult_robe', ['W W', 'NRN', 'WWW'], {'W': 'minecraft:black_wool', 'N': S, 'R': 'minecraft:red_dye'}, f'{NS}:cult_robe')
    shaped('offering_belt', ['SSS', 'LAL'], {'S': S, 'L': 'minecraft:leather', 'A': f'{NS}:amethyst_dust'}, f'{NS}:offering_belt')
    shaped('inscriber_gloves', ['S S', 'LCL'], {'S': S, 'L': 'minecraft:leather', 'C': f'{NS}:white_chalk'}, f'{NS}:inscriber_gloves')
    shaped('silent_sandals', ['W W', 'S S'], {'W': 'minecraft:black_wool', 'S': S}, f'{NS}:silent_sandals')
    # the Shackled's gear: iron, chains and deadskin
    K = f'{NS}:deadskin'
    shaped('shackle_gloves', ['C C', 'KIK'], {'C': 'minecraft:chain', 'K': K, 'I': 'minecraft:iron_ingot'}, f'{NS}:shackle_gloves')
    shaped('shroud', ['KPK', 'KSK', 'K K'], {'K': K, 'P': 'minecraft:phantom_membrane', 'S': 'minecraft:soul_soil'}, f'{NS}:shroud')
    shaped('shackled_boots', ['C C', 'K K', 'I I'], {'C': 'minecraft:chain', 'K': K, 'I': 'minecraft:iron_ingot'}, f'{NS}:shackled_boots')
    shaped('bone_crown', ['BGB', 'ICI'], {'B': 'minecraft:bone', 'G': 'ars_nouveau:source_gem', 'I': 'minecraft:iron_ingot', 'C': 'minecraft:chain'},
           f'{NS}:bone_crown')


def tags():
    def add(path, values):
        data = json.load(open(path)) if os.path.exists(path) else {'replace': False, 'values': []}
        for v in values:
            if v not in data['values']:
                data['values'].append(v)
        w(path, data)

    add(os.path.join(MC, 'tags', 'block', 'mineable', 'pickaxe.json'),
        [f'{NS}:{n}' for n in ('silver_ore', 'deepslate_silver_ore', 'silver_block', 'raw_silver_block', 'tanning_vat')])
    add(os.path.join(MC, 'tags', 'block', 'needs_iron_tool.json'), [f'{NS}:{n}' for n in ('silver_ore', 'deepslate_silver_ore', 'silver_block', 'raw_silver_block')])
    add(os.path.join(MC, 'tags', 'item', 'arrows.json'), [f'{NS}:silver_arrow'])
    add(os.path.join(MC, 'tags', 'item', 'swords.json'), [f'{NS}:silver_sword', f'{NS}:silver_dagger'])
    add(os.path.join(MC, 'tags', 'block', 'beacon_base_blocks.json'), [f'{NS}:silver_block'])
    add(os.path.join(MC, 'tags', 'item', 'beacon_payment_items.json'), [f'{NS}:silver_ingot'])
    for kind, values in (('block/ores/silver', ['silver_ore', 'deepslate_silver_ore']), ('item/ores/silver', ['silver_ore', 'deepslate_silver_ore']),
                         ('block/storage_blocks/silver', ['silver_block']), ('item/storage_blocks/silver', ['silver_block']),
                         ('block/storage_blocks/raw_silver', ['raw_silver_block']), ('item/storage_blocks/raw_silver', ['raw_silver_block']),
                         ('item/ingots/silver', ['silver_ingot']), ('item/nuggets/silver', ['silver_nugget']),
                         ('item/raw_materials/silver', ['raw_silver']), ('item/dusts/silver', ['silver_dust'])):
        add(os.path.join(C, 'tags', kind + '.json'), [f'{NS}:{v}' for v in values])
    add(os.path.join(D, 'tags', 'item', 'repels_unclean.json'), [f'{NS}:silver_ingot', f'{NS}:silver_block', '#c:ingots/silver'])
    add(os.path.join(D, 'tags', 'block', 'repels_unclean.json'), [f'{NS}:silver_block', '#c:storage_blocks/silver'])
    # Purification: the undead and the creatures from beyond
    add(os.path.join(D, 'tags', 'entity_type', 'silver_bane.json'), ['#minecraft:undead', 'minecraft:vex', 'minecraft:enderman', 'minecraft:endermite',
        'minecraft:shulker', 'minecraft:ghast', f'{NS}:restless', f'{NS}:soul_eater', f'{NS}:mourner', f'{NS}:chain_ghost', f'{NS}:jailer',
        f'{NS}:imprisoned_king', f'{NS}:echo', f'{NS}:watcher'])
    # Repulsion: those that will not stay near silver
    add(os.path.join(D, 'tags', 'entity_type', 'silver_repelled.json'), ['minecraft:zombie', 'minecraft:husk', 'minecraft:drowned',
        'minecraft:zombie_villager', 'minecraft:zombified_piglin', 'minecraft:vex', f'{NS}:restless', f'{NS}:soul_eater', f'{NS}:mourner',
        f'{NS}:chain_ghost', f'{NS}:echo'])


def world():
    w(os.path.join(D, 'worldgen', 'configured_feature', 'silver_ore.json'), {'type': 'minecraft:ore', 'config': {'size': 8, 'discard_chance_on_air_exposure': 0.1,
        'targets': [{'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:stone_ore_replaceables'}, 'state': {'Name': f'{NS}:silver_ore'}},
                    {'target': {'predicate_type': 'minecraft:tag_match', 'tag': 'minecraft:deepslate_ore_replaceables'}, 'state': {'Name': f'{NS}:deepslate_silver_ore'}}]}})
    w(os.path.join(D, 'worldgen', 'placed_feature', 'silver_ore.json'), {'feature': f'{NS}:silver_ore', 'placement': [
        {'type': 'minecraft:count', 'count': 6}, {'type': 'minecraft:in_square'},
        {'type': 'minecraft:height_range', 'height': {'type': 'minecraft:trapezoid', 'min_inclusive': {'absolute': -56}, 'max_inclusive': {'absolute': 40}}},
        {'type': 'minecraft:biome'}]})
    w(os.path.join(D, 'neoforge', 'biome_modifier', 'silver_ore.json'), {'type': 'neoforge:add_features', 'biomes': '#minecraft:is_overworld',
                                                                        'features': f'{NS}:silver_ore', 'step': 'underground_ores'})


if __name__ == '__main__':
    textures()
    models()
    loot()
    recipes()
    tags()
    world()
