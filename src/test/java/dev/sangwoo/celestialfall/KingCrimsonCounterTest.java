package dev.sangwoo.celestialfall;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's T, the counter foreseen (2.242.0, the user's choice of four that were put to them: "2번으로 가자"; "피해 20
 * 쿨타임 40초"; whoever struck "바닥에 엎어져 1초 기절"; "그대신 반격기 실패하면 1초 80% 둔화에 스킬 사용 못 함 그리고 매우 강력한 궁극기는 반격 못
 * 함 아케노 G H와 이소상 G같은 것들", "가드 대시도 안되게", "평타도"): in numbers, and where the rest of the server asks it.
 */
class KingCrimsonCounterTest {
    @Test void itsNumbersAreTheUsers(){
        assertEquals(12,COUNTER_WINDOW,"0.6 seconds, as it was put to them");
        assertEquals(20,COUNTER_DAMAGE,0);assertEquals(40*20,COUNTER_COOLDOWN);assertEquals(1800,counterReady(1000));
        assertEquals(20,COUNTER_DOWN,"a second on the ground");
        assertEquals(20,COUNTER_FAIL,"a second");assertEquals(.8,COUNTER_FAIL_SLOW,1e-9);
        // the time of the blow is gone in a moment; (2.243.0: "뒤로 이동하고 좀 나중에 내려찍자 저거 화면이 가려서 잘 안보임") its hand is down on
        // them once both have seen it up over them, and not so late that they wait for it; its user free well before they are on
        // their feet: E or R can follow
        assertTrue(0<COUNTER_JUMP&&COUNTER_JUMP<=5);
        assertTrue(COUNTER_CHOP-COUNTER_JUMP>=14&&COUNTER_CHOP<=22,"its hand lands "+(COUNTER_CHOP-COUNTER_JUMP)+" ticks after the jump");
        assertTrue(COUNTER_FREE<=COUNTER_DOWN/3,"free "+COUNTER_FREE+" ticks after it lands");
        assertTrue(COUNTER_DOWN-COUNTER_FREE>=heavyAt(0)+4,"its first heavy blow meets them on the ground");
        // a boss sees the stance while there is still time not to strike into it
        assertTrue(COUNTER_READ>0&&COUNTER_READ<COUNTER_WINDOW/2);
    }

    private static String read(String f)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/"+f));}
    private static String counter()throws Exception{return read("stand/KingCrimsonCounter.java");}
    /** The one method of {@code code} that begins with {@code head}, up to the next blank-indented closing brace. */
    private static String method(String code,String head){int a=code.indexOf(head);assertTrue(a>0,head);return code.substring(a,code.indexOf("\n    }",a));}

