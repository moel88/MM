package dev.sangwoo.celestialfall.isosang;

import static dev.sangwoo.celestialfall.isosang.IsosangRules.*;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * Lee So-sang's sword as a combo machine (2.158.0: on the combat engine, engine.Swings): the four hits (1 to 4), and
 * after E the empowered combo (its first the three swords, THROWS; its fourth the giant sword, THRUST; between them the
 * second and third, empowered). Pure: the server runs it (IsosangAttack keeps its hits in it) and so does her client,
 * predicting her own (client/isosang/IsosangClient). The numbers and the order of things are the server's code's before
 * it (2.157.0), a press counted at the time it is given ({@code t}).
 * <p>
 * The next hit may begin STEP ticks after one began (the next combo once the fourth's motion is over and its rest; after
 * E, as soon as the hit on lets go of her); a press up to BUFFER ticks before is kept for then. Begun no later than
 * GRACE ticks after it may, the combo holds; later it breaks and the attack rests REST ticks from then (no rest after E:
 * the empowered combo breaking spends E, {@link #spentAt}). While R holds her ({@link #free}) no hit begins (a press kept
 * for when it lets go).
 */
public class IsosangSwings extends Swings.Combo {
    /**
     * E: the next combo is empowered ({@code charged}: from E until the empowered fourth begins or the empowered combo is
     * over), the next hit begins it again from the first ({@code restart}: E was used, none of its hits has begun yet),
     * the hit on is one of the empowered combo's ({@code empowered}).
     */
    public boolean charged,restart,empowered;
    /** The tick R's hold lets go of her (its sword not let go yet): no hit begins before it (a press up to BUFFER before is kept for then). MIN if none. The caller's, before each turn. */
    public long free=Long.MIN_VALUE;
    /** The tick (less a rest) the empowered combo broke, spending E (the server's to take and set E's cooldown by; -1 for none). */
    public long spentAt=-1;

    /**
     * The machine as her own client runs it, predicting her hits (client/isosang/IsosangClient): E spent the moment the
     * empowered combo breaks, as the server spends it then (IsosangAttack.rested, which tells of it: SPENT), so the
     * combo after it is predicted plain.
     */
    public static IsosangSwings predicting(){
        return new IsosangSwings(){
            @Override public long settle(long t){long rest=super.settle(t);if(spentAt>=0){spentAt=-1;spend();}return rest;}
        };
    }
    /** E: the attack's rest is gone and the next combo is empowered, begun again from its first hit. */
    public void empower(){charged=restart=true;queued=false;ready=0;}
    /** E is spent (its cooldown runs): no combo empowered. */
    public void spend(){charged=restart=false;}

    /** When the hit after {@code combo} (begun at {@code start}) may begin, R's hold aside. */
    long mayHit(int combo,long start){
        if(!valid(combo))return Long.MIN_VALUE;
        if(position(combo)<4)return nextAt(combo,start);
        return start+(restart?HOLD[combo]:LENGTH[combo]);
    }
    /** When the next hit may begin: at once with none in flight; the next of the combo its STEP after the hit before; the next combo once the fourth's motion is over (and its rest); after E as soon as the hit on lets go of her; never while R holds her. */
    public long may(){return Math.max(free,mayHit(combo,start));}
    @Override public long settle(long t){
        long rest=broken(combo,start,t);
        if(rest>=0){
            boolean spent=empowered;
            combo=0;queued=false;
            // (2.80.0) after E the combo it cut off breaks with no rest; the empowered combo breaking spends E
            if(!restart&&!noCooldown)ready=Math.max(ready,rest);
            if(spent){empowered=false;spentAt=rest-REST;}
        }
        if(position(combo)==4&&t>=ready&&t>=start+LENGTH[combo]){combo=0;empowered=false;}
        return rest;
    }
    @Override public int press(long t){
        if(t<ready&&!noCooldown)return Swings.NOTHING;
        // (2.81.0) while R holds her: a press a little before it lets go is kept for then
        if(t<free){if(free-t<=BUFFER)queued=true;return queued?Swings.KEPT:Swings.NOTHING;}
        long may=may();
        if(t<may){
            // (the fourth hit's motion runs on after its blow; the next combo waits for its rest, set as it began; after
            // E the empowered first may begin once it lets go of her, and a press a little early is kept for it)
            if(position(combo)<4||restart){if(may-t<=BUFFER)queued=true;return queued?Swings.KEPT:Swings.NOTHING;}
            return Swings.NOTHING;
        }
        begin(t);
        return Swings.STARTED;
    }
    /** The next hit begins at {@code t} (2.80.0: after E the empowered combo begun again from its first; its first and fourth the empowered kinds); the fourth rests once it is over. */
    @Override public void begin(long t){
        combo=restart?kind(1,charged):IsosangRules.next(combo,charged&&empowered);empowered=charged;restart=false;
        start=t;queued=false;
        if(position(combo)==4)ready=noCooldown?t:rested(combo,t);
        // the empowered fourth ends the empowered combo (E's cooldown is the server's to set)
        if(combo==THRUST)charged=false;
    }
    @Override public long due(){return queued?may():Long.MAX_VALUE;}
    @Override public boolean open(long now){
        int at=position(combo);
        return valid(combo)&&(flying(now)||queued||at>=1&&at<4&&broken(combo,start,now-Swings.SLACK)<0)||restart||free>now-Swings.SLACK;
    }
    /** Whether a hit is in its motion at {@code now}. */
    public boolean flying(long now){return valid(combo)&&now-start<LENGTH[combo];}
    /**
     * A hit in flight stops short at {@code now} (or the combo is cut off between hits): the attack rests from now. False
     * if nothing was on. (What becomes of E then is the server's: IsosangAttack.stop, read before this.)
     */
    public boolean stop(long now){
        boolean moving=flying(now),open=position(combo)>=1&&position(combo)<4&&broken(combo,start,now)<0;
        if(!moving&&!open&&!queued)return false;
        queued=false;combo=0;empowered=false;
        if(!noCooldown)ready=Math.max(ready,now+REST);
        return true;
    }

    @Override public int next(int swing){return restart?kind(1,charged):IsosangRules.next(swing,charged&&empowered);}
    @Override public long mayAfter(int swing,long start){return Math.max(free,mayHit(swing,start));}
    @Override public int length(int swing){return valid(swing)?LENGTH[swing]:0;}
    /** As the server has it: the empowered kinds say what E is at (a plain first or fourth: none). */
    @Override public void take(int swing,long start,boolean queued,long ready){
        boolean was=empowered;
        super.take(swing,start,queued,ready);
        if(swing==THROWS){charged=true;empowered=true;restart=false;}
        else if(swing==THRUST){charged=false;empowered=true;restart=false;}
        else if(swing==1||swing==4){charged=false;empowered=false;restart=false;}
        else if(swing>=2&&swing<=3)restart=false;
        else if(swing==0){if(was)charged=false;empowered=false;}
    }
}
