"""Native pixel UI mockup; never reads or writes runtime plugin configuration."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import base64, json

ROOT = Path(__file__).resolve().parents[3]
OUT = Path(__file__).resolve().parent
FONT = Path('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf')
ICONS = ROOT/'craftengine/genlite/resourcepack/assets/genlite/textures/item'
DATA = [
    ('fuel', '普通燃料', '普通燃料[煤炭级]', 12800),
    ('mechanical_parts', '铁片', '铁片', 2468),
    ('copper_coil', '铜丝', '铜丝', 1536),
    ('gear', '铁环', '铁环', 384),
    ('machine_frame', '铁架', '铁架', 96),
    ('storage_module', '木箱', '木箱', 128),
    ('energy_cell', '能量石', '能量石', 2048),
    ('mana_shard', '魔力碎片', '魔力碎片', 720),
    ('ancient_core', '远古核心', '远古核心', 24),
    ('industrial_chip', '晶片', '晶片', 256),
    ('refined_alloy', '合金', '合金', 10240),
    ('basic_upgrade_unit', '升级单元', '初级升级单元', 64),
]

DIGITS = {
    '0': ['0110','1001','1001','1001','1001','1001','0110'],
    '1': ['0010','0110','0010','0010','0010','0010','0111'],
    '2': ['0110','1001','0001','0010','0100','1000','1111'],
    '3': ['1110','0001','0001','0110','0001','0001','1110'],
    '4': ['1001','1001','1001','1111','0001','0001','0001'],
    '5': ['1111','1000','1000','1110','0001','0001','1110'],
    '6': ['0110','1000','1000','1110','1001','1001','0110'],
    '7': ['1111','0001','0001','0010','0100','0100','0100'],
    '8': ['0110','1001','1001','0110','1001','1001','0110'],
    '9': ['0110','1001','1001','0111','0001','0001','0110'],
    ',': ['0','0','0','0','0','1','1'],
    '/': ['0001','0001','0010','0010','0100','1000','1000'],
    ' ': ['00']*7,
}

def page_image(page):
    im = Image.new('RGB', (352, 444), '#c6c6c6')
    d = ImageDraw.Draw(im)
    def box(x,y,w,h,color): d.rectangle((x,y,x+w-1,y+h-1), fill=color)
    def txt(x,y,text,size=12,color='#e7d8b5',center=False):
        font = ImageFont.truetype(str(FONT),size)
        mask=Image.new('1',im.size); md=ImageDraw.Draw(mask)
        # Font baseline metrics differ; align the visible ink to the requested y.
        bounds=font.getbbox(text)
        if center: x-=font.getlength(text)/2
        md.text((round(x),y-bounds[1]),text,font=font,fill=1)
        im.paste(color,(0,0,im.width,im.height),mask)
    def number(x,y,text,color='#f4d48b',center=False):
        width=sum((len(DIGITS[c][0])+1)*2 for c in text)-2
        if center: x-=width//2
        for c in text:
            pixels=DIGITS[c]
            for py,line in enumerate(pixels):
                for px,pixel in enumerate(line):
                    if pixel=='1': box(x+px*2,y+py*2,2,2,color)
            x+=(len(pixels[0])+1)*2
    # Only the upper 128 logical GUI pixels receive the new artwork.
    box(0,0,352,256,'#20292a');box(2,2,348,252,'#75817f')
    box(6,6,340,246,'#313b3b');box(10,10,332,238,'#79552f')
    box(14,12,324,232,'#493520');box(14,12,324,25,'#252d2b')
    box(14,37,324,2,'#b08a49');box(16,40,320,175,'#5a4028')
    # Sparse wood grain, confined to the warehouse.
    for y in (86,142,202,216,246):
        box(12,y,328,2,'#65482b')
    for x,y,w in ((21,88,31),(143,144,20),(269,204,38),(51,218,17),(221,248,28)):
        box(x,y,w,1,'#8c6237')
    txt(23,18,'中央仓库',16,'#f2d18a')
    txt(250,22,'12 种物品',10,'#b7c7bd')
    # Nine roomy ledger cells; item icons remain actual CE sprites.
    for index in range(9):
        col,row=index%3,index//3
        x,y=16+col*108,42+row*56
        box(x,y,104,52,'#241f17');box(x+1,y+1,102,49,'#2d3735')
        box(x+1,y+1,102,1,'#6e7663');box(x+1,y+50,102,2,'#9f7c43')
        item_index=page*9+index
        if item_index>=len(DATA):
            # Empty cells stay quiet rather than looking like phantom stock.
            box(x+2,y+2,100,47,'#303530')
            continue
        icon,name,full,count=DATA[item_index]
        sprite=Image.open(ICONS/(icon+'.png')).convert('RGBA').resize((32,32),Image.Resampling.NEAREST)
        im.paste(sprite,(x+5,y+10),sprite)
        txt(x+41,y+10,name,12,'#d9e4db')
        number(x+41,y+29,f'{count:,}')
    # Fixed navigation; no global warehouse page in this preview.
    box(16,216,320,27,'#28322e')
    for x in (20,266):
        box(x,220,66,20,'#b49155');box(x+2,222,62,16,'#4a4c37')
    txt(53,226,'上一页',12,'#7d8675' if page==0 else '#f2dfab',True)
    txt(299,226,'下一页',12,'#7d8675' if page==1 else '#f2dfab',True)
    number(176,223,f'{page+1} / 2','#e9d6a8',True)
    for x in (8,336):
        for y in (8,242):
            box(x,y,8,8,'#302919');box(x+1,y+1,6,6,'#bb9752');box(x+1,y+1,4,2,'#e4c887')
    # Vanilla inventory: grey frame, 27 recessed slots and the nine-slot hotbar.
    # This is a mockup of the unmodified client region, not part of the UI texture.
    box(0,256,352,188,'#373737');box(2,256,348,186,'#ffffff')
    box(6,256,344,182,'#555555');box(6,256,340,180,'#c6c6c6')
    txt(16,264,'物品栏',12,'#404040')
    for row in range(4):
        y=278+row*36 if row<3 else 394
        for col in range(9):
            x=14+col*36
            box(x,y,36,36,'#ffffff');box(x,y,34,34,'#373737');box(x+2,y+2,32,32,'#8b8b8b')
    return im

for page in range(2):
    image=page_image(page)
    image.resize((1056,1332),Image.Resampling.NEAREST).save(OUT/f'warehouse-page-{page+1}.png')

payload = {
    'pages': ['data:image/png;base64,'+base64.b64encode((OUT/f'warehouse-page-{i+1}.png').read_bytes()).decode() for i in range(2)],
    'items': [{'name':full,'count':f'{count:,}'} for _,_,full,count in DATA]
}
(OUT/'preview-data.json').write_text(json.dumps(payload,ensure_ascii=False),encoding='utf-8')
template = OUT/'warehouse-preview.template.html'
if template.exists():
    html=template.read_text(encoding='utf-8').replace('__FIRST_PAGE__',payload['pages'][0]).replace('__PREVIEW_DATA__',json.dumps(payload,ensure_ascii=False))
    (OUT/'warehouse-preview.html').write_text(html,encoding='utf-8')
print('Created two 1056x1332 previews with existing CE sprites and Xerr pixel font.')