    /** Whatever would do them harm, or take hold of them without, comes to it by one way each: a new character's attack has nothing to add. */
    @Test void everyBlowComesToItByItself()throws Exception{
        assertTrue(read("mixin/CloneStruckMixin.java").contains("KingCrimsonCounter.takes(p,source,amount)"),"harm, before anything else of theirs");
        assertTrue(method(read("stand/KingCrimsonClone.java"),"public static boolean struck(").contains("KingCrimsonCounter.catches(e,by)"),"a grab, a hold, a binding");
        String stands=read("stand/StandManager.java");
        assertTrue(stands.contains("KingCrimsonCounter.initialize()")&&stands.contains("KingCrimsonCounter.forget("));
        String code=counter();
        assertTrue(code.contains("Attacks.register(SKILL)")&&code.contains("CounterStance.register(KingCrimsonCounter::shows)"));
        assertTrue(read("stand/EpitaphKit.java").contains("KingCrimsonCounter.SKILL"));
        // no one's blow, a bleed's tick and the void are none
        assertTrue(method(code,"public static boolean takes(").contains("BYPASSES_INVULNERABILITY")&&method(code,"public static boolean takes(").contains("KingCrimsonWound.dripping()"));
    }
    /** Kageno's R chooses whom it holds at the press and holds them half a second later: it asks once more before it does, so that T pressed as he winds up meets it; and in the tick it does, so that one pressed at the very last does too. */
    @Test void whatChoseItsTargetEarlierAsksAgainAsItTakesHold()throws Exception{
        String kageno=read("stand/KagenoManager.java");
        int asks=kageno.indexOf("if(c.skill==R&&c.asked<2&&age>=R_GRAY-1+c.asked){"),holds=kageno.indexOf("if(KagenoRules.frozen(c.skill,age)){\n");
        assertTrue(asks>0&&asks<holds,"before it holds them, the tick before and in that very tick");
        // (Kageno's tick is before King Crimson's: asked in it, T begun since the last one is not yet found held, and failed)
        String order=read("stand/StandManager.java");
        assertTrue(order.indexOf("KagenoManager.initialize()")>0&&order.indexOf("KagenoManager.initialize()")<order.indexOf("KingCrimsonClone.initialize()")&&order.indexOf("KagenoManager.initialize()")<order.indexOf("KingCrimsonCounter.initialize()"));
        String aside=method(kageno,"private static boolean turnedAside(");
        for(String each:new String[]{"KingCrimsonClone.struck(e,by)","KingCrimsonErase.outside(e)","KingCrimsonHeavy.bats(e,by)"})assertTrue(aside.contains(each),each);
        assertTrue(kageno.contains("if(c.targets.keySet().removeIf(e->turnedAside(e,c.player)))sync(c);"),"and everyone is told whom it holds");
    }
    /** Kageno is "busy" with each skill of his, and it may be the very one caught: that is no cutscene to be let be, and King Crimson's hand comes down on him in the middle of it. */
    @Test void aSkillOfTheStrikersOwnDoesNotSaveThem()throws Exception{
        String counter=counter(),combat=read("combat/CombatManager.java");
        assertTrue(method(counter,"private static boolean gone(").contains("CombatManager.staged(q)")&&!method(counter,"private static boolean gone(").contains("cinematic"));
        assertTrue(method(counter,"private static void jump(").contains("if(gone(s)||KingCrimsonErase.gripped(e)){end(s,GONE,now);return;}"));
        assertTrue(combat.contains("public static boolean cinematic(PlayerEntity p) { return dev.sangwoo.celestialfall.stand.KagenoManager.busy(p)||staged(p); }"));
        String staged=combat.substring(combat.indexOf("public static boolean staged("),combat.indexOf("\n",combat.indexOf("public static boolean staged(")));
        for(String each:new String[]{"KagenoManager.frozen(p)","SpellManager.isCasting(","AtomicManager.isCasting(","HeavenManager.isCasting(","StarPlatinumBeatdown.involved(p)","IsosangAttack.casting(p)","XCharaUltimate.involved(p)","SamuraiUltimate.involved(p)"})assertTrue(staged.contains(each),each);
        assertFalse(staged.contains("KagenoManager.busy"));
    }
    /** Whoever struck from up in the air has come down by the time that is left, Gold Experience's user flung up by their own tree too (where that leap ends, not in its trunk), and its user is not put by that trunk either. */
    @Test void whoStruckFromUpInTheAirIsDownAgain()throws Exception{
        assertTrue(COUNTER_LANDS>dev.sangwoo.celestialfall.stand.GoldExperienceRules.TREE_RISE+2,"higher than anyone is flung by a skill of their own: "+COUNTER_LANDS);
        String jump=method(counter(),"private static void jump("),erase=read("stand/KingCrimsonErase.java");
        assertTrue(jump.contains("down=GoldExperienceTree.comesDown(e)")&&jump.contains("s.spot=clone?stood:KingCrimsonErase.ground(s.world,e,down==null?stood:down,COUNTER_LANDS);"));
        assertTrue(jump.contains("down==null?KingCrimsonErase.place(p,e,s.spot,faced,s.from):KingCrimsonErase.clearOfTree(p,e,s.spot,faced,s.from)"));
        // (any place, if there is none clear of it; R's and H's are chosen as they were)
        assertTrue(method(erase,"static Place clearOfTree(").contains("return place(p,e,spot,yaw,from);"));
        assertFalse(method(erase,"static Place place(ServerPlayerEntity").contains("TREE_CLEAR"));
    }
    /** "매우 강력한 궁극기는 반격 못 함 아케노 G H와 이소상 G같은 것들": Kageno's Atomic and his H, Lee So-sang's G; and those as great (mine): her formation's end, X Chara's H, which only the boss has. */
    @Test void theGreatestUltimatesGoThroughIt()throws Exception{
        String beyond=method(counter(),"private static boolean beyond(");
        for(String each:new String[]{"AtomicManager.ATOMIC_DAMAGE","IsosangAttack.ULTIMATE_DAMAGE","XCharaErase.DAMAGE","IsosangAttack.finaling(q)","SkillKeys.H","StandManager.kageno(q)","StandManager.xChara(q)"})assertTrue(beyond.contains(each),each);
        // no other character is named there: every other ultimate is turned aside ("전부, 궁극기까지")
        for(String each:new String[]{"starPlatinum","goldExperience","crazyDiamond","stoneFree","samurai"})assertFalse(beyond.contains(each),each);
        // and one of those that reaches them in it ends it as failed
        assertTrue(read("mixin/LivingCombatMixin.java").contains("KingCrimsonCounter.struck(p,source)"));
        assertTrue(method(counter(),"public static void struck(").contains("fail(of(p),BROKEN"));
    }
    /** "가드 대시도 안되게", "평타도": incapacitated, no skill, basic attack, guard or dash is theirs (rules/common/hit-reactions.md); and no evasive gets them out of it. */
    @Test void failedTheirUserCanDoNothingButWalk()throws Exception{
        String fail=method(counter(),"private static void fail(");
        assertTrue(fail.contains("CombatManager.incapacitate(s.user,COUNTER_FAIL,COUNTER_FAIL,COUNTER_FAIL_SLOW)"));
        assertTrue(fail.contains("rest(s,now)"),"and its cooldown runs all the same");
        assertTrue(read("combat/CombatManager.java").contains("KingCrimsonCounter.failing(p)"),"no evasive");
        assertTrue(read("client/CombatClient.java").contains("!dev.sangwoo.celestialfall.client.stand.CrimsonCounter.localFailing()"),"nor is one drawn");
    }
    /** From the blow on nothing reaches its user, and whoever struck is held as King Crimson's arm holds them: whoever asks the one asks the other. */
    @Test void whoAsksOfTheTimeErasedAsksOfIt()throws Exception{
        String erase=read("stand/KingCrimsonErase.java");
        assertTrue(method(erase,"public static boolean erasing(").contains("KingCrimsonCounter.on("));
        assertTrue(method(erase,"public static boolean outside(").contains("KingCrimsonCounter.outside("));
        assertTrue(method(erase,"public static boolean held(").contains("KingCrimsonCounter.held("));
        // what whoever struck was doing is nearly over as time jumps
        assertTrue(method(counter(),"private static void jump(").contains("TimeSkip.skip(q,now)"));
    }
}
