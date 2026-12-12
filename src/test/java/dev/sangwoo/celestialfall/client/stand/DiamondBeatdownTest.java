package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.StandBeatdown.Body;
import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.util.UUID;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's beatdown as it is drawn (G, 2.176.0; 2.177.0 the clip's shots): its stand smooth at 60 fps through
 * its opening punch (met, no one there, stopped short) and its cutscene (to its end, cut short at any moment, its
 * cutscene's word heard late), its fists landing in the one struck, the one struck jolted and driven into the ground
 * without a jump and left as the rock has them, its user's and their limbs, its camera's shots (the clip's, out of every
 * body drawn, what each is about in its frame, steady within each), its rush's fists in the third and fourth shots (light onto their face from the stand's side, arms from out of the frame onto them, never past the lens), the
 * broken ground's pieces (thrown, caught, drawn back into the rock or the ground, crumbling), all without a jump.
 */
class DiamondBeatdownTest {
    static final float FRAME=1/60f;
    static final UUID USER=new UUID(11,12),VICTIM=new UUID(13,14);
    static final float LANDS=DiamondBeatdown.LANDS,FINAL=DiamondBeatdown.FINAL,MEND=DiamondBeatdown.MEND,FUSE=DiamondBeatdown.FUSE,FUSED=DiamondBeatdown.FUSED,END=DiamondBeatdown.END;

