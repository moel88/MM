package dev.sangwoo.celestialfall.engine;

import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.isosang.IsosangRules;
import dev.sangwoo.celestialfall.isosang.IsosangSwings;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import dev.sangwoo.celestialfall.stand.KagenoSwings;
import dev.sangwoo.celestialfall.stand.StandSwings;
import dev.sangwoo.celestialfall.xchara.KnifeSwings;
import dev.sangwoo.celestialfall.xchara.XCharaCombo;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/**
 * The characters' basic attacks on the combat engine (2.158.0, engine.Swings): each combo a machine both sides run, the
 * server judging every press on its presser's clock, the client predicting its own swings and holding them to the
 * server's word (SwingPrediction).
 */
class SwingsTest {
    // ───────────────────────────── the rules as they were ─────────────────────────────

    /**
     * A stand's punches as the server ran them before 2.158.0 (StarPlatinumAttack's and GoldExperienceAttack's own
     * request, tick and stop, from 2.157.0), each press counted as it came: what the machine must do the same.
     */
    private static final class Before {
        final StandSwings.Rules r;int combo;long start=-1000;boolean queued;long ready;long free;boolean able=true;
        Before(StandSwings.Rules r){this.r=r;}
        long nextAt(){return start+r.step()[combo];}
        long broken(long now){if(combo<1||combo>=4)return -1;long late=nextAt()+r.grace();return now>late?late+1+r.rest():-1;}
        void settle(long now){long rest=broken(now);if(rest>=0){combo=0;queued=false;ready=Math.max(ready,rest);}if(combo==4&&now>=ready)combo=0;}
        boolean request(long now){
            settle(now);
            if(now<ready)return false;
            if(combo>=1&&combo<4&&now<nextAt()){if(nextAt()-now<=r.buffer())queued=true;return queued;}
            if(now<free){if(free-now<=r.buffer())queued=true;return queued;}
            begin(now);return true;
        }
        void begin(long now){combo=combo>=1&&combo<4?combo+1:1;start=now;queued=false;if(combo==4)ready=now+r.length()[4]+r.rest();}
        void tick(long now){settle(now);if(queued&&now>=nextAt()&&now>=free){if(able)begin(now);else queued=false;}}
        void stop(long now){
            boolean flying=combo>=1&&now-start<r.length()[combo],open=combo>=1&&combo<4&&broken(now)<0;
            if(!flying&&!open&&!queued)return;
            queued=false;ready=Math.max(ready,now+r.rest());combo=0;
        }
        String state(){return combo+"@"+start+(queued?" kept":"")+" ready "+ready;}
    }
    private static String state(StandSwings m){return m.combo+"@"+m.start+(m.queued?" kept":"")+" ready "+m.ready;}
    private static String state(Swings.Combo m){return m.combo+"@"+m.start+(m.queued?" kept":"")+" ready "+m.ready;}

