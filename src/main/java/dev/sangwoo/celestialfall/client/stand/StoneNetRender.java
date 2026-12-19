package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.StoneNet.Cast;
import dev.sangwoo.celestialfall.client.stand.StoneNet.Victim;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stone Free's H in the world (2.208.0; StoneNet has what it is and its clock): the web and the threads of it, all the
 * stand's own thread (StoneYarn: the same as its arm runs out as and its T throws). Drawn once a frame after every Stone
 * Free is put where it stands (StandPresence), so that its threads leave the hands the stand has this frame.
 * <ul>
 * <li>Thrown: a thread flies from the stand's hands to each of the twelve spokes' ends on the rim, arcing over, and each
 * settles onto the web as it lands; the five rings are laid round, the one round its user's legs first. The web hangs
 * at knee height over the ground, the ground's own shape under it, and comes down to it at its rim (pegged there); a
 * thread runs down from each of the stand's hands to the ring round its user's legs. Laid, it trembles a little.</li>
 * <li>Whoever stands in it has two threads of it clinging to their legs, each wound once round them; they thin out as
 * they get to its rim.</li>
 * <li>Drawn tight: the whole web is drawn in to the bundle's middle before its user, faster and faster, rising off the
 * ground, and is gone into it; whom it caught are wound round from their knees to their chest and held by two threads
 * to the stand's hands (none caught: the threads come back to its hands empty).</li>
 * <li>Squeezed: the coils bite in, then spring off them, open out and drop, and the threads whip home.</li>
 * <li>Stopped short: whatever of it is out springs off and is gone.</li>
 * </ul>
 */
final class StoneNetRender {
    private StoneNetRender(){}

    /** How many times as thick as the arm's thread the web's threads are drawn, the threads to the stand's hands, and the coils. */
    static final float WEB=1.3f,HAULS=1.55f,COILS=1.3f;
    /** How many points a turn of a coil is laid with, and how many times the coils wind round whom it caught. */
    static final int ROUND=18;
    static final float TURNS=5.5f;
    /** How many points the thread flying out to a spoke's end is laid with. */
    static final int FLIGHT=16;
    /** How high over the ground the bundle's middle is that the web is drawn in to (blocks: about the middle of whom it holds). */
    static final float BUNDLE=.85f;

    private static final class Pen implements StoneThreads.Sink {
        VertexConsumer buffer;final Vector3f high=new Vector3f();float pixel,screen;int light,overlay;
        @Override public void quad(float[] c,float u0,float u1,float v0,float v1,float a0,float a1){
            if(!(a0>.02f||a1>.02f))return;
            buffer.vertex(c[0],c[1],c[2],1,1,1,a0,u0,v0,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[3],c[4],c[5],1,1,1,a0,u0,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[6],c[7],c[8],1,1,1,a1,u1,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[9],c[10],c[11],1,1,1,a1,u1,v0,overlay,light,high.x,high.y,high.z);
        }
    }
    private static final Pen PEN=new Pen();
    private static final StoneYarn.Line LINE=new StoneYarn.Line();
    private static final Coil COIL=new Coil();

    static void render(MinecraftClient mc,WorldRenderContext ctx,boolean hidden){
        if(hidden||mc.world==null||ctx.consumers()==null||StoneNet.all().isEmpty())return;
        float delta=ctx.tickDelta();var cam=ctx.camera().getPos();
        var pose=ctx.matrixStack().peek().getPositionMatrix();
        var pen=PEN;
        pose.transformDirection(pen.high.set(0,1,0));
        if(pen.high.lengthSquared()>1e-8f)pen.high.normalize();else pen.high.set(0,1,0);
        float m11=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        pen.screen=mc.getWindow().getFramebufferHeight();
        pen.pixel=m11>.05f&&m11<60&&pen.screen>0?2/(m11*pen.screen):0;
        pen.overlay=OverlayTexture.DEFAULT_UV;
        for(var entry:StoneNet.casts())cast(mc,ctx,entry.getKey(),entry.getValue(),delta,cam,pose);
    }

