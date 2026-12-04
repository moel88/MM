package dev.sangwoo.celestialfall.client.stand;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** (2.166.0) When a stand does its acts at rest, and whether its user lets it (StandIdle). */
class StandIdleTest {
    static final float[][] LENGTHS={StarIdle.LENGTHS,GoldIdle.LENGTHS};
    static final double[] SLOTS={StarIdle.SLOT,GoldIdle.SLOT};

    /** Every client lays the same acts in the same slots; each act lies in its slot, with time at rest before the next. */
    @Test void theSlotsAreTheSameEverywhereAndEachActFitsInItsOwn(){
        for(int stand=0;stand<2;stand++)for(int u=0;u<4;u++){
            long seed=StandIdle.seed(new UUID(u*7919L+1,u*104729L+3),stand);
            assertEquals(seed,StandIdle.seed(new UUID(u*7919L+1,u*104729L+3),stand));
            double slot=SLOTS[stand];float[] lengths=LENGTHS[stand];
            double phase=StandIdle.phase(seed,slot);
            for(long j=0;j<4000;j++){
                var p=StandIdle.slot(seed,j,slot,lengths);
                assertEquals(p,StandIdle.slot(seed,j,slot,lengths),"the same everywhere");
                if(p.act()<0)continue;
                double begin=j*slot-phase;
                assertTrue(p.start()>=begin+StandIdle.FROM-1e-9,"it begins a moment into its slot");
                assertTrue(p.end()<=begin+slot-2.5,"it ends well before the next slot: "+(begin+slot-p.end()));
                assertEquals(j,StandIdle.slotOf(seed,p.start(),slot),"its start is in its slot");
            }
        }
    }
    /** A quarter of the slots rest; the acts come up about as often as each other, never one twice running. */
    @Test void theActsGoRoundNeverTheSameTwiceRunning(){
        for(int stand=0;stand<2;stand++)for(int u=0;u<3;u++){
            long seed=StandIdle.seed(UUID.nameUUIDFromBytes(("player"+u).getBytes()),stand);
            float[] lengths=LENGTHS[stand];int n=lengths.length;int[] count=new int[n];int rest=0,total=20000;int last=-1;
            for(long j=0;j<total;j++){
                var p=StandIdle.slot(seed,j,SLOTS[stand],lengths);
                if(p.act()<0){rest++;last=-1;continue;}
                count[p.act()]++;
                assertNotEquals(last,p.act(),"slot "+j+": the same act twice running");
                last=p.act();
            }
            assertEquals(StandIdle.REST,rest/(double)total,.02,"a quarter rest");
            for(int a=0;a<n;a++)assertEquals(1d/n,count[a]/(double)(total-rest),.02,"act "+a+" as often as the others");
        }
    }
    /** {@code around} gives the act going on, or the next to come with none between. */
    @Test void aroundIsTheActGoingOnOrTheNext(){
        long seed=StandIdle.seed(new UUID(5,9),0);
        for(double t=0;t<3000;t+=.37){
            var p=StandIdle.around(seed,t,StarIdle.SLOT,StarIdle.LENGTHS);
            if(p.on(t))continue;
            if(p.act()>=0)assertTrue(p.start()>t,"the next is to come at "+t);
            // nothing going on now
            long j=StandIdle.slotOf(seed,t,StarIdle.SLOT);
            assertFalse(StandIdle.slot(seed,j,StarIdle.SLOT,StarIdle.LENGTHS).on(t),"at "+t);
        }
    }
    /** For filming: the acts one after another, each whole, DEMO_GAP apart. */
    @Test void theFilmedActsComeOneAfterAnother(){
        int[] acts={0,1,2,3,4};double from=10;
        double at=from;
        for(int a:acts){
            var p=StandIdle.demo(acts,from,at+.01,StarIdle.LENGTHS);
            assertEquals(a,p.act());assertEquals(at,p.start(),1e-9);
            at=p.end()+StandIdle.DEMO_GAP;
        }
        assertEquals(-1,StandIdle.demo(acts,from,at+100,StarIdle.LENGTHS).act());
    }

