"""Native 176x94 chest panels derived from approved concepts; no player inventory assets."""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import json, re, yaml

ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'craftengine/genlite'
TEX=PACK/'resourcepack/assets/genlite/textures/font/machine'
ART=ROOT/'art/gui/machine-panels'
FONT=Path('C:/Users/32633/Desktop/leaf/plugins/Xerr/generated/resource_pack/assets/xerr_font/font/fusion_pixel.ttf')
if re.search(r"(?m)^machine-panel-version: (?:9|[1-9][0-9]+)$",
             (ROOT/'src/main/resources/gui/generator.yml').read_text('utf8')):
    raise SystemExit("Wide machine panel: use tools/build_wide_machine_panels.py")
TEX.mkdir(parents=True,exist_ok=True);ART.mkdir(parents=True,exist_ok=True)
font=ImageFont.truetype(str(FONT),10)

class Quoted(yaml.SafeDumper):
    def ignore_aliases(self,data): return True
Quoted.add_representer(str,lambda d,s:d.represent_scalar('tag:yaml.org,2002:str',s,style="'"))
def dump(data):return yaml.dump(data,Dumper=Quoted,allow_unicode=True,sort_keys=False,default_flow_style=False,width=10000)

def line(text,x,row,width,color='#423B32'):
    return dict(text=text,x=x,row=row,width=width,color=color)

menus={}
for name in ['generator','core']:
    p=ROOT/f'src/main/resources/gui/{name}.yml'
    raw=p.read_text('utf-8').split('\npixel:')[0].split("\n'pixel':")[0]
    raw=re.sub(r'\nmachine-panel-version: \d+\n','\n',raw)
    data=yaml.safe_load(raw);core=name=='core'
    lines={
        'name':line('<panel_name>',13,0,124,'#303B35'),
        'level':dict(line('<level>级',144,0,25,'#F4EED7'),align='center'),
        'state':line('<panel_status>',16,1,73),
        'detail':line('已绑定<bound_count>台' if core else '每<seconds>秒×<count>',94,1,54),
        'fuel-title':line('共享燃料' if core else '燃料仓',30,2,49),
        'fuel-source':line('<panel_source>',30,3,49,'#666154'),
        'fuel-count':line('储能 <fuel>' if core else '预计<fuel_output>个',30,4,49,'#8C7141'),
        'output-title':line('中央仓库' if core else '输出方式',120,2,49),
        'output-mode':line('全岛共享' if core else '<panel_mode>',120,3,49,'#666154'),
        'output-hint':line('点击查看' if core else '右键仓库',120,4,49,'#347C75'),
        'upgrade':dict(line('升级',7,5,50),align='center'),
        'control':dict(line('<panel_control>',63,5,50),align='center'),
        'close':dict(line('关闭',119,5,50),align='center'),
    }
    for v in lines.values():
        if 1<=v['row']<=4:
            v['color']='#4C6349' if v['row']==3 or v is lines['detail'] else '#283D2E'
            v['alert-color']='#EAC4B3' if v['row']==3 or v is lines['detail'] else '#FFE2CD'
        elif v['row']==5:v['color']='#FFF2D6' if v is lines['control'] else '#465043'
    labels={'status':{'running':'运行中','paused':'已暂停','no_fuel':'缺少燃料','sale_pending':'结算中','sale_unavailable':'出售暂停','disabled':'供能已关'},
            'names':{'cobblestone_generator':'原石生成器','timber_generator':'木材生成器','iron_generator':'铁生成器','resource_collector':'物流核心'}}
    if core:
        labels['supply']={'locked':'2级解锁','enabled':'供能开启','disabled':'供能已关'}
        labels['control']={'locked':'锁定','enabled':'停供','disabled':'供能'}
    else:
        labels['source']={'core':'核心供能','local':'本机供能'}
        labels['mode']={'drop':'原地掉落','collector':'自动入库','warehouse':'自动入库','auto_sell':'自动出售'}
        labels['control']={'paused':'继续','running':'暂停'}
    menus[name]=(p,raw,data,lines,labels)

