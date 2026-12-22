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
 * Crazy Diamond's T as it is drawn (2.173.0; 2.174.0; 2.174.1; 2.175.0: the head's blood wiped onto the hand and slashed
 * out with the stand as a blade, the shard thrown as a discus, the hits' feel): its user's whole body flinging the blood and throwing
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
    /**
     * (2.175.0) The splash: the fingers up on the brow where the blood runs and drawn across it (onto the hand), wound to
     * the left, slashed out down across to the right front, the hand fastest as the blood leaves it and carried on through.
     */
    @Test void theSplashWipesTheHeadsBloodOntoTheHandAndSlashesItOut(){
        PoseAt splash=t->DiamondFling.splash(t,Float.NaN,true);
        Vec3d touch=DiamondFling.hand(splash.at(DiamondBlood.TOUCH),true,Vec3d.ZERO,0),wiped=DiamondFling.hand(splash.at(DiamondBlood.WIPED),true,Vec3d.ZERO,0);
        assertTrue(touch.y>1.45,"up at the brow: "+touch);
        assertTrue(touch.z>.15,"in front of the face: "+touch);
        assertTrue(wiped.x>touch.x+.12,"drawn across the brow to the other side: "+touch+" to "+wiped);
        assertTrue(wiped.y>1.4,"still at the brow: "+wiped);
        float[] f=fastest(splash,DiamondBlood.COIL,DiamondFling.SPLASH.end());
        assertEquals(DiamondBlood.RELEASE,f[0],.012,"fastest as it leaves");
        assertTrue(f[1]>15,"a whole body's slash: "+f[1]+" blocks a second");
        // and carried on through it, down and out (a slash: the blood flies on as a blade)
        Vec3d at=DiamondFling.hand(splash.at(DiamondBlood.RELEASE),true,Vec3d.ZERO,0),on=DiamondFling.hand(splash.at(DiamondBlood.RELEASE+FRAME),true,Vec3d.ZERO,0);
        assertTrue(at.distanceTo(on)*60>f[1]*.3,"carried on through it: "+at.distanceTo(on)*60);
        assertTrue(on.y<at.y,"on down: "+at+" "+on);
        // it leaves the hand ahead of its user and out to their right, between the waist and the chest
        assertTrue(at.z>.4,"ahead of its user: "+at);assertTrue(at.x<-.3,"out to their right: "+at);
        assertTrue(at.y>.85&&at.y<1.5,"between the waist and the chest: "+at.y);
        // wound to the left first, the right hand across at the left shoulder; then over to the right, the right foot stepped out ahead
        MotionPose wound=splash.at(DiamondBlood.COIL),snap=splash.at(DiamondBlood.RELEASE);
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
    /** (2.175.0) A throw: the shard drawn out of the coat and swung round flat as a discus, let go out at the right front. */
    @Test void aThrowSwingsTheShardRoundFlatAsADiscusWithTheWholeBody(){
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
        // cocked far behind at about the shoulders' height, the torso wound well round to the right
        MotionPose cocked=th.at(DiamondBlood.T_COCK),planted=th.at(DiamondBlood.T_PLANT);
        Vec3d back=DiamondFling.hand(cocked,true,Vec3d.ZERO,0);
        assertTrue(back.z<-.5,"far behind: "+back);
        assertTrue(back.y>.95&&back.y<1.35,"at about the shoulders' height: "+back.y);
        assertTrue(cocked.joint[MotionPose.BODY][1]>45,"wound well round to the right: "+cocked.joint[MotionPose.BODY][1]);
        // swung round flat: from the cock to the release its height stays within a hand's breadth, out to the right front
        double lo=9,hi=-9;
        for(float t=DiamondBlood.T_COCK;t<=DiamondBlood.LEAD;t+=1/240f){double y=DiamondFling.hand(th.at(t),true,Vec3d.ZERO,0).y;lo=Math.min(lo,y);hi=Math.max(hi,y);}
        assertTrue(hi-lo<.2,"flat: "+lo+" to "+hi);
        assertTrue(let.x<-.5&&let.z>.15,"let go out at the right front: "+let);
        Vec3d front=DiamondFling.world(DiamondFling.leg(planted,false,true),Vec3d.ZERO,0),rear=DiamondFling.world(DiamondFling.leg(planted,true,true),Vec3d.ZERO,0);
        assertTrue(front.z>rear.z+.25,"the front foot stepped out: "+front+" "+rear);assertTrue(front.y<.02,"and set down: "+front.y);
        // followed through round to the left, bent over
        MotionPose follow=th.at(DiamondBlood.T_FOLLOW);
        assertTrue(follow.joint[MotionPose.BODY][1]<-15,"round to the left: "+follow.joint[MotionPose.BODY][1]);
        assertTrue(follow.joint[MotionPose.BODY][0]>8,"bent over: "+follow.joint[MotionPose.BODY][0]);
        // the bottle over before its shard left the hand: the arm let go then
        var b=new DiamondBlood.Bottle(0,0,0,0,1,7);var tw=b.throwsOf[0];
        assertTrue(Float.isNaN(DiamondBlood.throwCut(b,tw)));
        b.ended=tw.at+.2f;assertEquals(.2f,DiamondBlood.throwCut(b,tw),1e-5);
        b.ended=tw.at+DiamondBlood.LEAD+.01f;assertTrue(Float.isNaN(DiamondBlood.throwCut(b,tw)),"over after it left: thrown");
        // the shard spins flat in its flight: its point level, turning round the upright
        Vec3d way=new Vec3d(0,.2,1).normalize();double lastA=Double.NaN;
        for(float t=0;t<.3f;t+=FRAME){
            Vec3d p=DiamondBloodFx.spun(way,t,11);assertTrue(Math.abs(p.y)<.06,"level: "+p);
            double a=Math.atan2(p.z,p.x);
            if(!Double.isNaN(lastA)){double d=Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(Math.toDegrees(a-lastA)));assertTrue(d>15&&d<60,"turning: "+d);}
            lastA=a;
        }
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
    /** One of T's acts laid on the stand's look (DiamondBlood.pose for a bottle or a splash). */
    interface Act{boolean pose(float delta,CrazyDiamondLook look,GoldRush.Shape shape,float[] scratch);}
    private void watchStand(DiamondBlood.Bottle b,float until,String what)throws Exception{watchAct((d,l,sh,sc)->DiamondBlood.pose(b,d,l,sh,sc),until,what);}
    /** Runs an act frame by frame from the stand at rest beside its user; no bone, arm or place jumps, and it is at rest again after. */
    private void watchAct(Act act,float until,String what)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0,yaw=Float.NaN;boolean shown=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=DiamondRushTest.clock(t);
            look.only(IDLE);look.armL=look.armR=1;shape.clear();
            boolean on=act.pose(delta,look,shape,scratch);shown|=on;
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
    /** (2.175.0) The stand slashes with its user: wound by its left shoulder with them, thrown out down across to its right front just after the blood leaves their hand, back after; no jump however it ends. */
    @Test void theStandSlashesWithItsUserWithoutAJump()throws Exception{
        for(float stopped:new float[]{Float.NaN,.5f,.7f}){
            var s=new DiamondBlood.Splash(0,0,0,10,3);if(!Float.isNaN(stopped))s.stopped=stopped;
            watchAct((d,l,sh,sc)->DiamondBlood.pose(s,d,l,sh,sc),DiamondBlood.slashEnd(s)+DiamondBlood.CUT_OUT+.3f,"the slash stopped at "+stopped);
        }
        for(var skin:DiamondSkin.values()){
            var s=new DiamondBlood.Splash(0,0,0,10,3);s.skin=skin;
            float[] wound=DiamondBlood.slashFist(s,DiamondBlood.COIL),out=DiamondBlood.slashFist(s,DiamondBlood.CUT_THROWN);
            assertTrue(wound[1]<0,"wound by its left shoulder: "+java.util.Arrays.toString(wound));
            assertTrue(out[1]>.4,"thrown out to its right: "+java.util.Arrays.toString(out));
            assertTrue(out[2]<wound[2]-.2,"down across: "+java.util.Arrays.toString(out));
        }
        assertTrue(DiamondBlood.CUT_THROWN>DiamondBlood.RELEASE&&DiamondBlood.CUT_THROWN<DiamondBlood.RELEASE+.05f,"just after the blood leaves the hand");
        // its fist fastest as it is thrown out
        float lastK=0,fastestAt=-1,fastest=0;
        for(float t=DiamondBlood.CUT_STRIKE;t<=DiamondBlood.CUT_THROWN+.001f;t+=1/240f){float k=DiamondBlood.slashStrike(t),v=k-lastK;if(v>fastest){fastest=v;fastestAt=t;}lastK=k;}
        assertEquals(DiamondBlood.CUT_THROWN,fastestAt,.006,"fastest as it goes out");
        // stopped short before the blood left the hand: no slash
        var cut=new DiamondBlood.Splash(0,0,0,10,3);cut.stopped=.3f;
        DiamondRushTest.clock(.35f);
        assertFalse(DiamondBlood.pose(cut,0,new CrazyDiamondLook().only(IDLE),new GoldRush.Shape(),new float[NAMES.size()]));
    }
    @Test void stoppedShortTheStandGoesBackWithoutAJump()throws Exception{
        // stopped before the smash (its user struck): no shards, the stand goes back
        for(float stopped:new float[]{.05f,.2f,.38f,.44f}){
            var b=withThrows();b.stopped=stopped;
            watchStand(b,stopped+DiamondBlood.CUT+DiamondBlood.RETURN+.5f,"stopped at "+stopped);
            assertFalse(b.smashed());
        }
    }

    // ───────────────────────────── the blade of blood (2.175.0) ─────────────────────────────

    /** A splash fixed as DiamondBloodFx.launch fixes it (its user at the origin facing +z), from the slash's hand toward {@code aim}, its body (null: no one) at {@code body}. */
    static DiamondBlood.Splash splash(Vec3d body,int seed){return splash(body,seed,true);}
    static DiamondBlood.Splash splash(Vec3d body,int seed,boolean right){
        var s=new DiamondBlood.Splash(0,0,0,0,seed);
        s.from=DiamondFling.hand(DiamondFling.splash(DiamondBlood.RELEASE,Float.NaN,right),right,Vec3d.ZERO,0);s.floor=0;
        if(body!=null){
            s.body=body;s.bodyHalf=.3;s.bodyTall=1.8;s.aimed=5;s.aim=body.add(0,1.2,-.3*.85);
            s.flight=DiamondBlood.flight(body.z-s.bodyHalf);
        }else{
            s.aim=new Vec3d(0,1.15,CrazyDiamondRules.BODY_HALF+CrazyDiamondRules.SPLASH_REACH+.4);s.flight=DiamondBlood.FLIGHT_MOST;
        }
        DiamondBloodFx.orient(s,right);
        DiamondBloodFx.plan(s);
        return s;
    }
    @Test void theBladeMeetsWhomItIsForAsTheServersBlowLands(){
        assertEquals(CrazyDiamondRules.SPLASH_LEAVES/20f,DiamondBlood.RELEASE,1e-6,"it leaves the hand as the server judges it");
        assertEquals(.45f,DiamondBlood.RELEASE,1e-6,"(2.175.0, the user's choice) at 0.45 s");
        for(double near:new double[]{0,.3,1,1.81,2.5,3.31,4,5.3})
            assertEquals(CrazyDiamondRules.splashFlight(near)/20f,DiamondBlood.flight(near),1e-6,"its flight for "+near);
        // it leaves the hand, and arrives at whom it is for when the server's blow lands there, however far off they are
        for(double z:new double[]{1.2,2.4,3.6,5.2})for(int seed=1;seed<=8;seed++){
            var s=splash(new Vec3d(0,0,z),seed);
            assertTrue(DiamondBloodFx.struck(s));
            assertTrue(DiamondBloodFx.bladeAt(s,0).distanceTo(s.from)<1e-6,"out of the hand");
            assertTrue(DiamondBloodFx.bladeAt(s,s.flight).distanceTo(s.aim)<1e-6,"there as the blow lands ("+z+")");
            // straight on, as fast all the way (a jet of it): no jump from one frame to the next
            double most=s.aim.distanceTo(s.from)/s.flight*FRAME*1.001;Vec3d last=null;
            for(float a=0;a<=s.flight+.1f;a+=FRAME){Vec3d p=DiamondBloodFx.bladeAt(s,a);if(last!=null)assertTrue(p.distanceTo(last)<=most+1e-9);last=p;}
        }
        // no one in reach: to the end of its reach, meeting no one
        var s=splash(null,3);assertFalse(DiamondBloodFx.struck(s));
        assertTrue(DiamondBloodFx.bladeAt(s,DiamondBlood.FLIGHT_MOST).distanceTo(s.aim)<1e-6);
    }
    @Test void theBladeOpensOutOfTheHandItsChordAcrossItsWayBowedDownToTheOffHandSide(){
        // small out of the hand, open by OPEN, without a jump
        assertEquals(DiamondBloodFx.BLADE_HALF*.2,DiamondBloodFx.bladeHalf(0),1e-6);
        assertEquals(DiamondBloodFx.BLADE_HALF,DiamondBloodFx.bladeHalf(DiamondBloodFx.OPEN),1e-6);
        for(float a=0;a<.2f;a+=FRAME)assertTrue(Math.abs(DiamondBloodFx.bladeHalf(a+FRAME)-DiamondBloodFx.bladeHalf(a))<DiamondBloodFx.BLADE_HALF*.45,"opens without a jump at "+a);
        for(boolean right:new boolean[]{true,false}){
            var s=splash(new Vec3d(0,0,3),5,right);
            Vec3d way=s.aim.subtract(s.from).normalize(),side=new Vec3d(-1,0,0);// facing +z: their right is -x
            // its chord across its way, from high to low, down to the side of the slashing hand (the backhand's)
            assertTrue(Math.abs(s.chord.dotProduct(way))<.3,"across its way: "+s.chord);
            assertTrue(s.chord.y<-.4&&s.chord.y>-.75,"tilted: "+s.chord);
            assertTrue(s.chord.dotProduct(side)*(right?1:-1)>.6,"down to the slashing hand's side: "+s.chord);
            // its keen edge bowed down and out to the other side, and on along its way (seen from the side it leads)
            assertTrue(s.bulge.y<-.3,"bowed down: "+s.bulge);
            assertTrue(s.bulge.dotProduct(side)*(right?1:-1)<-.2,"to the off-hand side: "+s.bulge);
            assertTrue(s.bulge.dotProduct(way)>.3,"on along its way: "+s.bulge);
            assertEquals(0,s.chord.dotProduct(new Vec3d(s.bulge.x,s.bulge.y,s.bulge.z).subtract(way.multiply(s.bulge.dotProduct(way))).normalize()),.35,"its bow off its chord");
        }
    }
    @Test void itsDropsEndOnWhomItIsForNotThroughThemAndFallOnTheFloor(){
        int ended=0,lying=0;
        for(int seed=1;seed<=40;seed++){
            Vec3d body=new Vec3d(0,0,2+seed%4);var s=splash(body,seed);
            for(int k=0;k<DiamondBloodFx.DROPS;k++){
                if(!DiamondBloodFx.shown(s,k))continue;
                float meet=DiamondBloodFx.meets(s,k),land=DiamondBloodFx.lands(s,k),lag=DiamondBloodFx.lag(s,k);
                var toss=DiamondBloodFx.drop(s,k);
                // drawn up to its end: never well inside them (one that meets them ends as it comes in)
                float until=Float.isNaN(meet)?(Float.isNaN(land)?1.6f:land):meet;
                for(float a=lag;a<until-1/120f;a+=1/120f){
                    double[] q=toss.at(Math.max(0,a-lag));
                    boolean in=Math.abs(q[0]-body.x)<.22&&Math.abs(q[2]-body.z)<.22&&q[1]>body.y+.1&&q[1]<body.y+1.7;
                    assertFalse(in,"drop "+k+" of "+seed+" goes through them: at "+q[0]+", "+q[1]+", "+q[2]);
                }
                if(!Float.isNaN(meet))ended++;else if(!Float.isNaN(land))lying++;
            }
            // struck: the drops it would break into at its end are not drawn
            for(int k=DiamondBloodFx.SHED;k<DiamondBloodFx.DROPS;k++)assertFalse(DiamondBloodFx.shown(s,k));
        }
        assertTrue(ended>20,"some end on them: "+ended);
        assertTrue(lying>40*5,"most fall on the floor round them: "+lying);
        // no one in reach: none meets anyone, all of it (its end broken into drops too) falls on the floor
        var s=splash(null,9);
        for(int k=0;k<DiamondBloodFx.DROPS;k++){
            assertTrue(DiamondBloodFx.shown(s,k));
            assertTrue(Float.isNaN(DiamondBloodFx.meets(s,k)));assertFalse(Float.isNaN(DiamondBloodFx.lands(s,k)),"drop "+k+" lands");
        }
    }
    @Test void itSheddsItsDropsAlongItsWayFromAlongItsChord(){
        var s=splash(new Vec3d(0,0,5),4);float T=s.flight,minLag=1,maxLag=0;double minAlong=0,maxAlong=0;
        for(int k=0;k<DiamondBloodFx.SHED;k++){
            float lag=DiamondBloodFx.lag(s,k);minLag=Math.min(minLag,lag);maxLag=Math.max(maxLag,lag);
            double[] q=DiamondBloodFx.drop(s,k).at(0);
            double along=new Vec3d(q[0],q[1],q[2]).subtract(DiamondBloodFx.bladeAt(s,lag)).dotProduct(s.chord)/DiamondBloodFx.bladeHalf(lag);
            minAlong=Math.min(minAlong,along);maxAlong=Math.max(maxAlong,along);
        }
        assertTrue(minLag>=0&&maxLag<=T*.92f+1e-5,"while it flies: "+minLag+" to "+maxLag+" of "+T);
        assertTrue(maxLag-minLag>T*.4f,"along its way, not all at once: "+minLag+" to "+maxLag);
        assertTrue(minAlong<-.4&&maxAlong>.4,"from along its chord, both horns: "+minAlong+" to "+maxAlong);
        assertTrue(minAlong>=-.95&&maxAlong<=.95);
        // those it breaks into at its end leave as it gets there
        for(int k=DiamondBloodFx.SHED;k<DiamondBloodFx.DROPS;k++)assertEquals(T,DiamondBloodFx.lag(s,k),1e-6);
    }

    // ───────────────────────────── its user's blood (2.175.0) ─────────────────────────────

    @Test void itsUsersBloodRunsFromTheHeadOntoThePalmDriesAndGoes(){
        float[] at0=DiamondBlood.wound(0,Float.NaN);
        assertEquals(0,at0[0]+at0[1]+at0[2],1e-6,"none before it begins");
        float[] run=DiamondBlood.wound(.15f,Float.NaN);
        assertTrue(run[0]>.9f&&run[1]>.9f&&run[2]<.01f,"run down the brow by the touch: "+java.util.Arrays.toString(run));
        float[] wiped=DiamondBlood.wound(.3f,Float.NaN);
        assertTrue(wiped[2]>.99f&&wiped[0]<.01f&&wiped[1]<.01f,"wiped onto the palm: "+java.util.Arrays.toString(wiped));
        float[] gone=DiamondBlood.wound(DiamondBlood.WOUND_STAYS+DiamondBlood.WOUND_FADES,Float.NaN);
        assertEquals(0,gone[0]+gone[1]+gone[2],1e-6,"gone");
        // stopped before it was wiped: it goes no further
        float[] stopped=DiamondBlood.wound(1,.12f);assertEquals(0,stopped[2],1e-6);
        // no stage comes or goes in a jump
        for(float t=0;t<DiamondBlood.WOUND_STAYS+2;t+=FRAME){
            float[] a=DiamondBlood.wound(t,Float.NaN),b=DiamondBlood.wound(t+FRAME,Float.NaN);
            for(int k=0;k<3;k++)assertTrue(Math.abs(a[k]-b[k])<.35f,"stage "+k+" jumps at "+t);
        }
        // drier as it goes
        assertTrue(DiamondBlood.woundTint(6)[1]<DiamondBlood.woundTint(1)[1]);
    }

    // ───────────────────────────── the hits (2.175.0) ─────────────────────────────

    @Test void theBladeAndTheShardsKnockWhomTheyStrikeAndDieAway(){
        for(boolean blade:new boolean[]{true,false}){
            float tau=blade?DiamondBloodHits.BLADE_TAU:DiamondBloodHits.SHARD_TAU;
            // nothing before it lands; in over a frame or two; died away by KEEP
            assertNull(DiamondBloodHits.knock(new DiamondBloodHits.Hit(-.05f,blade,false,0,7,null)));
            var at=DiamondBloodHits.knock(new DiamondBloodHits.Hit(.02f,blade,false,0,7,null));
            assertNotNull(at);assertTrue(at.back()>.03&&at.lean()>3,"knocked back and tipped back: "+at);
            assertNull(DiamondBloodHits.knock(new DiamondBloodHits.Hit(DiamondBloodHits.KEEP,blade,false,0,7,null)),"died away");
            // a guard takes most of it
            var guarded=DiamondBloodHits.knock(new DiamondBloodHits.Hit(.02f,blade,true,0,7,null));
            assertTrue(guarded.back()<at.back()*.5);
            // no jump from one frame to the next (but the frame or two it comes in over)
            float last=0;int big=0;
            for(float t=-.05f;t<DiamondBloodHits.KEEP;t+=FRAME){
                float j=DiamondBloodHits.jolt(new DiamondBloodHits.Hit(t,blade,false,0,7,null));
                if(Math.abs(j-last)>.5f)big++;last=j;
            }
            assertTrue(big<=2,"in over a frame or two, then smooth: "+big+" ("+tau+")");
        }
        // the blade harder than a shard
        assertTrue(DiamondBloodHits.knock(new DiamondBloodHits.Hit(.02f,true,false,0,7,null)).back()>DiamondBloodHits.knock(new DiamondBloodHits.Hit(.02f,false,false,0,7,null)).back());
    }
    /**
     * (2.175.0) The server's blow and its word of the blood come a tick or so before the blade drawn here lands: the red of
     * being hurt, the damage number and the blood on them wait for it (the real-game look from the side had the stain on
     * the dummy with the blade still a block off); a mark that took over from an older one shows that one until then.
     */
    @Test void itsBloodShowsOnThemAsTheBladeLandsNotBefore(){
        var user=java.util.UUID.randomUUID();
        var probe=splash(new Vec3d(0,0,3.6),4);float land=DiamondBloodHits.bladeLands(probe);
        assertFalse(Float.isNaN(land));
        // heard struck a tick before it is drawn landing, then a tick after
        for(int k:new int[]{-1,1}){
            long in=(long)Math.floor(land*20)+(k<0?-1:1);
            var s=new DiamondBlood.Splash(0,in,StandRush.ticks,0,4);
            s.from=probe.from;s.aim=probe.aim;s.floor=0;s.body=probe.body;s.bodyHalf=probe.bodyHalf;s.bodyTall=probe.bodyTall;s.aimed=5;s.flight=probe.flight;
            DiamondBloodFx.orient(s,true);DiamondBloodFx.plan(s);
            s.landedAt=s.age(0);s.target=5;s.did=dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.STRUCK;
            var old=new DiamondBlood.Mark(user,5,-200,200,StandRush.ticks,0);
            var mark=new DiamondBlood.Mark(user,5,0,0,StandRush.ticks,0);mark.before=old;
            DiamondBlood.splashes().put(user,s);
            try{
                if(k<0){
                    assertTrue(DiamondBloodHits.bladeHeld(s,5,0),"still on its way");
                    assertSame(old,DiamondBlood.showing(mark,0),"the old blood until it lands");
                    mark.before=null;assertNull(DiamondBlood.showing(mark,0),"none before it lands");
                    assertFalse(DiamondBloodHits.bladeHeld(s,6,0),"only on whom it struck");
                }else{
                    assertFalse(DiamondBloodHits.bladeHeld(s,5,0),"landed");
                    assertSame(mark,DiamondBlood.showing(mark,0),"on them as it lands");
                }
            }finally{DiamondBlood.splashes().remove(user);}
        }
        // a guard took it, or no one: nothing waits
        var g=new DiamondBlood.Splash(0,(long)Math.floor(land*20)-1,StandRush.ticks,0,4);
        g.from=probe.from;g.aim=probe.aim;g.flight=probe.flight;g.landedAt=g.age(0);g.target=5;g.did=dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.GUARDED;
        assertFalse(DiamondBloodHits.bladeHeld(g,5,0));
    }

    /**
     * (2.175.0) Its splat is heard as the blade is drawn landing on whom it struck: not on the tick the server's word
     * comes a tick or so before (its user's screen), at the tick that reaches the land; and never more than HELD_MOST after
     * the word, however far behind the blade is drawn.
     */
    @Test void itsSplatIsHeardAsTheBladeLandsNotAsTheWordComes(){
        var probe=splash(new Vec3d(0,0,3.6),4);float land=DiamondBloodHits.bladeLands(probe);
        assertFalse(Float.isNaN(land));
        var s=new DiamondBlood.Splash(0,0,StandRush.ticks,0,4);
        s.from=probe.from;s.aim=probe.aim;s.flight=probe.flight;s.target=5;s.did=dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.STRUCK;
        assertFalse(DiamondBlood.splatDue(s,land+1),"not before the word");
        // the word a tick before the land: the tick before it is not the one, the tick that reaches it is
        s.landedAt=land-.05f;
        assertFalse(DiamondBlood.splatDue(s,land-.05f),"the word's tick is before the land");
        int at=(int)Math.ceil((land-.026f)*20);
        assertTrue(DiamondBlood.splatDue(s,at/20f),"the tick that reaches the land");
        assertFalse(DiamondBlood.splatDue(s,(at-1)/20f),"not the tick before");
        assertTrue(Math.abs(at/20f-land)<=.026f+1e-4,"within half a tick of the land");
        // the word long before the blade is drawn there: no later than HELD_MOST after it
        s.landedAt=land-.5f;
        assertTrue(DiamondBlood.splatDue(s,land-.5f+DiamondBloodHits.HELD_MOST),"no more than HELD_MOST after the word");
        assertFalse(DiamondBlood.splatDue(s,land-.5f+DiamondBloodHits.HELD_MOST-.06f));
        // the word after the land (others' screens, late): at once
        s.landedAt=land+.1f;
        assertTrue(DiamondBlood.splatDue(s,land+.1f),"heard late: at once");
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
