package dev.sangwoo.celestialfall;

import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's R in numbers (2.235.0, user request: "R스킬은 홀드와 그냥 R이 있고 쿨타임은 둘이 공유해 그냥 R을 누르면 적에게
 * 강펀치를 날리고 배가 동그라미 모양으로 뚫려 그리고 출혈 R홀드는 시간이 날아가고 적의 뒤로 순식간에 이동해서 적의 배에 손을 넣고 뚫은
 * 상태에서 3초동안 넣고 빼버려 이것도 출혈데미지가 있어 시간이 날아갈때는 적이 자기도 모르게 자동으로 스킬 하나를 쓰거나 2~5칸 랜덤한
 * 방향으로 움직이거나 ... 가드를 올릴 수 있어"): what the user said of it, and the numbers they were told it would have
 * (health 400; tapped 12 and a bleed of 10; held 10, 10 and a bleed of 15; a rest of 25 seconds).
 */
class KingCrimsonRulesTest {
    @Test void tappedOrHeldItRestsTwentyFiveSecondsFromItsEnd(){
        assertEquals(25*20,COOLDOWN);assertEquals(1500,ready(1000));
        // held as long as the other stands' keys that are tapped or held
        assertEquals(StoneFreeRules.T_HOLD,R_HOLD);
    }
    @Test void whatItDealsIsWhatWasTold(){
        assertEquals(12,PUNCH_DAMAGE,0);assertEquals(10,PUNCH_BLEED*BLEED_TICKS,1e-6,"the tap's bleed in all");
        assertEquals(10,STAB_DAMAGE,0);assertEquals(10,RIP_DAMAGE,0);assertEquals(15,ERASE_BLEED*BLEED_TICKS,1e-6,"the hold's bleed in all");
        assertEquals(8,PUNCH_GUARDED,0);assertEquals(CrazyDiamondRules.PUNCH_GUARDED,PUNCH_GUARDED,0,"through a guard what Crazy Diamond's lets through");
    }
    /** One bleed, five seconds of it, dealt once a second. */
    @Test void theBleedDealsOnceASecondFiveTimesAndIsOver(){
        int dealt=0;for(long age=-5;age<=BLEED_LENGTH+60;age++)if(bleeds(age)){dealt++;assertEquals(0,age%20);assertTrue(age>=20&&age<=100,"at "+age);}
        assertEquals(5,dealt);assertEquals(100,BLEED_LENGTH);assertFalse(bleeds(0),"nothing as it opens: the blow itself was");
    }
    /** The strong punches' way and their time. */
    @Test void thePunchIsAsLongAndAsFastAsTheOtherStrongPunches(){
        assertEquals(CrazyDiamondRules.PUNCH_CONTACT,PUNCH_CONTACT);assertEquals(CrazyDiamondRules.PUNCH_LENGTH,PUNCH_LENGTH);
        for(double ahead=-1;ahead<6;ahead+=.1)for(double side=-2;side<=2;side+=.25)for(double up:new double[]{-2,-1,0,1,2.5,3.2})
            assertEquals(CrazyDiamondRules.punchLane(ahead,side,up,.3),punchLane(ahead,side,up,.3),"at "+ahead+", "+side+", "+up);
        assertTrue(punchLane(StarPlatinumRules.REACH_BIG,0,0,.3));assertFalse(punchLane(-.5,0,0,.3),"no one behind");
        assertTrue(PUNCH_THROWS>=2&&PUNCH_THROWS<=4,"they hang on its arm just long enough to be seen on it");
        assertTrue(PUNCH_CONTACT+PUNCH_THROWS<PUNCH_LENGTH);
        assertTrue(FLING_GUARDED<1&&FLING_GUARDED>0);
    }
    /** Whom it erases time for: the one its user looks at, some way off their line as well, twelve blocks off at the most. */
    @Test void itTakesTheOneItsUserLooksAt(){
        // eyes 1.62 up, looking level along +x: a body (feet on the ground, .3 to each side) straight ahead
        assertEquals(0,looks(0,1.62,0,1,0,0,6,0,1.8,0,.3),1e-9);
        assertEquals(0,looks(0,1.62,0,1,0,0,ERASE_REACH,0,1.8,0,.3),1e-9,"as far as it reaches");
        assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,ERASE_REACH+.4,0,1.8,0,.3)),"too far off");
        assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,-3,0,1.8,0,.3)),"behind them");
        // a little off to a side is still them, well off is not; the further, the more
        assertTrue(looks(0,1.62,0,1,0,0,5,0,1.8,.7,.3)>.5);
        assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,5,0,1.8,1.2,.3)));
        assertFalse(Double.isNaN(looks(0,1.62,0,1,0,0,11,0,1.8,.95,.3)));assertTrue(Double.isNaN(looks(0,1.62,0,1,0,0,2,0,1.8,.95,.3)));
        // looking over their head or at their feet
        double a=Math.toRadians(40);assertTrue(Double.isNaN(looks(0,1.62,0,Math.cos(a),Math.sin(a),0,5,0,1.8,0,.3)),"over them");
        double b=Math.atan2(-1.62,4);assertFalse(Double.isNaN(looks(0,1.62,0,Math.cos(b),Math.sin(b),0,4,0,1.8,0,.3)),"at their feet");
        // of two it takes the one nearer the line; of two as near it, the nearer one
        assertTrue(chooses(.1,9)<chooses(.8,4));assertTrue(chooses(.2,3)<chooses(.2,9));
    }
    /** Time jumps as the picture over its user's screen has closed, wherever the server is by then; never before the word of it could be out. */
    @Test void timeJumpsWhenThePictureHasCoveredTheScreen(){
        assertEquals(100+ERASE_JUMP,jump(100,-1),"a press the server has no time for");
        assertEquals(97+ERASE_JUMP,jump(100,97),"from the press on its presser's own clock");
        assertEquals(100+ERASE_LEAST,jump(100,60),"one from long ago");
        assertEquals(100+ERASE_JUMP,jump(100,130),"one from ahead of the server's clock");
    }
    /** "적의 배에 손을 넣고 뚫은 상태에서 3초동안 넣고 빼버려", "2~5칸 랜덤한 방향으로 움직이거나" */
    @Test void itsArmIsInThemForTheUsersThreeSeconds(){
        assertEquals(3*20,HELD_TICKS);assertEquals(2,MOVE_LEAST,0);assertEquals(5,MOVE_MOST,0);
        // (2.235.0's film: at 3 it went through them while the picture still swept across its user's screen, and its user never saw it)
        assertTrue(STAB_AFTER>=5&&STAB_AFTER<=7,"through them within a third of a second, as the picture has cleared: "+STAB_AFTER);
        assertTrue(DEEPER_AFTER>15&&DEEPER_AFTER<HELD_TICKS-15,"further in about halfway");
        assertEquals(4,java.util.stream.IntStream.of(SKILL,MOVED,GUARDS,NOTHING).distinct().count());
        // behind them, clear of their body and of the stand between the two
        assertTrue(BEHIND>1.5&&BEHIND<2.5&&BESIDE>.6);
        // up off their feet at once, and there until it is torn out
        assertEquals(0,lifted(0),0);assertEquals(1,lifted(LIFT_TICKS),1e-9);assertEquals(1,lifted(500),0);assertEquals(0,lifted(-3),0);
        double last=0;for(double t=0;t<=LIFT_TICKS;t+=.05){double now=lifted(t);assertTrue(now>=last&&now-last<.05);last=now;}
        assertTrue(LIFT>.3&&LIFT<.6);
    }
    @Test void aGuardDoesNotStopItsArmNorArmourTheBleed()throws Exception{
        String root="src/main/resources/data/";
        String shield=Files.readString(Path.of(root+"minecraft/tags/damage_type/bypasses_shield.json")),armor=Files.readString(Path.of(root+"minecraft/tags/damage_type/bypasses_armor.json")),
            quiet=Files.readString(Path.of(root+"minecraft/tags/damage_type/no_impact.json"));
        for(String type:new String[]{"king_crimson_pierce","king_crimson_bleed"}){
            assertTrue(shield.contains("\"celestialfall:"+type+"\""),type);
            assertTrue(Files.exists(Path.of(root+"celestialfall/damage_type/"+type+".json")),type);
        }
        assertTrue(armor.contains("\"celestialfall:king_crimson_bleed\""));assertFalse(armor.contains("king_crimson_pierce"),"armour takes its share of the arm's");
        assertTrue(quiet.contains("\"celestialfall:king_crimson_bleed\""),"the bleed jolts no one");assertFalse(quiet.contains("king_crimson_pierce"));
        for(String lang:new String[]{"ko_kr","en_us"}){
            String text=Files.readString(Path.of("src/main/resources/assets/celestialfall/lang/"+lang+".json"));
            assertTrue(text.contains("\"death.attack.celestialfall.king_crimson_bleed\""),"one who dies of the bleed, in "+lang);
            assertTrue(text.contains("\"stand.botand.king_crimson\""),"its name in "+lang);
        }
    }
    /** What the rest of the server asks of it: who is on its arm does nothing, nor its user meanwhile; the bleed is no blow; sewn shut, it is over. */
    @Test void theRestOfTheServerAsksIt()throws Exception{
        String root="src/main/java/dev/sangwoo/celestialfall/";
        java.util.function.Function<String,String> read=f->{try{return Files.readString(Path.of(root+f));}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}};
        String combat=read.apply("combat/CombatManager.java");
        assertTrue(combat.contains("KingCrimsonErase.held("),"one on its arm can do nothing");
        assertTrue(combat.contains("KingCrimsonErase.erasing("),"nor its user anything else meanwhile");
        assertTrue(read.apply("mixin/LivingCombatMixin.java").contains("KingCrimsonWound."),"a tick of the bleed is no blow");
        assertTrue(read.apply("stand/StoneFreeBody.java").contains("KingCrimsonWound.staunch("),"Stone Free sews it shut");
        String stands=read.apply("stand/StandManager.java");
        assertTrue(stands.contains("KingCrimsonPunch.forget("),"another stand's user has none of its rest");
        for(String each:new String[]{"KingCrimsonPunch.initialize()","KingCrimsonErase.initialize()","KingCrimsonWound.initialize()"})assertTrue(stands.contains(each),each);
        // staggered, held or struck down, neither goes on
        String stun=read.apply("combat/HitStun.java");
        for(String each:new String[]{"KingCrimsonPunch.struck(","KingCrimsonErase.struck("}){assertTrue(stun.contains(each),each);assertTrue(combat.contains(each),each);}
        // no other hold takes one that is on its arm; a boss reads the punch as one to be out of the way of
        assertTrue(read.apply("xchara/XCharaPull.java").contains("KingCrimsonErase.held("));
        assertTrue(read.apply("boss/BossThreats.java").contains("KingCrimsonPunch.coming("));
    }
}
