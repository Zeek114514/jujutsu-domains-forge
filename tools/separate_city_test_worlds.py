"""Restore the clean city separately and replace the test world with empty flat terrain.

Both worlds must be closed. Current worlds are fully backed up before replacement.
"""
import contextlib, copy, datetime, hashlib, io, json, os, shutil, zipfile
from pathlib import Path
import nbtlib as n
import sync_test_instance as sync

CITY='Jujutsu City'
ARCHIVE=Path('E:/.minecraft/backup/Jujutsu-city/Japanese-City-v3-clean.zip')

def hashes(root):
    return {str(p.relative_to(root)):sync.digest(p) for p in root.rglob('*') if p.is_file() and p.name!='session.lock'}

def rename_checked(source,target,parent):
    assert source.resolve().is_relative_to(parent.resolve())
    assert target.resolve().is_relative_to(parent.resolve())
    assert not target.exists()
    source.rename(target)

def stage(instance,stamp):
    original=instance/'saves'/sync.WORLD
    root=instance/'world-update-staging'/stamp
    assert not root.exists()
    city=root/CITY;flat=root/sync.WORLD
    city.mkdir(parents=True);flat.mkdir()
    source={}
    with zipfile.ZipFile(ARCHIVE) as z:
        assert z.testzip() is None
        for entry in z.infolist():
            if entry.is_dir():continue
            relative=Path(entry.filename).relative_to(sync.WORLD)
            assert '..' not in relative.parts and not relative.is_absolute()
            if relative.name=='session.lock':continue
            target=city/relative
            target.parent.mkdir(parents=True,exist_ok=True)
            raw=z.read(entry);target.write_bytes(raw)
            source[str(relative)]=hashlib.sha256(raw).hexdigest()
    assert hashes(city)==source
    level=n.load(city/'level.dat');level['Data']['LevelName']=n.String('咒术都市 · 完整场景')
    level.save(city/'level.dat')
    assert {k:v for k,v in hashes(city).items() if k!='level.dat'}=={k:v for k,v in source.items() if k!='level.dat'}
    # Keep the original seed and player's inventory, but no generated chunks,
    # entities, active domains, structures or persistent mod world data.
    level=n.load(original/'level.dat');data=level['Data']
    data['LevelName']=n.String('咒术测试 · 超平坦')
    data['GameType']=n.Int(1);data['Difficulty']=n.Byte(0);data['DifficultyLocked']=n.Byte(0)
    data['allowCommands']=n.Byte(1)
    for k,v in [('SpawnX',0),('SpawnY',1),('SpawnZ',0)]:data[k]=n.Int(v)
    data['SpawnAngle']=n.Float(0);data['DayTime']=n.Long(6000)
    data['raining']=n.Byte(0);data['thundering']=n.Byte(0)
    data['WorldGenSettings']['generate_features']=n.Byte(0)
    generator=data['WorldGenSettings']['dimensions']['minecraft:overworld']['generator']
    assert str(generator['type'])=='minecraft:flat'
    settings=generator['settings'];settings['features']=n.Byte(0);settings['lakes']=n.Byte(0)
    settings['structure_overrides']=n.List[n.String]([])
    assert sum(int(layer['height']) for layer in settings['layers'])==64
    rules=data.setdefault('GameRules',n.Compound())
    for key,value in {'doMobSpawning':'false','doDaylightCycle':'false','doWeatherCycle':'false','keepInventory':'true'}.items():rules[key]=n.String(value)
    if 'Player' in data:
        player=data['Player'];player['Pos']=n.List[n.Double]([.5,1,.5])
        player['Motion']=n.List[n.Double]([0,0,0]);player['Rotation']=n.List[n.Float]([0,0])
        player['Dimension']=n.String('minecraft:overworld');player['FallDistance']=n.Float(0)
        player['Health']=n.Float(20);player['Fire']=n.Short(-20);player['playerGameType']=n.Int(1)
        player['abilities']=n.Compound({'invulnerable':n.Byte(1),'flying':n.Byte(0),'mayfly':n.Byte(1),'instabuild':n.Byte(1),'mayBuild':n.Byte(1),'flySpeed':n.Float(.05),'walkSpeed':n.Float(.1)})
        for key in ('ForgeData','ForgeCaps','ActiveEffects','SpawnX','SpawnY','SpawnZ','SpawnDimension','SpawnForced'):
            player.pop(key,None)
    # Vanilla regenerates missing terrain on first entry using this flat preset.
    level.save(flat/'level.dat');shutil.copy2(flat/'level.dat',flat/'level.dat_old')
    if (original/'serverconfig').exists():shutil.copytree(original/'serverconfig',flat/'serverconfig')
    verified=n.load(flat/'level.dat')['Data']
    assert str(verified['LevelName'])=='咒术测试 · 超平坦'
    assert int(verified['Difficulty'])==0 and int(verified['GameType'])==1
    assert not any((flat/k).exists() for k in ('region','entities','poi','data','playerdata'))
    return {'instance':str(instance),'root':str(root),'cityFiles':len(source),'cityTerrainMatchesCleanArchive':True,'flatTerrainGenerated':False,'layers':settings['layers'].unpack()}

def main():
    stamp=datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%SZ')
    instances=(sync.PRIMARY,sync.TARGET)
    backup=Path('E:/.minecraft/backup/Jujutsu-world-separation')/stamp
    reports=[]
    with contextlib.ExitStack() as stack:
        for instance in instances:
            for name in (sync.WORLD,CITY):stack.enter_context(sync.unlocked_world(instance/'saves'/name))
        for instance in instances:reports.append(stage(instance,stamp))
        # Back up and verify both current saves before changing either instance.
        for instance in instances:
            for name in (sync.WORLD,CITY):
                world=instance/'saves'/name
                if world.exists():
                    dst=backup/instance.name/name
                    shutil.copytree(world,dst,ignore=shutil.ignore_patterns('session.lock'))
                    assert hashes(world)==hashes(dst)
    # Release our lock handles before directory renames; recheck every target.
    undo=[];installed=[]
    try:
        for instance in instances:
            for name in (sync.WORLD,CITY):
                dst=instance/'saves'/name;stage_path=instance/'world-update-staging'/stamp/name
                if dst.exists():
                    with sync.unlocked_world(dst):pass
                    previous=instance/'world-update-staging'/stamp/(name+'.previous')
                    rename_checked(dst,previous,instance);undo.append((previous,dst))
                rename_checked(stage_path,dst,instance);installed.append(dst)
        for instance in instances:
            flat=instance/'saves'/sync.WORLD;city=instance/'saves'/CITY
            assert n.load(flat/'level.dat')['Data']['WorldGenSettings']['dimensions']['minecraft:overworld']['generator']['type']=='minecraft:flat'
            assert (city/'region').is_dir() and not (flat/'region').exists()
        assert hashes(instances[0]/'saves'/CITY)==hashes(instances[1]/'saves'/CITY)
    except Exception:
        for dst in reversed(installed):
            rename_checked(dst,dst.parent.parent/'world-update-staging'/stamp/(dst.name+'.failed'),dst.parent.parent)
        for previous,dst in reversed(undo):rename_checked(previous,dst,dst.parent.parent)
        raise
    result={'backup':str(backup),'cityWorld':CITY,'flatWorld':sync.WORLD,'instances':reports,'restoredCityIdentical':True,'flatMode':'creative peaceful, no structures, no random mobs'}
    out=Path('build/world-separation');out.mkdir(parents=True,exist_ok=True)
    (out/'verification.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps(result,ensure_ascii=False))

if __name__=='__main__':main()
