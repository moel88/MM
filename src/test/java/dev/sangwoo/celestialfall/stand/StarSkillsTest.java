package dev.sangwoo.celestialfall.stand;

import static dev.sangwoo.celestialfall.stand.StarPlatinumRules.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.SwingPrediction;
import dev.sangwoo.celestialfall.engine.Swings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * (2.159.0) Star Platinum's skills in its punches' line on the combat engine (StandSwings: the heavy punch R, the Star
 * Finger T, the beatdown G with its glow first): the machine does what the server's own code did before (StarPlatinumAttack
 * of 2.158.0: heavy, finger, beatdown and its glow's end, their presses kept until the rush's fists are back, the tick's
 * kept skills, a stop), tick for tick, the server's way and the client's (its glow its own).
 */
class StarSkillsTest {
    /** Star Platinum's punches and skills as the server ran them in 2.158.0 (its flags and its own beginSkill and stop). */
    private static final class Before {
        final StandSwings.Rules r=StandSwings.STAR;
        int combo;long start=-1000,ready,free,stoppedAt=-1000;boolean queued,able=true,nocd;
        long heavyReady,fingerReady,beatdownReady;boolean heavyQ,fingerQ,beatdownQ;int beatCd=BEATDOWN_COOLDOWN;
        long glowEnds=-1;
        long nextAt(){return start+r.step()[combo];}
        long broken(long now){if(combo<1||combo>=4)return -1;long late=nextAt()+r.grace();return now>late?late+1+r.rest():-1;}
        void settle(long now){long rest=broken(now);if(rest>=0){combo=0;queued=false;ready=Math.max(ready,rest);}if(combo==4&&now>=ready)combo=0;}
        boolean flying(long now){return combo>=1&&now-start<r.length()[combo];}
        boolean request(long now){
            settle(now);
            if(now<ready)return false;
            if(combo>=1&&combo!=4&&now<nextAt()){if(nextAt()-now<=r.buffer())queued=true;return queued;}
            if(now<free){if(free-now<=r.buffer())queued=true;return queued;}
            begin(now);return true;
        }
        void begin(long now){combo=combo>=1&&combo<4?combo+1:1;start=now;queued=false;if(combo==4)ready=now+r.length()[4]+r.rest();}
        boolean stopMachine(long now,boolean also){
            boolean f=flying(now),open=combo>=1&&combo<4&&broken(now)<0;
            if(!f&&!open&&!queued&&!also)return false;
            if(f)stoppedAt=now;
            queued=false;ready=Math.max(ready,now+r.rest());combo=0;return true;
        }
        void stop(long now){
            boolean f=flying(now);int c=combo;
            if(!stopMachine(now,heavyQ||fingerQ||beatdownQ))return;
            if(f&&c==HEAVY)heavyReady=nocd?now:heavyReady(now);
            if(f&&c==FINGER)fingerReady=nocd?now:fingerReady(now);
            if(f&&c==BEATDOWN)beatdownReady=nocd?now:now+beatCd;
            heavyQ=fingerQ=beatdownQ=false;
        }
        boolean skillFlying(long now){return skill(combo)&&now<start+LENGTH[combo];}
        boolean heavy(long now){
            if(skillFlying(now))return false;
            if(now<heavyReady&&!nocd)return false;
            if(now<free){heavyQ=true;return true;}
            beginSkill(now,HEAVY);return true;
        }
        boolean finger(long now){
            if(skillFlying(now))return false;
            if(now<fingerReady&&!nocd)return false;
            if(now<free){fingerQ=true;return true;}
            beginSkill(now,FINGER);return true;
        }
        boolean beatdownMay(long now){return !skillFlying(now)&&(now>=beatdownReady||nocd);}
        boolean beatdown(long now){if(!beatdownMay(now))return false;stop(now);glowEnds=now+StandSwings.GLOW;return true;}
        boolean glowed(long now){
            glowEnds=-1;
            if(!able||!beatdownMay(now))return false;
            if(now<free){beatdownQ=true;return true;}
            beginSkill(now,BEATDOWN);return true;
        }
        void beginSkill(long now,int skill){
            heavyQ=fingerQ=beatdownQ=false;stop(now);
            combo=skill;start=Math.max(now,stoppedAt+STOP_RETURN);queued=false;
            long end=start+LENGTH[skill];
            if(skill==HEAVY)heavyReady=nocd?now:heavyReady(end);
            else if(skill==FINGER)fingerReady=nocd?now:fingerReady(end);
            else beatdownReady=nocd?now:end+beatCd;
        }
        void tick(long now){
            settle(now);
            long due=Math.max(nextAt(),free);
            if(queued&&due<=now){if(able)begin(due);else queued=false;}
            if(heavyQ&&now>=free){heavyQ=false;if(able&&(now>=heavyReady||nocd))beginSkill(now,HEAVY);}
            if(fingerQ&&now>=free){fingerQ=false;if(able&&(now>=fingerReady||nocd))beginSkill(now,FINGER);}
            if(beatdownQ&&now>=free){beatdownQ=false;if(able&&(now>=beatdownReady||nocd))beginSkill(now,BEATDOWN);}
        }
        String state(){return combo+"@"+start+(queued?" kept":"")+" ready "+ready+" skills "+heavyReady+"/"+fingerReady+"/"+beatdownReady+(heavyQ?" R":"")+(fingerQ?" T":"")+(beatdownQ?" G":"");}
    }
    private static String state(StandSwings m){
        return m.combo+"@"+m.start+(m.queued?" kept":"")+" ready "+m.ready+" skills "+m.heavyReady+"/"+m.fingerReady+"/"+m.beatdownReady+(m.heavyKept?" R":"")+(m.fingerKept?" T":"")+(m.beatdownKept?" G":"");
    }

