package dev.sangwoo.celestialfall.stand;

import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.Prediction;
import dev.sangwoo.celestialfall.engine.SwingPrediction;
import dev.sangwoo.celestialfall.engine.Swings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * (2.160.0) Gold Experience's skills on the combat engine as its user's client predicts them: its punches' machine there
 * (GoldSwings) is the server's (StandSwings.GOLD) but for its punches giving way to the stand's skills, and a skill begun
 * here stops the punch in flight as the server's does (GoldCombo.yieldTo, GoldExperienceAttack.yieldTo): over any lag,
 * the punches and the skills drawn here are the server's, none undone and none taken up.
 */
class GoldSkillsTest {
    @Test void goldSwingsIsTheServersMachineTickForTickButForGivingWayToTheSkills(){
        var gold=new GoldSwings();var server=new StandSwings(StandSwings.GOLD);
        for(int swing=1;swing<=4;swing++){
            assertTrue(gold.yieldsTo(swing,Swings.CAST),"punch "+swing+" gives way to the stand's skills here");
            assertFalse(server.yieldsTo(swing,Swings.CAST),"the server's machine keeps StandSwings' answer");
            for(int skill=1;skill<=7;skill++)assertFalse(gold.yieldsTo(swing,skill),"no skill in its line");
        }
        assertFalse(gold.yieldsTo(0,Swings.CAST),"nothing in flight gives way to nothing");
        // every other rule is the server's: the same presses, turns and stops, the same machine tick for tick
        var rnd=new Random(160);
        for(int run=0;run<40;run++){
            var a=new GoldSwings();var b=new StandSwings(StandSwings.GOLD);
            for(long t=0;t<400;t++){
                boolean able=rnd.nextInt(9)>0;a.able=b.able=able;
                if(a.settle(t)!=b.settle(t))fail("settle at "+t);
                if(a.due()<=t||b.due()<=t)assertEquals(b.startKept(t),a.startKept(t),"turn at "+t);
                if(rnd.nextInt(3)==0){
                    long made=t-rnd.nextInt(3);
                    assertEquals(b.pressed(t,made,()->{},()->{}),a.pressed(t,made,()->{},()->{}),"press at "+t);
                }
                if(rnd.nextInt(40)==0)assertEquals(b.stop(t,false),a.stop(t,false),"stop at "+t);
                assertEquals(b.told(),a.told(),"the line at "+t+" (run "+run+")");
                assertEquals(b.stoppedAt,a.stoppedAt,"stopped at "+t);
            }
        }
    }

