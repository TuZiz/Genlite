from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
ROOT=Path(__file__).resolve().parents[3];OUT=Path(__file__).resolve().parent
font=ImageFont.truetype('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf',10)
INK='#283D2E';DIM='#4C6349';LCD='#B7C49A';AMBER='#BD6233'
def text(im,s,x,y,color=INK):
    d=ImageDraw.Draw(im);d.text((x,y-1),s,font=font,fill=color,stroke_width=0)
def center(im,s,x,width,y,color):
    w=font.getlength(s);text(im,s,x+int((width-w)/2),y,color)
for name in ['generator','core']:
    core=name=='core';im=Image.new('RGBA',(176,94));d=ImageDraw.Draw(im)
    d.rectangle((1,1,174,92),fill='#D7D7C9',outline='#42483E')
    d.line((2,2,173,2),fill='#FBFAEB');d.line((2,2,2,91),fill='#FBFAEB')
    d.line((3,91,173,91),fill='#919887');d.line((173,3,173,91),fill='#919887')
    d.rectangle((6,5,9,13),fill=AMBER)
    text(im,'物流核心' if core else '原石生成器',13,4,'#303B35')
    d.rectangle((144,4,168,14),fill='#5C6657');center(im,'2级',144,25,4,'#F4EED7')
    # One continuous green LCD surface with printed grid separators, no two cards.
    d.rectangle((5,18,170,71),fill='#5C6657',outline='#7B8370')
    d.rectangle((7,20,168,69),fill=LCD)
    d.line((8,21,167,21),fill='#93A27B')
    d.rectangle((10,24,12,26),fill=INK)
    text(im,'运行中',16,21)
    text(im,'已绑定3台' if core else '每8秒×1',112,21,DIM)
    d.line((10,32,165,32),fill='#8F9F76')
    d.line((87,36,87,65),fill='#8F9F76')
    for x in [10,100]:
        d.rectangle((x-1,38,x+16,55),outline='#8F9F76')
    fuel=Image.open(ROOT/'craftengine/genlite/resourcepack/assets/genlite/textures/item/fuel.png').convert('RGBA').resize((16,16),Image.Resampling.NEAREST)
    im.alpha_composite(fuel,(10,39))
    # The current native preview chest crop is a transparent 16px illustration.
    chest=Image.open(ROOT/'art/gui/machine-panels/generator-native.png').convert('RGBA').crop((98,36,114,52))
    # Its opaque background is replaced with LCD before compositing.
    pix=chest.load()
    for yy in range(16):
        for xx in range(16):
            if pix[xx,yy][:3] in [(234,228,213),(247,242,232),(164,154,133)]:pix[xx,yy]=(0,0,0,0)
    im.alpha_composite(chest,(100,39))
    for s,x,y,c in [
        ('共享燃料' if core else '燃料仓',30,36,INK),
        ('供能开启' if core else '本机供能',30,47,DIM),
        ('储能120' if core else '预计9个',30,58,INK),
        ('中央仓库' if core else '输出方式',120,36,INK),
        ('全岛共享' if core else '自动入库',120,47,DIM),
        ('点击查看' if core else '右键仓库',120,58,INK)]:text(im,s,x,y,c)
    # Square mechanical keys, contrasting orange primary key.
    for x,w,label,primary in [(7,49,'升级',False),(63,49,'停供' if core else '暂停',True),(119,49,'关闭',False)]:
        d.rectangle((x,76,x+w,88),fill=AMBER if primary else '#ECEBDD',outline='#666F60')
        d.line((x+1,77,x+w-1,77),fill='#ED9F63' if primary else '#FFFFFF')
        d.line((x+2,87,x+w-1,87),fill='#844B30' if primary else '#B8BEAA')
        center(im,label,x,w+1,77,'#FFF2D6' if primary else '#3D493E')
    # Two short side vent slots read as an instrument, without a decorative rivet border.
    for y in (7,10):d.line((172,y,173,y),fill='#727D68')
    im.save(OUT/f'{name}-native.png');im.resize((704,376),Image.Resampling.NEAREST).save(OUT/f'{name}-preview.png')
print('Created 2 native 176x94 panels and nearest-neighbour 4x previews; art only')
