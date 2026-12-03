package dev.sangwoo.celestialfall;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.Prediction;
import dev.sangwoo.celestialfall.engine.Rewind;
import dev.sangwoo.celestialfall.samurai.SamuraiRules;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * (2.160.0) Kageno's and the samurai's skills on the combat engine: the rules their server and their presser's client
 * now share (T's hold decided by its presser, T held's slashes as judged on both sides, H's press bound by its glow,
 * the samurai's G drawn at its press held to the server's clock), each at every lag the engine allows.
 */
final class KagenoEnginePortTest {
    /** T held's slashes as the server judged them before 2.160.0 (KagenoManager's tick, inline): the sweep a slash made this tick, null if none. */
    private static double[] oldSweep(int i,int age,double end){
        double from=Math.max(0,KagenoRules.rushSlash(i,age-1)),to=Math.min(end,KagenoRules.rushSlash(i,age));
        if(to<0||age>KagenoRules.RUSH_SLASHES[i]&&to<=from)return null;
        return new double[]{from,to};
    }
    @Test void tHeldsSlashSweepsAreTheOldInlineRule(){
        var random=new Random(160);
        for(int n=0;n<20000;n++){
            int i=random.nextInt(KagenoRules.RUSH_SLASHES.length),age=random.nextInt(60)-5;
            double end=random.nextBoolean()?KagenoRules.RUSH_RANGE:1+random.nextDouble()*(KagenoRules.RUSH_RANGE-1);
            var old=oldSweep(i,age,end);var now=KagenoRules.rushSweep(i,age,end);
            if(old==null){assertNull(now,"slash "+i+" age "+age);continue;}
            assertNotNull(now,"slash "+i+" age "+age);assertArrayEquals(old,now,0);
        }
    }

    /**
     * The server's side of T's hold on the engine as KagenoManager has it (tKey, input's T_DOWN, the tick's lapse): the
     * key's going down taken at {@code downAt} (its clock) with its presser's {@code downPressed}; the word that ends it.
     */
    private static final class Server {
        long press=-1,holdPressed=-1;boolean engineHold;final List<Integer> cast=new ArrayList<>();
        boolean down(long now,long pressed){if(press>=0)return false;press=now;engineHold=true;holdPressed=pressed;return true;}
        boolean word(long now,long pressed,boolean held){
            if(press<0||!engineHold)return false;
            if(held&&!KagenoRules.heldLong(press,holdPressed,now,pressed))return false;
            press=-1;engineHold=false;cast.add(held?KagenoRules.RUSH:KagenoRules.T);return true;
        }
        void tick(long now){if(press>=0&&engineHold&&KagenoRules.holdLapsed(press,now)){press=-1;engineHold=false;}}
    }
    /**
     * T's hold at every one-way lag the engine allows (0 to 8 ticks) and a line that jitters up to 8 ticks (in order):
     * whatever its presser's client decided (a tap let go before HOLD, or T held as it reached HOLD) is what the server
     * casts, never refused, never given up for lateness.
     */
    @Test void tsHoldIsWhatItsPresserDecidedAtAnyLag(){
        var random=new Random(2160);
        for(int lag=0;lag<=Rewind.MAX;lag++)for(int jitter=0;jitter<=Rewind.MAX;jitter++)for(int n=0;n<300;n++){
            var server=new Server();
            long down=1000+random.nextInt(50);
            // let go: a tap (before HOLD), or held on past HOLD (decided as it reaches HOLD)
            long up=down+1+random.nextInt(KagenoRules.HOLD*3);
            boolean held=KagenoRules.heldBy(down,up);
            long word=held?down+KagenoRules.HOLD:up;
            // sent at a local tick, there one way on (its clock ahead by the way) and one way more, jittered, in order
            long j1=random.nextInt(jitter+1),j2=random.nextInt(jitter+1);
            long downThere=down+2L*lag+j1,wordThere=Math.max(downThere,word+2L*lag+j2);
            for(long t=downThere-1;t<=wordThere;t++){
                if(t==downThere)assertTrue(server.down(t,down));
                if(t==wordThere)assertTrue(server.word(t,word,held),"lag "+lag+" jitter "+jitter+" held "+held);
                if(t<wordThere)server.tick(t);
            }
            assertEquals(List.of(held?KagenoRules.RUSH:KagenoRules.T),server.cast);
        }
    }
    @Test void aHoldWithNoWordIsGivenUpAndAnEarlyHeldWordIsRefused(){
        var server=new Server();assertTrue(server.down(100,90));
        for(long t=100;t<=100+KagenoRules.HOLD+KagenoRules.HOLD_WAIT;t++)server.tick(t);
        assertTrue(server.press>=0,"still held within HOLD + HOLD_WAIT");
        server.tick(101+KagenoRules.HOLD+KagenoRules.HOLD_WAIT);
        assertTrue(server.press<0,"given up after");
        assertFalse(server.word(160,99,true));
        // T held claimed before its presser held it HOLD ticks: refused (its key still down there)
        var early=new Server();assertTrue(early.down(200,190));
        assertFalse(early.word(209,190+KagenoRules.HOLD-1,true));assertTrue(early.press>=0);
        // an old client's (untimed): HOLD ticks on the server's clock
        assertTrue(KagenoRules.heldLong(200,-1,208,-1));assertFalse(KagenoRules.heldLong(200,-1,207,-1));
    }