    /** The server's way (StarPlatinumAttack since 2.159.0): R and T by may and startSkill, G's glow CutsceneGlow's (its end calling glowed). */
    private static final class ServerWay {
        final StandSwings m=new StandSwings(StandSwings.STAR);long glowEnds=-1;
        boolean skill(long t,int skill){if(!m.may(t,skill))return false;return m.startSkill(t,skill)!=Swings.NOTHING;}
        boolean beatdown(long t){if(!m.may(t,BEATDOWN))return false;m.stopAll(t,false);glowEnds=t+StandSwings.GLOW;m.glowAt=t;m.glowAble=false;return true;}
        boolean glowed(long t){glowEnds=-1;if(!m.able||!m.may(t,BEATDOWN))return false;return m.glowed(t)!=Swings.NOTHING;}
    }

    @Test void theSkillsAreTheServersOldCodeTickForTickTheServersWayAndTheClients(){
        for(int run=0;run<400;run++){
            var random=new Random(2159L*97+run);
            var before=new Before();var server=new ServerWay();var client=new StandSwings(StandSwings.STAR);
            boolean nocd=random.nextInt(5)==0;before.nocd=server.m.skillsFree=client.skillsFree=nocd;
            // the rush's fists back at some ticks, a stretch where its user is not free, a blow now and then
            long free=0;long busyFrom=random.nextInt(500),busyTo=busyFrom+random.nextInt(40);
            int every=2+random.nextInt(10);
            for(long now=0;now<700;now++){
                if(random.nextInt(150)==0)free=now+1+random.nextInt(4);
                before.free=server.m.free=client.free=free;
                // (its user glowing may only walk: CombatManager.busy; free again as the glow ends)
                boolean free0=now<busyFrom||now>=busyTo,glowOn=before.glowEnds>=0&&now<before.glowEnds,able=free0&&!glowOn;
                before.able=server.m.able=client.able=able;client.glowAble=free0;
                // the glow over: its opening punch (the server's CutsceneGlow ends it before the punches' tick)
                if(before.glowEnds>=0&&now>=before.glowEnds){
                    boolean a=before.glowed(now),b=server.glowed(now);
                    assertEquals(a,b,"run "+run+" at "+now+": the glow's end "+before.state()+" / "+state(server.m));
                }
                // each one's own turn before the presses of its tick (the server's pressed() takes a press kept that comes due
                // first, as the client takes its own turn before its keys)
                before.tick(now);server.m.tick(now);client.tick(now);
                assertEquals(before.state(),state(server.m),"run "+run+" at "+now);
                assertEquals(before.state(),state(client),"run "+run+" here at "+now);
                int key=random.nextInt(6);
                // (G not again while it glows: CutsceneGlow takes no second glow)
                if(able&&random.nextInt(every)==0&&!(key==5&&before.glowEnds>=0)){
                    boolean a,b;int c;
                    String what;
                    if(key<=2){what="M1";a=before.request(now);b=server.m.request(now)!=Swings.NOTHING;c=client.request(now);}
                    else if(key==3){what="R";a=before.heavy(now);b=server.skill(now,HEAVY);c=client.requestSkill(now,SkillKeys.R);}
                    else if(key==4){what="T";a=before.finger(now);b=server.skill(now,FINGER);c=client.requestSkill(now,SkillKeys.T);}
                    else{
                        what="G";
                        a=before.beatdown(now);b=server.beatdown(now);c=client.requestSkill(now,SkillKeys.G);
                    }
                    assertEquals(a,b,"run "+run+" at "+now+": "+what+" "+before.state()+" / "+state(server.m));
                    assertEquals(a,c!=Swings.NOTHING,"run "+run+" at "+now+": "+what+" here "+before.state()+" / "+state(client));
                    assertEquals(before.state(),state(server.m),"run "+run+" "+what+" at "+now);
                    assertEquals(before.state(),state(client),"run "+run+" "+what+" here at "+now);
                }
                // struck: everything stops (and the glow is cut short: CutsceneGlow)
                if(random.nextInt(120)==0){
                    before.stop(now);server.m.stopAll(now,false);client.stopAll(now,false);
                    before.glowEnds=server.glowEnds=-1;client.glowAt=server.m.glowAt=-1000;
                    assertEquals(before.state(),state(server.m),"run "+run+" struck at "+now);
                    assertEquals(before.state(),state(client),"run "+run+" struck here at "+now);
                }
            }
        }
    }

