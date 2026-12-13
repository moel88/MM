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
 * Crazy Diamond's H, break and restore, as it is drawn (2.182.0): its times the server's; the stand smooth at 60 fps
 * however it goes (all the way, stopped short before its fists land at any moment, the stand gone before the ground is
 * mended at any moment), raising both fists, hammering them down onto the ground where it breaks (fastest as they land)
 * and driving its right fist down again as it mends it; the pieces torn out of the ground as the crest reaches them,
 * thrown up, caught where they fly by the restoring light, flown home faster and faster and gone into the ground as
 * whom it threw strike it, never under the ground and never jumping (or, the stand gone, falling where they were); the
 * ground broken as the crest passes, whole again as it is mended; no crack toward its user; whom it threw tipped back,
 * yanked straight and crumpled as they strike the ground, smooth whenever the server's words come; its sounds on whole
 * ticks, on what they are the sound of.
 */
class DiamondBreakTest {
    static final float FRAME=1/60f;
    /** A smash begun at the clock's 0 and heard at once, its user at the ground (y 64) of the origin facing south (yaw 0). */
    static DiamondBreak.Smash smash(float yaw,int seed){
        double[] c=CrazyDiamondRules.breakCenter(0,64,0,yaw);
        return new DiamondBreak.Smash(0,0,0,yaw,new Vec3d(c[0],c[1],c[2]),seed);
    }
    static DiamondBreak.Smash smash(){return smash(0,7);}
    /** The stand gone at {@code at} seconds (the server's LOST: stopped and lost together, never before its fists land). */
    static DiamondBreak.Smash lostAt(float at){var s=smash();s.lost=s.stopped=Math.max(DiamondBreak.BREAK,at);return s;}
    static DiamondBreakFx.Shown shown(DiamondBreak.Smash s,float t){return new DiamondBreakFx.Shown(null,s,t,null,64);}

    @Test void itsTimesAreTheServers(){
        assertEquals(CrazyDiamondRules.BREAK_AT,Math.round(DiamondBreak.BREAK*20));
        assertEquals(CrazyDiamondRules.RESTORE_AT,Math.round(DiamondBreak.RESTORE*20));
        assertEquals(CrazyDiamondRules.SLAM_AT,Math.round(DiamondBreak.SLAM*20));
        assertEquals(CrazyDiamondRules.BREAK_LENGTH,Math.round(DiamondBreak.LENGTH*20));
        // the stand's moments in their order: fists raised, loaded, landing; down on its knee; the light over the pieces;
        // its right fist cocked, held, driven down; whom it threw strike the ground; up, back in its guard by its end
        float[] order={0,DiamondBreak.RAISE_FROM,DiamondBreak.RAISED,DiamondBreak.LOADED,DiamondBreak.BREAK,DiamondBreak.DOWN_UNTIL,DiamondBreak.CATCH,
            DiamondBreak.COCKED,DiamondBreak.COCKED_UNTIL,DiamondBreak.RESTORE,DiamondBreak.SLAM,DiamondBreak.UP_FROM,DiamondBreak.UP,DiamondBreak.LENGTH};
        for(int i=1;i<order.length;i++)assertTrue(order[i-1]<order[i],"step "+i);
        // its pieces come home as the server slams whom it threw down
        assertEquals(CrazyDiamondRules.SLAM_LAG/20f,DiamondBreak.SLAM-DiamondBreak.RESTORE,1e-6);
        // the light comes over the pieces before they could land (thrown up from the ground at the crest, they are still flying)
        for(int k=0;k<DiamondBreakFx.PIECES;k++){
            var p=DiamondBreakFx.piece(shown(smash(),0),k);if(p==null)continue;
            double up=p.v().y,lands=2*up/dev.sangwoo.celestialfall.client.vfx.FxSolids.GRAVITY;
            assertTrue(p.went()+lands>DiamondBreak.CATCH+.05,"piece "+k+" lands at "+(p.went()+lands));
        }
    }

    // ───────────────────────────── the stand ─────────────────────────────

