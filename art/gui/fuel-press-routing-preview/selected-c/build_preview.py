"""Refine the selected C footer on the same native panel."""

from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path

from PIL import Image, ImageDraw


OUT = Path(__file__).resolve().parent
SPEC = spec_from_file_location('alternatives', OUT.parent / 'alternatives/build_preview.py')
alternatives = module_from_spec(SPEC)
SPEC.loader.exec_module(alternatives)


def footer(image, draw, mode):
    fill, ink = (alternatives.BEIGE, alternatives.BROWN_INK)
    if mode == 'core':
        fill, ink = alternatives.GREEN, alternatives.GREEN_INK

    # Match the height and baseline of the existing eye button.
    draw.line((7, 71, 168, 71), fill=alternatives.FOOTER)
    draw.rectangle((8, 75, 146, 87), fill=fill, outline='#786C5D')
    draw.line((9, 76, 145, 76), fill='#FAEED7')
    draw.line((107, 79, 107, 84), fill=alternatives.SHADOW)
    alternatives.base.label(image, alternatives.MODES[mode], 58, 77, ink, centered=True)
    alternatives.base.label(image, '切换', 127, 77, ink, centered=True)


def main():
    pair = Image.new('RGB', (384, 202), alternatives.SHEET)
    for x, mode in ((8, 'local'), (200, 'core')):
        previous = alternatives.paint(alternatives.labeled, mode)
        image = alternatives.paint(footer, mode)
        assert image.crop((0, 0, 176, 71)).tobytes() == previous.crop((0, 0, 176, 71)).tobytes()
        assert image.crop((151, 72, 176, 90)).tobytes() == previous.crop((151, 72, 176, 90)).tobytes()
        image.save(OUT / f'{mode}-native.png')
        pair.paste(image, (x, 8), image)
    pair.resize((1152, 606), Image.Resampling.NEAREST).save(OUT / 'preview.png')


if __name__ == '__main__':
    main()
