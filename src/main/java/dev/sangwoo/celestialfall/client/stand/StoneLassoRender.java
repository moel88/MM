package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.stand.StoneLasso.Cast;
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
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stone Free's H in the world (2.209.0; StoneLasso has what it is and its clock): the thread and its loop, all the
 * stand's own thread (StoneYarn: the same as its arm runs out as and its T throws). Drawn once a frame after every Stone
 * Free is put where it stands (StandPresence), so that the thread leaves the hand the stand has this frame.
 * <ul>
 * <li>Thrown: the loop flies open from the stand's right hand to the first one in its way (or as far as it reaches),
 * spinning, its thread running out behind it in a falling arc.</li>
 * <li>Caught: the loop closes round their middle and draws tight in coils; the thread runs from the stand's hand to them,
 * taut, bowed back behind them the faster they go.</li>
 * <li>The slam (or let go of): the coils spring off them, open out and drop, and the thread whips home.</li>
 * <li>Bounced off a guard, or catching no one: the loop goes slack (off the guard, flung back up first) and is reeled
 * home, closing as it comes.</li>
 * <li>Stopped short: whatever of it is out springs home and is gone.</li>
 * </ul>
 */
final class StoneLassoRender {
    private StoneLassoRender(){}

    /**
     * How many times as thick as the arm's thread the lasso's thread is drawn, and its loop and coils (2.210.0: "실
     * 이펙트도 별로고": a rope of it, seen across the whole swing; its light is StoneLassoFx's).
     */
    static final float THREAD=4.4f,LOOP=3.6f,COILS=2.6f;
    /** How many points the thread and the loop are laid with. */
    static final int ALONG=18,ROUND=22;
    /** How many times the coils wind round whom it caught. */
    static final float TURNS=3.2f;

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
    private static final StoneLasso.Turn TURN=new StoneLasso.Turn();

