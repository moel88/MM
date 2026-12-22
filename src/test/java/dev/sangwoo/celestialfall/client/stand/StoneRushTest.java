package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.RushKinds;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's rush as it is drawn (2.199.0, user request: "러쉬부터 만들자"): its barrage smooth at 60 fps held to the
 * end and let go at any moment, a fist on each beat of its recording, left and right in turn at every height, its arms
 * growing and coming back without a jump, the pale blue afterimages of its arms, where its fists are, its fists landing
 * as Crazy Diamond's do (DiamondRushHits) on its own beat, and the stances its rush added to the model's own bones.
 */
class StoneRushTest {
    static final float FRAME=1/60f;
    /** Sets this client's clock to {@code t} seconds; returns the frame's part of a tick. */
    static float clock(float t){long whole=(long)Math.floor(t*20+1e-4);StandRush.ticks=whole;return Math.max(0,t*20-whole);}
    static StandRush.Rush rush(int seed){var r=new StandRush.Rush(0,0,0,seed);r.kind=RushKinds.STONE;return r;}
    /** Runs a rush frame by frame from the stand at rest beside its user (its own movement at rest on); no bone, arm or place jumps. */
    private void watch(StandRush.Rush r,float until,String what)throws Exception{
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0;boolean shown=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=clock(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=StoneRush.pose(r,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,p);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],p)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],p)+" degrees in a frame at "+t+" ("+what+")");
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[b][i])<1.5f,names.get(b)+" moves "+(p[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=p.clone();
            }
            // as much as a heavy fist drives it in, and the little left of the same arm's fist before it (two heavy ones running)
            assertTrue(look.armL>=1-1e-4&&look.armL<=StoneRush.ARMS*(1+StoneRush.STRETCH+DiamondRushHits.HEAVY_DRIVE*1.05f)+1e-4,"the left arm's size "+look.armL);
            assertTrue(Math.abs(look.armL-armL)<.08&&Math.abs(look.armR-armR)<.08,"an arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+"): "+engage+" to "+shape.engage);
            armL=look.armL;armR=look.armR;engage=shape.engage;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,armL,.01);
        assertEquals(1,look.weights[IDLE],.02,"at rest again ("+what+")");
    }
    @Test void heldToTheEndItsBarrageMovesWithoutAJumpAt60fps()throws Exception{
        var r=rush(11);
        assertTrue(r.stone()&&!r.diamond()&&!r.gold()&&!r.star());
        assertEquals(StoneFreeRules.RUSH_LENGTH/20f,r.ends(),1e-6,"its own length");
        watch(r,r.ends()+StoneRush.LINGER+StoneRush.RETURN+.3f,"held");
        // in front of its user through it, all in its rush's stances
        clock(1f);var shape=new GoldRush.Shape();var look=new StoneFreeLook().only(IDLE);
        assertTrue(StoneRush.pose(r,0,look,shape,new float[NAMES.size()]));
        assertEquals(1,shape.engage,1e-3);assertEquals(0,look.weights[IDLE],1e-3);assertEquals(1,look.fighting(),1e-3,"its own movement at rest stilled");
        assertEquals(StoneRush.RAISE,shape.raise,1e-6);assertEquals(0,shape.side,1e-6,"straight in front, not beside");
    }
    @Test void letGoAtAnyMomentItsFistsGoBackWithoutAJump()throws Exception{
        for(float end:new float[]{.05f,.2f,.33f,.71f,1.48f,2.9f,4.4f}){
            var r=rush(7);r.ended=end;
            watch(r,end+StoneRush.LINGER+StoneRush.RETURN+.3f,"let go at "+end);
        }
        // let go before it began: it never shows
        var r=rush(7);r.ended=0;
        assertFalse(StoneRush.pose(r,0,new StoneFreeLook().only(IDLE),new GoldRush.Shape(),new float[NAMES.size()]));
    }
    @Test void aFistOnEachBeatOfItsRecordingLeftAndRightInTurnAtEveryHeight(){
        // the recording beats ten times a second (46 beats in its first 4.7 s): a fist every tenth of a second, the slowest of the four
        assertEquals(.1f,StoneRush.HALF,1e-6);
        assertTrue(StoneRush.HALF>GoldRush.HALF&&GoldRush.HALF>DiamondRush.HALF&&DiamondRush.HALF>StandRush.HALF);
        // a fist in four fifths of a blow's time (2.5 ticks), as the other stands' are
        assertEquals(.8*StoneFreeRules.RUSH_STEP/200.0,StoneRush.HALF,1e-6);
        assertEquals(48,Math.round(StoneFreeRules.RUSH_LENGTH/20f/StoneRush.HALF),"fists drawn in a rush held to its end");
        int[] seen=new int[NAMES.size()];
        for(int k=0;k<200;k++){
            int f=StoneRush.fist(k,5);seen[f]++;
            boolean left=f==RUSH_L||f==RUSH_L_HI||f==RUSH_L_LO;
            assertEquals((k&1)==0,left,"fist "+k);
            assertEquals(f,((k&1)==0?StoneRush.LEFT:StoneRush.RIGHT)[StoneRush.height(k,5)]);
        }
        for(int s:new int[]{RUSH_L,RUSH_L_HI,RUSH_L_LO,RUSH_R,RUSH_R_HI,RUSH_R_LO})assertTrue(seen[s]>8,NAMES.get(s)+" thrown "+seen[s]+" times");
        assertTrue(seen[RUSH_L]>seen[RUSH_L_HI]&&seen[RUSH_L]>seen[RUSH_L_LO],"the middle most often");
        // at the top of each fist's time its stance is all there is: the fist stops dead at full stretch
        float[] w=new float[NAMES.size()];StoneRush.barrage(StoneRush.HALF*3-1e-4f,5,w,1);
        assertEquals(1,w[StoneRush.fist(2,5)],1e-2);
        java.util.Arrays.fill(w,0);StoneRush.barrage(0,5,w,1);assertEquals(1,w[GUARD],1e-6,"from the guard");
    }
    @Test void itsFistsLandAsCrazyDiamondsDoOnItsOwnBeat(){
        int seed=11;var r=rush(seed);var cd=DiamondRushTest.rush(seed);
        assertTrue(DiamondRushHits.hits(r)&&DiamondRushHits.hits(cd));
        assertEquals(StoneRush.HALF,DiamondRushHits.half(r),0);assertEquals(DiamondRush.HALF,DiamondRushHits.half(cd),0);
        for(int k=0;k<48;k++){
            float at=DiamondRushHits.lands(r,k);
            assertEquals((k+DiamondRushHits.impact(k,seed))*StoneRush.HALF,at,1e-6,"fist "+k);
            assertTrue(at>k*StoneRush.HALF&&at<(k+1)*StoneRush.HALF,"within its own tenth of a second");
            assertEquals(StoneRush.height(k,seed),DiamondRushHits.height(r,k),"fist "+k+"'s height");
            // Crazy Diamond's as before
            assertEquals(DiamondRushHits.lands(k,seed),DiamondRushHits.lands(cd,k),0);
            assertEquals(DiamondRushHits.height(DiamondRush.fist(k,seed)),DiamondRushHits.height(cd,k));
        }
        for(float t=0;t<5.2f;t+=.013f){
            int n=DiamondRushHits.landed(r,t),count=0;
            for(int k=0;k<80;k++)if(DiamondRushHits.lands(r,k)<=Math.min(t,r.ends()))count++;
            assertEquals(count,n,"landed by "+t);
        }
        assertEquals(48,DiamondRushHits.landed(r,9),"every fist of a rush held to its end");
        // each arm drives in as its own fist lands
        float first=DiamondRushHits.lands(r,0);
        assertEquals(0,DiamondRushHits.drive(0,first-.001f,seed,r.ends(),StoneRush.HALF),1e-6);
        assertTrue(DiamondRushHits.drive(0,first+.03f,seed,r.ends(),StoneRush.HALF)>DiamondRushHits.DRIVE*.6f);
        assertEquals(0,DiamondRushHits.drive(1,first+.03f,seed,r.ends(),StoneRush.HALF),1e-6,"not the right");
    }
    @Test void thePaleBlueAfterimagesOfItsArmsFlyOnlyThroughTheBarrage(){
        var r=rush(3);var look=new StoneFreeLook();
        clock(.05f);assertEquals(0,StoneRush.phantom(r,0,0,look),1e-6,"not before it has come round");
        float most=0;
        for(float t=.4f;t<4.5f;t+=.013f){
            float delta=clock(t);
            for(int i=0;i<StoneRush.PHANTOMS.length;i++){
                float a=StoneRush.phantom(r,i,delta,look);most=Math.max(most,a);
                assertTrue(a>0&&a<=.7f,"afterimage "+i+" at "+t+": "+a);
                assertTrue(look.showL>=0&&look.showL<=1&&look.showR>=0&&look.showR<=1);
                // one arm strikes out as the other is drawn back: never both shown in full
                assertTrue(look.showL+look.showR<=1.001f);
                float sum=0;for(float w:look.weights)sum+=w;assertEquals(1,sum,1e-4);
            }
        }
        assertTrue(most>.3f);
        clock(r.ends()+.2f);for(int i=0;i<StoneRush.PHANTOMS.length;i++)assertEquals(0,StoneRush.phantom(r,i,0,look),1e-6,"gone as it ends");
        assertTrue(StoneRush.BLUE>StoneRush.GREEN&&StoneRush.GREEN>StoneRush.RED,"pale blue: "+StoneRush.RED+", "+StoneRush.GREEN+", "+StoneRush.BLUE);
        assertEquals(10,StoneRush.PHANTOMS.length);
    }
    @Test void itsFistsAreWhereItsStancesPutThem(){
        var fists=StoneRush.fists();
        for(int s:new int[]{RUSH_L,RUSH_L_HI,RUSH_L_LO}){
            float[] out=fists[s][0],back=fists[s][1];
            assertTrue(out[0]>.85f,NAMES.get(s)+": the left fist out in front, "+out[0]);
            assertTrue(back[0]<out[0]-.4f,NAMES.get(s)+": the right one drawn back");
            // the mirror on the other side
            float[] other=fists[s+3][1];
            assertEquals(out[0],other[0],1e-3);assertEquals(-out[1],other[1],1e-3);assertEquals(out[2],other[2],1e-3);
        }
        assertTrue(fists[RUSH_L_HI][0][2]>fists[RUSH_L][0][2]+.1f&&fists[RUSH_L][0][2]>fists[RUSH_L_LO][0][2]+.1f,"high, middle and low");
        // the fists at a body's face, chest and belly (it floats lower in front): between a block and two up
        for(int s:new int[]{RUSH_L,RUSH_L_HI,RUSH_L_LO}){
            float up=fists[s][0][2]+StoneRush.RAISE;
            assertTrue(up>.9f&&up<1.75f,NAMES.get(s)+" at "+up);
        }
        // in its guard both fists are up before its chest, neither out
        float[] gl=fists[GUARD][0],gr=fists[GUARD][1];
        assertTrue(gl[0]>.25f&&gl[0]<fists[RUSH_L][0][0]-.25f&&gr[0]>.25f,"its guard's fists before it: "+gl[0]+", "+gr[0]);
        assertTrue(gl[2]>1.3f&&gr[2]>1.3f,"up at its chest");
        // bigger arms reach further, out from the shoulder
        float[] grown=StoneRush.grown(RUSH_L,0,StoneRush.ARMS*(1+StoneRush.STRETCH));
        assertTrue(grown[0]>fists[RUSH_L][0][0]+.05f);assertEquals(grown[0],StoneRush.fistReach(),1e-6);
        // about as far as Crazy Diamond's reach: the two stand as far in front of their users
        assertEquals(DiamondRush.fistReach(DiamondSkin.ORIGINAL),StoneRush.fistReach(),.12f);
        // where its light lands: between its fists at full stretch, in front of it
        float[] mid=StoneRushFx.middle(StoneRush.ARMS);
        assertTrue(mid[0]>1&&Math.abs(mid[1])<.05f&&mid[2]>1.2f&&mid[2]<1.7f,"the barrage's front "+java.util.Arrays.toString(mid));
    }
    /** The rush's stances turn only bones the model has and move only its whole body; nothing is added to the model the user made. */
    @Test void itsStancesTurnOnlyTheModelsOwnBones()throws Exception{
        var names=new java.util.HashSet<>(StoneFreeMotionTest.bones());
        try(var in=StoneRushTest.class.getResourceAsStream("/assets/celestialfall/stands/stone_free_poses.json")){
            var poses=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            for(int s=GUARD;s<NAMES.size();s++){
                var turned=poses.getAsJsonObject(NAMES.get(s));assertTrue(turned.size()>20,NAMES.get(s)+" poses the whole body");
                for(String bone:turned.keySet()){
                    assertTrue(names.contains(bone),NAMES.get(s)+" turns "+bone+", which the model has not");
                    assertTrue(bone.equals("root")||!turned.getAsJsonObject(bone).has("pos"),"only the whole body is moved: "+bone);
                }
            }
        }
        // (2.200.0: and after them its strong punch's two, StonePunchTest)
        assertEquals(java.util.List.of("idle","hero","summon","guard","rush_l","rush_l_hi","rush_l_lo","rush_r","rush_r_hi","rush_r_lo"),NAMES.subList(0,PUNCH_WIND));
        // its arms drawn bigger are the model's own arm bones scaled, and an afterimage draws those alone
        assertEquals(-1,StoneFreeRenderer.arm(null));
    }
}
