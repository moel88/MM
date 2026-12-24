package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.TrainingDummyModel;
import dev.sangwoo.celestialfall.client.stand.StoneSever.Cast;
import dev.sangwoo.celestialfall.client.stand.StoneSever.Piece;
import dev.sangwoo.celestialfall.client.stand.StoneSever.Severed;
import dev.sangwoo.celestialfall.stand.StoneFreeRules;
import dev.sangwoo.celestialfall.training.TrainingDummyEntity;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Stone Free's T in the world (2.205.0; StoneSever has what it is and its clock): the thread itself, and the parts that
 * are off. Drawn once a frame after every Stone Free is put where it stands (StandPresence), so that the thread leaves
 * the hand the stand has this frame.
 * <ul>
 * <li>The thread is the stand's own (StoneYarn: the same thread as its arm runs out as and its user's body is wound of),
 * one line of it from the stand's fingers: rippling out to the one in its way, taut on them, wound round them
 * {@link StoneSever#TURNS} times (round their arms and chest, or round their legs), a noose of it on the joint, and home
 * again.</li>
 * <li>A part that is off is the body's own model of it (its forearm and hand, or its shin and foot; the whole limb of a
 * body with no joints), in its own skin: it tumbles from where it was, comes to lie on its side, and lies there until the
 * part is back. (2.206.0, user request: "적은 왜 실로 돌아오는데 그냥 뿅 하고 다시 생기게") No thread fetches it: at its
 * time it is gone from the floor, and the limb is on the body at once (2.207.0, "그냥 아무 효과도 없이 생기라고": as it
 * is, with nothing to mark it).</li>
 * </ul>
 */
final class StoneSeverRender {
    private StoneSeverRender(){}

    /** How many times as thick as the arm's thread the flying thread is drawn (it is seen from further off, alone in the air). */
    static final float GAUGE=1.6f;
    /** How many points a turn of a coil is laid with. */
    static final int ROUND=20;
    /** A piece has done tumbling and lies flat this long after it came off (seconds). */
    static final float TUMBLE=.8f;
    /** The noose on the joint: how many turns, and when it begins to be laid (seconds after the catch). */
    static final float NOOSE_TURNS=2.25f,NOOSE_FROM=.22f;

    private static final class Pen implements StoneThreads.Sink {
        VertexConsumer buffer;final Vector3f high=new Vector3f();float pixel,screen;int light,overlay;
        @Override public void quad(float[] c,float u0,float u1,float v0,float v1,float a0,float a1){
            // (a piece that does not show is not drawn at all: it would still write its depth)
            if(!(a0>.02f||a1>.02f))return;
            buffer.vertex(c[0],c[1],c[2],1,1,1,a0,u0,v0,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[3],c[4],c[5],1,1,1,a0,u0,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[6],c[7],c[8],1,1,1,a1,u1,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[9],c[10],c[11],1,1,1,a1,u1,v0,overlay,light,high.x,high.y,high.z);
        }
    }
    private static final Pen PEN=new Pen();
    private static final StoneYarn.Line LINE=new StoneYarn.Line();
    private static final float[] WAVE=new float[2];
    private static final Band BAND=new Band(),ASKED=new Band();
    private static final Place PLACE=new Place();
    private static TrainingDummyModel dummy;

    /** The band of a body the thread winds round: an oval round its middle, from {@code top} down to {@code bottom}. */
    static final class Band {
        double x,z,top,bottom,rx,rz,fx,fz;float a,b,phase;int way,seed;
        Band set(MinecraftClient mc,LivingEntity e,int part,float delta,Vec3d hand,int seed){
            var at=e.getLerpedPos(delta);float yaw=MathHelper.lerpAngleDegrees(delta,e.prevBodyYaw,e.bodyYaw);
            double r=Math.toRadians(yaw);fx=-Math.sin(r);fz=Math.cos(r);rx=-fz;rz=fx;
            float h=e.getHeight(),w=e.getWidth();boolean arm=part!=StoneFreeRules.LEG;
            if(StoneSever.limbs(mc,e)>0){
                // a body with arms and legs: round its arms and chest (wider than it is deep), or round its two legs
                a=arm?Math.min(.29f*h,w*.5f+.24f):Math.min(.17f*h,w*.5f+.02f);
                b=arm?Math.min(.135f*h,Math.max(.12f,w*.5f-.05f)):Math.min(.125f*h,Math.max(.1f,w*.5f-.07f));
            }else a=b=w*.5f+.06f;
            top=at.y+h*(arm?.8:.5);bottom=at.y+h*(arm?.46:.07);x=at.x;z=at.z;
            // its first turn begins on the side the thread comes from
            double dx=hand==null?-fx:hand.x-x,dz=hand==null?-fz:hand.z-z;
            phase=(float)Math.atan2((dx*fx+dz*fz)/b,(dx*rx+dz*rz)/a);
            way=(seed&1)==0?1:-1;this.seed=seed;
            return this;
        }
        /**
         * Where the coil runs at {@code s} of its length (0 where the thread meets the body, 1 its end): {@code tight}
         * how far it has drawn in, {@code loose} how far it has sprung off (it opens out and drops).
         */
        Vec3d at(float s,float tight,float loose){
            double spring=loose*loose*(3-2*loose);
            double k=(1-.12*tight)*(1+.035*Math.sin(s*41+seed))*(1+1.15*spring*(.7+.3*Math.sin(s*19+seed*.3)));
            double phi=phase+way*2*Math.PI*StoneSever.TURNS*s;
            double y=top+(bottom-top)*s+.012*Math.sin(s*53+seed*.7)+.1*spring*Math.sin(s*23+seed)-.42*loose*loose;
            double c=Math.cos(phi)*a*k,n=Math.sin(phi)*b*k;
            return new Vec3d(x+rx*c+fx*n,y,z+rz*c+fz*n);
        }
    }

