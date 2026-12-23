#!/usr/bin/env python3
"""
The time erased over the screen of King Crimson's user (2.235.0, its R held; client CrimsonEraseHud), out of the clip the
user of this mod sent for it ("이건 시간 날아갈때 화면 이펙트야 이걸 누끼나 그런거 따서 인게임에 넣어"): a magenta painting that tears
in from the left, closes over the whole screen, and is torn away again, on black.

    python3 -I tools/stand/make_crimson_erase.py CLIP [--preview FOLDER]

CLIP is that recording (a phone's screen, 992x598; it is not in the repository). It is 24 pictures a second held for as many
of the phone's frames as they last: PTS has when each of its nineteen begins (1/120 s), and TIMES the same in seconds from
the first. Out of each the black is cut away:

 * its shape: all that is not its black (0 to BLACK) or the fading into it: its edges fade over a few pixels or, torn, over
   many, and the middle of that, whichever it is, is where it is brighter than EDGE of the brightest there is near by, asked
   within FADES pixels of the black (a dark swirl further inside it is no hole); as the distance to its edge (alpha: 128 the edge, one step a 1/STEPS of a pixel, inside above it). A distance can be
   mixed: between two pictures the edges go from where they were to where they will be, so the game draws a frame of its own
   at any moment, and every edge is sharp at any size of screen;
 * its colours: the painting's, and by its edges, where the recording's fade into the black, those of the painting next to
   them, drawn outwards (so no dark rim is left round what is cut out).

Written: assets/celestialfall/textures/effect/king_crimson_erase.png, the nineteen side by side (COLS a row), each WxH.
Its sound: tools/stand/cut_crimson_sounds.py.
"""
import os,subprocess,sys,tempfile
import numpy as np
from PIL import Image

ROOT=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT=os.path.join(ROOT,'src/main/resources/assets/celestialfall/textures/effect/king_crimson_erase.png')
PTS=(3,12,17,22,27,32,37,40,45,50,55,60,65,70,75,80,85,90,95)
END=100
TIMES=tuple((p-PTS[0])/120 for p in PTS)
W,H,COLS=640,386,4
BLACK,INK,EDGE,FADES=14,26,.46,15
NEAR,HOLE=22,900
# how many steps of alpha a pixel's distance is (so 128/STEPS pixels are told each way)
STEPS=4
REACH=int(np.ceil(128/STEPS))

def pictures(clip):
    """The nineteen, as they stand in the recording."""
    out=[]
    with tempfile.TemporaryDirectory() as d:
        subprocess.run(['ffmpeg','-v','error','-i',clip,'-vsync','passthrough','-copyts','-f','rawvideo','-pix_fmt','rgb24',os.path.join(d,'v')],check=True)
        at=subprocess.run(['ffprobe','-v','error','-select_streams','v:0','-show_entries','frame=pts_time','-of','csv=p=0',clip],check=True,capture_output=True,text=True).stdout.split()
        at=[round(float(t.strip(','))*120) for t in at]
        size=subprocess.run(['ffprobe','-v','error','-select_streams','v:0','-show_entries','stream=width,height','-of','csv=p=0',clip],check=True,capture_output=True,text=True).stdout.strip().strip(',').split(',')
        w,h=int(size[0]),int(size[1])
        v=np.fromfile(os.path.join(d,'v'),np.uint8).reshape(-1,h,w,3)
    for k,p in enumerate(PTS):
        # (the last frame that still shows it: the recording's own compression has settled by then)
        end=PTS[k+1] if k+1<len(PTS) else END
        held=[i for i,t in enumerate(at) if p<=t<end]
        assert held,'no frame at %d'%p
        out.append(v[held[-1]].astype(np.float32))
    return out
def smaller(a):
    return np.asarray(Image.fromarray(np.clip(a+.5,0,255).astype(np.uint8)).resize((W,H),Image.LANCZOS)).astype(np.float32)
def blur(a,r):
    k=np.exp(-.5*(np.arange(-3*r,3*r+1)/r)**2);k/=k.sum();n=len(k)//2
    for axis in (0,1):
        p=[(0,0)]*a.ndim;p[axis]=(n,n);b=np.pad(a,p,mode='edge')
        a=sum(w*np.take(b,range(i,i+a.shape[axis]),axis) for i,w in enumerate(k))
    return a
def distance(inside):
    """Each pixel's distance to the nearest one that is not {@code inside} (up to REACH; the picture's own edge is no edge)."""
    h,w=inside.shape;far=float(REACH+1);g=np.full((h,w),far,np.float32)
    d=np.full(w,far,np.float32)
    for y in range(h):d=np.where(inside[y],np.minimum(d+1,far),0);g[y]=d
    d=np.full(w,far,np.float32)
    for y in range(h-1,-1,-1):d=np.where(inside[y],np.minimum(d+1,far),0);g[y]=np.minimum(g[y],d)
    best=g*g;pad=np.pad(g*g,((0,0),(REACH,REACH)),constant_values=far*far)
    for s in range(-REACH,REACH+1):best=np.minimum(best,pad[:,REACH+s:REACH+s+w]+s*s)
    return np.sqrt(best)
