package dev.sangwoo.celestialfall.isosang;

import static dev.sangwoo.celestialfall.isosang.IsosangRules.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.SwingPrediction;
import dev.sangwoo.celestialfall.engine.Swings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.LongPredicate;
import org.junit.jupiter.api.Test;

/**
 * (2.160.0) Lee So-sang's line's skills on her sword's machine (IsosangSwings): E, R (kept while a hit holds her, begun
 * by the machine's own turn, its hold its own), H and G cutting it. The machine and the server's way with it now
 * (IsosangAttack: empowerAt, sweepAt, formationAt, the own turn, a struck user) against 2.159.0's server (IsosangAttack
 * and IsosangSwings as they were, copied here: R and its hold were the server's own then), tick for tick, presses as
 * they come; and, her presses on the way, her client's machine (its prediction) against the server counting them as she
 * made them (engine.Swings.at, a hit her machine began by itself giving way to a line skill pressed before it:
 * IsosangAttack.line): nothing undone here, nothing taken up, the same swings.
 */
class IsosangSkillsTest {
    /** 2.159.0's IsosangSwings, as it was. */
    static class Old extends Swings.Combo {
    
        public boolean charged,restart,empowered;
        public long free=Long.MIN_VALUE;
        public long spentAt=-1;
        public static Old predicting(){
            return new Old(){
                @Override public long settle(long t){long rest=super.settle(t);if(spentAt>=0){spentAt=-1;spend();}return rest;}
            };
        }
        public void empower(){charged=restart=true;queued=false;ready=0;}
        public void spend(){charged=restart=false;}
        long mayHit(int combo,long start){
            if(!valid(combo))return Long.MIN_VALUE;
            if(position(combo)<4)return nextAt(combo,start);
            return start+(restart?HOLD[combo]:LENGTH[combo]);
        }
        public long may(){return Math.max(free,mayHit(combo,start));}
        @Override public long settle(long t){
            long rest=broken(combo,start,t);
            if(rest>=0){
                boolean spent=empowered;
                combo=0;queued=false;
                if(!restart&&!noCooldown)ready=Math.max(ready,rest);
                if(spent){empowered=false;spentAt=rest-REST;}
            }
            if(position(combo)==4&&t>=ready&&t>=start+LENGTH[combo]){combo=0;empowered=false;}
            return rest;
        }
        @Override public int press(long t){
            if(t<ready&&!noCooldown)return Swings.NOTHING;
            if(t<free){if(free-t<=BUFFER)queued=true;return queued?Swings.KEPT:Swings.NOTHING;}
            long may=may();
            if(t<may){
                if(position(combo)<4||restart){if(may-t<=BUFFER)queued=true;return queued?Swings.KEPT:Swings.NOTHING;}
                return Swings.NOTHING;
            }
            begin(t);
            return Swings.STARTED;
        }
        @Override public void begin(long t){
            combo=restart?kind(1,charged):IsosangRules.next(combo,charged&&empowered);empowered=charged;restart=false;
            start=t;queued=false;
            if(position(combo)==4)ready=noCooldown?t:rested(combo,t);
            if(combo==THRUST)charged=false;
        }
        @Override public long due(){return queued?may():Long.MAX_VALUE;}
        @Override public boolean open(long now){
            int at=position(combo);
            return valid(combo)&&(flying(now)||queued||at>=1&&at<4&&broken(combo,start,now-Swings.SLACK)<0)||restart||free>now-Swings.SLACK;
        }
        public boolean flying(long now){return valid(combo)&&now-start<LENGTH[combo];}
        public boolean stop(long now){
            boolean moving=flying(now),open=position(combo)>=1&&position(combo)<4&&broken(combo,start,now)<0;
            if(!moving&&!open&&!queued)return false;
            queued=false;combo=0;empowered=false;
            if(!noCooldown)ready=Math.max(ready,now+REST);
            return true;
        }
        @Override public int next(int swing){return restart?kind(1,charged):IsosangRules.next(swing,charged&&empowered);}
        @Override public long mayAfter(int swing,long start){return Math.max(free,mayHit(swing,start));}
        @Override public int length(int swing){return valid(swing)?LENGTH[swing]:0;}
        @Override public void take(int swing,long start,boolean queued,long ready){
            boolean was=empowered;
            super.take(swing,start,queued,ready);
            if(swing==THROWS){charged=true;empowered=true;restart=false;}
            else if(swing==THRUST){charged=false;empowered=true;restart=false;}
            else if(swing==1||swing==4){charged=false;empowered=false;restart=false;}
            else if(swing>=2&&swing<=3)restart=false;
            else if(swing==0){if(was)charged=false;empowered=false;}
        }
    }
    private static final int SETTLE=Swings.SLACK/2;

