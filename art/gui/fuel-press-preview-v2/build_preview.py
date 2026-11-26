"""Export the original three-row press design with a footer eye switch."""
from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path
from PIL import Image, ImageDraw

OUT=Path(__file__).resolve().parent
ROOT=OUT.parents[2]
PACK=ROOT/'craftengine/genlite'
SPEC=spec_from_file_location('v1',OUT.parent/'fuel-press-preview-v1/build_preview.py')
v1=module_from_spec(SPEC)
SPEC.loader.exec_module(v1)
BASE=0x106200


def eye(hidden):
    image=Image.new('RGBA',(17,13))
    draw=ImageDraw.Draw(image)
    face='#A79278' if hidden else '#DED2BA'
    ink='#42372D' if hidden else '#425443'
    draw.rectangle((0,0,16,12),outline='#786C5D',fill=face)
    draw.line((1,1,15,1),fill='#F1E4CA')
    draw.polygon([(2,6),(5,3),(11,3),(14,6),(11,9),(5,9)],outline=ink)
    draw.rectangle((7,5,9,7),fill=ink)
    if hidden:
        draw.line((4,10,12,2),fill='#785040',width=2)
    return image


def frames():
    empty=Image.new('RGBA',(16,16))
    inventory=v1.inventory()
    for i in range(1,36):
        pressing=i<=30
        base=v1.panel(pressing,empty,empty,inventory).crop((0,0,176,72))
        draw=ImageDraw.Draw(base)
        for x in (26,134):
            draw.rectangle((x,36,x+15,51),fill='#B7A892')
        # Clear only the countdown lane. The output label begins at x121.
        draw.rectangle((60,20,115,33),fill='#DDD1BC')
        draw.rectangle((7,57,150,70),fill='#C9BDA9')
        v1.label(base,'3 稻草 · 30 秒 → 2 燃料',78,60,v1.DIM,centered=True)
        if pressing:
            v1.label(base,f'剩余 {i} 秒',88,22,v1.INK,centered=True)
            for step in range(10):
                x=67+step*4
                draw.rectangle((x,41,x+2,46),fill='#E9B66D' if step < (30-i)//3 else '#806D56')
        else:
            status='待投料' if i<=33 else '成品满' if i==34 else '已暂停'
            detail=f'还差 {i-30} 份' if i<=33 else '暂停压制' if i==34 else '等待运行'
            draw.rectangle((134,5,167,13),fill='#4F4940')
            v1.label(base,status,152,5,'#FAEED7',centered=True)
            v1.label(base,detail,88,22,v1.INK,centered=True)
        yield i,base


def main():
    folder=PACK/'resourcepack/assets/genlite/textures/font/fuel_press'
    entries=["# 三行燃料压制界面。独立眼睛字形位于零起算第 26 格。","'schema-version': 1","'images':"]
    def emit(index,image,filename,asc):
        image.save(folder/f'{filename}.png')
        entries.extend((f"  'genlite:fuel_press_{filename}':",f"    'height': {image.height}",f"    'ascent': {asc}",
            "    'font': 'minecraft:default'",f"    'file': 'genlite:font/fuel_press/{filename}.png'",
            f"    'char': '{chr(BASE+index)}'"))
    for i,base in frames():
        emit(i,base,f'frame_{i}',13)
    emit(36,eye(False),'eye_on',13-57)
    emit(37,eye(True),'eye_off',13-57)
    (PACK/'configuration/界面/燃料压制机.yml').write_text('\n'.join(entries)+'\n',encoding='utf8')

    straw=v1.load_icon(ROOT.parent/'NextDoorFarm/deployment/craftengine/nextdoorfarm/resourcepack/assets/nextdoorfarm/textures/item/golden_rice_harvest.png')
    fuel=v1.load_icon(PACK/'resourcepack/assets/genlite/textures/item/fuel.png')
    sheet=Image.new('RGB',(384,184),'#282722')
    for x,i,hidden in ((8,18,False),(200,34,True)):
        canvas=v1.panel(i==18,straw,fuel,v1.inventory())
        canvas.paste(Image.open(folder/f'frame_{i}.png'),(0,0))
        canvas.alpha_composite(eye(hidden),(152,57))
        canvas.alpha_composite(straw,(26,36))
        canvas.alpha_composite(fuel,(134,36))
        draw=ImageDraw.Draw(canvas)
        if i==34:
            v1.label(canvas,'64',140,45,'#2D281F')
            v1.label(canvas,'64',139,44,'#FFFDF7')
        else:
            v1.item_count(draw,38,46,'6')
            v1.item_count(draw,146,46,'2')
        sheet.paste(canvas,(x,8),canvas)
    sheet.resize((1152,552),Image.Resampling.NEAREST).save(OUT/'preview.png')


if __name__=='__main__':
    main()
