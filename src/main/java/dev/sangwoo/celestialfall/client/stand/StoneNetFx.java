package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.StoneFreeNet;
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
 * The light of Stone Free's H (2.208.0; StoneNet has what it is). The web and its threads are StoneNetRender's; this is
 * the light round them, drawn as its T's is (the textured effects, the thread's pale blue and white):
 * <ul>
 * <li>as the threads leave the stand's hands: a glint on each hand;</li>
 * <li>as each spoke lands on the rim: a small glint where it is pegged and a ring of air on the ground there;</li>
 * <li>as the net is drawn tight: a glint on each hand as it hauls, and a ring of light on the ground closing in from the
 * rim to the bundle's middle as the web is drawn in;</li>
 * <li>on each one it catches: a flash and a ring of air as the coils go round them;</li>
 * <li>the squeeze: on each it struck, a flash at their middle, a ring of air round them as the coils bite in, a small
 * burst and sparks of the thread's light; on each whose guard took it, a small hard flash where the guard is.</li>
 * </ul>
 * Everything is a function of the cast's own clock (the sparks are thrown once each, from where they were, and are where
 * their throw has them at this frame: {@link FxToss}). The flashes light the world round them a little.
 */
final class StoneNetFx {
    private StoneNetFx(){}
    static final double GRAVITY=StoneSeverFx.GRAVITY;
    /** How far all of it is seen from (blocks). */
    static final double FAR=96;
    /** Seconds: how long a spoke's landing plays, the light of a catch, of the squeeze, of the ring closing in. */
    static final float PEG=.3f,CATCH=.4f,SQUEEZE=.6f;
    /** Sparks of the squeeze on each it struck. */
    static final int SPARKS=10;

    record Shown(StoneNet.Cast c,float t,boolean hands){}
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

    /** Gathers this frame's nets (within 96 blocks of the camera); returns whether anything of them shows. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        SHOWN.clear();eye=camera;
        if(mc.world==null)return false;
        long frames=StoneNet.frames();
        for(var c:StoneNet.all()){
            float t=c.age(tickDelta);if(t<0||t>c.end()+1)continue;
            if(c.center.squaredDistanceTo(camera)>FAR*FAR)continue;
            SHOWN.add(new Shown(c,t,c.handL!=null&&c.handR!=null&&frames-c.frame<=2));
        }
        return !SHOWN.isEmpty();
    }

    /** Everything of this frame, in either pass (the mesh draws only what is its own). */
    static void tex(FxTex.Mesh m){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        for(var s:SHOWN)net(mc,m,s);
    }

    private static void net(MinecraftClient mc,FxTex.Mesh m,Shown s){
        var c=s.c;float t=s.t;int seed=c.seed;
        // the threads leave its hands
        if(s.hands){
            float g=Ease.window(t,StoneNet.THROW-.05f,StoneNet.THROW+.26f,.04f,.2f);
            if(g>.01f)for(int side=0;side<2;side++){
                Vec3d p=near(side==0?c.handL:c.handR,.1);
                m.sprite(p,.2,Ease.hash(seed+side)*6.3,Shape.FLARE,light(.8f*g,1.5f).seed(seed+1+side));
                m.sprite(p,.34,0,Shape.GLOW,light(.28f*g,1.1f));
            }
        }
        // each spoke pegged on the rim
        if(c.spokeGround!=null&&!c.early()){
            for(int i=0;i<StoneNet.SPOKES;i++){
                float since=t-StoneNet.landed(c,i);
                if(since<0||since>=PEG||c.stopped()&&t>c.stoppedAt)continue;
                double a=StoneNet.spoke(c,i);float r=(float)StoneFreeRules.NET_RADIUS;
                Vec3d at=new Vec3d(c.center.x-Math.sin(a)*r,c.spokeGround[i][StoneNet.STEPS]+.06,c.center.z+Math.cos(a)*r);
                float on=1-since/PEG,flash=(float)Math.pow(1-Math.min(1,since/.12f),1.4);
                if(flash>.01f)m.sprite(at.add(0,.08,0),.14,Ease.hash(seed+i*7)*6.3,Shape.FLARE_B,light(.75f*flash,1.45f).seed(seed+i*7+1));
                double R=(.12+.4*Ease.out(since,0,PEG))/RING_SOFT_FRONT;
                m.plane(at,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(.5f*on*on,1.2f).seed(seed+i*7+2));
            }
        }
        if(!c.early()&&t>=StoneNet.TIGHT-.05f){
            // it hauls: a glint on each hand
            if(s.hands){
                float g=Ease.window(t,StoneNet.TIGHT-.04f,StoneNet.TIGHT+.3f,.04f,.22f);
                if(g>.01f)for(int side=0;side<2;side++){
                    Vec3d p=near(side==0?c.handL:c.handR,.1);
                    m.sprite(p,.18,Ease.hash(seed+side+9)*6.3,Shape.FLARE_B,light(.75f*g,1.5f).seed(seed+11+side));
                    m.sprite(p,.3,0,Shape.GLOW,light(.25f*g,1.1f));
                }
            }
            // a ring of light on the ground closing in with the web
            float drawn=StoneNet.drawn(c,t),ring=Ease.window(t,StoneNet.TIGHT,StoneNet.TIGHT+StoneNet.PULL+.1f,.05f,.16f);
            if(ring>.01f&&!Float.isNaN(c.bundleGround)){
                Vec3d mid=StoneNet.bundle(c),from=c.center;
                Vec3d at=new Vec3d(from.x+(mid.x-from.x)*drawn,c.bundleGround+.08+.25*Math.sin(Math.PI*drawn),from.z+(mid.z-from.z)*drawn);
                double R=(StoneFreeRules.NET_RADIUS*(1-drawn)+.5*drawn)/RING_SOFT_FRONT;
                m.plane(at,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(.55f*ring,1.25f).seed(seed+13));
            }
        }
        for(var v:c.caught)victim(mc,m,c,v,t);
    }