    /** 2.159.0's server (IsosangAttack then): its R, E and H as a press came; no world (their user always free). */
    static final class OldServer {
        final Old m=new Old();boolean nocd;
        long sweepStart;boolean sweepOn,released;long rReady;boolean rQueued,rHeld;long eReady;
        final StringBuilder log=new StringBuilder();
        void ready(){m.noCooldown=nocd;m.free=sweepOn&&!released?sweepStart+HOLD[SWEEP]:Long.MIN_VALUE;}
        void spend(long at){if(!m.charged)return;m.charged=m.restart=false;eReady=nocd?0:at+E_COOLDOWN;}
        void rested(){if(m.spentAt>=0){long at=m.spentAt;m.spentAt=-1;spend(at);}}
        void settle(long now){ready();if(m.settle(now)>=0)rested();}
        boolean sweeping(long now){return sweepOn&&now-sweepStart<LENGTH[SWEEP];}
        boolean sweepHolds(long now){return sweepOn&&!released&&now>=sweepStart&&now<sweepStart+HOLD[SWEEP];}
        void began(){if(m.combo==THRUST)eReady=nocd?0:m.start+LENGTH[THRUST]+E_COOLDOWN;log.append(m.combo).append('@').append(m.start).append(' ');}
        boolean press(long now){settle(now);ready();return m.pressed(now,-1,this::rested,this::began)!=Swings.NOTHING;}
        boolean empower(long now){
            settle(now);
            if(m.charged||m.empowered&&valid(m.combo)&&now<m.start+LENGTH[m.combo]||now<eReady&&!nocd)return false;
            m.empower();log.append("E@").append(now).append(' ');return true;
        }
        boolean sweep(long now,boolean held){
            settle(now);
            if(sweeping(now)||now<rReady&&!nocd)return false;
            if(holding(m.combo,m.start,now)){long free=m.start+HOLD[m.combo];if(free-now<=BUFFER){rQueued=true;rHeld=held;return true;}return false;}
            unleash(now,held);return true;
        }
        void unleash(long now,boolean held){
            rQueued=false;rHeld=false;m.queued=false;boolean spent=m.empowered;m.combo=0;m.empowered=false;if(spent)spend(now);
            sweepStart=now;sweepOn=true;released=false;rReady=nocd?0:now+LENGTH[SWEEP]+R_COOLDOWN;
            log.append(held?"Rh@":"R@").append(now).append(' ');
        }
        void release(long now){
            if(!sweepOn||released||now-sweepStart>=LENGTH[SWEEP])return;
            boolean turning=(now-sweepStart)/20.0>=SWEEP_START;released=true;
            if(!turning){sweepOn=false;if(!nocd)rReady=now+R_COOLDOWN;}
        }
        boolean formation(long now){
            settle(now);
            if(holding(m.combo,m.start,now)||sweepHolds(now))return false;
            m.queued=false;rQueued=false;boolean spent=m.empowered;m.combo=0;m.empowered=false;if(spent)spend(now);
            log.append("H@").append(now).append(' ');return true;
        }
        void stop(long now){
            boolean empowered=m.empowered,thrust=m.combo==THRUST&&m.flying(now);ready();
            if(!m.stop(now))return;
            if(!nocd&&thrust)eReady=Math.min(eReady,now+E_COOLDOWN);
            if(empowered)spend(now);
        }
        void tick(long now,boolean held){
            if(sweepOn&&now-sweepStart>=LENGTH[SWEEP])sweepOn=false;
            if(held){stop(now);release(now);rQueued=false;return;}
            settle(now-SETTLE);
            if(rQueued&&!holding(m.combo,m.start,now)){if(!sweeping(now))unleash(now,rHeld);else rQueued=false;}
            ready();
            if(m.due()<=now){m.able=true;if(m.startKept(now)>0)began();}
        }
    }

