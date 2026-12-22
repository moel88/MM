package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.CrazyDiamondBreak;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.regex.Pattern;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's H, break and restore, as it is drawn (2.182.0; 2.183.0 the Full-Grown Fallingstar Beast's Reverse
 * Gravity: "원작처럼 약 3초 붙잡음", "맞는 범위도 넓힘 (약 10블록)", "분홍·노랑 그대로"): its times the server's; the stand
 * smooth at 60 fps however it goes (all the way, stopped short before its fists land at any moment, the stand gone at any
 * moment while everything hangs), raising both fists, hammering them down onto the ground where it breaks (fastest as they
 * land), rearing up with its arms flung up and out as everything is lifted and heaving while it holds them, bringing both
 * fists together over its head again and driving them down as it mends the ground; the ground's boulders and chips torn
 * out of it as the crest reaches them, risen and hanging, caught where they hang by the restoring light, flown home faster
 * and faster and gone into the ground as whom it lifted strike it, never under the ground and never jumping (or, the stand
 * gone, falling where they were, and never torn out if it was gone before the crest reached them); the ground broken as the
 * crest passes, held up as everything hangs, whole again as it is mended; no crack toward its user; whom it lifted drawn up
 * and hung as the server has them, tipped back and swaying as they hang, snapped straight as the mending yanks them down
 * and crumpled as they strike the ground, smooth whenever the server's words come; its sounds on whole ticks, on what they
 * are the sound of.
 */
class DiamondBreakTest {
    static final float FRAME=1/60f;
    /** A smash begun at the clock's 0 and heard at once, its user at the ground (y 64) of the origin facing south (yaw 0). */
    static DiamondBreak.Smash smash(float yaw,int seed){
        double[] c=CrazyDiamondRules.breakCenter(0,64,0,yaw);
        return new DiamondBreak.Smash(0,0,0,yaw,new Vec3d(c[0],c[1],c[2]),seed);
    }
    static DiamondBreak.Smash smash(){return smash(0,7);}
    /** One whose blow's word came as its fists landed (its boulders are torn out from the word). */
    static DiamondBreak.Smash heard(float yaw,int seed){var s=smash(yaw,seed);s.brokeWord=true;s.thrownAt(DiamondBreak.BREAK);return s;}
    static DiamondBreak.Smash heard(){return heard(0,7);}
    /** The stand gone at {@code at} seconds (the server's LOST: stopped and lost together, never before its fists land). */
    static DiamondBreak.Smash lostAt(float at){var s=heard();s.lost=s.stopped=Math.max(DiamondBreak.BREAK,at);return s;}
    static DiamondBreakFx.Shown shown(DiamondBreak.Smash s,float t){return new DiamondBreakFx.Shown(null,s,t,null,64);}

    @Test void itsTimesAreTheServers(){
        assertEquals(CrazyDiamondRules.BREAK_AT,Math.round(DiamondBreak.BREAK*20));
        assertEquals(CrazyDiamondRules.RESTORE_AT,Math.round(DiamondBreak.RESTORE*20));
        assertEquals(CrazyDiamondRules.SLAM_AT,Math.round(DiamondBreak.SLAM*20));
        assertEquals(CrazyDiamondRules.BREAK_LENGTH,Math.round(DiamondBreak.LENGTH*20));
        // the stand's moments in their order: fists raised, loaded, landing; reared up holding everything up; the light
        // over them; its fists together over its head, held, driven down; whom it lifted strike the ground; up, back in its
        // guard by its end
        float[] order={0,DiamondBreak.RAISE_FROM,DiamondBreak.RAISED,DiamondBreak.LOADED,DiamondBreak.BREAK,DiamondBreak.REAR_FROM,DiamondBreak.REARED,
            DiamondBreak.CATCH,DiamondBreak.WIND_FROM,DiamondBreak.COCKED,DiamondBreak.COCKED_UNTIL,DiamondBreak.RESTORE,DiamondBreak.SLAM,DiamondBreak.UP_FROM,DiamondBreak.UP,DiamondBreak.LENGTH};
        for(int i=1;i<order.length;i++)assertTrue(order[i-1]<order[i],"step "+i);
        // it is reared up as whom it struck have risen (the server's LIFT_TICKS), and they hang some 2.4 s after
        assertEquals(DiamondBreak.BREAK+CrazyDiamondRules.LIFT_TICKS/20f,DiamondBreak.REARED,1e-6);
        assertTrue(DiamondBreak.RESTORE-DiamondBreak.REARED>2.3f);
        // its pieces come home as the server slams whom it lifted down
        assertEquals(CrazyDiamondRules.SLAM_LAG/20f,DiamondBreak.SLAM-DiamondBreak.RESTORE,1e-6);
        // every piece has risen and hangs well before the light comes over them
        var sh=shown(heard(),0);
        for(int k=0;k<DiamondBreakFx.PIECES;k++){
            var p=DiamondBreakFx.piece(sh,k);if(p==null)continue;
            assertTrue(p.went()+p.rise()<DiamondBreak.CATCH-1,"piece "+k+" up at "+(p.went()+p.rise()));
        }
        // no boulder before the blow's word is here (they are kept off whom it lifts: who those are comes with it)
        var unheard=shown(smash(),0);
        for(int k=0;k<DiamondBreakFx.BOULDERS;k++)assertNull(DiamondBreakFx.piece(unheard,k),"boulder "+k);
    }

    // ───────────────────────────── the stand ─────────────────────────────

