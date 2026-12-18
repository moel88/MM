package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.way;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.ink;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.light;

/**
 * The light and the blood of Stone Free's T (2.205.0, user request: "실을 날려서 적을 맞추면 묶고 팔이나 다리를 절단후 출혈
 * 데미지 5초 ... 이것도 고퀄리티로 만들어줘"). The thread and the pieces are StoneSeverRender's; this is what is round them,
 * drawn as the strong punch's light is (the textured effects, the thread's pale blue, and the blood of Crazy Diamond's T):
 * <ul>
 * <li>as the thread leaves the hand: a glint on the fingers, and a glint running out on the thread's end with a streak
 * behind it;
 * <li>as it catches: a flash where the first coil lands, a ring of air square to the thread, a small burst and sparks;
 * <li>as the coils draw tight: a glint on the joint the noose is on, brighter until the cut;
 * <li>the cut: a line of light across the limb, a flash, a ring square to the limb, the blood bursting out of it, sparks
 * of the thread's light along the cut, and blood thrown out in drops that fall and leave their marks on the floor;
 * <li>while it bleeds (five seconds): the wound drips, a drop every little while from where the stump is just then, and
 * each second, as the bleeding harms, it spurts;
 * <li>all the while the part is off: the cut is wet and red on the stump and on the piece's own end, and the piece lies
 * in blood that spreads a little under it;
 * <li>sewn shut (hold Y): a glint and a ring closing on the stump;
 * <li>as the part pops back (2.206.0, user request: "적은 왜 실로 돌아오는데 그냥 뿅 하고 다시 생기게": no thread, no
 * stitches): where the piece lay a small puff of light and a few motes rising as it is gone; on the body a flash and a
 * glint at the seam, a soft ring puffing out round it, sparks thrown out all round, and twinkles down the limb that is
 * there again;
 * <li>a thread that snaps: a small flash and a few sparks where it was.
 * </ul>
 * Each drop is thrown once, from where the wound was then, and from there on is where its throw has it at this frame
 * ({@link FxToss}: nothing is stepped); everything else is a function of the skill's clocks alone. The flashes light the
 * world round them a little. For the one who sees out of the wounded one's own eyes nothing is drawn on their stump
 * (their body is not drawn): the drops are.
 */
final class StoneSeverFx {
    private StoneSeverFx(){}
    static final FxTex.Palette BLOOD=DiamondBloodFx.BLOOD;
    static final double GRAVITY=DiamondBloodFx.GRAVITY;
    /** Seconds: how long the light of the catch plays, of the cut, a spurt's burst, the part's popping back, the puff where its piece lay, the wound's sewing shut, a thread's snapping, and the cut's burst of blood. */
    static final float CATCH=.45f,CUT=.7f,SPURT=.4f,POP=.45f,GONE=.35f,STAUNCH=.5f,SNAPPED=.4f,SPLATTER=.6f;
    /** A drop's mark stays on the floor this long and then fades in this long (as Crazy Diamond's blood does). */
    static final float SPLAT_STAYS=DiamondBloodFx.SPLAT_STAYS,SPLAT_FADES=DiamondBloodFx.SPLAT_FADES;
    /** Drops thrown by the cut and by a spurt, sparks of the catch, the cut and the pop, the motes where the piece lay, the twinkles down the limb, and the most drops kept at once (the oldest go first). */
    static final int SPRAY=26,SPURT_DROPS=7,CATCH_SPARKS=10,CUT_SPARKS=14,POP_SPARKS=14,POP_LINES=8,GONE_MOTES=5,TWINKLES=4,MOST=320;
    /** How often a bleeding wound drips (the chance of a drop each tick: about fourteen a second). */
    static final double DRIP=.72;
    /** How far all of it is seen from, and how far the wound's drops are thrown from (blocks). */
    static final double FAR=96,DRIP_FAR=64;

    /** A drop of blood: thrown at {@code born} (this client's ticks), it lands {@code lands} seconds on (NaN: never) at ({@code lx}, {@code lz}) on the floor and leaves its mark there. */
    record Drop(double born,FxToss toss,float lands,double half,double size,double floor,double lx,double lz,int seed){}
    /** The cut ({@link #CUT_BURST}) or a spurt of the bleeding ({@link #SPURT_BURST}): where, the way out of the stump, the line of the cut, how big the body is. */
    record Burst(int kind,double born,Vec3d at,Vec3d normal,Vec3d across,double scale,double floor,boolean own,int seed){}
    static final int CUT_BURST=0,SPURT_BURST=1;
    private static final List<Drop> DROPS=new ArrayList<>();
    private static final List<Burst> BURSTS=new ArrayList<>();
    /** For each one bleeding: since when (the server's tick), and the last second of it that spurted. */
    private static final Map<Integer,long[]> BEATS=new HashMap<>();

