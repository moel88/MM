package dev.sangwoo.celestialfall.client.engine;

import static org.junit.jupiter.api.Assertions.*;

import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.isosang.IsosangSwings;
import dev.sangwoo.celestialfall.stand.KagenoSwings;
import dev.sangwoo.celestialfall.stand.StandSwings;
import dev.sangwoo.celestialfall.xchara.KnifeSwings;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/**
 * A character's prediction on this client (2.158.0, SwingClient.Kind): whatever order a client tick reads its key in
 * and takes the engine's turn, a press at a tick is taken after the machine's own turn at it, as the server takes a
 * press (engine.Swings.Combo.pressed: a press kept that comes due by then begins its swing first). The multiplayer
 * check found Gold Experience's punches, read at the client tick's end once the world's clock had gone on, missed a
 * press the server kept there (taken before the press kept already began its swing, it went to that one; the server
 * kept it for the swing after, which this client then never drew).
 */
class SwingClientTest {
    private static String state(Swings.Combo m){return m.combo+"@"+m.start+(m.queued?" kept":"")+" ready "+m.ready;}
    private static SwingClient.Kind kind(Swings.Combo m,List<String> drawn){
        return new SwingClient.Kind("test",m,new SwingClient.Hooks(){
            @Override public boolean mine(){return true;}
            @Override public boolean able(){return true;}
            @Override public void prepare(Swings.Machine machine){}
            @Override public void draw(int swing,long start){drawn.add(swing+"@"+start);}
            @Override public void stop(int swing,long start){}
        });
    }

    @Test void aPressReadBeforeTheEnginesTurnIsTakenAsTheServerTakesIt(){
        List<Supplier<Swings.Combo>> kinds=List.of(()->new StandSwings(StandSwings.STAR),()->new StandSwings(StandSwings.GOLD),KnifeSwings::new,IsosangSwings::predicting,KagenoSwings::new);
        for(var make:kinds)for(int run=0;run<200;run++){
            var random=new Random(2158L*53+run);
            var drawn=new ArrayList<String>();
            var client=make.get();var server=make.get();var k=kind(client,drawn);
            var begun=new ArrayList<String>();
            // the server's word of each tick comes before this client's next (no lag): the swings it began, and its swing
            var told=new ArrayList<long[]>();Swings.Told[] last={Swings.Told.NONE};
            Runnable began=()->{begun.add(server.combo+"@"+server.start);told.add(new long[]{server.combo,server.start,server.ready});};
            // a held key read every 2 ticks (or 1), and now and then the world's clock a tick on before the key is read
            int every=1+random.nextInt(2);long next=20+random.nextInt(4);
            for(long now=20;now<400;now++){
                for(var b:told)k.began((int)b[0],b[1],b[2],now);
                told.clear();k.prediction.answer(-1,false,last[0],now);
                boolean late=random.nextInt(3)==0;
                boolean held=(now/40)%3!=2;
                // the key read before the engine's turn this tick (at the end of the tick before, the clock gone on)
                if(late&&held&&now>=next){k.press(now);next=now+every;server.pressed(now,now,()->{},began);}
                k.tick(now);
                // the key read after it
                if(!late&&held&&now>=next){k.press(now);next=now+every;server.pressed(now,now,()->{},began);}
                // the server's own turn at its tick's end (no press is late here: its settling waits for none)
                server.settle(now);
                if(server.due()<=now){server.able=true;if(server.startKept(now)>0)began.run();}
                last[0]=server.told();
                assertEquals(state(server),state(client),"run "+run+" at "+now+" ("+(late?"read first":"read after")+")");
            }
            assertEquals(0,k.prediction.undone,"run "+run+": nothing undone: "+k.prediction.last);
            assertEquals(0,k.prediction.adopted,"run "+run+": nothing taken up: "+k.prediction.last);
            assertEquals(begun,drawn,"run "+run+": the same swings drawn here as begun there");
            assertFalse(drawn.isEmpty());
        }
    }
}
