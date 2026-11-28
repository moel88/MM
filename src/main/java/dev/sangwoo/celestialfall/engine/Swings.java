package dev.sangwoo.celestialfall.engine;

/**
 * The characters' basic attacks on the combat engine (2.158.0, user request: "옮겨줘", after "캐릭터들의 평타를 새 엔진으로
 * 옮기는 것을 추천합니다"): Star Platinum's and Gold Experience's punches, X Chara's knife, Lee So-sang's sword and
 * Kageno's sword, each a combo of swings with its own numbers (kept as they were).
 * <p>
 * Each combo is a {@link Machine}: pure, so the server and its player's client run the very same one. The client runs
 * it on its own clock and draws a swing the frame its key is pressed (SwingPrediction); the server runs it on its clock
 * and judges every press as its presser made it ({@link #at}): as far after the swing under way's start as the press was
 * after that swing's start on the presser's clock. So a press held up on the way, or come a tick sooner than the one
 * before, does there what it did on its client. A press that comes sooner than that waits there until then
 * (engine.Attacks); one that comes more than {@link #SLACK} ticks late is taken as it comes.
 * <p>
 * A swing is judged against where its targets stood as its presser saw them when it landed ({@link #seen}, Rewind).
 */
public final class Swings {
    private Swings(){}
    /** What a press did (as Prediction's): nothing, started a swing, or kept for the next. */
    public static final int NOTHING=Prediction.NOTHING,STARTED=Prediction.STARTED,KEPT=Prediction.KEPT;
    /** How late a press may come and still be judged as its presser made it (ticks; as far as blows are wound back). */
    public static final int SLACK=Rewind.MAX;

    /**
     * A character's basic attack as a combo machine, on one clock (the server's, or its client's for its prediction):
     * presses, its own turns, and the swing it is on. A swing is a number (its place in the combo, or one of the
     * character's skills that runs in the same line, as the server tells of it).
     */
    /**
     * (2.159.0) For {@link Machine#yieldsTo}: a skill of the character's besides its line's swings (a stand's rush, inhale
     * and time stop: engine.CastPrediction's), which the swing in flight may give way to as well.
     */
    public static final int CAST=-1;
    public interface Machine {
        /** A press at {@code t}: a swing begun at {@code t} (STARTED), kept for the next (KEPT), or nothing. */
        int request(long t);
        /** Its own turns at {@code now}: a press kept begins its swing once it may, a late combo breaks and rests. The swing begun now (0 if none). */
        int tick(long now);
        /** The swing it is on (the one under way, or the last while its combo holds; 0 if none), and when it began. */
        int swing();
        long start();
        /** Whether a press is kept for the next swing. */
        boolean queued();
        void queued(boolean queued);
        /** When the attack is ready again after a rest (0 if it is not resting). */
        long ready();
        /** The swing a press kept now begins after {@code swing}. */
        int next(int swing);
        /** When the swing after {@code swing} (begun at {@code start}) may begin. */
        long mayAfter(int swing,long start);
        /** How long {@code swing} lasts (ticks: as long as it is drawn). */
        int length(int swing);
        /** As the server has it (on this machine's clock): {@code swing} begun at {@code start} (0: none), a press kept or not, resting until {@code ready}. */
        void take(int swing,long start,boolean queued,long ready);
        /**
         * (2.159.0) A press at {@code t} of a skill key whose skill runs in this line ({@code code}, engine.SkillKeys: a
         * stand's skills its punches give way to): its swing begun at {@code t} (STARTED, or a glow before it), kept for
         * when it may (KEPT), or nothing. None by default.
         */
        default int requestSkill(long t,int code){return NOTHING;}
        /**
         * (2.159.0) The swing this machine begins by itself next (a press kept for the next, a skill kept, a glow running
         * out: 0 if none), and when at the earliest: the server may tell of it before this client's own turn begins it.
         */
        default int keptSwing(){return queued()&&swing()>0?next(swing()):0;}
        default long keptAt(){return mayAfter(swing(),start());}
        /**
         * (2.159.0) Whether {@code swing} in flight gives way to {@code skill} (a swing of this line's, or {@link #CAST}:
         * a stand's punch stopping short for its skill, engine.SwingPrediction.LEFT). None by default.
         */
        default boolean yieldsTo(int swing,int skill){return false;}
    }

    /**
     * The part every character's combo shares (StandSwings, KnifeSwings, IsosangSwings, KagenoSwings): the swing it is
     * on and when it began, a press kept, its rest; its presser's clock as the server has it ({@link #delta}); its own
     * turns (a press kept begins its swing once it may, {@link #startKept}); and the server's way with a press
     * ({@link #pressed}). The character's rules are its own: when a combo breaks, what a press does, how a swing begins.
     */
    public abstract static class Combo implements Machine {
        /** The swing it is on or the last (0 for none), when it began, a press kept for the next, the tick the attack is ready again after a rest (0: none). */
        public int combo;public long start=-1000;public boolean queued;public long ready;
        /** Whether a swing kept may begin when it may (its user free: a guard, a dash, a blow, a skill hold none of it). The caller's, before each turn. */
        public boolean able=true;
        /** No rest after a combo (a player the cooldowns are off for, /botand nocooldown). The caller's. */
        public boolean noCooldown;
        /**
         * The swing it is on as its presser made it: its start less its start on their clock ({@link #at}), and whether
         * it was pressed with a time at all (a boss's swings, and a press from Minecraft's own attack, are not).
         */
        public long delta;public boolean timed;

