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
