"""Additive two-level subway extension below the existing east station.

All writes are recorded in a mask so existing saves can be extended without a
city reset. Block coordinates/feet heights are authored together for native QA.
"""
import numpy as np
import build_shinjuku_scene as b

MASK=None
SIGNS={}
WALK=[]
SHOPS=[]
FACADE=None
ST=dict(half='bottom',shape='straight',waterlogged='false')
SL=dict(type='bottom',waterlogged='false')
BAR=dict(north='false',south='false',east='false',west='false',waterlogged='false')

def B(x,y,z,x2,y2,z2,name,**props):
    b.box(x,y,z,x2,y2,z2,name,**props)
    MASK[y-b.YMIN:y2-b.YMIN+1,z-b.LO:z2-b.LO+1,x-b.LO:x2-b.LO+1]=True

def P(x,y,z,name,**props):B(x,y,z,x,y,z,name,**props)

def sign(x,y,z,lines,facing='south'):
    P(x,y,z,'oak_wall_sign',facing=facing,waterlogged='false')
    SIGNS[x,y,z]=lines;b.signs[x,y,z]=lines

def walk(x,y,z,stage):WALK.append({'kind':'walk','x':x,'y':y,'z':z,'stage':'subway-'+stage})

def line_x(a,c,y,z,stage):
    for x in range(a,c+1):walk(x+.5,y,z+.5,stage)

def line_z(x,y,a,c,stage):
    for z in range(a,c+1):walk(x+.5,y,z+.5,stage)

def room(x,z,x2,z2,floor,ceiling,wall='white_concrete'):
    B(x,floor-1,z,x2,ceiling+1,z2,'stone_bricks')
    B(x+1,floor+1,z+1,x2-1,ceiling-1,z2-1,'air')
    B(x,floor,z,x2,floor,z2,'polished_andesite')
    B(x,ceiling,z,x2,ceiling,z2,'smooth_quartz')
    for zz in (z,z2):B(x,floor+1,zz,x2,ceiling-1,zz,wall)
    for xx in (x,x2):B(xx,floor+1,z,xx,ceiling-1,z2,wall)

def light(x,y,z):P(x,y,z,'end_rod',facing='down')

