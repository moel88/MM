package dev.sangwoo.celestialfall.engine;

import java.util.ArrayDeque;

/**
 * A player's own basic attack as their client predicts it (2.158.0: the characters' swings on the engine, as
 * Prediction is for bare hands), apart from the client so it can be checked.
 * <p>
 * The client runs the character's combo machine ({@link #shadow}, Swings.Machine: the very one the server runs) on its
 * own clock: a press begins a swing here at once ({@link #press}), and a press kept begins its swing on this client's
 * tick ({@link #tick}); the client draws each swing as it begins. Every press goes to the server with a number and the
 * world time this client showed; the server judges it on that clock (Swings.at), so it does with each press what this
 * client did, its swings starting as far behind this client's as the round trip ({@link #offset}).
 * <p>
 * The server tells of each swing it begins (the character's own news of it) and, with every answer to a press, the
 * swing it is on ({@link Swings.Told}). A swing it begins is looked up among those drawn here lately ({@link #began}):
 * found, it is the same swing (the client keeps drawing its own, now known by the server's start); one drawn here
 * soon to begin on this client's tick (a press kept here, the server's clock running ahead of this one) is known as it
 * begins ({@link #boundFor}); else this client never drew it (it did not know enough: a skill of the character's,
 * or a press it judged otherwise) and draws it from the server's word ({@link #adopted}). A swing drawn here that the
 * server is not coming to stops ({@link Drawer#stop}), but only once every press is answered and none for GRACE ticks:
 * a held key's next press may yet bring it. A swing the server stops (its user struck) stops at once by its word.
 * <p>
 * (2.159.0) A stand's skill takes over from its punch in flight. One the server began on its own turn (a press kept)
 * before a skill's press came that was made here before it began (the press held up on the line: counted before it
 * there, it stops it short at once) this client never drew: it is left ({@link #LEFT}), not taken up, the skill drawn
 * here being the one to come; should the server keep to it after all, it is taken up as that press is answered. So for
 * its rush, inhale and time stop ({@link #yielding}: engine.CastPrediction's, judged as they come there).
 */
public final class SwingPrediction {
    /** How the client stops a swing it drew that the server never came to. */
    public interface Drawer {
        void stop(int swing,long start);
        /** (2.159.0) The server did not take a skill key's press ({@code code}) that did {@code did} here at {@code at} (a glow begun, a skill kept): undo it here. */
        default void refused(int code,int did,long at){}
        /**
         * (2.159.0) Draw from the server's word a swing this client left ({@link #LEFT}) that the server kept to after
         * all (it took no skill from it): {@code swing} begun at {@code start} there, {@code startHere} on this client's clock.
         */
        default void adopt(int swing,long start,long startHere){}
    }
    /** Ticks with no press unanswered before a swing or a kept press the server has not got is taken back here. */
    public static final int GRACE=Prediction.GRACE;
    /**
     * How far (ticks, this client's clock) the server may start a swing drawn here before or after it was drawn: as far as
     * the round trip may have changed since it was measured (a combo begun afresh measures it again there, Swings.Combo.anchor).
     */
    static final int AHEAD=20,BEHIND=20;
    /** {@link #began}: the swing is soon to begin here on this client's tick (a press kept); it is known as it begins ({@link #boundFor}). */
    public static final long UPCOMING=Long.MAX_VALUE;
    /** {@link #began}: no swing drawn here is it (draw it from the server's word, then {@link #adopted}). */
    public static final long NONE=Long.MIN_VALUE;
    /**
     * {@link #began} (2.159.0): a swing this client never drew that a skill drawn here takes over from there, the
     * skill's press still on its way (the server began it on its own turn before that press came, counted before it
     * there): not drawn, not taken up. Should the server keep to it after all, {@link #check} takes it up ({@link Drawer#adopt}).
     */
    public static final long LEFT=Long.MIN_VALUE+1;
    /** A press on its way: its number, what it did here, when, its key (0 the attack key), and (2.159.0) the swing it began and its start here (a skill's may be a few ticks on: a punch it stopped turning back to its guard first). */
    private record Pending(int seq,int did,long at,int code,long start,int swing){}

