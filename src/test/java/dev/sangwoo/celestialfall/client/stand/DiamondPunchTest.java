package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondPunch;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's R, the blow that comes back, as it is drawn (2.171.0): the stand smooth at 60 fps through every way it
 * can go (nobody in its way, a guard taking it, whom it struck dragged home, the piece fallen out of them, stopped short
 * at any moment, its word heard late); wound up with its fist drawn far back, landing as the server's blow does and
 * fastest as it lands; its fist held out at whom it struck until the floor is mended, then drawn back with them as they
 * come home; the sound's blow on the frame the fist lands; whom it throws leaning back, dragged home chest first, set
 * down again, never jumping. (2.172.0) The strong punch goes back to its guard as any other (nothing pulls whom it struck
 * back by itself); a call (R in the restoration mode) reaches for them, holds out as the light gathers, yanks them home
 * as the pull begins and goes back, smooth however it goes (at once, waiting for its light, stopped short, over the punch
 * still going back); whom it struck wait in their window, the restore on the call's clock; the heal punch moves as the
 * strong one.
 */
class DiamondPunchTest {
    static final float FRAME=1/60f;
    static DiamondPunch.Punch punch(float aim){return new DiamondPunch.Punch(0,0,0,30,aim,9);}
    /** One that lands at {@code heard} (as heard here) and did {@code did} there. */
    static DiamondPunch.Punch landed(float heard,int did){var p=punch(2.6f);p.landedAt=heard;p.did=did;p.struck=7;return p;}
    /** Runs a punch frame by frame from the stand at rest beside its user; no bone, arm or place jumps; it ends at rest again. */
    private void watch(DiamondPunch.Punch p,String what,Runnable atLanding)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float arm=1,engage=0,ahead=Float.NaN;boolean shown=false;
        float heard=p.landedAt;if(atLanding!=null)p.landedAt=Float.NaN;
        for(float t=0;t<=4f;t+=FRAME){
            // the word of what the blow did comes when it was heard
            if(atLanding!=null&&Float.isNaN(p.landedAt)&&t>=heard)atLanding.run();
            float delta=DiamondRushTest.clock(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=DiamondPunch.pose(p,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,q);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],q)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],q)+" degrees in a frame at "+t+" ("+what+")");
                // (its whole body lunges in behind the punch, some three quarters of a block, fastest as it lands: up to a tenth
                // of a block a frame then, as the generator's two stances have it; no more)
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(q[i]-last[b][i])<2.2f,names.get(b)+" moves "+(q[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=q.clone();
            }
            assertTrue(Math.abs(look.armR-arm)<.05,"its arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            if(on&&shape.engage>.05f){
                if(!Float.isNaN(ahead))assertTrue(Math.abs(shape.ahead-ahead)<.08,"it jumps in place at "+t+" ("+what+"): "+ahead+" to "+shape.ahead);
                ahead=shape.ahead;
            }
            arm=look.armR;engage=shape.engage;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,arm,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
    }
    private void watch(DiamondPunch.Punch p,String what)throws Exception{watch(p,what,null);}

    @Test void everyWayItCanGoItMovesWithoutAJumpAt60fps()throws Exception{
        watch(landed(DiamondPunch.CONTACT,CrazyDiamondPunch.NOBODY),"nobody in its way");
        watch(landed(DiamondPunch.CONTACT,CrazyDiamondPunch.GUARDED),"a guard took it");
        watch(landed(DiamondPunch.CONTACT,CrazyDiamondPunch.PERFECT),"a perfect guard took it");
        watch(landed(DiamondPunch.CONTACT,CrazyDiamondPunch.STRUCK),"whom it struck dragged home");
        var dropped=landed(DiamondPunch.CONTACT,CrazyDiamondPunch.STRUCK);dropped.droppedAt=1.05f;
        watch(dropped,"the piece fallen out of them before the floor is mended");
        var atPull=landed(DiamondPunch.CONTACT,CrazyDiamondPunch.STRUCK);atPull.droppedAt=DiamondPunch.CONTACT+DiamondPunch.PULL_AFTER-.01f;
        watch(atPull,"the piece fallen out of them as the floor is mended");
        // (2.172.0) the heal punch moves as the strong one
        var heal=landed(DiamondPunch.CONTACT,CrazyDiamondPunch.HEALED);heal.heal=true;
        watch(heal,"the heal punch");
    }
    @Test void itsWordHeardLateTheStandHoldsOnUntilItComes()throws Exception{
        // its own punch, drawn here as its key went down: what the blow did comes a round trip after it lands
        for(float late:new float[]{.05f,.2f,.45f,.8f})for(int did:new int[]{CrazyDiamondPunch.NOBODY,CrazyDiamondPunch.GUARDED,CrazyDiamondPunch.STRUCK}){
            var p=landed(DiamondPunch.CONTACT+late,did);p.here=true;
            int d=did;watch(p,"heard "+late+" s late, did "+did,()->{p.landedAt=DiamondPunch.CONTACT+late;p.did=d;});
        }
    }
    @Test void stoppedShortAtAnyMomentItTurnsBackToItsGuardWithoutAJump()throws Exception{
        for(float at:new float[]{0,.1f,.3f,.44f,.52f,.59f}){
            var p=punch(Float.NaN);p.stopped=at;
            watch(p,"stopped at "+at);
            float[] w=new float[NAMES.size()];DiamondPunch.stances(p,at+DiamondPunch.CUT,w);
            assertEquals(1,w[GUARD],1e-4,"in its guard "+DiamondPunch.CUT+" s after it was stopped at "+at);
        }
    }
    @Test void itWindsUpItsFistFarBackAndLandsAsTheServersBlowDoesFastestAsItLands(){
        for(var skin:DiamondSkin.values()){
            assertEquals(CrazyDiamondRules.PUNCH_CONTACT/20f,DiamondPunch.CONTACT,1e-6,"its fist lands on the server's tick");
            assertEquals(CrazyDiamondRules.PUNCH_LENGTH/20f,DiamondPunch.LENGTH,1e-6);
            assertEquals(CrazyDiamondRules.PULL_AFTER/20f,DiamondPunch.PULL_AFTER,1e-6);assertEquals(CrazyDiamondRules.PULL_TICKS/20f,DiamondPunch.PULL,1e-6);
            var p=punch(Float.NaN);p.skin=skin;float[] w=new float[NAMES.size()];
            DiamondPunch.stances(p,0,w);assertEquals(1,w[GUARD],1e-5,"from its guard");
            java.util.Arrays.fill(w,0);DiamondPunch.stances(p,DiamondPunch.LOAD-.01f,w);assertEquals(1,w[DORA_WIND],1e-5,"wound up and held");
            java.util.Arrays.fill(w,0);DiamondPunch.stances(p,DiamondPunch.CONTACT,w);assertEquals(1,w[DORA],1e-5,"at full stretch as it lands");
            // wound up, its right fist is drawn back past its shoulder, behind the stand; thrown, far out in front
            float[] wound=DiamondRush.grown(skin,DORA_WIND,1,1),thrown=DiamondRush.grown(skin,DORA,1,1);
            assertTrue(wound[0]<-.3f,"wound up behind it: "+wound[0]);assertTrue(thrown[0]>1.4f,"thrown far out: "+thrown[0]);
            // faster and faster, fastest as it lands
            float lastStep=0;float[] prev=DiamondPunch.fist(p,DiamondPunch.LOAD);
            for(float t=DiamondPunch.LOAD+FRAME;t<=DiamondPunch.CONTACT+1e-4f;t+=FRAME){
                float[] f=DiamondPunch.fist(p,t);float step=f[0]-prev[0];
                assertTrue(step>=lastStep-1e-4,"faster and faster at "+t);
                lastStep=step;prev=f;
            }
            assertTrue(lastStep>.2f,"fastest as it lands: "+lastStep+" blocks in a frame");
        }
    }
    /** (2.172.0) A call whose light comes {@code wait} seconds after its press (0: at once), as heard here. */
    static DiamondPunch.Call call(float wait){return new DiamondPunch.Call(0,-Math.round(wait*20),0,7,30);}
    /**
     * (2.172.0) Runs a call frame by frame from the stand at rest beside its user (over {@code punch}, still going back, as
     * DiamondPresence lays the newer over the older: null, none); no bone, arm or place jumps; it ends at rest again.
     */
    private void watch(DiamondPunch.Call k,DiamondPunch.Punch punch,String what)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();
        var shape=new GoldRush.Shape();var shape2=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float arm=1,engage=0,ahead=Float.NaN;boolean shown=false;
        for(float t=0;t<=4f;t+=FRAME){
            float delta=DiamondRushTest.clock(t);
            look.only(IDLE);look.armL=look.armR=1;shape.clear();boolean front=false;
            // the oldest laid first, the newer over it (DiamondPresence)
            if(punch!=null&&DiamondPunch.pose(punch,delta,look,shape,scratch))front=true;
            var into=front?shape2:shape;if(front)shape2.clear();
            boolean on=DiamondPunch.pose(k,delta,look,into,scratch);shown|=on;
            if(on&&front)shape.over(shape2);
            if(!on&&!front)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,q);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],q)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],q)+" degrees in a frame at "+t+" ("+what+")");
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(q[i]-last[b][i])<2.2f,names.get(b)+" moves "+(q[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=q.clone();
            }
            assertTrue(Math.abs(look.armR-arm)<.05,"its arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            if((on||front)&&shape.engage>.05f){
                if(!Float.isNaN(ahead))assertTrue(Math.abs(shape.ahead-ahead)<.08,"it jumps in place at "+t+" ("+what+"): "+ahead+" to "+shape.ahead);
                ahead=shape.ahead;
            }
            arm=look.armR;engage=shape.engage;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,arm,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
    }
    @Test void theStrongPunchGoesBackToItsGuardAsAnyOtherNothingPullsThemBack(){
        // (2.172.0) whom it struck is not held out at: the piece waits in them for a call of its own
        for(int did:new int[]{CrazyDiamondPunch.NOBODY,CrazyDiamondPunch.GUARDED,CrazyDiamondPunch.STRUCK,CrazyDiamondPunch.HEALED}){
            var p=landed(DiamondPunch.CONTACT,did);
            assertEquals(DiamondPunch.GUARDED,p.end(),1e-5,"in its guard as Gold Experience's overdrive is (did "+did+")");
            float[] w=new float[NAMES.size()];DiamondPunch.stances(p,DiamondPunch.GUARDED,w);
            assertEquals(1,w[GUARD],1e-4,"in its guard (did "+did+")");
        }
    }
    @Test void aCallReachesForThemHoldsOutAsTheLightGathersAndYanksThemHomeAsThePullBegins(){
        // its clock: the restoring light from 0, the pull LEAD on, as 2.171.1's from the soonest call
        assertEquals(CrazyDiamondRules.RESTORE_LEAD/20f,DiamondPunch.LEAD,1e-6);
        assertEquals(DiamondRestore.PULL_AFTER-DiamondRestore.CALL,DiamondPunch.LEAD,1e-6,"the light LEAD before the pull, as 2.171.1's");
        assertEquals(CrazyDiamondRules.WINDOW/20f,DiamondPunch.WINDOW,1e-6);
        var k=call(0);float[] w=new float[NAMES.size()];
        DiamondPunch.stances(k,0,w);assertEquals(1,w[GUARD],1e-5,"from its guard");
        for(float c=DiamondPunch.REACH;c<DiamondPunch.LEAD;c+=.02f){
            java.util.Arrays.fill(w,0);DiamondPunch.stances(k,c,w);
            assertEquals(1,w[DORA],1e-4,"its fist held out toward them at "+c);
        }
        // yanked back as the pull begins, fastest at first, never out again; drawn back as far as it goes before they arrive
        float last=Float.MAX_VALUE,lastStep=Float.MAX_VALUE;
        for(float c=DiamondPunch.LEAD;c<=DiamondPunch.LEAD+DiamondPunch.YANK_TIME+1e-4f;c+=FRAME){
            float x=DiamondPunch.fist(k,c)[0];
            assertTrue(x<=last+1e-4,"drawn back, never out again, at "+c);
            if(last!=Float.MAX_VALUE){float step=last-x;assertTrue(step<=lastStep+1e-3,"slower and slower (fastest as it yanks) at "+c);lastStep=step;}
            last=x;
        }
        assertEquals(DiamondPunch.YANK,DiamondPunch.yank(k,DiamondPunch.LEAD+DiamondPunch.YANK_TIME),1e-4,"yanked all the way");
        assertEquals(DiamondPunch.YANK,DiamondPunch.yank(k,DiamondPunch.LEAD+DiamondPunch.PULL),1e-4,"held as it drags them");
        // it steps back as it yanks; in its guard once they are home, then its user's shoulder
        var look=new CrazyDiamondLook().only(IDLE);var shape=new GoldRush.Shape();var scratch=new float[NAMES.size()];
        DiamondPunch.pose(k,DiamondRushTest.clock(DiamondPunch.LEAD-.01f),look,shape,scratch);float before=shape.ahead;
        DiamondPunch.pose(k,DiamondRushTest.clock(DiamondPunch.LEAD+DiamondPunch.YANK_TIME),look,shape,scratch);
        assertEquals(DiamondPunch.STEP_BACK,before-shape.ahead,.02,"stepped back as it yanks them");
        assertEquals(DiamondPunch.LEAD+DiamondPunch.PULL+DiamondPunch.BACK_HOME,k.end(),1e-5);
        java.util.Arrays.fill(w,0);DiamondPunch.stances(k,k.end(),w);assertEquals(1,w[GUARD],1e-4,"in its guard once they are home");
        // the light in its fist: gathering as it reaches, all there as it yanks, out once they are home
        assertEquals(0,DiamondPunch.callLight(k,-.06f),1e-6);assertTrue(DiamondPunch.callLight(k,DiamondPunch.LEAD)>.97f);
        assertEquals(0,DiamondPunch.callLight(k,DiamondPunch.LEAD+DiamondPunch.PULL+.15f),1e-6);
        // stopped before the pull (the piece fell out of them): no yank, back to its guard at once
        var stopped=call(0);stopped.stopped=.2f;
        assertEquals(0,DiamondPunch.yank(stopped,.5f),1e-6);assertEquals(.2f+DiamondPunch.CUT,stopped.end(),1e-5);
        assertEquals(0,DiamondPunch.callLight(stopped,.35f),1e-6,"its light gone with it");
    }
    @Test void aCallMovesWithoutAJumpAt60fpsHoweverItGoes()throws Exception{
        watch(call(0),null,"at once");
        watch(call(.25f),null,"pressed sooner than the soonest: waiting for its light");
        for(float at:new float[]{0,.1f,.25f,.31f,.45f,.7f}){var k=call(0);k.stopped=at;watch(k,null,"stopped short at "+at);}
        // over its strong punch still going back to its guard (R in the restoration mode as soon as it may)
        for(float press:new float[]{.75f,.95f,1.15f}){
            var p=landed(DiamondPunch.CONTACT,CrazyDiamondPunch.STRUCK);
            float soonest=DiamondPunch.CONTACT+CrazyDiamondRules.CALL_SOONEST/20f,light=Math.max(press,soonest);
            // made as its key went down (its press here), its clock from its light
            var k=new DiamondPunch.Call(0,Math.round((press-light)*20),Math.round(press*20),7,30);
            watch(k,p,"called at "+press+" over its punch");
        }
    }
    @Test void itsSoundsBlowFallsOnTheFrameTheFistLands()throws Exception{
        assertEquals(DiamondPunch.CONTACT,DiamondPunch.SOUND_AT+DiamondPunch.IMPACT_AT,1e-6);
        assertEquals(0,Math.round(DiamondPunch.SOUND_AT*20)-DiamondPunch.SOUND_AT*20,1e-4,"on a tick");
        assertEquals("crazy_diamond_punch",DiamondPunch.SOUND[0].sound());
        // the tool that cut the user's recording put its blow there
        var tool=Files.readString(Path.of("tools/stand/cut_dora_punch.py"));
        var m=Pattern.compile("(?m)^IMPACT_AT = ([0-9.]+)").matcher(tool);assertTrue(m.find());
        assertEquals(Float.parseFloat(m.group(1)),DiamondPunch.IMPACT_AT,1e-6);
        double length=GoldSoundsTest.seconds(Files.readAllBytes(GoldSoundsTest.ASSETS.resolve("sounds/crazy_diamond_punch.ogg")));
        assertTrue(length>DiamondPunch.IMPACT_AT+.8,"its voice rings on after the blow: "+length+" s");
        assertTrue(length<2.5,"and is gone soon after: "+length+" s");
    }
    @Test void whomItThrowsLeansBackIsDraggedHomeChestFirstAndIsSetDownWithoutAJump(){
        var guarded=new DiamondPunch.Flung(null,2,0,false,null,3,0);
        // (2.172.0) called at the soonest (as 2.171's fixed time) and later in the window
        for(float called:new float[]{DiamondRestore.CALL,2.3f,4.9f}){
            var struck=new DiamondPunch.Flung(null,1,0,true,net.minecraft.util.math.Vec3d.ZERO,3,0);
            struck.calledAt=called;
            float pull=called+DiamondPunch.LEAD,home=pull+DiamondPunch.PULL;
            assertEquals(DiamondRestore.PULL_AFTER,struck.rt(pull),1e-5,"the restore's clock: the pull at 2.171.1's");
            assertTrue(DiamondPunch.lean(struck,.08f)>20,"thrown back with the blow");
            assertTrue(DiamondPunch.lean(guarded,.08f)>8&&DiamondPunch.lean(guarded,.08f)<DiamondPunch.lean(struck,.08f),"less through a guard");
            // (2.171.1) dragged home tipped on toward it, its feet trailing (turned to face it, its belly first: DiamondRestoreTest)
            assertTrue(DiamondPunch.lean(struck,home-.05f)<-10,"dragged home tipped on toward it (called at "+called+")");
            assertEquals(0,DiamondPunch.lean(struck,home+.6f),.5,"upright again soon after");
            float last=0;
            for(float t=0;t<=home+1.5f;t+=FRAME){float l=DiamondPunch.lean(struck,t);assertTrue(Math.abs(l-last)<12,"leans "+(l-last)+" degrees in a frame at "+t+" (called at "+called+")");last=l;}
            assertTrue(struck.pulls()&&struck.holds(.5f)&&struck.holds(home-.01f)&&!struck.holds(home+.01f),"the piece in them until they are home");
        }
        assertEquals(0,DiamondPunch.lean(guarded,1.5f),.01,"one a guard took upright again, never dragged");
        float last=0;
        for(float t=0;t<=2.5f;t+=FRAME){float l=DiamondPunch.lean(guarded,t);assertTrue(Math.abs(l-last)<12,"leans "+(l-last)+" degrees in a frame at "+t);last=l;}
        assertFalse(guarded.holds(.5f),"no piece in one a guard took");
        // (2.172.0) not called: it waits in them through its window, upright, and falls out of them at its end
        var waits=new DiamondPunch.Flung(null,4,0,true,net.minecraft.util.math.Vec3d.ZERO,3,0);
        assertTrue(waits.waiting(.1f)&&waits.waiting(DiamondPunch.WINDOW-.01f)&&!waits.waiting(DiamondPunch.WINDOW+.01f),"waiting in its window");
        assertTrue(waits.holds(DiamondPunch.WINDOW-.01f),"in them all through it");
        assertEquals(0,DiamondPunch.lean(waits,3f),.05,"upright, nothing drags them");
        assertTrue(waits.rt(3f)<-1e5f,"nothing of the restore");
        waits.droppedAt=DiamondPunch.WINDOW;
        assertFalse(waits.pulls());assertFalse(waits.holds(DiamondPunch.WINDOW+.01f),"fallen out of them");assertFalse(waits.waiting(1f));
        var fell=new DiamondPunch.Flung(null,3,0,true,net.minecraft.util.math.Vec3d.ZERO,3,0);fell.droppedAt=.5f;
        assertFalse(fell.pulls());assertTrue(fell.holds(.4f));assertFalse(fell.holds(.6f),"fallen out of them");
    }
    /**
     * One dragged home as another client draws them (2.171.0): the game draws what the server tells three ticks smoothed
     * (told every tick, two or three, a tick or two late); drawn on the piece's way and home, then let go home without a
     * jump; let go too when something else takes them off again once home.
     */
    @Test void oneDraggedHomeIsDrawnOnThePiecesWayAndLetGoHomeWithoutAJump(){
        Vec3d from=new Vec3d(7.7,.4,1.2),home=Vec3d.ZERO;
        int n=CrazyDiamondRules.PULL_TICKS;
        // (2.172.0) called at the soonest (2.171's fixed time) or later in its window
        for(int callTick:new int[]{CrazyDiamondRules.CALL_SOONEST,47})
        for(int rate=1;rate<=3;rate++)for(int late=0;late<=2;late++)for(int away=0;away<=1;away++){
            int pulled=(int)CrazyDiamondRules.pullBegins(callTick);
            String what="called "+callTick+", told every "+rate+", "+late+" late"+(away==1?", taken off home":"");
            boolean off=away==1;
            var f=new DiamondPunch.Flung(null,7,0,true,home,9,0);f.from=from;f.calledAt=callTick/20f;
            // the server's place of them as tick s ends: where they landed, on the piece's way (a tick ahead of this clock),
            // home; then (off) pushed away a tick after they are home
            java.util.function.IntFunction<Vec3d> server=s->{
                if(s<pulled)return from;
                if(s<pulled+n){double[] a=CrazyDiamondRules.pullAt(from.x,from.y,from.z,home.x,home.y,home.z,(s-pulled+1)/(double)n);return new Vec3d(a[0],a[1],a[2]);}
                return off&&s>pulled+n?home.add(Math.min(4,(s-pulled-n)*.5),0,0):home;
            };
            Vec3d pos=from,prev=from,target=from,last=from;int steps=0;boolean held=false,letGo=false;double planned=0;
            for(int c=1;c<=pulled+74;c++){
                // the game here: each tick it takes what it was last told and goes a third, a half, all of the way (the
                // server tells it only when they have moved)
                prev=pos;
                int told=c-late;if(told>=0&&told%rate==0&&!server.apply(told).equals(target)){target=server.apply(told);steps=3;}
                if(steps>0){pos=pos.add(target.subtract(pos).multiply(1.0/steps));steps--;}
                for(int k=0;k<3;k++){
                    float delta=k/3f,t=(c+delta)/20f;
                    Vec3d drawn=prev.lerp(pos,delta);
                    var o=DiamondPunch.dragged(f,t,drawn,pos);
                    Vec3d at=o==null?drawn:drawn.add(o);
                    double u=(f.rt(t)-DiamondPunch.PULL_AFTER)/DiamondPunch.PULL;
                    if(u>=0&&u<=1){
                        assertNotNull(o,what+": drawn on the piece's way at "+t);
                        double[] a=CrazyDiamondRules.pullAt(from.x,from.y,from.z,home.x,home.y,home.z,u);
                        assertEquals(0,at.distanceTo(new Vec3d(a[0],a[1],a[2])),1e-9,what+": on the server's way at "+t);
                        double[] b=CrazyDiamondRules.pullAt(from.x,from.y,from.z,home.x,home.y,home.z,Math.max(0,u-1/(3.0*n)));
                        planned=Math.max(planned,new Vec3d(a[0],a[1],a[2]).distanceTo(new Vec3d(b[0],b[1],b[2])));
                    }
                    if(o!=null&&u>1){held=true;if(Float.isNaN(f.letAt)||f.rt(t)<=f.letAt)assertEquals(0,at.distanceTo(home),1e-9,what+": home at "+t);}
                    double step=at.distanceTo(last),game=drawn.distanceTo(prev.lerp(pos,Math.max(0,delta-1/3f)));
                    if(o==null&&held&&!letGo){
                        letGo=true;
                        if(off)assertTrue(f.letAt<DiamondPunch.PULL_AFTER+DiamondPunch.PULL+DiamondPunch.SETTLE,what+": let go as they are taken off, not at the end of its while: "+f.letAt);
                        else assertTrue(step<.02,what+": let go home without a jump, "+step+" blocks at "+t);
                    }
                    // a frame's step: the piece's way's, the game's own, or (let go) the slide over to the game's
                    assertTrue(step<=Math.max(planned,game)+.3,what+": "+step+" blocks in a frame at "+t);
                    last=at;
                }
            }
            assertTrue(held&&letGo,what+": held home, then let go");
            assertEquals(0,last.distanceTo(off?home.add(4,0,0):home),.02,what+": drawn where the game has them in the end");
        }
    }
    @Test void itsShakeComesInOverAFrameOrTwoAsItLands(){
        assertEquals(0,DiamondRushHits.bump(DiamondPunch.CONTACT-.05f,DiamondPunch.CONTACT,DiamondPunch.SHAKE_TAU),1e-6,"none before it lands");
        float a=DiamondRushHits.bump(DiamondPunch.CONTACT-.01f,DiamondPunch.CONTACT,DiamondPunch.SHAKE_TAU),b=DiamondRushHits.bump(DiamondPunch.CONTACT+.015f,DiamondPunch.CONTACT,DiamondPunch.SHAKE_TAU);
        assertTrue(a>0&&a<1&&b>.95f,"in over a frame or two: "+a+", "+b);
        assertTrue(DiamondRushHits.bump(DiamondPunch.CONTACT+.4f,DiamondPunch.CONTACT,DiamondPunch.SHAKE_TAU)<.02f,"gone soon after");
        // (2.172.0) the heal punch: its user's a little, whom it heals not at all (DiamondPunch.shake)
        assertTrue(DiamondPunch.HEAL_SHAKE>0&&DiamondPunch.HEAL_SHAKE*DiamondPunch.SHAKE<.6f,"the heal punch shakes its user's a little: "+DiamondPunch.HEAL_SHAKE);
    }
}
