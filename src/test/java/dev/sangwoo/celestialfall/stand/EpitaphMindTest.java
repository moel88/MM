package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.Swings;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongFunction;
import org.junit.jupiter.api.Test;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The mind that plays a boss or a dummy King Crimson's H has caught (2.239.0; 2.240.0: a player's own keys do), run on a plain
 * floor: what it makes up is a second and a half ahead, is never changed, can be done by the character it plays (its own
 * line of swings takes every press), and meets one who goes on as they did.
 */
class EpitaphMindTest {
    private static final double PACE=.2806;
    /** A plain floor at height 0 (with a wall, or an edge at x). */
    private static final class Floor implements EpitaphMind.Land {
        double wall=Double.POSITIVE_INFINITY,edge=Double.POSITIVE_INFINITY;
        @Override public double[] move(double x,double y,double z,double vx,double vy,double vz,boolean ground){
            double nx=x+.3+vx>wall?Math.max(0,wall-.3-x):vx;
            double ny=x<=edge+.3?Math.max(-y,vy):vy;
            return new double[]{nx,ny,vz};
        }
        @Override public boolean wet(double x,double y,double z){return false;}
        @Override public boolean floor(double x,double y,double z,double down){return x<=edge;}
        @Override public double[] way(double x,double y,double z,double[] to,long tick){return to;}
        @Override public boolean sees(double x,double y,double z,double[] to){return true;}
    }
    private record Fighter(EpitaphKit.Basic basic,List<EpitaphKit.Art> e,List<EpitaphKit.Art> r) implements EpitaphMind.Fighter {
        @Override public Swings.Combo line(long now){return basic.machine().apply(null);}
        @Override public List<EpitaphKit.Art> arts(int code){return code==SkillKeys.E?e:code==SkillKeys.R?r:List.of();}
        @Override public boolean may(EpitaphKit.Art art,long tick){return true;}
        @Override public double pace(){return PACE;}
    }
    private static EpitaphKit.Basic star(){return new EpitaphKit.Basic(3.35,s->StandSwings.STAR.contact()[s],p->new StandSwings(StandSwings.STAR));}
    private static EpitaphKit.Basic kageno(){return new EpitaphKit.Basic(3.1,s->KagenoRules.M1_HIT,p->new KagenoSwings());}
    /** What {@code minds} make up over H's time, each tick told of the one they fight as they are then ({@code foe}: where at a tick, as seen now). */
    private static List<List<EpitaphMind.Step>> run(List<EpitaphMind> minds,double[][] from,LongFunction<EpitaphMind.Foe> foe){
        var out=new ArrayList<List<EpitaphMind.Step>>();
        for(int i=0;i<minds.size();i++){minds.get(i).begin(1000,from[i][0],0,from[i][1],0,0,true);out.add(new ArrayList<>());}
        for(long now=1000;now<=1200;now++)for(int i=0;i<minds.size();i++){
            var more=minds.get(i).plan(now,foe.apply(now));
            for(var st:more){
                assertTrue(st.tick()<=1200&&st.tick()<=now+EPITAPH_DELAY,"made up too far");
                if(st.act()!=EpitaphMind.NOTHING)assertTrue(st.tick()>=now+EPITAPH_DELAY,"a key was made up only "+(st.tick()-now)+" ticks ahead");
            }
            out.get(i).addAll(more);
        }
        return out;
    }
    private static List<EpitaphMind.Step> alone(EpitaphMind.Fighter who,EpitaphMind.Land land,long seed,double[] from,LongFunction<EpitaphMind.Foe> foe){
        var band=new ArrayList<EpitaphMind>();band.add(new EpitaphMind(who,land,band,1200,seed));
        return run(band,new double[][]{from},foe).get(0);
    }
    /** Every step is one tick on from the last and no leap; every press is one the character's own line takes; nothing is left under way as it ends. */
    private static void check(EpitaphMind.Fighter who,List<EpitaphMind.Step> steps){
        assertEquals(200,steps.size());
        var line=who.line(1000);long t=1000;double x=Double.NaN,z=0;int held=-1;long free=0;
        for(var st:steps){
            assertEquals(++t,st.tick());
            if(!Double.isNaN(x))assertTrue(Math.hypot(st.x()-x,st.z()-z)<=PACE*1.6,"it jumps "+Math.hypot(st.x()-x,st.z()-z)+" at "+t);
            x=st.x();z=st.z();
            if(st.act()==EpitaphMind.BASIC){
                assertTrue(t>=free&&held<0,"a blow in the middle of a skill");
                assertEquals(Swings.STARTED,line.request(t),"the press at "+(t-1000)+" would not go through");
                assertEquals(st.swing(),line.combo);
            }
            if(st.act()==EpitaphMind.PRESS){
                assertTrue(t>=free&&held<0);if(line.combo>0)assertTrue(t>=line.start+line.length(line.combo));
                line.combo=0;line.queued=false;if(st.art().most()>0)held=st.code();else free=t+st.art().length();
            }
            if(st.act()==EpitaphMind.LET){assertEquals(held,st.code());held=-1;free=t+st.art().length();}
        }
        assertEquals(-1,held,"a key is still held down as it ends");assertTrue(free<=1200,"a skill goes on past its end");
    }
    /** How many of its blows come, and how many with the one it fights ({@code at}: where they really are) within {@code reach}. */
    private static int[] blows(List<EpitaphMind.Step> steps,LongFunction<double[]> at,double reach){
        int all=0,met=0;
        for(var st:steps)if(st.blow()){all++;double[] f=at.apply(st.tick());if(Math.hypot(st.x()-f[0],st.z()-f[1])<=reach)met++;}
        return new int[]{all,met};
    }