        /** At {@code t}: a combo too late breaks (the tick the attack is ready again returned; -1 if none broke), one over is over. */
        public abstract long settle(long t);
        /** A press at {@code t}, the machine settled at {@code t}: a swing begun now (STARTED), kept for when it may (KEPT), or nothing. */
        public abstract int press(long t);
        /** The next swing begins at {@code t}. */
        public abstract void begin(long t);
        /** When a press kept begins its swing (MAX if none is kept). */
        public abstract long due();
        /** Whether a press at {@code now} chains to the swing it is on (its combo open: when it was made after that swing's start matters). */
        public abstract boolean open(long now);

        @Override public int request(long t){settle(t);return press(t);}
        /** At {@code now}: a press kept begins its swing once it may (at the tick it may), or is dropped if the user is not free then. The swing begun (0 if none). */
        public int startKept(long now){
            long due=due();
            if(due>now)return 0;
            if(!able){queued=false;return 0;}
            begin(due);
            return combo;
        }
        @Override public int tick(long now){settle(now);return startKept(now);}
        @Override public int swing(){return combo;}
        @Override public long start(){return start;}
        @Override public boolean queued(){return queued;}
        @Override public void queued(boolean queued){this.queued=queued;}
        @Override public long ready(){return ready;}
        @Override public void take(int swing,long start,boolean queued,long ready){
            combo=swing;if(swing>0)this.start=start;this.queued=swing>0&&queued;this.ready=ready;
        }
        /**
         * For the server: the swing a press at {@code now} is judged against (engine.Attacks.anchor): {its start, its start
         * on its presser's clock}, while what a press does still hangs on when it was made (its combo open, or the attack
         * resting: SLACK ticks on, as late as a press may come); null else: a press made idle begins a combo afresh
         * whenever it counts, so it counts as it comes and its presser's clock is measured again from it (a round trip
         * grown shorter since, the server waits no longer for their presses).
         */
        public long[] anchor(long now){return timed&&(open(now)||ready>now-SLACK)?new long[]{start,start-delta}:null;}
        /** For the server: the swing as it has it. */
        public Told told(){return new Told(combo,start,queued,ready);}
        /** The tick on its presser's clock the swing it is on began (its start if none: as things stand). */
        public long startPressed(){return start-delta;}
        /**
         * The server's way with a press counted at {@code t} ({@link #at}; made at {@code pressed} on its presser's clock,
         * negative for none), the user free: a press made before the swing on began goes nowhere (the swing before it was
         * what it went to); a combo too late breaks ({@code rests}); a press kept that comes due by then begins its swing
         * first (its presser's client takes its own turn each tick before its keys: {@code began}); then the press, a swing
         * begun by it measuring its presser's clock ({@code began}). What it did.
         */
        public int pressed(long t,long pressed,Runnable rests,Runnable began){
            if(t<start)return NOTHING;
            if(settle(t)>=0)rests.run();
            if(due()<=t){able=true;if(startKept(t)>0)began.run();}
            int did=press(t);
            if(did==STARTED){timed=pressed>=0;delta=timed?t-pressed:0;began.run();}
            return did;
        }
    }

    /** The server's word on a player's basic attack: the swing it is on and when it began (its clock), whether a press is kept for the next, until when it rests. */
    public record Told(int swing,long start,boolean queued,long ready){
        public static final Told NONE=new Told(0,0,false,0);
    }

    /**
     * When a press made at {@code pressed} on its presser's clock (their client's world time; negative for none) counts
     * on the server's clock, the swing it is judged against having begun at {@code start} here and {@code startPressed}
     * there (negative: none): as far after that swing's start here as it was after it there. Not later than {@code now}
     * would be is the caller's (engine.Attacks waits for it); one with no time, or more than SLACK before now, counts now.
     */
    public static long at(long now,long pressed,long start,long startPressed){
        if(pressed<0||startPressed<0)return now;
        long t=pressed+(start-startPressed);
        return t<now-SLACK?now:t;
    }
    /**
     * The tick whose stand of things a swing that began at {@code startPressed} on its presser's clock and lands
     * {@code contact} ticks in is judged against (Rewind): what its presser saw as it landed there, the other bodies
     * drawn Rewind.INTERP behind; no further back than Rewind.MAX before {@code now}, nor after it. A swing with no
     * presser's time (a boss's, or a press from Minecraft's own attack) is judged as things stand.
     */
    public static long seen(long now,long startPressed,int contact,boolean pressed){
        if(!pressed||!Rewind.enabled)return now;
        long then=startPressed+contact-Rewind.INTERP;
        return Math.max(now-Rewind.MAX,Math.min(now,then));
    }
}
