package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.StoneFreeLook;
import dev.sangwoo.celestialfall.stand.StoneFreePunch;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StonePunch.*;
import static dev.sangwoo.celestialfall.stand.StoneFreeStance.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's strong punch on a string as it is drawn (2.200.0, user request: "이번에는 R스킬 강펀치 얘는 다른 강펀치와
 * 다르게 사거리가 길어 스톤프리가 팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야"; asked and answered: "5 수평 6
 * 누르자마자 틀기 나머지는 추천대로"): the stand smooth at 60 fps however it goes (no one in its way, someone struck, a
 * guard taking it, stopped short at any moment); wound up with its fist drawn back, its arm thrown out straight and the
 * cord run out so that its fist is where it lands as the server's blow does, fastest as it lands; held there a moment
 * and wound back in before it goes back to its guard; its arm pointed at where it lands for as long as any cord is out;
 * its fist landing on a body at its shoulder's height; its sound from the moment R is pressed; R its key.
 */
class StonePunchTest {
    static final float FRAME=1/60f;
    static Punch punch(float aim){return new Punch(0,0,0,30,aim,9);}
    /** Runs a punch frame by frame from the stand at rest beside its user; no bone, arm, place or cord jumps; it ends at rest again. */
    private void watch(Punch p,String what)throws Exception{
        var names=StoneFreeMotionTest.bones();var poses=new StoneFreePoses();var look=new StoneFreeLook();var shape=new GoldRush.Shape();
        float[] scratch=new float[NAMES.size()],q=new float[6];float[][] last=new float[names.size()][];
        float arm=1,engage=0,reach=0,aim=0,slack=0,ahead=Float.NaN;boolean shown=false;
        for(float t=0;t<=3f;t+=FRAME){
            float delta=StoneRushTest.clock(t);
            look.only(IDLE);look.armL=look.armR=1;
            boolean on=pose(p,delta,look,shape,scratch);shown|=on;
            if(!on)shape.engage=0;
            float sum=0;for(float w:look.weights){assertTrue(w>=-1e-5,what+" at "+t);sum+=w;}
            assertEquals(1,sum,1e-4,"weights at "+t+" ("+what+")");
            for(int b=0;b<names.size();b++){
                poses.blend(names.get(b),look,t,q);
                if(last[b]!=null)assertTrue(DiamondRushTest.turn(last[b],q)<45,names.get(b)+" turns "+DiamondRushTest.turn(last[b],q)+" degrees in a frame at "+t+" ("+what+")");
                if(last[b]!=null)for(int i=3;i<6;i++)assertTrue(Math.abs(q[i]-last[b][i])<2.2f,names.get(b)+" moves "+(q[i]-last[b][i])+" units in a frame at "+t+" ("+what+")");
                last[b]=q.clone();
            }
            assertEquals(look.armL,look.armR,1e-6);
            assertTrue(look.armR>=1-1e-4&&look.armR<=ARMS+1e-4,"its arms' size "+look.armR);
            assertTrue(Math.abs(look.armR-arm)<.05,"its arm jumps in size at "+t+" ("+what+")");
            assertTrue(Math.abs(shape.engage-engage)<.25,"it jumps round at "+t+" ("+what+")");
            if(on&&shape.engage>.05f){
                if(!Float.isNaN(ahead))assertEquals(ahead,shape.ahead,1e-6,"it stands where it stood through the punch ("+what+")");
                ahead=shape.ahead;
            }
            // the cord and where the arm points: each a little at a time
            float r=reach(t,p.stopped),a=aim(t,p.stopped),s=slack(t,p.stopped,p.landed()&&p.struck<0?p.landedAt:Float.NaN);
            assertTrue(r>=0&&r<=1+1e-5&&a>=0&&a<=1+1e-5&&s>=0&&s<=1+1e-5,what+" at "+t);
            assertTrue(Math.abs(r-reach)<.2,"the cord jumps at "+t+" ("+what+"): "+reach+" to "+r);
            assertTrue(Math.abs(a-aim)<.3,"its arm jumps round at "+t+" ("+what+"): "+aim+" to "+a);
            assertTrue(Math.abs(s-slack)<.56,"the cord goes loose all at once at "+t+" ("+what+")");
            // for as long as any cord is out, its arm points at where its fist is (the cord runs straight out of its arm)
            if(r>1e-3)assertTrue(a>=r*.7f,"the cord out of an arm that does not point along it at "+t+" ("+what+"): "+r+" of the cord, "+a+" of the aim");
            // (the body's stances and the arm's own turn show together or not at all)
            if(!on)assertTrue(r==0&&a==0,"an arm with no body at "+t);
            arm=look.armR;engage=shape.engage;reach=r;aim=a;slack=s;
        }
        assertTrue(shown,what);
        assertEquals(0,engage,.02,"back at its user's shoulder ("+what+")");assertEquals(1,arm,.01);
        assertEquals(0,reach,1e-6);assertEquals(0,aim,1e-6);
    }
    @Test void itMovesWithoutAJumpAt60fpsHoweverItGoes()throws Exception{
        watch(punch(Float.NaN),"no one in its way");
        var hit=punch(6.2f);hit.landedAt=CONTACT;hit.did=StoneFreePunch.STRUCK;hit.struck=7;watch(hit,"someone struck");
        var guard=punch(3f);guard.landedAt=CONTACT;guard.did=StoneFreePunch.GUARDED;guard.struck=7;watch(guard,"through a guard");
        var miss=punch(Float.NaN);miss.landedAt=CONTACT;miss.did=StoneFreePunch.NOBODY;watch(miss,"met no one");
        for(float at:new float[]{.02f,.2f,.33f,.43f,.5f,.58f,.62f,.8f,.95f,1.1f,1.25f}){
            var p=punch(4f);p.stopped=at;if(at>CONTACT){p.landedAt=CONTACT;p.did=StoneFreePunch.STRUCK;p.struck=7;}
            watch(p,"stopped short at "+at);
            assertTrue(p.end()<=at+CUT+1e-6&&p.end()<=GUARDED,"in its guard at once");
        }
    }
    @Test void itWindsUpThrowsItsArmAndTheCordRunsOutFastestAsItLands(){
        // on the server's beat: its fist is where it lands as the blow does (Crazy Diamond's strong punch's 0.6 seconds)
        assertEquals(StoneFreeRules.PUNCH_CONTACT/20f,CONTACT,1e-6);assertEquals(CrazyDiamondRules.PUNCH_CONTACT/20f,CONTACT,1e-6);
        assertEquals(0,wind(0),1e-6);assertEquals(1,wind(WOUND),1e-6);
        assertEquals(0,thrown(LOAD),1e-6);assertEquals(1,thrown(THROWN),1e-6);
        assertTrue(WOUND<=LOAD&&LOAD<RUN&&RUN<THROWN&&THROWN<CONTACT,"wound up, held a beat, thrown, and the cord running as its arm comes straight");
        // nothing of the cord while it winds up; all of it as the blow lands; held; wound back in before it is in its guard
        for(float t=0;t<=RUN;t+=FRAME)assertEquals(0,reach(t,Float.NaN),1e-6,"at "+t);
        assertEquals(1,reach(CONTACT,Float.NaN),1e-5);
        for(float t=CONTACT;t<=HELD;t+=FRAME)assertEquals(1,reach(t,Float.NaN),1e-5,"held out at "+t);
        assertTrue(HELD-CONTACT>=.2f,"held long enough to see: "+(HELD-CONTACT));
        assertEquals(0,reach(REELED,Float.NaN),1e-6);assertTrue(REELED<GUARDED&&GUARDED<=StoneFreeRules.PUNCH_LENGTH/20f+1e-6);
        // faster and faster out, fastest as it lands
        float step=0;
        for(float t=RUN+FRAME;t<=CONTACT+1e-4;t+=FRAME){
            float now=reach(t,Float.NaN)-reach(t-FRAME,Float.NaN);
            assertTrue(now>=step-1e-4,"it slows before it lands at "+t);step=now;
        }
        assertTrue(step>.1f,"a tenth of the way in its last frame: "+step);
        // its arm straight and pointed there by the time much of the cord is out, and until all of it is back
        for(float t=THROWN;t<=REELED;t+=FRAME)assertEquals(1,aim(t,Float.NaN),1e-5,"at "+t);
        assertTrue(reach(THROWN,Float.NaN)<.15f,"little of the cord out before its arm is straight: "+reach(THROWN,Float.NaN));
        assertEquals(0,aim(GUARDED,Float.NaN),1e-6);
        // taut as it flies and holds, loose as it comes back; a little loose at once when it met no one
        for(float t=0;t<=HELD-.07f;t+=FRAME)assertEquals(0,slack(t,Float.NaN,Float.NaN),1e-6,"taut at "+t);
        assertEquals(1,slack(HELD+.12f,Float.NaN,Float.NaN),1e-5);
        assertTrue(slack(CONTACT+.1f,Float.NaN,CONTACT)>=.49f&&slack(CONTACT+.1f,Float.NaN,Float.NaN)==0);
    }
    @Test void itsStancesAreItsGuardItsWindUpAndItsThrow(){
        float[] w=new float[NAMES.size()];
        for(float stopped:new float[]{Float.NaN,.2f,.5f,.9f})for(float t=0;t<=2;t+=FRAME){
            java.util.Arrays.fill(w,0);stances(t,stopped,w);
            float sum=0;for(int i=0;i<w.length;i++){sum+=w[i];assertTrue(w[i]>=-1e-6);if(i!=GUARD&&i!=PUNCH_WIND&&i!=PUNCH)assertEquals(0,w[i],1e-6,NAMES.get(i));}
            assertEquals(1,sum,1e-5,"at "+t+" stopped "+stopped);
        }
        java.util.Arrays.fill(w,0);stances(0,Float.NaN,w);assertEquals(1,w[GUARD],1e-5,"from its guard");
        java.util.Arrays.fill(w,0);stances((WOUND+LOAD)/2,Float.NaN,w);assertEquals(1,w[PUNCH_WIND],1e-5,"wound up");
        java.util.Arrays.fill(w,0);stances(CONTACT,Float.NaN,w);assertEquals(1,w[PUNCH],1e-5,"thrown as it lands");
        java.util.Arrays.fill(w,0);stances(GUARDED,Float.NaN,w);assertEquals(1,w[GUARD],1e-5,"back in its guard");
        // wound up its right fist is drawn back behind where its guard holds it, and thrown it is far ahead
        var p=punch(Float.NaN);
        float[] guard=fist(p,0),wound=fist(p,(WOUND+LOAD)/2),out=fist(p,CONTACT);
        assertTrue(wound[0]<guard[0]-.2f,"drawn back: "+wound[0]+" from "+guard[0]);assertTrue(out[0]>guard[0]+.3f,"thrown out: "+out[0]);
        assertEquals(fistReach(),out[0],1e-5);assertTrue(fistReach()>1,"its arm's own length ahead of it: "+fistReach());
        // its light gathers as it winds up and is gone as it is thrown
        assertEquals(0,charge(p,0),1e-6);assertTrue(charge(p,LOAD)>.95f);assertEquals(0,charge(p,THROWN),1e-6);
        for(float t=0;t<=2;t+=FRAME)assertTrue(charge(p,t)>=0&&charge(p,t)<=1);
    }
    @Test void itStandsInFrontOfItsUserNoNearerToWhomItMeetsThanItsArmIsLong(){
        assertEquals(AHEAD,place(punch(Float.NaN)),1e-6,"no one in its way");
        assertEquals(AHEAD,place(punch(9.5f)),1e-6,"someone far off: the cord does the rest");
        assertEquals(AHEAD,place(punch(4f)),1e-6);
        assertEquals(NEAR,place(punch(.4f)),1e-6,"someone right in front of its user");
        float close=place(punch(2f));assertTrue(close>NEAR&&close<AHEAD,"someone close: "+close);
        assertEquals(2f+BITE,close+fistReach(),1e-5,"its arm just long enough to reach into them");
        // it shows through the punch and a moment after, going back to its user's shoulder
        var p=punch(Float.NaN);
        assertTrue(shows(p,0)&&shows(p,GUARDED+LINGER+RETURN)&&!shows(p,GUARDED+LINGER+RETURN+.02f)&&!shows(p,-.01f));
        assertEquals(1,engage(p,CONTACT),1e-5);assertEquals(0,engage(p,GUARDED+LINGER+RETURN),1e-5);
    }
    /** (2.201.0, asked where the stand should stand so that the thread shows, they took the recommendation: at its user's right front.) */
    @Test void itStandsAtItsUsersRightFrontTurnedToWhereItsFistGoes()throws Exception{
        // no one, or one far off: to the right and ahead of its user, OUT from them, turned in on their line
        for(float aim:new float[]{Float.NaN,9.5f,5,SIDE_FROM}){
            float[] s=stand(punch(aim));
            assertEquals(OUT,Math.hypot(s[0],s[1]),1e-5);assertEquals(SIDE,Math.toDegrees(Math.atan2(s[1],s[0])),1e-3);
            assertTrue(s[0]>.5f&&s[1]>.9f,"ahead of them and well to their right: "+s[0]+", "+s[1]);
            // facing where its fist goes: on its user's line, as far ahead as the one in the way (or the punch's reach)
            float to=Float.isNaN(aim)?(float)StoneFreeRules.PUNCH_REACH:aim+BITE;
            assertEquals(Math.toDegrees(Math.atan2(s[1],to-s[0])),s[2],1e-3);assertTrue(s[2]>3&&s[2]<40,"turned in a little: "+s[2]);
        }
        // one right before its user: in front of them as it was, facing as they face (its arm reaches them whole)
        for(float aim:new float[]{.4f,1,SIDE_NEAR}){
            float[] s=stand(punch(aim));
            assertEquals(place(punch(aim)),s[0],1e-6);assertEquals(0,s[1],1e-6);assertEquals(0,s[2],1e-6);
        }
        // between: round a little at a time, never a step
        float[] last=stand(punch(SIDE_NEAR));
        for(float aim=SIDE_NEAR;aim<=SIDE_FROM+.01f;aim+=.01f){
            float[] s=stand(punch(aim));
            assertTrue(Math.hypot(s[0]-last[0],s[1]-last[1])<.03&&Math.abs(s[2]-last[2])<1.2f,"a step at "+aim);
            assertTrue(s[1]>=last[1]-1e-6,"further round the further off they are");last=s;
        }
        assertEquals(0,aside(SIDE_NEAR),1e-6);assertEquals(1,aside(SIDE_FROM),1e-6);assertEquals(1,aside(Float.NaN),0);
        // what the body is put by: that same place, told round the way it faces
        var look=new StoneFreeLook();var shape=new GoldRush.Shape();float[] scratch=new float[NAMES.size()];
        for(float aim:new float[]{Float.NaN,6,2.4f,.5f}){
            var p=punch(aim);float[] s=stand(p);
            look.only(IDLE);assertTrue(pose(p,StoneRushTest.clock(CONTACT),look,shape,scratch));
            assertEquals(MathHelper.wrapDegrees(30-s[2]),shape.yaw,1e-4,"turned in to its left");
            double round=Math.toRadians(shape.side-s[2]);
            assertEquals(s[0],Math.cos(round)*shape.ahead,1e-4,"ahead of its user "+aim);assertEquals(s[1],Math.sin(round)*shape.ahead,1e-4,"to their right");
        }
        // whom it strikes is measured from its user all the same (nothing of the server's is told where the stand stands)
        var rules=java.nio.file.Files.readString(java.nio.file.Path.of("src/main/java/dev/sangwoo/celestialfall/stand/StoneFreePunch.java"));
        assertFalse(rules.contains("SIDE")||rules.contains("stand("),"the server judges from its user");
    }
    @Test void itsThreadRipplesAsItFliesAndQuiversAsTheBlowLands(){
        // flying out: ripples from the moment it begins to run out, none left as its fist arrives
        assertEquals(0,ripple(RUN,Float.NaN),1e-6);assertEquals(0,ripple(CONTACT,Float.NaN),1e-6);assertEquals(0,ripple(1,Float.NaN),1e-6);
        assertTrue(ripple((RUN+CONTACT)/2,Float.NaN)>.3f);
        float last=0;
        for(float t=0;t<=LENGTH;t+=FRAME/4){float r=ripple(t,Float.NaN);assertTrue(r>=0&&r<=1&&Math.abs(r-last)<.2,"a step at "+t);last=r;}
        assertEquals(0,ripple(.5f+CUT,.5f),1e-6,"stopped short: gone with the string");
        // the blow lands: quivering at once (within a frame), dying away, harder on a body than on nothing
        assertEquals(0,quiver(CONTACT,Float.NaN,true,0),0);assertEquals(0,quiver(CONTACT,CONTACT,true,0),0,"from nothing");
        float soon=quiver(CONTACT+.03f,CONTACT,true,0);
        assertTrue(soon>.7f&&soon<=1,"at once: "+soon);
        assertTrue(quiver(CONTACT+.2f,CONTACT,true,0)<soon*.5f&&quiver(CONTACT+.2f,CONTACT,true,0)>.2f,"dying away");
        assertEquals(soon*QUIVER_MISSED,quiver(CONTACT+.03f,CONTACT,false,0),1e-6,"a little, met by no one");
        assertEquals(0,quiver(CONTACT+.03f,CONTACT,true,1),1e-6,"none of it once it hangs loose");
        last=0;
        for(float t=CONTACT;t<=LENGTH;t+=FRAME/8){float q=quiver(t,CONTACT,true,slack(t,Float.NaN,Float.NaN));assertTrue(q>=0&&q<=1&&Math.abs(q-last)<.2,"a step at "+t);last=q;}
        assertEquals(0,last,.01);
    }
    @Test void itsFistLandsOnTheirBodyAtItsShouldersHeight(){
        var shoulder=new Vec3d(0,1.45,0);
        // someone five blocks ahead, as wide and tall as a player: a little into the side of them that faces it, level
        var at=onBody(shoulder,new Vec3d(0,0,5),.6f,1.8f);
        assertEquals(0,at.x,1e-9);assertEquals(1.45,at.y,1e-9);assertEquals(5-(.3-BITE),at.z,1e-6);
        // someone small, someone standing higher or lower: on their body all the same
        assertEquals(.9*BODY_HIGH,onBody(shoulder,new Vec3d(0,0,5),.6f,.9f).y,1e-6,"no higher than their head");
        assertEquals(3+1.8*BODY_LOW,onBody(shoulder,new Vec3d(0,3,5),.6f,1.8f).y,1e-6,"no lower than their legs");
        assertEquals(-2+1.8*BODY_HIGH,onBody(shoulder,new Vec3d(0,-2,5),.6f,1.8f).y,1e-6);
        // from whichever side it comes
        var side=onBody(shoulder,new Vec3d(4,0,0),1f,2f);assertEquals(4-(.5-BITE),side.x,1e-6);assertEquals(0,side.z,1e-9);
        // someone standing on its shoulder: met where they are
        var on=onBody(shoulder,new Vec3d(.05,0,0),.6f,1.8f);assertTrue(Math.abs(on.x)<=.05+1e-9);
        // its shoulder: ahead and to the right of its feet as the model has it (facing south its right is west)
        float[] s=StoneRush.shoulders()[PUNCH][1];
        var south=shoulder(new Vec3d(10,64,10),0,1);
        assertEquals(10.0-s[1],south.x,1e-6);assertEquals(64.0+s[2],south.y,1e-6);assertEquals(10.0+s[0],south.z,1e-6);
        var west=shoulder(new Vec3d(10,64,10),90,1.2f);
        assertEquals(10-s[0]*1.2,west.x,1e-5);assertEquals(10-s[1]*1.2,west.z,1e-5);assertEquals(64+s[2]*1.2,west.y,1e-5);
        assertTrue(s[1]>.1f&&s[2]>1,"its right shoulder: "+java.util.Arrays.toString(s));
        // no one in its way: level, to the place the punch's full reach ahead of its user on their own line (2.201.0: the
        // stand stands to their side, and its fist goes where they aimed)
        var free=free(null,null,new Vec3d(10,64,9),south,0);
        assertEquals(10,free.x,1e-9);assertEquals(south.y,free.y,1e-9);assertEquals(9+StoneFreeRules.PUNCH_REACH,free.z,1e-6);
        var aside=free(null,null,new Vec3d(10,64,9),new Vec3d(8.6,65.4,9.9),0);
        assertEquals(10,aside.x,1e-9);assertEquals(65.4,aside.y,1e-9);assertEquals(9+StoneFreeRules.PUNCH_REACH,aside.z,1e-6);
    }
    @Test void theRendererPointsItsArmThereAndDrawsItsForearmOutAlongIt(){
        // the angles that point a hanging arm along a way: turned by GeckoLib's order, its own down goes that way
        for(float[] d:new float[][]{{0,0,-1},{0,0,1},{1,0,0},{-1,0,0},{.3f,-.2f,-.9f},{-.5f,.6f,-.4f},{0,-1,0},{.2f,.9f,.1f}}){
            float far=(float)Math.sqrt(d[0]*d[0]+d[1]*d[1]+d[2]*d[2]);
            float[] a=StoneFreeRenderer.towards(d[0]*3,d[1]*3,d[2]*3);
            var down=StoneFreeRenderer.turn(a[0],a[1],0).transform(new Vector3f(0,-1,0));
            assertEquals(d[0]/far,down.x,1e-4,java.util.Arrays.toString(d));assertEquals(d[1]/far,down.y,1e-4);assertEquals(d[2]/far,down.z,1e-4);
        }
        assertArrayEquals(new float[]{0,0},StoneFreeRenderer.towards(0,0,0),"nowhere: as it hangs");
        // a turn and the angles GeckoLib would make it of
        for(float[] r:new float[][]{{.3f,-.7f,1.1f},{-1.2f,.4f,-.6f},{0,0,0},{2.5f,1.2f,-2.9f},{-.1f,-1.4f,.2f}}){
            float[] back=StoneFreeRenderer.angles(StoneFreeRenderer.turn(r[0],r[1],r[2]));
            var one=StoneFreeRenderer.turn(r[0],r[1],r[2]);var two=StoneFreeRenderer.turn(back[0],back[1],back[2]);
            assertTrue(Math.abs(one.dot(two))>1-1e-5,"the same turn: "+java.util.Arrays.toString(r)+" and "+java.util.Arrays.toString(back));
        }
        // its forearm is drawn out along the arm so that its knuckles come that much of the way there
        float knuckles=StoneThreads.knuckles();
        assertEquals(0,StoneFreeRenderer.pull(8,0,1.1f,knuckles),1e-6,"none of the cord out");
        assertEquals(0,StoneFreeRenderer.pull(.3f,1,1.1f,knuckles),1e-6,"nearer than its arm is long: its arm whole");
        float pull=StoneFreeRenderer.pull(8,1,1.1f,knuckles);
        assertEquals(8,(knuckles+pull)*1.1f,1e-4,"its knuckles where it lands");
        assertEquals(pull/2,StoneFreeRenderer.pull(8,.5f,1.1f,knuckles),1e-5);
    }
    @Test void itsSoundPlaysFromTheMomentRIsPressedAndRIsItsKey()throws Exception{
        // (asked and answered: "6 누르자마자 틀기")
        assertEquals(1,SOUND.length);assertEquals(0,SOUND[0].at(),1e-9);assertEquals("stone_free_punch",SOUND[0].sound());assertEquals(1,SOUND[0].volume(),1e-6);
        // R reaches it: the keyboard asks it, the client sets it up, the server's side and its light are in
        assertTrue(Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/mixin/client/KeyboardMixin.java")).contains("StonePunch.key(window,key,action,modifiers)"));
        assertTrue(Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/CelestialFallClient.java")).contains("StonePunch.initialize();"));
        assertTrue(Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/stand/StandManager.java")).contains("StoneFreePunch.initialize();"));
        var fx=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StandRushFx.java"));
        for(String call:new String[]{"StonePunchFx.prepare(mc,tickDelta,camera)","StonePunchFx.tex(m)","StonePunchFx.alpha(m)","StonePunchFx.additive(m)","StonePunchFx.frame(f,camera)"})assertTrue(fx.contains(call),call);
        // what the server says of it and what this client reads are the same kinds
        assertEquals(0,StoneFreePunch.PUNCH);assertEquals(1,StoneFreePunch.LANDED);assertEquals(2,StoneFreePunch.STOPPED);
        var p=punch(Float.NaN);p.did=StoneFreePunch.GUARDED;assertTrue(p.hit()&&p.guarded());
        p.did=StoneFreePunch.PERFECT;assertTrue(!p.hit()&&p.guarded());p.did=StoneFreePunch.STRUCK;assertTrue(p.hit()&&!p.guarded());
        p.did=StoneFreePunch.NOBODY;assertTrue(!p.hit()&&!p.guarded());
    }

    /**
     * The first punch of a session is the one R began here: the world its punches are kept for is learnt every tick and as R
     * goes down, never first from the server's word, which would let go the punch just begun and begin it (and its sound) again.
     */
    @Test void theFirstPunchOfASessionIsTheOneBegunHere()throws Exception{
        String s=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StonePunch.java"));
        assertFalse(s.contains("if(world!=mc.world){PUNCHES.clear();world=mc.world;}"),"its punches are not let go by the first word");
        int tick=s.indexOf("private static void tick(MinecraftClient mc){"),predict=s.indexOf("private static int predict(MinecraftClient mc){");
        assertTrue(tick>0&&predict>0);
        String inTick=s.substring(tick,s.indexOf("for(var e:PUNCHES.entrySet())",tick));
        assertTrue(inTick.contains("changed(mc);"),"the world is known from the first tick in it");
        assertTrue(inTick.indexOf("changed(mc);")<inTick.indexOf("mc.isPaused()"),"and while the game is paused");
        String inPredict=s.substring(predict,s.indexOf("PUNCHES.get(id)",predict));
        assertTrue(inPredict.contains("changed(mc);"),"and before R begins one");
        int changed=s.indexOf("private static void changed(MinecraftClient mc){");
        String inChanged=s.substring(changed,s.indexOf("\n    }",changed));
        assertTrue(inChanged.contains("if(world==mc.world)return;")&&inChanged.contains("hush(mc,p)")&&inChanged.contains("world=mc.world;"),
            "another world: its punches let go and their sounds stopped");
        // (2.204.0) both of a punch's sounds: the one sent by the user and the blow's
        int hush=s.indexOf("private static void hush(MinecraftClient mc,Punch p){");
        String inHush=s.substring(hush,s.indexOf("\n    }",hush));
        assertTrue(inHush.contains("p.sound.stop(mc)")&&inHush.contains("mc.getSoundManager().stop(p.blow)"),"both its sounds");
    }
    /**
     * Its aura stays about its body: the forearm run out along the cord, and the cord, leave the aura's mask smoothly within
     * half a block of cord (the aura is only drawn in a box about the body, and anything drawn past it was cut off straight).
     */
    @Test void itsRunOutArmLeavesTheAuraSmoothly(){
        assertEquals(1f,StoneFreeRenderer.inAura(0),1e-6f);
        assertEquals(0f,StoneFreeRenderer.inAura(StoneFreeRenderer.AURA_LEAVES),1e-6f);
        assertEquals(0f,StoneFreeRenderer.inAura(10),0f);
        assertEquals(1f,StoneFreeRenderer.inAura(-1),0f);
        float last=1;
        for(int i=1;i<=200;i++){
            float pull=StoneFreeRenderer.AURA_LEAVES*i/200,keep=StoneFreeRenderer.inAura(pull);
            assertTrue(keep<=last+1e-6f&&last-keep<.012f,"no step at "+pull);last=keep;
        }
        assertTrue(StoneFreeRenderer.AURA_LEAVES<=.5f+1e-6f,"gone before the cord is long enough to reach the mask's edge");
    }

    /**
     * (2.204.0, user request: "지금 R스킬 전체적으로 너무 짜치니까 이펙트를 확 올려줘 누가봐도 멋있게"; asked and answered:
     * "2 추천대로", which is the screen shaken as it lands and no frame of black and white.) The camera's shake as it
     * lands on someone: nothing before it lands; in over a frame or two with no jump at 60 fps; at its hardest within
     * two frames of landing; a guard's a little over half of it; gone within 0.7 s; none when no one is struck, when
     * a perfect guard takes it, or when it was stopped before it landed.
     */
    @Test void theCameraShakesAsItLandsOnSomeoneAndOnlyThen(){
        float at=CONTACT;
        assertEquals(0,shake(at-.03f,at,StoneFreePunch.STRUCK,Float.NaN),0f);
        assertEquals(0,shake(.2f,Float.NaN,StoneFreePunch.STRUCK,Float.NaN),0f,"not landed");
        float last=0,most=0,mostAt=0;
        for(float t=at-.05f;t<=at+.8f;t+=FRAME){
            float v=shake(t,at,StoneFreePunch.STRUCK,Float.NaN);
            assertTrue(v>=0&&v<=SHAKE+1e-5f,"within its strength at "+t);
            assertTrue(Math.abs(v-last)<=SHAKE*.75f,"no jump at "+t+": "+last+" to "+v);
            if(v>most){most=v;mostAt=t;}
            last=v;
        }
        assertTrue(most>SHAKE*.8f,"about its whole strength: "+most);
        assertTrue(mostAt>=at-.001f&&mostAt<=at+2*FRAME+.016f,"hardest as it lands: "+mostAt);
        assertEquals(0,last,1e-3f,"gone");
        assertEquals(0,shake(at+.71f,at,StoneFreePunch.STRUCK,Float.NaN),0f);
        // a guard's is weaker; a perfect guard and no one struck shake nothing; nor does a punch stopped before it landed
        float hit=shake(at+.015f,at,StoneFreePunch.STRUCK,Float.NaN),guard=shake(at+.015f,at,StoneFreePunch.GUARDED,Float.NaN);
        assertEquals(SHAKE,hit,1e-4f);assertEquals(SHAKE*SHAKE_GUARDED,guard,1e-4f);
        assertTrue(SHAKE_GUARDED>.3f&&SHAKE_GUARDED<.8f);
        assertEquals(0,shake(at+.015f,at,StoneFreePunch.PERFECT,Float.NaN),0f);
        assertEquals(0,shake(at+.015f,at,StoneFreePunch.NOBODY,Float.NaN),0f);
        assertEquals(0,shake(at+.015f,at,StoneFreePunch.STRUCK,at-.1f),0f,"stopped before it landed");
        assertEquals(hit,shake(at+.015f,at,StoneFreePunch.STRUCK,at+.3f),0f,"stopped after it landed: it had landed");
        // no harder than Crazy Diamond's strong punch (the same measure); the camera asks for it
        assertEquals(DiamondPunch.SHAKE,SHAKE,1e-6f);
        assertTrue(readString("src/main/java/dev/sangwoo/celestialfall/client/kageno/KagenoCamera.java").contains("StonePunch.shake(delta)"));
    }
    private static String readString(String path){try{return Files.readString(Path.of(path));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}

    /**
     * (2.204.0, asked and answered: "2 추천대로", which is a sound of the blow added as it lands.) The blow's sound is
     * begun silent two ticks before the fist lands, so that it is there to be heard the moment it does, and is one of
     * the mod's own sounds; the sound sent by the user still plays from the press, as before.
     */
    @Test void theBlowsSoundIsBegunBeforeItLandsAndIsOneOfTheMods()throws Exception{
        assertEquals(2/20f,BLOW_LEAD,1e-6f);
        assertTrue(BLOW_LEAD<CONTACT-THROWN+.2f&&BLOW_VOLUME>0&&BLOW_VOLUME<=1);
        var src=Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/client/stand/StonePunch.java"));
        var m=java.util.regex.Pattern.compile("new StandAttack\\.Heavy\\(dev\\.sangwoo\\.celestialfall\\.CelestialFall\\.id\\(\"([a-z_0-9]+)\"\\),true,").matcher(src);
        assertTrue(m.find(),"its blow's sound");
        String sound=m.group(1);
        assertTrue(Files.readString(Path.of("src/main/resources/assets/celestialfall/sounds.json")).contains("\""+sound+"\""),sound+" is in sounds.json");
        assertTrue(Files.exists(Path.of("src/main/resources/assets/celestialfall/sounds/"+sound+".ogg")),sound+".ogg");
        // heard only when it lands on someone: a perfect guard and no one struck fade it, and so does a punch stopped
        assertTrue(src.contains("if(p.blow!=null){p.blow.strike(p.hit());p.blowJudged=true;}"));
        assertEquals("stone_free_punch",SOUND[0].sound());assertEquals(0,SOUND[0].at(),1e-9);
    }

    /**
     * (2.204.0) Its effects' measures: no larger than Star Platinum's strong punch (asked and answered: "2 추천대로",
     * which is about its size and no larger); the rings of air left open along its way come one after another while
     * the fist runs out, the last before it lands; its dust is pale and a little blue, by day and in the dark.
     */
    @Test void itsEffectsAreNoLargerThanStarPlatinumsAndItsRingsOpenInTurn(){
        assertEquals(HeavyPunchFx.SIZE,StonePunchFx.SIZE,1e-9);assertEquals(HeavyPunchFx.G,StonePunchFx.G,1e-9);
        assertTrue(StonePunchFx.BURST_HALF<=HeavyPunchFx.BURST_HALF&&StonePunchFx.BURST_HALF>=HeavyPunchFx.BURST_HALF*.8);
        assertTrue(StonePunchFx.GUARD_HALF<StonePunchFx.BURST_HALF*.6&&StonePunchFx.AIR<StonePunchFx.GUARD_HALF);
        float last=RUN;
        for(int k=0;k<StonePunchFx.RINGS.length;k++){
            float at=StonePunchFx.ringAt(k);
            assertTrue(at>last+.02f&&at<CONTACT-.01f,"ring "+k+" at "+at);
            // the fist is that far along its way then
            assertEquals(StonePunchFx.RINGS[k],run(at),2e-3f);
            last=at;
        }
        for(float day:new float[]{.3f,.6f,1f}){
            int c=StonePunchFx.dust(day);int r=c>>16&255,g=c>>8&255,b=c&255;
            assertTrue(g>=r&&g>=b&&r<=255&&g<=255,"the mist's lilac turned pale: "+Integer.toHexString(c));
            assertEquals(250*day,g,1.01f);
        }
        // pale sky blue and white: its two lights are tints of the white ramp, bluer than red
        for(int c:new int[]{StonePunchFx.SKY,StonePunchFx.WHITE,StonePunchFx.PALE})assertTrue((c&255)==255&&(c>>8&255)>(c>>16&255)&&(c>>16&255)>=0x90,Integer.toHexString(c));
    }
}