    @Test void aSkillTakesOverFromThePunchInFlightOnceItIsBackInItsGuard(){
        var m=new StandSwings(StandSwings.STAR);
        assertEquals(Swings.STARTED,m.request(100));
        assertEquals(Swings.STARTED,m.requestSkill(102,SkillKeys.R));
        assertEquals(HEAVY,m.combo);
        assertEquals(102+STOP_RETURN,m.start,"the punch it stopped turns back to its guard first");
        assertEquals(1,m.gaveWay,"the jab gave way");
        assertEquals(heavyReady(102+STOP_RETURN+LENGTH[HEAVY]),m.heavyReady);
        // no other skill over it, nor itself again
        assertEquals(Swings.NOTHING,m.requestSkill(110,SkillKeys.T));
        assertEquals(Swings.NOTHING,m.requestSkill(110,SkillKeys.R));
        // the beatdown glows first: its opening punch as the glow ends, on the machine's own turn
        var g=new StandSwings(StandSwings.STAR);
        assertEquals(Swings.KEPT,g.requestSkill(200,SkillKeys.G));
        assertTrue(g.glowing(205));
        for(long t=200;t<200+StandSwings.GLOW;t++)assertEquals(0,g.tick(t));
        assertEquals(BEATDOWN,g.tick(200+StandSwings.GLOW));
        assertEquals(200+StandSwings.GLOW,g.start);
        // a skill pressed just after the rush waits for its fists
        var k=new StandSwings(StandSwings.STAR);k.free=303;
        assertEquals(Swings.KEPT,k.requestSkill(301,SkillKeys.T));
        assertEquals(0,k.tick(302));
        assertEquals(FINGER,k.tick(303));
    }

    // ───────────────────────────── the two sides, the round trip between ─────────────────────────────

    private static final int ANSWER=0,PUNCH=1,RESTS=2,STOPPED=3;
    /** What the server tells its player's client: when it comes there, what, the press answered, the swing as it has it, a punch begun or stopped, its skills' cooldowns. */
    private record Word(long at,int kind,int seq,boolean ok,Swings.Told told,int number,long start,long ready,long heavy,long finger,long beatdown,boolean gaveWay){}
    /** A press on its way: when it comes, its number, when it was made there, its key (0 the attack key). */
    private record Press(long at,int seq,long made,int code){}

