package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.Swings;

/**
 * A stand's punches as a combo machine (2.158.0: on the combat engine, engine.Swings): Star Platinum's four, with its
 * heavy punch, Star Finger and beatdown in the same line ({@link #STAR}), and Gold Experience's four ({@link #GOLD}).
 * Pure: the server runs it (StarPlatinumAttack and GoldExperienceAttack keep theirs in it) and so does its user's
 * client, predicting its own punches (client/stand/StandAttack, GoldCombo). The numbers and the order of things are the
 * server's code's before it (2.157.0), a press counted at the time it is given ({@code t}: the server counts each on its
 * presser's clock, engine.Swings.at).
 * <p>
 * The next punch may start STEP ticks after one began; a press up to BUFFER ticks before is kept for then, and none is
 * kept through the fourth. Begun no later than GRACE ticks after it may, the combo holds; later, it is broken and the
 * attack rests REST ticks from then. After the fourth it rests REST ticks once it is over. While the rush's fists go
 * back to the guard ({@link #free}) no punch starts (a press kept for then).
 */
public class StandSwings extends Swings.Combo {
    /** A stand's punches' numbers, by punch from 1 (Star Platinum's skills from 5: {@code skills}, a press during one kept as for the first three). */
    public record Rules(int[] contact,int[] step,int[] length,int buffer,int grace,int rest,boolean skills){}
    public static final Rules STAR=new Rules(StarPlatinumRules.CONTACT,StarPlatinumRules.STEP,StarPlatinumRules.LENGTH,StarPlatinumRules.BUFFER,StarPlatinumRules.GRACE,StarPlatinumRules.REST,true);
    public static final Rules GOLD=new Rules(GoldExperienceRules.M1_CONTACT,GoldExperienceRules.M1_STEP,GoldExperienceRules.M1_LENGTH,GoldExperienceRules.M1_BUFFER,GoldExperienceRules.M1_GRACE,GoldExperienceRules.M1_REST,false);

    public final Rules rules;
    /** The tick a punch in flight last stopped short. */
    public long stoppedAt=-1000;
    /** The tick the rush's fists are back in the guard: no punch starts before it (a press up to BUFFER before is kept for then). The caller's, before each turn. */
    public long free;

    public StandSwings(Rules rules){this.rules=rules;}

    /** When the punch after {@code combo} (begun at {@code start}) may start. */
    public long nextAt(int combo,long start){return start+rules.step[combo];}
    /** The tick the attack is ready again after the combo broke by {@code t} (the next punch not begun in time), or -1 while it holds (or has nothing to break). */
    public long broken(long t){
        if(combo<1||combo>=4)return -1;
        long late=nextAt(combo,start)+rules.grace;
        return t>late?late+1+rules.rest:-1;
    }
    /** At {@code t}: a late combo breaks and the attack rests (the tick it is ready again returned; -1 if it did not break); the fourth's rest over, its combo is. */
    @Override public long settle(long t){
        long rest=broken(t);
        if(rest>=0){combo=0;queued=false;ready=Math.max(ready,rest);}
        if(combo==4&&t>=ready)combo=0;
        return rest;
    }
    /** Whether a press before the next punch may start is kept for it (if near enough): through the first three (and Star Platinum's skills), not the fourth. */
    private boolean keeps(){return rules.skills?combo>=1&&combo!=4:combo>=1&&combo<4;}
    @Override public int press(long t){
        if(t<ready)return Swings.NOTHING;
        if(keeps()&&t<nextAt(combo,start)){
            if(nextAt(combo,start)-t<=rules.buffer)queued=true;
            return queued?Swings.KEPT:Swings.NOTHING;
        }
        // the rush just over: its fists are going back to the guard, and the punch starts once they are there
        if(t<free){if(free-t<=rules.buffer)queued=true;return queued?Swings.KEPT:Swings.NOTHING;}
        begin(t);
        return Swings.STARTED;
    }
    /** The next punch begins at {@code t}; after the fourth the attack rests once it is over. */
    @Override public void begin(long t){
        combo=combo>=1&&combo<4?combo+1:1;start=t;queued=false;
        if(combo==4)ready=noCooldown?t+rules.length[4]:t+rules.length[4]+rules.rest;
    }
    /** When a press kept begins its punch (the earliest it may: the next punch's time, the rush's fists back), or MAX if none is kept. */
    @Override public long due(){return queued?Math.max(nextAt(combo,start),free):Long.MAX_VALUE;}
    /** A press now chains to the punch on: one in flight, a press kept, a combo still open (SLACK ticks late, as a press may come), or the rush's fists not yet back. */
    @Override public boolean open(long now){return combo>=1&&(flying(now)||queued||combo<4&&broken(now-Swings.SLACK)<0)||free>now-Swings.SLACK;}
    /** Whether a punch is in flight at {@code now} (not over). */
    public boolean flying(long now){return combo>=1&&now-start<rules.length[combo];}
    /**
     * The punch in flight stops short at {@code now} (or the combo is cut off between punches), {@code also} something
     * else of the line kept (Star Platinum's skills' presses): the attack rests from now. False if nothing was on.
     */
    public boolean stop(long now,boolean also){
        boolean flying=flying(now),open=combo>=1&&combo<4&&broken(now)<0;
        if(!flying&&!open&&!queued&&!also)return false;
        if(flying)stoppedAt=now;
        queued=false;ready=Math.max(ready,noCooldown?now:now+rules.rest);combo=0;
        return true;
    }

    @Override public int next(int swing){return swing>=1&&swing<4?swing+1:1;}
    @Override public long mayAfter(int swing,long start){return nextAt(swing,start);}
    @Override public int length(int swing){return swing>=1&&swing<rules.length.length?rules.length[swing]:0;}
}