    private static int light(MinecraftClient mc,Vec3d at){
        int l=WorldRenderer.getLightmapCoordinates(mc.world,BlockPos.ofFloored(at));
        return LightmapTextureManager.pack(Math.max(StoneFreeRenderer.THREAD_LIGHT,LightmapTextureManager.getBlockLightCoordinates(l)),LightmapTextureManager.getSkyLightCoordinates(l));
    }
    private static void add(Matrix4f pose,Vec3d p,Vec3d cam,float wound,float solid,float thick){
        LINE.add(pose,(float)(p.x-cam.x),(float)(p.y-cam.y),(float)(p.z-cam.z),wound,solid,thick);
    }
    private static void lay(MinecraftClient mc,WorldRenderContext ctx,Vec3d lit,float gauge,float alpha,float turned){
        if(LINE.n<2||alpha<=.003f)return;
        PEN.light=light(mc,lit);
        PEN.buffer=ctx.consumers().getBuffer(StoneFreeRenderer.threadLayer());
        LINE.gauge(gauge);
        StoneYarn.lay(LINE,PEN.high,PEN.pixel,PEN.screen,alpha,turned,PEN);
    }

    // ───────────────────────────── the ground under it ─────────────────────────────

    /** The ground's top under ({@code x}, {@code z}), from a block over the web's middle down (its middle's own height if none is found). */
    static float ground(World world,Cast c,double x,double z){
        var probe=new Vec3d(x,c.center.y+1,z);
        double g=FxSolids.groundY(world,probe);
        return (float)(g==probe.y?c.center.y:g);
    }
    /** Finds the ground under the whole web, once. */
    static void ground(MinecraftClient mc,Cast c){
        if(c.spokeGround!=null)return;
        var world=mc.world;
        float[][] spokes=new float[StoneNet.SPOKES][StoneNet.STEPS+1];
        float[][][] rings=new float[StoneNet.RINGS+1][StoneNet.SPOKES][StoneNet.SUB];
        for(int i=0;i<StoneNet.SPOKES;i++){
            double a=StoneNet.spoke(c,i);
            for(int j=0;j<=StoneNet.STEPS;j++){
                float r=radius(j);
                spokes[i][j]=ground(world,c,c.center.x-Math.sin(a)*r,c.center.z+Math.cos(a)*r);
            }
            double gap=gap(c,i);
            for(int k=0;k<=StoneNet.RINGS;k++)for(int q=0;q<StoneNet.SUB;q++){
                double at=a+gap*q/StoneNet.SUB;float r=ringAt(k,q);
                rings[k][i][q]=ground(world,c,c.center.x-Math.sin(at)*r,c.center.z+Math.cos(at)*r);
            }
        }
        var b=StoneNet.bundle(c);
        c.bundleGround=ground(world,c,b.x,b.z);
        c.ringGround=rings;c.spokeGround=spokes;
    }
    /** How far from the web's middle a spoke's {@code j}th point is (blocks). */
    static float radius(int j){return StoneNet.HUB+(float)(StoneFreeRules.NET_RADIUS-StoneNet.HUB)*j/StoneNet.STEPS;}
    /** How far round from spoke {@code i} to the next (radians, more than nothing). */
    static double gap(Cast c,int i){
        double d=StoneNet.spoke(c,(i+1)%StoneNet.SPOKES)-StoneNet.spoke(c,i);
        while(d<=0)d+=Math.PI*2;
        return d;
    }
    /** Row {@code k}'s radius ({@code k} = 0 the ring round its user's legs, 1 on the rings out), sagging in {@code q} pieces of {@code SUB} past a spoke. */
    static float ringAt(int k,int q){
        float r=k==0?StoneNet.HUB:StoneNet.ring(k-1);
        return r*(1-StoneNet.SAG*(float)Math.sin(Math.PI*q/StoneNet.SUB));
    }

    // ───────────────────────────── a cast ─────────────────────────────

