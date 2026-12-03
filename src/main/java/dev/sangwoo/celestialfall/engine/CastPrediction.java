package dev.sangwoo.celestialfall.engine;

import java.util.ArrayDeque;

/**
 * A player's own skill as their client predicts it (2.159.0: the characters' skills on the engine, as SwingPrediction is
 * for their basic attacks), apart from the client so it can be checked.
 * <p>
 * A press of the skill's key begins its cast on the client the frame the key goes down ({@link #press}: if the client
 * judges it may, the skill ready and its player free as far as it knows), and goes to the server with a number and the
 * world time the client showed. The server answers every press (whether it went through) and tells of each cast it
 * begins (the skill's own news of it). A cast it begins is looked up among those drawn here lately ({@link #began}): its
 * start falls a round trip after the press here (and a little more if the skill waits a few ticks first), and the client
 * keeps drawing its own, now known by the server's start; one the client never drew it draws from the server's word
 * ({@link #adopted}). A cast drawn here stops ({@link Drawer#stop}) if the server answers that its press did not go
 * through, or if the server never begins it: once every press is answered and none for GRACE ticks ({@link #check}).
 */
public final class CastPrediction {
    /**
     * How the client stops a cast it drew that the server never began: known by its press's tick here ({@code start}),
     * as {@link #began} returns it (2.159.0: a cast may begin a few ticks after its press, a punch in flight turning
     * back to its guard first: the client knows its own by when it was pressed).
     */
    public interface Drawer {void stop(long start);}
    /** Ticks with no press unanswered before a cast the server has not begun is taken back here. */
    public static final int GRACE=Prediction.GRACE;
    /** How far after the press here the server may begin the cast (its clock less this client's): the round trip, and a short wait of the skill's own. */
    static final int LATE=40;
    /**
     * How far before the press here the server may begin the cast (its clock less this client's): this client's world
     * clock may run a few ticks ahead of the server's between the server's words of the time (once a second: a server
     * ticking slower than its clients. 2.159.0's fourth multiplayer check: a time stop the server began two ticks before
     * its press here was not found, and was drawn again from the server's word).
     */
    static final int EARLY=5;
    /**
     * How far this client's world clock may step back (the server's word of the time setting it back over a lagging
     * line, once a second) before what was kept by it is let go as from another time: a step back is no sign of that.
     * (2.160.0's multiplayer check at 300 ms: Kageno's binding of the server's pose to the one drawn here was let go as
     * the clock stepped back one tick, and the server's word of it ten ticks on was taken up as a pose never drawn here:
     * the pose drawn twice.)
     */
    public static final int STEP_BACK=100;
    /** Whether something kept by this client's world clock at {@code at} is over at {@code now}: older than {@code life}, or from before a step back no lag makes. */
    public static boolean over(long now,long at,long life){return now<at-STEP_BACK||now-at>life;}
    /** What a release did here, as {@link #sent} has it (a held key let go: it begins nothing). */
    public static final int RELEASED=-1;
    /**
     * What a press did here ({@link #press}): nothing, but left to the server, which may yet begin the cast (it came
     * right at the cooldown's end, where this client cannot tell over a jittering line).
     */
    public static final int LEFT=3;
    /** {@link #began}: no cast drawn here is it (draw it from the server's word, then {@link #adopted}). */
    public static final long NONE=Long.MIN_VALUE;
    private record Pending(int seq,int did,long at){}

    public final String name;
    private final Drawer drawer;
    private final ArrayDeque<Pending> pending=new ArrayDeque<>();
    private long answeredAt=-1000;
    /** How far behind this client's casts the server's start (its ticks less this client's), as last seen on a cast both began. */
    private long offset=Long.MIN_VALUE;
    /** For the checks: presses the server has answered, casts undone here (the server had them not), taken up from it, and why the last. */
    public int acked,undone,adopted;
    public String last="";

    public CastPrediction(String name,Drawer drawer){this.name=name;this.drawer=drawer;}

