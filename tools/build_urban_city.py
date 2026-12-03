"""City revision 3: a continuous Tokyo-inspired urban fabric, built at street scale.

Architecture is authored in local facade coordinates; every entrance faces a
street. The offline editor owns backup, chunk validation and save locking.
"""
import math, random
import numpy as np
from PIL import Image, ImageDraw
import build_shinjuku_scene as b

b.SIZE,b.LO,b.HI=384,-192,191
b.YMIN,b.YMAX=-64,127
b.grid=np.zeros((192,384,384),dtype=np.uint16)
B,P=b.box,b.block
ST=dict(half='bottom',shape='straight',waterlogged='false')
SL=dict(type='bottom',waterlogged='false')
BAR=dict(north='false',south='false',east='false',west='false',waterlogged='false')
RNG=random.Random(310114)
ROADS=[(-184,10),(-120,10),(-60,8),(0,22),(60,8),(120,10),(184,10)]
SHOPS=['喫茶 青','新宿薬局','らーめん 一番','さくら書店','呪具商会','日向食堂','珈琲とパン','青葉不動産','理容室','花の店','東都銀行','コンビニ']
COLORS=['white_terracotta','light_gray_concrete','smooth_sandstone','white_concrete','bricks','gray_concrete']
GLYPHS={
 'A':['010','101','111','101','101'],'B':['110','101','110','101','110'],
 'C':['111','100','100','100','111'],'D':['110','101','101','101','110'],
 'E':['111','100','110','100','111'],'F':['111','100','110','100','100'],
 'G':['111','100','101','101','111'],'H':['101','101','111','101','101'],
 'I':['111','010','010','010','111'],'J':['001','001','001','101','111'],
 'K':['101','101','110','101','101'],'L':['100','100','100','100','111'],
 'M':['101','111','111','101','101'],'N':['101','111','111','111','101'],
 'O':['111','101','101','101','111'],'P':['111','101','111','100','100'],
 'R':['110','101','110','101','101'],'S':['111','100','111','001','111'],
 'T':['111','010','010','010','010'],'U':['101','101','101','101','111'],
 'V':['101','101','101','101','010'],'Y':['101','101','010','010','010'],
 '0':['111','101','101','101','111'],'2':['111','001','111','100','111'],
 '4':['101','101','111','001','001'],'7':['111','001','010','010','010']}

class Facade:
    """Local +Z is street-facing; rotate both geometry and directional states."""
    def __init__(self,x1,z1,x2,z2,front):
        self.x1,self.z1,self.x2,self.z2,self.front=x1,z1,x2,z2,front
        self.w=(x2-x1+1) if front in ('north','south') else (z2-z1+1)
        self.d=(z2-z1+1) if front in ('north','south') else (x2-x1+1)
    def pos(self,u,v):
        if self.front=='south': return self.x1+u,self.z1+v
        if self.front=='north': return self.x2-u,self.z2-v
        if self.front=='east': return self.x1+v,self.z2-u
        return self.x2-v,self.z1+u
    def face(self,face):
        dirs=['south','west','north','east']
        return dirs[(dirs.index(face)+dirs.index(self.front))%4]
    def box(self,u,y,v,u2,y2,v2,name,**props):
        x,z=self.pos(u,v); xx,zz=self.pos(u2,v2)
        if props.get('facing') in ('north','south','east','west'): props['facing']=self.face(props['facing'])
        if props.get('axis') in ('x','z') and self.front in ('east','west'): props['axis']='z' if props['axis']=='x' else 'x'
        # Pane/bar directional connections rotate with the facade.
        con={k:props.pop(k) for k in ('north','south','east','west') if k in props}
        props.update({self.face(k):value for k,value in con.items()})
        B(min(x,xx),y,min(z,zz),max(x,xx),y2,max(z,zz),name,**props)
    def p(self,u,y,v,name,**props): self.box(u,y,v,u,y,v,name,**props)
    def sign(self,u,y,v,lines):
        x,z=self.pos(u,v); b.sign(x,y,z,lines,facing=self.front)

def letters(f,text,u,y,v,color='sea_lantern',vertical=False):
    """Real block lettering, readable from the street instead of blank billboards."""
    for i,char in enumerate(text):
        for row,pattern in enumerate(GLYPHS.get(char,GLYPHS['O'])):
            for col,value in enumerate(pattern):
                if value=='1': f.p(u+col+(0 if vertical else i*4),y-row-(i*6 if vertical else 0),v,color)

def stair_core(f,floors):
    # Four quarter-turns per floor with landings and 3+ blocks of headroom.
    for floor in range(floors+1):
        y=floor*4
        f.box(3,y,3,5,y,5,'air')
    f.box(4,0,4,4,floors*4+1,4,'light_gray_concrete')
    for floor in range(floors):
        y=floor*4
        for u,v,dy in ((3,3,0),(5,3,1),(5,5,2),(3,5,3),(3,3,4)):
            f.p(u,y+dy,v,'polished_andesite')
        for u,v,dy,face in ((4,3,1,'east'),(5,4,2,'south'),(4,5,3,'west'),(3,4,4,'north')):
            f.p(u,y+dy,v,'stone_brick_stairs',facing=face,**ST)

