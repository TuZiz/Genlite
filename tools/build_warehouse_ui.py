"""Reproducible extension of art/gui/warehouse-overview; never edits the player's inventory texture."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import yaml, json, importlib.util, re

ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'craftengine/genlite'
TEX=PACK/'resourcepack/assets/genlite/textures/font/warehouse'
TEX.mkdir(parents=True,exist_ok=True)
FONT=Path('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf')
source=ROOT/'art/gui/warehouse-overview/redesign-v3/preview.py'
spec=importlib.util.spec_from_file_location('warehouse_art',source)
art=importlib.util.module_from_spec(spec);spec.loader.exec_module(art)

class Quoted(yaml.SafeDumper):
    def ignore_aliases(self,data): return True
Quoted.add_representer(str,lambda d,v:d.represent_scalar('tag:yaml.org,2002:str',v,style="'"))
def save_yaml(path,data,comment):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(comment+'\n'+yaml.dump(data,Dumper=Quoted,allow_unicode=True,sort_keys=False,default_flow_style=False),encoding='utf-8')

def text_image(text,color='#dbe0dc',size=10):
    font=ImageFont.truetype(str(FONT),size)
    left,top,right,bottom=font.getbbox(text)
    mask=Image.new('1',(max(2,right-left),size));ImageDraw.Draw(mask).text((-left,-top),text,font=font,fill=1)
    bbox=mask.getbbox()
    if bbox: mask=mask.crop((0,0,bbox[2],size))
    im=Image.new('RGBA',mask.size);im.paste(color,(0,0,*mask.size),mask)
    return im

# Reuse the approved native preview geometry, clearing only dynamic glyph locations.
art.render([],'warehouse-background-template')
bg=Image.open(source.parent/'warehouse-background-template-panel.png').convert('RGBA').resize((176,128),Image.Resampling.NEAREST)
draw=ImageDraw.Draw(bg)
draw.rectangle((5,18,170,111),fill='#26312d')
draw.rectangle((136,6,170,14),fill='#202a27')
draw.rectangle((5,113,170,123),fill='#202a27')
# This font's Chinese glyphs lose strokes at 8/9 px. Keep its native grid and
# quieten the secondary control with contrast rather than destructive scaling.
footer=text_image('全局仓库','#87978b')
bg.alpha_composite(footer,(107,114))
draw.line((158,116,163,121),fill='#a18475')
draw.line((163,116,158,121),fill='#a18475')
bg.save(TEX/'background.png')
empty_bg=bg.copy();ImageDraw.Draw(empty_bg).rectangle((5,18,170,111),fill='#26312d')
empty_bg.save(TEX/'background_empty.png')
Image.new('RGBA',(16,16)).save(TEX/'blank.png')

images={}
def glyph(key,char,file,height,top):
    images['genlite:warehouse_'+key]={'height':height,'ascent':13-top,'font':'minecraft:default','file':'genlite:font/warehouse/'+file+'.png','char':char}
glyph('background',chr(0xea00),'background',128,0)
glyph('background_empty',chr(0xea01),'background_empty',128,0)
arrows={}
for direction,rows in [('previous',['0001','0010','0100','1000','0100','0010','0001']),
                       ('next',['1000','0100','0010','0001','0010','0100','1000'])]:
    arrows[direction]={}
    for state,color in [('enabled','#d6c499'),('disabled','#647367')]:
        im=Image.new('RGBA',(4,7));d=ImageDraw.Draw(im)
        for y,line in enumerate(rows):
            for px,pixel in enumerate(line):
                if pixel=='1':d.point((px,y),fill=color)
        key=direction+'_'+state;im.save(TEX/(key+'.png'))
        char=chr(0xea02+len(images)-2);glyph(key,char,key,7,116);arrows[direction][state]=char
Image.new('RGBA',(60,1),'#354139').save(TEX/'separator.png')
separators=''
for row,top in enumerate((45,81)):
    char=chr(0xea06+row);separators+=char
    glyph('separator_'+str(row),char,'separator',1,top)
alphabet='0123456789,.e/'
patterns=dict(art.DIGITS)
patterns['.']=['0','0','0','0','0','0','1']
patterns['e']=['0000','0000','0110','1001','1111','1000','0111']
for theme,color in [('digit','#e8c780'),('capacity','#aebdb3'),('page','#b9c7b9')]:
    for c in alphabet:
        rows=patterns[c];im=Image.new('RGBA',(len(rows[0]),7));d=ImageDraw.Draw(im)
        for y,line in enumerate(rows):
            for x,pixel in enumerate(line):
                if pixel=='1':d.point((x,y),fill=color)
        key={',':'comma','.':'point','/':'slash'}.get(c,c)
        im.save(TEX/(theme+'_'+key+'.png'))
numbers=[]
for row,top in enumerate((32,65,101,7,116)):
    chars=''
    for i,c in enumerate(alphabet):
        char=chr(0xea10+row*len(alphabet)+i);chars+=char
        key={',':'comma','.':'point','/':'slash'}.get(c,c)
        theme='capacity' if row==3 else 'page' if row==4 else 'digit'
        glyph(f'number_{row}_{key}',char,theme+'_'+key,7,top)
    numbers.append(chars)

names=yaml.safe_load((ROOT/'src/main/resources/物品名称.yml').read_text(encoding='utf-8'))['items']

# Page labels are build-time bitmap assets, independent of administrator command aliases.
vanilla={}
for line in (ROOT/'tools/warehouse/vanilla_zh.properties').read_text(encoding='utf-8').splitlines():
    match=re.fullmatch(r'(block|item)\.minecraft\.([a-z0-9_]+)=(.+)',line)
    if match:
        kind,id,name=match.groups()
        if kind=='item' or id not in vanilla: vanilla[id]=name
materials=json.loads((ROOT/'tools/warehouse/materials-26.2.json').read_text(encoding='utf-8'))['materials']
original=list(names.items())
existing_ids=set(names.values())
extra=[(vanilla[id],'minecraft:'+id) for id in sorted(materials) if id in vanilla and 'minecraft:'+id not in existing_ids and id not in ('air','cave_air','void_air')]
allocation_path=ROOT/'tools/warehouse/label-allocation.json'
allocation=json.loads(allocation_path.read_text(encoding='utf-8')) if allocation_path.exists() else {'schema-version':1,'labels':{}}
if allocation['schema-version']!=1: raise ValueError('tools/warehouse/label-allocation.json: unsupported schema-version')
used={ord(c) for chars in allocation['labels'].values() for c in chars}
pool=(c for start,end in ((0xe020,0xe9ff),(0xec00,0xf7ff)) for c in range(start,end+1) if c not in used)
for _,id in extra:
    if id not in allocation['labels']:
        try: allocation['labels'][id]=''.join(chr(next(pool)) for _ in range(3))
        except StopIteration: raise ValueError('Warehouse label glyph space exhausted; original allocations preserved')
allocation_path.write_text(json.dumps(allocation,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
overrides={'燃料':'普通燃料','初级升级单元':'升级单元','普通收集器':'物流核心','橡木原木':'橡木原木'}
labels={}
for index,(name,id) in enumerate(original+extra):
    label=overrides.get(name,name)
    # Preserve the exact full name on the real item; long visible labels fit the card.
    if text_image(label).width>49:
        short=label
        while text_image(short+'…').width>49:short=short[:-1]
        label=short+'…'
    image=text_image(label);file='label_'+('vanilla_' if index>=len(original) else '')+id.split(':')[1];image.save(TEX/(file+'.png'))
    chars=''
    for row,top in enumerate((20,53,89)):
        char=chr(0xeb00+index*3+row) if index<len(original) else allocation['labels'][id][row]
        chars+=char;glyph(f'label_{index}_{row}',char,file,10,top)
    labels[id]={'chars':chars,'width':image.width}
fallback=text_image('物品');fallback.save(TEX/'label_other.png')
for row,top in enumerate((20,53,89)):glyph('fallback_'+str(row),chr(0xebf0+row),'label_other',10,top)
language=yaml.safe_load((ROOT/'src/main/resources/lang/zh_cn.yml').read_text(encoding='utf-8'))
empty_text=re.sub(r'<[^>]+>','',language['warehouse-overview']['empty'])
empty=text_image(empty_text,'#c5d0c3');empty.save(TEX/'empty.png');glyph('empty',chr(0xebf3),'empty',10,60)

ce={'schema-version':1,'items':{'genlite:warehouse_ui_button':{'material':'paper','texture':'genlite:font/warehouse/blank','data':{'item_name':''}}},'images':images}
save_yaml(PACK/'configuration/界面/中央仓库.yml',ce,'# 中央仓库专用标题与数字字体；只覆盖上方六行容器，不覆盖玩家物品栏。')

def button(action,name,lore):
    value={'item':'genlite:warehouse_ui_button','name':name,'action':action}
    if lore:value['lore']=lore
    return value
stock_lore=['<#94A3B8>库存：<#F4D48B><count>','', '<#A7B8AB>左键取 1 个 · 右键取 10 个', '<#A7B8AB>Shift 左键取一组 · Shift 右键取全部', '<#A7B8AB>手持物品点击存入 · 背包 Shift 点击存入']
gui={'schema-version':5,'title':'<#FFFFFF><surface>',
     'shape':['OCCC OCCC','CCCC CCCC','OCCC OCCC','CCCC CCCC','OCCC OCCC','P  N GGGX'],
     'elements':{
         'O':{'lore':stock_lore, 'action':'stock','empty':{'name':'<#A7B8AB>存入物品','lore':['<#A7B8AB>手持物品：左键存一叠 · 右键存 1 个','<#A7B8AB>也可 Shift 点击背包物品存入']}},
         'C':{'item':'genlite:warehouse_ui_button','lore':stock_lore,'action':'stock'},
         'P':button('previous','<#F2DFAB>上一页',['<#A7B8AB>第 <page> / <pages> 页']),
         'G':button('global','<#F2DFAB>全局仓库',['<#A7B8AB>打开原有仓库管理界面','<#A7B8AB>存取物品；与当前页面共用库存']),
         'X':button('close','<#DF8E76>关闭仓库',[]),
         'N':button('next','<#F2DFAB>下一页',['<#A7B8AB>第 <page> / <pages> 页'])},
     'glyphs':{'background':chr(0xea00),'empty-background':chr(0xea01),'separators':separators,**arrows,'numbers':numbers,'labels':labels,
               'fallback':{'chars':''.join(chr(0xebf0+i) for i in range(3)),'width':fallback.width},
               'empty':{'char':chr(0xebf3),'width':empty.width}}}
for key,name in [('P','已是第一页'),('N','已是最后一页')]:
    gui['elements'][key]['disabled']={'name':'<#89957F>'+name,'lore':['<#A7B8AB>第 <page> / <pages> 页']}
save_yaml(ROOT/'src/main/resources/gui/warehouse-overview.yml',gui,
          '# 六种物品每页，两列三行清单；点击取出，手持物品点击或 Shift 点击背包存入。\n# glyphs 与 CE 字体资源配套；修改 Shape 需要同步调整贴图和字体坐标。')
print(json.dumps({'background':[176,128],'images':len(images),'labels':len(labels),'player_inventory_modified':False}))
