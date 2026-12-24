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
    /** (2.184.0) Crazy Diamond's punches (CrazyDiamondRules). */
    public static final Rules DIAMOND=new Rules(CrazyDiamondRules.M1_CONTACT,CrazyDiamondRules.M1_STEP,CrazyDiamondRules.M1_LENGTH,CrazyDiamondRules.M1_BUFFER,CrazyDiamondRules.M1_GRACE,CrazyDiamondRules.M1_REST,false);
    /** (2.222.0) Stone Free's punches (StoneFreeRules: Crazy Diamond's numbers, its own). */
    public static final Rules STONE=new Rules(StoneFreeRules.M1_CONTACT,StoneFreeRules.M1_STEP,StoneFreeRules.M1_LENGTH,StoneFreeRules.M1_BUFFER,StoneFreeRules.M1_GRACE,StoneFreeRules.M1_REST,false);
    /** (2.244.0) King Crimson's four (KingCrimsonRules: Star Platinum's numbers, its own; its skills are not in their line). */
    public static final Rules CRIMSON=new Rules(KingCrimsonRules.M1_CONTACT,KingCrimsonRules.M1_STEP,KingCrimsonRules.M1_LENGTH,KingCrimsonRules.M1_BUFFER,KingCrimsonRules.M1_GRACE,KingCrimsonRules.M1_REST,false);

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
    @Override public long due(){return Math.min(queued?Math.max(nextAt(combo,start),free):Long.MAX_VALUE,skillDue());}
    /**
     * A press now chains to the punch on: one in flight, a press kept, a combo still open (SLACK ticks late, as a press
     * may come), or the rush's fists not yet back. (2.159.0) Or one of the skills over no more than SLACK ticks ago: a
     * press made as it ended is counted on its presser's clock (begun there or not as there: the multiplayer check's
     * heavy punch pressed in the beatdown's last tick there, counted as it came here a tick after it).
     */
    @Override public boolean open(long now){
        return combo>=1&&(flying(now)||queued||combo<4&&broken(now-Swings.SLACK)<0||StarPlatinumRules.skill(combo)&&now<start+rules.length[combo]+Swings.SLACK)||free>now-Swings.SLACK;
    }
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

    // ───────────── (2.159.0) Star Platinum's skills in its punches' line ─────────────

    /**
     * When each of Star Platinum's skills is ready again (its heavy punch R, its Star Finger T, its beatdown G): the
     * server's (StarPlatinumAttack keeps them here), and its user's client's from the server's word.
     */
    public long heavyReady,fingerReady,beatdownReady;
    /** No cooldown for the skills (a player the cooldowns are off for, /botand nocooldown: each ready from its start). The caller's. */
    public boolean skillsFree;
    /** The beatdown's cooldown (a boss's may be its own, BossKind.cooldown). The caller's. */
    public int beatdownCooldown=StarPlatinumRules.BEATDOWN_COOLDOWN;
    /** A skill's press kept for when the rush's fists are back in the guard (as the server had them: the heavy punch first, then the Star Finger, then the beatdown). */
    public boolean heavyKept,fingerKept,beatdownKept;
    /**
     * When the beatdown's glow began (CutsceneGlow: its opening punch thrown as it ends, {@link #GLOW} ticks on; -1000
     * none). Its user's client's: the server's glow is CutsceneGlow's, which begins the punch as it ends ({@link #glowed}).
     */
    public long glowAt=-1000;
    /** Whether its user may throw the beatdown's opening punch as the glow ends (free of everything but the glow itself). The caller's (its user's client's). */
    public boolean glowAble=true;
    /** How long the beatdown glows before its opening punch (CutsceneGlow.TICKS). */
    public static final int GLOW=dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS;
    /** The punch in flight a skill just stopped short as it began ({@link #gaveWay}: its number, 0 for none; its start), for the server to tell of it first. */
    public int gaveWay;public long gaveWayStart;

    /**
     * Whether a press is kept for the next swing (the swing machine's word, Swings.Told): a punch's, or (2.159.0) a skill's
     * until the rush's fists are back, or the beatdown's glow on (its opening punch to come). The server's glow is
     * CutsceneGlow's, marked here as it begins ({@link #glowAt}) so its word says so; its own turn throws no punch for it
     * ({@link #glowAble} false there: CutsceneGlow's end does, {@link #glowed}).
     */
    @Override public boolean queued(){return queued||heavyKept||fingerKept||beatdownKept||glowAt>-1000;}
    /** As the server has it: a punch's press kept, or nothing kept at all (a skill kept and the glow go too). */
    @Override public void queued(boolean q){if(q)queued=true;else{queued=heavyKept=fingerKept=beatdownKept=false;glowAt=-1000;}}
    @Override public Swings.Told told(){return new Swings.Told(combo,start,queued(),ready);}
    /** (2.159.0) What begins by itself next, in startKept's order: a punch's kept press, a skill kept (once the rush's fists are back), the beatdown as its glow runs out. */
    @Override public int keptSwing(){
        long punch=queued&&combo>=1?Math.max(nextAt(combo,start),free):Long.MAX_VALUE,skill=heavyKept||fingerKept||beatdownKept?free:Long.MAX_VALUE,glow=glowAt>-1000?glowAt+GLOW:Long.MAX_VALUE;
        if(punch==Long.MAX_VALUE&&skill==Long.MAX_VALUE&&glow==Long.MAX_VALUE)return 0;
        if(punch<=skill&&punch<=glow)return next(combo);
        if(skill<=glow)return heavyKept?StarPlatinumRules.HEAVY:fingerKept?StarPlatinumRules.FINGER:StarPlatinumRules.BEATDOWN;
        return StarPlatinumRules.BEATDOWN;
    }
    /** (2.159.0) A punch in flight stops short for each of Star Platinum's skills (its rush, inhale and time stop too: CAST); a skill does not for another. */
    @Override public boolean yieldsTo(int swing,int skill){return rules.skills()&&swing>=1&&!StarPlatinumRules.skill(swing)&&(StarPlatinumRules.skill(skill)||skill==Swings.CAST);}
    @Override public long keptAt(){
        long punch=queued&&combo>=1?Math.max(nextAt(combo,start),free):Long.MAX_VALUE,skill=heavyKept||fingerKept||beatdownKept?free:Long.MAX_VALUE,glow=glowAt>-1000?glowAt+GLOW:Long.MAX_VALUE;
        return Math.min(punch,Math.min(skill,glow));
    }
    /** The skill in this line a key begins (engine.SkillKeys: R the heavy punch, T the Star Finger, G the beatdown; 0 none). */
    public static int skillOf(int code){
        return code==dev.sangwoo.celestialfall.engine.SkillKeys.R?StarPlatinumRules.HEAVY:code==dev.sangwoo.celestialfall.engine.SkillKeys.T?StarPlatinumRules.FINGER
            :code==dev.sangwoo.celestialfall.engine.SkillKeys.G?StarPlatinumRules.BEATDOWN:0;
    }
    /** When {@code skill} is ready again. */
    public long readyOf(int skill){return skill==StarPlatinumRules.HEAVY?heavyReady:skill==StarPlatinumRules.FINGER?fingerReady:beatdownReady;}
    /**
     * (2.159.0) The skills' cooldowns as the server has them, on this client's clock (its user's client's, once none of
     * its presses is on its way): but not for a skill kept here, nor for the beatdown while it glows here. Each of those
     * begins here by itself on this client's turn, its cooldown then its own; the server's word that comes before that
     * turn has it begun there already, its cooldown running from it. 2.159.0's fifth multiplayer check: the server's word
     * of the beatdown's opening punch came before this client's turn at the glow's end (its world clock set back a tick or
     * two since the press), and the turn, the beatdown not ready as that word had it, dropped the punch.
     */
    public void heard(long heavy,long finger,long beatdown){
        if(!heavyKept)heavyReady=heavy;
        if(!fingerKept)fingerReady=finger;
        if(!beatdownKept&&glowAt<=-1000)beatdownReady=beatdown;
    }
    /** Whether one of the skills is in flight at {@code t} (none begins over it). */
    public boolean skillFlying(long t){return StarPlatinumRules.skill(combo)&&t<start+rules.length[combo];}
    /** Whether the beatdown glows at {@code t} (its user's client's). */
    public boolean glowing(long t){return glowAt>-1000&&t<glowAt+GLOW;}
    /** Whether {@code skill} may be begun at {@code t}: no skill in flight, no glow on, it ready again (the caller's: its user free). */
    public boolean may(long t,int skill){return rules.skills&&!skillFlying(t)&&!glowing(t)&&(t>=readyOf(skill)||skillsFree);}
    /**
     * A press of a skill key at {@code t} (the user free: the caller's), as the server has had it since 2.59.0: the heavy
     * punch or the Star Finger begins (STARTED) or, just after the rush, is kept until its fists are back in the guard
     * (KEPT); the beatdown glows first (KEPT: a punch in flight stops short now, its opening punch thrown as the glow
     * ends). NOTHING while another skill is in flight or it is not ready again.
     */
    @Override public int requestSkill(long t,int code){
        int skill=skillOf(code);
        if(skill==0||!may(t,skill))return Swings.NOTHING;
        if(skill==StarPlatinumRules.BEATDOWN){stopAll(t,false);glowAt=t;return Swings.KEPT;}
        return startSkill(t,skill);
    }
    /** {@code skill} begins at {@code t} (STARTED), or is kept until the rush's fists are back in the guard (KEPT). */
    public int startSkill(long t,int skill){
        if(t<free){
            if(skill==StarPlatinumRules.HEAVY)heavyKept=true;else if(skill==StarPlatinumRules.FINGER)fingerKept=true;else beatdownKept=true;
            return Swings.KEPT;
        }
        beginSkill(t,skill);
        return Swings.STARTED;
    }
    /** The beatdown's glow is over at {@code t} (the server's CutsceneGlow, or the client's own turn): its opening punch, as at its key before. Whether it begins or is kept. */
    public int glowed(long t){
        glowAt=-1000;
        if(!may(t,StarPlatinumRules.BEATDOWN))return Swings.NOTHING;
        return startSkill(t,StarPlatinumRules.BEATDOWN);
    }
    /**
     * {@code skill} begins at {@code t}: a punch in flight (or a combo still open) stops short and it starts once the
     * stand has turned back to its guard from it (StarPlatinumRules.STOP_RETURN); its cooldown runs once it is over (none
     * for a player the cooldowns are off for: ready from {@code t}).
     */
    public void beginSkill(long t,int skill){
        int was=combo;long wasStart=start;boolean flew=flying(t);
        heavyKept=fingerKept=beatdownKept=false;
        gaveWay=stopAll(t,false)&&flew?was:0;gaveWayStart=wasStart;
        combo=skill;start=Math.max(t,stoppedAt+StarPlatinumRules.STOP_RETURN);queued=false;
        long end=start+rules.length[skill];
        if(skill==StarPlatinumRules.HEAVY)heavyReady=skillsFree?t:StarPlatinumRules.heavyReady(end);
        else if(skill==StarPlatinumRules.FINGER)fingerReady=skillsFree?t:StarPlatinumRules.fingerReady(end);
        else beatdownReady=skillsFree?t:end+beatdownCooldown;
    }
    /**
     * The punch in flight stops short at {@code t} (or the combo is cut off between punches; a skill kept too): the attack
     * rests from {@code t}, and a skill stopped in flight runs its cooldown from {@code t} (the beatdown's not if its blow
     * began the cutscene: {@code cutscene}). False if nothing was on.
     */
    public boolean stopAll(long t,boolean cutscene){
        boolean flew=flying(t);int was=combo;
        if(!stop(t,heavyKept||fingerKept||beatdownKept))return false;
        if(flew&&was==StarPlatinumRules.HEAVY)heavyReady=skillsFree?t:StarPlatinumRules.heavyReady(t);
        if(flew&&was==StarPlatinumRules.FINGER)fingerReady=skillsFree?t:StarPlatinumRules.fingerReady(t);
        if(flew&&was==StarPlatinumRules.BEATDOWN&&!cutscene)beatdownReady=skillsFree?t:t+beatdownCooldown;
        heavyKept=fingerKept=beatdownKept=false;
        return true;
    }
    /** When a press kept begins its punch: a punch's, a skill's once the rush's fists are back, the beatdown's once its glow is over (MAX if none). */
    private long skillDue(){
        long due=Long.MAX_VALUE;
        if(heavyKept||fingerKept||beatdownKept)due=free;
        if(glowAt>-1000)due=Math.min(due,glowAt+GLOW);
        return due;
    }
    /**
     * Its own turn at {@code now} (as the server's tick had it): a punch's kept press first, then a skill kept (the heavy
     * punch, the Star Finger, the beatdown, if its user is free and it ready), then the beatdown's opening punch as its
     * glow ends. The swing begun (0 if none).
     */
    @Override public int startKept(long now){
        int begun=0;
        // (Swings.Combo.startKept: a punch's kept press begins its punch once it may, or is dropped if its user is not free then)
        long punch=queued?Math.max(nextAt(combo,start),free):Long.MAX_VALUE;
        if(punch<=now){if(!able)queued=false;else{begin(punch);begun=combo;}}
        if((heavyKept||fingerKept||beatdownKept)&&now>=free){
            int skill=heavyKept?StarPlatinumRules.HEAVY:fingerKept?StarPlatinumRules.FINGER:StarPlatinumRules.BEATDOWN;
            heavyKept=fingerKept=beatdownKept=false;
            if(able&&(now>=readyOf(skill)||skillsFree)){beginSkill(now,skill);begun=skill;}
        }
        if(glowAt>-1000&&now>=glowAt+GLOW){
            long at=glowAt+GLOW;
            if(!glowAble)glowAt=-1000;else if(glowed(at)==Swings.STARTED)begun=combo;
        }
        return begun;
    }

    @Override public int next(int swing){return swing>=1&&swing<4?swing+1:1;}
    @Override public long mayAfter(int swing,long start){return nextAt(swing,start);}
    @Override public int length(int swing){return swing>=1&&swing<rules.length.length?rules.length[swing]:0;}
}
