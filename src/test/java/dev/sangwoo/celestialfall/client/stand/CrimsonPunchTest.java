package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonLook;
import dev.sangwoo.celestialfall.stand.KingCrimsonPunch;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonPunch.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's R tapped as it is drawn (2.235.0, user request: "그냥 R을 누르면 적에게 강펀치를 날리고 배가 동그라미 모양으로 뚫려
 * 그리고 출혈"): on the server's beat its arm is through the very middle of whom it strikes, wherever they stand; it stands to
 * its user's right front and strikes in across their line, so that its user's back does not hide it from the game's camera;
 * nothing jumps at 60 fps; they fold over its arm and fly off it.
 */
class CrimsonPunchTest {
    private static final float FRAME=1/60f;
    private static Punch punch(){return new Punch(0,0,0,30,Float.NaN,9);}
    /** Where the point of its arm that is to be in their middle is ({ahead of its user, to their right, up from its feet}), as it stands {@code t} seconds in for one {@code far} off. */
    private static double[] point(float t,float far,double up,double height){
        float[] at=stands(t,far,up,height),on=CrimsonMoves.through(KingCrimsonStance.THROUGH);
        double c=Math.cos(Math.toRadians(across(far))),s=Math.sin(Math.toRadians(across(far)));
        // (it faces that much to the left of its user's line)
        return new double[]{at[0]+c*on[0]+s*on[1],at[1]-s*on[0]+c*on[1],StandPresence.UP+at[2]+on[2]};
    }