    /** The server now (IsosangAttack's way with the machine), its words told ({@link #told}: kind, number, start). */
    static class NewServer {
        final IsosangSwings m=new IsosangSwings();boolean nocd;
        final StringBuilder log=new StringBuilder();
        IsosangSwings.Saved undo;int undoCombo;long undoStart;
        void told(int kind,int number,long start){}
        void ready(){m.noCooldown=nocd;}
        void spend(long at){if(!m.charged)return;m.charged=m.restart=false;m.eReady=nocd?0:at+E_COOLDOWN;}
        void rested(){if(m.spentAt>=0){long at=m.spentAt;m.spentAt=-1;spend(at);}told(RESTS,0,0);}
        void settle(long t){ready();if(m.settle(t)>=0)rested();}
        void began(){
            if(m.combo==THRUST)m.eReady=nocd?0:m.start+LENGTH[THRUST]+E_COOLDOWN;
            log.append(m.combo).append('@').append(m.start).append(' ');told(HIT,m.combo,m.start);
        }
        void unleashed(boolean spent){
            undo=null;if(spent)spend(m.start);
            log.append(m.rHeld?"Rh@":"R@").append(m.start).append(' ');told(HIT,SWEEP,m.start);
        }
        boolean press(long now,long t){
            settle(now);ready();boolean spent=m.empowered;
            return m.pressed(t,-1,this::rested,()->{undo=null;if(m.combo==SWEEP)unleashed(spent);else began();})!=Swings.NOTHING;
        }
        boolean empower(long t){
            settle(t);if(!m.mayEmpower(t))return false;
            m.empower();log.append("E@").append(t).append(' ');told(EMPOWERED,0,t);return true;
        }
        boolean sweep(long t,boolean held){
            settle(t);m.rAble=true;m.rAsk=held;boolean spent=m.empowered;
            int did=m.requestSkill(t,SkillKeys.R);
            if(did==Swings.STARTED)unleashed(spent);
            return did!=Swings.NOTHING;
        }
        boolean formation(long t){
            settle(t);
            if(holding(m.combo,m.start,t)||m.sweepHolds(t))return false;
            boolean spent=m.cut(t);undo=null;if(spent)spend(t);
            log.append("H@").append(t).append(' ');told(CUT,0,t);return true;
        }
        void stop(long now){
            boolean empowered=m.empowered,thrust=m.combo==THRUST&&m.flying(now);ready();
            if(!m.stop(now))return;
            undo=null;
            if(!nocd&&thrust)m.eReady=Math.min(m.eReady,now+E_COOLDOWN);
            if(empowered)spend(now);
            told(STOPPED,0,now);
        }
        void struck(long now){stop(now);m.noCooldown=nocd;m.releaseSweep(now);m.rKept=false;}
        void tick(long now,boolean held){
            if(held){struck(now);return;}
            settle(now-SETTLE);
            ready();
            if(m.due()<=now){
                m.able=true;var before=m.save();boolean spent=m.empowered;
                if(m.startKept(now)>0){
                    if(m.combo==SWEEP)unleashed(spent);
                    else{began();if(valid(m.combo)){undo=before;undoCombo=m.combo;undoStart=m.start;}}
                }
            }
        }
        /** IsosangAttack.line: a line skill counted at {@code t} ({@code landed}: a blow of the hit on has landed by now). */
        boolean line(long t,long now,boolean landed,LongPredicate skill){
            if(undo!=null&&valid(m.combo)&&m.combo==undoCombo&&m.start==undoStart&&!landed&&t<m.start&&m.start<=now){
                var was=m.save();var u=undo;int combo=undoCombo;long start=undoStart;
                m.load(u);
                if(skill.test(t)){undo=null;told(GAVE_WAY,combo,start);return true;}
                m.load(was);
            }
            t=Math.max(t,Math.min(m.start,now));
            // its own turn at t first, as her client's
            settle(t);
            if(m.due()<=t){m.able=true;boolean spent=m.empowered;if(m.startKept(t)>0){undo=null;if(m.combo==SWEEP)unleashed(spent);else began();}}
            return skill.test(t);
        }
    }
    static final int HIT=1,RESTS=2,STOPPED=3,EMPOWERED=4,CUT=5,GAVE_WAY=6,ANSWER=0;

