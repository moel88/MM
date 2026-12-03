package dev.sangwoo.celestialfall.xchara;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayDeque;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** (2.160.0) X Chara's hack as its user's client predicts it (HackToggles): turned here at Q's press, held to the server's bit. */
class HackTogglesTest {
    @Test void aPressTurnsItHereAndTheServersTurnBindsIt(){
        var h=new HackToggles();
        assertFalse(h.on(false));assertEquals(Long.MIN_VALUE,h.observe(false));
        h.pressed(100);
        assertTrue(h.on(false),"turned here at once");
        assertEquals(100,h.observe(true),"the server's turn is that press's");
        assertTrue(h.on(true));assertFalse(h.waiting());
    }
    @Test void aPressNotTakenTurnsBackAndTheServersOwnTurnIsItsOwn(){
        var h=new HackToggles();h.observe(true);
        h.pressed(10);assertFalse(h.on(true));
        assertTrue(h.refused(10));assertTrue(h.on(true),"turned back as the server has it");
        // its user's hack turned off by the server alone (dead, say): none of this client's
        assertEquals(Long.MIN_VALUE,h.observe(false));assertFalse(h.on(false));
    }
    /** Q pressed now and then over a lagging line: what is drawn here comes to the server's once its word is in, whatever it took. */
    @Test void overALaggingLineWhatIsDrawnHereComesToTheServers(){
        for(int lag=0;lag<=8;lag++)for(int run=0;run<200;run++){
            var r=new Random(2160L*7+lag*131+run);var h=new HackToggles();
            boolean server=false;h.observe(false);
            var toServer=new ArrayDeque<long[]>();var toClient=new ArrayDeque<long[]>();long next=0;
            for(long t=0;t<400;t++){
                // the client: words that came (an answer and, if it turned, the bit at its tick's end)
                while(!toClient.isEmpty()&&toClient.peekFirst()[0]<=t){var w=toClient.removeFirst();
                    if(w[1]==0&&w[3]==0)h.refused(w[2]);
                    if(w[1]==1)h.observe(w[3]==1);}
                if(t<380&&r.nextInt(12)==0){h.pressed(t);toServer.addLast(new long[]{t+lag,t});}
                // the server: the presses that came (its rate: one in HACK_RATE ticks)
                while(!toServer.isEmpty()&&toServer.peekFirst()[0]<=t){var p=toServer.removeFirst();
                    boolean ok=t>=next&&r.nextInt(10)>0;if(ok){server=!server;next=t+XCharaRules.HACK_RATE;}
                    toClient.addLast(new long[]{t+lag,0,p[1],ok?1:0});
                    if(ok)toClient.addLast(new long[]{t+lag,1,p[1],server?1:0});}
            }
            for(long t=400;t<400+lag+2;t++)while(!toClient.isEmpty()&&toClient.peekFirst()[0]<=t){var w=toClient.removeFirst();
                if(w[1]==0&&w[3]==0)h.refused(w[2]);
                if(w[1]==1)h.observe(w[3]==1);}
            assertFalse(h.waiting(),"lag "+lag+" run "+run+": nothing left on its way");
            assertEquals(server,h.on(server),"lag "+lag+" run "+run);
        }
    }
}