    record Thrown(StoneSever.Cast c,float t,boolean hand,boolean seen){}
    record Wound(StoneSever.Severed s,LivingEntity e,boolean own){}
    private static final List<Thrown> THROWN=new ArrayList<>();
    private static final List<Wound> WOUNDS=new ArrayList<>();
    private static final StoneSeverRender.Place PLACE=new StoneSeverRender.Place();
    /** This frame: the eye it is seen from, how far through the tick it is, and this client's clock (ticks). */
    private static Vec3d eye=Vec3d.ZERO;private static float delta;private static double clock;

    static void clear(){DROPS.clear();BURSTS.clear();BEATS.clear();THROWN.clear();WOUNDS.clear();}

    /** A flash that is on a body is drawn a little toward the eye from there: at the place itself the body would hide half of it. */
    private static Vec3d near(Vec3d p,double by){
        Vec3d v=eye.subtract(p);double far=v.length();
        return far<by+.4?p:p.add(v.multiply(by/far));
    }
    /** A way out from a point, its own each time: {@code level} how far it may lean up or down (radians), {@code lift} how much more up than down. */
    private static Vec3d out(int seed,double level,double lift){
        double az=Ease.hash(seed)*Math.PI*2,el=(Ease.hash(seed+2)-.5+lift)*level;
        return new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
    }
    /** An axis of a part's own space in the world. */
    private static Vec3d axis(Quaternionf turn,float x,float y,float z){var v=turn.transform(new Vector3f(x,y,z));return new Vec3d(v.x,v.y,v.z);}
    /** When a throw comes to lie on its floor (seconds; NaN: not within three). */
    static float lands(FxToss toss){
        double lo=0,hi=-1;
        for(int i=1;i<=150;i++)if(toss.at(i/50.0)[7]>.5){hi=i/50.0;lo=(i-1)/50.0;break;}
        if(hi<0)return Float.NaN;
        for(int i=0;i<10;i++){double mid=(lo+hi)/2;if(toss.at(mid)[7]>.5)hi=mid;else lo=mid;}
        return (float)hi;
    }
    private static void drop(double born,Vec3d from,Vec3d velocity,double half,double size,double floor,int seed){
        if(DROPS.size()>=MOST)DROPS.remove(0);
        var toss=FxToss.over(from,velocity,1.2,GRAVITY,floor,0,0);
        float lands=lands(toss);double[] q=Float.isNaN(lands)?null:toss.at(lands+.001);
        DROPS.add(new Drop(born,toss,lands,half,size,floor,q==null?0:q[0],q==null?0:q[2],seed));
    }

    // ───────────────────────────── what is thrown, as it happens ─────────────────────────────

    /** The cut itself (the server's word that a part is off): its flash and burst, and the blood thrown out of the wound. */
    static void cut(MinecraftClient mc,StoneSever.Severed s,LivingEntity e,int part){
        if(mc.world==null)return;
        if(e.getPos().squaredDistanceTo(mc.gameRenderer.getCamera().getPos())>FAR*FAR)return;
        float delta=mc.getTickDelta();
        var st=StoneSever.stump(e,part,delta);
        Vec3d n=axis(st.upper,0,1,0);
        // the thread is snatched back toward the one who threw it: the cut runs square to that, across the limb
        Vec3d pull=way(s.yaw).multiply(-1);
        var caster=s.by>=0?mc.world.getEntityById(s.by):null;
        if(caster!=null){Vec3d d=caster.getPos().subtract(e.getPos());double far=Math.hypot(d.x,d.z);if(far>.2)pull=new Vec3d(d.x/far,0,d.z/far);}
        Vec3d across=n.crossProduct(pull);
        if(across.lengthSquared()<1e-4)across=n.crossProduct(new Vec3d(0,1,0));
        across=across.lengthSquared()<1e-4?new Vec3d(1,0,0):across.normalize();
        double floor=FxSolids.groundY(mc.world,st.joint),born=StandRush.ticks+MathHelper.clamp(delta,0,1),big=Math.max(.7,st.scale);
        int seed=e.getId()*7919+(int)s.since[part]*31+part+5;
        BURSTS.add(new Burst(CUT_BURST,born,st.joint,n,across,st.scale,floor,DiamondBloodFx.ownEyes(mc,e),seed));
        // most of it goes the way the piece does (toward the one who cut it), some all round, all of it a little up
        for(int i=0;i<SPRAY;i++){
            int sd=seed+i*37;
            Vec3d d=pull.multiply(.3+.9*Ease.hash(sd)).add(out(sd+1,2.4,.55).multiply(.9)).add(n.multiply(.5*Ease.hash(sd+2))).add(0,.35,0).normalize();
            drop(born,st.joint.add(d.multiply(.05)),d.multiply((1.6+3.6*Ease.hash(sd+3))*big),.016+.014*Ease.hash(sd+4),.05+.07*Ease.hash(sd+5),floor,sd);
        }
    }

