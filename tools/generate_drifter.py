#!/usr/bin/env python3
"""1.48: the Drifter of the White Abyss - skin, eyes, spawn egg model and its hoard (loot table).
Run from the repository root: python3 tools/generate_drifter.py"""
import json
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(__file__))
from generate_unclean import Skin, hexc, w, A, D, NS  # noqa: E402


def skin():
    s = Skin(481)
    pale, fold, strap, void = hexc('#E4E4E0'), hexc('#C4C4C0'), hexc('#3A3A3E'), hexc('#0A0A0C')
    s.box(0, 0, 8, 8, 8, pale, 5)
    s.rect(9, 10, 15, 15, void, 0)                 # a face that is only a hollow
    s.px(9, 10, fold); s.px(14, 10, fold); s.px(9, 14, fold); s.px(14, 14, fold)
    s.rect(10, 15, 14, 16, fold, 3)                # the folds of a double chin
    s.box(16, 16, 8, 12, 4, pale, 5)
    for y in (24, 27):
        s.rect(20, y, 28, y + 1, fold, 3)          # rolls of the belly
    s.rect(20, 20, 21, 32, strap, 3)               # the straps of the pack
    s.rect(27, 20, 28, 32, strap, 3)
    s.rect(32, 20, 40, 32, hexc('#5A5A5E'), 6)     # the back, under the pack
    s.rect(20, 29, 28, 30, strap, 3)               # a belt
    s.box(40, 16, 4, 12, 4, pale, 5)
    s.rect(40, 29, 56, 32, hexc('#9A9A96'), 4)     # grey, heavy hands
    s.box(0, 16, 4, 12, 4, pale, 5)
    s.rect(0, 28, 16, 32, hexc('#6A6A6E'), 4)      # wrapped feet
    s.save('drifter')
    img = Image.new('RGBA', (64, 64))
    for x, y in ((10, 12), (13, 12)):
        img.putpixel((x, y), hexc('#FFFFFF'))      # two pinpricks of light in the hollow
    img.save(os.path.join(A, 'textures', 'entity', 'drifter_eyes.png'))


def data():
    w(os.path.join(A, 'models', 'item', 'drifter_spawn_egg.json'), {'parent': 'minecraft:item/template_spawn_egg'})

    def item(name, lo, hi, weight):
        return {'type': 'minecraft:item', 'name': name, 'weight': weight,
                'functions': [{'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}}]}

    resources = [item('minecraft:iron_ingot', 4, 10, 20), item('minecraft:gold_ingot', 3, 8, 16), item(f'{NS}:silver_ingot', 3, 8, 16),
                 item('minecraft:diamond', 1, 3, 8), item('minecraft:emerald', 2, 6, 10), item('minecraft:lapis_lazuli', 6, 16, 14),
                 item('minecraft:redstone', 6, 16, 14), item('minecraft:amethyst_shard', 4, 12, 12), item('ars_nouveau:source_gem', 4, 12, 14),
                 item('minecraft:ender_pearl', 1, 4, 8), item('minecraft:echo_shard', 1, 2, 3), item('minecraft:netherite_scrap', 1, 1, 2)]
    magic = [{'type': 'minecraft:item', 'name': 'minecraft:book', 'weight': 10, 'functions': [{'function': 'minecraft:enchant_randomly'}]},
             {'type': 'minecraft:item', 'name': 'minecraft:book', 'weight': 6,
              'functions': [{'function': 'minecraft:enchant_with_levels', 'levels': {'type': 'minecraft:uniform', 'min': 20, 'max': 39},
                             'options': '#minecraft:on_random_loot'}]},
             item('minecraft:experience_bottle', 6, 16, 10), item('minecraft:golden_apple', 1, 3, 6),
             item('minecraft:enchanted_golden_apple', 1, 1, 1), item('minecraft:totem_of_undying', 1, 1, 2),
             item(f'{NS}:silver_dust', 4, 10, 6), item('minecraft:heart_of_the_sea', 1, 1, 1)]
    w(os.path.join(D, 'loot_table', 'entities', 'drifter.json'), {'type': 'minecraft:entity', 'pools': [
        {'rolls': {'type': 'minecraft:uniform', 'min': 6, 'max': 9}, 'entries': resources},
        {'rolls': {'type': 'minecraft:uniform', 'min': 2, 'max': 3}, 'entries': magic},
        {'rolls': 1, 'entries': [{'type': 'minecraft:loot_table', 'value': f'{NS}:blocks/astral_snow'}]}]})


if __name__ == '__main__':
    skin()
    data()
