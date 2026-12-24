package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonCounter.*;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.CHOPPED;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.CHOPS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.COUNTER_CHOP;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.SEES;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.WATCHES;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's T as it is drawn (2.242.0, the counter foreseen: the user's "2번으로 가자", "바닥에 엎어져 1초 기절", "둘 다"): the time of
 * the blow goes over two screens and is torn open as its hand comes down, on the nape of whoever struck, on the server's
 * word; they are thrown on their face and are up as they can do something again; and nothing of it jumps at 60 fps but time.
 */
class CrimsonCounterTest {
    private static final float FRAME=1/60f;
    private static Counter counter(){return new Counter(0,0,StandRush.ticks,9);}
    /** One that caught a blow {@code caught} seconds in; time jumped, and its hand came down, so long after that (NaN: not). */
    private static Counter counter(float caught,float jumped,float struck){var c=counter();c.caughtAt=caught;c.jumpAt=caught+jumped;c.struckAt=c.jumpAt+struck;return c;}

    @Test void itsTimesAreTheServers(){
        assertEquals(.6f,WINDOW,1e-6);assertEquals(KingCrimsonRules.COUNTER_JUMP/20f,JUMPS,0);
        assertEquals((KingCrimsonRules.COUNTER_CHOP-KingCrimsonRules.COUNTER_JUMP)/20f,CHOPS,0);
        // its fist is at its brow well within the time it foresees, and waits there past any word's delay
        assertTrue(SEES<WINDOW/3&&WATCHES>WINDOW+.4f);
        // back at its user's shoulder soon after they are free to have it do something else
        assertTrue(BACK_FROM>CHOPS&&BACK<CHOPS+KingCrimsonRules.COUNTER_FREE/20f+.2f&&BACK<=CHOPPED);
        // they lie there most of the second they can do nothing, and are up as it is over
        assertTrue(FALL<.2f&&RISES>DOWN*.6f&&Math.abs(UP-DOWN)<.06f);
        assertEquals(KingCrimsonRules.COUNTER_FAIL/20f,FAILING,0);
    }
    /** Told the two so: the painting is torn open, and gone, as its hand comes down: what comes down is seen. */
    @Test void thePaintingIsGoneAsItsHandComesDown(){
        assertTrue(CrimsonEraseHud.SHUT-CrimsonEraseHud.TIMES[CrimsonEraseHud.HALF]<=JUMPS-.02f,"closed before time can jump");
        float open=0;while(CrimsonEraseHud.caught(JUMPS+open,open,Float.NaN)!=null)open+=.001f;
        assertTrue(open<=CHOPS+.09f&&open>CHOPS-.06f,"gone "+open+" s after the jump, its hand down after "+CHOPS);
        assertTrue(TIME_FROM>0,"its sound begins with the blow caught");
    }

    // ───────────────────────────── the stand ─────────────────────────────

