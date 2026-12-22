package dev.sangwoo.celestialfall.client.stand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sangwoo.celestialfall.stand.CrazyDiamondStance;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Crazy Diamond's idle (2.169.0, user request: "기본 대기모션 만들어줘 원작 참고해서", then "원작 설정을 보고 얘는 이런 대기
 * 자세를 지을거다라고 상상하면서 너가 창작"): Josuke's guardian floating like a heavyweight bodyguard, its fists kept low and
 * ready, breathing deep, its weight shifting, its fists clenching once every two breaths ({@link CrazyDiamondMotion},
 * tools/stand/make_crazy_diamond.py's idle stance).
 */
class CrazyDiamondMotionTest {
    private static JsonObject fists(DiamondSkin skin,String stance)throws Exception{
        try(var in=CrazyDiamondMotionTest.class.getResourceAsStream(skin.fists)){
            assertNotNull(in);return JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject(stance);
        }
    }
    private static double at(JsonObject o,String point,int axis){return o.getAsJsonArray(point).get(axis).getAsDouble();}
    private static float[] pose(CrazyDiamondPoses poses,String bone,int stance,double seconds){
        float[] p=new float[6];poses.pose(bone,stance,stance,1,seconds,p);return p;
    }

    /** At rest its fists are kept low and ready before it: out at its sides, below its shoulders, the right one (its punching hand) higher, before its solar plexus. */
    @Test void itsFistsAreKeptLowAndReadyTheRightAboveTheLeft()throws Exception{
        for(var skin:DiamondSkin.values()){
            var idle=fists(skin,"idle");
            for(var side:new String[]{"left","right"}){
                assertTrue(at(idle,side,2)<-3,side+" fist before it: "+at(idle,side,2));
                assertTrue(Math.abs(at(idle,side,0))>3.5&&Math.abs(at(idle,side,0))<8,side+" fist out at its side: "+at(idle,side,0));
                assertTrue(at(idle,side,1)<at(idle,side+"_shoulder",1)-2,side+" fist below its shoulder");
            }
            assertTrue(at(idle,"right",0)<0&&at(idle,"left",0)>0,"each fist on its own side");
            assertTrue(at(idle,"right",1)>at(idle,"left",1)+3,"its right fist the higher");
        }
    }
    /** However it bobs, nothing of it comes down to the ground: its lowest point in the stance is higher than the float sinks, with room for its legs swinging. */
    @Test void itFloatsClearOfTheGround()throws Exception{
        for(var skin:DiamondSkin.values()){
            double lowest=fists(skin,"idle").get("lowest").getAsDouble();
            assertTrue(lowest-CrazyDiamondMotion.BOB>.3,"its lowest point "+lowest+" units up, its float sinking "+CrazyDiamondMotion.BOB);
        }
    }
    /** It clenches once every two breaths, hardest at the top of the first's breath in, a third as hard at the next, and not at all between; smooth across the two breaths' end. */
    @Test void itClenchesOnceEveryTwoBreathsAtTheTopOfTheBreathIn(){
        double flex=CrazyDiamondMotion.FLEX,breath=CrazyDiamondMotion.BREATH,top=breath/2;
        double best=0,when=-1;
        for(int i=0;i<=(int)(flex*600);i++){double t=i/600.0,c=CrazyDiamondMotion.clench(t);if(c>best){best=c;when=t;}}
        assertEquals(1,best,1e-6,"a full clench");
        assertTrue(Math.abs(when-top)<.3,"at the top of the breath in: "+when);
        assertEquals(1,CrazyDiamondMotion.inhale(top),1e-6,"half a breath on is the top of the breath in");
        assertEquals(.3,CrazyDiamondMotion.clench(top+breath),.02,"the lesser clench on the next breath");
        for(double t:new double[]{0,breath,flex-.01,flex})assertEquals(0,CrazyDiamondMotion.clench(t),1e-6,"no clench at "+t);
        for(int i=0;i<4000;i++){
            double t=i*.0137;
            assertTrue(Math.abs(CrazyDiamondMotion.clench(t+1/60.0)-CrazyDiamondMotion.clench(t))<.05,"it eases in and out at "+t);
        }
    }
    /** Clenching, its forearms curl and its elbows go out, its chest swells and its chin goes down; standing to be looked at it does not clench, float or sway. */
    @Test void aClenchCurlsItsForearmsSwellsItsChestAndLowersItsChin(){
        var poses=new CrazyDiamondPoses();
        double top=CrazyDiamondMotion.BREATH/2,calm=CrazyDiamondMotion.FLEX-.2;
        int idle=CrazyDiamondStance.IDLE;
        // the tremble is a few degrees at most: what is compared is far larger
        for(var side:new String[]{"left","right"}){
            float out=side.equals("right")?1:-1;
            assertTrue(pose(poses,side+"_forearm",idle,top)[0]<pose(poses,side+"_forearm",idle,calm)[0]-3,side+" forearm curls");
            assertTrue(out*(pose(poses,side+"_arm",idle,top)[2]-pose(poses,side+"_arm",idle,calm)[2])>1.5,side+" elbow goes out");
        }
        assertTrue(pose(poses,"chest",idle,top)[0]<pose(poses,"chest",idle,calm)[0]-1.5,"its chest swells back");
        assertTrue(pose(poses,"head",idle,top)[0]>pose(poses,"head",idle,calm)[0]+1,"its chin goes down");
        int stand=CrazyDiamondStance.STAND;
        float[] a=pose(poses,"root",stand,top),b=pose(poses,"root",stand,calm);
        for(int i=0;i<6;i++)assertEquals(a[i],b[i],1e-4,"standing still it does not float or sway");
        assertEquals(pose(poses,"right_forearm",stand,top)[0],pose(poses,"right_forearm",stand,calm)[0],1e-4,"nor clench");
    }
    /** Every bone moves smoothly at 60 frames a second through two whole cycles, the clench and its tremble too: under a degree and a tenth of a unit a frame. */
    @Test void itsIdleIsSmoothFrameToFrame(){
        for(var skin:DiamondSkin.values()){
            var poses=new CrazyDiamondPoses(skin);
            for(var bone:new String[]{"root","hips","torso","chest","neck","head","right_arm","right_forearm","right_hand","left_arm","left_forearm","left_hand","right_leg","right_shin","right_foot","left_leg","left_shin","left_foot"}){
                float[] last=null;
                for(int frame=0;frame<=(int)(CrazyDiamondMotion.FLEX*2*60);frame++){
                    float[] p=pose(poses,bone,CrazyDiamondStance.IDLE,frame/60.0);
                    if(last!=null){
                        assertTrue(GoldRushTest.turn(last,p)<1,bone+" turns "+GoldRushTest.turn(last,p)+" degrees in a frame at "+frame);
                        for(int i=3;i<6;i++)assertTrue(Math.abs(p[i]-last[i])<.1f,bone+" moves "+(p[i]-last[i])+" in a frame at "+frame);
                    }
                    last=p;
                }
            }
        }
    }
}