    static long focus=-1;
    private static String tail(String s){
        if(focus<0)return s.substring(0,Math.min(s.length(),420));
        var b=new StringBuilder();
        for(var w:s.split(" ")){int at=w.indexOf('@');if(at<0)continue;try{long t=Long.parseLong(w.substring(at+1).replace("x",""));if(t>=focus-70&&t<=focus+15)b.append(w).append(' ');}catch(Exception e){}}
        return b.toString();
    }
    private static String st(OldServer a){var m=a.m;String l=a.log.toString();return l.substring(Math.max(0,l.length()-60))+" c"+m.combo+"@"+m.start+" q"+m.queued+" r"+m.ready+" f"+m.free+" rq"+a.rQueued+" ch"+m.charged+m.restart+m.empowered;}
    private static String st(NewServer b){var m=b.m;String l=b.log.toString();return l.substring(Math.max(0,l.length()-60))+" c"+m.combo+"@"+m.start+" q"+m.queued+" r"+m.ready+" f"+m.free+" rq"+m.rKept+" ch"+m.charged+m.restart+m.empowered;}
    private static void same(OldServer a,NewServer b,String where){
        var o=a.m;var n=b.m;
        assertEquals(a.log.toString(),b.log.toString(),where+": what began");
        int nc=n.combo==SWEEP?0:n.combo;
        assertEquals(o.combo,nc,where+": the hit on");
        if(valid(o.combo))assertEquals(o.start,n.start,where+": its start");
        assertEquals(o.queued,n.queued,where+": a press kept");
        assertEquals(o.ready,n.ready,where+": the rest");
        assertEquals(o.charged,n.charged,where+": charged");assertEquals(o.restart,n.restart,where+": restart");assertEquals(o.empowered,n.empowered,where+": empowered");
        assertEquals(a.eReady,n.eReady,where+": E ready");assertEquals(a.rReady,n.rReady,where+": R ready");
        assertEquals(a.rQueued,n.rKept,where+": R kept");
        if(a.rQueued)assertEquals(a.rHeld,n.rHeld,where+": R kept held");
    }

