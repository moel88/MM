package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxMeshes;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.StoneFreeLasso;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_B_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_FRONT;
import static dev.sangwoo.celestialfall.client.stand.HeavyPunchFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StonePunchFx.SKY;
import static dev.sangwoo.celestialfall.client.stand.StonePunchFx.WHITE;

/**
 * The light of Stone Free's H (2.209.0; StoneLasso has what it is). The thread and its loop are StoneLassoRender's; this
 * is everything round them, drawn as its R's is (the textured effects; pale sky blue and white, a pale layer under the
 * large pieces so they are seen against a bright sky too).
 * <p>
 * (2.210.0, "이펙트도 너무 작고 실 이펙트도 별로고": made again, as large as its R's)
 * <ul>
 * <li>the throw: light gathering in the hand as it winds up; a glint, lines of speed and a ring of air thrown open as the
 * loop leaves it; a smear of light after the loop as it flies, and a glow on it;</li>
 * <li>the catch: a burst and a flash on whom it caught, lines of speed, rings of air thrown open round them, threads of
 * light cinching in round them, sparks; dust thrown up where they stood as they are yanked off the ground. Bounced off
 * a guard: a hard flash in the guard's blue;</li>
 * <li>the swing: a band of flowing light swept out behind them as they go (their whole length, flung out), a smear of
 * light along their way, the thread's sweep (a fan of light from the hand, and the thread seen a moment behind), a glow
 * along the thread with glints running out along it to them, light in the hand, a ring of wind turning on the ground
 * under the swing, and dust kicked up under them and thrown round with it; all of it the larger and brighter the faster
 * they go;</li>
 * <li>whom the swung body strikes: a burst, a flash, lines of speed, a ring of shock and sparks thrown on along its way
 * (a guard that takes it: a hard flash);</li>
 * <li>the slam: a burst as large as its R's and a white one in it, a flash, lines of speed, rings of shock run out over
 * the ground past all it reaches, a dome of pressure, a pillar of light and streaks shot up, a ring of dust thrown up
 * and blown out, bits of the ground and sparks flung out, the coils springing off them in loose ends of light; a dark
 * mark left on the ground, the world round it lit, and a short impact frame in the thread's blue for whoever is near.</li>
 * </ul>
 * Everything is a function of the cast's own clock (the sparks, the bits and the dust are thrown once each, from where
 * they were, and are where their throw has them at this frame: {@link FxToss}).
 */
final class StoneLassoFx {
    private StoneLassoFx(){}
    static final double GRAVITY=StoneSeverFx.GRAVITY;
    /** How far all of it is seen from (blocks). */
    static final double FAR=96;
    /** Seconds: how long the light of a catch plays, of a blow of the swung body, of the slam, and its mark on the ground. */
    static final float CATCH=.6f,BLOW=.55f,SLAM=1.8f,MARK=4.5f;
    /** Half the slam's burst (blocks: a little larger than its R's), and half a blow's of the swung body. */
    static final double SLAM_BURST=StonePunchFx.BURST_HALF*1.15,BLOW_BURST=StonePunchFx.BURST_HALF*.52;
    /** How many: sparks of the catch, of a blow of the swung body; puffs of dust kicked up under the swing; sparks, bits and loose ends of the slam. */
    /** How far round behind them their wake on the ground reaches at their fastest (radians), and in how many steps. */
    static final double WAKE=Math.PI*1.15;static final int WAKE_STEPS=40;
    static final int CATCH_SPARKS=16,BLOW_SPARKS=14,KICKED=12,SLAM_SPARKS=40,BITS=28,ENDS=10;
    /** The slam's impact frame, in the thread's blue. */
    static final FxFrame.ImpactLook LOOK=new FxFrame.ImpactLook(0x021626,0xeaf8ff,0xf2fbff,0x010b14,0x2a86c0);

    record Shown(StoneLasso.Cast c,float t,boolean hand){}
    private static final List<Shown> SHOWN=new ArrayList<>();
    private static Vec3d eye=Vec3d.ZERO;
    private static float delta;

    static void clear(){SHOWN.clear();}

    static Paint sky(float a,float heat){return StonePunchFx.sky(a,heat);}
    static Paint white(float a,float heat){return StonePunchFx.white(a,heat);}
    static Paint pale(float a){return StonePunchFx.pale(a);}
    static Paint flow(float heat){return StonePunchFx.flow(heat);}
    static Paint ink(float a){return StoneRushFx.ink(a);}

    /** A flash on a body is drawn a little toward the eye from there: at the place itself the body would hide half of it. */
    private static Vec3d near(Vec3d p,double by){
        Vec3d v=eye.subtract(p);double far=v.length();
        return far<by+.4?p:p.add(v.multiply(by/far));
    }
    private static Vec3d out(int seed,double level,double lift){
        double az=Ease.hash(seed)*Math.PI*2,el=(Ease.hash(seed+2)-.5+lift)*level;
        return new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
    }
    /** The screen's right at {@code p} turned square to {@code along} (for a stroke along it, facing the eye). */
    private static Vec3d across(Vec3d p,Vec3d along){
        Vec3d side=along.crossProduct(eye.subtract(p));double l=side.length();
        return l<1e-6?Vec3d.ZERO:side.multiply(1/l);
    }
    /** The day's light on the dust (StonePunchFx's tint of it). */
    private static int dust(MinecraftClient mc){
        float day=(float)(.3+.7*Math.max(0,Math.min(1,(mc.world.getSkyBrightness(delta)-.2)/.8)));
        return HeavyPunchFx.grey(day);
    }
    /** A puff of the ground's dust (as Crazy Diamond's H's: DUST's warm greys, not the pale mist of a punch through the air). */
    private static void puff(FxTex.Mesh m,Vec3d c,double half,float alpha,float u,int seed,int tint,float lit){
        HeavyPunchFx.puff(m,c,half,alpha,u,seed,tint,lit,FxTex.Palette.DUST);
    }

