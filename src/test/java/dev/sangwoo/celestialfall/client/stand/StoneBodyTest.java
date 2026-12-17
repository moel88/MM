package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.client.stand.StoneBody.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Stone Free's Y as it is seen (2.202.0, user request: "그냥 Y를 누르면 몸이 실로 변해 구멍을 만들어 적의 평타를 통과
 * 할 수 있어 최대 4회 ... Y홀드는 실로 자신의 몸을 꿰매서 30회복"): each of a thread body's four places comes loose as
 * it begins and winds back as a basic attack uses it up or the body ends, so what is left can be read off the body; a
 * hole opens at once, stays open and winds shut; the sewing's stitches go in one after another, are drawn tight over the
 * rest of its second, and sink in once healed or come out cut short. Smooth at 60 frames a second, whenever it ends.
 */
class StoneBodyTest {
    static final float FRAME=1/60f;
    static Body body(){return new Body(100,0,StandRush.ticks,7);}

    @Test void aThreadBodysPlacesComeLooseAndWindBackOneForEachPass(){
        var b=body();
        assertTrue(b.on());assertEquals(StoneFreeRules.BODY_PASSES,b.left());assertEquals(StoneBodyShapes.PLACES,b.usedAt.length);
        for(int k=0;k<4;k++){
            assertEquals(0,b.loose(k,0),0);assertEquals(1,b.loose(k,LOOSEN),1e-6f);assertEquals(1,b.loose(k,19.9f),1e-6f);
        }
        // a basic attack goes through it: its first place winds back, the others stay loose
        b.used=1;b.usedAt[0]=3;
        assertEquals(3,b.left());
        assertEquals(1,b.loose(0,3),1e-6f);assertEquals(0,b.loose(0,3+WIND),1e-6f);
        assertTrue(b.loose(0,3+WIND/2)>.2f&&b.loose(0,3+WIND/2)<.8f);
        for(int k=1;k<4;k++)assertEquals(1,b.loose(k,9),1e-6f);
        // the fourth: nothing left, and the body winds back whole as it ends
        b.used=4;b.usedAt[1]=5;b.usedAt[2]=6;b.usedAt[3]=7;b.ended=7;
        assertFalse(b.on());assertEquals(0,b.left());
        for(int k=0;k<4;k++)assertEquals(0,b.loose(k,7+WIND),1e-6f);
        assertTrue(b.shows(7.2f));assertFalse(b.shows(7+Math.max(WIND,REDO)+.01f));assertFalse(b.shows(-.1f));
    }
    @Test void aThreadBodyThatRunsOutWindsBackAllAtOnce(){
        var b=body();float end=StoneFreeRules.BODY_LENGTH/20f;
        b.ended=end;
        for(int k=0;k<4;k++){
            assertEquals(1,b.loose(k,end),1e-6f);assertEquals(0,b.loose(k,end+WIND),1e-6f);
            float last=1;
            for(float t=end-.2f;t<end+WIND+.2f;t+=FRAME){
                float v=b.loose(k,t);assertTrue(v>=0&&v<=1&&v<=last+1e-6f&&last-v<.09f,"it winds back without a jump");last=v;
            }
        }
        // a place used up just before the end keeps winding back from when it was used
        b.usedAt[2]=end-.1f;
        assertTrue(b.loose(2,end+.1f)<b.loose(1,end+.1f));
        // one first heard of partway through is loose already
        var late=body();late.late=true;
        assertEquals(1,late.loose(0,0),1e-6f);
    }
    @Test void aHoleOpensAtOnceStaysOpenAndWindsShut(){
        var h=new Hole(0,2,90,.6f,5,11);
        assertEquals(0,h.open(1.99f),0);assertFalse(h.shows(1.99f));assertTrue(h.shows(2));
        assertEquals(1,h.open(2+HOLE_OPEN),1e-3f);assertEquals(1,h.open(2+HOLE_OPEN+HOLE_HELD-.01f),1e-6f);
        assertEquals(0,h.shut(2+HOLE_OPEN+HOLE_HELD),0);
        float until=2+HOLE_OPEN+HOLE_HELD;
        assertEquals(until,h.until,1e-6f);
        assertEquals(0,h.open(until+HOLE_SHUT),1e-6f);assertEquals(1,h.shut(until+HOLE_SHUT),1e-6f);assertFalse(h.shows(until+HOLE_SHUT));
        // open within two frames, then never a jump
        assertTrue(HOLE_OPEN<.1f);
        float last=h.open(2+HOLE_OPEN);
        for(float t=2+HOLE_OPEN;t<until+HOLE_SHUT+.1f;t+=FRAME){
            float v=h.open(t);assertTrue(v>=0&&v<=1.0001f&&Math.abs(v-last)<.06f,"a hole winds shut without a jump at "+t);last=v;
        }
        // as it opens it springs a little past its width, never far
        for(float t=2;t<2+HOLE_OPEN;t+=.002f)assertTrue(h.open(t)>=0&&h.open(t)<1.1f);
        // more blows of the same basic attack hold it open longer
        h.until=3;assertEquals(1,h.open(2.9f),1e-6f);assertTrue(h.shows(3.2f));
        assertEquals(90,h.yaw(),0);assertEquals(.6f,h.height(),0);
    }
    @Test void aThreadBodyShowsUntilItsLastHoleIsShut(){
        var b=body();b.ended=4;
        b.holes.add(new Hole(3,3.95f,0,.5f,-1,3));
        float shut=3.95f+HOLE_OPEN+HOLE_HELD+HOLE_SHUT;
        assertTrue(shut>4+Math.max(WIND,REDO));
        assertTrue(b.shows(shut-.02f));assertFalse(b.shows(shut+.02f));
    }
    @Test void theWholeBodyComesUndoneAsItBeginsAndWindsShutAsItEnds(){
        // (2.203.0, user request: "퀄리티가 너무 안 좋아 엄청 올려봐")
        var b=body();
        assertEquals(0,b.undone(-.1f),0);assertEquals(0,b.undone(0),0);assertEquals(1,b.undone(UNDO),1e-6f);assertEquals(1,b.undone(19.9f),1e-6f);
        assertTrue(UNDO<=.6f,"thread within half a second or so of the key");
        float last=0;
        for(float t=0;t<UNDO+.1f;t+=FRAME){float v=b.undone(t);assertTrue(v>=last&&v-last<.06f,"it comes undone without a jump");last=v;}
        // its threads are flung out at once, and settle round it
        assertEquals(0,b.flung(0),0);assertEquals(1,b.flung(FLUNG_OUT),1e-6f);assertEquals(0,b.flung(FLUNG_OUT+FLUNG_BACK),1e-6f);assertEquals(0,b.flung(9),0);
        last=0;
        for(float t=0;t<1;t+=FRAME){float v=b.flung(t);assertTrue(v>=0&&v<=1&&Math.abs(v-last)<.28f,"flung and settling without a jump at "+t);last=v;}
        // it ends: wound shut again, whole by the time nothing of it shows
        b.ended=6;
        assertEquals(1,b.undone(6),1e-6f);assertEquals(0,b.undone(6+REDO),1e-6f);
        last=1;
        for(float t=6;t<6+REDO+.1f;t+=FRAME){float v=b.undone(t);assertTrue(v<=last&&last-v<.06f,"it winds shut without a jump");last=v;}
        assertFalse(b.shows(6+Math.max(WIND,REDO)+.01f));
        // one first heard of partway through is thread already, and nothing of it is flung
        var late=body();late.late=true;
        assertEquals(1,late.undone(0),1e-6f);assertEquals(0,late.flung(.1f),0);
    }
    @Test void aBasicAttackGoingThroughThrowsTheWholeBodyWiderForAMoment(){
        var b=body();
        assertEquals(0,b.pulse(3),0);
        b.holes.add(new Hole(0,3,90,.6f,5,11));
        assertEquals(0,b.pulse(2.99f),0);assertEquals(1,b.pulse(3+PULSE_UP),1e-6f);assertEquals(0,b.pulse(3+PULSE_UP+PULSE_DOWN),1e-6f);
        // up at once (a blow lands in a frame or two), then settling without a jump
        assertTrue(PULSE_UP<=.07f);
        float last=1;
        for(float t=3+PULSE_UP;t<4;t+=FRAME){float v=b.pulse(t);assertTrue(v>=0&&v<=last+1e-6f&&last-v<.06f,"settling without a jump at "+t);last=v;}
        // another blow of the same basic attack holds its hole open, but throws the body no wider again
        var more=new Hole(0,3.4f,90,.6f,5,12);more.again=true;b.holes.add(more);
        assertEquals(b.pulse(3.45f),smooth((3.45f-3)/PULSE_UP)*(1-smooth((3.45f-3-PULSE_UP)/PULSE_DOWN)),1e-6f);
        // the next basic attack does
        b.holes.add(new Hole(1,5,90,.6f,5,13));
        assertEquals(1,b.pulse(5+PULSE_UP),1e-6f);
    }
    static Sewing sewing(){return new Sewing(100,0,StandRush.ticks,9);}
    @Test void theSewingGoesInStitchByStitchIsDrawnTightAndSinksIn(){
        assertEquals(StoneFreeRules.SEW_LENGTH/20f,SEW_LENGTH,0);assertEquals(1,SEW_LENGTH,0,"a second");
        assertTrue(STITCHED>.5f&&STITCHED<SEW_LENGTH);
        var s=sewing();
        assertTrue(s.on());assertFalse(s.healedYet());
        assertEquals(0,s.stitched(0),0);assertEquals(1,s.stitched(STITCHED),1e-6f);assertEquals(1,s.stitched(5),0);
        assertEquals(0,s.tight(STITCHED),0);assertEquals(1,s.tight(SEW_LENGTH),1e-6f);
        assertEquals(1,s.shown(0),0);assertEquals(1,s.shown(SEW_LENGTH),0);assertEquals(0,s.shown(-.01f),0);
        float lastStitched=0,lastTight=0,lastShown=1;
        for(float t=0;t<SEW_LENGTH+SINK+.3f;t+=FRAME){
            float a=s.stitched(t),b=s.tight(t),c=s.shown(t);
            assertTrue(a>=lastStitched&&a-lastStitched<.03f,"the stitches go in one after another");
            assertTrue(b>=lastTight&&b-lastTight<.13f,"drawn tight without a jerk");
            assertTrue(c<=lastShown&&lastShown-c<.06f,"the stitches sink in without a jump");
            lastStitched=a;lastTight=b;lastShown=c;
        }
        // healed as its second ends: the stitches sink in from then
        s.healedAt=SEW_LENGTH;s.healed=StoneFreeRules.SEW_HEAL;
        assertTrue(s.healedYet());assertFalse(s.on());
        assertEquals(1,s.shown(SEW_LENGTH+.1f),0);assertEquals(0,s.shown(SEW_LENGTH+.12f+SINK),1e-6f);
    }
    @Test void aSewingCutShortComesOutAsFarAsItHadCome(){
        var s=sewing();s.stopped=.4f;
        assertFalse(s.on());assertFalse(s.healedYet());
        float had=.4f/STITCHED;
        assertEquals(had,s.stitched(.4f),1e-6f);assertEquals(had,s.stitched(.6f),1e-6f,"no stitch more goes in");
        assertEquals(0,s.tight(.9f),0,"never drawn tight");
        assertEquals(1,s.shown(.4f),0);assertEquals(0,s.shown(.4f+UNPICK),1e-6f);
        float last=1;
        for(float t=.4f;t<.4f+UNPICK+.1f;t+=FRAME){float v=s.shown(t);assertTrue(v<=last&&last-v<.12f);last=v;}
        // the arm sewing it goes back to its side as the thread comes out
        assertEquals(0,sewWeight(.4f+UNPICK+.3f,.4f),1e-3f);
    }
}
