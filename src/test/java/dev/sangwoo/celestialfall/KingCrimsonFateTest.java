package dev.sangwoo.celestialfall;

import dev.sangwoo.celestialfall.combat.CutsceneGlow;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * King Crimson's G, the fate foreseen (2.245.0, user request: "G 스킬을 만들자 G를 2초동안 꾹 누르면 발동이 되고 반격기야 2초가 되기 전에
 * 맞으면 그냥 끊겨 반격기가 성공하면 컷씬이 나오고 …"; answers: a second to be struck in, by all that T catches; "둘 다 쿨타임 처음부터 돌고 T랑 똑같은
 * 패널티"; "얘는 고정 120에 3분", then "고정 120말고 그냥 120으로 너프"): in numbers, and where the rest of the server asks it.
 */
class KingCrimsonFateTest {
    @Test void itsNumbersAreTheUsers(){
        assertEquals(2*20,FATE_HOLD,"\"2초동안 꾹 누르면\"");
        assertEquals(20,FATE_WINDOW,"a second to be struck in");
        assertEquals(3*60*20,FATE_COOLDOWN,"\"3분\"");assertEquals(1000+FATE_COOLDOWN,fateReady(1000));
        assertEquals(120,FATE_DAMAGE,0);assertEquals(FATE_DAMAGE,FATE_STAB_DAMAGE+FATE_RIP_DAMAGE,0);
        // a boss sees that it is a counter while there is still time not to strike into it
        assertTrue(COUNTER_READ<FATE_WINDOW/2);
    }
    /** "우주공간에서 원래 공간으로 돌아와 그리고 적의 복부에 스탠드가 주먹을 꽂아넣고 빼고 적이 무릎을 꿇는걸로 컷씬이 끝나": in that order, each with its time. */
    @Test void theCutsceneGoesAsItWasPutToThem(){
        assertTrue(0<FATE_BACK&&FATE_BACK+10<=FATE_STAB,"the world is whole again before the fist comes");
        assertTrue(FATE_RIP-FATE_STAB>=12,"it stays in them long enough to be seen");
        assertTrue(FATE_LENGTH-FATE_RIP>=24,"and they are down on their knees before it is over");
        assertTrue(FATE_LENGTH<=14*20,"no one waits longer than for the other stands' cutscenes");
    }

    private static String read(String f)throws Exception{return Files.readString(Path.of("src/main/java/dev/sangwoo/celestialfall/"+f));}
    private static String fate()throws Exception{return read("stand/KingCrimsonFate.java");}
    /** The one method of {@code code} that begins with {@code head}, up to the next closing brace of its own depth. */
    private static String method(String code,String head){int a=code.indexOf(head);assertTrue(a>0,head);return code.substring(a,code.indexOf("\n    }",a));}

