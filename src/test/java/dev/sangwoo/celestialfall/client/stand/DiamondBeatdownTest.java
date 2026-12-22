package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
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
 * Crazy Diamond's beatdown as it is drawn (G, 2.176.0; 2.179.0 on its clip's sound; 2.180.0 Crazy Diamond's own: the
 * ground behind them mended into a rock, slammed back against it and beaten there, they and the rock burst by the last
 * blow and mended back together into Angelo's rock round them): its stand smooth at 60 fps through its opening punch
 * (met, no one there, stopped short) and its cutscene (to its end, cut short at any moment, its cutscene's word heard
 * late); its seizing hand at their collar as it slams them back, its great blow and its last landing in them, fastest
 * as they land, the rush's fists landing in them; the one struck slammed back, pinned against the rock, thrown with its
 * pieces, held in the light and drawn back home into it, never with a jump; killed by it closing, up out of it as it
 * falls apart; the rock's pieces coming up out of the ground, bursting, caught, home round them, crumbling, never with a
 * jump; its user's and their limbs; its camera's shots (out of every body by a long way, the two framed, steady within
 * each, shaken but never turned but by the last blow and the rock closing); its camera swung back to its user.
 */
class DiamondBeatdownTest {
    static final float FRAME=1/60f;
    static final UUID USER=new UUID(11,12),VICTIM=new UUID(13,14);
    static final float LANDS=DiamondBeatdown.LANDS,FIRST=DiamondBeatdown.FIRST,DRAW=DiamondBeatdown.DRAW,FINAL=DiamondBeatdown.FINAL,
        BREAK=DiamondBeatdown.BREAK,MEND=DiamondBeatdown.MEND,PULLED=DiamondBeatdown.PULLED,CLOSED=DiamondBeatdown.CLOSED,END=DiamondBeatdown.END;

