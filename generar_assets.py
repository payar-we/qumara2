import json,os,random
from PIL import Image
R='src/main/resources/assets/qumara/'
for d in ['geo','textures/entity','textures/item','models/item','lang']: os.makedirs(R+d,exist_ok=True)
# mosaicos 16x16: (base, lunares, cantidad, radio)
T=[('6a2fb0','3b1466',7,1),('c22a7c','8f1a58',6,1),('e8862a','f2b23c',8,1),('6e1230','8f1f45',6,1),
('e88aa8','f4b6c8',5,1),('efe6d8','cfc3b0',4,0),('68641e','50501a',10,1),('b7e447','8fbf2f',8,1),
('311c54','45296e',7,1),('221338','2c1a46',4,0),('f29a22','6a1a8a',5,2),('a18c7c','74142d',5,2),
('81203d','8f3d59',8,1),('8a1c8c','b23aa8',7,1),('8d63d6','6f49b4',6,1),('ff2020','ff2020',0,0)]
random.seed(7)
atlas=Image.new('RGBA',(64,64))
def rgb(h): return tuple(int(h[i:i+2],16) for i in (0,2,4))+(255,)
for n,(b,s,c,r) in enumerate(T):
    t=Image.new('RGBA',(16,16),rgb(b))
    for x in range(16):
        for y in range(16):
            k=random.randint(-9,9); t.putpixel((x,y),tuple(max(0,min(255,v+k)) for v in rgb(b)[:3])+(255,))
    for i in range(c):
        cx,cy=random.randint(2,13),random.randint(2,13)
        for dx in range(-r,r+1):
            for dy in range(-r,r+1):
                if abs(dx)+abs(dy)<=r: t.putpixel((cx+dx,cy+dy),rgb(s))
    if n==10:
        for i in range(16):
            for p in [(i,0),(i,15),(0,i),(15,i)]: t.putpixel(p,rgb('7a1230'))
    atlas.paste(t,((n%4)*16,(n//4)*16))
def uv(i): x,y=(i%4)*16,(i//4)*16; return [x,y,x+16,y+16,0]
def box(f,t,c,inner=None,rot=(0,0,0),o=None):
    faces=[uv(c) for _ in range(6)]
    if inner is not None: faces[inner[0]]=uv(inner[1])
    return {'f':f,'t':t,'o':o or [(a+b)/2 for a,b in zip(f,t)],'r':list(rot),'uv':faces}
def bone(n,o,cubes,p=0,r=(0,0,0)): return {'n':n,'o':o,'r':list(r),'p':p,'c':cubes}
def save(name,bones,anims=None):
    json.dump({'tw':64,'th':64,'bones':bones,'anims':anims or {}},open(R+'geo/'+name+'.json','w'))
    atlas.save(R+'textures/entity/'+name+'.png')
def track(keys): return {'rotation':[[t,x,y,z,1] for t,x,y,z in keys]}
def anim(length,loop,tr): return {'len':length,'loop':loop,'bones':{str(k):track(v) for k,v in tr.items()}}
# cuatro petalos con bisagra en la base: (nombre, eje, signo hacia fuera)
SIDES=[('n',0,-1),('s',0,1),('e',2,-1),('w',2,1)]
def petal(name,axis,sg,base,dist,tiers,color,inner,p):
    cubes=[];y=base
    for w,h in tiers:
        if axis==0:
            z=(-1 if name=='n' else 1)*dist
            cubes.append(box([-w/2,y,z-1.5],[w/2,y+h,z+1.5],color,(2 if name=='n' else 0,inner)))
        else:
            x=(1 if name=='e' else -1)*dist
            cubes.append(box([x-1.5,y,-w/2],[x+1.5,y+h,w/2],color,(3 if name=='e' else 1,inner)))
        y+=h
    piv=[0,base,(-dist if name=='n' else dist)] if axis==0 else [(dist if name=='e' else -dist),base,0]
    return bone(name,piv,cubes,p)
def turn(axis,sg,deg): return (sg*deg,0,0) if axis==0 else (0,0,sg*deg)
def poses(first,keys): return {first+i:[(t,*turn(a,s,d)) for t,d in keys] for i,(_,a,s) in enumerate(SIDES)}

# QUMARA (8 unidades = 1 bloque)
b=[bone('root',[0,0,0],[box([-6,0,-6],[6,14,6],6),box([-22,0,-3],[22,3,3],6),box([-3,0,-22],[3,3,22],6),
   box([-16,0,8],[-4,2,22],7),box([6,0,-22],[18,2,-10],7)],-1)]
b.append(bone('head',[0,14,0],[box([-10,14,-10],[10,22,10],1),box([-6,22,-6],[6,24,6],2),
   box([-4,23,-12],[4,25,-2],1)]+[box([x,22,-10],[x+2,26,-8],5) for x in (-9,-5,-1,3,7)]))
for n,a,s in SIDES: b.append(petal(n,a,s,16,11,[(20,9),(17,8),(12,7),(6,5)],0,1,1))
for side,x in (('claw_l',-12),('claw_r',12)):
    c=[box([x-2,14,-4],[x+2,30,0],6)]
    for k in (-4,0,4):
        c+=[box([x+k-1,28,-10],[x+k+1,31,-2],3),box([x+k-1,26,-15],[x+k+1,29,-10],3),box([x+k-1,23,-17],[x+k+1,27,-15],4)]
    b.append(bone(side,[x,14,-2],c))
q={**poses(2,[(0,-12),(9.5,-12),(10.2,75),(14,60)]),1:[(0,0,0,0),(10,0,0,0),(10.6,-18,0,0),(11.5,8,0,0),(14,0,0,0)]}
save('qumara',b,{'intro':anim(14,False,q),
 'idle':anim(3,True,{**poses(2,[(0,60),(1.5,52),(3,60)]),1:[(0,0,0,0),(1.5,6,0,0),(3,0,0,0)]}),
 'attack':anim(1.5,False,{**poses(2,[(0,60),(1.5,60)]),6:[(0,0,0,0),(.6,-35,0,0),(.8,55,0,0),(1.5,0,0,0)],7:[(0,0,0,0),(.6,-35,0,0),(.8,55,0,0),(1.5,0,0,0)]}),
 'death':anim(2.6,False,{**poses(2,[(0,60),(2.6,100)]),1:[(0,0,0,0),(2.6,75,0,20)]})})

# BULBA: cerrada = capullo de 5 pisos; abierta = petalos casi tumbados
def bulb(extra):
    b=[bone('root',[0,0,0],[box([-6,0,-6],[6,5,6],8),box([-22,0,-8],[-6,1,8],7),box([6,0,-8],[22,1,8],7),
        box([-18,0,-2],[-6,4,2],6),box([6,0,-2],[18,4,2],6),box([-2,0,-18],[2,4,-6],6),box([-2,0,6],[2,4,18],6)],-1)]
    for n,a,s in SIDES: b.append(petal(n,a,s,4,7,[(16,7),(14,6),(11,6),(8,5),(5,5)],8,9,0))
    return b
save('bulba',bulb(0),{'open':anim(.8,False,poses(1,[(0,-12),(.8,80)])),'close':anim(1.2,False,poses(1,[(0,80),(1.2,-12)]))})
save('bulbo',bulb(0),{'sleep':anim(2,True,poses(1,[(0,-12),(1,-9),(2,-12)]))})

# PIMPOLLO GRANDE: cubo naranja con lunares y tubo de petalos morados
tube=[box([-9,32,-9],[9,56,-6],13),box([-9,32,6],[9,56,9],13),box([-9,32,-6],[-6,56,6],13),box([6,32,-6],[9,56,6],13)]
save('pimpollo',[bone('root',[0,0,0],[box([-16,0,-16],[16,32,16],10)]+tube,-1,(0,0,6))])
small=[box([-6,3,-6],[6,13,6],11),box([-4,13,-4],[4,20,-2],12),box([-4,13,2],[4,20,4],12),box([-4,13,-2],[-2,20,2],12),box([2,13,-2],[4,20,2],12),box([-2,0,-2],[2,3,2],7)]
save('floral',[bone('root',[0,0,0],small,-1)])
save('bomba',[bone('root',[0,0,0],[box([-7,0,-7],[7,14,7],1),box([-2,14,-2],[2,17,2],7)],-1)])
save('azalea',[bone('root',[0,0,0],[box([-4,12,-2],[4,24,2],6)],-1),
 bone('head',[0,24,0],[box([-4,24,-4],[4,32,4],7),box([-5,29,-5],[5,34,5],14)]),
 bone('left_arm',[-6,22,0],[box([-8,12,-2],[-4,24,2],6)]),bone('right_arm',[6,22,0],[box([4,12,-2],[8,24,2],6)]),
 bone('left_leg',[-2,12,0],[box([-4,0,-2],[0,12,2],8)]),bone('right_leg',[2,12,0],[box([0,0,-2],[4,12,2],8)])])
atlas.crop((48,48,64,64)).save(R+'textures/entity/red.png')
atlas.crop((48,32,64,48)).save(R+'textures/item/pimpollo_floral.png')
atlas.resize((64,64)).crop((0,0,32,32)).save('src/main/resources/assets/qumara/icon.png')
json.dump({'parent':'minecraft:item/generated','textures':{'layer0':'qumara:item/pimpollo_floral'}},open(R+'models/item/pimpollo_floral.json','w'))
for e in ['bulbo','qumara','azalea','bulba']:
    json.dump({'parent':'minecraft:item/template_spawn_egg'},open(R+f'models/item/{e}_spawn_egg.json','w'))
L={'itemGroup.qumara':'Qumara','entity.qumara.qumara':'Qumara','entity.qumara.bulbo':'Bulbo','entity.qumara.bulba':'Bulba',
'entity.qumara.azalea':'Zombie Azalea','entity.qumara.pimpollo':'Pimpollo Grande','entity.qumara.floral':'Pimpollo Floral','entity.qumara.bomba':'Fruta explosiva',
'item.qumara.pimpollo_floral':'Pimpollo Floral','item.qumara.bulbo_spawn_egg':'Bulbo (inicia la pelea)','item.qumara.qumara_spawn_egg':'Qumara',
'item.qumara.azalea_spawn_egg':'Zombie Azalea','item.qumara.bulba_spawn_egg':'Bulba',
'qumara.aviso':'Cuando las Bulbas se cierren, golpéalas y lanza los Pimpollos Florales al Pimpollo Grande.',
'qumara.faltan':'Pimpollo Grande: %s','qumara.cuenta':'¡Lánzalo! Explota en %s','qumara.sin':'Los pimpollos explosivos aún no se generan','qumara.saltar':'Espacio para saltar'}
for lang in ('es_es','es_mx','en_us'): json.dump(L,open(R+f'lang/{lang}.json','w'),ensure_ascii=False,indent=1)