    @Test void aPunchTheServerBeginsBeforeAGoldSkillComesIsLeftAndTakenUpOnlyIfTheSkillIsNot(){
        int step=GoldExperienceRules.M1_STEP[1];
        for(boolean taken:new boolean[]{true,false}){
            var client=new Client(true);var pr=client.prediction;String where=taken?"the skill taken":"the skill refused";
            // the attack key from tick 0 (its first punch begun here at once), held (a press kept for the next)
            int seq=0;
            for(long c=0;c<=5;c++){client.tick(c);int did=client.press(c);pr.sent(++seq,did,c,0);}
            assertEquals(1,client.shadow.swing(),where);assertTrue(client.shadow.queued(),where+": a press kept for the second punch");
            // a skill pressed a tick before the second punch was due here: it begins here, the punch in flight stopping short (GoldCombo.yieldTo)
            client.shadow.stop(step-1,false);int skill=++seq;pr.yielding(skill);
            // the server's word, two ticks behind: the first punch at 2, the attack's presses answered
            for(int s=1;s<=6;s++)pr.answer(s,true,new Swings.Told(1,2,s>1,0),step);
            assertEquals(0L,pr.began(1,2,0,step),where+": the first punch is the one drawn here");
            // it began the second punch on its own turn before the skill came: left here (GoldSwings), not taken up
            assertEquals(SwingPrediction.LEFT,pr.began(2,2+step,0,2+step),where+": the second punch, never drawn here, is left");
            pr.answer(-1,true,new Swings.Told(2,2+step,false,0),2+step);
            // the skill's press answered (the punch stopped there for it: its word, the rest; or kept to)
            if(taken)pr.stopped(2+step+GoldExperienceRules.M1_REST,3+step);
            pr.yieldAnswered(skill,taken);
            pr.answer(-1,true,taken?new Swings.Told(0,0,false,2+step+GoldExperienceRules.M1_REST):new Swings.Told(2,2+step,false,0),3+step);
            for(long c=3+step;c<60;c++){client.tick(c);if(!taken)pr.answer(-1,true,new Swings.Told(2,2+step,false,0),c);}
            if(taken){
                assertEquals(0,pr.adopted,where+": nothing taken up: "+pr.last);assertEquals(0,pr.undone,where+": nothing undone: "+pr.last);
                assertEquals(List.of("1@0"),client.starts,where+": only the first punch drawn here");
            }else{
                assertEquals(1,pr.adopted,where+": the second punch taken up from the server's word: "+pr.last);
                assertTrue(client.starts.contains("2@"+pr.here(2+step)),where+": drawn from its start here: "+client.starts);
            }
        }
        // the server's own machine there (StandSwings.GOLD, no giving way): the punch would be taken up and drawn, to be stopped at once
        var plain=new Client(false);var pr=plain.prediction;int seq=0;
        for(long c=0;c<=5;c++){plain.tick(c);int did=plain.press(c);pr.sent(++seq,did,c,0);}
        plain.shadow.stop(step-1,false);pr.yielding(++seq);
        for(int s=1;s<=6;s++)pr.answer(s,true,new Swings.Told(1,2,s>1,0),step);
        pr.began(1,2,0,step);
        assertNotEquals(SwingPrediction.LEFT,pr.began(2,2+step,0,2+step),"without GoldSwings the punch is not left");
    }

    @Test void theSkillsAndPunchesDrawnHereAreTheServersHoweverLateThePressesCome(){
        var rnd=new Random(2160);int runs=0,left=0,casts=0,edges=0,withLefts=0;
        for(int lag=0;lag<=8;lag++)for(int run=0;run<30;run++){
            boolean jitter=run%3==2;
            // the attack key held now and then, a skill pressed now and then (at random against the punches in flight)
            List<long[]> presses=new ArrayList<>();long t=5;
            while(t<700){
                if(rnd.nextInt(4)==0){long until=t+4+rnd.nextInt(30);for(;t<until;t+=1+rnd.nextInt(2))presses.add(new long[]{t,0});}
                if(rnd.nextInt(3)==0)presses.add(new long[]{t,1});
                t+=1+rnd.nextInt(12);
            }
            var client=new Client(true);var server=new Server();
            exchange(presses,lag,jitter?new Random(rnd.nextLong()):null,client,server);
            String where="lag "+lag+(jitter?" jittered":"")+", run "+run;
            var pr=client.prediction;var cp=client.cast;
            assertEquals(0,cp.undone,where+": no skill undone: "+cp.last);
            // (a press near the cooldown's end is left to the server, CastPrediction.press: taken up if it began it; none else)
            assertTrue(cp.adopted<=client.lefts,where+": skills taken up only as left to the server: "+cp.adopted+" of "+client.lefts+": "+cp.last);
            if(jitter){
                assertEquals(server.casts.size(),client.casts.size(),where+": the skills drawn here are the server's");
                // a press held up a tick more than the skill's own around the skill's end is judged there as it comes: a
                // punch begun one side of its end there and the other here, at most one a skill (the server judges whether
                // the stand is busy as the press comes: GoldExperienceAttack.able)
                assertTrue(pr.undone+pr.adopted<=server.casts.size(),where+": "+pr.undone+" undone and "+pr.adopted+" taken up of "+server.casts.size()+" skills: "+pr.last);
                edges+=pr.undone+pr.adopted;runs++;left+=client.left;casts+=server.casts.size();continue;
            }
            assertEquals(server.casts,client.casts,where+": the skills drawn here are the server's");
            if(client.lefts==0){
                assertEquals(0,pr.undone,where+": no punch undone: "+pr.last);
                assertEquals(0,pr.adopted,where+": no punch taken up: "+pr.last);
                // (the same punches in the same order, each bound to the server's: none undone, none taken up)
                assertEquals(server.starts.stream().map(s->s.split("@")[0]).toList(),client.starts.stream().map(s->s.split("@")[0]).toList(),where+": the punches drawn here are the server's");
            }
            // (a skill's press left to the server near its cooldown's end stops no punch here, as Star Platinum's rush:
            // one begun here meanwhile that the server stopped for the skill, or refused while it was on, stops here as
            // the server's word comes)
            else{
                assertTrue(pr.undone+pr.adopted<=4*client.lefts,where+": "+pr.undone+" undone and "+pr.adopted+" taken up for "+client.lefts+" skills left to the server: "+pr.last);
                assertTrue(client.starts.size()-server.starts.size()<=4*client.lefts,where+": "+(client.starts.size()-server.starts.size())+" punches drawn here past the server's for "+client.lefts+" skills left to it");
                withLefts++;
            }
            runs++;left+=client.left;casts+=server.casts.size();
        }
        assertTrue(left>0,"some punches were begun there before a skill's press came, and left here ("+runs+" runs)");
        assertTrue(casts>runs,"skills were pressed");
        assertTrue(runs-withLefts>=runs/3,"most runs with no skill left to the server (judged strictly): "+(runs-withLefts)+" of "+runs);
        assertTrue(edges<casts/20,"punches judged across a skill's end only now and then: "+edges+" of "+casts);
    }