    /** Each tick: a bleeding wound drips from where its stump is now, and spurts as each second of the bleeding harms; drops whose marks have faded are forgotten. */
    static void tick(MinecraftClient mc){
        if(mc.world==null){clear();return;}
        double now=StandRush.ticks;
        DROPS.removeIf(d->(now-d.born)/20>(Float.isNaN(d.lands)?3:d.lands+SPLAT_STAYS+SPLAT_FADES)+.1);
        BURSTS.removeIf(b->(now-b.born)/20>CUT+.3);
        BEATS.keySet().removeIf(id->StoneSever.severed(id)==null);
        if(mc.isPaused())return;
        Vec3d cam=mc.gameRenderer.getCamera().getPos();
        for(var s:StoneSever.severed()){
            if(s.ended()||s.bleedSince<=StoneSever.NONE)continue;
            if(!(mc.world.getEntityById(s.id) instanceof LivingEntity e)||!e.isAlive())continue;
            double n=s.now(0);if(n<s.bleedSince)continue;
            int beat=(int)Math.floor((Math.min(n,s.bleedUntil)-s.bleedSince)/StoneFreeRules.BLEED_EVERY);
            var told=BEATS.get(s.id);
            // (one first seen bleeding, or cut again: the seconds already gone by do not spurt)
            if(told==null||told[0]!=s.bleedSince){BEATS.put(s.id,told=new long[]{s.bleedSince,beat});}
            boolean spurt=beat>told[1]&&beat>=1;told[1]=Math.max(told[1],beat);
            boolean bleeding=n<s.bleedUntil;
            if(!bleeding&&!spurt)continue;
            if(e.isInvisible()||e.getPos().squaredDistanceTo(cam)>DRIP_FAR*DRIP_FAR)continue;
            Vec3d move=e.getPos().subtract(e.prevX,e.prevY,e.prevZ).multiply(20*.5);
            boolean own=DiamondBloodFx.ownEyes(mc,e);
            for(int p=0;p<2;p++){
                if(!s.off(p,0))continue;
                var st=StoneSever.stump(e,p,0);
                Vec3d out=axis(st.upper,0,1,0),u=axis(st.upper,1,0,0),v=axis(st.upper,0,0,1);
                double r=st.across*.5/16*st.scale*.6,floor=FxSolids.groundY(mc.world,st.joint),big=Math.max(.7,st.scale);
                int seed=(int)(StandRush.ticks*31)+s.id*1009+p*7;
                if(bleeding&&Ease.hash(seed)<DRIP){
                    // (born a part of the way through the tick, its own each time: the drops do not leave in step)
                    Vec3d from=st.joint.add(out.multiply(.02)).add(u.multiply((Ease.hash(seed+1)-.5)*2*r)).add(v.multiply((Ease.hash(seed+2)-.5)*2*r));
                    Vec3d go=out.multiply(.25+.5*Ease.hash(seed+3)).add((Ease.hash(seed+4)-.5)*.7,-.25,(Ease.hash(seed+5)-.5)*.7).add(move);
                    drop(StandRush.ticks+Ease.hash(seed+6),from,go,.014+.012*Ease.hash(seed+7),.035+.035*Ease.hash(seed+8),floor,seed);
                }
                if(spurt){
                    for(int i=0;i<SPURT_DROPS;i++){
                        int sd=seed+101+i*13;
                        Vec3d d=out.multiply(.8).add(out(sd,2.2,.3).multiply(.7)).normalize();
                        drop(StandRush.ticks+.2*Ease.hash(sd+1),st.joint.add(d.multiply(.04)),d.multiply((1.2+1.6*Ease.hash(sd+2))*big).add(move),.018+.012*Ease.hash(sd+3),.05+.04*Ease.hash(sd+4),floor,sd);
                    }
                    BURSTS.add(new Burst(SPURT_BURST,StandRush.ticks,st.joint,out,u,st.scale,floor,own,seed+77));
                }
            }
        }
    }

    // ───────────────────────────── this frame ─────────────────────────────

