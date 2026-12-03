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
        return valid(combo)&&(flying(now)||queued||!last(combo)&&!skill(combo)&&broken(combo,start,now-Swings.SLACK)<0)
            // (2.160.0) or one of the knife's skills over no more than SLACK ticks ago (as Star Platinum's, 2.159.0): a press
            // made as it ended counts on its presser's clock, begun there or not as there
            ||now<skillEnd+Swings.SLACK;
    }
    /** (2.160.0) When the last of the knife's skills here ended (or was cut short; -1000: none): {@link #open}. */
    public long skillEnd=-1000;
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

    // ───────────── (2.160.0) the knife's skills in its line ─────────────

    /**
     * (2.160.0) When each of the knife's skills is ready again (0: at once): the jab (R with the hack off), the slam
     * (G), the three cuts (E), the knives shot (Y), the small knives (T); the boss's terrain delete and great X slash
     * (its H). The server's (XCharaAttack keeps them here, as it kept them beside the machine before), and its user's
     * client's from the server's word ({@link #heard}).
     */
    public long jabReady,slamReady,cutterReady,shotReady,knivesReady,eraseReady,xslashReady;
    /**
     * (2.160.0) Whether its user may begin one of the knife's skills now as far as everything besides the line goes
     * (free to start a hit, nothing holding them, the hack as the skill wants it: XCharaAttack.able, XCharaHack.held,
     * CombatManager.actionLocked; the slam on the ground too, {@link #grounded}). The caller's, before a skill's press.
     */
    public boolean skillAble=true;
    /** (2.160.0) Whether its user stands on the ground (the slam begins only so). The caller's, before a skill's press. */
    public boolean grounded=true;
    /**
     * (2.160.0) Whether the three cuts about to begin go forward first (CUTTER_DASH: no one right ahead,
     * XCharaAttack.goes, settled as they begin). The caller's, before E's press.
     */
    public boolean dash;

    /** (2.160.0) The skill of the knife's line a key begins, the hack off (engine.SkillKeys: E the three cuts, R the jab, T the small knives, Y the knives shot, G the slam; 0 none). */
    public static int skillOf(int code){
        return code==dev.sangwoo.celestialfall.engine.SkillKeys.E?CUTTER:code==dev.sangwoo.celestialfall.engine.SkillKeys.R?JAB
            :code==dev.sangwoo.celestialfall.engine.SkillKeys.T?KNIVES:code==dev.sangwoo.celestialfall.engine.SkillKeys.Y?SHOT
            :code==dev.sangwoo.celestialfall.engine.SkillKeys.G?SLAM:0;
    }
    /** (2.160.0) When {@code skill} is ready again (0: at once; the three cuts' either way). */
    public long readyOf(int skill){
        return skill==JAB?jabReady:skill==SLAM?slamReady:cutter(skill)?cutterReady:skill==SHOT?shotReady:skill==KNIVES?knivesReady:erase(skill)?eraseReady:skill==XSLASH?xslashReady:0;
    }
    /**
     * (2.160.0) Whether {@code skill} may begin at {@code t}, as the server has had it since each came (2.124.0 on): its
     * user free for it ({@link #skillAble}; the slam {@link #grounded}), no hit's hold on (a fourth hit's whole motion, a
     * skill's whole motion), its cooldown over (none for a player the cooldowns are off for).
     */
    public boolean may(long t,int skill){
        if(!skillAble||skill==SLAM&&!grounded)return false;
        if(valid(combo)&&t<(last(combo)||skill(combo)?start+LENGTH[combo]:start+HOLD[combo]))return false;
        return noCooldown||t>=readyOf(skill);
    }
    /**
     * (2.160.0) A press of a skill key at {@code t} (Swings.Machine.requestSkill; the machine settled at {@code t}, its
     * user free as {@link #skillAble} has it): with the hack off ({@link #plain}) the knife's skill it is begins now
     * (STARTED: the three cuts going forward first or not, {@link #dash}), or not at all (NOTHING: one of the knife's
     * own holds, its cooldown not over). None is ever kept: a skill's press in a hit's hold goes nowhere, as it did.
     */
    @Override public int requestSkill(long t,int code){
        int skill=plain?skillOf(code):0;
        if(skill==CUTTER&&dash)skill=CUTTER_DASH;
        return skill==0?Swings.NOTHING:startSkill(t,skill);
    }
    /** (2.160.0) {@code skill} (a swing number of the knife's, XCharaCombo.skill) begins at {@code t} if it may (STARTED), or not (NOTHING). */
    public int startSkill(long t,int skill){
        if(!skill(skill)||!may(t,skill))return Swings.NOTHING;
        beginSkill(t,skill);
        return Swings.STARTED;
    }
    /**
     * (2.160.0) {@code skill} begins at {@code t}: as every skill of the knife's, it ends the combo (a press kept goes
     * too) and adds no rest of its own; its cooldown is set now, to run from its end (none for a player the cooldowns
     * are off for: ready at once, 0).
     */
    public void beginSkill(long t,int skill){
        combo=skill;start=t;queued=false;skillEnd=t+LENGTH[skill];
        if(skill==JAB)jabReady=noCooldown?0:XCharaCombo.jabReady(t);
        else if(skill==SLAM)slamReady=noCooldown?0:SlamRules.ready(t);
        else if(cutter(skill))cutterReady=noCooldown?0:CutterRules.ready(skill,t);
        else if(skill==SHOT)shotReady=noCooldown?0:ShotRules.ready(t);
        else if(skill==KNIVES)knivesReady=noCooldown?0:KnivesRules.ready(t);
        else if(erase(skill))eraseReady=noCooldown?0:EraseRules.ready(t);
        else if(skill==XSLASH)xslashReady=noCooldown?0:XSlashRules.ready(t);
    }
    /**
     * (2.160.0) A skill in flight cut short at {@code t} before its blow (XCharaAttack.stop: struck, held): its cooldown
     * runs from {@code t} (none for a player the cooldowns are off for); after its blow it keeps the one set as it began.
     * The combo is over either way, with no rest of the basic attack's. False if no skill was in flight.
     */
    public boolean stopSkill(long t,boolean beforeBlow){
        if(!skill(combo)||t-start>=LENGTH[combo])return false;
        if(beforeBlow){
            long r=noCooldown?0:t+cooldown(combo);
            if(combo==XSLASH)xslashReady=r;else if(erase(combo))eraseReady=r;else if(combo==KNIVES)knivesReady=r;else if(combo==SHOT)shotReady=r;
            else if(cutter(combo))cutterReady=r;else if(combo==SLAM)slamReady=r;else if(combo==JAB)jabReady=r;
        }
        queued=false;combo=0;skillEnd=Math.min(skillEnd,t);
        return true;
    }
    /** (2.160.0) Another skill of its user's began (XCharaAttack.skillUsed: the hack's casts with their "!!!", the blink): an open combo is over, no rest added, a press kept gone. */
    public void skillUsed(){if(valid(combo)&&!last(combo)&&!skill(combo)){combo=0;queued=false;}}
    /**
     * (2.160.0) One of the hack's casts that hold their user where they stand began at {@code t} (the weakening, the
     * pull, the double: {@link #skillUsed}, and the knife's own stop on the server's next turn, its user held by it): a
     * fourth hit still in its motion stops short too (its rest as it was set, or from now if later). (The sword dance
     * holds them without skillUsed: {@link #stop}, a rest from now if a combo was open; the blink holds them not:
     * skillUsed alone; the restore touches the knife not at all.)
     */
    public void castBegan(long t){
        skillUsed();
        if(last(combo)&&flying(t))stop(t);
    }
    /**
     * (2.160.0) The skills' cooldowns as the server has them, on this client's clock (its user's client's, once none of
     * its presses is on its way): none of them is kept here, so the server's word is the whole of it.
     */
    public void heard(long jab,long slam,long cutter,long shot,long knives){jabReady=jab;slamReady=slam;cutterReady=cutter;shotReady=shot;knivesReady=knives;}
}
