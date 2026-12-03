"""Current city rebuild entry point; revision 2 helpers retained as history.

Running this file builds revision 3 from build_urban_city.py.
"""
import collections, json
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
import build_shinjuku_scene as b

original_blueprint=b.blueprint
b.SIZE,b.LO,b.HI=384,-192,191
b.YMIN,b.YMAX=-64,127
b.grid=np.zeros((192,384,384),dtype=np.uint16)
B,P=b.box,b.block
STAIR=dict(half='bottom',shape='straight',waterlogged='false')
SLAB=dict(type='bottom',waterlogged='false')
FENCE=dict(north='true',south='true',east='false',west='false',waterlogged='false')

def lantern(x,y,z):
    P(x,y+2,z,'dark_oak_fence',**FENCE)
    P(x,y+1,z,'polished_blackstone_slab',**SLAB)
    P(x,y,z,'shroomlight')
    # Luminous core with red glass panels around it.
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        P(x+dx,y,z+dz,'red_stained_glass')
    P(x,y-1,z,'polished_blackstone_slab',type='top',waterlogged='false')

def roof(x1,z1,x2,z2,y,material='deepslate_tile'):
    # Gabled roof with deep overhangs, projecting ridge and raised end caps.
    half=(x2-x1)//2
    for i in range(half+1):
        B(x1+i,y+i,z1,x1+i,y+i,z2,material+'_stairs',facing='east',**STAIR)
        B(x2-i,y+i,z1,x2-i,y+i,z2,material+'_stairs',facing='west',**STAIR)
    mx=(x1+x2)//2
    B(mx,y+half+1,z1-1,mx,y+half+1,z2+1,material+'_slab',**SLAB)
    for z in (z1-1,z2+1):
        P(mx,y+half+2,z,material+'_stairs',facing='north' if z==z1-1 else 'south',**STAIR)
    for x in (x1-1,x2+1):
        B(x,y+1,z1-1,x,y+1,z2+1,material+'_slab',**SLAB)

def machiya(x,z,w=18,d=23,label='町屋',style=0):
    x2,z2=x+w-1,z+d-1
    b.buildings.append(dict(bounds=[x,z,x2,z2],floors=2,height=24,name=label,type='machiya'))
    timber='dark_oak_log' if style%2==0 else 'spruce_log'
    B(x,0,z,x2,0,z2,'stone_bricks')
    B(x,1,z,x2,10,z2,'white_terracotta' if style%2 else 'white_concrete')
    B(x+1,1,z+1,x2-1,9,z2-1,'air')
    for y in (0,5,10):
        B(x,y,z,x2,y,z2,'dark_oak_planks')
        for zz in (z,z2): B(x-1,y,zz,x2+1,y,zz,'stripped_dark_oak_log',axis='x')
    for xx in (x,x+5,x2-5,x2):
        for zz in (z,z2): B(xx,1,zz,xx,10,zz,timber,axis='y')
    for y in (2,7):
        for xx in range(x+1,x2-1):
            if (xx-x)%5:
                for zz in (z,z2): B(xx,y,zz,xx,y+1,zz,'white_stained_glass')
    # Timber lattice strips overlay shoji glazing, front veranda and noren.
    for xx in range(x+1,x2,2):
        for zz in (z-1,z2+1): B(xx,7,zz,xx,9,zz,'dark_oak_fence',**FENCE)
    B(x,5,z2+1,x2,5,z2+2,'dark_oak_slab',type='top',waterlogged='false')
    for xx in range(x,x2+1):
        P(xx,6,z2+2,'dark_oak_fence',north='false',south='false',east='true',west='true',waterlogged='false')
    mx=(x+x2)//2
    B(mx-1,1,z2,mx+1,3,z2,'air')
    B(mx-2,3,z2+1,mx+2,3,z2+1,'red_wool' if style%2 else 'blue_wool')
    # Leave a two-block passage underneath the hanging curtain.
    B(mx-1,1,z2+1,mx+1,2,z2+1,'air')
    roof(x-2,z-2,x2+2,z2+2,11)
    # First-floor awning, stepped tile eaves.
    for i in range(3):
        B(x-1,5-i,z2+1+i,x2+1,5-i,z2+1+i,'deepslate_tile_stairs',facing='north',**STAIR)
    # Furnished shop and upper tatami-style room.
    B(x+2,1,z+3,x2-2,1,z+3,'spruce_slab',type='top',waterlogged='false')
    for xx in range(x+3,x2-1,4):
        P(xx,2,z+3,'flower_pot')
        P(xx,1,z+6,'dark_oak_stairs',facing='north',**STAIR)
    B(x+3,6,z+8,x2-3,6,z2-4,'green_carpet')
    B(x+4,7,z+10,x2-4,7,z+11,'dark_oak_slab',**SLAB)
    # Five-step indoor stair up to the upper floor, with headroom cutout.
    B(x+1,5,z+2,x+6,5,z+3,'air')
    for i in range(5):
        B(x+1+i,1+i,z+2,x+1+i,1+i,z+3,'dark_oak_stairs',facing='east',**STAIR)
    for y in (4,9):
        P(mx,y,z+6,'sea_lantern')
    b.sign(mx,4,z2+2,[label,'商店街','町屋 / OPEN',''],facing='south')
    # Sign backing and warm lanterns, with nonflammable roof lighting.
    B(mx-2,4,z2+1,mx+2,4,z2+1,'dark_oak_planks')
    lantern(x+2,3,z2+4); lantern(x2-2,3,z2+4)