    /** Gathers this frame's threads and wounds (within 96 blocks of the camera); returns whether anything of the skill shows. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        THROWN.clear();WOUNDS.clear();eye=camera;delta=MathHelper.clamp(tickDelta,0,1);clock=StandRush.ticks+delta;
        if(mc.world==null)return false;
        long frames=StoneSever.frames();
        for(var c:StoneSever.all()){
            float t=c.age(tickDelta);if(t<0||t>c.end()+1)continue;
            boolean hand=c.hand!=null&&frames-c.frame<=2,seen=frames-c.seen<=2;
            Vec3d about=hand?c.hand:c.anchor;
            if(about==null||about.squaredDistanceTo(camera)>FAR*FAR)continue;
            THROWN.add(new Thrown(c,t,hand,seen));
        }
        for(var s:StoneSever.severed()){
            var e=mc.world.getEntityById(s.id) instanceof LivingEntity l?l:null;
            Vec3d about=e!=null?e.getPos():s.last;
            if(about==null||about.squaredDistanceTo(camera)>FAR*FAR)continue;
            WOUNDS.add(new Wound(s,e,e!=null&&DiamondBloodFx.ownEyes(mc,e)));
        }
        return !THROWN.isEmpty()||!WOUNDS.isEmpty()||!DROPS.isEmpty()||!BURSTS.isEmpty();
    }

    /** Everything of this frame, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        for(var th:THROWN)thrown(m,th);
        for(var b:BURSTS)burst(m,b);
        for(var w:WOUNDS)wound(m,w);
        for(var d:DROPS)drop(m,d);
    }

    /** The way a cast's thread runs (level; from its hand to where it holds, or the way it was thrown). */
    private static Vec3d line(StoneSever.Cast c,boolean hand){
        if(hand&&c.anchor!=null){Vec3d d=c.anchor.subtract(c.hand);if(d.lengthSquared()>1e-4)return d.normalize();}
        return way(c.yaw);
    }

    /** A cast's own light: leaving the hand, flying, catching, drawing tight, snapping. */
    private static void thrown(FxTex.Mesh m,Thrown th){
        var c=th.c;float t=th.t;int seed=c.seed;
        Vec3d go=line(c,th.hand),side=right(go),high=up(go,side);
        if(th.hand){
            float g=Ease.window(t,StoneSever.THROW-.05f,StoneSever.THROW+.24f,.04f,.2f);
            if(g>.01f){
                Vec3d p=near(c.hand,.1);
                m.sprite(p,.2,Ease.hash(seed)*6.3,Shape.FLARE,light(.85f*g,1.5f).seed(seed+1));
                m.sprite(p,.34,0,Shape.GLOW,light(.3f*g,1.1f));
            }
            // a glint on its end as it runs out, a streak behind it
            if(c.tip!=null){
                float arrive=c.caught()?c.caughtAt:!Float.isNaN(c.missedAt)?Math.max(c.missedAt,StoneSever.CONTACT):StoneSever.CONTACT;
                float fly=Ease.window(t,StoneSever.THROW,arrive+.08f,.03f,.1f);
                Vec3d d=c.tip.subtract(c.hand);double far=d.length();
                if(fly>.01f&&far>.3){
                    d=d.multiply(1/far);
                    m.stretch(c.tip.subtract(d.multiply(Math.min(.9,far*.5))),c.tip.add(d.multiply(.08)),.05,Shape.STREAK,light(.6f*fly,1.45f).seed(seed+3));
                    m.sprite(c.tip,.12,t*9,Shape.FLARE_B,light(.8f*fly,1.55f).seed(seed+4));
                }
            }
        }
        if(c.caught()&&c.anchor!=null){
            float since=t-c.caughtAt;
            if(since>=0&&since<CATCH){
                float on=1-since/CATCH,flash=(float)Math.pow(1-Math.min(1,since/.16f),1.4);
                Vec3d at=c.anchor,p=near(at,.3);
                if(flash>.01f){m.sprite(p,.3,Ease.hash(seed+5)*6.3,Shape.FLARE,light(.9f*flash,1.6f).seed(seed+5));m.sprite(p,.5,0,Shape.GLOW,light(.35f*flash,1.1f));}
                double R=(.16+.42*Ease.out(since,0,CATCH))/RING_SOFT_FRONT;
                m.plane(at,side.multiply(R),high.multiply(R),Shape.RING_SOFT,light(.7f*on*on,1.25f).seed(seed+6));
                if(since<.3f)m.sprite(p,.34,Ease.hash(seed+7)*6.3,Book.BURST,since/.3f,ink(.45f*(1-since/.3f)).seed(seed+7));
                double floor=FxSolids.groundY(MinecraftClient.getInstance().world,at)+.03;
                for(int k=0;k<CATCH_SPARKS;k++){
                    float life=.3f+.3f*(float)Ease.hash(seed+k*3+11);if(since>=life)continue;
                    Vec3d d=out(seed+k*7+13,2.2,.25).add(go.multiply(-.5)).normalize();
                    HeavyPunchFx.spark(m,FxToss.over(at,d.multiply(2+3*Ease.hash(seed+k*5+17)),3.0,GRAVITY,floor,.36,.6),since,life,BLUE,1,seed+k,.035);
                }
            }
        }
        // the noose drawing tight on the joint: brighter until the cut
        if(c.caught()&&!c.snapped()&&c.joint!=null&&th.seen){
            float cutAt=c.cut()?c.cutAt:c.caughtAt+StoneSever.BIND;
            float w=StoneSever.tight(c,t)*(1-Ease.smooth(t,cutAt,cutAt+.05f));
            if(w>.01f){
                float flick=.78f+.22f*MathHelper.sin(t*47+seed);
                Vec3d p=near(c.joint,.22);
                m.sprite(p,.1+.05*w,t*2.2,Shape.FLARE_B,light(.55f*w*flick,1.5f).seed(seed+21));
                m.sprite(p,.22,0,Shape.GLOW,light(.22f*w,1.1f));
            }
        }
        if(c.snapped()){
            float since=t-c.snappedAt;Vec3d at=c.caught()&&c.anchor!=null?c.anchor:c.tip;
            if(at!=null&&since>=0&&since<SNAPPED){
                float on=1-since/SNAPPED;
                m.sprite(near(at,.2),.2,Ease.hash(seed+31)*6.3,Shape.FLARE_B,light(.7f*on*on,1.4f).seed(seed+31));
                for(int k=0;k<6;k++){
                    float life=.22f+.18f*(float)Ease.hash(seed+k*3+33);if(since>=life)continue;
                    HeavyPunchFx.spark(m,FxToss.free(at,out(seed+k*7+35,2.4,.2).multiply(1.2+1.8*Ease.hash(seed+k*5+37)),3.0,GRAVITY*.5),since,life,BLUE,1,seed+k+40,.03);
                }
            }
        }
    }

