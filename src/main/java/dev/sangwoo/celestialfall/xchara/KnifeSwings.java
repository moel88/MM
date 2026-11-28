package dev.sangwoo.celestialfall.xchara;

import static dev.sangwoo.celestialfall.xchara.XCharaCombo.*;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * X Chara's knife as a combo machine (2.158.0: on the combat engine, engine.Swings): the four hits (the hack on as one
 * begins, 1 to 4; off, the plain four, 5 to 8) and the knife's skills in the same line (9 on: their keys are the server's
 * to take, a hit's press during one goes nowhere). Pure: the server runs it (XCharaAttack keeps its hits in it) and so
 * does its user's client, predicting its own (client/xchara/KnifeClient). The numbers and the order of things are the
 * server's code's before it (2.157.0), a press counted at the time it is given ({@code t}).
 * <p>
 * The next hit may begin STEP ticks after one began (the next combo once the fourth's motion is over and its rest, a
 * skill's once it is over); a press up to BUFFER ticks before is kept for then, none through the fourth or a skill.
 * Begun no later than GRACE ticks after it may, the combo holds; later it breaks and the attack rests REST ticks from
 * then. Whether the hack is on as a hit begins ({@link #plain}) picks which four it is of.
 */
public class KnifeSwings extends Swings.Combo {
    /** Whether the hack is off as a hit begins (the plain four, 2.117.0). The caller's, before each turn. */
    public boolean plain;

    /** When the next hit may begin: at once with none in flight; the next of the combo its STEP after the hit before; the next combo once the fourth's motion is over (and its rest, {@link #ready}); a skill's once it is over. */
    public long may(){return may(combo,start);}
    static long may(int combo,long start){
        if(!valid(combo))return Long.MIN_VALUE;
        return last(combo)||skill(combo)?start+LENGTH[combo]:nextAt(combo,start);
    }
    /** At {@code t}: a late combo breaks and the attack rests (the tick it is ready again; -1 if it did not break); the fourth's motion and rest over, or a skill's motion, its combo is over. */
    @Override public long settle(long t){
        long rest=broken(combo,start,t);
        if(rest>=0){combo=0;queued=false;if(!noCooldown)ready=Math.max(ready,rest);}
        if(last(combo)&&t>=ready&&t>=start+LENGTH[combo])combo=0;
        // (a skill over: no combo is open after it)
        if(skill(combo)&&t>=start+LENGTH[combo])combo=0;
        return rest;
    }
    @Override public int press(long t){
        if(t<ready&&!noCooldown)return Swings.NOTHING;
        long may=may();
        if(t<may){
            // (the fourth hit's motion runs on after its blows; the next combo waits for its rest, set as it began)
            if(!last(combo)&&!skill(combo)){if(may-t<=BUFFER)queued=true;return queued?Swings.KEPT:Swings.NOTHING;}
            return Swings.NOTHING;
        }
        begin(t);
        return Swings.STARTED;
    }
    /** The next hit begins at {@code t}: the next of the combo, of the four the hack is on or off for now; the fourth rests once it is over. */
    @Override public void begin(long t){
        combo=XCharaCombo.next(combo,plain);start=t;queued=false;
        if(last(combo))ready=noCooldown?t:rested(combo,t);
    }
    @Override public long due(){return queued?may():Long.MAX_VALUE;}
    @Override public boolean open(long now){
        return valid(combo)&&(flying(now)||queued||!last(combo)&&!skill(combo)&&broken(combo,start,now-Swings.SLACK)<0);
    }
    /** Whether a hit (or a skill) is in its motion at {@code now}. */
    public boolean flying(long now){return valid(combo)&&now-start<LENGTH[combo];}
    /**
     * A hit in flight stops short at {@code now} (or the combo is cut off between hits): the attack rests from now. False
     * if nothing was on. (A skill's stop is its own: XCharaAttack.)
     */
    public boolean stop(long now){
        boolean moving=flying(now),open=valid(combo)&&!last(combo)&&!skill(combo)&&broken(combo,start,now)<0;
        if(!moving&&!open&&!queued)return false;
        queued=false;combo=0;
        if(!noCooldown)ready=Math.max(ready,now+REST);
        return true;
    }

    @Override public int next(int swing){return XCharaCombo.next(swing,plain);}
    @Override public long mayAfter(int swing,long start){return may(swing,start);}
    @Override public int length(int swing){return valid(swing)?LENGTH[swing]:0;}
}
