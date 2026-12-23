package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.engine.Swings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * The mind that fights in a boss or a training dummy while King Crimson's H has it (2.239.0, KingCrimsonEpitaph). A player
 * it has caught fights on by their own keys, only a second and a half late (2.240.0, user request: "자동으로 싸우는거 말고 적의
 * 공격을 1.5초 지연시키는 방법을 사용하는건 어때?": EpitaphForecast tells what is to come of them); these have no keys, and make up
 * their minds as long before they strike instead.
 * <p>
 * <b>It lives EPITAPH_DELAY ticks ahead of the body it plays.</b> Every tick it makes up its mind about one tick more, that far
 * on: where the body goes (its own walk worked out on the ground as it is, as a player's keys would make it), the way it
 * looks, which key it presses or lets go. What it made up is never changed: the body does it, tick for tick, when its time
 * comes ({@link Step}), so that the red phantom King Crimson's user sees a second ahead is what will be, and one who has read it can be
 * elsewhere by then. It aims at where the one it fights will be as far as can be told from now ({@link Foe}): one who
 * stands still or runs straight on is struck, one who turns away after it made up its mind is not. Only something that
 * takes hold of the body breaks it off (KingCrimsonEpitaph), and then it begins afresh ({@link #begin}): it goes for as long
 * first, so that no key is ever pressed that was not foreseen. As H catches it, its body stays as it was for as long, neither
 * walking nor turning ({@link #still}): as late as a player's, whose keys are all on their way then.
 * <p>
 * It fights as a player does: it runs up to them (round what is in the way), strikes with its character's basic attack, now
 * and then with a skill ({@link EpitaphKit}), waits a moment after a combo circling them, and does not crowd them with the
 * others taken: no more than {@link #TOGETHER} strike at one time.
 * <p>
 * Nothing here touches the game: the ground, the fighter and the one it fights are asked through {@link Land}, {@link
 * Fighter} and {@link Foe} (EpitaphMindTest runs it on a plain floor).
 */
final class EpitaphMind {
    /** What a step does as its tick ends: nothing; the next basic attack; a skill's key pressed; a held key let go. */
    static final int NOTHING=KingCrimsonEpitaph.NOTHING,BASIC=KingCrimsonEpitaph.BASIC,PRESS=KingCrimsonEpitaph.PRESS,LET=KingCrimsonEpitaph.LET;
    /**
     * One tick of what will be: where the body is as {@code tick} ends, the way it looks, whether it stands on the ground
     * and whether it runs; what it does then ({@code act}; {@code code}: the skill's key; {@code swing}: which of its basic
     * attack's swings, or a dash's way: KingCrimsonEpitaph.DASH); whether the blow of what it does lands on this tick, and
     * whether its guard is up.
     */
    record Step(long tick,double x,double y,double z,float yaw,float pitch,boolean ground,boolean run,int act,int code,int swing,boolean blow,boolean guard,EpitaphKit.Art art){}

    /** The ground it goes on. */
    interface Land {
        /** As far as the body standing at {@code x, y, z} gets of {@code vx, vy, vz} in a tick (up a step if it stands on the ground). */
        double[] move(double x,double y,double z,double vx,double vy,double vz,boolean ground);
        boolean wet(double x,double y,double z);
        /** Whether there is ground within {@code down} blocks under {@code x, y, z}. */
        boolean floor(double x,double y,double z,double down);
        /** The point to head for now on the way from {@code x, y, z} to {@code to}. */
        double[] way(double x,double y,double z,double[] to,long tick);
        boolean sees(double x,double y,double z,double[] to);
    }
    /** Whom it plays: what they fight with and how fast they run (blocks a tick). */
    interface Fighter {
        EpitaphKit.Basic basic();
        Swings.Combo line(long now);
        List<EpitaphKit.Art> arts(int code);
        /** Whether {@code art} may be used at {@code tick} as things stand now (its cooldown over by then, what it takes there). */
        boolean may(EpitaphKit.Art art,long tick);
        double pace();
    }
    /** Where the feet of the one it fights will be at {@code tick}, as far as can be told now. */
    interface Foe{double[] at(long tick);}

    /** At most this many of those taken together strike at one time; the rest circle, waiting for their turn. */
    static final int TOGETHER=2;
    /** Minecraft's own: how much of its fall a body keeps, how fast it falls and jumps, how soon it takes up a pace on the ground and in the air. */
    private static final double DRAG=.98,FALL=.08,REST=-FALL*DRAG,JUMP=.42,GROUND=.454,AIR=.12;
    /** The mind waits circling this far off (blocks). */
    private static final double RING=4.1;
    /** How far it drops down after them, at most (blocks): it goes over no edge deeper than this. */
    private static final double DROP=4;

    private final Fighter who;private final Land land;private final List<EpitaphMind> band;private final Random random;
    final long end;
    /** The last tick at which its body stays where it is and as it faces (KingCrimsonEpitaph: H's first EPITAPH_DELAY). */
    long still=Long.MIN_VALUE;
    private EpitaphKit.Basic basic;private Swings.Combo line;
    private double x,y,z,vx,vy,vz;private float yaw,pitch;private boolean ground;
    /** The tick it began at, and the last it has made up its mind about. */
    private long born,last;
    /** What it does now: until when nothing more may be begun; until when it is striking (for the others' turns); when its blow lands. */
    private long until,strikes,contact;
    /** The skill under way (null: none), the key it was pressed with, when; whether that key is held down; for how long nobody has been before it. */
    private EpitaphKit.Art art;private int key,gone;private long pressed;private boolean held;
    /** It takes a breath until then; it thinks of a skill next then; when it last struck, and how far off they were a tick ago (for whose turn it is). */
    private long breath,think,struck;private double far;
    private int circle=1;private long turns;private int barred;
    /** Until when each key is left alone (used a moment ago, or turned down). */
    private final Map<Integer,Long> rests=new HashMap<>();

    EpitaphMind(Fighter who,Land land,List<EpitaphMind> band,long end,long seed){this.who=who;this.land=land;this.band=band;this.end=end;random=new Random(seed);}

    /** It begins afresh at {@code now} with the body as it is there. */
    void begin(long now,double x,double y,double z,float yaw,float pitch,boolean ground){
        born=last=now;this.x=x;this.y=y;this.z=z;this.yaw=yaw;this.pitch=pitch;this.ground=ground;
        vx=vz=0;vy=ground?REST:0;
        basic=who.basic();line=who.line(now);
        until=strikes=contact=struck=now;art=null;held=false;gone=barred=0;far=99;
        // (they do not all fall upon them in the same tick)
        breath=now+EPITAPH_DELAY+random.nextInt(12);
        think=now+EPITAPH_DELAY+random.nextInt(6);circle=random.nextBoolean()?1:-1;turns=now+30+random.nextInt(40);
    }
    /** A key turned down (its press did nothing): left alone for {@code ticks} from {@code now}. */
    void leave(int code,long now,int ticks){rests.merge(code,now+ticks,Math::max);}
    /** What it strikes with by its basic attack, as it began. */
    EpitaphKit.Basic basic(){return basic;}
    /** Whether it has made up its mind that far already. */
    boolean knows(long tick){return last>=tick;}
    /** Whether it is striking at {@code tick}, as far as it has made up its mind (a combo not seen through yet: that too). */
    private boolean striking(long tick){return strikes>tick||line.combo>0&&!basic.last().test(line.combo);}

    /** What will be from the last tick it has made up its mind about to EPITAPH_DELAY after {@code now} (none past the end), in order. */
    List<Step> plan(long now,Foe foe){
        var out=new ArrayList<Step>();
        while(last<now+EPITAPH_DELAY&&last<end)out.add(step(++last,foe));
        return out;
    }

    private Step step(long t,Foe foe){
        double[] f=foe.at(t);double dx=f[0]-x,dz=f[2]-z,d=Math.hypot(dx,dz);
        int act=NOTHING,code=0,swing=0;EpitaphKit.Art done=null;
        line.settle(t);far=d;
        if(art!=null&&!held&&t>=until)art=null;
        if(held){
            boolean before=d<=art.far+.6&&off(dx,dz)<=55&&Math.abs(f[1]-y)<2.4;
            gone=before?0:gone+1;
            if(t>=pressed+art.most||t>=pressed+art.least&&gone>=4||t+art.length>=end){
                act=LET;code=key;done=art;held=false;until=strikes=t+art.length;cut(t+art.length);rested(key,art,t+art.length);
                breath=until+4+random.nextInt(9);
            }
        }else if(t>=until&&t>born+EPITAPH_DELAY-1){
            boolean sees=land.sees(x,y,z,f)&&Math.abs(f[1]-y)<2.4;
            Object[] pick=t>=think?skill(t,foe,sees):null;
            if(pick!=null){
                done=art=(EpitaphKit.Art)pick[0];act=PRESS;code=key=(Integer)pick[1];pressed=t;contact=t+art.contact;
                if(art.use!=EpitaphKit.Use.SELF){face(foe.at(contact));strikes=t+art.length;struck=t;}
                held=art.most>0;gone=0;
                until=held?Long.MAX_VALUE:t+art.length;if(held)strikes=Long.MAX_VALUE;
                if(!held){rested(key,art,until);if(art.use!=EpitaphKit.Use.SELF)breath=until+3+random.nextInt(8);}
                if(art.line==EpitaphKit.BREAKS)cut(t+art.length);else art.line.accept(line);
            }else if(sees&&(t>=breath||line.combo>0)&&turn(t)&&swings(t,foe)){
                act=BASIC;swing=line.combo;
            }
        }
        // ---- the way it goes and looks
        double pace=who.pace(),wx=0,wz=0;boolean run=false;
        float want=heading(dx,dz);double rate=28;
        if(art!=null){
            double share=art.walk;if(share>0&&d>1.6){wx=dx/d*pace*share;wz=dz/d*pace*share;}
            if(held)rate=5;
        }else if(t<until){
            // closing in as it swings
            if(d>1.9){double share=Math.min(.6,(d-1.9)*1.5);wx=dx/d*pace*share;wz=dz/d*pace*share;}
        }else{
            boolean mine=turn(t)&&t>=breath;double near=Math.min(2.1,basic.reach()*.62);
            if(d>7||mine&&d>near){
                double[] to=land.way(x,y,z,f,t);double tx=to[0]-x,tz=to[2]-z,l=Math.hypot(tx,tz);
                if(l>1e-3){double share=d>near+.5?1:.7;wx=tx/l*pace*share;wz=tz/l*pace*share;run=share==1;if(d>7)want=heading(tx,tz);}
            }else if(!mine){
                // round them, facing them, until its turn comes
                if(t>=turns){circle=-circle;turns=t+30+random.nextInt(50);}
                double out=Math.max(-1,Math.min(1,(RING-d)*.9)),ax=d<1e-3?1:-dx/d,az=d<1e-3?0:-dz/d;
                double gx=ax*out-az*circle*.6,gz=az*out+ax*circle*.6,l=Math.max(1,Math.hypot(gx,gz)),slow=pace/1.3*.85;
                wx=gx/l*slow;wz=gz/l*slow;
            }
        }
        // (it keeps facing the way it strikes until its blow has landed, or goes on turning to them as long as its skill lets it)
        boolean waits=t<=still;if(waits){wx=wz=0;run=false;}
        boolean fixed=waits||(art==null?t<=contact:art.turns>0?t>pressed+art.turns:t<=contact&&art.use!=EpitaphKit.Use.SELF);
        if(!fixed)yaw+=(float)Math.max(-rate,Math.min(rate,turn(want-yaw)*(held?1:.5)));
        float down=(float)Math.max(-60,Math.min(60,-Math.toDegrees(Math.atan2(f[1]+1.05-(y+1.62),Math.max(.6,d)))));
        if(!waits)pitch+=(down-pitch)*.5f;
        go(t,wx,wz);
        boolean blow=t==contact&&contact>born;
        return new Step(t,x,y,z,(float)turn(yaw),pitch,ground,run&&Math.hypot(vx,vz)>pace*.6,act,code,swing,blow,false,done);
    }

    // ---- what it does

    /** The next swing of its basic attack begins at {@code t} if it may and they will be in its reach as it lands. */
    private boolean swings(long t,Foe foe){
        int next=line.next(line.combo);
        if(line.combo>0&&t<line.mayAfter(line.combo,line.start)||t<line.ready||t+line.length(next)>end)return false;
        int lands=basic.contact().applyAsInt(next);
        double[] f=foe.at(t+lands);double dx=f[0]-x,dz=f[2]-z,d=Math.hypot(dx,dz);
        // (it goes on closing in as it swings)
        double closes=Math.max(0,Math.min(d-1.9,Math.min(lands,8)*who.pace()*.5));
        if(d-closes>basic.reach()||off(dx,dz)>40)return false;
        if(line.press(t)!=Swings.STARTED)return false;
        next=line.combo;face(f);pressed=t;contact=t+lands;
        until=line.mayAfter(next,t);strikes=t+line.length(next);struck=t;
        // (a combo is seen through, mostly; after it, or now and then in the middle of it, it draws breath)
        if(basic.last().test(next)||random.nextFloat()<.08f){until=Math.max(until,strikes);breath=until+5+random.nextInt(11);line.queued(false);}
        return true;
    }
    /** A skill it uses at {@code t}, {its art, its key}, or null: thought of now and then, one of those it may use now. */
    private Object[] skill(long t,Foe foe,boolean sees){
        think=t+5+random.nextInt(8);
        // (in the middle of a combo its body is its sword's: once the swing is over)
        if(line.combo>0&&t<line.start+line.length(line.combo))return null;
        boolean turn=turn(t);var may=new ArrayList<Object[]>();
        for(int code:EpitaphKit.KEYS){
            if(t<rests.getOrDefault(code,0L))continue;
            for(var a:who.arts(code)){
                if(!who.may(a,t)||t+(a.most>0?a.least:0)+a.length>end)continue;
                if(a.use!=EpitaphKit.Use.SELF){
                    if(!sees||!turn)continue;
                    double[] f=foe.at(t+a.contact);double dx=f[0]-x,dz=f[2]-z,d=Math.hypot(dx,dz);
                    if(d<a.near||d>a.far||off(dx,dz)>40)continue;
                }
                may.add(new Object[]{a,code});break;
            }
        }
        if(may.isEmpty()||random.nextFloat()>(line.combo>0?.3f:.55f))return null;
        return may.get(random.nextInt(may.size()));
    }
    /**
     * Whether it is its turn to strike at {@code t}: fewer than TOGETHER of the others are at it, or stand by to be and have
     * waited longer. (In the middle of a combo it is its own.)
     */
    private boolean turn(long t){
        if(held||line.combo>0&&!basic.last().test(line.combo))return true;
        int at=0;for(var m:band)if(m!=this&&m.line!=null&&(m.striking(t)||m.breath<=t&&m.far<5.5&&(m.struck<struck||m.struck==struck&&band.indexOf(m)<band.indexOf(this))))at++;
        return at<TOGETHER;
    }
    private void rested(int code,EpitaphKit.Art a,long over){rests.put(code,over+EPITAPH_DELAY+4+(a.ready==null?300:0));}
    /** Its line of basic attacks is broken off by a skill: the next is the first again, after its rest. */
    private void cut(long over){line.combo=0;line.queued(false);line.ready=Math.max(line.ready,Math.max(over+1,pressed+27));}

    // ---- how it goes

    private static float heading(double dx,double dz){return (float)(Math.toDegrees(Math.atan2(dz,dx))-90);}
    static double turn(double degrees){double a=degrees%360;return a>=180?a-360:a<-180?a+360:a;}
    /** How far off the way it faces {@code dx, dz} lies (degrees). */
    private double off(double dx,double dz){return Math.hypot(dx,dz)<.3?0:Math.abs(turn(heading(dx,dz)-yaw));}
    private void face(double[] f){double dx=f[0]-x,dz=f[2]-z;if(Math.hypot(dx,dz)>.3)yaw=heading(dx,dz);}

    /** One tick of its walk, wanting to go {@code wx, wz} blocks in it. */
    private void go(long t,double wx,double wz){
        // (kept apart from the others taken, where they will be then)
        if(t>still)for(var m:band){
            if(m==this||m.line==null)continue;
            double ox=x-m.x,oz=z-m.z,o=Math.hypot(ox,oz);
            if(o<1.5&&Math.abs(y-m.y)<2){double k=(1.5-o)*.12;if(o<1e-3){ox=circle;oz=.3;o=1;}wx+=ox/o*k;wz+=oz/o*k;}
        }
        double wanted=Math.hypot(wx,wz);
        // over no edge deeper than it may drop
        if(ground&&wanted>.02&&!land.floor(x+wx/wanted*.7,y,z+wz/wanted*.7,DROP)){wx=wz=0;wanted=0;circle=-circle;turns=t+40;}
        double k=ground?GROUND:AIR;vx+=(wx-vx)*k;vz+=(wz-vz)*k;
        if(land.wet(x,y+.4,z)){vx*=.8;vz*=.8;vy=Math.min(vy+.12,.1);}
        else if(ground&&barred>0&&wanted>.05)vy=JUMP;
        double[] went=land.move(x,y,z,vx,vy,vz,ground);
        boolean x0=Math.abs(went[0]-vx)>1e-6,z0=Math.abs(went[2]-vz)>1e-6;
        barred=(x0||z0)&&wanted>.05&&Math.hypot(went[0],went[2])<wanted*.5?barred+1:0;
        if(barred>12){circle=-circle;barred=0;}
        ground=vy<0&&Math.abs(went[1]-vy)>1e-7;
        x+=went[0];y+=went[1];z+=went[2];
        if(x0)vx=0;if(z0)vz=0;
        vy=ground?REST:((Math.abs(went[1]-vy)>1e-7?0:vy)-FALL)*DRAG;
    }
}
