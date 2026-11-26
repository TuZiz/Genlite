"""Revise the existing native layout only; keep all outputs in this art directory."""
from pathlib import Path
import importlib.util
from PIL import Image, ImageDraw

OUT=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('console_v1',OUT.parent/'console-preview-v1/build_preview.py')
base=importlib.util.module_from_spec(spec)
spec.loader.exec_module(base)


def button(im,x,label):
    d=ImageDraw.Draw(im)
    # Four native slots per button, with one empty slot between the actions.
    d.rectangle((x-1,76,x+70,89),fill='#354149',outline='#172026')
    d.line((x,77,x+69,77),fill='#56646C')
    d.line((x,88,x+69,88),fill='#263038')
    base.centered(im,label,x-1,78,72,'#C6D3D5')


def build(core=False):
    im=base.build(core)
    d=ImageDraw.Draw(im)
    # Remove all three old footer buttons, including the duplicated fuel action.
    d.rectangle((6,74,170,90),fill=base.COLORS['bg'])
    button(im,8,'升级')
    button(im,98,'停供' if core else '停用')
    # Promote the fuel row itself as the sole entry; other surface colors remain calm.
    accent='#689F93' if core else '#C99D61'
    d.rectangle((6,35,169,52),outline=accent)
    d.line((159,41,162,44,159,47),fill=accent)
    # Repaint the row label in the readable foreground without changing the text.
    d.rectangle((27,37,90,50),fill=base.COLORS['row'])
    base.text(im,'共享燃料' if core else '本机燃料',30,39,'text')
    return im


if __name__=='__main__':
    for name,core in [('generator',False),('core',True)]:
        im=build(core)
        assert im.size==(176,94) and im.mode=='RGBA'
        im.save(OUT/f'{name}-native.png')
        im.resize((880,470),Image.Resampling.NEAREST).save(OUT/f'{name}-preview.png')
    print('2 native panels and 2 nearest-neighbour previews; no production files changed')