    /** X Chara's knife's hits as the server ran them before 2.158.0 (XCharaAttack's request, settle, begin, tick and stop, from 2.157.0). */
    private static final class BeforeKnife {
        int combo;long start=-1000;boolean queued;long ready;boolean able=true,plain;
        long may(){if(!XCharaCombo.valid(combo))return Long.MIN_VALUE;return XCharaCombo.last(combo)||XCharaCombo.skill(combo)?start+XCharaCombo.LENGTH[combo]:XCharaCombo.nextAt(combo,start);}
        void settle(long now){
            long rest=XCharaCombo.broken(combo,start,now);
            if(rest>=0){combo=0;queued=false;ready=Math.max(ready,rest);}
            if(XCharaCombo.last(combo)&&now>=ready&&now>=start+XCharaCombo.LENGTH[combo])combo=0;
            if(XCharaCombo.skill(combo)&&now>=start+XCharaCombo.LENGTH[combo])combo=0;
        }
        boolean request(long now){
            settle(now);
            if(now<ready)return false;
            long may=may();
            if(now<may){if(!XCharaCombo.last(combo)&&!XCharaCombo.skill(combo)){if(may-now<=XCharaCombo.BUFFER)queued=true;return queued;}return false;}
            begin(now);return true;
        }
        void begin(long now){combo=XCharaCombo.next(combo,plain);start=now;queued=false;if(XCharaCombo.last(combo))ready=XCharaCombo.rested(combo,now);}
        void tick(long now){settle(now);if(queued&&now>=may()){if(able)begin(now);else queued=false;}}
        void stop(long now){
            boolean moving=XCharaCombo.valid(combo)&&now-start<XCharaCombo.LENGTH[combo],open=XCharaCombo.valid(combo)&&!XCharaCombo.last(combo)&&!XCharaCombo.skill(combo)&&XCharaCombo.broken(combo,start,now)<0;
            if(!moving&&!open&&!queued)return;
            queued=false;combo=0;ready=Math.max(ready,now+XCharaCombo.REST);
        }
        String state(){return combo+"@"+start+(queued?" kept":"")+" ready "+ready;}
    }
    /** Lee So-sang's sword's hits and E as the server ran them before 2.158.0 (IsosangAttack's request, empower, settle, spend, begin, tick and stop, from 2.157.0; R aside). */
    private static final class BeforeSword {
        int combo;long start=-1000;boolean queued;long ready;boolean able=true;boolean charged,restart,empowered;
        long may(){
            if(!IsosangRules.valid(combo))return Long.MIN_VALUE;
            if(IsosangRules.position(combo)<4)return IsosangRules.nextAt(combo,start);
            return start+(restart?IsosangRules.HOLD[combo]:IsosangRules.LENGTH[combo]);
        }
        void settle(long now){
            long rest=IsosangRules.broken(combo,start,now);
            if(rest>=0){
                boolean spent=empowered;
                combo=0;queued=false;
                if(!restart)ready=Math.max(ready,rest);
                if(spent){empowered=false;spend();}
            }
            if(IsosangRules.position(combo)==4&&now>=ready&&now>=start+IsosangRules.LENGTH[combo]){combo=0;empowered=false;}
        }
        void spend(){if(!charged)return;charged=restart=false;}
        boolean request(long now){
            settle(now);
            if(now<ready)return false;
            long may=may();
            if(now<may){if(IsosangRules.position(combo)<4||restart){if(may-now<=IsosangRules.BUFFER)queued=true;return queued;}return false;}
            begin(now);return true;
        }
        boolean empower(long now){
            settle(now);
            if(charged||empowered&&IsosangRules.valid(combo)&&now<start+IsosangRules.LENGTH[combo])return false;
            charged=restart=true;queued=false;ready=0;return true;
        }
        void begin(long now){
            combo=restart?IsosangRules.kind(1,charged):IsosangRules.next(combo,charged&&empowered);empowered=charged;restart=false;
            start=now;queued=false;
            if(IsosangRules.position(combo)==4)ready=IsosangRules.rested(combo,now);
            if(combo==IsosangRules.THRUST)charged=false;
        }
        void tick(long now){settle(now);if(queued&&now>=may()){if(able)begin(now);else queued=false;}}
        void stop(long now){
            boolean moving=IsosangRules.valid(combo)&&now-start<IsosangRules.LENGTH[combo],open=IsosangRules.position(combo)>=1&&IsosangRules.position(combo)<4&&IsosangRules.broken(combo,start,now)<0;
            if(!moving&&!open&&!queued)return;
            boolean was=empowered;
            queued=false;combo=0;empowered=false;ready=Math.max(ready,now+IsosangRules.REST);
            if(was)spend();
        }
        String state(){return combo+"@"+start+(queued?" kept":"")+" ready "+ready+(charged?" charged":"")+(restart?" restart":"")+(empowered?" empowered":"");}
    }
    private static String state(IsosangSwings m){return state((Swings.Combo)m)+(m.charged?" charged":"")+(m.restart?" restart":"")+(m.empowered?" empowered":"");}
    /** As the server runs the sword's machine (IsosangAttack): E spent as the empowered combo breaks (rested), or stops. */
    private static void spent(IsosangSwings m){if(m.spentAt>=0){m.spentAt=-1;m.spend();}}
    /** Kageno's sword as the server ran it before 2.158.0 (KagenoManager's begin, breakCombo and its cast's stop, from 2.157.0). */
    private static final class BeforeKageno {
        int combo;long last=-1000;long ready;long castStart=-1000;boolean castOn;
        /** Its M1 cast holds the input M1_STEP ticks (inputEnd), while it is there. */
        boolean busy(long now){return castOn&&now-castStart<KagenoRules.inputEnd(KagenoRules.M1);}
        void breakCombo(long now){long rest=KagenoRules.m1Broken(combo,last,now);if(rest<0)return;combo=0;ready=Math.max(ready,rest);}
        boolean begin(long now){
            if(busy(now))return false;
            breakCombo(now);
            if(now<ready)return false;
            combo=now-last>KagenoRules.M1_WINDOW||combo>=4?1:combo+1;last=now;
            castStart=now;castOn=true;ready=KagenoRules.readyAfter(KagenoRules.M1,combo,now);
            return true;
        }
        void tick(long now){breakCombo(now);if(castOn&&now-castStart>=KagenoRules.DURATION[KagenoRules.M1])castOn=false;}
        void stop(long now){
            if(!castOn)return;castOn=false;
            long planned=KagenoRules.readyAfter(KagenoRules.M1,combo,castStart),due=KagenoRules.readyAt(KagenoRules.M1,combo,castStart,now);
            if(due<planned&&ready==planned)ready=due;
        }
        String state(){return combo+"@"+last+" ready "+ready;}
    }
    private static String stateKageno(KagenoSwings m){return m.combo+"@"+m.start+" ready "+m.ready;}