# Stable alphabet, a disjoint supplementary private-use block (never charAt/surrogate indexing).
allocation=ROOT/'tools/machine-panel-characters.json'
characters=json.loads(allocation.read_text('utf-8')) if allocation.exists() else []
texts='?0123456789.Lv/ '+''.join(dump(v[3])+dump(v[4]) for v in menus.values())
texts+='原石生成器木材生成器铁生成器普通收集器物流核心[初级]'
texts=re.sub(r'<[^>]*>','',texts)
for c in sorted(set(texts)):
    if c not in characters and c.isprintable() and not c.isspace():characters.append(c)
allocation.write_text(json.dumps(characters,ensure_ascii=False,indent=2),'utf-8')
assert len(characters)<4096
widths=[]
for i,c in enumerate(characters):
    box=font.getbbox(c);mask=Image.new('1',(max(1,box[2]-box[0]),10))
    # Shared baseline: lowercase letters and punctuation must not float at the top.
    ImageDraw.Draw(mask).text((-box[0],-font.getbbox('国')[1]),c,font=font,fill=1)
    bbox=mask.getbbox();width=max(1,bbox[2] if bbox else 3)
    mask=mask.crop((0,0,width,10));im=Image.new('RGBA',mask.size)
    im.paste('#FFFFFF',(0,0,*mask.size),mask);im.save(TEX/f'char_{i}.png');widths.append(width)

images={}
material_ids=['basic_upgrade_unit','mechanical_parts','gear','copper_coil','storage_module']
material_icons={f'genlite:{item}':chr(0x106100+i) for i,item in enumerate(material_ids)}
for item,glyph in material_icons.items():
    images['genlite:upgrade_icon_'+item.split(':')[1]]={'height':9,'ascent':8,'font':'minecraft:default',
        'file':'genlite:item/'+item.split(':')[1]+'.png','char':glyph}
tops=[4,21,36,47,58,78]
for row,top in enumerate(tops):
    for i,c in enumerate(characters):
        images[f'genlite:machine_text_{row}_{i}']={'height':10,'ascent':13-top,'font':'minecraft:default',
            'file':f'genlite:font/machine/char_{i}.png','char':chr(0x100000+row*4096+i)}

def panel(core,alert=False):
    im=Image.new('RGBA',(176,94));d=ImageDraw.Draw(im)
    d.rectangle((1,1,174,92),fill='#D7D7C9',outline='#42483E')
    d.line((2,2,173,2),fill='#FBFAEB');d.line((2,2,2,91),fill='#FBFAEB')
    d.line((3,91,173,91),fill='#919887');d.line((173,3,173,91),fill='#919887')
    d.rectangle((6,5,9,13),fill='#BD6233');d.rectangle((144,4,168,14),fill='#5C6657')
    edge='#965C51' if alert else '#8F9F76';ink='#FFE2CD' if alert else '#283D2E'
    d.rectangle((5,18,170,71),fill='#5C6657',outline='#7B8370')
    d.rectangle((7,20,168,69),fill='#6D3735' if alert else '#B7C49A')
    d.line((8,20,167,20),fill=edge);d.rectangle((10,24,12,26),fill=ink)
    d.line((10,32,165,32),fill=edge);d.line((87,36,87,65),fill=edge)
    for x in (8,98):d.rectangle((x-1,35,x+16,52),outline=edge)
    for x in (7,63,119):
        primary=x==63
        d.rectangle((x,76,x+49,88),fill='#BD6233' if primary else '#ECEBDD',outline='#666F60')
        d.line((x+1,77,x+48,77),fill='#ED9F63' if primary else '#FFFFFF')
        d.line((x+2,87,x+48,87),fill='#844B30' if primary else '#B8BEAA')
    # Hologram hit target occupies slot 8, not the unclickable inventory header.
    d.polygon([(153,25),(156,22),(160,22),(163,25),(160,28),(156,28)],outline=ink)
    d.rectangle((157,24,159,26),fill=ink)
    im.save(TEX/(('core' if core else 'generator')+('_alert' if alert else '')+'.png'))
    return im

