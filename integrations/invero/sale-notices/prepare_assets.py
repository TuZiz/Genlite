"""Extend the installed settings icon system; preserve existing PNGs and glyph IDs."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
LEAF = Path('C:/Users/32633/Desktop/leaf')
SOURCE = LEAF / 'plugins/CraftEngine/resources/dreamskyblock'
TEXTURES = Path('resourcepack/assets/dreamskyblock_menus/textures/gui/settings')
OUT = Path(__file__).resolve().parent / 'pack'
FONT = ImageFont.truetype(str(LEAF / 'plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel_quest_12_sc.ttf'), 12)


def label(image, text, y):
    mask = Image.new('1', (80, 24))
    ImageDraw.Draw(mask).text((0, 0), text, font=FONT, fill=1)
    mask = mask.crop(mask.getbbox())
    image.paste('#78502f', (round(20 - mask.width / 2), y), mask)


def main():
    target = OUT / TEXTURES
    target.mkdir(parents=True, exist_ok=True)
    icon = Image.open(LEAF / 'plugins/CraftEngine/resources/货币/resourcepack/assets/currency/textures/item/gold_coin.png').convert('RGBA')
    icon = icon.crop(icon.getbbox()).resize((20, 20), Image.Resampling.NEAREST)
    for state in ('on', 'off', 'unknown'):
        card = Image.open(SOURCE / TEXTURES / f'tracking-{state}.png').convert('RGBA')
        draw = ImageDraw.Draw(card)
        draw.rectangle((8, 8, 32, 28), fill='#fff3d9')
        card.alpha_composite(icon, (10, 8))
        draw.rectangle((5, 29, 34, 41), fill='#fde5c3')
        draw.rectangle((5, 55, 34, 69), fill='#fdf0d8')
        label(card, '收益', 30)
        label(card, '提示', 57)
        card.save(target / f'income-{state}.png')
        assert card.size == (40, 73)
    original = (SOURCE / 'configuration/game-settings.yml').read_text(encoding='utf-8-sig')
    extra = ''
    for i, state in enumerate(('on', 'off', 'unknown')):
        extra += f"  dreamskyblock_menus:settings_income_{state}:\n    height: 73\n    ascent: -5\n    font: 'dreamskyblock_menus:settings'\n    file: 'dreamskyblock_menus:gui/settings/income-{state}.png'\n    char: '{chr(0xe929+i)}'\n"
    config = OUT / 'configuration/game-settings.yml'
    config.parent.mkdir(parents=True, exist_ok=True)
    config.write_text(original if 'settings_income_' in original else original.rstrip() + '\n' + extra, encoding='utf-8')
    preview = Image.open(SOURCE / TEXTURES / 'panel.png').convert('RGBA')
    for name, x in [('hologram', 10), ('tracking', 64), ('income', 118)]:
        base = target if name == 'income' else SOURCE / TEXTURES
        preview.alpha_composite(Image.open(base / f'{name}-on.png').convert('RGBA'), (x, 18))
    art = ROOT / 'art/gui/game-settings'
    preview.save(art / 'preview-native.png')
    preview.resize((704, 432), Image.Resampling.NEAREST).save(art / 'preview-4x.png')
    print('Prepared income on/off/unknown cards, additive CE glyphs E929-E92B and three-card preview.')


if __name__ == '__main__':
    main()