    /**
     * H drawn here at its press: the server's word of its glow, as it comes (this client's now its start), binds the
     * press (KagenoCastClient.glow) and its cast, 10 ticks on, is the one drawn here (its press's tick, the cast's start
     * less the glow, within the prediction's window), at every lag and jitter; nothing taken back.
     */
    @Test void hsGlowBindsItsPressAtAnyLag(){
        var random=new Random(7);
        for(int lag=0;lag<=Rewind.MAX;lag++)for(int jitter=0;jitter<=Rewind.MAX;jitter++)for(int n=0;n<40;n++){
            var undone=new ArrayList<Long>();
            var h=new CastPrediction("h",undone::add);
            long press=500+random.nextInt(100);
            assertEquals(Prediction.STARTED,h.press(press,true,Long.MIN_VALUE));h.sent(1,Prediction.STARTED,press);
            long begin=press+2L*lag+random.nextInt(jitter+1);
            long heard=begin+random.nextInt(jitter+1);
            // the answer comes with (or just after) the glow's word, on this client's ticks
            for(long t=press;t<=heard+20;t++){
                if(t==heard){assertEquals(press,h.began(t,t),"lag "+lag);h.answer(1,true,t);}
                h.check(t);
            }
            assertTrue(undone.isEmpty(),"nothing taken back");
            long castStart=begin+dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS,its=castStart-dev.sangwoo.celestialfall.combat.CutsceneGlow.TICKS;
            // (CastPrediction's window, as KagenoCastClient.heard binds it: 5 ticks before the press, 40 after)
            assertTrue(its>=press-5&&its-press<=40,"its cast bound to the press");
        }
    }

    /**
     * The samurai's G drawn at its press: before the server's start is heard it runs on and is held short of the dash;
     * once heard it runs on with the server's clock from where it was, never back, reaching the dash (held short of it)
     * as the server does; at every lag, the server's word of its cutscene then takes it on with no more than a tick's
     * jump (the jitter's own); its first moment the same as the server's flash's (no frame of it skipped).
     */
    @Test void theSamuraisGDrawnAtItsPressIsHeldToTheServersClock(){
        float held=SamuraiRules.DASH-SamuraiRules.HELD_SHORT;
        assertEquals(0,SamuraiRules.predictedAge(0,0,0,0,false));
        assertEquals(7.5f,SamuraiRules.predictedAge(7.5f,0,0,0,false));
        assertEquals(held,SamuraiRules.predictedAge(40,0,0,0,false));
        var random=new Random(11);
        for(int lag=0;lag<=Rewind.MAX;lag++)for(int jitter=0;jitter<=3;jitter++)for(int n=0;n<60;n++){
            // ticks on this client's clock from the press; the server begins it 2 lags (and jitter) on, its start heard a lag later
            int j1=random.nextInt(jitter+1),j2=random.nextInt(jitter+1),j3=random.nextInt(jitter+1);
            float begin=2f*lag+j1,heard=begin+j2;
            float scene=begin+SamuraiRules.DASH+j3;
            float bindAge=SamuraiRules.predictedAge(heard,0,0,0,false),bindServer=0;
            float last=-1;
            for(int frame=0;frame<=(int)(scene*3)+6;frame++){
                float t=frame/3f,age;
                if(t<heard)age=SamuraiRules.predictedAge(t,0,0,0,false);
                else if(t<scene)age=SamuraiRules.predictedAge(t,bindServer+(t-heard),bindAge,bindServer,true);
                else age=SamuraiRules.DASH+(t-scene);
                assertTrue(age>=last-1e-4f,"never back: lag "+lag+" frame "+frame);
                if(t<scene)assertTrue(age<=held+1e-4f,"held short of the dash before its cutscene");
                if(last>=0&&t>=scene&&t-1/3f<scene)assertTrue(age-last<=1/3f+jitter+1.01f,"a jump of the jitter's at most: "+(age-last));
                last=age;
            }
        }
        // the server's start heard as it began (no lag): it runs on exactly as the server's
        for(float s=0;s<SamuraiRules.DASH-1;s+=.25f)assertEquals(Math.min(s,held),SamuraiRules.predictedAge(s,s,0,0,true),1e-4);
    }
}