    /** Gathers this frame's lassos (within 96 blocks of the camera); returns whether anything of them shows. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        SHOWN.clear();eye=camera;delta=tickDelta;
        if(mc.world==null)return false;
        long frames=StoneLasso.frames();
        for(var c:StoneLasso.all()){
            float t=c.age(tickDelta);if(t<0||t>c.end()+MARK)continue;
            if(c.center.squaredDistanceTo(camera)>FAR*FAR)continue;
            SHOWN.add(new Shown(c,t,c.hand!=null&&frames-c.frame<=2));
        }
        return !SHOWN.isEmpty();
    }

    /** Everything of this frame, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        for(var s:SHOWN)lasso(mc,m,s);
    }

    private static void lasso(MinecraftClient mc,FxTex.Mesh m,Shown s){
        var c=s.c;float t=s.t;
        boolean line=c.lineFrame==StoneLasso.frames()&&c.lineN>1;
        if(s.hand)thrown(m,c,t);
        if(line&&!c.caught()&&Float.isNaN(c.turned())&&c.loopAt!=null)flying(m,c,t);
        if(c.bounced()&&mc.world.getEntityById(c.target) instanceof LivingEntity g)bounced(m,c,g,t);
        if(c.caught()&&mc.world.getEntityById(c.target) instanceof LivingEntity v){
            caught(mc,m,c,v,t);
            yanked(mc,m,c,t);
            float wake=c.down()?c.impact()+.3f:Float.isNaN(c.letGo())?c.impact():c.letGo()+.2f;
            if(t>=c.caughtAt&&t<wake){
                swept(m,c,v,t);
                if(line&&s.hand&&StoneLasso.swinging(c,t))fan(m,c,v,t);
                ground(mc,m,c,t);
            }
            kicked(mc,m,c,t);
        }
        if(line&&s.hand)glow(m,c,t);
        for(var h:c.swept)blow(mc,m,c,h,t);
        if(c.down())slam(mc,m,c,t);
    }

    // ───────────────────────────── the throw ─────────────────────────────

    /** Light gathering in its hand as it winds up; a glint, lines of speed and a ring of air thrown open as the loop leaves it. */
    private static void thrown(FxTex.Mesh m,StoneLasso.Cast c,float t){
        int seed=c.seed;Vec3d hand=c.hand;
        float g=Ease.smooth(t,0,StoneLasso.WIND)*(1-Ease.smooth(t,StoneLasso.THROW,StoneLasso.THROW+.1f));
        if(g>.01f){
            m.sprite(hand,.55+.15*g,t*3,Shape.GLOW,sky(.5f*g,1.2f));
            m.sprite(hand,.4,t*2.4,Shape.FLARE,white(.8f*g,1.6f).seed(seed+1));
        }
        float k=FxLib.kick(t,StoneLasso.THROW,.08f);
        if(k>.01f){
            m.sprite(hand,1.0,Ease.hash(seed)*6.3,Shape.FLARE,white(k,1.8f).seed(seed+2));
            m.sprite(hand,1.5,0,Shape.GLOW,sky(.55f*k,1.25f));
            m.sprite(hand,2.0,Ease.hash(seed+3)*6.3,Shape.RING_LINES,sky(.65f*k,1.3f).worn(Ease.smooth(t,StoneLasso.THROW+.03f,StoneLasso.THROW+.2f),.2f).seed(seed+3));
        }
        float u=(t-StoneLasso.THROW)/.3f;
        if(u>=0&&u<1){
            Vec3d go=StoneLasso.forward(c.yaw),side=new Vec3d(-go.z,0,go.x),up=new Vec3d(0,1,0);
            double R=(.2+1.25*Ease.out(u,0,.7f))/RING_FRONT;float on=Ease.smooth(u,0,.06f),w=Ease.smooth(u,.25f,1);
            Vec3d at=hand.add(go.multiply(.35));
            m.plane(at,side.multiply(R),up.multiply(R),Shape.RING,ink(.35f*on).worn(w,.18f).seed(seed+4));
            m.plane(at,side.multiply(R),up.multiply(R),Shape.RING,sky(.85f*on,1.2f).worn(w,.18f).seed(seed+4));
        }
    }
    /** The loop as it flies: a smear of light after it and a glow on it. */
    private static void flying(FxTex.Mesh m,StoneLasso.Cast c,float t){
        if(t<StoneLasso.THROW||c.hand==null)return;
        float fl=StoneLasso.flown(t);
        float a=Ease.smooth(t,StoneLasso.THROW,StoneLasso.THROW+.05f)*(1-Ease.smooth(t,StoneLasso.CONTACT,StoneLasso.CONTACT+.15f))*c.lineAlpha;
        if(a<=.01f)return;
        Vec3d head=c.loopAt,to=StoneLasso.aimPoint(c),tail=StoneLassoRender.flight(c.hand,to,Math.max(0,fl-.3f));
        int seed=c.seed+9;
        if(head.distanceTo(tail)>.3){
            m.stretch(tail,head,.38,Shape.SMEAR,pale(.35f*a).seed(seed));
            m.stretch(tail,head,.38,Shape.SMEAR,sky(.8f*a,1.2f).seed(seed));
            m.stretch(StoneLassoRender.flight(c.hand,to,Math.max(0,fl-.12f)),head,.16,Shape.SMEAR_B,white(.7f*a,1.5f).seed(seed+1));
        }
        m.sprite(head,.9,t*5,Shape.GLOW,sky(.4f*a,1.2f));
        m.sprite(head,.45,t*7,Shape.FLARE_B,white(.6f*a,1.6f).seed(seed+2));
    }
    /** Bounced off a guard: a hard flash in the guard's blue, lines of speed and sparks thrown aside. */
    private static void bounced(FxTex.Mesh m,StoneLasso.Cast c,LivingEntity g,float t){
        float since=t-c.bouncedAt;if(since<0||since>=.4f)return;
        int seed=c.seed+21;
        Vec3d p=near(g.getLerpedPos(delta).add(0,g.getHeight()*.62,0),.45);
        float k=FxLib.kick(since,0,.07f);
        m.sprite(p,.9,Ease.hash(seed)*6.3,Shape.FLARE_B,StonePunchFx.guard(k,1.8f).seed(seed));
        m.sprite(p,1.2,0,Shape.GLOW,StonePunchFx.guard(.45f*k,1.2f));
        m.sprite(p,1.6,Ease.hash(seed+1)*6.3,Shape.RING_LINES,StonePunchFx.guard(.6f*FxLib.kick(since,0,.1f),1.25f).seed(seed+1));
        if(!m.light())return;
        for(int j=0;j<10;j++){
            float last=.25f+.2f*(float)Ease.hash(seed+j*3);if(since>=last)continue;float u=since/last;
            Vec3d d=out(seed+j*5,2.2,.3);
            Vec3d q=p.add(d.multiply(.15+(1+1.2*Ease.hash(seed+j*7))*Ease.out(u,0,1)));
            m.stretch(q,q.add(d.multiply(.28*(1-.5*u))),.045,Shape.SPARK,StonePunchFx.guard(1-u*u,1.6f-.4f*u).seed(seed+j));
        }
    }

