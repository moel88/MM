package dev.sangwoo.celestialfall;

import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.TimeSkip;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's E, the heavy blows, in numbers (2.241.0, user request: "이번에는 e스킬 만들자 얘는 러시대신에 묵직하게 여러번 때리는걸로",
 * "e스킬 누를때마다 한 방 말고 홀드로 다시 바꾸자", "그리고 e스킬은 원거리공격 쳐낼 수 있게"; the user's choices of what was shown to them:
 * "5방, 합 45", 약 3초 동안 8, 8, 8, 8에 마지막이 13, 쿨타임 12초; 마지막 한 방 "멀리 날아감").
 */
class KingCrimsonHeavyTest {
    @Test void fiveBlowsDealFortyFiveInAboutThreeSeconds(){
        assertEquals(5,HEAVY_BLOWS);assertEquals(4,HEAVY_CUT,"the fifth is the one whose time flies away");
        float sum=0;for(int k=0;k<HEAVY_BLOWS;k++){assertEquals(k==HEAVY_CUT?13:8,heavyDeals(k),0);sum+=heavyDeals(k);}
        assertEquals(45,sum,0);
        assertTrue(heavyAt(HEAVY_CUT)>=50&&heavyAt(HEAVY_CUT)<=60,"about three seconds: "+heavyAt(HEAVY_CUT));
        // slowly, one by one: half a second and more between them, the last wound up longest
        for(int k=1;k<HEAVY_BLOWS;k++)assertTrue(heavyAt(k)-heavyAt(k-1)>=11,"blow "+k+" comes "+(heavyAt(k)-heavyAt(k-1))+" ticks after the one before");
        for(int k=1;k<HEAVY_CUT;k++)assertTrue(heavyAt(HEAVY_CUT)-heavyAt(HEAVY_CUT-1)>heavyAt(k)-heavyAt(k-1));
        for(int age=-3;age<=HEAVY_LENGTH+3;age++){int blow=heavyBlow(age);if(blow>=0)assertEquals(age,heavyAt(blow));}
        assertEquals(12*20,HEAVY_COOLDOWN);assertEquals(1240,heavyReady(1000));
    }
    /** "홀드": as long as E is held; let go, no further than the blow whose arm is on its way in already; a tap is one of them. */
    @Test void itStopsAsItIsLetGo(){
        for(long held=0;held<heavyAt(1)-HEAVY_GOES;held++)assertEquals(0,heavyLast(held),"held "+held);
        for(int k=1;k<HEAVY_BLOWS;k++){
            assertEquals(k-1,heavyLast(heavyAt(k)-HEAVY_GOES-1),"still winding blow "+k+" up");
            assertEquals(k,heavyLast(heavyAt(k)-HEAVY_GOES),"it is on its way in");
        }
        assertEquals(HEAVY_CUT,heavyLast(HEAVY_HELD));assertEquals(HEAVY_LENGTH,heavyOver(HEAVY_HELD));
        // over as it is let go, but never before the blow it is throwing has landed
        for(long held=0;held<heavyAt(HEAVY_CUT)-HEAVY_GOES;held++){
            long over=heavyOver(held);int last=heavyLast(held);
            assertTrue(over>=held&&over>=heavyAt(last)+HEAVY_AFTER&&over<=Math.max(held,heavyAt(last)+HEAVY_AFTER),"held "+held+": over at "+over);
        }
        assertTrue(HEAVY_LENGTH-heavyAt(HEAVY_CUT)<=14,"and free again soon after the last");
    }
    /** What every blow that keeps someone where they are does (rules/common/hit-reactions.md): held until the next could land and two ticks. */
    @Test void whomItStrikesAreHeldUntilTheNext(){
        for(int k=0;k<HEAVY_CUT;k++)assertEquals(heavyAt(k+1)-heavyAt(k)+2,heavyHolds(k));
        assertTrue(heavyHolds(HEAVY_CUT)>0&&heavyHolds(HEAVY_CUT)<=20);
        // the third breaks a guard held through the first two (combat: 18 and five for each of its damage, a hundred breaks it)
        float pressure=0;int broken=-1;for(int k=0;k<HEAVY_BLOWS&&broken<0;k++){pressure+=Math.min(45,18+heavyDeals(k)*5);if(pressure>=100)broken=k;}
        assertEquals(1,broken/2,"by the third: "+broken);
    }
    @Test void itsWayIsARushsAsFarAsAStrongPunch(){
        assertTrue(heavyLane(2,0,0,.3)&&heavyLane(StarPlatinumRules.REACH_BIG,0,0,.3));
        assertFalse(heavyLane(-.6,0,0,.3),"no one behind");assertFalse(heavyLane(StarPlatinumRules.REACH_BIG+.4,0,0,.3));
        assertTrue(heavyLane(2,StarPlatinumRules.RUSH_HALF_WIDTH+.2,0,.3)&&!heavyLane(2,StarPlatinumRules.RUSH_HALF_WIDTH+.4,0,.3));
        assertFalse(heavyLane(2,0,StarPlatinumRules.HIGH+.1,.3)||heavyLane(2,0,StarPlatinumRules.LOW-.1,.3));
    }
    /** "멀리 날아감": the first of their way is gone with the time; from there on they fly as anyone thrown off the ground does. */
    @Test void theLastThrowsThemFar(){
        double x=HEAVY_GONE,y=HEAVY_UP,vx=HEAVY_THROW,vy=HEAVY_THROW_UP;int t=0;
        while(y>0&&t++<60){x+=vx;y+=vy;vx*=.91;vy=(vy-.08)*.98;}
        assertTrue(x>=10&&x<=14,"ten blocks and more: "+x);
        assertTrue(HEAVY_GONE>=1.5&&HEAVY_GONE<=3,"far enough on already to be seen to be: "+HEAVY_GONE);
    }
    /** (engine.TimeSkip) Struck out of it by another King Crimson's clone it goes on from just short of its last blow. */
    @Test void timeErasedOutOfItLeavesItsLastBlow(){
        int from=TimeSkip.from(HEAVY_LENGTH);
        assertTrue(from<heavyAt(HEAVY_CUT)&&heavyAt(HEAVY_CUT)-from<=5,"from "+from);assertTrue(from>heavyAt(HEAVY_CUT-1));
    }

