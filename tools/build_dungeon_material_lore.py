"""Build the Stone Ruins Invero tooltip from installed CE names and actual loot IDs.

Writes project artifacts only; deployment and CE pack rebuilding stay explicit.
"""
from pathlib import Path
import argparse
import re
import yaml

ROOT = Path(__file__).resolve().parents[1]
# Stable allocation in a dedicated font; never reorder existing glyphs.
MATERIALS = ['mechanical_parts', 'gear', 'copper_coil', 'machine_frame',
             'refined_alloy', 'fuel', 'basic_upgrade_unit']


class Quoted(yaml.SafeDumper):
    pass


Quoted.add_representer(str, lambda d, value: d.represent_scalar(
    'tag:yaml.org,2002:str', value, style="'"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--server', type=Path, required=True)
    args = parser.parse_args()
    plugins = args.server / 'plugins'
    ce = plugins / 'CraftEngine/resources/genlite'
    definitions = yaml.safe_load((ce / 'configuration/material-items.yml').read_text('utf-8'))['items']
    drops = (plugins / 'MythicMobs/droptables/遗落圣坛.yml').read_text('utf-8')
    actual = set(re.findall(r'dungeonce\{id=genlite:([^}]+)\}', drops))
    if actual != set(MATERIALS):
        raise ValueError(f'Stone Ruins material pool changed: {sorted(actual)}; review stable allocation')
    menu_path = plugins / 'Invero/workspace/普通副本.yml'
    menu = menu_path.read_text('utf-8')
    source = yaml.safe_load(menu)
    images = {}
    lore = ['<#A8B89C>难度：新手', '<#A8B89C>类型：服务器常驻副本', '', '<#D7E7C1>掉落材料']
    for index, material in enumerate(MATERIALS):
        glyph = chr(0xE000 + index)
        texture = f'genlite:item/{material}.png'
        if not (ce / f'resourcepack/assets/genlite/textures/item/{material}.png').is_file():
            raise FileNotFoundError(texture)
        images[f'genlite:material_lore_{material}'] = {
            'height': 9, 'ascent': 8, 'font': 'genlite:materials', 'file': texture, 'char': glyph}
        name = definitions[f'genlite:{material}']['data']['item_name']
        name = re.sub(r'<(?:!?italic(?::[^>]*)?|/italic)>', '', name)
        lore.append(f'<#FFFFFF><font:genlite:materials>{glyph}</font> {name}')
    lore.extend(['', '<#D7E7C1>点击传送到石址'])
    block = "    'lore':\n" + ''.join("      - '" + text.replace("'", "''") + "'\n" for text in lore)
    menu, count = re.subn(r"    'lore':\n.*?(?=    'action':)", lambda _: block, menu, count=1, flags=re.S)
    if count != 1:
        raise ValueError('Expected exactly one existing Stone Ruins lore block')
    changed = yaml.safe_load(menu)
    original_lore = source['items']['D'].pop('lore')
    assert original_lore
    without_lore = yaml.safe_load(menu)
    without_lore['items']['D'].pop('lore')
    assert source == without_lore, 'Only D.lore may change'
    out = ROOT / 'integrations/invero/普通副本.yml'
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(menu, 'utf-8', newline='\n')
    out = ROOT / 'craftengine/genlite/configuration/界面/材料图标.yml'
    out.write_text('# Lore材料图标；复用CE物品纹理，独立字体避免影响既有字形。\n' + yaml.dump(
        {'schema-version': 1, 'images': images}, Dumper=Quoted, allow_unicode=True,
        sort_keys=False, default_flow_style=False), 'utf-8', newline='\n')
    print(f'Built {len(images)} material glyphs and {len(changed["items"]["D"]["lore"])} lore lines; actions/layout preserved')


if __name__ == '__main__':
    main()