    /** Still for a while before an act, it lets it be all through it; its weight (let times eased in and out) never jumps. */
    @Test void stillAllAlongItDoesTheWholeAct(){
        var rest=new StandIdle.Rest();var plan=new StandIdle.Plan(0,10,5.2);
        float last=0;
        for(int k=0;k<=400;k++){
            double now=k/20.0;rest.tick(0,64,0,0,true,now,plan);
            if(now>=plan.start()&&now<plan.end())assertEquals(1,rest.go(1),1e-3,"let be at "+now);
            for(int f=0;f<3;f++){
                double t=now+f/60.0;float w=plan.on(t)?rest.go(f/3.0)*StandIdle.within((float)(t-plan.start()),.55f,5.2f,.6f):0;
                assertTrue(Math.abs(w-last)<.06f,"jumps at "+t);last=w;
            }
        }
    }
    /** Its user still moving a moment before the act begins (or it only just settled): it does none of it. */
    @Test void movingJustBeforeItDoesNoneOfIt(){
        for(boolean settledLate:new boolean[]{false,true}){
            var rest=new StandIdle.Rest();var plan=new StandIdle.Plan(1,10,3.6);
            for(int k=0;k<=320;k++){
                double now=k/20.0;
                // moving (or not yet settled) till half a second before the act
                boolean moving=now<9.5;
                rest.tick(settledLate?0:moving?now:9.5,64,0,0,!settledLate||!moving,now,plan);
                if(plan.on(now))assertEquals(0,rest.go(1),1e-6,"not let at "+now);
            }
        }
    }
    /** Its user setting off in the middle of an act: it lets go of it within a quarter of a second, eased, and not again. */
    @Test void movingInTheMiddleItLetsGoOfIt(){
        var rest=new StandIdle.Rest();var plan=new StandIdle.Plan(2,10,4);
        float last=1;
        for(int k=0;k<=320;k++){
            double now=k/20.0,x=now<12?0:(now-12)*4;
            rest.tick(x,64,0,0,true,now,plan);
            if(now<12)continue;
            assertTrue(last-rest.go(1)<.35f,"lets go eased at "+now);last=rest.go(1);
            if(now>=12.3)assertTrue(rest.go(1)<.05f,"let go by "+now+": "+rest.go(1));
        }
        // still again before the act is over: not again
        var again=new StandIdle.Rest();
        for(int k=0;k<=320;k++){
            double now=k/20.0;boolean moving=now>=11&&now<11.5;
            again.tick(moving?(now-11)*4:now<11?0:2,64,0,0,true,now,plan);
            if(now>=11.6&&plan.on(now))assertTrue(again.go(1)<.05f,"not again at "+now);
        }
    }
    /** A skill on it (seen in a frame) is as its user moving. */
    @Test void aSkillOnItIsNotRest(){
        var rest=new StandIdle.Rest();var plan=new StandIdle.Plan(0,10,5.2);
        for(int k=0;k<=260;k++){
            double now=k/20.0;
            if(now>=11&&now<11.4)rest.busy(now);
            rest.tick(0,64,0,0,true,now,plan);
            if(now>=11.65)assertTrue(rest.go(1)<.05f,"let go at "+now);
        }
    }
    /**
     * An act held as something takes the place of the stance at rest: as it was last seen at rest while that comes on,
     * none once it is all the way on, held still should it go back before then and let go of over FADE once it has, and
     * nothing stale held should frames not have been drawn.
     */
    @Test void anActIsHeldWhileSomethingTakesTheStanceAtRestsPlace(){
        var h=new StandIdle.Hold(4);float[] act={0,1,0,0},live={0,0,1,0};
        assertEquals(.8f,h.keep(act.clone(),.8f,0,0),0,"at rest: as it is");
        float[] got=live.clone();
        assertEquals(.8f,h.keep(got,.3f,.4f,.05),0,"coming on: as it was last at rest");assertArrayEquals(act,got);
        assertEquals(0,h.keep(live.clone(),.2f,1,.2),0,"all the way on: none");
        assertEquals(0,h.keep(live.clone(),0,0,.6),0,"at rest again: as it is");
        var g=new StandIdle.Hold(4);g.keep(act.clone(),1,0,0);
        for(double t=.02;t<.2;t+=.02)assertEquals(1,g.keep(live.clone(),.5f,t<.1?.3f:.15f,t),0,"half on and going back: held still");
        float last=1;
        for(double t=.2;t<=.2+StandIdle.Hold.FADE+.05;t+=1/60.0){
            got=live.clone();float k=g.keep(got,0,0,t);
            assertTrue(k<=last+1e-6f&&last-k<.12f,"let go of smoothly at "+t);if(k>0)assertArrayEquals(act,got);last=k;
        }
        assertEquals(0,last,1e-4);
        var o=new StandIdle.Hold(4);o.keep(act.clone(),1,0,0);
        assertEquals(.3f,o.keep(live.clone(),.3f,.5f,5),0,"none seen at rest just before: as it is");
    }
    /** The clock goes on a tick a tick, eased toward the world's: never back, caught up soon, put right at once when far off. */
    @Test void theClockFollowsTheWorldsTime(){
        var c=new StandIdle.Clock();long world=1000;c.tick(world);
        double last=c.now;
        for(int i=0;i<200;i++){
            world+=i==20?6:i==60?-6:1;
            c.tick(world);
            assertTrue(c.now>last,"never back");assertTrue(c.now-last<=3+1e-9,"never more than three ticks a tick");last=c.now;
            if(i==50||i==100)assertEquals(world,c.now,.6,"caught up");
        }
        world+=500;c.tick(world);assertEquals(world,c.now,1e-9,"put right at once");
        // the frames between two ticks go from the one to the other
        assertEquals(c.before/20,c.seconds(9,10),1e-9);assertEquals(c.now/20,c.seconds(10,10),1e-9);
    }
}
