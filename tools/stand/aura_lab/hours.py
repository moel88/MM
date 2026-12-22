"""hours.py [--check] : the hours on King Crimson's clock (shaders/aura/crimson.vert), I to XII, seven blocks high

The shader has no pictures of them: it makes every hour of small blocks, and which blocks those are stands in three tables
(CELL, FIRST, WIDTH). This works the tables out from the letters below and writes them into the shader; run it after changing a
letter. The numbers it prints must be the shader's BLOCKS and VERTICES and Look.CRIMSON's own in StandAuraLayer
(StandAuraLayerTest compares them). --check only says whether the shader has them as they are here.
"""
import re,sys
from pathlib import Path
SHADER=Path(__file__).resolve().parents[3]/'src/main/resources/assets/celestialfall/shaders/aura/crimson.vert'
LETTER={'I':['1']*5,'V':['10001','10001','01010','01010','00100'],'X':['10001','01010','00100','01010','10001']}
HOURS=['I','II','III','IV','V','VI','VII','VIII','IX','X','XI','XII']
def drawn(hour):
    """an hour's seven rows: its letters between a line above and one below, as on a dial"""
    rows=['0'.join(LETTER[c][r] for c in hour) for r in range(5)];rows=['0'+r+'0' for r in rows];w=len(rows[0])
    return ['1'*w]+rows+['1'*w]
def tables():
    cells=[];first=[];wide=[]
    for hour in HOURS:
        a=drawn(hour);w=len(a[0]);first.append(len(cells));wide.append(w)
        on=lambda c,r:0<=r<7 and 0<=c<w and a[r][c]=='1'
        # a block's column, row, and which of the four beside it are there (1 right, 2 left, 4 above, 8 below)
        cells+=[c*128+r*16+on(c+1,r)+2*on(c-1,r)+4*on(c,r-1)+8*on(c,r+1) for r in range(7) for c in range(w) if on(c,r)]
    return cells,first+[len(cells)],wide
if __name__=='__main__':
    t=SHADER.read_text();new=t
    for name,v in zip(('CELL','FIRST','WIDTH'),tables()):
        line='const int[%d] %s=int[%d](%s);'%(len(v),name,len(v),','.join(map(str,v)))
        new,n=re.subn(r'const int\[\d+\] %s=int\[\d+\]\([\d,]*\);'%name,line,new);assert n==1,name
    cells,first,wide=tables();most=max(b-a for a,b in zip(first,first[1:]))
    n=dict((k,int(v)) for k,v in re.findall(r'\b(HOURS|BLOCKS|PARTS|PIECES)=(\d+)',t))
    each=18*n['PARTS']+18*most
    print('blocks',len(cells),'most in an hour',most,'VERTICES',18*n['PIECES']+n['HOURS']*each+24,'' if most==n['BLOCKS'] else '(the shader says BLOCKS=%d)'%n['BLOCKS'])
    if '--check' in sys.argv:print('as here' if new==t else 'DIFFERENT');sys.exit(new!=t)
    if new!=t:SHADER.write_text(new);print('written')
