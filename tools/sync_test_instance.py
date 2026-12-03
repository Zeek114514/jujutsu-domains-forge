"""Mirror the primary Forge instance into a separate, launchable HMCL test version.

Use --reset-map after rebuilding the map. Normal mod updates preserve test damage.
Use --jar PATH to install a new production mod into BOTH instances.
Minecraft must not be using either target world while this command runs.
"""
import argparse, contextlib, datetime, hashlib, json, msvcrt, os, shutil, zipfile
from pathlib import Path

PRIMARY=Path('E:/.minecraft/versions/1.20.1-Forge')
TARGET=Path('E:/.minecraft/versions/Jujutsu-Test')
WORLD='Jujusu Map Test'

def digest(path): return hashlib.sha256(path.read_bytes()).hexdigest()

def atomic_copy(source,target):
    target.parent.mkdir(parents=True,exist_ok=True)
    tmp=target.with_name(target.name+'.pending')
    shutil.copy2(source,tmp)
    assert digest(source)==digest(tmp)
    os.replace(tmp,target)

@contextlib.contextmanager
def unlocked_world(world):
    if not world.exists():
        yield; return
    with (world/'session.lock').open('a+b') as lock:
        lock.seek(0)
        msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
        try: yield
        finally:
            lock.seek(0); msvcrt.locking(lock.fileno(),msvcrt.LK_UNLCK,1)

def install_jar(jar,stamp):
    assert jar.suffix=='.jar' and 'visual-test' not in jar.name
    with zipfile.ZipFile(jar) as z:
        assert b'modId="unlimitedvoid"' in z.read('META-INF/mods.toml').replace(b' ',b'')
        assert not any('VisualTest' in name for name in z.namelist()),'QA jar is not a production release'
    # Stage and verify both copies before changing either live mod directory.
    staged=[]
    for instance in (PRIMARY,TARGET):
        dst=instance/'mods'/jar.name; stage=instance/'mod-update-staging'/jar.name
        atomic_copy(jar,stage); staged.append((instance,dst,stage))
    undo=[]
    try:
        for instance,dst,stage in staged:
            backup=instance/'mod-backups'/stamp; backup.mkdir(parents=True,exist_ok=True)
            for old in (instance/'mods').glob('unlimited-void*.jar'):
                saved=backup/old.name; old.rename(saved); undo.append((saved,old))
            atomic_copy(stage,dst)
        assert all(digest(dst)==digest(jar) for _,dst,_ in staged)
    except Exception:
        for _,dst,_ in staged:
            if dst.exists() and digest(dst)==digest(jar): dst.unlink()
        for saved,old in reversed(undo): saved.rename(old)
        raise

def set_game_dir(args):
    game=args.get('game',[]) if isinstance(args,dict) else []
    if '--gameDir' in game: game[game.index('--gameDir')+1]=str(TARGET)

