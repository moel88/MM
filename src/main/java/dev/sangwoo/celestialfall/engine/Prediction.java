package dev.sangwoo.celestialfall.engine;

import dev.sangwoo.celestialfall.combat.CombatState;
import java.util.ArrayDeque;

/**
 * A player's own combat state as their client predicts it (2.157.0), apart from the client so it can be checked: the
 * presses sent and not yet answered, and how the prediction is held to the server's word.
 * <p>
 * Each press is sent with a number, the world time this client showed and what it did here (nothing, or started
 * something: a dash, an evasive, a punch; or left a press in effect: an attack kept for the next punch, the guard as
 * asked). The server answers with the number, whether it went through there, and its state then. The server judges an
 * attack's press on the clock it was made on (CombatState.requestAttack with the press's time: spaced from the last,
 * kept near a punch's end, starting the next punch or a fresh combo as its presser saw them), so it does with every
 * press what this client did, however much later or held up it came. The prediction runs ahead of the server by the
 * round trip and stays so: what both sides did is never pulled back to the server's ticks.
 * <p>
 * A dash or an evasive is held to the answer of its own press: begun here and not there, it stops; begun there and not
 * here, it is taken up from where the server began it.
 * <p>
 * The punches are held to the server's punches, not to each press ({@link #check}), for where the two sides knew
 * different things (a blow's stagger this client had not heard of yet, one the server ended first): the punch the
 * server is on is looked up among those drawn here lately, the server being as far behind as the round trip. The same
 * punch is right (its kept press as the server has it); one drawn here before the current one with a press kept for the
 * next is on its way; a punch this client never drew is taken up from where its start falls on this client's clock; a
 * punch this client drew that the server is not coming to stops, but only once every press of the attack key is
 * answered and none for {@link #GRACE} ticks, for a held key's next press may yet bring it. What holds the player stops
 * a punch at once by the server's word (EngineClient).
 */
public final class Prediction {
    /** What a press did: nothing, started something, or left a press in effect without starting anything. */
    public static final int NOTHING=0,STARTED=1,KEPT=2;
    /** Ticks with no press of the attack key unanswered before a punch or a kept press the server has not got is taken back here (Chain.every: a held key presses again sooner). */
    public static final int GRACE=4;
    /** A press sent and not yet answered: its number, what it was and did, the punch this client was on as it was pressed ({@link #on}), and when. */
    public record Pending(int seq,int action,int did,int attack,long at){}
    /** The server's word on this player: its attack (and whether a press is kept for the next), dash and evasive. */
    public record Told(int attack,long attackStart,boolean queued,long dashStart,float dashForward,float dashSide,long dashReady,
                       long evadeStart,float evadeForward,float evadeSide,long evadeReady){}
    /** What an answer did: which action it undid or took up (-1 if neither). */
    public record Answer(int undone,int adopted){
        public static final Answer NONE=new Answer(-1,-1);
    }

    public final CombatState shadow;
    private final ArrayDeque<Pending> pending=new ArrayDeque<>();
    private int seq;
    /** The server's last word on this player, and when the last press of the attack key was answered (this client's time). */
    private Told told;private long answeredAt=-1000;
    /** How far behind this client's punches the server's start (its world ticks less this client's: the round trip), as last seen on a punch both started or are on. */
    private long offset=Long.MIN_VALUE;
    /** The last punch the server told of (number and start on its clock). */
    private int serverNumber;private long serverStart;
    /** For the checks: presses the server has answered, and what was undone here (the server had it not) or taken up (the server had it). */
    public int acked,undone,adopted;
    /** For the checks: the last thing undone or taken up, and why (what the server said and what this client had). */
    public String last="";
    private void why(String what,Told s,long now){
        last=String.format(java.util.Locale.ROOT,"%s at %d: server %d@%d%s, here %d@%d%s (offset %d)",what,now,s.attack(),s.attackStart(),s.queued()?" kept":"",
            shadow.attack,shadow.attackStart,shadow.queued?" kept":"",offset==Long.MIN_VALUE?-1:offset);
    }

    public Prediction(CombatState shadow){this.shadow=shadow;}