    public final Swings.Machine shadow;
    private final Drawer drawer;
    private final ArrayDeque<Pending> pending=new ArrayDeque<>();
    private Swings.Told told=Swings.Told.NONE;
    private long answeredAt=-1000;
    /** How far behind this client's swings the server's start (its ticks less this client's), as last seen on a swing both began with one press. */
    private long offset=Long.MIN_VALUE;
    /** The last swing the server told of (number and start, its clock). */
    private int serverNumber;private long serverStart;
    /** A swing the server began that is soon to begin here (number and the server's start), until it does. */
    private int upcoming;private long upcomingStart;
    /** (2.159.0) A swing the server began that this client left ({@link #LEFT}): its number (0: none) and start (its clock), until the server's word settles it. */
    private int leftNumber;private long leftStart;
    /** (2.159.0) Presses on their way of skills besides the line's (Swings.CAST) begun here: their numbers. */
    private final ArrayDeque<Integer> yields=new ArrayDeque<>();
    /** For the checks: presses the server has answered, swings undone here (the server had them not), taken up from it, (2.159.0) left (LEFT), and why the last. */
    public int acked,undone,adopted,left;
    public String last="";

    public SwingPrediction(Swings.Machine shadow,Drawer drawer){this.shadow=shadow;this.drawer=drawer;}

    /**
     * (2.244.0) What this player swings now is theirs alone, as Prediction.apart has it for bare fists (King Crimson's user in
     * the time they erased, CrimsonClone: nothing of it is sent, and the server's word is of the clone that stands for them):
     * their swings are not held to the server's. One under way as it begins goes on. Once it is over what was swung in it
     * is forgotten, and the attack is as the server had it: on no swing, ready when that says.
     */
    public void apart(boolean on){
        if(apart==on)return;
        apart=on;if(on)return;
        drawn=kept=0;upcoming=leftNumber=0;yields.clear();
        shadow.take(0,shadow.start(),false,here(told.ready()));
    }
    public boolean apart(){return apart;}
    private boolean apart;

    public void clear(){apart=false;pending.clear();yields.clear();told=Swings.Told.NONE;answeredAt=-1000;offset=Long.MIN_VALUE;serverNumber=upcoming=leftNumber=0;serverStart=upcomingStart=leftStart=0;drawn=kept=0;}
    public int waiting(){return pending.size();}
    public boolean settled(){return pending.isEmpty();}
    /** The server's tick on this client's clock (as far ahead as the server starts what this client started). */
    public long here(long tick){return offset==Long.MIN_VALUE?tick:tick-offset;}
    /** For the checks: the round trip as measured ({@link #offset}; -1 if not yet). */
    public long offset(){return offset==Long.MIN_VALUE?-1:offset;}
    private void why(String what,long now){
        last=String.format(java.util.Locale.ROOT,"%s at %d: server %d@%d%s, here %d@%d%s (offset %d)",what,now,told.swing(),told.start(),told.queued()?" kept":"",
            shadow.swing(),shadow.start(),shadow.queued()?" kept":"",offset());
    }

