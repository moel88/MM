package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.util.UUID;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's beatdown as it is drawn (G, 2.176.0; 2.179.0 made anew on its clip's sound: seized by the collar, a
 * great blow, the rush, the last blow sending them flying to crash into the ground): its stand smooth at 60 fps through
 * its opening punch (met, no one there, stopped short) and its cutscene (to its end, cut short at any moment, its
 * cutscene's word heard late); its seizing hand at their collar, its great blow and its last landing in them, fastest as
 * they land, the rush's fists landing in them; the one struck held up, beaten, sent flying, turning over all the way,
 * crashing in on their back where they come down and getting up (or not), never through the ground and never with a
 * jump; its user's and their limbs; its camera's shots (out of every body by a long way, the two framed, steady within
 * each, shaken but never turned but by the last two blows); its camera swung back to its user.
 */
class DiamondBeatdownTest {
    static final float FRAME=1/60f;
    static final UUID USER=new UUID(11,12),VICTIM=new UUID(13,14);
    static final float LANDS=DiamondBeatdown.LANDS,FIRST=DiamondBeatdown.FIRST,DRAW=DiamondBeatdown.DRAW,FINAL=DiamondBeatdown.FINAL,
        LAUNCH=DiamondBeatdown.LAUNCH,CRASH=DiamondBeatdown.CRASH,STILL=DiamondBeatdown.STILL,END=DiamondBeatdown.END;

    /** Sets this client's clock to {@code t} seconds on a beatdown heard at its start; returns the frame's part of a tick. */
    static float clock(float t){long whole=(long)Math.floor(t*20+1e-4);DiamondBeatdown.ticks=whole;return Math.max(0,t*20-whole);}
    /** An opening punch begun at {@code start}, heard at once, its user at the origin facing {@code yaw}, the first one in its way {@code aim} blocks ahead. */
    static DiamondBeatdown.Beat punch(float yaw,long start,float aim){DiamondBeatdown.ticks=0;return new DiamondBeatdown.Beat(USER,start,0,yaw,aim);}
    /**
     * One that struck someone standing three blocks ahead on flat ground: its cutscene as the server tells it (held a
     * little further back, lifted and driven along the rush, sent flying its whole way on to come down on the ground).
     */
    static DiamondBeatdown.Beat scene(float yaw,long start){
        var b=punch(yaw,start,2.7f);
        b.scene=true;b.sceneAt=LANDS;b.landedAt=LANDS;b.victim=20;b.victimId=VICTIM;b.met=20;
        b.from=new Vec3d(4,64,-7);b.victimFrom=b.at(b.from,3,0,0);
        b.hold=b.at(b.from,CrazyDiamondRules.beatHold(3),0,0);b.drift=CrazyDiamondRules.BEAT_DRIFT;
        b.lift=CrazyDiamondRules.BEAT_LIFT;b.arc=CrazyDiamondRules.BEAT_ARC;
        b.land=b.at(b.hold,b.drift+CrazyDiamondRules.BEAT_FLY,0,0);b.damage=60;
        return b;
    }

    // ───────────────────────────── the stand ─────────────────────────────

    /** Runs a beatdown frame by frame from the stand at rest beside its user; no bone, arm, place or lean jumps, and it is back at rest at the end. */
    private void watch(DiamondBeatdown.Beat b,float until,float sceneHeard,String what)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0,ahead=Float.NaN,raise=Float.NaN,lean=0,glow=0;boolean shown=false,scene=b.scene;
        if(!Float.isNaN(sceneHeard))b.scene=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=clock(t);
            if(!Float.isNaN(sceneHeard)&&t>=sceneHeard&&!b.scene){b.scene=scene;b.sceneAt=Math.max(LANDS,t);}
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=DiamondBeatdown.pose(b,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int k=0;k<names.size();k++){
                poses.blend(names.get(k),look,t,p);
                if(last[k]!=null)assertTrue(DiamondRushTest.turn(last[k],p)<45,names.get(k)+" turns "+DiamondRushTest.turn(last[k],p)+" degrees in a frame at "+t+" ("+what+")");
                if(last[k]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[k][i])<2.2f,names.get(k)+" moves "+(p[i]-last[k][i])+" units in a frame at "+t+" ("+what+")");
                last[k]=p.clone();
            }
            float most=DiamondRush.ARMS*(1+DiamondRush.STRETCH+DiamondRushHits.HEAVY_DRIVE)+1e-4f;
            assertTrue(look.armL>=1-1e-4&&look.armL<=most&&look.armR>=1-1e-4&&look.armR<=most,"arms "+look.armL+"/"+look.armR+" at "+t+" ("+what+")");
            assertTrue(Math.abs(look.armL-armL)<.08&&Math.abs(look.armR-armR)<.08,"an arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+"): "+engage+" to "+shape.engage);
            if(on&&!Float.isNaN(ahead)){
                assertTrue(Math.abs(shape.ahead-ahead)<.2,"it jumps "+(shape.ahead-ahead)+" along its way at "+t+" ("+what+")");
                assertTrue(Math.abs(shape.raise-raise)<.06,"it jumps "+(shape.raise-raise)+" up at "+t+" ("+what+")");
            }
            float l=DiamondBeatdown.lean(b,t),g=DiamondBeatdown.glow(b,t);
            assertTrue(Math.abs(l-lean)<4.5f,"it leans "+(l-lean)+" degrees in a frame at "+t+" ("+what+")");
            // (its aura flares with a blow as it lands, over a frame or two; never drops in one)
            assertTrue(g-glow<.5f&&glow-g<.12f,"its aura jumps "+(g-glow)+" at "+t+" ("+what+")");
            armL=look.armL;armR=look.armR;engage=shape.engage;lean=l;glow=g;
            if(on){ahead=shape.ahead;raise=shape.raise;}else ahead=raise=Float.NaN;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,armL,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
        assertEquals(0,lean,.01);
    }
    @Test void itsCutsceneToItsEndIsSmoothAt60fps()throws Exception{
        for(long start:new long[]{1000,1037,2211})watch(scene((start%7)*50-170,start),END+.6f,Float.NaN,"to its end, from "+start);
        var b=scene(30,1000);b.killed=true;watch(b,END+.6f,Float.NaN,"killed by its last blow");
    }
    @Test void cutShortAtAnyMomentItGoesBackWithoutAJump()throws Exception{
        for(float end:new float[]{.95f,1.6f,1.9f,2.1f,2.35f,2.45f,3.9f,5.75f,6.75f,6.95f,7.05f,7.6f,8.4f,8.7f,9.2f}){
            var b=scene(-40,1000);b.ended=end;b.cut=true;
            watch(b,end+1.2f,Float.NaN,"cut short at "+end);
        }
    }
    @Test void itsOpeningPunchMetOrNotOrStoppedShortIsSmooth()throws Exception{
        watch(punch(0,500,2.7f),DiamondBeatdown.GUARDED+1f,Float.NaN,"nothing came of it");
        watch(punch(90,501,Float.NaN),DiamondBeatdown.GUARDED+1f,Float.NaN,"no one in its way");
        var broke=punch(10,502,2f);broke.landedAt=LANDS;broke.met=3;broke.broke=true;
        watch(broke,DiamondBeatdown.GUARDED+1f,Float.NaN,"a guard broken");
        for(float s:new float[]{.05f,.3f,.55f,.78f}){var b=punch(45,503,2.7f);b.stopped=s;watch(b,s+1.2f,Float.NaN,"stopped short at "+s);}
    }
    @Test void itsCutscenesWordHeardLateTakesOverWithoutAJump()throws Exception{
        for(float late:new float[]{.05f,.15f,.3f})watch(scene(0,1000),END+.6f,LANDS+late,"its word "+late+" s late");
    }

    // ───────────────────────────── its hands on them ─────────────────────────────

    @Test void itsHandHoldsTheirCollarAsItYanksThemUp(){
        for(long start:new long[]{1000,1333}){
            var b=scene(start==1000?20:-75,start);
            for(float t=DiamondBeatdown.YANK+.08f;t<DiamondBeatdown.COCKED;t+=.02f){
                Vec3d hand=DiamondBeatdownFx.fistAt(b,t,0,1);assertNotNull(hand);
                Body v=DiamondBeatdown.victim(b,t,false);
                Vec3d collar=DiamondBeatdown.point(b,v,-DiamondBeatdown.SURFACE,DiamondBeatdown.COLLAR);
                assertTrue(hand.distanceTo(collar)<.42,"its hand "+hand.distanceTo(collar)+" from their collar at "+t);
            }
            // off their feet: lifted as it yanks them up
            assertTrue(DiamondBeatdown.victim(b,DiamondBeatdown.COCK,false).feet().y>b.hold.y+.3,"yanked off their feet");
        }
    }
    @Test void itsGreatBlowLandsInThemFastestAsTheSoundBreaks(){
        var b=scene(60,1000);
        Vec3d fist=DiamondBeatdownFx.fistAt(b,FIRST,1,1);assertNotNull(fist);
        Vec3d chest=DiamondBeatdown.point(b,DiamondBeatdown.victim(b,FIRST,false),-DiamondBeatdown.SURFACE,DiamondBeatdown.CHEST);
        // (into them: leaning into it, it lands a little deeper than the rush's)
        assertTrue(fist.distanceTo(chest)<.55,"its great blow "+fist.distanceTo(chest)+" from their chest");
        // from its fist drawn back by its head: quicker and quicker, fastest as it lands
        double before=0;
        for(float t=DiamondBeatdown.COCKED+FRAME;t<=FIRST+1e-4f;t+=FRAME){
            double step=DiamondBeatdownFx.fistAt(b,t,1,1).distanceTo(DiamondBeatdownFx.fistAt(b,t-FRAME,1,1));
            assertTrue(step>=before-.02,"its fist slows at "+t+": "+step+" after "+before);before=step;
        }
        assertTrue(before>.15,"thrown fast: "+before+" a frame as it lands");
        // they are hurled back by it (held a moment as it lands), up into the rush's reach
        assertTrue(DiamondBeatdown.victim(b,FIRST+.01f,false).feet().distanceTo(DiamondBeatdown.victim(b,FIRST+DiamondBeatdown.FIRST_STOP-.01f,false).feet())<.05,"held as it lands");
        assertTrue(DiamondBeatdown.base(b,DiamondBeatdown.SETTLED).subtract(b.hold).dotProduct(b.f)>DiamondBeatdown.base(b,FIRST).subtract(b.hold).dotProduct(b.f),"knocked on");
    }
    @Test void itsRushsFistsLandInTheOneStruck(){
        for(long start:new long[]{1000,1290,40021}){
            var b=scene((start%9)*40,start);
            float[] w=new float[NAMES.size()];int n=0;
            for(int k=0;k<DiamondBeatdown.FISTS;k++){
                float t=DiamondBeatdown.fistAt(b,k);if(t>DRAW-.05f)break;
                // (its first ones come in while it presses in after them: from where it is in the rush's reach)
                if(t<DiamondBeatdown.SETTLED)continue;
                int stance=DiamondBeatdown.fistStance(b,k);
                java.util.Arrays.fill(w,0);DiamondBeatdown.stances(b,t,w);
                assertTrue(w[stance]>.9f,"fist "+k+" in its stance as it lands: "+w[stance]);
                boolean left=stance==RUSH_L||stance==RUSH_L_HI||stance==RUSH_L_LO;
                float[] fist=DiamondRush.grown(stance,left?0:1,DiamondBeatdown.armSize(b,t)*(1+DiamondRush.STRETCH));
                Vec3d at=StandPunchFx.on(DiamondBeatdownFx.leaned(fist,DiamondBeatdown.lean(b,t)),new StandPresence.Body(DiamondBeatdown.standFeet(b,t),b.yaw,1,null));
                Vec3d v=DiamondBeatdown.base(b,t);
                double into=at.subtract(v).dotProduct(b.f)+DiamondBeatdown.SURFACE,side=at.subtract(v).dotProduct(b.r),up=at.y-v.y;
                assertTrue(into>-.08&&into<.5,"fist "+k+" at "+t+" lands "+into+" into their front");
                assertTrue(Math.abs(side)<.6,"fist "+k+" "+side+" to the side");
                assertTrue(up>.55&&up<1.9,"fist "+k+" "+up+" up their body");
                n++;
            }
            assertTrue(n>30,"its rush's fists: "+n);
        }
    }
    @Test void itsLastBlowLandsInThemFastestAndSendsThemFlying(){
        for(long start:new long[]{1000,2222}){
            var b=scene(start==1000?-120:15,start);
            Vec3d fist=DiamondBeatdownFx.fistAt(b,FINAL,1,1);assertNotNull(fist);
            Vec3d chest=DiamondBeatdown.point(b,DiamondBeatdown.victim(b,FINAL-.001f,false),-DiamondBeatdown.SURFACE,DiamondBeatdown.CHEST);
            assertTrue(fist.distanceTo(chest)<.5,"its last blow "+fist.distanceTo(chest)+" from their chest");
            double before=0;
            for(float t=DiamondBeatdown.LOADED+FRAME;t<=FINAL+1e-4f;t+=FRAME){
                double step=DiamondBeatdownFx.fistAt(b,t,1,1).distanceTo(DiamondBeatdownFx.fistAt(b,t-FRAME,1,1));
                assertTrue(step>=before-.02,"its last blow slows at "+t);before=step;
            }
            assertTrue(before>.15,"thrown fast: "+before);
            assertTrue(DiamondBeatdown.lean(b,FINAL)>DiamondBeatdown.LEAN-2,"leaning into it: "+DiamondBeatdown.lean(b,FINAL));
            // held on its fist through its hit-stop; then flying off along the blow, high
            Vec3d held=DiamondBeatdown.victim(b,FINAL+.01f,false).feet(),go=DiamondBeatdown.victim(b,LAUNCH-.005f,false).feet();
            assertTrue(held.distanceTo(go)<.02,"held on its fist");
            Vec3d off=DiamondBeatdown.victim(b,LAUNCH+.3f,false).feet();
            assertTrue(off.subtract(go).dotProduct(b.f)>2,"sent flying along the blow: "+off.subtract(go).dotProduct(b.f));
            assertTrue(off.y>go.y+.5,"up off its fist");
        }
    }

    // ───────────────────────────── the one struck ─────────────────────────────

    /** How far over the ground their middle line is as they lie on their back (their back's half thickness). */
    static final double BACK=.25;
    /** The lowest of their feet and their head as they are drawn (about their middle, tipped as they lean): their middle line. */
    static double lowest(DiamondBeatdown.Beat b,Body v){
        return Math.min(DiamondBeatdown.point(b,v,0,0).y,DiamondBeatdown.point(b,v,0,1.85).y);
    }
    @Test void theyAreBeatenSentFlyingAndCrashInWithoutAJumpOrGoingThroughTheGround(){
        for(long start:new long[]{1000,1011,1503,77777}){
            var b=scene(start%360,start);
            Body last=null;float turned=0;
            for(float t=LANDS-.04f;t<END;t+=FRAME){
                clock(t);Body v=DiamondBeatdown.victim(b,t);
                if(last!=null){
                    double moved=v.feet().distanceTo(last.feet());
                    assertTrue(moved<(t>LAUNCH&&t<CRASH?.42:.3),"their feet jump "+moved+" at "+t);
                    float dl=Math.abs(MathHelper.wrapDegrees(v.lean()-last.lean()));
                    // (a blow snaps them back over a frame or two)
                    assertTrue(dl<30&&Math.abs(v.roll()-last.roll())<25&&Math.abs(v.spin()-last.spin())<25,"they jerk too far in a frame at "+t+": "+dl);
                    if(t>LAUNCH+.02f&&t<CRASH-.02f){
                        // turning over all the way: never hanging still in the air
                        assertTrue(dl>2.2f,"they hang in the air at "+t+": "+dl+" degrees a frame");
                        turned+=dl;
                    }
                }
                // never through the ground (it is flat here: where they are held, where they come down)
                if(t>=LAUNCH&&t<END)assertTrue(lowest(b,v)>b.land.y-.12,"through the ground at "+t+": "+(lowest(b,v)-b.land.y));
                last=v;
            }
            assertTrue(turned>300,"over and over: "+turned);
            assertEquals(0,b.victimFrom.distanceTo(DiamondBeatdown.victim(b,LANDS).feet()),1e-6,"where they stood as it lands");
            // held up off the ground through the rush, driven back along it
            Body rushed=DiamondBeatdown.victim(b,4.5f,false);
            assertTrue(rushed.feet().y>b.hold.y+.5,"held up through the rush");
            assertTrue(DiamondBeatdown.base(b,DRAW).subtract(b.hold).dotProduct(b.f)>b.drift-.05,"driven back along it");
            // crashing in on their back where they come down: on the ground as they slam in (before their shoulders bounce
            // up off it) and again as they come down from the bounce, lying where they come to rest
            for(float at:new float[]{CRASH+.04f,DiamondBeatdown.BOUNCED+.01f}){
                Body crashed=DiamondBeatdown.victim(b,at,false);
                assertEquals(b.land.y+BACK,lowest(b,crashed),.15,"on the ground as they crash, at "+at);
                assertEquals(90,MathHelper.wrapDegrees(crashed.lean()),12,"in on their back, at "+at);
            }
            Body lying=DiamondBeatdown.victim(b,STILL+.05f,false);
            assertTrue(Math.hypot(lying.feet().x-b.land.x,lying.feet().z-b.land.z)<.05,"lying where they come down");
            assertEquals(b.land.y+BACK,lowest(b,lying),.06,"lying on the ground");
            assertEquals(90,MathHelper.wrapDegrees(lying.lean()),2);
            // up again by the end, where the server has them
            Body up=DiamondBeatdown.victim(b,END-.001f,false);
            assertTrue(up.feet().distanceTo(b.land)<.02,"standing where they came to rest");
            assertEquals(0,MathHelper.wrapDegrees(up.lean()),2,"standing");
        }
    }
    @Test void killedTheyLieWhereTheyCameDown(){
        var b=scene(70,1000);b.killed=true;
        Body last=null;
        for(float t=CRASH-.2f;t<=END;t+=FRAME){
            clock(t);Body v=DiamondBeatdown.victim(b,t);
            if(last!=null){assertTrue(v.feet().distanceTo(last.feet())<.42,"at "+t);assertTrue(Math.abs(MathHelper.wrapDegrees(v.lean()-last.lean()))<25,"at "+t);}
            last=v;
        }
        assertEquals(90,MathHelper.wrapDegrees(last.lean()),2,"on their back");
        assertTrue(Math.hypot(last.feet().x-b.land.x,last.feet().z-b.land.z)<.05,"where they came down");
        assertEquals(b.land.y+BACK,lowest(b,last),.06,"on the ground");
    }
    @Test void itsUserAndTheOneStrucksLimbsMoveWithoutAJump(){
        for(long start:new long[]{1000,1299}){
            var b=scene(0,start);
            MotionPose user=null,struck=null;
            for(float t=LANDS;t<END;t+=FRAME){
                clock(t);var u=DiamondBeatdown.user(t);var s=DiamondBeatdown.struck(b,t);
                if(user!=null){limbs(user,u,30,"its user",t);limbs(struck,s,40,"the one struck",t);}
                user=u;struck=s;
            }
        }
    }
    /** How far apart two of a body's joints' turns are (degrees: the turn between them, as the model part turns, z then y then x). */
    static double apart(float[] a,float[] b){
        var p=new org.joml.Quaternionf().rotationZYX((float)Math.toRadians(a[2]),(float)Math.toRadians(a[1]),(float)Math.toRadians(a[0]));
        var q=new org.joml.Quaternionf().rotationZYX((float)Math.toRadians(b[2]),(float)Math.toRadians(b[1]),(float)Math.toRadians(b[0]));
        return Math.toDegrees(2*Math.acos(Math.min(1,Math.abs(p.dot(q)))));
    }
    private static void limbs(MotionPose a,MotionPose b,float most,String who,float t){
        for(int i=0;i<a.joint.length;i++){
            double d=apart(a.joint[i],b.joint[i]);
            assertTrue(d<most,who+"'s joint "+i+" turns "+d+" in a frame at "+t);
        }
        for(int i=0;i<2;i++){assertTrue(Math.abs(b.elbow[i]-a.elbow[i])<most,who+"'s elbow at "+t);assertTrue(Math.abs(b.knee[i]-a.knee[i])<most,who+"'s knee at "+t);}
    }

    // ───────────────────────────── its camera ─────────────────────────────

    /** Whether {@code p} is in the frame of shot {@code s} (16:9). */
    static boolean framed(DiamondBeatdown.Shot s,Vec3d p){
        Vec3d d=s.look().subtract(s.eye()).normalize(),r=d.crossProduct(new Vec3d(0,1,0)).normalize(),up=r.crossProduct(d),q=p.subtract(s.eye());
        double z=q.dotProduct(d);if(z<=.1)return false;
        double tan=Math.tan(Math.toRadians(s.fov()/2));
        return Math.abs(q.dotProduct(up)/z)<tan&&Math.abs(q.dotProduct(r)/z)<tan*16/9;
    }
    /** How far {@code p} is from the segment {@code a}–{@code b}. */
    static double off(Vec3d p,Vec3d a,Vec3d b){
        Vec3d ab=b.subtract(a);double u=Math.max(0,Math.min(1,p.subtract(a).dotProduct(ab)/ab.lengthSquared()));
        return p.distanceTo(a.add(ab.multiply(u)));
    }
    @Test void itsShotsKeepWellClearOfTheBodiesFrameTheTwoAndAreSteadyWithin(){
        float[] cuts=DiamondBeatdown.CUTS;
        assertEquals(LANDS,cuts[0],1e-6);assertEquals(END,cuts[cuts.length-1],1e-6);
        for(int i=1;i<cuts.length;i++)assertTrue(cuts[i]>cuts[i-1]+.4f,"shot "+i+" lasts "+(cuts[i]-cuts[i-1]));
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(start==1000?0:start==1290?137:-70,start);
            DiamondBeatdown.Shot last=null;int lastCut=-1;
            for(float t=LANDS;t<END;t+=FRAME){
                clock(t);var s=DiamondBeatdown.at(b,t);
                int cut=0;while(cut+1<cuts.length&&t>=cuts[cut+1])cut++;
                assertTrue(s.fov()>=18&&s.fov()<=60,"its lens "+s.fov()+" at "+t);
                // none so close a body fills it: well out of the one struck and its stand
                Body v=DiamondBeatdown.victim(b,t,false);
                double inThem=off(s.eye(),DiamondBeatdown.point(b,v,0,.1),DiamondBeatdown.point(b,v,0,1.85));
                assertTrue(inThem>1.6,"only "+inThem+" from the one struck at "+t+" (shot "+(cut+1)+")");
                Vec3d sf=DiamondBeatdown.standFeet(b,t);float[] top=DiamondBeatdownFx.leaned(new float[]{0,0,1.95f},DiamondBeatdown.lean(b,t));
                Vec3d sTop=StandPunchFx.on(top,new StandPresence.Body(sf,b.yaw,1,null));
                double inIt=off(s.eye(),sf.add(0,.4,0),sTop);
                assertTrue(inIt>1.55,"only "+inIt+" from its stand at "+t+" (shot "+(cut+1)+")");
                assertTrue(off(s.eye(),b.from.add(0,.1,0),b.from.add(0,1.8,0))>1.6,"in its user at "+t);
                // the one struck in every shot; the stand in each until they fly, and in the last (beyond them)
                assertTrue(framed(s,DiamondBeatdown.middle(b,v)),"them out of shot "+(cut+1)+" at "+t);
                if(cut<6||cut==8)assertTrue(framed(s,DiamondBeatdown.standChest(b,t)),"its stand out of shot "+(cut+1)+" at "+t);
                // steady within each shot: moving slowly (the flight's and the crash's following them as they go)
                if(last!=null&&cut==lastCut){
                    boolean follows=cut==6||cut==7;
                    assertTrue(s.eye().distanceTo(last.eye())<.12,"its eye jumps "+s.eye().distanceTo(last.eye())+" at "+t);
                    assertTrue(s.look().distanceTo(last.look())<(follows?.36:.2),"what it looks at jumps "+s.look().distanceTo(last.look())+" at "+t);
                    assertTrue(Math.abs(s.fov()-last.fov())<.7,"its lens at "+t+": "+(s.fov()-last.fov()));
                }
                last=s;lastCut=cut;
            }
        }
        // its jolts: the blows, the rush's fists (a heavy one held a moment), the last blow the hardest; never far; turned
        // only by the last blow and the crash
        var b=scene(0,1000);
        for(float t=LANDS;t<END;t+=FRAME){
            var j=DiamondBeatdown.jolt(b,t);
            assertTrue(Math.abs(j.right())<.2&&Math.abs(j.up())<.16&&Math.abs(j.roll())<4.5&&j.lens()<10,"jolt at "+t);
            boolean big=t>=FINAL-.02f;
            if(!big)assertEquals(0,j.roll(),1e-6,"turned at "+t);
        }
        assertTrue(DiamondBeatdown.jolt(b,FINAL+.02f).lens()>DiamondBeatdown.jolt(b,FIRST+.02f).lens(),"the last blow the hardest");
        for(int k=0;k<DiamondBeatdown.FISTS;k++)if(DiamondRushHits.heavy(k,b.seed)){
            float at=DiamondBeatdown.fistAt(b,k);
            assertEquals(DiamondBeatdown.jolt(b,at+.02f).lens(),DiamondBeatdown.jolt(b,at+.02f+DiamondBeatdown.HEAVY_HOLD*.5f).lens(),.25,"a heavy fist's jolt not held at "+at);
            break;
        }
    }
    @Test void itsCameraSwingsBackRoundItsUserClearOfItsStand(){
        // its user's view: from its last shot (beyond where they lie) back to a gameplay camera behind them, round them,
        // never into its stand at their side, with no step much bigger than the rest
        for(float yaw:new float[]{0,90,213}){
            var b=scene(yaw,40);clock(END);
            Vec3d from=DiamondBeatdown.at(b,END).eye(),to=b.at(b.from,-4.2,1.9,0),stand=b.at(b.from,-.55,.2,.85);
            Vec3d last=null;double nearest=Double.MAX_VALUE,most=0,all=0;int n=36;
            for(int i=0;i<=n;i++){
                float k=i/(float)n;var eye=DiamondBeatdown.orbit(from,to,k,b.from);
                if(i==0)assertTrue(eye.distanceTo(from)<1e-6,"it starts where its last shot is");
                if(i==n)assertTrue(eye.distanceTo(to)<1e-6,"it ends at the gameplay camera");
                if(last!=null){double step=eye.distanceTo(last);most=Math.max(most,step);all+=step;}
                for(double up=0;up<=2.1;up+=.3)nearest=Math.min(nearest,eye.distanceTo(stand.add(0,up,0)));
                last=eye;
            }
            assertTrue(most<2.2*all/n,"a step "+most+" against "+all/n+" (facing "+yaw+")");
            assertTrue(nearest>1.8,"it comes "+nearest+" from its stand (facing "+yaw+")");
        }
        // right over its pivot: straight
        var a=new Vec3d(0,70,0);var c=new Vec3d(3,71,4);
        assertTrue(DiamondBeatdown.orbit(a,c,.5f,new Vec3d(0,64,0)).distanceTo(a.lerp(c,.5))<1e-6);
    }
}