    @Test void theMachineIsThePunchesAsTheyWereTickForTick(){
        for(var rules:List.of(StandSwings.STAR,StandSwings.GOLD))for(int run=0;run<300;run++){
            var random=new Random(2158L*31+run);
            var before=new Before(rules);var m=new StandSwings(rules);
            // the rush over at some tick (its fists back then), a stretch where its user is not free, a blow now and then
            long free=random.nextInt(3)==0?20+random.nextInt(200):0;before.free=m.free=free;
            long busyFrom=random.nextInt(400),busyTo=busyFrom+random.nextInt(30);
            int every=1+random.nextInt(8);
            for(long now=0;now<500;now++){
                boolean able=now<busyFrom||now>=busyTo;before.able=m.able=able;
                if(able&&random.nextInt(every)==0){
                    boolean a=before.request(now);int did=m.request(now);
                    assertEquals(a,did!=Swings.NOTHING,"run "+run+" at "+now+": the press "+state(m)+" / "+before.state());
                    assertEquals(before.state(),state(m),"run "+run+" pressed at "+now);
                }
                before.tick(now);m.tick(now);
                assertEquals(before.state(),state(m),"run "+run+" at "+now);
                if(random.nextInt(97)==0){before.stop(now);m.stop(now,false);assertEquals(before.state(),state(m),"run "+run+" stopped at "+now);}
            }
        }
    }
    @Test void theKnifeIsItsHitsAsTheyWereTickForTick(){
        for(int run=0;run<300;run++){
            var random=new Random(2158L*37+run);
            var before=new BeforeKnife();var m=new KnifeSwings();
            long busyFrom=random.nextInt(400),busyTo=busyFrom+random.nextInt(30);
            int every=1+random.nextInt(8);
            for(long now=0;now<500;now++){
                // the hack switched on and off now and then (whether a hit is plain is as it begins)
                if(random.nextInt(60)==0){before.plain=!before.plain;}
                m.plain=before.plain;
                boolean able=now<busyFrom||now>=busyTo;before.able=m.able=able;
                if(able&&random.nextInt(every)==0){
                    boolean a=before.request(now);int did=m.request(now);
                    assertEquals(a,did!=Swings.NOTHING,"run "+run+" at "+now+": the press "+state(m)+" / "+before.state());
                    assertEquals(before.state(),state(m),"run "+run+" pressed at "+now);
                }
                before.tick(now);m.tick(now);
                assertEquals(before.state(),state(m),"run "+run+" at "+now);
                if(random.nextInt(97)==0){before.stop(now);m.stop(now);assertEquals(before.state(),state(m),"run "+run+" stopped at "+now);}
            }
        }
    }
    @Test void theSwordIsItsHitsAndEAsTheyWereTickForTick(){
        for(int run=0;run<300;run++){
            var random=new Random(2158L*41+run);
            var before=new BeforeSword();var m=new IsosangSwings();
            long busyFrom=random.nextInt(400),busyTo=busyFrom+random.nextInt(30);
            int every=1+random.nextInt(8);
            for(long now=0;now<600;now++){
                boolean able=now<busyFrom||now>=busyTo;before.able=m.able=able;
                if(able&&random.nextInt(every)==0){
                    boolean a=before.request(now);
                    m.settle(now);spent(m);int did=m.press(now);
                    assertEquals(a,did!=Swings.NOTHING,"run "+run+" at "+now+": the press "+state(m)+" / "+before.state());
                    assertEquals(before.state(),state(m),"run "+run+" pressed at "+now);
                }
                // E now and then (as the server takes it: not while it holds one, nor through an empowered hit's motion)
                if(able&&random.nextInt(70)==0){
                    boolean a=before.empower(now);
                    m.settle(now);spent(m);
                    boolean b=!(m.charged||m.empowered&&IsosangRules.valid(m.combo)&&now<m.start+IsosangRules.LENGTH[m.combo]);
                    if(b)m.empower();
                    assertEquals(a,b,"run "+run+" E at "+now);
                    assertEquals(before.state(),state(m),"run "+run+" E at "+now);
                }
                before.tick(now);m.settle(now);spent(m);m.startKept(now);
                assertEquals(before.state(),state(m),"run "+run+" at "+now);
                if(random.nextInt(97)==0){
                    before.stop(now);boolean was=m.empowered;if(m.stop(now)&&was)m.spend();
                    assertEquals(before.state(),state(m),"run "+run+" stopped at "+now);
                }
            }
        }
    }
    @Test void kagenosSwordIsItsHitsAsTheyWereTickForTick(){
        for(int run=0;run<300;run++){
            var random=new Random(2158L*43+run);
            var before=new BeforeKageno();var m=new KagenoSwings();
            int every=1+random.nextInt(10);
            for(long now=0;now<600;now++){
                if(random.nextInt(every)==0){
                    boolean a=before.begin(now);int did=m.request(now);
                    assertEquals(a,did==Swings.STARTED,"run "+run+" at "+now+": the press "+stateKageno(m)+" / "+before.state());
                    assertNotEquals(Swings.KEPT,did,"no press is kept");
                    assertEquals(before.state(),stateKageno(m),"run "+run+" pressed at "+now);
                }
                before.tick(now);m.tick(now);
                assertEquals(before.state(),stateKageno(m),"run "+run+" at "+now);
                if(random.nextInt(37)==0){before.stop(now);m.stop(now);assertEquals(before.state(),stateKageno(m),"run "+run+" stopped at "+now);}
            }
        }
    }
    @Test void aPressCountsAsFarAfterTheSwingsStartAsItWasMadeAfterItThere(){
        // made 3 ticks after the swing began there, it counts 3 ticks after it began here, whenever it came
        assertEquals(103,Swings.at(110,53,100,50));
        // no time, or none to go by: as it comes
        assertEquals(110,Swings.at(110,-1,100,50));
        assertEquals(110,Swings.at(110,53,100,-1));
        // made more than SLACK ticks before it came there: as it comes
        assertEquals(110,Swings.at(110,50+3-Swings.SLACK-10,100,50));
        // the stand of things a swing is judged against: as its presser saw them as it landed, the bodies drawn behind
        assertEquals(50+4-Rewind.INTERP,Swings.seen(58,50,4,true));
        assertEquals(58-Rewind.MAX,Swings.seen(58,10,4,true),"no further back than the rewind goes");
        assertEquals(58,Swings.seen(58,50,4,false),"a swing with no presser's time as things stand");
        assertEquals(58,Swings.seen(58,60,4,true),"nor ahead of now");
    }