    /** Whatever would do them harm, or take hold of them without, comes to it by T's two ways: a new character's attack has nothing to add. */
    @Test void everyBlowComesToItByItself()throws Exception{
        assertTrue(read("mixin/CloneStruckMixin.java").contains("KingCrimsonFate.takes(p,source,amount)"),"harm, before anything else of theirs");
        assertTrue(method(read("stand/KingCrimsonClone.java"),"public static boolean struck(").contains("KingCrimsonFate.catches(e,by)"),"a grab, a hold, a binding");
        String stands=read("stand/StandManager.java");
        assertTrue(stands.contains("KingCrimsonFate.initialize()")&&stands.contains("KingCrimsonFate.forget("));
        String code=fate();
        assertTrue(code.contains("Attacks.register(SKILL)")&&code.contains("CounterStance.register(KingCrimsonFate::shows)"));
        assertTrue(read("stand/EpitaphKit.java").contains("KingCrimsonFate.SKILL"));
    }
    /** "T와 같게": what is a blow it can turn aside, whose, and what is too great for it are T's own words, not a second list. */
    @Test void itCatchesWhatTCatches()throws Exception{
        String code=fate();
        assertTrue(method(code,"public static boolean takes(").contains("KingCrimsonCounter.blow(p,source,amount)"));
        assertTrue(code.contains("!KingCrimsonCounter.beyond(by,null)")&&method(code,"private static boolean meets(").contains("KingCrimsonCounter.strikes(s.user,by)"));
        assertTrue(method(code,"private static void tick(").contains("if(KingCrimsonCounter.taken(p))fail(s,BROKEN,now);else if(now>=s.opened+FATE_WINDOW)fail(s,DONE,now);"));
        String counter=read("stand/KingCrimsonCounter.java");
        assertTrue(method(counter,"static LivingEntity blow(").contains("!beyond(by,source)&&strikes(p,by)"));
        assertTrue(method(counter,"public static boolean takes(").contains("blow(p,source,amount)"),"T asks the same");
        // one of the greatest that reaches them in it ends it as failed
        assertTrue(read("mixin/LivingCombatMixin.java").contains("KingCrimsonFate.struck(p,source)"));
        assertTrue(method(code,"public static void struck(").contains("fail(of(p),BROKEN"));
    }
    /** "둘 다 쿨타임 처음부터 돌고 T랑 똑같은 패널티": struck before its two seconds are up, and no blow come. */
    @Test void failedItIsTsPenaltyAndItsWholeCooldown()throws Exception{
        String code=fate(),fail=method(code,"private static void fail("),counter=method(read("stand/KingCrimsonCounter.java"),"private static void fail(");
        String penalty="CombatManager.incapacitate(s.user,COUNTER_FAIL,COUNTER_FAIL,COUNTER_FAIL_SLOW)";
        assertTrue(fail.contains(penalty)&&counter.contains(penalty),"the very same");
        assertTrue(fail.contains("rest(s,now)"),"and its cooldown runs all the same");
        assertTrue(method(code,"public static void glowCut(").contains("fail(s,CUT,"),"cut short as it is held");
        assertTrue(read("combat/CombatManager.java").contains("KingCrimsonFate.failing(p)"),"no evasive");
    }
    /** Held, it glows as before every cutscene, but for its two seconds; let go sooner nothing has come of it, not its cooldown either. */
    @Test void itIsHeldThroughItsGlow()throws Exception{
        assertEquals(FATE_HOLD,CutsceneGlow.length(CutsceneGlow.CRIMSON_FATE));
        for(int skill=CutsceneGlow.KAGENO_H;skill<CutsceneGlow.CRIMSON_FATE;skill++)assertEquals(CutsceneGlow.TICKS,CutsceneGlow.length(skill),"the others as they were");
        assertFalse(CutsceneGlow.over(100,100+FATE_HOLD-1,CutsceneGlow.CRIMSON_FATE));assertTrue(CutsceneGlow.over(100,100+FATE_HOLD,CutsceneGlow.CRIMSON_FATE));
        assertTrue(CutsceneGlow.over(100,100+CutsceneGlow.TICKS,CutsceneGlow.BEATDOWN));
        String glow=read("combat/CutsceneGlow.java"),let=method(glow,"public static boolean letGo(");
        assertTrue(let.contains("slow(p,false)")&&let.contains("tell(p,LET_GO,skill)")&&!let.contains("cool("));
        String code=fate(),up=method(code,"private static void letGo(");
        assertTrue(up.contains("s.phase!=1")&&!up.contains("rest(")&&!up.contains("fail("),"no cooldown, no penalty");
        assertTrue(method(code,"public static boolean hold(").contains("CutsceneGlow.begin(p,CutsceneGlow.CRIMSON_FATE)"));
        assertTrue(method(code,"public static boolean glowed(").contains("s.phase=2"));
    }
    /** Both are held where they are and nothing else harms them through its cutscene: whoever asks it of the stands' beatdowns asks it of this one. */
    @Test void noOneReachesThemInTheCutscene()throws Exception{
        String star=read("stand/StarPlatinumBeatdown.java");
        assertTrue(star.contains("||KingCrimsonFate.involved(e)")&&star.contains("||KingCrimsonFate.shielded(e,source)"));
        String erase=read("stand/KingCrimsonErase.java");
        assertTrue(method(erase,"public static boolean erasing(").contains("KingCrimsonFate.on("));
        assertTrue(method(erase,"public static boolean outside(").contains("KingCrimsonFate.outside("),"nor in the tick between the blow and the cutscene");
    }
    /** What it deals is a blow's ("고정 120말고 그냥 120으로 너프": armour takes from it), kills no one before the cutscene is over, and leaves nothing out. */
    @Test void itsHarmIsABlowsAndKillsNoOneBeforeItsEnd()throws Exception{
        String code=fate(),harm=method(code,"private static void harm("),end=method(code,"private static void end(");
        assertTrue(harm.contains("KingCrimsonPunch.source(s.world,p)"),"the harm of King Crimson's other blows");
        assertTrue(harm.contains("last?amount:Math.min(amount,(e.getHealth()-1)/factor)"));
        assertTrue(end.contains("float left=FATE_DAMAGE-s.dealt;")&&end.contains("harm(s,left,true)"),"what that kept back is dealt as it ends");
        // the hole it leaves bleeds no more harm than that
        assertTrue(method(code,"private static void tear(").contains("KingCrimsonWound.tear(s.by,s.user,s.yaw,0,false)"));
        assertTrue(read("stand/KingCrimsonWound.java").contains("if(w.each>0&&w.bleeding(now)&&bleeds(now-w.bleedSince)){"));
    }
    /** A boss strikes while it is held and not into the second it catches a blow. */
    @Test void aBossKnowsIt()throws Exception{
        assertTrue(read("boss/BossThreats.java").contains("case CutsceneGlow.CRIMSON_FATE->")&&read("boss/BossThreats.java").contains("CutsceneGlow.length(skill)"));
        assertTrue(method(fate(),"private static boolean shows(").contains("s.phase==2"));
    }
}
