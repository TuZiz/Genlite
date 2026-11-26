"""Editable Rafter preview inputs; no server files or inventory data are touched."""
from pathlib import Path
from PIL import Image, ImageDraw
import yaml, shutil

BASE = Path(__file__).resolve().parent
ROOT = BASE / 'project'
IMAGES = ROOT / 'core/ui/images/warehouse'
IMAGES.mkdir(parents=True, exist_ok=True)
W, H = 480, 306
bg = Image.new('RGBA', (W, H), '#191F20')
d = ImageDraw.Draw(bg)
d.rectangle((0, 0, W-1, H-1), outline='#777966')
d.line((1, 1, W-2, 1), fill='#353F3C')
d.line((20, 52, 459, 52), fill='#39423E')
d.line((20, 240, 459, 240), fill='#39423E')
for col in range(2):
    for row in range(3):
        x, y = 20 + col*226, 63 + row*57
        d.rectangle((x,y,x+213,y+48),fill='#202827')
        d.line((x,y+48,x+213,y+48),fill='#35403C')
# Footer button shapes are static; their labels and hit regions remain Rafter nodes.
d.rectangle((282,258,360,287), fill='#2B3532',outline='#48594D')
d.rectangle((372,258,459,287), fill='#56533C',outline='#9C9360')
d.rectangle((352,16,428,38),fill='#262F2D',outline='#414B43')
bg.save(IMAGES/'panel.png')
empty=bg.copy(); ed=ImageDraw.Draw(empty); ed.rectangle((20,63,459,225), fill='#191F20')
empty.save(IMAGES/'empty.png')
sel=Image.new('RGBA',(214,49),'#2B342E'); sd=ImageDraw.Draw(sel)
sd.rectangle((0,0,213,48),outline='#A39B6A'); sd.rectangle((0,0,2,48),fill='#C3B77A')
sel.save(IMAGES/'selected.png')
icons=Path('D:/codex/Genlite/craftengine/genlite/resourcepack/assets/genlite/textures/item')
items=[('mechanical_parts','机械零件','12,480'),('copper_coil','铜线圈','3,264'),('gear','齿轮','896'),('machine_frame','机器框架','128'),('storage_module','存储模块','64'),('fuel','普通燃料[煤炭级]','2,048')]
for key,_,_ in items: shutil.copyfile(icons/(key+'.png'),IMAGES/(key+'.png'))

def text(id,x,y,value,color='#E5E7D9',size=10,**kwargs):
    return dict(id=id,type='text',x=x,y=y,text=dict(format='literal',value=value,color=color,font='fusion_pixel',**{'font-size':20 if size==16 else 10}),**kwargs)
def image(id,x,y,w,h,asset):
    return dict(id=id,type='image',x=x,y=y,width=w,height=h,asset='rafter:warehouse/'+asset,fit='contain')
def hit(id,x,y,w,h,actions):
    return dict(id=id,type='hit-area',x=x,y=round(y/9)*9,width=w,height=h,actions=actions)
def action(page):return [dict(type='open-page',page=page)]

def page(empty=False, second=False):
    e=[image('panel',0,0,W,H,'empty' if empty else 'panel'),text('title',20,12,'中央仓库',size=16),text('subtitle',20,38,'共享存储  /  '+('暂无物品' if empty else '12 种物品'),'#8E9C91',8),text('global',364,23,'全局仓库','#BAC3B4'),text('close',446,22,'×','#A7B1A4',12)]
    e += [hit('close-hit',438,16,24,27,[dict(type='close')])]
    if empty:
        e += [text('empty-title',200,122,'仓库还是空的','#CCD3C3',12),text('empty-help',175,146,'生产的物品会在这里显示','#87978A')]
    else:
        for i,(key,name,count) in enumerate(items):
            x,y=20+(i%2)*226,63+(i//2)*57
            e += [dict(**image('selected-'+str(i),x,y,214,49,'selected'),visible={'type':'state-equals','state':'selected','value':name})]
            e += [image('icon-'+str(i),x+12,y+9,32,32,key),text('name-'+str(i),x+56,y+9,name),text('count-'+str(i),x+56,y+27,count,'#DBCA8E',12),text('unit-'+str(i),x+181,y+29,'个','#7F9386',8)]
            e += [hit('row-'+str(i),x,y,214,45,[dict(type='set-state',state='selected',value=name)])]
    e += [text('previous',22,270,'<','#819286',14),text('page',56,271,('2' if second else '1')+' / '+('1' if empty else '2'),'#B4BFAE'),text('next',108,270,'>','#BCC7AF',14)]
    if not empty:
        if second: e += [hit('previous-hit',18,261,27,27,action('home'))]
        else: e += [hit('next-hit',99,261,27,27,action('next'))]
    e += [text('selection',146,271,'', '#94A88F',8)]
    e[-1]['text'].pop('value'); e[-1]['text']['binding']={'type':'state','key':'selected'}
    e += [text('deposit',302,269,'存入同类','#C4CDBB'),text('withdraw',392,269,'取出一组','#F1E5BB')]
    # Preview actions change a harmless notice, never inventory.
    for id,x,w,msg in [('deposit-hit',282,79,'预览：存入同类物品'),('withdraw-hit',372,88,'预览：取出一组物品')]:
        e += [hit(id,x,258,w,27,[dict(type='set-state',state='notice',value=msg)])]
    e += [text('notice',20,291,'','#738578',8)]
    e[-1]['text'].pop('value');e[-1]['text']['binding']={'type':'state','key':'notice'}
    return dict(mode='canvas',title='',width=W,height=H,elements=e)

first=page()
items=[('refined_alloy','精炼合金','768'),('industrial_chip','工业芯片','240'),('energy_cell','能量电池','96'),('basic_upgrade_unit','基础升级单元','32'),('ancient_core','远古核心','8'),('mana_shard','魔力碎片','1,536')]
for key,_,_ in items: shutil.copyfile(icons/(key+'.png'),IMAGES/(key+'.png'))
menu=dict(id='genlite:warehouse-preview',entry='home',permission='genlite.use',state=dict(selected='机械零件',notice=''),pages=dict(home=first,next=page(second=True),empty=page(True)))
# Literal text scalars use single quotes, while typed values retain their YAML types.
class Dumper(yaml.SafeDumper): pass
def string(dumper,value): return dumper.represent_scalar('tag:yaml.org,2002:str',value,style="'")
Dumper.add_representer(str,string)
(ROOT/'core/menus/warehouse.yml').write_text('# 离线外观预览；库存为示例，存取按钮不执行真实业务。\n'+yaml.dump(menu,Dumper=Dumper,allow_unicode=True,sort_keys=False,width=120),encoding='utf-8')