    @Test void oneWhoStandsStillIsStruck(){
        for(var basic:List.of(star(),kageno(),EpitaphKit.BARE))for(int seed=0;seed<12;seed++){
            var who=new Fighter(basic,List.of(),List.of());
            var steps=alone(who,new Floor(),seed,new double[]{6,0},now->t->new double[]{0,0,0});
            check(who,steps);
            int[] b=blows(steps,t->new double[]{0,0},basic.reach());
            assertTrue(b[0]>=7,"only "+b[0]+" blows");assertEquals(b[0],b[1],"a blow falls short of one who stands still");
        }
    }
    /** One who walks straight away from it is struck where they will be; the same steps miss one who stopped as they saw them coming. */
    @Test void itStrikesWhereOneIsGoing(){
        for(int seed=0;seed<8;seed++){
            var who=new Fighter(star(),List.of(),List.of());double v=.2;
            var steps=alone(who,new Floor(),seed,new double[]{6,0},now->t->new double[]{-(now-1000)*v-Math.min(8.5,(t-now)*v),0,0});
            check(who,steps);
            int[] on=blows(steps,t->new double[]{-(t-1000)*v,0},3.95),stopped=blows(steps,t->new double[]{-Math.max(0,t-1020)*v,0},3.95);
            assertTrue(on[0]>=3,"only "+on[0]+" blows");assertEquals(on[0],on[1],"a blow falls short of one who goes on as they did");
            assertTrue(stopped[1]<=on[1]);
        }
    }
    /** Several together: each may be done, never more than TOGETHER at it at once, and every one of them comes to strike. */
    @Test void theyTakeTurns(){
        var rush=EpitaphKit.concept(SkillKeys.E);var heavy=EpitaphKit.concept(SkillKeys.R);
        for(int seed=0;seed<12;seed++){
            var who=new Fighter(star(),List.of(rush),List.of(heavy));var band=new ArrayList<EpitaphMind>();
            for(int i=0;i<4;i++)band.add(new EpitaphMind(who,new Floor(),band,1200,seed*10+i));
            var all=run(band,new double[][]{{6,0},{0,7},{-5,-2},{3,-6}},now->t->new double[]{0,0,0});
            int[] at=new int[1300];
            for(var steps:all){
                check(who,steps);long begun=-1;boolean struck=false;
                for(var st:steps){
                    if(st.act()==EpitaphMind.PRESS&&st.art().most()>0)begun=st.tick();
                    if(st.act()!=EpitaphMind.NOTHING)struck=true;
                    long from=st.act()==EpitaphMind.LET?begun:st.tick(),to=st.act()==EpitaphMind.BASIC?st.tick()+StandSwings.STAR.length()[st.swing()]:st.act()==EpitaphMind.PRESS&&st.art().most()==0||st.act()==EpitaphMind.LET?st.tick()+st.art().length():from;
                    // (a punch of a combo gives way to the next)
                    if(st.act()==EpitaphMind.BASIC&&st.swing()<4)to=Math.min(to,st.tick()+StandSwings.STAR.step()[st.swing()]);
                    for(long t=from;t<to&&t<1300;t++)at[(int)t-1000]++;
                }
                assertTrue(struck,"one of them never strikes (seed "+seed+")");
            }
            for(int t=0;t<200;t++)assertTrue(at[t]<=EpitaphMind.TOGETHER,at[t]+" at it at once at "+t);
        }
    }
    /** It stops at an edge too deep to drop, and at a wall, and never falls or passes through. */
    @Test void itKeepsToTheGround(){
        for(int seed=0;seed<6;seed++){
            var who=new Fighter(star(),List.of(),List.of());var land=new Floor();land.edge=3;
            for(var st:alone(who,land,seed,new double[]{0,0},now->t->new double[]{9,0,0})){assertTrue(st.x()<=3.5,"over the edge at "+st.x());assertEquals(0,st.y(),1e-9);}
            land=new Floor();land.wall=3;
            for(var st:alone(who,land,seed,new double[]{0,0},now->t->new double[]{9,0,0}))assertTrue(st.x()<=2.7+1e-9,"through the wall at "+st.x());
        }
    }
    /** Broken off and begun again, it strikes nothing for a second and a half. */
    /** For H's first second and a half its body is as it was when it was caught, as a player's is whose keys are on their way; then it fights as ever. */
    @Test void atFirstItStaysAsItWas(){
        for(int seed=0;seed<8;seed++){
            var who=new Fighter(star(),List.of(),List.of());var band=new ArrayList<EpitaphMind>();
            for(int i=0;i<2;i++){var m=new EpitaphMind(who,new Floor(),band,1200,seed*2+i);m.still=1000+EPITAPH_DELAY;band.add(m);}
            var all=run(band,new double[][]{{5,0},{5.4,.3}},now->t->new double[]{0,0,0});
            for(int i=0;i<2;i++){
                var steps=all.get(i);check(who,steps);
                for(var st:steps)if(st.tick()<=1000+EPITAPH_DELAY){
                    assertEquals(i==0?5:5.4,st.x(),1e-9);assertEquals(i==0?0:.3,st.z(),1e-9);assertEquals(0,st.yaw(),1e-6);assertFalse(st.run());assertEquals(EpitaphMind.NOTHING,st.act());
                }
                var then=steps.get(EPITAPH_DELAY+12);assertTrue(Math.hypot(then.x()-steps.get(0).x(),then.z()-steps.get(0).z())>.5,"it does not get going");
                assertTrue(blows(steps,t->new double[]{0,0},star().reach())[1]>=3);
            }
        }
    }
    @Test void begunAgainItWaitsAsLong(){
        var who=new Fighter(star(),List.of(),List.of());var band=new ArrayList<EpitaphMind>();var m=new EpitaphMind(who,new Floor(),band,1200,3);band.add(m);
        EpitaphMind.Foe foe=t->new double[]{0,0,0};
        m.begin(1000,2,0,0,90,0,true);
        for(long now=1000;now<1050;now++)m.plan(now,foe);
        m.begin(1050,2,0,0,90,0,true);
        for(var st:m.plan(1050,foe)){assertTrue(st.tick()>1050);if(st.act()!=EpitaphMind.NOTHING)assertTrue(st.tick()>=1050+EPITAPH_DELAY);}
    }
    @Test void itsReachAndItsTimes(){
        // the user's own numbers: eight blocks (to their near side), ten seconds, one and a half times the speed, two minutes
        assertTrue(epitaphTakes(8,0,0,0)&&epitaphTakes(8.3,0,0,.3)&&!epitaphTakes(8.31,0,0,.3)&&epitaphTakes(4,-7,5,.3)&&!epitaphTakes(1,9,0,.3));
        assertEquals(10,EPITAPH_LENGTH/20.0);assertEquals(1.5,1+EPITAPH_SPEED);assertEquals(120*20,EPITAPH_COOLDOWN);
        assertEquals(1500+2400,epitaphReady(1500));
        // (the user's: "적의 공격을 1.5초 지연시키는 방법", "그럼 1초 뒤에 미래를 볼 수 있지 않나"): what shows a second ahead is known by then
        assertEquals(1.5,EPITAPH_DELAY/20.0);assertEquals(1,EPITAPH_LEAD/20.0);assertTrue(EPITAPH_DELAY>EPITAPH_PLAN&&EPITAPH_PLAN>EPITAPH_LEAD);
    }
}
