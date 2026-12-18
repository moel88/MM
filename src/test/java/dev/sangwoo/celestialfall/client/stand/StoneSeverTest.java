package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StoneSever.*;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's severing thread as it is drawn (2.205.0, user request: "이번에 T스킬 실을 날려서 적을 맞추면 묶고 팔이나
 * 다리를 절단후 출혈 데미지 5초 절단당한 상대는 다리가 절단당했으면 이속이 30%느려지고 팔이 절단 당했으면 공격력이 30%
 * 감소해 절단당한 부위는 10초뒤에 돌아와 이것도 고퀄리티로 만들어줘"; asked and answered: "3번은 가드하면 무조거 팔만
 * 짤리게 나머지는 추천대로"): the stand and its thread smooth at 60 fps however the cast goes (no one in its way,
 * someone caught and cut, the thread snapped at any moment, the server's word differing from what was foreseen here);
 * the thread there as the server's catch is, held on them the server's second, home as the server's cast is over;
 * the stand's hand thrown out, straining, snatched back as the limb comes off; the one caught straining in the coils;
 * the part off for as long as the server says; T its key and the cooldown's slot its own.
 */
class StoneSeverTest {
    static final float FRAME=1/60f;
    static Cast cast(float aim,boolean held){return new Cast(0,0,0,30,held,aim,9);}
    private static void caught(Cast c,float at,int part){c.caughtAt=at;c.target=7;c.take(part);c.missedAt=Float.NaN;}
    /**
     * Runs a cast frame by frame from the stand at rest beside its user, the server's word coming as it would
     * ({@code told} is given the cast and the clock each frame before it is drawn); no bone, place, thread or coil
     * jumps; it ends at rest again with no thread out.
     */
    private void watch(Cast c,Consumer<Float> told,String what)throws Exception{
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6],wave=new float[2];float[][] last=new float[names.size()][];
        float engage=0,out=0,wound=0,tight=0,loose=0,bound=0,ahead=Float.NaN;float[][] waved=new float[5][2];boolean shown=false,thread=false;
        for(float t=0;t<=4f;t+=FRAME){
            float delta=StoneRushTest.clock(t);
            if(told!=null)told.accept(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=pose(c,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,q);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],q)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],q)+" degrees in a frame at "+t+" ("+what+")");
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(q[i]-last[b][i])<2.2f,names.get(b)+" moves "+(q[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=q.clone();
            }
            assertEquals(1,look.armL,1e-5,"its arms keep their size");assertEquals(1,look.armR,1e-5);
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            if(on&&shape.engage>.05f){
                if(!Float.isNaN(ahead))assertEquals(ahead,shape.ahead,1e-6,"it stands where it stood through the cast ("+what+")");
                ahead=shape.ahead;
            }
            // the thread's end, the coils and the hold: each a little at a time
            float age=c.age(delta);assertEquals(t,age,2e-3,"the cast's clock");
            float o=out(c,age),w=wound(c,age),ti=tight(c,age),lo=loose(c,age),bo=bound(c,age);
            for(float v:new float[]{o,w,ti,lo,bo})assertTrue(v>=-1e-5&&v<=1+1e-4,what+" at "+t+": "+v);
            assertTrue(Math.abs(o-out)<.2,"the thread's end jumps at "+t+" ("+what+"): "+out+" to "+o);
            assertTrue(Math.abs(w-wound)<.2,"the coils jump round at "+t+" ("+what+")");
            assertTrue(Math.abs(ti-tight)<.3,"the coils jump tight at "+t+" ("+what+"): "+tight+" to "+ti);
            assertTrue(Math.abs(lo-loose)<.2,"the coils jump off at "+t+" ("+what+")");
            assertTrue(Math.abs(bo-bound)<.35,"the hold jumps at "+t+" ("+what+"): "+bound+" to "+bo);
            if(threaded(c,age)){
                thread=true;assertTrue(on,"a thread with no stand at "+t+" ("+what+")");
                for(int i=0;i<5;i++){
                    // (as it is drawn: StoneSeverRender gives it the thread's length now, here to one eight blocks off)
                    wave(c,age,i/4f,8*o,wave);
                    assertTrue(Math.abs(wave[0])<.45&&Math.abs(wave[1])<.55,"the thread stands "+wave[0]+", "+wave[1]+" off its line at "+t+" ("+what+")");
                    // it leaves the hand and comes to its end exactly: it waves only between them
                    if(i==0||i==4){assertEquals(0,wave[0],1e-5);assertEquals(0,wave[1],1e-5);}
                    assertTrue(Math.abs(wave[0]-waved[i][0])<.3&&Math.abs(wave[1]-waved[i][1])<.3,"the thread whips "+(wave[0]-waved[i][0])+", "+(wave[1]-waved[i][1])+" in a frame at "+t+" ("+what+")");
                    waved[i][0]=wave[0];waved[i][1]=wave[1];
                }
            }else{
                // nothing of it is out when it is not drawn: it does not vanish in the air
                assertTrue(o<.02f,"a thread "+o+" out that is not drawn at "+t+" ("+what+")");
                for(float[] v:waved)v[0]=v[1]=0;
            }
            float g=glow(c,age);assertTrue(g>=0&&g<=1+1e-5,"its glow "+g);
            engage=shape.engage;out=o;wound=w;tight=ti;loose=lo;bound=bo;
        }
        assertTrue(shown,what);assertTrue(thread,"its thread was out ("+what+")");
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(0,out,1e-6);assertEquals(0,bound,1e-6);
        assertFalse(shows(c,4f),what);
    }
    @Test void itMovesWithoutAJumpAt60fpsHoweverItGoes()throws Exception{
        // the server's word comes as things happen: at once, or a round trip late on a cast drawn here ahead of it
        // (the moment is then the moment its word comes: GoldCasts.when)
        for(float lag:new float[]{0,.05f,.12f,.25f}){
            var miss=cast(Float.NaN,false);
            watch(miss,t->{if(t>=CONTACT+lag&&Float.isNaN(miss.missedAt))miss.missedAt=t;},"no one in its way, told "+lag+" late");
            assertEquals(miss.missedAt+MISSED-CONTACT,miss.end(),1e-5);
            for(int part:new int[]{StoneFreeRules.ARM,StoneFreeRules.LEG}){
                var cut=cast(6.2f,part==StoneFreeRules.LEG);
                watch(cut,t->{
                    if(t>=CONTACT+lag&&!cut.caught())caught(cut,t,part);
                    if(t>=CONTACT+BIND+lag&&!cut.cut())cut.cutAt=t;
                },"someone caught and cut ("+(part==StoneFreeRules.ARM?"an arm":"a leg")+"), told "+lag+" late");
                assertEquals(cut.cutAt+REEL,cut.end(),1e-5);
            }
            // foreseen here otherwise than the server found: they stepped out of its way; or someone stepped into it
            var dodged=cast(5f,false);
            watch(dodged,t->{if(t>=CONTACT+lag&&Float.isNaN(dodged.missedAt))dodged.missedAt=t;},"someone foreseen who was not there, told "+lag+" late");
            var stepped=cast(Float.NaN,true);
            watch(stepped,t->{
                if(t>=CONTACT+lag&&!stepped.caught())caught(stepped,t,StoneFreeRules.LEG);
                if(t>=CONTACT+BIND+lag&&!stepped.cut())stepped.cutAt=t;
            },"someone not foreseen, told "+lag+" late");
            // a guard makes it the arm though a leg was asked: its end and coils go up to the arm a little at a time from
            // the moment that is learned here, however late the server's word comes (seen in the game: they went in a tick)
            var guarded=cast(6.2f,true);float[] k={1,0};
            watch(guarded,t->{
                if(t>=CONTACT+lag&&!guarded.caught()){caught(guarded,t,StoneFreeRules.ARM);k[0]=0;}
                if(t>=CONTACT+BIND+lag&&!guarded.cut())guarded.cutAt=t;
                float now=turned(guarded,guarded.age(StoneRushTest.clock(t)));
                assertTrue(now>=k[0]-1e-5&&now-k[0]<.2,"its end goes from the leg to the arm "+(now-k[0])+" in a frame at "+t+" (told "+lag+" late)");
                k[0]=now;k[1]=Math.max(k[1],now);
            },"a leg asked of someone guarding (their arm), told "+lag+" late");
            assertEquals(StoneFreeRules.ARM,guarded.part);assertEquals(1,k[1],1e-5,"it comes to the arm");
            assertTrue(guarded.turnedAt>=CONTACT+lag-.05f-FRAME,"it turns from when it is learned here: "+guarded.turnedAt);
        }
        assertTrue(WAIT>=.2f,"a thread with no one foreseen waits at its reach for the server's word through a quarter-second's round trip");
        // snapped at any moment before it cuts: as it flies, as it winds, as it holds
        // (the last two: as its hand is already being snatched back, and at the cut itself, which did them no harm)
        for(float at:new float[]{.02f,.1f,.2f,.33f,.41f,.5f,.62f,.8f,1f,1.2f,1.36f,CONTACT+BIND}){
            var c=cast(4f,false);
            watch(c,t->{
                if(t>=CONTACT&&t<at&&!c.caught())caught(c,CONTACT,StoneFreeRules.ARM);
                if(t>=at&&!c.snapped())c.snappedAt=at;
            },"snapped at "+at);
            assertEquals(at+SNAP,c.end(),1e-5,"a snapped thread is home at once");assertFalse(c.cut());
        }
        // the server saying nothing at all (its word lost): the cast still comes to its end
        watch(cast(Float.NaN,false),null,"never told, no one foreseen");
        watch(cast(7f,true),null,"never told, someone foreseen");
    }
    @Test void itsBeatIsTheServers(){
        assertEquals(StoneFreeRules.SEVER_CONTACT/20f,CONTACT,1e-6);assertEquals(StoneFreeRules.SEVER_BIND/20f,BIND,1e-6);
        assertEquals(StoneFreeRules.SEVER_REEL/20f,REEL,1e-6);assertEquals(StoneFreeRules.SEVER_LENGTH/20f,LENGTH,1e-6);assertEquals(StoneFreeRules.SEVER_MISSED/20f,MISSED,1e-6);
        assertEquals(1f,BIND,1e-6,"bound a second (asked and answered)");
        // the thread leaves the fingers after a moment's wind-up and is there exactly as the server's catch is
        assertTrue(THROW>.05f&&THROW<CONTACT);
        assertEquals(0,fly(0),1e-6);assertEquals(0,fly(THROW),1e-6);assertEquals(1,fly(CONTACT),1e-6);assertEquals(1,fly(CONTACT+1),1e-6);
        // quick off the fingers, a little slower in, and never back on its way out
        float step=Float.MAX_VALUE,was=0;
        for(float t=THROW+FRAME;t<=CONTACT+1e-4;t+=FRAME){
            float now=fly(t)-fly(t-FRAME);
            assertTrue(now>0,"it stops in the air at "+t);assertTrue(now<=step+1e-4,"it speeds up as it arrives at "+t);step=now;
            assertTrue(fly(t)>=was);was=fly(t);
        }
        // a cast's end is the server's: cut, LENGTH; no one met, MISSED; snapped, at once
        var cut=cast(5f,false);caught(cut,CONTACT,StoneFreeRules.ARM);cut.cutAt=CONTACT+BIND;
        assertEquals(LENGTH,cut.end(),1e-5);assertEquals(1,out(cut,CONTACT+BIND),1e-5,"its end still on them as it cuts");
        assertEquals(1,out(cut,cut.cutAt+HANG),1e-5,"and a moment more");assertEquals(0,out(cut,LENGTH),1e-6,"home as the server's cast is over");
        var miss=cast(Float.NaN,false);miss.missedAt=CONTACT;
        assertEquals(MISSED,miss.end(),1e-5);assertEquals(1,out(miss,CONTACT),1e-5,"at its full reach");assertEquals(0,out(miss,MISSED),1e-6);
        assertTrue(MISSED<LENGTH,"sooner home when it met no one");
        var snapped=cast(5f,false);caught(snapped,CONTACT,StoneFreeRules.ARM);snapped.snappedAt=.9f;
        assertEquals(.9f+SNAP,snapped.end(),1e-5);assertTrue(SNAP<REEL);
        // what was said last decides: snapped before all; cut before caught; caught before what was foreseen
        assertEquals(.3f,backAt(CONTACT,Float.NaN,Float.NaN,.3f,5f),1e-6);assertEquals(SNAP,backFor(CONTACT,Float.NaN,Float.NaN,.3f,5f),1e-6);
        assertEquals(1.5f+HANG,backAt(CONTACT,1.5f,Float.NaN,Float.NaN,5f),1e-6);
        assertEquals(.45f+BIND+HANG,backAt(.45f,Float.NaN,Float.NaN,Float.NaN,Float.NaN),1e-6);
        assertEquals(CONTACT+HANG+WAIT,backAt(Float.NaN,Float.NaN,Float.NaN,Float.NaN,Float.NaN),1e-6,"no one foreseen: as a miss, after waiting a moment for the word");
        assertEquals(CONTACT+BIND+HANG,backAt(Float.NaN,Float.NaN,Float.NaN,Float.NaN,5f),1e-6,"someone foreseen: as a catch");
        // a miss told before the thread is there does not bring it home before it has been out
        assertEquals(CONTACT+HANG,backAt(Float.NaN,Float.NaN,.2f,Float.NaN,Float.NaN),1e-6);
    }
    @Test void theCoilsWindDrawTightAndSpringOffAsTheLimbDoes(){
        var c=cast(5f,false);
        // nothing on anyone before the catch
        for(float t=0;t<=2;t+=FRAME){assertEquals(0,wound(c,t));assertEquals(0,tight(c,t));assertEquals(0,loose(c,t));assertEquals(0,bound(c,t));}
        caught(c,CONTACT,StoneFreeRules.ARM);
        assertEquals(0,wound(c,CONTACT),1e-6);assertEquals(1,wound(c,CONTACT+WRAP),1e-6,"round them well before it cuts");assertTrue(WRAP<BIND*.5f);
        // held from the catch through the second, whoever is still to be told of the cut
        assertTrue(bound(c,CONTACT+.15f)>.99f);assertTrue(bound(c,CONTACT+BIND-.01f)>.99f);
        // drawn tight in two pulls: as they wind, and all the way as the hand is snatched back just before the cut
        float wound=tight(c,CONTACT+WRAP*.5f+.4f);
        assertEquals(.55f,wound,1e-4);assertEquals(.55f,tight(c,CONTACT+BIND-SNATCH),1e-4);assertEquals(1,tight(c,CONTACT+BIND),1e-5,"tightest as it cuts");
        float was=0;for(float t=CONTACT;t<=CONTACT+BIND;t+=FRAME){assertTrue(tight(c,t)>=was-1e-6,"it slackens before the cut at "+t);was=tight(c,t);}
        // cut: the hold is let go and the coils spring away
        c.cutAt=CONTACT+BIND;
        assertEquals(0,loose(c,c.cutAt),1e-6);assertEquals(1,loose(c,c.cutAt+LOOSE),1e-5);
        assertTrue(bound(c,c.cutAt+.22f)<1e-5,"let go a moment after the cut");
        // snapped instead: off them from the snap
        var s=cast(5f,true);caught(s,CONTACT,StoneFreeRules.LEG);s.snappedAt=.8f;
        assertEquals(0,loose(s,.8f),1e-6);assertEquals(1,loose(s,.8f+LOOSE),1e-5);assertTrue(bound(s,.8f+.22f)<1e-5);
    }
    @Test void itsHandIsThrownOutStrainsAndIsSnatchedBackAsItCuts(){
        float[] w=new float[NAMES.size()];
        var c=cast(5f,false);caught(c,CONTACT,StoneFreeRules.ARM);c.cutAt=CONTACT+BIND;
        for(float t=0;t<=3;t+=FRAME){
            java.util.Arrays.fill(w,0);stances(c,t,w);
            float sum=0;for(int i=0;i<w.length;i++){assertTrue(w[i]>=-1e-5,NAMES.get(i)+" at "+t);sum+=w[i];}
            assertEquals(1,sum,1e-4,"at "+t);
            for(int i=0;i<w.length;i++)if(i!=GUARD&&i!=PUNCH_WIND&&i!=SEVER_CAST&&i!=SEVER_PULL)assertEquals(0,w[i],1e-6,NAMES.get(i)+" is none of the cast's");
        }
        java.util.Arrays.fill(w,0);stances(c,0,w);assertEquals(1,w[GUARD],1e-5,"from its guard");
        java.util.Arrays.fill(w,0);stances(c,.07f,w);assertTrue(w[PUNCH_WIND]>.6f,"its hand wound back first: "+w[PUNCH_WIND]);
        java.util.Arrays.fill(w,0);stances(c,CONTACT,w);assertEquals(1,w[SEVER_CAST],1e-4,"its hand thrown out as the thread arrives");
        java.util.Arrays.fill(w,0);stances(c,CONTACT+BIND*.6f,w);
        assertTrue(w[SEVER_PULL]>.1f&&w[SEVER_PULL]<.2f&&w[SEVER_CAST]>.8f,"straining a little through the hold: "+w[SEVER_PULL]);
        java.util.Arrays.fill(w,0);stances(c,c.cutAt+.03f,w);assertTrue(w[SEVER_PULL]>.95f,"snatched back as the limb comes off: "+w[SEVER_PULL]);
        java.util.Arrays.fill(w,0);stances(c,c.cutAt+HELD*.8f,w);assertTrue(w[SEVER_PULL]>.9f,"and held there a moment");
        java.util.Arrays.fill(w,0);stances(c,c.cutAt+HELD+.3f,w);assertEquals(1,w[GUARD],1e-4,"back in its guard as the thread is home");
        // snapped while it held: it never snatches its hand back (nothing is cut)
        var s=cast(5f,false);caught(s,CONTACT,StoneFreeRules.ARM);s.snappedAt=.9f;
        for(float t=0;t<=3;t+=FRAME){java.util.Arrays.fill(w,0);stances(s,t,w);assertTrue(w[SEVER_PULL]<=.14f+1e-5,"at "+t+": "+w[SEVER_PULL]);}
        // no one caught: never
        var m=cast(Float.NaN,false);m.missedAt=CONTACT;
        for(float t=0;t<=3;t+=FRAME){java.util.Arrays.fill(w,0);stances(m,t,w);assertEquals(0,w[SEVER_PULL],1e-6);}
        // it stands out to its user's right, clear of their own line to the one in the way, turned in to face where its thread goes
        float[] far=stand(cast(Float.NaN,false)),near=stand(cast(2f,false));
        assertEquals(far[0],near[0],1e-6);assertEquals(far[1],near[1],1e-6);assertTrue(far[1]>.7f,"to their right: "+far[1]);assertTrue(far[0]>.5f,"and ahead: "+far[0]);
        assertTrue(far[2]>0&&near[2]>far[2]&&near[2]<80,"turned in more to one who is near: "+far[2]+", "+near[2]);
        // its aura burns brighter as the thread runs out and again as it cuts
        assertEquals(0,glow(c,0),1e-6);assertTrue(glow(c,THROW+.08f)>.5f);assertTrue(glow(c,c.cutAt+.02f)>.9f);assertTrue(glow(c,c.cutAt+1.5f)<.01f);
    }
    @Test void theOneCaughtStrainsInTheCoilsWithoutAJump(){
        for(int part:new int[]{StoneFreeRules.ARM,StoneFreeRules.LEG}){
            MotionPose last=null;
            for(float time=0;time<=3;time+=FRAME){
                float tight=Math.min(1,time/2f);
                var p=tied(part,time,tight);
                for(float[] j:p.joint)for(float v:j)assertTrue(Float.isFinite(v)&&Math.abs(v)<75,"a joint at "+v+" degrees");
                for(int i=0;i<2;i++){assertTrue(Math.abs(p.elbow[i])<60);assertTrue(p.knee[i]>=0&&p.knee[i]<40,"a knee bent the wrong way: "+p.knee[i]);}
                if(last!=null){
                    for(int j=0;j<p.joint.length;j++)for(int k=0;k<3;k++)assertTrue(Math.abs(p.joint[j][k]-last.joint[j][k])<4,"a joint jumps "+(p.joint[j][k]-last.joint[j][k])+" degrees in a frame");
                    for(int i=0;i<2;i++){assertTrue(Math.abs(p.elbow[i]-last.elbow[i])<4);assertTrue(Math.abs(p.knee[i]-last.knee[i])<4);}
                }
                last=p;
            }
        }
        // the thread on their arm: both arms pinned to their sides; on their leg: their arms flung out for balance
        var arm=tied(StoneFreeRules.ARM,.4f,1);var leg=tied(StoneFreeRules.LEG,.4f,1);
        assertTrue(Math.abs(arm.joint[dev.sangwoo.celestialfall.combat.MotionPose.RIGHT_ARM][2])<12&&Math.abs(arm.joint[dev.sangwoo.celestialfall.combat.MotionPose.LEFT_ARM][2])<12);
        assertTrue(leg.joint[dev.sangwoo.celestialfall.combat.MotionPose.RIGHT_ARM][2]>30&&leg.joint[dev.sangwoo.celestialfall.combat.MotionPose.LEFT_ARM][2]<-30);
    }
    @Test void theCameraIsTuggedAtTheCatchAndShakenAtTheCut(){
        assertEquals(0,shake(.5f,Float.NaN,Float.NaN));
        float tug=0,cut=0;
        for(float t=0;t<=3;t+=FRAME/4){
            tug=Math.max(tug,shake(t,CONTACT,Float.NaN));cut=Math.max(cut,shake(t,CONTACT,CONTACT+BIND));
            assertTrue(shake(t,CONTACT,CONTACT+BIND)<=SHAKE+1e-5);
        }
        assertTrue(tug>.2f*SHAKE&&tug<=.35f*SHAKE+1e-5,"a small tug as it goes taut: "+tug);
        assertTrue(cut>.9f*SHAKE,"the cut shakes it: "+cut);assertTrue(SHAKE<=2.5f,"no more than the mod's heavy blows");
        assertTrue(shake(CONTACT+BIND+1.2f,CONTACT,CONTACT+BIND)<.01f,"and it is still again");
        assertEquals(0,shake(CONTACT-.1f,CONTACT,CONTACT+BIND),1e-6,"nothing before the thread is on them");
    }
    @Test void thePartIsOffForAsLongAsTheServerSays(){
        StandRush.ticks=100;
        var s=new Severed(7,1000);
        assertFalse(s.off(StoneFreeRules.ARM,0));assertFalse(s.off(StoneFreeRules.LEG,0));assertFalse(s.bleeds(0));
        // an arm off from the server's tick 1100 to 1300, bleeding until 1200
        s.since[StoneFreeRules.ARM]=1100;s.until[StoneFreeRules.ARM]=1100+StoneFreeRules.SEVER_LASTS;s.bleedSince=1100;s.bleedUntil=1100+StoneFreeRules.BLEED_LENGTH;
        assertTrue(s.off(StoneFreeRules.ARM,0));assertFalse(s.off(StoneFreeRules.LEG,0),"only the part that was cut");assertTrue(s.bleeds(0));
        StandRush.ticks=199;assertTrue(s.bleeds(.9f));assertTrue(s.off(StoneFreeRules.ARM,.9f));
        StandRush.ticks=200;assertFalse(s.bleeds(0),"the bleed is over five seconds on");assertTrue(s.off(StoneFreeRules.ARM,0),"the part still off");
        StandRush.ticks=299;assertTrue(s.off(StoneFreeRules.ARM,.99f));assertFalse(s.over());
        StandRush.ticks=300;assertFalse(s.off(StoneFreeRules.ARM,0),"back ten seconds on");
        assertFalse(s.over(),"kept a little longer (its sewing on is still drawn)");
        StandRush.ticks=341;assertTrue(s.over());
        // dead or gone: nothing of it is off any more, and what lay about fades
        StandRush.ticks=150;s.endedAt=s.now(0);
        assertTrue(s.ended());assertFalse(s.off(StoneFreeRules.ARM,0));assertFalse(s.bleeds(0));assertFalse(s.over());
        StandRush.ticks=150+(long)(FADE*20)+3;assertTrue(s.over());
        StandRush.ticks=0;
    }
    @Test void everySecondOfTheBleedingIsHeardTheLastOneToo(){
        // the server harms on the ticks 20, 40, 60, 80 and 100 after the cut (the last on the tick the bleeding ends):
        // the drops are heard on each of the five, once
        long since=1100,until=since+StoneFreeRules.BLEED_LENGTH;
        assertEquals(StoneFreeRules.BLEED_TICKS*StoneFreeRules.BLEED_EVERY,StoneFreeRules.BLEED_LENGTH);
        int heard=0,last=0;
        for(long now=since-5;now<=until+60;now++){
            int beat=StoneSever.bleedBeat(now,since,until,false);
            if(beat>last){last=beat;heard++;assertEquals(since+(long)beat*StoneFreeRules.BLEED_EVERY,now,"on the second's own tick");}
        }
        assertEquals(StoneFreeRules.BLEED_TICKS,heard,"one for each harm, the last one too");
        assertEquals(0,StoneSever.bleedBeat(since-1,since,until,false),"none before it bleeds");
        assertEquals(0,StoneSever.bleedBeat(since+19.9,since,until,false));assertEquals(1,StoneSever.bleedBeat(since+20,since,until,false));
        // sewn shut or over (dead, gone): nothing more is heard of it
        assertEquals(0,StoneSever.bleedBeat(since+60,since,since+50,true));assertEquals(0,StoneSever.bleedBeat(until,since,until,true));
        // one that never bled
        assertEquals(0,StoneSever.bleedBeat(since+40,StoneSever.NONE,StoneSever.NONE,false));
        // and the one in the world: its own clock, the last second heard as the bleeding is over
        StandRush.ticks=100;
        var s=new Severed(7,1000);
        s.bleedSince=1100;s.bleedUntil=1100+StoneFreeRules.BLEED_LENGTH;
        StandRush.ticks=199;assertEquals(4,StoneSever.bleedBeat(s));
        StandRush.ticks=200;assertFalse(s.bleeds(0));assertEquals(5,StoneSever.bleedBeat(s),"the fifth, on the tick of the last harm");
        StandRush.ticks=260;assertEquals(5,StoneSever.bleedBeat(s),"and no more after it");
        s.staunchedAt=s.now(0);assertEquals(0,StoneSever.bleedBeat(s));
        StandRush.ticks=0;
    }
    @Test void itsChanceIsTheSameEveryFrame(){
        double sum=0;
        for(int i=0;i<2000;i++){
            float h=hash(1234,i);assertTrue(h>=0&&h<1);assertEquals(h,hash(1234,i),"the same every time it is asked");sum+=h;
        }
        assertEquals(.5,sum/2000,.04,"spread evenly");
        assertNotEquals(hash(1,0),hash(2,0));assertNotEquals(hash(1,0),hash(1,1));
    }
    /** Blood thrown from the cut: when a drop comes to lie is found from its throw alone (StoneSeverFx.lands), so its mark is where it fell every frame. */
    @Test void aDropsLandingIsFoundFromItsThrow(){
        var toss=FxToss.over(new Vec3d(0,1.2,0),new Vec3d(2.5,3,-1),1.2,17,0,0,0);
        float lands=StoneSeverFx.lands(toss);
        assertTrue(lands>.2f&&lands<1.5f,"up and down again from waist height: "+lands);
        assertTrue(toss.at(lands+.001)[7]>.5,"lying from then on");assertTrue(toss.at(lands-.02)[7]<.5,"and still in the air just before");
        assertEquals(0,toss.at(lands+.001)[1],.02,"on the floor");
        double[] a=toss.at(lands+.001),b=toss.at(lands+2);
        assertEquals(a[0],b[0],1e-6,"it lies where it first fell (it does not bounce or slide)");assertEquals(a[2],b[2],1e-6);
        // thrown harder it flies longer; one that never comes down is never marked
        assertTrue(StoneSeverFx.lands(FxToss.over(new Vec3d(0,1.2,0),new Vec3d(2.5,6,-1),1.2,17,0,0,0))>lands);
        assertTrue(Float.isNaN(StoneSeverFx.lands(FxToss.free(new Vec3d(0,1.2,0),new Vec3d(1,1,0),1.2,17))));
        // the bleed's marks stay and fade as Crazy Diamond's blood does; nothing is drawn far away
        assertTrue(StoneSeverFx.MOST>=StoneSeverFx.SPRAY*4,"room for more than one cut's blood");
        assertTrue(StoneSeverFx.SPURT_DROPS*StoneFreeRules.BLEED_TICKS+StoneSeverFx.SPRAY<StoneSeverFx.MOST);
    }
    /** T is its key and nothing else's with the stand; the rest of the client asks the cast where it must. */
    @Test void theRestOfTheClientAsksTheSeveringThread()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        assertTrue(read(root+"mixin/client/KeyboardMixin.java").contains("StoneSever.key(window,key,action,modifiers)"),"T is taken by it");
        assertTrue(read(root+"client/CelestialFallClient.java").contains("StoneSever.initialize()"));
        assertTrue(read("src/main/resources/celestialfall.client.mixins.json").contains("\"StoneSeverLimbMixin\""),"the game's own two-legged bodies lose the part too");
        // one cast of the stand's at a time, as far as this client foresees
        assertTrue(read(root+"client/stand/StandRush.java").contains("!StoneSever.localSevering()"),"no rush foreseen through a cast");
        assertTrue(read(root+"client/stand/StonePunch.java").contains("!StoneSever.localSevering()"),"no strong punch foreseen through a cast");
        assertTrue(read(root+"client/stand/StoneBody.java").contains("!StoneSever.localSevering()"),"no sewing foreseen through a cast");
        String own=read(root+"client/stand/StoneSever.java");
        assertTrue(own.contains("!StandRush.localRushing()&&!StonePunch.localPunching()&&!StoneBody.localSewing()&&!localSevering()"),"nor a cast through them");
        // the stand is posed by it, its thread and the pieces are drawn, its light and blood are part of the one effect pass
        String presence=read(root+"client/stand/StonePresence.java");
        assertTrue(presence.contains("StoneSever.pose(sever,delta,look,into,scratch)")&&presence.contains("StoneSever.hand(sever,look,"));
        assertTrue(read(root+"client/stand/StandPresence.java").contains("StoneSeverRender.render("));
        String fx=read(root+"client/stand/StandRushFx.java");
        assertTrue(fx.contains("StoneSeverFx.prepare(")&&fx.contains("StoneSeverFx.tex(m)")&&fx.contains("StoneSeverFx.frame(f,camera)"));
        // the bodies: a player's, the dummy's (both of its models), armour, and what is held in a hand that is off
        assertTrue(read(root+"client/MotionPlayerModel.java").contains("StoneSever.hide(this,player)"));
        assertTrue(read(root+"client/TrainingDummyModel.java").contains("StoneSever.capture(this,d)"));
        assertTrue(read(root+"client/integration/GeckoDummyModel.java").contains("StoneSever.off(d,"));
        assertTrue(read(root+"mixin/client/GoldPartArmorMixin.java").contains("StoneSever.hideWorn(model,entity)"));
        assertTrue(read(root+"mixin/client/StandHeldItemFeatureMixin.java").contains("StoneSever.handHides(entity,arm)"));
        assertTrue(read(root+"client/CombatClient.java").contains("StoneSever.limbs(p,"),"a player caught is drawn bound");
        // the camera, and the damage numbers of one whose arm is off
        assertTrue(read(root+"client/kageno/KagenoCamera.java").contains("StoneSever.shake(delta)"));
        assertTrue(read(root+"client/kageno/HitFeedback.java").contains("StoneSever.dealt(mc.player)"));
        // (2.206.0) the dummy's limb pops back as a player's does
        assertTrue(read(root+"client/integration/GeckoDummyModel.java").contains("StoneSever.popped(d,"));
    }
    /**
     * (2.206.0, user request: "소리는 너가 새로 만들어 걍 어디서 다운로드 받아서") Its five sounds are its own: in sounds.json,
     * made by its tool from stretches of recordings that were downloaded (nothing synthesized), every recording's page
     * written down, each as long as its moment needs; none of another skill's is played by it any more.
     */
    @Test void itsSoundsAreItsOwnCutFromDownloadedRecordings()throws Exception{
        String own=read("src/main/java/dev/sangwoo/celestialfall/client/stand/StoneSever.java");
        String json=read("src/main/resources/assets/celestialfall/sounds.json"),tool=read("tools/stand/make_stone_t_sounds.py"),sources=read("third_party/stone-free-t-sounds/SOURCES.md");
        var files=java.util.Map.of(THROW_SOUND,.4f,BIND_SOUND,1.1f,CUT_SOUND,.7f,BLEED_SOUND,.5f,RETURN_SOUND,.25f);
        assertEquals(5,files.size());
        for(var e:files.entrySet()){
            String n=e.getKey();
            assertTrue(n.startsWith("stone_free_sever_"),n);
            assertTrue(json.contains("\""+n+"\"")&&json.contains("\"celestialfall:"+n+"\""),n+" in sounds.json");
            assertTrue(tool.contains("'"+n+"'"),n+" is made by the tool");assertTrue(sources.contains("`"+n+"`"),n+"'s recordings are written down");
            assertEquals(e.getValue(),GoldSoundsTest.seconds(Files.readAllBytes(Path.of("src/main/resources/assets/celestialfall/sounds/"+n+".ogg"))),.03f,n);
        }
        for(String old:new String[]{"xchara_slash","crazy_diamond_blood_splat","crazy_diamond_blood_patter"})assertFalse(own.contains("\""+old+"\""),old+" is another skill's");
        // every layer is a stretch of a recording, and every recording used has its page in the sources
        assertFalse(tool.contains("np.sin(")||tool.contains("np.random")||tool.contains("chirp("),"no tone or noise is made");
        var m=java.util.regex.Pattern.compile("L\\('(\\d{4})'").matcher(tool);int layers=0;
        while(m.find()){layers++;assertTrue(sources.contains("-s"+m.group(1)+".html"),"recording "+m.group(1)+" has its page in the sources");}
        assertTrue(layers>=20,"layers: "+layers);
        assertTrue(sources.contains("CC0 1.0 Universal"));
        // the throw's snap as the thread leaves the fingers; the coils are heard until the limb is off and no longer
        assertEquals(1,SOUND.length);assertEquals(THROW_SOUND,SOUND[0].sound());assertEquals(THROW,SOUND[0].at()+THROW_LEAD,1e-6);
        assertTrue(files.get(BIND_SOUND)>=BIND&&files.get(BIND_SOUND)<=BIND+.15f,"the coils' sound lasts to the cut");
        // each second of the bleeding is pitched a little differently from the one before
        for(int b=1;b<=StoneFreeRules.BLEED_TICKS;b++){
            float p=bleedPitch(b);assertTrue(p>=.95f&&p<=1.05f,"its own pitch, near enough: "+p);
            if(b>1)assertNotEquals(bleedPitch(b-1),p);
        }
        for(float v:new float[]{THROW_VOLUME,BIND_VOLUME,CUT_VOLUME,BLEED_VOLUME,RETURN_VOLUME})assertTrue(v>.5f&&v<=1,"heard: "+v);
    }
    /**
     * (2.206.0, user request: "적은 왜 실로 돌아오는데 그냥 뿅 하고 다시 생기게") The part is back with a pop: its piece lies
     * where it fell to the last frame and nothing fetches it; then it is gone and the limb springs out of the stump.
     */
    @Test void thePartPopsBackAndNothingFetchesIt()throws Exception{
        // the limb's size as it is back: small, over its size in a moment, its own size after
        assertEquals(1,pop(-.01f),1e-6,"as it is before");assertEquals(1,pop(Float.NaN),1e-6);
        assertEquals(POP_FROM,pop(0),1e-6,"out of the stump");
        assertEquals(POP_OVER,pop(POP*POP_PEAK),1e-4,"a little over its size");
        assertEquals(1,pop(POP),1e-6);assertEquals(1,pop(5),1e-6);
        float most=0,before=pop(0);
        for(float t=0;t<POP;t+=1/240f){
            float k=pop(t);most=Math.max(most,k);
            assertTrue(Math.abs(k-before)<.15f,"it springs out fast, but in one piece: "+t);before=k;
            assertTrue(k>=POP_FROM-1e-6&&k<=POP_OVER+1e-6);
        }
        assertEquals(POP_OVER,most,.01);assertEquals(1,before,.02,"settled by its end");
        assertTrue(POP<=.3f&&POP_OVER>1.1f&&POP_FROM<.5f,"a pop: at once, not a growing");
        // heard once, as its time is up; not of one that is dead or gone, nor of a part that was never off
        long since=1000,until=since+StoneFreeRules.SEVER_LASTS;
        assertFalse(pops(until-1,since,until,false,false));assertTrue(pops(until,since,until,false,false));assertTrue(pops(until+7,since,until,false,false));
        assertFalse(pops(until,since,until,false,true),"once");assertFalse(pops(until,since,until,true,false),"not of one that is over");
        assertFalse(pops(until,NONE,NONE,false,false),"never off");
        // the one in the world: off to its time, then popping, then as it is
        long was=StandRush.ticks;
        try{
            var s=new Severed(7,1000);
            s.since[0]=1000;s.until[0]=1000+StoneFreeRules.SEVER_LASTS;
            StandRush.ticks=StoneFreeRules.SEVER_LASTS-1;
            assertTrue(s.off(0,0));assertEquals(1,s.pop(0,0),1e-6);assertEquals(1,s.pop(1,0),1e-6,"the other was never off");
            // its piece: where it fell, whole, to the last frame before
            var piece=new Piece(0,false,1000,new Vec3d(0,1.2,0),new org.joml.Quaternionf(),.9375f,4,6,-1,3,new Vec3d(2.6,4,1),0,77);
            s.pieces[0]=piece;
            var place=new StoneSeverRender.Place();
            assertTrue(StoneSeverRender.where(s,0,.99f,place),"there to the last frame");
            Vec3d last=place.at;
            assertEquals(1,place.alpha,1e-6,"whole");
            assertEquals(piece.floor+piece.across*.5/16*piece.scale,last.y,.02,"on the floor");
            StandRush.ticks=StoneFreeRules.SEVER_LASTS-60;assertTrue(StoneSeverRender.where(s,0,0,place));
            assertEquals(0,place.at.distanceTo(last),1e-6,"lying where it fell all the while: nothing draws it back");
            assertTrue(Math.hypot(last.x,last.z)>.5,"and that is away from the body: "+last);
            // its time up: gone from the floor, the limb on the body at once (small, then over its size, then as it is)
            StandRush.ticks=StoneFreeRules.SEVER_LASTS;
            assertFalse(StoneSeverRender.where(s,0,0,place),"gone as the part is back");
            assertFalse(s.off(0,0),"the limb is drawn again from this very tick");
            assertEquals(POP_FROM,s.pop(0,0),1e-6);assertTrue(s.pop(0,.5f)>POP_FROM);
            StandRush.ticks=StoneFreeRules.SEVER_LASTS+2;assertTrue(s.pop(0,0)>1,"over its size a moment on");
            StandRush.ticks=StoneFreeRules.SEVER_LASTS+10;assertEquals(1,s.pop(0,0),1e-6);
            // one that is over (dead, gone) does not pop
            s.endedAt=s.now(0);StandRush.ticks=StoneFreeRules.SEVER_LASTS+1;assertEquals(1,s.pop(0,0),1e-6);
        }finally{StandRush.ticks=was;}
        // no thread and no stitches are left of its coming back (the sewing shut of a bleed, Y held, keeps its own ring)
        String root="src/main/java/dev/sangwoo/celestialfall/";
        String own=read(root+"client/stand/StoneSever.java"),render=read(root+"client/stand/StoneSeverRender.java"),fx=read(root+"client/stand/StoneSeverFx.java");
        assertFalse(own.contains("TETHER")||render.contains("tether")||render.contains("TETHER")||fx.contains("TETHER")||fx.contains("pulled"));
        assertEquals(1,fx.split("Shape\\.RING_LINES",-1).length-1,"the stitches' ring is only the sewing's");
        assertTrue(fx.indexOf("Shape.RING_LINES")<fx.indexOf("back with a pop"),"and not the pop's");
        assertTrue(own.contains("RETURN_SOUND,RETURN_VOLUME"),"heard as it pops");
    }
    private static String read(String path)throws Exception{return Files.readString(Path.of(path));}
}