for idx,(name,(path,raw,data,lines,labels)) in enumerate(menus.items()):
    core=name=='core';bg=panel(core);char=chr(0x106000+idx)
    images[f'genlite:machine_{name}_background']={'height':94,'ascent':13,'font':'minecraft:default',
        'file':f'genlite:font/machine/{name}.png','char':char}
    panel(core,True)
    images[f'genlite:machine_{name}_alert_background']={'height':94,'ascent':13,'font':'minecraft:default',
        'file':f'genlite:font/machine/{name}_alert.png','char':chr(0x106002+idx)}
    # Match real 4x9 click areas; no decorative filler, no changes below y94.
    raw=re.sub(r"(?m)^shape:\n(?:  - [^\n]+\n)+",'shape:\n'+''.join("  - '"+s+"'\n" for s in ['SSSSSSSSH','fFFF oOOO','FFFF OOOO','UUUPPPXXX']),raw)
    if core and 'O' not in data['elements']:
        block=dump({'O':data['elements']['W']})
        raw+='\n'+''.join('  '+s+'\n' for s in block.splitlines())
    raw=re.sub(r"(?m)^(  [\'\"]?[A-Z][\'\"]?:\n)(.*?)(?=^  [^ ]|\Z)",lambda m:m.group(1)+re.sub(r"(?m)^    [\'\"]?(?:material|item)[\'\"]?:[^\n]*\n", "    material: 'PAPER'\n    model: 'genlite:machine_panel_blank'\n",m.group(2)),raw,flags=re.S|re.M)
    # Native item anchors occupy slots 9 and 14; surrounding surfaces share their actions.
    current=yaml.safe_load(raw)
    for symbol,original,icon in [('f','F',{'item':'genlite:fuel'}),('o','O',{'material':'CHEST'})]:
        if symbol not in current['elements']:
            element=dict(current['elements'][original])
            for key in ['model','material','item']:element.pop(key,None)
            element.update(icon)
            raw+='\n'+''.join('  '+s+'\n' for s in dump({symbol:element}).splitlines())
    # A previous generation already includes the paired item model.
    raw=raw.replace("    model: 'genlite:machine_panel_blank'\n    model: 'genlite:machine_panel_blank'\n","    model: 'genlite:machine_panel_blank'\n")
    raw=raw.rstrip()
    if 'machine-panel-version:' not in raw:raw+='\nmachine-panel-version: 8\n'
    config={'background':char,'base':0x100000,'characters':''.join(characters),'widths':widths,'labels':labels,'lines':lines}
    config['alert-background']=chr(0x106002+idx)
    config['material-icons']=material_icons
    config['upgrade-cost-line']='<#FFFFFF><icon> <item> <#94A3B8>×<#E8C878><amount> <#64748B>（已有 <owned><#64748B>）'
    config['upgrade']={
        'effects-title':'<#CBD5E1>升级效果',
        'effects':{
            'interval':'<#94A3B8>生产间隔 <#E8C878><before_seconds>秒 <#94A3B8>→ <#E8C878><after_seconds>秒',
            'output':'<#94A3B8>单次产出 <#E8C878><before_count>个 <#94A3B8>→ <#E8C878><after_count>个',
            'fuel':'<#94A3B8>燃料容量 <#E8C878><before_capacity>个 <#94A3B8>→ <#E8C878><after_capacity>个',
            'value':'<#94A3B8>设施价值 <#E8C878><before_value> <#94A3B8>→ <#E8C878><after_value>',
            'auto-sell':'<#78D6BE>解锁自动出售，产出按系统回收价换金币',
            'unlock':'<#78D6BE>解锁共享燃料与统一供能'},
        'materials-title':'<#CBD5E1>所需材料',
        'owned-enough':'<#8BCB88><owned>',
        'owned-missing':'<#E58A82><owned>',
        'ready':'<#8BCB88>点击升级',
        'insufficient':'<#E58A82>材料不足',
        'max-lore':['<#E8C878>当前等级 <level>级','','<#94A3B8>已达最高等级'],
        'material-order':['genlite:basic_upgrade_unit','genlite:mechanical_parts','genlite:gear','genlite:copper_coil','genlite:storage_module']}
    upgrade_element=dict(yaml.safe_load(raw)['elements']['U'])
    upgrade_element.update(name='<#78D6BE>升级物流核心' if core else '<#78D6BE>升级生成器',
                           lore=['<#94A3B8>当前等级 <#E8C878><level>级 <#94A3B8>→ <#E8C878><next_level>级',''])
    replacement=''.join('  '+s+'\n' for s in dump({'U':upgrade_element}).splitlines())+'\n'
    raw=re.sub(r"(?m)^  ['\"]?U['\"]?:\n.*?(?=^  [^ ]|^machine-panel-version:)",lambda _:replacement,raw,flags=re.S|re.M)
    path.write_text(raw.rstrip()+'\n\n'+dump({'pixel':config}),'utf-8',newline='\n')
    # Reproducible native previews, using the exact runtime character images and placements.
    sample={'machine':'原石生成器','panel_name':'物流核心' if core else '原石生成器','level':'1','panel_status':'运行中','seconds':'5','count':'1','bound_count':'3',
            'panel_source':'供能开启' if core else '核心供能','fuel':'120','fuel_output':'240',
            'panel_mode':'自动入库','panel_control':labels['control']['enabled' if core else 'running']}
    for alert in (False,True):
        suffix='-alert' if alert else ''
        bg=panel(core,alert)
        sample['panel_status']='供能已关' if core and alert else '已暂停' if alert else '运行中'
        sample['panel_source']=('供能已关' if alert else '供能开启') if core else '核心供能'
        sample['panel_control']='供能' if core and alert else '继续' if alert else labels['control']['enabled' if core else 'running']
        for v in lines.values():
            text=re.sub(r'<([^>]+)>',lambda m:sample.get(m[1],m[0]),v['text']);x=v['x'];end=x+v['width']
            visible=[];advance=0
            for c in text:
                w=3 if c==' ' else widths[characters.index(c) if c in characters else characters.index('?')]+1
                if advance+w>v['width']:break
                visible.append(c);advance+=w
            if v.get('align')=='center':x+=(v['width']-max(0,advance-1))//2
            for c in visible:
                if c==' ':x+=3;continue
                i=characters.index(c) if c in characters else characters.index('?');w=widths[i]
                if x+w+1>end:break
                unit=Image.open(TEX/f'char_{i}.png').convert('RGBA');unit.paste(v.get('alert-color',v['color']) if alert else v['color'],(0,0,*unit.size),unit.getchannel('A'))
                bg.alpha_composite(unit,(x,tops[v['row']]));x+=w+1
        fuel=Image.open(PACK/'resourcepack/assets/genlite/textures/item/fuel.png').convert('RGBA').resize((16,16),Image.Resampling.NEAREST)
        bg.alpha_composite(fuel,(8,36))
        # Chest icon preview only; runtime uses the vanilla CHEST renderer in slot 14.
        chest=Image.new('RGBA',(16,16));d=ImageDraw.Draw(chest)
        d.polygon([(1,4),(8,1),(15,4),(15,13),(8,16),(1,13)],fill='#9F713A',outline='#453724')
        d.polygon([(1,4),(8,7),(15,4),(8,1)],fill='#C39245',outline='#624723')
        d.line((8,7,8,15),fill='#624723');d.rectangle((4,7,5,10),fill='#E3D5A5')
        bg.alpha_composite(chest,(98,36))
        bg.save(ART/f'{name}{suffix}-native.png');bg.resize((880,470),Image.Resampling.NEAREST).save(ART/f'{name}{suffix}-preview.png')

Image.new('RGBA',(16,16)).save(TEX/'blank.png')
config={'schema-version':1,'items':{'genlite:machine_panel_blank':{'material':'paper','texture':'genlite:font/machine/blank','data':{'item_name':''}}},'images':images}
out=PACK/'configuration/界面/机器面板.yml';out.write_text('# 四行机器面板；仅上方容器，字形使用Xerr原生10px网格。\n'+dump(config),'utf-8')
print(json.dumps({'characters':len(characters),'providers':len(images),'panel_size':[176,94],'ce_config':str(out)},ensure_ascii=False))
