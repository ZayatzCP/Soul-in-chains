#!/usr/bin/env python3
"""1.47: the unclean - Vampire, Werewolf, Ghoul. Skins (64x64 humanoid layout) and glowing eyes, spawn eggs, loot, tags,
spawns. Run from the repository root: python3 tools/generate_unclean.py"""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources')
A = os.path.join(ROOT, 'assets', 'arcane_artifacts')
D = os.path.join(ROOT, 'data', 'arcane_artifacts')
NS = 'arcane_artifacts'


def hexc(h, a=255):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (a,)


def w(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write('\n')


def jitter(c, r, n):
    return tuple(max(0, min(255, c[i] + r.randint(-n, n))) for i in range(3)) + (c[3],)


class Skin:
    """Paints the vanilla 64x64 humanoid layout: head (0,0), hat (32,0), body (16,16), right arm (40,16), right leg (0,16)
    (the left limbs mirror the right ones)."""

    def __init__(self, seed):
        self.img = Image.new('RGBA', (64, 64))
        self.r = random.Random(seed)

    def rect(self, x0, y0, x1, y1, color, noise=10):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.img.putpixel((x, y), jitter(color, self.r, noise) if noise else color)

    def px(self, x, y, color):
        self.img.putpixel((x, y), color)

    def box(self, u, v, wd, h, dp, color, noise=10):
        """Fills every face of a box laid out at (u, v) with width wd, height h, depth dp."""
        self.rect(u + dp, v, u + dp + wd * 2, v + dp, color, noise)
        self.rect(u, v + dp, u + dp * 2 + wd * 2, v + dp + h, color, noise)

    def front(self, u, v, wd, dp):
        """The top-left of the front face of a box."""
        return u + dp, v + dp

    def save(self, name):
        path = os.path.join(A, 'textures', 'entity', name + '.png')
        os.makedirs(os.path.dirname(path), exist_ok=True)
        self.img.save(path)


def eyes(name, spots, color):
    img = Image.new('RGBA', (64, 64))
    for x, y in spots:
        img.putpixel((x, y), color)
    path = os.path.join(A, 'textures', 'entity', name + '_eyes.png')
    img.save(path)


def vampire():
    s = Skin(471)
    skin, cloak, red, hair = hexc('#D9D4CF'), hexc('#1A1418'), hexc('#7A1220'), hexc('#121014')
    s.box(0, 0, 8, 8, 8, skin, 6)
    s.rect(8, 0, 16, 8, hair, 4)                  # the top of the head
    for x in range(0, 32):                         # slicked hair round the sides and back
        for y in range(8, 11):
            s.px(x, y, jitter(hair, s.r, 4))
    s.rect(24, 8, 32, 16, hair, 4)                 # the back of the head
    s.px(10, 11, hair); s.px(13, 11, hair)         # the widow's peak
    for x in (9, 10, 13, 14):
        s.px(x, 12, hexc('#2A0A0E'))               # eye sockets (the eyes glow on their own layer)
    s.px(11, 14, hexc('#B8AFA8')); s.px(12, 14, hexc('#B8AFA8'))
    s.rect(10, 15, 14, 16, hexc('#5A0E16'), 0)     # lips
    s.px(10, 15, hexc('#F2F2F2')); s.px(13, 15, hexc('#F2F2F2'))  # the fangs
    s.box(16, 16, 8, 12, 4, cloak, 6)
    s.rect(20, 20, 28, 22, red, 6)                 # the high red collar
    s.rect(23, 22, 25, 32, hexc('#E8E2DA'), 4)     # the shirt front
    s.px(23, 24, red); s.px(24, 24, red)           # a ruby brooch
    s.box(40, 16, 4, 12, 4, cloak, 6)
    s.rect(40, 30, 56, 32, skin, 4)                # pale hands
    s.rect(44, 20, 48, 21, red, 4)                 # the red lining at the shoulder
    s.box(0, 16, 4, 12, 4, hexc('#221C20'), 5)
    s.rect(0, 29, 16, 32, hexc('#0C0A0C'), 3)      # boots
    # the hat layer: a high standing collar behind the head
    s.rect(32 + 8, 8 + 4, 32 + 16, 16, (0, 0, 0, 0), 0)
    for x in range(48, 64):
        for y in range(12, 16):
            s.px(x, y, jitter(red, s.r, 6))
    s.save('vampire')
    eyes('vampire', [(9, 12), (10, 12), (13, 12), (14, 12)], hexc('#FF2030'))


def werewolf():
    s = Skin(472)
    fur, dark, light, nose = hexc('#4A4038'), hexc('#2E2722'), hexc('#7A6A58'), hexc('#141010')
    s.box(0, 0, 8, 8, 8, fur, 12)
    s.rect(9, 13, 15, 16, light, 8)                # the muzzle
    s.rect(11, 13, 13, 14, nose, 0)                # the nose
    s.rect(10, 15, 14, 16, hexc('#3A1010'), 0)     # the jaw
    s.px(10, 15, hexc('#EEEAE0')); s.px(13, 15, hexc('#EEEAE0'))
    for x in (9, 10, 13, 14):
        s.px(x, 11, dark)                          # heavy brows
        s.px(x, 12, hexc('#100C0A'))
    # the hat layer: ears on top and a shaggy ruff
    for y in range(0, 8):
        for x in range(40, 48):
            if y < 2 and x in (40, 41, 46, 47):
                s.px(x, y, jitter(dark, s.r, 6))
    for x in range(32, 64):
        for y in range(8, 16):
            if y >= 13 or s.r.random() < 0.25:
                s.px(x, y, jitter(fur, s.r, 14))
    s.rect(40, 8, 48, 13, (0, 0, 0, 0), 0)         # keep the face clear
    s.box(16, 16, 8, 12, 4, fur, 14)
    s.rect(20, 22, 28, 30, light, 10)              # a paler chest
    s.rect(20, 30, 28, 32, hexc('#3B2E24'), 4)     # torn trousers' belt
    s.box(40, 16, 4, 12, 4, fur, 14)
    s.rect(40, 30, 56, 32, dark, 6)
    for x in (44, 45, 46, 47):
        s.px(x, 31, hexc('#D8D0C0'))               # claws
    s.box(0, 16, 4, 12, 4, hexc('#3B2E24'), 8)     # ragged trousers
    s.rect(0, 26, 16, 32, fur, 12)                 # furred shins
    s.save('werewolf')
    eyes('werewolf', [(9, 12), (10, 12), (13, 12), (14, 12)], hexc('#FFC93A'))


def ghoul():
    s = Skin(473)
    skin, rag, bone = hexc('#7E8770'), hexc('#3B3A2E'), hexc('#C9C2A8')
    s.box(0, 0, 8, 8, 8, skin, 10)
    s.rect(8, 0, 16, 8, hexc('#5F6654'), 10)       # a bald, blotched crown
    for x in (9, 10, 13, 14):
        s.px(x, 11, hexc('#2A2E24'))
        s.px(x, 12, hexc('#141612'))
    s.px(11, 13, hexc('#4E5446')); s.px(12, 13, hexc('#4E5446'))
    s.rect(9, 14, 15, 16, hexc('#2A1410'), 0)      # the wide mouth
    for x in (9, 11, 13):
        s.px(x, 14, bone)                          # needle teeth
    for x in (10, 12, 14):
        s.px(x, 15, bone)
    s.box(16, 16, 8, 12, 4, skin, 10)
    for y in (21, 23, 25):
        s.rect(20, y, 28, y + 1, hexc('#5F6654'), 4)  # the ribs show
    s.rect(20, 28, 28, 32, rag, 6)                 # a rag about the hips
    s.box(40, 16, 4, 12, 4, skin, 10)
    s.rect(40, 30, 56, 32, hexc('#4C5242'), 6)
    for x in (44, 46):
        s.px(x, 31, bone)                          # long nails
    s.box(0, 16, 4, 12, 4, skin, 10)
    s.rect(0, 20, 16, 24, rag, 6)
    s.save('ghoul')
    eyes('ghoul', [(10, 12), (13, 12)], hexc('#C8F06A'))


def data():
    for name in ('vampire', 'werewolf', 'ghoul'):
        w(os.path.join(A, 'models', 'item', name + '_spawn_egg.json'), {'parent': 'minecraft:item/template_spawn_egg'})

    def table(name, pools):
        w(os.path.join(D, 'loot_table', 'entities', name + '.json'), {'type': 'minecraft:entity', 'pools': pools})

    def drop(item, lo, hi, looting=True, killed=False, chance=None):
        pool = {'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': item, 'functions': [
            {'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}]}]}
        if looting:
            pool['entries'][0]['functions'].append({'function': 'minecraft:enchanted_count_increase', 'enchantment': 'minecraft:looting',
                                                    'count': {'type': 'minecraft:uniform', 'min': 0, 'max': 1}})
        conditions = []
        if killed:
            conditions.append({'condition': 'minecraft:killed_by_player'})
        if chance:
            conditions.append({'condition': 'minecraft:random_chance_with_enchanted_bonus', 'enchantment': 'minecraft:looting',
                               'unenchanted_chance': chance, 'enchanted_chance': {'type': 'minecraft:linear', 'base': chance + 0.02, 'per_level_above_first': 0.02}})
        if conditions:
            pool['conditions'] = conditions
        return pool

    table('vampire', [drop('minecraft:gold_nugget', 1, 4), drop('minecraft:bone', 0, 2), drop('minecraft:emerald', 1, 1, False, True, 0.1)])
    table('werewolf', [drop('minecraft:leather', 1, 3), drop('minecraft:bone', 1, 2), drop('minecraft:rabbit_hide', 0, 2)])
    table('ghoul', [drop('minecraft:rotten_flesh', 1, 3), drop('minecraft:bone', 0, 2), drop(f'{NS}:deadskin', 1, 1, False, True, 0.08)])

    def add(path, values):
        data = json.load(open(path)) if os.path.exists(path) else {'replace': False, 'values': []}
        for v in values:
            if v not in data['values']:
                data['values'].append(v)
        w(path, data)

    unclean = [f'{NS}:vampire', f'{NS}:werewolf', f'{NS}:ghoul']
    add(os.path.join(D, 'tags', 'entity_type', 'silver_bane.json'), unclean)
    add(os.path.join(D, 'tags', 'entity_type', 'silver_repelled.json'), unclean)
    add(os.path.join(D, 'tags', 'item', 'carrion.json'), ['minecraft:rotten_flesh', 'minecraft:beef', 'minecraft:porkchop', 'minecraft:chicken',
                                                         'minecraft:mutton', 'minecraft:rabbit'])
    mods = os.path.join(D, 'neoforge', 'biome_modifier')
    for name, biomes, mob, weight, lo, hi in (('vampire_spawns', '#minecraft:is_forest', 'vampire', 5, 1, 1),
                                               ('werewolf_spawns', '#minecraft:is_taiga', 'werewolf', 6, 1, 1),
                                               ('werewolf_forest_spawns', '#minecraft:is_forest', 'werewolf', 2, 1, 1),
                                               ('ghoul_spawns', '#minecraft:is_overworld', 'ghoul', 20, 2, 4)):
        w(os.path.join(mods, name + '.json'), {'type': 'neoforge:add_spawns', 'biomes': biomes,
                                                'spawners': {'type': f'{NS}:{mob}', 'weight': weight, 'minCount': lo, 'maxCount': hi}})


if __name__ == '__main__':
    vampire()
    werewolf()
    ghoul()
    data()
