#!/usr/bin/env python3
"""1.48: the Drifter of the White Abyss - skin, eyes, spawn egg model and its hoard (loot table).
Run from the repository root: python3 tools/generate_drifter.py"""
import json
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from generate_unclean import hexc, w, A, D, NS  # noqa: E402


class Tex:
    """Paints cubes on a 128x128 texture laid out as Minecraft's box UVs: top/bottom row, then right/front/left/back."""

    def __init__(self, seed):
        import random
        self.img = Image.new('RGBA', (128, 128))
        self.r = random.Random(seed)

    def rect(self, x0, y0, x1, y1, color, noise=6):
        for y in range(y0, y1):
            for x in range(x0, x1):
                c = tuple(max(0, min(255, color[i] + self.r.randint(-noise, noise))) for i in range(3)) + (255,)
                self.img.putpixel((x, y), c)

    def box(self, u, v, wd, h, d, color, noise=6):
        self.rect(u + d, v, u + d + wd * 2, v + d, color, noise)
        self.rect(u, v + d, u + 2 * d + 2 * wd, v + d + h, color, noise)
        # faces: name -> (x, y, w, h)
        return {'top': (u + d, v, wd, d), 'bottom': (u + d + wd, v, wd, d), 'right': (u, v + d, d, h), 'front': (u + d, v + d, wd, h),
                'left': (u + d + wd, v + d, d, h), 'back': (u + 2 * d + wd, v + d, wd, h)}


def skin():
    t = Tex(481)
    pale, fold, shade, strap, void = hexc('#E6E6E2'), hexc('#C6C6C2'), hexc('#A8A8A4'), hexc('#34343A'), hexc('#0A0A0C')
    canvas, canvas2, leather = hexc('#6E6352'), hexc('#5A5040'), hexc('#3E3026')
    body = t.box(0, 0, 22, 18, 18, pale)
    for name in ('front', 'right', 'left'):
        x, y, w_, h = body[name]
        for row in (6, 11, 15):                            # rolls of fat
            t.rect(x, y + row, x + w_, y + row + 1, fold, 3)
        t.rect(x, y + h - 2, x + w_, y + h, shade, 4)        # the shadow under the belly
    x, y, w_, h = body['front']
    t.rect(x + 3, y, x + 5, y + h, strap, 3)               # the pack's shoulder straps
    t.rect(x + w_ - 5, y, x + w_ - 3, y + h, strap, 3)
    t.rect(x + 10, y + 9, x + 12, y + 11, shade, 2)         # a navel
    belly = t.box(80, 0, 18, 11, 3, pale)
    x, y, w_, h = belly['front']
    t.rect(x, y + 4, x + w_, y + 5, fold, 3)
    t.rect(x, y + h - 2, x + w_, y + h, shade, 4)
    head = t.box(80, 14, 10, 9, 10, pale)
    x, y, w_, h = head['front']
    t.rect(x + 2, y + 2, x + 8, y + 8, void, 0)            # a face that is only a hollow
    t.rect(x + 1, y + 8, x + 9, y + 9, fold, 3)            # the double chin
    arm = t.box(28, 36, 6, 16, 6, pale)
    for name in ('front', 'right', 'left', 'back'):
        x, y, w_, h = arm[name]
        t.rect(x, y + 12, x + w_, y + h, hexc('#9A9A96'), 4)  # heavy grey hands
        t.rect(x, y + 3, x + w_, y + 4, fold, 3)
    x, y, w_, h = arm['bottom']
    t.rect(x, y, x + w_, y + h, hexc('#9A9A96'), 4)
    leg = t.box(0, 36, 7, 8, 7, pale)
    for name in ('front', 'right', 'left', 'back'):
        x, y, w_, h = leg[name]
        t.rect(x, y + 4, x + w_, y + h, hexc('#6A6A6E'), 5)  # wrapped feet
        t.rect(x, y + 5, x + w_, y + 6, strap, 2)
    x, y, w_, h = leg['bottom']
    t.rect(x, y, x + w_, y + h, strap, 3)
    pack = t.box(0, 58, 24, 28, 14, canvas, 9)
    for name in ('back', 'right', 'left'):
        x, y, w_, h = pack[name]
        t.rect(x, y + 8, x + w_, y + 10, leather, 4)       # the binding straps round the pack
        t.rect(x, y + 20, x + w_, y + 22, leather, 4)
        for _ in range(4):                                 # patches sewn on over the years
            px, py = x + t.r.randrange(0, max(1, w_ - 4)), y + t.r.randrange(0, max(1, h - 4))
            t.rect(px, py, px + 4, py + 4, t.r.choice([canvas2, hexc('#7A6A50'), hexc('#4E5A62'), hexc('#6A4A44')]), 5)
    x, y, w_, h = pack['back']
    t.rect(x + 6, y + 12, x + 18, y + 19, canvas2, 5)      # an outer pocket
    t.rect(x + 11, y + 12, x + 13, y + 14, hexc('#B8B090'), 2)  # its buckle
    flap = t.box(0, 100, 25, 3, 15, leather, 5)
    roll = t.box(52, 36, 26, 5, 6, hexc('#7A4038'), 7)     # the rolled bedding, faded red
    for name in ('front', 'back', 'top'):
        x, y, w_, h = roll[name]
        for bx in (5, 20):
            t.rect(x + bx, y, x + bx + 1, y + h, leather, 2)
    t.box(80, 58, 3, 10, 8, canvas2, 7)                    # the side pouches
    t.img.save(os.path.join(A, 'textures', 'entity', 'drifter.png'))
    img = Image.new('RGBA', (128, 128))
    hx, hy = 80 + 10 + 2, 14 + 10 + 2
    for x, y in ((hx + 1, hy + 2), (hx + 4, hy + 2)):
        img.putpixel((x, y), hexc('#FFFFFF'))              # two pinpricks of light in the hollow
    img.save(os.path.join(A, 'textures', 'entity', 'drifter_eyes.png'))


