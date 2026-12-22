"""Every aura shader compiled and linked in its pair by the language's own reference checker, without the game (2.233.0): the
software these are filmed with forgives what some graphics cards do not.

    apt-get update && apt-get install -y --no-install-recommends glslang-tools
    python3 tools/stand/aura_lab/check.py
"""
from pathlib import Path
import re,shutil,subprocess,sys,tempfile
D=Path(__file__).resolve().parents[3]/'src/main/resources/assets/celestialfall/shaders/aura'
if not shutil.which('glslangValidator'):sys.exit(__doc__)
def source(name):
    """As StandAuraLayer.source reads it: a line `//#include NAME` stands for that file."""
    return '\n'.join(source(l[11:].strip()) if l.startswith('//#include ') else l for l in (D/name).read_text(encoding='utf-8').split('\n'))
own={p.stem for p in D.glob('*.vert')}-{'fullscreen'}
pairs=[(p.stem+'.vert' if p.stem in own else 'fullscreen.vert',p.name) for p in sorted(D.glob('*.frag'))]
bad=0
with tempfile.TemporaryDirectory() as t:
    for v,f in pairs:
        for n in (v,f):(Path(t)/n).write_text(source(n),encoding='utf-8')
        r=subprocess.run(['glslangValidator','-l',v,f],cwd=t,capture_output=True,text=True)
        said=[l for l in r.stdout.splitlines() if l.strip() and l.strip() not in (v,f)]
        bad+=r.returncode!=0 or bool(said)
        print(f'{v} + {f}:','ok' if r.returncode==0 and not said else '\n  '.join(['']+said))
sys.exit(bad>0)