    // ───────────────────────────── the catch ─────────────────────────────

    /** Where whom it caught are now (their feet). */
    private static Vec3d feet(StoneLasso.Cast c,LivingEntity e,float t){
        return StoneLasso.swinging(c,t)&&e!=MinecraftClient.getInstance().player?StoneLasso.swung(c,t):e.getLerpedPos(delta);
    }
    /** The catch: a burst and a flash on them, lines of speed, rings of air thrown open round them, threads of light cinching in round them, sparks. */
    private static void caught(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,LivingEntity e,float t){
        float since=t-c.caughtAt;if(since<0||since>=CATCH)return;
        int seed=c.seed+7;float h=e.getHeight();
        Vec3d mid=feet(c,e,t).add(0,h*.55,0),p=near(mid,.4);
        double turn=Ease.hash(seed)*Math.PI*2;
        float k=FxLib.kick(since,0,.08f),on=Ease.smooth(since,0,.012f);
        if(k>.01f){
            m.sprite(p,1.7,0,Shape.GLOW,sky(.5f*k,1.25f));
            m.sprite(p,1.25,turn*.3,Shape.FLARE,white(k,1.8f).seed(seed+1));
            m.sprite(p,.85,turn*.3+.8,Shape.FLARE_B,white(k,1.9f).seed(seed+2));
        }
        m.sprite(p,2.6,turn*.7,Shape.RING_LINES,sky(.7f*FxLib.kick(since,0,.12f),1.3f).worn(Ease.smooth(since,.04f,.22f),.2f).seed(seed+3));
        float life=since/.42f;
        if(life<1){
            float gone=1-Ease.smooth(since,.36f,.42f);
            m.sprite(p,1.7,turn,Book.BURST,life,pale(.7f*on*gone).seed(seed+4));
            m.sprite(p,1.7,turn,Book.BURST,life,sky(.9f*on*gone,1.2f).seed(seed+4));
        }
        // rings of air thrown open round them, flat: one sharp (inked), a white one after it
        if(since<.32f){
            double R=(.3+2.3*Ease.out(since,0,.24f))/RING_FRONT;float w=Ease.smooth(since,.06f,.32f);
            m.plane(mid,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING,ink(.4f*on).worn(w,.18f).seed(seed+5));
            m.plane(mid,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING,sky(.9f*on,1.2f).worn(w,.18f).seed(seed+5));
        }
        float u2=(since-.05f)/.3f;
        if(u2>=0&&u2<1){
            double R=(.3+1.6*Ease.out(u2,0,.8f))/RING_B_FRONT;
            m.plane(mid.add(0,.1,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_B,white(.6f*(1-u2),1.15f).worn(Ease.smooth(u2,.35f,1),.2f).seed(seed+6));
        }
        // threads of light cinching in round them as the loop closes
        if(since<.32f){
            float a=on*(1-Ease.smooth(since,.16f,.32f));
            double r=1.5-1.1*Ease.out(since,0,.2f);
            for(int j=0;j<3;j++)
                FxMeshes.helix(m,mid.add(0,-h*.42,0),mid.add(0,h*.42,0),r,r*.85,1.8,since*22f+j*Math.PI*2/3,.13,since*9f+j*.37f,a,flow(1.45f).seed(seed+11+j*5),32);
        }
        // sparks of the thread's light
        double floor=FxSolids.groundY(mc.world,mid)+.03;
        for(int j=0;j<CATCH_SPARKS;j++){
            int sd=seed+j*17;float last=.35f+.3f*(float)Ease.hash(sd+1);
            Vec3d d=out(sd+3,1.6,.25);
            StonePunchFx.spark(m,FxToss.over(mid,d.multiply(3+3.5*Ease.hash(sd+5)),3.0,GRAVITY,floor,.36,.6),since,last,j%3==0?WHITE:SKY,on,sd,.05);
        }
    }
    /** Yanked off the ground: dust thrown up where they stood, and a ring of it run out over the ground there. */
    private static void yanked(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,float t){
        float since=t-c.caughtAt;if(since<0||since>=1.1f||c.from==null)return;
        double ground=FxSolids.groundY(mc.world,c.from.add(0,.3,0));
        if(c.from.y-ground>1.2)return;
        Vec3d at=new Vec3d(c.from.x,ground,c.from.z);int seed=c.seed+31;
        float ur=since/.35f;
        if(ur<1&&m.light()){
            double R=(.3+1.9*Ease.out(since,0,.3f))/RING_SOFT_FRONT;
            m.plane(at.add(0,.05,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,sky(.45f*Ease.smooth(since,0,.02f)*(1-ur),1.1f).seed(seed));
        }
        if(m.light())return;
        List<Vec3d> where=new ArrayList<>();List<float[]> cells=new ArrayList<>();
        FxLib.dustRing(at,since,0,.2,1.8,7,.6,where,cells,seed+3);
        int tint=dust(mc);
        for(int i=0;i<where.size();i++){
            float[] q=cells.get(i);float u=q[3];
            double half=q[0]/(.3+.35*Ease.out(u,0,.5f))*.82;
            puff(m,where.get(i).add(0,half*.3-.15,0),half,.75f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1)),Math.min(1,u*1.2f),(int)q[4],tint,1.1f);
        }
    }

    // ───────────────────────────── the swing ─────────────────────────────

