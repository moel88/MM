package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.nio.file.Files;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's T as it is drawn (2.173.0; 2.174.0; 2.174.1): its user's whole body flinging the blood and throwing
 * each shard (no part jumping at 60 fps however they end, a foot set down staying where it is, the hand fastest as the
 * blood or the shard leaves it, the shard where the server lets it go); the other arm taking the bottle out, tossing it
 * up, catching its shards and tucking them into the coat, and the flick over them; the stand (smashing the bottle,
 * stepping aside for its user's arm) smooth at 60 fps however they end;
 * the splash's drops meeting whom it is for as the server's blow lands, the spray ending on them rather than through
 * them; and its sounds coming on its moments.
 */
class DiamondBloodTest {
    static final float FRAME=1/60f;

    /** An arm's turn as the model turns its parts (roll, yaw, pitch: ZYX), from angles in degrees. */
    static Quaternionf arm(float pitch,float yaw,float roll){
        return new Quaternionf().rotationZYX(roll*(float)Math.PI/180,yaw*(float)Math.PI/180,pitch*(float)Math.PI/180);
    }
    static double between(Quaternionf a,Quaternionf b){
        double d=Math.abs(a.x*b.x+a.y*b.y+a.z*b.z+a.w*b.w);
        return Math.toDegrees(2*Math.acos(Math.min(1,d)));
    }
    /** An arm at rest (hanging, its elbow straight) with {@code deg} laid over it {@code w} of the way, as DiamondBlood.apply lays it: {pitch, yaw, roll, elbow}. */
    static float[] laid(float[] deg,float w){return new float[]{deg[0]*w,deg[1]*w,deg[2]*w,deg[3]*w};}
    /** Watches an arm frame by frame: no turn of its upper arm or its elbow over 45 degrees in a 60th of a second. */
    interface ArmAt{float[] at(float t);}
    static void watchArm(ArmAt a,float until,String what){
        float[] last=null;
        for(float t=0;t<=until;t+=FRAME){
            float[] now=a.at(t);
            if(last!=null){
                double turn=between(arm(last[0],last[1],last[2]),arm(now[0],now[1],now[2]));
                assertTrue(turn<45,what+": the arm turns "+turn+" degrees in a frame at "+t);
                assertTrue(Math.abs(now[3]-last[3])<45,what+": the elbow turns "+(now[3]-last[3])+" degrees in a frame at "+t);
            }
            last=now;
        }
        assertArrayEquals(new float[]{0,0,0,0},last,1e-3f,what+": the arm let go at the end");
    }

    // ───────────────────────────── the whole body (2.174.1) ─────────────────────────────

    /** Each part's turn in the model's space as MotionRig lays them: the torso's own, each arm on the torso, each leg its own. */
    static Quaternionf[] parts(MotionPose p){
        var t=DiamondFling.torso(p);
        return new Quaternionf[]{t,new Quaternionf(t).mul(DiamondFling.turn(p.joint[MotionPose.RIGHT_ARM])),
            new Quaternionf(t).mul(DiamondFling.turn(p.joint[MotionPose.LEFT_ARM])),
            DiamondFling.turn(p.joint[MotionPose.RIGHT_LEG]),DiamondFling.turn(p.joint[MotionPose.LEFT_LEG])};
    }
    static final String[] PART={"the torso","the right arm","the left arm","the right leg","the left leg"};
    /** The most each part may turn in a 60th of a second (the throwing arm's whip at its fastest; the torso, the legs). */
    static final double[] MOST={30,60,60,35,35};
    interface PoseAt{MotionPose at(float t);}
    interface WeightAt{float at(float t);}
    /** What is drawn {@code t} in: each part eased from the standing body to the pose (DiamondBlood.whole's way), {main, other arm} weights. */
    static Quaternionf[] drawn(MotionPose pose,float w,float off,boolean right){
        Quaternionf[] base=parts(MotionClips.stand(0)),at=parts(pose),out=new Quaternionf[5];
        float[] k={w,right?w:off,right?off:w,w,w};
        for(int i=0;i<5;i++)out[i]=new Quaternionf(base[i]).slerp(at[i],k[i]);
        return out;
    }
    /**
     * Watches a whole-body fling as it is drawn over the standing body: at 60 fps no part turns more than MOST says and
     * no elbow or knee bends more than 60 degrees, and at 960 a second none turns more than a sixteenth of that again and a
     * half (a jump is the same however finely it is looked at: only a smooth turn gets smaller); the hips move under 1.5
     * px a frame; and at the end it has let go of the body.
     */
    static void watchBody(PoseAt pose,WeightAt w,WeightAt off,float until,boolean right,String what){
        for(float step:new float[]{FRAME,1/960f}){
            Quaternionf[] last=null;MotionPose was=null;float lastW=0;
            for(float t=0;t<=until;t+=step){
                MotionPose p=pose.at(t);float k=w.at(t),o=off.at(t);
                Quaternionf[] now=drawn(p,k,o,right);
                if(last!=null){
                    for(int i=0;i<5;i++){
                        double turn=between(last[i],now[i]),most=step==FRAME?MOST[i]:MOST[i]/16*1.5;
                        assertTrue(turn<most,what+": "+PART[i]+" turns "+turn+" degrees in "+(step==FRAME?"a frame":"a 960th")+" at "+t);
                    }
                    if(step==FRAME){
                        for(int i=0;i<2;i++){
                            assertTrue(Math.abs(p.elbow[i]*k-was.elbow[i]*lastW)<60,what+": an elbow at "+t);
                            assertTrue(Math.abs(p.knee[i]*k-was.knee[i]*lastW)<60,what+": a knee at "+t);
                        }
                        assertTrue(Math.abs(p.bob*k-was.bob*lastW)<1.5&&Math.abs(p.shift*k-was.shift*lastW)<1.5&&Math.abs(p.lean*k-was.lean*lastW)<1.5,what+": the hips jump at "+t);
                    }
                }
                last=now;was=p;lastW=k;
            }
            assertEquals(0,w.at(until),1e-4,what+": let go at the end");assertEquals(0,off.at(until),1e-4);
        }
    }
    /** The pose as its keys stand at rest: as the standing body (MotionClips.stand), within a few degrees, so the weight comes and goes between nearly the same poses. */
    @Test void theFlingsBeginAndEndStandingAsTheBodyStands(){
        Quaternionf[] stand=parts(MotionClips.stand(0));
        for(MotionPose p:new MotionPose[]{DiamondFling.splash(0,Float.NaN,true),DiamondFling.splash(DiamondFling.SPLASH.end(),Float.NaN,true),
            DiamondFling.throwing(0,Float.NaN,true),DiamondFling.throwing(DiamondFling.THROW_END,Float.NaN,true)}){
            Quaternionf[] at=parts(p);
            for(int i=0;i<5;i++)assertTrue(between(stand[i],at[i])<5,PART[i]+" stands as the body does: "+between(stand[i],at[i]));
            for(int i=0;i<2;i++){assertEquals(-6,p.elbow[i],4,"the elbows just off straight");assertEquals(0,p.knee[i],1,"the legs straight");}
            assertEquals(0,p.bob,.05);assertEquals(0,p.shift,.05);assertEquals(0,p.lean,.05);
        }
    }
    @Test void theSplashFlingsTheWholeBodyWithoutAJumpHoweverItEnds(){
        for(boolean right:new boolean[]{true,false})for(float stopped:new float[]{Float.NaN,.04f,.09f,.13f,.165f,.2f,.31f,.5f})
            watchBody(t->DiamondFling.splash(t,stopped,right),t->DiamondFling.splashWeight(t,stopped),t->DiamondFling.splashWeight(t,stopped),
                DiamondBlood.BACK+.3f,right,"the splash stopped at "+stopped+(right?"":" (left-handed)"));
    }
    @Test void theThrowFlingsTheWholeBodyWithoutAJumpHoweverItEnds(){
        for(boolean right:new boolean[]{true,false})for(float stopped:new float[]{Float.NaN,.03f,.1f,.15f,.2f,.26f,.3f,.34f})
            watchBody(t->DiamondFling.throwing(t,stopped,right),t->DiamondFling.throwWeight(t,stopped),t->DiamondFling.throwOffWeight(t,stopped),
                DiamondBlood.T_BACK+.3f,right,"a throw stopped at "+stopped+(right?"":" (left-handed)"));
    }
    /** Where a foot is in a pose (model px) and where its keys put it on the ground: the legs reach their feet; set down, a foot stays where it is as the weight moves over it. */
    static void watchFeet(DiamondFling.Curve c,boolean right,String what){
        Vector3f[] last=new Vector3f[2];float[] lastLift=new float[2];
        for(float t=0;t<=c.end();t+=FRAME){
            float[] v=c.at(t);MotionPose p=DiamondFling.pose(v,true);
            for(int i=0;i<2;i++){
                int f=i==0?DiamondFling.RFOOT:DiamondFling.LFOOT;
                Vector3f foot=DiamondFling.leg(p,i==0,true),meant=new Vector3f(v[f],24-v[f+2],v[f+1]);
                assertTrue(foot.distance(meant)<.15f,what+": the "+(i==0?"right":"left")+" leg reaches its foot at "+t+": "+foot+" for "+meant);
                if(last[i]!=null&&v[f+2]<.05f&&lastLift[i]<.05f){
                    float slid=(float)Math.hypot(foot.x-last[i].x,foot.z-last[i].z);
                    assertTrue(slid<.15f,what+": the "+(i==0?"right":"left")+" foot slides "+slid+" px on the ground at "+t);
                }
                last[i]=foot;lastLift[i]=v[f+2];
            }
        }
    }
    @Test void aFootSetDownStaysWhereItIs(){
        watchFeet(DiamondFling.SPLASH,true,"the splash");watchFeet(DiamondFling.THROW,true,"a throw");
    }
    /** The main hand's way every 1/240 s from {@code from} to {@code to}: when it is fastest, and how fast. */
    static float[] fastest(PoseAt pose,float from,float to){
        Vec3d last=null;float at=-1;double most=0;
        for(float t=from;t<=to;t+=1/240f){
            Vec3d h=DiamondFling.hand(pose.at(t),true,Vec3d.ZERO,0);
            if(last!=null){double v=h.distanceTo(last)*240;if(v>most){most=v;at=t;}}
            last=h;
        }
        return new float[]{at,(float)most};
    }
    @Test void theSplashsHandIsFastestAsTheBloodLeavesItAndStopsDead(){
        PoseAt splash=t->DiamondFling.splash(t,Float.NaN,true);
        float[] f=fastest(splash,0,DiamondFling.SPLASH.end());
        assertEquals(DiamondBlood.RELEASE,f[0],.012,"fastest as it leaves");
        assertTrue(f[1]>15,"a whole body's fling: "+f[1]+" blocks a second");
        // and stopped dead there (the blood flies on): a frame on it has all but stopped
        Vec3d at=DiamondFling.hand(splash.at(DiamondBlood.RELEASE),true,Vec3d.ZERO,0),on=DiamondFling.hand(splash.at(DiamondBlood.RELEASE+FRAME),true,Vec3d.ZERO,0);
        assertTrue(at.distanceTo(on)*60<f[1]*.25,"stopped dead: "+at.distanceTo(on)*60);
        // it leaves the hand ahead of its user and out to their right, about the chest
        assertTrue(at.z>.4,"ahead of its user: "+at);assertTrue(at.x<-.3,"out to their right: "+at);
        assertTrue(at.y>1&&at.y<1.7,"about the chest: "+at.y);
        // wound to the left first, the right hand across at the left shoulder; then over to the right, the right foot stepped out ahead
        MotionPose wound=splash.at(DiamondBlood.WOUND),snap=splash.at(DiamondBlood.RELEASE);
        assertTrue(wound.joint[MotionPose.BODY][1]<-20,"wound to the left: "+wound.joint[MotionPose.BODY][1]);
        assertTrue(snap.joint[MotionPose.BODY][1]>5,"unwound to the right: "+snap.joint[MotionPose.BODY][1]);
        assertTrue(DiamondFling.hand(wound,true,Vec3d.ZERO,0).x>0,"across at the left: "+DiamondFling.hand(wound,true,Vec3d.ZERO,0));
        Vec3d front=DiamondFling.world(DiamondFling.leg(snap,true,true),Vec3d.ZERO,0),back=DiamondFling.world(DiamondFling.leg(snap,false,true),Vec3d.ZERO,0);
        assertTrue(front.z>back.z+.12,"the right foot stepped out ahead: "+front+" "+back);
        assertTrue(snap.knee[0]>5||snap.knee[1]>5,"the knees giving: "+snap.knee[0]+" "+snap.knee[1]);
        // the other arm flung back behind as the hand goes out
        assertTrue(DiamondFling.hand(snap,false,Vec3d.ZERO,0).z<-.05,"the other arm flung back: "+DiamondFling.hand(snap,false,Vec3d.ZERO,0));
    }
    @Test void theOtherArmTakesTheBottleOutTossesItCatchesItsShardsAndTucksThemWithoutAJump(){
        for(float stopped:new float[]{Float.NaN,.06f,.15f,.22f,.27f,.33f,.44f}){
            var b=new DiamondBlood.Bottle(0,0,0,0,1,7);if(!Float.isNaN(stopped))b.stopped=stopped;
            float cut=DiamondBlood.bottleCut(b);
            watchArm(t->laid(DiamondBlood.BOTTLE_ARM.at(Float.isNaN(cut)?t:Math.min(t,cut)),DiamondBlood.bottleWeight(t,cut)),1.5f,"the bottle's arm stopped at "+stopped);
        }
        // over after the smash but before its shards were tucked away (whom the blood is on gone): let go then
        for(float ended:new float[]{.5f,.58f,.66f,.75f,.84f,.9f}){
            var b=new DiamondBlood.Bottle(0,0,0,0,1,7);b.ended=ended;
            float cut=DiamondBlood.bottleCut(b);assertEquals(ended,cut,1e-6);
            watchArm(t->laid(DiamondBlood.BOTTLE_ARM.at(Math.min(t,cut)),DiamondBlood.bottleWeight(t,cut)),1.5f,"the bottle's arm, over at "+ended);
            watchArm(t->laid(DiamondBlood.WET_FLICK.at(Math.min(t,cut)),DiamondBlood.wetWeight(t)*(1-dev.sangwoo.celestialfall.client.kageno.Ease.smooth(t,cut,cut+DiamondBlood.CUT))),1.5f,"the flick over the shards, over at "+ended);
        }
        // the flick over the shards (the main arm), only once it is smashed
        watchArm(t->laid(DiamondBlood.WET_FLICK.at(t),DiamondBlood.wetWeight(t)),DiamondBlood.WET_FOLLOW+.5f,"the flick over the shards");
        // the toss: the hand fastest as it lets the bottle go, going up
        Vec3d last=null;float fastestAt=-1;double fastest=0;
        for(float t=DiamondBlood.COCK;t<=DiamondBlood.TOSSED;t+=1/240f){
            Vec3d h=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(t),false);
            if(last!=null){double v=h.distanceTo(last)*240;if(v>fastest){fastest=v;fastestAt=t;}}
            last=h;
        }
        assertEquals(DiamondBlood.TOSS,fastestAt,.01,"fastest as it lets go");
        Vec3d dip=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.COCK),false),up=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.TOSS),false);
        assertTrue(up.y>dip.y+.3,"tossed up: "+dip.y+" to "+up.y);
        // held out in front at the chest's height for the shards (facing +z: ahead is +z, its left +x), out to its side past
        // the body (seen from behind on it: held in front of the chest the arm hid them), barely moving as they land on it
        Vec3d caught=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.CAUGHT),false);
        assertTrue(caught.z>.3,"out in front: "+caught);assertTrue(caught.y>1&&caught.y<1.35,"at the chest: "+caught.y);
        assertTrue(caught.x>.3,"out to its side, past the body: "+caught);
        Vec3d elbow=DiamondBlood.joint(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.CAUGHT),false,false);
        assertTrue(elbow.y<caught.y-.1,"the elbow under the hand (the forearm up, a palm for them): "+elbow+" "+caught);
        // the main hand's flick over them snaps to just above the hand that holds them (its drops flung on down onto them)
        Vec3d snap=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.WET_FLICK.at(DiamondBlood.WET_SNAP),true);
        assertTrue(snap.distanceTo(caught.add(0,.2,0))<.35,"the flick ends over them: "+snap+" "+caught);
        assertTrue(snap.y>caught.y,"above the hand that holds them: "+snap.y+" "+caught.y);
        for(float t=DiamondBlood.CATCH;t<=DiamondBlood.HOLD;t+=FRAME)
            assertTrue(DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(t),false).distanceTo(caught)<.1,"held still for them at "+t);
        // then into the coat with them: in at the chest, close to it
        Vec3d coat=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.TUCK_HELD),false);
        assertTrue(coat.z>.1&&coat.z<.3,"at the chest: "+coat);assertTrue(coat.y>1.1&&coat.y<1.4,"at the chest's height: "+coat.y);
    }
    @Test void aThrowDrawsAShardOutOfTheCoatAndThrowsItWithTheWholeBody(){
        PoseAt th=t->DiamondFling.throwing(t,Float.NaN,true);
        // the hand fastest as it lets the shard go, and carried on through it
        float[] f=fastest(th,DiamondBlood.T_COCK,DiamondBlood.T_FOLLOW);
        assertEquals(DiamondBlood.LEAD,f[0],.012,"fastest as it lets go");
        assertTrue(f[1]>15,"a whole body's throw: "+f[1]+" blocks a second");
        Vec3d let=DiamondFling.hand(th.at(DiamondBlood.LEAD),true,Vec3d.ZERO,0),on=DiamondFling.hand(th.at(DiamondBlood.LEAD+.05f),true,Vec3d.ZERO,0);
        assertTrue(let.distanceTo(on)>.25,"followed through: "+let.distanceTo(on));
        // it lets the shard go where the server does (CrazyDiamondRules.thrownFrom), either hand, whichever way they face
        for(boolean right:new boolean[]{true,false})for(float yaw:new float[]{0,90,-135}){
            Vec3d at=DiamondFling.hand(DiamondFling.throwing(DiamondBlood.LEAD,Float.NaN,right),right,Vec3d.ZERO,yaw);
            double[] from=CrazyDiamondRules.thrownFrom(0,0,0,yaw,right);
            assertTrue(at.distanceTo(new Vec3d(from[0],from[1],from[2]))<.08,"lets go where the server does ("+(right?"right":"left")+", "+yaw+"): "+at+" against "+java.util.Arrays.toString(from));
        }
        // it goes into the coat where the other hand tucked them away
        Vec3d in=DiamondFling.hand(th.at(DiamondBlood.T_IN),true,Vec3d.ZERO,0),coat=DiamondBlood.hand(Vec3d.ZERO,0,DiamondBlood.BOTTLE_ARM.at(DiamondBlood.TUCK_HELD),false);
        assertTrue(in.distanceTo(coat)<.3,"into the coat: "+in+" and "+coat);
        // cocked behind the head: the torso turned well to the right, the other arm pointing ahead at the target, the front foot out
        MotionPose cocked=th.at(DiamondBlood.T_COCK),planted=th.at(DiamondBlood.T_PLANT);
        Vec3d back=DiamondFling.hand(cocked,true,Vec3d.ZERO,0);
        assertTrue(back.y>1.4,"up by the head: "+back.y);assertTrue(back.z<let.z-.8,"well behind where it lets go: "+back+" "+let);
        assertTrue(cocked.joint[MotionPose.BODY][1]>25,"turned well to the right: "+cocked.joint[MotionPose.BODY][1]);
        assertTrue(DiamondFling.hand(cocked,false,Vec3d.ZERO,0).z>.3,"the other arm pointing ahead: "+DiamondFling.hand(cocked,false,Vec3d.ZERO,0));
        Vec3d front=DiamondFling.world(DiamondFling.leg(planted,false,true),Vec3d.ZERO,0),rear=DiamondFling.world(DiamondFling.leg(planted,true,true),Vec3d.ZERO,0);
        assertTrue(front.z>rear.z+.3,"the front foot stepped out: "+front+" "+rear);assertTrue(front.y<.02,"and set down: "+front.y);
        // followed through over to the left, bent over the front knee
        MotionPose follow=th.at(DiamondBlood.T_FOLLOW);
        assertTrue(follow.joint[MotionPose.BODY][1]<-15,"over to the left: "+follow.joint[MotionPose.BODY][1]);
        assertTrue(follow.joint[MotionPose.BODY][0]>12,"bent over: "+follow.joint[MotionPose.BODY][0]);
        // the bottle over before its shard left the hand: the arm let go then
        var b=new DiamondBlood.Bottle(0,0,0,0,1,7);var tw=b.throwsOf[0];
        assertTrue(Float.isNaN(DiamondBlood.throwCut(b,tw)));
        b.ended=tw.at+.2f;assertEquals(.2f,DiamondBlood.throwCut(b,tw),1e-5);
        b.ended=tw.at+DiamondBlood.LEAD+.01f;assertTrue(Float.isNaN(DiamondBlood.throwCut(b,tw)),"over after it left: thrown");
    }
    /** The stand steps aside from its user's arm: in at once, back as they stand, no jump; sooner once stopped short. */
    @Test void theStandStepsAsideForTheFlingAndComesBack(){
        for(float end:new float[]{.6f,.25f,DiamondBlood.T_END-.08f}){
            float last=0;
            for(float t=0;t<=end+DiamondBlood.ASIDE_OUT+.1f;t+=FRAME){
                float k=DiamondBlood.asideOf(t,end);
                assertTrue(Math.abs(k-last)<.22,"aside jumps at "+t+" ("+end+")");last=k;
                if(t>=DiamondBlood.ASIDE_IN&&t<=end)assertEquals(1,k,1e-5,"aside through the fling");
            }
            assertEquals(0,last,1e-5,"back");
        }
    }
    /** Runs a bottle frame by frame from the stand at rest beside its user; no bone, arm or place jumps, and it is at rest again after. */
    private void watchStand(DiamondBlood.Bottle b,float until,String what)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0,yaw=Float.NaN;boolean shown=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=DiamondRushTest.clock(t);
            look.only(IDLE);look.armL=look.armR=1;shape.clear();
            boolean on=DiamondBlood.pose(b,delta,look,shape,scratch);shown|=on;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int k=0;k<names.size();k++){
                poses.blend(names.get(k),look,t,p);
                if(last[k]!=null)assertTrue(DiamondRushTest.turn(last[k],p)<45,names.get(k)+" turns "+DiamondRushTest.turn(last[k],p)+" degrees in a frame at "+t+" ("+what+")");
                if(last[k]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[k][i])<1.5f,names.get(k)+" moves "+(p[i]-last[k][i])+" units in a frame at "+t+" ("+what+")");
                last[k]=p.clone();
            }
            assertTrue(Math.abs(look.armL-armL)<.08&&Math.abs(look.armR-armR)<.08,"an arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+"): "+engage+" to "+shape.engage);
            // where round its user it stands turns only as fast as it is engaged there (no jump in place while it is out)
            if(on&&!Float.isNaN(yaw)&&engage>.05f&&shape.engage>.05f){
                float turned=Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(shape.yaw-yaw));
                assertTrue(turned*Math.min(engage,shape.engage)<12,"it swings round "+turned+" degrees in a frame at "+t+" ("+what+")");
            }
            armL=look.armL;armR=look.armR;engage=on?shape.engage:0;yaw=on?shape.yaw:Float.NaN;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,armL,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
    }
    /** A bottle with its six throws pressed SHARD_EVERY apart. */
    static DiamondBlood.Bottle withThrows(){
        var b=new DiamondBlood.Bottle(0,0,0,10,3,7);
        for(int k=1;k<CrazyDiamondRules.SHARDS;k++)b.throwsOf[k]=new DiamondBlood.Throw(k,DiamondBlood.FIRST-DiamondBlood.LEAD+k*DiamondBlood.EVERY);
        return b;
    }
    @Test void theStandSmashesTheBottleWithoutAJumpAndLeavesTheThrowsToItsUser()throws Exception{
        var b=withThrows();
        watchStand(b,DiamondBlood.STAY+DiamondBlood.RETURN+.3f,"the smash");
        // the fist thrown fastest as it lands on the bottle
        float lastK=0,fastestAt=-1,fastest=0;
        for(float t=DiamondBlood.STRIKE_FROM;t<=DiamondBlood.BREAK+.001f;t+=1/240f){float k=DiamondBlood.smashStrike(t),v=k-lastK;if(v>fastest){fastest=v;fastestAt=t;}lastK=k;}
        assertEquals(DiamondBlood.BREAK,fastestAt,.006,"fastest as it lands");
        assertEquals(1,DiamondBlood.smashStrike(DiamondBlood.BREAK),1e-5);
        // the throws are its user's own (2.174.0): the stand does nothing for them
        for(int k=0;k<CrazyDiamondRules.SHARDS;k++)for(float c=0;c<DiamondBlood.T_BACK;c+=.05f){
            float t=b.throwsOf[k].at+c;if(t<DiamondBlood.STAY+DiamondBlood.RETURN)continue;DiamondRushTest.clock(t);
            assertFalse(DiamondBlood.pose(b,0,new CrazyDiamondLook().only(IDLE),new GoldRush.Shape(),new float[NAMES.size()]),"no act for throw "+k+" at "+t);
            assertTrue(Float.isNaN(DiamondBlood.actAge(java.util.UUID.randomUUID(),0)));
        }
    }
    @Test void stoppedShortTheStandGoesBackWithoutAJump()throws Exception{
        // stopped before the smash (its user struck): no shards, the stand goes back
        for(float stopped:new float[]{.05f,.2f,.38f,.44f}){
            var b=withThrows();b.stopped=stopped;
            watchStand(b,stopped+DiamondBlood.CUT+DiamondBlood.RETURN+.5f,"stopped at "+stopped);
            assertFalse(b.smashed());
        }
    }

    // ───────────────────────────── the spray ─────────────────────────────

    /** A splash fixed as DiamondBloodFx.launch fixes it (its user at the origin facing +z), from the flick's hand toward {@code aim}, its body (null: no one) at {@code body}. */
    static DiamondBlood.Splash splash(Vec3d body,int seed){
        var s=new DiamondBlood.Splash(0,0,0,0,seed);
        s.from=DiamondFling.hand(DiamondFling.splash(DiamondBlood.RELEASE,Float.NaN,true),true,Vec3d.ZERO,0);s.floor=0;
        if(body!=null){
            s.body=body;s.bodyHalf=.3;s.bodyTall=1.8;s.aimed=5;s.aim=body.add(0,1.2,-.3*.85);
            s.flight=DiamondBlood.flight(body.z-s.bodyHalf);
        }else{
            s.aim=new Vec3d(0,1.15,CrazyDiamondRules.BODY_HALF+CrazyDiamondRules.SPLASH_REACH+.4);s.flight=DiamondBlood.FLIGHT_MOST;
        }
        DiamondBloodFx.plan(s);
        return s;
    }
    @Test void theBloodMeetsWhomItIsForAsTheServersBlowLands(){
        assertEquals(CrazyDiamondRules.SPLASH_LEAVES/20f,DiamondBlood.RELEASE,1e-6,"it leaves the hand as the server judges it");
        for(double near:new double[]{0,.3,1,1.81,2.5,3.31,4,5.3})
            assertEquals(CrazyDiamondRules.splashFlight(near)/20f,DiamondBlood.flight(near),1e-6,"its flight for "+near);
        // its core arrives at whom it is for when the server's blow lands there, however far off they are
        for(double z:new double[]{1.2,2.4,3.6,5.2})for(int seed=1;seed<=8;seed++){
            var s=splash(new Vec3d(0,0,z),seed);
            for(int k=0;k<DiamondBloodFx.CORE;k++){
                assertEquals(s.flight,DiamondBloodFx.meets(s,k),1e-6,"the core meets them as the blow lands");
                double[] q=DiamondBloodFx.drop(s,k).at(s.flight);
                assertTrue(new Vec3d(q[0],q[1],q[2]).distanceTo(s.aim)<.35,"drop "+k+" there at "+z+": "+java.util.Arrays.toString(q));
            }
        }
    }
    /**
     * (2.174.0) A shard's end heard before this client drew it there (its clock some ticks behind the server's, its hand
     * here late: the multiplayer check's starved caster heard its strike before its throw) is drawn on to where the server's
     * struck, and ends then; heard after (the usual), it ends as heard.
     */
    @Test void aShardsEndHeardSoonerIsDrawnOnToWhereTheServersStruck(){
        long was=StandRush.ticks;
        try{
            StandRush.ticks=1000;
            var f=new DiamondBlood.Flight(0,1,500,0,1000,5,new double[3],new double[3]);
            f.shift=-DiamondBlood.EARLY_MOST;
            // two ticks here as the server's five went by: its strike (at the end of its curve) heard
            StandRush.ticks=1002;
            float end=DiamondBlood.endsAt(f,500,505);
            assertEquals(5/20f,end,1e-6,"it ends as far along as the server's struck");
            assertTrue(f.age(0)<end,"drawn on to there first: "+f.age(0));
            assertEquals(1,f.u(end),1e-6,"there: the end of its curve");
            // struck sooner on the server (a block, a guard in its way): ends as far along as that
            assertEquals(3/20f,DiamondBlood.endsAt(f,500,503),1e-6);
            // heard after it was drawn there (the usual): as heard
            StandRush.ticks=1012;
            assertEquals(f.age(0),DiamondBlood.endsAt(f,500,505),1e-6);
            // never before it left
            StandRush.ticks=1000;
            assertTrue(DiamondBlood.endsAt(f,500,500)>=0);
        }finally{StandRush.ticks=was;}
    }
    @Test void theSpraysDropsEndOnWhomItIsForNotThroughThem(){
        int ended=0,lying=0,past=0;
        for(int seed=1;seed<=40;seed++){
            Vec3d body=new Vec3d(0,0,2+seed%4);var s=splash(body,seed);
            for(int k=0;k<DiamondBloodFx.DROPS;k++){
                float meet=DiamondBloodFx.meets(s,k),land=DiamondBloodFx.lands(s,k),lag=DiamondBloodFx.lag(s,k);
                var toss=DiamondBloodFx.drop(s,k);
                // drawn up to its end: never well inside them (one that meets them ends as it comes in; over their head or
                // past their sides it flies on)
                float until=Float.isNaN(meet)?(Float.isNaN(land)?1.6f:land):meet;
                for(float a=lag;a<until-1/120f;a+=1/120f){
                    double[] q=toss.at(Math.max(0,a-lag));
                    boolean in=Math.abs(q[0]-body.x)<.22&&Math.abs(q[2]-body.z)<.22&&q[1]>body.y+.1&&q[1]<body.y+1.7;
                    assertFalse(in,"drop "+k+" of "+seed+" goes through them: at "+q[0]+", "+q[1]+", "+q[2]);
                }
                if(k<DiamondBloodFx.CORE)assertEquals(s.flight,meet,1e-6,"the core meets them as the blow lands");
                else if(!Float.isNaN(meet))ended++;
                else if(!Float.isNaN(land)){lying++;double[] q=toss.at(land-lag+.001);if(q[2]>body.z+.3)past++;}
            }
        }
        assertTrue(ended>40*2,"some of the spray ends on them: "+ended);
        assertTrue(lying>40*4,"some of it falls on the floor round them: "+lying);
        assertTrue(past>10,"some flies past their sides: "+past);
        // no one in reach: none of it meets anyone, it all falls on the floor in front
        var s=splash(null,9);
        for(int k=DiamondBloodFx.CORE;k<DiamondBloodFx.DROPS;k++){assertTrue(Float.isNaN(DiamondBloodFx.meets(s,k)));assertFalse(Float.isNaN(DiamondBloodFx.lands(s,k)),"drop "+k+" lands");}
    }
    @Test void theSprayLeavesTheHandALittleApartInAFan(){
        var s=splash(null,4);double minSide=0,maxSide=0;float minLag=1,maxLag=0;
        for(int k=DiamondBloodFx.CORE;k<DiamondBloodFx.DROPS;k++){
            float lag=DiamondBloodFx.lag(s,k);minLag=Math.min(minLag,lag);maxLag=Math.max(maxLag,lag);
            double[] q=DiamondBloodFx.drop(s,k).at(0);double side=q[3]/Math.max(1e-6,Math.hypot(q[3],q[5]));
            minSide=Math.min(minSide,side);maxSide=Math.max(maxSide,side);
        }
        assertTrue(maxLag-minLag>.015f,"not in one line: "+minLag+" to "+maxLag);
        assertTrue(maxLag<=.045f+1e-6,"all gone by "+maxLag);
        assertTrue(maxSide-minSide>.3,"a fan: "+minSide+" to "+maxSide);
        assertTrue(maxSide-minSide<.9,"not a burst all round: "+minSide+" to "+maxSide);
    }

    // ───────────────────────────── the sounds ─────────────────────────────

    /** Where in each file its moment is (seconds): the flick's snap, the smash's crack, the bottle's clink out of the coat (make_diamond_t_sounds.py's layers). */
    static final float FLICK_SNAP=.073f,SMASH_CRACK=.022f,OUT_CLINK=.12f;
    @Test void itsSoundsAreTheModsAndComeOnTheirMoments()throws Exception{
        var json=JsonParser.parseString(Files.readString(GoldSoundsTest.ASSETS.resolve("sounds.json"))).getAsJsonObject();
        for(var sheet:new GoldSounds.Cue[][]{DiamondBlood.SPLASH_SOUND,DiamondBlood.BOTTLE_SOUND,DiamondBlood.THROW_SOUND}){
            float before=-1;
            for(var c:sheet){
                assertTrue(c.at()>=before,"in order: "+c.sound());before=c.at();
                assertTrue(json.has(c.sound()),c.sound()+" in sounds.json");
                byte[] b=Files.readAllBytes(GoldSoundsTest.ASSETS.resolve("sounds/"+c.sound()+".ogg"));
                assertTrue(GoldSoundsTest.seconds(b)>.2f,c.sound()+" plays");
            }
        }
        assertEquals(DiamondBlood.RELEASE,DiamondBlood.SPLASH_SOUND[0].at()+FLICK_SNAP,.02,"the swish as the blood leaves the hand");
        assertEquals(DiamondBlood.BREAK,DiamondBlood.BOTTLE_SOUND[2].at()+SMASH_CRACK,.01,"the smash as the fist lands");
        assertEquals(DiamondBlood.OUT,DiamondBlood.BOTTLE_SOUND[1].at()+OUT_CLINK,.02,"the clink as it comes out of the coat");
        // a throw's: the shard's clink as it comes out of the coat, the whoosh as it leaves the hand
        assertEquals(DiamondBlood.T_OUT,DiamondBlood.THROW_SOUND[1].at()+OUT_CLINK,.02,"the shard's clink out of the coat");
        assertEquals(DiamondBlood.LEAD,DiamondBlood.THROW_SOUND[2].at(),.05,"the whoosh as it leaves the hand");
        assertEquals("crazy_diamond_shard_throw",DiamondBlood.THROW_SOUND[2].sound());
        // the shards' own (DiamondBloodFx plays them as they leave and end)
        for(String n:new String[]{"crazy_diamond_shard_throw","crazy_diamond_shard_hit","crazy_diamond_shard_break","crazy_diamond_blood_splat"}){
            assertTrue(json.has(n),n);byte[] b=Files.readAllBytes(GoldSoundsTest.ASSETS.resolve("sounds/"+n+".ogg"));
            assertTrue(GoldSoundsTest.seconds(b)>.3f&&GoldSoundsTest.seconds(b)<1,n+" "+GoldSoundsTest.seconds(b));
        }
    }
}