    /** The cut's flash and burst, or a spurt's. */
    private static void burst(FxTex.Mesh m,Burst b){
        float since=(float)((clock-b.born)/20);if(since<0)return;
        int seed=b.seed;double k=b.scale;Vec3d at=b.at,n=b.normal;
        if(b.kind==SPURT_BURST){
            if(since>=SPURT||b.own)return;
            float a=1-Ease.smooth(since,SPURT-.12f,SPURT);
            m.sprite(near(at.add(n.multiply(.08*k)),.12),.2*k,Ease.hash(seed)*6.3,Book.SPLATTER,since/SPURT,Paint.matte(BLOOD,.9f*a).seed(seed));
            return;
        }
        if(since>=CUT)return;
        if(!b.own){
            Vec3d p=near(at,.3);
            // the line of the cut across the limb, there and gone
            float w=since/.2f;
            if(w<1){
                double half=(.22+.5*Ease.out(since,0,.09f))*k;
                m.stretch(at.subtract(b.across.multiply(half)),at.add(b.across.multiply(half)),(.05*(1-w)+.01)*k,Shape.STREAK,light(1-w*w,1.75f).seed(seed+1));
            }
            float flash=(float)Math.pow(1-Math.min(1,since/.2f),1.3);
            if(flash>.01f){m.sprite(p,.42*k,Ease.hash(seed+2)*6.3,Shape.FLARE,light(.95f*flash,1.7f).seed(seed+2));m.sprite(p,.75*k,0,Shape.GLOW,light(.4f*flash,1.15f));}
            if(since<.4f){
                Vec3d v=n.crossProduct(b.across);double R=(.14+.5*Ease.out(since,0,.4f))*k/RING_SOFT_FRONT;float on=1-since/.4f;
                m.plane(at,b.across.multiply(R),v.multiply(R),Shape.RING_SOFT,light(.75f*on*on,1.3f).seed(seed+3));
            }
            if(since<.3f)m.sprite(p,.5*k,Ease.hash(seed+4)*6.3,Book.BURST,since/.3f,ink(.5f*(1-since/.3f)).seed(seed+4));
            if(since<SPLATTER){
                float a=1-Ease.smooth(since,SPLATTER-.15f,SPLATTER);
                m.sprite(near(at.add(n.multiply(.1*k)),.25),.52*k,Ease.hash(seed+5)*6.3,Book.SPLATTER,since/SPLATTER,Paint.matte(BLOOD,.96f*a).seed(seed+5));
                if(since<.14f)m.sprite(p,.36*k,0,Shape.GLOW,Paint.light(BLOOD,.3f*(1-since/.14f),1.15f).seed(seed+6));
            }
        }
        // sparks of the thread's light, out along the cut
        for(int i=0;i<CUT_SPARKS;i++){
            float life=.35f+.35f*(float)Ease.hash(seed+i*3+41);if(since>=life)continue;
            Vec3d d=b.across.multiply((i%2==0?1:-1)*(.5+Ease.hash(seed+i*5+47))).add(out(seed+i*7+43,2.6,.35).multiply(.8)).normalize();
            HeavyPunchFx.spark(m,FxToss.over(at,d.multiply((2.2+3.2*Ease.hash(seed+i*11+53))*k),3.0,GRAVITY,b.floor+.03,.36,.6),since,life,BLUE,1,seed+i,.04);
        }
    }

