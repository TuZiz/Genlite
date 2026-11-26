"""Native 4-row routing preview using the shipped fuel press panel and icons."""
from importlib.util import module_from_spec,spec_from_file_location
from pathlib import Path
from PIL import Image,ImageDraw

OUT=Path(__file__).resolve().parent
ROOT=OUT.parents[2]
SPEC=spec_from_file_location('press',OUT.parent/'fuel-press-preview-v2/build_preview.py')
press=module_from_spec(SPEC)
SPEC.loader.exec_module(press)
base=press.v1
PACK=ROOT/'craftengine/genlite/resourcepack/assets/genlite'


def place(im,value,x,y,right,color):
    assert x+int(base.FONT.getlength(value))+2<=right,(value,x,right)
    base.label(im,value,x,y,color)


def route(im,bound):
    draw=ImageDraw.Draw(im)
    draw.rectangle((0,71,175,89),fill='#C9BDA9')
    draw.line((0,71,0,89),fill='#423C34')
    draw.line((1,71,1,88),fill='#F5E9D4')
    draw.line((174,71,174,88),fill='#938471')
    draw.line((175,71,175,89),fill='#423C34')
    draw.line((1,89,174,89),fill='#423C34')
    # Replace the previous separator with a low-contrast line above the route controls.
    draw.line((7,71,168,71),fill='#A8967D')
    draw.rectangle((7,74,96,87),fill='#DED1B9',outline='#9F8B73')
    draw.line((8,75,95,75),fill='#F5E8D1')
    place(im,'去向',11,76,35,'#65564A')
    place(im,'核心燃料仓' if bound else '本机暂存',37,76,94,'#34533B' if bound else '#584435')
    action='解除绑定' if bound else '绑定核心'
    draw.rectangle((98,74,149,87),fill='#E3D6BC' if bound else '#A9794F',outline='#786C5D')
    draw.line((99,75,148,75),fill='#F7EBD4' if bound else '#DDB182')
    draw.line((99,86,148,86),fill='#AB987D' if bound else '#795536')
    base.label(im,action,124,76,base.INK if bound else '#FFF0D7',centered=True)
    im.alpha_composite(press.eye(False),(152,75))


def main():
    frame=PACK/'textures/font/fuel_press/frame_18.png'
    straw=base.load_icon(ROOT.parent/'NextDoorFarm/deployment/craftengine/nextdoorfarm/resourcepack/assets/nextdoorfarm/textures/item/golden_rice_harvest.png')
    fuel=base.load_icon(PACK/'textures/item/fuel.png')
    backpack=base.inventory()
    sheet=Image.new('RGB',(384,202),'#282722')
    for x,bound in ((8,False),(200,True)):
        im=Image.new('RGBA',(176,186))
        im.paste(backpack,(0,90))
        with Image.open(frame) as pnl:
            im.paste(pnl,(0,0))
        im.alpha_composite(straw,(26,36))
        draw=ImageDraw.Draw(im)
        base.item_count(draw,38,46,'6')
        if not bound:
            im.alpha_composite(fuel,(134,36))
            base.item_count(draw,146,46,'2')
        draw.rectangle((8,58,168,69),fill='#C9BDA9')
        base.label(im,'3 稻草 · 30 秒 → 2 燃料',88,60,base.DIM,centered=True)
        route(im,bound)
        base.label(im,'物品栏',8,94,'#404040')
        assert im.crop((0,108,176,186)).tobytes()==backpack.crop((0,18,176,96)).tobytes()
        assert im.crop((3,0,173,181)).getchannel('A').getextrema()==(255,255)
        im.save(OUT/('bound-native.png' if bound else 'local-native.png'))
        sheet.paste(im,(x,8),im)
    sheet.resize((1152,606),Image.Resampling.NEAREST).save(OUT/'preview.png')


if __name__=='__main__':
    main()