    /** How long behind them (seconds of the swing) their wake reaches: the further round the faster they go. */
    static float span(float speed){return .07f+.13f*speed;}
    /** How strongly the swing's light is on {@code t} seconds in: in once they are yanked up, the stronger the faster; worn away after the slam or once let go of. */
    static float swingOn(StoneLasso.Cast c,float t){
        float end=c.down()?c.impact():Float.isNaN(c.letGo())?c.impact():c.letGo();
        float at=Math.min(t,end);
        return Ease.smooth(t,c.caughtAt+.04f,c.caughtAt+.22f)*(.35f+.65f*StoneLasso.speed(c,at));
    }
    /** How far the swing's light has worn away (after the slam, or once let go of). */
    static float swingWear(StoneLasso.Cast c,float t){
        float end=c.down()?c.impact():Float.isNaN(c.letGo())?c.impact()+.1f:c.letGo();
        return Ease.smooth(t,end-.005f,end+(c.down()?.22f:.15f));
    }
    /**
     * Their wake: a band of flowing light swept out behind them (their whole length as the swing flings them out, from
     * their head to their feet, along the way they came), a bright core along their middle, and a smear of light along
     * their way (pale under it, seen against a bright sky too).
     */
    private static void swept(FxTex.Mesh m,StoneLasso.Cast c,LivingEntity e,float t){
        float on=swingOn(c,t),wear=swingWear(c,t);if(on<=.01f||wear>=1)return;
        float end=c.down()?c.impact():Float.isNaN(c.letGo())?c.impact():c.letGo();
        float now=Math.min(t,end),speed=StoneLasso.speed(c,now),span=span(speed);
        float H=e.getHeight(),pivot=H*StoneLasso.HELD;int seed=c.seed+51;
        int n=30;
        Vec3d[][] band=new Vec3d[n+1][2],core=new Vec3d[n+1][2];float[] u=new float[n+1];float[][] al=new float[n+1][2],cal=new float[n+1][2];
        Vec3d[] mid=new Vec3d[n+1];
        double run=0;Vec3d last=null;
        for(int i=0;i<=n;i++){
            float s=i/(float)n,at=Math.max(c.caughtAt,now-span*s);
            Vec3d waist=StoneLasso.swung(c,at).add(0,pivot,0),h=StoneLasso.headWay(c,at,pivot);
            band[i][0]=waist.add(h.multiply((H-pivot)*.95));band[i][1]=waist.subtract(h.multiply(pivot*.95));
            core[i][0]=waist.add(h.multiply(.3));core[i][1]=waist.subtract(h.multiply(.3));
            mid[i]=waist;
            if(last!=null)run+=waist.distanceTo(last);last=waist;
            u[i]=(float)((run-t*5)/1.5);
            float a=on*(float)Math.pow(1-s,1.3)*Ease.smooth(s,0,.05f);
            al[i][0]=al[i][1]=a;cal[i][0]=cal[i][1]=a;
        }
        if(run<.4)return;
        m.grid(band,u,new float[]{0,1},al,1,flow(1.3f).worn(wear,.2f).seed(seed));
        m.grid(core,u,new float[]{0,1},cal,1,Paint.flow(FxTex.Palette.WHITE,.8f,1.6f).tint(WHITE).worn(wear,.2f).seed(seed+1));
        // the smear along their way: its newest two thirds, camera-facing, as wide as they are flung
        int k=(int)(n*.7);
        Vec3d[] lo=new Vec3d[k+1],hi=new Vec3d[k+1];
        double half=(.42+.25*speed)*H/1.8;
        for(int i=0;i<=k;i++){
            // (from its tail, the oldest, to its head on them)
            Vec3d p=mid[k-i],along=mid[Math.max(0,k-i-1)].subtract(mid[Math.min(n,k-i+1)]);
            Vec3d side=across(p,along).multiply(half*(.55+.45*i/(double)k));
            lo[i]=p.subtract(side);hi[i]=p.add(side);
        }
        m.strip(lo,hi,k+1,Shape.SMEAR_B,pale(.4f*on).worn(wear,.25f).seed(seed+2));
        m.strip(lo,hi,k+1,Shape.SMEAR_B,sky(.85f*on,1.2f).worn(wear,.25f).seed(seed+2));
    }
    /**
     * The thread's sweep: a fan of light from the hand out to them over the way they have just come (a thread turning fast
     * is seen as a blur), and the thread itself seen twice behind where it is.
     */
    private static void fan(FxTex.Mesh m,StoneLasso.Cast c,LivingEntity e,float t){
        if(!m.light())return;
        float on=swingOn(c,t)*Ease.smooth(StoneLasso.speed(c,t),.3f,.7f),wear=swingWear(c,t);if(on<=.01f||wear>=1)return;
        float speed=StoneLasso.speed(c,Math.min(t,c.impact())),span=span(speed)*.55f;
        float H=e.getHeight(),pivot=H*StoneLasso.HELD;int seed=c.seed+61;
        Vec3d hand=c.hand;
        int n=16,across=5;
        Vec3d[][] pts=new Vec3d[n+1][across+1];float[] u=new float[n+1],v=new float[across+1];float[][] al=new float[n+1][across+1];
        for(int j=0;j<=across;j++)v[j]=j/(float)across;
        for(int i=0;i<=n;i++){
            float s=i/(float)n,at=Math.max(c.caughtAt,t-span*s);
            Vec3d waist=StoneLasso.swung(c,at).add(0,pivot,0),h=StoneLasso.headWay(c,at,pivot);
            Vec3d to=waist.add(h.multiply(e.getHeight()*.68-pivot));
            u[i]=s*3-t*4;
            for(int j=0;j<=across;j++){
                float w=j/(float)across;
                pts[i][j]=hand.lerp(to,w);
                al[i][j]=on*.55f*(float)Math.pow(1-s,1.6)*Ease.smooth(s,0,.08f)*(float)Math.sqrt(w)*(1-Ease.smooth(w,.9f,1));
            }
        }
        m.grid(pts,u,v,al,0,flow(1.2f).worn(wear,.2f).seed(seed));
        // the thread a moment behind where it is, twice
        for(int k=0;k<3;k++){
            float at=t-(.012f+.014f*k)*(1+speed);if(at<c.caughtAt)continue;
            Vec3d waist=StoneLasso.swung(c,at).add(0,pivot,0),h=StoneLasso.headWay(c,at,pivot);
            Vec3d to=waist.add(h.multiply(e.getHeight()*.68-pivot));
            float a=on*(.5f-.13f*k);
            m.stretch(hand,to,.07,Shape.STREAK,sky(a,1.3f).worn(wear,.2f).seed(seed+k*3+1));
        }
    }
    /** The thread's own light: a glow along it, glints running out along it, light in the hand. */
    private static void glow(FxTex.Mesh m,StoneLasso.Cast c,float t){
        if(!m.light())return;
        int n=c.lineN;Vec3d[] line=c.line;
        boolean holds=c.caught()&&t>=c.caughtAt;
        float speed=holds&&StoneLasso.swinging(c,t)?StoneLasso.speed(c,t):0;
        float flash=holds?Math.max(FxLib.kick(t,c.caughtAt,.12f),c.down()?FxLib.kick(t,c.impact(),.16f):0):0;
        float a=c.lineAlpha*(.32f+.4f*speed+.5f*flash);
        if(a<=.01f)return;
        Vec3d[] lo=new Vec3d[n],hi=new Vec3d[n];
        double half=.09+.05*speed+.08*flash;
        for(int i=0;i<n;i++){
            Vec3d along=line[Math.min(n-1,i+1)].subtract(line[Math.max(0,i-1)]);
            Vec3d side=across(line[i],along).multiply(half);
            lo[i]=line[i].subtract(side);hi[i]=line[i].add(side);
        }
        m.strip(lo,hi,n,Shape.STREAK,sky(a,1.25f+.4f*flash).seed(c.seed+71));
        // glints running out along it to whom it holds
        if(holds&&speed>0){
            for(int k=0;k<6;k++){
                float period=.2f+.1f*(float)Ease.hash(c.seed+k*7),q=((t+(float)Ease.hash(c.seed+k*11)*period)%period)/period;
                double at=(.1+.85*q)*(n-1);int i=(int)Math.floor(at);if(i>=n-1)continue;
                Vec3d p=line[i].lerp(line[i+1],at-i),d=line[i+1].subtract(line[i]);
                if(d.lengthSquared()<1e-8)continue;d=d.normalize();
                float al=a*(float)Math.sin(Math.PI*q)*1.3f;
                m.stretch(p.subtract(d.multiply(.3)),p.add(d.multiply(.1)),.05,Shape.SPARK,(k%2==0?white(al,1.5f):sky(al,1.4f)).seed(c.seed+k*3));
            }
        }
        // the hand that holds it
        if(holds&&c.hand!=null){
            float g=(1-StoneLasso.home(c,t))*(.3f+.5f*speed+.6f*flash);
            if(g>.01f){
                m.sprite(c.hand,.7+.4*speed,0,Shape.GLOW,sky(.45f*g,1.2f));
                m.sprite(c.hand,.4+.2*speed,t*4,Shape.FLARE_B,white(.6f*g,1.6f).seed(c.seed+77));
            }
        }
    }
    /**
     * The ground under the swing (2.210.0): a wake of wind on it behind them, the last of their way round (the further
     * the faster they go), brightest just behind them and wearing away toward its tail, its light running on after them;
     * gone as they are heaved up over its user's head. Only over ground close under the swing.
     */
    private static void ground(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,float t){
        if(!m.light())return;
        float speed=StoneLasso.speed(c,t);
        float on=swingOn(c,t)*Ease.smooth(speed,.25f,.6f)*(1-StoneLasso.heaving(c,t)),wear=swingWear(c,t);if(on<=.01f||wear>=1)return;
        Vec3d hub=StoneLasso.hub(c);
        double ground=FxSolids.groundY(mc.world,hub.add(0,.5,0));
        if(hub.y-ground>1.5)return;
        Vec3d at=new Vec3d(hub.x,ground+.07,hub.z),f=StoneLasso.forward(c.yaw),r=new Vec3d(-f.z,0,f.x);
        double R=StoneFreeRules.LASSO_RADIUS,head=StoneLasso.held(c,t),wake=WAKE*(.4+.6*speed);
        int n=WAKE_STEPS;
        Vec3d[][] pts=new Vec3d[n+1][2];float[] u=new float[n+1];float[][] al=new float[n+1][2];
        for(int i=0;i<=n;i++){
            double s=(double)i/n,ang=head-wake*s;
            Vec3d out=f.multiply(Math.cos(ang)).add(r.multiply(Math.sin(ang)));
            // narrowing toward its tail, a little more outside the way than in (they are thrown out)
            double w=.62*(1-.55*s);
            pts[i][0]=at.add(out.multiply(R-w*.8));pts[i][1]=at.add(out.multiply(R+w));
            u[i]=(float)(ang*R/1.6)-t*2.4f;
            float fade=Ease.smooth((float)s,0,.06f)*(float)Math.pow(1-s,1.6);
            al[i][0]=al[i][1]=fade;
        }
        m.grid(pts,u,new float[]{0,1},al,1,flow(1.05f).alpha(.5f*on).worn(wear,.2f).seed(c.seed+81));
    }
    /** Dust kicked up off the ground under them as they go round, thrown on round with them and out, rising and wearing away. */
    private static void kicked(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,float t){
        if(m.light()||c.from==null)return;
        float end=c.down()?c.impact():Float.isNaN(c.letGo())?c.impact():c.letGo();
        int tint=dust(mc);int seed=c.seed+91;
        Vec3d hub=StoneLasso.hub(c);
        for(int k=0;k<KICKED;k++){
            float born=c.caughtAt+StoneLasso.YANK+(StoneLasso.SWING-StoneLasso.YANK)*(float)Math.pow((k+.5f)/KICKED,.7);
            if(born>end||t<born)continue;
            float life=.85f+.3f*(float)Ease.hash(seed+k*3),age=t-born,u=age/life;if(u>=1)continue;
            float speed=StoneLasso.speed(c,born);if(speed<.3f)continue;
            Vec3d under=StoneLasso.swung(c,born);
            // (none out of the overhead part: the ground's look-up gives back where it looked from when it finds none below)
            double ground=FxSolids.groundY(mc.world,under.add(0,.5,0));
            if(ground>under.y+.25||under.y-ground>2.2)continue;
            Vec3d outward=under.subtract(hub).multiply(1,0,1);
            outward=outward.lengthSquared()<1e-6?Vec3d.ZERO:outward.normalize();
            Vec3d way=StoneLasso.swung(c,born+.02f).subtract(StoneLasso.swung(c,born-.02f)).multiply(1,0,1);
            way=way.lengthSquared()<1e-6?Vec3d.ZERO:way.normalize();
            double go=Ease.out(u,0,.8f);
            Vec3d p=new Vec3d(under.x,ground,under.z).add(way.multiply(1.8*speed*go)).add(outward.multiply(.3+.9*go)).add(0,.12+.3*u,0);
            double half=(.3+.45*Ease.out(u,0,.6f))*(.75+.4*Ease.hash(seed+k*5));
            float alpha=.42f*speed*Ease.smooth(u,0,.06f)*(1-Ease.smooth(u,.45f,1));
            puff(m,p.add(0,half*.3-.15,0),half,alpha,Math.min(1,u*1.15f),seed+k*7,tint,1.05f);
        }
    }