    // ───────────────────────── what it knocks away ─────────────────────────

    @Test void whatComesFromInFrontAndFromFarOffIsKnockedAway(){
        // facing south (yaw 0: +z)
        assertTrue(heavyFront(0,6,0)&&heavyFront(5,5,0)&&heavyFront(-5,5,0));assertFalse(heavyFront(0,-6,0)||heavyFront(6,0,0)||heavyFront(-6,0,0)||heavyFront(0,0,0));
        // and whichever way they face
        for(float yaw=-540;yaw<=540;yaw+=30){
            double a=Math.toRadians(yaw),x=-Math.sin(a)*8,z=Math.cos(a)*8;
            assertTrue(heavyFront(x,z,yaw),"at "+yaw);assertFalse(heavyFront(-x,-z,yaw),"behind at "+yaw);
        }
        // farther than any fist of a stand's reaches: a fist's blow is never one of these
        assertTrue(HEAVY_FAR>=StarPlatinumRules.REACH_BIG+.3,"beyond where a fist reaches a body's edge");
        assertFalse(heavyFar(0,StarPlatinumRules.REACH_BIG));assertTrue(heavyFar(3.5,3.5));
        assertTrue(HEAVY_BATS<heavyAt(0),"before its first blow lands already");
    }
    /** What is drawn reaching out of the distance at its user ends where their fists meet it, not on the body. */
    @Test void whatReachesOutEndsAtTheFists()throws Exception{
        // out of the distance at its user, or on past them: as far as their fists, HEAVY_NEAR from them
        for(double off:new double[]{0,.4,.9})for(double far:new double[]{5,8,12})
            assertEquals(HEAVY_NEAR,Math.hypot(off,far-heavyStops(off,far,0,-(far+2))*(far+2)),1e-6,far+" off, "+off+" aside");
        assertTrue(Double.isNaN(heavyStops(1.5,8,0,-10)),"past them at a distance");assertTrue(Double.isNaN(heavyStops(0,8,0,-5)),"not so far");
        assertTrue(Double.isNaN(heavyStops(0,8,0,5)),"the other way");assertTrue(Double.isNaN(heavyStops(0,8,0,0)),"nowhere");
        // and those that reach out or fly by a reckoning of their own ask (the harm is refused either way: this is what is seen)
        for(var f:new String[]{"StonePunch","StoneSeverRender","StandAttack","DiamondBloodFx"})assertTrue(read("client/stand/"+f+".java").contains("CrimsonHeavy.before("),f);
        assertTrue(read("client/isosang/SwordVolley.java").contains("CrimsonHeavy.before("));
        assertTrue(read("xchara/XCharaShot.java").contains("KingCrimsonHeavy.met("));assertTrue(read("stand/CrazyDiamondBlood.java").contains("KingCrimsonHeavy.meets("));
    }
    /** What flies by itself is met as it comes near, however fast; what passes, stands still or goes away is not. */
    @Test void whatFliesIsMetOnItsWay(){
        for(double speed:new double[]{.4,1,3,6,20})for(double off:new double[]{0,.5,1.5}){
            double x=0;boolean met=false;
            for(double z=30;z>-6&&!met;z-=speed){
                double t=heavyMeets(off,0,z,0,0,-speed);if(Double.isNaN(t))continue;
                met=true;assertTrue(t>=0&&t<=1);x=Math.hypot(off,z-speed*t);
                assertTrue(z-speed*t>0,"before it reaches them");assertTrue(x<=HEAVY_NEAR+1e-6,"at its fists: "+x);assertTrue(x>HEAVY_NEAR-1e-6||z<=HEAVY_NEAR+1e-6);
            }
            assertTrue(met,"speed "+speed+", "+off+" off");
        }
        assertTrue(Double.isNaN(heavyMeets(0,0,5,0,0,.5)),"going away");assertTrue(Double.isNaN(heavyMeets(0,0,1,0,0,0)),"lying there");
        assertTrue(Double.isNaN(heavyMeets(4,0,4,0,0,-3)),"passing them by");assertTrue(Double.isNaN(heavyMeets(0,0,9,0,0,-1)),"not here yet");
        assertEquals(0,heavyMeets(0,0,1.5,0,0,-1),0,"there already");
    }

