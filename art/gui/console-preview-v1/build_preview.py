"""Art-only native chest console previews; never writes runtime assets or config."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[3]
OUT = Path(__file__).resolve().parent
FONT = ImageFont.truetype('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf', 10)
BASELINE = FONT.getbbox('国')[1]
COLORS = dict(bg='#232B32', edge='#10171C', rim='#56616A', row='#2C363E',
              text='#E2E8E7', dim='#98A8AE', teal='#79C9B8', amber='#E2B16F')


def text(im, value, x, y, color='text'):
    width = int(FONT.getlength(value)) + 2
    mask = Image.new('1', (width, 11))
    ImageDraw.Draw(mask).text((0, -BASELINE), value, font=FONT, fill=1)
    im.paste(COLORS.get(color, color), (x, y), mask)


def centered(im, value, x, y, width, color='text'):
    text(im, value, x + (width - int(FONT.getlength(value))) // 2, y, color)


def button(im, x, label, primary=False):
    d = ImageDraw.Draw(im)
    d.rectangle((x, 76, x+51, 89), fill='#315C56' if primary else '#354149', outline='#172026')
    d.line((x+1, 77, x+50, 77), fill='#69AB9E' if primary else '#56646C')
    d.line((x+1, 88, x+50, 88), fill='#24453F' if primary else '#263038')
    centered(im, label, x, 78, 52, '#EFF7F3' if primary else '#BECCCf')


def chest_icon():
    # Actual chest appearance extracted from the user's reference screenshot; preview only.
    return Image.open(OUT/'chest-reference.png').convert('RGBA')


def build(core=False):
    im = Image.new('RGBA', (176,94))
    d = ImageDraw.Draw(im)
    d.rectangle((1,1,174,92), fill=COLORS['bg'], outline=COLORS['edge'])
    d.line((2,2,173,2), fill=COLORS['rim'])
    d.line((2,3,2,91), fill='#404C55')
    d.line((3,91,173,91), fill='#151D23')
    d.rectangle((7,6,9,12), fill=COLORS['teal'])
    text(im, '物流核心' if core else '原石生成器', 14, 5)
    d.rectangle((144,4,168,14), fill='#354149')
    centered(im, '2级', 144, 5, 25, 'dim')
    d.line((7,18,168,18), fill='#3B4851')

    # First actual inventory row: two small real-slot targets at columns 7/8.
    state_color = 'teal' if core else 'amber'
    d.rectangle((8,25,10,27), fill=COLORS[state_color])
    text(im, '供能开启' if core else '缺少燃料', 15,22,state_color)
    text(im, '已绑定6台' if core else '1个/8秒', 76,22,'dim')
    d.polygon([(134,26),(137,23),(141,23),(144,26),(141,29),(137,29)], outline='#98A8AE')
    d.rectangle((138,25,140,27), fill='#98A8AE')
    d.line((156,23,162,29), fill='#98A8AE')
    d.line((162,23,156,29), fill='#98A8AE')

    # Two calm full-width rows: title / current value / action arrow, no text stacks.
    for top in (35,53):
        d.rectangle((6,top,169,top+17), fill=COLORS['row'])
        d.line((7,top,168,top), fill='#3E4B53')
        d.line((7,top+17,168,top+17), fill='#1A242B')
        d.rectangle((7,top+1,24,top+16), fill='#222D35')
        d.line((159,top+6,162,top+9,159,top+12), fill='#7A979A', width=1)
    fuel=Image.open(ROOT/'craftengine/genlite/resourcepack/assets/genlite/textures/item/fuel.png').convert('RGBA').resize((16,16),Image.Resampling.NEAREST)
    im.alpha_composite(fuel,(8,36))
    im.alpha_composite(chest_icon(),(8,54))
    text(im,'共享燃料' if core else '本机燃料',30,39,'dim')
    text(im,'储能120' if core else '预计0个',96,39,'text' if core else 'amber')
    text(im,'中央仓库' if core else '输出方式',30,57,'dim')
    text(im,'查看物品' if core else '原地掉落',96,57,'teal')
    button(im,7,'添加燃料',True)
    button(im,62,'升级')
    button(im,117,'停供' if core else '停用')
    return im


if __name__=='__main__':
    for name,core in [('generator',False),('core',True)]:
        image=build(core)
        image.save(OUT/f'{name}-native.png')
        image.resize((880,470),Image.Resampling.NEAREST).save(OUT/f'{name}-preview.png')
    print('Created 2 native 176x94 panels + 5x previews; art-only, no runtime mutation')
