"""Compare three footer layouts using the existing native panel and palette."""

from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path

from PIL import Image, ImageDraw


OUT = Path(__file__).resolve().parent
PREVIOUS = OUT.parent / 'mode-card'
SPEC = spec_from_file_location('mode_card', PREVIOUS / 'build_preview.py')
previous = module_from_spec(SPEC)
SPEC.loader.exec_module(previous)
base = previous.base

FOOTER = '#C9BDA9'
BEIGE = '#E1D4BA'
GREEN = '#D5DEC0'
BROWN_INK = '#4A382C'
GREEN_INK = '#344E37'
SHADOW = '#A99376'
SHEET = '#282722'
MODES = {'local': '本机暂存', 'core': '核心燃料仓'}


def compact(image, draw, mode):
    fill, ink = (GREEN, GREEN_INK) if mode == 'core' else (BEIGE, BROWN_INK)
    previous.card(draw, (26, 73, 131, 88), fill)
    text = MODES[mode]
    width = round(base.FONT.getlength(text))
    left = 79 - (width + 16) // 2
    base.label(image, text, left, 76, ink)
    previous.switching_arrow(draw, left + width + 6, 77, ink)


def tabs(image, draw, mode):
    for key, left, right in (('local', 8, 77), ('core', 80, 149)):
        ink = BROWN_INK
        if key == mode:
            fill, ink = (GREEN, GREEN_INK) if key == 'core' else (BEIGE, BROWN_INK)
            previous.card(draw, (left, 73, right, 88), fill)
        else:
            draw.rectangle((left, 74, right, 87), outline=SHADOW)
        base.label(image, MODES[key], (left + right + 1) // 2, 76, ink, centered=True)


def labeled(image, draw, mode):
    fill, ink = (GREEN, GREEN_INK) if mode == 'core' else (BEIGE, BROWN_INK)
    previous.card(draw, (8, 73, 149, 88), fill)
    draw.line((109, 76, 109, 85), fill=SHADOW)
    base.label(image, MODES[mode], 58, 76, ink, centered=True)
    base.label(image, '切换', 130, 76, ink, centered=True)


def paint(layout, mode):
    with Image.open(PREVIOUS / f'{mode}-native.png') as source:
        image = source.convert('RGBA')
    untouched = image.crop((0, 90, 176, 186)).tobytes()
    palette = {color for _, color in image.getcolors(176 * 186)}
    draw = ImageDraw.Draw(image)
    draw.rectangle((6, 73, 150, 88), fill=FOOTER)
    layout(image, draw, mode)
    assert image.size == (176, 186)
    assert image.crop((0, 90, 176, 186)).tobytes() == untouched
    assert {color for _, color in image.getcolors(176 * 186)} <= palette | {(74, 56, 44, 255)}
    return image


def main():
    layouts = (('A', compact), ('B', tabs), ('C', labeled))
    sheet = Image.new('RGB', (384, 376), SHEET)
    for row, (letter, layout) in enumerate(layouts):
        pair = Image.new('RGB', (384, 202), SHEET)
        y = 16 + row * 124
        base.label(sheet, letter, 8, y - 12, '#FAEED7')
        for x, mode in ((8, 'local'), (200, 'core')):
            image = paint(layout, mode)
            pair.paste(image, (x, 8), image)
            panel = image.crop((0, 0, 176, 105))
            sheet.paste(panel, (x, y), panel)
        pair.resize((1152, 606), Image.Resampling.NEAREST).save(OUT / f'{letter}.png')
    sheet.resize((1152, 1128), Image.Resampling.NEAREST).save(OUT / 'preview.png')


if __name__ == '__main__':
    main()