    /** One with a part off: the wet cut on the stump and on the piece, the blood the piece lies in, the wound sewn shut, and the part's popping back. */
    private static void wound(FxTex.Mesh m,Wound w){
        var s=w.s;var e=w.e;double now=s.now(delta);
        boolean body=e!=null&&!e.isInvisible()&&!w.own;
        for(int p=0;p<2;p++){
            if(s.since[p]<=StoneSever.NONE)continue;
            int seed=s.id*131+p*17+(int)s.since[p];
            float age=(float)((now-s.since[p])/20),left=(float)((s.until[p]-now)/20);
            if(age<0)continue;
            boolean off=!s.ended()&&left>0;
            // (the blood dries a little over the ten seconds: red still, darker)
            int dry=DiamondBloodFx.dry(.5f*Ease.smooth(age,2,9));
            var piece=s.pieces[p];
            if(piece!=null){
                if(StoneSeverRender.where(s,p,delta,PLACE)){
                    Vec3d end=PLACE.end(piece),n=axis(PLACE.turn,0,-1,0),u=axis(PLACE.turn,1,0,0),v=axis(PLACE.turn,0,0,1);
                    double r=piece.across*.5/16*piece.scale*1.3;
                    m.plane(end.add(n.multiply(.004)),u.multiply(r),v.multiply(r),Shape.SPLAT_A,Paint.matte(BLOOD,.97f*PLACE.alpha).tint(dry).seed(seed+2));
                }
                pool(m,s,piece,now,seed);
                // (2.206.0) gone from the floor as the part pops back: a small puff of light where it lay, a few motes rising
                float gone=-left;
                if(!s.ended()&&gone>=0&&gone<GONE){
                    double[] q=piece.toss.at(Math.max(0,(s.until[p]-piece.since)/20.0));
                    Vec3d lay=new Vec3d(q[0],q[1],q[2]);
                    float on=1-gone/GONE;double k=Math.max(.6,piece.scale);
                    m.sprite(near(lay,.1),(.22+.3*Ease.out(gone,0,.2f))*k,0,Shape.GLOW,light(.5f*on*on,1.15f).seed(seed+90));
                    m.sprite(near(lay,.12),.2*k*on,Ease.hash(seed+91)*6.3,Shape.FLARE_B,light(.8f*on*on,1.5f).seed(seed+91));
                    for(int i=0;i<GONE_MOTES;i++){
                        float life=.2f+.15f*(float)Ease.hash(seed+i*3+92);if(gone>=life)continue;
                        HeavyPunchFx.spark(m,FxToss.free(lay,out(seed+i*7+93,1.2,.9).multiply((.7+.8*Ease.hash(seed+i*5+94))*k),2.5,-1.5),gone,life,BLUE,1,seed+i+95,.024);
                    }
                }
            }
            if(!body)continue;
            if(off){
                var st=StoneSever.stump(e,p,delta);
                Vec3d n=axis(st.upper,0,1,0),u=axis(st.upper,1,0,0),v=axis(st.upper,0,0,1);
                double r=st.across*.5/16*st.scale*1.3;
                m.plane(st.joint.add(n.multiply(.004)),u.multiply(r),v.multiply(r),Shape.SPLAT_A,Paint.matte(BLOOD,.97f).tint(dry).seed(seed+1));
                // sewn shut: a glint, and a ring closing on it
                if(!Double.isNaN(s.staunchedAt)){
                    float since=(float)((now-s.staunchedAt)/20);
                    if(since>=0&&since<STAUNCH){
                        float on=1-since/STAUNCH;double R=(.3-.2*Ease.out(since,0,.3f))*st.scale;
                        Vec3d near=near(st.joint,.2);
                        m.sprite(near,.2*st.scale,Ease.hash(seed+6)*6.3,Shape.FLARE_B,light(.85f*on*on,1.55f).seed(seed+6));
                        m.plane(st.joint.add(n.multiply(.01)),u.multiply(R/.7),v.multiply(R/.7),Shape.RING_LINES,light(.8f*on,1.3f).seed(seed+7));
                    }
                }
            }
            // (2.206.0) back with a pop: a flash and a glint at the seam, a soft ring puffing out round it, short lines of light
            // thrown straight out all round it (as round a drawn "pop"), sparks thrown out all round, twinkles down the limb
            float back=-left;
            if(!s.ended()&&back>=0&&back<POP){
                var st=StoneSever.stump(e,p,delta);
                Vec3d n=axis(st.upper,0,1,0),u=axis(st.upper,1,0,0),v=axis(st.upper,0,0,1),at=st.joint,near=near(at,.25);
                double k=st.scale;float flash=(float)Math.pow(1-Math.min(1,back/.18f),1.3);
                if(flash>.01f){m.sprite(near,.48*k,Ease.hash(seed+71)*6.3,Shape.FLARE_B,light(.95f*flash,1.65f).seed(seed+71));m.sprite(near,.85*k,0,Shape.GLOW,light(.42f*flash,1.12f));}
                // the ring puffs out from the seam (it does not close on it: nothing is sewn)
                double R=(.1+.4*Ease.out(back,0,.3f))*k;float ring=1-Ease.smooth(back,.05f,.34f);
                if(ring>.01f)m.plane(at.add(n.multiply(.01)),u.multiply(R/RING_SOFT_FRONT),v.multiply(R/RING_SOFT_FRONT),Shape.RING_SOFT,light(.7f*ring*ring,1.25f).seed(seed+73));
                // the lines: in the plane the eye looks at, each from a little way out to further out, thinning as it goes
                float lines=back/.2f;
                if(lines<1){
                    Vec3d to=eye.subtract(at);double far=to.length();
                    if(far>.5){
                        to=to.multiply(1/far);
                        Vec3d side=to.crossProduct(new Vec3d(0,1,0));side=side.lengthSquared()<1e-6?new Vec3d(1,0,0):side.normalize();Vec3d up=side.crossProduct(to);
                        double from=(.14+.3*Ease.out(back,0,.14f))*k,long_=(.22*(1-lines)+.05)*k;
                        for(int i=0;i<POP_LINES;i++){
                            double a=(i+.6*Ease.hash(seed+i*5+110))*Math.PI*2/POP_LINES,reach=.8+.4*Ease.hash(seed+i*3+111);
                            Vec3d d=side.multiply(Math.cos(a)).add(up.multiply(Math.sin(a)));
                            m.stretch(near.add(d.multiply(from*reach)),near.add(d.multiply((from+long_)*reach)),(.035*(1-lines)+.008)*k,Shape.STREAK,light(.9f*(1-lines*lines),1.7f).seed(seed+i+112));
                        }
                    }
                }
                for(int i=0;i<POP_SPARKS;i++){
                    float life=.28f+.17f*(float)Ease.hash(seed+i*3+74);if(back>=life)continue;
                    HeavyPunchFx.spark(m,FxToss.free(at,out(seed+i*7+75,2.4,.3).multiply((2.4+2.6*Ease.hash(seed+i*5+76))*k),3.4,-1.2),back,life,BLUE,1,seed+i+80,.042);
                }
                // twinkles down the limb that is there again, one after another
                Vec3d down=axis(st.lower,0,1,0);double len=st.length/16.0*k;
                for(int i=0;i<TWINKLES;i++){
                    float t=back-.05f-.06f*i;if(t<0||t>=.2f)continue;
                    float tw=MathHelper.sin((float)Math.PI*t/.2f);
                    Vec3d q=near(at.add(down.multiply(len*(.25+.25*i))).add(u.multiply((Ease.hash(seed+i*9+85)-.5)*.3*k)).add(v.multiply((Ease.hash(seed+i*9+86)-.5)*.3*k)),.4);
                    m.sprite(q,.26*k*tw,Ease.hash(seed+i*9+87)*6.3+t*5,Shape.FLARE,light(.95f*tw,1.6f).seed(seed+i+87));
                    m.sprite(q,.3*k*tw,0,Shape.GLOW,light(.3f*tw,1.1f));
                }
            }
        }
    }