    /** A press at {@code now} on the prediction: STARTED (a swing begun here now: draw it), KEPT, NOTHING. Send it with {@link #sent}. */
    public int press(long now){
        int did=shadow.request(now);
        if(did==Swings.STARTED)record(shadow.swing(),shadow.start());
        return did;
    }
    /** (2.159.0) A press of a skill key in this line at {@code now} (Swings.Machine.requestSkill): STARTED (a swing begun here now: draw it), KEPT, NOTHING. Send it with {@link #sent}. */
    public int pressSkill(long now,int code){
        int did=shadow.requestSkill(now,code);
        // (its start may be a few ticks on: a punch it stopped short turns back to the guard first)
        if(did==Swings.STARTED)record(shadow.swing(),shadow.start());
        return did;
    }
    /** A press that went nowhere here (the client knew it could not swing now): sent all the same, for the server's word. */
    public int idle(){return Swings.NOTHING;}
    /** The machine's own turn at {@code now}: the swing a kept press began here now (draw it; 0 if none), then held to the server's word. */
    public int tick(long now){
        int begun=shadow.tick(now);
        if(begun>0)record(begun,shadow.start());
        check(now);
        return begun;
    }
    /** A press sent with the number {@code seq} (the engine's input), what it did here, at {@code now}. */
    public void sent(int seq,int did,long now){sent(seq,did,now,0);}
    /** (2.159.0) The same for a skill key's press ({@code code}, SkillKeys; 0 for the attack key). */
    public void sent(int seq,int did,long now,int code){
        boolean began=did==Swings.STARTED;
        pending.addLast(new Pending(seq,did,now,code,began?shadow.start():now,began?shadow.swing():0));
        while(pending.size()>64)pending.removeFirst();
    }
    /**
     * (2.159.0) A press numbered {@code seq} of a skill besides the line's (Swings.CAST: a stand's rush, inhale, time
     * stop) began it here, the swing in flight stopping short for it: a swing the server begins before that press comes
     * there gives way to it there (LEFT).
     */
    public void yielding(int seq){yields.addLast(seq);while(yields.size()>8)yields.removeFirst();}
    /**
     * (2.159.0) The server answered press {@code seq} (answers come in order: those of {@link #yielding} before it too),
     * whether it took it ({@code ok}): a skill besides the line's it took means the swing left gave way to it there.
     */
    public void yieldAnswered(int seq,boolean ok){
        boolean had=false;
        while(!yields.isEmpty()){int y=yields.peekFirst();if(y!=seq&&!before(y,seq))break;yields.removeFirst();if(y==seq)had=true;}
        if(had&&ok&&leftNumber>0&&shadow.yieldsTo(leftNumber,Swings.CAST))leftNumber=0;
    }
    /** (2.159.0) The server's word that the swing it began at {@code start} (its clock) gave way to a skill: one left here is over there. */
    public void gaveWay(long start){if(leftNumber>0&&start==leftStart)leftNumber=0;}
    /** Whether {@code seq} is one of this prediction's presses on its way (the engine's input numbers every press). */
    public boolean mine(int seq){for(var p:pending)if(p.seq()==seq)return true;return false;}

    /**
     * The server's word with an answer to press {@code ackSeq} (negative: none), whether it went through ({@code ok}),
     * and the swing it is on ({@code s}); this client's time is {@code now}.
     */
    public void answer(int ackSeq,boolean ok,Swings.Told s,long now){
        if(ackSeq>=0){
            while(!pending.isEmpty()&&before(pending.peekFirst().seq(),ackSeq))pending.removeFirst();
            var p=pending.peekFirst();
            if(p!=null&&p.seq()==ackSeq){
                pending.removeFirst();acked++;answeredAt=now;
                // (2.159.0) a skill key's press the server did not take: what it began or kept here is undone
                if(p.code()>0&&!ok&&p.did()!=Swings.NOTHING){why("skill refused there",now);drawer.refused(p.code(),p.did(),p.at());}
                // (2.159.0) one it took: the swing left gave way to it there
                if(p.code()>0&&ok&&p.did()==Swings.STARTED&&leftNumber>0&&shadow.yieldsTo(leftNumber,p.swing()))leftNumber=0;
                // how far behind this client's the server starts what this client started: from a swing both began with
                // this press (its start there less the press's time here), else the round trip on this client's clock
                if(p.did()==Swings.STARTED&&ok&&s.swing()>0&&!s.queued()&&s.start()>=p.start()-1&&s.start()-p.start()<=40)offset=s.start()-p.start();
                else if(offset==Long.MIN_VALUE&&now>=p.at()&&now-p.at()<=40)offset=now-p.at();
            }
        }
        told=s;guessed=false;
        check(now);
    }
    private static boolean before(int a,int b){return ((b-a)&0xffff)!=0&&((b-a)&0xffff)<0x8000;}