    /** Sets this client's clock to {@code t} seconds on a beatdown heard at its start; returns the frame's part of a tick. */
    static float clock(float t){long whole=(long)Math.floor(t*20+1e-4);DiamondBeatdown.ticks=whole;return Math.max(0,t*20-whole);}
    /** An opening punch begun at {@code start}, heard at once, its user at the origin facing {@code yaw}, the first one in its way {@code aim} blocks ahead. */
    static DiamondBeatdown.Beat punch(float yaw,long start,float aim){DiamondBeatdown.ticks=0;return new DiamondBeatdown.Beat(USER,start,0,yaw,aim);}
    /** One that struck someone standing three blocks ahead: its cutscene as the server tells it (held a little further back, driven along the rush, the rock at the end of it). */
    static DiamondBeatdown.Beat scene(float yaw,long start){
        var b=punch(yaw,start,2.7f);
        b.scene=true;b.sceneAt=LANDS;b.landedAt=LANDS;b.victim=20;b.victimId=VICTIM;b.met=20;
        b.from=new Vec3d(4,64,-7);b.victimFrom=b.at(b.from,3,0,0);
        b.hold=b.at(b.from,CrazyDiamondRules.beatHold(3),0,0);b.drift=CrazyDiamondRules.BEAT_DRIFT;
        b.rock=b.at(b.hold,b.drift,0,0);b.damage=60;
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
                assertTrue(Math.abs(shape.ahead-ahead)<.15,"it jumps "+(shape.ahead-ahead)+" along its way at "+t+" ("+what+")");
                assertTrue(Math.abs(shape.raise-raise)<.06,"it jumps "+(shape.raise-raise)+" up at "+t+" ("+what+")");
            }
            float l=DiamondBeatdown.lean(b,t),g=DiamondBeatdown.glow(b,t);
            assertTrue(Math.abs(l-lean)<4.5f,"it leans "+(l-lean)+" degrees in a frame at "+t+" ("+what+")");
            assertTrue(Math.abs(g-glow)<.12f,"its aura jumps "+(g-glow)+" at "+t+" ("+what+")");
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
        for(float end:new float[]{.95f,1.6f,2.45f,3.9f,5.75f,6.1f,6.4f,6.9f,7.6f,8.2f}){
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

    // ───────────────────────────── its fists ─────────────────────────────

    @Test void itsRushsFistsLandInTheOneStruck(){
        var b=scene(25,1000);
        float[] w=new float[NAMES.size()];
        for(int k=0;k<DiamondBeatdown.FISTS;k++){
            float t=DiamondBeatdown.fistAt(b,k);if(t>DiamondBeatdown.WIND-.05f)break;
            int stance=DiamondBeatdown.fistStance(b,k);
            java.util.Arrays.fill(w,0);DiamondBeatdown.stances(b,t,w);
            assertTrue(w[stance]>.9f,"fist "+k+" in its stance as it lands: "+w[stance]);
            boolean left=stance==RUSH_L||stance==RUSH_L_HI||stance==RUSH_L_LO;
            float[] fist=DiamondRush.grown(stance,left?0:1,DiamondBeatdown.armSize(b,t)*(1+DiamondRush.STRETCH));
            Vec3d at=StandPunchFx.on(fist,new StandPresence.Body(DiamondBeatdown.standFeet(b,t),b.yaw,1,null));
            Vec3d v=DiamondBeatdown.base(b,t);
            double into=at.subtract(v).dotProduct(b.f)+.3,side=at.subtract(v).dotProduct(b.r),up=at.y-v.y;
            assertTrue(into>-.05&&into<.45,"fist "+k+" at "+t+" lands "+into+" into their front");
            assertTrue(Math.abs(side)<.6,"fist "+k+" "+side+" to the side");
            assertTrue(up>.6&&up<1.9,"fist "+k+" "+up+" up their body");
        }
    }
    /**
     * (2.177.0) The third shot, close on their face, punches it as the clip's does: none of its fists to the belly (one
     * doubled them up over it, the top of their head into the lens), the face or the chest instead; the rest as the rush's.
     */
    @Test void theThirdShotsFistsGoToTheFaceNotTheBelly(){
        int face=0,chest=0;
        for(long start:new long[]{1000,1003,2471,50000,77777}){
            var b=scene(25,start);
            for(int k=0;k<DiamondBeatdown.FISTS;k++){
                float at=DiamondBeatdown.fistAt(b,k);int stance=DiamondBeatdown.fistStance(b,k),h=DiamondRushHits.height(stance);
                boolean left=stance==RUSH_L||stance==RUSH_L_HI||stance==RUSH_L_LO;
                assertEquals((k&1)==0,left,"fist "+k+" on its side");
                if(at>=DiamondBeatdown.SIDE&&at<DiamondBeatdown.FRONT){
                    assertTrue(h!=2,"fist "+k+" at "+at+" to the belly in the third shot");
                    if(h==1)face++;else chest++;
                }else assertEquals(DiamondRush.fist(k,b.seed),stance,"fist "+k+" at "+at+" as the rush's");
            }
        }
        assertTrue(face>20&&chest>20,"the face "+face+" and the chest "+chest+" both struck in the third shot");
    }
    @Test void itsLastBlowLandsOnThemAsItsBoomComes(){
        var b=scene(-120,1000);
        Vec3d fist=DiamondBeatdownFx.fistAt(b,FINAL,1);assertNotNull(fist);
        Body v=DiamondBeatdown.victim(b,FINAL,false);
        Vec3d chest=DiamondBeatdown.point(b,v,0,1.2);
        assertTrue(fist.distanceTo(chest)<.9,"its last blow "+fist.distanceTo(chest)+" from their chest");
        assertTrue(fist.y>v.feet().y+.5,"down onto them, not into the ground under them");
        // risen over them and leaning into it as it draws back and drives it down
        assertTrue(DiamondBeatdown.rise(FINAL-.05f)>.45f&&DiamondBeatdown.lean(b,FINAL)>DiamondBeatdown.LEAN-2,"risen "+DiamondBeatdown.rise(FINAL-.05f)+", leaning "+DiamondBeatdown.lean(b,FINAL));
        // its fist gets there fastest as it lands (thrown from its load, not eased in)
        Vec3d a=DiamondBeatdownFx.fistAt(b,FINAL-2*FRAME,1),c=DiamondBeatdownFx.fistAt(b,FINAL-FRAME,1),d=DiamondBeatdownFx.fistAt(b,FINAL-.1f,1),e=DiamondBeatdownFx.fistAt(b,FINAL-.1f+FRAME,1);
        assertTrue(fist.distanceTo(c)>a.distanceTo(c)&&a.distanceTo(c)>d.distanceTo(e),"faster and faster");
    }

    // ───────────────────────────── the one struck ─────────────────────────────

    @Test void theOneStruckIsJoltedAndDrivenDownWithoutAJumpAndLeftAsTheRockHasThem(){
        for(long start:new long[]{1000,1011,1503}){
            var b=scene(start%360,start);
            Body last=null;
            for(float t=LANDS-.04f;t<END;t+=FRAME){
                clock(t);Body v=DiamondBeatdown.victim(b,t);
                if(last!=null){
                    assertTrue(v.feet().distanceTo(last.feet())<.3,"their feet jump "+v.feet().distanceTo(last.feet())+" at "+t);
                    assertTrue(Math.abs(v.lean()-last.lean())<25&&Math.abs(v.roll()-last.roll())<25&&Math.abs(v.spin()-last.spin())<25,"they jerk too far in a frame at "+t);
                }
                last=v;
            }
            // driven back along the rush, down into the ground by the last blow, then sunk where the rock closes
            assertEquals(0,b.victimFrom.distanceTo(DiamondBeatdown.victim(b,LANDS).feet()),1e-6,"where they stood as it lands");
            assertTrue(DiamondBeatdown.victim(b,FINAL+.12f).feet().y<b.rock.y-.4,"driven down into the ground");
            Body end=DiamondBeatdown.victim(b,END-.001f),rock=DiamondBeatdown.inRock(b.rock,END-FUSED,Float.NaN);
            assertTrue(end.feet().distanceTo(rock.feet())<.02,"left where the rock holds them: "+end.feet()+" "+rock.feet());
            assertEquals(rock.lean(),end.lean(),.6);
            // out of it as it crumbles, standing where it held them
            Body free=DiamondBeatdown.inRock(b.rock,5,4);
            assertEquals(0,free.lean(),1e-6);assertEquals(0,free.feet().distanceTo(b.rock),1e-6);assertEquals(0,free.hold(),1e-6);
        }
    }
    @Test void killedTheyGoDownOnTheirBackWithoutAJump(){
        var b=scene(70,1000);b.killed=true;
        Body last=DiamondBeatdown.victim(b,FINAL-.05f);
        for(float t=FINAL-.05f;t<FINAL+1;t+=FRAME){
            clock(t);Body v=DiamondBeatdown.lying(b,t);
            assertTrue(v.feet().distanceTo(last.feet())<.3,"at "+t);assertTrue(Math.abs(v.lean()-last.lean())<25,"at "+t);
            last=v;
        }
        assertEquals(80,last.lean(),.5,"on their back");
    }
    @Test void itsUserAndTheOneStrucksLimbsMoveWithoutAJump(){
        var b=scene(0,1000);
        MotionPose user=null,struck=null;
        for(float t=LANDS;t<END;t+=FRAME){
            clock(t);var u=DiamondBeatdown.user(t);var s=DiamondBeatdown.struck(b,t);
            if(user!=null){limbs(user,u,30,"its user",t);limbs(struck,s,40,"the one struck",t);}
            user=u;struck=s;
        }
        // in the rock: from as the cutscene leaves them to standing as it crumbles
        MotionPose last=DiamondBeatdown.struck(b,END);
        for(float since=END-FUSED;since<6;since+=FRAME){var p=DiamondBeatdown.encasedPose(since,4.5f);limbs(last,p,40,"in the rock",since);last=p;}
    }
    private static void limbs(MotionPose a,MotionPose b,float most,String who,float t){
        for(int i=0;i<a.joint.length;i++)for(int j=0;j<3;j++){
            float d=Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(b.joint[i][j]-a.joint[i][j]));
            assertTrue(d<most,who+"'s joint "+i+"/"+j+" turns "+d+" in a frame at "+t);
        }
        for(int i=0;i<2;i++){assertTrue(Math.abs(b.elbow[i]-a.elbow[i])<most,who+"'s elbow at "+t);assertTrue(Math.abs(b.knee[i]-a.knee[i])<most,who+"'s knee at "+t);}
    }

