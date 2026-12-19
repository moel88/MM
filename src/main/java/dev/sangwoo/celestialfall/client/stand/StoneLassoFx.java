package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.StoneFreeLasso;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.DiamondRushFx.RING_SOFT_FRONT;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.BLUE;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.ink;
import static dev.sangwoo.celestialfall.client.stand.StoneRushFx.light;

/**
 * The light of Stone Free's H (2.209.0; StoneLasso has what it is). The thread and its loop are StoneLassoRender's; this
 * is the light round them, drawn as its T's is (the textured effects, the thread's pale blue and white):
 * <ul>
 * <li>as the loop leaves the stand's hand: a glint on it;</li>
 * <li>as it catches: a flash and a ring of air round whom it caught; bounced off a guard: a small hard flash there;</li>
 * <li>through the swing: streaks of light trailing behind whom it swings, longer and brighter the faster they go;</li>
 * <li>whom the swung body strikes: a flash where it strikes them, a ring of speed lines and sparks of the thread's light
 * (a guard that takes it: a small hard flash);</li>
 * <li>the slam: a burst where they strike the ground, a shock ring running out over it as far as the slam reaches, its
 * speed lines, dust thrown up all round and blown out, sparks and bits of the ground flung out, a dark mark left on it;
 * everyone it strikes round there a flash. The world round it lit, and a short impact frame in the thread's blue for
 * whoever is near.</li>
 * </ul>
 * Everything is a function of the cast's own clock (the sparks and the dust are thrown once each, from where they were,
 * and are where their throw has them at this frame: {@link FxToss}).
 */
final class StoneLassoFx {
    private StoneLassoFx(){}
    static final double GRAVITY=StoneSeverFx.GRAVITY;
    /** How far all of it is seen from (blocks). */
    static final double FAR=96;
    /** Seconds: how long the light of a catch plays, of a blow of the swung body, of the slam, and its mark on the ground. */
    static final float CATCH=.4f,BLOW=.45f,SLAM=1.1f,MARK=3.5f;
    /** Sparks of each blow of the swung body; sparks, bits and puffs of dust of the slam. */
    static final int SPARKS=8,SLAM_SPARKS=18,BITS=14,PUFFS=10;
    /** The slam's impact frame, in the thread's blue. */
    static final FxFrame.ImpactLook LOOK=new FxFrame.ImpactLook(0x021626,0xeaf8ff,0xf2fbff,0x010b14,0x2a86c0);

    record Shown(StoneLasso.Cast c,float t,boolean hand){}
    private static final List<Shown> SHOWN=new ArrayList<>();
    private static Vec3d eye=Vec3d.ZERO;

    static void clear(){SHOWN.clear();}

    /** A flash on a body is drawn a little toward the eye from there: at the place itself the body would hide half of it. */
    private static Vec3d near(Vec3d p,double by){
        Vec3d v=eye.subtract(p);double far=v.length();
        return far<by+.4?p:p.add(v.multiply(by/far));
    }
    private static Vec3d out(int seed,double level,double lift){
        double az=Ease.hash(seed)*Math.PI*2,el=(Ease.hash(seed+2)-.5+lift)*level;
        return new Vec3d(Math.cos(el)*Math.cos(az),Math.sin(el),Math.cos(el)*Math.sin(az));
    }

