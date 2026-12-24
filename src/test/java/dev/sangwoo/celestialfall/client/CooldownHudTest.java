package dev.sangwoo.celestialfall.client;

import dev.sangwoo.celestialfall.LongCooldowns;
import dev.sangwoo.celestialfall.progression.StandStats;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Whose cooldowns the list shows (2.74.2, user request: "걍 다른 스탠드를 끼면 다른 스탠드 쿨타임은 사라진다 이게
 * 힘든가? 서로 스탠드가 다른데 왜 흐르는건데"): only those of the stand the player has now, and the dash, which is
 * everyone's; none of a stand's to one who has none (after a Rokakaka).
 */
class CooldownHudTest {
    private static final int[] STAR={CooldownHud.PUNCHES,CooldownHud.BARRAGE,CooldownHud.HEAVY,CooldownHud.FINGER,CooldownHud.INHALE,CooldownHud.BEATDOWN,CooldownHud.TIME_STOP};

    @Test void kagenosAreShownOnlyToKageno(){
        for(int slot=KagenoRules.M1;slot<=KagenoRules.P;slot++){
            assertTrue(CooldownHud.shows(slot,"kageno"),KagenoRules.NAMES[slot]);
            assertFalse(CooldownHud.shows(slot,"star_platinum"),KagenoRules.NAMES[slot]+" is not Star Platinum's");
            assertFalse(CooldownHud.shows(slot,"none"),KagenoRules.NAMES[slot]+" is gone with the stand");
        }
    }
    @Test void starPlatinumsAreShownOnlyToStarPlatinum(){
        for(int slot:STAR){
            assertTrue(CooldownHud.shows(slot,"star_platinum"),"slot "+slot);
            assertFalse(CooldownHud.shows(slot,"kageno"),"slot "+slot+" is not Kageno's");
            assertFalse(CooldownHud.shows(slot,"none"),"slot "+slot+" is gone with the stand");
        }
    }
    @Test void leeSoSangsAreShownOnlyToLeeSoSang(){
        // (2.77.0-2.93.0) the attack's rest, E, R, H, G and Z
        for(int slot:new int[]{CooldownHud.ISOSANG,CooldownHud.ISOSANG_E,CooldownHud.ISOSANG_R,CooldownHud.ISOSANG_H,CooldownHud.ISOSANG_G,CooldownHud.ISOSANG_Z,CooldownHud.ISOSANG_VOLLEY,CooldownHud.ISOSANG_T,CooldownHud.ISOSANG_Y}){
            assertTrue(CooldownHud.shows(slot,"isosang"),"slot "+slot);
            for(String other:new String[]{"kageno","star_platinum","none"})assertFalse(CooldownHud.shows(slot,other),"slot "+slot+" for "+other);
        }
    }
    @Test void xCharasSwordDanceIsShownOnlyToXChara(){
        // (2.112.0) their G, '검무'
        assertTrue(CooldownHud.shows(CooldownHud.XCHARA_G,"x_chara"));
        for(String other:new String[]{"kageno","star_platinum","isosang","none"})assertFalse(CooldownHud.shows(CooldownHud.XCHARA_G,other),other);
        // and none of the others' to X Chara but the dash
        for(int slot=0;slot<CooldownHud.XCHARA_G;slot++)if(slot!=CooldownHud.DASH)assertFalse(CooldownHud.shows(slot,"x_chara"),"slot "+slot);
    }
    @Test void crazyDiamondsAreShownOnlyToCrazyDiamond(){
        // (2.170.0) its rush in the rush's box, '도라 러시'; (2.171.0) its R in the heavy punch's, '되돌아오는 한 방';
        // (2.173.0) its T's splash in Star Platinum's finger's, '피 뿌리기'; (2.176.0) its G in the beatdown's, '비트다운';
        // (2.182.0) its H in the time stop's, '부수고 되돌리기'
        for(int slot:new int[]{CooldownHud.BARRAGE,CooldownHud.HEAVY,CooldownHud.FINGER,CooldownHud.BEATDOWN,CooldownHud.TIME_STOP}){
            assertTrue(CooldownHud.shows(slot,"crazy_diamond"),"slot "+slot);
            for(String other:new String[]{"kageno","isosang","x_chara","samurai","none"})assertFalse(CooldownHud.shows(slot,other),"slot "+slot+" for "+other);
        }
        // (2.173.0) its bottle and its shards' throws in boxes of their own, '유리병' and '유리 조각': to it alone
        for(int slot:new int[]{CooldownHud.DIAMOND_BOTTLE,CooldownHud.DIAMOND_SHARD}){
            assertTrue(CooldownHud.shows(slot,"crazy_diamond"),"slot "+slot);
            for(String stand:StandStats.ids())if(!stand.equals("crazy_diamond"))assertFalse(CooldownHud.shows(slot,stand),"slot "+slot+" for "+stand);
        }
        // and none of the others' to Crazy Diamond but the dash and the evasive
        for(int slot=0;slot<=CooldownHud.EVADE;slot++)
            if(slot!=CooldownHud.DASH&&slot!=CooldownHud.EVADE&&slot!=CooldownHud.BARRAGE&&slot!=CooldownHud.HEAVY&&slot!=CooldownHud.FINGER&&slot!=CooldownHud.BEATDOWN&&slot!=CooldownHud.TIME_STOP)assertFalse(CooldownHud.shows(slot,"crazy_diamond"),"slot "+slot);
    }
    @Test void stoneFreesRushIsShownOnlyAsItsOwn(){
        // (2.199.0) its rush in the rush's box, '러시'; (2.200.0) its strong punch on a string in the heavy punch's, '강펀치'
        // (the user's word for it: "R스킬 강펀치"); no other box of the stands' is its
        assertTrue(CooldownHud.shows(CooldownHud.BARRAGE,"stone_free"));
        assertTrue(CooldownHud.shows(CooldownHud.HEAVY,"stone_free"));
        for(String other:new String[]{"kageno","isosang","x_chara","samurai","none"})assertFalse(CooldownHud.shows(CooldownHud.HEAVY,other),other);
        assertEquals("러시",CooldownHud.STONE_RUSH);
        for(String other:new String[]{"kageno","isosang","x_chara","samurai","none"})assertFalse(CooldownHud.shows(CooldownHud.BARRAGE,other),other);
        // (2.202.0) its Y, the body come undone into thread, in the inhale's box ('실 풀기'); its Y held, the sewing, in a
        // box of its own ('꿰매기') that is no one else's
        assertTrue(CooldownHud.shows(CooldownHud.INHALE,"stone_free"));
        assertTrue(CooldownHud.shows(CooldownHud.STONE_SEW,"stone_free"));
        assertEquals("실 풀기",CooldownHud.STONE_UNRAVEL);
        assertEquals("꿰매기",CooldownHud.STONE_SEWING);
        for(String other:StandStats.ids())if(!other.equals("stone_free"))assertFalse(CooldownHud.shows(CooldownHud.STONE_SEW,other),other);
        assertFalse(CooldownHud.shows(CooldownHud.STONE_SEW,"none"));
        // (2.205.0) its T, the thread it cuts an arm or a leg off with, in the Star Finger's box ('절단', the user's word for it)
        assertTrue(CooldownHud.shows(CooldownHud.FINGER,"stone_free"));
        assertEquals("절단",CooldownHud.STONE_SEVER);
        for(String other:new String[]{"kageno","isosang","x_chara","samurai","none"})assertFalse(CooldownHud.shows(CooldownHud.FINGER,other),other);
        // (2.210.0) its H, the Möbius strip, in the time stop's box ('뫼비우스의 띠'; the lasso, 2.209.0's, is the OP command's only)
        assertTrue(CooldownHud.shows(CooldownHud.TIME_STOP,"stone_free"));
        assertEquals("뫼비우스의 띠",CooldownHud.STONE_MOBIUS);
        for(String other:new String[]{"kageno","isosang","x_chara","samurai","none"})assertFalse(CooldownHud.shows(CooldownHud.TIME_STOP,other),other);
        // (2.212.0) its G, its beatdown, in the beatdown's box ('비트다운')
        assertTrue(CooldownHud.shows(CooldownHud.BEATDOWN,"stone_free"));
        for(String other:new String[]{"kageno","isosang","x_chara","samurai","none"})assertFalse(CooldownHud.shows(CooldownHud.BEATDOWN,other),other);
        for(int slot=0;slot<=CooldownHud.STONE_SEW;slot++)
            if(slot!=CooldownHud.DASH&&slot!=CooldownHud.EVADE&&slot!=CooldownHud.BARRAGE&&slot!=CooldownHud.HEAVY&&slot!=CooldownHud.INHALE&&slot!=CooldownHud.FINGER&&slot!=CooldownHud.TIME_STOP&&slot!=CooldownHud.BEATDOWN&&slot!=CooldownHud.STONE_SEW)assertFalse(CooldownHud.shows(slot,"stone_free"),"slot "+slot);
    }
    /** King Crimson, besides the dash and the evade: (2.235.0) R's box, named for which of the two it rests from; (2.236.0) Y's, its user's clone, in the inhale's; (2.239.0) H's, the Epitaph, in the time stop's; (2.241.0) E's, his heavy blows, in the rush's. */
    @Test void kingCrimsonHasHisEHisRHisYAndHisH(){
        assertTrue(CooldownHud.shows(CooldownHud.BARRAGE,"king_crimson"));
        assertTrue(CooldownHud.shows(CooldownHud.HEAVY,"king_crimson"));
        assertTrue(CooldownHud.shows(CooldownHud.INHALE,"king_crimson"));
        assertTrue(CooldownHud.shows(CooldownHud.TIME_STOP,"king_crimson"));
        // (2.242.0) and the Star Finger's its T's, the counter foreseen
        assertTrue(CooldownHud.shows(CooldownHud.FINGER,"king_crimson"));
        for(int slot=0;slot<=CooldownHud.STONE_SEW;slot++)
            if(slot!=CooldownHud.DASH&&slot!=CooldownHud.EVADE&&slot!=CooldownHud.BARRAGE&&slot!=CooldownHud.HEAVY&&slot!=CooldownHud.INHALE&&slot!=CooldownHud.TIME_STOP&&slot!=CooldownHud.FINGER)assertFalse(CooldownHud.shows(slot,"king_crimson"),"slot "+slot);
        assertEquals("시간 삭제",CooldownHud.TIME_ERASED);
        assertEquals("분신",CooldownHud.CLONE_LEFT);
        assertEquals("연속 강타",CooldownHud.HEAVY_BLOWS);
        assertEquals("에피타프",CooldownHud.EPITAPH);
        assertEquals("예지 반격",CooldownHud.FORESEEN);
    }
    @Test void theDashIsEveryones(){
        for(String stand:StandStats.ids())assertTrue(CooldownHud.shows(CooldownHud.DASH,stand),stand);
    }
    @Test void aLongCooldownIsShownToTheStandItIsKeptFor(){
        // the server keeps each long cooldown for one stand (LongCooldowns.Skill.stand): the list shows it to that stand only
        assertTrue(CooldownHud.shows(KagenoRules.G,LongCooldowns.Skill.ATOMIC.stand));
        assertTrue(CooldownHud.shows(CooldownHud.TIME_STOP,LongCooldowns.Skill.TIME_STOP.stand));
        assertTrue(CooldownHud.shows(CooldownHud.BEATDOWN,LongCooldowns.Skill.BEATDOWN.stand));
        for(var skill:LongCooldowns.Skill.values())for(String stand:StandStats.ids()){
            int slot=skill==LongCooldowns.Skill.ATOMIC?KagenoRules.G:skill==LongCooldowns.Skill.TIME_STOP?CooldownHud.TIME_STOP:CooldownHud.BEATDOWN;
            // (2.150.0) the beatdown's box is Gold Experience's beatdown's too (its own cooldown, not one the server keeps)
            if(slot==CooldownHud.BEATDOWN&&stand.equals("gold_experience")){assertTrue(CooldownHud.shows(slot,stand));continue;}
            // (2.176.0) and Crazy Diamond's G's (its own cooldown, not one the server keeps)
            if(slot==CooldownHud.BEATDOWN&&stand.equals("crazy_diamond")){assertTrue(CooldownHud.shows(slot,stand));continue;}
            // (2.152.0) and the time stop's is its tree of life's (its own cooldown, not one the server keeps)
            if(slot==CooldownHud.TIME_STOP&&stand.equals("gold_experience")){assertTrue(CooldownHud.shows(slot,stand));continue;}
            // (2.182.0) and Crazy Diamond's H's, break and restore (its own cooldown, not one the server keeps)
            if(slot==CooldownHud.TIME_STOP&&stand.equals("crazy_diamond")){assertTrue(CooldownHud.shows(slot,stand));continue;}
            // (2.208.0) and Stone Free's H's, the net drawn tight (its own cooldown, not one the server keeps)
            if(slot==CooldownHud.TIME_STOP&&stand.equals("stone_free")){assertTrue(CooldownHud.shows(slot,stand));continue;}
            // (2.239.0) and King Crimson's H's, the Epitaph (its own cooldown, not one the server keeps)
            if(slot==CooldownHud.TIME_STOP&&stand.equals("king_crimson")){assertTrue(CooldownHud.shows(slot,stand));continue;}
            // (2.212.0) and the beatdown's is Stone Free's G's too (its own cooldown, not one the server keeps)
            if(slot==CooldownHud.BEATDOWN&&stand.equals("stone_free")){assertTrue(CooldownHud.shows(slot,stand));continue;}
            assertEquals(stand.equals(skill.stand),CooldownHud.shows(slot,stand),skill+" for "+stand);
        }
    }
}
