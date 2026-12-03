package dev.sangwoo.celestialfall.xchara;

import static dev.sangwoo.celestialfall.xchara.XCharaCombo.*;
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
 * (2.160.0) X Chara's knife's skills in its machine (KnifeSwings.requestSkill): as the server had them before (each
 * skill's own method in XCharaAttack, 2.124.0 to 2.134.0) tick for tick, and as its user's client predicts them over a
 * lagging line (begun here at once, bound to the server's, none undone or taken up).
 */
class KnifeSkillsTest {
    /** The knife as the server ran it before 2.160.0: its hits (KnifeSwings, 2.158.0) and its skills' methods beside it (XCharaAttack.jab and the rest, their stop). */
    private static final class Before {
        final KnifeSwings hits=new KnifeSwings();
        long jab,slam,cutter,shot,knives;
        long ready(int skill){return skill==JAB?jab:skill==SLAM?slam:cutter(skill)?cutter:skill==SHOT?shot:knives;}
        void ready(int skill,long r){if(skill==JAB)jab=r;else if(skill==SLAM)slam=r;else if(cutter(skill))cutter=r;else if(skill==SHOT)shot=r;else knives=r;}
        /** XCharaAttack.jab and the rest before 2.160.0 ({@code able}: able, the hack off, not held, not action-locked; the slam on the ground). */
        boolean skill(long now,int skill,boolean able,boolean grounded,boolean free){
            if(!able||skill==SLAM&&!grounded)return false;
            hits.settle(now);
            var s=hits;
            if(valid(s.combo)&&now<(last(s.combo)||XCharaCombo.skill(s.combo)?s.start+LENGTH[s.combo]:s.start+HOLD[s.combo]))return false;
            if(now<ready(skill)&&!free)return false;
            s.combo=skill;s.start=now;s.queued=false;
            ready(skill,free?0:skill==JAB?XCharaCombo.jabReady(now):skill==SLAM?SlamRules.ready(now):cutter(skill)?CutterRules.ready(skill,now):skill==SHOT?ShotRules.ready(now):KnivesRules.ready(now));
            return true;
        }
        /** XCharaAttack.stop of a skill before 2.160.0 (its blows landed yet or not). */
        void stopSkill(long now,boolean beforeBlow,boolean free){
            var s=hits;boolean moving=valid(s.combo)&&now-s.start<LENGTH[s.combo];
            if(!XCharaCombo.skill(s.combo)||!moving)return;
            if(beforeBlow)ready(s.combo,free?0:now+cooldown(s.combo));
            s.queued=false;s.combo=0;
        }
        String state(){return hits.combo+"@"+hits.start+(hits.queued?" kept":"")+" ready "+hits.ready+" skills "+jab+","+slam+","+cutter+","+shot+","+knives;}
    }
    private static String state(KnifeSwings m){return m.combo+"@"+m.start+(m.queued?" kept":"")+" ready "+m.ready+" skills "+m.jabReady+","+m.slamReady+","+m.cutterReady+","+m.shotReady+","+m.knivesReady;}
    private static final int[] CODES={SkillKeys.E,SkillKeys.R,SkillKeys.T,SkillKeys.Y,SkillKeys.G};

    @Test void theKnifesSkillsAreAsTheyWereTickForTick(){
        for(int run=0;run<400;run++){
            var random=new Random(2160L*53+run);
            var before=new Before();var m=new KnifeSwings();
            m.plain=before.hits.plain=true;
            int every=1+random.nextInt(6),skills=4+random.nextInt(40);boolean free=run%5==0;
            for(long now=0;now<900;now++){
                // the server's tick end: its own turn (XCharaAttack.tick, a combo's last chance waited past SETTLE_SLACK)
                before.hits.settle(now-XCharaAttack.SETTLE_SLACK);m.settle(now-XCharaAttack.SETTLE_SLACK);
                if(before.hits.due()<=now)before.hits.startKept(now);
                if(m.due()<=now)m.startKept(now);
                assertEquals(before.state(),state(m),"run "+run+" at "+now);
                // presses after it (as they come between ticks)
                if(random.nextInt(every)==0){
                    int a=before.hits.request(now),b=m.request(now);
                    assertEquals(a,b,"run "+run+" attack at "+now);
                }
                if(random.nextInt(skills)==0){
                    int code=CODES[random.nextInt(CODES.length)];int skill=KnifeSwings.skillOf(code);
                    boolean able=random.nextInt(9)>0,grounded=random.nextInt(7)>0,dash=random.nextBoolean();
                    if(skill==CUTTER&&dash)skill=CUTTER_DASH;
                    boolean a=before.skill(now,skill,able,grounded,free);
                    // the server since 2.160.0: XCharaAttack.skillAt (refused at once if its user is not free, or not on
                    // the ground for the slam; else its turn, then the machine's skill)
                    m.noCooldown=false;m.skillAble=able;m.grounded=grounded;m.dash=dash;
                    if(able&&(skill!=SLAM||grounded)){m.settle(now);if(m.due()<=now)m.startKept(now);}
                    m.noCooldown=free;int did=m.requestSkill(now,code);m.noCooldown=false;
                    assertEquals(a,did==Swings.STARTED,"run "+run+" skill "+skill+" at "+now+": "+state(m)+" / "+before.state());
                    assertEquals(before.state(),state(m),"run "+run+" skill pressed at "+now);
                }
                // a skill or a hit cut short now and then (struck)
                if(random.nextInt(83)==0){
                    if(skill(m.combo)){boolean early=random.nextBoolean();before.stopSkill(now,early,free);m.noCooldown=free;m.stopSkill(now,early);m.noCooldown=false;}
                    else{before.hits.stop(now);m.stop(now);}
                    assertEquals(before.state(),state(m),"run "+run+" stopped at "+now);
                }
                // another skill of theirs (a cast with its "!!!"): the combo over, as XCharaAttack.skillUsed
                if(random.nextInt(131)==0){
                    var s=before.hits;s.settle(now);if(valid(s.combo)&&!last(s.combo)&&!skill(s.combo)){s.combo=0;s.queued=false;}
                    m.settle(now);m.skillUsed();
                    assertEquals(before.state(),state(m),"run "+run+" cast at "+now);
                }
            }
        }
    }

    // ───────────────────────────── the two sides ─────────────────────────────

    private record Word(long at,int kind,int seq,boolean ok,Swings.Told told,int number,long start,long ready,long[] skills){}
    private static final int ANSWER=0,BEGAN=1,RESTS=2;
    private record Press(long at,int seq,long made,int code){}

    /** The server's side, as XCharaAttack and engine.Attacks run the knife (its hits, and its skills since 2.160.0). */
    private static final class Server {
        final KnifeSwings m=new KnifeSwings();final ArrayDeque<long[]> waiting=new ArrayDeque<>();final List<Word> out=new ArrayList<>();
        final StringBuilder starts=new StringBuilder();int lag;Swings.Told sent=Swings.Told.NONE;
        Server(){m.plain=true;}
        void send(long now,int kind,int seq,boolean ok,int number,long start){
            out.add(new Word(now+lag,kind,seq,ok,m.told(),number,start,m.ready,new long[]{m.jabReady,m.slamReady,m.cutterReady,m.shotReady,m.knivesReady}));
            if(kind==ANSWER)sent=m.told();
        }
        void began(long now){starts.append(m.combo).append('@').append(m.start-m.delta).append(' ');send(now,BEGAN,-1,false,m.combo,m.start);}
        boolean press(long now,long t,long made,int code){
            if(code==0)return m.pressed(t,made,()->send(now,RESTS,-1,false,0,0),()->began(now))!=Swings.NOTHING;
            // XCharaAttack.skillAt
            t=Math.max(t,Math.min(m.start,now));
            if(m.settle(t)>=0)send(now,RESTS,-1,false,0,0);
            if(m.due()<=t){m.able=true;if(m.startKept(t)>0)began(now);}
            if(m.requestSkill(t,code)!=Swings.STARTED)return false;
            m.timed=made>=0;m.delta=m.timed?t-made:0;began(now);
            return true;
        }
        void came(long now,int seq,long made,int code){
            long[] anchor=m.anchor(now);
            long t=Swings.at(now,made,anchor==null?0:anchor[0],anchor==null?-1:anchor[1]);
            if(t>now+Swings.SLACK)t=now;
            if(t>now||!waiting.isEmpty()){waiting.addLast(new long[]{seq,Math.max(t,now),made,code});return;}
            send(now,ANSWER,seq,press(now,t,made,code),0,0);
        }
        void tick(long now){
            while(!waiting.isEmpty()&&waiting.peekFirst()[1]<=now){var w=waiting.removeFirst();boolean ok=press(now,w[1],w[2],(int)w[3]);send(now,ANSWER,(int)w[0],ok,0,0);}
            if(!m.told().equals(sent))send(now,ANSWER,-1,false,0,0);
            if(m.settle(now-XCharaAttack.SETTLE_SLACK)>=0)send(now,RESTS,-1,false,0,0);
            if(m.due()<=now){m.able=true;if(m.startKept(now)>0)began(now);}
        }
    }
    /** Its user's client, as KnifeClient predicts the knife (its PREDICTED kind, the skills' cooldowns heard from the server's word once nothing is on its way). */
    private static final class Client {
        final KnifeSwings shadow=new KnifeSwings();final SwingPrediction prediction;
        final List<long[]> drawn=new ArrayList<>();final StringBuilder starts=new StringBuilder();int seq;
        Client(){shadow.plain=true;prediction=new SwingPrediction(shadow,(swing,here)->{for(var d:drawn)if(d[0]==swing&&d[1]==here)d[3]=1;});}
        void draw(int swing,long here){drawn.add(new long[]{swing,here,prediction.boundFor(swing),0});starts.append(swing).append('@').append(here).append(' ');}
        long ticked=Long.MIN_VALUE;
        void tick(long c){if(c==ticked)return;ticked=c;int begun=prediction.tick(c);if(begun>0)draw(begun,shadow.start());}
        int press(long c,int code){
            tick(c);
            int did=code==0?prediction.press(c):prediction.pressSkill(c,code);
            if(did==Swings.STARTED)draw(shadow.swing(),shadow.start());
            return did;
        }
        void hear(Word w,long c){
            if(prediction.settled()){var r=w.skills();shadow.heard(here(r[0]),here(r[1]),here(r[2]),here(r[3]),here(r[4]));}
            switch(w.kind()){
                case ANSWER->{tick(c);prediction.answer(w.seq(),w.ok(),w.told(),c);}
                case BEGAN->{
                    long here=prediction.began(w.number(),w.start(),w.ready(),c);
                    if(here==SwingPrediction.UPCOMING||here==SwingPrediction.LEFT)return;
                    if(here!=SwingPrediction.NONE){for(var d:drawn)if(d[0]==w.number()&&d[1]==here){d[2]=w.start();return;}return;}
                    long at=prediction.here(w.start());
                    drawn.add(new long[]{w.number(),at,w.start(),0});starts.append(w.number()).append('@').append(at).append(' ');
                    prediction.adopted(w.number(),at,false,c);
                }
                case RESTS->prediction.rests(w.ready(),c);
                default->{}
            }
        }
        long here(long ready){return ready==0?0:prediction.here(ready);}
    }
    /** A client and a server {@code lag} ticks apart each way (its clock as far behind), {@code jitter} holding a press up a tick now and then. */
    private static Object[] exchange(long[] presses,int[] codes,int lag,Random jitter){
        var client=new Client();var server=new Server();server.lag=lag;
        var toServer=new ArrayDeque<Press>();long arrived=0;int k=0,read=0;
        long last=presses[presses.length-1];
        for(long t=0;t<last+120+4*lag;t++){
            long c=t-lag;
            while(read<server.out.size()&&server.out.get(read).at()<=t)client.hear(server.out.get(read++),c);
            client.tick(c);
            while(k<presses.length&&presses[k]==t){
                int did=client.press(c,codes[k]);int seq=++client.seq&0xffff;client.prediction.sent(seq,did,c,codes[k]);
                arrived=Math.max(arrived,t+lag+(jitter!=null&&jitter.nextInt(4)==0?1:0));
                toServer.addLast(new Press(arrived,seq,c,codes[k]));k++;
            }
            while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){var q=toServer.removeFirst();server.came(t,q.seq(),q.made(),q.code());}
            server.tick(t);
        }
        return new Object[]{client,server};
    }

    @Test void theSkillsDrawnHereAreTheServersHoweverLateThePressesCome(){
        int undone=0,adopted=0,skills=0;
        for(int lag=0;lag<=8;lag++)for(int run=0;run<40;run++){
            var random=new Random(2160L*97+lag*1009+run);
            // a held attack key with the skills' keys pressed at any time among its presses (their cooldowns shortened by none: each comes back now and then)
            var times=new ArrayList<Long>();var keys=new ArrayList<Integer>();long t=10;
            while(t<2600){
                if(random.nextBoolean()){int n=4+random.nextInt(20);for(int i=0;i<n;i++){times.add(t);keys.add(random.nextInt(9)==0?CODES[random.nextInt(5)]:0);t+=2;}t+=10+random.nextInt(40);}
                else{times.add(t);keys.add(random.nextInt(3)==0?CODES[random.nextInt(5)]:0);t+=2+random.nextInt(14);}
            }
            long[] presses=times.stream().mapToLong(Long::longValue).toArray();int[] codes=keys.stream().mapToInt(Integer::intValue).toArray();
            boolean jitter=run%3==0;
            var sides=exchange(presses,codes,lag,jitter?new Random(run*31L+lag):null);
            var client=(Client)sides[0];var server=(Server)sides[1];
            String where="lag "+lag+" run "+run;
            for(var d:client.drawn)if(skill((int)d[0]))skills++;
            if(!jitter){
                assertEquals(0,client.prediction.undone,where+": nothing undone: "+client.prediction.last);
                assertEquals(0,client.prediction.adopted,where+": nothing taken up: "+client.prediction.last);
                assertEquals(server.starts.toString(),client.starts.toString(),where);
                for(var d:client.drawn)assertEquals(0,d[3],where+": "+d[0]+"@"+d[1]+" stopped");
            }
            undone+=client.prediction.undone;adopted+=client.prediction.adopted;
        }
        assertTrue(skills>200,"skills drawn: "+skills);
        // and over a jittering line (a press made as a skill ended counted on its presser's clock: KnifeSwings.open) none either
        assertEquals(0,undone+adopted,"undone "+undone+", taken up "+adopted);
    }
}