    /** Gathers this frame's lassos (within 96 blocks of the camera); returns whether anything of them shows. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        SHOWN.clear();eye=camera;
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
        var c=s.c;float t=s.t;int seed=c.seed;
        // the loop leaves its hand
        if(s.hand){
            float g=Ease.window(t,StoneLasso.THROW-.04f,StoneLasso.THROW+.24f,.04f,.18f);
            if(g>.01f){
                Vec3d p=near(c.hand,.1);
                m.sprite(p,.22,Ease.hash(seed)*6.3,Shape.FLARE,light(.8f*g,1.5f).seed(seed+1));
                m.sprite(p,.36,0,Shape.GLOW,light(.28f*g,1.1f));
            }
        }
        // bounced off a guard: a small hard flash where it is
        if(c.bounced()&&mc.world.getEntityById(c.target) instanceof LivingEntity g){
            float since=t-c.bouncedAt;
            if(since>=0&&since<.3f){
                float flash=(float)Math.pow(1-Math.min(1,since/.14f),1.3);
                Vec3d p=near(g.getPos().add(0,g.getHeight()*.62,0),.45);
                if(flash>.01f){m.sprite(p,.26,Ease.hash(seed+21)*6.3,Shape.FLARE_B,light(.85f*flash,1.6f).seed(seed+21));m.sprite(p,.4,0,Shape.GLOW,light(.3f*flash,1.1f));}
            }
        }
        if(c.caught()&&mc.world.getEntityById(c.target) instanceof LivingEntity v){
            caught(m,c,v,t);
            if(StoneLasso.swinging(c,t))trail(m,c,v,t);
        }
        for(var h:c.swept)blow(mc,m,c,h,t);
        if(c.down())slam(mc,m,c,t);
    }

    /** Whom it caught: a flash and a ring of air round them as the loop closes. */
    private static void caught(FxTex.Mesh m,StoneLasso.Cast c,LivingEntity e,float t){
        float since=t-c.caughtAt;
        if(since<0||since>=CATCH)return;
        int seed=c.seed+7;float h=e.getHeight();
        Vec3d middle=e.getPos().add(0,h*.52,0);
        float on=1-since/CATCH,flash=(float)Math.pow(1-Math.min(1,since/.14f),1.4);
        Vec3d p=near(middle,.35);
        if(flash>.01f){m.sprite(p,.28,Ease.hash(seed+5)*6.3,Shape.FLARE,light(.8f*flash,1.55f).seed(seed+5));m.sprite(p,.48,0,Shape.GLOW,light(.3f*flash,1.1f));}
        double R=(.35+.5*Ease.out(since,0,CATCH))/RING_SOFT_FRONT;
        m.plane(middle,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(.55f*on*on,1.2f).seed(seed+6));
    }

    /**
     * Streaks of light trailing behind whom it swings along the way they came (each from where they were a moment ago to
     * where they are, never past it): longer and brighter the faster they go, gone as they strike the ground.
     */
    private static void trail(FxTex.Mesh m,StoneLasso.Cast c,LivingEntity e,float t){
        float speed=StoneLasso.speed(c,t),on=Ease.smooth(t,c.caughtAt+.08f,c.caughtAt+.25f)*(.35f+.65f*speed)*(1-Ease.smooth(t,c.impact()-.06f,c.impact()));
        if(on<=.02f)return;
        float h=e.getHeight(),w=e.getWidth();
        for(int k=0;k<4;k++){
            float lag=.008f+.012f*(float)Ease.hash(c.seed+k*5),span=(.025f+.035f*speed)*(.65f+.35f*(float)Ease.hash(c.seed+k*7));
            Vec3d head=StoneLasso.swung(c,t-lag),tail=StoneLasso.swung(c,t-lag-span);
            Vec3d way=head.subtract(tail);double len=way.length();if(len<.05)continue;
            // across the way they go, at their middle: each streak at its own height and side on them
            Vec3d across=way.crossProduct(new Vec3d(0,1,0));
            across=across.lengthSquared()<1e-6?Vec3d.ZERO:across.normalize().multiply((Ease.hash(c.seed+k*11)-.5)*w*.8);
            Vec3d lift=new Vec3d(0,h*(.25+.17*k)+(Ease.hash(c.seed+k*13)-.5)*.1,0).add(across);
            streak(m,tail.add(lift),head.add(lift),.04+.03*speed,light(.5f*on*(1-.15f*k),1.25f).seed(c.seed+k*3));
        }
    }
    /** A streak of light from {@code tail} to {@code head}, {@code half} wide each way, turned to face the eye. */
    private static void streak(FxTex.Mesh m,Vec3d tail,Vec3d head,double half,FxTex.Paint paint){
        Vec3d along=head.subtract(tail),mid=tail.add(head).multiply(.5),look=eye.subtract(mid);
        Vec3d side=along.crossProduct(look);double l=side.length();if(l<1e-6)return;
        side=side.multiply(half/l);
        m.quad(tail.subtract(side),head.subtract(side),head.add(side),tail.add(side),Shape.STREAK,paint);
    }

