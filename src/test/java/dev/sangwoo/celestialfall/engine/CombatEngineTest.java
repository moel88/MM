package dev.sangwoo.celestialfall.engine;

import dev.sangwoo.celestialfall.combat.CombatState;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import java.util.Random;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The combat engine (2.157.0): bare hands' strikes as its chain with the very numbers they had and running just as they
 * did, what may be done when by one table, the perfect guard and the evasive, the lag compensation's wind-back, its
 * shapes, and the client's prediction agreeing with the server however far apart their clocks are.
 */
class CombatEngineTest {
    /**
     * 2.156.0's combat state (before the engine), its rules as they were, word for word: the engine's is held to it.
     * (Its slows from what only slows and its cut are left out: the engine did not touch them.)
     */
    private static final class Before {
        static final int[] WINDUP={0,3,4,5,6}, DURATION={0,10,11,13,19};
        static final int DASH_TICKS=7, DASH_COOLDOWN=24, BREAK_TICKS=20;
        int combo, attack, serial;
        long attackStart=-1000, comboUntil, dashStart=-1000, dashReady, brokenUntil, combatUntil;
        long guardHeartbeat=-1000, lastGuardHit=-1000, lastRequest=-1000;
        long brokenAt=-1000, disabledUntil, disabledAt=-1000, slowUntil;
        double slow;
        long staggerUntil, sealedUntil;
        boolean guarding, queued, hitDone;
        float pressure, dashForward=1, dashSide;
        boolean broken(long now) { return now<brokenUntil; }
        boolean sealed(long now) { return now<sealedUntil; }
        boolean disabled(long now) { return now<disabledUntil; }
        boolean staggered(long now) { return now<staggerUntil; }
        boolean locked(long now) { return broken(now)||disabled(now)||staggered(now); }
        boolean slowed(long now) { return now<slowUntil&&slow>0; }
        boolean dashing(long now) { return now>=dashStart && now<dashStart+DASH_TICKS; }
        boolean attacking(long now) { return attack>0 && now<attackStart+DURATION[attack]; }
        boolean requestAttack(long now) {
            if(now-lastRequest<3)return false;
            lastRequest=now;
            if(locked(now)||guarding||dashing(now))return false;
            if(attacking(now)) {
                if(attack<4 && now>=attackStart+DURATION[attack]-6)queued=true;
                return false;
            }
            startAttack(now);return true;
        }
        private void startAttack(long now) {
            combo=now>comboUntil||combo>=4?1:combo+1;
            attack=combo;attackStart=now;hitDone=false;queued=false;serial++;
            comboUntil=now+DURATION[attack]+14;combatUntil=now+100;
        }
        boolean hitDue(long now) {
            if(attack==0||hitDone||now<attackStart+WINDUP[attack])return false;
            hitDone=true;return true;
        }
        boolean tick(long now) {
            boolean changed=false;
            if(guarding && now-guardHeartbeat>16) { guarding=false;changed=true; }
            if(attack>0 && now>=attackStart+DURATION[attack]) {
                if(queued&&attack<4&&!locked(now)&&!guarding)startAttack(now);
                else {attack=0;queued=false;}
                changed=true;
            }
            if(now>comboUntil && attack==0)combo=0;
            if(!broken(now)&&now-lastGuardHit>=30&&pressure>0)pressure=Math.max(0,pressure-(guarding?.22f:.85f));
            return changed;
        }
        boolean guard(boolean hold,long now) {
            guardHeartbeat=now;
            boolean next=hold&&!locked(now)&&!attacking(now)&&!dashing(now)&&!sealed(now);
            boolean changed=next!=guarding;guarding=next;
            if(next) {combatUntil=now+100;queued=false;}
            return changed;
        }
        boolean guardHit(float damage,long now) {
            lastGuardHit=now;combatUntil=now+100;
            pressure=Math.min(100,pressure+Math.min(45,18+Math.max(0,damage)*5));
            if(pressure<100)return false;
            guarding=false;brokenUntil=now+BREAK_TICKS;brokenAt=now;attack=combo=0;queued=false;serial++;
            return true;
        }
        boolean seal(long now,int ticks) {
            long until=now+Math.max(0,ticks);boolean changed=until>sealedUntil||guarding;
            sealedUntil=Math.max(sealedUntil,until);
            if(guarding){guarding=false;queued=false;}
            combatUntil=Math.max(combatUntil,now+100);
            if(changed)serial++;
            return changed;
        }
        void breakGuard(long now,int ticks) {
            lastGuardHit=now;combatUntil=now+100;pressure=100;
            guarding=false;brokenUntil=now+ticks;brokenAt=now;attack=combo=0;queued=false;serial++;
        }
        void incapacitate(long now,int ticks,int slowTicks,double slow) {
            if(!disabled(now))disabledAt=now;
            disabledUntil=Math.max(disabledUntil,now+ticks);
            if(slowTicks>0&&slow>0){if(!slowed(now)||slow>=this.slow)this.slow=slow;slowUntil=Math.max(slowUntil,now+slowTicks);}
            combatUntil=Math.max(combatUntil,now+100);cancel(now);serial++;
        }
        void stagger(long now,long until,double slow) {
            staggerUntil=Math.max(staggerUntil,until);
            if(slow>0&&until>now){if(!slowed(now)||slow>=this.slow)this.slow=slow;slowUntil=Math.max(slowUntil,until);}
            combatUntil=Math.max(combatUntil,now+100);cancel(now);serial++;
        }
        boolean dash(long now,float forward,float side) {
            if(now<dashReady||locked(now)||attacking(now)||guarding||dashing(now))return false;
            float length=(float)Math.hypot(forward,side);
            dashForward=length<.1f?1:forward/length;dashSide=length<.1f?0:side/length;
            dashStart=now;dashReady=now+DASH_TICKS+DASH_COOLDOWN;combatUntil=now+100;combo=0;serial++;return true;
        }
        void stopDash(long now) { if(dashing(now))dashReady=Math.min(dashReady,now+DASH_COOLDOWN);dashStart=-1000; }
        void cancel(long now) { stopDash(now);attack=combo=0;queued=guarding=false;dashStart=-1000; }
    }
    private static String state(Before b){
        return b.combo+" "+b.attack+" "+b.serial+" "+b.attackStart+" "+b.comboUntil+" "+b.dashStart+" "+b.dashReady+" "+b.brokenUntil+" "+b.combatUntil
            +" "+b.guardHeartbeat+" "+b.lastGuardHit+" "+b.lastRequest+" "+b.brokenAt+" "+b.disabledUntil+" "+b.disabledAt+" "+b.slowUntil+" "+b.slow
            +" "+b.staggerUntil+" "+b.sealedUntil+" "+b.guarding+" "+b.queued+" "+b.hitDone+" "+b.pressure+" "+b.dashForward+" "+b.dashSide;
    }
    private static String state(CombatState b){
        return b.combo+" "+b.attack+" "+b.serial+" "+b.attackStart+" "+b.comboUntil+" "+b.dashStart+" "+b.dashReady+" "+b.brokenUntil+" "+b.combatUntil
            +" "+b.guardHeartbeat+" "+b.lastGuardHit+" "+b.lastRequest+" "+b.brokenAt+" "+b.disabledUntil+" "+b.disabledAt+" "+b.slowUntil+" "+b.slow
            +" "+b.staggerUntil+" "+b.sealedUntil+" "+b.guarding+" "+b.queued+" "+b.hitDone+" "+b.pressure+" "+b.dashForward+" "+b.dashSide;
    }

