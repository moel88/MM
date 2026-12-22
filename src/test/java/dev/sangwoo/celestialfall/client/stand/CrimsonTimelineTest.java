package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonStance.*;
import static org.junit.jupiter.api.Assertions.*;

/** (2.232.0) King Crimson coming out: curled up, out of its shell into the emperor's pose, and to rest. */
class CrimsonTimelineTest {
    private static KingCrimsonLook at(double t){return CrimsonTimeline.summon((float)t,new KingCrimsonLook());}

    @Test void itComesOutCurledUpOpensAndSettles(){
        assertEquals(0,at(0).alpha,1e-6);assertEquals(1,at(0).weights[SUMMON],1e-6);
        assertEquals(1,at(CrimsonTimeline.FADE).alpha,1e-6);
        for(double t=CrimsonTimeline.POSED;t<=CrimsonTimeline.HOLD;t+=.05)assertEquals(1,at(t).weights[HERO],1e-4,"the emperor at "+t);
        var end=at(CrimsonTimeline.SETTLED);
        assertEquals(1,end.weights[IDLE],1e-6,"at rest");assertEquals(1,end.scale,1e-3);assertEquals(1,end.alpha,0);
        for(double t=0;t<3;t+=1/60.0){float s=0;for(float w:at(t).weights){assertTrue(w>=0);s+=w;}assertEquals(1,s,1e-5,"its stances at "+t);assertTrue(at(t).scale<1.1);}
    }
    /** Its shell is whole as it begins to open, and crumbles once it has. */
    @Test void itsShellIsWholeAsItOpensAndCrumbles(){
        assertEquals(0,CrimsonTimeline.shell(CrimsonTimeline.SHELL),0);assertEquals(1,CrimsonTimeline.shell(CrimsonTimeline.BURST),1e-3);
        assertTrue(CrimsonTimeline.shell(.4f)<.95&&CrimsonTimeline.shell(.4f)>.4);assertEquals(0,CrimsonTimeline.shell(CrimsonTimeline.CRUMBLED),0);
        assertTrue(CrimsonTimeline.CRUMBLED<CrimsonTimeline.HOLD,"long before it moves again");
    }
    /** Every bone turns smoothly out of the curl into its pose and to rest, at 60 fps. */
    @Test void itsBonesTurnSmoothlyAsItOpens(){
        var poses=new KingCrimsonPoses();
        for(var b:CrimsonRig.BONES){
            float[] last=null;
            for(int f=0;f<=60*3;f++){
                float[] p=new float[6];poses.pose(b.name(),at(f/60.0),f/60.0,p);
                if(last!=null)assertTrue(GoldRushTest.turn(last,p)<14,b.name()+" turns "+GoldRushTest.turn(last,p)+" degrees in a frame at "+f/60.0);
                last=p;
            }
        }
    }
    /** (2.234.0) Its aura flares up as it bursts into its pose, and is as at rest before it moves again. */
    @Test void itsAuraFlaresAsItBursts(){
        assertEquals(0,CrimsonTimeline.flare(0),0);assertEquals(0,CrimsonTimeline.flare(CrimsonTimeline.BURST),1e-6);
        float most=0,last=0;
        for(int f=0;f<=60*3;f++){float now=CrimsonTimeline.flare(f/60f);assertTrue(now>=0&&now<=1&&Math.abs(now-last)<.2f,"by "+(now-last)+" in a frame at "+f/60f);most=Math.max(most,now);last=now;}
        assertTrue(most>.75f,"it burns "+most);assertEquals(0,CrimsonTimeline.flare(CrimsonTimeline.HOLD),1e-3);
    }
}
