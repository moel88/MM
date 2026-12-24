package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import dev.sangwoo.celestialfall.stand.KingCrimsonHeavy;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import dev.sangwoo.celestialfall.stand.KingCrimsonStance;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.*;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.HEAVY;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.HEAVY_CUT;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.HOLDS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.RESTS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.WAITS;
import static dev.sangwoo.celestialfall.client.stand.CrimsonMoves.lands;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's E as it is drawn (2.241.0, user request: "이번에는 e스킬 만들자 얘는 러시대신에 묵직하게 여러번 때리는걸로", "마지막타만 시간이
 * 날아가서 모션이 끊겨보이게", "e스킬 누를때마다 한 방 말고 홀드로 다시 바꾸자", "그리고 e스킬은 원거리공격 쳐낼 수 있게"): each fist is on
 * whom it strikes on the server's beat, wherever they stand; nothing of it jumps at 60 fps, but for the last blow, which is
 * a jump; let go, the blow on its way in still lands; a phantom's fist is on what it knocks away.
 */
class CrimsonHeavyTest {
    private static final float FRAME=1/60f,NOT=Float.NaN;
    private static final int CUT=KingCrimsonRules.HEAVY_CUT;
    private static Heavy heavy(){return new Heavy(0,0,StandRush.ticks,30,9);}
    /** Its heavy blows cut at {@code at}. */
    private static Heavy cut(float at){var h=heavy();h.cutAt=at;return h;}

