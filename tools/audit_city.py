"""Validate generated city against the actual Forge/Minecraft 1.20.1 registry.

Connectivity is a coarse voxel check, supplemented by native canSurvive checks.
Disconnected groups are reported, never silently deleted to make the check pass.
"""
import argparse, collections, json
from pathlib import Path
import numpy as np
from scipy import ndimage

REGISTRY=Path(__file__).with_name('city-block-registry-1.20.1.json')

def registry_errors(states):
    registry=json.loads(REGISTRY.read_text(encoding='utf8'));errors=[]
    for idx,(name,props) in enumerate(states):
        key='minecraft:'+name
        if key not in registry:
            errors.append({'state':idx,'name':name,'error':'unknown block ID'});continue
        valid=registry[key]['properties']
        for k,v in props:
            if k not in valid or v not in valid[k]:errors.append({'state':idx,'name':name,'property':k,'value':v,'error':'invalid property/value'})
    return errors

def assert_registry_valid(states):
    errors=registry_errors(states)
    if errors:raise ValueError('CITY_REGISTRY_INVALID '+json.dumps(errors))

def assert_city_valid(b):
    report,requests=inspect(b)
    b.city_audit_report=report;b.city_native_requests=requests
    if any(report[k] for k in ('registryErrors','unanchoredComponents','missingAttachmentSupports')):
        raise ValueError('CITY_STRUCTURE_INVALID '+json.dumps(report))