    /** E, R (held or not), H, a struck user, presses of the attack key: the machine and the server's way now are 2.159.0's server's, tick for tick. */
    @Test void herLinesSkillsAreAsTheServerHadThemTickForTick(){
        for(int run=0;run<400;run++){
            var random=new Random(2160L*7919+run);
            var a=new OldServer();var b=new NewServer();a.nocd=b.nocd=run%3==0;
            long heldUntil=-1;
            for(long now=0;now<1600;now++){
                String where="run "+run+" tick "+now+" old["+st(a)+"] new["+st(b)+"]";
                boolean held=now<heldUntil;
                // (nothing pressed at the very tick R kept lets go there: 2.159.0's server took a press then before R began,
                // the machine now as her client does, its own turn first: R begun, the press after it)
                boolean rFires=a.rQueued&&!holding(a.m.combo,a.m.start,now),due=a.m.due()<=now;
                if(!held&&!rFires){
                    // what a player does: the attack key often, E, R and H now and then (as they come there)
                    // (a press that comes as the hit lets go of her with R kept: R drops it either way; 2.159.0's server took it
                    // first, the machine now as her client does: its own turn, R begun, before the press, NOTHING)
                    if(random.nextInt(3)==0)assertEquals(a.press(now),b.press(now,now),where+": a press");
                    // (a line skill pressed at the very tick a press kept there comes due: the machine now begins its hit first, as
                    // her client does, then takes the key; 2.159.0's server took the key first)
                    int roll=due?99:random.nextInt(100);
                    if(roll<3)assertEquals(a.empower(now),b.empower(now),where+": E");
                    else if(roll<7){boolean h=random.nextBoolean();assertEquals(a.sweep(now,h),b.sweep(now,h),where+": R");}
                    else if(roll<8)assertEquals(a.formation(now),b.formation(now),where+": H");
                    else if(roll<9)heldUntil=now+1+random.nextInt(8);
                }
                a.tick(now,now<heldUntil);b.tick(now,now<heldUntil);
                same(a,b,where);
            }
        }
    }
    /** R's machine rules by themselves: kept while a hit holds her (BUFFER before it lets go), begun then; its hold keeps a press for its end; let go of before its sword turns it stops short. */
    @Test void rIsKeptForTheHitsLetGoAndHoldsTheNextHit(){
        var m=new IsosangSwings();
        assertEquals(Swings.STARTED,m.request(10));assertEquals(1,m.combo);
        long free=10+HOLD[1];
        m.rAsk=true;
        assertEquals(Swings.NOTHING,m.requestSkill(free-BUFFER-1,SkillKeys.R),"too early: nothing");
        assertEquals(Swings.KEPT,m.requestSkill(free-BUFFER,SkillKeys.R));assertTrue(m.rKept&&m.rHeld);
        assertEquals(SWEEP,m.keptSwing());assertEquals(free,m.keptAt());
        assertEquals(0,m.startKept(free-1));assertEquals(SWEEP,m.startKept(free));
        assertEquals(SWEEP,m.combo);assertEquals(free,m.sweepStart);assertEquals(free+HOLD[SWEEP],m.free);
        assertEquals(free+LENGTH[SWEEP]+R_COOLDOWN,m.rReady);
        // a press in its hold is kept for its end; the next hit is the first
        assertEquals(Swings.KEPT,m.request(free+HOLD[SWEEP]-2));assertEquals(free+HOLD[SWEEP],m.due());
        assertEquals(1,m.startKept(free+HOLD[SWEEP]));
        // let go of before it turns: stopped short, its cooldown from then
        var n=new IsosangSwings();n.beginSweep(100,false);
        assertTrue(n.releaseSweep(103));assertFalse(n.sweeping(104));assertEquals(103+R_COOLDOWN,n.rReady);assertEquals(Long.MIN_VALUE,n.free);
        var k=new IsosangSwings();k.beginSweep(100,false);long late=100+(long)Math.ceil(SWEEP_START*20);
        assertTrue(k.releaseSweep(late));assertTrue(k.sweeping(late+1),"after it turns it sweeps on");assertFalse(k.sweepHolds(late+1));
        // a hit begun by itself gives way to a line skill, not to another hit
        assertTrue(m.yieldsTo(2,Swings.CAST));assertTrue(m.yieldsTo(THROWS,SWEEP));assertFalse(m.yieldsTo(2,3));assertFalse(m.yieldsTo(SWEEP,Swings.CAST));
    }
    /** The id a nonce gives is the same each time, and another nonce or player gives another. */
    @Test void aCastsIdIsItsNoncesOnBothSides(){
        var who=java.util.UUID.fromString("12345678-9abc-4def-8123-456789abcdef");
        assertEquals(castId(who,42),castId(who,42));
        assertNotEquals(castId(who,42),castId(who,43));
        assertNotEquals(castId(who,42),castId(java.util.UUID.randomUUID(),42));
        assertEquals(4,castId(who,7).version());
    }

