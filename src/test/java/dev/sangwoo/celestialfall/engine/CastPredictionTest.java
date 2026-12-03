package dev.sangwoo.celestialfall.engine;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * (2.159.0) A player's own skill as their client predicts it (CastPrediction): the cast begun here as the key goes down
 * is the server's once it tells of it, one it refused or never began stops, one only the server began is taken up.
 */
class CastPredictionTest {
    private final List<Long> stopped=new ArrayList<>();
    private final CastPrediction pred=new CastPrediction("test",stopped::add);

    @Test void aCastBegunHereIsTheServersOnceItTellsOfIt(){
        assertEquals(Prediction.STARTED,pred.press(100,true));
        pred.sent(1,Prediction.STARTED,100);
        pred.answer(1,true,106);
        // the server began it a round trip (and a short wait) after the press here
        assertEquals(100,pred.began(104,106));
        assertEquals(4,pred.offset());
        assertEquals(96,pred.here(100));
        for(long now=106;now<200;now++)pred.check(now);
        assertTrue(stopped.isEmpty());
        assertEquals(0,pred.undone);assertEquals(0,pred.adopted);
    }

    /**
     * (2.160.0) What a client keeps by its world clock (which cast drawn here the server's is, a press drawn here) is not
     * let go as that clock steps back (the server's word of the time over a lagging line, up to a second's worth): only
     * once it is older than its life, or from before a step back no lag makes. The 300 ms multiplayer check let Kageno's
     * pose's binding go at a one-tick step back and drew the pose twice.
     */
    @Test void aStepBackOfTheWorldClockLetsNothingKeptByItGo(){
        for(int back=0;back<=20;back++)assertFalse(CastPrediction.over(1000-back,1000,60),"a step back of "+back);
        assertFalse(CastPrediction.over(1060,1000,60));
        assertTrue(CastPrediction.over(1061,1000,60));
        assertTrue(CastPrediction.over(1000-CastPrediction.STEP_BACK-1,1000,60));
    }

    @Test void aPressTheServerRefusedStopsItsCastAsTheAnswerComes(){
        pred.press(100,true);pred.sent(1,Prediction.STARTED,100);
        pred.answer(1,false,106);
        assertEquals(List.of(100L),stopped);
        assertEquals(1,pred.undone);
        // and its word of a cast now is of another: no cast drawn here is it
        assertEquals(CastPrediction.NONE,pred.began(104,106));
    }

    @Test void aCastTheServerNeverBeganStopsOnceEveryPressIsAnsweredAndNoneComesForAWhile(){
        pred.press(100,true);pred.sent(1,Prediction.STARTED,100);
        // a press still on its way: it waits
        for(long now=100;now<106;now++)pred.check(now);
        assertTrue(stopped.isEmpty());
        pred.answer(1,true,106);
        for(long now=106;now<106+CastPrediction.GRACE;now++){pred.check(now);assertTrue(stopped.isEmpty(),"too soon at "+now);}
        pred.check(106+CastPrediction.GRACE);
        assertEquals(List.of(100L),stopped);
    }

    @Test void aCastOnlyTheServerBeganIsTakenUpAndOneDrawnHereLaterGivesWay(){
        assertEquals(Prediction.NOTHING,pred.press(100,false));
        pred.sent(1,Prediction.NOTHING,100);
        pred.answer(1,true,106);
        assertEquals(CastPrediction.NONE,pred.began(104,106));
        pred.adopted(pred.here(104),106);
        assertEquals(1,pred.adopted);
        assertTrue(stopped.isEmpty());
        // a cast drawn here the server never began, as late as one it began that this client never drew, gives way to it
        pred.press(120,true);pred.sent(2,Prediction.STARTED,120);
        assertEquals(CastPrediction.NONE,pred.began(90,121));
        pred.adopted(90,121);
        assertEquals(List.of(120L),stopped);
    }

    /**
     * The window a cast the server began is looked for in: from EARLY ticks before its press here (this client's world
     * clock may run a few ticks ahead of the server's: 2.159.0's fourth multiplayer check, a time stop begun there two
     * ticks before its press here) to LATE after (the round trip and the skill's own wait).
     */
    @Test void theWordOfACastFarLaterThanAnyPressIsNotTakenForOne(){
        pred.press(100,true);pred.sent(1,Prediction.STARTED,100);
        assertEquals(CastPrediction.NONE,pred.began(100+CastPrediction.LATE+1,110));
        assertEquals(CastPrediction.NONE,pred.began(100-CastPrediction.EARLY-1,110));
        assertEquals(100,pred.began(98,110),"begun there two ticks before its press here: this client's clock ahead");
    }