def data():
    w(os.path.join(A, 'models', 'item', 'drifter_spawn_egg.json'), {'parent': 'minecraft:item/template_spawn_egg'})

    def item(name, lo, hi, weight):
        return {'type': 'minecraft:item', 'name': name, 'weight': weight,
                'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}]}

    # mostly the mod's own goods, then common riches
    resources = [item(f'{NS}:silver_ingot', 4, 12, 20), item(f'{NS}:silver_dust', 4, 12, 12), item(f'{NS}:deadskin', 3, 8, 12),
                 item(f'{NS}:amethyst_dust', 6, 16, 12), item(f'{NS}:rose_gold_ingot', 3, 8, 12), item(f'{NS}:bottle_of_source', 1, 4, 10),
                 item(f'{NS}:silver_arrow', 8, 24, 8), item(f'{NS}:magic_cartridge', 2, 6, 6), item(f'{NS}:amber', 2, 6, 8),
                 item(f'{NS}:white_chalk', 2, 6, 5), item(f'{NS}:cinnabar_chalk', 2, 6, 5), item(f'{NS}:amethyst_chalk', 2, 6, 5),
                 item(f'{NS}:old_parchment', 2, 6, 5), item('ars_nouveau:source_gem', 6, 16, 12),
                 item('minecraft:diamond', 1, 3, 6), item('minecraft:emerald', 2, 6, 6), item('minecraft:gold_ingot', 3, 8, 6),
                 item('minecraft:ender_pearl', 1, 4, 4), item('minecraft:echo_shard', 1, 2, 2), item('minecraft:netherite_scrap', 1, 1, 1)]
    # the "goodies": the mod's trinkets and gear first
    magic = [item(f'{NS}:{n}', 1, 1, wt) for n, wt in (
        ('heart_charm', 4), ('diamond_charm', 4), ('club_charm', 4), ('spade_charm', 4), ('ring_of_calm', 3), ('ring_of_reversal', 2),
        ('amulet_of_opposites', 2), ('crystal_ball', 3), ('mana_goggles', 3), ('soul_lantern', 3), ('bottomless_belt', 2),
        ('mirror_shield', 2), ('silver_sword', 4), ('silver_dagger', 4), ('chain_sickle', 2), ('spell_staff', 2), ('mystery_hat', 2),
        ('counterfeit_ring', 3), ('counterfeit_pendant', 3), ('tooth_necklace', 2), ('focusing_gloves', 1), ('wreath_of_manipulation', 1))]
    magic += [{'type': 'minecraft:item', 'name': 'minecraft:book', 'weight': 6, 'functions': [{'function': 'minecraft:enchant_randomly'}]},
              {'type': 'minecraft:item', 'name': 'minecraft:book', 'weight': 4,
               'functions': [{'function': 'minecraft:enchant_with_levels', 'levels': {'type': 'minecraft:uniform', 'min': 20, 'max': 39},
                              'options': '#minecraft:on_random_loot'}]},
              item('minecraft:experience_bottle', 6, 16, 5), item('minecraft:enchanted_golden_apple', 1, 1, 1),
              item('minecraft:totem_of_undying', 1, 1, 2)]
    w(os.path.join(D, 'loot_table', 'entities', 'drifter.json'), {'type': 'minecraft:entity', 'pools': [
        {'rolls': {'type': 'minecraft:uniform', 'min': 6, 'max': 9}, 'entries': resources},
        {'rolls': {'type': 'minecraft:uniform', 'min': 3, 'max': 4}, 'entries': magic},
        {'rolls': 1, 'entries': [{'type': 'minecraft:loot_table', 'value': f'{NS}:blocks/astral_snow'}]}]})


if __name__ == '__main__':
    skin()
    data()