    // ───────────────────────────── the harness ─────────────────────────────

    private static final int ANSWER=0,PUNCH=1,RESTS=2,STOPPED=3,CAST=4;
    /** A stand's skill as the harness has it: its length (its user's punches wait for it, GoldExperienceAttack.other), and its cooldown after. */
    private static final int LENGTH=20,COOLDOWN=12;
    private record Word(long at,int kind,int seq,boolean ok,Swings.Told told,int number,long start,long ready){}
    private record Press(long at,int seq,long made,int code){}

    /** The server's side as GoldExperienceAttack, the stand's skills and engine.Attacks run it (2.160.0). */
    private static final class Server {
        final StandSwings m=new StandSwings(StandSwings.GOLD);final List<Word> out=new ArrayList<>();final ArrayDeque<long[]> waiting=new ArrayDeque<>();
        final List<String> starts=new ArrayList<>(),casts=new ArrayList<>();
        int lag;long castUntil=Long.MIN_VALUE/4,castReady=Long.MIN_VALUE/4;Swings.Told sent=Swings.Told.NONE;
        void send(long now,int kind,int seq,boolean ok,int number,long start,long ready){
            out.add(new Word(now+lag,kind,seq,ok,m.told(),number,start,ready));
            if(kind==ANSWER)sent=m.told();
        }
        void began(long now){starts.add(m.combo+"@"+(m.start-m.delta));send(now,PUNCH,-1,false,m.combo,m.start,m.ready);}
        boolean casting(long now){return now<castUntil;}
        boolean press(long now,long t,long made,int code){
            if(code==0){
                // (GoldExperienceAttack.press: no punch while a skill of the stand's is on)
                if(casting(now))return false;
                return m.pressed(t,made,()->send(now,RESTS,-1,false,0,0,m.ready),()->began(now))!=Swings.NOTHING;
            }
            // a skill, taken as it comes: the punch in flight stops short for it (GoldExperienceAttack.yieldTo)
            if(casting(now)||now<castReady)return false;
            long was=m.start;
            if(m.stop(now,false))send(now,STOPPED,-1,false,0,was,m.ready);
            castUntil=now+LENGTH;castReady=now+LENGTH+COOLDOWN;
            casts.add("cast@"+(now-Math.max(0,now-made)));
            send(now,CAST,-1,false,0,now,castReady);
            return true;
        }
        void came(long now,int seq,long made,int code){
            long t=now;
            if(code==0){long[] anchor=m.anchor(now);t=Swings.at(now,made,anchor==null?0:anchor[0],anchor==null?-1:anchor[1]);if(t>now+Swings.SLACK)t=now;}
            if(t>now||!waiting.isEmpty()){waiting.addLast(new long[]{seq,Math.max(t,now),made,code});return;}
            send(now,ANSWER,seq,press(now,t,made,code),0,0,0);
        }
        void tick(long now){
            while(!waiting.isEmpty()&&waiting.peekFirst()[1]<=now){var w=waiting.removeFirst();send(now,ANSWER,(int)w[0],press(now,w[1],w[2],(int)w[3]),0,0,0);}
            if(!m.told().equals(sent))send(now,ANSWER,-1,false,0,0,0);
            if(m.settle(now-Swings.SLACK/2)>=0)send(now,RESTS,-1,false,0,0,m.ready);
            if(m.due()<=now){m.able=!casting(now);if(m.startKept(now)>0)began(now);}
        }
    }
    /** Its player's client, as GoldCombo predicts its punches (SwingPrediction on GoldSwings) and a skill of the stand's its own (CastPrediction). */
    private static final class Client {
        final StandSwings shadow;final SwingPrediction prediction;final CastPrediction cast;
        final List<long[]> drawn=new ArrayList<>();final List<String> starts=new ArrayList<>(),casts=new ArrayList<>();
        final List<long[]> castsDrawn=new ArrayList<>();
        int seq,left,lefts;long castReady=Long.MIN_VALUE,castEnds=Long.MIN_VALUE,asked=Long.MIN_VALUE;
        Client(boolean gold){
            shadow=gold?new GoldSwings():new StandSwings(StandSwings.GOLD);
            prediction=new SwingPrediction(shadow,new SwingPrediction.Drawer(){
                @Override public void stop(int swing,long start){for(var d:drawn)if(d[0]==swing&&d[1]==start)d[3]=1;}
                // (a punch left that the server kept to after all, as GoldCombo.fromWord)
                @Override public void adopt(int swing,long start,long startHere){drawn.add(new long[]{swing,startHere,start,0});starts.add(swing+"@"+startHere);}
            });
            cast=new CastPrediction("gold_test",start->{for(var c:castsDrawn)if(c[0]==start)c[1]=1;});
        }
        boolean castHere(long c){return c<castEnds;}
        void draw(int swing,long here){long bound=prediction.boundFor(swing);drawn.add(new long[]{swing,here,bound,0});starts.add(swing+"@"+here);}
        long ticked=Long.MIN_VALUE;
        // (once a tick, as SwingClient.Kind: its hooks' able, no punch while a skill of the stand's is on here: GoldCasts.busy)
        /** (GoldCasts.busy: a skill on here) */
        boolean busy(long c){return castHere(c);}
        void tick(long c){if(c==ticked)return;ticked=c;shadow.able=!busy(c);int begun=prediction.tick(c);if(begun>0)draw(begun,shadow.start());}
        int press(long c){
            tick(c);shadow.able=!busy(c);asked=c;
            int did=busy(c)?Swings.NOTHING:prediction.press(c);
            if(did==Swings.STARTED)draw(shadow.swing(),shadow.start());
            return did;
        }
        /** A skill's key here (as GoldPunch.predict and its fellows): begun here if it may, the punch in flight stopping short (GoldCombo.yieldTo). */
        int pressSkill(long c,int seq){
            tick(c);
            int did=cast.press(c,!castHere(c),castReady);if(did==CastPrediction.LEFT)lefts++;
            if(did==Prediction.STARTED){
                // (GoldCombo.yieldTo: a punch the machine began by itself this very tick was never begun there, nor here)
                boolean fresh=shadow.flying(c)&&shadow.start==c&&asked!=c;long was=shadow.stoppedAt;
                shadow.stop(c,false);
                if(fresh){shadow.stoppedAt=was;shadow.ready=c+shadow.rules.rest();starts.remove(starts.size()-1);drawn.remove(drawn.size()-1);}
                for(var d:drawn)if(d[3]==0&&c<d[1]+GoldExperienceRules.M1_LENGTH[(int)d[0]])d[3]=1;
                castEnds=c+LENGTH;castsDrawn.add(new long[]{c,0});
            }
            cast.sent(seq,did,c);
            // (EngineClient.skill: a skill begun here that the punches in flight give way to)
            if(did==Prediction.STARTED)prediction.yielding(seq);
            return did;
        }
        void hear(Word w,long c){
            switch(w.kind()){
                case ANSWER->{
                    // (as EngineClient.server: an answer is its own prediction's, every one heard by the punches' for its giving way)
                    boolean swung=w.seq()>=0&&prediction.mine(w.seq());
                    if(!swung&&w.seq()>=0&&cast.mine(w.seq()))cast.answer(w.seq(),w.ok(),c);
                    if(w.seq()>=0)prediction.yieldAnswered(w.seq(),w.ok());
                    prediction.answer(swung?w.seq():-1,w.ok(),w.told(),c);
                }
                case PUNCH->{
                    long here=prediction.began(w.number(),w.start(),w.ready(),c);
                    if(here==SwingPrediction.UPCOMING)return;
                    if(here==SwingPrediction.LEFT){left++;return;}
                    if(here!=SwingPrediction.NONE){for(var d:drawn)if(d[0]==w.number()&&d[1]==here){d[2]=w.start();return;}return;}
                    long at=prediction.here(w.start());drawn.add(new long[]{w.number(),at,w.start(),0});starts.add(w.number()+"@"+at);
                    prediction.adopted(w.number(),at,false,c);
                }
                case RESTS->prediction.rests(w.ready(),c);
                // (GoldCombo: the punches past it drawn here stop with it)
                case STOPPED->prediction.stopped(w.ready(),c);
                case CAST->{
                    castReady=w.ready();
                    long here=cast.began(w.start(),c);
                    if(here==CastPrediction.NONE){here=cast.took(w.start(),c);castEnds=Math.max(castEnds,here+LENGTH);}
                    casts.add("cast@"+here);
                }
                default->{}
            }
            cast.check(c);
        }
    }
    /** A client and its server {@code lag} ticks apart each way, a press held up a tick more now and then ({@code jitter}); presses {time, 0 the attack key or 1 a skill}. */
    private static void exchange(List<long[]> presses,int lag,Random jitter,Client client,Server server){
        server.lag=lag;
        var toServer=new ArrayDeque<Press>();long arrived=0;int k=0,read=0;
        long last=presses.get(presses.size()-1)[0];
        for(long t=0;t<last+200+4*lag;t++){
            long c=t-lag;
            while(read<server.out.size()&&server.out.get(read).at()<=t){client.tick(c);client.hear(server.out.get(read++),c);}
            client.tick(c);client.cast.check(c);
            while(k<presses.size()&&presses.get(k)[0]==t){
                int code=(int)presses.get(k)[1];int seq=++client.seq&0xffff;
                if(code==0){int did=client.press(c);client.prediction.sent(seq,did,c,0);}
                else client.pressSkill(c,seq);
                arrived=Math.max(arrived,t+lag+(jitter!=null&&jitter.nextInt(4)==0?1:0));
                toServer.addLast(new Press(arrived,seq,c,code));k++;
            }
            while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){var q=toServer.removeFirst();server.came(t,q.seq(),q.made(),q.code());}
            server.tick(t);
        }
    }
}