    /** Where the web's point {@code r} blocks out along the way {@code a} is, lying on ground {@code g}, as drawn in by {@code drawn} to {@code b}. */
    private static Vec3d web(Cast c,double a,float r,float g,float t,float drawn,Vec3d b){
        double x=c.center.x-Math.sin(a)*r,z=c.center.z+Math.cos(a)*r;
        double y=g+StoneNet.lift(r)+StoneNet.tremble(c,t,a,r);
        if(drawn<=0)return new Vec3d(x,y,z);
        // drawn in to the bundle: rising off the ground as it goes
        return new Vec3d(x+(b.x-x)*drawn,y+(b.y-y)*drawn+.3*Math.sin(Math.PI*drawn),z+(b.z-z)*drawn);
    }

    private static void cast(MinecraftClient mc,WorldRenderContext ctx,UUID id,Cast c,float delta,Vec3d cam,Matrix4f pose){
        float t=c.age(delta);
        if(t<StoneNet.THROW||t>c.end()+1)return;
        if(c.center.squaredDistanceTo(cam)>128*128)return;
        ground(mc,c);
        boolean hands=c.handL!=null&&c.handR!=null&&StoneNet.frames()-c.frame<=1;
        float drawn=StoneNet.drawn(c,t),shown=StoneNet.web(c,t);
        var b=StoneNet.bundle(c);b=new Vec3d(b.x,c.bundleGround+BUNDLE,b.z);
        if(shown>.003f){
            spokes(mc,ctx,c,t,drawn,b,hands,cam,pose,shown);
            rings(mc,ctx,c,t,drawn,b,cam,pose,shown);
            if(hands)toHub(mc,ctx,c,t,cam,pose);
            clinging(mc,ctx,c,t,delta,cam,pose);
        }
        if(!c.early()&&t>=StoneNet.TIGHT){
            if(hands)empty(mc,ctx,c,t,b,cam,pose);
            for(var v:c.caught)caught(mc,ctx,c,v,t,delta,hands,cam,pose);
        }
    }

    /** The spokes: flown from the stand's hands to the rim, settled onto the web, drawn in with it. */
    private static void spokes(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,float drawn,Vec3d b,boolean hands,Vec3d cam,Matrix4f pose,float shown){
        double yaw=Math.toRadians(c.yaw);
        for(int i=0;i<StoneNet.SPOKES;i++){
            double a=StoneNet.spoke(c,i);
            float fl=StoneNet.flown(c,i,t),settle=StoneNet.settled(c,i,t);
            if(fl<=0)continue;
            float[] g=c.spokeGround[i];
            LINE.clear();
            if(settle<1&&hands){
                // still flying, or settling: from the hand on its side, arcing over to where its end lands
                Vec3d hand=Math.sin(a-yaw)>0?c.handR:c.handL;
                Vec3d end=web(c,a,(float)StoneFreeRules.NET_RADIUS,g[StoneNet.STEPS],t,drawn,b);
                Vec3d mid=hand.add(end).multiply(.5).add(0,.35+.07*hand.distanceTo(end),0);
                for(int k=0;k<=FLIGHT;k++){
                    float s=k/(float)FLIGHT;
                    // (its flight: the part of the arc behind its end, as far as it has flown)
                    double u=s*fl;
                    Vec3d arc=bezier(hand,mid,end,u);
                    // (its place on the web: from the ring round its user's legs to the rim)
                    float js=s*StoneNet.STEPS;int j=Math.min(StoneNet.STEPS-1,(int)js);float f=js-j;
                    float r=radius(j)+(radius(j+1)-radius(j))*f,gr=g[j]+(g[j+1]-g[j])*f;
                    Vec3d lies=web(c,a,r,gr,t,drawn,b);
                    add(pose,arc.lerp(lies,settle),cam,0,1,fl<1?Math.min(1,(1-s)/.08f):1);
                }
            }else{
                // lying on the web (with no hand to fly from, it runs out along it from the ring round its user's legs)
                float reach=settle<1?fl*StoneNet.STEPS:StoneNet.STEPS;
                for(int j=0;j<=StoneNet.STEPS;j++){
                    if(j>reach){
                        int i0=j-1;float f=reach-i0;
                        add(pose,web(c,a,radius(i0)+(radius(j)-radius(i0))*f,g[i0]+(g[j]-g[i0])*f,t,drawn,b),cam,0,1,0);
                        break;
                    }
                    add(pose,web(c,a,radius(j),g[j],t,drawn,b),cam,0,1,settle<1?Math.min(1,(reach-j)/1.5f+.1f):1);
                }
            }
            lay(mc,ctx,c.center,WEB,shown,i*3.7f);
        }
    }
    static Vec3d bezier(Vec3d p0,Vec3d p1,Vec3d p2,double u){
        double v=1-u;
        return new Vec3d(v*v*p0.x+2*u*v*p1.x+u*u*p2.x,v*v*p0.y+2*u*v*p1.y+u*u*p2.y,v*v*p0.z+2*u*v*p1.z+u*u*p2.z);
    }

