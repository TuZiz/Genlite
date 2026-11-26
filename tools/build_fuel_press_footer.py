"""Export the approved B footer as four independent CraftEngine bitmap glyphs."""

from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path

from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[1]
PACK = ROOT / 'craftengine/genlite'
ART = ROOT / 'art/gui/fuel-press-routing-preview/alternatives/build_preview.py'
SPEC = spec_from_file_location('alternatives', ART)
alternatives = module_from_spec(SPEC)
SPEC.loader.exec_module(alternatives)
routing = alternatives.previous.routing
BASE = 0x106200


def footer(mode, hidden):
    image = Image.new('RGBA', (176, 90))
    draw = ImageDraw.Draw(image)
    draw.rectangle((7, 57, 168, 70), fill=alternatives.FOOTER)
    routing.base.label(image, '3 稻草 · 30 秒 → 2 燃料', 88, 60, routing.base.DIM, centered=True)
    routing.route(image, mode == 'core')
    draw.rectangle((6, 73, 150, 88), fill=alternatives.FOOTER)
    alternatives.tabs(image, draw, mode)
    image.alpha_composite(routing.press.eye(hidden), (152, 75))
    assert image.getbbox() == (0, 57, 176, 90)
    if not hidden:
        reference = alternatives.paint(alternatives.tabs, mode)
        assert image.crop((0, 71, 176, 90)).tobytes() == reference.crop((0, 71, 176, 90)).tobytes()
    return image


def main():
    entries = ['# 四行燃料压制机的配方文字及输出按钮。两种模式均有独立的全息开关状态。',
               'schema-version: 1', 'images:']
    textures = PACK / 'resourcepack/assets/genlite/textures/font/fuel_press'
    for index, (mode, hidden) in enumerate((('local', False), ('local', True), ('core', False), ('core', True)), 38):
        name = f'footer_{mode}_{"off" if hidden else "on"}'
        footer(mode, hidden).save(textures / f'{name}.png')
        entries.extend((f"  'genlite:fuel_press_{name}':", '    height: 90', '    ascent: 13',
                        "    font: 'minecraft:default'", f"    file: 'genlite:font/fuel_press/{name}.png'",
                        f"    char: '{chr(BASE + index)}'"))
    (PACK / 'configuration/界面/燃料压制机输出按钮.yml').write_text('\n'.join(entries) + '\n', encoding='utf8')


if __name__ == '__main__':
    main()