def most(a,r):
    """The brightest within {@code r} pixels of each, both ways."""
    for axis in (0,1):
        p=[(0,0),(0,0)];p[axis]=(r,r);b=np.pad(a,p,mode='edge');n=a.shape[axis]
        a=np.max([np.take(b,range(i,i+n),axis) for i in range(2*r+1)],0)
    return a
def filled(inside):
    """With no holes in it but those as large as HOLE pixels or open to the picture's edge."""
    h,w=inside.shape;parent=[];area=[];open_=[];runs=[]
    def root(i):
        while parent[i]!=i:parent[i]=parent[parent[i]];i=parent[i]
        return i
    last=[]
    for y in range(h):
        line=np.flatnonzero(np.diff(np.concatenate(([0],(~inside[y]).astype(np.int8),[0]))));now=[]
        for a,b in zip(line[::2],line[1::2]):
            k=len(parent);parent.append(k);area.append(int(b-a));open_.append(y==0 or y==h-1 or a==0 or b==w);now.append((a,b,k));runs.append((y,a,b,k))
            for c,d,j in last:
                if c<b and a<d:
                    i,j=root(k),root(j)
                    if i!=j:parent[i]=j;area[j]+=area[i];open_[j]=open_[j] or open_[i]
        last=now
    out=inside.copy()
    for y,a,b,k in runs:
        j=root(k)
        if not open_[j] and area[j]<HOLE:out[y,a:b]=True
    return out
def signed(bright,near):
    """How far inside its shape each pixel is (outside: negative), its edge between pixels where the brightness crosses its own share of what is near it."""
    at=np.maximum(near*EDGE,INK);black=bright<=BLACK
    deep=distance(~black)>FADES if black.any() else np.ones_like(black)
    at=np.where(deep,np.minimum(at,INK),at);inside=filled(bright>at)
    d=np.where(inside,distance(inside)-.5,.5-distance(~inside))
    # (within a pixel or so of the edge: how far into it the brightness puts it)
    gy,gx=np.gradient(bright-at);slope=np.hypot(gx,gy)+1e-3
    fine=np.clip((bright-at)/np.maximum(slope,6),-1.5,1.5)
    return blur(np.where((np.abs(d)<1.5)&(inside==(bright>at)),fine,d),1.2)
def drawn_out(colour,sure):
    """The colours where they are {@code sure}, and round them drawn on outwards, coarser the further."""
    levels=[(colour*sure[...,None],sure)]
    while min(levels[-1][1].shape)>4:
        c,s=levels[-1];h,w=s.shape;c=np.pad(c,((0,h%2),(0,w%2),(0,0)),mode='edge');s=np.pad(s,((0,h%2),(0,w%2)),mode='edge')
        c=(c[::2,::2]+c[1::2,::2]+c[::2,1::2]+c[1::2,1::2]);s=(s[::2,::2]+s[1::2,::2]+s[::2,1::2]+s[1::2,1::2])
        k=np.maximum(s,1);levels.append((c/k[...,None],s/k))
    c,s=levels[-1];out=c/np.maximum(s,1e-4)[...,None]
    for c,s in reversed(levels[:-1]):
        h,w=s.shape;up=np.asarray([np.asarray(Image.fromarray(out[...,i].astype(np.float32),'F').resize((w,h),Image.BILINEAR)) for i in range(3)]).transpose(1,2,0)
        out=c+(1-s)[...,None]*up
    return out
def smooth(a,b,v):
    v=np.clip((v-a)/(b-a),0,1);return v*v*(3-2*v)
def cut(picture):
    a=smaller(picture);bright=blur(a.max(2),.7);near=blur(most(bright,NEAR),NEAR/2)
    d=signed(bright,near)
    # its own colour where it is as bright as what is round it, or well inside; from there it is drawn on outwards
    own=np.maximum(smooth(.72,.92,bright/np.maximum(near,1)),smooth(7,13,d))*(d>0)
    c=drawn_out(a,own.astype(np.float32));c=a*own[...,None]+c*(1-own[...,None])
    return np.dstack([np.clip(c,0,255),np.clip(np.round(128+d*STEPS),0,255)]).round().astype(np.uint8)
def main():
    clip=sys.argv[1];preview=sys.argv[sys.argv.index('--preview')+1] if '--preview' in sys.argv else None
    cuts=[cut(p) for p in pictures(clip)]
    rows=-(-len(cuts)//COLS);sheet=np.zeros((rows*H,COLS*W,4),np.uint8)
    for k,c in enumerate(cuts):y,x=divmod(k,COLS);sheet[y*H:(y+1)*H,x*W:(x+1)*W]=c
    # (what is far outside a shape is never seen: one colour there, for a smaller file)
    os.makedirs(os.path.dirname(OUT),exist_ok=True);Image.fromarray(sheet,'RGBA').save(OUT,optimize=True)
    print('%d pictures, %dx%d each, %.0f KB; seconds %s'%(len(cuts),W,H,os.path.getsize(OUT)/1024,' '.join('%.4f'%t for t in TIMES)))
    if preview:
        os.makedirs(preview,exist_ok=True)
        for k,c in enumerate(cuts):
            Image.fromarray(c[...,:3]).save(os.path.join(preview,'colour_%02d.png'%k));Image.fromarray(c[...,3]).save(os.path.join(preview,'shape_%02d.png'%k))
if __name__=='__main__':main()