    /** Where a piece is this frame. */
    static final class Place {
        Vec3d at;final Quaternionf turn=new Quaternionf();
        /** How solid it is. */
        float alpha;
        /** Where its cut end is. */
        Vec3d end(Piece piece){var v=turn.transform(new Vector3f(0,-piece.length*.5f/16f*piece.scale,0));return at.add(v.x,v.y,v.z);}
    }
    /**
     * Where piece {@code p} of {@code s} is this frame (false: it is not drawn: none, not off yet, or the part is back):
     * tumbling to rest from where it came off, and lying there until the part's time is up. Nothing brings it back
     * (2.206.0): it is there, whole, to the last frame before the part is on the body again, and then it is not.
     */
    static boolean where(Severed s,int p,float delta,Place into){
        var piece=s.pieces[p];if(piece==null)return false;
        double now=s.now(delta);float age=(float)((now-piece.since)/20);
        if(age<0)return false;
        float alpha=1;
        if(s.ended()){alpha=1-(float)((now-s.endedAt)/20/StoneSever.FADE);if(alpha<=0)return false;}
        else if(now>=s.until[p])return false;
        double[] at=piece.toss.at(age);
        float u=1-Math.min(1,age/TUMBLE),settle=1-u*u*u;
        into.turn.rotationAxis((float)(piece.spins*2*Math.PI*settle),piece.axis).mul(new Quaternionf().slerp(piece.flat,settle)).mul(piece.turn);
        into.at=new Vec3d(at[0],at[1],at[2]);into.alpha=alpha;
        return true;
    }

    static void render(MinecraftClient mc,WorldRenderContext ctx,boolean hidden){
        StoneSever.tidy();
        if(hidden||mc.world==null||ctx.consumers()==null)return;
        if(StoneSever.all().isEmpty()&&StoneSever.severed().isEmpty())return;
        float delta=ctx.tickDelta();var cam=ctx.camera().getPos();
        var pose=ctx.matrixStack().peek().getPositionMatrix();
        var pen=PEN;
        // lit from above along all its length: the world's up, as seen
        pose.transformDirection(pen.high.set(0,1,0));
        if(pen.high.lengthSquared()>1e-8f)pen.high.normalize();else pen.high.set(0,1,0);
        // how wide a pixel is a block from the eye: it is never drawn narrower than it can be seen
        float m11=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        pen.screen=mc.getWindow().getFramebufferHeight();
        pen.pixel=m11>.05f&&m11<60&&pen.screen>0?2/(m11*pen.screen):0;
        pen.overlay=OverlayTexture.DEFAULT_UV;
        for(var s:StoneSever.severed())pieces(mc,ctx,s,delta,cam,pose);
        for(var entry:StoneSever.casts())thread(mc,ctx,entry.getKey(),entry.getValue(),delta,cam,pose);
    }