    // ───────────────────────────── whom the swung body strikes ─────────────────────────────

    /** One the swung body struck: a burst, a flash, lines of speed, a ring of shock and sparks thrown on along its way; a guard that took it, a hard flash. */
    private static void blow(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,StoneLasso.Hit h,float t){
        float since=t-h.at();
        if(since<0||since>=BLOW)return;
        if(!(mc.world.getEntityById(h.id()) instanceof LivingEntity e)||e.isRemoved()||h.did()==StoneFreeLasso.RESISTED)return;
        int seed=c.seed*31+h.id()*17;float height=e.getHeight();
        Vec3d go=StoneLasso.swung(c,h.at()+.02f).subtract(StoneLasso.swung(c,h.at()-.02f));
        go=go.lengthSquared()<1e-8?StoneLasso.forward(c.yaw):go.normalize();
        Vec3d[] e12=FxMeshes.across(go);
        Vec3d at=e.getLerpedPos(delta).add(0,height*.6,0).subtract(go.multiply(e.getWidth()*.5)),p=near(at,.35);
        float on=Ease.smooth(since,0,.012f);double turn=Ease.hash(seed)*Math.PI*2;
        if(h.did()!=StoneFreeLasso.STRUCK){
            float k=FxLib.kick(since,0,.07f);
            m.sprite(p,.8,turn,Shape.FLARE_B,StonePunchFx.guard(k,1.8f).seed(seed+1));
            m.sprite(p,1.4,turn*.7,Shape.RING_LINES,StonePunchFx.guard(.55f*FxLib.kick(since,0,.1f),1.25f).seed(seed+2));
            return;
        }
        float life=since/.4f;
        if(life<1){
            float gone=1-Ease.smooth(since,.34f,.4f);
            m.sprite(p,BLOW_BURST,turn,Book.BURST,life,pale(.85f*on*gone).seed(seed+3));
            m.sprite(p,BLOW_BURST,turn,Book.BURST,life,sky(.95f*on*gone,1.2f).seed(seed+3));
        }
        float inner=(since-.03f)/.28f;
        if(inner>=0&&inner<1)m.sprite(p.add(go.multiply(.2)),BLOW_BURST*.55,turn+1.3,Book.BURST,inner,white(.75f*on,1.25f).seed(seed+4));
        float k=FxLib.kick(since,0,.07f);
        m.sprite(p,1.3,0,Shape.GLOW,sky(.5f*k,1.3f));
        m.sprite(p,1.0,turn*.3,Shape.FLARE,white(k,1.8f).seed(seed+5));
        m.sprite(p,.7,turn*.3+.78,Shape.FLARE_B,white(k,1.9f).seed(seed+6));
        m.sprite(p,2.2,turn*.7,Shape.RING_LINES,sky(.7f*FxLib.kick(since,0,.1f),1.3f).worn(Ease.smooth(since,.03f,.17f),.2f).seed(seed+7));
        if(since<.24f){
            double r=(.2+1.7*Ease.out(since,0,.18f))/RING_FRONT;float w=Ease.smooth(since,.05f,.24f);
            m.plane(at,e12[0].multiply(r),e12[1].multiply(r),Shape.RING,ink(.42f*on).worn(w,.18f).seed(seed+8));
            m.plane(at,e12[0].multiply(r),e12[1].multiply(r),Shape.RING,sky(.9f*on,1.2f).worn(w,.18f).seed(seed+8));
        }
        // streaks of light sprayed on along its way
        float sp=on*(1-Ease.smooth(since,.06f,.3f));
        if(sp>0)for(int j=0;j<10;j++){
            double ang=Ease.hash(j*5+seed+3)*Math.PI*2,spread=.15+.45*Ease.hash(j*7+seed);
            Vec3d d=go.add(e12[0].multiply(Math.cos(ang)*spread)).add(e12[1].multiply(Math.sin(ang)*spread)).normalize();
            double len=(.6+1.2*Ease.hash(j*11+seed))*Ease.out(since,0,.16f)*1.6;
            Vec3d q=at.add(go.multiply(.3)).add(d.multiply(.2+len*.45));
            m.stretch(q,q.add(d.multiply(len*.55)),.06,Shape.STREAK,(j%3==0?white(sp,1.4f):sky(sp,1.3f)).worn(Ease.smooth(since,.1f,.3f),.2f).seed(seed+j*3));
        }
        double floor=FxSolids.groundY(mc.world,e.getPos().add(0,.3,0))+.03;
        for(int j=0;j<BLOW_SPARKS;j++){
            int sd=seed+j*13;float last=.4f+.35f*(float)Ease.hash(sd+1);
            double az=(Ease.hash(sd+3)-.5)*2.4,el=(Ease.hash(sd+5)-.3)*1.4;
            Vec3d d=go.multiply(Math.cos(el)*Math.cos(az)).add(e12[0].multiply(Math.cos(el)*Math.sin(az))).add(e12[1].multiply(Math.sin(el))).normalize();
            StonePunchFx.spark(m,FxToss.over(at,d.multiply(3.5+4*Ease.hash(sd+7)),3.0,GRAVITY,floor,.36,.6),since,last,j%3==0?WHITE:SKY,on,sd,.06);
        }
    }