    /**
     * A held skill (a rush, an inhale) over a lagging line, its key pressed and let go at random: the server begins it as
     * the press comes if it is ready (refusing it else), ends it as the release comes or as it runs out, its cooldown
     * from its end; the client begins it as the key goes down if it judges it may (ready again as far as the server's
     * word of its end says), ends it as the key comes up. However late the line (0 to 8 ticks each way, steady), every
     * cast the server begins is the one drawn here: none drawn here is undone, none taken up (but the odd one right at a
     * cooldown's end while the client learns how the line lags), and each is drawn here as long as the server ran it.
     */
    @Test void aHeldSkillDrawnHereIsTheServersHoweverLateTheLine(){
        int checked=0,adopted=0;
        for(int up=0;up<=8;up++)for(int down=0;down<=8;down+=2)for(int run=0;run<6;run++){
            var r=exchange(new Random(run*131+up*17+down),up,down,false);
            assertEquals(0,r.undone,"undone at "+up+"/"+down+" run "+run+": "+r.why);
            // (a press right at a cooldown's end is left to the server while the client learns how the line lags: its first few casts)
            assertTrue(r.adopted<=CastPrediction.FEW,"adopted at "+up+"/"+down+" run "+run+": "+r.adopted+", "+r.why);
            assertEquals(r.serverCasts,r.bound+r.adopted,"each of the server's casts drawn here at "+up+"/"+down);
            // (one taken up is drawn from the server's word as it comes: as long as the server ran it only if it came in time)
            if(r.adopted==0)assertEquals(r.serverLengths,r.localLengths,"as long here as there at "+up+"/"+down+" run "+run);
            checked+=r.serverCasts;adopted+=r.adopted;
        }
        assertTrue(checked>400,"enough casts: "+checked);
        assertTrue(adopted<checked/50,"taken up "+adopted+" of "+checked);
    }
    /**
     * The same over a line whose lag jitters (each message 0 to 8 ticks, in order): what is drawn here is the server's;
     * a press right at a cooldown's end is left to the server (taken up a round trip on, as before the prediction), and
     * all but a very few drawn here are kept (one that came quicker than the line has ever been is taken back).
     */
    @Test void overAJitteringLineEveryCastIsDrawnHereOnceAndAlmostAlwaysAsItWasPressed(){
        int casts=0,undone=0,adopted=0;
        for(int run=0;run<200;run++){
            var r=exchange(new Random(run),4,4,true);
            assertEquals(r.serverCasts,r.bound+r.adopted,"each of the server's casts drawn here once, run "+run);
            casts+=r.serverCasts;undone+=r.undone;adopted+=r.adopted;
        }
        assertTrue(casts>500,"enough casts: "+casts);
        System.out.println("held skill over a jittering line: "+undone+" taken back, "+adopted+" taken up, of "+casts+" casts");
        // a cast drawn here and taken back is the worse (it shows and goes): judged on the least lag seen, all but none;
        // one taken up starts a round trip late, as before the prediction (a press right at the cooldown's end)
        assertTrue(undone<=casts/1000,"taken back "+undone+" of "+casts);
        assertTrue(adopted<casts/5,"taken up "+adopted+" of "+casts);
    }

    static final int LENGTH=60,COOLDOWN=40;
    record Result(int serverCasts,int bound,int undone,int adopted,List<Integer> serverLengths,List<Integer> localLengths,String why){}
    private record Msg(long at,int kind,int seq,long a,long b){}
    private static final int PRESS=0,RELEASE=1,ANSWER=2,START=3,END=4;

