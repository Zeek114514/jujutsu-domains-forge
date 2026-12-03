"""Replace only the former generated blackstone road tiles, without resetting saves."""
import collections, copy, datetime, hashlib, io, json, shutil, zipfile
from pathlib import Path
import numpy as np
import nbtlib as n
import build_shinjuku_scene as city
import sync_test_instance as sync

COORDS=sorted({p for c in (-184,-120,-60,0,60,120,184) for k in (-155,-89,-29,31,91,153) for p in ((c+2,k),(k,c+2))})
OLD='minecraft:polished_blackstone';NEW='minecraft:black_concrete'

def patch(world):
    regions={};before={};changed=[];modified_chunks=set();skipped=collections.Counter()
    by_chunk=collections.defaultdict(list)
    for x,z in COORDS:by_chunk[x//16,z//16].append((x,z))
    for (cx,cz),points in by_chunk.items():
        key=cx//32,cz//32
        if key not in regions:
            path=world/'region'/f'r.{key[0]}.{key[1]}.mca'
            regions[key]=city.Region(path);before[key]=dict(regions[key].chunks)
        region=regions[key];idx=cx%32+(cz%32)*32
        if idx not in region.chunks:skipped['ungenerated']+=len(points);continue
        chunk=region.read(idx);section=next(s for s in chunk['sections'] if int(s['Y'])==-1)
        states=section['block_states'];palette=list(states['palette'])
        values=city.unpack(states['data'],max(4,(len(palette)-1).bit_length()),4096) if 'data' in states else np.zeros(4096,dtype=np.uint16)
        original=values.copy();local=[]
        replacement=next((i for i,p in enumerate(palette) if str(p['Name'])==NEW),None)
        if replacement is None:replacement=len(palette);palette.append(n.Compound({'Name':n.String(NEW)}))
        for x,z in points:
            offset=15*256+(z%16)*16+x%16
            if str(palette[int(values[offset])]['Name'])==OLD:
                values[offset]=replacement;changed.append([x,-1,z]);local.append(offset)
            else:skipped[str(palette[int(values[offset])]['Name'])]+=1
        if not local:continue
        # Check that only requested block indices changed, then compact the palette.
        assert set(np.flatnonzero(original!=values))==set(local)
        used,inverse=np.unique(values,return_inverse=True)
        final=n.Compound({'palette':n.List[n.Compound]([palette[int(i)] for i in used])})
        if len(used)>1:final['data']=city.pack(inverse,max(4,(len(used)-1).bit_length()))
        section['block_states']=final;region.put(idx,chunk);modified_chunks.add((key,idx))
        # Reparse pending chunk and compare every NBT field except this block palette.
        check=region.read(idx);old=city.Region.__new__(city.Region);old.chunks=before[key]
        expected=old.read(idx)
        expected_section=next(s for s in expected['sections'] if int(s['Y'])==-1)
        expected_section['block_states']=copy.deepcopy(final)
        assert check==expected,'Unexpected NBT change'
        decoded=city.unpack(final['data'],max(4,(len(used)-1).bit_length()),4096) if 'data' in final else np.zeros(4096,dtype=np.uint16)
        for i in range(4096):
            actual=final['palette'][int(decoded[i])]
            wanted=palette[int(original[i])] if i not in local else n.Compound({'Name':n.String(NEW)})
            assert actual==wanted,'Unexpected neighboring block change'
    for key,region in regions.items():
        if any(k==key for k,_ in modified_chunks):region.save()
        verify=city.Region(region.path)
        for idx,raw in before[key].items():
            if (key,idx) not in modified_chunks:assert verify.chunks[idx]==raw
            else:assert verify.read(idx)==region.read(idx)
    return {'world':str(world),'changedBlocks':len(changed),'changedChunks':len(modified_chunks),'positions':changed,'skipped':dict(skipped),'neighborBlocksAndNBTVerified':True}

def main():
    project=Path(__file__).resolve().parents[1];out=project/'build/road-surface-fix';out.mkdir(parents=True,exist_ok=True)
    stamp=datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%SZ');reports=[]
    with sync.unlocked_world(sync.PRIMARY/'saves'/sync.WORLD),sync.unlocked_world(sync.TARGET/'saves'/sync.WORLD):
        for instance in (sync.PRIMARY,sync.TARGET):
            world=instance/'saves'/sync.WORLD
            backup=instance.parent.parent/'backup'/'Jujutsu-road-surface'/stamp/instance.name/sync.WORLD
            shutil.copytree(world,backup,ignore=shutil.ignore_patterns('session.lock'))
            untouched={str(p.relative_to(world)):hashlib.sha256(p.read_bytes()).hexdigest() for p in world.rglob('*') if p.is_file() and p.relative_to(world).parts[0]!='region' and p.name!='session.lock'}
            report=patch(world);report['backup']=str(backup)
            for rel,sha in untouched.items():assert hashlib.sha256((world/rel).read_bytes()).hexdigest()==sha
            reports.append(report)
    # Apply the same surgical change to the independent clean map ZIP.
    archive=sync.PRIMARY.parent.parent/'backup/Jujutsu-city/Japanese-City-v3-clean.zip'
    archive_backup=archive.with_name('Japanese-City-v3-before-road-surface-'+stamp+'.zip')
    shutil.copy2(archive,archive_backup)
    stage=out/('clean-'+stamp);stage.mkdir()
    with zipfile.ZipFile(archive) as z:
        assert z.testzip() is None
        for item in z.infolist():
            target=(stage/item.filename).resolve();assert target.is_relative_to(stage.resolve())
            if item.is_dir():target.mkdir(parents=True,exist_ok=True)
            else:target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(z.read(item))
    clean=stage/sync.WORLD;clean_report=patch(clean)
    temporary=archive.with_suffix('.zip.pending')
    files=[p for p in clean.rglob('*') if p.is_file() and p.name!='session.lock']
    with zipfile.ZipFile(temporary,'w',compression=zipfile.ZIP_DEFLATED) as z:
        for p in files:z.write(p,str(Path(sync.WORLD)/p.relative_to(clean)))
    with zipfile.ZipFile(temporary) as z:
        assert z.testzip() is None
        for p in files:assert z.read(str(Path(sync.WORLD)/p.relative_to(clean)).replace('\\','/'))==p.read_bytes()
    temporary.replace(archive)
    result={'worlds':reports,'cleanArchive':str(archive),'archiveBackup':str(archive_backup),'cleanMapPatch':clean_report,'preservedExistingDestruction':True}
    (out/'report.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps({r['world']:r['changedBlocks'] for r in reports},ensure_ascii=False));print('CLEAN_ARCHIVE_PATCHED',clean_report['changedBlocks'])

if __name__=='__main__':main()
