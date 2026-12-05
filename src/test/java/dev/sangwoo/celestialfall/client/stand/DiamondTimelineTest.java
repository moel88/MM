package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.stand.CrazyDiamondLook;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import org.junit.jupiter.api.Test;

/** Crazy Diamond coming out of its user and going back (2.170.0, Q): every value a smooth function of the seconds since Q. */
class DiamondTimelineTest {
    private static float sum(CrazyDiamondLook l){float s=0;for(float w:l.weights)s+=w;return s;}
    /** It starts inside its user, curled up and unseen; opens into its pose ("도라!"); and ends floating at rest beside them. */
    @Test void itComesOutCurledOpensIntoThePoseAndSettles(){
        var l=new CrazyDiamondLook();
        DiamondTimeline.summon(0,l);
        assertEquals(0,l.out,1e-5);assertEquals(0,l.alpha,1e-5);assertEquals(0,l.glow,1e-5);assertEquals(1,l.weights[CrazyDiamondStance.SUMMON],1e-5);
        DiamondTimeline.summon(DiamondTimeline.EMERGE,l);
        assertEquals(1,l.out,1e-4,"out of the body");assertEquals(1,l.alpha,1e-4,"solid");
        DiamondTimeline.summon((DiamondTimeline.POSED+DiamondTimeline.HOLD)/2,l);
        assertEquals(1,l.weights[CrazyDiamondStance.HERO],1e-4,"the pose held");assertEquals(1,l.scale,.01);
        DiamondTimeline.summon(DiamondTimeline.SETTLED,l);
        assertEquals(1,l.weights[CrazyDiamondStance.IDLE],1e-4,"at rest");assertEquals(1,l.glow,1e-4,"its aura steady");
        assertEquals(0,l.weights[CrazyDiamondStance.STAND],0,"never the stance for looking at the model");
        assertEquals(0,l.fighting(),0,"none of its fighting stances");
        // Star Platinum's and Gold Experience's times
        assertEquals(StandTimeline.SETTLED,DiamondTimeline.SETTLED,0);assertEquals(StandTimeline.GONE,DiamondTimeline.GONE,0);
    }
    /** Its aura flares past full as it opens into the pose and comes back to full. */
    @Test void itsAuraFlaresAsItOpens(){
        var l=new CrazyDiamondLook();float most=0;
        for(float t=0;t<2;t+=1/60f){DiamondTimeline.summon(t,l);most=Math.max(most,l.glow);assertTrue(l.glow<=1.91f);}
        assertTrue(most>1.5f,"flare "+most);
    }
    /** Nothing jumps between two frames at 60 fps, coming out or going back; its stances always make up one whole. */
    @Test void nothingJumpsInAFrame(){
        var l=new CrazyDiamondLook();var last=new CrazyDiamondLook();var from=new CrazyDiamondLook();
        for(boolean out:new boolean[]{true,false}){
            DiamondTimeline.summon(3,from);
            for(int f=0;f<=180;f++){
                float t=f/60f;DiamondTimeline.at(out,t,out?null:from,l);
                assertEquals(1,sum(l),1e-3,"stances at "+t);
                if(f>0){
                    assertTrue(Math.abs(l.out-last.out)<.2f,"out jumps at "+t);assertTrue(Math.abs(l.alpha-last.alpha)<.25f,"alpha jumps at "+t);
                    assertTrue(Math.abs(l.scale-last.scale)<.06f,"size jumps at "+t);assertTrue(Math.abs(l.glow-last.glow)<.3f,"glow jumps at "+t);
                    for(int i=0;i<l.weights.length;i++)assertTrue(Math.abs(l.weights[i]-last.weights[i])<.2f,"stance "+i+" jumps at "+t);
                }
                last.set(l);
            }
        }
    }
    /** Sent back it curls up, is drawn into its user and is gone in GONE; from the look it had (its rush's bigger arms back to their size). */
    @Test void sentBackItCurlsUpAndIsGone(){
        var from=new CrazyDiamondLook();DiamondTimeline.summon(3,from);from.armL=from.armR=1.25f;
        var l=new CrazyDiamondLook();
        DiamondTimeline.dismiss(0,from,l);
        assertEquals(1,l.out,1e-4);assertEquals(1,l.alpha,1e-4);assertEquals(1,l.weights[CrazyDiamondStance.IDLE],1e-4);assertEquals(1.25f,l.armL,1e-4);
        DiamondTimeline.dismiss(DiamondTimeline.GONE,from,l);
        assertEquals(0,l.out,1e-4);assertEquals(0,l.alpha,1e-4);assertEquals(0,l.glow,1e-4);assertEquals(1,l.weights[CrazyDiamondStance.SUMMON],1e-4);
        assertEquals(1,l.armL,1e-4,"its arms back to their size");
        assertTrue(DiamondTimeline.gone(DiamondTimeline.GONE));assertFalse(DiamondTimeline.gone(DiamondTimeline.GONE-.01f));
    }
    /** Q again while it goes back: it takes over from the look it had got to, with no jump on the first frame. */
    @Test void broughtOutAgainItTakesOverFromWhereItWas(){
        var rest=new CrazyDiamondLook();DiamondTimeline.summon(3,rest);
        var mid=new CrazyDiamondLook();DiamondTimeline.dismiss(.15f,rest,mid);
        var l=new CrazyDiamondLook();DiamondTimeline.at(true,0,mid,l);
        assertEquals(mid.out,l.out,1e-4);assertEquals(mid.alpha,l.alpha,1e-4);assertEquals(mid.scale,l.scale,1e-4);
        DiamondTimeline.at(true,DiamondTimeline.CATCH,mid,l);var plain=new CrazyDiamondLook();DiamondTimeline.summon(DiamondTimeline.CATCH,plain);
        assertEquals(plain.out,l.out,1e-4,"taken over by CATCH");
    }
    /** The stances weighed together (its own movement at rest on as it settles) move no bone further in a frame than turning between them would. */
    @Test void theStancesBlendWithoutAJump()throws Exception{
        var poses=new CrazyDiamondPoses();var l=new CrazyDiamondLook();
        float[] p=new float[6],last=new float[6];
        for(String bone:DiamondRushTest.bones()){
            for(boolean out:new boolean[]{true,false}){
                var from=new CrazyDiamondLook();DiamondTimeline.summon(3,from);
                for(int f=0;f<=150;f++){
                    float t=f/60f;DiamondTimeline.at(out,t,out?null:from,l);poses.blend(bone,l,t,p);
                    if(f>0)assertTrue(DiamondRushTest.turn(last,p)<30,bone+" turns "+DiamondRushTest.turn(last,p)+" degrees in a frame at "+t+(out?" coming out":" going back"));
                    System.arraycopy(p,0,last,0,6);
                }
            }
        }
    }
}
