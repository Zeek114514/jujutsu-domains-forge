"""Offline, backed-up 1.20.1 Java world edit. Requires numpy, nbtlib, Pillow.

Only the explicitly named world is edited. Minecraft must be closed.
The blueprint is independent of the mod and uses destructible vanilla blocks.
"""
import argparse, collections, copy, datetime, hashlib, io, json, math, os
from pathlib import Path
import shutil, struct, time, zlib
import nbtlib as n
import numpy as np
from PIL import Image, ImageDraw

SIZE, LO, HI = 224, -112, 111
YMIN, YMAX = -1, 95
grid = np.zeros((YMAX-YMIN+1, SIZE, SIZE), dtype=np.uint16)
states = [('air', ())]
state_ids = {states[0]: 0}
signs, buildings = {}, []

def sid(name, **props):
    key = (name, tuple(sorted((k, str(v)) for k,v in props.items())))
    if key not in state_ids:
        state_ids[key] = len(states); states.append(key)
    return state_ids[key]

def box(x1,y1,z1,x2,y2,z2,block,**props):
    assert LO <= x1 <= x2 <= HI and LO <= z1 <= z2 <= HI
    assert YMIN <= y1 <= y2 <= YMAX
    grid[y1-YMIN:y2-YMIN+1,z1-LO:z2-LO+1,x1-LO:x2-LO+1] = sid(block,**props)

def block(x,y,z,b,**p): box(x,y,z,x,y,z,b,**p)

def sign(x,y,z,lines,facing='south'):
    block(x,y,z,'oak_wall_sign',facing=facing,waterlogged='false')
    signs[x,y,z] = lines