    /** One run of the held skill over the line: {@code up} and {@code down} ticks each way ({@code jitter}: each message's own, 0 to twice that, in order). */
    private static Result exchange(Random rng,int up,int down,boolean jitter){
        ArrayDeque<Msg> toServer=new ArrayDeque<>(),toClient=new ArrayDeque<>();
        long[] lastUp={0},lastDown={0};
        // the server
        boolean[] on={false};long[] start={0},ready={0};
        List<Integer> serverLengths=new ArrayList<>();int[] serverCasts={0};
        // the client
        List<Long> undone=new ArrayList<>();
        final long[] here={Long.MIN_VALUE},hereServer={Long.MIN_VALUE};final boolean[] hereOn={false};
        final long[] readyKnown={0};final boolean[] endHeard={true};
        List<Integer> localLengths=new ArrayList<>();
        var pred=new CastPrediction("held",s->{if(here[0]==s&&hereServer[0]==Long.MIN_VALUE){hereOn[0]=false;here[0]=Long.MIN_VALUE;undone.add(s);}});
        int[] bound={0};int seq=0;boolean key=false;
        long T=3000;
        // (the keys go still after T and the line drains: everything begun has ended and been heard of)
        for(long t=0;t<T+200;t++){
            // the server's tick: what has come, in order
            while(!toServer.isEmpty()&&toServer.peekFirst().at()<=t){
                var m=toServer.removeFirst();
                if(m.kind()==PRESS){
                    boolean ok=!on[0]&&t>=ready[0];
                    if(ok){on[0]=true;start[0]=t;serverCasts[0]++;lastDown[0]=send(toClient,rng,t,down,jitter,lastDown[0],START,0,t,0);}
                    lastDown[0]=send(toClient,rng,t,down,jitter,lastDown[0],ANSWER,m.seq(),ok?1:0,0);
                }else if(m.kind()==RELEASE){
                    if(on[0]){
                        on[0]=false;ready[0]=t+COOLDOWN;serverLengths.add((int)(t-start[0]));
                        lastDown[0]=send(toClient,rng,t,down,jitter,lastDown[0],END,0,start[0],ready[0]);
                    }
                    // (the engine answers a release too: it went through)
                    lastDown[0]=send(toClient,rng,t,down,jitter,lastDown[0],ANSWER,m.seq(),1,0);
                }
            }
            if(on[0]&&t-start[0]>=LENGTH){on[0]=false;ready[0]=t+COOLDOWN;serverLengths.add(LENGTH);lastDown[0]=send(toClient,rng,t,down,jitter,lastDown[0],END,0,start[0],ready[0]);}
            // the client's tick (the same world clock): the word that has come, then its own key
            while(!toClient.isEmpty()&&toClient.peekFirst().at()<=t){
                var m=toClient.removeFirst();
                switch(m.kind()){
                    case ANSWER->pred.answer(m.seq(),m.a()!=0,t);
                    case START->{
                        long at=pred.began(m.a(),t);
                        if(at!=CastPrediction.NONE){
                            // bound: it must be the one drawn here now
                            if(at!=here[0])throw new AssertionError("bound to "+at+" but "+here[0]+" is drawn here");
                            hereServer[0]=m.a();bound[0]++;
                        }else{
                            if(hereOn[0])localLengths.add((int)(t-here[0]));
                            here[0]=pred.took(m.a(),t);hereServer[0]=m.a();hereOn[0]=true;endHeard[0]=false;
                        }
                    }
                    case END->{
                        if(hereServer[0]==m.a()){
                            readyKnown[0]=m.b();endHeard[0]=true;
                            if(hereOn[0]){hereOn[0]=false;localLengths.add((int)Math.min(LENGTH,t-here[0]));}
                        }
                    }
                    default->{}
                }
            }
            pred.check(t);
            if(hereOn[0]&&t-here[0]>=LENGTH){hereOn[0]=false;localLengths.add(LENGTH);}
            if(t==T&&key){
                key=false;
                if(hereOn[0]){hereOn[0]=false;localLengths.add((int)(t-here[0]));}
                seq=(seq+1)&0xffff;pred.sent(seq,CastPrediction.RELEASED,t);
                lastUp[0]=send(toServer,rng,t,up,jitter,lastUp[0],RELEASE,seq,t,0);
            }
            if(t>=T)continue;
            if(!key&&rng.nextInt(12)==0){
                key=true;
                int did=pred.press(t,!hereOn[0]&&endHeard[0],readyKnown[0]<=0?Long.MIN_VALUE:readyKnown[0]);
                if(did==Prediction.STARTED){here[0]=t;hereServer[0]=Long.MIN_VALUE;hereOn[0]=true;endHeard[0]=false;}
                seq=(seq+1)&0xffff;pred.sent(seq,did,t);
                lastUp[0]=send(toServer,rng,t,up,jitter,lastUp[0],PRESS,seq,t,0);
            }else if(key&&rng.nextInt(20)==0){
                key=false;
                if(hereOn[0]){hereOn[0]=false;localLengths.add((int)(t-here[0]));}
                seq=(seq+1)&0xffff;pred.sent(seq,CastPrediction.RELEASED,t);
                lastUp[0]=send(toServer,rng,t,up,jitter,lastUp[0],RELEASE,seq,t,0);
            }
        }
        assertFalse(on[0],"the server's cast over");assertFalse(hereOn[0],"the cast drawn here over");
        return new Result(serverCasts[0],bound[0],pred.undone,pred.adopted,serverLengths,localLengths,pred.last);
    }
    private static long send(ArrayDeque<Msg> q,Random rng,long t,int lag,boolean jitter,long last,int kind,int seq,long a,long b){
        long at=t+(jitter?rng.nextInt(2*lag+1):lag);at=Math.max(at,last);
        q.addLast(new Msg(at,kind,seq,a,b));
        return at;
    }
}
