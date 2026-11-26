"""Native reconstruction of the V5 wide-card machine concept."""
from importlib.util import module_from_spec,spec_from_file_location
from pathlib import Path
from PIL import Image, ImageDraw

HERE=Path(__file__).resolve().parent
PARENT=HERE.parent
SPEC=spec_from_file_location('previous',PARENT/'build_preview.py')
previous=module_from_spec(SPEC)
SPEC.loader.exec_module(previous)
ROOT=previous.ROOT
base=previous.press.v1
ink=base.INK
dim=base.DIM
copper='#84532E'


def checked_text(image,value,x,y,right,color=ink):
    width=int(base.FONT.getlength(value))+2
    assert x>=0 and x+width<=right,(value,x,width,right)
    base.label(image,value,x,y,color)


def control_card(image,left,right,item,title,value):
    draw=ImageDraw.Draw(image)
    draw.rectangle((left,18,right,52),fill='#DFCDB3',outline='#87745E')
    draw.line((left+1,19,right-1,19),fill='#F5E7CF')
    draw.line((left+1,20,left+1,50),fill='#EEDDC0')
    draw.line((left+1,51,right-1,51),fill='#A89276')
    text_left=left+25 if item else left+8
    text_right=right-4 if item else right-18
    checked_text(image,title,text_left,24,text_right)
    checked_text(image,value,text_left,37,text_right,copper if item is None else dim)
    if item:
        # Preview and production use this asset at a native 16px scale. The card shape owns the hit.
        image.alpha_composite(item,(left+6,27))
    else:
        x=right-12
        draw.line((x-1,30,x+2,30),fill=copper)
        draw.line((x+3,31,x+4,32),fill=copper)
        draw.line((x+5,33,x+5,36),fill=copper)
        draw.line((x+2,34,x+5,37),fill=copper)
        draw.line((x+5,37,x+8,34),fill=copper)
        draw.line((x-2,38,x+2,38),fill=copper)
        draw.line((x-5,36,x-3,38),fill=copper)
        draw.line((x-5,33,x-5,36),fill=copper)


def status_strip(image,core):
    draw=ImageDraw.Draw(image)
    draw.rectangle((7,56,168,69),fill='#DFD3BE',outline='#9D8A72')
    draw.line((8,57,167,57),fill='#C6B498')
    draw.line((8,68,167,68),fill='#F2E5CD')
    if core:
        checked_text(image,'已绑定',57,58,90)
        checked_text(image,'3',94,58,103,copper)
        checked_text(image,'台',103,58,116)
    else:
        checked_text(image,'原石 ×1 / 10秒',13,58,102)
        draw.rectangle((105,59,162,66),fill='#574839',outline='#7F6C56')
        for index in range(10):
            x=108+index*5
            draw.rectangle((x,61,x+3,64),fill='#E7B16D' if index<6 else '#847158')


def machine(core,icons):
    image=Image.new('RGBA',(176,186))
    image.paste(base.inventory(),(0,90))
    draw=ImageDraw.Draw(image)
    draw.rectangle((0,0,175,89),fill='#C9BDA9',outline='#423C34')
    draw.line((1,1,174,1),fill='#F5E9D4')
    draw.line((1,2,1,88),fill='#F5E9D4')
    draw.line((174,2,174,88),fill='#938471')
    draw.rectangle((7,5,9,13),fill='#AB663A')
    checked_text(image,'物流核心' if core else '原石生成器',13,4,70)
    draw.rectangle((75,4,99,14),fill='#B4A58C')
    previous.label(image,'2级' if core else '1级',88,5,24,ink)
    draw.rectangle((117,4,168,14),fill='#3E513C')
    draw.rectangle((121,8,122,9),fill='#B9D58A')
    previous.label(image,'供能开启' if core else '运行中',146,5,44,'#FAEED7')

    control_card(image,7,78,icons['fuel'],'共享燃料' if core else '燃料仓','128能量' if core else '可产64个')
    if core:
        control_card(image,97,168,icons['chest'],'中央仓库','查看库存')
    else:
        control_card(image,97,168,None,'输出方式','原地掉落')
    status_strip(image,core)

    previous.key(image,(7,58),'升级')
    previous.key(image,(62,113),'停止供能' if core else '暂停',True)
    image.alpha_composite(previous.press.eye(False).crop((0,1,17,13)),(152,75))
    checked_text(image,'物品栏',8,94,45,'#404040')
    return image


def main():
    icons={
        'fuel':base.load_icon(ROOT/'craftengine/genlite/resourcepack/assets/genlite/textures/item/fuel.png'),
        'chest':base.load_icon(PARENT.parent/'console-preview-v1/chest-reference.png'),
    }
    layout=('FFFF OOOO','FFFF OOOO','DDDDDDDDD','UUUPPP  H')
    assert all(len(row)==9 for row in layout)
    comparison=Image.new('RGB',(384,202),'#282722')
    for x,name,core in ((8,'generator',False),(200,'collector',True)):
        image=machine(core,icons)
        assert image.size==(176,186)
        assert image.crop((4,0,172,183)).getchannel('A').getextrema()==(255,255)
        assert image.crop((0,105,176,186)).tobytes()==base.inventory().crop((0,15,176,96)).tobytes()
        image.save(HERE/f'{name}-native.png')
        comparison.paste(image,(x,8),image)
    comparison.resize((1152,606),Image.Resampling.NEAREST).save(HERE/'preview.png')


if __name__=='__main__':
    main()
