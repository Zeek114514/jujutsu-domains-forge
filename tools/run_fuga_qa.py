"""Explicit opt-in Windows GUI QA; isolated directories and retained child-process handles only."""
from pathlib import Path
import json,subprocess,uuid,shutil,sys,re,time,argparse,os
p=argparse.ArgumentParser(description='Windows disposable Forge client/network/shader QA; never opens your saves')
p.add_argument('--minecraft-root',required=True)
p.add_argument('--version-dir',help='Forge launcher profile directory; defaults to versions/1.20.1-Forge')
p.add_argument('--java',default=shutil.which('java') or str(Path(os.environ.get('JAVA_HOME',''))/'bin/java.exe'))
p.add_argument('--mode',choices=['network','shader','plain'],default='network')
p.add_argument('--run-id',default=str(int(time.time())))
p.add_argument('--compat-dir',help='Directory containing only Oculus and Embeddium test jars and the chosen shader zip')
p.add_argument('--shader-pack',default='ComplementaryReimagined_r5.2.2.zip')
p.add_argument('--test-jar',help='Explicit visual-test jar; otherwise use newest build/libs/*-visual-test.jar')
p.add_argument('--width',type=int,default=960)
p.add_argument('--height',type=int,default=540)
p.add_argument('--suite',choices=['combat','seals','limitless','slashes','combo','particles','npcs','npccombat','npcdomains','npcnatural','sukunabalance','sukunaarmy','duel','mahoraga','mahoragacombat','mahoragaowned','mahoragaanim','sundog','sundogservant','sundogprank','npcweight','roadmap','cursedtools','toji','lastresort','advanced','maximumblue','arts','blackflash','vows','loadouts','city','station','music'],default='combat')
p.add_argument('--scene-world',type=Path,help='Closed existing save to COPY for city or station QA')
p.add_argument('--city-audit',type=Path,help='Native block identity and canSurvive fixture requests')
p.add_argument('--city-view',choices=['city','subway'],default='city')
p.add_argument('--music-dir',type=Path,help='Local Vorbis fixtures for the isolated music suite')
args=p.parse_args()
if args.suite=='music' and (args.mode!='plain' or not args.music_dir): p.error('Music QA requires plain mode and --music-dir')
if args.suite=='city' and (args.mode!='plain' or not args.scene_world): p.error('City QA requires plain mode and --scene-world')
if args.suite in ['arts','maximumblue','blackflash','vows','station'] and args.mode=='network':p.error('This suite requires one isolated client')
if args.suite in ['particles','npcs','npccombat','npcdomains','npcnatural','sukunabalance','sukunaarmy','duel','mahoraga','mahoragacombat','mahoragaowned','mahoragaanim','sundog','sundogservant','sundogprank','npcweight'] and args.mode=='network':p.error('Particle capture uses one isolated client')
if args.suite=='cursedtools' and args.mode=='network':p.error('Cursed tools QA uses one isolated client')
if args.suite=='seals' and args.mode=='network':p.error('Seal suite uses one isolated client; choose plain or shader')
if args.suite=='slashes' and args.mode=='network':p.error('Slash preview captures one client; choose plain or shader')
if os.name!='nt':p.error('This launcher harness uses a Windows Forge profile. Gradle headless checks remain cross-platform.')
assert re.fullmatch('[a-zA-Z0-9-]+',args.run_id)
project=Path(__file__).resolve().parents[1]
base=Path(args.minecraft_root).resolve();version=Path(args.version_dir).resolve() if args.version_dir else base/'versions/1.20.1-Forge';libs=base/'libraries'
d=json.loads((version/(version.name+'.json')).read_text('utf-8-sig'))
root=project/'build'/('fuga-combat-'+args.mode+'-'+args.run_id);root.mkdir(parents=True,exist_ok=True)
def permitted(rules):
 if not rules:return True
 allow=False
 for rule in rules:
  os=rule.get('os',{})
  if os.get('name','windows') not in ['windows','universal'] or os.get('arch','amd64') not in ['amd64','x86_64'] or rule.get('features'):continue
  allow=rule['action']=='allow'
 return allow