    private static int light(MinecraftClient mc,Vec3d at){
        int l=WorldRenderer.getLightmapCoordinates(mc.world,BlockPos.ofFloored(at));
        return LightmapTextureManager.pack(Math.max(StoneFreeRenderer.THREAD_LIGHT,LightmapTextureManager.getBlockLightCoordinates(l)),LightmapTextureManager.getSkyLightCoordinates(l));
    }
    private static void add(Matrix4f pose,Vec3d p,Vec3d cam,float wound,float solid,float thick){
        LINE.add(pose,(float)(p.x-cam.x),(float)(p.y-cam.y),(float)(p.z-cam.z),wound,solid,thick);
    }
    private static void lay(MinecraftClient mc,WorldRenderContext ctx,Vec3d lit,float gauge,float alpha,float turned){
        if(LINE.n<2)return;
        PEN.light=light(mc,lit);
        PEN.buffer=ctx.consumers().getBuffer(StoneFreeRenderer.threadLayer());
        LINE.gauge(gauge);
        StoneYarn.lay(LINE,PEN.high,PEN.pixel,PEN.screen,alpha,turned,PEN);
    }

    // ───────────────────────────── the thread ─────────────────────────────

    private static void thread(MinecraftClient mc,WorldRenderContext ctx,UUID id,Cast c,float delta,Vec3d cam,Matrix4f pose){
        float t=c.age(delta),loose=StoneSever.loose(c,t);
        boolean line=StoneSever.threaded(c,t),coils=c.caught()&&loose<1&&t<c.end()+1;
        if(!line&&!coils)return;
        var user=mc.world.getPlayerByUuid(id);
        var hand=c.hand!=null&&StoneSever.frames()-c.frame<=1?c.hand:null;
        var target=c.target<0?null:mc.world.getEntityById(c.target) instanceof LivingEntity l&&!l.isRemoved()?l:null;
        float tight=StoneSever.tight(c,t),wound=StoneSever.wound(c,t);
        Band band=target==null?null:BAND.set(mc,target,c.part,delta,hand,c.seed);
        // where the thread goes: the side of the one in its way that faces the hand, or the end of its reach
        Vec3d to,shift=Vec3d.ZERO;
        if(band!=null){
            to=band.at(0,tight,0);
            int asked=c.held?StoneFreeRules.LEG:StoneFreeRules.ARM;
            if(c.part!=asked){
                // (a guard made it the arm: its end goes up from where it flew to, over a moment)
                float k=StoneSever.turned(c,t);
                if(k<1){var was=ASKED.set(mc,target,asked,delta,hand,c.seed).at(0,tight,0);shift=was.subtract(to).multiply(1-k);to=to.add(shift);}
            }
            c.anchor=to;c.seen=StoneSever.frames();
        }else if(c.caught()&&c.anchor!=null)to=c.anchor;
        else if(user!=null&&hand!=null)to=StoneSever.free(mc,user,user.getLerpedPos(delta),hand,c.yaw);
        else return;
        // (2.241.0) knocked away by King Crimson's heavy blows: it runs out no further than the fists
        if(!c.caught()&&hand!=null)to=CrimsonHeavy.before(user,hand,to);
        boolean held=c.caught()&&loose<=0&&t<c.backAt();
        if(line&&hand!=null){
            float out=held?1:StoneSever.out(c,t);
            var tip=hand.lerp(to,out);c.tip=tip;
            var way=tip.subtract(hand);double far=way.length();
            if(far>.02){
                var side=new Vec3d(-way.z,0,way.x);
                side=side.lengthSquared()<1e-8?new Vec3d(1,0,0):side.normalize();
                int n=MathHelper.clamp((int)(far*4)+10,10,56);
                LINE.clear();
                for(int i=0;i<=n;i++){
                    float s=i/(float)n;
                    StoneSever.wave(c,t,s,(float)far,WAVE);
                    // (out of the fingers and onto the body it does not stand off its line; its free end runs to a point)
                    var p=hand.add(way.multiply(s)).add(side.multiply(WAVE[0])).add(0,WAVE[1],0);
                    add(pose,p,cam,0,1,held?1:Math.min(1,(1-s)/.1f));
                }
                float span=LINE.length();
                if(held&&band!=null&&wound>0){
                    // and on round them, as far as it has run
                    int m=(int)(StoneSever.TURNS*ROUND*wound)+1;
                    for(int k=1;k<=m;k++){
                        float s=wound*k/m;
                        add(pose,band.at(s,tight,0).add(shift),cam,1,1,wound<1?Math.min(1,(wound-s)/.05f):1);
                    }
                }
                // (its picture goes with the thread as it runs out: laid from where it ends, not from the hand)
                lay(mc,ctx,hand,GAUGE,1,1024-span);
            }
        }else c.tip=null;
        if(coils&&band!=null&&loose>0){
            // the coils sprung off: they open out, drop and are gone
            LINE.clear();
            int m=(int)(StoneSever.TURNS*ROUND);
            for(int k=0;k<=m;k++)add(pose,band.at(k/(float)m,tight,loose),cam,1,1,1);
            float gone=1-loose;
            lay(mc,ctx,to,GAUGE,gone*gone,0);
        }
        if(coils&&target!=null&&StoneSever.limbs(mc,target)>0){
            // the noose on the joint: laid turn by turn, drawn tight, and sprung off with the rest
            float laid=StoneSever.smooth((t-c.caughtAt-NOOSE_FROM)/.3f);
            var st=StoneSever.stump(target,c.part==StoneFreeRules.LEG?1:0,delta);
            c.joint=st.joint;
            if(laid>0){
                var axis=st.lower.transform(new Vector3f(0,1,0));var u=st.lower.transform(new Vector3f(1,0,0));var v=st.lower.transform(new Vector3f(0,0,1));
                float spring=loose*loose*(3-2*loose);
                float r=st.scale*(st.across/32f+.075f-.045f*tight)*(1+1.6f*spring);
                int m=(int)(NOOSE_TURNS*14*laid)+1;
                LINE.clear();
                for(int k=0;k<=m;k++){
                    float s=laid*k/m;double phi=2*Math.PI*NOOSE_TURNS*s+c.seed;
                    // (just below the cut, on the part that comes off)
                    float along=st.scale*(.035f+.05f*(s-.5f));
                    float cx=(float)Math.cos(phi)*r,cz=(float)Math.sin(phi)*r;
                    add(pose,st.joint.add(axis.x*along+u.x*cx+v.x*cz,axis.y*along+u.y*cx+v.y*cz-.3*loose*loose,axis.z*along+u.z*cx+v.z*cz),cam,1,1,laid<1?Math.min(1,(laid-s)/.08f):1);
                }
                float gone=1-loose;
                lay(mc,ctx,st.joint,1.25f,gone*gone,0);
            }
        }
    }