def main():
    p=argparse.ArgumentParser(); p.add_argument('--reset-map',action='store_true'); p.add_argument('--jar',type=Path)
    a=p.parse_args(); stamp=datetime.datetime.now(datetime.timezone.utc).strftime('%Y%m%dT%H%M%SZ')
    assert PRIMARY.exists() and (PRIMARY/'saves'/WORLD/'level.dat').exists()
    TARGET.mkdir(parents=True,exist_ok=True)
    with unlocked_world(PRIMARY/'saves'/WORLD),unlocked_world(TARGET/'saves'/WORLD):
        if a.jar: install_jar(a.jar.resolve(),stamp)
        # Standalone version metadata. Pin gameDir even if launcher isolation is off.
        metadata=json.loads((PRIMARY/'1.20.1-Forge.json').read_text(encoding='utf8'))
        metadata['id']=TARGET.name; metadata['jar']=TARGET.name
        set_game_dir(metadata.get('arguments',{}))
        for patch in metadata.get('patches',[]): set_game_dir(patch.get('arguments',{}))
        version=TARGET/(TARGET.name+'.json'); version_tmp=version.with_suffix('.json.pending')
        version_tmp.write_text(json.dumps(metadata,ensure_ascii=False,indent=2),encoding='utf8'); os.replace(version_tmp,version)
        atomic_copy(PRIMARY/'1.20.1-Forge.jar',TARGET/(TARGET.name+'.jar'))
        for name in ('log4j2.xml','options.txt'):
            if (PRIMARY/name).exists() and (name!='options.txt' or not (TARGET/name).exists()): atomic_copy(PRIMARY/name,TARGET/name)
        # Copy resource/configuration files; keep unrelated saves out of the test instance.
        for folder in ('config','defaultconfigs','resourcepacks','shaderpacks','natives-windows-x86_64'):
            src=PRIMARY/folder
            if src.exists():
                for file in src.rglob('*'):
                    if file.is_file(): atomic_copy(file,TARGET/folder/file.relative_to(src))
        source_mods={f.name:f for f in (PRIMARY/'mods').glob('*.jar')}
        assert source_mods,'No enabled source mods'
        for file in (TARGET/'mods').glob('*.jar'):
            if file.name not in source_mods:
                backup=TARGET/'mod-backups'/stamp; backup.mkdir(parents=True,exist_ok=True); file.rename(backup/file.name)
        for name,file in source_mods.items(): atomic_copy(file,TARGET/'mods'/name)
        reset=a.reset_map or not (TARGET/'saves'/WORLD/'level.dat').exists()
        if reset:
            dst=TARGET/'saves'/WORLD; stage=TARGET/'saves'/(WORLD+'.pending')
            assert not stage.exists(),'Inspect leftover staged map before retrying'
            shutil.copytree(PRIMARY/'saves'/WORLD,stage,ignore=shutil.ignore_patterns('session.lock'))
            expected={str(f.relative_to(stage)):digest(f) for f in stage.rglob('*') if f.is_file()}
            for relative,sha in expected.items(): assert digest(PRIMARY/'saves'/WORLD/relative)==sha
            # Release the test world's temporary lock handle before directory rename.
            # A new target has no lock; existing worlds are swapped after leaving context.
        else: expected={}
    map_backup=None
    if reset:
        # Recheck locks immediately before the atomic directory swap.
        # Windows prevents rename if Minecraft acquired the directory/region handles.
        if dst.exists():
            map_backup=PRIMARY.parent.parent/'backup'/'Jujutsu-Test'/stamp/WORLD
            assert dst.resolve().parent==(TARGET/'saves').resolve()
            assert map_backup.resolve().is_relative_to((PRIMARY.parent.parent/'backup'/'Jujutsu-Test').resolve())
            map_backup.parent.mkdir(parents=True,exist_ok=True); dst.rename(map_backup)
        assert stage.resolve().parent==(TARGET/'saves').resolve()
        try: stage.rename(dst)
        except Exception:
            if map_backup and map_backup.exists(): map_backup.rename(dst)
            raise
        assert all(digest(dst/rel)==sha for rel,sha in expected.items())
    primary_hashes={name:digest(f) for name,f in source_mods.items()}
    test_hashes={f.name:digest(f) for f in (TARGET/'mods').glob('*.jar')}
    assert primary_hashes==test_hashes
    assert digest(PRIMARY/'1.20.1-Forge.jar')==digest(TARGET/(TARGET.name+'.jar'))
    assert metadata['arguments']['game'][metadata['arguments']['game'].index('--gameDir')+1]==str(TARGET)
    report={'primary':str(PRIMARY),'test':str(TARGET),'world':WORLD,'mapReset':reset,'mapFilesVerified':len(expected),'previousTestMapBackup':str(map_backup) if map_backup else None,'mods':primary_hashes,'clientJarVerified':True,'explicitGameDirectory':str(TARGET),'timeUtc':stamp}
    output=Path(__file__).resolve().parent.parent/'build'/'instance-sync'; output.mkdir(parents=True,exist_ok=True)
    for path in (output/'latest.json',TARGET/'jujutsu-sync.json'):
        path.write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps(report,ensure_ascii=False),flush=True)

if __name__=='__main__': main()
