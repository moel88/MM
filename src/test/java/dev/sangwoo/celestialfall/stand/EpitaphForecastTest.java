package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.combat.CombatState;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.stand.EpitaphMind.Step;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * What is foretold of a player King Crimson's H has caught (2.240.0, EpitaphForecast), on a plain floor: a client whose body does
 * what its hands did a second and a half before ({@link Feet}, Minecraft's own ground written down again here) tells of its
 * hands every tick, and what the server makes of it is where that body then goes and what it does, told a second and more
 * before it comes.
 */
class EpitaphForecastTest {
    /** The server's tick is their client's and this. */
    private static final int OFF=900;
    /** A plain floor at height 0 (with a wall at x). */
    private static final class Floor implements EpitaphMind.Land {
        double wall=Double.POSITIVE_INFINITY;
        @Override public double[] move(double x,double y,double z,double vx,double vy,double vz,boolean ground){return new double[]{x+.3+vx>wall?Math.max(0,wall-.3-x):vx,Math.max(-y,vy),vz};}
        @Override public boolean wet(double x,double y,double z){return false;}
        @Override public boolean floor(double x,double y,double z,double down){return true;}
        @Override public double[] way(double x,double y,double z,double[] to,long tick){return to;}
        @Override public boolean sees(double x,double y,double z,double[] to){return true;}
    }
    private static final class Who implements EpitaphForecast.Who {
        EpitaphKit.Basic basic=new EpitaphKit.Basic(3.35,s->StandSwings.STAR.contact()[s],p->new StandSwings(StandSwings.STAR));
        final Map<Integer,EpitaphKit.Hand> keys=new HashMap<>();final Map<Integer,Long> ready=new HashMap<>();
        /** The server's own line of their punches. */
        Swings.Combo line=new StandSwings(StandSwings.STAR);long dashReady;int holds;long held;
        @Override public EpitaphKit.Basic basic(){return basic;}
        @Override public Swings.Combo line(long now){var m=basic.machine().apply(null);m.take(line.combo,line.start,line.queued,line.ready);return m;}
        @Override public EpitaphKit.Hand hand(int code){return keys.get(code);}
        @Override public boolean may(EpitaphKit.Art art,long tick){for(var e:keys.entrySet())if(e.getValue().tap()==art||e.getValue().hold()==art)return tick>=ready.getOrDefault(e.getKey(),0L);return true;}
        @Override public double pace(){return .1;}
        @Override public boolean runs(){return true;}
        @Override public long dashReady(){return dashReady;}
        @Override public int holds(){return holds;}
        @Override public long held(){return held;}
    }
    /** Their hands in one tick. */
    private static final class Hand {
        int bits,forward,side,presses,downs,ups;float yaw;
        Hand walk(int f,int s){forward=f;side=s;return this;}
        Hand bits(int b){bits|=b;return this;}
        Hand down(int code){downs|=1<<code;return this;}
        Hand up(int code){ups|=1<<code;return this;}
        Hand hit(){presses++;return this;}
        Hand yaw(double degrees){yaw=(float)degrees;return this;}
        EpitaphWill at(int tick,EpitaphWill.Body b){return new EpitaphWill(tick,bits,forward,side,yaw,0,.5f,4,presses,downs,ups,b);}
    }
    private static final Hand IDLE=new Hand();
    /** Their body as Minecraft moves it, on their own client: a dash as EngineClient drives it. */
    private static final class Feet {
        double x,y,z,vx,vy,vz,pace=.1,wall=Double.POSITIVE_INFINITY;boolean ground=true,run,barred;int hop,dash=-1000;double dx,dz;
        void tick(int n,Hand h){
            int age=n-dash-1;boolean dashes=age>=0&&age<CombatState.DASH_TICKS&&!barred;
            if(dashes){double v=CombatState.dashSpeed(age);vx=dx*v;vz=dz*v;}
            run=(h.bits&EpitaphWill.RUN)!=0&&(h.forward!=0||h.side!=0)&&!dashes&&!barred&&(h.bits&EpitaphWill.GUARD)==0;
            if(hop>0)hop--;
            if(Math.abs(vx)<.003)vx=0;if(Math.abs(vy)<.003)vy=0;if(Math.abs(vz)<.003)vz=0;
            double r=Math.toRadians(h.yaw),along=Math.toRadians(h.yaw+Math.toDegrees(Math.atan2(-h.side,h.forward)));
            if((h.bits&EpitaphWill.JUMP)==0)hop=0;
            else if(ground&&hop==0){vy=.42;hop=10;if(run){vx-=Math.sin(along)*.2;vz+=Math.cos(along)*.2;}}
            double f=h.forward*.98,s=h.side*.98,l=Math.hypot(f,s);if(l>1){f/=l;s/=l;}
            double k=ground?pace:run?.026:.02;
            vx+=(s*Math.cos(r)-f*Math.sin(r))*k;vz+=(f*Math.cos(r)+s*Math.sin(r))*k;
            boolean stood=ground;double nx=x+.3+vx>wall?Math.max(0,wall-.3-x):vx,ny=Math.max(-y,vy);
            barred=nx!=vx;ground=ny!=vy&&vy<0;x+=nx;y+=ny;z+=vz;
            if(barred)vx=0;if(ny!=vy)vy=0;
            vx*=stood?.546:.91;vz*=stood?.546:.91;vy=(vy-.08)*.98;
            pace=.1*(run?1.3:1)*((h.bits&EpitaphWill.GUARD)!=0?.45:1);
            if((h.bits&EpitaphWill.DASH)!=0&&n>=dash+31&&(h.bits&EpitaphWill.GUARD)==0){dash=n;int fw=h.forward==0&&h.side==0?1:h.forward;double q=Math.hypot(fw,h.side);dx=(-Math.sin(r)*fw+Math.cos(r)*h.side)/q;dz=(Math.cos(r)*fw+Math.sin(r)*h.side)/q;}
        }
        EpitaphWill.Body body(){return new EpitaphWill.Body((float)vx,(float)vy,(float)vz,0,ground,barred,(float)pace);}
    }
    /** One caught at their tick 100, their hands as {@code hands} have them (null: at rest), for {@code ticks}. */
    private static final class Play {
        final Who who=new Who();final Floor floor=new Floor();final Feet feet=new Feet();final IntFunction<Hand> hands;final EpitaphForecast f;
        final long end;/** What was told, by its tick, and when; where the body really was, by the server's tick. */
        final TreeMap<Long,Step> told=new TreeMap<>();final Map<Long,Long> when=new HashMap<>();final TreeMap<Long,double[]> was=new TreeMap<>();
        int broken;/** Whether the server does what comes of their keys (not: it turns every one down). */boolean does=true;
        Play(IntFunction<Hand> hands){this(hands,100+OFF+200);}
        Play(IntFunction<Hand> hands,long end){this.hands=hands;this.end=end;f=new EpitaphForecast(who,floor,(x,y,z,w,foe)->new float[]{w.yaw(),w.pitch()},end);}
        private Hand hand(int n){var h=n<100?null:hands.apply(n);return h==null?IDLE:h;}
        /** (each of their ticks: the body goes by its late keys, their word of it goes out, and the server's tick ends; then the keys that come to it before its next) */
        void tick(int n){
            if(n==100)assertTrue(f.hears(IDLE.at(99,feet.body())));
            feet.wall=floor.wall;feet.tick(n,hand(n-EPITAPH_DELAY));long now=n+OFF;was.put(now,new double[]{feet.x,feet.y,feet.z});
            assertTrue(f.hears(hand(n).at(n,feet.body())));
            if(f.on()&&!f.holds(now,feet.x,feet.y,feet.z)){f.stops();broken++;told.tailMap(now,false).clear();}
            if(!f.on())assertTrue(f.begins(now,feet.x,feet.y,feet.z)||now>=end);
            if(does)serves(n,now);
            if(!f.on())return;
            for(var s:f.plan(now)){
                assertTrue(s.tick()>now&&s.tick()<=now+EPITAPH_PLAN&&s.tick()<=end,"told of "+(s.tick()-now)+" ticks on");
                assertNull(told.put(s.tick(),s),"told twice of the same tick");when.put(s.tick(),now);
            }
        }
        private void serves(int n,long now){
            // (what a screen of theirs took never comes)
            for(int i=n-EPITAPH_DELAY+2;i<=n;i++)if((hand(i).bits&EpitaphWill.VOID)!=0)return;
            var h=hand(n-EPITAPH_DELAY+1);int asks=h.presses>0?h.presses:(h.bits&EpitaphWill.ATTACK)!=0&&now%2==0?1:0;
            if(who.line.startKept(now)>0)f.did(now,EpitaphForecast.BASIC,who.line.combo,false);
            while(asks-->0)if(who.line.request(now)==Swings.STARTED)f.did(now,EpitaphForecast.BASIC,who.line.combo,false);
            var s=told.get(now);if(s!=null&&(s.act()==EpitaphForecast.PRESS||s.act()==EpitaphForecast.LET))f.did(now,s.act(),s.code(),false);
        }
        Play run(int ticks){for(int n=100;n<100+ticks;n++)tick(n);return this;}
        /** The steps that do something of the kind, by their client's own ticks. */
        List<Integer> acts(int act){var out=new ArrayList<Integer>();for(var s:told.values())if(s.act()==act)out.add((int)(s.tick()-OFF));return out;}
        /** How far what was told was from where they came to be, at most, from the tick {@code from} on. */
        double off(int from){double m=0;for(var e:was.entrySet()){var s=told.get(e.getKey());if(s==null||e.getKey()<from+OFF)continue;double[] p=e.getValue();m=Math.max(m,Math.hypot(Math.hypot(s.x()-p[0],s.z()-p[2]),s.y()-p[1]));}return m;}
    }
    // ───────────────────────────── where they go ─────────────────────────────

    /** They walk, run, jump, turn, stop and dash: where they will be was told a second before, to the hair. */
    @Test void whereTheyGoIsKnown(){
        IntFunction<Hand> hands=n->{
            int t=n-100;var h=new Hand().yaw(t*2.5);
            if(t<20)return h.walk(1,0);
            if(t<50)return h.walk(1,1).bits(EpitaphWill.RUN|(t%17<3?EpitaphWill.JUMP:0));
            if(t<60)return h;
            if(t==62)return h.walk(0,-1).bits(EpitaphWill.DASH);
            if(t<80)return h.walk(0,-1);
            if(t<110)return h.walk(-1,0).bits(EpitaphWill.JUMP);
            return h.walk(1,-1).bits(EpitaphWill.RUN);
        };
        var p=new Play(hands).run(190);
        assertEquals(0,p.broken);assertTrue(p.off(100)<.02,"off by "+p.off(100));
        // every tick was told of, a second and a little before it came
        for(int n=100+EPITAPH_PLAN;n<290;n++){long t=n+OFF;assertNotNull(p.told.get(t));assertTrue(t-p.when.get(t)>=EPITAPH_LEAD+1,"told only "+(t-p.when.get(t))+" ticks before");}
        double[] at=p.was.lastEntry().getValue();assertTrue(Math.hypot(at[0],at[2])>4);
    }
    /** Minecraft's own numbers come out of it: a walk of 4.317 blocks a second, a run of 5.612, a jump 1.252 high. */
    @Test void theyWalkAsMinecraftHasThem(){
        for(int run:new int[]{0,EpitaphWill.RUN}){
            var p=new Play(n->new Hand().walk(1,0).bits(run)).run(120);long t=210+OFF;
            assertEquals(run==0?4.317:5.612,(p.told.get(t).z()-p.told.get(t-20).z()),.01);assertEquals(run!=0,p.told.get(t).run());
        }
        var p=new Play(n->new Hand().bits(n<103?EpitaphWill.JUMP:0)).run(120);double top=0;for(var s:p.told.values())top=Math.max(top,s.y());
        assertEquals(1.252,top,.001);assertTrue(p.off(100)<1e-3);
        // a guard and a wall slow them and stop them
        p=new Play(n->new Hand().walk(1,0).bits(EpitaphWill.GUARD)).run(120);long t=210+OFF;
        assertEquals(4.317*.45,p.told.get(t).z()-p.told.get(t-20).z(),.01);assertTrue(p.told.get(t).guard());
        p=new Play(n->new Hand().walk(0,1).bits(EpitaphWill.RUN));p.floor.wall=3;p.run(150);
        assertEquals(2.7,p.told.lastEntry().getValue().x(),1e-6);assertTrue(p.off(100)<.05,"off by "+p.off(100));assertEquals(0,p.broken);
    }
    /** A dash goes the way they looked as they pressed it, seven ticks from the one after, and the next only once it is ready. */
    @Test void aDashIsForetold(){
        var p=new Play(n->n==110?new Hand().yaw(90).bits(EpitaphWill.DASH):n==125||n==142?new Hand().walk(0,1).bits(EpitaphWill.DASH):null).run(150);
        assertEquals(List.of(110+EPITAPH_DELAY,142+EPITAPH_DELAY),p.acts(EpitaphForecast.DASH));
        var first=p.told.get(110L+EPITAPH_DELAY+OFF);assertEquals(90,first.yaw(),1e-3);assertEquals((1+1)*3+1,first.swing());
        double far=p.told.get(150L+EPITAPH_DELAY-10+OFF).x();assertEquals(-5.75,far,.5);assertTrue(p.off(100)<.02,"off by "+p.off(100));
    }
    /** Pushed a little by something unforeseen they are followed without a leap; thrown far off, it is another future. */
    @Test void aPushIsTakenIn(){
        var p=new Play(n->new Hand().walk(1,0));for(int n=100;n<150;n++)p.tick(n);
        p.feet.x+=.5;for(int n=150;n<200;n++)p.tick(n);
        assertEquals(0,p.broken);double x=Double.NaN,z=0;
        for(var s:p.told.values()){if(!Double.isNaN(x))assertTrue(Math.hypot(s.x()-x,s.z()-z)<.33,"it leaps "+Math.hypot(s.x()-x,s.z()-z));x=s.x();z=s.z();}
        assertTrue(p.off(195)<.03,"off by "+p.off(195));
        p.feet.x+=3;p.tick(200);assertEquals(1,p.broken);assertTrue(p.told.lastEntry().getValue().x()>3);
    }

    // ───────────────────────────── what they do ─────────────────────────────

    /** Punches pressed one after another: each swing's step is where the server will have it, its blow where it lands; pressed too often they come to the same combo. */
    @Test void theirPunchesComeAsPressed(){
        var step=StandSwings.STAR.step();
        var p=new Play(n->n==110?new Hand().hit():null).run(60);
        assertEquals(List.of(110+EPITAPH_DELAY-1),p.acts(EpitaphForecast.BASIC));
        assertTrue(p.told.get(110L+EPITAPH_DELAY-1+StandSwings.STAR.contact()[1]+OFF).blow());
        // held down, or hammered
        for(int way=0;way<2;way++){
            int w=way;p=new Play(n->n<110||n>=170?null:w==0?new Hand().bits(EpitaphWill.ATTACK):n%3==0?new Hand().hit():null).run(110);
            var at=p.acts(EpitaphForecast.BASIC);assertTrue(at.size()>=4,"only "+at);
            for(int i=0;i<at.size();i++)assertEquals(i%4+1,p.told.get((long)at.get(i)+OFF).swing());
            for(int i=1;i<4;i++)assertTrue(at.get(i)-at.get(i-1)>=step[i],"too close: "+at);
        }
    }
    /** R tapped and R held are two skills: which it is is known as the key comes up, or eight ticks after it went down. */
    @Test void tappedAndHeldAreTold(){
        var tap=EpitaphKit.concept(SkillKeys.R);var hold=EpitaphKit.concept(SkillKeys.T);
        IntFunction<Hand> hands=n->n==110?new Hand().down(SkillKeys.R):n==114?new Hand().up(SkillKeys.R):n==150?new Hand().down(SkillKeys.R):n==165?new Hand().up(SkillKeys.R):null;
        var p=new Play(hands);p.who.keys.put(SkillKeys.R,new EpitaphKit.Hand(tap,hold));p.run(120);
        int first=114+EPITAPH_DELAY-1,second=150+EpitaphKit.HOLD+EPITAPH_DELAY-1;
        assertEquals(List.of(first,second),p.acts(EpitaphForecast.PRESS));
        assertSame(tap,p.told.get((long)first+OFF).art());assertSame(hold,p.told.get((long)second+OFF).art());
        assertTrue(p.told.get((long)first+tap.contact()+OFF).blow()&&p.told.get((long)second+hold.contact()+OFF).blow());
        // one that makes no difference is used as it goes down
        p=new Play(hands);p.who.keys.put(SkillKeys.R,new EpitaphKit.Hand(tap,null));p.run(120);
        assertEquals(List.of(110+EPITAPH_DELAY-1,150+EPITAPH_DELAY-1),p.acts(EpitaphForecast.PRESS));
    }
    /** A rush lasts as long as its key was held, its longest at most, and walks as it is let; nothing else comes of their hands meanwhile. */
    @Test void aRushLastsAsLongAsItsKey(){
        var rush=EpitaphKit.concept(SkillKeys.E);
        for(int held:new int[]{25,90}){
            var p=new Play(n->n==110?new Hand().down(SkillKeys.E):n==110+held?new Hand().up(SkillKeys.E):n==115?new Hand().hit():null);
            p.who.keys.put(SkillKeys.E,new EpitaphKit.Hand(rush,null));p.run(170);int from=110+EPITAPH_DELAY-1;
            assertEquals(List.of(from),p.acts(EpitaphForecast.PRESS));assertEquals(List.of(from+Math.min(held,rush.most())),p.acts(EpitaphForecast.LET));
            assertEquals(List.of(),p.acts(EpitaphForecast.BASIC));
        }
    }
    /** A key whose skill is not ready yet by then does nothing. */
    @Test void whatIsNotReadyDoesNotCome(){
        var a=EpitaphKit.concept(SkillKeys.R);
        for(int late=0;late<2;late++){
            var p=new Play(n->n==110?new Hand().down(SkillKeys.R):null);p.who.keys.put(SkillKeys.R,new EpitaphKit.Hand(a,null));
            p.who.ready.put(SkillKeys.R,(long)110+EPITAPH_DELAY-1+OFF+late);p.run(80);
            assertEquals(1-late,p.acts(EpitaphForecast.PRESS).size());
        }
    }
    /** The guard is up for as long as its key was held, and neither a punch nor a dash comes out of it. */
    @Test void theirGuardIsTold(){
        var p=new Play(n->n<110||n>=130?null:(n==115?new Hand().hit():n==120?new Hand().bits(EpitaphWill.DASH):new Hand()).bits(EpitaphWill.GUARD)).run(80);
        for(var s:p.told.values())assertEquals(s.tick()>=110+EPITAPH_DELAY+OFF&&s.tick()<130+EPITAPH_DELAY+OFF,s.guard(),"at "+(s.tick()-OFF));
        assertEquals(List.of(),p.acts(EpitaphForecast.BASIC));assertEquals(List.of(),p.acts(EpitaphForecast.DASH));
    }

    // ───────────────────────────── held to what they did ─────────────────────────────

    /** What they were seen to do as foretold keeps the future; what never came, and what came unforetold, breaks off what hangs on it. */
    @Test void itIsHeldToWhatTheyDid(){
        IntFunction<Hand> hands=n->n==110||n==118||n==126?new Hand().hit():null;int lands=110+EPITAPH_DELAY-1;
        var p=new Play(hands).run(80);
        assertEquals(0,p.broken);assertEquals(List.of(lands,lands+8,lands+16),p.acts(EpitaphForecast.BASIC));
        // the server never did any of it (they were not able to): the second and the third are a combo's first then
        p=new Play(hands);p.does=false;p.run(80);
        assertTrue(p.broken>=1);
        // something nobody foresaw, and nothing hangs on it: the future goes on
        p=new Play(n->null);p.does=false;for(int n=100;n<140;n++)p.tick(n);p.f.did(140+OFF,EpitaphForecast.PRESS,SkillKeys.Z,false);p.tick(140);assertEquals(0,p.broken);
        // …and a skill they are held in by it: what was to come in that time does not
        var a=EpitaphKit.concept(SkillKeys.R);p=new Play(n->n==130?new Hand().hit():null);p.does=false;p.who.keys.put(SkillKeys.R,new EpitaphKit.Hand(a,null));
        for(int n=100;n<=150;n++)p.tick(n);assertEquals(List.of(159),p.acts(EpitaphForecast.BASIC));
        p.f.did(150+OFF,EpitaphForecast.PRESS,SkillKeys.R,false);p.tick(151);assertEquals(1,p.broken);assertEquals(List.of(),p.acts(EpitaphForecast.BASIC));
    }
    /** A screen opened over their keys: nothing they had done before it comes, and it is told anew. */
    @Test void whatAScreenTookDoesNotCome(){
        var p=new Play(n->n==110||n==112?new Hand().hit():n==125?new Hand().bits(EpitaphWill.VOID):n==130?new Hand().hit():null).run(100);
        assertEquals(1,p.broken);assertEquals(List.of(130+EPITAPH_DELAY-1),p.acts(EpitaphForecast.BASIC));
    }
    /** Nothing is told past its end, and nothing is known before a word of theirs. */
    @Test void itEndsWithIt(){
        var p=new Play(n->new Hand().walk(1,0),100+OFF+60).run(90);assertEquals(100L+OFF+60,(long)p.told.lastKey());
        var f=new EpitaphForecast(new Who(),new Floor(),(x,y,z,w,foe)->new float[2],2000);
        assertFalse(f.knows());assertFalse(f.begins(1000,0,0,0));assertFalse(f.holds(1000,0,0,0));assertTrue(f.plan(1000).isEmpty());
        // (a word that goes back in time is not taken)
        assertTrue(f.hears(IDLE.at(50,EpitaphWill.Body.NONE)));assertFalse(f.hears(IDLE.at(50,EpitaphWill.Body.NONE)));assertFalse(f.hears(IDLE.at(49,EpitaphWill.Body.NONE)));assertTrue(f.hears(IDLE.at(51,EpitaphWill.Body.NONE)));
        assertFalse(f.hears(IDLE.at(5000,EpitaphWill.Body.NONE)));
    }
    /** A key they held down as they were caught goes on until its going up has come. */
    @Test void aRushTheyAreCaughtInGoesOn(){
        var rush=EpitaphKit.concept(SkillKeys.E);
        var p=new Play(n->n==108?new Hand().up(SkillKeys.E):null);p.who.keys.put(SkillKeys.E,new EpitaphKit.Hand(rush,null));p.who.holds=SkillKeys.E;p.who.held=95+OFF;
        p.run(60);assertEquals(List.of(),p.acts(EpitaphForecast.PRESS));assertEquals(List.of(108+EPITAPH_DELAY-1),p.acts(EpitaphForecast.LET));
    }
}