def lamp(x,z):
    box(x,1,z,x,5,z,'polished_deepslate_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
    block(x,6,z,'sea_lantern')
    block(x,7,z,'polished_blackstone_slab',type='bottom',waterlogged='false')

def tree(x,z):
    box(x-2,0,z-2,x+2,0,z+2,'smooth_stone')
    box(x-1,0,z-1,x+1,0,z+1,'grass_block',snowy='false')
    box(x,1,z,x,5,z,'oak_log',axis='y')
    for y,r in [(4,2),(5,3),(6,2),(7,1)]:
        box(x-r,y,z-r,x+r,y,z+r,'oak_leaves',persistent='true',distance='1',waterlogged='false')

def make_building(x1,z1,x2,z2,floors,accent,label):
    h = floors*6
    buildings.append(dict(bounds=[x1,z1,x2,z2],floors=floors,height=h+5,name=label))
    # Hollow shell, glazing, structural columns and real floor decks.
    box(x1,0,z1,x2,h,z2,'light_gray_concrete')
    box(x1+1,1,z1+1,x2-1,h-1,z2-1,'air')
    for f in range(floors):
        y=f*6
        box(x1,y,z1,x2,y,z2,'smooth_stone' if f else 'polished_andesite')
        for x in range(x1+2,x2-1,4):
            for z in (z1,z2):
                box(x,y+2,z,min(x+2,x2-1),y+4,z,'light_blue_stained_glass')
        for z in range(z1+2,z2-1,4):
            for x in (x1,x2):
                box(x,y+2,z,x,y+4,min(z+2,z2-1),'light_blue_stained_glass')
        for x in (x1,x2):
            for z in (z1,z2): box(x,y+1,z,x,y+5,z,accent)
        # Lighting and furnished offices; keep broad central fighting lanes.
        for x in range(x1+9,x2-4,10):
            for z in range(z1+8,z2-4,10):
                block(x,y+5,z,'sea_lantern')
                if f and (x+z)//10%2:
                    box(x,y+1,z,x+2,y+1,z,'spruce_slab',type='top',waterlogged='false')
                    block(x+1,y+2,z,'black_concrete')
                    block(x+1,y+1,z+2,'dark_oak_stairs',facing='north',half='bottom',shape='straight',waterlogged='false')
        # Two-flight stairwell, six blocks of rise per storey.
        if f < floors-1:
            box(x1+2,y+6,z1+2,x1+5,y+6,z1+4,'air')
            for i in range(3):
                block(x1+2+i,y+1+i,z1+2,'stone_brick_stairs',facing='east',half='bottom',shape='straight',waterlogged='false')
                block(x1+4-i,y+4+i,z1+4,'stone_brick_stairs',facing='west',half='bottom',shape='straight',waterlogged='false')
            box(x1+5,y+3,z1+2,x1+5,y+3,z1+4,'stone_bricks')
    # Recut stairwell openings after all floor decks have been laid.
    for f in range(1,floors):
        y=f*6
        box(x1+2,y,z1+2,x1+5,y,z1+4,'air')
        block(x1+2,y,z1+4,'stone_brick_stairs',facing='west',half='bottom',shape='straight',waterlogged='false')
    # Street-facing open entrances on all four sides.
    mx,mz=(x1+x2)//2,(z1+z2)//2
    for z in (z1,z2):
        box(mx-2,1,z,mx+2,3,z,'air')
        box(mx-4,4,z,mx+4,4,z,accent)
    for x in (x1,x2):
        box(x,1,mz-2,x,3,mz+2,'air')
        box(x,4,mz-4,x,4,mz+4,accent)
    # Lobby seating, counter, displays and shop awnings.
    box(x2-8,1,z2-8,x2-3,1,z2-8,'quartz_block')
    for x in range(x1+9,x2-6,5):
        block(x,1,z2-3,'spruce_stairs',facing='north',half='bottom',shape='straight',waterlogged='false')
    box(mx-6,5,z2+1,mx+6,5,z2+2,accent)
    sign(mx,4,z2+1,[label,'SHINJUKU','OPEN / 入り口',''])
    # Roof parapet, accessible ladder, HVAC and maintenance cabin.
    for z in (z1,z2): box(x1,h+1,z,x2,h+1,z,'stone_brick_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
    for x in (x1,x2): box(x,h+1,z1,x,h+1,z2,'stone_brick_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
    box(x1+8,h+1,z1+3,x1+13,h+4,z1+8,'white_concrete')
    box(x1+10,h+1,z1+8,x1+11,h+2,z1+8,'air')
    box(x1+9,1,z1+3,x1+9,h+3,z1+3,'white_concrete')
    for y in range(1,h+2): block(x1+9,y,z1+4,'ladder',facing='south',waterlogged='false')
    block(x1+9,h,z1+4,'air')
    for x in range(x2-14,x2-3,5):
        box(x,h+1,z2-8,x+2,h+2,z2-5,'iron_block')
        box(x,h+3,z2-8,x+2,h+3,z2-5,'polished_blackstone_slab',type='bottom',waterlogged='false')
    # Vertical facade accents break up large flat glass faces.
    for z in range(z1+8,z2-4,12): box(x2+1,6,z,x2+1,h-1,z,accent)

def blueprint():
    box(LO,-1,LO,HI,-1,HI,'gray_concrete')
    # Wide pavements surrounding the two arterial roads.
    box(-19,0,LO,18,0,HI,'smooth_stone')
    box(LO,0,-19,HI,0,18,'smooth_stone')
    box(-12,0,LO,11,0,HI,'air'); box(LO,0,-12,HI,0,11,'air')
    box(-12,-1,LO,11,-1,HI,'black_concrete'); box(LO,-1,-12,HI,-1,11,'black_concrete')
    for k in range(LO+3,HI-3,9):
        if abs(k)>18:
            box(-1,-1,k,0,-1,k+4,'yellow_concrete')
            box(k,-1,-1,k+4,-1,0,'yellow_concrete')
    # Zebra crossings on all four arms, plus diagonal scramble crossing.
    for a in range(-10,11,3):
        for c in (-17,14):
            box(a,-1,c,a+1,-1,c+3,'white_concrete')
            box(c,-1,a,c+3,-1,a+1,'white_concrete')
    for i in range(-10,11):
        if i%4<2:
            block(i,-1,i,'white_concrete'); block(i,-1,-i,'white_concrete')
    # Outer service roads and landscaped pocket courts.
    for p in (-80,76):
        box(p,0,LO,p+6,0,HI,'air'); box(p,-1,LO,p+6,-1,HI,'gray_concrete')
        box(LO,0,p,HI,0,p+6,'air'); box(LO,-1,p,HI,-1,p+6,'gray_concrete')
    specs=[(-70,-72,-24,-26,10,'blue_concrete','AOI TOWER'),
           (24,-72,68,-26,12,'red_concrete','AKAI PLAZA'),
           (-70,24,-24,68,4,'green_concrete','MIDORI MART'),
           (24,24,68,68,8,'purple_concrete','DOMAIN HOTEL'),
           (-106,-70,-84,-24,5,'cyan_concrete','WEST OFFICE'),
           (84,-70,106,-24,6,'orange_concrete','EAST OFFICE'),
           (-70,-106,-24,-86,3,'yellow_concrete','NORTH ARCADE'),
           (24,-106,68,-86,4,'cyan_concrete','STATION MALL'),
           (-106,24,-84,68,3,'red_concrete','RAMEN STREET'),
           (84,24,106,68,5,'lime_concrete','EAST HOTEL'),
           (-70,86,-24,106,4,'orange_concrete','SOUTH ARCADE'),
           (24,86,68,106,3,'blue_concrete','TRAINING HALL')]
    for s in specs: make_building(*s)
    # Pedestrian bridge joins first two towers at their second upper floor.
    box(-24,12,-45,24,12,-39,'smooth_stone')
    for z in (-45,-39):
        box(-23,13,z,23,14,z,'light_blue_stained_glass')
        box(-24,16,z,24,16,z,'white_concrete')
    box(-24,17,-45,24,17,-39,'light_blue_stained_glass')
    for x in (-24,24): box(x,13,-43,x,15,-41,'air')
    for x in range(-20,21,8): block(x,16,-42,'sea_lantern')
    for x in (-16,15):
        for z in (-100,-64,-28,28,64,100): lamp(x,z)
    for z in (-16,15):
        for x in (-100,-64,-28,28,64,100): lamp(x,z)
    # Four corner traffic lights with compact arms.
    for x,z in [(-15,-15),(14,-15),(-15,14),(14,14)]:
        box(x,1,z,x,7,z,'black_concrete')
        direction=1 if x<0 else -1
        box(min(x,x+direction*5),7,z,max(x,x+direction*5),7,z,'black_concrete')
        for j,b in enumerate(['red_stained_glass','yellow_stained_glass','lime_stained_glass']):
            block(x+direction*4,6-j,z,b)
    # Pocket gardens, rest spaces, bollards, bus shelter.
    for x,z in [(-96,-96),(96,-96),(-96,96),(96,96)]:
        box(x-7,0,z-7,x+7,0,z+7,'stone_bricks')
        tree(x,z)
        for bx in (x-5,x+5):
            box(bx,1,z-3,bx,1,z+3,'spruce_slab',type='bottom',waterlogged='false')
    for x in range(33,62,4): block(x,1,20,'andesite_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
    box(-59,4,16,-43,4,19,'cyan_concrete')
    for x in (-59,-43): box(x,1,19,x,3,19,'iron_bars',north='false',east='false',south='false',west='false',waterlogged='false')
    box(-58,1,19,-44,3,19,'glass')
    box(-57,1,18,-45,1,18,'spruce_slab',type='bottom',waterlogged='false')
    sign(-51,3,20,['SHINJUKU','BUS STOP','战斗测试街区',''])

def unpack(data,bits,count):
    per=64//bits; mask=(1<<bits)-1
    return np.array([(int(data[i//per]) & ((1<<64)-1)) >> ((i%per)*bits) & mask for i in range(count)],dtype=np.uint16)

def pack(values,bits):
    values=np.asarray(values).ravel()
    per=64//bits; out=[]
    for i in range(0,len(values),per):
        v=sum(int(x) << (j*bits) for j,x in enumerate(values[i:i+per]))
        out.append(v if v < 1<<63 else v-(1<<64))
    return n.LongArray(out)

def nbt_state(index):
    name,props=states[int(index)]; c=n.Compound({'Name':n.String('minecraft:'+name)})
    if props: c['Properties']=n.Compound({k:n.String(v) for k,v in props})
    return c

class Region:
    def __init__(self,path):
        self.path=path; raw=path.read_bytes() if path.exists() else bytes(8192); self.stamps=raw[4096:8192]; self.chunks={}
        for i in range(1024):
            o=int.from_bytes(raw[i*4:i*4+3],'big')*4096
            if o:
                length=int.from_bytes(raw[o:o+4],'big'); self.chunks[i]=raw[o:o+length+4]
    def read(self,i):
        raw=self.chunks[i]; assert raw[4]==2,'Unsupported compression'
        return n.File.parse(io.BytesIO(zlib.decompress(raw[5:])))
    def put(self,i,chunk):
        buf=io.BytesIO(); chunk.write(buf); payload=zlib.compress(buf.getvalue())
        self.chunks[i]=struct.pack('>I',len(payload)+1)+b'\x02'+payload
    def save(self):
        header=bytearray(4096); stamps=bytearray(self.stamps); body=bytearray(); sector=2
        for i,raw in sorted(self.chunks.items()):
            count=math.ceil(len(raw)/4096); assert count<256
            header[i*4:i*4+4]=sector.to_bytes(3,'big')+bytes([count])
            stamps[i*4:i*4+4]=int(time.time()).to_bytes(4,'big')
            body.extend(raw); body.extend(b'\0'*(count*4096-len(raw))); sector+=count
        tmp=self.path.with_suffix('.mca.pending'); tmp.write_bytes(header+stamps+body); os.replace(tmp,self.path)

def edit_chunk(c,cx,cz):
    by_y={int(s['Y']):s for s in c['sections']}
    for sy in range(YMIN//16,YMAX//16+1):
        s=by_y[sy]; bs=s['block_states']; old_palette=list(bs['palette'])
        vals=unpack(bs['data'],max(4,(len(old_palette)-1).bit_length()),4096) if 'data' in bs else np.zeros(4096,dtype=np.uint16)
        vals=vals.reshape(16,16,16)
        lookup={str(v):i for i,v in enumerate(old_palette)}
        ymin=max(YMIN,sy*16); ymax=min(YMAX,sy*16+15)
        patch=grid[ymin-YMIN:ymax-YMIN+1,cz*16-LO:cz*16-LO+16,cx*16-LO:cx*16-LO+16]
        remap=np.zeros(len(states),dtype=np.uint16)
        for idx in np.unique(patch):
            v=nbt_state(idx); key=str(v)
            if key not in lookup: lookup[key]=len(old_palette); old_palette.append(v)
            remap[idx]=lookup[key]
        vals[ymin-sy*16:ymax-sy*16+1]=remap[patch]
        unique,inverse=np.unique(vals,return_inverse=True)
        palette=n.List[n.Compound]([old_palette[int(i)] for i in unique])
        bs=n.Compound({'palette':palette})
        if len(palette)>1: bs['data']=pack(inverse,max(4,(len(palette)-1).bit_length()))
        s['block_states']=bs
    refresh_light_and_heightmaps(c)
    c['block_ticks']=n.List[n.Compound]([]); c['fluid_ticks']=n.List[n.Compound]([])
    c['block_entities']=n.List[n.Compound]([v for v in c['block_entities'] if int(v['y'])<YMIN or int(v['y'])>YMAX])
    for (x,y,z),lines in signs.items():
        if x//16==cx and z//16==cz:
            front=n.Compound({'messages':n.List[n.String]([n.String(json.dumps({'text':v},ensure_ascii=False)) for v in lines]),'color':n.String('black'),'has_glowing_text':n.Byte(0)})
            c['block_entities'].append(n.Compound({'id':n.String('minecraft:sign'),'x':n.Int(x),'y':n.Int(y),'z':n.Int(z),'is_waxed':n.Byte(1),'front_text':front,'back_text':copy.deepcopy(front)}))
    if 'extension_mask' in globals():
        from build_subway import extra_block_entities
        c['block_entities'].extend(extra_block_entities(cx,cz))

def refresh_light_and_heightmaps(c):
    # Recompute serialized heightmaps; mark all lighting for vanilla relighting.
    top=np.full(256,-65,dtype=np.int16)
    for s in c['sections']:
        s.pop('BlockLight',None); s.pop('SkyLight',None)
        if 'block_states' not in s: continue
        bs=s['block_states']; pal=bs['palette']; air=[str(p['Name']) in ('minecraft:air','minecraft:cave_air','minecraft:void_air') for p in pal]
        vals=unpack(bs['data'],max(4,(len(pal)-1).bit_length()),4096) if 'data' in bs else np.zeros(4096,dtype=np.uint16)
        solid=~np.array(air)[vals.reshape(16,256)]
        for ly in range(16): top[solid[ly]]=np.maximum(top[solid[ly]],int(s['Y'])*16+ly)
    heights=pack(top.astype(np.int32)+65,9)
    c['Heightmaps']=n.Compound({k:copy.deepcopy(heights) for k in ['WORLD_SURFACE','OCEAN_FLOOR','MOTION_BLOCKING','MOTION_BLOCKING_NO_LEAVES']})
    c['isLightOn']=n.Byte(0)

def preview(path):
    # Blueprint preview, not an in-game screenshot.
    im=Image.new('RGB',(896,960),'#202833'); d=ImageDraw.Draw(im)
    height=np.where(grid!=0,np.arange(YMIN,YMAX+1)[:,None,None],-2).max(axis=0)
    colors={'black_concrete':'#202126','gray_concrete':'#54585c','smooth_stone':'#adb2b3','light_gray_concrete':'#c0c4c9'}
    for z in range(SIZE):
        for x in range(SIZE):
            y=int(height[z,x]); b=states[int(grid[y-YMIN,z,x])][0] if y>=YMIN else 'air'
            col=colors.get(b,'#718d9f' if y>6 else '#7d9473')
            d.rectangle((x*4,z*4,x*4+3,z*4+3),fill=col)
    for b in buildings:
        x1,z1,x2,z2=b['bounds']; px=(x1-LO)*4; pz=(z1-LO)*4
        d.text((px+4,pz+8),b['name'],fill='black'); d.text((px+4,pz+22),str(b['floors'])+' FLOORS',fill='black')
    d.text((15,910),'SHINJUKU COMBAT BLOCK / 224 x 224 / BLUEPRINT, NOT GAME CAPTURE',fill='white')
    d.text((15,932),'12 ENTERABLE BUILDINGS | PEDESTRIAN BRIDGE | ROOFTOPS | DESTRUCTIBLE',fill='white')
    im.save(path)

def main():
    p=argparse.ArgumentParser(); p.add_argument('--world',type=Path,required=True); p.add_argument('--output',type=Path,required=True); a=p.parse_args()
    world=a.world.resolve(); assert world.name=='Jujusu Map Test','Explicit target safeguard'
    assert (world/'level.dat').exists()
    # A live Java session owns byte zero of session.lock on Windows.
    import msvcrt
    with (world/'session.lock').open('a+b') as lock:
        lock.seek(0)
        msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
        stamp=datetime.datetime.now().strftime('%Y%m%d-%H%M%S')
        backup=world.parent/'CodexBackups'/(world.name+'-before-shinjuku-'+stamp)
        shutil.copytree(world,backup,ignore=shutil.ignore_patterns('session.lock'))
        print('BACKUP',backup,flush=True)
        blueprint()
        from audit_city import assert_registry_valid
        assert_registry_valid(states)
        a.output.mkdir(parents=True,exist_ok=True)
        if 'city_audit_report' in globals():
            (a.output/'city-audit.json').write_text(json.dumps(city_audit_report,ensure_ascii=False,indent=2),encoding='utf8')
            (a.output/'native-requests.json').write_text(json.dumps(city_native_requests,separators=(',',':')),encoding='utf8')
        # Verify every required chunk exists before mutating anything.
        regions={}; originals={}
        for cz in range(LO//16,HI//16+1):
            for cx in range(LO//16,HI//16+1):
                key=(cx//32,cz//32)
                if key not in regions: regions[key]=Region(world/'region'/f'r.{key[0]}.{key[1]}.mca')
                r=regions[key]; i=(cx%32)+(cz%32)*32
                assert i in r.chunks,('Missing generated chunk',cx,cz)
                originals[cx,cz]=r.read(i)
        for (cx,cz),c in originals.items():
            edit_chunk(c,cx,cz); regions[cx//32,cz//32].put(cx%32+(cz%32)*32,c)
        for r in regions.values(): r.save()
        # Remove obsolete village POIs and generated entities only in edited chunks.
        for folder in ('poi','entities'):
            for path in (world/folder).glob('r.*.*.mca'):
                _,rx,rz,_=path.name.split('.'); rx,rz=int(rx),int(rz)
                r=Region(path); changed=False
                for i in list(r.chunks):
                    cx=rx*32+i%32; cz=rz*32+i//32
                    if LO//16<=cx<=HI//16 and LO//16<=cz<=HI//16:
                        del r.chunks[i]; changed=True
                if changed: r.save()
        f=n.load(world/'level.dat'); d=f['Data']
        d['Difficulty']=n.Byte(0); d['DifficultyLocked']=n.Byte(0)
        d['SpawnX']=n.Int(0); d['SpawnY']=n.Int(1); d['SpawnZ']=n.Int(6); d['SpawnAngle']=n.Float(180)
        d['DayTime']=n.Long(6000); d['raining']=n.Byte(0); d['thundering']=n.Byte(0)
        d['GameRules']['doDaylightCycle']=n.String('false'); d['GameRules']['doWeatherCycle']=n.String('false')
        def place_player(pl):
            pl['Pos']=n.List[n.Double]([n.Double(0.5),n.Double(1),n.Double(6.5)])
            pl['Rotation']=n.List[n.Float]([n.Float(180),n.Float(-8)])
            pl['Motion']=n.List[n.Double]([n.Double(0)]*3); pl['FallDistance']=n.Float(0)
            pl['Dimension']=n.String('minecraft:overworld')
        if 'Player' in d: place_player(d['Player'])
        pending=world/'level.dat.pending'; f.save(pending); os.replace(pending,world/'level.dat')
        for pf in (world/'playerdata').glob('*.dat'):
            pl=n.load(pf); place_player(pl); tmp=pf.with_suffix('.dat.pending'); pl.save(tmp); os.replace(tmp,pf)
        preview(a.output/'shinjuku-blueprint.png')
        manifest={'world':str(world),'backup':str(backup),'bounds':[LO,YMIN,LO,HI,YMAX,HI],'buildings':buildings,'changedChunks':len(originals),'spawn':[0.5,1,6.5],'peaceful':True,'blocks':int(np.count_nonzero(grid)),'paletteStates':len(states),'verification':'Serialized world verification; not yet in-game visual acceptance.'}
        # Reopen all output chunks and validate actual blockstate packing + signs.
        checked=0
        for key in regions:
            r=Region(world/'region'/f'r.{key[0]}.{key[1]}.mca')
            for (cx,cz) in originals:
                if (cx//32,cz//32)!=key: continue
                c=r.read(cx%32+(cz%32)*32)
                assert int(c['xPos'])==cx and int(c['zPos'])==cz
                by_y={int(s['Y']):s for s in c['sections']}
                for sy in range(YMIN//16,YMAX//16+1):
                    bs=by_y[sy]['block_states']; pal=bs['palette']
                    vals=unpack(bs['data'],max(4,(len(pal)-1).bit_length()),4096) if 'data' in bs else np.zeros(4096,dtype=np.uint16)
                    assert vals.max()<len(pal)
                    for idx in np.unique(vals): assert str(pal[int(idx)]['Name']).startswith('minecraft:')
                    ymin=max(YMIN,sy*16); ymax=min(YMAX,sy*16+15)
                    patch=grid[ymin-YMIN:ymax-YMIN+1,cz*16-LO:cz*16-LO+16,cx*16-LO:cx*16-LO+16]
                    decoded=vals.reshape(16,16,16)[ymin-sy*16:ymax-sy*16+1]
                    expected=np.array([str(nbt_state(i)) for i in range(len(states))],dtype=object)[patch]
                    actual=np.array([str(v) for v in pal],dtype=object)[decoded]
                    assert np.array_equal(actual,expected),('Block mismatch',cx,cz,sy)
                checked+=1
        manifest['verifiedChunks']=checked
        manifest['levelSha256']=hashlib.sha256((world/'level.dat').read_bytes()).hexdigest()
        (a.output/'shinjuku-install.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf8')
        print(json.dumps(manifest,ensure_ascii=False),flush=True)

if __name__=='__main__': main()
