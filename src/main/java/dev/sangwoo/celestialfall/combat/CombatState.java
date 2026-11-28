package dev.sangwoo.celestialfall.combat;

/**
 * Server-clock combat transitions; deliberately independent of rendering and networking. Since 2.157.0 the combat
 * engine's: bare hands' strikes are its chain (Moves.BARE, the same numbers), what may be done when is its table
 * (Actions), and it keeps the perfect guard's and the evasive's ticks (Defense). The client runs one of these too, its
 * prediction of its own player (EngineClient).
 */
public final class CombatState {
    /** Bare hands' strikes' startups, lengths and harm, by strike from 1 (the engine's chain, Moves.BARE). */
    public static final int[] WINDUP=dev.sangwoo.celestialfall.engine.Moves.BARE.windups(), DURATION=dev.sangwoo.celestialfall.engine.Moves.BARE.durations();
    public static final float[] DAMAGE=dev.sangwoo.celestialfall.engine.Moves.BARE.damages();
    public static final int DASH_TICKS=7, DASH_COOLDOWN=24, BREAK_TICKS=20;
    public int combo, attack, serial;
    public long attackStart=-1000, comboUntil, dashStart=-1000, dashReady, brokenUntil, combatUntil;
    public long guardHeartbeat=-1000, lastGuardHit=-1000, lastRequest=-1000;
    /**
     * When the guard last broke (2.60.0: its stagger is timed from it, the heavy punch's break being longer than one
     * worn down), and the incapacitation of 2.60.0 (Star Platinum's Star Finger): until when, and since when; with a
     * slow on the legs, how much slower (0 to 1) and until when.
     */
    public long brokenAt=-1000, disabledUntil, disabledAt=-1000, slowUntil;
    public double slow;
    /** Until when a basic attack's blow staggers it (2.68.0, {@link Stagger}): an incapacitation without the dazed look. */
    public long staggerUntil;
    /**
     * (2.134.0) Until when it is glitched and can raise no guard (X Chara's great X slash: "맞은 사람은 글리치에 걸리고 가드
     * 못 하게", "8초 · 가드만 못 함"): it walks, attacks, dashes and casts as ever; only its guard is shut.
     */
    public long sealedUntil;
    public boolean guarding, queued, hitDone;
    public float pressure, dashForward=1, dashSide,dashYaw;
    /**
     * (2.157.0) When the guard last went up, and when its last perfect window opened (Defense: a blow within its first
     * ticks is taken perfectly; a window opens at most once a second).
     */
    public long guardUpAt=-1000, perfectAt=-1000;
    /** (2.157.0) The evasive (Defense): when it started, when it is ready again, which way it goes and the way they faced. */
    public long evadeStart=-1000, evadeReady;
    public float evadeForward=-1, evadeSide, evadeYaw;
    /** (2.157.0) The dash or evasive moving them is their own client's (it runs it as it predicts it; the server pushes none). */
    public boolean driven;
    /** (2.157.0) The last of the client's inputs the server has gone through (its number), for the client's prediction to check itself against. */
    public int ackSeq=-1;
    /** (2.157.0) Whether that input went through (an attack started or kept, a dash or evasive begun, the guard as asked). */
    public boolean ackOk;
    /** (2.157.0) Ticks the targets of the attack under way are wound back for (lag compensation, Rewind.offset). */
    public int seen;
    /**
     * (2.157.0) The attack under way's start on the clock its presses are made on (its client's world time; this state's
     * own for presses made here): presses are judged against it ({@link #requestAttack(long,long)}).
     */
    public long startPressed=-1000;
    /**
     * (2.157.0) With {@link #queued}: the press kept starts a combo's attack afresh as the one under way ends (its presser
     * saw that one over already when pressing, at {@link #queuedPressed} on its clock), not the next in the chain.
     */
    public boolean queuedFresh;public long queuedPressed;
    /** (2.157.0) The attack that last ran its length here and stopped (0 while one is under way): a press its presser made before its end there is judged against it. */
    public int ended;
    public boolean broken(long now) { return now<brokenUntil; }
    /** (2.134.0) Glitched: no guard can be raised (the rest as ever). */
    public boolean sealed(long now) { return now<sealedUntil; }
    /** Incapacitated (2.60.0, "무력화"): no skill, attack, dash or guard; walking only. */
    public boolean disabled(long now) { return now<disabledUntil; }
    /** Staggered by a basic attack's blow (2.68.0): walking only, slowly, for a moment. */
    public boolean staggered(long now) { return now<staggerUntil; }
    /**
     * Whether its holder can do nothing but walk: incapacitated, or its guard broken (2.60.0: "그냥 가드 브레이커 개념이
     * 2초 무력화로 알고 있으면 됨", a broken guard is an incapacitation for as long as it is broken), or staggered by a
     * basic attack's blow (2.68.0).
     */
    public boolean locked(long now) { return broken(now)||disabled(now)||staggered(now); }
    /** Whether a slow is on its legs now ({@link #slow} of their speed taken away). */
    public boolean slowed(long now) { return now<slowUntil&&slow>0; }
    /**
     * (2.113.0) Slows on its legs from what only slows ({@code CombatManager.slow}: Lee So-sang's sword formation, its zone
     * held a moment past each tick and its first blow's 3 s): each how much and until when, kept apart from {@link #slow}
     * and from one another, so a stronger one running out gives way to a weaker one still on (the strongest on slows them).
     */
    public final double[] extraSlow=new double[4];public final long[] extraUntil=new long[4];
    /** Puts {@code slow} on its legs until {@code ticks} from now: one as strong already on is drawn out, else it takes a free place (or the one that runs out first). */
    public void extraSlow(long now,int ticks,double slow) {
        for(int i=0;i<extraSlow.length;i++)if(extraUntil[i]>now&&Math.abs(extraSlow[i]-slow)<1e-9){extraUntil[i]=Math.max(extraUntil[i],now+ticks);return;}
        int pick=0;
        for(int i=0;i<extraSlow.length;i++){if(extraUntil[i]<=now){pick=i;break;}if(extraUntil[i]<extraUntil[pick])pick=i;}
        extraSlow[pick]=slow;extraUntil[pick]=now+ticks;
    }
    /** The strongest of those slows still on at {@code now} (0 for none). */
    public double extraSlow(long now) { double m=0;for(int i=0;i<extraSlow.length;i++)if(extraUntil[i]>now)m=Math.max(m,extraSlow[i]);return m; }
    public boolean dashing(long now) { return now>=dashStart && now<dashStart+DASH_TICKS; }
    /** (2.157.0) Under way with the evasive's dash. */
    public boolean evading(long now) { return now>=evadeStart && now<evadeStart+dev.sangwoo.celestialfall.engine.Defense.EVADE_TICKS; }
    /** (2.157.0) Untouchable from the evasive: no blow, hold or stagger reaches them. */
    public boolean untouchable(long now) { return now>=evadeStart && now<evadeStart+dev.sangwoo.celestialfall.engine.Defense.EVADE_SAFE; }
    /** (2.157.0) Whether a blow reaching the guard at {@code now} is taken perfectly (Defense.perfect; not a broken guard). */
    public boolean perfect(long now) { return !broken(now)&&dev.sangwoo.celestialfall.engine.Defense.perfect(guarding,guardUpAt,perfectAt,now); }
    public boolean attacking(long now) { return attack>0 && now<attackStart+DURATION[attack]; }
    public boolean requestAttack(long now) {return requestAttack(now,now);}
    /**
     * (2.157.0) A press made at {@code pressed} on the presser's own clock (its client's world time; {@code now} if it has
     * none) reaching the state at {@code now}. It is judged as its presser saw it, against the attack under way on that
     * clock ({@link #startPressed}): spaced from the last press by that clock, kept for the next attack if it came near
     * the end there, starting the next attack if that one was over there (or in a combo whose window is open there). So
     * a press held up a tick on the way, or the round trip a tick longer than for the press before, changes nothing: the
     * server does with it what its client did. What may be done now otherwise is the engine's table at {@code now}
     * (what holds them, a guard or dash under way: the server's word). Where the attack under way here is still on but
     * over on the presser's clock, the press starts its attack as this one ends ({@link #queuedFresh}); where it is over
     * here but was near its end there, the next attack starts now.
     */
    public boolean requestAttack(long now,long pressed) {
        var chain=dev.sangwoo.celestialfall.engine.Moves.BARE;
        if(pressed-lastRequest<chain.every)return false;
        lastRequest=pressed;
        boolean here=dev.sangwoo.celestialfall.engine.Actions.phase(this,now)==dev.sangwoo.celestialfall.engine.Actions.Phase.ATTACKING;
        int on=attack>0?attack:ended;
        boolean there=on>0&&pressed<startPressed+DURATION[on];
        if(there) {
            // under way as its presser saw it: a press near its end is kept for the next (begun now if over here)
            if(!chain.keeps(on,startPressed,pressed))return false;
            if(here){queued=true;return false;}
            if(!dev.sangwoo.celestialfall.engine.Actions.may(this,now,dev.sangwoo.celestialfall.engine.Actions.Act.ATTACK))return false;
            startAttack(now,startPressed+DURATION[on]);return true;
        }
        // over as its presser saw it and still under way here: its attack begins as this one ends
        if(here){queued=queuedFresh=true;queuedPressed=pressed;return false;}
        if(!dev.sangwoo.celestialfall.engine.Actions.may(this,now,dev.sangwoo.celestialfall.engine.Actions.Act.ATTACK))return false;
        startAttack(now,pressed);return true;
    }
    /** The next attack starts at {@code now}, at {@code pressed} on its presser's clock (its combo's window judged on that clock). */
    private void startAttack(long now,long pressed) {
        var chain=dev.sangwoo.celestialfall.engine.Moves.BARE;
        combo=chain.next(combo,pressed,comboUntil-(attackStart-startPressed));
        attack=combo;attackStart=now;startPressed=pressed;hitDone=false;queued=queuedFresh=false;ended=0;serial++;
        comboUntil=chain.until(attack,now);combatUntil=now+100;
    }
    public boolean hitDue(long now) {
        if(attack==0||hitDone||now<attackStart+WINDUP[attack])return false;
        hitDone=true;return true;
    }
    public boolean tick(long now) {
        boolean changed=false;
        if(guarding && now-guardHeartbeat>16) { guarding=false;changed=true; }
        if(attack>0 && now>=attackStart+DURATION[attack]) {
            if(queued&&(attack<4||queuedFresh)&&!locked(now)&&!guarding)startAttack(now,queuedFresh?queuedPressed:startPressed+DURATION[attack]);
            else {ended=attack;attack=0;queued=queuedFresh=false;}
            changed=true;
        }
        // (the combo's window as its presser has it, which runs as far behind as its attacks started: a press made in
        // it and held up on the way still finds it open)
        if(now>comboUntil+Math.max(0,attackStart-startPressed) && attack==0)combo=0;
        if(!broken(now)&&now-lastGuardHit>=30&&pressure>0)pressure=Math.max(0,pressure-(guarding?.22f:.85f));
        return changed;
    }
    public boolean guard(boolean hold,long now) {return guard(hold,now,true);}
    /**
     * The guard key held ({@code hold}) or let go at {@code now}. (2.157.0) As the guard goes up a perfect window opens if
     * none opened within the last second and {@code mayPerfect} (a boss chooses when it means to: BossBrain).
     */
    public boolean guard(boolean hold,long now,boolean mayPerfect) {
        guardHeartbeat=now;
        boolean next=hold&&dev.sangwoo.celestialfall.engine.Actions.may(this,now,dev.sangwoo.celestialfall.engine.Actions.Act.GUARD);
        boolean changed=next!=guarding;
        if(next&&!guarding){guardUpAt=now;if(mayPerfect&&dev.sangwoo.celestialfall.engine.Defense.opens(perfectAt,now))perfectAt=now;}
        guarding=next;
        if(next) {combatUntil=now+100;queued=false;}
        return changed;
    }
    /**
     * (2.157.0) A blow taken perfectly at {@code now}: it put no pressure on the guard and takes some off
     * (Defense.PERFECT_EASE); the window stays as it was (one blow does not close it for the next of a flurry).
     */
    public void perfectHit(long now) {
        lastGuardHit=now;combatUntil=now+100;
        pressure=Math.max(0,pressure-dev.sangwoo.celestialfall.engine.Defense.PERFECT_EASE);
    }
    public boolean guardHit(float damage,long now) { return guardHit(damage,now,false); }
    public boolean guardHit(float damage,long now,boolean unarmed) {
        lastGuardHit=now;combatUntil=now+100;
        pressure=Math.min(100,pressure+(unarmed?25:Math.min(45,18+Math.max(0,damage)*5)));
        if(pressure<100)return false;
        guarding=false;brokenUntil=now+BREAK_TICKS;brokenAt=now;attack=combo=0;queued=false;serial++;
        return true;
    }
    /**
     * (2.134.0) Glitched for {@code ticks}: no guard can be raised as long (a guard up is let down now); a longer one
     * already on stays. Returns whether anything changed.
     */
    public boolean seal(long now,int ticks) {
        long until=now+Math.max(0,ticks);boolean changed=until>sealedUntil||guarding;
        sealedUntil=Math.max(sealedUntil,until);
        if(guarding){guarding=false;queued=false;}
        combatUntil=Math.max(combatUntil,now+100);
        if(changed)serial++;
        return changed;
    }
    /** The guard broken outright by a blow no guard can take (2.59.0: Star Platinum's heavy punch), broken for {@code ticks}. */
    public void breakGuard(long now,int ticks) {
        lastGuardHit=now;combatUntil=now+100;pressure=100;
        guarding=false;brokenUntil=now+ticks;brokenAt=now;attack=combo=0;queued=false;serial++;
    }
    /**
     * Incapacitated for {@code ticks} (2.60.0: struck by Star Platinum's Star Finger), its legs {@code slow} slower for
     * {@code slowTicks}: whatever it was doing is cut off (a dash ends there). A longer incapacitation or slow already
     * on stays.
     */
    public void incapacitate(long now,int ticks,int slowTicks,double slow) {
        if(!disabled(now))disabledAt=now;
        disabledUntil=Math.max(disabledUntil,now+ticks);
        if(slowTicks>0&&slow>0){if(!slowed(now)||slow>=this.slow)this.slow=slow;slowUntil=Math.max(slowUntil,now+slowTicks);}
        combatUntil=Math.max(combatUntil,now+100);cancel(now);serial++;
    }
    /**
     * Staggered by a basic attack's blow until {@code until} (2.68.0, {@link Stagger}): incapacitated that long, its legs
     * {@code slow} slower as long, what it was doing cut off. A longer stagger, incapacitation or slow already on stays.
     */
    public void stagger(long now,long until,double slow) {
        staggerUntil=Math.max(staggerUntil,until);
        if(slow>0&&until>now){if(!slowed(now)||slow>=this.slow)this.slow=slow;slowUntil=Math.max(slowUntil,until);}
        combatUntil=Math.max(combatUntil,now+100);cancel(now);serial++;
    }
    /**
     * The incapacitation that was to last until {@code until} ends at {@code to} instead (not before now), and so does a
     * slow that was to (2.61.0: Star Platinum's inhale let go of them early; 2.62.0: they stay incapacitated and slow a
     * little after it lets go, "흡입 끝나도 0.5초 정도는 더 무력화"). One that lasts longer (another incapacitated or
     * slowed them for longer since) stays, and none is drawn out. Returns whether either changed.
     */
    public boolean cut(long now,long until,long to) {
        to=Math.max(to,now);boolean changed=false;
        if(disabledUntil==until&&disabled(now)&&to<until){disabledUntil=to;changed=true;}
        if(slowUntil==until&&slowed(now)&&to<until){slowUntil=to;changed=true;}
        if(changed)serial++;
        return changed;
    }
    public boolean dash(long now,float forward,float side) {
        if(!dev.sangwoo.celestialfall.engine.Actions.may(this,now,dev.sangwoo.celestialfall.engine.Actions.Act.DASH))return false;
        float length=(float)Math.hypot(forward,side);
        dashForward=length<.1f?1:forward/length;dashSide=length<.1f?0:side/length;
        dashStart=now;dashReady=now+DASH_TICKS+DASH_COOLDOWN;combatUntil=now+100;combo=0;serial++;return true;
    }
    /**
     * (2.157.0) The evasive (Defense): out of what holds them (a stagger, an incapacitation and its slow, a broken guard)
     * and a dash {@code forward}, {@code side} (back if neither), untouchable a moment. False if it is not ready or
     * nothing holds them. (A barrage's hold, a cutscene's and a grab's are the combat manager's to check.)
     */
    public boolean evade(long now,float forward,float side) {return evade(now,forward,side,false);}
    /** As {@link #evade(long,float,float)}; {@code heldBesides}: something the server knows of holds them too (a barrage's hold). */
    public boolean evade(long now,float forward,float side,boolean heldBesides) {
        boolean held=dev.sangwoo.celestialfall.engine.Actions.held(dev.sangwoo.celestialfall.engine.Actions.phase(this,now))||heldBesides&&!evading(now);
        if(!held||now<evadeReady||evading(now))return false;
        float length=(float)Math.hypot(forward,side);
        evadeForward=length<.1f?-1:forward/length;evadeSide=length<.1f?0:side/length;
        staggerUntil=Math.min(staggerUntil,now);disabledUntil=Math.min(disabledUntil,now);slowUntil=Math.min(slowUntil,now);
        if(broken(now))brokenUntil=now;
        attack=combo=0;queued=guarding=false;dashStart=-1000;
        evadeStart=now;evadeReady=now+dev.sangwoo.celestialfall.engine.Defense.EVADE_TICKS+dev.sangwoo.celestialfall.engine.Defense.EVADE_COOLDOWN;
        combatUntil=Math.max(combatUntil,now+100);serial++;
        return true;
    }
    /**
     * The dash ends short (a wall, water, a blow): its cooldown runs from now. Every cooldown runs once its move is over,
     * not from when it began (user request, 2.44.0); a whole dash's runs from its end.
     */
    public void stopDash(long now) { if(dashing(now))dashReady=Math.min(dashReady,now+DASH_COOLDOWN);dashStart=-1000; }
    /** A player's moves are cut off (a blow, a skill of their own): a dash ends there, its cooldown running from now. */
    public void cancel(long now) { stopDash(now);cancel(); }
    public void cancel() { attack=combo=0;queued=guarding=false;dashStart=-1000; }
    public static double dashSpeed(int age) {
        return age<0||age>=DASH_TICKS?0:new double[]{.78,1.04,1.06,.94,.76,.52,.28}[age];
    }
}