    /** Runs a smash frame by frame from the stand at rest beside its user; no bone, arm, height or place jumps; it ends at rest again. */
    private void watch(DiamondBreak.Smash s,String what)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float arm=1,engage=0,height=0,ahead=Float.NaN;boolean shown=false;
        for(float t=0;t<=4.8f;t+=FRAME){
            float delta=DiamondRushTest.clock(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=DiamondBreak.pose(s,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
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
            // how high it is over its float at rest, as far as it has come round (DiamondPresence.where)
            float h=on?shape.raise*shape.engage:0;
            assertTrue(Math.abs(h-height)<.13,"it jumps up or down at "+t+" ("+what+"): "+height+" to "+h);
            height=h;
            if(on&&shape.engage>.05f){
                if(!Float.isNaN(ahead))assertTrue(Math.abs(shape.ahead-ahead)<.08,"it jumps in place at "+t+" ("+what+")");
                ahead=shape.ahead;
            }
            arm=look.armR;engage=shape.engage;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,arm,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
    }
    @Test void everyWayItCanGoItMovesWithoutAJumpAt60fps()throws Exception{
        watch(smash(),"all the way");
        for(float at:new float[]{0,.1f,.3f,.4f,.44f}){var s=smash();s.stopped=at;watch(s,"stopped short at "+at);}
        for(float at:new float[]{.5f,.7f,.9f,1.6f,2.5f,2.7f,2.9f,3.2f,3.3f})watch(lostAt(at),"the stand gone at "+at);
    }
    static float weight(DiamondBreak.Smash s,float t,int stance){float[] w=new float[NAMES.size()];DiamondBreak.stances(s,t,w);return w[stance];}
    @Test void itHammersBothFistsDownRearsUpHoldingThemAllAndBringsBothDownAgain(){
        var s=smash();
        assertEquals(1,weight(s,0,GUARD),1e-4,"from its guard");
        assertEquals(1,weight(s,DiamondBreak.RAISED+.01f,SMASH_WIND),1e-3,"its fists raised");
        assertEquals(1,weight(s,DiamondBreak.LOADED,SMASH_WIND),1e-3,"held there, loaded");
        assertEquals(1,weight(s,DiamondBreak.BREAK,SMASH),1e-3,"down on the ground as it breaks");
        // reared up as they rise, its arms flung up; heaving between its lift and its strain while they hang
        assertEquals(1,weight(s,DiamondBreak.REARED,LIFT),1e-3,"reared up as they have risen");
        assertEquals(1,weight(s,DiamondBreak.REARED+DiamondBreak.STRAIN_PERIOD/2,LIFT_STRAIN),1e-3,"straining");
        assertEquals(1,weight(s,DiamondBreak.REARED+DiamondBreak.STRAIN_PERIOD,LIFT),1e-3,"and easing");
        for(float t=DiamondBreak.REARED;t<DiamondBreak.WIND_FROM;t+=.05f)
            assertEquals(1,weight(s,t,LIFT)+weight(s,t,LIFT_STRAIN),1e-3,"holding them up at "+t);
        assertTrue(weight(s,DiamondBreak.WIND_FROM+.2f,SMASH_WIND)>0,"bringing its fists together as the light comes over them");
        assertEquals(1,weight(s,DiamondBreak.COCKED+.02f,SMASH_WIND),1e-3,"both fists together over its head again");
        assertEquals(1,weight(s,DiamondBreak.RESTORE,SMASH),1e-3,"both driven down as it mends the ground");
        assertEquals(1,weight(s,DiamondBreak.LENGTH,GUARD),1e-3,"back in its guard by its end");
        // up with its fists raised, down on the ground as they land, up off it reared (heaving up as it strains), down again
        assertTrue(DiamondBreak.raise(s,DiamondBreak.LOADED)>DiamondBreak.raise(s,0));
        assertEquals(DiamondBreak.GROUND,DiamondBreak.raise(s,DiamondBreak.BREAK),1e-4);
        assertEquals(DiamondBreak.REAR_UP,DiamondBreak.raise(s,DiamondBreak.REARED),1e-4);
        assertTrue(DiamondBreak.raise(s,DiamondBreak.REARED+DiamondBreak.STRAIN_PERIOD/2)>DiamondBreak.REAR_UP+DiamondBreak.HEAVE*.9f);
        assertEquals(DiamondBreak.LIFTED,DiamondBreak.raise(s,DiamondBreak.COCKED+.02f),1e-4,"its fists raised again as at first");
        assertEquals(DiamondBreak.GROUND,DiamondBreak.raise(s,DiamondBreak.RESTORE),1e-4);
        // stopped short before they land, it goes back to its guard from where it had got to
        var stopped=smash();stopped.stopped=.3f;
        assertEquals(1,weight(stopped,.3f+DiamondBreak.CUT+.01f,GUARD),1e-3);
        assertFalse(stopped.broke());assertFalse(stopped.mends());assertTrue(smash().mends());
        assertTrue(lostAt(.9f).broke());assertFalse(lostAt(.9f).mends());
        // the stand gone while they hang: back to its guard from where it was
        var lost=lostAt(1.6f);
        assertEquals(1,weight(lost,1.6f+DiamondBreak.LOST_BACK+.01f,GUARD),1e-3);
    }
    /** Where fist {@code side} is {@code t} seconds in, from its user's feet (blocks ahead, to the right, up from their ground). */
    static Vec3d fistFromUser(DiamondBreak.Smash s,float t,int side){
        float[] f=DiamondBreak.fist(s,t,side);
        return new Vec3d(DiamondBreak.place(s.skin)+f[0],f[1],StandPresence.UP+DiamondBreak.raise(s,t)+f[2]);
    }
    @Test void itsFistsLandOnTheGroundWhereItBreaksFastestAsTheyLandBothTimes(){
        for(var skin:DiamondSkin.values()){
            var s=smash();s.skin=skin;
            for(float lands:new float[]{DiamondBreak.BREAK,DiamondBreak.RESTORE})for(int side=0;side<2;side++){
                Vec3d f=fistFromUser(s,lands,side);
                assertEquals(CrazyDiamondRules.BREAK_AHEAD,f.x,.35,"fist "+side+" lands "+f.x+" in front of its user at "+lands);
                assertTrue(Math.abs(f.y)<.45,"fist "+side+" lands "+f.y+" to the side at "+lands);
                assertTrue(f.z>-.1&&f.z<.5,"fist "+side+" lands "+f.z+" over its user's ground at "+lands);
            }
            for(int side=0;side<2;side++){
                assertFastestAsItLands(s,side,DiamondBreak.LOADED,DiamondBreak.BREAK,"fist "+side+" hammered down");
                assertFastestAsItLands(s,side,DiamondBreak.COCKED_UNTIL,DiamondBreak.RESTORE,"fist "+side+" driven down again");
            }
            // raised high over its head before (some two blocks up), both times
            for(int side=0;side<2;side++){
                assertTrue(fistFromUser(s,DiamondBreak.LOADED,side).z>2,"fist "+side+" raised");
                assertTrue(fistFromUser(s,DiamondBreak.COCKED+.02f,side).z>2,"fist "+side+" raised again");
            }
            // reared up holding them, its arms flung up and out: both fists high and wide apart
            for(float t:new float[]{DiamondBreak.REARED,DiamondBreak.REARED+.7f,2f}){
                Vec3d l=fistFromUser(s,t,0),r=fistFromUser(s,t,1);
                assertTrue(l.z>2.2&&r.z>2.2,"fists up at "+t+": "+l.z+", "+r.z);
                assertTrue(Math.abs(l.y-r.y)>1,"flung out wide at "+t+": "+Math.abs(l.y-r.y));
            }
        }
    }
    private static void assertFastestAsItLands(DiamondBreak.Smash s,int side,float from,float lands,String what){
        float step=1/240f,fastest=0,at=0;
        for(float t=from;t<lands-1e-6f;t+=step){
            float v=(float)fistFromUser(s,Math.min(lands,t+step),side).distanceTo(fistFromUser(s,t,side))/step;
            if(v>fastest){fastest=v;at=t;}
        }
        assertTrue(at>lands-FRAME,what+": fastest at "+at+", landing at "+lands);
        assertTrue(fastest>3,what+": "+fastest+" blocks a second");
        // and still once it lands
        float after=(float)fistFromUser(s,lands+FRAME,side).distanceTo(fistFromUser(s,lands,side))/FRAME;
        assertTrue(after<fastest*.1,what+": still moving "+after+" once it lands");
    }
    @Test void itsGlowGathersAsItRaisesHoldsAsTheyHangAndGathersAgainYellow(){
        var s=smash();
        assertTrue(DiamondBreak.charge(s,DiamondBreak.LOADED)>.8f,"gathered in its fists as they rise");
        assertEquals(0,DiamondBreak.charge(s,DiamondBreak.BREAK+.02f),1e-3,"gone as they land");
        assertTrue(DiamondBreak.liftCharge(s,DiamondBreak.REARED+.3f)>.75f,"held while they hang");
        assertEquals(0,DiamondBreak.liftCharge(s,DiamondBreak.COCKED+.02f),1e-3,"given way to the restoring light");
        assertTrue(DiamondBreak.mendCharge(s,DiamondBreak.COCKED_UNTIL)>.9f,"the restoring light in both fists");
        assertEquals(0,DiamondBreak.mendCharge(s,DiamondBreak.RESTORE+.01f),1e-3,"gone as they land");
        // (let go into the blow fastest as its fists land)
        float last=0;
        for(float t=0;t<DiamondBreak.LENGTH;t+=FRAME){float g=DiamondBreak.glow(s,t);assertTrue(Math.abs(g-last)<.15f,"its glow jumps at "+t);last=g;}
        // the stand gone, the lifting light dies away
        var lost=lostAt(1.6f);
        assertEquals(0,DiamondBreak.liftCharge(lost,1.6f+.2f),1e-3);
    }

    // ───────────────────────────── the ground and its pieces ─────────────────────────────

    @Test void thePiecesAreTornOutHungCaughtInTheLightAndFlownHomeNeverJumping(){
        for(int seed:new int[]{7,1234,-99})for(float yaw:new float[]{0,90,-137}){
            var s=heard(yaw,seed);var sh=shown(s,0);Vec3d c=sh.c(),feet=sh.feet();int found=0,boulders=0;
            for(int k=0;k<DiamondBreakFx.PIECES;k++){
                var p=DiamondBreakFx.piece(sh,k);if(p==null)continue;found++;
                double r=Math.hypot(p.home().x-c.x,p.home().z-c.z);
                assertTrue(r>=DiamondBreakFx.PIT&&r<=DiamondBreakFx.RADIUS,"piece "+k+" torn from "+r+" off");
                assertTrue(Math.hypot(p.home().x-feet.x,p.home().z-feet.z)>=DiamondBreakFx.SPARE,"piece "+k+" from under its user's feet");
                assertEquals(64+p.size()*.5,p.home().y,1e-9,"resting on the ground");
                assertEquals(Math.max(DiamondBreakFx.reaches(r),p.big()?DiamondBreak.BREAK:0),p.went(),.035,"torn out as the crest reaches it");
                assertTrue(p.went()>=DiamondBreak.BREAK);
                if(p.big()){
                    boulders++;
                    assertTrue(p.high()>=DiamondBreakFx.HIGH0&&p.high()<=DiamondBreakFx.HIGH1,"boulder "+k+" hangs "+p.high()+" up");
                    // never in the box behind its user the camera looks through
                    assertTrue(sh.clearOf(p.home().x+p.drift().x,p.home().z+p.drift().z,DiamondBreakFx.CLEAR_SIDE),"boulder "+k+" before the lens");
                }
                flight(sh,p,"piece "+k+" (seed "+seed+", yaw "+yaw+")",true);
            }
            assertTrue(found>=18,"pieces "+found);assertTrue(boulders>=6,"boulders "+boulders);
        }
    }
    /**
     * Piece {@code p} frame by frame: nothing before it went; its middle never under the ground; rising fast out of it,
     * hanging and drifting slowly, held trembling, flown home (a snap), or falling: never a jump; wrapped in the yellow
     * light from the moment it is torn out (2.186.0);
     * home and gone at the slam when it mends.
     */
    static void flight(DiamondBreakFx.Shown sh,DiamondBreakFx.Piece p,String what,boolean mends){
        Vec3d last=null;float lastRim=0;boolean gone=false;float fell=sh.gone();
        for(float t=0;t<=5.8f;t+=FRAME){
            var pl=DiamondBreakFx.placed(sh,p,t);
            if(t<p.went()){assertNull(pl,what+" at "+t);continue;}
            if(pl==null){
                if(mends)assertTrue(t>=DiamondBreak.SLAM-1e-4,what+" gone early at "+t);
                gone=true;continue;
            }
            assertFalse(gone,what+" back after it was gone at "+t);
            assertTrue(pl.at().y>=64-.15,what+" its middle under the ground at "+t+": "+pl.at().y);
            if(last!=null){
                double step=pl.at().distanceTo(last);
                boolean falling=!mends&&!Float.isNaN(fell)&&t>fell;
                double most=mends&&t>DiamondBreak.RESTORE?2.3:t<p.went()+p.rise()+FRAME?1.0:falling?.35:t>=DiamondBreak.CATCH?.15:.06;
                assertTrue(step<most,what+" jumps "+step+" at "+t);
                assertTrue(Math.abs(pl.rim()-lastRim)<.35,what+" its rim jumps at "+t);
            }
            last=pl.at();lastRim=pl.rim();
            // risen, it hangs (no lower than its height, give or take its bob) until the light catches it
            if(t>=p.went()+p.rise()&&t<DiamondBreak.CATCH&&(Float.isNaN(fell)||t<fell))
                assertTrue(pl.at().y-p.home().y>=p.high()-.2,what+" hangs "+(pl.at().y-p.home().y)+" up at "+t);
            if(mends&&t>=DiamondBreak.CATCH+.15f&&t<DiamondBreak.RESTORE)assertTrue(pl.rim()>.8f,what+" rimmed in the light at "+t);
            // 2.186.0 ("떠있을때부터 노란색 이펙트가 둘러져있게", "처음부터 끝까지"): wrapped in the yellow from the moment it
            // is out of the ground, as strongly as it is as it is caught, and its glint with it
            if((mends||Float.isNaN(fell)||t<fell)&&t>=p.went()+DiamondBreakFx.WRAP_IN&&t<DiamondBreak.RESTORE){
                assertTrue(pl.rim()>=DiamondBreakFx.WRAP*(1-DiamondBreakFx.WRAP_BREATH)-1e-4,what+" not wrapped in the yellow at "+t+": "+pl.rim());
                assertTrue(pl.glint()>=DiamondBreakFx.WRAP_GLINT-1e-4,what+" without its glint at "+t+": "+pl.glint());
            }
        }
        assertTrue(gone,what+" never gone");
    }
    @Test void theRestoringLightCatchesThemWhereTheyHang(){
        var s=heard();var sh=shown(s,0);
        for(int k=0;k<DiamondBreakFx.PIECES;k++){
            var p=DiamondBreakFx.piece(sh,k);if(p==null)continue;
            var at=DiamondBreakFx.placed(sh,p,DiamondBreak.CATCH);
            for(float t=DiamondBreak.CATCH;t<DiamondBreak.RESTORE;t+=.05f){
                var held=DiamondBreakFx.placed(sh,p,t);
                assertTrue(held.at().distanceTo(at.at())<.4,"piece "+k+" held "+held.at().distanceTo(at.at())+" off where it was caught at "+t);
            }
        }
        assertEquals(1,DiamondBreakFx.holdLight(sh,DiamondBreak.CATCH+.15f),1e-6);
        assertEquals(0,DiamondBreakFx.holdLight(sh,DiamondBreak.CATCH-.01f),1e-6);
    }
    @Test void letGoAsTheStandIsGoneThePiecesFallWhereTheyHung(){
        for(float at:new float[]{.5f,.55f,.8f,1.6f,2.5f,2.7f,3f,3.3f}){
            var s=lostAt(at);var sh=shown(s,0);float gone=s.lost;
            for(int k=0;k<DiamondBreakFx.PIECES;k++){
                var p=DiamondBreakFx.piece(sh,k);if(p==null)continue;
                flight(sh,p,"piece "+k+", the stand gone at "+at,false);
                if(gone<p.went()){
                    // the stand gone before the crest reached it: never torn out
                    for(float t=0;t<5;t+=.05f)assertNull(DiamondBreakFx.placed(sh,p,t),"piece "+k+" never torn out ("+at+")");
                    continue;
                }
                // never home: lying on the ground a while after, then gone
                float end=gone+DiamondBreakFx.FALL;
                var late=DiamondBreakFx.placed(sh,p,end-.05f);
                assertNotNull(late,"piece "+k+" still there before it shrinks away");
                assertEquals(p.home().y,late.at().y,.06,"lying on the ground");
                assertNull(DiamondBreakFx.placed(sh,p,end+.4f));
            }
            // its light let go
            assertEquals(0,DiamondBreakFx.holdLight(sh,at+.2f),1e-6);
        }
        // the word of it coming while they hang, or are held in the light: where they are drawn does not jump
        for(float word:new float[]{1.0f,3.0f})for(int k=0;k<DiamondBreakFx.PIECES;k+=5){
            var held=heard();var sh=shown(held,0);
            var p=DiamondBreakFx.piece(sh,k);if(p==null)continue;
            var before=DiamondBreakFx.placed(sh,p,word);
            held.lost=held.stopped=word;
            var after=DiamondBreakFx.placed(sh,p,word);
            assertEquals(0,before.at().distanceTo(after.at()),1e-6,"piece "+k+" as the word comes at "+word);
        }
    }
    @Test void theGroundBreaksAsTheCrestPassesIsHeldUpAndIsWholeAgainAsItIsMended(){
        var s=heard();var sh=shown(s,0);
        for(double d:new double[]{1,2.5,3.8,4.9}){
            float reach=DiamondBreakFx.reaches(d);
            assertEquals(0,DiamondBreakFx.broken(sh,d,reach-.01f),1e-6,"whole before the crest at "+d);
            assertEquals(1,DiamondBreakFx.broken(sh,d,reach+.1f),1e-6,"broken behind it at "+d);
            assertEquals(1,DiamondBreakFx.broken(sh,d,DiamondBreak.RESTORE),1e-6,"until it is mended");
            assertEquals(0,DiamondBreakFx.broken(sh,d,DiamondBreak.SLAM),1e-6,"whole again at "+d);
            float last=0;
            for(float t=0;t<4.5f;t+=FRAME){float b=DiamondBreakFx.broken(sh,d,t);assertTrue(Math.abs(b-last)<.45,"jumps at "+t);last=b;}
        }
        // the crest reaches its edge as whom it reached rise (the server lifts them all at once), before the light comes
        assertTrue(DiamondBreakFx.reaches(DiamondBreakFx.RADIUS)<DiamondBreak.BREAK+.2f);
        assertTrue(DiamondBreakFx.reaches(DiamondBreakFx.RADIUS)<DiamondBreak.CATCH);
        // held up as everything hangs, slammed back as it is mended; its field over it from the windup, gone as it is mended
        assertEquals(1,DiamondBreakFx.afloat(sh,DiamondBreak.REARED+.5f),1e-3);
        assertEquals(0,DiamondBreakFx.afloat(sh,DiamondBreak.SLAM),1e-6);
        assertTrue(DiamondBreakFx.field(sh,DiamondBreak.LOADED)>.2f&&DiamondBreakFx.field(sh,DiamondBreak.LOADED)<.5f,"a little as its fists rise");
        assertEquals(1,DiamondBreakFx.field(sh,DiamondBreak.REARED),1e-3);
        assertEquals(0,DiamondBreakFx.field(sh,DiamondBreak.SLAM+.05f),1e-6);
        // pink while they hang, the restoring light's yellow from CATCH
        assertEquals(0,DiamondBreakFx.tone(sh,DiamondBreak.REARED),1e-6);
        assertEquals(1,DiamondBreakFx.tone(sh,DiamondBreak.CATCH+.3f),1e-6);
        // (the held-up ground, at most a third of a block up, slammed back as it is mended: a snap, faster and faster, as
        // the pieces fly home: its last frame takes 0.42 of it, an eighth of a block)
        for(float t=0,a=0,f=0;t<4.5f;t+=FRAME){
            float na=DiamondBreakFx.afloat(sh,t),nf=DiamondBreakFx.field(sh,t);boolean snap=t>DiamondBreak.RESTORE&&t<DiamondBreak.SLAM+FRAME;
            assertTrue(Math.abs(na-a)<(snap?.45f:.2f)&&Math.abs(nf-f)<.2f,"jumps at "+t);a=na;f=nf;
        }
        // stopped short, nothing breaks; the stand gone, it settles
        var stopped=smash();stopped.stopped=.3f;
        assertEquals(0,DiamondBreakFx.broken(shown(stopped,0),2,.8f),1e-6);
        var lost=lostAt(.9f);
        assertEquals(1,DiamondBreakFx.broken(shown(lost,0),2,1f),1e-6);
        assertEquals(0,DiamondBreakFx.broken(shown(lost,0),2,.9f+.2f+DiamondBreakFx.SETTLE+.01f),1e-6);
        assertEquals(0,DiamondBreakFx.afloat(shown(lost,0),.9f+.26f),1e-6);
    }
    @Test void theColumnsRiseOutOfItsUsersWayAndGiveWayToTheLight(){
        for(int seed=0;seed<100;seed+=9)for(float yaw:new float[]{0,90,-137}){
            var sh=shown(heard(yaw,seed),0);int n=0;
            for(int k=0;k<DiamondBreakFx.COLUMNS;k++){
                Vec3d c=DiamondBreakFx.column(sh,k);if(c==null)continue;n++;
                assertTrue(Math.hypot(c.x-sh.feet().x,c.z-sh.feet().z)>=3,"column "+k+" at its user's feet");
                assertTrue(sh.clearOf(c.x,c.z,2.2),"column "+k+" before the lens");
                assertTrue(Math.hypot(c.x-sh.c().x,c.z-sh.c().z)<=DiamondBreakFx.RADIUS,"column "+k+" out of reach");
            }
            assertTrue(n>=3,"columns "+n);// 2.186.0: 5 round a reach of 5 blocks, those behind its user left out
        }
        var sh=shown(heard(),0);
        assertEquals(1,DiamondBreakFx.columns(sh,DiamondBreak.REARED+.3f),1e-3);
        assertEquals(0,DiamondBreakFx.columns(sh,DiamondBreak.CATCH+.3f),1e-6);
    }
    @Test void noCrackRunsTowardItsUser(){
        for(int seed=0;seed<200;seed+=7)for(float yaw:new float[]{0,45,90,180,-120}){
            var sh=shown(smash(yaw,seed),0);Vec3d back=sh.feet().subtract(sh.c()).normalize();
            for(int k=0;k<DiamondBreakFx.CRACKS;k++){
                Vec3d w=DiamondBreakFx.crackWay(sh,k);
                assertEquals(1,w.length(),1e-9);assertEquals(0,w.y,1e-12);
                double off=Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,w.dotProduct(back)))));
                assertTrue(off>DiamondBreakFx.CRACK_SPARE,"crack "+k+" (seed "+seed+", yaw "+yaw+") "+off+" degrees off the way back to its user");
                double len=DiamondBreakFx.crackLength(sh,k);
                assertTrue(len>=2.5&&len<=DiamondBreakFx.RADIUS-.8+1e-9,"crack "+k+" "+len+" long");
            }
        }
    }

    // ───────────────────────────── whom it lifted ─────────────────────────────

    /**
     * One the blow lifted (entity 7), the blow's word coming {@code late} after it and the mending's {@code late} after it
     * (with them in it, or not; none if the stand was gone at {@code lost}, or it let go of them at {@code freed}; none at
     * all with {@code never}), frame by frame: their lean.
     */
    static float[] leans(float late,boolean slammed,float lost,float freed,boolean never){
        var s=Float.isNaN(lost)?heard():lostAt(lost);s.brokeWord=false;s.brokeSeen=Float.NaN;
        s.reached=new int[]{7};s.did=new int[]{CrazyDiamondBreak.STRUCK};
        int n=(int)(5.2f/FRAME)+1;float[] out=new float[n];
        for(int i=0;i<n;i++){
            float t=i*FRAME;
            if(!s.brokeWord&&t>=DiamondBreak.BREAK+late)s.brokeWord=true;
            if(!Float.isNaN(freed)&&t>=freed)s.freed.putIfAbsent(7,freed);
            if(!never&&Float.isNaN(lost)&&!s.restoredWord&&t>=DiamondBreak.RESTORE+late){s.restoredWord=true;s.slammed=slammed?new int[]{7}:new int[0];}
            out[i]=DiamondBreak.lean(s,7,t);
        }
        return out;
    }
    static float[] leans(float late,boolean slammed,float lost){return leans(late,slammed,lost,Float.NaN,false);}
    /**
     * (2.183.0) Another's body as drawn up and down (DiamondBreak.height: the game draws others' moves a few ticks late):
     * on the ground until the blow's word, risen as the server lifts them to their height (its LIFT_TICKS on), hanging
     * there as the server holds them (CrazyDiamondRules.lifted), down as the mending slams them, on the ground within the
     * server's SLAM_LAG; at 60 fps never a jump: fast only as they are torn up and as the slam drives them down.
     */
    @Test void anotherOnesBodyIsDrawnRisenHungAndSlammedDownAsTheServerHasIt(){
        for(int e:new int[]{9,7,123})for(float late:new float[]{0,.05f,.15f,.3f}){
            double top=CrazyDiamondRules.liftTop(e,99);
            float from=DiamondBreak.BREAK+late,yank=DiamondBreak.RESTORE+late,rose=from+CrazyDiamondRules.LIFT_TICKS/20f;
            assertEquals(0,DiamondBreak.height(from,yank,top,e,from-.01f),1e-9,"on the ground before the word");
            assertEquals(top,DiamondBreak.height(from,yank,top,e,rose),1e-6,"at its height as the server has it");
            assertEquals(CrazyDiamondRules.lifted(CrazyDiamondRules.RESTORE_AFTER,top,e),DiamondBreak.height(from,yank,top,e,yank),1e-6,"as high as the server has them as the mending comes");
            assertEquals(0,DiamondBreak.height(from,yank,top,e,yank+CrazyDiamondRules.SLAM_LAG/20f),1e-9,"down within the server's lag");
            double was=0;
            for(float t=0;t<4.5f;t+=FRAME){
                double h=DiamondBreak.height(from,yank,top,e,t);
                boolean rising=t>from&&t<rose+FRAME,slamming=t>yank&&t<yank+CrazyDiamondRules.SLAM_LAG/20f+FRAME;
                assertTrue(h>=0,"under the ground at "+t);
                if(t>rose&&t<=yank)assertTrue(h>=top-CrazyDiamondRules.BOB-1e-9&&h<=top+CrazyDiamondRules.DRIFT+CrazyDiamondRules.BOB+1e-9,"hanging "+h+" up at "+t);
                assertTrue(Math.abs(h-was)<(slamming?.95:rising?.45:.05),"jumps "+(h-was)+" at "+t+" (words "+late+" late)");
                was=h;
            }
            assertEquals(0,was,1e-9,"down at the end");
            // no lower than the server's height under a low ceiling: none lifted with no room
            assertEquals(0,DiamondBreak.height(from,yank,CrazyDiamondRules.liftTop(e,0),e,2f),1e-9);
            // not slammed: hanging as the server held them (let go of by the drawing as the word comes)
            assertEquals(CrazyDiamondRules.lifted((DiamondBreak.RESTORE+.5f-from)*20,top,e),DiamondBreak.height(from,Float.NaN,top,e,DiamondBreak.RESTORE+.5f),1e-9);
        }
        for(double h=.5;h<6;h+=.5)assertEquals(h,DiamondBreak.fallen(DiamondBreak.fallTicks(h)),1e-9,"the slam's fall to "+h);
    }
    @Test void whomItLiftsTipBackSwayAsTheyHangAreYankedStraightAndCrumpleAsTheyStrikeTheGround(){
        for(float late:new float[]{0,.02f,.05f,.15f,.3f}){
            float[] l=leans(late,true,Float.NaN);
            float yank=DiamondBreak.RESTORE+late,strike=yank+(DiamondBreak.SLAM-DiamondBreak.RESTORE);
            for(int i=1;i<l.length;i++){
                float t=i*FRAME;boolean snapping=t>yank-FRAME&&t<strike+.1f;
                assertTrue(Math.abs(l[i]-l[i-1])<(snapping?13:3),"their lean jumps "+(l[i]-l[i-1])+" at "+t+" (words "+late+" late)");
            }
            int before=(int)((DiamondBreak.BREAK+late)/FRAME)-1;
            assertEquals(0,l[before],1e-6,"upright until the blow's word");
            // tipped back as they hang, swaying either way of it
            float lo=Float.MAX_VALUE,hi=-Float.MAX_VALUE;
            for(int i=(int)((DiamondBreak.REARED+.3f)/FRAME);i<(int)((yank-.02f)/FRAME);i++){lo=Math.min(lo,l[i]);hi=Math.max(hi,l[i]);}
            assertTrue(lo>DiamondBreak.TIP-DiamondBreak.SWAY-.5f&&hi<DiamondBreak.TIP+DiamondBreak.SWAY+.5f,"hanging tipped back: "+lo+".."+hi);
            assertTrue(hi-lo>DiamondBreak.SWAY,"swaying as they hang: "+lo+".."+hi);
            assertTrue(l[(int)((strike-.005f)/FRAME)]<1,"yanked straight as they come down: "+l[(int)((strike-.005f)/FRAME)]);
            float crumpled=Float.MAX_VALUE;for(int i=(int)(strike/FRAME);i<(int)((strike+.2f)/FRAME);i++)crumpled=Math.min(crumpled,l[i]);
            assertTrue(crumpled<-DiamondBreak.CRUMPLE*.7f,"crumpled forward as they strike the ground: "+crumpled);
            assertEquals(0,l[(int)((strike+1.2f)/FRAME)],.5,"upright again");
        }
        // not slammed (the mending's word without them), let go of by the server, the stand gone, the mending's word never
        // here: their lean eases off from then, never a jump
        float[][] easing={leans(.05f,false,Float.NaN),leans(.05f,true,Float.NaN,1.5f,false),leans(.05f,true,1.2f),leans(.05f,true,2.9f),
            leans(.05f,true,Float.NaN,Float.NaN,true)};
        for(float[] g:easing){
            for(int i=1;i<g.length;i++)assertTrue(Math.abs(g[i]-g[i-1])<3,"jumps at "+(i*FRAME));
            assertEquals(0,g[g.length-1],1e-3);
        }
    }
    @Test void liftedTheyFlailThenSwimInTheAirWithoutAJump(){
        MotionPose last=null,lastA=null;
        for(float t=0;t<4;t+=FRAME){
            var p=DiamondBreak.flung(t);var a=DiamondBreak.afloat(t);
            if(last!=null){
                for(int j=0;j<6;j++)for(int x=0;x<3;x++){
                    assertTrue(Math.abs(p.joint[j][x]-last.joint[j][x])<8,"flung: joint "+j+" jumps at "+t);
                    assertTrue(Math.abs(a.joint[j][x]-lastA.joint[j][x])<4,"afloat: joint "+j+" jumps at "+t);
                }
                for(int s=0;s<2;s++){
                    assertTrue(Math.abs(p.elbow[s]-last.elbow[s])<8&&Math.abs(p.knee[s]-last.knee[s])<8);
                    assertTrue(Math.abs(a.elbow[s]-lastA.elbow[s])<4&&Math.abs(a.knee[s]-lastA.knee[s])<4);
                }
            }
            last=p;lastA=a;
            // arms flung up over the head (both sides), the legs drawn up; hanging, the arms out and up
            assertTrue(p.joint[MotionPose.RIGHT_ARM][2]>90&&p.joint[MotionPose.LEFT_ARM][2]<-90,"arms up at "+t);
            assertTrue(p.knee[0]>30&&p.knee[1]>20,"knees bent at "+t);
            assertTrue(a.joint[MotionPose.RIGHT_ARM][2]>85&&a.joint[MotionPose.LEFT_ARM][2]<-85,"arms out and up as they hang at "+t);
            assertTrue(a.knee[0]>10&&a.knee[1]>10,"knees bent as they hang at "+t);
        }
        var y=DiamondBreak.yanked();
        assertTrue(y.joint[MotionPose.RIGHT_ARM][0]<-120&&y.joint[MotionPose.LEFT_ARM][0]<-120,"dragged up over the head as they are yanked down");
    }

    // ───────────────────────────── its sounds ─────────────────────────────

    @Test void itsSoundsAreOnWholeTicksAndOnWhatTheyAreTheSoundOf()throws Exception{
        for(var c:DiamondBreak.SOUND){
            assertEquals(Math.round(c.at()*20),c.at()*20,1e-3,c.sound()+" at "+c.at());
            assertTrue(c.at()>0,c.sound());
            assertTrue(Files.exists(Path.of(GoldSoundsTest.ASSETS.toString(),"sounds",c.sound()+".ogg")),c.sound());
        }
        // the swing at its loudest (0.1 s into it) and the blow (0.05 s into it) as the fists land; the lift's heave 0.05 s
        // after; the light swelling to its peak (0.4 s into it) and the mending's blow (0.05 s into it) as the fists land
        // again; the pieces home (0.15 s into it) as they strike the ground
        assertEquals(DiamondBreak.BREAK,cue("crazy_diamond_break_swing").at()+.1f,1e-4);
        assertEquals(DiamondBreak.BREAK,cue("crazy_diamond_break_smash").at()+.05f,1e-4);
        assertEquals(DiamondBreak.BREAK+.05f,cue("crazy_diamond_break_lift").at(),1e-4);
        assertEquals(DiamondBreak.RESTORE,cue("crazy_diamond_break_gather").at()+.4f,1e-4);
        assertEquals(DiamondBreak.RESTORE,cue("crazy_diamond_break_restore").at()+.05f,1e-4);
        assertEquals(DiamondBreak.SLAM,cue("crazy_diamond_break_restore").at()+.15f,1e-4);
        // the hover: in as they are risen, faded out as the mending comes (before its blow), its file long enough for that
        var hover=cue("crazy_diamond_break_hover");
        assertTrue(hover.at()>DiamondBreak.BREAK+.1f&&hover.at()<=DiamondBreak.REARED,"the hover comes in at "+hover.at());
        assertTrue(hover.until()<=DiamondBreak.RESTORE-.05f&&hover.until()>DiamondBreak.CATCH,"the hover goes at "+hover.until());
        double hoverLong=GoldSoundsTest.seconds(Files.readAllBytes(Path.of(GoldSoundsTest.ASSETS.toString(),"sounds","crazy_diamond_break_hover.ogg")));
        assertTrue(hover.at()+hoverLong>=hover.until(),"the hover runs out at "+(hover.at()+hoverLong));
        // the gathering light is over as the pieces come home (its file cut off at 0.5 s, a little quiet after), and comes no sooner than the light does
        double gather=GoldSoundsTest.seconds(Files.readAllBytes(Path.of(GoldSoundsTest.ASSETS.toString(),"sounds","crazy_diamond_break_gather.ogg")));
        assertTrue(cue("crazy_diamond_break_gather").at()+gather<=DiamondBreak.SLAM+.1,"the light's sound goes on past the slam: "+gather);
        assertTrue(cue("crazy_diamond_break_gather").at()>=DiamondBreak.CATCH-.05f);
        // the lengths the tool cut (tools/stand/make_diamond_h_sounds.py)
        var tool=Files.readString(Path.of("tools/stand/make_diamond_h_sounds.py"));
        for(String[] n:new String[][]{{"swing",".22"},{"smash","1.35"},{"lift","1.25"},{"hover","2.6"},{"gather",".56"},{"restore","1.4"}}){
            double s=GoldSoundsTest.seconds(Files.readAllBytes(Path.of(GoldSoundsTest.ASSETS.toString(),"sounds","crazy_diamond_break_"+n[0]+".ogg")));
            assertEquals(Double.parseDouble(n[1]),s,.03,n[0]+" is "+s+" s");
            assertTrue(Pattern.compile("['\"]crazy_diamond_break_"+n[0]+"['\"]").matcher(tool).find(),"the tool makes "+n[0]);
        }
        // the stand gone before the mending: the light's and the mending's sounds are dropped (what is the sound of them is not coming)
        assertTrue(DiamondBreak.CATCH-.05f<=cue("crazy_diamond_break_gather").at());
        assertTrue(DiamondBreak.CATCH-.05f>cue("crazy_diamond_break_smash").at());
    }
    static GoldSounds.Cue cue(String name){return Arrays.stream(DiamondBreak.SOUND).filter(c->c.sound().equals(name)).findFirst().orElseThrow();}

    /** Where the stand stands {@code t} seconds into {@code s}, from its user's feet: {ahead, to the right} (blocks; up to where it faces). */
    static double[] standPlace(DiamondBreak.Smash s,float t){
        float k=DiamondBreak.aside(s,t);
        double side=Math.toRadians(DiamondBreak.ASIDE_SIDE*k),dist=DiamondBreak.place(s.skin)+(DiamondBreak.ASIDE_AHEAD-DiamondBreak.place(s.skin))*k;
        return new double[]{dist*Math.cos(side),dist*Math.sin(side)};
    }
    /**
     * (2.183.0) Reared up right where it struck, it hid whom it lifted right in front of its user from the camera at their
     * back all the while they hung (the first film): it rears up aside, by its user's right shoulder, off the line from
     * behind them straight ahead; it strikes and mends where the ground breaks; it moves smoothly (all the way, the stand
     * gone while everything hangs).
     */
    @Test void itRearsUpAsideOutOfTheLineFromBehindItsUserWhileItHoldsEveryoneUp(){
        var s=smash();
        for(float lands:new float[]{DiamondBreak.BREAK,DiamondBreak.RESTORE}){
            assertEquals(0,DiamondBreak.aside(s,lands),1e-6,"where its fists land at "+lands);
            assertEquals(DiamondBreak.place(s.skin),standPlace(s,lands)[0],1e-6);
        }
        for(float t=DiamondBreak.REARED;t<=DiamondBreak.WIND_FROM;t+=.05f){
            double[] at=standPlace(s,t);
            assertTrue(at[1]>1.1,"aside to its user's right while it holds them at "+t+": "+at[1]);
            assertTrue(at[0]>.2&&at[0]<1,"by their shoulder, a little ahead at "+t+": "+at[0]);
        }
        for(var x:new DiamondBreak.Smash[]{s,lostAt(1.6f),lostAt(2.9f)}){
            double most=0;
            for(float t=0;t<DiamondBreak.LENGTH;t+=FRAME){
                double[] a=standPlace(x,t),b=standPlace(x,t+FRAME);
                most=Math.max(most,Math.hypot(b[0]-a[0],b[1]-a[1]));
            }
            // (as fast as it goes back to its guard as the stand is gone: 1.3 blocks in LOST_BACK, never a jump)
            assertTrue(most<.12,"a frame's step "+most);
        }
    }
    /**
     * (2.183.0) A boulder hanging between the camera and the body it follows (third person), or close by the lens, is seen
     * through: not one beyond that body, nor off that line, nor far from the lens in the first person; smoothly.
     */
    @Test void aBoulderBetweenTheCameraAndTheBodyItFollowsIsSeenThrough(){
        Vec3d c=new Vec3d(0,5,-5),b=new Vec3d(0,4.5,0);
        assertEquals(DiamondBreakFx.SEE_MIN,DiamondBreakFx.seeing(new Vec3d(0,4.8,-2.5),1.3,c,b),1e-4,"right on the line between them");
        assertEquals(1,DiamondBreakFx.seeing(new Vec3d(0,4.6,3),1.3,c,b),1e-4,"beyond the body: it hides nothing of it");
        assertEquals(1,DiamondBreakFx.seeing(new Vec3d(4,4.8,-2.5),1.3,c,b),1e-4,"off the line");
        assertEquals(1,DiamondBreakFx.seeing(new Vec3d(0,4.8,4),1.3,c,null),1e-4,"the first person, far from the lens");
        assertEquals(DiamondBreakFx.SEE_MIN,DiamondBreakFx.seeing(new Vec3d(.6,5,-4.2),1.3,c,null),1e-4,"the first person, by the lens");
        // smoothly as it drifts across the line, or as the camera comes near
        float was=DiamondBreakFx.seeing(new Vec3d(-5,4.8,-2.5),1.3,c,b);
        for(double x=-5;x<=5;x+=.02){
            float now=DiamondBreakFx.seeing(new Vec3d(x,4.8,-2.5),1.3,c,b);
            assertTrue(Math.abs(now-was)<.05,"no jump at "+x);was=now;
        }
    }
    @Test void aBoulderSeenThroughShowsNoYellowWashOfItsRim(){
        // its rim's far shells would show through it whole: none as see-through as it goes, all of it solid
        assertEquals(0,DiamondBreakFx.rimOf(1,DiamondBreakFx.SEE_MIN),1e-6,"seen through: no rim");
        assertEquals(.85,DiamondBreakFx.rimOf(1,1),1e-6,"solid: its rim as ever");
        assertEquals(.85*.5,DiamondBreakFx.rimOf(.5f,1),1e-6,"as strong as its light");
        float was=0;
        for(float s=DiamondBreakFx.SEE_MIN;s<=1.0001f;s+=.01f){
            float now=DiamondBreakFx.rimOf(1,s);
            assertTrue(now>=was-1e-6&&now-was<.05,"growing smoothly as it turns solid at "+s);was=now;
        }
        assertTrue(DiamondBreakFx.rimOf(1,.6f)<.85*.25,"a half seen-through one: faint");
        // its glint and glow as its rim: no sun by the lens
        assertEquals(0,DiamondBreakFx.glowing(DiamondBreakFx.SEE_MIN),1e-6,"seen through: no light on it");
        assertEquals(1,DiamondBreakFx.glowing(1),1e-6,"solid: all of it");
    }
}
