"""Desenha a luva do veredito (joinha e nãozinho) que aparece na tela: textures/gui/mao_*.png."""
import numpy as np, math
from PIL import Image, ImageDraw, ImageFont
F=lambda t: ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",t)
def T(x,y,z): m=np.eye(4); m[:3,3]=(x,y,z); return m
def R(e,g):
    a=math.radians(g); c,s=math.cos(a),math.sin(a); m=np.eye(4); i,j={'x':(1,2),'y':(2,0),'z':(0,1)}[e]
    m[i,i]=c; m[j,j]=c; m[i,j]=-s; m[j,i]=s; return m
BR=(250,250,252); PUN=(214,48,52); BRA=(235,236,244)
class Cena:
    def __init__(s): s.b=[]; s.n=0
    def caixa(s,m,c,t,cor,macio=0,id=None):
        """caixa com centro c e tamanho t; macio = degrau nos cantos (cara de bloco arredondado)."""
        if id is None: s.n+=1; id=s.n
        g=[t] if not macio else [(t[0],t[1]-2*macio,t[2]-2*macio),(t[0]-2*macio,t[1],t[2]-2*macio),(t[0]-2*macio,t[1]-2*macio,t[2])]
        for q in g: s.b.append((m@T(*c),np.array(q)/2,cor,id))
        return id
def dedo(s,m,x,y,L,g,c1,c2,abre=0,z=0):
    a=m@T(x,y,z)@R('z',abre)@R('x',c1); i=s.caixa(a,(0,L/2,0),(g,L+.8,g),BR,.35)
    b=a@T(0,L,0)@R('x',c2); s.caixa(b,(0,L*.45,0),(g*.98,L*.95+.6,g*.98),BR,.35)
def mao(s,m,pose):
    s.caixa(m,(0,-4.2,0),(7.4,1.6,5.6),BRA,.4)                  # barra da luva
    s.caixa(m,(0,-2.6,0),(8.6,2.6,6.6),PUN,.5)                  # punho vermelho
    s.caixa(m,(0,3,0),(9,8.4,4.6),BR,.7)                        # palma
    X=[-3,0,3]; 
    if pose=='aberta':
        for x,ab in zip(X,(10,0,-10)): dedo(s,m,x,6.6,3.6,2.7,14,22,ab)
        t=m@T(4,1,.6)@R('z',-52)@R('x',12)
    elif pose=='pega':
        for x,ab in zip(X,(9,0,-9)): dedo(s,m,x,6.6,4.6,2.7,-26,58,ab,-1.2)
        t=None; dedo(s,m,3.6,4.6,4.2,2.7,42,-66,12,1.8)
    elif pose=='joinha':
        for x in X: dedo(s,m,x,6.4,3.4,2.75,92,88)
        t=m@T(3.6,2.6,.6)@R('z',-88)
    else:
        for x in X[:2]: dedo(s,m,x,6.4,3.4,2.75,92,88)
        dedo(s,m,3,6.6,4.4,2.75,0,0)
        t=m@T(4,1.6,2.9)@R('z',62)@R('x',4)
    if t is not None:
        s.caixa(t,(0,2.4,0),(2.9,5.6,2.9),BR,.35); s.caixa(t@T(0,4.6,0)@R('z',0),(0,1.4,0),(2.8,3.4,2.8),BR,.35)
def boneco(s,m,cor):
    s.caixa(m,(0,2.0,0),(1.9,2.0,1.9),(236,190,150)); s.caixa(m,(0,2.95,0),(2,.5,2),(90,58,35)); 
    for x in(-.45,.45): s.caixa(m,(x,2.05,.96),(.36,.4,.08),(40,40,60))
    s.caixa(m,(0,-.4,0),(1.9,2.8,1),cor)
    for q in(-1,1):
        s.caixa(m@T(1.4*q,.9,0)@R('z',148*q),(0,-1.3,0),(.85,2.8,.9),tuple(int(v*.85) for v in cor)); s.caixa(m@T(.48*q,-1.7,0)@R('x',16*q),(0,-1.4,0),(.9,2.8,.95),(50,60,130))
