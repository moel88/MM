package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** The Epitaph opening and what it puts on a screen (2.239.0: CrimsonWaveFx, CrimsonEpitaphHud): it runs as far as it takes, and nothing of it jumps from one frame to the next. */
class CrimsonSightTest {
    @Test void theRingRunsAsFarAsItTakes(){
        assertEquals(0,CrimsonWaveFx.reaches(0),1e-6);assertEquals(CrimsonWaveFx.RUNS,CrimsonWaveFx.reaches(KingCrimsonRules.EPITAPH_RANGE),1e-6);
        float before=-1;for(double far=0;far<=8.2;far+=.1){float t=CrimsonWaveFx.reaches(far);assertTrue(t>=before&&t<=CrimsonWaveFx.RUNS+1e-6);before=t;}
        // (as everyone taken is within the last ring before their own future can strike: the first second strikes no one)
        assertTrue(CrimsonWaveFx.RUNS<1&&CrimsonWaveFx.OVER<2);
    }
    @Test void aBlockIsThrownUpOnceAndSmoothly(){
        for(double far:new double[]{0,3,8}){
            double most=0,last=CrimsonWaveFx.lift(far,-.5f);assertEquals(0,last,0);
            for(float u=-.5f;u<.6f;u+=1/240f){
                double h=CrimsonWaveFx.lift(far,u);assertTrue(Math.abs(h-last)<.045,"it jumps at "+u);assertTrue(h>=0&&h<.5);most=Math.max(most,h);last=h;
            }
            assertTrue(most>.15&&most<.4,"a little: "+most);assertEquals(0,last,0,"and back in its place");
        }
    }
    @Test void theEdgesComeStandAndGo(){
        for(int of=0;of<2;of++){
            float last=0;assertEquals(0,CrimsonEpitaphHud.reach(new CrimsonEpitaphHud.Shown(of,0,-1,10)),1e-6);
            for(float t=0;t<=10;t+=1/60f){
                float r=CrimsonEpitaphHud.reach(new CrimsonEpitaphHud.Shown(of,t,-1,10-t));assertTrue(Math.abs(r-last)<(t<CrimsonEpitaphHud.COMES?.4f:.05f),"it jumps at "+t);last=r;
                if(t>1)assertEquals(CrimsonEpitaphHud.REACH[of],r,1e-4,"it stays");
            }
            for(float t=0;t<=CrimsonEpitaphHud.GOES;t+=1/60f){float r=CrimsonEpitaphHud.reach(new CrimsonEpitaphHud.Shown(of,10,t,0));assertTrue(Math.abs(r-last)<.08f,"it jumps as it goes, at "+t);last=r;}
            assertEquals(0,CrimsonEpitaphHud.reach(new CrimsonEpitaphHud.Shown(of,10,CrimsonEpitaphHud.GOES,0)),1e-4);
        }
        // its user reads what is coming: their screen stays clear; one it took has lost theirs
        assertTrue(CrimsonEpitaphHud.SWEEP[0]<.3f&&CrimsonEpitaphHud.REACH[0]<=.12f&&CrimsonEpitaphHud.REACH[1]<=.12f&&CrimsonEpitaphHud.SWEEP[1]<.7f);
        assertEquals(KingCrimsonRules.EPITAPH_LENGTH/20,CrimsonEpitaphHud.LEFT,"a square a second");
    }
}
