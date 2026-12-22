"""What jumps in a film (2.233.0): areas that change at once from one frame to the next and stand still before and after it, as
an effect does whose own number is drawn anew. The eye passes over them in a sheet of frames; the filming's own frames show them.

    python3 tools/stand/aura_lab/pops.py OUT.png FOLDER T0 T1 [LEFT,TOP,RIGHT,BOTTOM]     (FOLDER: one entry's frames, INDEX_TICKS.png)

It prints how many frames have one, and draws the worst: the frame before, the frame after, and where. Moving bodies make a few of a
handful of pixels; a facet, a leaf or a light that jumps makes tens to hundreds, again and again.
"""
import sys
from pathlib import Path
import numpy as np
from PIL import Image,ImageFilter
if len(sys.argv)<5:sys.exit(__doc__)
out,folder,t0,t1=sys.argv[1],Path(sys.argv[2]),float(sys.argv[3]),float(sys.argv[4])
box=tuple(map(int,sys.argv[5].split(','))) if len(sys.argv)>5 else None
frames=[(t,p) for t,p in sorted((float(p.stem.split('_')[1]),p) for p in folder.glob('*_*.png')) if t0<=t<=t1]
def read(p):
    i=Image.open(p).convert('RGB');return np.asarray(i.crop(box) if box else i).astype(np.int16)
seen=[read(p) for _,p in frames];moved=[np.abs(b-a).max(2) for a,b in zip(seen,seen[1:])]
count=[];worst=(0,0,None)
for k in range(1,len(moved)-1):
    m=(moved[k]>24)&(moved[k-1]<9)&(moved[k+1]<9)
    i=Image.fromarray((m*255).astype(np.uint8)).filter(ImageFilter.MinFilter(3)).filter(ImageFilter.MaxFilter(3)) # (3 pixels across and more)
    n=int((np.asarray(i)>0).sum());count.append(n)
    if n>worst[0]:worst=(n,k,i)
print(f'{folder.name}: {len(frames)} frames, {sum(n>12 for n in count)} with a jump, {np.mean(count):.1f} pixels a frame, at most {max(count)}'+(f' (tick {frames[worst[1]+1][0]:.1f})' if worst[0] else ''))
if worst[0]:
    n,k,i=worst;w,h=i.size;s=Image.new('RGB',(3*w,h))
    s.paste(Image.fromarray(seen[k].astype(np.uint8)),(0,0));s.paste(Image.fromarray(seen[k+1].astype(np.uint8)),(w,0));s.paste(i.convert('RGB'),(2*w,0));s.save(out)