    /** Sets this client's clock to {@code t} seconds on a beatdown heard at its start; returns the frame's part of a tick. */
    static float clock(float t){long whole=(long)Math.floor(t*20+1e-4);DiamondBeatdown.ticks=whole;return Math.max(0,t*20-whole);}
    /** An opening punch begun at {@code start}, heard at once, its user at the origin facing {@code yaw}, the first one in its way {@code aim} blocks ahead. */
    static DiamondBeatdown.Beat punch(float yaw,long start,float aim){DiamondBeatdown.ticks=0;return new DiamondBeatdown.Beat(USER,start,0,yaw,aim);}
    /**
     * One that struck someone standing three blocks ahead on flat ground: its cutscene as the server tells it (knocked a
     * little further back, pinned a little behind that, the rock's middle behind them).
     */
    static DiamondBeatdown.Beat scene(float yaw,long start){
        var b=punch(yaw,start,2.7f);
        b.scene=true;b.sceneAt=LANDS;b.landedAt=LANDS;b.victim=20;b.victimId=VICTIM;b.met=20;
        b.from=new Vec3d(4,64,-7);b.victimFrom=b.at(b.from,3,0,0);
        b.hold=b.at(b.from,CrazyDiamondRules.beatHold(3),0,0);
        b.pin=b.at(b.hold,CrazyDiamondRules.BEAT_SLAM,0,0);b.wall=b.at(b.pin,CrazyDiamondRules.BEAT_WALL,0,0);b.damage=60;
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
        for(float end:new float[]{.95f,1.6f,1.9f,2.06f,2.1f,2.35f,2.45f,3.9f,5.75f,6.75f,6.95f,7.05f,7.2f,7.6f,7.95f,8.4f,8.7f,9.2f}){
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

    /**
     * (2.181.0: no grip on them any more, the clip's own) Its great blow throws them back from where they stood dazed
     * against the rock: held through its hit-stop where they stood, then thrown back, fast and slowing, pinned at SLAMMED.
     */
    @Test void itsGreatBlowThrowsThemBackAgainstTheRock(){
        for(long start:new long[]{1000,1333}){
            var b=scene(start==1000?20:-75,start);
            assertEquals(0,DiamondBeatdown.base(b,FIRST).distanceTo(b.hold),1e-9,"where they stood as it lands");
            assertEquals(0,DiamondBeatdown.base(b,DiamondBeatdown.SLAM_FROM).distanceTo(b.hold),1e-9,"held through its hit-stop");
            assertEquals(0,DiamondBeatdown.base(b,DiamondBeatdown.SLAMMED).distanceTo(b.pin),1e-9,"pinned against it");
            double before=Double.MAX_VALUE,left=b.hold.distanceTo(b.pin);
            for(float t=DiamondBeatdown.SLAM_FROM+FRAME;t<=DiamondBeatdown.SLAMMED+1e-4f;t+=FRAME){
                double step=DiamondBeatdown.base(b,t).distanceTo(DiamondBeatdown.base(b,t-FRAME));
                double to=DiamondBeatdown.base(b,t).distanceTo(b.pin);
                assertTrue(to<=left+1e-9,"back away from the rock at "+t);left=to;
                assertTrue(step<=before+1e-6,"thrown faster after it leaves the fist at "+t);before=step;
            }
            // their back on its face: the face just behind where they are pinned (a body's half thickness)
            assertEquals(.36,DiamondBeatdown.FACE_AT,.06);
            assertEquals(b.pin.y,b.wall.y,1e-9);
        }
    }
    @Test void itsGreatBlowLandsInThemFastestAsTheSoundBreaks(){
        for(var skin:DiamondSkin.values()){
            var b=scene(60,1000);b.skin=skin;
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
            // held a moment as it lands, then thrown back against the rock and pinned there through the rush
            assertTrue(DiamondBeatdown.victim(b,FIRST+.01f,false).feet().distanceTo(DiamondBeatdown.victim(b,FIRST+DiamondBeatdown.FIRST_STOP-.01f,false).feet())<.05,"held as it lands");
            for(float t=DiamondBeatdown.SLAMMED;t<DRAW;t+=.05f)assertEquals(0,DiamondBeatdown.base(b,t).distanceTo(b.pin),1e-9,"pinned at "+t);
        }
    }
    @Test void itsRushsFistsLandInTheOneStruck(){
        for(var skin:DiamondSkin.values()){
            for(long start:new long[]{1000,1290,40021}){
                var b=scene((start%9)*40,start);b.skin=skin;
                float[] w=new float[NAMES.size()];int n=0;
                for(int k=0;k<DiamondBeatdown.FISTS;k++){
                    float t=DiamondBeatdown.fistAt(b,k);if(t>DRAW-.05f)break;
                    // (its first ones come in while it presses in after them: from where it is in the rush's reach)
                    if(t<DiamondBeatdown.SETTLED)continue;
                    int stance=DiamondBeatdown.fistStance(b,k);
                    java.util.Arrays.fill(w,0);DiamondBeatdown.stances(b,t,w);
                    assertTrue(w[stance]>.9f,"fist "+k+" in its stance as it lands: "+w[stance]);
                    boolean left=stance==RUSH_L||stance==RUSH_L_HI||stance==RUSH_L_LO;
                    float[] fist=DiamondRush.grown(skin,stance,left?0:1,DiamondBeatdown.armSize(b,t)*(1+DiamondRush.STRETCH));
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
    }
    @Test void itsLastBlowLandsInThemFastestAndBurstsThemWithTheRock(){
        for(var skin:DiamondSkin.values()){
            for(long start:new long[]{1000,2222}){
                var b=scene(start==1000?-120:15,start);b.skin=skin;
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
                // driven into the rock as it gives (over its snap), held on its fist through its hit-stop; then thrown back
                // with its pieces as it bursts, back along the blow and up
                Vec3d held=DiamondBeatdown.victim(b,FINAL+.06f,false).feet(),go=DiamondBeatdown.victim(b,BREAK-.005f,false).feet();
                assertTrue(held.distanceTo(go)<.01,"held on its fist");
                Vec3d off=DiamondBeatdown.victim(b,BREAK+.3f,false).feet();
                assertTrue(off.subtract(go).dotProduct(b.f)>.5,"thrown back along the blow: "+off.subtract(go).dotProduct(b.f));
                assertTrue(off.y>go.y+.2,"up with the pieces");
            }
        }
    }

    // ───────────────────────────── the one struck ─────────────────────────────

    @Test void theyArePinnedThrownCaughtAndClosedInTheRockWithoutAJump(){
        for(long start:new long[]{1000,1011,1503,77777}){
            var b=scene(start%360,start);
            Body last=null;
            for(float t=LANDS-.04f;t<END;t+=FRAME){
                clock(t);Body v=DiamondBeatdown.victim(b,t);
                if(last!=null){
                    double moved=v.feet().distanceTo(last.feet());
                    assertTrue(moved<.25,"their feet jump "+moved+" at "+t);
                    float dl=Math.abs(MathHelper.wrapDegrees(v.lean()-last.lean()));
                    // (a blow snaps them back over a frame or two)
                    assertTrue(dl<30&&Math.abs(v.roll()-last.roll())<25&&Math.abs(v.spin()-last.spin())<25,"they jerk too far in a frame at "+t+": "+dl);
                }
                // never through the ground till the rock has them (it is flat here)
                if(t<CLOSED-.1f)assertTrue(v.feet().y>b.pin.y-DiamondBeatdown.SAG-.02,"through the ground at "+t+": "+(v.feet().y-b.pin.y));
                last=v;
            }
            assertEquals(0,b.victimFrom.distanceTo(DiamondBeatdown.victim(b,LANDS).feet()),1e-6,"where they stood as it lands");
            // pinned against the rock through the rush: their feet where they are pinned, within its fists' jolts
            for(float t=DiamondBeatdown.SLAMMED+.05f;t<DRAW;t+=.05f){
                Body v=DiamondBeatdown.victim(b,t);
                assertTrue(Math.hypot(v.feet().x-b.pin.x,v.feet().z-b.pin.z)<.2,"pinned at "+t);
            }
            // thrown with the pieces and caught in the light: stopped in the air (trembling a little) as they are drawn back
            assertEquals(DiamondBeatdown.thrown(PULLED),DiamondBeatdown.thrown(PULLED-.06f),.002,"stopped by the light");
            Body caught=DiamondBeatdown.victim(b,PULLED-.06f,false),hang=DiamondBeatdown.victim(b,PULLED,false);
            assertTrue(caught.feet().distanceTo(hang.feet())<.07,"hanging in the light");
            assertTrue(hang.feet().subtract(b.pin).dotProduct(b.f)>.6&&hang.feet().y>b.pin.y+.15,"thrown back and up");
            // home in the rock as it closes: sunk where they were pinned, upright; held there to the end, as the rock's own
            // word has them after it
            for(float t=CLOSED;t<END;t+=.1f){
                Body home=DiamondBeatdown.victim(b,t,false);
                assertEquals(0,home.feet().distanceTo(b.pin.add(0,-DiamondBeatdown.SUNK,0)),1e-6,"in the rock at "+t);
            }
            Body done=DiamondBeatdown.victim(b,END-.001f,false),word=DiamondBeatdown.inRock(b.pin,END-CLOSED,Float.NaN);
            assertEquals(0,done.feet().distanceTo(word.feet()),1e-6);assertEquals(word.lean(),done.lean(),.5);
        }
    }
    @Test void outOfTheRockAsItCrumblesWithoutAJump(){
        Vec3d pin=new Vec3d(3,64,9);float freed=4;
        Body last=DiamondBeatdown.inRock(pin,0,Float.NaN);
        assertEquals(1,last.hold(),1e-6);
        for(float since=FRAME;since<freed+1;since+=FRAME){
            Body b=DiamondBeatdown.inRock(pin,since,freed);
            assertTrue(b.feet().distanceTo(last.feet())<.05&&Math.abs(b.hold()-last.hold())<.1,"jumps at "+since);
            if(since<freed)assertEquals(1,b.hold(),1e-6,"held till it crumbles");
            last=b;
        }
        assertEquals(0,last.hold(),1e-6,"let go");assertEquals(pin.y,last.feet().y,1e-6,"up out of it");
    }
    /** Whether {@code q} is inside piece {@code p} as it is drawn (a cube {@code size} across, turned by yaw, pitch, roll about its middle: FxSolids.chunk). */
    static boolean inside(DiamondBeatdownFx.Piece p,Vec3d q){
        var r=new org.joml.Quaternionf().rotateY((float)Math.toRadians(p.yaw())).rotateX((float)Math.toRadians(p.pitch())).rotateZ((float)Math.toRadians(p.roll())).conjugate();
        var v=r.transform(new org.joml.Vector3f((float)(q.x-p.at().x),(float)(q.y-p.at().y),(float)(q.z-p.at().z)));
        double h=p.size()*.5;
        return Math.abs(v.x)<=h&&Math.abs(v.y)<=h&&Math.abs(v.z)<=h;
    }
    /**
     * Angelo's rock (the user's "마지막에 안잴로 바위 만들기"): their face looks out of its front (nothing of it before their
     * face toward its user), their body is in it to the chest, and behind their head it rises higher than their eyes.
     */
    @Test void angelosRockHasTheirFaceLookingOutOfIt(){
        for(float yaw:new float[]{0,70,-133,180}){
            var b=scene(yaw,1000);
            for(long fused:new long[]{1173,1307,4242}){
                int seed=DiamondBeatdown.rockSeed(b.victim,fused);
                var pieces=new java.util.ArrayList<DiamondBeatdownFx.Piece>();
                for(int k=0;k<DiamondBeatdownFx.ROCK_PIECES;k++)pieces.add(DiamondBeatdownFx.rockPiece(b.pin,b.f,b.r,seed,k,1,Float.NaN));
                Vec3d feet=DiamondBeatdown.homeAt(b.pin);
                Vec3d eyes=feet.add(0,DiamondBeatdown.EYES-.05,0);
                // their face, and the way out from it toward its user: clear of every piece
                for(double out=.28;out<=1.6;out+=.04)for(double side=-.14;side<=.14;side+=.07)for(double up=-.12;up<=.12;up+=.06){
                    Vec3d q=eyes.subtract(b.f.multiply(out)).add(b.r.multiply(side)).add(0,up,0);
                    for(int k=0;k<pieces.size();k++)assertFalse(inside(pieces.get(k),q),"piece "+k+" before their face ("+out+" out, "+side+" across, "+up+" up; yaw "+yaw+", seed "+seed+")");
                }
                // in it to the chest: its front at their belly and at their knees is rock
                for(double h:new double[]{.35,.8}){
                    Vec3d q=feet.subtract(b.f.multiply(.45)).add(0,h,0);
                    assertTrue(pieces.stream().anyMatch(p->inside(p,q)),"no rock before them at "+h+" (yaw "+yaw+")");
                }
                // rising behind their head
                double top=pieces.stream().filter(p->p.at().subtract(b.pin).dotProduct(b.f)>.15).mapToDouble(p->p.at().y+p.size()*.5-feet.y).max().orElse(0);
                assertTrue(top>DiamondBeatdown.EYES-.1,"its back no higher than "+top);
            }
        }
    }
    @Test void killedByItClosingTheyAreHeldTillItFallsApart(){
        var b=scene(70,1000);b.killed=true;
        // learned of as it closes: it holds together KILLED_HOLD on, then falls apart
        assertEquals(CLOSED+DiamondBeatdown.KILLED_HOLD,b.crumbles(),1e-6);
        // learned of later (the server's word as it ends): never before then
        var late=scene(70,1000);late.killedAt=9.4f;late.killed=true;
        assertEquals(9.4f+DiamondBeatdown.KILLED_HOLD,late.crumbles(),1e-6);
        // the rock round them falls apart from then, piece by piece, without a jump
        int seed=DiamondBeatdown.rockSeed(b.victim,b.fusedTick());
        for(int k=0;k<DiamondBeatdownFx.ROCK_PIECES;k++){
            DiamondBeatdownFx.Piece last=null;float freed=b.crumbles()-CLOSED;
            for(float since=0;since<freed+DiamondBeatdownFx.CRUMBLE+.1f;since+=FRAME){
                var p=DiamondBeatdownFx.rockPiece(b.pin,b.f,b.r,seed,k,since,freed);
                if(p==null){assertTrue(since>=freed+DiamondBeatdownFx.CRUMBLE-.02f,"piece "+k+" gone early at "+since);last=null;break;}
                if(last!=null)assertTrue(p.at().distanceTo(last.at())<.2,"piece "+k+" jumps at "+since);
                last=p;
            }
            assertNull(last,"piece "+k+" gone once it has fallen apart");
        }
    }

    // ───────────────────────────── the rock ─────────────────────────────

    static final float[] CUT_AT={Float.NaN,1.0f,1.5f,2.05f,4f,7.05f,7.2f,7.6f,8.0f,8.4f};
    /** Every piece of the rock frame by frame from before it comes up to past the end: none jumps, any way it goes. */
    @Test void itsPiecesComeUpBurstAreCaughtAndGoHomeWithoutAJump(){
        for(long start:new long[]{1000,4321}){
            for(float cut:CUT_AT){
                var b=scene(start==1000?0:-133,start);
                if(!Float.isNaN(cut)){b.cut=true;b.ended=cut;}
                int seed=DiamondBeatdown.rockSeed(b.victim,b.fusedTick());
                for(int k=0;k<DiamondBeatdownFx.ROCK_PIECES;k++){
                    DiamondBeatdownFx.Piece last=null;float lastT=0;
                    for(float t=DiamondBeatdown.WALL_FROM-.05f;t<END+1.5f;t+=FRAME){
                        DiamondBeatdownFx.Piece p;
                        // (as drawn: home in the rock from its own place, from then on)
                        if(Float.isNaN(cut)||cut>=CLOSED)p=t>=DiamondBeatdownFx.home(seed,k)?DiamondBeatdownFx.rockPiece(b.pin,b.f,b.r,seed,k,t-CLOSED,Float.NaN):DiamondBeatdownFx.piece(b,seed,k,t,cut);
                        else p=DiamondBeatdownFx.piece(b,seed,k,t,cut);
                        if(p!=null&&last!=null){
                            // (fastest as they come up out of the ground, about fifteen blocks a second, and as they are drawn home)
                            double moved=p.at().distanceTo(last.at());
                            boolean rising=t<DiamondBeatdownFx.risenAt(seed,k)+.01f;
                            assertTrue(moved<(rising?.45:.3),"piece "+k+" jumps "+moved+" at "+t+" (cut "+cut+")");
                            assertTrue(Math.abs(p.size()-last.size())<.1,"piece "+k+" grows in a frame at "+t);
                            float turn=Math.abs(MathHelper.wrapDegrees(p.yaw()-last.yaw()))+Math.abs(MathHelper.wrapDegrees(p.pitch()-last.pitch()));
                            assertTrue(turn<40,"piece "+k+" turns "+turn+" in a frame at "+t+" (cut "+cut+")");
                        }
                        // never under the ground but as it comes up out of it, or as it crumbles away
                        last=p;lastT=t;
                    }
                }
            }
        }
    }
    @Test void itsWallStandsBehindThemFlatWhereTheirBackIs(){
        var b=scene(20,1000);
        int seed=DiamondBeatdown.rockSeed(b.victim,b.fusedTick());
        double tallest=0;
        for(int k=0;k<DiamondBeatdownFx.ROCK_PIECES;k++){
            var p=DiamondBeatdownFx.wallPiece(b,seed,k,DiamondBeatdown.WALLED+.3f);assertNotNull(p,"piece "+k+" up by then");
            double behind=p.at().subtract(b.pin).dotProduct(b.f);
            // behind where their back is: its face's pieces' fronts on the face, the rest further back
            assertTrue(behind-p.size()*.5>DiamondBeatdown.FACE_AT-.06,"piece "+k+" in front of the face: "+(behind-p.size()*.5));
            if(DiamondBeatdownFx.inFace(k))assertEquals(DiamondBeatdown.FACE_AT,behind-p.size()*.5,.06,"piece "+k+" on the face");
            tallest=Math.max(tallest,p.at().y+p.size()*.5-b.wall.y);
            // nothing up before it begins to come up
            assertNull(DiamondBeatdownFx.wallPiece(b,seed,k,DiamondBeatdownFx.risesAt(seed,k)-.01f));
            assertTrue(DiamondBeatdownFx.risenAt(seed,k)<DiamondBeatdown.WALLED,"piece "+k+" in place by the time it is whole");
        }
        assertTrue(tallest>2.05&&tallest<3.4,"a rock a little taller than they are: "+tallest);
        // as wide as they are and more
        assertTrue(DiamondBeatdownFx.faceHalf(1)>.9);
    }
    @Test void itsCracksRunInItsFaceAndGrowWithTheBlows(){
        var b=scene(-40,1000);
        // (2.181.0) its great blow first, then the slam as they are thrown back against it
        assertEquals(0,DiamondBeatdownFx.damage(b,FIRST-.05f),1e-6,"none before the great blow");
        float d=0;
        for(float t=FIRST-.05f;t<DiamondBeatdown.BREAK;t+=FRAME){
            float e=DiamondBeatdownFx.damage(b,t);assertTrue(e>=d-1e-6,"its cracks never close: at "+t);d=e;
        }
        assertEquals(1,d,.02,"all of them by its last blow");
        for(int k=0;k<DiamondBeatdownFx.CRACKS;k++)for(boolean branch:new boolean[]{false,true})
            for(double[] q:DiamondBeatdownFx.crack(b,k,branch)){
                assertTrue(q[1]>=-.01&&Math.abs(q[0])<=DiamondBeatdownFx.faceHalf(Math.max(0,q[1]))+.12,"crack "+k+" off its face: "+q[0]+","+q[1]);
            }
    }

    @Test void itsUserAndTheOneStrucksLimbsMoveWithoutAJump(){
        var bad=new java.util.ArrayList<String>();
        for(long start:new long[]{1000,1299}){
            var b=scene(0,start);
            MotionPose user=null,struck=null;
            for(float t=LANDS;t<END;t+=FRAME){
                clock(t);var u=DiamondBeatdown.user(t);var s=DiamondBeatdown.struck(b,t);
                if(user!=null){limbs(user,u,30,"its user",t,bad);limbs(struck,s,40,"the one struck",t,bad);}
                user=u;struck=s;
            }
            // held in the rock, and let out of it as it crumbles
            MotionPose last=null;
            for(float since=0;since<5;since+=FRAME){
                var p=DiamondBeatdown.encasedPose(since,4);
                if(last!=null)limbs(last,p,30,"the one in the rock",since,bad);
                last=p;
            }
        }
        assertTrue(bad.isEmpty(),String.join("\n",bad.subList(0,Math.min(12,bad.size()))));
    }
    /** How far apart two of a body's joints' turns are (degrees: the turn between them, as the model part turns, z then y then x). */
    static double apart(float[] a,float[] b){
        var p=new org.joml.Quaternionf().rotationZYX((float)Math.toRadians(a[2]),(float)Math.toRadians(a[1]),(float)Math.toRadians(a[0]));
        var q=new org.joml.Quaternionf().rotationZYX((float)Math.toRadians(b[2]),(float)Math.toRadians(b[1]),(float)Math.toRadians(b[0]));
        return Math.toDegrees(2*Math.acos(Math.min(1,Math.abs(p.dot(q)))));
    }
    private static void limbs(MotionPose a,MotionPose b,float most,String who,float t,java.util.List<String> bad){
        for(int i=0;i<a.joint.length;i++){
            double d=apart(a.joint[i],b.joint[i]);
            if(d>=most)bad.add(who+"'s joint "+i+" turns "+d+" in a frame at "+t);
        }
        for(int i=0;i<2;i++){
            if(Math.abs(b.elbow[i]-a.elbow[i])>=most)bad.add(who+"'s elbow "+i+" at "+t+": "+(b.elbow[i]-a.elbow[i]));
            if(Math.abs(b.knee[i]-a.knee[i])>=most)bad.add(who+"'s knee "+i+" at "+t+": "+(b.knee[i]-a.knee[i]));
        }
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
    /**
     * (2.181.0) Its shots are the clip's: over its shoulder at the rock mended (kept from 2.180.0), clear of every body,
     * framing them and it; their own eyes up at it (its glare, its lunge: in their head, they not drawn), it in the
     * frame; four close shots of their face, clear of their head; its own eyes at them; their hand out of the rock.
     * Steady within each.
     */
    @Test void itsShotsAreTheClipsFrameTheirSubjectsAndAreSteadyWithin(){
        float[] cuts=DiamondBeatdown.CUTS;
        assertEquals(LANDS,cuts[0],1e-6);assertEquals(END,cuts[cuts.length-1],1e-6);
        assertEquals(10,cuts.length);
        for(int i=1;i<cuts.length;i++)assertTrue(cuts[i]>cuts[i-1]+.3f,"shot "+i+" lasts "+(cuts[i]-cuts[i-1]));
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(start==1000?0:start==1290?137:-70,start);
            DiamondBeatdown.Shot last=null;int lastCut=-1;
            for(float t=LANDS;t<END;t+=FRAME){
                clock(t);var s=DiamondBeatdown.at(b,t);
                int cut=0;while(cut+1<cuts.length&&t>=cuts[cut+1])cut++;
                String at=" at "+t+" (shot "+(cut+1)+")";
                boolean pov=DiamondBeatdown.pov(b,t);
                assertEquals(cut==7,pov,"its own eyes"+at);
                if(pov)assertTrue(s.fov()>=60&&s.fov()<=DiamondBeatdown.POV_FOV,"its own eyes' lens "+s.fov()+at);
                else assertTrue(s.fov()>=18&&s.fov()<=60,"its lens "+s.fov()+at);
                Body v=DiamondBeatdown.victim(b,t,false);
                double inThem=off(s.eye(),DiamondBeatdown.point(b,v,0,.1),DiamondBeatdown.point(b,v,0,1.85));
                Vec3d sf=DiamondBeatdown.standFeet(b,t);float[] top=DiamondBeatdownFx.leaned(new float[]{0,0,1.95f},DiamondBeatdown.lean(b,t));
                double inIt=off(s.eye(),sf.add(0,.4,0),StandPunchFx.on(top,new StandPresence.Body(sf,b.yaw,1,null)));
                Vec3d head=DiamondBeatdown.head(b,v);
                assertTrue(off(s.eye(),b.from.add(0,.1,0),b.from.add(0,1.8,0))>1.6,"in its user"+at);
                assertEquals(cut==1||cut==2,DiamondBeatdown.inside(t),"their own eyes"+at);
                switch(cut){
                    case 0->{
                        assertTrue(inThem>1.6,"only "+inThem+" from the one struck"+at);
                        assertTrue(inIt>1.55,"only "+inIt+" from its stand"+at);
                        assertTrue(framed(s,DiamondBeatdown.middle(b,v)),"them out of it"+at);
                        assertTrue(framed(s,DiamondBeatdown.standChest(b,t)),"its stand out of it"+at);
                    }
                    case 1,2->{
                        // in their head (they are not drawn): it before them, up at it
                        assertTrue(s.eye().distanceTo(head)<(cut==1?.6:.9),"their eyes "+s.eye().distanceTo(head)+" off their head"+at);
                        assertTrue(inIt>.9,"only "+inIt+" from its stand"+at);
                        assertTrue(framed(s,DiamondBeatdown.standChest(b,t).add(0,.3,0)),"its stand out of it"+at);
                    }
                    case 3,4,5,6->{
                        assertTrue(s.eye().distanceTo(head)>.45,"in their face"+at);
                        assertTrue(framed(s,head),"their face out of it"+at);
                    }
                    case 7->{
                        // held on where they were as its last blow throws them (the burst over it)
                        Body w=DiamondBeatdown.victim(b,Math.min(t,FINAL-.01f),false);
                        Vec3d d=s.look().subtract(s.eye()).normalize(),c=DiamondBeatdown.chest(b,w).subtract(s.eye()).normalize();
                        assertTrue(Math.toDegrees(Math.acos(MathHelper.clamp(d.dotProduct(c),-1,1)))<8,"its own eyes off them"+at);
                    }
                    default->{
                        Vec3d hand=DiamondBeatdown.hand(b);
                        assertTrue(framed(s,hand)&&s.eye().distanceTo(hand)>.4,"their hand"+at);
                    }
                }
                // steady within each shot: moving slowly (from its own eyes, as it leans)
                if(last!=null&&cut==lastCut){
                    boolean follows=cut==7;
                    assertTrue(s.eye().distanceTo(last.eye())<.12,"its eye jumps "+s.eye().distanceTo(last.eye())+at);
                    assertTrue(s.look().distanceTo(last.look())<(follows?.36:.2),"what it looks at jumps "+s.look().distanceTo(last.look())+at);
                    assertTrue(Math.abs(s.fov()-last.fov())<.7,"its lens"+at+": "+(s.fov()-last.fov()));
                }
                last=s;lastCut=cut;
            }
        }
        // its jolts: the blows, the rush's fists (a heavy one held a moment), the last blow the hardest; never far; turned
        // only by the last blow and the rock closing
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
    /**
     * (2.180.0) The light splashed off the rock behind them never crosses its cutscene's screen: a ray coming past the
     * lens of its camera beside the rock was drawn as a beam from their chest to the edge of the screen. None of its
     * bursts' rays is shown where it passes near the camera or spans much of the view; most of each splash still is.
     */
    @Test void theLightSplashedOffTheRockNeverCrossesTheScreen(){
        int faded=0,all=0;
        for(long start:new long[]{1000,1290,30307,5555}){
            var b=scene(start==1000?0:start==1290?137:start==5555?211:-70,start);
            // the great blow and the last
            float[][] bursts={{FIRST,DiamondBeatdownFx.FIRST_BURST,DiamondBeatdown.FIRST_STOP,b.seed+401+5,14,1.5f},
                {FINAL,DiamondBeatdownFx.FINAL_BURST,DiamondBeatdown.FINAL_STOP,b.seed+601+5,10,1.2f}};
            for(float[] u:bursts){
                float at=u[0],life0=u[1],stop=u[2];int seed=(int)u[3],rays=(int)u[4];double far=u[5];
                Vec3d p=DiamondBeatdownFx.landsOn(b,at==FINAL?FINAL-.01f:at);
                for(float t=at;t<at+life0+stop;t+=FRAME){
                    clock(t);Vec3d cam=DiamondBeatdown.at(b,t).eye();
                    // (2.181.0) both are seen close from the cutscene's camera (their eyes, its own eyes): most are seen
                    // from beside them
                    Vec3d aside=p.add(b.r.multiply(6)).add(0,.4,0);
                    float age=DiamondBeatdown.held(t,at,stop)-at,life=Math.max(0,age)/life0;if(life>=1)break;
                    int shown=0;
                    for(int k=0;k<rays;k++){
                        var r=DiamondBeatdownFx.burstRay(b,p,b.f,(.5+.9*DiamondBeatdownFx.hash(seed+k*11))*far*Ease.out(life,0,.6f),seed,k,true);
                        float a=DiamondBeatdownFx.ray(cam,r[0],r[1]);all++;
                        if(a>.01f){
                            assertTrue(DiamondBeatdownFx.passes(cam,r[0],r[1])>DiamondBeatdownFx.RAY_GONE,"a ray shown "+a+" at the lens at "+t);
                            assertTrue(DiamondBeatdownFx.span(cam,r[0],r[1])<DiamondBeatdownFx.RAY_WIDE,"a ray shown "+a+" over "+DiamondBeatdownFx.span(cam,r[0],r[1])+" degrees at "+t);
                        }
                        float beside=DiamondBeatdownFx.ray(aside,r[0],r[1]);
                        if(beside<=.5f)faded++;else shown++;
                    }
                    // the splash at its fullest still there
                    if(life>.25f&&life<.5f)assertTrue(shown>=rays/2,"only "+shown+" of "+rays+" rays shown at "+t+" (yaw "+b.yaw+")");
                }
            }
            // the rush's heavy fists beside the rock (from its own eyes they are the flurry's: below)
            for(int k=0;k<DiamondBeatdown.FISTS;k++){
                if(!DiamondRushHits.heavy(k,b.seed))continue;
                float at=DiamondBeatdown.fistAt(b,k);int seed=b.seed+k*131;if(at>=DiamondBeatdown.POV_FROM)break;
                for(float t=at;t<at+DiamondBeatdownFx.BLOW;t+=FRAME){
                    clock(t);Vec3d cam=DiamondBeatdown.at(b,t).eye();
                    Body v=DiamondBeatdown.victim(b,Math.min(t,FINAL-.01f));
                    Vec3d hit=DiamondBeatdownFx.hitOn(b,v,k);float life=(t-at)/DiamondBeatdownFx.BLOW;
                    Vec3d aside=hit.add(b.r.multiply(6)).add(0,.4,0);
                    for(int i=0;i<12;i++){
                        var r=DiamondBeatdownFx.blowRay(b,hit,b.f,(.4+.8*DiamondBeatdownFx.hash(seed+i*11))*1.5*Ease.out(life,0,.6f),seed,i);
                        float a=DiamondBeatdownFx.ray(cam,r[0],r[1]);all++;if(DiamondBeatdownFx.ray(aside,r[0],r[1])<=.5f)faded++;
                        if(a>.01f)assertTrue(DiamondBeatdownFx.passes(cam,r[0],r[1])>DiamondBeatdownFx.RAY_GONE&&DiamondBeatdownFx.span(cam,r[0],r[1])<DiamondBeatdownFx.RAY_WIDE,"a rush ray across the screen at "+t);
                    }
                }
            }
            // (2.181.0) the flurry's heavy fists, from its own eyes
            for(int p=0;p<DiamondFlurry.COUNT;p++){
                if(!DiamondFlurry.heavy(b,p))continue;
                float at=DiamondFlurry.lands(b,p);int seed=b.seed+p*131+7;
                for(float t=at;t<at+DiamondBeatdownFx.BLOW&&t<DiamondBeatdown.POV_TO;t+=FRAME){
                    clock(t);Vec3d cam=DiamondBeatdown.at(b,t).eye();
                    Body v=DiamondBeatdown.victim(b,Math.min(t,FINAL-.01f));
                    Vec3d hit=DiamondFlurry.hit(b,v,p);float life=(t-at)/DiamondBeatdownFx.BLOW;
                    Vec3d aside=hit.add(b.r.multiply(6)).add(0,.4,0);
                    for(int i=0;i<8;i++){
                        var r=DiamondBeatdownFx.blowRay(b,hit,b.f,(.4+.8*DiamondBeatdownFx.hash(seed+i*11))*1.5*Ease.out(life,0,.6f),seed,i);
                        float a=DiamondBeatdownFx.ray(cam,r[0],r[1]);all++;if(DiamondBeatdownFx.ray(aside,r[0],r[1])<=.5f)faded++;
                        if(a>.01f)assertTrue(DiamondBeatdownFx.passes(cam,r[0],r[1])>DiamondBeatdownFx.RAY_GONE&&DiamondBeatdownFx.span(cam,r[0],r[1])<DiamondBeatdownFx.RAY_WIDE,"a flurry ray across the screen at "+t);
                    }
                }
            }
        }
        // (2.181.0) the fade takes some (those coming at a lens beside them), not most: the cutscene's camera is in their
        // eyes, its own eyes, close on their face (no rays there: DiamondBeatdownFx.faceBlow), so it fades most
        assertTrue(faded<all*.35,faded+" of "+all+" rays faded beside them");
    }
    /** How near the segment {@code a}–{@code b} comes to {@code p}. */
    static double passes(Vec3d p,Vec3d a,Vec3d b){return off(p,a,b);}
    /**
     * (2.180.0) Them among the hanging pieces (from their side the pieces hid them): their head or their chest clear of
     * every piece and of its stand.
     */
    @Test void themAmongTheHangingPiecesAreSeen(){
        float[] cuts=DiamondBeatdown.CUTS;
        for(long start:new long[]{1000,1290,30307}){
            var b=scene(start==1000?0:start==1290?137:-70,start);
            int seed=DiamondBeatdown.rockSeed(b.victim,b.fusedTick());int hidden=0,frames=0;
            for(float t=cuts[5];t<cuts[6];t+=FRAME){
                clock(t);var s=DiamondBeatdown.at(b,t);Body v=DiamondBeatdown.victim(b,t,false);
                boolean seen=false;Vec3d sf=DiamondBeatdown.standFeet(b,t);
                for(Vec3d q:new Vec3d[]{DiamondBeatdown.head(b,v),DiamondBeatdown.chest(b,v)}){
                    // (the face of their body toward the camera; a piece behind them hides nothing)
                    Vec3d front=q.add(s.eye().subtract(q).normalize().multiply(.3));boolean clear=true;
                    for(int k=0;k<DiamondBeatdownFx.ROCK_PIECES;k++){
                        var p=DiamondBeatdownFx.piece(b,seed,k,t,Float.NaN);
                        if(p!=null&&passes(p.at(),s.eye(),front)<p.size()*.5)clear=false;
                    }
                    // nor its stand between
                    for(double h=.4;h<=1.8;h+=.2)if(passes(sf.add(0,h,0),s.eye(),front)<.42)clear=false;
                    seen|=clear;
                }
                frames++;if(!seen)hidden++;
            }
            assertEquals(0,hidden,"them hidden among the pieces in "+hidden+" of "+frames+" frames (yaw "+b.yaw+")");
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
