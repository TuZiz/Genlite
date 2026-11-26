"""Native, offline concepts for the two four-row machine menus."""
from importlib.util import module_from_spec,spec_from_file_location
from io import BytesIO
from pathlib import Path
from zipfile import ZipFile
from PIL import Image,ImageDraw

OUT=Path(__file__).resolve().parent
ROOT=OUT.parents[2]


def load_script(name,folder):
    spec=spec_from_file_location(name,OUT.parent/folder/'build_preview.py')
    mod=module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


press=load_script('press','fuel-press-preview-v2')
INK=press.v1.INK
DIM=press.v1.DIM
PAPER='#DDD1BC'
EDGE='#89755F'


def label(image,value,center,top,room,color=INK):
    assert press.v1.FONT.getlength(value)+2<=room,(value,room)
    press.v1.label(image,value,center,top,color,centered=True)


def recess(draw,x,y):
    draw.rectangle((x-1,y-1,x+16,y+16),fill='#B7A892')
    draw.line((x-1,y-1,x+16,y-1),fill='#68584A')
    draw.line((x-1,y,x-1,y+15),fill='#68584A')
    draw.line((x,y+16,x+16,y+16),fill='#F6EBD6')
    draw.line((x+16,y,x+16,y+15),fill='#F6EBD6')


def card(draw, left, right):
    draw.rectangle((left,19,right,67),fill='#E8DCC5',outline='#9F8C72')
    draw.line((left+1,20,right-1,20),fill='#F7ECD7')
    draw.line((left+1,21,left+1,65),fill='#F2E5CF')
    draw.line((left+1,66,right-1,66),fill='#BDAB92')


def key(image,edges,text,primary=False):
    draw=ImageDraw.Draw(image)
    left,right=edges
    top,bottom=75,86
    fill,light,shade,ink=('#A9794F','#D9AD7F','#7B583B','#FFF0D7') if primary else (
        '#DED2BA','#F6EBD6','#AB987D',INK)
    draw.rectangle((left,top,right,bottom),fill=fill,outline='#786C5D')
    draw.line((left+1,top+1,right-1,top+1),fill=light)
    draw.line((left+1,bottom-1,right-1,bottom-1),fill=shade)
    label(image,text,(left+right+1)//2,76,right-left-1,ink)


def machine(core,icons):
    image=Image.new('RGBA',(176,186))
    image.paste(press.v1.inventory(),(0,90))
    draw=ImageDraw.Draw(image)

    draw.rectangle((0,0,175,89),fill='#C9BDA9',outline='#423C34')
    draw.line((1,1,174,1),fill='#F5E9D4')
    draw.line((1,2,1,88),fill='#F5E9D4')
    draw.line((174,2,174,89),fill='#938471')
    draw.rectangle((7,5,9,13),fill='#AB663A')
    press.v1.label(image,'物流核心' if core else '原石生成器',13,4,INK)
    draw.rectangle((75,4,99,14),fill='#B4A58C')
    label(image,'2级' if core else '1级',88,5,24,INK)
    draw.rectangle((117,4,168,14),fill='#3E513C')
    draw.rectangle((121,8,122,9),fill='#B9D58A')
    label(image,'供能开启' if core else '运行中',146,5,44,'#FAEED7')

    draw.rectangle((7,17,168,70),fill=PAPER,outline=EDGE)
    draw.line((8,18,167,18),fill='#B8A48C')
    draw.line((8,69,167,69),fill='#F5E7CF')
    card(draw,9,58)
    if core:
        card(draw,117,166)
    else:
        draw.line((115,22,115,65),fill='#B9A78D')
    for x in (26,134):
        recess(draw,x,36)
    image.alpha_composite(icons['fuel'],(26,36))
    image.alpha_composite(icons['chest' if core else 'hopper'],(134,36))
    label(image,'共享燃料' if core else '燃料仓',34,22,49)
    label(image,'中央仓库' if core else '输出方式',142,22,49)
    label(image,'128能量' if core else '可产64个',34,57,49,DIM)
    label(image,'查看库存' if core else '原地掉落',142,57,49,DIM)

    draw.rectangle((64,35,111,52),fill='#504437',outline='#7A6853')
    if core:
        label(image,'绑定设备',88,22,49)
        label(image,'3 台',88,39,44,'#E9B66D')
    else:
        label(image,'生产进度',88,22,49)
        for step in range(10):
            left=68+step*4
            draw.rectangle((left,41,left+2,46),fill='#E9B66D' if step<6 else '#806D56')
        label(image,'10秒 / 个',88,57,49,DIM)

    key(image,(7,58),'升级')
    key(image,(62,113),'停止供能' if core else '暂停',True)

    image.alpha_composite(press.eye(False).crop((0,1,17,13)),(152,75))
    press.v1.label(image,'物品栏',8,94,'#404040')
    return image


def main():
    with ZipFile(press.v1.CLIENT_JAR) as client:
        hopper=Image.open(BytesIO(client.read('assets/minecraft/textures/item/hopper.png'))).convert('RGBA')
    icons={
        'fuel':press.v1.load_icon(ROOT/'craftengine/genlite/resourcepack/assets/genlite/textures/item/fuel.png'),
        'chest':press.v1.load_icon(OUT.parent/'console-preview-v1/chest-reference.png'),
        'hopper':hopper.resize((16,16),Image.Resampling.NEAREST),
    }
    compare=Image.new('RGB',(384,202),'#282722')
    for x,name,core in ((8,'generator',False),(200,'collector',True)):
        preview=machine(core,icons)
        assert preview.size==(176,186)
        assert preview.crop((4,0,172,183)).getchannel('A').getextrema()==(255,255)
        preview.save(OUT/f'{name}-native.png')
        compare.paste(preview,(x,8),preview)
    compare.resize((1152,606),Image.Resampling.NEAREST).save(OUT/'preview.png')


if __name__=='__main__':
    main()
