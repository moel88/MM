package dev.sangwoo.celestialfall;

import dev.sangwoo.celestialfall.stand.CrazyDiamondRules;
import dev.sangwoo.celestialfall.stand.GoldExperienceRules;
import dev.sangwoo.celestialfall.stand.RushKinds;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.StoneFreeRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's rush (E, 2.199.0, user request: "러쉬부터 만들자", with a recording of a rush's blows): as long as the
 * recording's steady part, its blows spread evenly through it, a little weaker a second than the other stands' rushes
 * (it is the longest), everything else theirs; the server's one rush knows it as its fourth kind.
 */
class StoneFreeRulesTest {
    @Test void itsBlowsRunEvenlyThroughTheRecordingsSteadyPart(){
        assertEquals(StarPlatinumRules.RUSH_FIRST,RUSH_FIRST,"its first blow as soon as it has come round");
        int blows=0;long last=-1;
        for(long age=0;age<=RUSH_LENGTH+10;age++){
            if(!rushBlow(age)){assertEquals(blows,rushBlows(age));continue;}
            assertEquals(rushBlowAt(blows),age,"blow "+blows);
            if(last>=0)assertTrue(age-last==2||age-last==3,"two or three ticks apart: "+(age-last));
            blows++;last=age;
            assertEquals(blows,rushBlows(age));
        }
        assertEquals(RUSH_HITS,blows);assertEquals(37,RUSH_HITS);assertEquals(RUSH_LAST,last);assertEquals(RUSH_LAST+3,RUSH_LENGTH);
        // the recording's steady part is 4.8 s long: the rush is as long (96 ticks), its blows every 2.5 ticks
        assertEquals(96,RUSH_LENGTH);assertEquals(4.8,RUSH_LENGTH/20.0,1e-9);assertEquals(25,RUSH_STEP);
        assertEquals(2.5,(RUSH_LAST-RUSH_FIRST)/(double)(RUSH_HITS-1),1e-9);
        // the longest of the stands' rushes, its blows the furthest apart
        assertTrue(RUSH_LENGTH>StarPlatinumRules.RUSH_LENGTH&&RUSH_LENGTH>GoldExperienceRules.RUSH_LENGTH&&RUSH_LENGTH>CrazyDiamondRules.RUSH_LENGTH);
        assertTrue(RUSH_STEP>GoldExperienceRules.RUSH_STEP&&RUSH_STEP>CrazyDiamondRules.RUSH_STEP&&RUSH_STEP>StarPlatinumRules.RUSH_EVERY*10);
    }
    @Test void itDealsAboutWhatTheOthersDoInAllAndLessASecond(){
        assertEquals(RUSH_HITS*RUSH_DAMAGE,RUSH_TOTAL,1e-6);assertEquals(1,RUSH_DAMAGE,1e-6);assertEquals(37,RUSH_TOTAL,1e-6);
        // in all between Gold Experience's and Star Platinum's (30 and 40), no blow harder than theirs
        assertTrue(RUSH_TOTAL>GoldExperienceRules.RUSH_TOTAL&&RUSH_TOTAL<StarPlatinumRules.RUSH_TOTAL,"in all: "+RUSH_TOTAL);
        assertTrue(RUSH_DAMAGE<=StarPlatinumRules.RUSH_DAMAGE);
        // a second, the least of the four: it lasts the longest
        double mine=RUSH_TOTAL/(RUSH_LENGTH/20.0);
        for(double theirs:new double[]{StarPlatinumRules.RUSH_TOTAL/(StarPlatinumRules.RUSH_LENGTH/20.0),GoldExperienceRules.RUSH_TOTAL/(GoldExperienceRules.RUSH_LENGTH/20.0),CrazyDiamondRules.RUSH_TOTAL/(CrazyDiamondRules.RUSH_LENGTH/20.0)})
            assertTrue(mine<theirs&&mine>theirs*.75,"a second: "+mine+" to "+theirs);
        assertEquals(500+RUSH_COOLDOWN,rushReady(500),"its cooldown from its end");
        assertEquals(StarPlatinumRules.RUSH_COOLDOWN,RUSH_COOLDOWN,"Star Platinum's ten seconds");
        assertEquals(CrazyDiamondRules.RUSH_HOLD,RUSH_HOLD,"held between blows as Crazy Diamond's hold");
    }
    @Test void itsSoundIsTheRecordingWholeItsTailRingingOutAfterTheRush()throws Exception{
        // the sound starts a tick in (StandRush.LEAD); its steady part runs as long as the rush, its tail rings out after it
        double sound=StarPlatinumRulesTest.seconds("stone_free_rush"),from=dev.sangwoo.celestialfall.client.stand.StandRush.LEAD/20.0;
        assertEquals(5.579,sound,.01,"the recording whole: "+sound+" s");
        assertTrue(sound+from>=RUSH_LENGTH/20.0,"it lasts the rush");
        assertTrue(sound+from<=RUSH_LENGTH/20.0+.9,"and rings out a little after it: "+sound+" s");
        // it is listed so the game can play it
        try(var in=StoneFreeRulesTest.class.getResourceAsStream("/assets/celestialfall/sounds.json")){
            var all=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var one=all.getAsJsonObject("stone_free_rush").getAsJsonArray("sounds").get(0).getAsJsonObject();
            assertEquals("celestialfall:stone_free_rush",one.get("name").getAsString());assertFalse(one.get("stream").getAsBoolean());
        }
    }
    /**
     * (2.200.0, user request: "이번에는 R스킬 강펀치 얘는 다른 강펀치와 다르게 사거리가 길어 스톤프리가 팔 중간이 실로 변하고
     * 늘려서 주먹이 적을 맞추는거야"; asked and answered: "5 수평 6 누르자마자 틀기 나머지는 추천대로") Its strong punch reaches
     * ten blocks where every other strong punch reaches 4.2; its damage, what goes through a guard, its cooldown and when
     * it lands are Crazy Diamond's strong punch's; whom it strikes flies off as the others throw them.
     */
    @Test void itsStrongPunchReachesTenBlocksAndIsOtherwiseCrazyDiamonds(){
        assertEquals(10,PUNCH_REACH,1e-9,"ten blocks");
        assertTrue(PUNCH_REACH>2*StarPlatinumRules.REACH_BIG,"far longer than the other strong punches' "+StarPlatinumRules.REACH_BIG);
        assertEquals(CrazyDiamondRules.PUNCH_DAMAGE,PUNCH_DAMAGE,1e-6);assertEquals(12,PUNCH_DAMAGE,1e-6);
        assertEquals(CrazyDiamondRules.PUNCH_GUARDED,PUNCH_GUARDED,1e-6);assertEquals(8,PUNCH_GUARDED,1e-6);
        assertEquals(CrazyDiamondRules.PUNCH_COOLDOWN,PUNCH_COOLDOWN);assertEquals(20*20,PUNCH_COOLDOWN,"twenty seconds");
        assertEquals(CrazyDiamondRules.PUNCH_CONTACT,PUNCH_CONTACT);assertEquals(12,PUNCH_CONTACT,"0.6 seconds from the press");
        assertEquals(CrazyDiamondRules.FLING,FLING,1e-9);assertEquals(CrazyDiamondRules.FLING_UP,FLING_UP,1e-9);
        assertTrue(PUNCH_LENGTH>PUNCH_CONTACT+10,"the string is wound back in after the blow");
        assertEquals(900+PUNCH_COOLDOWN,punchReady(900),"its cooldown from its end");
    }
    /** Its way is the strong punches' (as wide, as low and as high, and level: "5 수평"), only longer. */
    @Test void itsLaneIsTheStrongPunchesOnlyLonger(){
        for(double forward=-1;forward<=12;forward+=.25)for(double side=-2;side<=2;side+=.25)for(double height=-2;height<=3.5;height+=.5){
            boolean others=CrazyDiamondRules.punchLane(forward,side,height,.3),its=punchLane(forward,side,height,.3);
            // whoever the others reach it reaches, and past them straight on to ten blocks
            if(others)assertTrue(its,forward+" "+side+" "+height);
            if(its&&!others)assertTrue(forward>StarPlatinumRules.REACH_BIG,"only further off: "+forward);
            if(forward>PUNCH_REACH+.3+1e-9)assertFalse(its,"no further than ten blocks: "+forward);
        }
        assertTrue(punchLane(9.9,0,0,.3)&&punchLane(10.2,0,0,.3)&&!punchLane(10.4,0,0,.3));
        // level: no higher or lower far off than close by (it is not aimed with the user's look)
        assertEquals(punchLane(2,0,2.5,.3),punchLane(9,0,2.5,.3));assertFalse(punchLane(9,0,3.2,.3));assertFalse(punchLane(9,0,-1.6,.3));
    }
    /** Its sound is the recording the user sent with the request, from its start, listed so the game can play it. */
    @Test void itsPunchSoundIsTheRecordingFromItsStart()throws Exception{
        double sound=StarPlatinumRulesTest.seconds("stone_free_punch");
        assertEquals(1.265,sound,.01,"the recording to the end of its sound: "+sound+" s");
        try(var in=StoneFreeRulesTest.class.getResourceAsStream("/assets/celestialfall/sounds.json")){
            var all=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            var one=all.getAsJsonObject("stone_free_punch").getAsJsonArray("sounds").get(0).getAsJsonObject();
            assertEquals("celestialfall:stone_free_punch",one.get("name").getAsString());assertFalse(one.get("stream").getAsBoolean());
        }
    }
    @Test void theServersOneRushKnowsItAsItsFourthKind(){
        assertEquals(3,RushKinds.STONE);assertEquals("stone_free",RushKinds.stand(RushKinds.STONE));
        assertEquals(RUSH_LENGTH,RushKinds.length(RushKinds.STONE));assertEquals(RUSH_TOTAL,RushKinds.total(RushKinds.STONE),1e-6);
        assertEquals(RUSH_DAMAGE,RushKinds.damage(RushKinds.STONE),1e-6);assertEquals(RUSH_HOLD,RushKinds.hold(RushKinds.STONE));
        assertEquals(rushReady(900),RushKinds.readyAfter(RushKinds.STONE,900));
        for(long age=0;age<=RUSH_LENGTH+5;age++)assertEquals(rushBlow(age),RushKinds.blowAt(RushKinds.STONE,age),"at "+age);
        // and the others as before
        assertEquals("star_platinum",RushKinds.stand(RushKinds.STAR));assertEquals("gold_experience",RushKinds.stand(RushKinds.GOLD));assertEquals("crazy_diamond",RushKinds.stand(RushKinds.DIAMOND));
        assertEquals(CrazyDiamondRules.RUSH_LENGTH,RushKinds.length(RushKinds.DIAMOND));assertEquals(StarPlatinumRules.RUSH_LENGTH,RushKinds.length(RushKinds.STAR));
    }
}
