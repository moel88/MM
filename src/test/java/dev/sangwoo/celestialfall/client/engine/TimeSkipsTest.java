package dev.sangwoo.celestialfall.client.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sangwoo.celestialfall.engine.TimeSkip;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The time erased out of what is drawn of someone's attacks (2.238.0, TimeSkips): theirs, on, and told of by the server. */
class TimeSkipsTest {
    /** A motion as an attack's class keeps one: a clock this client's ticks run on. */
    private static final class Drawn{
        long ticks,received;boolean over,heard=true;
        long age(){return over||!heard?-1:ticks-received;}
    }
    private static Drawn motion(UUID user,int length,int age){
        var d=new Drawn();d.ticks=age;TimeSkips.motion(user,length,d::age,n->d.received-=n);return d;
    }
    @AfterEach void clear(){TimeSkips.clear();}

    @Test void whoeverStruckTheCloneGoesOnFromTheirLastFifth(){
        UUID me=UUID.randomUUID(),other=UUID.randomUUID();
        var rush=motion(me,84,3);var theirs=motion(other,84,3);
        TimeSkips.skip(me);
        assertEquals(TimeSkip.from(84),rush.age());
        // no one else's
        assertEquals(3,theirs.age());
        // once more (the word of it twice): it is as far as that already
        TimeSkips.skip(me);assertEquals(TimeSkip.from(84),rush.age());
    }
    @Test void onlyWhatIsOnAndTheServerHasToldOf(){
        UUID me=UUID.randomUUID();
        var over=motion(me,28,12);over.over=true;
        // pressed here after the blow that struck the clone: the server has not told of it, it began after the time erased
        var ahead=motion(me,28,1);ahead.heard=false;
        var late=motion(me,28,26);
        TimeSkips.skip(me);
        assertEquals(0,over.received);assertEquals(0,ahead.received);
        // past its last fifth by itself: as it is
        assertEquals(26,late.age());
    }
    private static Drawn blow(UUID user,int contact,int length,int age){
        var d=new Drawn();d.ticks=age;TimeSkips.blow(user,contact,length,d::age,n->d.received-=n);return d;
    }
    @Test void aSingleBlowIsCutOnlyOnceItHasLanded(){
        // a strong punch (12 ticks to its blow, 28 long) still on its way as something else of theirs strikes the clone: it lands when it would have
        UUID me=UUID.randomUUID();
        var coming=blow(me,12,28,5);
        TimeSkips.skip(me);
        assertEquals(5,coming.age());assertFalse(TimeSkips.held(me));
        // the server's word of it comes a tick or two ahead of the blow here, by how the line jitters: it landed there
        var landing=blow(me,12,28,10);
        TimeSkips.skip(me);
        assertEquals(TimeSkip.from(28),landing.age());
    }
    @Test void theServerHoldsThemInItUntilTheEndItWouldHaveHad(){
        // cut at its blow, 12 ticks in: the server has them in it for the 16 ticks left of it, and takes nothing of theirs till then
        UUID me=UUID.randomUUID(),other=UUID.randomUUID();
        blow(me,12,28,12);
        assertFalse(TimeSkips.held(me));
        TimeSkips.skip(me);
        assertTrue(TimeSkips.held(me));assertFalse(TimeSkips.held(other));
        for(int i=0;i<15;i++)TimeSkips.tick();
        assertTrue(TimeSkips.held(me));
        TimeSkips.tick();assertFalse(TimeSkips.held(me));
        // a basic attack or a skill the server is taken on in too holds no one
        motion(me,84,3);TimeSkips.skip(me);assertFalse(TimeSkips.held(me));
    }
    @Test void aMotionIsLetGoLongAfterItsEnd(){
        motion(UUID.randomUUID(),28,0);
        for(int i=0;i<28;i++)TimeSkips.tick();
        assertEquals(1,TimeSkips.kept());
        for(int i=0;i<200;i++)TimeSkips.tick();
        assertEquals(0,TimeSkips.kept());
    }
}