    /** The rings: laid round from the first spoke, the one round its user's legs first; drawn in with the rest. */
    private static void rings(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,float drawn,Vec3d b,Vec3d cam,Matrix4f pose,float shown){
        int pieces=StoneNet.SPOKES*StoneNet.SUB;
        for(int k=0;k<=StoneNet.RINGS;k++){
            float laid=StoneNet.laid(k-1,t);if(laid<=0)continue;
            float end=laid*pieces;int last=(int)Math.floor(end);
            LINE.clear();
            for(int m=0;m<=Math.min(last+1,pieces);m++){
                float at=Math.min(m,end);
                add(pose,ringPoint(c,k,at,t,drawn,b),cam,0,1,laid<1?Math.min(1,(end-m)/2f+.15f):1);
                if(m>end)break;
            }
            lay(mc,ctx,c.center,WEB,shown,k*5.3f+1);
        }
    }
    /** Row {@code k}'s point {@code at} pieces round from the first spoke (pieces of {@code SUB} between two spokes; the last back at the first). */
    private static Vec3d ringPoint(Cast c,int k,float at,float t,float drawn,Vec3d b){
        int pieces=StoneNet.SPOKES*StoneNet.SUB;
        int m=MathHelper.clamp((int)Math.floor(at),0,pieces),n=Math.min(m+1,pieces);float f=MathHelper.clamp(at-m,0,1);
        Vec3d p=ringPiece(c,k,m,t,drawn,b);
        return f<=0||n==m?p:p.lerp(ringPiece(c,k,n,t,drawn,b),f);
    }
    private static Vec3d ringPiece(Cast c,int k,int m,float t,float drawn,Vec3d b){
        int i=(m/StoneNet.SUB)%StoneNet.SPOKES,q=m%StoneNet.SUB;
        double a=StoneNet.spoke(c,i)+gap(c,i)*q/StoneNet.SUB;
        return web(c,a,ringAt(k,q),c.ringGround[k][i][q],t,drawn,b);
    }

    /** A thread from each of the stand's hands down to the ring round its user's legs (until it hauls the web in). */
    private static void toHub(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,Vec3d cam,Matrix4f pose){
        float on=StoneNet.smooth((t-StoneNet.THROW)/.08f)*(c.early()?1:1-StoneNet.smooth((t-StoneNet.TIGHT)/.12f));
        if(on<=.003f)return;
        double yaw=Math.toRadians(c.yaw);
        for(int side=0;side<2;side++){
            Vec3d hand=side==0?c.handL:c.handR;
            double a=yaw+Math.toRadians(side==0?62:104);
            float g=ground(mc.world,c,c.center.x-Math.sin(a)*StoneNet.HUB,c.center.z+Math.cos(a)*StoneNet.HUB);
            Vec3d hub=new Vec3d(c.center.x-Math.sin(a)*StoneNet.HUB,g+StoneNet.KNEE,c.center.z+Math.cos(a)*StoneNet.HUB);
            LINE.clear();
            for(int k=0;k<=8;k++){float s=k/8f;add(pose,hand.lerp(hub,s).add(0,-.06*Math.sin(Math.PI*s),0),cam,0,1,1);}
            lay(mc,ctx,hand,HAULS*.8f,on*StoneNet.web(c,t),side*2.1f);
        }
    }