    // ───────────────────────────── its camera ─────────────────────────────

    /** Whether {@code p} is in the frame of shot {@code s} (16:9). */
    static boolean framed(DiamondBeatdown.Shot s,Vec3d p,double fov){
        Vec3d d=s.look().subtract(s.eye()).normalize(),r=d.crossProduct(new Vec3d(0,1,0)).normalize(),up=r.crossProduct(d),q=p.subtract(s.eye());
        double z=q.dotProduct(d);if(z<=.1)return false;
        double tan=Math.tan(Math.toRadians(fov/2));
        return Math.abs(q.dotProduct(up)/z)<tan&&Math.abs(q.dotProduct(r)/z)<tan*16/9;
    }
    /** Where {@code p} is in the frame of {@code s}: right and up (1 at the frame's top edge). */
    static double[] screen(DiamondBeatdown.Shot s,Vec3d p){
        Vec3d d=s.look().subtract(s.eye()).normalize(),r=d.crossProduct(new Vec3d(0,1,0)).normalize(),up=r.crossProduct(d),q=p.subtract(s.eye());
        double z=q.dotProduct(d),tan=Math.tan(Math.toRadians(s.fov()/2));
        return new double[]{q.dotProduct(r)/z/tan,q.dotProduct(up)/z/tan};
    }
    /** How far apart {@code a} and {@code b} are in the frame of {@code s}, in blocks at {@code b}'s distance. */
    static double apart(DiamondBeatdown.Shot s,Vec3d a,Vec3d b){
        double[] p=screen(s,a),q=screen(s,b);double z=b.subtract(s.eye()).dotProduct(s.look().subtract(s.eye()).normalize()),tan=Math.tan(Math.toRadians(s.fov()/2));
        return Math.hypot(p[0]-q[0],p[1]-q[1])*tan*z;
    }
    /** The stand's head (side -1) or a shoulder (0 left, 1 right) where its stances {@code w} have it at {@code t}. */
    static Vec3d standPoint(DiamondBeatdown.Beat b,float t,float[] w,int side){
        float[] at=new float[3];
        for(int i=0;i<w.length;i++)for(int k=0;k<3;k++){
            if(side>=0)at[k]+=w[i]*DiamondRush.shoulders()[i][side][k];
            else at[k]+=w[i]*(DiamondRush.shoulders()[i][0][k]+DiamondRush.shoulders()[i][1][k])/2;
        }
        if(side<0)at[2]+=.2f;
        return StandPunchFx.on(DiamondBeatdownFx.leaned(at,DiamondBeatdown.lean(b,t)),new StandPresence.Body(DiamondBeatdown.standFeet(b,t),b.yaw,1,null));
    }
    /** How far {@code p} is from the segment {@code a}–{@code b}. */
    static double off(Vec3d p,Vec3d a,Vec3d b){
        Vec3d ab=b.subtract(a);double u=Math.max(0,Math.min(1,p.subtract(a).dotProduct(ab)/ab.lengthSquared()));
        return p.distanceTo(a.add(ab.multiply(u)));
    }
    @Test void itsShotsAreTheClipsKeepOutOfWhatIsDrawnAndAreSteadyWithin(){
        for(long start:new long[]{1000,1290}){
            var b=scene(start==1000?0:137,start);
            DiamondBeatdown.Shot last=null;int lastCut=-1;
            for(float t=LANDS;t<END;t+=FRAME){
                clock(t);var s=DiamondBeatdown.at(b,t);
                int cut=0;while(cut+1<DiamondBeatdown.CUTS.length&&t>=DiamondBeatdown.CUTS[cut+1])cut++;
                assertTrue(s.fov()>=32&&s.fov()<=72,"its lens "+s.fov()+" at "+t);
                Body v=DiamondBeatdown.victim(b,t,false);
                Vec3d feet=v.feet(),head=DiamondBeatdown.point(b,v,0,1.9);
                // the first two from their own eyes (they are not drawn then); every other out of them
                double inThem=off(s.eye(),feet.add(0,.1,0),head);
                // (the lunge's a little behind them: its fists land in front of the lens, not on it)
                if(DiamondBeatdown.inside(t))assertTrue(inThem<(cut==0?.5:1.1),"the glare not from their eyes at "+t+": "+inThem);
                else assertTrue(inThem>.55,"in the one struck at "+t+": "+inThem);
                // out of the stand while it is drawn on this camera (from the fourth shot its eyes are the camera's, and the last is their hand alone)
                Vec3d sf=DiamondBeatdown.standFeet(b,t);float[] top=DiamondBeatdownFx.leaned(new float[]{0,0,1.95f},DiamondBeatdown.lean(b,t));
                Vec3d sTop=StandPunchFx.on(top,new StandPresence.Body(sf,b.yaw,1,null));
                if(!DiamondBeatdown.standUnseen(b,t))assertTrue(off(s.eye(),sf.add(0,.4,0),sTop)>.7,"in the stand at "+t+": "+off(s.eye(),sf.add(0,.4,0),sTop));
                else assertTrue(cut>=2,"its stand not drawn in shot "+(cut+1));
                // out of its user while it is drawn (only in the last: the clip's shots have only the two)
                if(!DiamondBeatdown.userUnseen(b,t)){assertEquals(6,cut);assertTrue(off(s.eye(),b.from.add(0,.1,0),b.from.add(0,1.8,0))>.5,"in its user at "+t);}
                // what each is about, the clip's: the stand glaring down at them and lunging (its face high), their face from
                // beside, them where the stand's eyes are (its blows, the blast, the shards), their hand out of the rock
                float[] w=new float[NAMES.size()];DiamondBeatdown.stances(b,t,w);
                Vec3d sHead=standPoint(b,t,w,-1);
                switch(cut){
                    case 0,1->{
                        assertTrue(framed(s,sHead,s.fov()),"the stand's face out of shot "+(cut+1)+" at "+t);
                        assertTrue(screen(s,sHead)[1]>-.1,"the stand's face low in shot "+(cut+1)+" at "+t+": "+screen(s,sHead)[1]);
                    }
                    case 2->{
                        Vec3d face=DiamondBeatdown.head(b,v);
                        assertTrue(framed(s,face,s.fov()),"their face out of the third shot at "+t);
                        assertTrue(Math.hypot(screen(s,face)[0],screen(s,face)[1])<.5,"their face off the middle of the third shot at "+t);
                        // (the stand's head and shoulders not over their face)
                        for(int side=-1;side<2&&!DiamondBeatdown.standUnseen(b,t);side++){
                            Vec3d near=standPoint(b,t,w,side);
                            if(near.distanceTo(s.eye())<face.distanceTo(s.eye())-.3)assertTrue(apart(s,near,face)>.42,"their face behind the stand at "+t);
                        }
                    }
                    case 6->{
                        Vec3d hand=DiamondBeatdown.hand(b);
                        assertTrue(framed(s,hand,s.fov())&&Math.hypot(screen(s,hand)[0],screen(s,hand)[1])<.35,"their hand off the middle of the last shot at "+t);
                    }
                    default->assertTrue(framed(s,DiamondBeatdown.chest(b,v),s.fov()),"them out of shot "+(cut+1)+" at "+t);
                }
                // steady within each shot: moving slowly
                if(last!=null&&cut==lastCut){
                    assertTrue(s.eye().distanceTo(last.eye())<.12,"its eye jumps "+s.eye().distanceTo(last.eye())+" at "+t);
                    assertTrue(s.look().distanceTo(last.look())<.2,"what it looks at jumps "+s.look().distanceTo(last.look())+" at "+t);
                    assertTrue(Math.abs(s.fov()-last.fov())<.5,"its lens at "+t);
                }
                last=s;lastCut=cut;
            }
        }
        // the painted shots: from its lunge until the rock's shot; the world drawn in the first and the last
        var b=scene(0,1000);
        assertFalse(DiamondBeatdown.painted(b,DiamondBeatdown.LUNGE-.01f));assertTrue(DiamondBeatdown.painted(b,DiamondBeatdown.LUNGE));
        assertTrue(DiamondBeatdown.painted(b,DiamondBeatdown.ROCK_SHOT-.01f));assertFalse(DiamondBeatdown.painted(b,DiamondBeatdown.ROCK_SHOT));
        // its jolts: the opening blow, the heavy fists (held at their height a moment), the last blow hardest, the rock closing; never far, never turned
        double most=0;
        for(float t=LANDS;t<END;t+=FRAME){
            var j=DiamondBeatdown.jolt(b,t);
            assertTrue(Math.abs(j.right())<.2&&Math.abs(j.up())<.16&&Math.abs(j.roll())<4.5&&j.lens()<13,"jolt at "+t);
            most=Math.max(most,Math.abs(j.right())+Math.abs(j.up()));
        }
        assertTrue(DiamondBeatdown.jolt(b,FINAL+.02f).lens()>DiamondBeatdown.jolt(b,LANDS+.02f).lens(),"the last blow the hardest");
        for(int k=0;k<DiamondBeatdown.FISTS;k++)if(DiamondRushHits.heavy(k,b.seed)){
            float at=DiamondBeatdown.fistAt(b,k);
            assertEquals(DiamondBeatdown.jolt(b,at+.02f).lens(),DiamondBeatdown.jolt(b,at+.02f+DiamondBeatdown.HEAVY_HOLD*.5f).lens(),.25,"a heavy fist's jolt not held at "+at);
            break;
        }
    }
    /** Where {@code p} is in the frame of {@code s} as a fraction of its half height and width (beyond 1 out of a 16:9 frame). */
    static double edge(DiamondBeatdown.Shot s,Vec3d p){double[] q=screen(s,p);return Math.max(Math.abs(q[0])/(16/9.),Math.abs(q[1]));}
    /** The camera of shot {@code s} as DiamondBarrage takes it: its eye, what it looks at, its lens, a 16:9 frame. */
    static java.util.List<DiamondBarrage.Arm> arms(DiamondBeatdown.Beat b,float t,DiamondBeatdown.Shot s){
        return DiamondBarrage.arms(b,t,DiamondBeatdown.victim(b,t),s.eye(),s.look(),s.fov(),16/9.);
    }
    @Test void itsRushsFistsInTheThirdAndFourthShotsLandInTurnEachShotItsOwn(){
        var b=scene(0,1000);
        float last=-1;
        for(int k=0;k<DiamondBarrage.COUNT;k++){
            float at=DiamondBarrage.lands(b,k);
            assertTrue(at>last,"fist "+k+" lands before the last");last=at;
            if(k<DiamondBarrage.SIDE_COUNT)assertTrue(at>=DiamondBeatdown.SIDE&&at<DiamondBeatdown.FRONT,"the third shot's fist "+k+" out of it: "+at);
            else assertTrue(at>=DiamondBeatdown.FRONT&&at<DiamondBarrage.ALL,"the fourth shot's fist "+k+" out of it: "+at);
            assertTrue(DiamondBarrage.landed(b,at+1e-4f)>=k+1&&DiamondBarrage.landed(b,at-1e-4f)<=k,"fist "+k+" not counted as it lands");
            double[] spot=DiamondBarrage.spot(b,k);
            // the third shot's at their face, the fourth's round their outline
            if(k<DiamondBarrage.SIDE_COUNT)assertTrue(spot[1]>=1.4&&spot[1]<=1.76&&Math.abs(spot[0])<=.1,"the third shot's fist "+k+" off their face");
            else assertTrue(spot[1]>=.75&&spot[1]<=1.9&&Math.abs(spot[0])<=.34,"the fourth shot's fist "+k+" off them");
        }
        assertFalse(DiamondBarrage.heavy(b,0));
        for(int k=DiamondBarrage.SIDE_COUNT;k<DiamondBarrage.SIDE_COUNT+4;k++)assertFalse(DiamondBarrage.heavy(b,k),"the fourth shot's first fists heavy");
        // fast: forty a second in the fourth
        assertTrue(DiamondBarrage.FRONT_COUNT>=(DiamondBarrage.ALL-DiamondBarrage.FRONT_FROM)*36,"the fourth shot's fists too few: "+DiamondBarrage.FRONT_COUNT);
    }
    @Test void theFourthShotsArmsComeInFromOutOfTheFrameOntoThemNeverPastTheLens(){
        for(long start:new long[]{1000,1290}){
            var b=scene(start==1000?0:137,start);
            int landed=0,most=0;java.util.Map<Integer,DiamondBarrage.Arm> last=new java.util.HashMap<>();
            for(float t=DiamondBeatdown.FRONT;t<FINAL;t+=1/960f){
                clock(t);var s=DiamondBeatdown.at(b,t);Body v=DiamondBeatdown.victim(b,t);
                var arms=arms(b,t,s);var now=new java.util.HashMap<Integer,DiamondBarrage.Arm>();
                int converging=0;
                for(var a:arms){
                    assertTrue(a.k()>=DiamondBarrage.SIDE_COUNT,"the third shot's fist "+a.k()+" in the fourth at "+t);
                    // its shoulder out of the frame (the arm comes in from just out of it), its line never past the lens
                    assertTrue(edge(s,a.shoulder())>.99,"fist "+a.k()+"'s shoulder in the frame at "+t+": "+edge(s,a.shoulder()));
                    assertTrue(off(s.eye(),a.shoulder(),a.fist())>.6,"fist "+a.k()+"'s arm "+off(s.eye(),a.shoulder(),a.fist())+" from the lens at "+t);
                    if(a.k()==DiamondBarrage.COUNT){converging++;continue;}
                    // in, on its place on them
                    // in (driving a little further in along its line as it lands), on its place on them
                    if(a.in()>=.999f){
                        double drive=(a.in()-1)*a.fist().distanceTo(a.shoulder())+.02;
                        assertTrue(a.fist().distanceTo(DiamondBarrage.hit(b,v,a.k()))<drive,"fist "+a.k()+" off its place at "+t);
                        landed++;
                    }
                    // without a jump between two moments a 960th apart
                    var was=last.get(a.k());
                    if(was!=null){
                        // (fast: it snaps in from out of the frame, onto them as they are knocked about; never a jump)
                        assertTrue(a.fist().distanceTo(was.fist())<.2&&a.shoulder().distanceTo(was.shoulder())<.2,"fist "+a.k()+" jumps at "+t+": fist "+a.fist().distanceTo(was.fist())+" shoulder "+a.shoulder().distanceTo(was.shoulder())+" in "+was.in()+" to "+a.in()+" lands "+DiamondBarrage.lands(b,a.k()));
                        assertEquals(was.side(),a.side(),"fist "+a.k()+" changes hands at "+t);
                    }
                    now.put(a.k(),a);
                }
                last=now;most=Math.max(most,now.size());
                // all of them in at once as its last blow comes
                if(t>DiamondBarrage.ALL+DiamondBarrage.ALL_TIME+.005f)assertEquals(DiamondBarrage.CONVERGE,converging,"not all in at the last at "+t);
                else if(t<DiamondBarrage.ALL)assertEquals(0,converging,"in at once too soon at "+t);
            }
            assertTrue(landed>DiamondBarrage.FRONT_COUNT*5,"its fists hardly land: "+landed);
            assertTrue(most>=4&&most<=14,"how many at once: "+most);
        }
        // not in the cutscene: none
        var b=scene(0,1000);Body v=DiamondBeatdown.victim(b,DiamondBeatdown.FRONT+.5f);b.scene=false;
        var s=new DiamondBeatdown.Shot(new Vec3d(0,66,0),new Vec3d(0,66,3),60);
        assertTrue(DiamondBarrage.arms(b,DiamondBeatdown.FRONT+.5f,v,s.eye(),s.look(),s.fov(),16/9.).isEmpty());
    }
    @Test void theThirdShotsFistsComeFromTheStandsSideOntoTheirFace(){
        var b=scene(0,1000);int landed=0;
        for(float t=DiamondBeatdown.SIDE;t<DiamondBeatdown.FRONT;t+=FRAME){
            clock(t);var s=DiamondBeatdown.at(b,t);Body v=DiamondBeatdown.victim(b,t);
            for(var a:arms(b,t,s)){
                assertTrue(a.k()<DiamondBarrage.SIDE_COUNT,"the fourth shot's fist in the third at "+t);
                // from out of the frame on one side: the stand's (toward its user)
                assertTrue(screen(s,a.shoulder())[0]>screen(s,a.fist())[0]+.3,"fist "+a.k()+" not from the frame's right at "+t);
                assertTrue(off(s.eye(),a.shoulder(),a.fist())>.5,"fist "+a.k()+" at the lens at "+t);
                if(a.in()>=.999f){
                    double drive=(a.in()-1)*DiamondBarrage.RETRACT*a.fist().distanceTo(a.shoulder())+.02;
                    assertTrue(a.fist().distanceTo(DiamondBarrage.hit(b,v,a.k()))<drive,"fist "+a.k()+" off their face");landed++;
                }
            }
        }
        assertTrue(landed>DiamondBarrage.SIDE_COUNT,"its fists hardly land in the third shot: "+landed);
        assertTrue(screen(DiamondBeatdown.at(b,DiamondBeatdown.SIDE+.5f),DiamondBeatdown.point(b,DiamondBeatdown.victim(b,DiamondBeatdown.SIDE+.5f),-1,1.5))[0]>0,"the stand's side not the frame's right");
    }
    @Test void underItsOwnRushTheyAreKnockedAboutWithoutAJumpAndKeepTheirFaceToTheLens(){
        var b=scene(0,1000);Body last=null;double spinMost=0;
        for(float t=DiamondBeatdown.SIDE;t<FINAL-.05f;t+=FRAME){
            Body v=DiamondBeatdown.victim(b,t,true,true);
            if(last!=null){
                assertTrue(Math.abs(v.lean()-last.lean())<18&&Math.abs(v.roll()-last.roll())<18&&Math.abs(v.spin()-last.spin())<18,"they jump at "+t);
                assertTrue(v.feet().distanceTo(last.feet())<.2,"they jump "+v.feet().distanceTo(last.feet())+" at "+t);
            }
            if(t>=DiamondBeatdown.FRONT)spinMost=Math.max(spinMost,Math.abs(v.spin()));
            last=v;
        }
        assertTrue(spinMost<16,"turned from the lens in the fourth shot: "+spinMost);
        assertTrue(spinMost>.5,"not knocked about at all in the fourth shot");
    }