    /** One the swung body struck: a flash where it struck them, a ring of speed lines, sparks; a guard that took it, a small hard flash. */
    private static void blow(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,StoneLasso.Hit h,float t){
        float since=t-h.at();
        if(since<0||since>=BLOW)return;
        if(!(mc.world.getEntityById(h.id()) instanceof LivingEntity e)||e.isRemoved())return;
        int seed=c.seed*31+h.id()*17;float height=e.getHeight();
        Vec3d hub=StoneLasso.hub(c);
        Vec3d toward=hub.subtract(e.getPos()).multiply(1,0,1);
        toward=toward.lengthSquared()<1e-6?Vec3d.ZERO:toward.normalize().multiply(e.getWidth()*.5);
        Vec3d at=e.getPos().add(0,height*.6,0).add(toward);
        if(h.did()!=StoneFreeLasso.STRUCK){
            if(h.did()==StoneFreeLasso.RESISTED)return;
            float flash=(float)Math.pow(1-Math.min(1,since/.14f),1.3);
            if(flash>.01f)m.sprite(near(at,.3),.26,Ease.hash(seed+1)*6.3,Shape.FLARE_B,light(.85f*flash,1.6f).seed(seed+1));
            return;
        }
        float on=1-since/BLOW,flash=(float)Math.pow(1-Math.min(1,since/.14f),1.3);
        Vec3d p=near(at,.3);
        if(flash>.01f){m.sprite(p,.36,Ease.hash(seed+2)*6.3,Shape.FLARE,light(.9f*flash,1.6f).seed(seed+2));m.sprite(p,.6,0,Shape.GLOW,light(.35f*flash,1.15f));}
        if(since<.25f)m.sprite(p,.55+.5*since,Ease.hash(seed+3)*6.3,Shape.RING_LINES,light(.6f*(1-since/.25f),1.3f).seed(seed+3));
        if(since<.28f)m.sprite(p,.36,Ease.hash(seed+4)*6.3,Book.BURST,since/.28f,ink(.35f*(1-since/.28f)).seed(seed+4));
        double floor=FxSolids.groundY(mc.world,e.getPos())+.03;
        for(int k=0;k<SPARKS;k++){
            float life=.25f+.25f*(float)Ease.hash(seed+k*3+41);if(since>=life)continue;
            Vec3d d=out(seed+k*7+43,1.5,.2);
            HeavyPunchFx.spark(m,FxToss.over(at,d.multiply(2+2.4*Ease.hash(seed+k*5+47)),3.0,GRAVITY,floor,.36,.6),since,life,BLUE,on,seed+k,.033);
        }
    }