    // ---- her client and the server, her presses on the way ----

    private record Word(long at,int kind,int seq,boolean ok,Swings.Told told,int number,long start,long ready,long eReady,long rReady){}
    private record Press(long at,int seq,long made,int code,int flags){}
    static final int M1=0;

    /** The server: presses counted as she made them (engine.Attacks), her line's skills by {@link NewServer#line}. */
    static final class Server extends NewServer {
        final ArrayDeque<long[]> waiting=new ArrayDeque<>();final List<Word> out=new ArrayList<>();int lag;long now;
        final List<long[]> swings=new ArrayList<>();final StringBuilder trace=new StringBuilder();
        Swings.Told sent=Swings.Told.NONE;
        @Override void told(int kind,int number,long start){
            if(kind==HIT)swings.add(new long[]{number,start,0});
            if(kind==GAVE_WAY)for(var s:swings)if(s[0]==number&&s[1]==start)s[2]=1;
            out.add(new Word(now+lag,kind,-1,false,m.told(),number,start,m.ready,m.eReady,m.rReady));
        }
        void answer(int seq,boolean ok){out.add(new Word(now+lag,ANSWER,seq,ok,m.told(),0,0,0,m.eReady,m.rReady));sent=m.told();}
        boolean landed(){return valid(m.combo)&&now>m.start+blowAt(m.combo,0);}
        boolean act(long t,long made,int code,int flags){
            if(code==M1){
                // as IsosangAttack.press: engine.Swings.Combo.pressed, its presser's clock taken from a press that begins a swing
                settle(now);ready();boolean spent=m.empowered;
                return m.pressed(t,made,this::rested,()->{undo=null;if(m.combo==SWEEP)unleashed(spent);else began();})!=Swings.NOTHING;
            }
            if(code==SkillKeys.E)return line(t,now,landed(),this::empower);
            if(code==SkillKeys.H)return line(t,now,landed(),this::formation);
            // as IsosangAttack.sweepAt: R begun by its press takes its presser's clock
            trace.append("r").append(made).append('/').append(t).append('@').append(now).append(' ');
            return line(t,now,landed(),x->{boolean did=sweep(x,flags==SkillKeys.HOLD);trace.append("R").append(did?"+":"-").append('@').append(x).append(' ');if(did&&m.combo==SWEEP&&m.start==x){m.timed=true;m.delta=x-made;}return did;});
        }
        void came(int seq,long made,int code,int flags){
            long[] anchor=m.anchor(now);
            long t=Swings.at(now,made,anchor==null?0:anchor[0],anchor==null?-1:anchor[1]);
            if(t>now+Swings.SLACK)t=now;
            if(t>now||!waiting.isEmpty()){waiting.addLast(new long[]{seq,Math.max(t,now),made,code,flags});return;}
            boolean ok=act(t,made,code,flags);answer(seq,ok);
        }
        void turn(){
            while(!waiting.isEmpty()&&waiting.peekFirst()[1]<=now){var w=waiting.removeFirst();boolean ok=act(w[1],w[2],(int)w[3],(int)w[4]);answer((int)w[0],ok);}
            if(!m.told().equals(sent))answer(-1,false);
            tick(now,false);
        }
    }
    /** Her client: her sword's machine and its prediction (IsosangClient: the attack key and R through the machine, E charged here at once). */
    static final class Client {
        final IsosangSwings shadow=IsosangSwings.predicting();final SwingPrediction prediction;
        final List<long[]> drawn=new ArrayList<>();int seq;int eUndone;final StringBuilder keys=new StringBuilder();
        Client(){
            prediction=new SwingPrediction(shadow,new SwingPrediction.Drawer(){
                @Override public void stop(int swing,long start){for(var d:drawn)if(d[0]==swing&&d[1]==start)d[3]=1;}
                @Override public void refused(int code,int did,long at){eUndone++;}
            }).lines();
        }
        void draw(int swing,long here){prediction.boundFor(swing);drawn.add(new long[]{swing,here,Long.MIN_VALUE,0});}
        String seen="";final StringBuilder whys=new StringBuilder();
        void note(){if(!prediction.last.equals(seen)){seen=prediction.last;whys.append("[").append(seen).append("] ");}}
        void tick(long c){int begun=prediction.tick(c);if(begun>0)draw(begun,shadow.start());note();keys.append("k").append(shadow.rKept?"R":"").append(shadow.queued?"q":"").append('@').append(c).append(' ');}
        int press(long c,int code,int flags){
            tick(c);keys.append(code==M1?"m":code==SkillKeys.E?"E":code==SkillKeys.H?"H":"R").append('@').append(c).append(' ');
            if(code==M1){int did=prediction.press(c);if(did==Swings.STARTED)draw(shadow.swing(),shadow.start());prediction.sent(seq,did,c);return did;}
            if(code==SkillKeys.R){shadow.rAsk=flags==SkillKeys.HOLD;int did=prediction.pressSkill(c,SkillKeys.R);if(did==Swings.STARTED)draw(shadow.swing(),shadow.start());prediction.sent(seq,did,c,SkillKeys.R);return did;}
            // E: charged here at once (the machine's, KEPT), a hit the server begins by itself before its press comes giving
            // way to it there (IsosangClient: EngineClient.swingSkill, SwingPrediction.yielding)
            int did=prediction.pressSkill(c,code);
            if(did!=Swings.NOTHING){prediction.sent(seq,did,c,code);prediction.yielding(seq);}
            return did;
        }
        void hear(Word w,long c){hear0(w,c);note();}
        void hear0(Word w,long c){
            switch(w.kind()){
                case ANSWER->{
                    prediction.yieldAnswered(w.seq(),w.ok());
                    tick(c);prediction.answer(w.seq(),w.ok(),w.told(),c);
                }
                case HIT->{
                    long here=prediction.began(w.number(),w.start(),w.ready(),c);
                    if(here==SwingPrediction.UPCOMING||here==SwingPrediction.LEFT)return;
                    if(here!=SwingPrediction.NONE){for(var d:drawn)if(d[0]==w.number()&&d[1]==here){d[2]=w.start();return;}return;}
                    long at=prediction.here(w.start());
                    drawn.add(new long[]{w.number(),at,w.start(),0});
                    prediction.adopted(w.number(),at,false,c);
                }
                case GAVE_WAY->prediction.gaveWay(w.start());
                case RESTS->prediction.rests(w.ready(),c);
                case EMPOWERED->{if(!shadow.charged)shadow.empower();}
                default->{}
            }
            // the cooldowns as the server has them, once nothing asked of it is on its way (IsosangClient)
            if(prediction.settled())shadow.heard(prediction.here(w.eReady()),prediction.here(w.rReady()));
        }
    }
    /**
     * The attack key held and let go, E and R pressed among it as a player does (each when this client has it ready:
     * none on the edge of a cooldown), her presses {@code lag} ticks on the way (some a tick more); her clock {@code lag}
     * behind the server's.
     */
    private static Object[] exchange(Random random,int lag,boolean jitter){
        var client=new Client();var server=new Server();server.lag=lag;
        var toServer=new ArrayDeque<Press>();long arrived=0;int read=0;long last=2400;
        long nextKey=10;boolean holding=false;long holdEnd=0;
        for(long t=0;t<last+120+4*lag;t++){
            long c=t-lag;server.now=t;
            while(read<server.out.size()&&server.out.get(read).at()<=t)client.hear(server.out.get(read++),c);
            client.tick(c);
            if(t<last){
                int code=-1,flags=0;
                if(t>=nextKey){
                    if(!holding&&random.nextInt(3)==0){holding=true;holdEnd=t+4+random.nextInt(30);}
                    if(holding&&t>=holdEnd)holding=false;
                    if(holding&&(t&1)==0)code=M1;
                    else if(!holding&&random.nextInt(6)==0)code=M1;
                    int roll=random.nextInt(60);
                    var s=client.shadow;
                    if(roll==0&&s.mayEmpower(c)&&c>=s.eReady+2*lag+10)code=SkillKeys.E;
                    else if(roll==1&&!s.sweeping(c)&&c>=s.rReady+2*lag+10){code=SkillKeys.R;flags=random.nextBoolean()?SkillKeys.HOLD:SkillKeys.TAP;}
                    else if(roll==2&&random.nextInt(3)==0)code=SkillKeys.H;
                    if(!holding&&code>=0)nextKey=t+2+random.nextInt(8);
                }
                if(code>=0){
                    int seq=++client.seq&0xffff;client.seq=seq;
                    int did=client.press(c,code,flags);
                    if((code==SkillKeys.E||code==SkillKeys.H)&&did==Swings.NOTHING){client.seq--;}
                    else{
                        // (a line skill's press held up 1 to 3 ticks more on a jittery line: counted before a hit the server began by
                        // itself as it waited, the hit gives way to it there)
                        arrived=Math.max(arrived,t+lag+(jitter&&code!=M1&&code!=SkillKeys.R?1+random.nextInt(3):jitter&&random.nextInt(4)==0?1:0));
                        toServer.addLast(new Press(arrived,seq,c,code,flags));
                    }
                }
            }
            while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){var q=toServer.removeFirst();server.came(q.seq(),q.made(),q.code(),q.flags());}
            server.turn();
        }
        return new Object[]{client,server};
    }
    @Test void herLinesSkillsDrawnHereAreTheServersHoweverLateThePressesCome(){
        int gaveWay=0;
        for(int lag=0;lag<=8;lag++)for(int run=0;run<24;run++){
            var random=new Random(2160L*131+lag*1009+run);
            var sides=exchange(random,lag,run%3==0);
            var client=(Client)sides[0];var server=(Server)sides[1];
            String where="lag "+lag+" run "+run;
            focus=-1;var lastWhy=client.prediction.last;int a=lastWhy.indexOf(" at ");if(a>=0){try{focus=Long.parseLong(lastWhy.substring(a+4).split("[: ]")[0]);}catch(Exception e){}}
            var dbg0=new StringBuilder();for(var d:client.drawn)dbg0.append(d[0]).append("@").append(d[1]).append(d[3]==1?"x ":" ");
            assertEquals(0,client.prediction.undone,where+": nothing undone: "+client.prediction.last+" || "+tail(server.log.toString())+" || "+tail(server.trace.toString())+" || "+tail(dbg0.toString())+" || "+tail(client.keys.toString())+" || "+client.whys.substring(Math.max(0,client.whys.length()-500)));
            var dbg=new StringBuilder();for(var d:client.drawn)dbg.append(d[0]).append('@').append(d[1]).append(' ');
            assertEquals(0,client.prediction.adopted,where+": nothing taken up: "+client.prediction.last+" || "+tail(server.log.toString())+" || "+tail(dbg.toString())+" || "+tail(client.keys.toString()));
            assertEquals(0,client.eUndone,where+": no E or R undone");
            var mine=new StringBuilder();for(var d:client.drawn)mine.append(d[0]).append(' ');
            var there=new StringBuilder();for(var s:server.swings){if(s[2]==0)there.append(s[0]).append(' ');else gaveWay++;}
            assertEquals(there.toString(),mine.toString(),where+": the same swings ("+server.log+")");
            for(var d:client.drawn)assertEquals(0,d[3],where+": "+d[0]+"@"+d[1]+" stopped");
        }
        assertTrue(gaveWay>0,"some hit began by itself there gave way to a line skill pressed before it");
    }
}