    public void clear(){pending.clear();answeredAt=-1000;offset=Long.MIN_VALUE;drawn=kept=0;seen=0;}
    public int waiting(){return pending.size();}
    /** Whether no press of this skill is on its way. */
    public boolean settled(){return pending.isEmpty();}
    /** The server's tick on this client's clock (as far ahead as the server begins what this client began). */
    public long here(long tick){return offset==Long.MIN_VALUE?tick:tick-offset;}
    /**
     * The tick on this client's clock by which a press surely reaches the server at or after the server's tick
     * {@code tick} (a cooldown's end): as far ahead as the server has begun the least late of the last casts both began
     * (none yet: the tick itself). A press here is judged on it only so far as this client may tell: a line whose lag
     * jitters would have it begin here a cast the server is not ready for yet (it would be taken back); judged on the
     * least lag seen, such a press is left to the server (its cast taken up a round trip on, as before).
     */
    public long surelyBy(long tick){
        if(seen==0)return tick;
        // (over a line whose lag has varied, a little less than the least seen: it may come quicker yet)
        long least=least(),spread=most()-least;
        if(seen<FEW)return tick;
        return tick-Math.max(0,least-(spread>0?1+spread/4:0));
    }
    /** The last offsets measured ({@link #offset}: a cast both began), and how many have been. */
    private final long[] OFFSETS=new long[16];private int seen;
    /** How many offsets before they are taken to tell how the line lags (fewer: a press near a cooldown's end is left to the server). */
    public static final int FEW=3;
    private long least(){long v=Long.MAX_VALUE;for(int k=0;k<Math.min(seen,OFFSETS.length);k++)v=Math.min(v,OFFSETS[k]);return v;}
    private long most(){long v=0;for(int k=0;k<Math.min(seen,OFFSETS.length);k++)v=Math.max(v,OFFSETS[k]);return v;}
    /** For the checks: the round trip as measured ({@link #offset}; -1 if not yet). */
    public long offset(){return offset==Long.MIN_VALUE?-1:offset;}
    /** Whether a cast drawn here is still waiting for the server's word of it. */
    public boolean unbound(){for(int k=0;k<kept;k++)if(!bound[(drawn-1-k)&3])return true;return false;}

    /** A press at {@code now}: STARTED if the client may begin the cast now ({@code may}: the caller's judgement, its cooldown included) and it is drawn here; NOTHING else. Send it with {@link #sent}. */
    public int press(long now,boolean may){
        if(!may)return Prediction.NOTHING;
        record(now);
        return Prediction.STARTED;
    }
    /**
     * A press at {@code now} of a skill ready again at the server's tick {@code ready} (MIN_VALUE: ready), its player
     * {@code free} for it as far as this client knows: STARTED if it is surely ready by now ({@link #surelyBy}) and it
     * is drawn here; LEFT if it may be (the server decides: its cast taken up if it begins it); NOTHING else. And
     * nothing is drawn here while a press left so is unanswered: the server may be beginning a cast for it this client
     * has not heard of yet (and would refuse one begun here now). Send it with {@link #sent}.
     */
    public int press(long now,boolean free,long ready){
        if(!free)return Prediction.NOTHING;
        boolean perhaps=ready==Long.MIN_VALUE||now>=perhapsBy(ready);
        // (a press held back so is itself left to the server: the next waits for its answer too)
        for(var p:pending)if(p.did()==LEFT)return perhaps?LEFT:Prediction.NOTHING;
        if(ready==Long.MIN_VALUE||now>=surelyBy(ready)){record(now);return Prediction.STARTED;}
        return perhaps?LEFT:Prediction.NOTHING;
    }
    /**
     * The tick on this client's clock before which a press surely reaches the server before its tick {@code tick}: as
     * late as any of the last casts both began, and (over a line whose lag has varied) later yet; LATE if none yet.
     */
    public long perhapsBy(long tick){
        if(seen<FEW)return tick-LATE;
        long most=most(),spread=most-least();
        return tick-most-(spread>0?2+spread/2:0);
    }
    /** A press sent with the number {@code seq} (the engine's input), what it did here ({@link #RELEASED} for a release), at {@code now}. */
    public void sent(int seq,int did,long now){
        pending.addLast(new Pending(seq,did,now));
        while(pending.size()>32)pending.removeFirst();
    }
    /** Whether {@code seq} is one of this skill's presses on its way (the engine's input numbers every press). */
    public boolean mine(int seq){for(var p:pending)if(p.seq()==seq)return true;return false;}