    // ───────────────────────────── the parts that are off ─────────────────────────────

    private static void pieces(MinecraftClient mc,WorldRenderContext ctx,Severed s,float delta,Vec3d cam,Matrix4f pose){
        var e=mc.world.getEntityById(s.id) instanceof LivingEntity l?l:null;
        if(e==null)return;
        for(int p=0;p<2;p++){
            var piece=s.pieces[p];
            if(piece==null||!where(s,p,delta,PLACE))continue;
            model(mc,ctx,e,piece,PLACE,cam);
        }
    }
    /** The piece itself: the body's own model of it, in its own skin. */
    private static void model(MinecraftClient mc,WorldRenderContext ctx,LivingEntity e,Piece piece,Place place,Vec3d cam){
        BipedEntityModel<?> model;Identifier skin;
        if(e instanceof TrainingDummyEntity){
            if(dummy==null)dummy=new TrainingDummyModel();
            model=dummy;skin=CelestialFall.id("textures/entity/training_dummy.png");
        }else if(mc.getEntityRenderDispatcher().getRenderer(e) instanceof LivingEntityRenderer<?,?> renderer&&renderer.getModel() instanceof BipedEntityModel<?> biped){
            model=biped;skin=mc.getEntityRenderDispatcher().getRenderer(e).getTexture(e);
        }else return;
        boolean arm=piece.part==0;
        ModelPart limb=arm?model.rightArm:model.rightLeg,over=model instanceof PlayerEntityModel<?> pm?(arm?pm.rightSleeve:pm.rightPants):null;
        String joint=arm?"elbow":"knee";
        var matrices=ctx.matrixStack();
        matrices.push();
        matrices.translate(place.at.x-cam.x,place.at.y-cam.y,place.at.z-cam.z);
        matrices.multiply(place.turn);
        matrices.scale(piece.scale,piece.scale,piece.scale);
        matrices.translate(-piece.aside/16f,-piece.middle/16f,0);
        VertexConsumerProvider consumers=ctx.consumers();
        var buffer=consumers.getBuffer(RenderLayer.getEntityTranslucent(skin));
        int light=WorldRenderer.getLightmapCoordinates(mc.world,BlockPos.ofFloored(place.at.x,place.at.y+.2,place.at.z));
        for(var part:new ModelPart[]{limb,over}){
            if(part==null)continue;
            // (below the joint where the model has one, else the limb whole; as it is made, not as the body last held it)
            ModelPart drawn=part.hasChild(joint)?part.getChild(joint):part;
            var kept=drawn.getTransform();boolean shown=drawn.visible;
            drawn.setTransform(ModelTransform.NONE);drawn.visible=true;
            drawn.render(matrices,buffer,light,OverlayTexture.DEFAULT_UV,1,1,1,place.alpha);
            drawn.setTransform(kept);drawn.visible=shown;
        }
        matrices.pop();
    }
}