    /** Two threads of the web clinging to the legs of each one in it, each wound once round them. */
    private static void clinging(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,float delta,Vec3d cam,Matrix4f pose){
        if(c.inside.length==0)return;
        float laid=StoneNet.laid(StoneNet.RINGS-1,t)*(c.early()?1:1-StoneNet.smooth((t-StoneNet.TIGHT)/.12f));
        if(laid<=.003f)return;
        for(int id:c.inside){
            if(!(mc.world.getEntityById(id) instanceof LivingEntity e)||!e.isAlive())continue;
            Vec3d at=e.getLerpedPos(delta);
            double dx=at.x-c.center.x,dz=at.z-c.center.z,r=Math.hypot(dx,dz);
            // (thinning out as they get to its rim, and gone past it)
            float near=StoneNet.smooth((float)((StoneFreeRules.NET_RADIUS+.3-r)/.6));
            if(near<=.003f)continue;
            double a=Math.atan2(-dx,dz),step=.55/Math.max(1,r);
            float w=e.getWidth(),h=e.getHeight();
            for(int k=0;k<2;k++){
                double wa=a+(k==0?-step:step);float wr=(float)Math.max(StoneNet.HUB,r+(k==0?.6:-.6));
                double wx=c.center.x-Math.sin(wa)*wr,wz=c.center.z+Math.cos(wa)*wr;
                Vec3d from=new Vec3d(wx,ground(mc.world,c,wx,wz)+StoneNet.lift(wr),wz);
                double up=h*(k==0?.17:.28),round=w*.42;
                // where it meets the leg: on the side it comes from
                double sx=from.x-at.x,sz=from.z-at.z,sl=Math.max(1e-4,Math.hypot(sx,sz));
                double phase=Math.atan2(sz/sl,sx/sl);
                Vec3d onto=new Vec3d(at.x+Math.cos(phase)*round,at.y+up,at.z+Math.sin(phase)*round);
                LINE.clear();
                for(int q=0;q<=6;q++){float s=q/6f;add(pose,from.lerp(onto,s).add(0,-.05*Math.sin(Math.PI*s),0),cam,0,1,1);}
                // once round them, climbing a little
                for(int q=1;q<=14;q++){
                    double phi=phase+(k==0?1:-1)*2*Math.PI*q/14;
                    add(pose,new Vec3d(at.x+Math.cos(phi)*round,at.y+up+.05*q/14,at.z+Math.sin(phi)*round),cam,1,1,1);
                }
                lay(mc,ctx,at,WEB,near*laid*StoneNet.web(c,t),k*1.7f+id*.37f);
            }
        }
    }

    /** None caught (or not told yet): the threads it hauled come back to its hands empty. */
    private static void empty(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,Vec3d b,Vec3d cam,Matrix4f pose){
        float told=c.caught.isEmpty()?1:1-StoneNet.smooth((t-c.tightAt)/.1f);
        float out=StoneNet.smooth((t-StoneNet.TIGHT)/.06f),home=StoneNet.smooth((t-(StoneNet.TIGHT+StoneNet.PULL))/.2f);
        float gone=c.stopped()?1-StoneNet.smooth((t-c.stoppedAt)/StoneNet.GONE):1;
        float on=out*told*gone;
        if(on<=.003f||home>=1)return;
        for(int side=0;side<2;side++){
            Vec3d hand=side==0?c.handL:c.handR,to=b.lerp(hand,home);
            LINE.clear();
            for(int k=0;k<=10;k++){float s=k/10f;add(pose,hand.lerp(to,s).add(0,-.08*Math.sin(Math.PI*s)*(1-home),0),cam,0,1,Math.min(1,(1-s)/.1f));}
            lay(mc,ctx,hand,HAULS,on,side*2.9f);
        }
    }