def torii(x,z,width=11,y=0):
    for xx in (x-width,x+width):
        B(xx-1,y+1,z-1,xx+1,y+2,z+1,'polished_blackstone_bricks')
        B(xx,y+3,z,xx,y+11,z,'red_concrete')
    B(x-width-2,y+9,z,x+width+2,y+9,z,'red_concrete')
    B(x-width-3,y+12,z-1,x+width+3,y+12,z+1,'red_concrete')
    B(x-width-4,y+13,z-1,x+width+4,y+13,z+1,'black_concrete')
    for xx in (x-width-4,x+width+4): P(xx,y+14,z,'polished_blackstone_slab',**SLAB)
    B(x,y+10,z,x,y+11,z,'dark_oak_planks')

def shrine():
    B(-57,0,-189,57,0,-126,'gravel')
    for x in (-57,57): B(x,1,-189,x,2,-126,'stone_bricks')
    B(-57,1,-189,57,2,-189,'stone_bricks')
    for z in range(-183,-129,10):
        for x in (-9,9):
            P(x,1,z,'stone_brick_wall',up='true',north='none',south='none',east='none',west='none',waterlogged='false')
            P(x,2,z,'sea_lantern'); P(x,3,z,'stone_brick_slab',**SLAB)
    B(-3,0,-184,3,0,-126,'polished_andesite')
    torii(0,-131,12); torii(0,-144,9)
    # Main sanctuary: raised veranda, timber frame, layered roofs, altar.
    B(-24,0,-184,24,2,-151,'stone_bricks')
    B(-23,3,-183,23,3,-151,'dark_oak_planks')
    B(-19,4,-180,19,11,-155,'white_concrete')
    B(-18,4,-179,18,10,-156,'air')
    for x in (-19,-10,0,10,19):
        for z in (-180,-155): B(x,4,z,x,12,z,'stripped_dark_oak_log',axis='y')
    B(-4,4,-155,4,8,-155,'air')
    for y in (7,12): B(-21,y,-155,21,y,-155,'dark_oak_planks')
    B(-4,4,-155,4,6,-155,'air')
    B(-10,4,-177,10,5,-174,'red_concrete')
    B(-3,6,-176,3,6,-175,'gold_block')
    # Broad, shallow hipped tile layers with flared corners.
    for i in range(7):
        B(-26+i,12+i,-186+i,26-i,12+i,-149-i,'deepslate_tiles')
        for x in (-26+i,26-i):
            B(x,13+i,-186+i,x,13+i,-149-i,'deepslate_tile_slab',**SLAB)
    B(-11,20,-171,11,20,-165,'dark_oak_planks')
    for i in range(5):
        B(-14+i,21+i,-175+i,14-i,21+i,-161-i,'deepslate_tiles')
    for x in (-25,25):
        for z in (-185,-150): P(x,14,z,'deepslate_tile_stairs',facing='east' if x<0 else 'west',**STAIR)
    for i in range(3): B(-6,i,-149-i,6,i,-149-i,'stone_brick_stairs',facing='north',**STAIR)
    lantern(-14,8,-152); lantern(14,8,-152)
    b.sign(0,7,-154,['八握神社','参拝 / SHRINE','',''],facing='south')
    # Cherry trees and stone paths in side gardens.
    for x in (-43,43):
        for z in (-177,-150):
            b.tree(x,z)
            for y,r in ((4,3),(5,4),(6,3),(7,2)):
                B(x-r,y,z-r,x+r,y,z+r,'cherry_leaves',persistent='true',distance='1',waterlogged='false')
    b.buildings.append(dict(bounds=[-24,-184,24,-151],floors=1,height=26,name='八握神社',type='shrine'))

