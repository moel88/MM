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
