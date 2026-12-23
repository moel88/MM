"""read_epitaph.py OUT : what the multiplayer check of King Crimson's H logged (2.240.0, MP_ONLY=crimsonepitaph; OUT is
run_mp.py's folder).

usage: python3 -I tools/kageno/mp/read_epitaph.py OUT

It tells, from the server's log and both clients': each change of H and of the blow into the back, with whom it took; the
health lost and when; how late each key of the caught player's reached their body, in their own client's ticks (1 is a key
that is not held up: the log has it as the next tick ends; so 31 is EPITAPH_DELAY late) and in the world's (a client that
falls behind and catches up again has more or fewer of those in between); how near the body was to where King Crimson's user
was told it would be, tick for tick; whether the blows they were shown came on their ticks, and whether anything hit them
that they were not shown; what each client drew, and the errors.
"""
import re,sys,math
from pathlib import Path
R=Path(sys.argv[1])
def read(who):
    out=[]
    for l in (R/who/'log.txt').read_text(errors='replace').splitlines():
        m=re.match(r'(-?\d+) \[(-?\d+)\] (.*)',l)
        if m:out.append((int(m[1]),int(m[2]),m[3]))
    return out
C,W=read('caster'),read('watcher');SV=(R/'server.txt').read_text(errors='replace').splitlines()
sv=[(int(m[1]),m[2]) for l in SV for m in [re.match(r'(\d+) (.*)',l)] if m]
print('--- the server: each change of H and of the blow into the back')
for t,x in sv:
    if x.startswith('crimson H') or x.startswith('crimson R') and 'hold phase' in x or x.startswith('tick '):print('  ',x[:330])
lost={}
for t,x in sv:
    m=re.match(r'the (caster|watcher) lost ([\d.]+) at tick (\d+)',x)
    if m:lost.setdefault(m[1],{})[int(m[3])]=float(m[2])
print('--- health lost: caster',lost.get('caster'),'\n    watcher',lost.get('watcher'))
# ---- how late the keys were
print("--- the watcher: its keys and when its body had them (in its own ticks, and in the world's)")
names={'W':'W','S':'S','A':'A','M1':'attack','F':'guard','C':'dash','JUMP':'jump'}
# every change of what its body had down: its own tick, the world's, which key, down or up, whether it was caught then
turns=[];had=set()
for t,a,x in W:
    m=re.match(r"my body's keys at (\d+): (.*?)( \(late\))?$",x)
    if not m:continue
    has={k for w in m[2].split() for k in ([w] if not w.isupper() else list(w))} if m[2]!='none' else set()
    for k in has-had:turns.append([a,int(m[1]),k,True,bool(m[3]),False])
    for k in had-has:turns.append([a,int(m[1]),k,False,bool(m[3]),False])
    had=has
late=[]
for t,a,x in W:
    m=re.match(r'(press|hold|release) (\S+) at (\d+)',x)
    if not m:continue
    k=names.get(m[2]);down=m[1]!='release';then=None
    if k:
        # (the one 30 of its ticks on, if it was caught then; else the next)
        for q in turns:
            if q[2]==k and q[3]==down and not q[5] and q[0]>=a and (q[4] and q[0]-a>=29 or not q[4]):then=q;q[5]=True;break
    if then and then[4]:late.append(then[0]-a)
    print('   ',m[1],m[2],'at',m[3],'->',("its body at %d: %d of its ticks later (%d of the world's)%s"%(then[1],then[0]-a,then[1]-int(m[3]),', caught' if then[4] else ', free')) if then else ('(a skill: see its motions)' if not k else 'never'))
print('    caught:',len(late),'keys, each',min(late,default=None),'to',max(late,default=None),'of its ticks late')
# ---- where it was told to be, and where it was
real={}
for t,x in sv:
    m=re.match(r'real (\d+) (\S+) (\S+) (\S+) (\S+)',x)
    if m:real[int(m[1])]=tuple(float(v) for v in m.groups()[1:])
plan={}
for t,a,x in C:
    m=re.match(r'plan (\d+) (\S+) (\S+) (\S+) (\d+) told (-?\d+) ahead',x)
    if m:plan.setdefault(int(m[1]),[]).append((float(m[2]),float(m[3]),float(m[4]),int(m[5]),int(m[6])))
runs=[];
for t in sorted(real):
    if not runs or t>runs[-1][1]+1:runs.append([t,t])
    else:runs[-1][1]=t
print('--- where the caster was told it would be, against where it was on the server (the last told of each tick)')
for a,b in runs:
    off=[];told=[];moving=0;last=None
    for t in range(a,b+1):
        if t in plan and t in real:
            p=plan[t][-1];r=real[t];off.append((math.dist(p[:3],r[:3]),t));told.append(p[4])
    path=sum(math.dist(real[t][:3],real[t-1][:3]) for t in range(a+1,b+1))
    if off:
        s=sorted(o for o,_ in off);print('   ticks %d to %d (%d, %d of them told; it went %.1f blocks): off by %.3f in the middle, %.3f at 95%%, %.3f at most (tick %d); told %d to %d ticks ahead'%(a,b,b-a+1,len(off),path,s[len(s)//2],s[int(len(s)*.95)],s[-1],max(off)[1],min(told),max(told)))
        bad=[(t,round(o,2)) for o,t in off if o>.5];print('      over half a block off:',len(bad),bad[:12])
    else:print('   ticks %d to %d: nothing told'%(a,b))
# ---- the blows
told=[(int(m[1]),int(m[2]),x) for t,a,x in C for m in [re.search(r"foretold: .* blow lands at tick (\d+), (-?\d+) ticks from now",x)] if m]
hit=0
print('--- the blows the caster was foretold:',len(told))
for land,ahead,x in told:
    near=[(t-land,d) for t,d in lost.get('caster',{}).items() if -2<=t-land<=4]
    hit+=bool(near);print('  ',land,'told',ahead,'ahead',re.search(r'\(act.*\)',x)[0],'->',near or 'missed (or guarded, or broken off)')
print('   met:',hit,'of',len(told),'; least told ahead:',min([a for _,a,_ in told],default=None))
print('   lost to something not foretold:',[(t,d) for t,d in lost.get('caster',{}).items() if not any(-2<=t-l<=40 for l,_,_ in told)])
for n,L in (('caster',C),('watcher',W)):
    print('---',n)
    for t,a,x in L:
        if re.match(r"(H here|my screen|I am elsewhere|walking keys|I am staggered|.* motions here|asked|KEY|kicked|.* R: punch)",x):print('  ',t,x[:260])
    print('   errors:',[x[:300] for _,_,x in L if 'ERROR' in x or 'xception' in x][:6]);p=[x for _,_,x in L if x.startswith('prediction:')]
    if p:print('   last prediction:',p[-1][:1500])
for f in (R/'logs').glob('*server*'):
    bad=[l for l in f.read_text(errors='replace').splitlines() if re.search(r'moved (too quickly|wrongly)|ERROR|xception|Kick|lost connection',l)]
    print('--- server log:',len(bad),*[b[:200] for b in bad[:12]],sep='\n   ')