    /**
     * The server began {@code number} at {@code start} (its clock; the character's news of it, with when the attack is
     * ready again as of then, {@code ready}): the start here of the swing drawn here that it is (the client keeps drawing
     * that one), {@link #UPCOMING} if it is soon to begin here on this client's tick, or {@link #NONE} (the client draws it
     * from the server's word and calls {@link #adopted}).
     */
    public long began(int number,long start,long ready,long now){
        told=new Swings.Told(number,start,false,ready);guessed=true;serverNumber=number;serverStart=start;
        // the round trip not measured yet (the first press): the oldest press that began a swing here, on its way, is this one's
        if(offset==Long.MIN_VALUE)for(var p:pending)if(p.did()==Swings.STARTED){if(start>=p.start()-1&&start-p.start()<=40)offset=start-p.start();break;}
        int k=since(number,start);
        if(k>=0){
            int i=(drawn-1-k)&7;drawnBound[i]=true;
            // (2.159.0) a swing drawn here after one left: the server took it, the one left is over there
            if(leftNumber>0&&start>leftStart)leftNumber=0;
            return drawnStart[i];
        }
        // a press kept here (2.159.0: or a skill kept, a glow running out): this client begins its swing on its own tick
        // (the server's clock may run ahead of this one)
        int up=shadow.keptSwing();
        if(up>0&&number==up&&here(start)>=shadow.keptAt()-AHEAD){upcoming=number;upcomingStart=start;return UPCOMING;}
        // (2.159.0) one never drawn here that a skill drawn here takes over from, its press on its way: the server began it
        // on its own turn (a press kept) before that press came (made here before it began, the press held up on the line
        // longer than the round trip was measured: counted before it there, it stops it short at once). It is left; should
        // the server keep to it after all, it is taken up once every press is answered (check). 2.159.0's multiplayer
        // check: the attack key held, R pressed a tick before the next punch was due here, held up three ticks more there;
        // this client took up the punch the server stopped short for it, its own heavy punch undone, and drew two more.
        if(takenFrom(number,here(start))){leftNumber=number;leftStart=start;left++;why("left: a skill drawn here takes over from it",now);return LEFT;}
        return NONE;
    }
    /**
     * (2.159.0) Whether a skill's press on its way began here, or keeps here, a skill that {@code swing} (begun at
     * {@code h} on this client's clock) gives way to there: one begun here, the swing begun before it was over; one kept
     * (the beatdown's glow, a skill kept for the rush's fists back in the guard; or begun here since, its press still
     * unanswered); a skill besides the line's ({@link #yielding}).
     */
    private boolean takenFrom(int swing,long h){
        if(!yields.isEmpty()&&shadow.yieldsTo(swing,Swings.CAST))return true;
        int kept=shadow.keptSwing(),on=shadow.swing();
        for(var p:pending){
            if(p.code()<=0)continue;
            if(p.did()==Swings.STARTED&&shadow.yieldsTo(swing,p.swing())&&h<p.start()+shadow.length(p.swing()))return true;
            // (the glow's G: a punch in flight stops short as the glow begins there; begun here since, the skill's swing is on)
            if(p.did()==Swings.KEPT&&(shadow.yieldsTo(swing,kept)||shadow.yieldsTo(swing,on)))return true;
        }
        return false;
    }
    /** The server's start of a swing the server began before this client drew it ({@link #UPCOMING}), as it begins here ({@code number}); NONE if none. */
    public long boundFor(int number){
        if(upcoming!=number||upcoming==0)return NONE;
        upcoming=0;return upcomingStart;
    }
    /** A swing the server began that this client never drew, drawn from its word from {@code startHere} on (this client's clock), a press kept or not. */
    public void adopted(int number,long startHere,boolean queued,long now){
        why("never drawn here",now);
        // what this client drew of its own that the server has not come to, as late as this one or later, is not: it stops
        for(int k=0;k<kept;k++){
            int i=(drawn-1-k)&7;
            if(!drawnBound[i]&&drawnStart[i]>=startHere-AHEAD){drawer.stop(drawnNumber[i],drawnStart[i]);drawnBound[i]=true;undone++;}
        }
        shadow.take(number,startHere,queued,shadow.ready());record(number,startHere);drawnBound[(drawn-1)&7]=true;adopted++;
    }
    /** The server stopped the swing it was on (its user struck, or held), resting until {@code ready} (its clock): so does the prediction, at once. */
    public void stopped(long ready,long now){
        told=new Swings.Told(0,0,false,ready);guessed=false;upcoming=leftNumber=0;
        if(apart)return;
        shadow.take(0,shadow.start(),false,Math.max(shadow.ready(),here(ready)));
        // (what was drawn here is the character's client's to stop: everything its user was on, the server rests from now)
        drawn=kept=0;
    }
    /** The server's combo broke (a swing came too late there), resting until {@code ready} (its clock). */
    public void rests(long ready,long now){
        told=new Swings.Told(0,0,false,ready);guessed=false;upcoming=leftNumber=0;
        check(now);
    }