    // ───────────────────────────── the broken ground ─────────────────────────────

    static final Vec3d C=new Vec3d(10,64,-3),F=new Vec3d(.6,0,.8),R=new Vec3d(-.8,0,.6);
    @Test void itsPiecesFlyAreCaughtAndGoHomeIntoTheRockWithoutAJump(){
        for(int seed:new int[]{5,909,123457}){
            for(int k=0;k<DiamondBeatdownFx.PIECES;k++){
                DiamondBeatdownFx.Piece last=null;
                for(float t=FINAL;t<FUSED+.4f;t+=FRAME){
                    var p=DiamondBeatdownFx.piece(C,F,R,seed,k,t,true,Float.NaN);
                    if(p==null){assertTrue(k>=DiamondBeatdownFx.ROCK_PIECES,"rock piece "+k+" gone at "+t);last=null;continue;}
                    assertTrue(p.at().y>=C.y-.6,"piece "+k+" under the ground at "+t);
                    if(last!=null)assertTrue(p.at().distanceTo(last.at())<.3,"piece "+k+" jumps "+p.at().distanceTo(last.at())+" at "+t+" (seed "+seed+")");
                    last=p;
                }
                if(k<DiamondBeatdownFx.ROCK_PIECES){
                    float home=DiamondBeatdownFx.home(seed,k);
                    assertTrue(home<FUSED-.02f,"rock piece "+k+" home at "+home);
                    // home: where the rock's own word puts it, in every way
                    for(float t:new float[]{home+.001f,FUSED,FUSED+.3f}){
                        var p=DiamondBeatdownFx.piece(C,F,R,seed,k,t,true,Float.NaN);var q=DiamondBeatdownFx.rockPiece(C,F,R,seed,k,t-FUSED,Float.NaN);
                        assertTrue(p.at().distanceTo(q.at())<1e-3,"rock piece "+k+" not where the rock has it at "+t);
                        assertEquals(q.size(),p.size(),1e-6);assertEquals(q.rim(),p.rim(),1e-4);
                        assertEquals(0,net.minecraft.util.math.MathHelper.wrapDegrees(p.yaw()-q.yaw()),.01);
                        assertEquals(0,net.minecraft.util.math.MathHelper.wrapDegrees(p.pitch()-q.pitch()),.01);
                        assertEquals(0,net.minecraft.util.math.MathHelper.wrapDegrees(p.roll()-q.roll()),.01);
                    }
                }else assertNull(DiamondBeatdownFx.piece(C,F,R,seed,k,FUSED,true,Float.NaN),"chip "+k+" back in the ground as the rock closes");
                // caught: stopped in the air once the light has come
                var a=DiamondBeatdownFx.piece(C,F,R,seed,k,FUSE-.03f,true,Float.NaN);var c=DiamondBeatdownFx.piece(C,F,R,seed,k,FUSE-.03f+FRAME,true,Float.NaN);
                if(DiamondBeatdownFx.goesBack(seed,k)>FUSE)assertTrue(a.at().distanceTo(c.at())<.06,"piece "+k+" still flies "+a.at().distanceTo(c.at())+" in the light");
                // killed: every piece back into the ground
                assertNull(DiamondBeatdownFx.piece(C,F,R,seed,k,FUSED,false,Float.NaN),"piece "+k+" not back in the ground with no rock");
            }
        }
    }
    @Test void notMendedItsPiecesFallRestAndAreGone(){
        float cut=FINAL+.2f;
        for(int k=0;k<DiamondBeatdownFx.PIECES;k++){
            DiamondBeatdownFx.Piece last=null;
            for(float t=FINAL;t<cut+1.3f;t+=FRAME){
                var p=DiamondBeatdownFx.piece(C,F,R,77,k,t,false,cut);
                if(p==null){assertTrue(t>=cut+.6f,"gone too soon at "+t);last=null;continue;}
                if(last!=null)assertTrue(p.at().distanceTo(last.at())<.3,"piece "+k+" jumps at "+t);
                last=p;
            }
            assertNull(DiamondBeatdownFx.piece(C,F,R,77,k,cut+1.21f,false,cut));
            var rest=DiamondBeatdownFx.piece(C,F,R,77,k,cut+.6f,false,cut);var later=DiamondBeatdownFx.piece(C,F,R,77,k,cut+.6f+FRAME,false,cut);
            if(DiamondBeatdownFx.size(77,k)<.4)assertTrue(rest.at().distanceTo(later.at())<.02,"chip "+k+" at rest before it goes");
            var going=DiamondBeatdownFx.piece(C,F,R,77,k,cut+1.15f,false,cut);
            assertTrue(going.at().y<C.y+DiamondBeatdownFx.size(77,k)*.5-1e-3&&going.size()<DiamondBeatdownFx.size(77,k)*.1,"piece "+k+" shrinking down into the ground");
        }
    }
    @Test void theRockHoldsThemAndCrumblesWithoutAJump(){
        float freed=3;
        for(int k=0;k<DiamondBeatdownFx.ROCK_PIECES;k++){
            DiamondBeatdownFx.Piece last=null;
            for(float since=0;since<freed+DiamondBeatdownFx.CRUMBLE+.1f;since+=FRAME){
                var p=DiamondBeatdownFx.rockPiece(C,F,R,31,k,since,freed);
                if(p==null){assertTrue(since>=freed+DiamondBeatdownFx.CRUMBLE-1e-4,"gone at "+since);last=null;continue;}
                assertTrue(p.at().y>=C.y-.05,"piece "+k+" under the ground at "+since);
                if(last!=null)assertTrue(p.at().distanceTo(last.at())<.3,"piece "+k+" jumps at "+since);
                last=p;
            }
            // its seam glows as it closes and cools
            assertTrue(DiamondBeatdownFx.rockPiece(C,F,R,31,k,0,Float.NaN).rim()>.99f);assertEquals(0,DiamondBeatdownFx.rockPiece(C,F,R,31,k,1,Float.NaN).rim(),1e-6);
        }
        // its places close round them, their right arm's side left open high up
        boolean[] round=new boolean[12];
        for(var s:DiamondBeatdownFx.SLOTS){
            if(s[1]<.8)for(int a=0;a<12;a++)if(Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(s[0]-a*30))<=31)round[a]=true;
            if(s[1]>.8)assertTrue(Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(s[0]-270))>50,"its top closes over the arm that sticks out at "+s[0]);
        }
        for(int a=0;a<12;a++)assertTrue(round[a],"open low at "+a*30+" degrees");
    }
    /** A point of the player model's (blocks off its feet, its own frame) in the one struck's body's terms: right, up, front. */
    static Vec3d body(org.joml.Vector3f v){return new Vec3d(-v.x*.9375,(1.5-v.y)*.9375,-v.z*.9375);}
    /** Where a point of the one struck's body (right, up, front: they face its user) is in the world, off the rock's foot (they sunk in it). */
    static Vec3d world(DiamondBeatdown.Beat b,Vec3d p){return b.rock.add(DiamondBeatdown.world(b,new dev.sangwoo.celestialfall.client.kageno.R6.Dir(p.x,0,p.z)).multiply(Math.hypot(p.x,p.z))).add(0,p.y-DiamondBeatdown.SUNK,0);}
    /**
     * (2.178.0) Their hand out of the rock (DiamondHand on the player model, as the rock holds them): thrust up out of its
     * top beside their head, clear of it, every fingertip over the rock's top pieces; the middle of its claw (straining or not)
     * where the last shot looks for it (DiamondBeatdown.hand); spread as the rock closes, its fingers moving without a jump.
     */
    @Test void theirHandClawsUpOutOfTheRocksTopWhereTheLastShotLooks(){
        var b=scene(0,0);
        // the rock's top pieces' tops (over the ground, its foot)
        double top=0;
        for(int k=0;k<DiamondBeatdownFx.ROCK_PIECES;k++){var p=DiamondBeatdownFx.slot(Vec3d.ZERO,new Vec3d(0,0,1),new Vec3d(-1,0,0),b.seed,k);top=Math.max(top,p.at().y+p.size()/2);}
        var model=new dev.sangwoo.celestialfall.client.MotionPlayerModel(false);
        org.joml.Vector3f[] last=null;
        for(float since=0;since<2.5f;since+=FRAME){
            var pose=DiamondBeatdown.encasedPose(since,Float.NaN);
            dev.sangwoo.celestialfall.client.MotionRig.reset(model);dev.sangwoo.celestialfall.client.MotionRig.apply(model,pose,0,0);
            var elbow=model.rightArm.getChild("elbow");var hand=elbow.getChild(DiamondHand.NAME);
            float open=Math.min(1,DiamondBeatdown.smooth((since+.04f)/.16f)),strain=(float)Math.max(0,Math.sin(since*2.3))*.6f;
            DiamondHand.pose(hand,open,strain,since);
            var m=new net.minecraft.client.util.math.MatrixStack();model.rightArm.rotate(m);elbow.rotate(m);hand.rotate(m);
            var tips=new org.joml.Vector3f[5];Vec3d claw=body(new org.joml.Vector3f().mulPosition(m.peek().getPositionMatrix()));
            for(int i=0;i<5;i++){
                m.push();var f=hand.getChild(i<4?"finger"+i:"thumb");f.rotate(m);f.getChild("tip").rotate(m);
                tips[i]=new org.joml.Vector3f(0,(i<4?1.8f:1.5f)/16,0).mulPosition(m.peek().getPositionMatrix());m.pop();
            }
            if(since>=.25f){
                for(int i=0;i<4;i++){
                    Vec3d tip=body(tips[i]);
                    assertTrue(tip.y-DiamondBeatdown.SUNK>top+.15,"finger "+i+" not up out of the rock's top ("+(tip.y-DiamondBeatdown.SUNK)+" against "+top+") at "+since);
                    // clear of their head (its side, half a head wide), thrown back as it is
                    assertTrue(Math.abs(tip.x)>.3,"finger "+i+" over their head at "+since);
                    claw=claw.add(tip);
                }
                claw=claw.multiply(1/5.0);
                Vec3d aimed=DiamondBeatdown.hand(b).subtract(b.rock).add(0,DiamondBeatdown.SUNK,0);
                Vec3d mine=world(b,claw).subtract(b.rock).add(0,DiamondBeatdown.SUNK,0);
                assertTrue(aimed.distanceTo(mine)<.08,"the last shot looks "+aimed.distanceTo(mine)+" off the middle of their claw at "+since);
            }
            // (bursting open over its first 0.16 s as the rock closes, before the last shot is on it; steady after)
            if(last!=null)for(int i=0;i<5;i++)
                assertTrue(new Vec3d(tips[i].x,tips[i].y,tips[i].z).distanceTo(new Vec3d(last[i].x,last[i].y,last[i].z))<(since<.22f?.14:.05),"finger "+i+" jumps at "+since);
            last=tips;
        }
    }

    @Test void itsCameraSwingsBackRoundItsUserClearOfItsStand(){
        // its user's view: from its last shot back to a gameplay camera behind them, round them, never into its stand at their side
        for(float yaw:new float[]{0,90,213}){
            var b=scene(yaw,40);clock(END);
            // (2.177.0: the stand is back at its user's shoulder as the cutscene ends: StandPresence's place, right .85, back .55)
            Vec3d from=DiamondBeatdown.at(b,END).eye(),to=b.at(b.from,-4.2,1.9,0),stand=b.at(b.from,-.55,.2,.85);
            Vec3d last=null;double nearest=Double.MAX_VALUE;
            for(int i=0;i<=18;i++){
                float k=i/18f;var eye=DiamondBeatdown.orbit(from,to,k,b.from);
                if(i==0)assertTrue(eye.distanceTo(from)<1e-6,"it starts where its last shot is");
                if(i==18)assertTrue(eye.distanceTo(to)<1e-6,"it ends at the gameplay camera");
                if(last!=null)assertTrue(eye.distanceTo(last)<1.1,"it jumps at "+k);
                for(double up=0;up<=2.1;up+=.3)nearest=Math.min(nearest,eye.distanceTo(stand.add(0,up,0)));
                last=eye;
            }
            assertTrue(nearest>1.8,"it comes "+nearest+" from its stand (facing "+yaw+")");
        }
        // right over its pivot: straight
        var a=new Vec3d(0,70,0);var c=new Vec3d(3,71,4);
        assertTrue(DiamondBeatdown.orbit(a,c,.5f,new Vec3d(0,64,0)).distanceTo(a.lerp(c,.5))<1e-6);
    }
}