cp=[]
for lib in d['libraries']:
 if not permitted(lib.get('rules')):continue
 art=lib.get('downloads',{}).get('artifact',{})
 if art.get('path'):path=libs/art['path']
 else:
  group,artifact,v,*classifier=lib['name'].split(':');path=libs/group.replace('.','/')/artifact/v/(artifact+'-'+v+('-'+classifier[0] if classifier else '')+'.jar')
 assert path.exists(),path
 cp.append(str(path))
client_jar_name=d.get('jar',version.name)+'.jar'
cp.append(str(version/client_jar_name))
candidates=list((project/'build/libs').glob('*-visual-test.jar'))
assert args.test_jar or candidates,'Build -PvisualTest=true jar first'
jar=Path(args.test_jar).resolve() if args.test_jar else max(candidates,key=lambda f:f.stat().st_mtime)
assert jar.exists(),jar
def launch(role):
 game=root/role;assert not game.exists(), 'Use a fresh QA folder to preserve evidence';(game/'mods').mkdir(parents=True)
 shutil.copy2(jar,game/'mods'/jar.name)
 if args.suite=='music': shutil.copytree(args.music_dir,game/'jujutsu-music')
 if args.suite=='city':
  shutil.copytree(args.scene_world,game/'saves/City-QA',ignore=shutil.ignore_patterns('session.lock'))
  if (version/'config').exists(): shutil.copytree(version/'config',game/'config')
  if args.city_audit: shutil.copy2(args.city_audit,game/'city-audit-requests.json')
 if args.suite=='station' and args.scene_world:
  shutil.copytree(args.scene_world,game/'saves/Mission-Station-QA',ignore=shutil.ignore_patterns('session.lock'))
  (game/'saves/Mission-Station-QA/unlimitedvoid-station-entry.enabled').touch()
 if args.suite in ['slashes','vows','loadouts'] and (version/'config').exists(): shutil.copytree(version/'config',game/'config')
 if args.suite=='seals':
  (game/'config').mkdir(exist_ok=True)
  (game/'config/unlimitedvoid-common.toml').write_text('fugaDamageRadius=16.0\nfugaBaseDamage=32.0\nfugaDustDamage=80.0\nshrineTerrainDamage=false\n','utf-8')
 if args.mode=='shader':
  downloads=Path(args.compat_dir).resolve() if args.compat_dir else project/'build/compat-downloads'
  for f in downloads.glob('*.jar'):shutil.copy2(f,game/'mods'/f.name)
  (game/'shaderpacks').mkdir();shader=downloads/args.shader_pack;shutil.copy2(shader,game/'shaderpacks'/shader.name)
  (game/'config').mkdir(exist_ok=True);(game/'config/oculus.properties').write_text('enableShaders=true\nshaderPack='+shader.name+'\n','utf-8')
  (game/'shaderpacks'/(shader.name+'.txt')).write_text('SHADOW_QUALITY=0.5\nSHADOW_DISTANCE=64.0\n','utf-8')
 (game/'options.txt').write_text('lang:zh_cn\nonboardAccessibility:false\nrenderDistance:8\nsimulationDistance:5\nmaxFps:120\npauseOnLostFocus:false\nenableVsync:false\nentityShadows:false\n','utf-8')
 if args.suite in ['particles','city','slashes']:
  settings=game/'options.txt';settings.write_text(settings.read_text('utf-8').replace('renderDistance:8','renderDistance:16'),'utf-8')
 values={'natives_directory':str(version/'natives-windows-x86_64'),'launcher_name':'Jujutsu-isolated-QA','launcher_version':'1','classpath':';'.join(cp),'classpath_separator':';','library_directory':str(libs),'version_name':d['id'],'primary_jar_name':client_jar_name,'auth_player_name':'FugaObserver' if role=='observer' else 'FugaHost','game_directory':str(game),'assets_root':str(base/'assets'),'assets_index_name':str(d['assetIndex']['id']),'auth_uuid':uuid.uuid3(uuid.NAMESPACE_DNS,'OfflinePlayer:'+('FugaObserver' if role=='observer' else 'FugaHost')).hex,'auth_access_token':'0','clientid':'0','auth_xuid':'0','user_type':'mojang','version_type':'release'}
 def expand(s):return re.sub(r'\$\{([^}]+)\}',lambda m:values[m.group(1)],s)
 def arguments(items):
  out=[]
  for arg in items:
   if isinstance(arg,dict):
    if not permitted(arg.get('rules')):continue
    v=arg['value'];out.extend(expand(x) for x in (v if isinstance(v,list) else [v]))
   else:out.append(expand(arg))
  return out
 java=Path(args.java);assert java.exists(),'Pass --java pointing to a JDK17 java.exe'
 command=[str(java),'-Duv.cityView='+args.city_view,'-Xmx3000M' if args.suite in ['city','slashes'] else '-Xmx1800M','-Duv.'+('duelTest' if args.suite=='duel' else 'musicTest' if args.suite=='music' else 'stationTest' if args.suite=='station' else 'loadoutTest' if args.suite=='loadouts' else 'vowTest' if args.suite=='vows' else 'cityTest' if args.suite=='city' else 'blackFlashTest' if args.suite=='blackflash' else 'combatArtsTest' if args.suite=='arts' else 'maximumBlueTest' if args.suite=='maximumblue' else 'advancedCombatTest' if args.suite=='advanced' else 'lastResortTest' if args.suite=='lastresort' else 'tojiTest' if args.suite=='toji' else 'cursedToolsTest' if args.suite=='cursedtools' else 'roadmapTest' if args.suite=='roadmap' else 'npcWeightTest' if args.suite=='npcweight' else 'sunDogPrankTest' if args.suite=='sundogprank' else 'sunDogServantTest' if args.suite=='sundogservant' else 'sunDogTest' if args.suite=='sundog' else 'mahoragaAnimationTest' if args.suite=='mahoragaanim' else 'mahoragaOwnedTest' if args.suite=='mahoragaowned' else 'mahoragaCombatTest' if args.suite=='mahoragacombat' else 'mahoragaTest' if args.suite=='mahoraga' else 'sukunaArmyTest' if args.suite=='sukunaarmy' else 'sukunaBalanceTest' if args.suite=='sukunabalance' else 'npcNaturalTest' if args.suite=='npcnatural' else 'npcDomainTest' if args.suite=='npcdomains' else 'npcCombatTest' if args.suite=='npccombat' else 'npcTest' if args.suite=='npcs' else 'fugaParticleTest' if args.suite=='particles' else 'comboTest' if args.suite=='combo' else 'slashTest' if args.suite=='slashes' else 'limitlessTest' if args.suite=='limitless' else 'sealTest' if args.suite=='seals' else 'fugaCombatTest')+'=true','-Duv.fugaNetwork='+str(args.mode=='network' and role=='host').lower(),'-Duv.fugaObserver='+str(role=='observer').lower(),'-Duv.shaderTest='+str(args.mode=='shader').lower(),'-Duv.readyFile='+str(root/'ready')]+arguments(d['arguments']['jvm'])+[d['mainClass']]+arguments(d['arguments']['game'])+['--width',str(args.width),'--height',str(args.height)]
 # Profiles may pin an absolute game directory: QA must always override it.
 command[command.index('--gameDir')+1]=str(game)
 log=(game/'console.log').open('w',encoding='utf-8')
 environment=os.environ.copy();environment['ALSOFT_DRIVERS']='null'
 proc=subprocess.Popen(command,cwd=game,stdout=log,stderr=subprocess.STDOUT,creationflags=0x08000000,env=environment)
 return proc,log
