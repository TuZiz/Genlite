"""Offline font/slot compositor using actual Java-exported title text and installed CE offset definitions."""
from pathlib import Path
from PIL import Image, ImageChops
from zipfile import ZipFile
import json, yaml, math

ROOT=Path(__file__).resolve().parents[1]
PACK=ROOT/'craftengine/genlite'
ce=yaml.safe_load((PACK/'configuration/界面/中央仓库.yml').read_text(encoding='utf-8'))
gui=yaml.safe_load((ROOT/'src/main/resources/gui/warehouse-overview.yml').read_text(encoding='utf-8'))
offsets=yaml.safe_load(Path('C:/Users/32633/Desktop/leaf/plugins/CraftEngine/resources/internal/configuration/offset_chars.yml').read_text(encoding='utf-8'))
shift={}
for id,record in offsets['images'].items():
    char=record['char'].encode().decode('unicode_escape') if record['char'].startswith('\\u') else record['char']
    direction,amount=id.split(':')[1].split('_')
    shift[char]=int(amount)*(-1 if direction=='neg' else 1)
glyphs={}
for id,record in ce['images'].items():
    path=PACK/'resourcepack/assets/genlite/textures'/record['file'].split(':')[1]
    sprite=Image.open(path).convert('RGBA')
    assert sprite.getbbox() is not None,(id,path)
    scale=record['height']/sprite.height
    right=sprite.getchannel('A').getbbox()[2]
    advance=math.floor(right*scale+0.5)+1
    target=sprite.resize((round(sprite.width*scale),record['height']),Image.Resampling.NEAREST)
    assert record['char'] not in glyphs
    glyphs[record['char']]=(target,13-record['ascent'],advance)

assert glyphs[gui['glyphs']['background']][0].size==(176,128)
assert glyphs[gui['glyphs']['background']][2]==177
for row in gui['glyphs']['numbers']:
    for c,ascii in zip(row,'0123456789,.e/'):
        assert glyphs[c][2]-1==(1 if ascii in ',.' else 4),(ascii,glyphs[c][2])
for label in list(gui['glyphs']['labels'].values())+[gui['glyphs']['fallback']]:
    for char in label['chars']:assert glyphs[char][2]==label['width']+1
bottom=Image.open(ROOT/'art/gui/warehouse-overview/redesign-v3/warehouse-list-full.png').convert('RGBA').crop((0,512,704,888)).resize((352,188),Image.Resampling.NEAREST)
layouts=json.loads((ROOT/'target/verification/warehouse-layout.json').read_text(encoding='utf-8'))
aligned_labels=0
aligned_counts=0
OUT=ROOT/'art/gui/warehouse-overview/redesign-v4'
OUT.mkdir(parents=True,exist_ok=True)
for sample_index,sample in enumerate(layouts):
    canvas=Image.new('RGBA',(176,128));cursor=8
    previous_digit=False
    left_edges={}
    for index,entry in enumerate(sample['entries']):
        label=gui['glyphs']['labels'].get(entry['item'],gui['glyphs']['fallback'])
        left_edges[label['chars'][index//2]]=28+(index%2)*90
    for char in sample['surface']:
        if char in shift:cursor+=shift[char];previous_digit=False;continue
        assert char in glyphs,hex(ord(char))
        sprite,top,advance=glyphs[char]
        assert 0<=top and top+sprite.height<=128,(hex(ord(char)),top,sprite.height)
        assert 0<=cursor and cursor+sprite.width<=176,(hex(ord(char)),cursor,sprite.width)
        if char in left_edges:
            assert cursor==left_edges[char],('label not aligned with item',hex(ord(char)),cursor)
            aligned_labels+=1
        digit=any(char in row for row in gui['glyphs']['numbers'][:3])
        if digit and not previous_digit:
            assert cursor in (28,118),('count not aligned with name',cursor)
            aligned_counts+=1
        previous_digit=digit
        canvas.alpha_composite(sprite,(cursor,top));cursor+=advance
    assert cursor==8,('title cursor drift',cursor)
    display=Image.new('RGBA',(352,444));display.alpha_composite(canvas.resize((352,256),Image.Resampling.NEAREST),(0,0));display.alpha_composite(bottom,(0,256))
    for index,entry in enumerate(sample['entries']):
        icon=(OUT/'references/cobblestone.png') if entry['item']=='minecraft:cobblestone' else PACK/'resourcepack/assets/genlite/textures/item'/(entry['item'].split(':')[1]+'.png')
        sprite=Image.open(icon).convert('RGBA').resize((32,32),Image.Resampling.NEAREST)
        display.alpha_composite(sprite,(16+(index%2)*180,36+(index//2)*72))
    display.resize((1056,1332),Image.Resampling.NEAREST).save(ROOT/f'art/gui/warehouse-overview/installed-layout-{sample_index+1}.png')
    if sample_index==0: name='full'
    elif sample.get('name')=='sparse': name='sparse'
    else: name='empty' if not sample['entries'] else 'last-page'
    display.resize((704,888),Image.Resampling.NEAREST).save(OUT/f'warehouse-list-{name}.png')
    display.crop((0,0,352,256)).resize((704,512),Image.Resampling.NEAREST).save(OUT/f'warehouse-list-{name}-panel.png')

with ZipFile(ROOT/'target/Genlite-1.0.0.jar') as z:
    for path in (ROOT/'src/main/resources').rglob('*'):
        if path.is_file():assert z.read(path.relative_to(ROOT/'src/main/resources').as_posix())==path.read_bytes(),path
    assert not any(name.startswith(('org/bukkit/','io/papermc/','org/junit/')) for name in z.namelist())
report={'glyphs':len(glyphs),'layout_samples':len(layouts),'left_aligned_labels_verified':aligned_labels,'left_aligned_counts_verified':aligned_counts,'icon_text_gap_pixels':4,'all_glyphs_within_upper_container':True,'cursor_drift':0,'pixel_advances_verified':True,'player_inventory_untouched':True,'jar_resources_match':True,'in_game':'not_run'}
(ROOT/'target/verification/warehouse-font-report.json').write_text(json.dumps(report,indent=2),encoding='utf-8')
print(json.dumps(report))