    // ───────────────────────── the rest of the server ─────────────────────────

    private static String read(String f)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/"+f));}
    /** It holds and locks its user as a rush does and ends as one does: whoever asks a rush asks it. */
    @Test void theRestOfTheServerAsksItAsARush()throws Exception{
        String rush=read("stand/StarPlatinumRush.java");
        for(String each:new String[]{"||KingCrimsonHeavy.striking(p)","return KingCrimsonHeavy.begun(p)","KingCrimsonHeavy.struck(p)"})assertTrue(rush.contains(each),each);
        String stands=read("stand/StandManager.java");
        assertTrue(stands.contains("KingCrimsonHeavy.initialize()")&&stands.contains("KingCrimsonHeavy.forget("));
        String skill=read("stand/KingCrimsonHeavy.java");
        assertTrue(skill.contains("Attacks.register(SKILL)")&&skill.contains("TimeSkip.register(KingCrimsonHeavy::skip)"));
        assertTrue(read("boss/BossThreats.java").contains("KingCrimsonHeavy.coming("),"the bosses see it coming");
    }
    /** Whatever would harm its user, or take hold of them without, is asked for in one place each, with nothing to add for a new character. */
    @Test void whatItKnocksAwayIsAskedInOnePlace()throws Exception{
        assertTrue(read("mixin/LivingCombatMixin.java").contains("KingCrimsonHeavy.bats(p,source)"));
        assertTrue(read("combat/CombatManager.java").contains("KingCrimsonHeavy.bats(e,by)"));
        // but for an ultimate or an area attack: every press taken says which it was, and a boss's mind says it of its own
        String attacks=read("engine/Attacks.java");
        assertTrue(attacks.contains("began(p,code)")&&attacks.contains("began(p,0)"));
        assertTrue(attacks.contains("code==SkillKeys.G||code==SkillKeys.H"));
        assertTrue(read("boss/XCharaBrain.java").contains("Attacks.began(boss,"));
        assertTrue(SkillKeys.H>=SkillKeys.G);
        // a pull is nothing a fist could strike
        assertFalse(read("stand/StarPlatinumInhale.java").contains("CombatManager.untouchable(e,p)"));
    }
}
