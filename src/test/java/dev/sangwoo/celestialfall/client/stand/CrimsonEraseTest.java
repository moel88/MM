package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonErase;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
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
        assertTrue(tip(e,STABS+.06f)<-8,"their chest thrown back as it goes through them");assertTrue(tip(e,1.5f)>1&&tip(e,3)>tip(e,1.5f)&&tip(e,3)<10,"hung up on it, sinking forward a little");
        // the head thrown back at first, and down in the end; limp, their arms hang straight down
        for(float t=0;t<3;t+=.1f){
            assertTrue(writhing(t,1,0).joint[MotionPose.HEAD][0]<5&&writhing(t,.55f,1).joint[MotionPose.HEAD][0]>10,"the head sinks");
            var l=limp(t);assertTrue(l.joint[MotionPose.HEAD][0]>35,"the head down");assertTrue(l.elbow[0]>-16&&l.elbow[1]>-16);
            // (tipped forward as they are, their forearms swing about straight down)
            assertEquals(0,tip(e,3)+l.joint[MotionPose.BODY][0]+l.joint[MotionPose.RIGHT_ARM][0]+l.elbow[0],9);assertEquals(0,tip(e,3)+l.joint[MotionPose.BODY][0]+l.joint[MotionPose.LEFT_ARM][0]+l.elbow[1],9);
        }
        assertTrue(pierced(0).joint[MotionPose.HEAD][0]<-15&&pierced(0).joint[MotionPose.BODY][0]<-10,"flung back");
        assertTrue(torn().joint[MotionPose.RIGHT_ARM][0]<-60,"the arms left ahead as it is torn out");
    }
    /**
     * How far ahead of the middle of whom it holds (blocks) the foremost of their arms and their body are at the height its
     * fist comes out of them at, {@code half} up and down from there: placed as the motion rig places them (MotionRig), tipped
     * as they are on its arm.
     */
    private static double ahead(MotionPose p,float tip,double half){
        float k=(float)Math.PI/180;double belly=CrimsonPunch.belly(1.8),most=-9;
        var torso=new Quaternionf().rotationZYX(p.joint[MotionPose.BODY][2]*k,p.joint[MotionPose.BODY][1]*k,p.joint[MotionPose.BODY][0]*k);
        var hip=new Vector3f(0,12,0).rotate(torso);var body=new Vector3f(p.shift-hip.x,12+p.bob-hip.y,p.lean-hip.z);
        for(int part=0;part<5;part++){
            // the body; each arm's two halves
            int i=(part-1)/2;boolean fore=part>0&&part%2==0;float[] a=i==0?p.joint[MotionPose.RIGHT_ARM]:p.joint[MotionPose.LEFT_ARM];
            for(int n=0;n<9*9*9;n++){
                float x=n%9/8f,y=n/9%9/8f,z=n/81/8f;Vector3f v;
                if(part==0)v=new Vector3f(-4+8*x,12*y,-2+4*z).rotate(torso).add(body);
                else{
                    v=new Vector3f((i==0?-3:-1)+4*x,fore?6*y:-2+6*y,-2+4*z);if(fore)v.rotateX(p.elbow[i]*k).add(0,4,0);
                    v.rotate(new Quaternionf(torso).mul(new Quaternionf().rotationZYX(a[2]*k,a[1]*k,a[0]*k))).add(new Vector3f(i==0?-5:5,2,0).rotate(torso)).add(body);
                }
                // (blocks up from their belly, and ahead of it)
                double up=(24.016-v.y)*.9375/16-belly,fwd=-v.z*.9375/16,c=Math.cos(tip*k),s=Math.sin(tip*k);
                if(Math.abs(up*c-fwd*s)<half)most=Math.max(most,fwd*c+up*s);
            }
        }
        return most;
    }
    /** Filmed through its user's eyes, both their hands were on the arm that stuck out of them, and hid it: nothing of theirs is before its fist now, seen from either side, for as long as it is through them. */
    @Test void itsFistIsSeenOutOfThemFromEitherSide(){
        var e=held(Float.NaN);
        for(float clock:new float[]{0,3.7f,11.2f,58.9f})for(float u=STABS+.03f;u<OUT;u+=FRAME){
            float deep=Math.min(1,Math.max(0,(u-CrimsonMoves.DEEPER-.07f)*1e3f));
            double knuckles=CrimsonMoves.BEYOND+FURTHER*deep,before=ahead(posed(e,u,clock+u,new MotionPose()),tip(e,u),.09);
            assertTrue(knuckles-before>.1+.08*deep,"at "+u+" ("+clock+"): its fist "+knuckles+", their arms and body "+before);
        }
        // (the arm the user asked to stay through them is there to be seen: a fist's length and more past their belly)
        assertTrue(CrimsonMoves.BEYOND>.33&&CrimsonMoves.BEYOND+FURTHER>.45);
    }
    /** Across the screen of a camera at {@code cam} looking {@code yaw} (its middle 0, its edges 1): a point, and half a width of {@code half} blocks there. */
    private static double[] screen(Vec3d cam,float yaw,Vec3d at,double half){
        Vec3d f=Vec3d.fromPolar(0,yaw),d=at.subtract(cam);double far=(d.x*f.x+d.z*f.z)*Math.tan(Math.toRadians(35))*16/9;
        return new double[]{(d.x*-f.z+d.z*f.x)/far,half/far};
    }
    /** Seen from straight behind its user, their own back hid all of it: wherever they stand behind whom it holds, and whichever way has room, their camera shows it beside them. */
    @Test void itsUserSeesItBesideThem(){
        assertTrue(VIEW_LEAST>0&&VIEW_MOST<40&&VIEWS[0][0]<-80&&VIEWS[1][0]>80,"first from beside them");
        for(double[] place:new double[][]{{KingCrimsonRules.BEHIND,KingCrimsonRules.BESIDE},{1.6,.85},{2.4,.6},{1.25,1}})for(int side:new int[]{1,-1})for(float yaw:new float[]{0,70,-160})for(float[] v:VIEWS){
            var e=held(OUT);e.yaw=yaw;e.spot=new Vec3d(40,3,-7);
            Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);e.to=e.spot.subtract(f.multiply(place[0])).subtract(r.multiply(side*place[1]));
            float[] w=way(v,e);
            var s=new dev.sangwoo.celestialfall.combat.OrbitCameraState();s.yaw=w[0];s.pitch=10;var o=s.offset(VIEW_NEAR,w[1]);
            Vec3d cam=e.to.add(o.x(),o.y(),o.z());String how=place[0]+" behind, "+side*v[0]+" degrees";
            // (the stand itself is about .7 behind them, a little to its user's side of their middle)
            double[] user=screen(cam,w[0],e.to,.3),them=screen(cam,w[0],e.spot,.25),fist=screen(cam,w[0],e.spot.add(f.multiply(.45)),0),
                stand=screen(cam,w[0],e.spot.subtract(f.multiply(.72)).subtract(r.multiply(side*.18)),.25);
            assertTrue(Math.abs(them[0]-user[0])>them[1]+user[1],"clear of their back: "+how);
            assertTrue(Math.abs(them[0])<.4&&Math.abs(user[0])<.4&&Math.abs(fist[0])<.4,"all near the middle: "+how);
            // from beside them nothing is before the arm coming out of them, nor before where it goes in
            if(Math.abs(v[0])>=90){
                assertTrue(Math.abs(fist[0]-user[0])>Math.abs(them[0]-user[0])+them[1]*1.4,"what sticks out of them is seen: "+how);
                assertTrue(Math.abs(them[0]-stand[0])>(them[1]+stand[1])*.9,"the stand is not before them: "+how);
            }
        }
    }
    /**
     * Whom it holds may have a stand of their own out (filmed: it floated behind their right shoulder, between their user's
     * camera and King Crimson, and hid the whole of it but the fist): the first way to look has it on the far side of all of
     * them, from wherever its user stands, and its user's own back, nearer now, is still not before any of it.
     */
    @Test void aStandOfTheirsIsNotBeforeIt(){
        for(double[] place:new double[][]{{KingCrimsonRules.BEHIND,KingCrimsonRules.BESIDE},{1.6,.85},{2.4,.6}})for(int side:new int[]{1,-1})for(float yaw:new float[]{0,70,-160}){
            var e=held(OUT);e.yaw=yaw;e.spot=new Vec3d(40,3,-7);
            Vec3d f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x);e.to=e.spot.subtract(f.multiply(place[0])).subtract(r.multiply(side*place[1]));
            Vec3d theirs=e.spot.add(r.multiply(StandPresence.RIGHT)).subtract(f.multiply(StandPresence.BACK)),stand=e.spot.subtract(f.multiply(.72)).subtract(r.multiply(side*.18));
            for(boolean out:new boolean[]{true,false}){
                float[] w=way(tried(0,e,out),e);String how=place[0]+" behind, their user "+(side>0?"left":"right")+", a stand out: "+out;
                var s=new dev.sangwoo.celestialfall.combat.OrbitCameraState();s.yaw=w[0];s.pitch=10;var o=s.offset(near(0,e,out),w[1]);
                Vec3d cam=e.to.add(o.x(),o.y(),o.z()),look=Vec3d.fromPolar(0,w[0]);
                if(out)assertTrue(theirs.subtract(stand).dotProduct(look)>.6&&theirs.subtract(e.spot).dotProduct(look)>.6,"beyond all of them: "+how);
                else assertArrayEquals(VIEWS[0],tried(0,e,false),"as it is without one: "+how);
                double[] user=screen(cam,w[0],e.to,.3),them=screen(cam,w[0],e.spot,.25),fist=screen(cam,w[0],e.spot.add(f.multiply(.45)),0),its=screen(cam,w[0],stand,.25);
                assertTrue(Math.abs(its[0]-user[0])>its[1]+user[1],"its user is not before it: "+how);
                assertTrue(Math.abs(them[0]-its[0])>(them[1]+its[1])*.9&&Math.abs(fist[0]-user[0])>Math.abs(them[0]-user[0])+them[1]*1.4,"it, whom it holds and its fist are side by side: "+how);
                assertTrue(Math.abs(user[0])<.45&&Math.abs(fist[0])<.45,"all near the middle: "+how);
            }
            // every way is still tried, each once
            assertEquals(java.util.Set.of(VIEWS[0],VIEWS[1]),java.util.Set.of(tried(0,e,true),tried(1,e,true)));
            for(int i=2;i<VIEWS.length;i++)assertSame(VIEWS[i],tried(i,e,true));
        }
        assertTrue(VIEW_PAST<VIEW_NEAR);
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
