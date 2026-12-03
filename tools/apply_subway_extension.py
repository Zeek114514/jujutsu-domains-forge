"""Apply only recorded subway/entrance edits; preserve ground city and save state."""
import argparse,copy,datetime,hashlib,json,shutil
from pathlib import Path
import numpy as np
import nbtlib as n
import build_urban_city as city
import build_subway as subway
import sync_test_instance as sync

def sign_entity(x,y,z,lines):
    front=n.Compound({'messages':n.List[n.String]([n.String(json.dumps({'text':text},ensure_ascii=False)) for text in lines]),'color':n.String('black'),'has_glowing_text':n.Byte(0)})
    return n.Compound({'id':n.String('minecraft:sign'),'x':n.Int(x),'y':n.Int(y),'z':n.Int(z),'is_waxed':n.Byte(1),'front_text':front,'back_text':copy.deepcopy(front)})

def apply(world,output):
    b=city.b;mask=subway.MASK;regions={};before={};edited={};modified=0
    with sync.unlocked_world(world):
        stamp=datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%SZ')
        backup=world.parent/'CodexBackups'/(world.name+'-before-subway-'+stamp)
        shutil.copytree(world,backup,ignore=shutil.ignore_patterns('session.lock'))
        print('BACKUP',backup,flush=True)
        protected={str(f.relative_to(world)):hashlib.sha256(f.read_bytes()).hexdigest() for f in world.rglob('*') if f.is_file() and f.name!='session.lock' and f.relative_to(world).parts[0]!='region'}
        for cz in range(b.LO//16,b.HI//16+1):
            for cx in range(b.LO//16,b.HI//16+1):
                z0=cz*16-b.LO;x0=cx*16-b.LO;chunk_mask=mask[:,z0:z0+16,x0:x0+16]
                if not chunk_mask.any():continue
                key=cx//32,cz//32
                if key not in regions:
                    regions[key]=b.Region(world/'region'/f'r.{key[0]}.{key[1]}.mca');before[key]=dict(regions[key].chunks)
                region=regions[key];idx=cx%32+(cz%32)*32
                assert idx in region.chunks,('Ungenerated extension chunk',cx,cz)
                chunk=region.read(idx);original=copy.deepcopy(chunk)
                for section in chunk['sections']:
                    sy=int(section['Y']);a=sy*16-b.YMIN
                    if a<0 or a+16>mask.shape[0]:continue
                    target_mask=chunk_mask[a:a+16]
                    if not target_mask.any():continue
                    bs=section['block_states'];palette=list(bs['palette'])
                    values=b.unpack(bs['data'],max(4,(len(palette)-1).bit_length()),4096).reshape(16,16,16) if 'data' in bs else np.zeros((16,16,16),dtype=np.uint16)
                    old_names=np.array([str(p) for p in palette],dtype=object)[values]
                    wanted=b.grid[a:a+16,z0:z0+16,x0:x0+16]
                    names={str(p):i for i,p in enumerate(palette)};remap=np.zeros(len(b.states),dtype=np.uint16)
                    for state in np.unique(wanted[target_mask]):
                        tag=b.nbt_state(state);text=str(tag)
                        if text not in names:names[text]=len(palette);palette.append(tag)
                        remap[state]=names[text]
                    values[target_mask]=remap[wanted[target_mask]]
                    unique,inverse=np.unique(values,return_inverse=True)
                    result=n.Compound({'palette':n.List[n.Compound]([palette[int(i)] for i in unique])})
                    if len(unique)>1:result['data']=b.pack(inverse,max(4,(len(unique)-1).bit_length()))
                    section['block_states']=result
                    actual=np.array([str(palette[int(i)]) for i in unique],dtype=object)[inverse.reshape(16,16,16)]
                    expected=np.array([str(b.nbt_state(i)) for i in range(len(b.states))],dtype=object)[wanted]
                    assert np.array_equal(old_names[~target_mask],actual[~target_mask])
                    assert np.array_equal(expected[target_mask],actual[target_mask])
                    modified+=int(np.count_nonzero(old_names[target_mask]!=actual[target_mask]))
                # Only tile entities inside the edited volume are replaced.
                old_entities={tuple(int(e[k]) for k in ('x','y','z')):e for e in chunk['block_entities']}
                kept=[]
                for pos,e in old_entities.items():
                    x,y,z=pos
                    touched=b.YMIN<=y<=b.YMAX and mask[y-b.YMIN,z-b.LO,x-b.LO]
                    if not touched:kept.append(e)
                    elif 'Items' in e and len(e['Items']):
                        desired=b.states[int(b.grid[y-b.YMIN,z-b.LO,x-b.LO])][0]
                        if str(e['id'])!='minecraft:barrel' or desired!='barrel':
                            raise ValueError('Occupied existing container in construction volume: '+str(pos))
                for (x,y,z),lines in subway.SIGNS.items():
                    if x//16==cx and z//16==cz:kept.append(sign_entity(x,y,z,lines))
                for entity in subway.extra_block_entities(cx,cz):
                    pos=tuple(int(entity[k]) for k in ('x','y','z'));old=old_entities.get(pos)
                    kept.append(old if old is not None and str(old['id'])=='minecraft:barrel' else entity)
                assert len({tuple(int(e[k]) for k in ('x','y','z')) for e in kept})==len(kept)
                chunk['block_entities']=n.List[n.Compound](kept)
                b.refresh_light_and_heightmaps(chunk)
                for k in original:
                    if k not in ('sections','block_entities','Heightmaps','isLightOn'):assert original[k]==chunk[k],k
                region.put(idx,chunk);edited[key,idx]=chunk
        # Preflight completes for every chunk before any region is replaced.
        for region in regions.values():region.save()
        for key,old_chunks in before.items():
            actual=b.Region(regions[key].path)
            for idx,raw in old_chunks.items():
                if (key,idx) in edited:assert actual.read(idx)==edited[key,idx]
                else:assert actual.chunks[idx]==raw
        for relative,sha in protected.items():assert hashlib.sha256((world/relative).read_bytes()).hexdigest()==sha,relative
        output.mkdir(parents=True,exist_ok=True)
        (output/'native-requests.json').write_text(json.dumps(b.city_native_requests,separators=(',',':')),encoding='utf8')
        (output/'city-audit.json').write_text(json.dumps(b.city_audit_report,ensure_ascii=False,indent=2),encoding='utf8')
        report={'world':str(world),'backup':str(backup),'changedChunks':len(edited),'changedBlocks':modified,'recordedCells':int(mask.sum()),'shops':list(subway.SHOPS),'preservedPlayerAndEntities':True,'preservedUneditedBlocks':True,'nativeRequests':len(b.city_native_requests)}
        (output/'extension-install.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
        print(json.dumps(report,ensure_ascii=False),flush=True)

def main():
    p=argparse.ArgumentParser();p.add_argument('--world',type=Path,required=True);p.add_argument('--output',type=Path,required=True);a=p.parse_args()
    world=a.world.resolve();assert world.name==sync.WORLD and (world/'level.dat').exists()
    city.blueprint();apply(world,a.output)

if __name__=='__main__':main()
