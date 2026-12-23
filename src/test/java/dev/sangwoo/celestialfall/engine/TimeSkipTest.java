package dev.sangwoo.celestialfall.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sangwoo.celestialfall.stand.RushKinds;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import org.junit.jupiter.api.Test;

/**
 * The time erased out of what someone is doing as they strike King Crimson's clone (2.238.0, TimeSkip): how much of it,
 * and that every attack in the mod takes part.
 */
class TimeSkipTest {
    @Test void theirLastFifthIsLeft(){
        // the user's own example: a rush of five seconds, struck a second in, goes on from its fourth
        assertEquals(80,TimeSkip.from(100));
        assertEquals(60,TimeSkip.ticks(20,100));
        // Star Platinum's rush meets the clone with its first blow: 17 ticks of its 84 go on
        assertEquals(17,StarPlatinumRules.RUSH_LENGTH-TimeSkip.from(StarPlatinumRules.RUSH_LENGTH));
        assertEquals(TimeSkip.from(StarPlatinumRules.RUSH_LENGTH)-StarPlatinumRules.RUSH_FIRST,TimeSkip.ticks(StarPlatinumRules.RUSH_FIRST,StarPlatinumRules.RUSH_LENGTH));
    }
    @Test void aSingleBlowIsBeingDrawnBackAlready(){
        for(int combo=1;combo<StarPlatinumRules.LENGTH.length;combo++){
            int length=StarPlatinumRules.LENGTH[combo],contact=StarPlatinumRules.CONTACT[combo];
            int to=contact+TimeSkip.ticks(contact,length);
            assertTrue(to>contact,"combo "+combo+" goes on");
            assertTrue(to<length,"combo "+combo+" has something left");
        }
    }
    @Test void whatIsNotBegunOrNearlyOverIsAsItIs(){
        assertEquals(0,TimeSkip.ticks(-1,84));
        for(int age=TimeSkip.from(84);age<100;age++)assertEquals(0,TimeSkip.ticks(age,84));
        // never past its end, a tick left at the least
        for(int length=1;length<600;length++)for(int age=0;age<length;age++){
            int to=age+TimeSkip.ticks(age,length);
            assertTrue(to<length&&to>=age,length+" ticks long, struck at "+age+": "+to);
        }
    }
    @Test void theBlowsOfTheTimeGoneNeverStruck(){
        // each stand's rush: its blows after the jump are the last few of them
        for(int kind:new int[]{RushKinds.STAR,RushKinds.GOLD,RushKinds.DIAMOND,RushKinds.STONE}){
            int length=RushKinds.length(kind),left=0,all=0;
            for(int age=0;age<=length;age++)if(RushKinds.blowAt(kind,age)){all++;if(age>=TimeSkip.from(length))left++;}
            assertTrue(left>=3&&left<=all/4,"kind "+kind+": "+left+" of "+all);
        }
    }
}