    // ───────────────────────────── the two sides ─────────────────────────────

    /** What the server tells the client (in the order it sends): an answer, a swing begun, a rest, a stop. */
    private record Word(long at,int kind,int seq,boolean ok,Swings.Told told,int number,long start,long ready){}
    private static final int ANSWER=0,PUNCH=1,RESTS=2,STOPPED=3,EMPOWERED=4;
    /** A press on its way: when it comes, its number, when it was made there. */
    private record Press(long at,int seq,long made){}

    /**
     * A character's combo for the two sides: the server's machine and its client's (the same rules), the hit in flight
     * stopped short there, and what the server does as a combo breaks (Lee So-sang's E spent).
     */
    private record Kind(String name,Supplier<Swings.Combo> server,Supplier<Swings.Combo> client,BiPredicate<Swings.Combo,Long> stop,Consumer<Swings.Combo> rested){
        Kind(String name,Supplier<Swings.Combo> make,BiPredicate<Swings.Combo,Long> stop){this(name,make,make,stop,m->{});}
    }
    private static final Kind STAR=new Kind("star",()->new StandSwings(StandSwings.STAR),(m,now)->((StandSwings)m).stop(now,false));
    private static final Kind GOLD=new Kind("gold",()->new StandSwings(StandSwings.GOLD),(m,now)->((StandSwings)m).stop(now,false));
    private static final Kind KNIFE=new Kind("knife",KnifeSwings::new,(m,now)->((KnifeSwings)m).stop(now));
    private static final Kind SWORD=new Kind("sword",IsosangSwings::new,IsosangSwings::predicting,(m,now)->{var w=(IsosangSwings)m;boolean was=w.empowered;boolean did=w.stop(now);if(did&&was)w.spend();return did;},m->spent((IsosangSwings)m));
    private static final Kind KAGENO=new Kind("kageno",KagenoSwings::new,(m,now)->((KagenoSwings)m).stop(now));
    private static final List<Kind> KINDS=List.of(STAR,GOLD,KNIFE,SWORD,KAGENO);

