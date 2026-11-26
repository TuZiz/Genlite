"""Preview only: extend the existing native pixel UI system, never touch runtime resources."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import json

OUT=Path(__file__).resolve().parent
ROOT=OUT.parents[3]
FONT=Path('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf')
ICONS=ROOT/'craftengine/genlite/resourcepack/assets/genlite/textures/item'
DATA=[('fuel','普通燃料','12,800'),('mechanical_parts','铁片','2,468'),
      ('copper_coil','铜丝','1,536'),('gear','铁环','384'),
      ('machine_frame','铁架','96'),('storage_module','木箱','128')]
DIGITS={
'0':['0110','1001','1001','1001','1001','1001','0110'],
'1':['0010','0110','0010','0010','0010','0010','0111'],
'2':['0110','1001','0001','0010','0100','1000','1111'],
'3':['1110','0001','0001','0110','0001','0001','1110'],
'4':['1001','1001','1001','1111','0001','0001','0001'],
'5':['1111','1000','1000','1110','0001','0001','1110'],
'6':['0110','1000','1000','1110','1001','1001','0110'],
'7':['1111','0001','0001','0010','0100','0100','0100'],
'8':['0110','1001','1001','0110','1001','1001','0110'],
'9':['0110','1001','1001','0111','0001','0001','0110'],
',':['0','0','0','0','0','1','1'],
'/':['0001','0001','0010','0010','0100','1000','1000']}
font=ImageFont.truetype(str(FONT),10)

def ink(text):
    left,top,right,bottom=font.getbbox(text)
    mask=Image.new('1',(max(1,right-left),10))
    ImageDraw.Draw(mask).text((-left,-top),text,font=font,fill=1)
    bbox=mask.getbbox()
    return mask.crop((0,0,bbox[2],10)) if bbox else mask

def render(entries,key):
    im=Image.new('RGB',(176,222),'#c6c6c6');d=ImageDraw.Draw(im)
    checks=[]
    def box(x,y,w,h,c): d.rectangle((x,y,x+w-1,y+h-1),fill=c)
    def text(x,y,value,c='#dbe0dc'):
        mask=ink(value);im.paste(c,(x,y,x+mask.width,y+mask.height),mask)
        checks.append({'text':value,'bounds':[x,y,x+mask.width,y+10]})
    def number(x,y,value,c='#e8c780'):
        for char in value:
            rows=DIGITS[char]
            for yy,row in enumerate(rows):
                for xx,pixel in enumerate(row):
                    if pixel=='1': box(x+xx,y+yy,1,1,c)
            x+=len(rows[0])+1
        return x
    # One aligned frame, using native pixels rather than scaling a drawing down.
    box(0,0,176,128,'#282d2d');box(1,1,174,126,'#74807b')
    box(2,2,172,124,'#202827');box(3,3,170,122,'#303b37')
    box(4,4,168,120,'#26312d')
    box(4,4,168,12,'#202a27');box(5,16,166,1,'#8f7950')
    text(8,5,'中央仓库','#e5cc97')
    number(137,7,'12/45' if len(entries)>1 else '1/45','#aebdb3')
    # Small corner brackets carry the metal/gold theme without drawing large boxes.
    for x in (3,169):
        box(x,3,4,1,'#b79a61');box(x,124,4,1,'#b79a61')
    box(88,22,1,85,'#3a4940')
    for y in (46,82):
        box(8,y,73,1,'#435044');box(97,y,71,1,'#435044')
    for index,(asset,name,count) in enumerate(entries):
        col,row=index%2,index//2
        x,y=8+col*90,18+row*36
        sprite=Image.open(ICONS/(asset+'.png')).convert('RGBA').resize((16,16),Image.Resampling.NEAREST)
        im.paste(sprite,(x,y+3),sprite)
        text(x+22,y+1,name)
        end=number(x+22,y+14,count)
        assert end<=x+72,(asset,count,end)
        assert ink(name).width<=50,(asset,name)
    # Quiet footer. Direct access means the old manager is a secondary text entry.
    box(5,112,166,1,'#59624b')
    box(5,113,166,11,'#202a27')
    for x,direction,enabled in ((12,-1,False),(67,1,len(entries)>1)):
        color='#d6c499' if enabled else '#647367'
        for offset in range(4):
            xx=x+(3-offset if direction<0 else offset)
            box(xx,116+offset,1,1,color);box(xx,122-offset,1,1,color)
    number(32,116,'1/2' if len(entries)>1 else '1/1','#b9c7b9')
    text(107,114,'全局仓库','#a9b9ac')
    d.line((158,116,163,121),fill='#b99380',width=1)
    d.line((163,116,158,121),fill='#b99380',width=1)
    # Reuse the unchanged vanilla inventory region from the established preview.
    vanilla=Image.open(OUT.parent/'warehouse-page-1.png').convert('RGB')
    vanilla=vanilla.resize((352,444),Image.Resampling.NEAREST).crop((0,256,352,444))
    vanilla=vanilla.resize((176,94),Image.Resampling.NEAREST)
    im.paste(vanilla,(0,128))
    # Re-letter only the mockup caption at native resolution; its prior 2x preview
    # used a 12px font which loses strokes when reduced. No client texture changes.
    box(6,128,60,11,'#c6c6c6');text(8,128,'物品栏','#404040')
    im.resize((704,888),Image.Resampling.NEAREST).save(OUT/(key+'.png'))
    im.crop((0,0,176,128)).resize((704,512),Image.Resampling.NEAREST).save(OUT/(key+'-panel.png'))
    return checks

report={'full':render(DATA,'warehouse-list-full'),'sparse':render([('fuel','普通燃料','103')],'warehouse-list-sparse'),
        'logical_size':[176,222],'upper_size':[176,128],'scale':4,
        'runtime_modified':False,'inventory_source':'unchanged existing vanilla preview',
        'status':'preview; no in-game validation'}
(OUT/'verification.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
print('Created full/sparse list previews; runtime resources untouched.')