def render(s,cam,W,H,esc,cx,cy,fundo):
    S=2; w,h=W*S,H*S; img=np.array(fundo.resize((w,h)),float); zb=np.full((h,w),-1e9); ids=np.zeros((h,w),int); nr=np.zeros((h,w),int)
    luz=np.array([.25,.75,.75]); luz/=np.linalg.norm(luz)
    for m,t,cor,id in s.b:
        M=cam@m
        for ax in range(3):
            for sg in(-1,1):
                n=np.zeros(3); n[ax]=sg; nc=M[:3,:3]@n
                if nc[2]<=1e-6: continue
                u,v=[k for k in range(3) if k!=ax]; P=[]
                for a,b in((-1,-1),(1,-1),(1,1),(-1,1)):
                    p=np.zeros(4); p[3]=1; p[ax]=sg*t[ax]; p[u]=a*t[u]; p[v]=b*t[v]; q=M@p; P.append((cx*S+q[0]*esc*S,cy*S-q[1]*esc*S,q[2]))
                xs=[p[0] for p in P]; ys=[p[1] for p in P]; x0,x1=max(0,int(min(xs))),min(w,int(max(xs))+2); y0,y1=max(0,int(min(ys))),min(h,int(max(ys))+2)
                if x0>=x1 or y0>=y1: continue
                yy,xx=np.mgrid[y0:y1,x0:x1]; dn=np.ones(xx.shape,bool); ar=sum(P[i][0]*P[(i+1)%4][1]-P[(i+1)%4][0]*P[i][1] for i in range(4))
                for i in range(4):
                    a,b=P[i],P[(i+1)%4]; dn&=((b[0]-a[0])*(yy-a[1])-(b[1]-a[1])*(xx-a[0]))*np.sign(ar)>=0
                # plano: nc.(p-p0)=0
                ex=(xx-P[0][0])/(esc*S); ey=-(yy-P[0][1])/(esc*S); z=P[0][2]-(nc[0]*ex+nc[1]*ey)/nc[2]
                ok=dn&(z>zb[y0:y1,x0:x1]); f=.90+.14*max(0,float(nc@luz))
                zb[y0:y1,x0:x1][ok]=z[ok]; ids[y0:y1,x0:x1][ok]=id; img[y0:y1,x0:x1][ok]=np.array(cor)*np.array([f*.97,f*.985,min(1.03,f+.05)])
    b=np.zeros((h,w),bool); k=12
    for dx,dy in((k,0),(0,k),(k,k),(k,-k)):
        r=np.roll(ids,(dy,dx),(0,1)); zz=np.roll(zb,(dy,dx),(0,1)); d=(r!=ids)&((r==0)|(ids==0)|(np.abs(zz-zb)>.25)|True); d[:k]=d[-k:]=False; d[:,:k]=False; b|=d
    img[b]=(24,20,32); alfa=((ids>0)|b)*255
    return Image.fromarray(np.dstack([np.clip(img,0,255),alfa]).astype('uint8'),'RGBA').resize((W,H),Image.LANCZOS)
W=H=512
cam=R('x',12)@R('y',-22)
if __name__=='__main__':
    import sys
    for nome,giro in (('joinha',90),('nao',0)):
        c=Cena(); mao(c,R('z',giro),nome)
        im=render(c,cam,W*2,H*2,32,W,H+110*(nome=="nao"),Image.new('RGB',(W*2,H*2),(24,20,32)))
        caixa=im.getbbox(); im=im.crop(caixa); lado=max(im.size)+16
        q=Image.new('RGBA',(lado,lado),(24,20,32,0)); q.paste(im,((lado-im.width)//2,(lado-im.height)//2)); q.resize((512,512),Image.LANCZOS).save(f'{sys.argv[1]}/mao_{nome}.png')