    /** The slam: where whom it swung strike the ground, and everyone it struck round there. */
    private static void slam(MinecraftClient mc,FxTex.Mesh m,StoneLasso.Cast c,float t){
        float since=t-c.impact();
        if(since<0||since>=SLAM)return;
        int seed=c.seed*7+3;
        Vec3d land=StoneLasso.landing(c);
        double ground=FxSolids.groundY(mc.world,land.add(0,1,0));
        Vec3d at=new Vec3d(land.x,ground+.05,land.z);
        float flash=(float)Math.pow(1-Math.min(1,since/.18f),1.3);
        Vec3d p=near(at.add(0,.45,0),.4);
        if(flash>.01f){
            m.sprite(p,.8,Ease.hash(seed+1)*6.3,Shape.FLARE,light(1f*flash,1.75f).seed(seed+1));
            m.sprite(p,1.4,0,Shape.GLOW,light(.45f*flash,1.2f));
        }
        if(since<.32f)m.sprite(p,.95,Ease.hash(seed+2)*6.3,Book.BURST,since/.32f,ink(.45f*(1-since/.32f)).seed(seed+2));
        // the shock ring over the ground, as far as the slam reaches, and its speed lines
        float ring=Ease.out(since,0,.42f);
        if(since<.5f){
            double R=(.4+StoneFreeRules.LASSO_AREA*ring)/.8;
            float a=(1-since/.5f);
            m.plane(at.add(0,.04,0),new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING,light(.75f*a*a,1.35f).seed(seed+3));
            double S=(.6+StoneFreeRules.LASSO_AREA*.8*ring)/RING_SOFT_FRONT;
            m.plane(at.add(0,.08,0),new Vec3d(S,0,0),new Vec3d(0,0,S),Shape.RING_SOFT,light(.55f*a,1.2f).seed(seed+4));
        }
        if(since<.3f){double L=1.2+2.4*Ease.out(since,0,.3f);m.plane(at.add(0,.06,0),new Vec3d(L,0,0),new Vec3d(0,0,L),Shape.RING_LINES,light(.6f*(1-since/.3f),1.3f).seed(seed+5));}
        // dust thrown up round it and blown out
        for(int k=0;k<PUFFS;k++){
            float life=.75f+.35f*(float)Ease.hash(seed+k*11+60),u=since/life;if(u>=1)continue;
            double az=(k+Ease.hash(seed+k*3+61)*.6)*Math.PI*2/PUFFS,r=.6+StoneFreeRules.LASSO_AREA*.55*Ease.out(since,0,life*.7f);
            Vec3d c0=at.add(Math.cos(az)*r,.25+.35*u,Math.sin(az)*r);
            double half=.35+.45*u;
            float alpha=.8f*Ease.smooth(u,0,.06f)*(1-Ease.smooth(u,.55f,1));
            HeavyPunchFx.puff(m,c0,half,alpha,Math.min(1,u*1.2f),seed+k*7,HeavyPunchFx.grey(.86f),1.1f);
        }
        double floor=ground+.03;
        // sparks of the thread's light and bits of the ground flung out
        for(int k=0;k<SLAM_SPARKS;k++){
            float life=.35f+.3f*(float)Ease.hash(seed+k*3+81);if(since>=life)continue;
            Vec3d d=out(seed+k*7+83,1.1,.45);
            HeavyPunchFx.spark(m,FxToss.over(at.add(0,.2,0),d.multiply(3+3.5*Ease.hash(seed+k*5+87)),3.0,GRAVITY,floor,.36,.6),since,life,BLUE,1,seed+k,.04);
        }
        for(int k=0;k<BITS;k++){
            float life=.6f+.35f*(float)Ease.hash(seed+k*3+101);if(since>=life)continue;
            Vec3d d=out(seed+k*7+103,.9,.6);
            var toss=FxToss.over(at.add(0,.1,0),d.multiply(2.2+2.6*Ease.hash(seed+k*5+107)),2.0,GRAVITY,floor,.3,.5);
            double[] q=toss.at(since);
            float a=1-Ease.smooth(since/life,.7f,1);
            m.sprite(new Vec3d(q[0],q[1],q[2]),.06+.05*Ease.hash(seed+k+109),since*9+k,Shape.SHARD,FxTex.Paint.matte(FxTex.Palette.DUST,.95f*a).seed(seed+k));
        }
        // everyone it struck round there
        for(var h:c.slam){
            if(!(mc.world.getEntityById(h.id()) instanceof LivingEntity e)||e.isRemoved()||h.did()==StoneFreeLasso.RESISTED)continue;
            float f=(float)Math.pow(1-Math.min(1,since/.14f),1.3);if(f<=.01f)continue;
            Vec3d q=near(e.getPos().add(0,e.getHeight()*.55,0),.35);
            m.sprite(q,h.did()==StoneFreeLasso.STRUCK?.3:.24,Ease.hash(seed+h.id())*6.3,h.did()==StoneFreeLasso.STRUCK?Shape.FLARE:Shape.FLARE_B,light(.85f*f,1.6f).seed(seed+h.id()));
        }
    }

    /** The light the flashes throw on the world round them, the slam's mark on the ground, its impact frame, and short afterglow through the fast swing. */
    static void frame(FxFrame f,Vec3d camera){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        for(var s:SHOWN){
            var c=s.c;float t=s.t;
            if(s.hand){
                float g=Ease.window(t,StoneLasso.THROW-.04f,StoneLasso.THROW+.2f,.04f,.15f);
                if(g>.01f)f.light(c.hand,0x8fd8ff,3.5,.7f*g);
            }
            if(!c.caught())continue;
            if(StoneLasso.swinging(c,t)&&StoneLasso.speed(c,t)>.4f)f.afterglow(.2f);
            boolean slammed=c.down();
            if(!slammed)continue;
            float since=t-c.impact();if(since<-.05f)continue;
            Vec3d land=StoneLasso.landing(c);
            double ground=FxSolids.groundY(mc.world,land.add(0,1,0));
            Vec3d at=new Vec3d(land.x,ground,land.z);
            if(since<.5f){float k=Ease.smooth(since,0,.02f)*(float)Math.pow(1-since/.5f,.8);f.light(at.add(0,.8,0),0xb4e6ff,7,2f*k);}
            if(since>=0&&since<MARK){
                float a=.75f*(1-Ease.smooth(since,MARK*.55f,MARK));
                f.decal(at.add(0,.02,0),StoneLasso.forward(c.yaw),1.5,1.25,0,a,(c.seed&255)*.37f);
            }
            // a short impact frame for whoever is near: in over a frame or two, out over a few
            double far=camera.distanceTo(at);
            float near=(float)Math.max(0,Math.min(1,1-(far-6)/18));
            if(near>0&&since>=0&&since<.12f){
                float imp=Ease.smooth(since,0,.025f)*(1-Ease.smooth(since,.05f,.12f));
                if(imp>0)f.impact(.6f*near*imp,0,LOOK);
            }
        }
    }
}