    @Test void itsBlowsAreTheServers(){
        for(int k=0;k<KingCrimsonRules.HEAVY_BLOWS;k++)assertEquals(KingCrimsonRules.heavyAt(k)/20f,lands(k),1e-6);
        assertEquals(KingCrimsonRules.HEAVY_BLOWS,LEFT.length);assertFalse(LEFT[CUT],"the last is its right");
        for(int k=1;k<LEFT.length;k++)assertTrue(LEFT[k]!=LEFT[k-1],"one arm after the other");
        assertEquals(KingCrimsonRules.HEAVY_LENGTH/20f,lands(CUT)+RESTS,1e-5,"over as its user is free");
    }
    /** The one point of the fist that is to be on them ({ahead of its user, to their right, up from its feet}), as blow {@code n} lands on one {@code far} off. */
    private static double[] point(int n,float far,double up,double tall){
        float[] at=n==CUT?strikes(n,far,up,tall,0):stands(lands(n),far,up,tall);
        float[] on=n==CUT?CrimsonMoves.swung(HEAVY_CUT,0,false,false):CrimsonMoves.swung(HEAVY,lands(n),false,LEFT[n]);
        return new double[]{at[0]+on[0]+BEYOND[n],at[1]+on[1],StandPresence.UP+at[2]+on[2]};
    }
    @Test void eachFistIsOnThemWhereverTheyStand(){
        for(int n=0;n<KingCrimsonRules.HEAVY_BLOWS;n++)for(float far=.7f;far<=StarPlatinumRules.REACH_BIG+.5;far+=.35f)for(double up:new double[]{-.2,0,.4})for(double tall:new double[]{1.8,1.95}){
            double[] p=point(n,far,up,tall);
            // (someone right before its user it strikes on through; one at the very end of its reach it only just comes to)
            if(far<(n==CUT?2.7:2.5))assertTrue(p[0]>far-.06,"blow "+n+": as far as they are and on through them, "+far+": "+p[0]);
            else if(far>3.3)assertTrue(p[0]>far-(far<=StarPlatinumRules.REACH_BIG+.3?.75:1),"blow "+n+": near enough to them, "+far+": "+p[0]);
            else assertEquals(far,p[0],.06,"blow "+n+": as far ahead as they are, "+far);
            assertEquals(0,p[1],.25,"blow "+n+": on its user's line, no further off it than a head is wide to a side, "+far);
            double high=up+tall*HIGH[n];float raise=(n==CUT?strikes(n,far,up,tall,0):stands(lands(n),far,up,tall))[2];
            if(raise>CrimsonPunch.DOWN+1e-4&&raise<CrimsonPunch.HIGH-1e-4)assertEquals(high,p[2],n==2?.16:.06,"blow "+n+": as high up them as it is meant to (the third on its way down through there), "+up);
            else assertEquals(high,p[2],.5,"blow "+n+": as near as its hips may go, "+up+", "+tall);
        }
        // the pit of the stomach, the head, the shoulders, the chin, through the chest
        assertTrue(HIGH[1]>HIGH[0]&&HIGH[3]>HIGH[1]&&HIGH[2]<HIGH[1]);
    }
    /** (2.244.1) Right before its user from the first blow to the last, and no jump but the last's. */
    @Test void itStandsRightBeforeItsUserAndNeverJumpsBeforeTheLast(){
        for(float far=.6f;far<=4.6f;far+=.4f){
            float[] last=null;
            for(float t=0;t<=lands(CUT)+WAITS;t+=FRAME){
                float[] at=stands(t,far,0,1.8);
                assertTrue(Math.abs(at[1])<.25f,"to a side by "+at[1]+" at "+t+", "+far+" off");
                assertTrue(at[0]>=CrimsonPunch.NEAR-1e-4&&at[0]<=CrimsonPunch.FAR+1e-4,"before its user by "+at[0]+" at "+t+", "+far+" off");
                if(last!=null)for(int i=0;i<3;i++)assertTrue(Math.abs(at[i]-last[i])<.3,"a jump of "+(at[i]-last[i])+" at "+t+", "+far+" off");
                last=at;
            }
            // wound up it is well back from where it strikes, the last most of all: the cut takes it that far in at once
            float[] wound=stands(lands(CUT)-.05f,far,0,1.8),in=strikes(CUT,far,0,1.8,0);
            assertTrue(in[0]-wound[0]>=LEAST[CUT]-1e-3,"the cut is seen: "+(in[0]-wound[0]));
            // (its fist is drawn back past its user's head: it is further out from them for that)
            assertTrue(wound[0]>=CrimsonPunch.NEAR+CLEARS[CUT]-1e-4);
        }
        for(int n=0;n<CUT;n++){
            assertEquals(1,back(lands(n)-LUNGE),.02,"wound up a step back, blow "+n);assertEquals(0,back(lands(n)),.01,"and in with its fist");
            for(float far:new float[]{1,2.4f,3.2f}){float in=strikes(n,far,0,1.8,0)[0]-strikes(n,far,0,1.8,1)[0];assertTrue(in>=LEAST[n]-1e-3&&in<=STEPS[n]+1e-3,"a step of "+in);}
        }
        assertEquals(1,back(lands(CUT)+.2f),1e-5,"the last is never seen to go in");
    }
    /** Held to the end or let go anywhere, cut short or not: it takes its place and goes back to its user without a jump. */
    @Test void itTakesItsPlaceAndGoesBack(){
        for(float early:new float[]{0,.049f})for(float let=0;let<3.3f;let+=.13f)for(boolean stops:new boolean[]{false,true}){
            var h=heavy();if(stops)h.stopped=let;else h.let=h.heard=let;
            boolean lasts=!stops&&h.last()==CUT;if(lasts)h.cutAt=lands(CUT)-early;
            float ends=h.ends(),has=0,engage=0,gathers=0;
            for(float t=0;t<=5;t+=FRAME){
                boolean cut=lasts&&t>=h.cutAt&&t-FRAME<h.cutAt;
                float a=has(t,ends,h.cutAt,h.isStopped()),e=engage(t,ends,h.cutAt,h.isStopped()),g=gathers(h,t);
                assertTrue(a>=0&&a<=1&&e>=0&&e<=1.0001f&&g>=0&&g<=1.0001f,"at "+t);
                assertTrue(Math.abs(a-has)<.24,"its pose taken at once at "+t+", let go at "+let);
                assertTrue(Math.abs(e-engage)<.3,"it jumps at "+t+", let go at "+let+": "+engage+" to "+e);
                assertTrue(cut||Math.abs(g-gathers)<.4,"its light jumps at "+t);
                has=a;engage=e;gathers=g;
            }
            assertEquals(0,has,1e-6);assertEquals(0,engage,1e-6);assertEquals(0,gathers,.01);
            assertTrue(shows(h,h.end())&&!shows(h,h.end()+.01f)&&!shows(h,-.01f));
            if(!stops&&!lasts)assertTrue(ends>=lands(h.last())+HOLDS-1e-6&&ends>=let-1e-6,"the blow it was throwing lands first");
        }
        // in its place by the time the first goes, and until it is over
        assertEquals(1,engage(lands(0)-.1f,9,NOT,false),1e-3);assertEquals(1,has(lands(3),9,NOT,false),0);
        assertEquals(1,engage(lands(CUT)+.1f,9,lands(CUT),false),0,"it stays where it struck for a while");
    }
    /** E let go and heard of late (another's): what is drawn does not begin to go back in the past. */
    @Test void whatIsHeardOfLateDoesNotJump(){
        var h=heavy();h.let=.7f;h.heard=.95f;assertEquals(0,h.last());assertEquals(.95f,h.ends(),1e-6);
        var held=heavy();assertEquals(CUT,held.last());assertEquals(lands(CUT)+WAITS,held.ends(),1e-6,"never told of: it waits, and lets go");
        assertEquals(lands(CUT)+RESTS,cut(lands(CUT)).ends(),1e-6);
    }
    /** The stand is cut in the frame the word comes in, with whom it throws, not a frame or two after them; a word that comes late cuts it as it comes. */
    @Test void theCutIsWithWhomItThrows(){
        assertEquals(2.778f,comes(2.8f,2.778f),0,"the word is a little ahead of this clock");
        assertEquals(2.95f,comes(2.95f,2.97f),0,"told of late, drawn from its press here: as it comes");
        var h=new Heavy(0,55,StandRush.ticks,30,9);h.cutAt=comes(lands(CUT),h.age(.56f));
        assertEquals(0,since(h,.56f),1e-6,"drawn cut in that very frame");
    }
    /** "마지막타만 시간이 날아가서 모션이 끊겨보이게": the four before are seen to go in, the fifth is wound up and is in. */
    @Test void onlyTheLastIsCut(){
        for(int n=0;n<CUT;n++){
            double most=0;float[] was=null;
            for(float t=lands(n)-.2f;t<=lands(n)+.1f;t+=FRAME){float[] at=CrimsonMoves.swung(HEAVY,t,false,LEFT[n]);if(was!=null)most=Math.max(most,Math.hypot(Math.hypot(at[0]-was[0],at[1]-was[1]),at[2]-was[2]));was=at;}
            assertTrue(most<.75,"blow "+n+" is seen all the way: "+most+" blocks in a frame at the most");
        }
        float[] wound=CrimsonMoves.swung(HEAVY,lands(CUT),false,false),in=CrimsonMoves.swung(HEAVY_CUT,0,false,false);
        assertTrue(in[0]-wound[0]>1,"wound up behind, then out before it: "+wound[0]+" to "+in[0]);
        assertEquals(CUT,blow(lands(CUT)-.01f));assertEquals(CUT,blow(9));
        for(int n=0;n<CUT;n++){assertEquals(n,blow(lands(n)));assertEquals(n,blow(lands(n)+HOLDS-.001f),"held where it landed");}
    }