    @Test void bareHandsChainHasTheNumbersTheyAlwaysHad(){
        assertArrayEquals(Before.WINDUP,CombatState.WINDUP);
        assertArrayEquals(Before.DURATION,CombatState.DURATION);
        assertArrayEquals(new float[]{0,3,3,4,6},CombatState.DAMAGE);
        var c=Moves.BARE;assertEquals(4,c.size());assertEquals(6,c.queue);assertEquals(14,c.reset);assertEquals(3,c.every);
        for(int i=1;i<=4;i++){
            var move=c.move(i);var h=move.first();
            assertEquals(1,move.hits.size(),"one blow a strike");
            assertEquals(Before.WINDUP[i],h.tick());assertEquals(Before.DURATION[i],move.length);
            assertEquals(Move.Guard.BLOCKABLE,h.guard(),"every strike is blockable");
            var ray=(Hitbox.Ray)h.shape();assertEquals(3.15,ray.reach(),1e-9);assertEquals(.14,ray.pad(),1e-9);
            assertEquals(i==4?.95:0,h.knock(),1e-9,"only the fourth throws");
            assertEquals(Before.WINDUP[i],move.startup());assertEquals(1,move.active());
            assertEquals(move.length-move.startup()-1,move.recovery());
        }
        for(int i=0;i<Moves.count();i++)assertEquals(i,Moves.number(Moves.byNumber(i)),"a move's number names it");
    }
    /**
     * Pressed, guarded, dashed, struck, staggered, incapacitated, glitched and broken at random, the engine's combat state
     * and the one before it agree on everything tick after tick (the evasive and the perfect guard are never asked for).
     */
    @Test void theEngineRunsBareHandsJustAsBefore(){
        var random=new Random(157);
        for(int run=0;run<400;run++){
            var now=new CombatState();var old=new Before();
            for(long t=0;t<500;t++){
                assertEquals(old.tick(t),now.tick(t),"tick "+t);
                assertEquals(old.hitDue(t),now.hitDue(t),"blow due at "+t);
                int r=random.nextInt(1000);
                if(r<220)assertEquals(old.requestAttack(t),now.requestAttack(t),"press at "+t);
                else if(r<290){boolean h=random.nextInt(4)!=0;assertEquals(old.guard(h,t),now.guard(h,t),"guard at "+t);}
                else if(r<310){float f=random.nextInt(3)-1,s=random.nextInt(3)-1;assertEquals(old.dash(t,f,s),now.dash(t,f,s),"dash at "+t);}
                else if(r<325){long until=t+2+random.nextInt(14);double sl=random.nextBoolean()?.9:0;old.stagger(t,until,sl);now.stagger(t,until,sl);}
                else if(r<330){int ticks=5+random.nextInt(40),slowTicks=random.nextInt(50);double sl=random.nextDouble();old.incapacitate(t,ticks,slowTicks,sl);now.incapacitate(t,ticks,slowTicks,sl);}
                else if(r<360){float d=1+random.nextInt(8);assertEquals(old.guardHit(d,t),now.guardHit(d,t),"blow on the guard at "+t);}
                else if(r<363){int ticks=10+random.nextInt(40);old.breakGuard(t,ticks);now.breakGuard(t,ticks);}
                else if(r<366){int ticks=random.nextInt(60);assertEquals(old.seal(t,ticks),now.seal(t,ticks),"glitched at "+t);}
                assertEquals(state(old),state(now),"run "+run+" tick "+t);
                assertEquals(old.attacking(t),now.attacking(t));assertEquals(old.dashing(t),now.dashing(t));assertEquals(old.locked(t),now.locked(t));
            }
        }
    }
    @Test void oneTableSaysWhatMayBeDoneWhen(){
        var s=new CombatState();
        assertEquals(Actions.Phase.FREE,Actions.phase(s,0));
        for(var a:new Actions.Act[]{Actions.Act.ATTACK,Actions.Act.GUARD,Actions.Act.DASH})assertTrue(Actions.may(s,0,a),a+" when free");
        assertFalse(Actions.may(s,0,Actions.Act.EVADE),"nothing to get out of");
        s.requestAttack(10);assertEquals(Actions.Phase.ATTACKING,Actions.phase(s,11));
        assertFalse(Actions.may(s,11,Actions.Act.GUARD));assertFalse(Actions.may(s,11,Actions.Act.DASH));assertFalse(Actions.may(s,11,Actions.Act.ATTACK),"one at a time (a press near its end is kept)");
        s=new CombatState();s.guard(true,0);assertEquals(Actions.Phase.GUARDING,Actions.phase(s,1));
        assertFalse(Actions.may(s,1,Actions.Act.ATTACK));assertFalse(Actions.may(s,1,Actions.Act.DASH));assertTrue(Actions.may(s,1,Actions.Act.GUARD));
        s=new CombatState();s.seal(0,40);assertFalse(Actions.may(s,5,Actions.Act.GUARD),"glitched: no guard");assertTrue(Actions.may(s,5,Actions.Act.ATTACK));
        s=new CombatState();s.dash(0,1,0);assertEquals(Actions.Phase.DASHING,Actions.phase(s,2));
        assertFalse(Actions.may(s,CombatState.DASH_TICKS+1,Actions.Act.DASH),"its cooldown");assertTrue(Actions.may(s,CombatState.DASH_TICKS+CombatState.DASH_COOLDOWN,Actions.Act.DASH));
        s=new CombatState();s.stagger(0,10,.9);assertEquals(Actions.Phase.STAGGERED,Actions.phase(s,1));
        s=new CombatState();s.incapacitate(0,10,10,.5);assertEquals(Actions.Phase.INCAPACITATED,Actions.phase(s,1));
        s=new CombatState();s.breakGuard(0,10);assertEquals(Actions.Phase.GUARD_BROKEN,Actions.phase(s,1));
        for(var phase:Actions.Phase.values()){
            boolean held=phase==Actions.Phase.STAGGERED||phase==Actions.Phase.INCAPACITATED||phase==Actions.Phase.GUARD_BROKEN;
            assertEquals(held,Actions.held(phase),phase+": the evasive gets them out of it");
        }
        // held: nothing but the evasive (which their cooldown allows)
        s=new CombatState();s.stagger(0,20,.9);
        for(var a:new Actions.Act[]{Actions.Act.ATTACK,Actions.Act.GUARD,Actions.Act.DASH})assertFalse(Actions.may(s,3,a),a+" when held");
        assertTrue(Actions.may(s,3,Actions.Act.EVADE));
        s.evadeReady=50;assertFalse(Actions.may(s,3,Actions.Act.EVADE),"not before it is ready");
    }
    @Test void aGuardJustRaisedTakesABlowPerfectlyAtMostOnceASecond(){
        var s=new CombatState();
        s.guard(true,100);
        for(long t=100;t<100+Defense.PERFECT_WINDOW;t++)assertTrue(s.perfect(t),"within its window: "+t);
        assertFalse(s.perfect(100+Defense.PERFECT_WINDOW),"past it");
        s.guard(true,103);assertTrue(s.perfect(103),"holding it on keeps the window it opened");
        // dropped and raised again within the second: no new window; a second after the last, one again
        s.guard(false,108);s.guard(true,110);assertFalse(s.perfect(110),"tapping opens none");assertFalse(s.perfect(111));
        s.guard(false,115);s.guard(true,100+Defense.PERFECT_EVERY);
        assertTrue(s.perfect(100+Defense.PERFECT_EVERY),"a second later it opens again");
        // a perfect blow puts nothing on the guard and takes some off, and does not close the window for the next
        s.pressure=50;s.perfectHit(121);assertEquals(50-Defense.PERFECT_EASE,s.pressure,1e-6);assertTrue(s.perfect(122));
        s.pressure=5;s.perfectHit(122);assertEquals(0,s.pressure,1e-6,"not below nothing");
        // a boss raising its guard without meaning a perfect one opens none, and a broken guard takes none perfectly
        var b=new CombatState();b.guard(true,0,false);assertFalse(b.perfect(1));
        var c=new CombatState();c.guard(true,0);c.breakGuard(1,40);assertFalse(c.perfect(2));
        // a guard that cannot go up opens none: mid-strike
        var d=new CombatState();d.requestAttack(0);d.guard(true,1);assertFalse(d.guarding);assertFalse(d.perfect(1));assertEquals(-1000,d.perfectAt);
        assertTrue(Defense.parries(3.15));assertTrue(Defense.parries(Defense.PARRY_REACH));assertFalse(Defense.parries(8.5),"a sword from afar is not turned back");
        assertTrue(Defense.opens(-1000,0));assertFalse(Defense.opens(0,Defense.PERFECT_EVERY-1));assertTrue(Defense.opens(0,Defense.PERFECT_EVERY));
    }
    @Test void theEvasiveGetsThemOutOfWhatHoldsThemOnceInFifteenSeconds(){
        // a stagger, an incapacitation, a broken guard: each let go of
        for(int kind=0;kind<3;kind++){
            var s=new CombatState();
            if(kind==0)s.stagger(10,30,.9);else if(kind==1)s.incapacitate(10,60,60,.95);else{s.guard(true,0);s.breakGuard(10,40);}
            assertTrue(s.locked(11));
            assertTrue(s.evade(11,0,0),"out of it");
            assertFalse(s.locked(11),"let go");assertFalse(s.slowed(11),"its slow too");assertFalse(s.broken(11));
            assertEquals(-1,s.evadeForward,1e-6,"back if no way was pressed");
            assertTrue(s.evading(11));assertTrue(s.evading(11+Defense.EVADE_TICKS-1));assertFalse(s.evading(11+Defense.EVADE_TICKS));
            for(long t=11;t<11+Defense.EVADE_SAFE;t++)assertTrue(s.untouchable(t),"untouchable "+t);
            assertFalse(s.untouchable(11+Defense.EVADE_SAFE));assertFalse(s.untouchable(10),"not before it");
            assertEquals(Actions.Phase.EVADING,Actions.phase(s,12));
            assertFalse(s.requestAttack(13),"no attack mid-evasive");assertFalse(s.dash(13,1,0));s.guard(true,13);assertFalse(s.guarding);
            assertFalse(s.evade(13,1,0),"no second one");
            assertTrue(s.requestAttack(11+Defense.EVADE_TICKS),"free once it is over");
            long ready=11+Defense.EVADE_TICKS+Defense.EVADE_COOLDOWN;assertEquals(ready,s.evadeReady);
            s.stagger(ready-10,ready+20,.9);assertFalse(s.evade(ready-1,0,0),"not before its cooldown");assertTrue(s.evade(ready,1,0));
        }
        // nothing holds them: no evasive; a barrage's hold (the server's) is something
        var free=new CombatState();assertFalse(free.evade(5,1,0));assertTrue(free.evade(5,1,0,true),"a barrage holds them");
        assertEquals(1,free.evadeForward,1e-6);
        var side=new CombatState();side.stagger(0,20,.9);side.evade(1,1,1);
        assertEquals(1,Math.hypot(side.evadeForward,side.evadeSide),1e-6,"its way is a direction");
        // it carries them about as far as a dash, quicker
        double dash=0;for(int i=0;i<CombatState.DASH_TICKS;i++)dash+=CombatState.dashSpeed(i);
        assertTrue(Defense.evadeDistance()>4&&Defense.evadeDistance()<dash,"evasive "+Defense.evadeDistance()+" dash "+dash);
        assertEquals(0,Defense.evadeSpeed(-1));assertEquals(0,Defense.evadeSpeed(Defense.EVADE_TICKS));
        for(int i=1;i<Defense.EVADE_TICKS;i++)assertTrue(Defense.evadeSpeed(i)<=Defense.evadeSpeed(1),"fastest at the push off");
    }
    @Test void targetsAreWoundBackAsFarAsTheStrikerSawThem(){
        assertEquals(0,Rewind.offset(100,-1),"no time sent: as things stand");
        assertEquals(Rewind.INTERP,Rewind.offset(100,100),"no lag: the slide only");
        assertEquals(3+Rewind.INTERP,Rewind.offset(103,100),"a round trip of three ticks");
        assertEquals(Rewind.MAX,Rewind.offset(200,100),"at most MAX");
        assertEquals(0,Rewind.offset(100,110),"a client ahead of the server winds nothing back");
        assertTrue(Rewind.MAX<Rewind.KEEP,"what is kept covers the most wound back");
        // /botand engine rewind off: nothing is wound back (on again as it was)
        try{Rewind.enabled=false;assertEquals(0,Rewind.offset(103,100),"off: as things stand");}finally{Rewind.enabled=true;}
        assertEquals(3+Rewind.INTERP,Rewind.offset(103,100));
        // (2.160.0) a skill's blows, any tick into its cast: wound back as far as its press's presser saw (Swings.seen's)
        assertEquals(100,Rewind.back(100,-1),"untimed: as things stand");
        assertEquals(-1,Rewind.delta(100,-1));assertEquals(3,Rewind.delta(103,100));assertEquals(0,Rewind.delta(100,104),"a clock ahead: no lag");
        for(long delta=0;delta<=12;delta++)for(long start=0;start<=4;start++)for(int into=0;into<=30;into++){
            long now=1000+start+into;
            assertEquals(dev.sangwoo.celestialfall.engine.Swings.seen(now,1000+start-delta,into,true),Rewind.back(now,delta),"delta "+delta+" into "+into);
        }
        assertEquals(100-Rewind.MAX,Rewind.back(100,40),"at most MAX");
    }
    @Test void theShapesMeetWhatTheyShould(){
        var ray=Moves.BARE_RAY;Vec3d eye=new Vec3d(0,1.62,0),end=new Vec3d(0,1.62,3.15);
        assertEquals(2.5,Hitbox.along(ray,eye,end,new Box(-.3,0,2.64,.3,1.8,3.1)).orElse(-1),1e-6,"a body in reach, met at its face grown by the pad");
        assertTrue(Hitbox.along(ray,eye,end,new Box(.1,0,1.5,.7,1.8,2.1)).isPresent(),"grazed within the pad");
        assertFalse(Hitbox.along(ray,eye,end,new Box(.2,0,1.5,.8,1.8,2.1)).isPresent(),"just past it");
        assertFalse(Hitbox.along(ray,eye,end,new Box(-.3,0,3.6,.3,1.8,4.2)).isPresent(),"out of reach");
        var lane=new Hitbox.Lane(.2,4.2,1.15,-1.2,2.8);
        assertTrue(Hitbox.meets(lane,Vec3d.ZERO,0,new Box(-.3,0,3,.3,1.8,3.6)),"ahead (yaw 0 faces +z)");
        assertFalse(Hitbox.meets(lane,Vec3d.ZERO,0,new Box(-.3,0,-3.6,.3,1.8,-3)),"behind");
        assertTrue(Hitbox.meets(lane,Vec3d.ZERO,180,new Box(-.3,0,-3.6,.3,1.8,-3)),"turned round");
        assertFalse(Hitbox.meets(lane,Vec3d.ZERO,0,new Box(2,0,2,2.6,1.8,2.6)),"off to the side");
        assertFalse(Hitbox.meets(lane,Vec3d.ZERO,0,new Box(-.3,4,2,.3,5.8,2.6)),"overhead");
        var ball=new Hitbox.Sphere(2,1,1);
        assertTrue(Hitbox.meets(ball,Vec3d.ZERO,0,new Box(-.3,0,2.6,.3,1.8,3.2)));assertFalse(Hitbox.meets(ball,Vec3d.ZERO,0,new Box(-.3,0,4,.3,1.8,4.6)));
        assertEquals(1,Hitbox.steps(.1,.5).length);assertEquals(4,Hitbox.steps(2,.5).length);assertEquals(8,Hitbox.steps(99,.5).length);
        var t=Hitbox.steps(2,.5);assertEquals(1,t[t.length-1],1e-9,"the end of the tick last");
        for(int i=1;i<t.length;i++)assertEquals(.25,t[i]-t[i-1],1e-9,"evenly");
    }
    /**
     * The client predicts its player by the same combat state the server runs: its presses go out at moments of its
     * own clock and reach the server the same few ticks later each time, and the server starts the same strikes the
     * same ticks after them (so what the client showed at once is what the server does, as late as the lag).
     */
    @Test void thePredictionAgreesWithTheServerHoweverFarApartTheirClocks(){
        var random=new Random(2157);
        for(int lag=0;lag<=8;lag++)for(int run=0;run<40;run++){
            var client=new CombatState();var server=new CombatState();
            long[] presses=new long[60];long t=5;for(int i=0;i<presses.length;i++){t+=1+random.nextInt(9);presses[i]=t;}
            StringBuilder c=new StringBuilder(),s=new StringBuilder();int k=0,j=0;
            for(long now=0;now<t+60;now++){
                client.tick(now);if(k<presses.length&&presses[k]==now){client.requestAttack(now);k++;}
                server.tick(now);if(j<presses.length&&presses[j]+lag==now){server.requestAttack(now);j++;}
                if(client.attack>0&&client.attackStart==now)c.append(client.attack).append('@').append(now).append(' ');
                if(server.attack>0&&server.attackStart==now)s.append(server.attack).append('@').append(now-lag).append(' ');
            }
            assertFalse(c.isEmpty());
            assertEquals(c.toString(),s.toString(),"lag "+lag);
        }
    }
    /**
     * A client and a server {@code lag} ticks apart each way (the client's world time that much behind the server's, as
     * the time it was told came that late): the client predicts with engine.Prediction and the server answers each press
     * as CombatManager does (judged on the clock it was made on; in effect: a punch started or a press kept), sending its
     * state as it changes too. A press is held up a tick more on the way when {@code jitter} says so (they still come in
     * order). {@code held}, if any, staggers the server's player at server tick held[0] until held[1] and the client's
     * prediction at its tick held[2] until held[3] (what one side knew and the other did not yet). Each side's punch starts
     * go into its builder, the server's on the client's clock (moved back by the round trip); the punches the client drew
     * whole (to the end of their length, not cut short) into {@code whole}.
     */
    private static Prediction exchange(long[] presses,int lag,Random jitter,long[] held,StringBuilder client,StringBuilder server,StringBuilder whole){
        return exchange(presses,lag,lag,false,jitter,held,client,server,whole);
    }
    /**
     * As above, the client's clock {@code skew} ticks behind the server's ({@code lag} on a network: the time it was told
     * came that late). With {@code first} the server ticks before the client each tick, its word coming to the client
     * before the client's own tick (a computer's own world, no way between them: its server's clock a tick ahead).
     */
    private static Prediction exchange(long[] presses,int lag,int skew,boolean first,Random jitter,long[] held,StringBuilder client,StringBuilder server,StringBuilder whole){
        var shadow=new CombatState();var prediction=new Prediction(shadow);var host=new CombatState();
        record Press(long at,int seq,long made){}
        record Reply(long at,int seq,boolean ok,Prediction.Told told){}
        var toServer=new java.util.ArrayDeque<Press>();var toClient=new java.util.ArrayDeque<Reply>();
        long last=presses[presses.length-1],arrived=0;int k=0,lastSeq=-1;boolean lastOk=false;
        int shown=0;long shownAt=0,shownTo=0;
        for(long t=0;t<last+80+4*lag;t++){
            long c=t-skew;
            if(first){
                if(held!=null&&t==held[0])host.staggerUntil=held[1];
                if(host.tick(t))toClient.addLast(new Reply(t+lag,lastSeq,lastOk,told(host)));
            }
            // the client: answers come before its tick, then its tick, then its keys
            while(!toClient.isEmpty()&&toClient.peekFirst().at()<=t){var r=toClient.removeFirst();prediction.answer(r.seq(),r.ok(),r.told(),c);}
            if(held!=null&&c==held[2])shadow.staggerUntil=held[3];
            shadow.tick(c);prediction.check(c);
            if(k<presses.length&&presses[k]==t){
                int before=prediction.on();int did=prediction.attack(c);
                int seq=prediction.sent(EngineNet.ATTACK,did,before,c);
                arrived=Math.max(arrived,t+lag+(jitter!=null&&jitter.nextInt(4)==0?1:0));
                toServer.addLast(new Press(arrived,seq,c));k++;
            }
            // what the client drew: a punch begun, and whether the one before it ran its length (to the last tick it was under way)
            if(shadow.attack>0&&(shadow.attack!=shown||shadow.attackStart!=shownAt)){
                if(shown>0&&shownTo-shownAt+1>=CombatState.DURATION[shown])whole.append(shown).append(' ');
                shown=shadow.attack;shownAt=shadow.attackStart;
                client.append(shadow.attack).append('@').append(shadow.attackStart).append(' ');
            }
            if(shadow.attack>0&&shadow.attack==shown&&shadow.attackStart==shownAt)shownTo=c;
            // the server: its tick (its state goes to the client as it changes, the last press answered again), then the
            // presses that came (CombatManager.input)
            if(!first){
                if(held!=null&&t==held[0])host.staggerUntil=held[1];
                if(host.tick(t))toClient.addLast(new Reply(t+lag,lastSeq,lastOk,told(host)));
            }
            while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){
                var q=toServer.removeFirst();boolean kept=host.queued;
                boolean changed=host.requestAttack(t,q.made())||host.queued&&!kept;
                lastSeq=q.seq();lastOk=changed||host.queued;
                toClient.addLast(new Reply(t+lag,lastSeq,lastOk,told(host)));
            }
            if(host.attack>0&&host.attackStart==t)server.append(host.attack).append('@').append(t-lag-skew).append(' ');
        }
        if(shown>0&&shownTo-shownAt+1>=CombatState.DURATION[shown])whole.append(shown).append(' ');
        return prediction;
    }
    /** (2.236.0) Away in the time King Crimson erased, a player's fists are their own screen's: nothing the server says of the clone that stands for them stops or starts one, and once they are back the next press begins afresh. */
    @Test void punchesThrownApartAreNotHeldToTheServers(){
        var shadow=new CombatState();var prediction=new Prediction(shadow);var host=new CombatState();
        // a punch both threw, long over
        assertEquals(Prediction.STARTED,prediction.attack(10));int seq=prediction.sent(EngineNet.ATTACK,Prediction.STARTED,0,10);
        host.requestAttack(12);prediction.answer(seq,true,told(host),14);
        for(long t=15;t<90;t++){shadow.tick(t);host.tick(t);prediction.check(t);}
        prediction.apart(true);assertTrue(prediction.apart());
        // three presses nobody hears of: all drawn, the server's word (nothing under way there) taking none of them back
        int drawn=0,last=0;
        for(long t=90;t<130;t++){
            shadow.tick(t);prediction.check(t);if(t==100)prediction.answer(-1,false,told(host),t);
            if(t%8==2)prediction.attack(t);
            if(shadow.attack>0&&shadow.attack!=last){drawn++;last=shadow.attack;}
        }
        assertTrue(drawn>=3,"drawn "+drawn);assertEquals(0,prediction.undone);assertEquals(0,prediction.adopted);assertEquals(0,prediction.waiting());
        // back: the one under way is let go of, and the first press after it is a fresh first punch, kept as the server throws it
        prediction.apart(false);assertEquals(0,shadow.attack);assertEquals(0,prediction.on());
        prediction.check(131);assertEquals(0,shadow.attack);
        assertEquals(Prediction.STARTED,prediction.attack(132));assertEquals(1,shadow.attack);seq=prediction.sent(EngineNet.ATTACK,Prediction.STARTED,0,132);
        for(long t=133;t<136;t++){shadow.tick(t);prediction.check(t);}
        host.requestAttack(134);prediction.answer(seq,true,told(host),136);assertEquals(1,shadow.attack);assertEquals(132,shadow.attackStart);
        for(long t=137;t<142;t++)prediction.check(t);
        assertEquals(1,shadow.attack);assertEquals(0,prediction.undone);assertEquals(0,prediction.adopted);
    }
    /**
     * (2.236.0) A bare punch broken off by a skill begun over it (King Crimson's R): it stops here at once, and the server's
     * word from before it took that skill (the punch still on there, the next one's press kept) brings back neither the punch
     * nor the next, nor where the server never began the skill and throws the punch out. The next press begins afresh, held
     * to the server's as ever.
     */
    @Test void aPunchBrokenOffByASkillDoesNotComeBack(){
        for(int lag=0;lag<=6;lag+=2)for(boolean kept:new boolean[]{false,true})for(boolean refused:new boolean[]{false,true}){
            var shadow=new CombatState();var prediction=new Prediction(shadow);var host=new CombatState();
            var word=new Prediction.Told[80];var acks=new int[80];java.util.Arrays.fill(acks,-1);
            int seq=-1,second=-1,third=-1;String at="lag "+lag+(kept?" kept":"")+(refused?" refused":"");
            for(long t=10;t<70;t++){
                if(t==10){assertEquals(Prediction.STARTED,prediction.attack(t),at);seq=prediction.sent(EngineNet.ATTACK,Prediction.STARTED,0,t);}
                if(kept&&t==16){assertEquals(Prediction.KEPT,prediction.attack(t),at);second=prediction.sent(EngineNet.ATTACK,Prediction.KEPT,1,t);}
                if(t==17){
                    assertTrue(shadow.attacking(t),at);prediction.breakOff(t);
                    assertEquals(0,shadow.attack,at);assertFalse(shadow.queued,at);assertFalse(shadow.hitDue(t),at);
                }
                if(!refused&&t==50){assertEquals(Prediction.STARTED,prediction.attack(t),at);assertEquals(1,shadow.attack,at);third=prediction.sent(EngineNet.ATTACK,Prediction.STARTED,0,t);}
                // the server, the way there later; its word each tick, the way back later
                long h=t-lag;
                if(h==10){host.requestAttack(t,h);acks[(int)t+lag]=seq;}
                if(kept&&h==16){host.requestAttack(t,h);acks[(int)t+lag]=second;}
                if(!refused&&h==17){assertTrue(host.attacking(t),at);host.attack=host.combo=0;host.queued=host.queuedFresh=false;}
                if(!refused&&h==50){host.requestAttack(t,h);acks[(int)t+lag]=third;}
                word[(int)t+lag]=told(host);
                if(word[(int)t]!=null)prediction.answer(acks[(int)t],true,word[(int)t],t);
                shadow.tick(t);prediction.check(t);host.tick(t);
                if(t>=17&&t<50)assertEquals(0,shadow.attack,at+" at "+t);
            }
            assertEquals(0,prediction.undone,at+": "+prediction.last);assertEquals(0,prediction.adopted,at+": "+prediction.last);
            assertEquals(refused?kept?2:1:2,host.serial,at);
        }
    }
    private static Prediction.Told told(CombatState s){
        return new Prediction.Told(s.attack,s.attackStart,s.queued,s.dashStart,s.dashForward,s.dashSide,s.dashReady,s.evadeStart,s.evadeForward,s.evadeSide,s.evadeReady);
    }
    /** Presses as a player makes them: runs of a held key (a press every 3 ticks) and single presses here and there. */
    private static long[] presses(Random random){
        var list=new java.util.ArrayList<Long>();long t=10;
        while(list.size()<80){
            if(random.nextBoolean()){int n=4+random.nextInt(14);for(int i=0;i<n;i++){list.add(t);t+=3;}t+=10+random.nextInt(30);}
            else{list.add(t);t+=2+random.nextInt(12);}
        }
        long[] a=new long[list.size()];for(int i=0;i<a.length;i++)a[i]=list.get(i);return a;
    }
    @Test void aPressBothSidesAgreeOnIsNeitherUndoneNorTakenUp(){
        for(int lag=0;lag<=8;lag++)for(int run=0;run<30;run++){
            var random=new Random(2157L*97+lag*1009+run);
            var c=new StringBuilder();var s=new StringBuilder();var whole=new StringBuilder();
            // (the server's tick before or after the client's within a tick: either, on a network)
            var prediction=exchange(presses(random),lag,lag,run%2==1,null,null,c,s,whole);
            assertEquals(0,prediction.undone,"lag "+lag+": nothing undone: "+prediction.last);
            assertEquals(0,prediction.adopted,"lag "+lag+": nothing taken up (a held key's presses are in effect on both sides)");
            assertTrue(prediction.acked>0);
            // the punches drawn are the server's, the round trip ahead, held key and all (2.157.0's first cut took up
            // every press of a held key kept already there and not here, pulling the punch back by the round trip)
            assertEquals(s.toString(),c.toString(),"lag "+lag);
        }
    }
    @Test void onAComputersOwnWorldTheServersClockRunningAheadChangesNothing(){
        // no way between them, the server ticking first: its word on a punch comes the tick before this client begins it
        for(int skew=0;skew<=1;skew++)for(int run=0;run<30;run++){
            var random=new Random(4127L*31+skew*977+run);
            var c=new StringBuilder();var s=new StringBuilder();var whole=new StringBuilder();
            var prediction=exchange(presses(random),0,skew,true,null,null,c,s,whole);
            assertEquals(0,prediction.undone+prediction.adopted,"skew "+skew+" run "+run+": "+prediction.last+"\n client "+c+"\n server "+s);
            assertEquals(s.toString().replaceAll("@-?\\d+",""),whole.toString(),"skew "+skew+" run "+run);
        }
    }
    @Test void aPressHeldUpOnTheWayChangesNothingThePresserMeant(){
        for(int lag=1;lag<=8;lag++)for(int run=0;run<40;run++){
            var random=new Random(9031L*13+lag*7+run);
            var c=new StringBuilder();var s=new StringBuilder();var whole=new StringBuilder();
            var prediction=exchange(presses(random),lag,lag,run%2==1,new Random(run*31L+lag),null,c,s,whole);
            // judged on the clock it was made on, a press does on the server what it did here: the same punches, the
            // same distance apart as here (the round trip, a tick longer for a chain whose first press was held up)
            assertEquals(0,prediction.undone+prediction.adopted,"lag "+lag+" run "+run+": "+prediction.last+"\n client "+c+"\n server "+s);
            assertEquals(s.toString().replaceAll("@-?\\d+",""),whole.toString(),"lag "+lag+" run "+run);
        }
    }
    @Test void aPunchTheServerWouldNotStartStopsAndOneItStartedIsTakenUp(){
        for(int lag=1;lag<=4;lag++){
            // held there (a blow this client had not heard of yet): the punch begun here stops once its press is long
            // answered, and the next press starts what the server starts
            var c=new StringBuilder();var s=new StringBuilder();var whole=new StringBuilder();
            var prediction=exchange(new long[]{40,90},lag,null,new long[]{40,40+lag+8,-1,-1},c,s,whole);
            assertEquals("1@"+(90-lag)+" ",s.toString(),"lag "+lag+": the server threw only the later punch");
            assertTrue(c.toString().endsWith("1@"+(90-lag)+" "),"lag "+lag+": and so did this client, at once: "+c);
            // (with a round trip and the grace as long as the punch, it has run its length here before the answer)
            if(2*lag+Prediction.GRACE<CombatState.DURATION[1]){
                assertTrue(prediction.undone>=1,"lag "+lag+": the punch the server would not start is undone ("+c+" / "+s+")");
                assertEquals("1 ",whole.toString(),"lag "+lag+": the punch undone did not run its length");
            }
            // held here and not there (a stagger the server ended first): the punch the server began is drawn from where
            // it began, on this client's clock
            c=new StringBuilder();s=new StringBuilder();whole=new StringBuilder();
            prediction=exchange(new long[]{40},lag,null,new long[]{-1,-1,38-lag,44-lag},c,s,whole);
            assertEquals(1,prediction.adopted,"lag "+lag+": the punch the server began is taken up ("+c+" / "+s+")");
            assertEquals("1@"+(40-lag)+" ",s.toString());
            assertEquals("1@"+(40-lag)+" ",c.toString(),"lag "+lag+": drawn where the server's start falls on this client's clock");
        }
    }

    @Test void oneTurnedBackRecoilsAndComesBackToItself(){
        MotionPose full=MotionClips.parried(4,10),stand=MotionClips.ready(4);
        assertTrue(full.joint[MotionPose.RIGHT_ARM][0]<stand.joint[MotionPose.RIGHT_ARM][0]-100&&full.joint[MotionPose.LEFT_ARM][0]<stand.joint[MotionPose.LEFT_ARM][0]-100,"the arms flung up");
        assertTrue(full.joint[MotionPose.BODY][0]<stand.joint[MotionPose.BODY][0]-15&&full.lean>stand.lean+.4f,"thrown back");
        float worst=0;MotionPose last=null;
        for(float t=0;t<=Defense.PARRY_TICKS;t+=1/3f){
            var p=MotionClips.parried(t,Defense.PARRY_TICKS-t);
            if(last!=null)for(int i=0;i<p.joint.length;i++)for(int a=0;a<3;a++)worst=Math.max(worst,Math.abs(p.joint[i][a]-last.joint[i][a]));
            last=p;
        }
        assertTrue(worst<70,"no joint jumps more than 70 degrees in a frame at 60 fps: "+worst);
        // out of the stand and back to it exactly
        for(float at:new float[]{0,14}){
            MotionPose ends=MotionClips.parried(at,at==0?Defense.PARRY_TICKS:0),rest=MotionClips.ready(at);
            for(int i=0;i<rest.joint.length;i++)for(int a=0;a<3;a++)assertEquals(rest.joint[i][a],ends.joint[i][a],1e-4,"at "+at);
            for(int i=0;i<2;i++)assertEquals(rest.elbow[i],ends.elbow[i],1e-4);
            assertEquals(rest.lean,ends.lean,1e-4);
        }
    }
}
