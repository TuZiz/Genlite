"""Preview-only typography change to the existing three machine buttons."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageChops

ROOT = Path(__file__).resolve().parents[3]
OUT = Path(__file__).resolve().parent
SOURCE = ROOT / 'art/gui/machine-panels'
FONT = ImageFont.truetype('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf', 10)


def label_mask(value):
    mask = Image.new('1', (40, 20))
    ImageDraw.Draw(mask).text((0, 0), value, font=FONT, fill=1)
    return mask.crop(mask.getbbox())


def revise(original, control):
    im = original.copy().convert('RGBA')
    d = ImageDraw.Draw(im)
    for x, label in [(7, '升级'), (63, control), (119, '关闭')]:
        primary = x == 63
        # Recreate exactly the existing button surface, including its original bevels.
        d.rectangle((x, 76, x + 49, 88), fill='#BD6233' if primary else '#ECEBDD', outline='#666F60')
        d.line((x + 1, 77, x + 48, 77), fill='#ED9F63' if primary else '#FFFFFF')
        d.line((x + 2, 87, x + 48, 87), fill='#844B30' if primary else '#B8BEAA')
        mask = label_mask(label)
        assert mask.height == 9, (label, mask.size)
        left = x + (50 - mask.width) // 2
        top = 78
        assert left > x + 1 and left + mask.width < x + 48
        assert top > 77 and top + mask.height <= 87
        im.paste('#FFF2D6' if primary else '#465043', (left, top), mask)

    difference = ImageChops.difference(original.convert('RGB'), im.convert('RGB'))
    bounds = difference.getbbox()
    assert bounds and bounds[1] >= 76 and bounds[3] <= 89, bounds
    assert not ImageChops.difference(original.crop((0, 0, 176, 76)).convert('RGB'), im.crop((0, 0, 176, 76)).convert('RGB')).getbbox()
    return im


if __name__ == '__main__':
    for name, control in [('generator', '暂停'), ('core', '锁定')]:
        original = Image.open(SOURCE / f'{name}-native.png').convert('RGBA')
        assert original.size == (176, 94)
        result = revise(original, control)
        result.save(OUT / f'{name}-native.png')
        result.resize((704, 376), Image.Resampling.NEAREST).save(OUT / f'{name}-preview.png')
    source = Image.open(SOURCE / 'generator-native.png').convert('RGBA')
    samples = Image.new('RGBA', (176, 5 * 19), '#D7D7C9')
    for row, control in enumerate(['暂停', '继续', '锁定', '停供', '供能']):
        panel = revise(source, control)
        samples.alpha_composite(panel.crop((0, 73, 176, 92)), (0, row * 19))
    samples.resize((704, 380), Image.Resampling.NEAREST).save(OUT / 'button-states-preview.png')
    crop = revise(source, '暂停').crop((4, 74, 172, 91))
    crop.resize((840, 85), Image.Resampling.NEAREST).save(OUT / 'buttons-detail.png')
    print('Preview-only: two panels and five button states; text fits; all pixels outside y76..88 preserved.')