    // ───────────────────────── whom it strikes, and what it knocks away ─────────────────────────

    @Test void theyAreJoltedTheWayEachBlowGoes(){
        Vec3d f=Vec3d.fromPolar(0,0);
        for(int n=0;n<=CUT;n++){assertEquals(1,goes(n,f).length(),1e-6);assertTrue(goes(n,f).dotProduct(f)>.3,"on, away from the stand");}
        assertTrue(goes(1,f).x<-.7,"the left hook to its right (facing south: west)");assertTrue(goes(2,f).y<-.7,"the chop down");assertTrue(goes(3,f).y>.7,"the uppercut up");
        for(int n=0;n<CUT;n++){
            DiamondRushHits.Knock was=null;
            for(float v=0;v<=JOLTS[n]+.05f;v+=FRAME){
                var k=knock(n,v,0);
                assertTrue(Math.abs(k.lean())<40&&Math.abs(k.spin())<45&&k.up()<.7&&k.up()>-1e-6&&Math.abs(k.back())<.5,"blow "+n+" at "+v+": "+k);
                if(was!=null&&v>FRAME*2)assertTrue(Math.abs(k.lean()-was.lean())<9&&Math.abs(k.spin()-was.spin())<14&&Math.abs(k.up()-was.up())<.15&&Math.abs(k.back()-was.back())<.16,"blow "+n+" jumps at "+v+": "+was+" to "+k);
                was=k;
            }
            assertEquals(0,Math.abs(was.back())+Math.abs(was.up())+Math.abs(was.lean())+Math.abs(was.spin()),1e-3,"and still again");
            assertEquals(1,jolted(n,.1f),1e-6);assertEquals(0,jolted(n,JOLTS[n]),1e-6);assertEquals(0,jolted(n,-.01f),0);
        }
        // doubled up over the first, the head thrown round by the second, down by the third, up by the fourth
        assertTrue(jolt(0,.1f,1,1).joint[MotionPose.BODY][0]>25);assertTrue(Math.abs(jolt(1,.1f,1,1).joint[MotionPose.HEAD][1])>30);
        assertTrue(jolt(2,.1f,1,1).joint[MotionPose.HEAD][0]>15&&jolt(2,.1f,1,1).bob>3);assertTrue(jolt(3,.1f,1,1).joint[MotionPose.HEAD][0]<-25);
        // their back to it: the other way
        assertTrue(jolt(1,.1f,1,-1).joint[MotionPose.HEAD][1]*jolt(1,.1f,1,1).joint[MotionPose.HEAD][1]<0);
    }
    /** The phantom that knocks something away has its fist on it, however it does and whichever way it came from; its feet are not in the ground; it is gone within half a second. */
    @Test void thePhantomsFistIsOnWhatItKnocksAway(){
        for(int how:new int[]{BACKHAND,DOWN,OTHER})for(float yaw=-180;yaw<180;yaw+=45){
            var b=new Bat(1,new Vec3d(3,1.4,-2),yaw,how,-5,5);Vec3d feet=swats(b);
            assertEquals(0,CrimsonPunch.world(feet,faces(b),1,arm(b,false)).distanceTo(b.place()),1e-6);
            assertTrue(feet.y<b.place().y,"it stands under it");
            assertTrue(b.place().subtract(feet).dotProduct(Vec3d.fromPolar(0,yaw))>-.05,"it is not behind it");
            // the light after its fist ends on it, and has come some way round
            Vec3d[] way=arc(b);assertEquals(0,way[way.length-1].distanceTo(b.place()),1e-6);assertTrue(way[0].distanceTo(b.place())>.8);
            assertEquals(1.2,swats(new Bat(1,new Vec3d(3,1.4,-2),yaw,how,1.2,5)).y,1e-9,"not in the ground");
        }
        assertTrue(BAT_LASTS<=.5f&&LEFT_LASTS<=.8f);
    }
    /** It stands to one side of its user, where their camera sees it past them: at their left, away from the stand itself; at their right for what comes from there. */
    /** (2.244.1: the stand itself is right before its user; what comes from straight before them is met from either side of it by turns.) */
    @Test void thePhantomThatKnocksThingsAwayIsSeenPastItsUserAndPastTheStand(){
        for(float yaw:new float[]{-90,0,37})for(int nth=0;nth<4;nth++)for(float off:new float[]{-70,-30,-6,-4,0,4,6,40,70}){
            int how=how(yaw+off,yaw,nth);assertEquals(off>=SIDE_FROM?OTHER:nth%2==0?BACKHAND:off<=-SIDE_FROM?DOWN:OTHER,how);
            // (its user at 0, 0, the thing struck KingCrimsonRules.HEAVY_NEAR blocks out)
            Vec3d place=Vec3d.fromPolar(0,yaw+off).multiply(KingCrimsonRules.HEAVY_NEAR).add(0,1.12,0),f=Vec3d.fromPolar(0,yaw),r=new Vec3d(-f.z,0,f.x),at=swats(new Bat(1,place,yaw+off,how,0,5));
            double side=at.dotProduct(r),ahead=at.dotProduct(f);
            if(off==0)assertTrue(Math.abs(side)>.85&&Math.abs(side)<1.4&&ahead>1,how+": "+side+" "+ahead);
            assertTrue(how==OTHER?side>.75:side<-.75,"clear of the stand, "+off+" "+how+": "+side);
            assertTrue(Math.hypot(side,ahead)>1.2,"not in its user");
        }
    }
    @Test void aBlowKnowsWhomItMet(){
        var there=new Met(4,KingCrimsonHeavy.STRUCK,Vec3d.ZERO,Vec3d.ZERO,1.8f);var guards=new Met(5,KingCrimsonHeavy.GUARDED,Vec3d.ZERO,Vec3d.ZERO,1.8f);
        var b=new Blow(1,.9f,List.of(there,guards));
        assertSame(there,b.of(4));assertNull(b.of(6));assertTrue(b.struck()&&!b.guarded());
        assertTrue(new Blow(1,.9f,List.of(guards)).guarded());assertFalse(new Blow(1,.9f,List.of()).guarded(),"no one there");
        var h=heavy();h.blows[1]=b;assertNull(h.landed(.8f));assertSame(b,h.landed(1));
    }