    // ───────────────────────────── the slam ─────────────────────────────

    /** The slam: where whom it swung strike the ground, and everyone it struck round there. */
    private static void slam(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,float t){
        float since=t-c.impact();
        if(since<0||since>=SLAM)return;
        int seed=c.seed*7+3;
        Vec3d land=StoneLasso.landing(c);
        double ground=FxSolids.groundY(mc.world,land.add(0,1,0));
        Vec3d at=new Vec3d(land.x,ground+.05,land.z),up=new Vec3d(0,1,0);
        Vec3d f=StoneLasso.forward(c.yaw),r=new Vec3d(-f.z,0,f.x);
        float on=Ease.smooth(since,0,.01f);double turn=Ease.hash(seed)*Math.PI*2;
        Vec3d p=near(at.add(0,.9,0),.6);
        // the burst, as large as its R's (inked pale under it), and a white one in it
        float life=since/.5f;
        if(life<1){
            float gone=1-Ease.smooth(since,.44f,.5f);
            m.sprite(p,SLAM_BURST,turn,Book.BURST,life,pale(.9f*on*gone).seed(seed));
            m.sprite(p,SLAM_BURST,turn,Book.BURST,life,sky(.95f*on*gone,1.25f).seed(seed));
        }
        float inner=(since-.035f)/.36f;
        if(inner>=0&&inner<1)m.sprite(p,SLAM_BURST*.55,turn+1.3,Book.BURST,inner,white(.8f*on,1.3f).seed(seed+1));
        // the flash
        float k=FxLib.kick(since,0,.09f);
        if(k>.01f){
            m.sprite(p,3.4,0,Shape.GLOW,sky(.6f*k,1.35f));
            m.sprite(p,2.5,turn*.3,Shape.FLARE,white(k,1.9f).seed(seed+2));
            m.sprite(p,1.7,turn*.3+.78,Shape.FLARE_B,white(k,2f).seed(seed+3));
        }
        m.sprite(p,5.0,turn*.7,Shape.RING_LINES,sky(.75f*FxLib.kick(since,0,.12f),1.3f).worn(Ease.smooth(since,.04f,.22f),.2f).seed(seed+4));
        // rings of shock run out over the ground past all it reaches: one sharp (inked) breaking into arcs, a ring of
        // flowing light in it, a white one after them and a soft one far out
        if(since<.4f){
            double R=(.4+(StoneFreeRules.LASSO_AREA+1.8)*Ease.out(since,0,.32f))/RING_FRONT;float w=Ease.smooth(since,.08f,.4f);
            m.plane(at.add(0,.05,0),f.multiply(R),r.multiply(R),Shape.RING,ink(.5f*on).worn(w,.18f).seed(seed+5));
            m.plane(at.add(0,.05,0),f.multiply(R),r.multiply(R),Shape.RING,sky(.95f*on,1.25f).worn(w,.18f).seed(seed+5));
        }
        if(since<.45f){
            double r1=.5+(StoneFreeRules.LASSO_AREA+1.5)*Ease.out(since,0,.34f),r0=r1*.72;
            FxMeshes.ring(m,at.add(0,.08,0),f,r,r0,r1,since*7f,4,.6f*on*(1-Ease.smooth(since,.2f,.45f)),flow(1f).worn(Ease.smooth(since,.1f,.42f),.2f).seed(seed+6),80);
        }
        float u2=(since-.07f)/.35f;
        if(u2>=0&&u2<1){
            double R=(.4+4.2*Ease.out(u2,0,.8f))/RING_B_FRONT;
            m.plane(at.add(0,.1,0),f.multiply(R),r.multiply(R),Shape.RING_B,white(.65f*(1-u2),1.15f).worn(Ease.smooth(u2,.35f,1),.2f).seed(seed+7));
        }
        float u3=since/.7f;
        if(u3<1){
            double S=(.8+(StoneFreeRules.LASSO_AREA+3)*Ease.out(u3,0,.6f))/RING_SOFT_FRONT;
            m.plane(at.add(0,.04,0),f.multiply(S),r.multiply(S),Shape.RING_SOFT,sky(.55f*on*(1-u3)*(1-u3),1.15f).seed(seed+8));
        }
        // a dome of pressure, and a pillar of light with streaks shot up out of it
        if(since<.4f){
            float a=on*(1-Ease.smooth(since,.12f,.4f));
            FxMeshes.cap(m,at,up,.6+3.4*Ease.out(since,0,.28f),1.35,since*6f,.6f*a,flow(1.1f).worn(Ease.smooth(since,.15f,.4f),.2f).seed(seed+9),10,44);
            double length=1+6*Ease.out(since,0,.2f);
            FxMeshes.cone(m,at.add(0,.2,0),up,length,.45,.45+length*.28,since*10f,.6f*a,flow(1.2f).worn(Ease.smooth(since,.1f,.38f),.2f).seed(seed+10),18,32);
            for(int j=0;j<12;j++){
                double ang=Ease.hash(j*5+seed+31)*Math.PI*2,spread=.1+.4*Ease.hash(j*7+seed+37);
                Vec3d d=up.add(f.multiply(Math.cos(ang)*spread)).add(r.multiply(Math.sin(ang)*spread)).normalize();
                double reach=length*(.5+.6*Ease.hash(j*11+seed+41));
                m.stretch(at.add(d.multiply(.2+reach*.35)),at.add(d.multiply(.2+reach)),.08,j%4==0?Shape.STREAK_B:Shape.STREAK,(j%3==0?white(.75f*a,1.4f):sky(.75f*a,1.3f)).worn(Ease.smooth(since,.12f,.38f),.2f).seed(seed+j*3+11));
            }
        }
        // the coils springing off them: loose ends of light thrown out round where they lie
        if(since<.6f){
            float a=on*(1-Ease.smooth(since,.25f,.6f)),wear=Ease.smooth(since,.28f,.6f);
            Vec3d body=at.add(0,.35,0);
            for(int j=0;j<ENDS;j++){
                double ang=(j+Ease.hash(seed+j*5)*.7)*Math.PI*2/ENDS;
                Vec3d d=f.multiply(Math.cos(ang)).add(r.multiply(Math.sin(ang))).add(0,.35+.6*Ease.hash(seed+j*7),0).normalize();
                double len=(1.4+1.8*Ease.hash(seed+j*11))*Ease.out(since,0,.3f);
                Vec3d a0=body.add(d.multiply(.4)),b0=a0.add(d.multiply(len+.05));
                FxMeshes.helix(m,a0,b0,.04,.18+.14*Ease.hash(seed+j*13),1.3+1.2*Ease.hash(seed+j*17),Ease.hash(seed+j*19)*6.28+since*5,.07,since*6f+j*.3f,a,flow(1.45f).worn(wear,.2f).seed(seed+j*23),20);
            }
        }
        double floor=ground+.03;
        // dust thrown up all round and blown out past where it reaches, and a column of it thrown up in the middle
        if(!m.light()){
            int tint=dust(mc);float flash=FxLib.kick(since,0,.16f);
            List<Vec3d> where=new ArrayList<>();List<float[]> cells=new ArrayList<>();
            FxLib.dustRing(at,since,0,.6,StoneFreeRules.LASSO_AREA+1.2,11,1.05,where,cells,seed+12);
            for(int i=0;i<where.size();i++){
                float[] q=cells.get(i);float u=q[3];
                double half=q[0]/(.3+.35*Ease.out(u,0,.5f))*.8;
                puff(m,where.get(i).add(0,half*.3-.15,0),half,.5f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.6f,1)),Math.min(1,u*1.2f),(int)q[4],tint,1+.5f*flash);
            }
            for(int j=0;j<4;j++){
                float life2=.9f+.3f*(float)Ease.hash(seed+j*3+60),u=since/life2;if(u>=1)continue;
                double az=(j+Ease.hash(seed+j*3+61)*.6)*Math.PI*2/4,rr=.3+1.1*Ease.out(since,0,life2*.6f);
                Vec3d c0=at.add(Math.cos(az)*rr,.3+1.3*Ease.out(u,0,.7f)*(.6+.4*Ease.hash(seed+j*5)),Math.sin(az)*rr);
                double half=.45+.6*Ease.out(u,0,.6f);
                puff(m,c0,half,.45f*Ease.smooth(u,0,.05f)*(1-Ease.smooth(u,.45f,1)),Math.min(1,u*1.1f),seed+j*7+3,tint,1+.4f*flash);
            }
            // bits of the ground flung up and out
            for(int j=0;j<BITS;j++){
                float last=.7f+.45f*(float)Ease.hash(seed+j*3+101);if(since>=last)continue;
                Vec3d d=out(seed+j*7+103,.9,.75);
                var toss=FxToss.over(at.add(0,.1,0),d.multiply(3+4.5*Ease.hash(seed+j*5+107)),1.6,GRAVITY,floor,.3,.5);
                double[] q=toss.at(since);
                float a=1-Ease.smooth(since/last,.7f,1);
                m.sprite(new Vec3d(q[0],q[1],q[2]),.08+.08*Ease.hash(seed+j+109),since*9+j,Shape.SHARD,Paint.matte(FxTex.Palette.DUST,.95f*a).seed(seed+j));
            }
        }
        // sparks of the thread's light flung out
        for(int j=0;j<SLAM_SPARKS;j++){
            int sd=seed+j*13+81;float last=.45f+.4f*(float)Ease.hash(sd);if(since>=last)continue;
            Vec3d d=out(sd+2,1.1,.5);
            StonePunchFx.spark(m,FxToss.over(at.add(0,.3,0),d.multiply(4+5*Ease.hash(sd+4)),3.0,GRAVITY,floor,.36,.6),since,last,j%3==0?WHITE:SKY,on,sd,.07);
        }
        // everyone it struck round there
        for(var h:c.slam){
            if(!(mc.world.getEntityById(h.id()) instanceof LivingEntity e)||e.isRemoved()||h.did()==StoneFreeLasso.RESISTED)continue;
            float fk=FxLib.kick(since,0,.08f);if(fk<=.01f)continue;
            Vec3d q=near(e.getLerpedPos(delta).add(0,e.getHeight()*.55,0),.35);
            boolean struck=h.did()==StoneFreeLasso.STRUCK;
            m.sprite(q,struck?.9:.7,Ease.hash(seed+h.id())*6.3,struck?Shape.FLARE:Shape.FLARE_B,(struck?white(fk,1.8f):StonePunchFx.guard(fk,1.8f)).seed(seed+h.id()));
            float bl=since/.35f;
            if(struck&&bl<1)m.sprite(q,1.0,Ease.hash(seed+h.id()+1)*6.3,Book.BURST,bl,sky(.85f*(1-Ease.smooth(bl,.8f,1)),1.2f).seed(seed+h.id()+1));
        }
    }

    /** The light the flashes throw on the world round them, the slam's mark on the ground, its impact frame, and short afterglow through the fast swing. */
    static void frame(FxFrame f,Vec3d camera){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        for(var s:SHOWN){
            var c=s.c;float t=s.t;
            if(s.hand){
                float g=Ease.window(t,StoneLasso.THROW-.06f,StoneLasso.THROW+.2f,.05f,.15f);
                if(g>.01f)f.light(c.hand,0x8fd8ff,4.5,1f*g);
            }
            if(!c.caught())continue;
            if(StoneLasso.swinging(c,t)){
                float speed=StoneLasso.speed(c,t);
                if(speed>.3f)f.afterglow(.12f-.08f*speed);
                if(s.hand)f.light(c.hand,0x9fdcff,4,.6f*speed);
                f.light(StoneLasso.swung(c,t).add(0,1,0),0xb4e6ff,4.5,.9f*speed);
            }
            if(!c.down())continue;
            float since=t-c.impact();if(since<-.05f)continue;
            Vec3d land=StoneLasso.landing(c);
            double ground=FxSolids.groundY(mc.world,land.add(0,1,0));
            Vec3d at=new Vec3d(land.x,ground,land.z);
            if(since<.6f){float k=Ease.smooth(since,0,.02f)*(float)Math.pow(1-since/.6f,.8);f.light(at.add(0,1,0),0xc8ecff,12,3.2f*k);}
            if(since>=0&&since<MARK){
                // (cracks run out from it, along its user's way and across it, as other heavy blows leave them: not a blot)
                float a=.75f*(1-Ease.smooth(since,MARK*.55f,MARK))*Ease.smooth(since,0,.04f);
                Vec3d fw=StoneLasso.forward(c.yaw),rt=new Vec3d(-fw.z,0,fw.x);
                f.decal(at.add(0,.02,0),fw,2.6,.75,0,a,(c.seed&255)*.37f);
                f.decal(at.add(0,.021,0),fw.multiply(.5).add(rt.multiply(.87)),2.1,.55,0,.85f*a,(c.seed&255)*.53f+7);
                f.decal(at.add(0,.022,0),fw.multiply(.5).subtract(rt.multiply(.87)),1.9,.5,0,.8f*a,(c.seed&255)*.71f+13);
            }
            // a short impact frame for whoever is near: in over a frame or two, out over a few
            double far=camera.distanceTo(at);
            float near=(float)Math.max(0,Math.min(1,1-(far-8)/20));
            if(near>0&&since>=0&&since<.14f){
                float imp=Ease.smooth(since,0,.025f)*(1-Ease.smooth(since,.06f,.14f));
                if(imp>0)f.impact(.7f*near*imp,0,LOOK);
            }
        }
    }
}
