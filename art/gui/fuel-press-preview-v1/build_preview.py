"""Compose an offline 3-row chest preview using the actual item and font assets."""
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
FARM = ROOT.parent / 'NextDoorFarm'
LEAF = Path('C:/Users/32633/Desktop/leaf')
CLIENT_JAR = Path('C:/Users/32633/Desktop/悠梦星辰Minecraft26.1 - 副本/.minecraft/versions/Lucky World Invasion/Lucky World Invasion.jar')
FONT = ImageFont.truetype(str(LEAF / 'plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf'), 10)
TEXT_TOP = FONT.getbbox('国')[1]
INK = '#352C25'
DIM = '#615449'
HARDWARE = '#89755F'
SIZE = (176, 168)


def load_icon(path):
    with Image.open(path) as source:
        return source.convert('RGBA').resize((16, 16), Image.Resampling.NEAREST)


def inventory():
    with ZipFile(CLIENT_JAR) as client:
        texture = client.read('assets/minecraft/textures/gui/container/generic_54.png')
    with Image.open(BytesIO(texture)) as source:
        return source.convert('RGBA').crop((0, 126, 176, 222))


def label(image, value, x, y, color, *, centered=False):
    width = int(FONT.getlength(value)) + 2
    mask = Image.new('1', (width, 11))
    ImageDraw.Draw(mask).text((0, -TEXT_TOP), value, fill=1, font=FONT)
    if centered:
        x -= width // 2
    assert 0 <= x and x + width <= image.width
    image.paste(color, (x, y), mask)


def item_count(draw, x, y, digit):
    rows = {'6': ('111', '100', '111', '101', '111'),
            '2': ('111', '001', '111', '100', '111')}
    for shade, off in [('#302B24', 1), ('#FFFDF7', 0)]:
        for dy, row in enumerate(rows[digit]):
            for dx, filled in enumerate(row):
                if filled == '1':
                    draw.point((x + dx + off, y + dy + off), fill=shade)


def panel(working, straw, fuel, backpack):
    image = Image.new('RGBA', SIZE)
    image.paste(backpack, (0, 72))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 175, 71), fill='#C9BDA9', outline='#423C34')
    draw.line((1, 1, 174, 1), fill='#F5E9D4')
    draw.line((1, 2, 1, 70), fill='#F5E9D4')
    draw.line((174, 2, 174, 71), fill='#938471')

    # Recessed work area and actual chest slots 10 and 16.
    draw.rectangle((7, 17, 168, 55), fill='#DDD1BC', outline=HARDWARE)
    draw.line((8, 18, 167, 18), fill='#B8A48C')
    draw.line((8, 54, 167, 54), fill='#F5E7CF')
    for x in (26, 134):
        draw.rectangle((x - 1, 35, x + 16, 52), fill='#B7A892')
        draw.line((x - 1, 35, x + 16, 35), fill='#68584A')
        draw.line((x - 1, 36, x - 1, 51), fill='#68584A')
        draw.line((x, 52, x + 16, 52), fill='#F6EBD6')
        draw.line((x + 16, 36, x + 16, 51), fill='#F6EBD6')

    # Status is read-only. Progress uses ten steps and a countdown.
    draw.rectangle((7, 5, 9, 13), fill='#AB663A')
    draw.rectangle((127, 4, 168, 14), fill='#3E513C' if working else '#4F4940')
    draw.point((131, 9), fill='#B9D58A' if working else '#DCB779')
    label(image, '燃料压制机', 13, 4, INK)
    label(image, '压制中' if working else '待投料', 152, 5, '#FAEED7', centered=True)
    label(image, '投放稻草', 34, 22, INK, centered=True)
    label(image, '取出燃料', 142, 22, INK, centered=True)

    draw.rectangle((63, 35, 112, 52), fill='#504437', outline='#7A6853')
    label(image, '剩余 18 秒' if working else '还差 3 份', 88, 22, INK, centered=True)
    for step in range(10):
        left = 67 + step * 4
        draw.rectangle((left, 41, left + 2, 46), fill='#E9B66D' if working and step < 4 else '#806D56')
    draw.polygon(((108, 41), (111, 43), (108, 46)), fill='#E9B66D' if working else '#A08D73')

    label(image, '3 稻草  ·  30 秒  →  2 燃料', 88, 60, DIM, centered=True)
    label(image, '物品栏', 8, 76, '#404040')
    if working:
        image.alpha_composite(straw, (26, 36))
        image.alpha_composite(fuel, (134, 36))
        item_count(draw, 38, 46, '6')
        item_count(draw, 146, 46, '2')
    return image


def main():
    straw = load_icon(FARM / 'deployment/craftengine/nextdoorfarm/resourcepack/assets/nextdoorfarm/textures/item/golden_rice_harvest.png')
    fuel = load_icon(ROOT / 'craftengine/genlite/resourcepack/assets/genlite/textures/item/fuel.png')
    backpack = inventory()
    sheet = Image.new('RGB', (384, 184), '#282722')
    for x, working, name in [(8, True, 'pressing'), (200, False, 'waiting')]:
        native = panel(working, straw, fuel, backpack)
        assert native.crop((4, 0, 172, 165)).getchannel('A').getextrema() == (255, 255)
        native.save(HERE / f'{name}-native.png')
        sheet.paste(native, (x, 8), native)
    sheet.resize((1152, 552), Image.Resampling.NEAREST).save(HERE / 'fuel-press-preview.png')


if __name__ == '__main__':
    main()