    // ───────────────────────── where it is wired in ─────────────────────────

    private static String read(String f)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/"+f));}
    @Test void itIsWiredInWhereEverySkillOfAStandIs()throws Exception{
        String keys=read("mixin/client/KeyboardMixin.java");
        assertTrue(keys.indexOf("CrimsonHeavy.key(")>0&&keys.indexOf("CrimsonHeavy.key(")<keys.indexOf("StandRush.key("),"its E before the rush's");
        assertTrue(read("client/CelestialFallClient.java").contains("CrimsonHeavy.initialize()"));
        assertTrue(read("client/stand/StandRush.java").contains("||CrimsonHeavy.striking(id)"),"its user does nothing else and walks as through a rush");
        String fx=read("client/stand/StandRushFx.java");
        for(String each:new String[]{"prepare(mc","alpha(m)","additive(m)","tex(m)","frame(f,camera)"})assertTrue(fx.contains("CrimsonHeavyFx."+each),each);
        for(String f:new String[]{"client/CombatClient","client/TrainingDummyModel"})assertTrue(read(f+".java").contains("CrimsonHeavy.limbs("),f);
        for(String f:new String[]{"mixin/client/StoneLassoBodyMixin","client/TrainingDummyRenderer"})assertTrue(read(f+".java").contains("CrimsonHeavy.turn("),f);
        for(String f:new String[]{"mixin/client/BeatdownRenderMixin","client/kageno/HitFeedback"})assertTrue(read(f+".java").contains("CrimsonHeavy.offset("),f);
        assertTrue(read("client/kageno/KagenoCamera.java").contains("CrimsonHeavy.shake(delta)"));
        assertTrue(read("client/stand/CrimsonClone.java").contains("CrimsonHeavy.apartOver()"),"thrown in the time erased it ends with it");
        // its sounds: the mod's own strong punch, and the user's own recording of time erased
        String heavy=read("client/stand/CrimsonHeavy.java");
        assertTrue(heavy.contains("\"star_platinum_heavy_hit\"")&&heavy.contains("\"king_crimson_erase\""));
    }
    /** (2.244.0) E let go of is counted here as the server counts it, whichever of the two clocks was ahead: the blow on its way in is thrown by both or by neither. */
    @Test void eLetGoOfIsCountedAsTheServerCountsIt(){
        int lands=dev.sangwoo.celestialfall.stand.KingCrimsonRules.heavyAt(2),goes=lands-dev.sangwoo.celestialfall.stand.KingCrimsonRules.HEAVY_GOES;
        for(long pressed=1000;pressed<1003;pressed++)for(long now=pressed-2;now<=pressed+6;now++)for(int ticks=goes-3;ticks<=goes+3;ticks++){
            // (KingCrimsonHeavy.start: from the press as it was told of, or from when it begins if that is earlier; letGo: to the release as it was told of)
            long delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed),server=Math.max(0,pressed+ticks-(now-delta));
            assertEquals(server,CrimsonHeavy.held(pressed+ticks,pressed,now,0),"pressed "+pressed+", begun "+now+", held "+ticks);
            assertEquals(server+20,CrimsonHeavy.held(pressed+ticks,pressed,now,20),"time erased out of it");
        }
        // not told of yet: from the press
        assertEquals(7,CrimsonHeavy.held(1007,1000,Long.MIN_VALUE,0));assertEquals(0,CrimsonHeavy.held(999,1000,Long.MIN_VALUE,0));
    }
    /** What comes at its user from afar ends at the fists from the very tick they knock it away, and is not moved there or back in one frame. */
    @Test void whatIsKnockedAwayIsNotMovedInOneFrame(){
        float from=dev.sangwoo.celestialfall.stand.KingCrimsonRules.HEAVY_BATS/20f,over=1.2f,last=0;
        for(int i=0;i<=120;i++){
            float t=i/60f,k=CrimsonHeavy.stops(t,t<over,t<over?t:over);
            assertTrue(k>=0&&k<=1);assertTrue(Math.abs(k-last)<.27f,"one frame at "+t+": "+last+" to "+k);last=k;
            if(t>=from&&t<over)assertEquals(1,k,1e-4,"stopped at the fists at "+t);
        }
        assertEquals(0,last,1e-6);assertEquals(0,CrimsonHeavy.stops(0,true,0),1e-6);assertEquals(0,CrimsonHeavy.stops(.5f,false,-9),1e-6);
    }
}
