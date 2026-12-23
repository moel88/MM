package dev.sangwoo.celestialfall.isosang;

import static dev.sangwoo.celestialfall.isosang.IsosangRules.*;

import dev.sangwoo.celestialfall.engine.SkillKeys;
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
    /**
     * The tick R's hold lets go of her (its sword not let go yet): no hit begins before it (a press up to BUFFER before is
     * kept for then). MIN if none. (2.160.0) Kept by the machine itself as R begins, is let go or taken from the server's
     * word ({@link #beginSweep}, {@link #releaseSweep}, {@link #take}); a client may set it from what it draws.
     */
    public long free=Long.MIN_VALUE;
    /** The tick (less a rest) the empowered combo broke, spending E (the server's to take and set E's cooldown by; -1 for none). */
    public long spentAt=-1;
    /**
     * (2.160.0) R in her sword's line (2.81.0's rules, the server's IsosangAttack.sweep before 2.160.0, moved here so her
     * client runs them too): R ready again ({@code rReady}), kept for when the hit holding her lets go ({@code rKept},
     * held: aimed at the foe in the crosshair, {@code rHeld}), its sweep begun at {@code sweepStart} (MIN: none on) and
     * its sword let go of ({@code sweepLet}: struck or held after it began, it sweeps on without her).
     * While R is on, the machine is on {@link IsosangRules#SWEEP} (a swing of its own: 2.159.0 had none, its hold in
     * {@link #free}); a hit after it is the first again, as ever.
     */
    public long rReady;public boolean rKept,rHeld;public long sweepStart=Long.MIN_VALUE;public boolean sweepLet;
    /** (2.160.0) What R is asked for as next (R held: aimed at the crosshair's foe), set before {@link #requestSkill}. */
    public boolean rAsk;
    /** (2.160.0) Whether R may be asked for at all now beyond the machine's rules (her formation's: Z flying her, its basic attack's, T's or Y's hold). The caller's. */
    public boolean rAble=true;
    /** (2.160.0) E ready again (the server sets it as an empowered combo is over; a client from the server's word). */
    public long eReady;
    /** (2.160.0) Whether E may be used at all now beyond the machine's rules (not on her formation). The caller's. */
    public boolean eAble=true;
    /** (2.160.0) Whether H, G may be used at all now beyond the machine's rules (their cooldowns, H's gauge, a formation or G on: her client's). The caller's. */
    public boolean hAble=true,gAble=true;
    /**
     * (2.160.0) Whether an empowerment spent by R, H or G spends itself here (a client's machine and the tests'); the
     * server's spends it itself (its cooldown and its word: IsosangAttack.spend).
     */
    boolean spendsItself;

    /**
     * The machine as her own client runs it, predicting her hits (client/isosang/IsosangClient): E spent the moment the
     * empowered combo breaks, as the server spends it then (IsosangAttack.rested, which tells of it: SPENT), so the
     * combo after it is predicted plain.
     */
    public static IsosangSwings predicting(){
        return new IsosangSwings(){
            @Override public long settle(long t){long rest=super.settle(t);if(spentAt>=0){long at=spentAt;spentAt=-1;spend(at);}return rest;}
            {spendsItself=true;}
        };
    }
    /** E: the attack's rest is gone and the next combo is empowered, begun again from its first hit. */
    public void empower(){charged=restart=true;queued=false;ready=0;}
    /** E is spent (its cooldown runs): no combo empowered. */
    public void spend(){charged=restart=false;}
    /**
     * (2.160.0) The empowerment spent at {@code at}, E's cooldown from then as the server sets it (IsosangAttack.spend; none
     * for a player the cooldowns are off for): a client's machine knows it so before the server's word comes.
     */
    public void spend(long at){if(!charged)return;charged=restart=false;eReady=noCooldown?0:at+E_COOLDOWN;}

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
        if(combo==THRUST){charged=false;if(spendsItself)eReady=noCooldown?0:t+LENGTH[THRUST]+E_COOLDOWN;}
    }
    @Override public long due(){return Math.min(queued?may():Long.MAX_VALUE,rKept?rDue():Long.MAX_VALUE);}
    @Override public boolean open(long now){
        int at=position(combo);
        return valid(combo)&&(flying(now)||queued||at>=1&&at<4&&broken(combo,start,now-Swings.SLACK)<0)||restart||rKept||free>now-Swings.SLACK;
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
    @Override public int length(int swing){return valid(swing)?LENGTH[swing]:swing==SWEEP?LENGTH[SWEEP]:0;}
    /** As the server has it: the empowered kinds say what E is at (a plain first or fourth: none). */
    @Override public void take(int swing,long start,boolean queued,long ready){
        boolean was=empowered;
        super.take(swing,start,queued,ready);
        if(swing==THROWS){charged=true;empowered=true;restart=false;}
        else if(swing==THRUST){charged=false;empowered=true;restart=false;}
        else if(swing==1||swing==4){charged=false;empowered=false;restart=false;}
        else if(swing>=2&&swing<=3)restart=false;
        else if(swing==0){if(was)charged=false;empowered=false;}
        // (2.160.0) R, as it begins (beginSweep)
        else if(swing==SWEEP){if(was)charged=restart=false;empowered=false;rKept=false;sweepStart=start;sweepLet=false;free=start+HOLD[SWEEP];}
    }

    // ---- (2.160.0) her line's skills on the machine: E, R; H and G cut it ----

    /**
     * E at {@code t} (2.80.0's rules): not while she holds an empowerment already, while a hit of the empowered combo is
     * on, before E is ready again (none for a player the cooldowns are off for), nor where {@link #eAble} says not.
     */
    public boolean mayEmpower(long t){return eAble&&!charged&&!(empowered&&valid(combo)&&t<start+LENGTH[combo])&&(t>=eReady||noCooldown);}
    /** The tick the hit holding her lets go (R kept begins then): the hit on's hold's end, its start if none is on. */
    public long rDue(){return valid(combo)?start+HOLD[combo]:start;}
    /** Whether R's sweep is under way at {@code t} (its motion not over: its sword may be let go of). */
    public boolean sweeping(long t){return sweepStart!=Long.MIN_VALUE&&t-sweepStart<LENGTH[SWEEP];}
    /** Whether R holds her at {@code t} (its sword not let go of). */
    public boolean sweepHolds(long t){return sweepStart!=Long.MIN_VALUE&&!sweepLet&&t>=sweepStart&&t<sweepStart+HOLD[SWEEP];}
    /**
     * A skill key's press at {@code t} whose skill runs in her line: R (held or not as {@link #rAsk} says). As 2.81.0's
     * server: not while R is under way, before it is ready again, or where {@link #rAble} says not; while a hit holds
     * her, kept for when it lets go if that is near (BUFFER), else nothing; else it begins now.
     */
    @Override public int requestSkill(long t,int code){
        // E: charged at once (KEPT: no swing begins with it; the next hit is the empowered first)
        if(code==SkillKeys.E){settle(t);if(!mayEmpower(t))return Swings.NOTHING;empower();return Swings.KEPT;}
        // H, G (her client's: the server's IsosangAttack.formationAt and ultimateAt judge them so, and cut the line as
        // the formation begins, as G's glow ends): not while a hit or R holds her, nor where hAble, gAble say not
        if(code==SkillKeys.H||code==SkillKeys.G){
            settle(t);
            if(!(code==SkillKeys.H?hAble:gAble)||holding(combo,start,t)||sweepHolds(t))return Swings.NOTHING;
            cut(t);return Swings.KEPT;
        }
        if(code!=SkillKeys.R)return Swings.NOTHING;
        settle(t);
        if(!rAble||sweeping(t)||t<rReady&&!noCooldown)return Swings.NOTHING;
        if(holding(combo,start,t)){
            if(start+HOLD[combo]-t<=BUFFER){rKept=true;rHeld=rAsk;return Swings.KEPT;}
            return Swings.NOTHING;
        }
        beginSweep(t,rAsk);
        return Swings.STARTED;
    }
    /**
     * R begins at {@code t} (2.81.0's unleash): the combo in flight ends with no rest (the next hit is the first again),
     * a press kept is dropped, an empowered combo under way is spent (here if it spends itself, else the caller's: the
     * return), and R is ready again R_COOLDOWN after its motion is over.
     */
    public boolean beginSweep(long t,boolean held){
        rKept=false;rHeld=held;queued=false;
        boolean spent=empowered;
        combo=SWEEP;start=t;empowered=false;
        if(spent&&spendsItself)spend(t);
        rReady=noCooldown?0:t+LENGTH[SWEEP]+R_COOLDOWN;
        sweepStart=t;sweepLet=false;free=t+HOLD[SWEEP];
        return spent;
    }
    /**
     * Her R's sword let go of at {@code t} (2.81.0's release: she was struck or held): before it has begun to turn R
     * stops short and its sword is gone (its cooldown from now); after, it sweeps on without her. False if none was on.
     */
    public boolean releaseSweep(long t){
        if(sweepStart==Long.MIN_VALUE||sweepLet||t-sweepStart>=LENGTH[SWEEP])return false;
        boolean turning=(t-sweepStart)/20.0>=SWEEP_START;
        sweepLet=true;free=Long.MIN_VALUE;
        if(!turning){sweepStart=Long.MIN_VALUE;if(!noCooldown)rReady=t+R_COOLDOWN;}
        return true;
    }
    /** (2.238.0) {@code n} ticks are erased out of R's sweep (engine.TimeSkip): it lets go of her, is over and is ready again that much sooner. */
    public void skipSweep(int n){
        if(sweepStart==Long.MIN_VALUE)return;
        sweepStart-=n;if(free!=Long.MIN_VALUE)free-=n;if(rReady>0)rReady-=n;
    }
    /**
     * H or G begins (2.82.0's unfold, 2.83.0's ultimate): the combo in flight ends with no rest, a press or R kept is
     * dropped. Whether an empowered combo under way was spent by it (the caller's to spend, if it does not itself).
     */
    public boolean cut(long t){
        queued=false;rKept=false;
        boolean spent=empowered;
        combo=0;empowered=false;
        if(spent&&spendsItself)spend(t);
        return spent;
    }
    /** A press kept begins its hit, R kept its sweep (first: it drops the press, 2.81.0's server's order), once they may. */
    @Override public int startKept(long now){
        if(rKept){
            long due=rDue();
            if(due<=now){
                if(!able||sweeping(due))rKept=false;
                else{beginSweep(due,rHeld);return SWEEP;}
            }
        }
        return super.startKept(now);
    }
    @Override public boolean queued(){return queued||rKept;}
    @Override public void queued(boolean q){if(q)queued=true;else queued=rKept=false;}
    @Override public int keptSwing(){return rKept?SWEEP:queued&&combo>0?next(combo):0;}
    @Override public long keptAt(){return rKept?rDue():mayAfter(combo,start);}
    /** For the server: the swing as it has it, a press kept or R kept. */
    @Override public Swings.Told told(){return new Swings.Told(combo,start,queued(),ready);}
    /** A hit begun by itself gives way to a line skill pressed before it (R, E, H, G: engine.SwingPrediction.LEFT). */
    @Override public boolean yieldsTo(int swing,int skill){return valid(swing)&&(skill==Swings.CAST||skill==SWEEP);}
    /**
     * The cooldowns as the server's word has them (on this machine's clock): never sooner than this machine has them (its
     * own turn may be ahead of the word: an R begun or an empowerment spent here the server has not come to yet). (Sooner
     * there: a player the cooldowns are off for, or a fourth stopped short; a press then is the server's to judge.)
     */
    public void heard(long eReady,long rReady){this.eReady=Math.max(this.eReady,eReady);this.rReady=Math.max(this.rReady,rReady);}

    /** (2.160.0) Everything this machine is, to be had back ({@link #load}): a hit begun by itself undone. */
    public static final class Saved {
        int combo;long start;boolean queued;long ready;boolean able,noCooldown;long delta;boolean timed;
        boolean charged,restart,empowered;long free,spentAt,rReady;boolean rKept,rHeld;long sweepStart;boolean sweepLet;long eReady;
    }
    public Saved save(){
        var v=new Saved();
        v.combo=combo;v.start=start;v.queued=queued;v.ready=ready;v.able=able;v.noCooldown=noCooldown;v.delta=delta;v.timed=timed;
        v.charged=charged;v.restart=restart;v.empowered=empowered;v.free=free;v.spentAt=spentAt;v.rReady=rReady;v.rKept=rKept;v.rHeld=rHeld;
        v.sweepStart=sweepStart;v.sweepLet=sweepLet;v.eReady=eReady;
        return v;
    }
    public void load(Saved v){
        combo=v.combo;start=v.start;queued=v.queued;ready=v.ready;able=v.able;noCooldown=v.noCooldown;delta=v.delta;timed=v.timed;
        charged=v.charged;restart=v.restart;empowered=v.empowered;free=v.free;spentAt=v.spentAt;rReady=v.rReady;rKept=v.rKept;rHeld=v.rHeld;
        sweepStart=v.sweepStart;sweepLet=v.sweepLet;eReady=v.eReady;
    }
}