    /**
     * (2.236.0) What this player does now is theirs alone (King Crimson's user in the time they erased, CrimsonClone: nothing
     * of it is sent, and the server's word is of the clone that stands for them): their punches are not held to the server's.
     * Once it is over, those drawn meanwhile and the server's word before are forgotten: the next press begins afresh.
     */
    public void apart(boolean on){
        if(apart==on)return;
        apart=on;
        if(!on){told=null;drawn=kept=0;serverNumber=0;serverStart=0;shadow.attack=shadow.combo=0;shadow.queued=shadow.queuedFresh=false;}
    }
    public boolean apart(){return apart;}
    private boolean apart;

    /**
     * (2.236.0) The bare punch under way here is broken off at {@code now}, its kept press with it: a skill of theirs begins
     * over it, as the server has it (King Crimson's R: CombatManager.stopPunch). The server's word from before it took
     * that skill still tells of the punch: for {@link #HEEDLESS} ticks none of it is taken up here (a server that never
     * began the skill throws the punch out by then: nothing of it but its swing goes unseen).
     */
    public void breakOff(long now){
        if(!shadow.attacking(now))return;
        note();
        shadow.attack=shadow.combo=0;shadow.queued=shadow.queuedFresh=false;shadow.hitDone=true;broken=now;
    }
    private long broken=-1000;
    static final int HEEDLESS=20;

    public void clear(){apart=false;broken=-1000;pending.clear();told=null;answeredAt=-1000;offset=Long.MIN_VALUE;drawn=kept=0;serverNumber=0;serverStart=0;}
    /** The punch this client is on: the one under way, or else the last while its combo goes on (0 if none). */
    public int on(){return shadow.attack>0?shadow.attack:shadow.combo;}
    public int waiting(){return pending.size();}
    public boolean settled(){return pending.isEmpty();}
    /** Whether a press of the attack key is on its way unanswered. */
    private boolean pressing(){for(var p:pending)if(p.action()==EngineNet.ATTACK)return true;return false;}

    /**
     * A press of the attack key at {@code now} on the prediction: a punch started here, a press kept for the next punch
     * (newly or as it already was), or nothing. The caller sends it with {@link #sent}.
     */
    public int attack(long now){
        boolean started=shadow.requestAttack(now);
        return started?STARTED:shadow.queued?KEPT:NOTHING;
    }
    /** The guard held ({@code held}) or let go at {@code now}: in effect if the guard is now as asked (as the server reckons it). */
    public int guard(boolean held,long now){
        shadow.guard(held,now);
        return shadow.guarding==held?KEPT:NOTHING;
    }

    /**
     * (2.158.0) The next press's number, for one this prediction does not keep (a character's basic attack: SwingPrediction
     * keeps those): every press of the engine's input is numbered in one line, so the server's answers come in its order.
     */
    public int number(){seq=(seq+1)&0xffff;return seq;}
    /** A press sent: its number (16 bits, wrapping), kept until answered. {@code attack} is the punch this client was on before the press ({@link #on}). */
    public int sent(int action,int did,int attack,long now){
        number();
        pending.addLast(new Pending(seq,action,did,attack,now));
        while(pending.size()>64)pending.removeFirst();
        return seq;
    }

    /**
     * The server's state of this player came, {@code s}, answering press {@code ackSeq} (none if negative) with
     * {@code ok}; this client's time is {@code now}. Presses before it that it never answered are dropped (lost to a full
     * queue on the way, or sent before a reset). The punches are then held to the server's ({@link #check}).
     */
    public Answer answer(int ackSeq,boolean ok,Told s,long now){
        told=s;
        Answer answer=Answer.NONE;
        if(ackSeq>=0){
            while(!pending.isEmpty()&&before(pending.peekFirst().seq(),ackSeq))pending.removeFirst();
            var p=pending.peekFirst();
            if(p!=null&&p.seq()==ackSeq){
                pending.removeFirst();acked++;
                boolean here=p.did()!=NOTHING;
                if(p.action()==EngineNet.ATTACK){
                    answeredAt=now;
                    // how far behind this client's the server starts what this client started: from a punch both began
                    // with this press (its start there less the press's time here: on a server whose clock runs ahead,
                    // as on a computer's own world, more than the round trip), or else the round trip on this client's
                    // clock (the server answers as it takes the press, and the answer comes back as late as its clock is)
                    if(p.did()==STARTED&&ok&&s.attack()>0&&!s.queued()&&s.attackStart()>=p.at()-1&&s.attackStart()-p.at()<=40)offset=s.attackStart()-p.at();
                    else if(offset==Long.MIN_VALUE&&now>=p.at()&&now-p.at()<=40)offset=now-p.at();
                }
                else if(here&&!ok){why("press "+p.action()+" undone",s,now);undo(p,s);undone++;answer=new Answer(p.action(),-1);}
                else if(!here&&ok){why("press "+p.action()+" taken up",s,now);adopt(p,s);adopted++;answer=new Answer(-1,p.action());}
            }
        }
        check(now);
        return answer;
    }
    private static boolean before(int a,int b){return ((b-a)&0xffff)!=0&&((b-a)&0xffff)<0x8000;}

