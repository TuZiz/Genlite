"""Build the fuel press game model and its editable Blockbench project."""
from pathlib import Path
from zipfile import ZipFile
from base64 import b64encode
import json
import uuid

ROOT=Path.cwd()
ART=ROOT/'art/machines/fuel-press'
MODELS=ROOT/'craftengine/genlite/resourcepack/assets/genlite/models'
CLIENT=Path('C:/Users/32633/Desktop/悠梦星辰Minecraft26.1 - 副本/.minecraft/versions/Lucky World Invasion/Lucky World Invasion.jar')
TEXTURES={
    'frame':'polished_deepslate',
    'rim':'deepslate_tiles',
    'iron':'iron_block',
    'piston':'anvil',
    'copper':'cut_copper',
    'tray':'smooth_stone',
    'gauge':'oxidized_cut_copper',
}
PARTS=[
    # The note-block carrier occludes the full ground tile. Cover that footprint at Y=0.
    ('贴地封底板',(0,0,0),(16,1,16),'frame'),
    ('铸铁底座',(1,1,1),(15,2,15),'rim'),
    ('底座前沿',(1.5,1.55,0.85),(14.5,1.95,1.05),'copper'),
    ('压床',(2,2,3),(14,3.25,13.4),'frame'),
    ('成品托盘',(4.2,2.35,1.5),(11.8,2.85,6),'tray'),
    ('托盘前挡',(4.2,2.85,1.5),(11.8,3.38,1.95),'iron'),
    ('托盘左挡',(4.2,2.85,1.95),(4.75,3.38,5.4),'piston'),
    ('托盘右挡',(11.25,2.85,1.95),(11.8,3.38,5.4),'piston'),
    ('压模下座',(4.25,3.25,5),(11.75,4,10.45),'iron'),
    ('压模工作面',(4.65,4,5.42),(11.35,4.32,10.1),'piston'),
    ('左机柱',(2.2,3.25,5.6),(4.1,11.4,13.15),'frame'),
    ('右机柱',(11.9,3.25,5.6),(13.8,11.4,13.15),'frame'),
    ('机柱左护条',(2.2,4,5.42),(4.1,10.5,5.6),'copper'),
    ('机柱右护条',(11.9,4,5.42),(13.8,10.5,5.6),'copper'),
    ('后壁',(4.1,3.25,10.95),(11.9,11.4,13.15),'rim'),
    ('上横梁',(2,11.4,5.3),(14,12.85,13.4),'frame'),
    ('铜色铭板',(4.55,11.6,5.05),(11.45,12.63,5.3),'copper'),
    ('铭板指示窗',(6.65,11.83,4.95),(9.35,12.35,5.05),'gauge'),
    ('活塞缸',(5.75,12.85,7),(10.25,15.15,11.45),'piston'),
    ('活塞缸盖',(5.3,15.15,6.65),(10.7,15.9,11.8),'iron'),
    ('缸体铜箍',(5.65,13.05,6.9),(10.35,13.7,11.55),'copper'),
    ('下伸传动杆',(7.28,8.15,7.3),(8.72,11.4,8.74),'iron'),
    ('压板基座',(5.45,7.42,5.8),(10.55,8.15,10.2),'piston'),
    ('压板铜边',(4.65,6.9,5.35),(11.35,7.42,10.65),'copper'),
    ('压面',(5,6.56,5.7),(11,6.9,10.3),'iron'),
    ('侧面摇柄座',(13.8,7,8.7),(14.4,9.75,11.5),'piston'),
    ('侧轴',(14.4,7.75,9.45),(15.45,8.95,10.7),'copper'),
    ('手柄连杆',(15.1,8.95,9.75),(15.65,11.3,10.35),'iron'),
    ('手柄握把',(14.62,11.3,9.5),(15.9,11.97,10.6),'piston'),
]
FACES=('north','south','west','east','up','down')


def dimensions(vertical,a,b):
    return (b[0]-a[0],b[1]-a[1]) if vertical in ('north','south') else (
        (b[2]-a[2],b[1]-a[1]) if vertical in ('east','west') else (b[0]-a[0],b[2]-a[2]))


def game_faces(a,b,material):
    result={}
    for face in FACES:
        w,h=dimensions(face,a,b)
        u,v=(16-w)/2,(16-h)/2
        result[face]={'uv':[round(u,3),round(v,3),round(u+w,3),round(v+h,3)],
                      'texture':'#'+material}
    return result


def save(path,value):
    path.write_text(json.dumps(value,ensure_ascii=False,indent=2)+'\n',encoding='utf8')


def main():
    identity=lambda label:str(uuid.uuid5(uuid.NAMESPACE_URL,'genlite/fuel_press/'+label))
    materials=list(TEXTURES)
    game={'parent':'minecraft:block/block','ambientocclusion':True,'textures':{
        'particle':'minecraft:block/polished_deepslate',
        **{name:'minecraft:block/'+texture for name,texture in TEXTURES.items()}},'elements':[]}
    editable={'meta':{'format_version':'5.0','model_format':'java_block','box_uv':False},
        'java_block_version':'26.3','name':'燃料压制机','parent':'minecraft:block/block',
        'ambientocclusion':True,'visible_box':[1,1,0],
        'resolution':{'width':16,'height':16},'elements':[],'groups':[],'outliner':[],'textures':[]}
    with ZipFile(CLIENT) as jar:
        for name,texture in TEXTURES.items():
            raw=jar.read('assets/minecraft/textures/block/'+texture+'.png')
            editable['textures'].append({'name':texture+'.png','namespace':'minecraft','folder':'block','id':name,
                'uuid':identity(name),'uv_width':16,'uv_height':16,'source':'data:image/png;base64,'+b64encode(raw).decode(),
                'internal':True,'saved':False,'visible':True,'particle':name=='frame'})
    for name,start,end,material in PARTS:
        assert all(0<=a<b<=16 for a,b in zip(start,end))
        faces=game_faces(start,end,material)
        if name=='铸铁底座':
            # The full plinth covers this face; omit the coplanar internal quad.
            del faces['down']
        elif name=='底座前沿':
            # The copper strip is embedded into the base at its hidden back face.
            del faces['south']
        game['elements'].append({'name':name,'from':start,'to':end,'faces':faces})
        element_id=identity(name)
        editable['elements'].append({'name':name,'type':'cube','uuid':element_id,'from':start,'to':end,
            'origin':[8,8,8],'box_uv':False,'autouv':0,'export':True,
            'faces':{side:{'uv':face['uv'],'texture':materials.index(material)} for side,face in faces.items()}})
        editable['outliner'].append(element_id)
    save(MODELS/'block/fuel_press.json',game)
    save(ART/'燃料压制机.bbmodel',editable)
    save(MODELS/'item/fuel_press.json',{
        'parent':'genlite:block/fuel_press',
        'gui_light':'side',
        'display':{'gui':{'rotation':[24,148,0],'scale':[0.78,0.78,0.78],
                          'translation':[0,-0.4,0]}}
    })


if __name__=='__main__':
    main()
