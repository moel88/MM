package dev.sangwoo.celestialfall.stand;

import static dev.sangwoo.celestialfall.stand.KagenoRules.*;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * Kageno's sword (M1) as a combo machine (2.158.0: on the combat engine, engine.Swings): its four hits (1 the drawing
 * upward cut, 2 the cut back, 3 the spinning downward chop, 4 the thrust). Pure: the server runs it (KagenoManager keeps
 * its hits in it) and so does its user's client, predicting its own (client/kageno/KagenoSwingClient). The numbers and
 * the order of things are the server's code's before it (2.157.0), a press counted at the time it is given ({@code t}).
 * <p>
 * No press is kept (as ever: one before the next hit may begin goes nowhere). A hit holds its user's input
 * {@link KagenoRules#M1_STEP} ticks (its cast's input end), and the next may begin then; begun within
 * {@link KagenoRules#M1_WINDOW} ticks of the one before, the combo holds, later it breaks and the attack rests
 * {@link KagenoRules#M1_REST} from then (m1Broken). After the fourth it rests as long once its cast is over
 * ({@link KagenoRules#DURATION}); a fourth stopped short rests from where it stopped. A hit stopped short before it is
 * over leaves the combo where it was (the next press goes on with it, as before).
 */
public class KagenoSwings extends Swings.Combo {
    /** The hit on was stopped short (its cast taken away: it holds its user's input no longer). */
    public boolean cut;

    /** When the hit after {@code combo} (begun at {@code start}) may begin: its hold over; after the fourth, its rest over too. */
    public static long mayHit(int combo,long start){return combo>=4?readyAfter(M1,combo,start):start+M1_STEP;}
    @Override public long settle(long t){
        long rest=m1Broken(combo,start,t);
        if(rest>=0){combo=0;if(!noCooldown)ready=Math.max(ready,rest);}
        return rest;
    }
    @Override public int press(long t){
        // the hit on holds its user's input a while (the step between hits), the cooldowns off or not
        if(combo>=1&&!cut&&t<start+M1_STEP)return Swings.NOTHING;
        if(t<ready&&!noCooldown)return Swings.NOTHING;
        begin(t);
        return Swings.STARTED;
    }
    /** The next hit begins at {@code t}: the first after the fourth or after too long a wait, else the next; the attack ready again once it may. */
    @Override public void begin(long t){
        combo=t-start>M1_WINDOW||combo>=4?1:combo+1;start=t;cut=false;queued=false;
        // (a player the cooldowns are off for: no rest after the fourth, only its hold)
        ready=noCooldown?t+M1_STEP:mayHit(combo,t);
    }
    @Override public long due(){return Long.MAX_VALUE;}
    @Override public boolean open(long now){return flying(now)||combo>=1&&combo<4&&m1Broken(combo,start,now-Swings.SLACK)<0;}
    /** Whether a hit is in its cast at {@code now} (and not stopped short). */
    public boolean flying(long now){return combo>=1&&!cut&&now-start<DURATION[M1];}
    /** The hit on stops short at {@code now} (its cast taken away): a fourth rests from now (no longer than it would have). False if none was on. */
    public boolean stop(long now){
        if(!flying(now))return false;
        cut=true;
        if(combo>=4&&now+M1_REST<ready)ready=now+M1_REST;
        return true;
    }

    @Override public int next(int swing){return swing>=1&&swing<4?swing+1:1;}
    @Override public long mayAfter(int swing,long start){return mayHit(swing,start);}
    @Override public int length(int swing){return swing>=1&&swing<=4?DURATION[M1]:0;}
    /** As the server has it (no press is kept); a hit other than the one on is not stopped short. */
    @Override public void take(int swing,long start,boolean queued,long ready){
        boolean same=swing==combo&&start==this.start;
        super.take(swing,start,false,ready);
        if(!same)cut=false;
    }
}