    /** The server's side, as each character's server side and engine.Attacks run its combo. */
    private static final class Server {
        final Kind kind;final Swings.Combo m;final ArrayDeque<long[]> waiting=new ArrayDeque<>();final List<Word> out=new ArrayList<>();
        final StringBuilder starts=new StringBuilder();
        boolean able=true;int lag;
        Server(Kind kind){this.kind=kind;m=kind.server().get();}
        void send(long now,int kind,int seq,boolean ok,int number,long start,long ready){out.add(new Word(now+lag,kind,seq,ok,m.told(),number,start,ready));if(kind==ANSWER)sent=m.told();}
        void began(long now){starts.append(m.combo).append('@').append(m.start-m.delta).append(' ');send(now,PUNCH,-1,false,m.combo,m.start,m.ready);}
        void rested(long now){kind.rested().accept(m);send(now,RESTS,-1,false,0,0,m.ready);}
        boolean press(long now,long t,long made){
            if(!able)return false;
            return m.pressed(t,made,()->rested(now),()->began(now))!=Swings.NOTHING;
        }
        /** E, as the server takes it (IsosangAttack.empower): told to the client. */
        boolean empower(long now){
            var w=(IsosangSwings)m;
            if(w.settle(now)>=0)rested(now);
            if(w.charged||w.empowered&&IsosangRules.valid(w.combo)&&now<w.start+IsosangRules.LENGTH[w.combo])return false;
            w.empower();send(now,EMPOWERED,-1,false,0,0,0);return true;
        }
        /** A press came at {@code now} (engine.Attacks.press). */
        void came(long now,int seq,long made){
            long[] anchor=m.anchor(now);
            long t=Swings.at(now,made,anchor==null?0:anchor[0],anchor==null?-1:anchor[1]);
            if(t>now+Swings.SLACK)t=now;
            if(t>now||!waiting.isEmpty()){waiting.addLast(new long[]{seq,Math.max(t,now),made});return;}
            boolean ok=press(now,t,made);send(now,ANSWER,seq,ok,0,0,0);
        }
        /** Its tick's end: the presses that count by now (CombatManager), then the punches' own turn (StarPlatinumAttack.tick). */
        Swings.Told sent=Swings.Told.NONE;
        void tick(long now,boolean held){
            while(!waiting.isEmpty()&&waiting.peekFirst()[1]<=now){var w=waiting.removeFirst();boolean ok=press(now,w[1],w[2]);send(now,ANSWER,(int)w[0],ok,0,0,0);}
            // the swing as it has it changed with nothing told (CombatManager tells it then: the state, no press answered)
            if(!m.told().equals(sent))send(now,ANSWER,-1,false,0,0,0);
            if(held){long start=m.start;if(kind.stop().test(m,now))send(now,STOPPED,-1,false,0,start,m.ready);return;}
            if(m.settle(now-Swings.SLACK/2)>=0)rested(now);
            if(m.due()<=now){m.able=able;if(m.startKept(now)>0)began(now);}
        }
    }
    /** The client's side, as each character's client draws its own predicted swings (EngineClient sending the presses). */
    private static final class Client {
        final Swings.Combo shadow;final SwingPrediction prediction;
        /** Each swing drawn: {number, its start here, the server's start (MIN till known), stopped (1) or not}. */
        final List<long[]> drawn=new ArrayList<>();
        final StringBuilder starts=new StringBuilder();
        boolean able=true;int seq;
        Client(Kind kind){shadow=kind.client().get();prediction=new SwingPrediction(shadow,this::undo);}
        void undo(int swing,long here){for(var d:drawn)if(d[0]==swing&&d[1]==here)d[3]=1;}
        void draw(int swing,long here){
            long bound=prediction.boundFor(swing);
            drawn.add(new long[]{swing,here,bound,0});starts.append(swing).append('@').append(here).append(' ');
        }
        int press(long c){shadow.able=able;int did=able?prediction.press(c):Swings.NOTHING;if(did==Swings.STARTED)draw(shadow.swing(),shadow.start());return did;}
        void tick(long c){shadow.able=able;int begun=prediction.tick(c);if(begun>0)draw(begun,shadow.start());}
        void hear(Word w,long c){
            switch(w.kind()){
                case ANSWER->prediction.answer(w.seq(),w.ok(),w.told(),c);
                case PUNCH->{
                    long here=prediction.began(w.number(),w.start(),w.ready(),c);
                    if(here==SwingPrediction.UPCOMING)return;
                    if(here!=SwingPrediction.NONE){for(var d:drawn)if(d[0]==w.number()&&d[1]==here){d[2]=w.start();return;}return;}
                    long at=prediction.here(w.start());
                    drawn.add(new long[]{w.number(),at,w.start(),0});starts.append(w.number()).append('@').append(at).append(' ');
                    prediction.adopted(w.number(),at,false,c);
                }
                case RESTS->prediction.rests(w.ready(),c);
                // (Lee So-sang's E: as the server's word comes, IsosangClient)
                case EMPOWERED->{var s=(IsosangSwings)shadow;if(!s.charged)s.empower();}
                case STOPPED->{
                    prediction.stopped(w.ready(),c);
                    for(var d:drawn)if(d[3]==0&&(d[2]==Long.MIN_VALUE||d[2]>=w.start()))d[3]=1;
                }
                default->{}
            }
        }
    }
    /**
     * A client and a server {@code lag} ticks apart each way, the client's clock {@code lag} behind the server's (the time
     * it was told came that late), {@code jitter} holding a press up a tick more now and then (they still come in order).
     * {@code serverHeld} (server ticks from, to) holds the server's player (a blow this client has not heard of yet: the
     * punch stops, and they are not free), {@code clientBusy} (client ticks) keeps this client from swinging while the
     * server would. Returns the two sides.
     */
    private static Object[] exchange(Kind kind,long[] presses,int lag,Random jitter,long[] serverHeld,long[] clientBusy){
        return exchange(kind,presses,lag,jitter,serverHeld,null,clientBusy,null);
    }
    /**
     * As above, {@code serverBusy} (server ticks) keeping the server's player from beginning a swing without stopping
     * the one on (a guard up there); {@code empowers} (server ticks) Lee So-sang's E taken there.
     */
    private static Object[] exchange(Kind kind,long[] presses,int lag,Random jitter,long[] serverHeld,long[] serverBusy,long[] clientBusy,long[] empowers){
        var client=new Client(kind);var server=new Server(kind);server.lag=lag;int e=0;
        var toServer=new ArrayDeque<Press>();long arrived=0;int k=0;int read=0;
        long last=presses[presses.length-1];
        for(long t=0;t<last+120+4*lag;t++){
            long c=t-lag;
            // the client: what came, its tick, its keys
            while(read<server.out.size()&&server.out.get(read).at()<=t)client.hear(server.out.get(read++),c);
            client.able=clientBusy==null||c<clientBusy[0]||c>=clientBusy[1];
            client.tick(c);
            if(k<presses.length&&presses[k]==t){
                int did=client.press(c);int seq=++client.seq&0xffff;client.prediction.sent(seq,did,c);
                arrived=Math.max(arrived,t+lag+(jitter!=null&&jitter.nextInt(4)==0?1:0));
                toServer.addLast(new Press(arrived,seq,c));k++;
            }
            // the server: the presses that came, then its tick's end
            boolean held=serverHeld!=null&&t>=serverHeld[0]&&t<serverHeld[1];
            server.able=!held&&(serverBusy==null||t<serverBusy[0]||t>=serverBusy[1]);
            while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){var q=toServer.removeFirst();server.came(t,q.seq(),q.made());}
            if(empowers!=null&&e<empowers.length&&empowers[e]==t){server.empower(t);e++;}
            server.tick(t,held);
        }
        return new Object[]{client,server};
    }
    /** Presses as a player makes them: runs of a held key (a press every 2 ticks, as the client asks) and single presses here and there. */
    private static long[] presses(Random random){return presses(random,2);}
    /** The same, a held key asking every {@code every} ticks (Kageno's client asks every tick: none of its presses is kept). */
    private static long[] presses(Random random,int every){
        var list=new ArrayList<Long>();long t=10;
        while(list.size()<90){
            if(random.nextBoolean()){int n=4+random.nextInt(20);for(int i=0;i<n;i++){list.add(t);t+=every;}t+=10+random.nextInt(40);}
            else{list.add(t);t+=2+random.nextInt(14);}
        }
        long[] a=new long[list.size()];for(int i=0;i<a.length;i++)a[i]=list.get(i);return a;
    }

    @Test void theSwingsDrawnHereAreTheServersHoweverLateThePressesCome(){
        for(var kind:KINDS)for(int lag=0;lag<=8;lag++)for(int run=0;run<30;run++){
            var random=new Random(2158L*97+lag*1009+run);
            var sides=exchange(kind,presses(random,kind==KAGENO?1:2),lag,run%3==0?new Random(run*31L+lag):null,null,null);
            var client=(Client)sides[0];var server=(Server)sides[1];
            String where=kind.name()+" lag "+lag+" run "+run;
            assertTrue(client.prediction.acked>0);
            assertEquals(0,client.prediction.undone,where+": nothing undone: "+client.prediction.last);
            assertEquals(0,client.prediction.adopted,where+": nothing taken up: "+client.prediction.last);
            // the same swings, as far apart as here: each press done there as it was here
            assertEquals(server.starts.toString(),client.starts.toString(),where);
            // and every swing drawn here ran its course: none stopped
            for(var d:client.drawn)assertEquals(0,d[3],where+": "+d[0]+"@"+d[1]+" stopped");
        }
    }
    @Test void afterEHerEmpoweredComboIsTheSameOnBothSides(){
        for(int lag=0;lag<=8;lag++)for(int run=0;run<30;run++){
            // a combo, E taken there in a lull (heard here as it comes), then the empowered combo, broken or ended, and the next
            var random=new Random(2158L*131+lag*1009+run);
            var list=new ArrayList<Long>();long t=10;
            int n=2+random.nextInt(6);for(int i=0;i<n;i++){list.add(t);t+=2;}
            long empowered=t+20+random.nextInt(30);t=empowered+2*lag+2+random.nextInt(10);
            n=4+random.nextInt(16);for(int i=0;i<n;i++){list.add(t);t+=2+(random.nextInt(5)==0?random.nextInt(30):0);}
            t+=60+random.nextInt(40);n=2+random.nextInt(10);for(int i=0;i<n;i++){list.add(t);t+=2;}
            long[] presses=list.stream().mapToLong(Long::longValue).toArray();
            var sides=exchange(SWORD,presses,lag,run%3==0?new Random(run*31L+lag):null,null,null,null,new long[]{empowered+lag});
            var client=(Client)sides[0];var server=(Server)sides[1];
            String where="lag "+lag+" run "+run;
            assertTrue(server.starts.toString().contains(IsosangRules.THROWS+"@"),where+": E's three swords thrown: "+server.starts);
            assertEquals(0,client.prediction.undone,where+": nothing undone: "+client.prediction.last);
            assertEquals(0,client.prediction.adopted,where+": nothing taken up: "+client.prediction.last);
            assertEquals(server.starts.toString(),client.starts.toString(),where);
        }
    }
    @Test void aSwingTheServerNeverBeganStopsHereAndOneItBeganIsTakenUp(){
        for(int lag=1;lag<=6;lag++){
            // not free there for a moment this client knew nothing of (a guard up), as a press it kept came due: the swing
            // begun here stops once every press is long answered, and what comes after is the server's
            long[] presses={40,44};
            var sides=exchange(STAR,presses,lag,null,null,new long[]{40+lag+5,40+lag+12},null,null);
            var client=(Client)sides[0];var server=(Server)sides[1];
            assertEquals("1@"+(40-lag)+" ",server.starts.toString(),"lag "+lag+": the server threw the first punch only");
            assertTrue(client.starts.toString().startsWith("1@"+(40-lag)+" 2@"),"lag "+lag+": this client drew the second at once: "+client.starts);
            long stopped=client.drawn.stream().filter(d->d[3]==1).count();
            assertEquals(1,stopped,"lag "+lag+": the second stops here ("+client.prediction.last+")");
            // busy here and not there (this client thought its player held): the punch the server began is drawn from its word
            sides=exchange(STAR,new long[]{40},lag,null,null,new long[]{40-lag-2,40-lag+2});
            client=(Client)sides[0];server=(Server)sides[1];
            assertEquals(1,client.prediction.adopted,"lag "+lag+": taken up: "+client.prediction.last);
            assertEquals("1@-1000 ",server.starts.toString().replaceAll("@-?\\d+","@-1000"));
            assertEquals(1,client.drawn.size(),"lag "+lag);
        }
    }
    @Test void aStopThereStopsEverythingDrawnHereAndTheNextComboAgrees(){
        for(int lag=0;lag<=8;lag++){
            // the server's player struck in the middle of a held key's combo: everything this client drew past the punch
            // stopped stops, the attack rests on both sides, and the next presses begin the same punches on both
            var list=new ArrayList<Long>();for(long t=20;t<60;t+=2)list.add(t);for(long t=120;t<160;t+=2)list.add(t);
            long[] presses=list.stream().mapToLong(Long::longValue).toArray();
            var sides=exchange(STAR,presses,lag,null,new long[]{36,37},null);
            var client=(Client)sides[0];var server=(Server)sides[1];
            assertEquals(0,client.prediction.adopted,"lag "+lag+": "+client.prediction.last);
            String s=server.starts.toString(),c=client.starts.toString();
            // after the stop both sides are the same (the second combo begins on the server's and this client's clocks alike)
            String tailS=s.substring(s.lastIndexOf("1@")),tailC=c.substring(c.lastIndexOf("1@"));
            assertEquals(tailS,tailC,"lag "+lag+"\n client "+c+"\n server "+s);
            for(var d:client.drawn)if(d[1]>=120-lag)assertEquals(0,d[3],"lag "+lag+": the second combo runs its course");
        }
    }
}