    /** One it caught: their catch, and the squeeze on them. */
    private static void victim(MinecraftClient mc,FxTex.Mesh m,StoneNet.Cast c,StoneNet.Victim v,float t){
        if(!(mc.world.getEntityById(v.id) instanceof LivingEntity e)||e.isRemoved())return;
        int seed=v.seed;float h=e.getHeight();
        Vec3d middle=e.getPos().add(0,h*.5,0);
        float since=t-v.caughtAt;
        if(since>=0&&since<CATCH){
            float on=1-since/CATCH,flash=(float)Math.pow(1-Math.min(1,since/.14f),1.4);
            Vec3d p=near(middle,.35);
            if(flash>.01f){m.sprite(p,.26,Ease.hash(seed+5)*6.3,Shape.FLARE,light(.8f*flash,1.55f).seed(seed+5));m.sprite(p,.46,0,Shape.GLOW,light(.3f*flash,1.1f));}
            double R=(.35+.5*Ease.out(since,0,CATCH))/RING_SOFT_FRONT;
            m.plane(middle,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(.55f*on*on,1.2f).seed(seed+6));
        }
        if(!c.squeezed()||v.freed()&&v.freedAt<c.squeezedAt)return;
        float sq=t-c.squeezedAt;
        if(sq<0||sq>=SQUEEZE)return;
        if(v.guarded||v.did==StoneFreeNet.GUARDED){
            // their guard takes it whole: a small hard flash where it is
            float flash=(float)Math.pow(1-Math.min(1,sq/.14f),1.3);
            if(flash>.01f){Vec3d p=near(e.getPos().add(0,h*.62,0),.45);m.sprite(p,.24,Ease.hash(seed+21)*6.3,Shape.FLARE_B,light(.85f*flash,1.6f).seed(seed+21));}
            return;
        }
        float on=1-sq/SQUEEZE,flash=(float)Math.pow(1-Math.min(1,sq/.16f),1.3);
        Vec3d p=near(middle,.4);
        if(flash>.01f){
            m.sprite(p,.42,Ease.hash(seed+31)*6.3,Shape.FLARE,light(.95f*flash,1.65f).seed(seed+31));
            m.sprite(p,.75,0,Shape.GLOW,light(.4f*flash,1.15f));
        }
        // the coils bite in: a ring of air round them, tightening, then flung out as they spring off
        double R=(.62-.22*Ease.out(sq,0,.12f)+.7*Ease.smooth(sq,.1f,SQUEEZE))/RING_SOFT_FRONT;
        m.plane(middle,new Vec3d(R,0,0),new Vec3d(0,0,R),Shape.RING_SOFT,light(.7f*on*on,1.3f).seed(seed+32));
        if(sq<.3f)m.sprite(p,.4,Ease.hash(seed+33)*6.3,Book.BURST,sq/.3f,ink(.4f*(1-sq/.3f)).seed(seed+33));
        double floor=FxSolids.groundY(mc.world,e.getPos())+.03;
        for(int k=0;k<SPARKS;k++){
            float life=.3f+.3f*(float)Ease.hash(seed+k*3+41);if(sq>=life)continue;
            Vec3d d=out(seed+k*7+43,1.6,.15);
            Vec3d from=middle.add(d.x*.3,(Ease.hash(seed+k*11+45)-.5)*h*.5,d.z*.3);
            HeavyPunchFx.spark(m,FxToss.over(from,d.multiply(2.2+2.6*Ease.hash(seed+k*5+47)),3.0,GRAVITY,floor,.36,.6),sq,life,BLUE,1,seed+k,.035);
        }
    }

    /** The light the flashes throw on the world round them. */
    static void frame(FxFrame f,Vec3d camera){
        var mc=MinecraftClient.getInstance();if(mc.world==null)return;
        for(var s:SHOWN){
            var c=s.c;float t=s.t;
            if(s.hands){
                float g=Ease.window(t,StoneNet.THROW-.05f,StoneNet.THROW+.22f,.04f,.16f);
                if(g>.01f)f.light(c.handL.add(c.handR).multiply(.5),0x8fd8ff,3.5,.7f*g);
            }
            if(!c.early()){
                float haul=Ease.window(t,StoneNet.TIGHT-.03f,StoneNet.TIGHT+.35f,.03f,.25f);
                if(haul>.01f)f.light(StoneNet.bundle(c).add(0,.8,0),0x8fd8ff,5,.8f*haul);
            }
            if(!c.squeezed())continue;
            float sq=t-c.squeezedAt;if(sq<0||sq>=.4f)continue;
            float k=Ease.smooth(sq,0,.015f)*(float)Math.pow(1-sq/.4f,.8);
            for(var v:c.caught){
                if(v.freed()&&v.freedAt<c.squeezedAt||!(mc.world.getEntityById(v.id) instanceof LivingEntity e))continue;
                f.light(e.getPos().add(0,e.getHeight()*.5,0),0xb4e6ff,v.guarded?3.5:5.5,(v.guarded?.8f:1.6f)*k);
            }
        }
    }
}