def inspect(b):
    registry=json.loads(REGISTRY.read_text(encoding='utf8'))
    errors=registry_errors(b.states)
    valid=np.array(['minecraft:'+name in registry and name not in ('air','water','lava') for name,_ in b.states])
    start=0; low_y=b.YMIN
    occupied=valid[b.grid[start:]]
    labels,count=ndimage.label(occupied)
    sizes=np.bincount(labels.ravel());ground=set(np.unique(labels[0]))
    objects=ndimage.find_objects(labels)
    orphan=[]
    for label in range(1,count+1):
        if label in ground:continue
        sy,sz,sx=objects[label-1]
        point=np.argwhere(labels[sy,sz,sx]==label)[0]
        y,z,x=(int(point[0]+sy.start+low_y),int(point[1]+sz.start+b.LO),int(point[2]+sx.start+b.LO))
        idx=int(b.grid[y-b.YMIN,z-b.LO,x-b.LO])
        orphan.append({'blocks':int(sizes[label]),'sample':[x,y,z],'sampleType':b.states[idx][0],
            'bounds':[sx.start+b.LO,sy.start+low_y,sz.start+b.LO,sx.stop-1+b.LO,sy.stop-1+low_y,sz.stop-1+b.LO]})
    attached=[];requests=[]
    directions={'north':(0,0,-1),'south':(0,0,1),'east':(1,0,0),'west':(-1,0,0)}
    classes={'WallSignBlock','LadderBlock','CarpetBlock','FlowerPotBlock','LanternBlock','RailBlock','WallBlock','EndRodBlock'}
    for idx,(name,props) in enumerate(b.states):
        entry=registry.get('minecraft:'+name,{})
        cls=entry.get('class');props=dict(props)
        if cls not in classes:continue
        for y,z,x in np.argwhere(b.grid[start:]==idx):
            y,z,x=int(y+low_y),int(z+b.LO),int(x+b.LO)
            requests.append({'x':x,'y':y,'z':z,'name':'minecraft:'+name,'kind':cls})
            support=None
            if cls in ('WallSignBlock','LadderBlock'):
                dx,dy,dz=directions[props['facing']];support=(x-dx,y-dy,z-dz)
            elif cls in ('CarpetBlock','FlowerPotBlock','RailBlock'):support=(x,y-1,z)
            elif cls=='LanternBlock':support=(x,y+1 if props.get('hanging')=='true' else y-1,z)
            if support:
                xx,yy,zz=support
                if b.LO<=xx<=b.HI and b.LO<=zz<=b.HI and b.YMIN<=yy<=b.YMAX:
                    s=int(b.grid[yy-b.YMIN,zz-b.LO,xx-b.LO])
                    if not valid[s]:attached.append({'position':[x,y,z],'name':name,'support':list(support)})
    report={'registryErrors':errors,'unanchoredComponents':orphan,'missingAttachmentSupports':attached,
            'nativeRequests':len(requests),'statesChecked':len(b.states)}
    # Sample every entrance, main ground-floor route, stair flight and roof exit.
    walk=0
    for index,rec in enumerate(b.buildings):
        if 'front' not in rec:continue
        x1,z1,x2,z2=rec['bounds'];front=rec['front']
        width=(x2-x1+1) if front in ('north','south') else (z2-z1+1)
        depth=(z2-z1+1) if front in ('north','south') else (x2-x1+1)
        mid=width//2-1
        def point(u,y,v,stage):
            nonlocal walk
            if front=='south':x,z=x1+u,z1+v
            elif front=='north':x,z=x2-u,z2-v
            elif front=='east':x,z=x1+v,z2-u
            else:x,z=x2-v,z1+u
            requests.append({'kind':'walk','x':x+.5,'y':y,'z':z+.5,'building':index,'stage':stage});walk+=1
        point(mid,.5,depth,'entry-step');point(mid,1,depth-1,'entrance')
        for v in range(depth-2,6,-1):point(mid,1.0625,v,'lobby')
        for u in range(mid,1,-1):point(u,1,6,'side-corridor')
        for v in range(5,2,-1):point(2,1,v,'stair-approach')
        for floor in range(rec['floors']):
            y=floor*4
            for u,v,dy in ((3,3,1),(4,3,2),(5,3,2),(5,4,3),(5,5,3),(4,5,4),(3,5,4),(3,4,5)):
                point(u,y+dy,v,'stairs')
        h=rec['floors']*4
        for u in range(3,8):point(u,h+1,3,'roof-exit')
    report['walkClearanceRequests']=walk;report['nativeRequests']=len(requests)
    # Public routes also need checks; building-local routes miss bridge gates and platforms.
    for x in range(125,130):requests.append({'kind':'walk','x':x+.5,'y':.5,'z':.5,'stage':'station-approach'})
    for x in range(130,141):requests.append({'kind':'walk','x':x+.5,'y':1,'z':.5,'stage':'station-lobby'})
    for z in range(-20,1):requests.append({'kind':'walk','x':140.5,'y':1,'z':z+.5,'stage':'station-stair-approach'})
    for x in range(141,144):requests.append({'kind':'walk','x':x+.5,'y':1,'z':-19.5,'stage':'station-stair-approach'})
    for i in range(13):requests.append({'kind':'walk','x':143.5,'y':i+2,'z':-18.5+i,'stage':'station-flight'})
    for x in range(143,152):requests.append({'kind':'walk','x':x+.5,'y':14,'z':-4.5,'stage':'station-platform'})
    for c,width in [(-184,10),(-120,10),(-60,8),(0,22),(60,8),(120,10),(184,10)]:
        lo=c-width//2;hi=c+(width-1)//2
        for z in range(84,105):
            for x in (lo-2,hi+2):requests.append({'kind':'walk','x':x+.5,'y':.5,'z':z+.5,'stage':'canal-footway'})
    if hasattr(b,'extension_mask'):
        from build_subway import native_requests
        requests.extend(native_requests())
    report['walkClearanceRequests']=sum(p['kind']=='walk' for p in requests);report['nativeRequests']=len(requests)
    return report,requests

def main():
    p=argparse.ArgumentParser();p.add_argument('--output',type=Path,required=True);p.add_argument('--allow-errors',action='store_true');a=p.parse_args()
    import build_urban_city as c
    c.b._audit_debug_mode=True  # read-only auditor must be able to report a failing blueprint
    c.blueprint();report,requests=inspect(c.b);a.output.mkdir(parents=True,exist_ok=True)
    (a.output/'audit.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
    (a.output/'native-requests.json').write_text(json.dumps(requests,separators=(',',':')),encoding='utf8')
    (a.output/'palette.json').write_text(json.dumps(c.b.states),encoding='utf8')
    print(json.dumps({k:len(v) if isinstance(v,list) else v for k,v in report.items()}))
    if not a.allow_errors:assert not any(report[k] for k in ('registryErrors','unanchoredComponents','missingAttachmentSupports')),'Inspect audit.json'

if __name__=='__main__':main()
