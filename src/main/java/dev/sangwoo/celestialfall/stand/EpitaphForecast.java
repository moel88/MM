package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.combat.CombatState;
import dev.sangwoo.celestialfall.combat.OrbitCameraState;
import dev.sangwoo.celestialfall.engine.Moves;
import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.stand.EpitaphMind.Step;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * What is to come of a player King Crimson's H has caught (2.240.0, KingCrimsonEpitaph; user request: "적의 공격을 1.5초
 * 지연시키는 방법", "그럼 1초 뒤에 미래를 볼 수 있지 않나 애피타프로"). What their hands do reaches their body EPITAPH_DELAY ticks later
 * (client.stand.CrimsonDelay), and the server hears of it as they do it ({@link EpitaphWill}). So all their body will be at
 * until then is known already, and it is worked out here, a step for every tick, EPITAPH_PLAN ticks ahead of it.
 * <p>
 * It has two halves. <b>What they do</b> ({@link Hands}): which key of theirs comes to what, tapped or held, when each of
 * their punches begins and lands, when the guard is up and a dash off, by what their character's keys do ({@link
 * EpitaphKit#hands}) and by its own line of swings. <b>Where they are then</b> ({@link Course}): their walk, their run,
 * their jumps and their dash as Minecraft's own feet have them on the ground as it is, and the way they face, by where
 * their camera looks. The first hangs on nothing but their keys, and what will come of it does not change; the second is held
 * to where their body really is as each word of theirs comes in, and what comes after is worked out from there again.
 * <p>
 * It is a reckoning, not a promise: what they really did is told it ({@link #did}). Something it did not foresee (a press the
 * server turned down, a key it knows too little of) makes it reckon afresh, and only if that changes what is to come does
 * what was foretold break off ({@link #holds}).
 * <p>
 * Nothing here touches the game: whom it is about, what they see and the ground are asked through {@link Who}, {@link Eyes}
 * and EpitaphMind.Land (EpitaphForecastTest runs it on a plain floor).
 */
final class EpitaphForecast {
    static final int NOTHING=EpitaphMind.NOTHING,BASIC=EpitaphMind.BASIC,PRESS=EpitaphMind.PRESS,LET=EpitaphMind.LET,DASH=KingCrimsonEpitaph.DASH;

    /** Whom it is about, as they are now. */
    interface Who {
        EpitaphKit.Basic basic();
        /** Their line of basic attacks as it stands at {@code now}, a press kept too. */
        Swings.Combo line(long now);
        /** What comes of a key of theirs (null: nothing). */
        EpitaphKit.Hand hand(int code);
        /** Whether {@code art} may be used at {@code tick}, as far as is known now (its cooldown over by then, what it takes there). */
        boolean may(EpitaphKit.Art art,long tick);
        /** How fast they walk by themselves (Minecraft's speed, without what a run, a guard and their own skills make of it). */
        double pace();
        /** Whether they are able to run at all. */
        boolean runs();
        /** The tick their dash is ready again. */
        long dashReady();
        /** A skill whose key they already hold down as they are caught (its code; 0: none), and when it began. */
        int holds();
        long held();
    }
    /** What they see: {yaw, pitch} their body looks with, standing at {@code x, y, z}, for the camera {@code w} has ({@code foe}: doing something aimed, at a body in the middle of it). */
    interface Eyes{float[] sight(double x,double y,double z,EpitaphWill w,boolean foe);}

    /** Minecraft's own feet: how a fall grows and is held back, a jump and a running one's leap, how much of its motion a body keeps on the ground and in the air, how fast it steers in the air. */
    private static final double FALL=.08,DRAG=.98,JUMP=.42,LEAP=.2,GRIP=.546,DRIFT=.91,STEERS=.02,STEERS_RUNNING=.026,STILL=.003;
    private static final double RUN=1.3,GUARD=.45;
    private static final int HOPS=10,TURN=36,DASHES=CombatState.DASH_TICKS,CODES=16;
    /** The body is off the course reckoned for it by more than this: it is reckoned anew from where it is (blocks), at most this often (ticks); off by more than that where it will be, and it is another future. */
    private static final double OFF=.08,LOST=1.3;private static final int AGAIN=3;
    /** What was foretold and what was done may be this far apart and be the same (ticks: a word held up on its way, a press kept). */
    private static final int SAME=6;
    private static final int KEEPS=128;

    private final Who who;private final EpitaphMind.Land land;private final Eyes eyes;
    /** H is over then: their body is theirs again, and what was on its way does not come. */
    private final long end;
    EpitaphForecast(Who who,EpitaphMind.Land land,Eyes eyes,long end){this.who=who;this.land=land;this.eyes=eyes;this.end=end;}

    // ───────────────────────────── their word ─────────────────────────────

    private final EpitaphWill[] wills=new EpitaphWill[KEEPS];
    /** Their client's tick of the first word and of the last (-1: none yet), and of the last that made void what was told before it. */
    private int first=-1,last=-1,voids=-1;
    /** A word of theirs. Returns whether it is taken (one that goes back in time, or comes from nowhere, is not). */
    boolean hears(EpitaphWill w){
        if(last>=0&&(w.tick()<=last||w.tick()>last+KEEPS/2))return false;
        if(first<0)first=w.tick();
        last=w.tick();wills[Math.floorMod(last,KEEPS)]=w;
        if(w.has(EpitaphWill.VOID)){voids=last;afresh=true;}
        return true;
    }
    boolean knows(){return last>=0;}
    /** What their hands were at in their tick {@code t}: before anything of it was told, what was held down as they were caught; what will never be done, the eyes alone. */
    private EpitaphWill will(int t){
        if(t<first)return wills[Math.floorMod(first,KEEPS)].before();
        EpitaphWill w=null;
        for(int i=Math.min(t,last);w==null&&i>=first&&i>last-KEEPS;i--){var at=wills[Math.floorMod(i,KEEPS)];if(at!=null&&at.tick()==i)w=i==t?at:at.before();}
        if(w==null)w=wills[Math.floorMod(last,KEEPS)].still();
        return t<voids?w.still():w;
    }

    // ───────────────────────────── what they did ─────────────────────────────

    /** Something they really did, on the server's clock: a basic attack begun ({@code code}: which swing), a key used (held or tapped), one let go. */
    private record Did(long at,int act,int code,boolean hold){}
    private final ArrayList<Did> dids=new ArrayList<>();
    /** They did {@code act} at {@code at} (KingCrimsonEpitaph hears of it from the combat engine). */
    void did(long at,int act,int code,boolean hold){
        dids.removeIf(d->d.at<at-240);dids.add(new Did(at,act,code,hold));
        if(!on||act==LET)return;
        // (was it foretold? the same thing about then)
        for(int i=0;i<=2*SAME;i++){
            var d=deed(at+(i%2==0?-i/2:(i+1)/2));
            if(d!=null&&!d.met&&d.act==act&&(act==BASIC?d.swing:d.code)==code){d.met=true;return;}
        }
        afresh=true;
    }

    // ───────────────────────────── the future ─────────────────────────────

    /** What they do in one tick, wherever they are then. */
    private static final class Deed {
        final long t;int act,code,swing;EpitaphKit.Art art;boolean blow;
        /** Going through the tick: what share of their pace they have; whether it lets them neither run nor jump; whether a blow of their bare hands is on; whether they face what they aim at; whether the guard was up. */
        double legs=1;boolean tied,punching,aims,guarded;
        /** How far into a dash they are (-1: none), when it began and which way it goes. */
        int dash=-1;long dashed;float way;int forward,side;
        /** As it ends: whether the guard is up; whether it was really done. */
        boolean guard,met;
        Deed(long t){this.t=t;}
        boolean same(Deed o){return act==o.act&&code==o.code&&swing==o.swing;}
    }
    /** Where they are as a tick ends. */
    private static final class Course {
        double x,y,z,vx,vy,vz,pace;float yaw,pitch;boolean ground,barred,run;int hop;long stopped=Long.MIN_VALUE;
        Course copy(){var c=new Course();c.x=x;c.y=y;c.z=z;c.vx=vx;c.vy=vy;c.vz=vz;c.pace=pace;c.yaw=yaw;c.pitch=pitch;c.ground=ground;c.barred=barred;c.run=run;c.hop=hop;c.stopped=stopped;return c;}
    }
    private boolean on,afresh;
    private Hands hands;private Course course;
    /** The server's tick less their client's as their words come in; the tick it began to be foretold, and the last that is. */
    private long offset,born,told,now;
    private final Deed[] deeds=new Deed[KEEPS];private final Course[] courses=new Course[KEEPS];
    /** What was told is this far from what is reckoned now, less each step (blocks). */
    private double lx,ly,lz;private long reckoned;private int astray;
    private Deed deed(long t){var d=deeds[(int)Math.floorMod(t,(long)KEEPS)];return d==null||d.t!=t||t>told||t<=born?null:d;}
    private Course course(long t){return t>told||t<born?null:courses[(int)Math.floorMod(t,(long)KEEPS)];}
    private void at(long t,Course c){courses[(int)Math.floorMod(t,(long)KEEPS)]=c;}
    EpitaphKit.Basic basic(){return hands==null?who.basic():hands.basic;}
    boolean on(){return on;}
    void stops(){on=false;hands=null;course=null;}
    /** What they are at has changed under them (the time erased out of it): nothing is known of it. */
    void forgets(){dids.clear();afresh=true;}

    /** It begins afresh at {@code now}, their body standing at {@code x, y, z} as of their last word. Returns false if there is none to go by. */
    boolean begins(long now,double x,double y,double z){
        if(last<0||now>=end)return false;
        this.now=now;offset=now-last;born=told=reckoned=now;astray=0;lx=ly=lz=0;on=true;afresh=false;
        hands=new Hands(now);course=stands(new Course(),x,y,z);at(now,course.copy());
        return true;
    }
    /** {@code c}, with the body as their last word has it. */
    private Course stands(Course c,double x,double y,double z){
        var b=wills[Math.floorMod(last,KEEPS)].body();
        c.x=x;c.y=y;c.z=z;c.vx=b.vx();c.vy=b.vy();c.vz=b.vz();c.yaw=b.yaw();c.ground=b.ground();c.barred=b.barred();c.pace=b.pace();
        return c;
    }

    /**
     * Whether what was foretold still holds at {@code now}, their body at {@code x, y, z}: it is reckoned anew if need be, what
     * has been told staying as it is, unless that would be another future.
     */
    boolean holds(long now,double x,double y,double z){
        if(!on)return false;
        this.now=now;
        // (their words come in later or sooner than they did, for a while: what comes is a little off its time)
        long skew=now-last-offset;
        if(Math.abs(skew)<=3)astray=Math.max(0,astray-1);else if(++astray>8)return false;
        for(long t=Math.max(born+1,now-SAME-6);t<now-SAME;t++){
            var d=deed(t);
            if(d!=null&&!d.met&&(d.act==BASIC||d.act==PRESS)){d.met=true;afresh=true;}
        }
        if(afresh&&!again())return false;
        // where they are: as far as their last word has come, which their body has done
        long at=last+offset;var was=course(at);
        if(was==null||now-reckoned<AGAIN)return true;
        if(Math.hypot(Math.hypot(x-was.x,z-was.z),y-was.y)>OFF){
            reckoned=now;var c=stands(was.copy(),x,y,z);at(at,c.copy());
            for(long t=at+1;t<=told;t++){goes(c,deeds[(int)Math.floorMod(t,(long)KEEPS)]);at(t,c.copy());}
            lx+=course.x-c.x;ly+=course.y-c.y;lz+=course.z-c.z;course=c;
            if(Math.hypot(Math.hypot(lx,lz),ly)>LOST)return false;
        }
        return true;
    }
    /** What they do is reckoned from how things are now. Returns whether that is what was foretold. */
    private boolean again(){
        afresh=false;
        var h=new Hands(now);var more=new Deed[(int)Math.max(0,told-now)];boolean same=true;
        for(int i=0;i<more.length;i++){
            long t=now+1+i;var d=more[i]=h.next(t);var was=deeds[(int)Math.floorMod(t,(long)KEEPS)];
            if(!d.same(was))same=false;
        }
        if(!same)return false;
        for(var d:more){d.met=deeds[(int)Math.floorMod(d.t,(long)KEEPS)].met;deeds[(int)Math.floorMod(d.t,(long)KEEPS)]=d;}
        hands=h;return true;
    }
    /** What will be, from the last tick told to EPITAPH_PLAN after {@code now} (none past the end, nor past what is known), in order. */
    List<Step> plan(long now){
        this.now=now;var out=new ArrayList<Step>();
        long top=Math.min(Math.min(now+EPITAPH_PLAN,end),last+offset+EPITAPH_DELAY-1);
        while(on&&told<top){
            long t=++told;var d=hands.next(t);deeds[(int)Math.floorMod(t,(long)KEEPS)]=d;
            goes(course,d);at(t,course.copy());
            lx*=.85;ly*=.85;lz*=.85;
            var c=course;int way=(d.forward+1)*3+d.side+1;
            out.add(new Step(t,c.x+lx,c.y+ly,c.z+lz,(float)EpitaphMind.turn(c.yaw),c.pitch,c.ground,c.run,d.act,d.code,d.act==DASH?way:d.swing,d.blow,d.guard,d.art));
        }
        return out;
    }

    // ───────────────────────────── what they do ─────────────────────────────

    /** Their hands, from a moment on: what they are at, and what each key comes to in its time. */
    private final class Hands {
        final EpitaphKit.Basic basic=who.basic();final Swings.Combo line;
        /** The skill under way (null: none), its key, since when, until when it holds them, whether its key is down yet; when the blow of what they do lands. */
        private EpitaphKit.Art art;private int key;private long pressed,until,lands=Long.MIN_VALUE;private boolean held,letting;
        private boolean guard;private long dashed=Long.MIN_VALUE/4,dashReady,asked=Long.MIN_VALUE/4;private float way;private int forward,side;
        /** When each key that may be held went down (MIN: it is not), and when each was used here last. */
        private final long[] down=new long[CODES],used=new long[CODES];
        Hands(long now){
            Arrays.fill(down,Long.MIN_VALUE);Arrays.fill(used,Long.MIN_VALUE);
            line=who.line(now);dashReady=who.dashReady();
            // what they are at already: a skill they were seen to use, or one whose key was down as they were caught
            Did d=null;
            for(var it:dids)if(it.act==PRESS||it.act==LET&&d!=null&&d.code==it.code)d=it.act==PRESS?it:new Did(d.at,LET,it.code,d.hold);
            if(d!=null){
                var h=who.hand(d.code);var a=h==null?null:d.hold&&h.hold()!=null?h.hold():h.tap();
                if(a!=null&&!a.free&&(a.most>0?d.act==PRESS&&d.at+a.most>now:d.at+a.length>now))under(a,d.code,d.at);
            }else if(who.holds()!=0){
                var h=who.hand(who.holds());if(h!=null&&h.tap()!=null&&h.tap().most>0&&who.held()+h.tap().most>now)under(h.tap(),who.holds(),who.held());
            }
        }
        private void under(EpitaphKit.Art a,int code,long at){
            art=a;key=code;pressed=at;held=a.most>0;until=held?Long.MAX_VALUE:at+a.length;lands=a.use==EpitaphKit.Use.SELF?Long.MIN_VALUE:at+a.contact;letting=false;
        }

        /** What they do in the tick {@code t}: as they go through it, and as it ends. */
        Deed next(long t){
            var d=new Deed(t);int then=(int)(t-offset)-EPITAPH_DELAY;var holds=will(then);var keys=will(then+1);
            if(art!=null&&!held&&t>=until)art=null;
            line.settle(t);
            boolean punching=line instanceof EpitaphKit.Fists&&line.combo>0&&t<line.start+line.length(line.combo);
            // ---- as they go through it
            d.guarded=guard;d.punching=punching;
            if(t-dashed>=1&&t-dashed<=DASHES){d.dash=(int)(t-dashed-1);d.dashed=dashed;d.way=way;d.forward=forward;d.side=side;}
            boolean stands=line.combo>0&&t<=line.start+basic.roots().applyAsInt(line.combo);
            d.legs=stands?0:art==null?1:art.legs(t-pressed,held);d.tied=d.legs<1;
            d.aims=guard||punching||holds.has(EpitaphWill.ATTACK)||holds.has(EpitaphWill.USE)||art!=null&&d.legs>0&&d.legs<1;
            // ---- as it ends: a press kept begins its punch; the guard, a dash; then the keys that went up and down
            boolean free=art==null&&d.dash<0;
            guard=holds.has(EpitaphWill.GUARD)&&free&&!punching&&!stands;
            line.able=(free||inLine())&&!guard;
            if(line.startKept(t)>0)swings(d,t);
            if(holds.has(EpitaphWill.DASH)&&free&&!guard&&!punching&&!stands&&t>=dashReady){
                dashed=t;dashReady=t+DASHES+CombatState.DASH_COOLDOWN;way=holds.yaw();forward=holds.forward();side=holds.side();if(forward==0&&side==0)forward=1;
                d.act=DASH;d.code=d.swing=0;d.art=null;d.forward=forward;d.side=side;d.way=way;free=false;
            }
            int asks=Math.min(2,keys.presses());
            if(asks==0&&keys.has(EpitaphWill.ATTACK)&&t-asked>=(line instanceof EpitaphKit.Fists?Moves.BARE.every+1:2))asks=1;
            if(asks>0&&(free||inLine())&&!guard&&d.act!=DASH){asked=t;while(asks-->0)if(line.request(t)==Swings.STARTED)swings(d,t);}
            if(held&&(letting||t>=pressed+art.most))lets(d,t);
            for(int c=1;c<CODES;c++){
                if(held&&key==c&&keys.up(c)&&!(keys.down(c)&&pressed==t)&&d.act!=PRESS)lets(d,t);
                boolean waits=down[c]!=Long.MIN_VALUE;if(!waits&&!keys.down(c))continue;
                var h=who.hand(c);if(h==null){down[c]=Long.MIN_VALUE;continue;}
                if(keys.down(c)&&!waits){
                    if(h.waits()){down[c]=t;waits=true;}
                    else if(h.tap()!=null&&uses(h.tap(),c,d,t)&&held&&keys.up(c))letting=true;
                }
                // (tapped as it is let go of, held as it has been down long enough)
                if(waits&&(keys.up(c)||t-down[c]>=EpitaphKit.HOLD)){
                    var a=t-down[c]>=EpitaphKit.HOLD?h.hold():h.tap();down[c]=Long.MIN_VALUE;
                    if(a!=null)uses(a,c,d,t);
                }
            }
            d.blow=t==lands;d.guard=guard;
            return d;
        }
        /** Star Platinum's fist and finger are in its punches' own line: a punch pressed as one ends is kept for then. */
        private boolean inLine(){return line instanceof StandSwings s&&s.rules.skills()&&StarPlatinumRules.skill(s.combo);}
        private void swings(Deed d,long t){
            // (a punch kept from Star Platinum's skills begins as they are over)
            if(StarPlatinumRules.skill(line.combo)&&inLine())return;
            art=null;d.act=BASIC;d.code=0;d.swing=line.combo;d.art=null;lands=line.start+basic.contact().applyAsInt(line.combo);
        }
        private void lets(Deed d,long t){
            d.act=LET;d.code=key;d.swing=0;d.art=art;held=letting=false;until=t+art.length;
        }
        /** {@code a} of key {@code c} is used at {@code t}, if it may be. */
        private boolean uses(EpitaphKit.Art a,int c,Deed d,long t){
            // (used a moment ago as foretold here: the server does not know of its cooldown yet)
            if(used[c]!=Long.MIN_VALUE&&now<used[c]+3||!who.may(a,t))return false;
            if(!a.free){
                boolean punching=line instanceof EpitaphKit.Fists&&line.combo>0&&t<line.start+line.length(line.combo);
                if(art!=null||guard||punching||t-dashed<=DASHES||line.combo>0&&basic.roots().applyAsInt(line.combo)>0&&t<line.mayAfter(line.combo,line.start))return false;
                under(a,c,t);
            }
            used[c]=t;
            if(a.line!=EpitaphKit.BREAKS)a.line.accept(line);
            else if(line instanceof StandSwings s){
                int skill=s.rules.skills()&&c!=dev.sangwoo.celestialfall.engine.SkillKeys.G?StandSwings.skillOf(c):0;
                if(skill!=0)s.beginSkill(t,skill);else s.stop(t,false);
            }else{line.combo=0;line.queued(false);line.ready=Math.max(line.ready,t+a.length);}
            d.act=PRESS;d.code=c;d.swing=0;d.art=a;
            return true;
        }
    }

    // ───────────────────────────── where they are ─────────────────────────────

    private static void looks(Course c,float[] at){c.yaw=at[0];c.pitch=at[1];}
    /** One tick of their body, as their client goes through it (EngineClient's dash, BotandCamera.input, then Minecraft's own feet). */
    private void goes(Course c,Deed d){
        int then=(int)(d.t-offset)-EPITAPH_DELAY;var w=will(then);
        boolean wet=land.wet(c.x,c.y+.1,c.z);
        if(d.dash>=0&&c.stopped!=d.dashed){
            if(c.barred||wet)c.stopped=d.dashed;
            else{
                double v=CombatState.dashSpeed(d.dash)/Math.max(1,Math.hypot(d.forward,d.side)),r=Math.toRadians(d.way);
                c.vx=(-Math.sin(r)*d.forward+Math.cos(r)*d.side)*v;c.vz=(Math.cos(r)*d.forward+Math.sin(r)*d.side)*v;
            }
        }
        boolean walks=w.walks()&&d.legs>0;
        // the way they face
        if(d.aims)looks(c,eyes.sight(c.x,c.y,c.z,w,true));
        else if(w.has(EpitaphWill.LOCK))looks(c,eyes.sight(c.x,c.y,c.z,w,false));
        else if(walks){c.yaw=(float)EpitaphMind.turn(OrbitCameraState.turn(c.yaw,OrbitCameraState.movementYaw(w.yaw(),w.forward(),w.side()),TURN));c.pitch=0;}
        // their legs
        c.run=w.has(EpitaphWill.RUN)&&walks&&!d.tied&&!d.guarded&&!d.punching&&(d.dash<0||c.stopped==d.dashed)&&!c.barred&&!wet&&who.runs();
        if(c.hop>0)c.hop--;
        if(Math.abs(c.vx)<STILL)c.vx=0;if(Math.abs(c.vy)<STILL)c.vy=0;if(Math.abs(c.vz)<STILL)c.vz=0;
        if(!w.has(EpitaphWill.JUMP)||d.tied)c.hop=0;
        else if(wet)c.vy+=.04;
        else if(c.ground&&c.hop==0){
            c.vy=JUMP;c.hop=HOPS;
            if(c.run){double r=Math.toRadians(c.yaw);c.vx-=Math.sin(r)*LEAP;c.vz+=Math.cos(r)*LEAP;}
        }
        if(walks){
            double f=w.forward(),s=w.side(),l=Math.hypot(f,s),r=Math.toRadians(w.yaw());
            double k=Math.min(1,l*.98)/l*(wet?STEERS:c.ground?c.pace:c.run?STEERS_RUNNING:STEERS);
            c.vx+=(s*Math.cos(r)-f*Math.sin(r))*k;c.vz+=(f*Math.cos(r)+s*Math.sin(r))*k;
        }
        double[] went=land.move(c.x,c.y,c.z,c.vx,c.vy,c.vz,c.ground);
        boolean x0=Math.abs(went[0]-c.vx)>1e-5,y0=Math.abs(went[1]-c.vy)>1e-7,z0=Math.abs(went[2]-c.vz)>1e-5,stood=c.ground;
        c.x+=went[0];c.y+=went[1];c.z+=went[2];
        c.barred=x0||z0;c.ground=y0&&c.vy<0;
        if(x0)c.vx=0;if(y0)c.vy=0;if(z0)c.vz=0;
        if(wet){c.vx*=.8;c.vz*=.8;c.vy=c.vy*.8-.005;}
        else{double g=stood?GRIP:DRIFT;c.vx*=g;c.vz*=g;c.vy=(c.vy-FALL)*DRAG;}
        c.pace=who.pace()*(c.run?RUN:1)*(d.guard?GUARD:1)*(d.legs>0?d.legs:1);
        // what they do as it ends, they face
        if(d.act==DASH){c.yaw=(float)EpitaphMind.turn(d.way);c.pitch=w.pitch();}
        else if(d.act==BASIC||d.act==PRESS&&d.art.use!=EpitaphKit.Use.SELF)looks(c,eyes.sight(c.x,c.y,c.z,will(then+1),true));
    }
}