    @Test void itsHandIsOnTheNapeOfTheirNeckWhoeverTheyAre(){
        float[] fist=CrimsonMoves.knuckles(KingCrimsonStance.CHOP),lands=CrimsonMoves.swung(COUNTER_CHOP,CHOPS+.012f,false,false);
        for(float[] body:new float[][]{{1.8f,.6f},{1.95f,.6f},{1.62f,.6f},{2.9f,.6f},{2.7f,1.4f},{1.4f,.9f}}){
            float[] at=feet(CHOPS,body[0],body[1]);
            assertEquals(-body[1]*BEHIND,at[0]+fist[0],1e-5,"as far behind the middle of them");assertEquals(0,at[1]+fist[1],1e-5,"on their back's middle");
            if(at[2]>.021f)assertEquals(body[0]*NAPE,at[2]+fist[2],1e-5,"on the nape of a neck "+body[0]+" tall");
            else assertTrue(at[2]+fist[2]<body[0]*1.05,"on its back at the least: "+(at[2]+fist[2])+" of "+body[0]);
            double off=Math.hypot(Math.hypot(at[0]+lands[0]+body[1]*BEHIND,at[1]+lands[1]),Math.max(0,at[2]+lands[2]-Math.max(body[0]*NAPE,.02f+fist[2])));
            assertTrue(off<.2,"and that is where it truly comes down: "+off+" off");
            assertTrue(at[0]<-.7,"it stands behind them: "+at[0]);
            for(float u=0;u<CHOPPED;u+=.02f)assertTrue(feet(u,body[0],body[1])[2]>=.02f,"never in the ground");
        }
        // a player's own: it floats a little over the ground, as it does beside its user
        assertTrue(feet(CHOPS,1.8f,.6f)[2]>.3f&&feet(CHOPS,1.8f,.6f)[2]<1);
        // it comes from over their head
        float[] up=CrimsonMoves.swung(COUNTER_CHOP,CHOPS-CrimsonMoves.STRIKES,false,false);assertTrue(feet(0,1.8f,.6f)[2]+up[2]>1.8f+.5f,"from over their head: "+(feet(0,1.8f,.6f)[2]+up[2]));
    }
    /** However late the server's word that its hand is down: it waits just over them and is down within a moment of it. */
    @Test void itsHandLandsWithTheServersWord(){
        for(float struck:new float[]{.24f,CHOPS,.35f,.5f,.8f}){
            var c=counter(.3f,JUMPS,struck);float last=0;boolean landed=false;
            for(float t=c.jumpAt;t<c.struckAt+1;t+=FRAME){
                float u=into(c,t);
                assertTrue(u>=last-1e-5,"back at "+t);
                if(t<c.struckAt)assertTrue(u<CHOPS,"not down before it is said: "+u+" at "+t);
                if(t>c.struckAt+CATCHES)assertTrue(u>=CHOPS+CATCHES-1e-4);
                if(u>=CHOPS&&!landed){landed=true;assertTrue(t-c.struckAt<=CATCHES+FRAME,"down "+(t-c.struckAt)+" s after it was said");}
                last=u;
            }
            assertTrue(landed);
        }
        // as it should be, it is all but there as the word comes: nothing of the way is seen to be made up
        var c=counter(.3f,JUMPS,CHOPS);assertTrue(CHOPS-into(c,c.struckAt-.001f)<.06f);
    }
    @Test void itIsBehindThemAsTimeJumpsAndGoesBackWithoutAJump(){
        var c=counter(.3f,JUMPS,CHOPS);
        assertEquals(1,engage(c,c.jumpAt),0);assertEquals(1,has(c,c.jumpAt),0);assertEquals(1,has(c,c.jumpAt-.001f),0,"its fist at its brow until then");
        float engage=1,has=1;
        for(float t=c.jumpAt;t<c.jumpAt+2;t+=FRAME){
            float e=engage(c,t),h=has(c,t);
            assertTrue(Math.abs(e-engage)<.16f&&Math.abs(h-has)<.2f,"at "+t);assertTrue(e<=engage+1e-6&&h<=has+1e-6);
            engage=e;has=h;
        }
        assertEquals(0,engage,0);assertEquals(0,has,0);
        // let be on its way down (another King Crimson's clone; whoever struck gone): home from there
        var let=counter(.3f,JUMPS,Float.NaN);let.overAt=let.jumpAt+.3f;engage=has=1;float into=0;
        for(float t=let.jumpAt;t<let.jumpAt+2;t+=FRAME){
            float e=engage(let,t),h=has(let,t),u=into(let,t);
            assertTrue(Math.abs(e-engage)<.16f&&Math.abs(h-has)<.2f,"let be, at "+t);assertTrue(u>=into-1e-6&&u<CHOPS);
            engage=e;has=h;into=u;
        }
        assertEquals(0,engage,0);assertEquals(0,has,0);
    }
    @Test void failedItFallsApartWhereItIs(){
        var c=counter();c.overAt=WINDOW;c.failed=true;float has=0,glow=0;
        for(float t=0;t<1.5f;t+=FRAME){float h=has(c,t);assertTrue(Math.abs(h-has)<.23f,"at "+t);has=h;}
        assertEquals(0,has,0);assertEquals(1,has(c,WINDOW),0);assertTrue(has(c,WINDOW+FALLS)==0);
        for(float t=0;t<1.2f;t+=FRAME){float b=burns(c,t);assertTrue(b>=0&&b<=1&&Math.abs(b-glow)<.36f,"its brow burns "+b+" at "+t);glow=b;}
        assertEquals(0,glow,0,"and it burns no more");assertTrue(burns(c,.3f)>.55f);
    }