def building(x1,z1,x2,z2,floors,style,front,index):
    f=Facade(x1,z1,x2,z2,front); w,d,h=f.w,f.d,floors*4
    if w<10 or d<11: return
    body=COLORS[style%len(COLORS)]
    glass='light_blue_stained_glass' if style in (0,3,6) else 'gray_stained_glass'
    b.buildings.append(dict(bounds=[x1,z1,x2,z2],floors=floors,height=h+6,name=SHOPS[index%len(SHOPS)],type=['office','apartment','mixed-retail','hotel','brick-commercial','office'][style%6],front=front))
    f.box(0,0,0,w-1,h,d-1,body)
    f.box(1,1,1,w-2,h-1,d-2,'air')
    for floor in range(floors):
        y=floor*4
        f.box(0,y,0,w-1,y,d-1,'smooth_stone' if floor else 'polished_andesite')
        # Thin columns with recessed windows, rather than bright full-height strips.
        for u in range(2,w-2,3):
            for v in (0,d-1): f.box(u,y+1,v,min(u+1,w-2),y+2,v,glass)
        for v in range(2,d-2,3):
            for u in (0,w-1): f.box(u,y+1,v,u,y+2,min(v+1,d-2),glass)
        if style%3==0:
            # Curtain-wall strips, restrained pale mullions.
            f.box(1,y+1,d-1,w-2,y+3,d-1,'light_blue_stained_glass')
            for u in range(1,w-1,4): f.box(u,y+1,d-1,u,y+3,d-1,'white_concrete')
        # Cornice projects just half a block above shop and every third floor.
        if floor%3==0 and floor:
            f.box(0,y,d,w-1,y,d,'smooth_stone_slab',**SL)
        # Apartment balconies / recessed doorways at a human scale.
        if style%6==1 and floor:
            for u in range(2,w-4,6):
                f.box(u,y+1,d-1,u+1,y+2,d-1,'glass')
                f.box(u,y,d,u+3,y,d,'smooth_stone_slab',type='top',waterlogged='false')
                f.box(u,y+1,d,u+3,y+1,d,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
        # Ceiling lights and room layouts are aligned to the floor grid.
        for u in range(7,w-2,7):
            for v in range(8,d-2,7):
                f.p(u,y+3,v,'end_rod',facing='down')
                if floor:
                    f.box(u-1,y+1,v,u+1,y+1,v,'birch_slab',type='top',waterlogged='false')
                    f.p(u,y+2,v,'black_stained_glass_pane',**BAR)
                    f.p(u,y+1,v+2,'dark_oak_stairs',facing='north',**ST)
        if floor and w>=17 and d>=18:
            f.box(7,y+1,d//2,w-2,y+2,d//2,'glass_pane',**BAR)
            f.box(w//2,y+1,d//2,w//2+1,y+2,d//2,'air')
        # Side-service equipment: pipes, small AC condensers and brackets.
        if floor%2==1:
            f.p(w,y+1,3,'quartz_block')
            f.p(w,y+2,3,'iron_trapdoor',facing='west',half='bottom',open='false',powered='false',waterlogged='false')
            f.p(w,y+1,4,'iron_trapdoor',facing='south',half='bottom',open='true',powered='false',waterlogged='false')
    stair_core(f,floors)
    # Top-level maintenance room gives the stairs a real roof exit.
    f.box(2,h+1,2,6,h+3,6,'white_concrete')
    f.box(3,h+1,3,5,h+2,5,'air')
    f.box(3,h+1,6,4,h+2,6,'air')
    # Roof exit uses a level walkway across the low first flight, with 2m headroom.
    f.box(4,h,3,5,h,3,'smooth_stone')
    f.box(6,h+1,3,6,h+2,4,'air')
    f.box(2,h+4,2,6,h+4,6,'smooth_stone_slab',**SL)
    # Shallow parapets, ducts, fan grilles, vents and antenna rather than a flat lid.
    for v in (0,d-1): f.box(0,h+1,v,w-1,h+1,v,'smooth_stone_slab',**SL)
    for u in (0,w-1): f.box(u,h+1,0,u,h+1,d-1,'smooth_stone_slab',**SL)
    for u in range(8,w-2,5):
        f.box(u,h+1,3,u+2,h+1,5,'light_gray_concrete')
        f.box(u,h+2,3,u+2,h+2,5,'iron_trapdoor',facing='south',half='bottom',open='false',powered='false',waterlogged='false')
        f.box(u+1,h+1,6,u+1,h+1,8,'quartz_slab',**SL)
    f.box(w-3,h+1,2,w-3,h+5,2,'iron_bars',**BAR)
    f.box(w-5,h+4,2,w-1,h+4,2,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
    # Ground floor retail wraps the street corner; keep its entrance unobstructed.
    f.box(1,1,d-1,w-2,2,d-1,'glass')
    f.box(w//2-1,1,d-1,w//2,3,d-1,'air')
    accent=['blue_concrete','green_concrete','red_concrete','black_concrete','brown_concrete','cyan_concrete'][index%6]
    f.box(0,3,d,w-1,3,d,accent)
    f.sign(w//2,3,d+1,[SHOPS[index%len(SHOPS)],'営業中','1F / ENTRANCE',''])
    f.box(1,0,d,w-2,0,d,'stone_slab',**SL)
    # Counter, refrigerator shelves, display window and small reception.
    f.box(w-5,1,d-5,w-2,1,d-4,'smooth_quartz')
    f.p(w-3,2,d-4,'potted_bamboo')
    for v in range(8,d-4,4):
        f.p(w-2,1,v,'bookshelf'); f.p(w-2,2,v,'bookshelf')
    f.p(7,1,d-3,'oak_stairs',facing='east',**ST)
    # The ground floor is a furnished lobby / shop, with a clear central circulation.
    if w>=17 and d>=18:
        f.box(1,1,d//2,w-2,2,d//2,'glass_pane',**BAR)
        f.box(w//2-1,1,d//2,w//2+1,2,d//2,'air')
    for u in range(3,w-3,5):
        if abs(u-w//2)<=3: continue
        for v in (d-7,d-11) if d>=22 else (d-7,):
            if v<7: continue
            if u<=5 and v-2<=6: continue  # keep all furniture out of the spiral stairwell
            f.box(u,1,v,min(u+1,w-3),1,v,'spruce_slab',type='top',waterlogged='false')
            f.p(u,2,v,'potted_bamboo' if (u+v)%3==0 else 'flower_pot')
            f.p(u,1,v+2,'spruce_stairs',facing='north',**ST)
            f.p(u,1,v-2,'spruce_stairs',facing='south',**ST)
    # Back-office counters and storage give deep retail parcels a reason to exist.
    for u in range(8,w-3,4):
        f.box(u,1,3,min(u+1,w-2),1,3,'smooth_quartz')
        f.p(u,2,3,'black_stained_glass_pane',**BAR)
    f.box(w//2-1,1,7,w//2+1,2,d-2,'air')
    f.box(w//2-1,1,7,w//2+1,1,d-2,'gray_carpet')
    f.box(2,1,6,w//2+1,2,6,'air')
    f.box(2,1,3,2,2,6,'air')
    # Ground-floor blade sign and vending machine, scaled to 1 x 2 blocks.
    f.p(0,2,d+1,'red_concrete'); f.p(0,3,d+1,'sea_lantern')
    f.p(w-2,0,d+1,'smooth_stone')
    f.p(w-2,1,d+1,'white_concrete'); f.p(w-2,2,d+1,'blue_stained_glass')
    f.sign(w-2,2,d+2,['飲料','¥120','',''])
    if floors>=4 and w>=18 and index%5==1 and style%6!=1:
        # A few multi-storey retail signs form commercial landmarks along the street.
        word=['CAFE','OPEN','BANK'][index%3]
        u=(w-15)//2
        f.box(u-1,4,d,u+15,10,d,'black_concrete' if index%2 else 'red_concrete')
        letters(f,word,u,9,d+1)
    # Selective readable signage; avoid rainbow bands and repeated giant billboards.
    if floors>=10 and w>=15:
        word=['AOI','HOTEL','CAFE','BANK'][index%4]
        if len(word)*4-1>w-2: word='AOI'
        u=(w-(len(word)*4-1))//2
        f.box(u-1,h-8,d,u+len(word)*4-1,h-2,d,accent)
        letters(f,word,u,h-3,d+1)
    elif floors>=8 and index%3==0:
        top=min(h-2,35)
        f.box(w-5,top-23,d,w-1,top+1,d,accent)
        letters(f,'CAFE',w-4,top,d+1,vertical=True)
    # Fire escape on selected sidewalls: small landings connected by ladders.
    if index%4==0:
        for y in range(4,h,4):
            f.box(-2,y,4,-1,y,8,'iron_trapdoor',facing='east',half='top',open='false',powered='false',waterlogged='false')
            f.box(-2,y+1,4,-2,y+1,8,'iron_bars',north='true',south='true',east='false',west='false',waterlogged='false')
        for y in range(1,h): f.p(-1,y,6,'ladder',facing='west',waterlogged='false')
    if floors>=18 and w>=25 and d>=25:
        # Landmark towers rise from a wider retail podium, with a usable roof terrace.
        f.box(-2,17,-1,1,h+7,d+2,'air')
        f.box(w-2,17,-1,w+1,h+7,d+2,'air')
        f.box(2,17,-1,w-3,h+7,1,'air')
        f.box(2,17,d-2,w-3,h+7,d+2,'air')
        for floor in range(4,floors):
            y=floor*4
            for v in (2,d-3):
                f.box(2,y+1,v,w-3,y+3,v,'gray_stained_glass' if style==5 else 'light_blue_stained_glass')
                trim='polished_blackstone_bricks' if style==5 else 'smooth_sandstone' if style==2 else 'white_concrete'
                for u in range(2,w-2,4):f.box(u,y+1,v,u,y+3,v,trim)
                f.box(2,y,v,w-3,y,v,trim)
            for u in (2,w-3):
                f.box(u,y+1,2,u,y+3,d-3,'gray_stained_glass' if style==5 else 'light_blue_stained_glass')
                for v in range(2,d-2,4):f.box(u,y+1,v,u,y+3,v,trim)
                f.box(u,y,2,u,y,d-3,trim)
            if style==2 and floor%3==0:
                f.box(2,y,d-2,w-3,y,d-2,'sandstone_slab',type='top',waterlogged='false')
                f.box(2,y+1,d-2,w-3,y+1,d-2,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
        for v in (2,d-3):f.box(2,h+1,v,w-3,h+1,v,'smooth_stone_slab',**SL)
        for u in (2,w-3):f.box(u,h+1,2,u,h+1,d-3,'smooth_stone_slab',**SL)
        f.box(0,17,d-1,w-1,17,d-1,'gray_stained_glass_pane',north='false',south='false',east='true',west='true',waterlogged='false')
        for u in (0,w-1):
            f.box(u,17,0,u,17,d-2,'gray_stained_glass_pane',north='true',south='true',east='false',west='false',waterlogged='false')
        word=['AOI','HOTEL','BANK','CAFE'][index%4]
        u=(w-(len(word)*4-1))//2
        f.box(u-1,h-8,d-3,u+len(word)*4-1,h-2,d-3,'gray_concrete')
        letters(f,word,u,h-3,d-2)

def bounds(c,width): return c-width//2,c+(width-1)//2

def road_network():
    B(b.LO,-1,b.LO,b.HI,-1,b.HI,'gray_concrete')
    # Four-and six-block footways on primary roads, three on small local streets.
    for c,width in ROADS:
        lo,hi=bounds(c,width); foot=6 if c==0 else 3
        B(lo-foot,0,b.LO,hi+foot,0,b.HI,'smooth_stone_slab',**SL)
        B(b.LO,0,lo-foot,b.HI,0,hi+foot,'smooth_stone_slab',**SL)
    for c,width in ROADS:
        lo,hi=bounds(c,width)
        B(lo,0,b.LO,hi,1,b.HI,'air'); B(lo,-1,b.LO,hi,-1,b.HI,'black_concrete')
        B(b.LO,0,lo,b.HI,1,hi,'air'); B(b.LO,-1,lo,b.HI,-1,hi,'black_concrete')
    # Lane marks stop at junctions, with narrow gutters along the carriageway.
    for c,width in ROADS:
        lo,hi=bounds(c,width)
        for k in range(b.LO+4,b.HI-4):
            crossing=any(abs(k-d)<w//2+9 for d,w in ROADS)
            if not crossing and k%8<4:
                P(c,-1,k,'yellow_concrete' if width>=10 else 'white_concrete')
                P(k,-1,c,'yellow_concrete' if width>=10 else 'white_concrete')
            if k%8==0 and not crossing:
                for x,z in ((lo-1,k),(hi+1,k),(k,lo-1),(k,hi+1)):
                    P(x,0,z,'iron_trapdoor',facing='north',half='bottom',open='false',powered='false',waterlogged='false')
        # Keep asphalt continuous; the former blackstone "manhole" tiles were removed.
    for cx,wx in ROADS:
        for cz,wz in ROADS:
            xl,xh=bounds(cx,wx); zl,zh=bounds(cz,wz)
            for z in range(zl+1,zh,2):
                for x in (xl-4,xh+2):
                    if b.LO<=x and x+2<=b.HI: B(x,-1,z,x+2,-1,z,'white_concrete')
            for x in range(xl+1,xh,2):
                for z in (zl-4,zh+2):
                    if b.LO<=z and z+2<=b.HI: B(x,-1,z,x,-1,z+2,'white_concrete')
            # Sandstone strips suggest tactile paving, aligned with crossings.
            for x,z in ((xl-2,zl-2),(xh+2,zl-2),(xl-2,zh+2),(xh+2,zh+2)):
                B(x-1,0,z-1,x+1,0,z+1,'cut_sandstone_slab',**SL)
            if wx>=10 and wz>=10:
                for x,z,flip in ((xl-2,zl-2,1),(xh+2,zh+2,-1)):
                    P(x,0,z,'andesite')
                    B(x,1,z,x,5,z,'andesite_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
                    B(min(x,x+flip*4),6,z,max(x,x+flip*4),6,z,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
                    for j,col in enumerate(('red_stained_glass','yellow_stained_glass','lime_stained_glass')):
                        P(x+flip*(j+1),5,z,col)

def street_lamp(x,z):
    P(x,0,z,'polished_andesite')
    B(x,1,z,x,5,z,'iron_bars',**BAR)
    B(x,6,z,x+1,6,z,'smooth_stone_slab',**SL)
    P(x+1,5,z,'end_rod',facing='down')

def urban_tree(x,z,cherry=False):
    B(x-1,0,z-1,x+1,0,z+1,'smooth_stone_slab',**SL)
    P(x,0,z,'rooted_dirt');B(x,1,z,x,4,z,'oak_log',axis='y')
    for dy in range(3,8):
        for dx in range(-3,4):
            for dz in range(-3,4):
                if (dx/2.7)**2+(dz/2.7)**2+((dy-5)/2.2)**2<=1:
                    P(x+dx,dy,z+dz,'cherry_leaves' if cherry else 'oak_leaves',persistent='true',distance='1',waterlogged='false')

def car(x,z,color='white_concrete',bus=False):
    length=10 if bus else 5
    B(x-1,0,z,x+1,0,z+length,color)
    B(x-1,1,z,x+1,1,z+length,color)
    B(x-1,2 if bus else 1,z+1,x+1,2 if bus else 1,z+length-1,'black_stained_glass')
    B(x-1,3 if bus else 2,z+1,x+1,3 if bus else 2,z+length-1,'smooth_quartz_slab' if bus else 'smooth_stone_slab',**SL)
    for zz in (z+1,z+length-1):
        for xx in (x-1,x+1): P(xx,0,zz,'black_wool')
    for xx in (x-1,x+1): P(xx,1,z,'sea_lantern');P(xx,1,z+length,'red_stained_glass')

def city_furniture():
    for c,width in ROADS:
        for k in (-165,-145,-105,-85,-45,-25,25,45,85,105,145,165):
            # Do not place street props on the river or station platforms.
            if 80<=k<=108: continue
            off=width//2+(4 if c==0 else 2)
            street_lamp(c-off,k)
            if abs(c)<121: street_lamp(k,c+off)
    for z in (-145,-85,-30,30,145):
        urban_tree(-15,z); urban_tree(14,z)
    for x in (-145,-85,-30,30,85,145):
        if x<130: urban_tree(x,-15);urban_tree(x,14)
    # Utility poles and thin overhead lines are restricted to narrow service streets.
    for z in (-60,60):
        for x in range(-170,171,30):
            B(x,1,z-7,x,8,z-7,'stripped_spruce_log',axis='y')
            B(x-2,8,z-7,x+2,8,z-7,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
            if x+30<=170:
                B(x,8,z-7,x+30,8,z-7,'black_stained_glass_pane',north='false',south='false',east='true',west='true',waterlogged='false')
    for x,z,col,bus in [(-5,-42,'white_concrete',False),(5,28,'green_concrete',False),(-5,137,'white_concrete',True),(-123,-39,'white_concrete',False),(123,138,'light_gray_concrete',False)]:
        car(x,z,col,bus)
    # Bus stop on the central avenue: slender supports, glass shelter and seating.
    B(-17,4,35,-13,4,47,'smooth_stone_slab',**SL)
    for z in (35,47): B(-17,1,z,-17,3,z,'iron_bars',**BAR)
    B(-17,1,36,-17,3,46,'glass_pane',north='true',south='true',east='false',west='false',waterlogged='false')
    B(-16,1,38,-16,1,44,'spruce_slab',**SL)
    for z in (38,41,44):P(-16,0,z,'iron_bars',**BAR)
    B(-13,1,34,-13,3,34,'white_concrete');b.sign(-12,3,34,['新宿中央','バス停','BUS STOP',''],facing='east')

def pocket_shrine():
    # A small shrine set into an urban block, instead of a separate oversized village.
    B(-111,0,-111,-69,0,-69,'gravel')
    for x in (-112,-68): B(x,1,-112,x,1,-68,'stone_bricks')
    B(-112,1,-112,-68,1,-112,'stone_bricks')
    B(-92,0,-91,-88,0,-69,'polished_andesite')
    for x in (-95,-85):
        B(x,1,-73,x,5,-73,'red_concrete')
        P(x,0,-73,'polished_blackstone')
    B(-97,5,-73,-83,5,-73,'red_concrete')
    B(-98,6,-73,-82,6,-73,'polished_blackstone_slab',**SL)
    B(-94,4,-73,-86,4,-73,'red_concrete')
    # Sanctuary footprint 15 x 15, layered low eaves and a visible timber veranda.
    B(-98,0,-109,-82,1,-93,'stone_bricks')
    B(-98,2,-109,-82,2,-93,'dark_oak_planks')
    B(-96,3,-107,-84,7,-96,'white_concrete')
    B(-95,3,-106,-85,6,-97,'air')
    for x in (-96,-90,-84):
        for z in (-107,-96): B(x,3,z,x,7,z,'stripped_dark_oak_log',axis='y')
    B(-92,3,-96,-88,6,-96,'air')
    for i in range(5):
        B(-100+i,7+i,-111+i,-80-i,7+i,-92-i,'deepslate_tile_slab',**SL)
    B(-93,3,-106,-87,3,-103,'dark_oak_planks')
    P(-90,4,-104,'gold_block')
    B(-92,1,-92,-88,1,-92,'stone_brick_stairs',facing='north',**ST)
    B(-92,0,-91,-88,0,-91,'stone_brick_stairs',facing='north',**ST)
    for x in (-103,-77):
        urban_tree(x,-103,cherry=True)
        P(x,1,-82,'stone_brick_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
        P(x,2,-82,'lantern',hanging='false',waterlogged='false')
    B(-92,7,-96,-88,7,-96,'dark_oak_log',axis='x')
    b.sign(-90,7,-95,['八握神社','参拝','',''],facing='south')
    b.buildings.append(dict(bounds=[-98,-109,-82,-93],floors=1,height=12,name='八握神社',type='urban-shrine'))

def park():
    B(70,0,130,112,0,173,'grass_block',snowy='false')
    B(70,0,147,112,0,151,'stone_brick_slab',**SL)
    B(89,0,130,93,0,173,'stone_brick_slab',**SL)
    for x,z in ((76,136),(104,137),(77,164),(104,164)):
        urban_tree(x,z,cherry=True)
    for x in (75,101):
        B(x,1,154,x+2,1,154,'spruce_stairs',facing='north',**ST)
        for xx in (x,x+2):P(xx,1,153,'iron_trapdoor',facing='west',half='bottom',open='true',powered='false',waterlogged='false')
    for x,z in ((74,145),(108,158)):
        P(x,1,z,'cauldron')
    # Small plaza fountain with a shallow basin; no disconnected monumental set piece.
    B(87,0,145,95,0,153,'polished_andesite')
    B(88,-1,146,94,-1,152,'water',level='0')
    B(88,0,146,94,0,152,'air')
    P(91,-1,149,'stone_bricks')
    P(91,0,149,'stone_brick_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
    P(91,1,149,'lantern',hanging='false',waterlogged='false')

def canal():
    # Canal uses one existing city-block band, with street bridges aligned to roads.
    B(b.LO,-5,87,b.HI,1,101,'air')
    B(b.LO,-6,88,b.HI,-6,100,'gravel')
    B(b.LO,-5,89,b.HI,-2,99,'water',level='0')
    for z in (87,101):
        B(b.LO,-5,z,b.HI,-1,z,'stone_bricks')
        B(b.LO,0,z,b.HI,0,z,'polished_andesite')
        B(b.LO,1,z,b.HI,1,z,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
    for z in (84,104):
        B(b.LO,0,z-1,b.HI,0,z+1,'smooth_stone_slab',**SL)
    for c,width in ROADS:
        lo,hi=bounds(c,width)
        B(lo-3,-1,85,hi+3,-1,103,'stone_bricks')
        B(lo,-1,85,hi,-1,103,'black_concrete')
        B(lo-3,0,85,lo-1,0,103,'smooth_stone_slab',**SL)
        B(hi+1,0,85,hi+3,0,103,'smooth_stone_slab',**SL)
        B(lo,0,85,hi,2,103,'air')
        B(lo-2,1,85,hi+2,2,103,'air')  # open the canal railings across both footways
        for x in (lo-3,hi+3):
            B(x,1,86,x,1,102,'iron_bars',north='true',south='true',east='false',west='false',waterlogged='false')
        for z in range(86,103,7): P(c,-1,z,'white_concrete')

def station():
    # Slim elevated railway continues through city blocks and over the canal.
    B(153,12,-181,169,12,181,'polished_andesite')
    for z in range(-175,176,20):
        for x in (153,167):
            B(x,1,z,x+1,11,z+1,'polished_andesite')
        B(153,10,z,168,10,z+1,'stone_bricks')
    for x in (157,165):
        B(x-1,13,-181,x+1,13,181,'gray_concrete')
        B(x,14,-181,x,14,181,'rail',shape='north_south',waterlogged='false')
    # Both platform sides and a modest canopy rather than one enormous green shed.
    for x1,x2 in ((147,153),(169,175)):
        B(x1,13,-42,x2,13,34,'smooth_stone')
        B(x2 if x1==147 else x1,14,-42,x2 if x1==147 else x1,14,34,'yellow_concrete')
        for z in range(-40,35,12):
            B((x1+x2)//2,14,z,(x1+x2)//2,18,z,'iron_bars',**BAR)
            P((x1+x2)//2,18,z+1,'sea_lantern')
            B((x1+x2)//2,19,z,(x1+x2)//2,19,z+1,'smooth_stone_slab',**SL)
    for x in range(145,178):
        y=20+max(0,2-abs(x-161)//7)
        B(x,y,-46,x,y,38,'smooth_stone_slab',**SL)
    for z in (-42,-18,6,30):
        B(147,19,z,175,19,z,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
    # Entrance hall faces the urban street, with ticket gates and a real stairway.
    B(130,0,-24,146,0,23,'polished_andesite')
    B(125,0,-7,129,0,4,'smooth_stone_slab',**SL)
    for z in (-24,23): B(130,1,z,146,7,z,'white_concrete')
    B(130,1,-23,130,6,22,'glass')
    B(130,1,-6,130,3,2,'air')
    B(130,7,-24,146,7,23,'white_concrete')
    B(142,7,-20,145,7,-3,'air')
    for z in range(-17,19,7):
        P(138,1,z,'iron_block');P(139,1,z,'green_concrete')
    # Stair flights climb parallel to the track; broad intermediate landing.
    for i in range(13):
        B(142,0,-19+i,145,i,-19+i,'stone_bricks')
        B(142,i+1,-19+i,145,i+1,-19+i,'stone_brick_stairs',facing='south',**ST)
    B(142,13,-6,153,13,-3,'smooth_stone')
    B(130,5,-7,130,6,3,'green_concrete')
    b.sign(129,6,-2,['新宿東駅','SHINJUKU EAST','改札口',''],facing='west')
    facade=Facade(130,-24,146,23,'west')
    facade.box(9,4,facade.d-1,38,10,facade.d-1,'green_concrete')
    letters(facade,'STATION',10,9,facade.d)
    # Compact train: three-meter car width and transparent windows, not a block wall.
    for z1 in (-32,-10,12):
        B(164,15,z1,166,18,z1+18,'white_concrete')
        B(165,16,z1+1,165,17,z1+17,'air')
        for x in (164,166):
            B(x,16,z1,x,16,z1+18,'green_concrete')
            for z in range(z1+2,z1+17,3): P(x,17,z,'black_stained_glass')
            B(x,15,z1+8,x,17,z1+9,'air')
        B(164,19,z1,166,19,z1+18,'smooth_stone_slab',**SL)
    # Track barriers and overhead catenary give the line structure in long views.
    for x in (152,170): B(x,13,-181,x,13,181,'iron_bars',north='true',south='true',east='false',west='false',waterlogged='false')
    for z in range(-172,173,28):
        B(152,14,z,152,22,z,'iron_bars',**BAR)
        B(152,22,z,170,22,z,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
    B(165,21,-181,165,21,181,'black_stained_glass_pane',north='true',south='true',east='false',west='false',waterlogged='false')
    b.buildings.append(dict(bounds=[130,-24,177,38],floors=2,height=23,name='新宿東駅',type='urban-station'))

def parking(x1,z1,x2,z2):
    B(x1,-1,z1,x2,-1,z2,'gray_concrete')
    for x in range(x1+2,x2-2,5):
        B(x,-1,z1+2,x,-1,z1+10,'white_concrete')
        P(x+2,-1,z1+10,'smooth_stone')
    if x2-x1>=16: car(x1+5,z1+3,'white_concrete')
    B(x1,0,z1,x1,3,z1,'blue_concrete')
    f=Facade(x1,z1,x2,z2,'south')
    f.box(0,4,0,4,10,0,'blue_concrete');letters(f,'P',1,9,1)

def skybridge():
    # A shopping-floor connection joins the opposing retail podiums across the avenue.
    B(-19,12,-37,18,12,-32,'white_concrete')
    for z in (-37,-32):
        B(-18,13,z,17,14,z,'light_blue_stained_glass_pane',north='false',south='false',east='true',west='true',waterlogged='false')
    B(-19,16,-37,18,16,-32,'light_blue_stained_glass')
    for x in (-19,18):B(x,13,-36,x,15,-33,'air')
    for x in range(-16,17,8):P(x,15,-35,'end_rod',facing='down')

def blueprint():
    B(b.LO,-64,b.LO,b.HI,-64,b.HI,'bedrock')
    B(b.LO,-63,b.LO,b.HI,-5,b.HI,'stone')
    B(b.LO,-4,b.LO,b.HI,-2,b.HI,'dirt')
    road_network()
    serial=0
    for iz in range(6):
        for ix in range(6):
            xa,wa=ROADS[ix];xb,wb=ROADS[ix+1]
            za,wza=ROADS[iz];zb,wzb=ROADS[iz+1]
            x1=bounds(xa,wa)[1]+5;x2=bounds(xb,wb)[0]-5
            z1=bounds(za,wza)[1]+5;z2=bounds(zb,wzb)[0]-5
            if xa==0:x1+=3
            if xb==0:x2-=3
            if za==0:z1+=3
            if zb==0:z2-=3
            # Reserved sites share the same road grid and setbacks as their neighbors.
            if (ix,iz)==(1,1): pocket_shrine();continue
            if (ix,iz)==(4,5): park();continue
            if ix==5:
                # Ground-level retail keeps the station from becoming an isolated prop.
                if iz!=4:
                    retail_z1=max(z1,27) if iz==3 else z1
                    retail_z2=min(z2,-28) if iz==2 else z2
                    building(x1,retail_z1,min(143,x2),retail_z2,3+(iz%3),iz%6,'west',serial);serial+=1
                continue
            if iz==4:
                # Narrow shop strips on the canal frontage, scaled down to a few floors.
                for u in range(x1,x2-8,15):
                    building(u,70,min(u+12,x2),82,3+serial%3,serial%6,'north',serial);serial+=1
                continue
            if (ix,iz)==(0,5): parking(x1,z1,x2,z1+18);z1+=22
            if ix in (2,3) and iz in (2,3):
                floors={(2,2):22,(3,2):24,(2,3):19,(3,3):21}[ix,iz]
                style={(2,2):0,(3,2):5,(2,3):2,(3,3):3}[ix,iz]
                building(x1,z1,x2,z2,floors,style,'east' if ix==2 else 'west',serial);serial+=1
                continue
            mx=(x1+x2)//2+RNG.randint(-2,2); mz=(z1+z2)//2+RNG.randint(-2,2)
            variant=(ix+2*iz)%4
            if variant==0:
                parcels=[(x1,z1,mx-2,z2),(mx+2,z1,x2,z2)]
            elif variant==1:
                parcels=[(x1,z1,x2,mz-2),(x1,mz+2,mx-2,z2),(mx+2,mz+2,x2,z2)]
            elif variant==3:
                a=x1+(x2-x1)//3;c=x1+2*(x2-x1)//3
                parcels=[(x1,z1,a-1,z2),(a+2,z1,c-1,z2),(c+2,z1,x2,z2)]
            else:
                parcels=[(x1,z1,mx-2,mz-2),(mx+2,z1,x2,mz-2),(x1,mz+2,mx-2,z2),(mx+2,mz+2,x2,z2)]
            for k,(xx,zz,xx2,zz2) in enumerate(parcels):
                # Corner buildings orient toward the wider adjacent street.
                if ix in (2,3): front='east' if ix==2 else 'west'
                elif iz in (2,3):front='south' if iz==2 else 'north'
                else: front='north' if k<2 else 'south'
                distance=abs((xx+xx2)/2)+abs((zz+zz2)/2)
                floors=RNG.randint(5,9) if distance>160 else RNG.randint(9,16)
                style=(serial+ix*2+iz)%6
                if distance<100 and k==0: floors=RNG.choice([15,17,18]);style=0
                # Setback upper floors are achieved by different adjacent volumes and heights.
                building(xx,zz,xx2,zz2,floors,style,front,serial);serial+=1
    canal();station();city_furniture();skybridge()
    # Shop awnings and small street names tie alleys to their surrounding blocks.
    for c,w in ROADS[1:-1]:
        lo,hi=bounds(c,w)
        P(lo-2,0,-16,'polished_andesite');B(lo-2,1,-16,lo-2,4,-16,'iron_bars',**BAR)
        B(lo-2,4,-16,lo+2,4,-16,'blue_concrete')
        b.sign(lo,4,-15,['新宿通り','SHINJUKU DORI','',''],facing='south')
    from build_subway import add_subway
    add_subway(Facade)
    # Stop before any save mutation if a registry name or structural connection regresses.
    from audit_city import assert_city_valid
    if not getattr(b,'_audit_debug_mode',False):assert_city_valid(b)

def preview(path):
    h=np.where(b.grid!=0,np.arange(b.YMIN,b.YMAX+1)[:,None,None],-65).max(axis=0)
    image=Image.new('RGB',(1152,1215),'#1e2630');d=ImageDraw.Draw(image)
    colors={'black_concrete':'#25292d','gray_concrete':'#5b6065','water':'#4c8b9b','oak_leaves':'#62785a','cherry_leaves':'#cfa1b0','grass_block':'#7d986d','smooth_stone_slab':'#b6b8b4','white_concrete':'#d2d1c8','light_blue_stained_glass':'#7c9aa7','bricks':'#9a7467','white_terracotta':'#bfa99a','smooth_sandstone':'#c4b99d'}
    for z in range(b.SIZE):
        for x in range(b.SIZE):
            y=int(h[z,x]);name=b.states[int(b.grid[y-b.YMIN,z,x])][0]
            d.rectangle((3*x,3*z,3*x+2,3*z+2),fill=colors.get(name,'#a7aaa5'))
    d.text((16,1166),'URBAN CITY v3 / 384 x 384 / STREET-ALIGNED BUILDINGS / BLUEPRINT',fill='white')
    d.text((16,1188),'HUMAN-SCALE STOREFRONTS | NARROW ALLEYS | HIGH-RISES | STATION | CANAL',fill='white')
    image.save(path)

if __name__=='__main__':
    b.blueprint=blueprint;b.preview=preview;b.main()
