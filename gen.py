import json, random, os, math
from PIL import Image, ImageDraw
R='src/main/resources/'; A=R+'assets/dragonfall/'; D=R+'data/dragonfall/'
def w(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),indent=1)
def save(im,p):
    os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p)
def sh(c,f): return tuple(max(0,min(255,int(v*f))) for v in c)+(255,)
# name: scales, membrane, horn, glow
P={'ember':((150,35,25),(200,85,30),(45,30,30),(255,200,40)),
   'frost':((120,170,200),(175,220,240),(235,245,255),(90,230,255)),
   'storm':((60,55,95),(105,80,165),(200,195,215),(215,140,255)),
   'moss':((70,105,45),(130,140,60),(120,95,60),(200,255,70)),
   'sand':((196,156,90),(224,190,120),(110,75,45),(255,240,150)),
   'tide':((28,104,112),(60,170,160),(215,205,185),(90,255,220)),
   'void':((32,22,44),(70,30,100),(150,140,165),(245,70,255))}
random.seed(7)
for n,(c,m,h,g) in P.items():
    im=Image.new('RGBA',(128,128)); gl=Image.new('RGBA',(128,128))
    for y in range(128):
        for x in range(128):
            if y<64:  # overlapping scales
                row=y//3; u=(x+(row%2)*2)%4; v=y%3
                f=(1.28 if v==0 and u in(1,2) else .68 if v==2 or u==0 else 1.0)*(1+.16*((x//11+y//7)%3==0))*(1.12-(y%21)/80)
                base=c
            elif y<96:  # membrane with finger bones
                f=1.0-(y-64)/90; base=m
                if x%14<2: base=h; f=.9
            else: base=h; f=1.0-((x//2)%3)*.12
            im.putpixel((x,y),sh(base,f*random.uniform(.9,1.08)))
    d=ImageDraw.Draw(gl)
    for x in range(5,128,14):  # glowing veins
        d.line([(x,65),(x+7,80),(x+4,95)],fill=g+(150,),width=1)
    for tgt in (im,gl): ImageDraw.Draw(tgt).rectangle([100,112,107,117],fill=g+(255,))
    for x in range(128):   # scalloped trailing edge between the finger bones
        for y in range(64,64+round(6*math.sin(math.pi*(x%14)/14))): im.putpixel((x,y),(0,0,0,0)); gl.putpixel((x,y),(0,0,0,0))
    save(im,A+f'textures/entity/{n}.png'); save(gl,A+f'textures/entity/{n}_glow.png')
    # particle
    p=Image.new('RGBA',(8,8))
    for y in range(8):
        for x in range(8):
            a=max(0,1-((x-3.5)**2+(y-3.5)**2)**.5/4)
            p.putpixel((x,y),(255,255,255,int(min(1,a*1.7)*255)))
    save(p,A+f'textures/particle/{n}_glow.png')
    w(A+f'particles/{n}_glow.json',{'textures':[f'dragonfall:{n}_glow']})
    s=Image.new('RGBA',(16,16)); d=ImageDraw.Draw(s)
    d.polygon([(8,1),(13,6),(11,12),(8,15),(5,12),(3,6)],fill=sh(c,1),outline=sh(c,.5))
    d.line([(8,3),(8,12)],fill=sh(g,1)); d.point([(6,5),(5,7)],fill=sh(c,1.5))
    save(s,A+f'textures/item/{n}_scale.png')
    e=Image.new('RGBA',(16,16)); d=ImageDraw.Draw(e)
    d.ellipse([3,1,12,15],fill=sh(c,1),outline=sh(c,.5))
    for pt in [(6,4),(9,7),(5,10),(10,11),(7,13)]: d.rectangle([pt,(pt[0]+1,pt[1]+1)],fill=sh(g,1))
    save(e,A+f'textures/item/{n}_dragon_spawn_egg.png')
    w(D+f'loot_table/entities/{n}_dragon.json',{'type':'minecraft:entity','pools':[]})
# items
b=Image.new('RGBA',(16,16)); d=ImageDraw.Draw(b)
d.line([(4,11),(11,4)],fill=(225,215,185,255),width=3)
for x,y in [(2,11),(4,13),(11,2),(13,4)]: d.ellipse([x-1,y-1,x+1,y+1],fill=(240,232,205,255))
save(b,A+'textures/item/dragonbone.png')

w(R+'fabric.mod.json',{'schemaVersion':1,'id':'dragonfall','version':'${version}','name':'Dragonfall','environment':'*',
 'entrypoints':{'main':['dev.dragonfall.Dragonfall'],'client':['dev.dragonfall.client.DragonfallClient']},
 'depends':{'fabricloader':'>=0.19.5','minecraft':'~26.3','java':'>=25','fabric-api':'*'}})
MC='../mc_assets/assets/minecraft/textures/'
def tex(n,fn,sz=16):
    im=Image.new('RGBA',(sz,sz))
    for y in range(sz):
        for x in range(sz): im.putpixel((x,y),fn(x,y))
    save(im,A+f'textures/{n}.png')
def recolor(path,dark,light):
    im=Image.open(MC+path).convert('RGBA'); out=Image.new('RGBA',im.size)
    for y in range(im.height):
        for x in range(im.width):
            r,g,b,a=im.getpixel((x,y))
            if a:
                t=max(0,min(1,((r+g+b)/3-25)/95))
                out.putpixel((x,y),tuple(int(dark[i]+(light[i]-dark[i])*t) for i in range(3))+(a,))
    return out
# armour: netherite as the base, per-set palette, trim and glow gems
SETS={'dragonbone':((80,66,52),(238,228,198),(150,40,35)),'ashen':((24,18,20),(120,92,88),(255,130,20)),
 'frost':((45,85,125),(215,245,255),(90,230,255)),'storm':((30,25,60),(155,140,200),(220,140,255)),'moss':((32,45,25),(140,160,85),(200,255,70)),
 'sand':((110,80,45),(240,210,140),(255,240,150)),'tide':((10,60,75),(110,215,200),(90,255,220)),
 'void':((14,8,24),(110,70,150),(245,70,255)),'dragonsteel':((50,58,70),(205,215,230),(255,90,60))}
for n,(dk,lt,g) in SETS.items():
    for suf,src in (('','entity/equipment/humanoid/netherite.png'),('_legs','entity/equipment/humanoid_leggings/netherite.png')):
        base=recolor(src,dk,lt)
        folder='humanoid_leggings' if suf else 'humanoid'
        save(base,A+f'textures/entity/equipment/{folder}/{n}.png')
        im=Image.new('RGBA',(64,64)); im.paste(base,(0,0))
        for y in range(32,64):
            for x in range(64):
                if x>=36 and y<52: c=sh(g,.55-.012*(y-32)+(.12 if x%4==0 else 0))   # cape folds
                elif y<48: c=sh(lt,1.05-((y//2)%3)*.14)                            # ridged horn
                else: c=sh(dk,1.9 if y%8 in(0,1) or x%10==0 else 1.2)              # trim plate
                im.putpixel((x,y),c)
        d=ImageDraw.Draw(im); d.rectangle([0,52,9,56],fill=sh(g,1))
        for pt in [(23,23),(24,23),(23,24),(24,24),(11,11),(12,11)]: d.point(pt,fill=sh(g,1))
        save(im,A+f'textures/armor/{n}{suf}.png')
    w(A+f'equipment/{n}.json',{'layers':{k:[{'texture':f'dragonfall:{n}'}] for k in ('humanoid','humanoid_leggings')}})
    for part,src in (('helmet','helmet'),('plate','chestplate'),('leggings','leggings'),('boots','boots')):
        im=recolor(f'item/netherite_{src}.png',dk,lt)
        px=[(x,y) for y in range(16) for x in range(16) if im.getpixel((x,y))[3]]
        cx=sum(p[0] for p in px)//len(px); cy=sum(p[1] for p in px)//len(px)
        for q in [(cx,cy),(cx,cy-1)]: im.putpixel(q,sh(g,1))
        save(im,A+f'textures/item/{n}_{part}.png')
for t in ('pickaxe','axe'):
    save(recolor(f'item/netherite_{t}.png',(50,58,70),(215,225,240)),A+f'textures/item/dragonsteel_{t}.png')
for t in ('pickaxe','axe','shovel','hoe'):
    save(recolor(f'item/netherite_{t}.png',(90,75,60),(240,232,205)),A+f'textures/item/dragonbone_{t}.png')
# weapons: real 3D models. palette columns: 0 blade, 4 edge, 8 grip, 12 gem
def box(x1,y1,z1,x2,y2,z2,c,t='#p'):
    u={'b':0,'e':4,'g':8,'j':12}[c]
    uv=[0,0,16,16] if t=='#f' else [u,0,u+4,16]
    return {'from':[x1,y1,z1],'to':[x2,y2,z2],'faces':{k:{'uv':uv,'texture':t} for k in ('north','south','east','west','up','down')}}
def hilt(top,c='g'): return [box(7.25,0,7.25,8.75,top,8.75,c),box(6.75,-1.5,6.75,9.25,0,9.25,'j')]
def weapon(n,els,blade,edge,grip,gem,scale=1.0):
    strip=Image.new('RGBA',(16,16*16))
    for f in range(16):
        for y in range(16):
            for x in range(16):
                col=x//4; k=1.12-((y+x%2)%5)*.07
                if col<2 and (y-f)%16<2: k+=.45          # travelling glint
                if col==3: k+=.35*math.sin(f/16*math.tau)  # pulsing gem
                strip.putpixel((x,f*16+y),sh([blade,edge,grip,gem][col],k))
    save(strip,A+f'textures/item/pal_{n}.png'); w(A+f'textures/item/pal_{n}.png.mcmeta',{'animation':{'frametime':2,'interpolate':True}})
    w(A+f'models/item/{n}.json',{'textures':{'p':f'dragonfall:item/pal_{n}','f':'dragonfall:item/flame','particle':f'dragonfall:item/pal_{n}'},'elements':els,
      'display':{'thirdperson_righthand':{'translation':[0,3,0.5],'scale':[scale*.8]*3},
        'thirdperson_lefthand':{'translation':[0,3,0.5],'scale':[scale*.8]*3},
        'firstperson_righthand':{'rotation':[0,-90,20],'translation':[1,2,1],'scale':[scale*.6]*3},
        'firstperson_lefthand':{'rotation':[0,90,-20],'translation':[1,2,1],'scale':[scale*.6]*3},
        'gui':{'rotation':[0,0,-45],'translation':[-1,-1,0],'scale':[.55]*3},
        'ground':{'scale':[.5]*3},'fixed':{'rotation':[0,0,-45],'scale':[.6]*3}}})
fl=[]
for y,sx in [(8,-1),(11,1),(14,-1),(17,1),(20,-1)]:
    fl.append(box(8+sx*1.4-0.7,y,7.9,8+sx*1.4+0.7,y+3,8.1,'j','#f'))
weapon('dragonbone_sword',hilt(5)+[box(4.5,5,7,11.5,6.5,9,'g'),box(6.75,6.5,7.5,9.25,21,8.5,'b'),box(7.5,21,7.6,8.5,24,8.4,'e')]+[box(9.25,y,7.6,10.25,y+1,8.4,'e') for y in (9,13,17)],(225,215,185),(245,240,215),(95,75,55),(170,45,35))
weapon('ember_sword',hilt(5)+[box(4,5,7,12,6.5,9,'e'),box(4,6.5,7.5,5,9,8.5,'e'),box(11,6.5,7.5,12,9,8.5,'e'),box(6.75,6.5,7.5,9.25,22,8.5,'b'),box(7.6,8,7.4,8.4,21,8.6,'j'),box(7.5,22,7.6,8.5,24.5,8.4,'b')]+fl,(55,30,35),(185,70,25),(40,28,28),(255,150,20))
weapon('frost_spear',[box(7.4,-10,7.4,8.6,19,8.6,'g'),box(6.5,18,6.5,9.5,19.5,9.5,'e'),box(6,19.5,7.4,10,24,8.6,'b'),box(7,24,7.5,9,28,8.5,'b'),box(7.5,28,7.6,8.5,30,8.4,'e'),box(5,18,7.6,6,23,8.4,'j'),box(10,18,7.6,11,23,8.4,'j')],(150,215,245),(235,250,255),(60,90,130),(90,230,255))
weapon('storm_daggers',[box(4.4,2,7.4,5.6,7,8.6,'g'),box(3.5,7,7.2,6.5,8,8.8,'j'),box(4,8,7.6,6,15,8.4,'b'),box(4.5,15,7.7,5.5,17,8.3,'e'),
    box(10.4,0,7.4,11.6,5,8.6,'g'),box(9.5,5,7.2,12.5,6,8.8,'j'),box(10,6,7.6,12,13,8.4,'b'),box(10.5,13,7.7,11.5,15,8.3,'e')],(120,100,190),(220,200,255),(40,32,60),(220,140,255))
weapon('moss_hammer',hilt(17)+[box(3,16,5,13,23,11,'b'),box(2,17,6,3,22,10,'e'),box(13,17,6,14,22,10,'e'),box(5,23,6,9,24,9,'j'),box(10,14,10,11,17,11,'j'),box(6,18,4.5,10,21,11.5,'e')],(105,110,95),(150,155,135),(90,65,40),(120,190,60),1.1)
weapon('dragonbone_greatsword',hilt(7)+[box(3,7,6.5,13,9,9.5,'g'),box(7,7.5,6,9,8.8,10,'j'),box(5.5,9,7.3,10.5,25,8.7,'b'),box(6.5,25,7.4,9.5,28,8.6,'e'),box(7.5,28,7.5,8.5,30,8.5,'e')]+[box(10.5,y,7.5,12,y+2,8.5,'e') for y in (11,16,21)]+[box(4,y,7.5,5.5,y+2,8.5,'e') for y in (13,18)],(215,205,175),(240,232,205),(80,60,45),(170,45,35),1.15)
weapon('sand_khopesh',hilt(6)+[box(4.5,6,7,11.5,7.5,9,'j'),box(7,7.5,7.5,9,14,8.5,'b'),box(8,13,7.5,11,16,8.5,'b'),box(10,16,7.5,13,21,8.5,'b'),box(8,21,7.5,12,24,8.5,'b'),box(13,16,7.6,14,21,8.4,'e')],(196,156,90),(255,235,170),(90,60,35),(70,200,200))
weapon('tide_trident',[box(7.4,-10,7.4,8.6,20,8.6,'g'),box(3,20,7,13,22,9,'e'),box(7.3,22,7.5,8.7,31,8.5,'b'),box(3,22,7.5,4.4,28,8.5,'b'),box(11.6,22,7.5,13,28,8.5,'b'),box(6.5,18,6.5,9.5,20,9.5,'j')],(60,170,160),(200,255,240),(20,70,90),(90,255,220))
weapon('void_scythe',[box(7.3,-6,7.3,8.7,26,8.7,'g'),box(8,24,7.4,13,27,8.6,'b'),box(13,22,7.5,17,25,8.5,'b'),box(17,18,7.6,19,23,8.4,'e'),box(8,23,7.6,13,24,8.4,'j'),box(5,24,7.5,7.3,26,8.5,'e'),box(6.5,16,6.5,9.5,18,9.5,'j')],(60,35,85),(215,130,255),(30,20,40),(245,70,255),1.1)
weapon('dragonsteel_sword',hilt(6)+[box(3.5,6,6.8,12.5,8,9.2,'e'),box(6.5,8,7.3,9.5,25,8.7,'b'),box(7.25,25,7.5,8.75,28,8.5,'e'),box(7.7,9,7.1,8.3,22,8.9,'j')],(160,172,190),(235,242,255),(45,40,50),(255,90,60),1.1)
strip=Image.new('RGBA',(16,128)); r=random.Random(3)
for f in range(8):
    for x in range(16):
        h=r.randint(5,15)
        for y in range(16-h,16):
            t=(15-y)/h
            strip.putpixel((x,f*16+y),(255,int(235-190*t),int(90*(1-t)),int(255*(1-t*t*.7))))
save(strip,A+'textures/item/flame.png'); w(A+'textures/item/flame.png.mcmeta',{'animation':{'frametime':2,'interpolate':True}})
# small items: distinct shapes
def icon(n,draw,anim=False):
    s=Image.new('RGBA',(16,16)); draw(ImageDraw.Draw(s)); save(s,A+f'textures/item/{n}.png')
icon('wolf_fang',lambda d:(d.polygon([(4,3),(11,3),(9,9),(12,14),(7,10)],fill=(235,225,200,255)),d.line([(4,3),(11,3)],fill=(255,110,20,255),width=2)))
icon('deer_antler',lambda d:[d.line(l,fill=(200,240,255,255),width=2) for l in ([(7,14),(8,3)],[(8,9),(3,4)],[(8,7),(13,3)],[(5,6),(5,2)])])
icon('ram_horn',lambda d:(d.arc([3,2,13,13],90,350,fill=(190,170,230,255),width=3),d.point([(8,12),(12,6)],fill=(255,220,255,255))))
icon('ox_hide',lambda d:(d.polygon([(2,3),(13,2),(12,13),(3,14)],fill=(110,85,55,255)),[d.rectangle([p,(p[0]+2,p[1]+1)],fill=(100,160,55,255)) for p in [(3,3),(8,5),(5,9)]]))
icon('glow_dust',lambda d:[d.ellipse([x,y,x+s,y+s],fill=c) for x,y,s,c in [(4,9,4,(160,230,50,255)),(8,7,4,(210,255,100,255)),(7,11,3,(120,190,40,255)),(5,3,1,(240,255,180,255)),(11,3,1,(240,255,180,255))]])
def ring(c,g): return lambda d:(d.ellipse([3,5,12,14],outline=c+(255,),width=2),d.polygon([(8,1),(11,4),(8,7),(5,4)],fill=g+(255,)),d.point((7,3),fill=(255,255,255,255)))
def amulet(c,g): return lambda d:(d.arc([3,0,12,11],180,360,fill=c+(255,)),d.line([(3,5),(8,10),(12,5)],fill=c+(255,)),d.ellipse([5,8,11,14],fill=g+(255,),outline=c+(255,)),d.point((7,10),fill=(255,255,255,255)))
icon('ember_ring',ring((210,160,60),(255,100,20))); icon('frost_amulet',amulet((180,190,205),(90,220,255)))
icon('storm_charm',amulet((120,110,150),(200,110,255))); icon('moss_charm',ring((120,90,55),(140,220,60))); icon('glow_pendant',amulet((200,170,80),(220,255,110)))
icon('dragon_jerky',lambda d:(d.polygon([(2,9),(9,3),(14,6),(7,13)],fill=(130,50,35,255),outline=(70,25,20,255)),d.line([(5,9),(10,5)],fill=(190,110,80,255))))
icon('moss_stew',lambda d:(d.pieslice([2,3,13,14],0,180,fill=(120,80,45,255)),d.ellipse([2,6,13,10],fill=(110,150,55,255)),d.point([(5,8),(9,7),(10,9)],fill=(210,80,50,255))))
icon('fire_pepper',lambda d:(d.polygon([(10,4),(13,6),(8,13),(3,14),(7,10)],fill=(220,50,20,255)),d.line([(11,4),(12,1)],fill=(70,130,40,255),width=2),d.point((10,7),fill=(255,190,60,255))))
# creatures
CR={'fire_wolf':((55,38,36),(255,110,20),(255,190,40),8,100),'snow_deer':((150,180,200),(225,248,255),(70,200,255),8,100),
 'mountain_ram':((95,90,120),(210,190,120),(220,140,255),6,60),'moss_ox':((95,75,55),(95,150,55),(230,255,120),6,60),'glow_moth':((150,135,95),(215,255,110),(255,255,200),4,8),
 'sand_jackal':((205,170,110),(80,55,40),(255,210,60),8,100),'void_stalker':((30,22,42),(215,70,255),(255,120,255),8,100),
 'ash_boar':((75,66,66),(230,215,190),(255,90,30),8,100),'tide_turtle':((65,135,110),(40,85,85),(255,230,120),8,100),
 'crystal_fox':((225,235,250),(130,210,255),(120,120,255),8,100)}
for n,(c,acc,eye,_,_) in CR.items():
    r=random.Random(n)
    im=Image.new('RGBA',(64,64))
    for y in range(64):
        for x in range(64):
            f=r.uniform(.85,1.12)*(0.9 if (x+y//2)%5==0 else 1)
            im.putpixel((x,y),sh(acc if y>=40 else c,f))
    d=ImageDraw.Draw(im)
    if n=='glow_moth':
        for cx in (10,20,27): d.ellipse([cx,50,cx+3,54],fill=sh(c,.8))
        for q in [(4,27),(7,27)]: d.point(q,fill=sh((20,15,10),1))
    else:   # eyes on the head's front face, nose on the snout
        for ex in (8,11): d.point((ex,32),fill=sh(eye,1)); d.point((ex,33),fill=sh((15,10,10),1))
        d.rectangle([44,0,56,3],fill=sh(c,.6))
    save(im,A+f'textures/entity/{n}.png')
    s=Image.new('RGBA',(16,16)); d=ImageDraw.Draw(s); d.ellipse([3,1,12,15],fill=sh(c,1),outline=sh(c,.5))
    for pt in [(6,4),(9,7),(5,10),(10,11),(7,13)]: d.rectangle([pt,(pt[0]+1,pt[1]+1)],fill=sh(acc,1))
    save(s,A+f'textures/item/{n}_spawn_egg.png')
# plants
PL={'fire_flower':((255,120,20),(90,40,30)),'ice_crystal':((140,230,255),(220,250,255)),'purple_reed':((200,130,255),(90,80,120)),'glow_mushroom':((215,255,100),(200,190,160)),
 'sun_bloom':((255,215,80),(150,130,60)),'sea_lantern_kelp':((110,255,215),(30,110,80)),'void_bloom':((225,90,255),(60,30,80))}
for n,(c,stem) in PL.items():
    s=Image.new('RGBA',(16,16)); d=ImageDraw.Draw(s)
    if n=='sea_lantern_kelp':
        for y in range(15,2,-1): d.point((8+int(2*math.sin(y/2)),y),fill=sh(stem,1))
        for q in [(5,4),(10,8),(6,11)]: d.ellipse([q[0],q[1],q[0]+2,q[1]+2],fill=sh(c,1))
    elif n=='ice_crystal':
        for x,h in [(4,7),(8,13),(11,9)]: d.polygon([(x-1,15),(x-1,15-h+2),(x,15-h),(x+1,15-h+2),(x+1,15)],fill=sh(c,1),outline=sh(stem,1))
    elif n=='purple_reed':
        for x,h in [(4,9),(8,14),(11,11)]: d.line([(x,15),(x+1,15-h)],fill=sh(stem,1)); d.rectangle([x,15-h,x+1,17-h],fill=sh(c,1))
    elif n=='glow_mushroom':
        d.rectangle([7,9,8,15],fill=sh(stem,1)); d.pieslice([2,5,13,15],180,360,fill=sh(c,1)); d.point([(5,8),(9,7),(11,9)],fill=(255,255,255,255))
    else:
        d.line([(8,15),(8,8)],fill=sh(stem,1),width=2)
        for q in [(5,6),(11,6),(8,3),(8,9)]: d.ellipse([q[0]-2,q[1]-2,q[0]+2,q[1]+2],fill=sh(c,1))
        d.ellipse([6,4,10,8],fill=(255,230,120,255))
    save(s,A+f'textures/block/{n}.png'); save(s,A+f'textures/item/{n}.png')
    w(A+f'blockstates/{n}.json',{'variants':{'':{'model':f'dragonfall:block/{n}'}}})
    w(A+f'models/block/{n}.json',{'parent':'minecraft:block/cross','textures':{'cross':f'dragonfall:block/{n}'}})
    w(D+f'loot_table/blocks/{n}.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':f'dragonfall:{n}'}]}]})
    w(D+f'worldgen/feature/{n}.json',{'type':'minecraft:simple_block','to_place':f'dragonfall:{n}'})
    w(D+f'worldgen/placed_feature/{n}.json',{'feature':f'dragonfall:{n}','placement':[{'type':'minecraft:rarity_filter','chance':3},{'type':'minecraft:in_square'},
      {'type':'minecraft:heightmap','heightmap':'MOTION_BLOCKING'},{'type':'minecraft:biome'},{'type':'minecraft:count','count':24},
      {'type':'minecraft:offset',**{k:{'type':'minecraft:trapezoid','min':-m,'max':m,'plateau':0} for k,m in (('x',6),('y',2),('z',6))}},
      {'type':'minecraft:block_predicate_filter','predicate':{'type':'minecraft:all_of','predicates':[{'type':'minecraft:matching_block_tag','tag':'minecraft:air'},{'type':'minecraft:solid','offset':[0,-1,0]}]}}]})
# biomes: built on the vanilla neighbour so terrain and trees blend
MB='../mc_data/data/minecraft/worldgen/biome/'
BI={'ashlands':('savanna','#c9764a','#8a4a36','#8d7a4a','ember','fire_flower',[('fire_wolf',30,2)],'ember'),
 'frost_forest':('snowy_taiga','#9fd4ff','#d6efff','#a9d8cf','frost','ice_crystal',[('snow_deer',14,3)],'frost'),
 'storm_hills':('windswept_hills','#6a6590','#8a84a8','#7c9a86','storm','purple_reed',[('mountain_ram',14,3)],'storm'),
 'moss_forest':('dark_forest','#8fc7a0','#8fb58a','#5f9e3c','moss','glow_mushroom',[('moss_ox',12,2),('glow_moth',20,4)],'moss'),
 'scorched_dunes':('desert','#f2c879','#e8b36a','#c2a85a','sand','sun_bloom',[('sand_jackal',30,3),('ash_boar',15,2)],'sand'),
 'tide_marsh':('swamp','#6fc4c0','#8fc9bd','#4f8f62','tide','sea_lantern_kelp',[('tide_turtle',14,2),('crystal_fox',4,2)],'tide'),
 'void_wastes':('badlands','#3a1d55','#54306b','#6b4a7a','void','void_bloom',[('void_stalker',30,2),('crystal_fox',8,2)],'void')}
for n,(src,sky,fog,grass,glow,plant,mobs,drag) in BI.items():
    b=json.load(open(MB+src+'.json'))
    at=b['attributes']; at['minecraft:visual/sky_color']=sky; at['minecraft:visual/fog_color']=fog
    at['minecraft:visual/ambient_particles']={'modifier':'append','argument':[{'particle':{'type':f'dragonfall:{glow}_glow'},'probability':0.002}]}
    sp=at['minecraft:gameplay/natural_mob_spawns']['argument']['spawns_by_category']
    for m,wt,c in mobs: sp.setdefault('monster' if m in ('fire_wolf','sand_jackal','void_stalker','ash_boar') else 'creature',[]).append({'type':f'dragonfall:{m}','count':c,'weight':wt})
    sp.setdefault('creature',[]).append({'type':f'dragonfall:{drag}_dragon','count':1,'weight':5})
    while len(b['features'])<10: b['features'].append([])
    b['features'][6]+=['dragonfall:ore_silver','dragonfall:ore_sapphire']
    b['effects'].update({'grass_color':grass,'foliage_color':grass}); b['effects'].pop('grass_color_modifier',None)
    while len(b['features'])<10: b['features'].append([])
    b['features'][9].append(f'dragonfall:{plant}')
    w(D+f'worldgen/biome/{n}.json',b)
w(R+'data/minecraft/tags/worldgen/biome/is_overworld.json',{'values':[f'dragonfall:{n}' for n in BI]})
# items, lang, recipes, tags
for name,n2 in [('ember_heart',0)]: pass
def heart(c,g): return lambda d:(d.polygon([(2,6),(5,3),(8,5),(11,3),(14,6),(8,14)],fill=sh(c,1),outline=sh(c,.5)),d.line([(5,6),(8,9),(7,11)],fill=sh(g,1)))
for n,(c,m,h,g) in P.items(): icon(f'{n}_heart',heart(c,g))
def ingot(c): return lambda d:(d.polygon([(1,10),(9,4),(15,7),(7,13)],fill=sh(c,1),outline=sh(c,.5)),d.line([(3,10),(9,6)],fill=sh(c,1.5)))
def meat(c): return lambda d:(d.ellipse([2,4,13,13],fill=sh(c,1),outline=sh(c,.55)),d.arc([4,6,11,11],30,200,fill=sh(c,1.5)))
icon('dragonsteel_ingot',ingot((150,165,185))); icon('silver_ingot',ingot((205,220,230)))
icon('dragon_flesh',meat((170,55,70))); icon('cooked_dragon_flesh',meat((130,75,40)))
icon('dragon_meal',lambda d:(d.ellipse([2,7,13,14],fill=(120,70,45,255)),d.line([(5,9),(11,3)],fill=(235,228,200,255),width=2),d.point([(5,11),(9,10),(10,12)],fill=(200,60,60,255))))
icon('dragon_skull',lambda d:(d.polygon([(3,4),(12,4),(13,9),(10,10),(9,14),(6,14),(5,10),(2,9)],fill=(228,218,190,255),outline=(90,80,60,255)),d.rectangle([4,6,5,8],fill=(30,20,20,255)),d.rectangle([10,6,11,8],fill=(30,20,20,255)),d.line([(3,4),(1,1)],fill=(228,218,190,255)),d.line([(12,4),(14,1)],fill=(228,218,190,255))))
icon('dragon_staff',lambda d:(d.line([(3,14),(10,5)],fill=(110,80,50,255),width=2),d.ellipse([9,1,14,6],fill=(255,190,60,255),outline=(140,90,20,255))))
icon('dragon_flute',lambda d:(d.line([(2,13),(13,2)],fill=(225,215,180,255),width=3),d.point([(5,10),(7,8),(9,6)],fill=(60,40,30,255))))
icon('sapphire',lambda d:(d.polygon([(4,4),(11,4),(14,8),(8,14),(2,8)],fill=(50,100,220,255),outline=(20,40,110,255)),d.line([(5,6),(10,6)],fill=(160,210,255,255))))
icon('jackal_pelt',meat((200,165,105))); icon('stalker_claw',lambda d:d.arc([1,3,12,16],200,340,fill=(215,90,255,255),width=3))
icon('boar_tusk',lambda d:d.arc([2,1,15,14],70,200,fill=(232,220,190,255),width=3)); icon('turtle_shell',lambda d:(d.pieslice([2,3,13,16],180,360,fill=(55,125,95,255),outline=(25,65,50,255)),d.line([(8,4),(8,9)],fill=(25,65,50,255))))
icon('crystal_shard',lambda d:d.polygon([(9,1),(12,6),(7,15),(5,9)],fill=(140,215,255,255),outline=(60,110,190,255)))
# blocks
BLK={'dragonbone_block':((222,212,180),None),'treasure_pile':((225,175,45),(255,245,180)),'silver_ore':((125,125,125),(225,235,245)),
 'sapphire_ore':((125,125,125),(60,120,240)),'dragonsteel_block':((120,135,155),(235,242,255))}
for n,(c,m,h,g) in P.items(): BLK[f'{n}_scale_block']=(c,g)
for n,(c,g) in BLK.items():
    r=random.Random(n); frames=8 if n=='treasure_pile' or n.endswith('scale_block') else 1
    im=Image.new('RGBA',(16,16*frames)); base={}
    for y in range(16):
        for x in range(16):
            f=r.uniform(.86,1.12)
            if n.endswith('scale_block'): f*=.65 if y%4==3 or (x+(y//4)*3)%6==0 else 1.15 if y%4==0 else 1
            if n=='dragonbone_block': f*=.75 if x in (0,5,11) else 1.05
            base[x,y]=sh(c,f)
    spots=[(r.randint(2,13),r.randint(2,13)) for _ in range(7)] if g else []
    for fr in range(frames):
        for (x,y),v in base.items(): im.putpixel((x,fr*16+y),v)
        for i,(x,y) in enumerate(spots):
            k=1+.3*math.sin((fr/8+i/7)*math.tau) if frames>1 else 1
            for px,py in ((x,y),(x+1,y),(x,y+1)): im.putpixel((px,fr*16+py),sh(g,k))
    save(im,A+f'textures/block/{n}.png')
    if frames>1: w(A+f'textures/block/{n}.png.mcmeta',{'animation':{'frametime':4,'interpolate':True}})
    w(A+f'blockstates/{n}.json',{'variants':{'':{'model':f'dragonfall:block/{n}'}}})
    w(A+f'models/block/{n}.json',{'parent':'minecraft:block/cube_all','textures':{'all':f'dragonfall:block/{n}'}})
    w(A+f'items/{n}.json',{'model':{'type':'minecraft:model','model':f'dragonfall:block/{n}'}})
    def pool(item,lo=1,hi=1,chance=None):
        p={'rolls':1,'entries':[{'type':'minecraft:item','name':item,'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':lo,'max':hi}}]}]}
        if chance: p['conditions']=[{'condition':'minecraft:random_chance','chance':chance}]
        return p
    drops=([pool('minecraft:gold_nugget',4,14),pool('minecraft:iron_ingot',1,3,.5),pool('minecraft:emerald',1,2,.3),pool('dragonfall:sapphire',1,1,.2),pool('minecraft:diamond',1,1,.08)] if n=='treasure_pile'
        else [pool('dragonfall:sapphire')] if n=='sapphire_ore' else [pool('dragonfall:'+n)])
    w(D+f'loot_table/blocks/{n}.json',{'type':'minecraft:block','pools':drops})
# incubator: a stone basin that shows its fuel glow, the egg, and cracks as it gets ready
def flat(n,c,speck=None,seed=0):
    r=random.Random(seed or n); im=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16): im.putpixel((x,y),sh(speck if speck and r.random()<.14 else c,r.uniform(.85,1.12)))
    save(im,A+f'textures/block/{n}.png')
flat('incubator_stone',(85,80,86)); flat('incubator_rim',(200,160,70)); flat('incubator_heat',(255,140,30),(255,230,110))
for i,(n,(c,m,h,g)) in enumerate(P.items()): flat(f'egg_{n}',c,g); 
flat('egg_crack',(255,250,215))
def cube(a,b,t): return {'from':a,'to':b,'faces':{f:{'texture':'#'+t} for f in ('north','south','east','west','up','down')}}
def bm(n,els,tx):
    w(A+f'models/block/{n}.json',{'parent':'minecraft:block/block','textures':{**{k:'dragonfall:block/'+v for k,v in tx.items()},'particle':'dragonfall:block/incubator_stone'},'elements':els})
bm('incubator',[cube([1,0,1],[15,3,15],'s'),cube([1,3,1],[15,8,3],'s'),cube([1,3,13],[15,8,15],'s'),cube([1,3,3],[3,8,13],'s'),cube([13,3,3],[15,8,13],'s'),
    cube([0,7,0],[16,9,2],'r'),cube([0,7,14],[16,9,16],'r'),cube([0,7,2],[2,9,14],'r'),cube([14,7,2],[16,9,14],'r')],{'s':'incubator_stone','r':'incubator_rim'})
bm('incubator_fuel',[cube([3,3,3],[13,4,13],'h')],{'h':'incubator_heat'})
parts=[{'apply':{'model':'dragonfall:block/incubator'}},{'when':{'fuel':'|'.join(map(str,range(1,11)))},'apply':{'model':'dragonfall:block/incubator_fuel'}}]
egg_shape=[cube([5.5,4,5.5],[10.5,6,10.5],'e'),cube([4.5,6,4.5],[11.5,11,11.5],'e'),cube([5.5,11,5.5],[10.5,13.5,10.5],'e'),cube([6.5,13.5,6.5],[9.5,15,9.5],'e')]
for i,n in enumerate(P):
    bm(f'incubator_egg_{n}',egg_shape,{'e':f'egg_{n}'}); parts.append({'when':{'egg':str(i+1)},'apply':{'model':f'dragonfall:block/incubator_egg_{n}'}})
bm('incubator_cracks',[cube([4.4,8,6],[4.5,11,7],'c'),cube([4.4,7,8],[4.5,9,9],'c'),cube([8,7,4.4],[9,11,4.5],'c'),cube([11.5,8,8],[11.6,10,10],'c'),cube([6,9,11.5],[8,10,11.6],'c')],{'c':'egg_crack'})
parts.append({'when':{'progress':'7|8|9|10','egg':'|'.join(map(str,range(1,len(P)+1)))},'apply':{'model':'dragonfall:block/incubator_cracks'}})
w(A+'blockstates/incubator.json',{'multipart':parts})
w(A+'items/incubator.json',{'model':{'type':'minecraft:model','model':'dragonfall:block/incubator'}})
w(D+'loot_table/blocks/incubator.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'dragonfall:incubator'}]}]})
BLOCKS=list(BLK)+['incubator']
w(R+'data/minecraft/tags/block/mineable/pickaxe.json',{'values':['dragonfall:'+n for n in BLOCKS]})
rep={'predicate_type':'minecraft:tag_match','tag':'minecraft:stone_ore_replaceables'}
for n,size,count,top in (('silver',8,9,64),('sapphire',4,5,32)):
    w(D+f'worldgen/feature/ore_{n}.json',{'type':'minecraft:ore','discard_chance_on_air_exposure':0.0,'size':size,'targets':[{'state':f'dragonfall:{n}_ore','target':rep}]})
    w(D+f'worldgen/placed_feature/ore_{n}.json',{'feature':f'dragonfall:ore_{n}','placement':[{'type':'minecraft:count','count':count},{'type':'minecraft:in_square'},
      {'type':'minecraft:height_range','height':{'type':'minecraft:uniform','min_inclusive':{'above_bottom':0},'max_inclusive':{'absolute':top}}},{'type':'minecraft:biome'}]})
ARM=[f'{n}_{p}' for n in SETS for p in ('helmet','plate','leggings','boots')]
WP=['sand_khopesh','tide_trident','void_scythe','dragonsteel_sword','dragonbone_sword','ember_sword','frost_spear','storm_daggers','moss_hammer','dragonbone_greatsword']
TOOLS=['dragonbone_'+t for t in ('pickaxe','axe','shovel','hoe')]+['dragonsteel_pickaxe','dragonsteel_axe']
FLAT=['wolf_fang','deer_antler','ram_horn','ox_hide','glow_dust','ember_ring','frost_amulet','storm_charm','moss_charm','glow_pendant','dragon_jerky','moss_stew','fire_pepper','dragonbone','dragon_flesh','cooked_dragon_flesh','dragon_skull','dragonsteel_ingot','sapphire','silver_ingot','jackal_pelt',
 'stalker_claw','boar_tusk','turtle_shell','crystal_shard','dragon_meal','dragon_staff','dragon_flute']+[f'{n}_heart' for n in P]
items=ARM+WP+TOOLS+FLAT+list(PL)+[f'{n}_spawn_egg' for n in CR]+[f'{n}_{k}' for n in P for k in('scale','dragon_spawn_egg','dragon_egg')]
lang={'itemGroup.dragonfall':'Dragonfall','key.dragonfall.ability':'Armor Set Ability','key.dragonfall.breath':'Dragon Breath (mounted)',
 'dragonfall.command.0':'Your dragon will wander','dragonfall.command.1':'Your dragon sits','dragonfall.command.2':'Your dragon follows you',
 'dragonfall.info':'Stage %s (%s days)  Health %s/%s  Fed %s%%','dragonfall.too_young':'Too young to ride (needs stage 3)',
 'dragonfall.needs_fuel':'Egg placed. Fuel it with %s','dragonfall.incubating':'Incubating: %s%%  (fuel left: %s)','dragonfall.called':'%s dragon(s) answer your flute'}
for i in items:
    w(A+f'items/{i}.json',{'model':{'type':'minecraft:model','model':f'dragonfall:item/{i}'}})
    if i not in WP: w(A+f'models/item/{i}.json',{'parent':'minecraft:item/'+('handheld' if i in TOOLS else 'generated'),'textures':{'layer0':f'dragonfall:item/{i}'}})
    lang[f'item.dragonfall.{i}']=i.replace('_',' ').title()
for i in BLOCKS: lang[f'block.dragonfall.{i}']=i.replace('_',' ').title()
for i in PL: lang[f'block.dragonfall.{i}']=i.replace('_',' ').title()
for n in P: lang[f'entity.dragonfall.{n}_dragon']=n.title()+' Dragon'
for n in CR: lang[f'entity.dragonfall.{n}']=n.replace('_',' ').title()
for n in BI: lang[f'biome.dragonfall.{n}']=n.replace('_',' ').title()
w(A+'lang/en_us.json',lang)
def full(i): return i if ':' in i else 'dragonfall:'+i
def recipe(name,pattern,key,count=1):
    w(D+f'recipe/{name}.json',{'type':'minecraft:crafting_shaped','category':'equipment','pattern':pattern,'key':{k:full(v) for k,v in key.items()},'result':{'id':full(name),'count':count}})
MATS={'dragonbone':'dragonbone','ashen':'ember_scale','frost':'frost_scale','storm':'storm_scale','moss':'moss_scale','sand':'sand_scale','tide':'tide_scale','void':'void_scale','dragonsteel':'dragonsteel_ingot'}
for n,m in MATS.items():
    for part,pat in (('helmet',['###','# #']),('plate',['# #','###','###']),('leggings',['###','# #','# #']),('boots',['# #','# #'])):
        recipe(f'{n}_{part}',pat,{'#':m})
    w(D+f'tags/item/repairs_{n}.json',{'values':[full(m)]})
S={'S':'minecraft:stick','B':'dragonbone'}
recipe('dragonbone_sword',['B','B','S'],S)
recipe('ember_sword',['E','E','D'],{'E':'ember_scale','D':'dragonbone_sword'})
recipe('frost_spear',['  F',' B ','B  '],{'F':'frost_scale','B':'dragonbone'})
recipe('storm_daggers',['T T','B B'],{'T':'storm_scale','B':'dragonbone'})
recipe('moss_hammer',['MMM','MBM',' B '],{'M':'moss_scale','B':'dragonbone'})
recipe('dragonbone_greatsword',[' B ','BBB',' S '],S)
for t,pat in (('pickaxe',['BBB',' S ',' S ']),('axe',['BB','BS',' S']),('shovel',['B','S','S']),('hoe',['BB',' S',' S'])): recipe('dragonbone_'+t,pat,S)
recipe('ember_ring',[' F ','G G',' G '],{'F':'wolf_fang','G':'minecraft:gold_ingot'})
recipe('frost_amulet',[' G ','G G',' A '],{'A':'deer_antler','G':'minecraft:iron_ingot'})
recipe('storm_charm',[' G ','G G',' H '],{'H':'ram_horn','G':'minecraft:copper_ingot'})
recipe('moss_charm',[' H ','H H',' E '],{'H':'ox_hide','E':'minecraft:emerald'})
recipe('glow_pendant',[' G ','GDG',' D '],{'D':'glow_dust','G':'minecraft:gold_ingot'})
recipe('dragon_jerky',['BD'],{'B':'minecraft:cooked_beef','D':'fire_pepper'},2)
recipe('moss_stew',['CM',' W'],{'C':'glow_mushroom','M':'minecraft:brown_mushroom','W':'minecraft:bowl'})
recipe('fire_pepper',['EE'],{'E':'fire_flower'})
recipe('sand_khopesh',['SS',' S',' D'],{'S':'sand_scale','D':'dragonbone'})
recipe('tide_trident',['TTT',' B ',' B '],{'T':'tide_scale','B':'dragonbone'})
recipe('void_scythe',['VVH',' B ',' B '],{'V':'void_scale','H':'void_heart','B':'dragonbone'})
recipe('dragonsteel_sword',['I','I','B'],{'I':'dragonsteel_ingot','B':'dragonbone'})
recipe('dragonsteel_pickaxe',['III',' B ',' B '],{'I':'dragonsteel_ingot','B':'dragonbone'})
recipe('dragonsteel_axe',['II','IB',' B'],{'I':'dragonsteel_ingot','B':'dragonbone'})
recipe('incubator',['G G','S S','SSS'],{'G':'minecraft:gold_ingot','S':'minecraft:cobblestone'})
recipe('dragon_meal',['BF','FB'],{'B':'dragonbone','F':'minecraft:beef'},2)
recipe('dragon_staff',['  G',' B ','B  '],{'G':'minecraft:gold_ingot','B':'dragonbone'})
recipe('dragon_flute',['B  ',' I ','  B'],{'I':'minecraft:iron_ingot','B':'dragonbone'})
recipe('dragonsteel_ingot',['SFS','FIF','SFS'],{'S':'silver_ingot','F':'dragon_flesh','I':'minecraft:iron_block'},4)
for a,b in (('dragonbone_block','dragonbone'),('dragonsteel_block','dragonsteel_ingot'))+tuple((f'{n}_scale_block',f'{n}_scale') for n in P):
    recipe(a,['###','###','###'],{'#':b})
def smelt(n,i,o): w(D+f'recipe/{n}.json',{'type':'minecraft:smelting','cookingtime':200,'experience':0.7,'ingredient':i,'result':{'id':o}})
smelt('cooked_dragon_flesh','dragonfall:dragon_flesh','dragonfall:cooked_dragon_flesh')
smelt('silver_ingot','dragonfall:silver_ore','dragonfall:silver_ingot')
def tag(n,v): w(R+f'data/minecraft/tags/item/{n}.json',{'values':[full(i) for i in v]})
tag('swords',WP)
for t,n in (('pickaxes','pickaxe'),('axes','axe'),('shovels','shovel'),('hoes','hoe')): tag(t,['dragonbone_'+n]+(['dragonsteel_'+n] if n in ('pickaxe','axe') else []))
for t,p in (('head_armor','helmet'),('chest_armor','plate'),('leg_armor','leggings'),('foot_armor','boots')): tag(t,[f'{n}_{p}' for n in SETS])
DROP={'fire_wolf':'wolf_fang','snow_deer':'deer_antler','mountain_ram':'ram_horn','moss_ox':'ox_hide','glow_moth':'glow_dust','sand_jackal':'jackal_pelt','void_stalker':'stalker_claw','ash_boar':'boar_tusk','tide_turtle':'turtle_shell','crystal_fox':'crystal_shard'}
for m,it in DROP.items():
    w(D+f'loot_table/entities/{m}.json',{'type':'minecraft:entity','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':full(it),'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':1,'max':2}}]}]}]})
m=json.load(open(R+'fabric.mod.json')) if os.path.exists(R+'fabric.mod.json') else None
m['mixins']=['dragonfall.mixins.json']; w(R+'fabric.mod.json',m)

for n,(c,m,h,gc) in P.items():
    s=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16):
            dx=(x-7.5)/(5.5 if y>8 else 4.5+y/8); dy=(y-8.5)/7
            if dx*dx+dy*dy<=1: s.putpixel((x,y),sh(c,1.35-(x+y)/32+(-.3 if (x+(y//3)*2)%4==0 or y%3==0 else 0)))
    d=ImageDraw.Draw(s); d.line([(6,5),(8,8),(7,10),(9,12)],fill=sh(gc,1))
    save(s,A+f'textures/item/{n}_dragon_egg.png')