    // ───────────────────────────── whoever it strikes, and its user ─────────────────────────────

    @Test void theyAreThrownOnTheirFaceAndLieThere(){
        assertEquals(0,falls(0),0);assertEquals(1,falls(FALL),1e-6);assertEquals(0,falls(UP),0);assertEquals(0,falls(-1),0);assertEquals(0,falls(9),0);
        float last=0;
        for(float v=0;v<=UP;v+=FRAME){
            float f=falls(v);assertTrue(f>=0&&f<=1&&Math.abs(f-last)<.2f,"at "+v+": "+last+" to "+f);
            if(v>FALL&&v<RISES)assertTrue(f>.9f,"lying at "+v+": "+f);
            last=f;
        }
        assertEquals(90,flat(.6f,1.8f),1e-4,"flat");assertEquals(90,flat(.6f,1.95f),1e-4);
        assertTrue(flat(1.4f,1.4f)<40&&flat(.9f,1.4f)>SAGS,"a beast only goes down at its front");
    }
    private static void smooth(String what,Function<Float,MotionPose> pose,float from,float to,double turns){
        MotionPose last=null;
        for(float t=from;t<=to;t+=FRAME){
            var p=pose.apply(t);
            if(last!=null){
                for(int i=0;i<6;i++)for(int k=0;k<3;k++)assertTrue(Math.abs(p.joint[i][k]-last.joint[i][k])<turns,what+": joint "+i+" turns "+(p.joint[i][k]-last.joint[i][k])+" at "+t);
                for(int i=0;i<2;i++)assertTrue(Math.abs(p.elbow[i]-last.elbow[i])<turns&&Math.abs(p.knee[i]-last.knee[i])<turns,what+" at "+t);
                assertTrue(Math.abs(p.bob-last.bob)<1.2&&Math.abs(p.lean-last.lean)<1.2,what+" at "+t);
            }
            last=p;
        }
    }
    @Test void nobodysLimbsJump(){
        var idle=new MotionPose();
        // (thrown down, their limbs fly: a third of a turn over a tenth of a second)
        smooth("thrown down",v->fallen(v,idle),0,FALL+.12f,60);smooth("lying",v->fallen(v,idle),FALL+.14f,UP+.2f,28);
        var c=counter(.3f,JUMPS,CHOPS);c.overAt=c.struckAt+.2f;
        smooth("foreseeing",t->user(c,t,t,idle),0,c.jumpAt-FRAME,15);
        // (a strike: the arm that comes down goes two thirds of a half turn in five frames)
        smooth("bringing it down",t->user(c,t,t,idle),c.jumpAt,c.jumpAt+1.4f,45);
        assertEquals(0,user(c,c.jumpAt+1.4f,0,idle).joint[MotionPose.RIGHT_ARM][0],1e-6,"at rest again");
        var f=counter();f.overAt=WINDOW;f.failed=true;smooth("failed",t->user(f,t,t,idle),0,1.4f,15);
        assertEquals(0,user(f,1.4f,0,idle).joint[MotionPose.HEAD][0],1e-6);
        // lying their arms are by their body, not in the ground or up in the air
        var lies=sprawled(0);for(int arm:new int[]{MotionPose.RIGHT_ARM,MotionPose.LEFT_ARM}){double a=Math.toRadians(lies.joint[arm][0]);assertTrue(Math.abs(Math.sin(a))<.3,"arm "+arm);}
    }
    /** While it foresees both have an arm raised to what comes, and their eyes are free. */
    @Test void itsUserHoldsOneHandOut(){
        var p=seer(0);assertTrue(p.joint[MotionPose.RIGHT_ARM][0]<-20&&p.joint[MotionPose.RIGHT_ARM][0]>-60);assertTrue(p.joint[MotionPose.HEAD][0]>5);
        assertTrue(lifted().joint[MotionPose.RIGHT_ARM][0]<-140&&brought().joint[MotionPose.RIGHT_ARM][0]>-70);
    }

    // ───────────────────────────── its light ─────────────────────────────