    /** Runs a smash frame by frame from the stand at rest beside its user; no bone, arm, height or place jumps; it ends at rest again. */
    private void watch(DiamondBreak.Smash s,String what)throws Exception{
        var names=DiamondRushTest.bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float arm=1,engage=0,height=0,ahead=Float.NaN;boolean shown=false;
        for(float t=0;t<=3.2f;t+=FRAME){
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
        for(float at:new float[]{.5f,.9f,1.2f})watch(lostAt(at),"the stand gone at "+at);
    }
    static float weight(DiamondBreak.Smash s,float t,int stance){float[] w=new float[NAMES.size()];DiamondBreak.stances(s,t,w);return w[stance];}
    @Test void itRaisesBothFistsHammersThemDownAndDrivesItsRightFistDownAgain(){
        var s=smash();
        assertEquals(1,weight(s,0,GUARD),1e-4,"from its guard");
        assertEquals(1,weight(s,DiamondBreak.RAISED+.01f,SMASH_WIND),1e-3,"its fists raised");
        assertEquals(1,weight(s,DiamondBreak.LOADED,SMASH_WIND),1e-3,"held there, loaded");
        assertEquals(1,weight(s,DiamondBreak.BREAK,SMASH),1e-3,"down on the ground as it breaks");
        assertEquals(1,weight(s,DiamondBreak.DOWN_UNTIL,SMASH),1e-3,"down there until it winds up its right fist");
        assertTrue(weight(s,DiamondBreak.CATCH,MEND_WIND)>0,"winding up as the light comes over the pieces");
        assertEquals(1,weight(s,DiamondBreak.COCKED+.02f,MEND_WIND),1e-3,"its right fist cocked");
        assertEquals(1,weight(s,DiamondBreak.RESTORE,MEND),1e-3,"driven down as it mends the ground");
        assertEquals(1,weight(s,DiamondBreak.LENGTH,GUARD),1e-3,"back in its guard by its end");
        // on its knee, down to its user's ground as its fists land; up with them raised before
        assertTrue(DiamondBreak.raise(s,DiamondBreak.LOADED)>DiamondBreak.raise(s,0));
        assertEquals(DiamondBreak.GROUND,DiamondBreak.raise(s,DiamondBreak.BREAK),1e-4);
        // stopped short before they land, it goes back to its guard from where it had got to
        var stopped=smash();stopped.stopped=.3f;
        assertEquals(1,weight(stopped,.3f+DiamondBreak.CUT+.01f,GUARD),1e-3);
        assertFalse(stopped.broke());assertFalse(stopped.mends());assertTrue(smash().mends());
        assertTrue(lostAt(.9f).broke());assertFalse(lostAt(.9f).mends());
    }
    /** Where fist {@code side} is {@code t} seconds in, from its user's feet (blocks ahead, to the right, up from their ground). */
    static Vec3d fistFromUser(DiamondBreak.Smash s,float t,int side){
        float[] f=DiamondBreak.fist(s,t,side);
        return new Vec3d(DiamondBreak.place()+f[0],f[1],StandPresence.UP+DiamondBreak.raise(s,t)+f[2]);
    }
    @Test void itsFistsLandOnTheGroundWhereItBreaksFastestAsTheyLand(){
        var s=smash();
        for(int side=0;side<2;side++){
            Vec3d f=fistFromUser(s,DiamondBreak.BREAK,side);
            assertEquals(CrazyDiamondRules.BREAK_AHEAD,f.x,.35,"fist "+side+" lands "+f.x+" in front of its user");
            assertTrue(Math.abs(f.y)<.45,"fist "+side+" lands "+f.y+" to the side");
            assertTrue(f.z>-.1&&f.z<.5,"fist "+side+" lands "+f.z+" over its user's ground");
            assertFastestAsItLands(s,side,DiamondBreak.LOADED,DiamondBreak.BREAK,"fist "+side+" hammered down");
        }
        // its right fist driven down again where it broke the ground, fastest as it lands
        Vec3d m=fistFromUser(s,DiamondBreak.RESTORE,1);
        assertEquals(CrazyDiamondRules.BREAK_AHEAD,m.x,.45,"its right fist mends "+m.x+" in front");
        assertTrue(m.z>-.1&&m.z<.5,"its right fist lands "+m.z+" over the ground");
        assertFastestAsItLands(s,1,DiamondBreak.COCKED_UNTIL,DiamondBreak.RESTORE,"its right fist driven down");
        // raised high over its head before (higher than its head at rest: some two blocks up)
        for(int side=0;side<2;side++)assertTrue(fistFromUser(s,DiamondBreak.LOADED,side).z>2,"fist "+side+" raised");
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

    // ───────────────────────────── the ground and its pieces ─────────────────────────────

    @Test void thePiecesAreTornOutCaughtInTheLightAndFlownHomeNeverJumping(){
        for(int seed:new int[]{7,1234,-99})for(float yaw:new float[]{0,90,-137}){
            var s=smash(yaw,seed);var sh=shown(s,0);Vec3d c=sh.c(),feet=sh.feet();int found=0;
            for(int k=0;k<DiamondBreakFx.PIECES;k++){
                var p=DiamondBreakFx.piece(sh,k);if(p==null)continue;found++;
                double r=Math.hypot(p.home().x-c.x,p.home().z-c.z);
                assertTrue(r>=DiamondBreakFx.PIT&&r<=DiamondBreakFx.RADIUS,"piece "+k+" torn from "+r+" off");
                assertTrue(Math.hypot(p.home().x-feet.x,p.home().z-feet.z)>=DiamondBreakFx.SPARE,"piece "+k+" from under its user's feet");
                assertEquals(64+p.size()*.5,p.home().y,1e-9,"resting on the ground");
                assertEquals(DiamondBreakFx.reaches(r),p.went(),.02,"torn out as the crest reaches it");
                assertTrue(p.went()>=DiamondBreak.BREAK);
                flight(sh,p,"piece "+k+" (seed "+seed+", yaw "+yaw+")",true);
            }
            assertTrue(found>=26,"pieces "+found);
        }
    }
    /** Piece {@code p} frame by frame: nothing before it went, never under the ground, no jump; home and gone at the slam when it mends. */
    static void flight(DiamondBreakFx.Shown sh,DiamondBreakFx.Piece p,String what,boolean mends){
        Vec3d last=null;float lastRim=0;boolean gone=false;
        for(float t=0;t<=4.5f;t+=FRAME){
            var pl=DiamondBreakFx.placed(sh,p,t);
            if(t<p.went()){assertNull(pl,what+" at "+t);continue;}
            if(pl==null){
                if(mends)assertTrue(t>=DiamondBreak.SLAM-1e-4,what+" gone early at "+t);
                gone=true;continue;
            }
            assertFalse(gone,what+" back after it was gone at "+t);
            assertTrue(pl.at().y-pl.size()*.5>=64-.05,what+" under the ground at "+t+": "+(pl.at().y-pl.size()*.5));
            if(last!=null){
                double step=pl.at().distanceTo(last);
                // (flown home in a tenth of a second: a snap; otherwise flying, held trembling, falling)
                double most=mends&&t>DiamondBreak.RESTORE?1.7:.3;
                assertTrue(step<most,what+" jumps "+step+" at "+t);
                assertTrue(Math.abs(pl.rim()-lastRim)<.35,what+" its rim jumps at "+t);
            }
            last=pl.at();lastRim=pl.rim();
            if(mends&&t>=DiamondBreak.CATCH+.15f&&t<DiamondBreak.RESTORE)assertTrue(pl.rim()>.8f,what+" rimmed in the light at "+t);
            if(t<DiamondBreak.CATCH)assertEquals(0,pl.rim(),1e-6,what+" rimmed before the light at "+t);
        }
        assertTrue(gone,what+" never gone");
    }
    @Test void caughtThenLetGoAsTheStandIsGoneThePiecesFallWhereTheyWereHeld(){
        for(float at:new float[]{.5f,.8f,.9f,1.1f,1.24f}){
            var s=lostAt(at);var sh=shown(s,0);
            for(int k=0;k<DiamondBreakFx.PIECES;k++){
                var p=DiamondBreakFx.piece(sh,k);if(p==null)continue;
                flight(sh,p,"piece "+k+", the stand gone at "+at,false);
                // never home: lying on the ground a while after, then gone
                float end=Math.max(at,DiamondBreak.CATCH)+DiamondBreakFx.FALL;
                var late=DiamondBreakFx.placed(sh,p,end-.05f);
                assertNotNull(late,"piece "+k+" still there before it shrinks away");
                assertEquals(p.home().y,late.at().y,.06,"lying on the ground");
                assertNull(DiamondBreakFx.placed(sh,p,end+.4f));
            }
            // its light let go
            assertEquals(0,DiamondBreakFx.holdLight(sh,at+.2f),1e-6);
        }
        // the word of it coming while they are held: where they are drawn does not jump (held up to then, falling from there)
        var held=smash();var sh=shown(held,0);
        var p=DiamondBreakFx.piece(sh,3);
        var before=DiamondBreakFx.placed(sh,p,1.0f);
        held.lost=held.stopped=1.0f;
        var after=DiamondBreakFx.placed(sh,p,1.0f);
        assertEquals(0,before.at().distanceTo(after.at()),1e-6,"as the word comes");
    }
    @Test void theGroundBreaksAsTheCrestPassesAndIsWholeAgainAsItIsMended(){
        var s=smash();var sh=shown(s,0);
        for(double d:new double[]{1,3,5.5}){
            float reach=DiamondBreakFx.reaches(d);
            assertEquals(0,DiamondBreakFx.broken(sh,d,reach-.01f),1e-6,"whole before the crest at "+d);
            assertEquals(1,DiamondBreakFx.broken(sh,d,reach+.1f),1e-6,"broken behind it at "+d);
            assertEquals(1,DiamondBreakFx.broken(sh,d,DiamondBreak.RESTORE),1e-6,"until it is mended");
            assertEquals(0,DiamondBreakFx.broken(sh,d,DiamondBreak.SLAM),1e-6,"whole again at "+d);
            float last=0;
            for(float t=0;t<3;t+=FRAME){float b=DiamondBreakFx.broken(sh,d,t);assertTrue(Math.abs(b-last)<.45,"jumps at "+t);last=b;}
        }
        // the crest reaches its edge within a third of a second of the blow, before the light comes
        assertTrue(DiamondBreakFx.reaches(DiamondBreakFx.RADIUS)<DiamondBreak.BREAK+.34f);
        assertTrue(DiamondBreakFx.reaches(DiamondBreakFx.RADIUS)<DiamondBreak.CATCH);
        // stopped short, nothing breaks; the stand gone, it settles
        var stopped=smash();stopped.stopped=.3f;
        assertEquals(0,DiamondBreakFx.broken(shown(stopped,0),2,.8f),1e-6);
        var lost=lostAt(.9f);
        assertEquals(1,DiamondBreakFx.broken(shown(lost,0),2,1f),1e-6);
        assertEquals(0,DiamondBreakFx.broken(shown(lost,0),2,.9f+.2f+DiamondBreakFx.SETTLE+.01f),1e-6);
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

    // ───────────────────────────── whom it threw ─────────────────────────────

    /**
     * One the blow threw up (entity 7), the blow's word coming {@code late} after it and the mending's {@code late} after
     * it (with them in it, or not), frame by frame: their lean never jumps but as the mending yanks them down.
     */
    static float[] leans(float late,boolean slammed,float lost){
        var s=Float.isNaN(lost)?smash():lostAt(lost);s.reached=new int[]{7};s.did=new int[]{CrazyDiamondBreak.STRUCK};
        int n=(int)(3/FRAME)+1;float[] out=new float[n];
        for(int i=0;i<n;i++){
            float t=i*FRAME;
            if(!s.brokeWord&&t>=DiamondBreak.BREAK+late)s.brokeWord=true;
            if(Float.isNaN(lost)&&!s.restoredWord&&t>=DiamondBreak.RESTORE+late){s.restoredWord=true;s.slammed=slammed?new int[]{7}:new int[0];}
            out[i]=DiamondBreak.lean(s,7,t);
        }
        return out;
    }
    /**
     * (2.182.0) Another's body as drawn up and down its flight (DiamondBreak.height: the game draws others' moves a few
     * ticks late): on the ground until the blow's word, up as the server throws them (its top 11 ticks on), no higher
     * than the room over them, down as the mending slams them, on the ground within the server's SLAM_LAG; at 60 fps
     * never a jump, faster only as the slam drives them down; not slammed, down again on its own.
     */
    @Test void anotherOnesBodyIsDrawnUpAndDownItsFlightAsTheServerThrowsAndSlamsIt(){
        for(float late:new float[]{0,.05f,.15f,.3f}){
            float from=DiamondBreak.BREAK+late,yank=DiamondBreak.RESTORE+late;
            assertEquals(0,DiamondBreak.height(from,yank,9,from-.01f),1e-9,"on the ground before the word");
            assertEquals(CrazyDiamondRules.thrownHeight(11),DiamondBreak.height(from,yank,9,from+11/20f),1e-6,"at its top as the server has it");
            assertEquals(CrazyDiamondRules.thrownHeight(CrazyDiamondRules.RESTORE_AFTER),DiamondBreak.height(from,yank,9,yank),1e-6,"as high as the server has them as the mending comes");
            assertEquals(0,DiamondBreak.height(from,yank,9,yank+CrazyDiamondRules.SLAM_LAG/20f),1e-9,"down within the server's lag");
            double was=0;
            for(float t=0;t<3;t+=FRAME){
                double h=DiamondBreak.height(from,yank,9,t);
                boolean slamming=t>yank&&t<yank+CrazyDiamondRules.SLAM_LAG/20f+FRAME;
                assertTrue(h>=0,"under the ground at "+t);
                assertTrue(Math.abs(h-was)<(slamming?.75:.32),"jumps "+(h-was)+" at "+t+" (words "+late+" late)");
                was=h;
            }
            assertEquals(0,was,1e-9,"down at the end");
            // the room over them: never higher
            for(float t=0;t<3;t+=FRAME)assertTrue(DiamondBreak.height(from,yank,2,t)<=2+1e-9);
            // not slammed: up and down again on its own, on the ground from then on
            double top=0;float down=Float.NaN;
            for(float t=from;t<from+3;t+=FRAME){double h=DiamondBreak.height(from,Float.NaN,9,t);top=Math.max(top,h);if(top>1&&h==0&&Float.isNaN(down))down=t;}
            assertEquals(CrazyDiamondRules.thrownHeight(11),top,.1);
            assertEquals(from+DiamondBreak.riseTicks()/20,down,FRAME+1e-4,"down as the throw comes back down on its own");
        }
        for(double h=.5;h<6;h+=.5)assertEquals(h,DiamondBreak.fallen(DiamondBreak.fallTicks(h)),1e-9,"the slam's fall to "+h);
    }
    @Test void whomItThrowsTipBackAreYankedStraightAndCrumpleAsTheyStrikeTheGround(){
        for(float late:new float[]{0,.02f,.05f,.15f,.3f}){
            float[] l=leans(late,true,Float.NaN);
            float yank=DiamondBreak.RESTORE+late,strike=yank+(DiamondBreak.SLAM-DiamondBreak.RESTORE);
            for(int i=1;i<l.length;i++){
                float t=i*FRAME;boolean snapping=t>yank-FRAME&&t<strike+.1f;
                assertTrue(Math.abs(l[i]-l[i-1])<(snapping?13:3),"their lean jumps "+(l[i]-l[i-1])+" at "+t+" (words "+late+" late)");
            }
            int before=(int)((DiamondBreak.BREAK+late)/FRAME)-1;
            assertEquals(0,l[before],1e-6,"upright until the blow's word");
            assertTrue(l[(int)((yank-.02f)/FRAME)]>DiamondBreak.TIP*.85f,"tipped back as they fly: "+l[(int)((yank-.02f)/FRAME)]);
            assertTrue(l[(int)((strike-.005f)/FRAME)]<1,"yanked straight as they come down: "+l[(int)((strike-.005f)/FRAME)]);
            float crumpled=Float.MAX_VALUE;for(int i=(int)(strike/FRAME);i<(int)((strike+.2f)/FRAME);i++)crumpled=Math.min(crumpled,l[i]);
            assertTrue(crumpled<-DiamondBreak.CRUMPLE*.7f,"crumpled forward as they strike the ground: "+crumpled);
            assertEquals(0,l[(int)((strike+1.2f)/FRAME)],.5,"upright again");
        }
        // not slammed (the mending's word without them): their tip eases off, never a jump
        float[] off=leans(.05f,false,Float.NaN);
        for(int i=1;i<off.length;i++)assertTrue(Math.abs(off[i]-off[i-1])<3,"jumps at "+(i*FRAME));
        assertEquals(0,off[off.length-1],1e-3);
        // the stand gone before the mending: it eases off from then
        for(float at:new float[]{.6f,.9f,1.2f}){
            float[] g=leans(.05f,true,at);
            for(int i=1;i<g.length;i++)assertTrue(Math.abs(g[i]-g[i-1])<3,"jumps at "+(i*FRAME)+" (the stand gone at "+at+")");
            assertEquals(0,g[g.length-1],1e-3);
        }
    }
    @Test void thrownTheyFlailWithoutAJump(){
        MotionPose last=null;
        for(float t=0;t<3;t+=FRAME){
            var p=DiamondBreak.flung(t);
            if(last!=null){
                for(int j=0;j<6;j++)for(int a=0;a<3;a++)assertTrue(Math.abs(p.joint[j][a]-last.joint[j][a])<8,"joint "+j+" jumps at "+t);
                for(int a=0;a<2;a++){assertTrue(Math.abs(p.elbow[a]-last.elbow[a])<8);assertTrue(Math.abs(p.knee[a]-last.knee[a])<8);}
            }
            last=p;
            // arms flung up over the head (both sides), the legs drawn up
            assertTrue(p.joint[MotionPose.RIGHT_ARM][2]>90&&p.joint[MotionPose.LEFT_ARM][2]<-90,"arms up at "+t);
            assertTrue(p.knee[0]>30&&p.knee[1]>20,"knees bent at "+t);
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
        // the swing at its loudest (0.1 s into it) and the blow (0.05 s into it) as the fists land; the light swelling to its
        // peak (0.4 s into it) and the mending's blow (0.05 s into it) as the right fist lands; the pieces home (0.15 s into it) as they strike the ground
        assertEquals(DiamondBreak.BREAK,cue("crazy_diamond_break_swing").at()+.1f,1e-4);
        assertEquals(DiamondBreak.BREAK,cue("crazy_diamond_break_smash").at()+.05f,1e-4);
        assertEquals(DiamondBreak.RESTORE,cue("crazy_diamond_break_gather").at()+.4f,1e-4);
        assertEquals(DiamondBreak.RESTORE,cue("crazy_diamond_break_restore").at()+.05f,1e-4);
        assertEquals(DiamondBreak.SLAM,cue("crazy_diamond_break_restore").at()+.15f,1e-4);
        // the gathering light is over as the pieces come home (its file cut off at 0.5 s, a little quiet after), and comes no sooner than the light does
        double gather=GoldSoundsTest.seconds(Files.readAllBytes(Path.of(GoldSoundsTest.ASSETS.toString(),"sounds","crazy_diamond_break_gather.ogg")));
        assertTrue(cue("crazy_diamond_break_gather").at()+gather<=DiamondBreak.SLAM+.1,"the light's sound goes on past the slam: "+gather);
        assertTrue(cue("crazy_diamond_break_gather").at()>=DiamondBreak.CATCH-.05f);
        // the lengths the tool cut (tools/stand/make_diamond_h_sounds.py)
        var tool=Files.readString(Path.of("tools/stand/make_diamond_h_sounds.py"));
        for(String[] n:new String[][]{{"swing",".22"},{"smash","1.35"},{"gather",".56"},{"restore","1.4"}}){
            double s=GoldSoundsTest.seconds(Files.readAllBytes(Path.of(GoldSoundsTest.ASSETS.toString(),"sounds","crazy_diamond_break_"+n[0]+".ogg")));
            assertEquals(Double.parseDouble(n[1]),s,.03,n[0]+" is "+s+" s");
            assertTrue(Pattern.compile("['\"]crazy_diamond_break_"+n[0]+"['\"]").matcher(tool).find(),"the tool makes "+n[0]);
        }
        // the stand gone before the mending: the light's and the mending's sounds are dropped (what is the sound of them is not coming)
        assertTrue(DiamondBreak.CATCH-.05f<=cue("crazy_diamond_break_gather").at());
        assertTrue(DiamondBreak.CATCH-.05f>cue("crazy_diamond_break_smash").at());
    }
    static GoldSounds.Cue cue(String name){return Arrays.stream(DiamondBreak.SOUND).filter(c->c.sound().equals(name)).findFirst().orElseThrow();}
}