    @Test void itsArmIsThroughTheVeryMiddleOfThemWhereverTheyStand(){
        for(float far=.7f;far<=6;far+=.35f)for(double up:new double[]{-.3,0,.5,1})for(double height:new double[]{1.8,1.95}){
            double[] p=point(CrimsonMoves.THRU+.08f,far,up,height);
            assertEquals(far,p[0],.02,"as far ahead as they are, "+far);assertEquals(0,p[1],.02,"on its user's line, "+far);
            assertEquals(up+belly(height),p[2],.02,"at their belly's middle, "+up);
        }
        // the blow lands on the server's beat; by then most of the lunge is behind it
        assertEquals(KingCrimsonRules.PUNCH_CONTACT/20f,CrimsonMoves.MEETS,0);assertTrue(lunged(CrimsonMoves.MEETS)>.85f,"lunged "+lunged(CrimsonMoves.MEETS));
        assertEquals(0,lunged(CrimsonMoves.GOES-.01f),1e-6,"not before it goes");
        // someone too high or too low for it is met as near as its hips may go (never up out of sight, nor down into the ground)
        assertEquals(HIGH,stands(2,3,9,1.8)[2],1e-6);assertEquals(DOWN,stands(2,3,-9,1.8)[2],1e-6);
        assertEquals(KingCrimsonRules.PUNCH_THROWS/20f,CrimsonMoves.LEAVES-CrimsonMoves.MEETS,.02,"they fly off it as it leaves them");
    }
    @Test void itStandsToItsUsersRightAndNeverInsideThem(){
        for(float far=.6f;far<=6;far+=.2f){
            float[] last=null;
            for(float t=0;t<=BACK;t+=FRAME){
                float[] at=stands(t,far,0,1.8);
                assertTrue(at[1]>.35f,"to their right by "+at[1]+" at "+t+", "+far+" off");
                assertTrue(Math.hypot(at[0],at[1])>.7,"clear of its user at "+t+", "+far+" off");
                if(last!=null)for(int i=0;i<3;i++)assertTrue(Math.abs(at[i]-last[i])<.42,"a jump of "+(at[i]-last[i])+" at "+t);
                last=at;
            }
            // wound up a step back along its own line: further from them than where it strikes from
            float[] wound=stands(CrimsonMoves.GOES-.05f,far,0,1.8),out=stands(CrimsonMoves.THRU+.1f,far,0,1.8);
            double step=Math.hypot(wound[0]-out[0],wound[1]-out[1]);
            assertTrue(step>=STEP_LEAST-1e-3&&step<=STEPS+1e-3,"a step of "+step);
            assertTrue(wound[0]>-BESIDE-1e-3||step<=STEP_LEAST+1e-3,"no further behind its user than that while there is room: "+wound[0]);
        }
        // it faces the way its arm goes: that much to the left of its user's line to them (told to the body so)
        var p=punch();p.pinYaw=10;p.last=Vec3d.ZERO;
        assertEquals(10-ACROSS,p.strikes(),1e-4);assertEquals(30-ACROSS,punch().strikes(),1e-4,"with no one there, its user's own way");
        assertTrue(ACROSS>25&&ACROSS<50);
        // one right before its user it strikes from further round, and no way it turns as they come nearer is a jump
        assertEquals(ACROSS,across(2),1e-4);assertTrue(across(.6f)>ACROSS+25&&across(0)<80);
        for(float far=0;far<4;far+=.05f)assertTrue(across(far)>=across(far+.05f)&&across(far)-across(far+.05f)<2.5f,"at "+far);
    }
    @Test void itTakesItsPlaceAndGoesBackToItsUserWithoutAJump(){
        for(float stopped:new float[]{Float.NaN,.05f,.2f,.45f,.55f,.61f,.8f,1.1f}){
            float has=0,engage=0,gathers=0;
            for(float t=0;t<=2.2f;t+=FRAME){
                float h=has(t,stopped),e=engage(t,stopped),g=gathers(t,stopped);
                assertTrue(h>=0&&h<=1&&e>=0&&e<=1.0001f&&g>=0&&g<=1.0001f,"at "+t);
                assertTrue(Math.abs(h-has)<.24,"its pose taken at once at "+t+" stopped "+stopped);assertTrue(Math.abs(e-engage)<.3,"it jumps at "+t+" stopped "+stopped+": "+engage+" to "+e);
                assertTrue(Math.abs(g-gathers)<.32,"its light jumps at "+t);
                has=h;engage=e;gathers=g;
            }
            assertEquals(0,has,1e-6);assertEquals(0,engage,1e-6);assertEquals(0,gathers,.01);
        }
        assertEquals(1,engage(CrimsonMoves.GOES,Float.NaN),1e-3,"in its place by the time it goes");assertEquals(1,engage(CrimsonMoves.TORN,Float.NaN),1e-6,"and until its arm is torn out");
        assertEquals(1,has(CrimsonMoves.TORN,Float.NaN),1e-6);
        // a punch is over once it is back; stopped short, sooner
        var p=punch();assertEquals(BACK,p.end(),1e-6);p.stopped=.3f;assertEquals(.3f+CUT_BACK,p.end(),1e-6);
        assertTrue(shows(p,p.end())&&!shows(p,p.end()+.01f)&&!shows(p,-.01f));
        // the skill's track has the whole of the look, and its rest what is left
        var look=new KingCrimsonLook();look.only(KingCrimsonStance.HERO);take(look,CrimsonMoves.PUNCH,.5f,.25f);
        float sum=0;for(float w:look.weights)sum+=w;assertEquals(1,sum,1e-5);assertEquals(.25f,look.weights[KingCrimsonStance.IDLE],1e-6);assertEquals(.25f,look.skillGo,0);
    }
    @Test void onlyItsUserAndWhomItStrikesAreShakenAsItLands(){
        assertEquals(0,shake(.7f,Float.NaN,0,Float.NaN),0);assertEquals(0,shake(.7f,.6f,KingCrimsonPunch.NOBODY,Float.NaN),0,"met by no one");
        assertEquals(0,shake(.7f,.6f,KingCrimsonPunch.STRUCK,.4f),0,"stopped before it landed");
        float most=0,last=0;for(float t=.6f;t<1.5f;t+=FRAME/2){float s=shake(t,.6f,KingCrimsonPunch.STRUCK,Float.NaN);assertTrue(Math.abs(s-last)<SHAKE*.75,"thrown at once at "+t);most=Math.max(most,s);last=s;}
        assertTrue(most>SHAKE*.75&&most<=SHAKE+1e-5,"most "+most);assertEquals(0,last,1e-4);
        assertEquals(shake(.65f,.6f,KingCrimsonPunch.STRUCK,Float.NaN)*SHAKE_GUARDED,shake(.65f,.6f,KingCrimsonPunch.GUARDED,Float.NaN),1e-5);
    }
    @Test void theyFoldOverItsArmAndFlyOffIt(){
        // bent forward over it, the arms and the legs flung on ahead along the blow; and so they fly
        for(var p:new MotionPose[]{folded(1.3f),flying(1.3f)}){
            assertTrue(p.joint[MotionPose.BODY][0]>20,"bent at the waist");assertTrue(p.joint[MotionPose.HEAD][0]>10,"the head down");
            for(int limb:new int[]{MotionPose.RIGHT_ARM,MotionPose.LEFT_ARM,MotionPose.RIGHT_LEG,MotionPose.LEFT_LEG})assertTrue(p.joint[limb][0]<-25,"limb "+limb+" ahead of them");
        }
        assertTrue(FOLDED_OVER>KingCrimsonRules.PUNCH_THROWS/20f+.4f);
    }
    /** What the sounds are of, whose they are: the mod's own strong punch, its beat where the blow lands (Stone Free's too), and its blood. */
    @Test void itsBlowSoundsWithIt()throws Exception{
        var code=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/CrimsonPunch.java"));
        assertTrue(code.contains("star_platinum_heavy_hit"));assertEquals(StonePunch.BLOW_LEAD,BLOW_LEAD,0);
        // the way its blow goes on the screen is the way its arm goes
        var fx=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/CrimsonPunchFx.java"));
        assertTrue(fx.contains("Vec3d go(){return way(p.strikes());}"));
        // nothing of the server's is told where the stand stands: whom it strikes is measured from its user
        var rules=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/stand/KingCrimsonPunch.java"));
        assertFalse(rules.contains("ACROSS")||rules.contains("stands("),"the server judges from its user");
        assertEquals(MathHelper.wrapDegrees(170f+40),-150,1e-4);
    }
}
