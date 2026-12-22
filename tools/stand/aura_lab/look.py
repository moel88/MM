"""Lays the lab's pictures side by side: look.py DIR OUT.png X0,Y0,X1,Y1|- COLUMNS NAME_FRAME_CAMERA ..."""
import sys
from PIL import Image
D=sys.argv[1]+'/io/out/'
out,crop,cols=sys.argv[2],sys.argv[3],int(sys.argv[4]);names=sys.argv[5:]
ims=[]
for n in names:
    i=Image.open(D+n+'.png').convert('RGB')
    if crop!='-':i=i.crop(tuple(int(v) for v in crop.split(',')))
    ims.append(i)
w,h=ims[0].size;rows=(len(ims)+cols-1)//cols
W=Image.new('RGB',(w*cols,h*rows))
for k,i in enumerate(ims):W.paste(i,((k%cols)*w,(k//cols)*h))
W.save(out)
print(W.size)
