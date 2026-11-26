"""Art-only vanilla container proposal; no runtime resource export."""
from pathlib import Path
from zipfile import ZipFile
from io import BytesIO
from PIL import Image, ImageDraw, ImageFont, ImageEnhance

ROOT = Path(__file__).resolve().parents[3]
OUT = Path(__file__).resolve().parent
FONT = ImageFont.truetype('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf', 10)
TOP = FONT.getbbox('国')[1]
JAR = Path('C:/Users/32633/Desktop/悠梦星辰Minecraft26.1 - 副本/.minecraft/versions/Lucky World Invasion/Lucky World Invasion.jar')
INK = '#404040'
DIM = '#626262'
TEXT_BOXES = []


def text(im, value, x, y, color=INK):
    mask = Image.new('1', (int(FONT.getlength(value)) + 2, 11))
    ImageDraw.Draw(mask).text((0, -TOP), value, font=FONT, fill=1)
    im.paste(color, (x, y), mask)
    bounds = mask.getbbox()
    if bounds:
        box = (x + bounds[0], y + bounds[1], x + bounds[2], y + bounds[3])
        assert box[0] >= 0 and box[1] >= 0 and box[2] <= im.width and box[3] <= im.height, (value, box)
        TEXT_BOXES.append((value, box))


def center(im, value, cx, y, color=INK):
    text(im, value, round(cx - FONT.getlength(value) / 2), y, color)


def load_icon(name):
    if name in ('fuel', 'basic_upgrade_unit', 'binding_tool'):
        im = Image.open(ROOT / f'craftengine/genlite/resourcepack/assets/genlite/textures/item/{name}.png').convert('RGBA')
    elif name == 'chest':
        im = Image.open(ROOT / 'art/gui/console-preview-v1/chest-reference.png').convert('RGBA')
        im = ImageEnhance.Brightness(im).enhance(1.25)
    else:
        with ZipFile(JAR) as z:
            im = Image.open(BytesIO(z.read(f'assets/minecraft/textures/item/{name}.png'))).convert('RGBA')
    return im.resize((16, 16), Image.Resampling.NEAREST)


def recess(im, x, y):
    d = ImageDraw.Draw(im)
    d.rectangle((x - 1, y - 1, x + 16, y + 16), fill='#8B8B8B')
    d.line((x - 1, y - 1, x + 16, y - 1), fill='#373737')
    d.line((x - 1, y, x - 1, y + 16), fill='#373737')
    d.line((x, y + 16, x + 16, y + 16), fill='#FFFFFF')
    d.line((x + 16, y, x + 16, y + 15), fill='#FFFFFF')


def key(im, x, name=None, control=False):
    y = 90
    d = ImageDraw.Draw(im)
    d.rectangle((x - 1, y - 1, x + 16, y + 16), fill='#9D9D9D', outline='#373737')
    d.line((x, y, x + 15, y), fill='#FFFFFF')
    d.line((x, y, x, y + 15), fill='#FFFFFF')
    d.line((x + 1, y + 15, x + 15, y + 15), fill='#555555')
    d.line((x + 15, y + 1, x + 15, y + 14), fill='#555555')
    if control:
        for dx in (5, 10):
            d.rectangle((x + dx, y + 4, x + dx + 2, y + 11), fill='#334536')
            d.line((x + dx, y + 4, x + dx + 1, y + 4), fill='#C9DEC4')
    else:
        icon = load_icon(name)
        # Inset the item slightly inside a button; the underlying native icon is 16px.
        icon = icon.resize((14, 14), Image.Resampling.NEAREST)
        im.alpha_composite(icon, (x + 1, y + 1))


def arrow(im, core=False):
    d = ImageDraw.Draw(im)
    if core:
        # Shared energy relation; not a fuel-to-warehouse conversion arrow.
        d.line((69, 43, 105, 43), fill='#5D6871')
        for x in (72, 86, 100):
            d.rectangle((x, 41, x + 3, 45), fill='#A5BED0', outline='#596D7A')
    else:
        shape = [(76, 40), (91, 40), (91, 36), (99, 44), (91, 52), (91, 48), (76, 48)]
        d.polygon(shape, fill='#8B8B8B')
        d.line((76, 48, 90, 48, 90, 52, 98, 44), fill='#FFFFFF')
        # Static direction only: no fabricated production progress.


def build(core=False):
    global TEXT_BOXES
    TEXT_BOXES = []
    im = Image.new('RGBA', (176, 112), '#C6C6C6')
    d = ImageDraw.Draw(im)
    d.rectangle((0, 0, 175, 111), outline='#101010')
    d.line((2, 1, 173, 1), fill='#FFFFFF', width=2)
    d.line((1, 2, 1, 109), fill='#FFFFFF', width=2)
    d.line((3, 109, 173, 109), fill='#555555', width=2)
    d.line((173, 3, 173, 108), fill='#555555', width=2)
    text(im, '物流核心' if core else '原石生成器', 8, 6)
    text(im, '2级', 148, 6, DIM)
    d.rectangle((8, 23, 10, 25), fill='#4E8046')
    text(im, '供能开启' if core else '运行中', 15, 20, '#3E6838')
    if not core:
        text(im, '1个/8秒', 128, 20, DIM)
    recess(im, 44, 36)
    im.alpha_composite(load_icon('fuel'), (44, 36))
    arrow(im, core)
    if core:
        # Plain read-only statistic, deliberately without a recessed/clickable slot.
        im.alpha_composite(load_icon('binding_tool'), (116, 36))
        center(im, '储能120', 52, 59)
        center(im, '已绑定6台', 124, 59)
    else:
        recess(im, 116, 36)
        im.alpha_composite(load_icon('hopper'), (116, 36))
        center(im, '预计9个', 52, 59)
        center(im, '自动入库', 124, 59)

    # Four icon-sized actions, each with one explicit job and no right-click shortcut dependency.
    d.line((8, 74, 167, 74), fill='#A5A5A5')
    d.line((8, 75, 167, 75), fill='#E8E8E8')
    for x, label, icon in [(26, '升级', 'basic_upgrade_unit'), (62, '停供' if core else '暂停', None), (98, '全息', 'ender_eye'), (134, '仓库', 'chest')]:
        center(im, label, x + 8, 78)
        key(im, x, icon, control=icon is None)
    return im


def tooltip(im):
    # Separate offline hover demonstration; never part of the base texture.
    result = Image.new('RGBA', (270, 143), '#292929')
    result.alpha_composite(im, (0, 0))
    d = ImageDraw.Draw(result)
    d.rectangle((123, 43, 267, 139), fill='#100B15', outline='#241247')
    d.rectangle((124, 44, 266, 138), outline='#542886')
    text(result, '输出方式', 130, 49, '#E2D8F1')
    text(result, '当前  自动入库', 130, 66, '#C9C3D0')
    text(result, '核心  已绑定', 130, 79, '#9FCB95')
    text(result, '点击切换输出方式', 130, 99, '#E7D18D')
    text(result, '查看物品请点下方仓库', 130, 119, '#AAA3B4')
    return result


if __name__ == '__main__':
    for name, core in [('generator', False), ('core', True)]:
        panel = build(core)
        panel.save(OUT / f'{name}-native.png')
        panel.resize((704, 448), Image.Resampling.NEAREST).save(OUT / f'{name}-preview.png')
        assert panel.size == (176, 112)
        assert panel.getextrema()[3] == (255, 255)
    hover = tooltip(build(False))
    hover.resize((1080, 572), Image.Resampling.NEAREST).save(OUT / 'generator-hover-preview.png')
    print('Created two native 176x112 panels, two 4x previews and one separate hover example. Art only.')
