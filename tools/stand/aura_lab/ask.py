"""Asks the auras' lab (run_lab.py) for pictures: the auras' shaders are copied beside the running game and read anew.

    ask.py DIR NAME clock=SECONDS [step=S frames=N] time=TICKS cam=PAIR/R/UP/ANGLE/FW/RT/CY/FOV .. [call=WHAT ..] [noreload]

The pictures are DIR/io/out/NAME_FRAME_CAMERA.png. PAIR: 0 the player with Star Platinum, 1 Gold Experience, 2 Crazy
Diamond, 3 Stone Free, each with its user, 5 blocks apart, 4 King Crimson's figure, alone. The camera stands R blocks from a point (FW before the user, RT
to their right, CY up), UP over the ground, ANGLE round it (180 before them). PAIR -1: the game's own camera. WHAT: "stand N"
(called out or back), "yellow" (the restoration mode), "persp 0|1|2", "put N RIGHT FORWARD", "turn YAW", "cmd ...", "quit",
"crimson out" (its figure summoned anew, coming out), "crimson act N", "crimson rest", "wear LOOK OTHER" (the one's aura drawn
as the other's: "wear THREAD CRIMSON" puts King Crimson's on Stone Free and its user, "wear THREAD THREAD" gives it back its
own), "count LOOK N" (a shader's VERTICES changed while the game runs: Look's number follows without starting it anew)."""
import shutil,sys,time
from pathlib import Path
if len(sys.argv)<3:sys.exit(__doc__)
ROOT=Path(__file__).resolve().parents[3];OUT=Path(sys.argv[1]).resolve();IO=OUT/'io'
SRC=ROOT/'src/main/resources/assets/celestialfall/shaders/aura';DST=ROOT/'build/resources/main/assets/celestialfall/shaders/aura'
DST.mkdir(parents=True,exist_ok=True)
for f in SRC.iterdir():shutil.copyfile(f,DST/f.name)
name=sys.argv[2];args=sys.argv[3:]
(IO/'done').unlink(missing_ok=True);(IO/'lab_error.txt').unlink(missing_ok=True)
lines=['name='+name]+[a for a in args if '=' in a]+([] if 'noreload' in args else ['reload=1'])
tmp=IO/'request.tmp';tmp.write_text('\n'.join(lines)+'\n');tmp.rename(IO/'request.txt')
end=time.time()+100
while time.time()<end:
    if (IO/'lab_error.txt').exists():print('lab error',(IO/'lab_error.txt').read_text());sys.exit(1)
    if (IO/'done').exists():print((IO/'done').read_text().strip());break
    time.sleep(.2)
else:print('no answer yet');sys.exit(2)
log=(OUT/'capture/client.log').read_text(errors='replace')
i=log.rfind('The stand aura was switched off')
if 'failed=true' in (IO/'done').read_text() and i>=0:print(log[i:i+1500])
