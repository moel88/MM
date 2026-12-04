package dev.sangwoo.celestialfall.client.vfx;

import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Things thrown (2.167.0): a spark never goes through the floor; it moves on smoothly from one frame to the next at any
 * frame rate (no jump, even as it bounces: its place is found from its age alone); each bounce rises less high than the
 * one before; it comes to rest on the floor and stays there; with hardly any air it flies as a thrown stone does; an
 * ember (its weight below 0) rises and never meets a floor.
 */
class FxTossTest {
    static FxToss spark(int k){
        double az=k*2.39996,el=-.2+.9*((k*7)%11)/10.0,speed=4+((k*13)%9);
        Vec3d v=new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az)).multiply(speed);
        return FxToss.over(new Vec3d(0,1.4,0),v,3,17,0.03,.36,.6);
    }

    @Test void aSparkNeverGoesThroughTheFloor(){
        for(int k=0;k<60;k++){
            var s=spark(k);
            for(double t=0;t<1.5;t+=1/240.0)assertTrue(s.at(t)[1]>=s.floor()-1e-9,"spark "+k+" at "+t+": "+s.at(t)[1]);
        }
    }
    @Test void itMovesOnSmoothlyFromFrameToFrame(){
        for(int k=0;k<60;k++){
            var s=spark(k);double[] last=s.at(0);
            for(double t=1/240.0;t<1.5;t+=1/240.0){
                double[] q=s.at(t);
                double step=Math.sqrt(Math.pow(q[0]-last[0],2)+Math.pow(q[1]-last[1],2)+Math.pow(q[2]-last[2],2));
                double fastest=Math.max(Math.sqrt(q[3]*q[3]+q[4]*q[4]+q[5]*q[5]),Math.sqrt(last[3]*last[3]+last[4]*last[4]+last[5]*last[5]));
                // no further than it could go at its speed (a little more for the turn at a bounce), never a jump
                assertTrue(step<=fastest/240*1.2+1e-6,"spark "+k+" at "+t+" stepped "+step+" at "+fastest+" a second");
                last=q;
            }
        }
    }
    @Test void eachBounceRisesLessHighThanTheOneBefore(){
        var s=FxToss.over(new Vec3d(0,2,0),new Vec3d(3,6,0),1.5,17,0,.5,.7);
        double top=0,lastTop=Double.MAX_VALUE;int hits=0,bounces=0;
        for(double t=0;t<3;t+=1/480.0){
            double[] q=s.at(t);
            if((int)q[6]!=hits){
                if(hits>0){assertTrue(top<lastTop,"bounce "+hits+" rose "+top+" after "+lastTop);lastTop=top;bounces++;}
                hits=(int)q[6];top=0;
            }
            top=Math.max(top,q[1]);
        }
        assertTrue(bounces>=1,"it bounced: "+bounces);
    }
    @Test void itComesToRestOnTheFloorAndStays(){
        for(int k=0;k<20;k++){
            var s=spark(k);double[] q=s.at(3);
            assertEquals(1,q[7],"spark "+k+" lies on the floor");
            assertEquals(s.floor(),q[1],1e-9);
            assertTrue(Math.hypot(q[3],q[5])<.01,"spark "+k+" has stopped");
            double[] later=s.at(4);
            assertEquals(q[0],later[0],1e-3);assertEquals(q[2],later[2],1e-3);
        }
    }
    @Test void withHardlyAnyAirItFliesAsAThrownStoneDoes(){
        var s=FxToss.free(new Vec3d(1,2,3),new Vec3d(2,5,-1),1e-6,10);
        for(double t=0;t<1.2;t+=.1){
            double[] q=s.at(t);
            assertEquals(1+2*t,q[0],1e-3);assertEquals(2+5*t-5*t*t,q[1],1e-3);assertEquals(3-t,q[2],1e-3);
        }
    }
    @Test void anEmberRisesAndMeetsNoFloor(){
        var e=FxToss.free(new Vec3d(0,1,0),new Vec3d(1,-.5,0),2.4,-1.3);
        double[] q=e.at(2);
        assertTrue(q[1]>1,"it rises: "+q[1]);
        assertEquals(0,q[6]);
    }
}