host,log=launch('host');observer=None
try:
 if args.mode=='network':
  deadline=time.monotonic()+180
  while not(root/'ready').exists():
   if host.poll() is not None:raise RuntimeError('Host exited before ready')
   if time.monotonic()>deadline:raise TimeoutError('Host startup timeout')
   time.sleep(.5)
  observer,observerlog=launch('observer');print('HOST_AND_OBSERVER_STARTED',flush=True)
 host.wait(timeout=240);log.close()
 if observer:observer.wait(timeout=30);observerlog.close()
 text=(root/'host/console.log').read_text('utf-8',errors='replace')
 assert ('DUEL_TEST_COMPLETE' if args.suite=='duel' else 'MUSIC_TEST_COMPLETE' if args.suite=='music' else 'STATION_TEST_COMPLETE' if args.suite=='station' else 'LOADOUT_TEST_COMPLETE' if args.suite=='loadouts' else 'VOW_TEST_COMPLETE' if args.suite=='vows' else 'CITY_TEST_COMPLETE' if args.suite=='city' else 'BLACK_FLASH_TEST_COMPLETE' if args.suite=='blackflash' else 'COMBAT_ARTS_TEST_COMPLETE' if args.suite=='arts' else 'MAXIMUM_BLUE_TEST_COMPLETE' if args.suite=='maximumblue' else 'ADVANCED_COMBAT_TEST_COMPLETE' if args.suite=='advanced' else 'LAST_RESORT_TEST_COMPLETE' if args.suite=='lastresort' else 'TOJI_TEST_COMPLETE' if args.suite=='toji' else 'CURSED_TOOLS_TEST_COMPLETE' if args.suite=='cursedtools' else 'ROADMAP_TEST_COMPLETE' if args.suite=='roadmap' else 'NPC_WEIGHT_TEST_COMPLETE' if args.suite=='npcweight' else 'PRANK_TEST_COMPLETE' if args.suite=='sundogprank' else 'SUN_DOG_SERVANT_TEST_COMPLETE' if args.suite=='sundogservant' else 'SUN_DOG_TEST_COMPLETE' if args.suite=='sundog' else 'MAHORAGA_ANIMATION_TEST_COMPLETE' if args.suite=='mahoragaanim' else 'MAHORAGA_COMBAT_TEST_COMPLETE' if args.suite in ['mahoragacombat','mahoragaowned'] else 'MAHORAGA_TEST_COMPLETE' if args.suite=='mahoraga' else 'SUKUNA_BALANCE_TEST_COMPLETE' if args.suite in ['sukunabalance','sukunaarmy'] else 'NPC_DOMAIN_TEST_COMPLETE' if args.suite in ['npcdomains','npcnatural'] else 'NPC_COMBAT_TEST_COMPLETE' if args.suite=='npccombat' else 'NPC_TEST_COMPLETE' if args.suite=='npcs' else 'FUGA_PARTICLE_PREVIEW_COMPLETE' if args.suite=='particles' else 'PURPLE_COMBO_TEST_COMPLETE' if args.suite=='combo' else 'SHRINE_SLASH_PREVIEW_COMPLETE' if args.suite=='slashes' else 'LIMITLESS_TEST_COMPLETE' if args.suite=='limitless' else 'DOMAIN_SEAL_TEST_COMPLETE' if args.suite=='seals' else 'FUGA_COMBAT_TEST_COMPLETE') in text and all(marker not in text for marker in ['DUEL_FAIL','MUSIC_FAIL','STATION_FAIL','LOADOUT_FAIL','VOW_FAIL','CITY_FAIL','BLACK_FLASH_FAIL','COMBAT_ARTS_FAIL','MAXIMUM_BLUE_FAIL','ADVANCED_COMBAT_FAIL','LAST_RESORT_FAIL','TOJI_FAIL','CURSED_TOOLS_FAIL','ROADMAP_FAIL','NPC_WEIGHT_FAIL','PRANK_FAIL','SUN_DOG_SERVANT_FAIL','SUN_DOG_FAIL','MAHORAGA_ANIMATION_FAIL','MAHORAGA_COMBAT_FAIL','MAHORAGA_FAIL','SUKUNA_BALANCE_FAIL','NPC_DOMAIN_FAIL','NPC_COMBAT_FAIL','NPC_FAIL','FUGA_COMBAT_FAIL','DOMAIN_SEAL_FAIL','LIMITLESS_FAIL','PURPLE_COMBO_FAIL']), 'Host test failed; inspect console.log'
 if observer:
  text=(root/'observer/console.log').read_text('utf-8',errors='replace');assert ('LOADOUT_OBSERVER_COMPLETE' if args.suite=='loadouts' else 'ROADMAP_OBSERVER_COMPLETE' if args.suite=='roadmap' else 'PURPLE_COMBO_OBSERVER_COMPLETE' if args.suite=='combo' else 'LIMITLESS_OBSERVER_COMPLETE' if args.suite=='limitless' else 'FUGA_NETWORK_OBSERVER_COMPLETE') in text and all(marker not in text for marker in ['LOADOUT_FAIL','FUGA_COMBAT_FAIL','LIMITLESS_FAIL','PURPLE_COMBO_FAIL'])
 print('FUGA_QA_PASS '+args.mode,flush=True)
finally:
 # Only stop processes launched and retained by this isolated QA helper.
 for proc in [observer,host]:
  if proc is not None and proc.poll() is None:proc.terminate();proc.wait(timeout=20)
