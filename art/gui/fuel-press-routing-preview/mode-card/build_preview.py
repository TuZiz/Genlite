from importlib.util import module_from_spec,spec_from_file_location
from pathlib import Path
from PIL import Image,ImageDraw

OUT=Path(__file__).resolve().parent
SPEC=spec_from_file_location('routing',OUT.parent/'build_preview.py')
routing=module_from_spec(SPEC)
SPEC.loader.exec_module(routing)
base=routing.base


def card(draw,rect,fill):
    left,top,right,bottom=rect
    draw.rectangle(rect,fill=fill,outline='#786C5D')
    draw.line((left+1,top+1,right-1,top+1),fill='#FAEED7')
    draw.line((left+1,bottom-1,right-1,bottom-1),fill='#A99376')


def switching_arrow(draw,x,y,color):
    # One arrow wraps around to communicate a single cycle action.
    draw.line([(x+1,y+3),(x+1,y+2),(x+3,y),(x+6,y),(x+8,y+2),(x+8,y+5)],fill=color)
    draw.line([(x+5,y+3),(x+8,y+6),(x+10,y+4)],fill=color)
    draw.line([(x+6,y+8),(x+3,y+8),(x+1,y+6),(x+1,y+5)],fill=color)


def paint(mode):
    bound_output=mode=='core'
    path=OUT.parent/('bound-native.png' if bound_output else 'local-native.png')
    with Image.open(path) as source:
        image=source.convert('RGBA')
    draw=ImageDraw.Draw(image)
    draw.rectangle((6,73,170,88),fill='#C9BDA9')
    card(draw,(7,73,149,88),'#E1D4BA' if not bound_output else '#D5DEC0')
    routing.place(image,'模式',13,76,35,'#6D5C4D')
    draw.line((39,76,39,85),fill='#A99376')
    current='核心燃料仓' if bound_output else '本机暂存'
    ink='#344E37' if bound_output else '#4A382C'
    base.label(image,current,84,76,ink,centered=True)
    switching_arrow(draw,132,77,ink)
    image.alpha_composite(routing.press.eye(False),(152,75))
    return image


def main():
    sheet=Image.new('RGB',(384,202),'#282722')
    for x,mode in ((8,'local'),(200,'core')):
        image=paint(mode)
        assert image.size==(176,186)
        assert image.crop((0,108,176,186)).tobytes()==base.inventory().crop((0,18,176,96)).tobytes()
        image.save(OUT/f'{mode}-native.png')
        sheet.paste(image,(x,8),image)
    sheet.resize((1152,606),Image.Resampling.NEAREST).save(OUT/'preview.png')


if __name__=='__main__':
    main()