    /** A dash or evasive begun here and not on the server: undone. */
    private void undo(Pending p,Told s){
        switch(p.action()){
            case EngineNet.DASH->{shadow.dashStart=-1000;shadow.dashReady=s.dashReady();}
            case EngineNet.EVADE->{shadow.evadeStart=-1000;shadow.evadeReady=s.evadeReady();}
            default->{}
        }
    }
    /** A dash or evasive begun on the server and not here (this client did not know enough): taken up as the server has it. */
    private void adopt(Pending p,Told s){
        switch(p.action()){
            case EngineNet.DASH->{shadow.dashStart=s.dashStart();shadow.dashForward=s.dashForward();shadow.dashSide=s.dashSide();shadow.dashReady=s.dashReady();}
            case EngineNet.EVADE->{shadow.evadeStart=s.evadeStart();shadow.evadeForward=s.evadeForward();shadow.evadeSide=s.evadeSide();shadow.evadeReady=s.evadeReady();}
            default->{}
        }
    }

    /**
     * The punches as the server last told them against the prediction at this client's time {@code now} (each tick and
     * as the server's word comes), once no press of the attack key is unanswered. What holds the player (a stagger, an
     * incapacitation) stops a punch at once by the server's word; this is for the rest (see the class).
     * <p>
     * The server's last word shows the punch it was on as long ago as the round trip, which may be a punch or two before
     * the one under way here: so its punch is looked up among those drawn here lately ({@link #since}), each where the
     * server should have started it (this client's start and {@link #offset}).
     */
    public void check(long now){
        note();
        var s=told;
        if(s==null||apart)return;
        // (a punch broken off here is still under way in the server's word from before it)
        if(shadow.attack<=0&&now<broken+HEEDLESS)return;
        // what this client drew that the server has not is taken back only once every press of the attack key is
        // answered and none for a while (a held key's next press may yet bring it); what the server has that this
        // client has not is taken up at once
        boolean calm=!pressing()&&now>=answeredAt+GRACE;
        int mine=shadow.attack;
        if(s.attack()>0){serverNumber=s.attack();serverStart=s.attackStart();}
        if(s.attack()>0){
            int k=since(s.attack(),s.attackStart());
            if(k==0){
                // the server is on the last punch drawn here
                if(mine>0){
                    // its press kept for the next as the server has it
                    if(s.queued()&&!shadow.queued&&mine<Moves.BARE.size()){why("kept as there",s,now);shadow.queued=true;adopted++;}
                    else if(!s.queued()&&shadow.queued&&calm){why("not kept as there",s,now);shadow.queued=false;undone++;}
                }else if(s.queued()&&s.attack()<Moves.BARE.size()){
                    // over here with no press kept, kept there: the next punch here, from where it begins there
                    why("next begun as there",s,now);begin(next(s.attack()),here(s.attackStart()+CombatState.DURATION[s.attack()]),false);adopted++;
                }
                return;
            }
            if(k>0){
                // the server is behind on a punch drawn here: those drawn since come there too only if it keeps a press
                if(!s.queued()&&mine>0&&calm){why("stopped, behind there by "+k,s,now);stop(s,k);undone++;}
                return;
            }
            // the next punch here, from a press kept: this client begins it on its own tick (the server's clock may run
            // ahead of this one, its word on the punch coming the tick before)
            long at=here(s.attackStart());
            if(mine>0&&shadow.queued&&s.attack()==next(mine)&&at>=shadow.attackStart+CombatState.DURATION[mine]-AHEAD)return;
            // a punch this client never drew: from where the server began it, if it is not over here yet
            if(at+CombatState.DURATION[s.attack()]>now){why("never drawn here",s,now);begin(s.attack(),at,s.queued());adopted++;}
            return;
        }
        // the server on no punch, every press long answered: the punch under way here is not coming, unless the server
        // has thrown it already (its clock running ahead of this one, its punch over a tick sooner)
        if(mine>0&&calm&&!(serverNumber==mine&&Math.abs(here(serverStart)-shadow.attackStart)<=AHEAD)){why("stopped, none there",s,now);stop(s,0);undone++;}
    }
    /** A server's tick on this client's clock: as far ahead as the server starts what this client started ({@link #offset}). */
    private long here(long tick){return offset==Long.MIN_VALUE?tick:tick-offset;}
    /** A punch here as the server has it: {@code number} from {@code start} (this client's clock), a press kept or not. */
    private void begin(int number,long start,boolean queued){
        shadow.attack=shadow.combo=number;shadow.attackStart=shadow.startPressed=start;shadow.hitDone=true;shadow.queued=queued;shadow.queuedFresh=false;
        shadow.comboUntil=Moves.BARE.until(number,start);
        record(number,start);
    }
    /**
     * The punch under way here stops: the server is on the punch drawn here {@code k} punches before it (0: on none),
     * and those drawn since never came there, so they are forgotten. The combo goes on as the server's: from its punch,
     * until its combo runs out on this client's clock (the next press starts the punch after it, as there), or from the
     * last punch drawn here that is left if the server is on none.
     */
    private void stop(Told s,int k){
        shadow.attack=0;shadow.queued=false;shadow.hitDone=true;
        int gone=Math.min(Math.max(k,1),kept);drawn-=gone;kept-=gone;
        if(s.attack()>0){shadow.combo=s.attack();shadow.comboUntil=Moves.BARE.until(s.attack(),here(s.attackStart()));}
        else if(kept>0){int i=(drawn-1)&7;shadow.combo=drawnNumber[i];shadow.comboUntil=Moves.BARE.until(drawnNumber[i],drawnStart[i]);}
        else shadow.combo=0;
    }

