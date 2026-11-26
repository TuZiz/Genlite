"""Art-only five-row workbench composition on a native 176x112 pixel grid."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT=Path(__file__).resolve().parents[3]
OUT=Path(__file__).resolve().parent
FONT=ImageFont.truetype('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf',10)
BASE=FONT.getbbox('国')[1]
C=dict(ink='#35453F',dim='#758179',teal='#447C70',amber='#A56D38')


def text(im,value,x,y,color='ink'):
    mask=Image.new('1',(int(FONT.getlength(value))+2,11))
    ImageDraw.Draw(mask).text((0,-BASE),value,font=FONT,fill=1)
    im.paste(C.get(color,color),(x,y),mask)


def centered(im,value,cx,y,color='ink'):
    text(im,value,round(cx-FONT.getlength(value)/2),y,color)


def model_icon(core):
    path=ROOT/('art/collector-model-preview.png' if core else 'art/generator-models-preview.png')
    source=Image.open(path).convert('RGBA')
    box=(193,188,420,390) if core else (70,220,426,515)
    crop=source.crop(box)
    for y in range(crop.height):
        for x in range(crop.width):
            r,g,b,a=crop.getpixel((x,y))
            if min(r,g,b)>220 and max(r,g,b)-min(r,g,b)<30:
                crop.putpixel((x,y),(0,0,0,0))
    crop.thumbnail((16,16),Image.Resampling.NEAREST)
    icon=Image.new('RGBA',(16,16));icon.alpha_composite(crop,((16-crop.width)//2,(16-crop.height)//2))
    return icon


def button(im,x,label):
    d=ImageDraw.Draw(im)
    d.rectangle((x,95,x+50,107),fill='#DADFD5',outline='#9BA89B')
    d.line((x+1,96,x+49,96),fill='#F8FAF2')
    d.line((x+1,106,x+49,106),fill='#B7C1B3')
    centered(im,label,x+25,97,'#435D51')


def build(core=False):
    im=Image.new('RGBA',(176,112));d=ImageDraw.Draw(im)
    d.rectangle((1,1,174,110),fill='#E3DED2',outline='#49574F')
    d.line((2,2,173,2),fill='#F9F6ED');d.line((2,3,2,109),fill='#F9F6ED')
    d.line((3,109,173,109),fill='#B6BEAE')
    d.rectangle((4,4,171,16),fill='#354C46')
    text(im,'物流核心' if core else '原石生成器',9,6,'#F2F1E6')
    text(im,'2级',147,6,'#AFCDC0')
    d.rectangle((8,26,10,28),fill=C['teal' if core else 'amber'])
    text(im,'供能开启' if core else '缺少燃料',15,23,'teal' if core else 'amber')
    if not core:text(im,'1个/8秒',79,23,'dim')
    d.polygon([(134,27),(137,24),(141,24),(144,27),(141,30),(137,30)],outline='#78877A')
    d.rectangle((138,26,140,28),fill='#78877A')
    d.line((156,24,162,30),fill='#78877A');d.line((162,24,156,30),fill='#78877A')

    # A quiet inset workspace, with two actionable bays and an unboxed machine in the middle.
    d.rectangle((6,36,169,90),fill='#F4F1E9')
    d.line((6,36,169,36),fill='#C5CABD')
    d.rectangle((8,38,60,88),fill='#ECE9DF')
    d.rectangle((116,38,168,88),fill='#E8EDE4')
    centered(im,'共享燃料' if core else '燃料仓',34,40,'dim')
    centered(im,'核心' if core else '机器',88,40,'dim')
    centered(im,'中央仓库' if core else '输出方式',142,40,'dim')
    # Every icon is one native slot, aligned with inventory columns 1,4,7.
    for x in (26,80,134):
        d.rectangle((x-1,53,x+16,70),fill='#D4DCD0',outline='#ABB9A9')
        d.line((x,54,x+15,54),fill='#BECBB9')
    fuel=Image.open(ROOT/'craftengine/genlite/resourcepack/assets/genlite/textures/item/fuel.png').convert('RGBA').resize((16,16),Image.Resampling.NEAREST)
    chest=Image.open(ROOT/'art/gui/console-preview-v1/chest-reference.png').convert('RGBA')
    for icon,point in [(fuel,(26,54)),(model_icon(core),(80,54)),(chest,(134,54))]:im.alpha_composite(icon,point)
    # Dotted relations, rather than a progress meter or additional controls.
    for x in (64,68,106,110):d.rectangle((x,61,x+1,62),fill='#A7B6A6')
    centered(im,'储能120' if core else '预计0个',34,76,'teal' if core else 'amber')
    centered(im,'6台设备' if core else '未绑定',88,76,'dim')
    centered(im,'查看物品' if core else '原地掉落',142,76,'teal')
    d.line((19,87,49,87),fill='#83A598' if core else '#C59961')
    d.line((127,87,157,87),fill='#83A598')
    button(im,8,'升级')
    button(im,116,'停供' if core else '停用')
    return im


if __name__=='__main__':
    for name,core in [('generator',False),('core',True)]:
        im=build(core)
        im.save(OUT/f'{name}-native.png')
        im.resize((880,560),Image.Resampling.NEAREST).save(OUT/f'{name}-preview.png')
    print('Created two 176x112 workbench panels and 5x previews; art only')