def shop(x,z,x2,z2,label,index,front):
    f=FACADE(x,z,x2,z2,front);w,d=f.w,f.d;floor=-12
    def Q(u,y,v,u2,y2,v2,name,**props):
        a,c=f.pos(u,v);aa,cc=f.pos(u2,v2)
        if props.get('facing') in ('north','south','east','west'):props['facing']=f.face(props['facing'])
        B(min(a,aa),y,min(c,cc),max(a,aa),y2,max(c,cc),name,**props)
    def q(u,y,v,name,**props):Q(u,y,v,u,y,v,name,**props)
    Q(0,floor,0,w-1,-7,d-1,'white_concrete')
    Q(1,-11,1,w-2,-8,d-2,'air')
    Q(0,floor,0,w-1,floor,d-1,'polished_diorite' if index%2 else 'polished_andesite')
    Q(0,-11,d-1,w-1,-9,d-1,'glass')
    Q(w//2-1,-11,d-1,w//2,-9,d-1,'air')
    color=['blue_concrete','brown_concrete','green_concrete','red_concrete','cyan_concrete','orange_terracotta','black_concrete'][index%7]
    Q(0,-8,d-1,w-1,-8,d-1,color)
    sx,sz=f.pos(w//2,d);sign(sx,-8,sz,[label,'B1 地下街','営業中',''],f.front)
    # Side shelving / kitchen counter and an unobstructed middle aisle.
    Q(1,-11,2,2,-11,d-4,'dark_oak_slab',type='top',waterlogged='false')
    for v in range(3,d-3,3):
        q(1,-10,v,'potted_bamboo' if index%2==0 else 'flower_pot')
        if index in (1,3):
            Q(w-2,-11,v,w-2,-10,v,'bookshelf')
        elif index==4:q(w-2,-11,v,'barrel',facing='south',open='false')
        else:Q(w-2,-11,v,w-2,-10,v,'smooth_quartz' if index==6 else 'dark_oak_planks')
    if index not in (1,3):
        Q(w-3,-11,2,w-2,-11,4,'smooth_quartz')
        q(w-2,-10,3,'flower_pot')
    if index==2:q(w-2,-10,3,'water_cauldron',level='3')
    if index==3:q(w-2,-9,3,'amethyst_cluster',facing='up',waterlogged='false')
    if index==5:Q(w-3,-10,2,w-2,-10,4,'glass')
    if index==6:
        Q(3,-11,0,5,-9,0,'green_concrete');q(4,-9,0,'white_concrete');q(4,-10,0,'white_concrete');q(4,-11,0,'white_concrete');q(3,-10,0,'white_concrete');q(5,-10,0,'white_concrete')
    for v in (3,d-4):Q(2,-7,v,w-3,-7,v,'sea_lantern')
    # The back room has staff shelving; frontage stays visually open from the hall.
    q(3,-11,3,'spruce_stairs',facing='east',**ST)
    q(3,-11,5,'spruce_stairs',facing='east',**ST)
    wx=(x+x2)//2
    if front=='south':line_z(wx,-11,z2-4,37,'shop-'+str(index))
    else:line_z(wx,-11,37,z+4,'shop-'+str(index))
    SHOPS.append({'name':label,'bounds':[x,z,x2,z2],'front':front})

def descending_stair(x,z,width,top_floor,lower_floor,label):
    length=top_floor-lower_floor
    # Closed sides keep surrounding ground from intruding; solid underfill supports treads.
    for xx in (x-1,x+width):B(xx,lower_floor-1,z,xx,top_floor-1,z+length,'white_concrete')
    B(x,lower_floor,z,x+width-1,top_floor+3,z+length-1,'air')
    for i in range(length):
        y=top_floor-i
        if y>lower_floor-1:B(x,lower_floor-1,z+i,x+width-1,y-1,z+i,'stone_bricks')
        B(x,y,z+i,x+width-1,y,z+i,'stone_brick_stairs',facing='north',**ST)
        walk(x+1.5,y+1,z+i+.5,label+'-flight')
    for xx in (x-1,x+width):
        B(xx,top_floor,z,xx,top_floor,z+length,'smooth_stone')
        B(xx,top_floor+1,z,xx,top_floor+1,z+length-1,'iron_bars',north='true',south='true',east='false',west='false',waterlogged='false')
    B(x,lower_floor-1,z-1,x+width-1,top_floor-1,z-1,'white_concrete')
    B(x,lower_floor+4,z+length,x+width-1,top_floor-1,z+length,'white_concrete')
    for i in range(4,length,4):P(x,top_floor-i+2,z+i,'end_rod',facing='east')
    walk(x+1.5,top_floor+1,z-.5,label+'-top')
    walk(x+1.5,lower_floor+1,z+length+.5,label+'-bottom')

def tunnels():
    for cx in (154,170):
        ledge=cx-3 if cx==154 else cx+3
        for za,zb in ((-184,-59),(83,184)):
            B(cx-4,-28,za,cx+4,-17,zb,'deepslate_bricks')
            B(cx-3,-26,za,cx+3,-19,zb,'air')
            B(cx-1,-26,za,cx+1,-26,zb,'gravel')
            B(cx,-25,za,cx,-25,zb,'rail',shape='north_south',waterlogged='false')
            B(ledge,-25,za,ledge,-25,zb,'polished_andesite')
            for z in sorted(set(range(za+3,zb-2,5))|{za+2,zb-2}):
                for x in (cx-3,cx+3):B(x,-26,z,x,-19,z,'stone_bricks')
                # Restore the maintenance walking ledge through each tunnel rib.
                B(ledge,-24,z,ledge,-21,z,'air')
                light(ledge,-19,z);light(cx,-19,z)
            for z in range(za+1,zb):walk(ledge+.5,-24,z+.5,'tunnel-catwalk')
        # Sealed end bulkheads prevent a tunnel from opening directly into solid ground.
        for z in (-184,184):B(cx-3,-26,z,cx+3,-19,z,'stone_bricks')

def platform():
    room(146,-58,178,82,-27,-16,'light_gray_concrete')
    # Open the two track passages through the station end walls, joining the sealed tunnels.
    for cx in (154,170):
        for z in (-58,82):
            B(cx-3,-26,z,cx+3,-19,z,'air')
        B(cx-1,-26,-58,cx+1,-26,82,'gravel')
        B(cx,-25,-58,cx,-25,82,'rail',shape='north_south',waterlogged='false')
    B(156,-26,-40,168,-24,64,'stone_bricks')
    B(156,-24,-40,168,-24,64,'smooth_stone')
    for x in (156,168):
        B(x,-24,-40,x,-24,64,'yellow_terracotta')
        B(x,-23,-39,x,-22,63,'gray_stained_glass_pane',north='true',south='true',east='false',west='false',waterlogged='false')
        B(x,-21,-39,x,-21,63,'smooth_stone_slab',**SL)
    for z in (-40,64):B(156,-23,z,168,-23,z,'iron_bars',north='false',south='false',east='true',west='true',waterlogged='false')
    for z in range(-48,77,12):
        for x in (149,176):light(x,-17,z)
    for z in range(-54,79,6):
        for x in (147,177):P(x,-22,z,'sea_lantern')
    for z in range(-35,62,8):
        B(158,-19,z,166,-19,z,'sea_lantern')
        B(159,-18,z,165,-18,z,'iron_trapdoor',facing='north',half='bottom',open='false',powered='false',waterlogged='false')
        for x in (158,166):B(x,-18,z,x,-17,z,'chain',axis='y',waterlogged='false')
    for z in (-32,-8,16,40):
        B(162,-23,z,162,-17,z,'smooth_quartz')
        B(162,-21,z,162,-20,z,'blue_concrete')
        # Hanging direction signs are chained to the ceiling, not floating.
        for x in (158,166):P(x,-17,z+2,'chain',axis='y',waterlogged='false')
        B(158,-18,z+2,166,-18,z+2,'blue_concrete')
        sign(162,-18,z+3,['新宿東 / B2','1号線 ⇄ 2号線','出口 ↑ B1',''],facing='south')
    # Low benches and information cases, kept clear of the west-side through path.
    for z in (-20,2,24):
        B(164,-23,z,166,-23,z,'spruce_stairs',facing='north',**ST)
    for z1 in (-26,-4,18):
        B(153,-24,z1,155,-21,z1+18,'white_concrete')
        B(154,-23,z1+1,154,-21,z1+17,'air')
        B(153,-20,z1,155,-20,z1+18,'smooth_stone_slab',**SL)
        B(154,-20,z1+2,154,-20,z1+16,'sea_lantern')
        for x in (153,155):
            B(x,-23,z1,x,-23,z1+18,'blue_concrete')
            for z in range(z1+2,z1+17,3):P(x,-22,z,'black_stained_glass')
            B(x,-23,z1+8,x,-21,z1+9,'air')
            for z in (z1+2,z1+16):P(x,-25,z,'black_concrete')
        # Matching open screen doors allow level boarding from the platform.
        B(156,-23,z1+8,156,-22,z1+9,'air')
        for x in (154,155,156,157,158,159,160):walk(x+.5,-23,z1+8.5,'train-door')
    line_z(160,-23,-36,60,'platform-spine')
    line_z(164,-23,56,57,'platform-stair-landing')
    line_x(160,164,-23,57,'platform-stair-landing')
    # Connect maintenance ledges at the station / tunnel transition.
    for cx in (154,170):
        ledge=cx-3 if cx==154 else cx+3
        B(ledge,-26,-58,ledge,-25,82,'polished_andesite')
        for z in range(-57,82):walk(ledge+.5,-24,z+.5,'station-catwalk')

def concourse():
    room(104,18,176,60,-12,-6)
    # Subtle bands and tiled floor, with a continuous seven-block commercial passage.
    for z in (18,60):B(105,-10,z,175,-10,z,'blue_concrete')
    B(105,-12,34,175,-12,43,'smooth_stone')
    B(106,-12,40,174,-12,40,'yellow_terracotta')
    for x in (118,142):
        z=35 if x==118 else 41
        B(x,-11,z,x,-7,z,'smooth_quartz');P(x,-9,z,'blue_concrete')
    for x in range(110,175,8):
        for z in (25,38,54):light(x,-7,z)
    for z in (36,41):B(106,-6,z,174,-6,z,'sea_lantern')
    for x in (132,135):B(x,-6,20,x,-6,31,'sea_lantern')
    labels=['青い珈琲','さくら書房','麺処 一番','呪具小店','コンビニ','甘味処','薬局']
    i=0
    for k in (0,1,3):
        x=106+k*12;shop(x,20,x+9,33,labels[i],i,'south');i+=1
    for k in range(4):
        x=106+k*12;shop(x,44,x+9,58,labels[i],i,'north');i+=1
    # Ticket gates: two-block lanes remain open between the housings.
    for z in (35,38,41):
        B(156,-11,z,157,-11,z,'iron_block');P(157,-10,z,'green_concrete')
    # East-side service room, independent of the public stair shaft.
    room(160,20,175,32,-12,-7,'light_gray_concrete')
    B(166,-11,32,167,-9,32,'air')
    sign(166,-8,33,['駅務室 / 設備','SERVICE','B1',''])
    for x in (162,165,170,173):
        B(x,-11,22,x,-9,23,'polished_deepslate')
        P(x,-8,22,'iron_trapdoor',facing='north',half='bottom',open='false',powered='false',waterlogged='false')
    for z in (25,28):
        P(162,-11,z,'barrel',facing='south',open='false')
        P(173,-11,z,'barrel',facing='south',open='false')
    light(167,-8,26)
    for z in (24,29):B(162,-7,z,173,-7,z,'sea_lantern')
    line_z(166,-11,25,37,'service-door')
    line_x(134,164,-11,37,'mall-to-gates')
    line_z(134,-11,19,38,'surface-landing')
    line_z(164,-11,37,43,'platform-stair-approach')
    # Arrows / route boards hang from brackets at the commercial junction.
    for x in (130,140):P(x,-7,36,'chain',axis='y',waterlogged='false')
    B(130,-8,36,140,-8,36,'blue_concrete')
    sign(135,-8,35,['B1 地下商店街','改札 → B2','地上 ↑',''],facing='north')

def add_subway(facade_type):
    global MASK,FACADE
    FACADE=facade_type
    MASK=np.zeros(b.grid.shape,dtype=bool);SIGNS.clear();WALK.clear();SHOPS.clear()
    tunnels();platform();concourse()
    descending_stair(132,7,4,0,-12,'surface-stair')
    descending_stair(163,44,4,-12,-24,'platform-stair')
    # Surface entry fascia and solid posts belong to the existing station hall.
    for x in (131,136):B(x,1,7,x,3,7,'iron_bars',**BAR)
    B(131,4,7,136,4,7,'blue_concrete')
    sign(134,4,6,['地下鉄 B1 ↓','SUBWAY','地下街・改札',''],facing='north')
    P(130,3,3,'white_concrete')
    sign(129,3,3,['地下鉄 →','B1 商店街','B2 站台',''],facing='west')
    line_x(130,134,1,0,'surface-hall')
    line_z(134,1,0,6,'surface-stair-approach')
    b.extension_mask=MASK
    b.buildings.append({'name':'新宿東地下站・地下街','type':'subway-interchange','bounds':[104,-58,178,82],
                        'floors':2,'height':-6,'platformFloor':-24,'concourseFloor':-12,'shops':list(SHOPS)})

def native_requests():
    result=list(WALK)
    for idx,(name,_) in enumerate(b.states):
        if name!='barrel':continue
        for y,z,x in np.argwhere((b.grid==idx)&MASK):
            result.append({'kind':'container','x':b.LO+int(x),'y':b.YMIN+int(y),'z':b.LO+int(z),'name':'minecraft:barrel'})
    return result

def extra_block_entities(cx,cz):
    import nbtlib as n
    result=[]
    for idx,(name,_) in enumerate(b.states):
        if name!='barrel':continue
        z0=cz*16-b.LO;x0=cx*16-b.LO
        valid=(b.grid[:,z0:z0+16,x0:x0+16]==idx)&MASK[:,z0:z0+16,x0:x0+16]
        for y,z,x in np.argwhere(valid):
            result.append(n.Compound({'id':n.String('minecraft:barrel'),'x':n.Int(cx*16+int(x)),
                'y':n.Int(b.YMIN+int(y)),'z':n.Int(cz*16+int(z)),'Items':n.List[n.Compound]([])}))
    return result
