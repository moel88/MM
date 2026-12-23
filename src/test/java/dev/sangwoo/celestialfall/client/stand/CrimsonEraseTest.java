package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonErase;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonErase.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's R held as it is drawn (2.235.0, user request: "R홀드는 시간이 날아가고 적의 뒤로 순식간에 이동해서 적의 배에 손을 넣고
 * 뚫은 상태에서 3초동안 넣고 빼버려 이것도 출혈데미지가 있어"): there behind them in one frame as time jumps, its arm through the
 * middle of their belly for the user's three seconds, waiting for the server's word that it is out; nothing else jumps.
 */
class CrimsonEraseTest {
    private static final float FRAME=1/60f,STABS=CrimsonMoves.STABS,OUT=CrimsonMoves.OUT;
    /** One that jumped {@link KingCrimsonRules#ERASE_JUMP} after its press, its arm through them (and out again at {@code torn}, NaN: not yet). */
    private static Erase held(float torn){
        var e=new Erase(0,0,0,5);e.jumpAt=KingCrimsonRules.ERASE_JUMP/20.0;e.spot=e.from=e.to=Vec3d.ZERO;e.stabbedAt=STABS;e.tornAt=torn;return e;
    }

    @Test void itsArmStaysThroughThemForTheThreeSecondsAndUntilTheWord(){
        assertEquals(3,OUT-STABS,1e-6);
        assertEquals(.5f,into(.5f,Float.NaN),0);assertEquals(OUT,into(OUT+1.5f,Float.NaN),0,"it waits with its arm in them");
        // the word that it is out as it was due: its track goes on from there
        assertEquals(OUT+.2f,into(OUT+.2f,OUT),1e-5);assertEquals(OUT+.2f,into(OUT+.9f,OUT+.7f),1e-5,"however late");
        // sooner than that (its user struck): what is left goes by at once, but never in one step
        for(float torn:new float[]{.4f,1.5f,3f,OUT}){
            float last=into(torn,torn);
            for(float u=torn;u<torn+2;u+=FRAME){float i=into(u,torn);assertTrue(i>=last-1e-5,"back at "+u);last=i;}
            assertTrue(into(torn+HURRIED,torn)>=OUT-1e-4,"out within "+HURRIED+" s of "+torn);
        }
    }
    @Test void itIsBehindThemAsTimeJumpsAndBackAtTheEnd(){
        for(float torn:new float[]{Float.NaN,OUT,1.2f}){
            var e=held(torn);assertEquals(1,engage(e,0),1e-6,"there at once");assertEquals(1,has(e,0),1e-6);
            float last=1,had=1;
            for(float u=0;u<6;u+=FRAME){
                float g=engage(e,u),h=has(e,u);assertTrue(Math.abs(g-last)<.09&&Math.abs(h-had)<.12,"a jump back at "+u);last=g;had=h;
                if(g>0||h>0)assertTrue(shows(e,1+u,u),"its body gone at "+u);
            }
            if(Float.isNaN(torn))assertEquals(1,last,0,"until the word that its arm is out");else{assertEquals(0,last,0);assertEquals(0,had,0);}
        }
        // over before its arm was in anyone (whom it was for dead, or gone): it lets go where it is
        var e=new Erase(0,0,0,5);e.jumpAt=.45;e.overAt=.5f;
        assertEquals(1,engage(e,.05f),1e-4);assertEquals(0,engage(e,.05f+CUT_BACK),1e-6);assertFalse(shows(e,1,.06f+CUT_BACK));
        // and before time jumped: it never leaves its user's side
        var cut=new Erase(0,0,0,5);cut.overAt=.2f;assertTrue(shows(cut,.2f+CUT-.01f,Float.NaN)&&!shows(cut,.2f+CUT+.01f,Float.NaN));
    }
    @Test void itStandsWhereItsArmIsThroughTheirMiddle(){
        for(double height:new double[]{1.8,1.95}){
            float[] h=hips(1,(float)height),arm=CrimsonMoves.through(KingCrimsonStance.HELD);
            assertEquals(0,h[0]+arm[0],1e-5);assertEquals(0,h[1]+arm[1],1e-5);assertEquals(CrimsonPunch.belly(height),h[2]+arm[2],1e-5);
            assertTrue(h[0]<-.5&&h[0]>-1,"right behind them: "+h[0]);
            // driven in, further through them and nearer to them
            float[] deep=hips(CrimsonMoves.DEEPER+.4f,(float)height);assertTrue(deep[0]>h[0]+.03,"nearer: "+deep[0]);
        }
        float[] last=hips(0,1.8f);
        for(float u=0;u<CrimsonMoves.REST;u+=FRAME){float[] h=hips(u,1.8f);for(int i=0;i<3;i++)assertTrue(Math.abs(h[i]-last[i])<.07,"at "+u);last=h;}
        // whom it holds is up off their feet, a quarter of a block or more, within a fifth of a second, until it lets go
        var e=held(OUT);
        assertEquals(0,place(e,STABS).y,1e-6);assertEquals(KingCrimsonRules.LIFT,place(e,STABS+KingCrimsonRules.LIFT_TICKS/20f+.01f).y,1e-5);
        assertEquals(KingCrimsonRules.LIFT,place(e,OUT-.01f).y,1e-5);assertTrue(KingCrimsonRules.LIFT>=.25);
        double y=0;for(float u=0;u<OUT;u+=FRAME){double n=place(e,u).y;assertTrue(Math.abs(n-y)<.11,"at "+u);y=n;}
    }
    @Test void theyAreJerkedAndHangOnIt(){
        for(float torn:new float[]{OUT,.9f}){
            var e=held(torn);float last=0;
            assertEquals(0,tip(e,0),0);
            for(float u=0;u<torn+1;u+=FRAME){float t=tip(e,u);assertTrue(Math.abs(t-last)<7,"from "+last+" to "+t+" at "+u);last=t;}
            assertEquals(0,last,1e-4,"upright again");
        }
        var e=held(OUT);
        assertTrue(tip(e,STABS+.06f)<-8,"their chest thrown back as it goes through them");assertTrue(tip(e,1.5f)>8,"hanging over it");
        // both hands at the arm that sticks out of them (bent in to it); limp, they hang straight down
        for(float t=0;t<3;t+=.1f){
            var c=clutching(t,1);assertTrue(c.elbow[0]<-60&&c.elbow[1]<-80);assertTrue(c.joint[MotionPose.RIGHT_ARM][1]<-35&&c.joint[MotionPose.LEFT_ARM][1]>35,"across to the arm");
            var l=limp(t);assertTrue(l.joint[MotionPose.HEAD][0]>35,"the head down");assertTrue(l.elbow[0]>-16&&l.elbow[1]>-16);
            // (as far as they are bowed over it, so far their arms hang back from their chest)
            assertEquals(0,l.joint[MotionPose.BODY][0]+l.joint[MotionPose.RIGHT_ARM][0]+6,8);
        }
        assertTrue(pierced(0).joint[MotionPose.HEAD][0]<-25&&pierced(0).joint[MotionPose.BODY][0]<-10,"flung back");
        assertTrue(torn().joint[MotionPose.RIGHT_ARM][0]<-60,"the arms left ahead as it is torn out");
    }
    /** Across the screen of a camera at {@code cam} looking {@code yaw} (its middle 0, its edges 1): a point, and half a width of {@code half} blocks there. */
    private static double[] screen(Vec3d cam,float yaw,Vec3d at,double half){
        Vec3d f=Vec3d.fromPolar(0,yaw),d=at.subtract(cam);double far=(d.x*f.x+d.z*f.z)*Math.tan(Math.toRadians(35))*16/9;
        return new double[]{(d.x*-f.z+d.z*f.x)/far,half/far};
    }
    /** Seen from straight behind its user, their own back hid all of it: wherever they stand behind whom it holds, and whichever way has room, their camera shows it beside them. */
    @Test void itsUserSeesItBesideThem(){
        assertTrue(VIEW_LEAST>0&&VIEW_MOST<40&&VIEWS[0][0]<-35,"first from the side its arm is on");
        for(double[] place:new double[][]{{KingCrimsonRules.BEHIND,KingCrimsonRules.BESIDE},{1.6,.85},{2.4,.6},{1.25,1}})for(int side:new int[]{1,-1})for(float yaw:new float[]{0,70,-160})for(float[] v:VIEWS){
            var e=held(OUT);e.yaw=yaw;e.spot=new Vec3d(40,3,-7);
            Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);e.to=e.spot.subtract(f.multiply(place[0])).subtract(r.multiply(side*place[1]));
            float[] w=way(v,e);
            var s=new dev.sangwoo.celestialfall.combat.OrbitCameraState();s.yaw=w[0];s.pitch=13;var o=s.offset(dev.sangwoo.celestialfall.combat.OrbitCameraState.DEFAULT_DISTANCE,w[1]);
            Vec3d cam=e.to.add(o.x(),o.y(),o.z());String how=place[0]+" behind, "+side*v[0]+" degrees";
            double[] user=screen(cam,w[0],e.to,.3),them=screen(cam,w[0],e.spot,.25),fist=screen(cam,w[0],e.spot.add(f.multiply(.45)),0);
            assertTrue(Math.abs(them[0]-user[0])>them[1]+user[1],"clear of their back: "+how);
            assertTrue(Math.abs(them[0])<.2&&Math.abs(user[0])<.2,"both near the middle: "+how);
            // from the side the arm comes out of them past their own body
            if(Math.abs(v[0])>=50)assertTrue(Math.abs(fist[0]-user[0])>Math.abs(them[0]-user[0])+them[1]*.5,"what sticks out of them is seen: "+how);
        }
    }
    /** Its clock breaks as time jumps, whenever that is: waiting at the last moment for the word of it. */
    @Test void theClockAtItsWaistWaitsForTheJump(){
        var e=new Erase(0,0,0,5);
        for(float t=0;t<1;t+=FRAME){float c=e.cut(StoneRushTest.clock(t));assertTrue(c<0&&c>=-.5f-1e-5,"at "+t+": "+c);}
        e.jumpAt=1;assertEquals(.25f,e.cut(StoneRushTest.clock(1.25f)),1e-4);
        e.undone=true;assertEquals(KingCrimsonLook.NEVER,e.cut(0),0);
        StandRush.ticks=0;
    }
    @Test void itsUserBeginsItAtOnceAndEveryoneIsPutWhereTimeLeftThem()throws Exception{
        var code=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/CrimsonErase.java"));
        // (2.235.0's first look in the game: the word that its own had begun, at the very tick of its press, was not taken as its own's, and it was taken back)
        assertTrue(code.indexOf("PREDICTION.began(w.start")<code.indexOf("if(e==null||!e.is(w.start))"),"its own is asked for first");
        // from one frame to the next, not sliding there; never whom the time was erased for by the picture of it
        assertTrue(code.contains("put(user,e.to,e.lookYaw,e.lookPitch,true)")&&code.contains("put(l,e.spot,e.yaw,l.getPitch(),false)"));
        assertEquals(6,java.util.Set.of(KingCrimsonErase.ERASING,KingCrimsonErase.JUMPED,KingCrimsonErase.STABBED,KingCrimsonErase.TORN,KingCrimsonErase.OVER,KingCrimsonErase.TOLD).size());
    }
    /** The recording of time going (the user's clip's own): short, one channel, loudest where time jumps. */
    @Test void itsSoundBurstsAsTimeJumps()throws Exception{
        var file=StandArrowSoundsTest.ogg(TIME);assertTrue(Files.exists(file));assertTrue(StandArrowSoundsTest.sounds().has(TIME));
        float seconds=StandArrowSoundsTest.seconds(file);assertEquals(.685f,seconds,.01f);
        assertEquals(KingCrimsonRules.ERASE_JUMP/20f+.03f,TIME_FROM+TIME_BURST,1e-6);assertTrue(TIME_BURST<seconds*.5f);
    }
}