    /**
     * The swings against the server's last word at this client's time {@code now} (each tick and as the word comes).
     * What this client drew that the server has not is taken back only once every press is answered and none for a
     * while; the server's own swings come with their news ({@link #began}).
     */
    public void check(long now){
        if(apart)return;
        var s=told;
        boolean calm=pending.isEmpty()&&now>=answeredAt+GRACE;
        // (2.159.0) a swing left: the server on a later one is past it; the server still on it once the skill's press that
        // was to take over from it is answered took no skill from it: taken up from its word now (the skill drawn here stops)
        if(leftNumber>0){
            if(s.swing()>0&&s.start()>leftStart)leftNumber=0;
            else if(s.swing()==leftNumber&&s.start()==leftStart&&!awaited(leftNumber)){
                int number=leftNumber;leftNumber=0;long at=here(leftStart);
                drawer.adopt(number,leftStart,at);adopted(number,at,s.queued(),now);why("left, but kept to there",now);
            }
        }
        // (2.159.0) a swing the server began that was to begin here by itself (UPCOMING: a press kept, a skill kept, the
        // beatdown's glow running out), dropped by this client's own turn instead (it judged its player not free for it,
        // or the skill not ready, as the server did not): drawn from the server's word now, the server on it still.
        // 2.159.0's fifth multiplayer check: the beatdown's opening punch, told of before this client's own turn, was
        // dropped by it, and then drawn neither here nor from the word
        // A skill drawn or kept here that takes over from it there, its press on its way: left (as began has it), not taken up.
        if(upcoming>0&&shadow.keptSwing()!=upcoming&&shadow.swing()!=upcoming){
            int number=upcoming;long start=upcomingStart;upcoming=0;
            if(takenFrom(number,here(start))){leftNumber=number;leftStart=start;left++;why("to begin here by itself, left: a skill here takes over from it",now);}
            else if(s.swing()==number&&s.start()==start){long at=here(start);drawer.adopt(number,start,at);adopted(number,at,s.queued(),now);why("to begin here by itself, but dropped here",now);}
        }
        int mine=shadow.swing();
        if(s.swing()>0){
            serverNumber=s.swing();serverStart=s.start();
            int k=since(s.swing(),s.start());
            if(k==0){
                // the server is on the last swing drawn here: its press kept for the next as the server has it
                // ((2.160.0) for a line's (lines) not while a skill key's press is on its way: it may have dropped the press
                // kept here, the word that came the server's from before it came there: Lee So-sang's E, H, G)
                if(mine==s.swing()&&s.queued()&&!shadow.queued()&&!(lines&&skillOnItsWay())){why("kept as there",now);shadow.queued(true);adopted++;}
                // ((2.160.0) for a line's (lines) not on the word of a swing begun alone, began: it says nothing of what is
                // kept there, a skill kept for after it, Lee So-sang's R, staying so)
                else if(mine==s.swing()&&!s.queued()&&shadow.queued()&&calm&&!(lines&&guessed)){why("not kept as there",now);shadow.queued(false);undone++;}
                // ready sooner there than reckoned here (a player the cooldowns are off for: no rest after the last swing)
                if(mine==s.swing()&&s.ready()>0&&here(s.ready())<shadow.ready()-1)shadow.take(mine,shadow.start(),shadow.queued(),here(s.ready()));
                return;
            }
            if(k>0&&!s.queued()&&calm){
                // the server is behind on a swing drawn here, keeping no press: those drawn since never come there
                why("stopped, behind there by "+k,now);
                for(int i=0;i<k&&kept>0;i++){int j=(drawn-1)&7;drawer.stop(drawnNumber[j],drawnStart[j]);drawn--;kept--;}
                shadow.take(s.swing(),here(s.start()),false,Math.max(shadow.ready(),here(s.ready())));undone++;
            }
            return;
        }
        // the server on no swing (its combo over: broken, rested or stopped), every press long answered; (2.159.0) none to
        // come there either (a press kept for when it may: the rush's fists going back, a stand's skill's glow on)
        if(mine<=0||!calm||s.queued())return;
        boolean flying=now<shadow.start()+shadow.length(mine);
        if(flying&&!(serverNumber==mine&&Math.abs(here(serverStart)-shadow.start())<=AHEAD)){
            why("stopped, none there",now);
            if(kept>0){int j=(drawn-1)&7;if(drawnNumber[j]==mine&&drawnStart[j]==shadow.start()){drawn--;kept--;}}
            drawer.stop(mine,shadow.start());
            shadow.take(0,shadow.start(),false,Math.max(shadow.ready(),here(s.ready())));undone++;
        }else if(!flying&&(shadow.queued()||here(s.ready())>shadow.ready())){
            // over here with the combo open, over there: as there (no press kept, its rest)
            shadow.take(0,shadow.start(),false,Math.max(shadow.ready(),here(s.ready())));
        }
    }

