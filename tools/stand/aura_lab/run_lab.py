"""The auras' lab (2.233.0): the real game kept open with the four stands out in a row, pictures on request (ask.py), the
auras' shaders read anew each time: a change is seen in seconds. What it draws is the game's own screen, but its clock is
set by hand: what is sent to the user is filmed with tools/kageno/shots as everything else.

    ./gradlew --offline classes && ./gradlew --stop
    python3 tools/stand/aura_lab/run_lab.py DIR [WIDTHxHEIGHT]      (in the background; ready when DIR/io/ready is there)
    python3 tools/stand/aura_lab/ask.py DIR NAME ...
"""
from pathlib import Path
import json,os,shutil,subprocess,sys,time,zipfile
ROOT=Path(__file__).resolve().parents[3];HERE=Path(__file__).resolve().parent;SHOTS=ROOT/'tools/kageno/shots'
if len(sys.argv)<2:sys.exit(__doc__)
OUT=Path(sys.argv[1]).resolve();DIR=OUT/'io';BUILD=OUT/'build';SIZE=sys.argv[2] if len(sys.argv)>2 else '1280x720'
w,h=SIZE.split('x')
shutil.rmtree(DIR,ignore_errors=True);DIR.mkdir(parents=True);shutil.rmtree(BUILD,ignore_errors=True);BUILD.mkdir(parents=True)
cp_file=ROOT/'build/test-classpath.txt'
if not cp_file.exists():subprocess.run(['./gradlew','--offline','-q','writeCombatClasspath'],cwd=ROOT,check=True)
cp=cp_file.read_text().strip()
subprocess.run(['javac','-proc:none','-encoding','UTF-8','-cp',cp,'-d',str(BUILD/'classes')]+[str(SHOTS/f) for f in ('SkillShots.java','SkillShotsMixins.java','SkillShotsCameraMixin.java','SkillShotsObserverMixin.java','SkillShotsServerMixin.java','SkillShotsMeteorMixin.java')],check=True)
subprocess.run(['javac','-proc:none','-g','-encoding','UTF-8','-cp',cp+':'+str(BUILD/'classes'),'-d',str(BUILD/'lab')]+[str(p) for p in HERE.glob('*.java')],check=True)
def jar(name,folder,mod,mixins):
    j=BUILD/name
    with zipfile.ZipFile(j,'w') as z:
        z.writestr('fabric.mod.json',json.dumps(mod));z.writestr(mod['mixins'][0],json.dumps(mixins))
        for p in folder.rglob('*.class'):z.write(p,str(p.relative_to(folder)))
    return str(j)
a=jar('shots.jar',BUILD/'classes',{'schemaVersion':1,'id':'botand_shots','version':'1.0.0','environment':'client','entrypoints':{'client':['dev.sangwoo.botandshots.SkillShots']},'mixins':['botand-shots.mixins.json']},
  {'required':True,'package':'dev.sangwoo.botandshots.mixin','compatibilityLevel':'JAVA_17','client':['SkillShotsMixins','SkillShotsCameraMixin','SkillShotsObserverMixin'],'mixins':['SkillShotsServerMixin','SkillShotsMeteorMixin'],'injectors':{'defaultRequire':1}})
b=jar('lab.jar',BUILD/'lab',{'schemaVersion':1,'id':'aura_lab','version':'1.0.0','environment':'client','entrypoints':{'client':['dev.sangwoo.auralab.AuraLab']},'mixins':['aura-lab.mixins.json']},
  {'required':True,'package':'dev.sangwoo.auralab.mixin','compatibilityLevel':'JAVA_17','client':['AuraLabFrameMixin','AuraLabCameraMixin','AuraLabClockMixin'],'injectors':{'defaultRequire':1}})
out=OUT/'capture';shutil.rmtree(out,ignore_errors=True);out.mkdir()
entry='SUMMON;face=180;time=6000;dummy=0;stand=star_platinum;len=1000000;save=0-0;then=KEY_Q@4'
init=BUILD/'lab.gradle'
init.write_text('gradle.projectsEvaluated { rootProject.tasks.named("runClient") { jvmArgs "-Xmx5G", "-Xms1G", '
  f'"-Dbotand.shots.out={out}", "-Dbotand.shots.slow=12", "-Dbotand.shots.list={entry}", "-Dfabric.addMods={a}:{b}", "-Dbotand.lab.dir={DIR}"; '
  f'args "--username", "ShotsQA", "--width", "{w}", "--height", "{h}" }} }}')
env=os.environ.copy();env.update(LIBGL_ALWAYS_SOFTWARE='true',ALSOFT_DRIVERS='null',GALLIUM_DRIVER='llvmpipe')
display=next(i for i in range(151,190) if not Path(f'/tmp/.X{i}-lock').exists());env['DISPLAY']=f':{display}'
x=subprocess.Popen(['Xvfb',f':{display}','-screen','0',f'{w}x{h}x24','-nolisten','tcp'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
try:
    time.sleep(2)
    with (out/'client.log').open('w') as log:
        r=subprocess.run(['./gradlew','--no-daemon','--offline','--max-workers=2','runClient','-I',str(init)],cwd=ROOT,env=env,stdout=log,stderr=subprocess.STDOUT,timeout=14000)
    print('exit',r.returncode)
finally:
    x.terminate();x.wait(timeout=10)