    static void render(MinecraftClient mc,WorldRenderContext ctx,boolean hidden){
        if(hidden||mc.world==null||ctx.consumers()==null||StoneLasso.all().isEmpty())return;
        float delta=ctx.tickDelta();var cam=ctx.camera().getPos();
        var pose=ctx.matrixStack().peek().getPositionMatrix();
        var pen=PEN;
        pose.transformDirection(pen.high.set(0,1,0));
        if(pen.high.lengthSquared()>1e-8f)pen.high.normalize();else pen.high.set(0,1,0);
        float m11=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        pen.screen=mc.getWindow().getFramebufferHeight();
        pen.pixel=m11>.05f&&m11<60&&pen.screen>0?2/(m11*pen.screen):0;
        pen.overlay=OverlayTexture.DEFAULT_UV;
        for(var entry:StoneLasso.casts())cast(mc,ctx,entry.getKey(),entry.getValue(),delta,cam,pose);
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
    static Vec3d bezier(Vec3d p0,Vec3d p1,Vec3d p2,double u){
        double v=1-u;
        return new Vec3d(v*v*p0.x+2*u*v*p1.x+u*u*p2.x,v*v*p0.y+2*u*v*p1.y+u*u*p2.y,v*v*p0.z+2*u*v*p1.z+u*u*p2.z);
    }
    static float smooth(float v){return StoneLasso.smooth(v);}

    // ───────────────────────────── a cast ─────────────────────────────

    private static void cast(MinecraftClient mc,WorldRenderContext ctx,UUID id,Cast c,float delta,Vec3d cam,Matrix4f pose){
        float t=c.age(delta);
        if(t<StoneLasso.THROW||t>c.end()+.05f)return;
        if(c.center.squaredDistanceTo(cam)>128*128)return;
        Vec3d hand=c.hand!=null&&StoneLasso.frames()-c.frame<=1?c.hand:null;
        if(hand==null)return;
        // stopped short: everything out of it springs home and is gone
        float gone=c.stopped()?1-smooth((t-c.stoppedAt)/StoneLasso.GONE):1;
        if(gone<=.003f)return;
        if(c.caught()&&t>=c.caughtAt){caught(mc,ctx,c,t,delta,hand,cam,pose,gone);return;}
        float turned=c.turned();
        if(!Float.isNaN(turned)&&t>=turned){home(mc,ctx,c,t,turned,hand,cam,pose,gone);return;}
        // flying out (or hanging where it got to, the server's word not come yet)
        Vec3d to=StoneLasso.aimPoint(c);
        float fl=StoneLasso.flown(t);
        float wait=Math.max(0,t-StoneLasso.CONTACT);
        Vec3d at=flight(hand,to,fl).add(0,-.35*smooth(wait/.5f),0);
        loop(mc,ctx,c,t,at,hand,StoneLasso.RING*(.75f+.25f*fl),1,cam,pose,gone,0);
    }
    /** Where the loop is as it flies {@code fl} of the way from the hand to {@code to}: on an arc over. */
    static Vec3d flight(Vec3d hand,Vec3d to,float fl){
        Vec3d mid=hand.add(to).multiply(.5).add(0,.3+.05*hand.distanceTo(to),0);
        return bezier(hand,mid,to,fl);
    }
    /**
     * The loop {@code r} round at {@code at}, open toward where it flies (away from the hand), spinning, and the thread
     * from the hand to its back; {@code open} how open it is (1 a ring, 0 closed to a knot on the thread).
     */
    private static void loop(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,Vec3d at,Vec3d hand,float r,float open,Vec3d cam,Matrix4f pose,float alpha,float slack){
        Vec3d way=at.subtract(hand);double far=way.length();
        Vec3d f=far<1e-4?StoneLasso.forward(c.yaw):way.multiply(1/far);
        Vec3d flat=new Vec3d(f.x,0,f.z);if(flat.lengthSquared()<1e-6)flat=StoneLasso.forward(c.yaw);
        flat=flat.normalize();Vec3d side=new Vec3d(-flat.z,0,flat.x);
        // its plane: tipped back from facing where it flies, as a thrown loop is
        Vec3d n=flat.multiply(.75).add(0,.66,0).normalize(),b=n.crossProduct(side).normalize();
        double spin=t*11+c.seed*.37;
        float rr=r*open;
        Vec3d back=at.subtract(flat.multiply(rr));
        // the thread: from the hand to the back of the loop, falling a little, more the slacker it is
        LINE.clear();
        Vec3d mid=hand.add(back).multiply(.5).add(0,-.06*far*(.4+slack),0);
        for(int k=0;k<=ALONG;k++){float s=k/(float)ALONG;Vec3d q=bezier(hand,mid,back,s);add(pose,q,cam,0,1,1);c.line[k]=q;}
        c.lineN=ALONG+1;c.lineFrame=StoneLasso.frames();c.loopAt=at;c.lineAlpha=alpha;
        lay(mc,ctx,hand,THREAD,alpha,c.seed*.3f);
        if(rr<.02f)return;
        // the loop: round from its back, a little uneven, the knot where the thread meets it
        LINE.clear();
        for(int k=0;k<=ROUND;k++){
            double q=Math.PI+2*Math.PI*k/ROUND,w=1+.06*Math.sin(q*3+spin);
            double x=Math.cos(q)*rr*w,y=Math.sin(q)*rr*w;
            // (its back is where the thread meets it: x along the way it flies)
            Vec3d p=at.add(flat.multiply(x*.9)).add(side.multiply(y*Math.cos(spin*.15))).add(b.multiply(y*Math.sin(spin*.15)*.3));
            add(pose,p,cam,0,1,1);
        }
        lay(mc,ctx,at,LOOP,alpha,c.seed*.7f+1);
    }

    /** Bounced off a guard, or catching no one: the loop goes slack (off a guard, flung back up first) and is reeled home, closing as it comes. */
    private static void home(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,float turned,Vec3d hand,Vec3d cam,Matrix4f pose,float gone){
        float since=t-turned,k=smooth(since/StoneLasso.MISSED);
        Vec3d out=StoneLasso.aimPoint(c);
        if(c.bounced()&&mc.world.getEntityById(c.target) instanceof LivingEntity e)out=e.getPos().add(0,e.getHeight()*.62,0).subtract(StoneLasso.forward(c.yaw).multiply(e.getWidth()*.6));
        // flung back up off a guard; dropping where it got to, catching no one
        Vec3d slack=c.bounced()?out.add(StoneLasso.forward(c.yaw).multiply(-.9*Math.sin(Math.PI*Math.min(1,since/.35f)))).add(0,.7*Math.sin(Math.PI*Math.min(1,since/.4f)),0)
            :out.add(0,-.5*Math.sin(Math.PI*.5*Math.min(1,since/.3f)),0);
        Vec3d at=slack.lerp(hand,k*k);
        loop(mc,ctx,c,t,at,hand,StoneLasso.RING*(1-.85f*k),1,cam,pose,gone*(1-smooth((k-.85f)/.15f)),.6f*(1-k));
    }

    /** Whom it caught: the coils round them, and the thread from the stand's hand to them; sprung off and whipped home as it lets go of them. */
    private static void caught(MinecraftClient mc,WorldRenderContext ctx,Cast c,float t,float delta,Vec3d hand,Vec3d cam,Matrix4f pose,float gone){
        if(!(mc.world.getEntityById(c.target) instanceof LivingEntity e)||e.isRemoved())return;
        float let=c.letGo();
        float loose=Float.isNaN(let)?0:MathHelper.clamp((t-let)/StoneLasso.LOOSE,0,1);
        if(loose>=1)return;
        float wound=smooth((t-c.caughtAt)/StoneLasso.WRAP),tight=.5f+.5f*smooth((t-c.caughtAt-StoneLasso.WRAP*.5f)/.15f);
        var coil=COIL.set(e,delta,c.seed,hand);
        // (2.210.0) the coils turned with them as the swing flings them out and slams them down (StoneLasso.turn)
        Vec3d feet=e.getLerpedPos(delta);
        boolean turned=StoneLasso.turned(c,e.getHeight(),t,TURN);
        float fade=(1-loose)*(1-loose)*gone;
        if(wound>0){
            LINE.clear();
            int m=Math.max(2,(int)(TURNS*ROUND*wound));
            for(int k=0;k<=m;k++){
                float s=wound*k/m;Vec3d q=coil.at(s,tight,loose);
                if(turned)q=StoneLasso.turnedPoint(TURN,feet,q);
                add(pose,q,cam,1,1,wound<1?Math.min(1,(wound-s)/.05f):1);
            }
            lay(mc,ctx,coil.middle(),COILS,fade,c.seed*.71f);
        }
        // the thread: taut on them, bowed back behind them the faster they go; whipped home as it lets go of them
        float back=Float.isNaN(let)?0:smooth((t-let)/(StoneLasso.LOOSE*.8f));
        Vec3d on=coil.at(0,tight,0);
        if(turned)on=StoneLasso.turnedPoint(TURN,feet,on);
        Vec3d to=on.lerp(hand,back);
        double far=hand.distanceTo(to);
        Vec3d mid=hand.add(to).multiply(.5);
        // (the way they go: a little behind where they are now)
        float speed=StoneLasso.swinging(c,t)?StoneLasso.speed(c,t):0;
        if(speed>0&&c.from!=null){
            Vec3d ahead=StoneLasso.swung(c,t+.03f).subtract(StoneLasso.swung(c,t-.03f));
            if(ahead.lengthSquared()>1e-6)mid=mid.subtract(ahead.normalize().multiply(.55*speed*Math.min(1,far/4)));
        }
        double sag=(.25*(1-smooth((t-c.caughtAt)/.12f))+.15*back+.05)*Math.min(1,far/3);
        mid=mid.add(0,-sag,0);
        LINE.clear();
        for(int k=0;k<=ALONG;k++){
            float s=k/(float)ALONG;
            // ringing as they strike the ground
            double ring=.07*Math.exp(-Math.max(0,t-c.impact())/.1)*Math.sin(2*Math.PI*12*(t-c.impact())+s*3)*Math.sin(Math.PI*s)*(t>=c.impact()?1:0);
            Vec3d q=bezier(hand,mid,to,s).add(0,ring,0);
            add(pose,q,cam,0,1,back>0?Math.min(1,(1-s)/.1f):1);
            c.line[k]=q;
        }
        c.lineN=ALONG+1;c.lineFrame=StoneLasso.frames();c.lineAlpha=gone*(1-back*back);
        lay(mc,ctx,hand,THREAD,gone*(1-back*back),c.seed*.3f);
    }

    /** The coils round whom it caught: an oval round their middle, wound TURNS times. */
    static final class Coil {
        double x,y,z,rx,rz,fx,fz,top,bottom;float a,b,phase;int seed;
        Coil set(LivingEntity e,float delta,int seed,Vec3d from){
            var at=e.getLerpedPos(delta);float yaw=MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw);
            double r=Math.toRadians(yaw);fx=-Math.sin(r);fz=Math.cos(r);rx=-fz;rz=fx;
            float h=e.getHeight(),w=e.getWidth();
            a=w*.5f+.1f;b=Math.max(.12f,w*.5f-.02f);
            top=at.y+h*.68;bottom=at.y+h*.36;x=at.x;y=at.y;z=at.z;this.seed=seed;
            // its first turn begins on the side the thread comes from
            double dx=from==null?-fx:from.x-x,dz=from==null?-fz:from.z-z;
            phase=(float)Math.atan2((dx*fx+dz*fz)/b,(dx*rx+dz*rz)/a);
            return this;
        }
        Vec3d middle(){return new Vec3d(x,(top+bottom)/2,z);}
        /** Where the coil runs at {@code s} of its length (0 its top, where the thread meets it): {@code tight} how far it has bitten in, {@code loose} how far it has sprung off. */
        Vec3d at(float s,float tight,float loose){
            double spring=loose*loose*(3-2*loose);
            double k=(1-.14*tight)*(1+.04*Math.sin(s*37+seed))*(1+1.3*spring*(.7+.3*Math.sin(s*17+seed*.3)));
            double phi=phase+(((seed>>3)&1)==0?1:-1)*2*Math.PI*TURNS*s;
            double h=top+(bottom-top)*s+.014*Math.sin(s*47+seed*.7)+.1*spring*Math.sin(s*21+seed)-.45*loose*loose;
            double c=Math.cos(phi)*a*k,n=Math.sin(phi)*b*k;
            return new Vec3d(x+rx*c+fx*n,h,z+rz*c+fz*n);
        }
    }
}