    /** The punches drawn here lately, newest last: number and start (this client's clock). */
    private final int[] drawnNumber=new int[8];private final long[] drawnStart=new long[8];
    private int drawn,kept;
    /** The punch under way here, once. */
    private void note(){
        if(shadow.attack<=0)return;
        int i=(drawn-1)&7;
        if(kept>0&&drawnNumber[i]==shadow.attack&&drawnStart[i]==shadow.attackStart)return;
        record(shadow.attack,shadow.attackStart);
    }
    private void record(int number,long start){int i=drawn&7;drawnNumber[i]=number;drawnStart[i]=start;drawn++;kept=Math.min(kept+1,8);}
    /**
     * How many punches have been drawn here since the server's punch {@code number} started at {@code start} (its clock):
     * 0 if it is the last drawn, -1 if none drawn here is it. The server starts a punch this client drew about
     * {@link #offset} after; later where it took a press a tick late or not at all and began it with the next, sooner
     * where it took a press a tick late that this client did nothing with (its punch before was over there, not here)
     * and this client began it with the next: so it is the latest punch with the number drawn here from {@link #BEHIND}
     * ticks before to {@link #AHEAD} ticks after where the server's start falls on this client's clock. The same number comes round
     * again no sooner than its length and the combo's reset later (a chain, or a combo that ran out), so no other is
     * that near.
     */
    private int since(int number,long start){
        long at=here(start);
        for(int k=0;k<kept;k++){
            int i=(drawn-1-k)&7;
            if(drawnNumber[i]==number&&drawnStart[i]<=at+AHEAD&&drawnStart[i]>=at-BEHIND)return k;
        }
        return -1;
    }
    /** How far (ticks, this client's clock) the server may start a punch drawn here before ({@link #AHEAD}) or after ({@link #BEHIND}) it was drawn. */
    static final int AHEAD=5,BEHIND=20;
    private static int next(int attack){return attack>=Moves.BARE.size()?1:attack+1;}
    private static int previous(int attack){return attack<=1?Moves.BARE.size():attack-1;}
}