    /** The square on the ground closes in as the time for it runs out: whoever sees it sees how long it has yet. */
    @Test void theSquareClosesInAsItsTimeRunsOut(){
        assertEquals(CrimsonCounterFx.WIDE,CrimsonCounterFx.half(CrimsonCounterFx.OPENS),1e-6);assertEquals(CrimsonCounterFx.NARROW,CrimsonCounterFx.half(WINDOW),1e-6);
        double last=0;float was=0;
        for(float t=0;t<=WINDOW+.1f;t+=FRAME){
            double h=CrimsonCounterFx.half(t);
            if(was>=CrimsonCounterFx.OPENS)assertTrue(h<=last&&last-h<.04,"evenly: "+last+" to "+h+" at "+t);
            last=h;was=t;
        }
        assertEquals(0,CrimsonCounterFx.turned(WINDOW),1e-9,"it lies as the blocks lie");
        // never so small that their feet are out of it
        assertTrue(CrimsonCounterFx.NARROW>.45);
    }
    @Test void itBurnsOnTheirBrow(){
        Vec3d at=CrimsonCounterFx.brow(Vec3d.ZERO,0,0);assertEquals(1.71,at.y,.03);assertTrue(at.z>.25&&at.z<.4&&Math.abs(at.x)<1e-6,"before their brow: "+at);
        Vec3d bowed=CrimsonCounterFx.brow(Vec3d.ZERO,0,30);assertTrue(bowed.y<at.y&&bowed.z>at.z,"it goes down with their head");
        // it is there at once: a third of a second is all it takes H's
        assertTrue(CrimsonBrow.OUT/COMES<.15f);
    }

    // ───────────────────────────── where it is wired in ─────────────────────────────

    private static String read(String f)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/"+f));}
    @Test void itIsWiredInWhereEverySkillOfAStandIs()throws Exception{
        String keys=read("mixin/client/KeyboardMixin.java");assertTrue(keys.contains("CrimsonCounter.key(window,key,action,modifiers)"));
        assertTrue(read("client/CelestialFallClient.java").contains("CrimsonCounter.initialize()"));
        assertTrue(read("client/StandClient.java").contains("CrimsonCounter.drive(mc)"));
        String fx=read("client/stand/StandRushFx.java");
        for(String each:new String[]{"prepare(mc","alpha(m)","additive(m)","tex(m)","frame(f,camera)"})assertTrue(fx.contains("CrimsonCounterFx."+each),each);
        for(String each:new String[]{"mixin/client/StoneLassoBodyMixin.java","client/TrainingDummyRenderer.java"})assertTrue(read(each).contains("CrimsonCounter.turn("),each);
        for(String each:new String[]{"client/CombatClient.java","client/TrainingDummyModel.java"})assertTrue(read(each).contains("CrimsonCounter.limbs("),each);
        assertEquals(2,read("mixin/client/BeatdownRenderMixin.java").split("CrimsonCounter\\.offset\\(",-1).length-1);
        assertTrue(read("client/kageno/HitFeedback.java").contains("CrimsonCounter.offset("));assertTrue(read("client/kageno/KagenoCamera.java").contains("CrimsonCounter.shake("));
        assertTrue(read("client/stand/StandPunchFx.java").contains("CrimsonCounter.down(e)"),"no stars over one lying on their face");
    }
    /** Its user, and whoever it has, are locked as R held locks them: whoever asks the one asks the other. */
    @Test void itLocksAsTheTimeErasedDoes()throws Exception{
        String erase=read("client/stand/CrimsonErase.java");
        for(String each:new String[]{"||CrimsonCounter.localOn()||CrimsonCounter.localFailing();}","&&Float.isNaN(e.tornAt)||CrimsonCounter.localOn();}","holds!=null||CrimsonCounter.localHeld();}","localRooted()||localHeld()||CrimsonCounter.localDown();}"})assertTrue(erase.contains(each),each);
        // both screens show the time going, and only those: heard of as the blow was caught
        assertTrue(read("client/stand/CrimsonCounter.java").contains("c.pictured=fresh&&(theirs||own(mc,id));"));
        assertTrue(read("client/stand/CrimsonEraseHud.java").contains("CrimsonCounter.picture(delta)"));
    }
}