    /** The server's side as StarPlatinumAttack and engine.Attacks run it since 2.159.0. */
    private static final class Server {
        final StandSwings m=new StandSwings(StandSwings.STAR);final List<Word> out=new ArrayList<>();final ArrayDeque<long[]> waiting=new ArrayDeque<>();
        final List<String> starts=new ArrayList<>();
        /** Each of {@link #starts} as it told of it (number@start, its clock), those it stopped short for a skill counted at their start, and every one it stopped short for a skill or the glow. */
        final List<String> told=new ArrayList<>();final java.util.Set<String> gaveWayAtOnce=new java.util.HashSet<>(),gaveWay=new java.util.HashSet<>();
        int lag;boolean able=true;long glowEnds=-1;boolean glowTimed;long glowDelta;boolean keptTimed;long keptDelta;Swings.Told sent=Swings.Told.NONE;
        void send(long now,int kind,int seq,boolean ok,int number,long start,boolean gave){
            out.add(new Word(now+lag,kind,seq,ok,m.told(),number,start,m.ready,m.heavyReady,m.fingerReady,m.beatdownReady,gave));
            if(kind==ANSWER)sent=m.told();
        }
        void began(long now){
            if(m.gaveWay>0){
                // (a punch stopped short for a skill counted at its very start: one the server began on its own turn before the skill's press came)
                if(m.stoppedAt==m.gaveWayStart)gaveWayAtOnce.add(m.gaveWay+"@"+m.gaveWayStart);
                gaveWay.add(m.gaveWay+"@"+m.gaveWayStart);
                send(now,STOPPED,-1,false,0,m.gaveWayStart,true);m.gaveWay=0;
            }
            starts.add(m.combo+"@"+(m.start-m.delta));told.add(m.combo+"@"+m.start);send(now,PUNCH,-1,false,m.combo,m.start,false);
        }
        void turn(long now,long t){
            if(m.settle(t)>=0)send(now,RESTS,-1,false,0,0,false);
            if(m.due()<=t){m.able=able;boolean skill=m.heavyKept||m.fingerKept||m.beatdownKept;int begun=m.startKept(t);
                if(begun>0){if(skill&&StarPlatinumRules.skill(begun)){m.timed=keptTimed;m.delta=keptDelta;}began(now);}}
        }
        boolean press(long now,long t,long made,int code){
            // (its user glowing may only walk: CombatManager.busy, until the glow's end at its tick's end)
            if(!able||glowEnds>=0)return false;
            if(code==0)return m.pressed(t,made,()->send(now,RESTS,-1,false,0,0,false),()->began(now))!=Swings.NOTHING;
            int skill=StandSwings.skillOf(code);
            if(skill==BEATDOWN){
                if(!m.may(now,BEATDOWN)||glowEnds>=0)return false;
                // (judged where its presser pressed it, as its client did)
                long at=Math.max(t,Math.min(m.start,now));
                if(at<now){turn(now,at);if(!m.may(at,BEATDOWN))return false;}
                turn(now,now);long start=m.start;int was=m.combo;boolean flew=m.flying(now);
                if(m.stopAll(now,false)){if(flew)gaveWay.add(was+"@"+start);send(now,STOPPED,-1,false,0,start,true);}
                glowEnds=now+StandSwings.GLOW;glowTimed=made>=0;glowDelta=now-made;m.glowAt=now;m.glowAble=false;return true;
            }
            t=Math.max(t,Math.min(m.start,now));
            turn(now,t);
            if(!m.may(t,skill))return false;
            int did=m.startSkill(t,skill);
            if(did==Swings.STARTED){m.timed=made>=0;m.delta=t-made;began(now);}
            else if(did==Swings.KEPT){keptTimed=made>=0;keptDelta=t-made;}
            return did!=Swings.NOTHING;
        }
        void came(long now,int seq,long made,int code){
            long[] anchor=m.anchor(now);
            long t=Swings.at(now,made,anchor==null?0:anchor[0],anchor==null?-1:anchor[1]);
            if(t>now+Swings.SLACK)t=now;
            if(t>now||!waiting.isEmpty()){waiting.addLast(new long[]{seq,Math.max(t,now),made,code});return;}
            send(now,ANSWER,seq,press(now,t,made,code),0,0,false);
        }
        void tick(long now){
            while(!waiting.isEmpty()&&waiting.peekFirst()[1]<=now){var w=waiting.removeFirst();send(now,ANSWER,(int)w[0],press(now,w[1],w[2],(int)w[3]),0,0,false);}
            if(!m.told().equals(sent))send(now,ANSWER,-1,false,0,0,false);
            // the glow over (CutsceneGlow): its opening punch
            if(glowEnds>=0&&now>=glowEnds){glowEnds=-1;if(able&&m.may(now,BEATDOWN)){int did=m.glowed(now);
                if(did==Swings.STARTED){m.timed=glowTimed;m.delta=glowDelta;began(now);}else if(did==Swings.KEPT){keptTimed=glowTimed;keptDelta=glowDelta;}}}
            if(m.settle(now-Swings.SLACK/2)>=0)send(now,RESTS,-1,false,0,0,false);
            if(m.due()<=now){m.able=able;boolean skill=m.heavyKept||m.fingerKept||m.beatdownKept;int begun=m.startKept(now);
                if(begun>0){if(skill&&StarPlatinumRules.skill(begun)){m.timed=keptTimed;m.delta=keptDelta;}began(now);}}
        }
    }
    /** Its player's client, as StandAttack predicts its punches and skills (SwingPrediction; StandSwings, its glow its own). */
    private static final class Client {
        final StandSwings shadow=new StandSwings(StandSwings.STAR);final SwingPrediction prediction;
        final List<long[]> drawn=new ArrayList<>();final List<String> starts=new ArrayList<>(),left=new ArrayList<>();int seq;
        Client(){
            prediction=new SwingPrediction(shadow,new SwingPrediction.Drawer(){
                @Override public void stop(int swing,long start){for(var d:drawn)if(d[0]==swing&&d[1]==start)d[3]=1;}
                @Override public void refused(int code,int did,long at){
                    if(code==SkillKeys.G){shadow.glowAt=-1000;shadow.beatdownKept=false;}else if(code==SkillKeys.R)shadow.heavyKept=false;else if(code==SkillKeys.T)shadow.fingerKept=false;
                }
                // (a punch left that the server kept to after all, as StandAttack.fromWord)
                @Override public void adopt(int swing,long start,long startHere){drawn.add(new long[]{swing,startHere,start,0});starts.add(swing+"@"+startHere);}
            });
        }
        void draw(int swing,long here){long bound=prediction.boundFor(swing);drawn.add(new long[]{swing,here,bound,0});starts.add(swing+"@"+here);}
        long ticked=Long.MIN_VALUE;
        // (once a tick, as SwingClient.Kind: a press takes the machine's turn first if it has not been taken)
        void tick(long c){if(c==ticked)return;ticked=c;shadow.glowAble=true;int begun=prediction.tick(c);if(begun>0)draw(begun,shadow.start());}
        int press(long c,int code){
            tick(c);
            int did=code==0?prediction.press(c):prediction.pressSkill(c,code);
            if(did==Swings.STARTED)draw(shadow.swing(),shadow.start());
            return did;
        }
        void hear(Word w,long c){
            if(w.kind()==PUNCH&&prediction.settled())shadow.heard(prediction.here(w.heavy()),prediction.here(w.finger()),prediction.here(w.beatdown()));
            switch(w.kind()){
                case ANSWER->prediction.answer(w.seq(),w.ok(),w.told(),c);
                case PUNCH->{
                    long here=prediction.began(w.number(),w.start(),w.ready(),c);
                    if(here==SwingPrediction.UPCOMING)return;
                    // (a punch a skill drawn here takes over from there: not drawn, as StandAttack)
                    if(here==SwingPrediction.LEFT){left.add(w.number()+"@"+w.start());return;}
                    if(here!=SwingPrediction.NONE){for(var d:drawn)if(d[0]==w.number()&&d[1]==here){d[2]=w.start();return;}return;}
                    long at=prediction.here(w.start());drawn.add(new long[]{w.number(),at,w.start(),0});starts.add(w.number()+"@"+at);
                    prediction.adopted(w.number(),at,false,c);
                }
                case RESTS->prediction.rests(w.ready(),c);
                case STOPPED->{
                    // (one that gave way to a skill: this client began that itself; one left here is over there)
                    if(w.gaveWay()){prediction.gaveWay(w.start());return;}
                    prediction.stopped(w.ready(),c);shadow.heavyKept=shadow.fingerKept=shadow.beatdownKept=false;
                }
                default->{}
            }
        }
    }
    /**
     * A client and its server {@code lag} ticks apart each way, a press held up a tick more now and then; {@code keys} 0
     * the attack key, else a skill key. The client's world clock is {@code skew} ticks behind what the line alone makes
     * it (the multiplayer check of 2.159.0: a client a tick behind heard of the beatdown's opening punch before its own
     * turn had begun it), and its machine takes its turn before it hears the server's word (EngineClient.server).
     */
    private static Object[] exchange(long[] presses,int[] keys,int lag,Random jitter){return exchange(presses,keys,lag,0,jitter);}
    private static Object[] exchange(long[] presses,int[] keys,int lag,int skew,Random jitter){return exchange(presses,keys,lag,skew,jitter,null,new Client(),new Server());}
    /** The same, press {@code k} held up {@code late[k]} ticks more on its way (null: none), between {@code client} and {@code server}. */
    private static Object[] exchange(long[] presses,int[] keys,int lag,int skew,Random jitter,int[] late,Client client,Server server){
        server.lag=lag;
        var toServer=new ArrayDeque<Press>();long arrived=0;int k=0,read=0;
        long last=presses[presses.length-1];
        for(long t=0;t<last+200+4*lag;t++){
            long c=t-lag-skew;
            // (a client and a server on one machine tick at the same moments: either may go first, a skew's word heard
            // before the client's own turn for the tick, 2.159.0's multiplayer check)
            boolean serverFirst=skew>0&&jitter!=null&&jitter.nextBoolean();
            if(serverFirst){
                while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){var q=toServer.removeFirst();server.came(t,q.seq(),q.made(),q.code());}
                server.tick(t);
            }
            while(read<server.out.size()&&server.out.get(read).at()<=t){client.tick(c);client.hear(server.out.get(read++),c);}
            client.tick(c);
            while(k<presses.length&&presses[k]==t){
                // (no key goes while its own glow is on here: CombatClient.combatInput)
                client.tick(c);if(client.shadow.glowing(c)){k++;continue;}
                int did=client.press(c,keys[k]);int seq=++client.seq&0xffff;client.prediction.sent(seq,did,c,keys[k]);
                arrived=Math.max(arrived,t+lag+(late==null?0:late[k])+(jitter!=null&&jitter.nextInt(4)==0?1:0));
                toServer.addLast(new Press(arrived,seq,c,keys[k]));k++;
            }
            if(!serverFirst){
                while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){var q=toServer.removeFirst();server.came(t,q.seq(),q.made(),q.code());}
                server.tick(t);
            }
        }
        return new Object[]{client,server};
    }

    @Test void theSkillsDrawnHereAreTheServersHoweverLateThePressesCome(){
        int skills=0;
        for(int skew=0;skew<=2;skew++)for(int lag=0;lag<=8;lag++)for(int run=0;run<40;run++){
            var random=new Random(2159L*1000+lag*100+run);
            // runs of the attack key held, single presses, and the skill keys between (each a few seconds apart, as cooldowns allow)
            var times=new ArrayList<Long>();var codes=new ArrayList<Integer>();long t=10;
            while(times.size()<80){
                int roll=random.nextInt(10);
                if(roll<5){int n=4+random.nextInt(14);for(int i=0;i<n;i++){times.add(t);codes.add(0);t+=2;}}
                else if(roll<9){times.add(t);codes.add(roll==5||roll==6?SkillKeys.R:roll==7?SkillKeys.T:SkillKeys.G);}
                else{times.add(t);codes.add(0);}
                t+=4+random.nextInt(40);
            }
            long[] at=new long[times.size()];int[] keys=new int[times.size()];
            for(int i=0;i<at.length;i++){at[i]=times.get(i);keys[i]=codes.get(i);}
            var sides=exchange(at,keys,lag,skew,skew>0||random.nextInt(3)==0?random:null);
            var client=(Client)sides[0];var server=(Server)sides[1];
            String where="skew "+skew+" lag "+lag+" run "+run;
            assertEquals(0,client.prediction.undone,where+": nothing undone: "+client.prediction.last+"\n here  "+client.starts+"\n there "+server.starts);
            assertEquals(0,client.prediction.adopted,where+": nothing taken up: "+client.prediction.last+"\n here  "+client.starts+"\n there "+server.starts);
            var here=client.starts.stream().map(s->s.split("@")[0]).toList();var there=server.starts.stream().map(s->s.split("@")[0]).toList();
            assertEquals(there,here,where+": the same swings in the same order");
            skills+=(int)here.stream().filter(s->Integer.parseInt(s)>=5).count();
        }
        assertTrue(skills>900,"the skills among them: "+skills);
    }

    /**
     * 2.159.0's multiplayer check: the attack key held, R pressed a tick before the next punch was due on its presser's
     * clock, and the press held up on the line three ticks longer than the round trip had been measured. Counted before
     * that punch there, it came after the server had begun it on its own turn (the press kept): it took over from it
     * there at once (the punch stopped short, giving way), and this client, which never drew that punch, took it up, its
     * own heavy punch undone, then drew two more the server never came to. The punch is left now (SwingPrediction.LEFT):
     * for R and T pressed anywhere in a held run, however long held up, every skill and punch drawn here is the
     * server's, none undone or taken up, and the server's punches this client never drew are the ones it stopped short
     * for the skill at once.
     */
    @Test void aSkillPressedAsTheKeyIsHeldTakesOverThereAsHereHoweverLongItIsHeldUp(){
        int leftAll=0,cases=0;
        for(int skew=0;skew<=2;skew++)for(int lag=0;lag<=8;lag++)for(int late=0;late<=4;late++)for(int at=1;at<=16;at++)for(int code:new int[]{SkillKeys.R,SkillKeys.T,SkillKeys.G}){
            var times=new ArrayList<Long>();var codes=new ArrayList<Integer>();
            // the attack key held from tick 10 (a press each tick), the skill's key at 10+at
            for(long t=10;t<34;t++){if(t==10+at){times.add(t);codes.add(code);}times.add(t);codes.add(0);}
            long[] when=new long[times.size()];int[] keys=new int[when.length];int[] held=new int[when.length];
            for(int i=0;i<when.length;i++){when[i]=times.get(i);keys[i]=codes.get(i);held[i]=keys[i]!=0?late:0;}
            var sides=exchange(when,keys,lag,skew,null,held,new Client(),new Server());
            var client=(Client)sides[0];var server=(Server)sides[1];
            String where="skew "+skew+" lag "+lag+" late "+late+" at "+at+" key "+code;
            assertEquals(0,client.prediction.undone,where+": nothing undone: "+client.prediction.last+"\n here  "+client.starts+"\n there "+server.starts+"\n left "+client.left);
            assertEquals(0,client.prediction.adopted,where+": nothing taken up: "+client.prediction.last+"\n here  "+client.starts+"\n there "+server.starts+"\n left "+client.left);
            var here=client.starts.stream().map(s->s.split("@")[0]).toList();
            var there=new ArrayList<String>();
            for(int i=0;i<server.starts.size();i++)if(!client.left.contains(server.told.get(i)))there.add(server.starts.get(i).split("@")[0]);
            assertEquals(there,here,where+": the same swings in the same order, but for those left here\n here  "+client.starts+"\n there "+server.starts+"\n left "+client.left);
            // every one left is one the server stopped short for the skill at its very start (the beatdown's glow, judged
            // as its press came: as it came)
            for(var s:client.left)if(code==SkillKeys.G)assertTrue(server.gaveWay.contains(s),where+": "+s+" left here was given way there: "+server.gaveWay);
            else assertTrue(server.gaveWayAtOnce.contains(s),where+": "+s+" left here was given way there at once: "+server.gaveWayAtOnce);
            leftAll+=client.left.size();cases++;
        }
        assertTrue(leftAll>20,"some punches left among the "+cases+": "+leftAll);
    }

    /**
     * A punch left (a skill drawn here to take over from it there) that the server kept to after all, the skill not
     * taken there (its cooldown not yet over as the server reckons it): taken up from its word as the skill's press is
     * answered, the skill drawn here stopping; this client then draws what the server does.
     */
    @Test void aPunchLeftThatTheServerKeepsToIsTakenUpOnceAllIsAnswered(){
        int taken=0;
        for(int lag=1;lag<=8;lag++)for(int late=2;late<=4;late++)for(int at=4;at<=8;at++){
            var times=new ArrayList<Long>();var codes=new ArrayList<Integer>();
            for(long t=10;t<40;t++){if(t==10+at){times.add(t);codes.add(SkillKeys.R);}times.add(t);codes.add(0);}
            long[] when=new long[times.size()];int[] keys=new int[when.length];int[] held=new int[when.length];
            for(int i=0;i<when.length;i++){when[i]=times.get(i);keys[i]=codes.get(i);held[i]=keys[i]!=0?late:0;}
            var client=new Client();var server=new Server();
            // the server's heavy punch not ready until long after (this client believes it ready)
            server.m.heavyReady=100000;
            exchange(when,keys,lag,0,null,held,client,server);
            String where="lag "+lag+" late "+late+" at "+at;
            if(client.left.isEmpty())continue;
            taken++;
            assertTrue(client.prediction.adopted>=1,where+": the punch left taken up: "+client.prediction.last+"\n here  "+client.starts+"\n there "+server.starts);
            assertEquals(1,client.prediction.undone,where+": the heavy punch undone, nothing else: "+client.prediction.last+"\n here  "+client.starts+"\n there "+server.starts);
            // the heavy punch drawn here stopped (the server never did it), and no swing of the server's is not drawn here
            for(var d:client.drawn)if(d[0]==StarPlatinumRules.HEAVY)assertEquals(1,d[3],where+": the heavy punch drawn here stopped");
            var here=client.starts.stream().map(s->s.split("@")[0]).filter(s->Integer.parseInt(s)!=StarPlatinumRules.HEAVY).toList();
            var there=server.starts.stream().map(s->s.split("@")[0]).toList();
            assertEquals(there,here,where+": the server's punches drawn here in order\n here  "+client.starts+"\n there "+server.starts);
        }
        assertTrue(taken>10,"punches left that the server kept to: "+taken);
    }

    /**
     * 2.159.0's fifth multiplayer check (and its film, on one machine): the server's word of the beatdown's opening punch
     * came before this client's own turn at the glow's end (its world clock a tick or two behind since the press), and
     * with it the beatdown's cooldown as the server had it from that punch on. Taken as this client's own, the turn here
     * found the beatdown not ready yet and dropped the punch: drawn neither here nor from the word. The cooldown of a skill
     * kept here, or of the beatdown as it glows here, is not taken from the word (StandSwings.heard): the punch begins
     * here at the glow's end, bound to the server's, the cooldowns on or off.
     */
    @Test void theBeatdownsPunchToldOfBeforeTheTurnHereBeginsHereAllTheSame(){
        for(boolean off:new boolean[]{false,true})for(int early=1;early<=3;early++){
            var client=new Client();var pr=client.prediction;String where=(off?"the cooldowns off":"the cooldowns on")+", told "+early+" ticks early";
            client.tick(0);int did=client.press(0,SkillKeys.G);pr.sent(1,did,0,SkillKeys.G);
            assertEquals(Swings.KEPT,did,where+": the glow begins here, its punch kept for its end");
            // the press answered at once (the round trip 0 as measured: the glow begun there as it came, a tick on)
            client.hear(new Word(0,ANSWER,1,true,new Swings.Told(0,0,true,0),0,0,0,0,0,0,false),0);
            long glowEnd=StandSwings.GLOW,serverStart=glowEnd+1;
            long ready=off?serverStart:serverStart+LENGTH[BEATDOWN]+BEATDOWN_COOLDOWN;
            // the server's word of the opening punch, heard here a few ticks before the glow's end here
            long c=glowEnd-early;
            for(long t=1;t<=c;t++)client.tick(t);
            client.hear(new Word(c,PUNCH,-1,false,new Swings.Told(BEATDOWN,serverStart,false,0),BEATDOWN,serverStart,0,0,0,ready,false),c);
            for(long t=c+1;t<=glowEnd+3;t++)client.tick(t);
            assertEquals(0,pr.adopted,where+": nothing taken up: "+pr.last);
            assertEquals(0,pr.undone,where+": nothing undone: "+pr.last);
            assertEquals(List.of(BEATDOWN+"@"+glowEnd),client.starts,where+": begun here at the glow's end");
            assertEquals(serverStart,client.drawn.get(0)[2],where+": bound to the server's");
            // the word heard once the punch is under way here: the cooldown as the server has it
            client.hear(new Word(glowEnd+3,PUNCH,-1,false,new Swings.Told(BEATDOWN,serverStart,false,0),BEATDOWN,serverStart,0,0,0,ready,false),glowEnd+3);
            assertEquals(pr.here(ready),client.shadow.beatdownReady,where+": the server's cooldown");
        }
    }

    /**
     * 2.159.0's fifth multiplayer check: the beatdown's opening punch, told of before this client's own turn took it
     * (UPCOMING: the glow running out here too), was dropped by that turn and then drawn neither here nor from the
     * server's word. Should a turn here drop such a swing (its player not free here as the server had them), it is drawn
     * from the word as the turn drops it.
     */
    @Test void aSwingToBeginHereByItselfThatTheTurnHereDropsIsDrawnFromTheServersWord(){
        var client=new Client();var pr=client.prediction;
        client.tick(0);int did=client.press(0,SkillKeys.G);pr.sent(1,did,0,SkillKeys.G);
        assertEquals(Swings.KEPT,did,"the glow begins here, its punch kept for its end");
        pr.answer(1,true,new Swings.Told(0,0,true,0),1);
        long glowEnd=StandSwings.GLOW,serverStart=glowEnd+1;
        // the server's word of the opening punch before this client's own turn at the glow's end
        assertEquals(SwingPrediction.UPCOMING,pr.began(StarPlatinumRules.BEATDOWN,serverStart,0,glowEnd));
        // the turn here drops it (its player not free here)
        client.shadow.glowAble=false;
        for(long c=2;c<=glowEnd;c++)assertEquals(0,pr.tick(c),"nothing begun here at "+c);
        assertEquals(1,pr.adopted,"taken up from the server's word: "+pr.last);
        assertEquals(StarPlatinumRules.BEATDOWN,client.shadow.swing());
        assertEquals(List.of(StarPlatinumRules.BEATDOWN+"@"+pr.here(serverStart)),client.starts,"drawn from its start here");
        // one the turn here begins is bound as ever (boundFor), not taken up
        var other=new Client();var po=other.prediction;
        other.tick(0);po.sent(1,other.press(0,SkillKeys.G),0,SkillKeys.G);po.answer(1,true,new Swings.Told(0,0,true,0),1);
        assertEquals(SwingPrediction.UPCOMING,po.began(StarPlatinumRules.BEATDOWN,serverStart,0,glowEnd));
        for(long c=2;c<=glowEnd;c++)other.tick(c);
        assertEquals(0,po.adopted,"bound as it began here: "+po.last);
        assertEquals(StarPlatinumRules.BEATDOWN,other.shadow.swing());
    }

    /**
     * The rush, the inhale and the time stop take over from the punch in flight as well, judged as their presses come
     * there (engine.CastPrediction): a punch the server begins on its own turn (the attack key held) before such a press
     * comes is left here (SwingPrediction.yielding), over there once the server gives way to the skill or takes it; one
     * the server keeps to (the skill not taken) is taken up as the press is answered.
     */
    @Test void aPunchTheServerBeginsBeforeARushComesIsLeftAndTakenUpOnlyIfTheRushIsNot(){
        for(boolean taken:new boolean[]{true,false})for(boolean word:new boolean[]{true,false}){
            var client=new Client();var pr=client.prediction;String where=(taken?"the rush taken":"the rush refused")+(word?", its giving way told":"");
            // the attack key from tick 0 (its first punch begun here at once), held (a press kept for the next)
            int seq=0;
            for(long c=0;c<=5;c++){client.tick(c);int did=client.press(c,0);pr.sent(++seq,did,c,0);}
            assertEquals(1,client.shadow.swing(),where);assertTrue(client.shadow.queued(),where+": a press kept for the second punch");
            // the rush pressed at 5, a tick before the second punch was due here: it begins here, the punch in flight stopping short (StandAttack.yieldTo)
            client.shadow.stopAll(5,false);int rush=++seq;pr.yielding(rush);
            // the server's word, two ticks behind: the first punch at 2, the attack's presses answered
            for(int s=1;s<=6;s++)pr.answer(s,true,new Swings.Told(1,2,s>1,0),7);
            assertEquals(2,pr.offset(),where+": the round trip measured by the first punch");
            assertEquals(0L,pr.began(1,2,0,7),where+": the first punch is the one drawn here");
            // it began the second punch on its own turn at 8 before the rush came: left here
            assertEquals(SwingPrediction.LEFT,pr.began(2,8,0,8),where+": the second punch, never drawn here, is left");
            pr.answer(-1,true,new Swings.Told(2,8,false,0),8);
            assertEquals(0,client.shadow.swing(),where+": nothing taken up while the rush's press is on its way");
            if(word&&taken)pr.gaveWay(8);
            // the rush's press answered (its swing stopped short there for it, or kept to); the server's line as it stands then
            pr.yieldAnswered(rush,taken);
            pr.answer(-1,true,taken?new Swings.Told(0,0,false,8+StarPlatinumRules.REST):new Swings.Told(2,8,true,0),9);
            for(long c=9;c<40;c++){client.tick(c);if(!taken)pr.answer(-1,true,new Swings.Told(2,8,true,0),c);}
            if(taken){
                assertEquals(0,pr.adopted,where+": nothing taken up");assertEquals(0,pr.undone,where+": nothing undone");
                assertEquals(1,client.starts.size(),where+": only the first punch drawn here: "+client.starts);
            }else{
                assertEquals(1,pr.adopted,where+": the second punch taken up from the server's word: "+pr.last);
                assertTrue(client.starts.contains("2@"+pr.here(8)),where+": drawn from its start here: "+client.starts);
                assertEquals(java.util.List.of("1@0","2@6","3@12"),client.starts,where+": then the punches the server comes to");
            }
        }
    }
}
