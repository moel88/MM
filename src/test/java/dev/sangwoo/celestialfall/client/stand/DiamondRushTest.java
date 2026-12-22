package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.GoldExperienceLook;
import dev.sangwoo.celestialfall.stand.RushKinds;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.CrazyDiamondStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's rush as it is drawn (2.170.0): its barrage smooth at 60 fps held to the end and let go at any moment,
 * its fists left and right in turn at every height, between Star Platinum's and Gold Experience's in speed, its arms
 * growing and coming back without a jump, the pink afterimages of its arms, where its fists are, and its stand following
 * its user as Gold Experience's does.
 */
class DiamondRushTest {
    static final float FRAME=1/60f;
    /** Its skeleton's bones. */
    static List<String> bones()throws Exception{
        try(var in=DiamondRushTest.class.getResourceAsStream("/assets/celestialfall/geo/entity/crazy_diamond.geo.json")){
            var list=new ArrayList<String>();
            for(var b:JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones"))
                list.add(b.getAsJsonObject().get("name").getAsString());
            return list;
        }
    }
    /** Sets this client's clock to {@code t} seconds; returns the frame's part of a tick. */
    static float clock(float t){long whole=(long)Math.floor(t*20+1e-4);StandRush.ticks=whole;return Math.max(0,t*20-whole);}
    static StandRush.Rush rush(int seed){var r=new StandRush.Rush(0,0,0,seed);r.kind=RushKinds.DIAMOND;return r;}
    /** The angle (degrees) between two turns given as the poses' angles. */
    static double turn(float[] a,float[] b){
        double[] p=StarPlatinumPoses.quat(a[0],a[1],a[2],new double[4]),q=StarPlatinumPoses.quat(b[0],b[1],b[2],new double[4]);
        double d=Math.abs(p[0]*q[0]+p[1]*q[1]+p[2]*q[2]+p[3]*q[3]);
        return Math.toDegrees(2*Math.acos(Math.min(1,d)));
    }
    /** Runs a rush frame by frame from the stand at rest beside its user (its own movement at rest on); no bone, arm or place jumps. */
    private void watch(StandRush.Rush r,float until,String what)throws Exception{
        var names=bones();var poses=new CrazyDiamondPoses();var look=new CrazyDiamondLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],p=new float[6];float[][] last=new float[names.size()][];
        float armL=1,armR=1,engage=0;boolean shown=false;
        for(float t=0;t<=until;t+=FRAME){
            float delta=clock(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=DiamondRush.pose(r,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,p);
                if(last[b]!=null)assertTrue(turn(last[b],p)<45,names.get(b)+" turns "+turn(last[b],p)+" degrees in a frame at "+t+" ("+what+")");
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[b][i])<1.5f,names.get(b)+" moves "+(p[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=p.clone();
            }
            // (2.170.1: and as much as a heavy fist drives it in, DiamondRushHits.HEAVY_DRIVE)
            assertTrue(look.armL>=1-1e-4&&look.armL<=DiamondRush.ARMS*(1+DiamondRush.STRETCH+DiamondRushHits.HEAVY_DRIVE)+1e-4,"the left arm's size "+look.armL);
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
        assertEquals(CrazyDiamondRules.RUSH_LENGTH/20f,r.ends(),1e-6,"its own length");
        watch(r,r.ends()+DiamondRush.LINGER+DiamondRush.RETURN+.3f,"held");
        // in front of its user through it, all in its rush's stances
        clock(1f);var shape=new GoldRush.Shape();var look=new CrazyDiamondLook().only(IDLE);
        assertTrue(DiamondRush.pose(r,0,look,shape,new float[NAMES.size()]));
        assertEquals(1,shape.engage,1e-3);assertEquals(0,look.weights[IDLE],1e-3);assertEquals(1,look.fighting(),1e-3,"its own movement at rest stilled");
        assertEquals(DiamondRush.RAISE,shape.raise,1e-6);assertEquals(0,shape.side,1e-6,"straight in front, not beside");
    }
    @Test void letGoAtAnyMomentItsFistsGoBackWithoutAJump()throws Exception{
        for(float end:new float[]{.05f,.2f,.33f,.71f,1.48f,2.9f}){
            var r=rush(7);r.ended=end;
            watch(r,end+DiamondRush.LINGER+DiamondRush.RETURN+.3f,"let go at "+end);
        }
        // let go before it began: it never shows
        var r=rush(7);r.ended=0;
        assertFalse(DiamondRush.pose(r,0,new CrazyDiamondLook().only(IDLE),new GoldRush.Shape(),new float[NAMES.size()]));
    }
    @Test void itsFistsGoLeftAndRightInTurnAtEveryHeightBetweenTheOthersSpeeds(){
        assertTrue(DiamondRush.HALF>StandRush.HALF&&DiamondRush.HALF<GoldRush.HALF,"slower than Star Platinum's, faster than Gold Experience's");
        // a fist in four fifths of a blow's time (2.1 ticks), as Star Platinum's (.08 s to 2 ticks) and Gold Experience's (.088 s to 2.2)
        assertEquals(.8*CrazyDiamondRules.RUSH_STEP/200.0,DiamondRush.HALF,.001);
        assertEquals(.8*.1,StandRush.HALF,.001);assertEquals(.8*.11,GoldRush.HALF,.001);
        int[] seen=new int[NAMES.size()];
        for(int k=0;k<200;k++){
            int f=DiamondRush.fist(k,5);seen[f]++;
            boolean left=f==RUSH_L||f==RUSH_L_HI||f==RUSH_L_LO;
            assertEquals((k&1)==0,left,"fist "+k);
        }
        for(int s:new int[]{RUSH_L,RUSH_L_HI,RUSH_L_LO,RUSH_R,RUSH_R_HI,RUSH_R_LO})assertTrue(seen[s]>8,NAMES.get(s)+" thrown "+seen[s]+" times");
        assertTrue(seen[RUSH_L]>seen[RUSH_L_HI]&&seen[RUSH_L]>seen[RUSH_L_LO],"the middle most often");
        // at the top of each fist's time its stance is all there is: the fist stops dead at full stretch
        float[] w=new float[NAMES.size()];DiamondRush.barrage(DiamondRush.HALF*3-1e-4f,5,w,1);
        assertEquals(1,w[DiamondRush.fist(2,5)],1e-2);
        java.util.Arrays.fill(w,0);DiamondRush.barrage(0,5,w,1);assertEquals(1,w[GUARD],1e-6,"from the guard");
    }
    @Test void thePinkAfterimagesOfItsArmsFlyOnlyThroughTheBarrage(){
        var r=rush(3);var look=new CrazyDiamondLook();
        clock(.05f);assertEquals(0,DiamondRush.phantom(r,0,0,look),1e-6,"not before it has come round");
        float most=0;
        for(float t=.4f;t<3;t+=.013f){
            float delta=clock(t);
            for(int i=0;i<DiamondRush.PHANTOMS.length;i++){
                float a=DiamondRush.phantom(r,i,delta,look);most=Math.max(most,a);
                assertTrue(a>0&&a<=.6f,"afterimage "+i+" at "+t+": "+a);
                assertTrue(look.showL>=0&&look.showL<=1&&look.showR>=0&&look.showR<=1);
                // one arm strikes out as the other is drawn back: never both shown in full
                assertTrue(look.showL+look.showR<=1.001f);
                float sum=0;for(float w:look.weights)sum+=w;assertEquals(1,sum,1e-4);
            }
        }
        assertTrue(most>.3f);
        clock(r.ends()+.2f);for(int i=0;i<DiamondRush.PHANTOMS.length;i++)assertEquals(0,DiamondRush.phantom(r,i,0,look),1e-6,"gone as it ends");
        assertTrue(DiamondRush.RED>DiamondRush.BLUE&&DiamondRush.BLUE>DiamondRush.GREEN,"pink: "+DiamondRush.RED+", "+DiamondRush.GREEN+", "+DiamondRush.BLUE);
    }
    @Test void itsFistsAreWhereItsStancesPutThem(){
        for(var skin:DiamondSkin.values()){
            var fists=skin.fists();
            for(int s:new int[]{RUSH_L,RUSH_L_HI,RUSH_L_LO}){
                float[] out=fists[s][0],back=fists[s][1];
                assertTrue(out[0]>.85f,skin+" "+NAMES.get(s)+": the left fist out in front, "+out[0]);
                assertTrue(back[0]<out[0]-.4f,NAMES.get(s)+": the right one drawn back");
                // the mirror on the other side
                float[] other=fists[s+3][1];
                assertEquals(out[0],other[0],1e-3);assertEquals(-out[1],other[1],1e-3);assertEquals(out[2],other[2],1e-3);
            }
            assertTrue(fists[RUSH_L_HI][0][2]>fists[RUSH_L][0][2]+.1f&&fists[RUSH_L][0][2]>fists[RUSH_L_LO][0][2]+.1f,"high, middle and low");
            // the fists at a body's face, chest and belly (it floats lower in front): between a block and two up
            for(int s:new int[]{RUSH_L,RUSH_L_HI,RUSH_L_LO})assertTrue(fists[s][0][2]+DiamondRush.RAISE>.9f&&fists[s][0][2]+DiamondRush.RAISE<1.75f,NAMES.get(s)+" at "+(fists[s][0][2]+DiamondRush.RAISE));
            // bigger arms reach further, out from the shoulder
            float[] grown=DiamondRush.grown(skin,RUSH_L,0,DiamondRush.ARMS*(1+DiamondRush.STRETCH));
            assertTrue(grown[0]>fists[RUSH_L][0][0]+.05f);assertEquals(grown[0],DiamondRush.fistReach(skin),1e-6);
            // where its light lands: between its fists at full stretch, in front of it
            float[] mid=DiamondRushFx.middle(skin,DiamondRush.ARMS);
            assertTrue(mid[0]>1&&Math.abs(mid[1])<.05f&&mid[2]>1.2f&&mid[2]<1.7f,"the barrage's front "+java.util.Arrays.toString(mid));
        }
    }
    /** It follows its user as Gold Experience's own look does: the same trailing and swinging bones, the same amounts. */
    @Test void itFollowsItsUserAsGoldExperiencesDoes(){
        var ge=new GoldExperienceLook();var cd=new CrazyDiamondLook();
        ge.trailF=cd.trailF=2.4f;ge.trailS=cd.trailS=-1.1f;ge.lagF=cd.lagF=1.3f;ge.lagS=cd.lagS=.4f;ge.swingF=cd.swingF=6;ge.swingS=cd.swingS=-3;ge.lead=cd.lead=12;
        for(String bone:new String[]{"head","neck","chest","left_leg","right_leg","left_shin","right_shin","left_foot","right_foot","left_arm","right_arm","left_forearm","right_forearm"}){
            float[] a=new float[6],b=new float[6];
            GoldFollow.add(bone,ge,a);GoldFollow.add(bone,cd,b);
            assertArrayEquals(a,b,1e-5f,bone);
        }
        // at rest nothing is added
        float[] p=new float[6];GoldFollow.add("head",new CrazyDiamondLook(),p);assertArrayEquals(new float[6],p,0);
    }
}