    /** (2.159.0) Whether a skill's press on its way began or keeps here a skill that {@code swing} gives way to (Swings.Machine.yieldsTo), however long ago. */
    private boolean awaited(int swing){return takenFrom(swing,Long.MIN_VALUE);}
    /** (2.160.0) Whether a skill key's press that did something here is on its way (not answered yet). */
    private boolean skillOnItsWay(){for(var p:pending)if(p.code()>0&&p.did()!=Swings.NOTHING)return true;return false;}
    /** The swings drawn here lately, newest last: number and start (this client's clock), and whether the server has told of each. */
    private final int[] drawnNumber=new int[8];private final long[] drawnStart=new long[8];private final boolean[] drawnBound=new boolean[8];
    private int drawn,kept;
    /** (2.160.0) Whether what is kept there is guessed (the word of a swing begun, not the server's state: began). */
    private boolean guessed;
    /** (2.160.0) Whether this is a line's whose skill keys may drop or keep a press here (lines). */
    private boolean lines;
    /**
     * (2.160.0) For a machine whose line's skill keys begin no swing of their own but may drop the press kept here (Lee
     * So-sang's E, H, G) or keep one of their own for after a swing (her R): the server's word that a press is kept there
     * is not taken while such a press is on its way, nor its word that none is on the word of a swing begun alone (began).
     * Off for the others: as 2.159.0.
     */
    public SwingPrediction lines(){lines=true;return this;}
    private void record(int number,long start){
        int j=(drawn-1)&7;
        if(kept>0&&drawnNumber[j]==number&&drawnStart[j]==start)return;
        int i=drawn&7;drawnNumber[i]=number;drawnStart[i]=start;drawnBound[i]=false;drawn++;kept=Math.min(kept+1,8);
    }
    /**
     * How many swings have been drawn here since the server's swing {@code number} began at {@code start} (its clock):
     * 0 if it is the last drawn, -1 if none drawn here is it (the latest with the number from BEHIND ticks before to
     * AHEAD after where the server's start falls on this client's clock).
     */
    private int since(int number,long start){
        long at=here(start);
        for(int k=0;k<kept;k++){
            int i=(drawn-1-k)&7;
            if(drawnNumber[i]==number&&drawnStart[i]<=at+AHEAD&&drawnStart[i]>=at-BEHIND)return k;
        }
        return -1;
    }
}