    /** The blood a piece lies in: it spreads a little from under the piece's cut end once it has come to rest, dries, and goes after the piece is gone (the part back). */
    private static void pool(FxTex.Mesh m,StoneSever.Severed s,StoneSever.Piece piece,double now,int seed){
        if(m.light())return;
        float age=(float)((now-piece.since)/20)-StoneSeverRender.TUMBLE*.85f;if(age<=0)return;
        float a=.9f*(s.ended()?1-Ease.smooth((float)((now-s.endedAt)/20),0,StoneSever.FADE):1-Ease.smooth((float)((now-s.until[piece.part])/20),.3f,1.6f));
        if(a<=.004f)return;
        double[] q=piece.toss.at(60);
        var end=new Quaternionf(piece.flat).mul(piece.turn).transform(new Vector3f(0,-piece.length*.5f/16f*piece.scale,0));
        double size=(.07+.2*Ease.out(age,0,3))*Math.max(.6,piece.scale),turn=Ease.hash(seed+61)*6.3;
        Vec3d c=new Vec3d(q[0]+end.x,piece.floor+.021,q[2]+end.z),u=new Vec3d(Math.cos(turn),0,Math.sin(turn)).multiply(size),v=new Vec3d(-Math.sin(turn),0,Math.cos(turn)).multiply(size);
        m.plane(c,u,v,Shape.SPLAT_A,Paint.matte(BLOOD,a).tint(DiamondBloodFx.dry(.8f*Ease.smooth(age,1.5f,7))).seed(seed+61));
    }