    /** One it caught: the coils round them, and the two threads from the stand's hands to them. */
    private static void caught(MinecraftClient mc,WorldRenderContext ctx,Cast c,Victim v,float t,float delta,boolean hands,Vec3d cam,Matrix4f pose){
        if(!StoneNet.shows(c,v,t))return;
        if(!(mc.world.getEntityById(v.id) instanceof LivingEntity e)||e.isRemoved())return;
        float loose=StoneNet.loose(c,v,t),tight=StoneNet.tight(c,v,t),wound=StoneNet.wound(v,t);
        var coil=COIL.set(e,delta,v.seed,hands?c.handR:null);
        float gone=(1-loose)*(1-loose);
        if(wound>0){
            LINE.clear();
            int m=Math.max(2,(int)(TURNS*ROUND*wound));
            for(int k=0;k<=m;k++){
                float s=wound*k/m;
                add(pose,coil.at(s,tight,loose),cam,1,1,wound<1?Math.min(1,(wound-s)/.05f):1);
            }
            lay(mc,ctx,coil.middle(),COILS,gone,v.id*.71f);
        }
        if(!hands)return;
        // the threads it hauls them by: taut on them, trembling with the strain; whipped home as it lets go of them
        float at=StoneNet.letGo(c,v),home=Float.isNaN(at)?0:StoneNet.smooth((t-at)/.25f);
        if(home>=1)return;
        float strain=StoneNet.smooth((t-v.caughtAt-StoneNet.PULL)/.15f)*(1-home);
        for(int side=0;side<2;side++){
            Vec3d hand=side==0?c.handL:c.handR;
            Vec3d on=coil.at(side==0?.5f:0,tight,0),to=on.lerp(hand,home);
            double far=hand.distanceTo(to);
            LINE.clear();
            for(int k=0;k<=12;k++){
                float s=k/12f;double hump=Math.sin(Math.PI*s);
                // slack as it is thrown on them, taut as they are dragged in, ringing as it is squeezed
                double sag=(.18*(1-StoneNet.smooth((t-v.caughtAt)/.12f))+.1*home)*Math.min(1,far/3)*hump;
                double ring=.012*strain*Math.sin(2*Math.PI*29*t+s*8+side*1.3)*hump;
                if(c.squeezed())ring+=.07*Math.exp(-Math.max(0,t-c.squeezedAt)/.1)*Math.sin(2*Math.PI*12*(t-c.squeezedAt)+side)*hump*(t>=c.squeezedAt?1:0);
                add(pose,hand.lerp(to,s).add(0,-sag+ring,0),cam,0,1,home>0?Math.min(1,(1-s)/.1f):1);
            }
            lay(mc,ctx,hand,HAULS,1-home*home,side*1.9f+v.id*.3f);
        }
    }

    /** The coils round one it caught: an oval round them from their knees to their chest, wound TURNS times. */
    static final class Coil {
        double x,y,z,rx,rz,fx,fz,top,bottom;float a,b,phase;int seed;
        Coil set(LivingEntity e,float delta,int seed,Vec3d from){
            var at=e.getLerpedPos(delta);float yaw=MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw);
            double r=Math.toRadians(yaw);fx=-Math.sin(r);fz=Math.cos(r);rx=-fz;rz=fx;
            float h=e.getHeight(),w=e.getWidth();
            a=w*.5f+.1f;b=Math.max(.12f,w*.5f-.02f);
            top=at.y+h*.8;bottom=at.y+h*.14;x=at.x;y=at.y;z=at.z;this.seed=seed;
            // its first turn begins on the side the threads come from
            double dx=from==null?-fx:from.x-x,dz=from==null?-fz:from.z-z;
            phase=(float)Math.atan2((dx*fx+dz*fz)/b,(dx*rx+dz*rz)/a);
            return this;
        }
        Vec3d middle(){return new Vec3d(x,(top+bottom)/2,z);}
        /** Where the coil runs at {@code s} of its length (0 its top, 1 its end at their knees): {@code tight} how far it has bitten in, {@code loose} how far it has sprung off. */
        Vec3d at(float s,float tight,float loose){
            double spring=loose*loose*(3-2*loose);
            double k=(1-.16*tight)*(1+.04*Math.sin(s*37+seed))*(1+1.2*spring*(.7+.3*Math.sin(s*17+seed*.3)));
            double phi=phase+(((seed>>3)&1)==0?1:-1)*2*Math.PI*TURNS*s;
            double h=top+(bottom-top)*s+.014*Math.sin(s*47+seed*.7)+.1*spring*Math.sin(s*21+seed)-.45*loose*loose;
            double c=Math.cos(phi)*a*k,n=Math.sin(phi)*b*k;
            return new Vec3d(x+rx*c+fx*n,h,z+rz*c+fz*n);
        }
    }
}
