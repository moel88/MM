"""Asks the erased time's lab (run_lab.py) for pictures: its shaders are made anew from the source first.

    ask.py DIR NAME t=SECONDS,SECONDS,.. [look=YAW/PITCH] [cam=RIGHT/UP/FORWARD/YAW/PITCH[/FOV] ..] [persp=0|1] [from=RIGHT/AHEAD] [move=RIGHT/AHEAD/FAST/DASH/TURNX/TURNY|0] [trail=RIGHT/AHEAD|0] [time=TICKS] [hud=0|1] [noreload] [quit]

The pictures are DIR/io/out/NAME_MOMENT_CAMERA.png. A moment less than 0: before the key is pressed. No cam: the game's own
camera; look turns it (off the way the player stood as they came). Coming back begins LEAD before the end (4.55 s).
"""
import shutil,sys,time
from pathlib import Path
if len(sys.argv)<3:sys.exit(__doc__)
ROOT=Path(__file__).resolve().parents[3];OUT=Path(sys.argv[1]).resolve();IO=OUT/'io'
T='assets/celestialfall/textures/effect/crimson_space.png'
shutil.copyfile(ROOT/'src/main/resources'/T,ROOT/'build/resources/main'/T)
name=sys.argv[2];args=sys.argv[3:]
(IO/'done').unlink(missing_ok=True);(IO/'lab_error.txt').unlink(missing_ok=True)
lines=['name='+name]+[a for a in args if '=' in a]+([] if 'noreload' in args else ['reload=1'])+(['quit=1'] if 'quit' in args else [])
tmp=IO/'request.tmp';tmp.write_text('\n'.join(lines)+'\n');tmp.rename(IO/'request.txt')
end=time.time()+100
while time.time()<end:
    if (IO/'lab_error.txt').exists():print('lab error',(IO/'lab_error.txt').read_text()[:2500]);sys.exit(1)
    if (IO/'done').exists():print((IO/'done').read_text().strip());break
    time.sleep(.2)
else:print('no answer yet');sys.exit(2)
log=(OUT/'capture/client.log').read_text(errors='replace')
i=log.rfind('The erased time breaks up no block')
if 'failed' in (IO/'done').read_text() and i>=0:print(log[i:i+1800])