    /** A drop where its throw has it now, or the mark it left on the floor. */
    private static void drop(FxTex.Mesh m,Drop d){
        float age=(float)((clock-d.born)/20);if(age<0)return;
        if(Float.isNaN(d.lands)||age<d.lands){
            double[] q=d.toss.at(age);
            Vec3d p=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
            if(vl<1e-3||p.squaredDistanceTo(eye)>FAR*FAR)return;
            Vec3d dir=vel.multiply(1/vl);
            if(!m.light())m.stretch(p.subtract(dir.multiply(Math.min(.2,vl*.03))),p,d.half,Shape.DROP,Paint.matte(BLOOD,.93f).seed(d.seed));
            else if(d.half>.02)m.stretch(p.subtract(dir.multiply(Math.min(.07,vl*.01))),p,d.half*.45,Shape.SPARK,Paint.light(BLOOD,.2f,1.15f).seed(d.seed));
            return;
        }
        if(m.light())return;
        float since=age-d.lands;if(since>SPLAT_STAYS+SPLAT_FADES)return;
        double size=d.size*(.35+.65*Ease.out(since,0,.08f)),turn=Ease.hash(d.seed+5)*6.3;
        Vec3d c=new Vec3d(d.lx,d.floor+.02+.0004*(d.seed&31),d.lz),u=new Vec3d(Math.cos(turn),0,Math.sin(turn)).multiply(size),v=new Vec3d(-Math.sin(turn),0,Math.cos(turn)).multiply(size);
        m.plane(c,u,v,(d.seed&1)==0?Shape.SPLAT_B:Shape.SPLAT_A,Paint.matte(BLOOD,.9f*(1-Ease.smooth(since,SPLAT_STAYS,SPLAT_STAYS+SPLAT_FADES))).tint(DiamondBloodFx.dry(Ease.smooth(since,.5f,3.5f))).seed(d.seed));
    }

    /** The light the flashes throw on the world round them. */
    static void frame(FxFrame f,Vec3d camera){
        for(var th:THROWN){
            var c=th.c;float t=th.t;
            if(th.hand){float g=Ease.window(t,StoneSever.THROW-.05f,StoneSever.THROW+.2f,.04f,.16f);if(g>.01f)f.light(c.hand,0x8fd8ff,3.5,.7f*g);}
            if(c.caught()&&c.anchor!=null){float since=t-c.caughtAt;if(since>=0&&since<.3f)f.light(c.anchor,0x8fd8ff,4.5,1.1f*Ease.smooth(since,0,.02f)*(float)Math.pow(1-since/.3f,.8));}
        }
        for(var b:BURSTS){
            if(b.kind!=CUT_BURST)continue;
            float since=(float)((clock-b.born)/20);if(since<0||since>=.4f)continue;
            f.light(b.at,0xb4e6ff,6.5,2.1f*Ease.smooth(since,0,.015f)*(float)Math.pow(1-since/.4f,.8));
        }
        for(var w:WOUNDS){
            var s=w.s;if(w.e==null||s.ended())continue;
            double now=s.now(delta);
            for(int p=0;p<2;p++){
                if(s.since[p]<=StoneSever.NONE)continue;
                float back=(float)((now-s.until[p])/20);if(back<0||back>=.3f)continue;
                f.light(StoneSever.stump(w.e,p,delta).joint,0x8fd8ff,4,.9f*Ease.smooth(back,0,.02f)*(float)Math.pow(1-back/.3f,.8));
            }
        }
    }
}
