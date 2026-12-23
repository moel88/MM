package dev.sangwoo.celestialfall.stand;

import java.util.HashMap;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.StandArrowRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The stand arrow's rules (2.70.0, user request: "20% 확률로 사망 할 확률이 있어 80%확률로 스타플래티나 추후에 스탠드가
 * 추가되면 스타플래티나의 확률은 조정 할거야").
 */
class StandArrowRulesTest {
    /**
     * (2.170.0) Crazy Diamond in it too (asked and answered: "스탠드 화살에도 넣기"): one in five still dies, the three
     * stands share the rest evenly (a table of 300 so that the thirds are whole). (2.190.0) Stone Free in it too (user
     * request: "화살로 나오게 하고"): one in five still dies, the four stands share the rest evenly, a fifth each. (2.235.0)
     * King Crimson in it too, now that he is a stand to be had: one in five still dies, the five share the rest evenly.
     */
    @Test void oneInFiveDiesAndTheFiveStandsShareTheRest(){
        assertTrue(whole(),"the table makes up the whole");
        assertEquals(300,ODDS);assertEquals(60,DEATH);
        assertEquals(60,share(DIE));
        for(var stand:new String[]{"star_platinum","gold_experience","crazy_diamond","stone_free","king_crimson"})assertEquals(48,share(stand),stand+", 2.235.0: a fifth of the living");
        assertEquals(5,STANDS.size());for(var a:STANDS)assertTrue(dev.sangwoo.celestialfall.progression.StandStats.known(a.stand()),a.stand()+" is a stand the mod knows");
        assertEquals(0,share("kageno"),"Kageno is the gacha's, not the arrow's");
        for(int r=0;r<ODDS;r++)assertEquals(r<60?DIE:r<108?"star_platinum":r<156?"gold_experience":r<204?"crazy_diamond":r<252?"stone_free":"king_crimson",outcome(r),"roll "+r);
        assertThrows(IllegalArgumentException.class,()->outcome(-1));
        assertThrows(IllegalArgumentException.class,()->outcome(ODDS));
    }
    @Test void theRollsComeOutAtTheirShares(){
        var random=new Random(70);var seen=new HashMap<String,Integer>();int n=300_000;
        for(int i=0;i<n;i++)seen.merge(roll(()->random.nextInt(ODDS)),1,Integer::sum);
        assertEquals(.20,seen.get(DIE)/(double)n,.005,"death");
        for(var stand:new String[]{"star_platinum","gold_experience","crazy_diamond","stone_free","king_crimson"})assertEquals(.16,seen.get(stand)/(double)n,.005,stand);
        assertEquals(6,seen.size(),"nothing else");
    }
    @Test void onlyOneWithNoStandMayUseIt(){
        assertTrue(canUse("none"));
        assertFalse(canUse("kageno"));assertFalse(canUse("star_platinum"));assertFalse(canUse("gold_experience"));assertFalse(canUse("crazy_diamond"));assertFalse(canUse("stone_free"));assertFalse(canUse("king_crimson"));
    }
    /** About ten seconds from the use to what the arrow does (2.71.0, user request: "화살 꽂는 모션이 10초는 됐으면 좋겠어"). */
    @Test void theArrowGoesInThenItsChoiceShowsThenItIsMade(){
        assertTrue(HIT>=100,"looked at, doubted and raised high for five seconds first");
        assertTrue(REVEAL-HIT>=60,"three seconds and more on the knees as it is taken in before its choice shows");
        assertTrue(REVEAL>=170&&REVEAL<=200,"its choice shows at about nine seconds");
        assertTrue(FREE>=REVEAL+30&&FREE<=240,"one it chose gets up as the stand comes out, free at about eleven seconds");
        assertTrue(DEATH_AT>REVEAL+18&&DEATH_AT<FREE,"one it rejects falls before dying, at about ten seconds");
    }
}
