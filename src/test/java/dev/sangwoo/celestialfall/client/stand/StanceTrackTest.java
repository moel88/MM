package dev.sangwoo.celestialfall.client.stand;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** (2.232.0) A movement through stances as one curve (StanceTrack). */
class StanceTrackTest {
    /** Home, a stance with its arm turned and its body up, one turned on, and one nearly half a turn further. */
    private static final List<Map<String,float[]>> STANCES=List.of(
        Map.of("hips",new float[]{0,0,0,0,1,0},"right_arm",new float[]{10,0,0,0,0,0}),
        Map.of("hips",new float[]{0,0,0,0,3,0},"right_arm",new float[]{50,0,0,0,0,0}),
        Map.of("hips",new float[]{0,0,0,0,4,0},"right_arm",new float[]{90,0,0,0,0,0},"right_hand",new float[]{0,20,0,0,0,0}),
        Map.of("hips",new float[]{0,0,0,0,4,0},"right_arm",new float[]{-150,0,0,0,0,0}));
    private static StanceTrack.Key k(float at,int stance,float share,float lag){return new StanceTrack.Key(at,stance,share,lag);}
    private static double[] at(StanceTrack t,String bone,double u){double[] v=new double[6];t.at(bone,(float)u,v);return v;}
    private static double degrees(double[] v){return Math.toDegrees(v[0]);}

    /** It is in each stance when its key says, as far as it says, the far end of it later, and home before and after. */
    @Test void itIsInEachStanceWhenItsKeySays(){
        var t=new StanceTrack(STANCES,0,List.of(k(0,0,1,0),k(1,1,1,.1f),k(2,2,1.05f,.1f),k(4,0,1,.2f)));
        assertArrayEquals(new double[6],at(t,"hips",0),1e-9);assertArrayEquals(new double[6],at(t,"right_arm",-1),1e-9);
        assertEquals(2,at(t,"hips",1)[4],1e-6);assertEquals(3*1.05,at(t,"hips",2)[4],1e-6);assertEquals(0,at(t,"hips",4)[4],1e-6);
        // the arm a step out: a tenth of a second later at each
        assertEquals(40,Math.abs(degrees(at(t,"right_arm",1.1))),1e-3);assertEquals(80*1.05,Math.abs(degrees(at(t,"right_arm",2.1))),1e-3);assertEquals(0,degrees(at(t,"right_arm",4.2)),1e-3);
        assertEquals(4.4,t.end(),1e-6);
        // a bone only one of its stances turns goes there and back; one none turns stays
        assertEquals(20*1.05,Math.toDegrees(Math.abs(at(t,"right_hand",2.2)[1])),1e-3);assertArrayEquals(new double[6],at(t,"left_shin",2),1e-9);
    }
    /** Between two keys it goes one way only, past neither; it comes to rest where it turns back, and never stops or breaks where it goes through. */
    @Test void itsCurveHasNoCornerAndPassesNoKey(){
        var t=new StanceTrack(STANCES,0,List.of(k(0,0,1,0),k(1,1,1,.1f),k(2,2,1,.1f),k(3.2f,2,1,.1f),k(4,0,1,.2f)));
        double last=0,speed=0;double step=1e-3;
        for(int i=1;i<=4400;i++){
            double v=Math.abs(degrees(at(t,"right_arm",i*step))),now=(v-last)/step;
            if(i*step<2.1)assertTrue(v>=last-1e-6,"out one way: "+i*step);
            else if(i*step>3.3)assertTrue(v<=last+1e-6,"and back one way: "+i*step);
            else assertEquals(80,v,1e-3,"held between");
            assertTrue(Math.abs(now-speed)<1.5,"no corner at "+i*step+": from "+speed+" to "+now+" degrees a second");
            last=v;speed=now;
        }
        double through=(Math.abs(degrees(at(t,"right_arm",1.101)))-Math.abs(degrees(at(t,"right_arm",1.099))))/.002;
        assertTrue(through>30,"it goes through the stance between without stopping: "+through+" degrees a second");
    }
    /** A stance more than half a turn on from the one before it (100 degrees the short way from home) is come to by the way that is nearer where it was. */
    @Test void itNeverTurnsTheLongWayBetweenTwoStances(){
        var t=new StanceTrack(STANCES,0,List.of(k(0,0,1,0),k(1,2,1,0),k(2,3,1,0),k(4,0,1,0)));
        double[] last=at(t,"right_arm",0);
        for(int i=1;i<=240;i++){double[] v=at(t,"right_arm",i/60.0);assertTrue(Math.abs(degrees(v)-degrees(last))<6,"a jump at "+i/60.0+": "+degrees(last)+" to "+degrees(v));last=v;}
    }
    /** A turn from one turn to another, taken on from the first, is the second; halfway it is as far from both. */
    @Test void aTurnTakenOnIsTheOther(){
        double[] a=StarPlatinumPoses.quat(30,-50,20,new double[4]),b=StarPlatinumPoses.quat(-70,80,-10,new double[4]);
        double[] r=StanceTrack.turn(a,b),q=a.clone();StanceTrack.turned(q,r,1);
        assertEquals(1,Math.abs(q[0]*b[0]+q[1]*b[1]+q[2]*b[2]+q[3]*b[3]),1e-9);
        double[] h=a.clone();StanceTrack.turned(h,r,.5);
        assertEquals(Math.abs(h[0]*a[0]+h[1]*a[1]+h[2]*a[2]+h[3]*a[3]),Math.abs(h[0]*b[0]+h[1]*b[1]+h[2]*b[2]+h[3]*b[3]),1e-9);
    }
    /** Keys a far bone would reach out of turn are refused. */
    @Test void keysOutOfTurnAreRefused(){
        assertThrows(IllegalArgumentException.class,()->new StanceTrack(STANCES,0,List.of(k(0,0,1,0),k(1,1,1,.4f),k(1.2f,2,1,0),k(4,0,1,0))));
    }
}