    /** The server's answer to press {@code ackSeq}: whether it went through ({@code ok}); this client's time is {@code now}. */
    public void answer(int ackSeq,boolean ok,long now){
        while(!pending.isEmpty()&&before(pending.peekFirst().seq(),ackSeq))pending.removeFirst();
        var p=pending.peekFirst();
        if(p==null||p.seq()!=ackSeq)return;
        pending.removeFirst();acked++;answeredAt=now;
        // a cast begun here by a press the server did not take: it stops now
        if(p.did()==Prediction.STARTED&&!ok){
            int k=find(p.at());
            if(k>=0&&!bound[k]){bound[k]=true;why("refused there",now);drawer.stop(here[k]);undone++;}
        }
    }
    private static boolean before(int a,int b){return ((b-a)&0xffff)!=0&&((b-a)&0xffff)<0x8000;}

    /**
     * The server began the cast at {@code start} (its clock; the skill's news of it): the tick here of the press that drew
     * the cast drawn here that it is (the client keeps drawing that one, known by it: its start may be a few ticks on),
     * or {@link #NONE} (the client draws it from the server's word and calls {@link #adopted}).
     */
    public long began(long start,long now){
        // the oldest cast drawn here not yet told of whose press comes before it by no more than the round trip and a short wait
        for(int k=kept-1;k>=0;k--){
            int i=(drawn-1-k)&3;
            if(bound[i])continue;
            long at=here[i];
            if(start>=at-EARLY&&start-at<=LATE){bound[i]=true;offset=start-at;OFFSETS[seen++%OFFSETS.length]=offset;return at;}
        }
        return NONE;
    }
    /**
     * A cast the server began at {@code start} (its clock) that this client never drew, drawn from its word: from the
     * tick on this client's clock this returns. A press left to the server it began it for (LEFT) tells how far behind
     * the server was, as a cast both began does.
     */
    public long took(long start,long now){
        for(var p:pending)if(p.did()==LEFT){
            if(start>=p.at()-EARLY&&start-p.at()<=LATE){offset=start-p.at();OFFSETS[seen++%OFFSETS.length]=offset;}
            break;
        }
        long here=here(start);
        adopted(here,now);
        return here;
    }
    /** A cast the server began that this client never drew, drawn from its word from {@code startHere} on (this client's clock). */
    public void adopted(long startHere,long now){
        why("never drawn here",now);
        // what this client drew of its own that the server has not begun, as late as this one or later, is not: it stops
        for(int k=0;k<kept;k++){
            int i=(drawn-1-k)&3;
            if(!bound[i]&&here[i]>=startHere-LATE){bound[i]=true;drawer.stop(here[i]);undone++;}
        }
        record(startHere);bound[(drawn-1)&3]=true;adopted++;
    }
    /**
     * Each tick and as the server's word comes, at this client's time {@code now}: a cast drawn here that the server never
     * began stops, once every press is answered and none for GRACE ticks.
     */
    public void check(long now){
        if(!pending.isEmpty()||now<answeredAt+GRACE)return;
        for(int k=0;k<kept;k++){
            int i=(drawn-1-k)&3;
            if(!bound[i]&&now>=here[i]+GRACE){bound[i]=true;why("never begun there",now);drawer.stop(here[i]);undone++;}
        }
    }
    private void why(String what,long now){last=String.format(java.util.Locale.ROOT,"%s at %d (offset %d)",what,now,offset());}

    /** The casts drawn here lately, newest last: their start (this client's clock) and whether the server has told of each. */
    private final long[] here=new long[4];private final boolean[] bound=new boolean[4];
    private int drawn,kept;
    private void record(long start){int i=drawn&3;here[i]=start;bound[i]=false;drawn++;kept=Math.min(kept+1,4);}
    private int find(long start){for(int k=0;k<kept;k++){int i=(drawn-1-k)&3;if(here[i]==start)return i;}return -1;}
}
