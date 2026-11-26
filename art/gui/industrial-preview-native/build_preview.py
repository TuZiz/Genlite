from pathlib import Path
from PIL import Image, ImageDraw
ROOT=Path(__file__).resolve().parents[3]
OUT=Path(__file__).resolve().parent
palette={'#DFD8C8':'#303B49','#554D40':'#121A24','#F5F0DF':'#728091','#C5BAA1':'#455465','#B6AD9B':'#151F2C','#EAE4D5':'#202B38','#A49A85':'#121C28','#F7F2E8':'#566476','#EEE8D7':'#3B4858','#B29B69':'#17212D','#FCF7E9':'#758294','#423B32':'#E0E7E8','#8C7141':'#E2B762','#347C75':'#59CBB7','#666154':'#A4B2C0','#6C665B':'#A4B2C0','#5E6C5A':'#D1DCE4','#965C47':'#DF8B82'}
def rgba(s):return tuple(bytes.fromhex(s[1:]))+(255,)
palette={rgba(k):rgba(v) for k,v in palette.items()}
for name in ['generator','core']:
    src=Image.open(ROOT/f'art/gui/machine-panels/{name}-native.png').convert('RGBA')
    assert src.size==(176,94)
    im=Image.new('RGBA',src.size);im.putdata([palette.get(p,p) for p in src.getdata()])
    d=ImageDraw.Draw(im)
    # Bevelled metal skin: all coordinates stay within the existing upper container.
    d.line((5,18,170,18),fill='#556373')
    for x,y in [(4,4),(169,4),(4,86),(169,86)]:
        d.rectangle((x,y,x+2,y+2),fill='#141E2A');d.point((x,y),fill='#9DAAB5');d.point((x+1,y+1),fill='#556576')
    for x in (8,62,116):
        d.line((x+1,88,x+50,88),fill='#263241')
    # Teal primary key, preserving pixel glyphs and the exact 3-slot click surface.
    for y in range(77,88):
        for x in range(63,113):
            if im.getpixel((x,y))==rgba('#3B4858'):im.putpixel((x,y),rgba('#20514F'))
    d.line((63,76,112,76),fill='#59CBB7')
    im.save(OUT/f'{name}-native.png')
    im.resize((704,376),Image.Resampling.NEAREST).save(OUT/f'{name}-game-preview.png')
print('2 native 176x94 panels; 4x nearest-neighbour previews; art-only outputs')