def river():
    B(b.LO,-5,122,b.HI,0,134,'air')
    B(b.LO,-6,122,b.HI,-6,134,'prismarine')
    B(b.LO,-5,123,b.HI,-2,133,'water',level='0')
    for z in (121,135):
        B(b.LO,-5,z,b.HI,0,z,'stone_bricks')
        B(b.LO,1,z,b.HI,1,z,'stone_brick_wall',up='true',north='none',south='none',east='tall',west='tall',waterlogged='false')
    for x in (-158,-80,0,80,158):
        for z in range(118,139):
            y=2 if 123<=z<=133 else 1
            B(x-5,y,z,x+5,y,z,'spruce_planks')
            if z in (121,135): B(x-4,1,z,x+4,2,z,'air'); B(x-4,y,z,x+4,y,z,'spruce_planks')
            for xx in (x-5,x+5):
                P(xx,y+1,z,'dark_oak_fence',**FENCE)
        for zz in (119,137):
            B(x-4,0,zz,x+4,0,zz,'spruce_stairs',facing='south' if zz<128 else 'north',**STAIR)
    for x in range(-180,181,20):
        b.lamp(x,116)

def station():
    # Elevated twin-track station, lower concourse and an accessible stair flight.
    B(126,0,-104,184,0,100,'smooth_stone')
    for x in (135,175):
        for z in range(-96,97,16): B(x,1,z,x+2,11,z+2,'polished_andesite')
    B(132,12,-104,180,12,100,'stone_bricks')
    for x in (145,147,163,165):
        B(x,13,-104,x,13,100,'polished_andesite')
        B(x,14,-104,x,14,100,'rail',shape='north_south',waterlogged='false')
    for x1,x2 in ((132,140),(152,158),(170,180)):
        B(x1,13,-60,x2,13,52,'smooth_stone')
        B(x1,14,-60,x1,14,52,'yellow_concrete')
    for x in (136,176):
        for z in range(-60,53,16):
            B(x,14,z,x,19,z,'iron_block')
            P(x,18,z+1,'sea_lantern')
    for x in range(130,183):
        roof_y=21+max(0,5-abs(x-156)//5)
        B(x,roof_y,-66,x,roof_y,58,'dark_prismarine_slab',**SLAB)
    # Broad stairs along the western edge lead to the outer platform.
    for i in range(13):
        B(127,i,-103+i,131,i,-103+i,'stone_brick_stairs',facing='south',**STAIR)
    B(127,13,-90,140,13,-86,'smooth_stone')
    B(128,1,-76,141,4,-69,'cyan_concrete')
    B(130,1,-76,139,3,-69,'air')
    B(128,5,-76,141,5,-69,'white_concrete')
    b.sign(134,4,-68,['新宿東駅','SHINJUKU EAST','1 / 2 番線',''],facing='south')
    # Static, hollow commuter train on the eastern line; no moving entity overhead.
    for z1 in (-49,-24,1):
        z2=z1+21
        B(161,15,z1,167,20,z2,'white_concrete')
        B(162,16,z1+1,166,19,z2-1,'air')
        for x in (161,167):
            B(x,16,z1,x,16,z2,'green_concrete')
            for z in range(z1+2,z2-1,4): B(x,18,z,x,19,z+2,'black_stained_glass')
            B(x,16,z1+10,x,18,z1+12,'air')
        B(161,21,z1,167,21,z2,'smooth_stone_slab',**SLAB)
        for z in (z1+3,z2-3):
            B(162,14,z,166,14,z,'black_concrete')
        B(162,16,z1+2,162,16,z2-2,'spruce_slab',**SLAB)
    b.buildings.append(dict(bounds=[126,-104,184,100],floors=2,height=27,name='新宿東駅',type='station'))

def refine_towers():
    # Street-level shophouses, framed glazing, balconies and lit rooftop signage.
    for i,rec in enumerate(list(b.buildings)):
        if rec.get('type'): continue
        x1,z1,x2,z2=rec['bounds']; h=rec['floors']*6
        trim=['white_concrete','polished_blackstone_bricks','quartz_block'][i%3]
        for x in range(x1+6,x2-3,8):
            for z in (z1-1,z2+1): B(x,6,z,x,h,z,trim)
        # Japanese retail strip at ground level, not just repeated blank office walls.
        for x in range(x1+4,x2-6,10):
            B(x,1,z2,x+5,3,z2,'glass')
            B(x-1,4,z2+1,x+6,4,z2+2,'green_concrete' if i%2 else 'orange_concrete')
            B(x-1,5,z2+1,x+6,5,z2+1,'white_concrete')
            for xx in (x,x+5): P(xx,3,z2+1,'lantern',hanging='true',waterlogged='false')
            b.sign(x+2,4,z2+3,[['喫茶 青','らーめん','呪具商店','食堂'][i%4],'営業中','SHOP',''],facing='south')
        # Hotel/low-rise balconies at alternating levels, with glass rails.
        if i in (2,3,5,8,9):
            for y in range(6,h-1,12):
                B(x1+3,y,z2+1,x2-3,y,z2+3,'smooth_stone_slab',type='top',waterlogged='false')
                B(x1+3,y+1,z2+3,x2-3,y+1,z2+3,'gray_stained_glass')
        # Large raised billboard at the roof edge, held by steel posts.
        mx=(x1+x2)//2
        for x in (mx-6,mx+6): B(x,h+1,z2-1,x,h+4,z2-1,'iron_block')
        B(mx-7,h+4,z2-1,mx+7,h+10,z2-1,'blue_concrete' if i%2 else 'red_concrete')
        for x in range(mx-6,mx+7,3): P(x,h+5,z2,'sea_lantern')
        b.sign(mx,h+8,z2,[['新宿','領域','呪術','東京'][i%4],rec['name'],'SHINJUKU',''],facing='south')
        # Entrance steps at ground level.
        for z,face in ((z1-1,'south'),(z2+1,'north')):
            B(mx-2,0,z,mx+2,0,z,'stone_brick_stairs',facing=face,**STAIR)

def blueprint():
    # Restore the entire city's underground too, including craters from Purple.
    B(b.LO,-64,b.LO,b.HI,-64,b.HI,'bedrock')
    B(b.LO,-63,b.LO,b.HI,-5,b.HI,'stone')
    B(b.LO,-4,b.LO,b.HI,-2,b.HI,'dirt')
    original_blueprint()
    refine_towers()
    # Pedestrian sidewalks and setback gardens in the outer districts.
    for x1,x2 in ((-190,-120),(120,190)):
        B(x1,0,-118,x2,0,110,'stone_bricks')
    for z1,z2 in ((-190,-120),(142,190)):
        B(-118,0,z1,118,0,z2,'stone_bricks')
    # Western old town: two rows face a lantern-lit central shopping lane.
    labels=['呪具屋','蕎麦処','茶房','甘味処','旅籠','寿司','古書堂','居酒屋']
    for i,z in enumerate((-180,-108,-76,-44,20,52,84)):
        machiya(-184,z,18,22,labels[i%8],i)
        machiya(-146,z,18,22,labels[(i+3)%8],i+1)
        B(-162,0,z-1,-151,0,z+27,'polished_andesite')
        for x in (-163,-150):
            B(x,1,z+24,x,7,z+24,'dark_oak_log',axis='y')
        B(-163,7,z+24,-150,7,z+24,'dark_oak_fence',north='false',south='false',east='true',west='true',waterlogged='false')
        lantern(-157,5,z+24)
    # Southern residential / shopfront blocks, facing the river promenade.
    for i,x in enumerate((-180,-150,-112,-82,38,68,108,138,168)):
        machiya(x,157,18,23,labels[i%8],i)
        B(x-1,0,149,x+18,0,154,'polished_andesite')
    # Small park southwest of the main street; no building obstructs broad attacks.
    B(-60,0,144,22,0,188,'grass_block',snowy='false')
    B(-57,0,160,18,0,164,'gravel')
    for x,z in ((-49,151),(-30,178),(-10,150),(13,179)):
        b.tree(x,z)
        for y,r in ((4,3),(5,4),(6,3),(7,2)):
            B(x-r,y,z-r,x+r,y,z+r,'cherry_leaves',persistent='true',distance='1',waterlogged='false')
    for x in (-48,-8): B(x,1,166,x+10,1,166,'spruce_stairs',facing='north',**STAIR)
    shrine(); station(); river()
    # Hide the flat world's edge with a planted perimeter instead of a hard wall.
    for z in (-191,190):
        B(-191,0,z,190,0,z,'moss_block')
        B(-191,1,z,190,2,z,'oak_leaves',persistent='true',distance='1',waterlogged='false')
    for x in (-191,190):
        B(x,0,-190,x,0,189,'moss_block')
        B(x,1,-190,x,2,189,'oak_leaves',persistent='true',distance='1',waterlogged='false')
    # Main road exits, no hedge across the carriageway.
    for z in (-191,190): B(-12,0,z,11,2,z,'air')
    for x in (-191,190): B(x,0,-12,x,2,11,'air')

def preview(path):
    # Diagram extracted from the actual 3D blueprint, not a claimed game capture.
    h=np.where(b.grid!=0,np.arange(b.YMIN,b.YMAX+1)[:,None,None],-65).max(axis=0)
    palette={
        'black_concrete':'#292b30','gray_concrete':'#5a6067','smooth_stone':'#bac0c4',
        'stone_bricks':'#999e9a','polished_andesite':'#bbb9ad','gravel':'#d7d2be',
        'cherry_leaves':'#ecacc7','oak_leaves':'#587f55','grass_block':'#759767',
        'deepslate_tiles':'#38404b','deepslate_tile_stairs':'#475362',
        'deepslate_tile_slab':'#536270','dark_prismarine_slab':'#3f807d',
        'water':'#3b98b2','white_concrete':'#eee5d9','spruce_planks':'#987b50',
        'red_concrete':'#b95048','dark_oak_planks':'#73573f','green_concrete':'#568873'}
    im=Image.new('RGB',(1152,1220),'#202833'); d=ImageDraw.Draw(im)
    for z in range(384):
        for x in range(384):
            y=int(h[z,x]); name=b.states[int(b.grid[y-b.YMIN,z,x])][0]
            color=palette.get(name,'#a6b1b9' if y>8 else '#a0967d')
            d.rectangle((x*3,z*3,x*3+2,z*3+2),fill=color)
    for label,x,z in [('SHRINE',-22,-167),('OLD TOWN',-182,-120),('STATION',130,-112),('RIVERSIDE',25,125),('PARK',-47,180)]:
        px=(x-b.LO)*3; pz=(z-b.LO)*3
        d.rectangle((px-2,pz-2,px+len(label)*7,pz+14),fill='#202833'); d.text((px,pz),label,fill='white')
    d.text((16,1167),'JAPANESE CITY v2 / 384 x 384 / BLUEPRINT — NOT AN IN-GAME SCREENSHOT',fill='white')
    d.text((16,1190),'SHOPPING LANES | SHRINE | RIVER | STATION | TOWERS | ENTERABLE INTERIORS',fill='white')
    im.save(path)

if __name__=='__main__':
    # Keep the established rebuild command, using the current cohesive city layout.
    from build_urban_city import blueprint as current_blueprint, preview as current_preview
    b.blueprint=current_blueprint; b.preview=current_preview
    b.main()
