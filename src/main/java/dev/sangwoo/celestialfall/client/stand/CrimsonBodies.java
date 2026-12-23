package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.CombatClient;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * The bodies of King Crimson's Y (2.236.0; CrimsonClone knows when and where):
 * <ul>
 * <li>its user as they see themselves in the time they erased, and their stand beside them: evenly see-through (user:
 * "본체는 투명인 상태에서"), solid again as they come out of it;
 * <li>their clone: they themselves again, drawn where they pressed Y as one who stands there at rest, its stand at rest by
 * it: whole, on their own screen as long as it stands (everyone else sees the real one stand there), and on the screen of
 * the one who struck it until the painting has closed over it;
 * <li>a clone that is gone, crumbling where it stood in blocks two of its pixels wide, his crimson at their edges;
 * <li>(2.237.0, user request: "사전자는 피한다는 느낌으로 움직일때 잔상이 조금 생기게 하고") a few of themselves in his crimson behind them as they
 * go through it, each as they were there, crumbling half a second later ({@link #TRAILS}): more of them on a dash.
 * </ul>
 * What is see-through or crumbles is drawn into a picture of its own with the depth of the world (so what stands before it
 * hides it), and that laid on the screen as one ({@code shaders/core/crimson_lay}). Under a shader pack's mod (Iris,
 * Oculus), whose bodies cannot be drawn so, its user sees themselves solid, and a clone is simply gone.
 */
public final class CrimsonBodies {
    /** How solid its user sees themselves in it; how long they take to go so (seconds) and to be solid again. */
    static final float SEEN=.57f,CLEARS=.24f;static final float SOLID=.28f;
    /**
     * How near a clone the camera may come before it is not all there (blocks from its middle: none of it within INSIDE,
     * all of it from OUTSIDE on, built up of its blocks between): its user's own eyes are in its head as it is left behind,
     * and nothing but the inside of its face was on their screen till they had walked out of it (the first look at it).
     */
    static final double INSIDE=.62,OUTSIDE=1.3;
    /** How far into the violet of the space they are drawn (0 to 1). */
    private static final float DUSK=.55f;
    private static ShaderProgram lay;private static SimpleFramebuffer picture;private static StandAuraLayer.Masks masks;
    private static Boolean able;private static boolean failed;
    /** This frame: the see-through stand beside its user (CrimsonPresence has placed it). */
    private static CrimsonPuppet beside;
    /** The body now drawn as a clone (its renderer's hooks for the real one stand aside, CloneClient.doubling), and its limbs. */
    private static Entity drawing;private static MotionPose pose;
    /**
     * (2.237.0) One of themselves left behind: where and how they stood as they went by there, {@code born} on the client's
     * clock (ticks, StandRush.ticks and how far into the next).
     */
    record Trail(Vec3d at,float yaw,float head,float pitch,MotionPose pose,double born){}
    static final List<Trail> TRAILS=new ArrayList<>();
    /** How far apart they are left (blocks), on a dash; how many at the most; how long each is there (seconds); how near their own body none is seen yet, and over how much more it comes. */
    static final double SPACED=1.05,SPACED_DASH=.72,CLOSE=.42,CLEARER=.5;static final int LEFT=4;static final float LASTS=.5f;
    /** Slower than this (blocks a tick) they leave none: they walk, they do not dodge. How solid one is. */
    static final double WALKS=.12;static final float FAINT=.68f;
    /** Where they were a tick ago (null: not known), and how far they have gone since the last one. */
    private static Vec3d was;private static double gone;
    private CrimsonBodies(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("crimson_lay"),VertexFormats.POSITION_TEXTURE,p->lay=p));
        // (after the stands, StandPresence: a stand beside its user is placed by then, everyone else is drawn)
        WorldRenderEvents.AFTER_ENTITIES.register(CrimsonBodies::render);
        // (after StandRush's own: its clock has gone on by then)
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonBodies::tick);
    }
    private static boolean able(){
        if(able==null){var l=FabricLoader.getInstance();able=!l.isModLoaded("iris")&&!l.isModLoaded("oculus");}
        return able&&!failed&&lay!=null;
    }
    /** Whether its user is drawn here, see-through or on their way to or from it (not by the game: CrimsonClone.hides). */
    static boolean lays(CrimsonClone.Erased o){return able()&&(!o.over()||o.age(MinecraftClient.getInstance().getTickDelta())<o.overAt+SOLID);}
    /** How solid they are {@code t} seconds after Y was pressed. */
    static float solid(CrimsonClone.Erased o,float t){
        float k=1-CrimsonPunch.smooth(t/CLEARS);if(o.over())k=Math.max(k,CrimsonPunch.smooth((t-o.overAt)/SOLID));
        return SEEN+(1-SEEN)*k;
    }
    /** The stand of a hidden user, placed for this frame (CrimsonPresence.render): drawn here if it is the local player's. */
    static void stand(PlayerEntity p,CrimsonPuppet puppet,Vec3d at){if(p==MinecraftClient.getInstance().player)beside=puppet;}
    /** Whether {@code e} is being drawn as a clone now, and its limbs then. */
    public static boolean drawing(Entity e){return drawing!=null&&drawing==e;}
    public static MotionPose pose(Entity e){return drawing(e)?pose:null;}

    /** How much of a body standing at {@code at} is drawn for a camera at {@code eye} (0 to 1). */
    static float there(Vec3d eye,Vec3d at){
        return CrimsonPunch.smooth((float)((out(eye,at)-INSIDE)/(OUTSIDE-INSIDE)));
    }
    /** How far a camera at {@code eye} is from the middle of a body standing at {@code at}, to any side (above its head or under its feet it is out of it as well). */
    private static double out(Vec3d eye,Vec3d at){
        double up=Math.max(0,Math.max(at.y-.1-eye.y,eye.y-at.y-2));
        return Math.sqrt((eye.x-at.x)*(eye.x-at.x)+(eye.z-at.z)*(eye.z-at.z)+up*up);
    }

    private static void render(WorldRenderContext c){
        var mc=MinecraftClient.getInstance();var stand=beside;beside=null;
        if(mc.world==null||mc.player==null||c.consumers()==null)return;
        var o=CrimsonClone.own();
        if(o==null&&CrimsonClone.GONE.isEmpty()&&TRAILS.isEmpty())return;
        float delta=c.tickDelta();var eye=c.camera().getPos();
        // those whole: drawn as anyone is (its user's own clone but for what of it their eyes are in)
        boolean mine=o!=null&&!o.over();Vec3d at=mine?o.clone(delta):null,standAt=mine?CrimsonClone.stand(o,delta):null;
        float body=mine?there(eye,at):0,its=mine&&o.stand!=null?there(eye,standAt):0,all=able()?1:.5f;
        if(mine)whole(mc,c,body<all?null:mc.player,at,o.yaw,its<all?null:o.stand,standAt,CrimsonClone.standYaw(o,delta),delta);
        for(var g:CrimsonClone.GONE)if(g.struck&&g.left(delta)>0&&mc.world.getEntityById(g.entity) instanceof PlayerEntity p&&p.getUuid().equals(g.user))
            whole(mc,c,p,g.at,g.yaw,g.stand,g.standAt,g.standYaw,delta);
        if(!able())return;
        // all there is so far on the screen, its depth too
        if(c.consumers() instanceof VertexConsumerProvider.Immediate i)i.draw();
        if(body>0&&body<1)laid(mc,c,at,o.yaw,1,body,0,0,()->body(mc,c,mc.player,at,o.yaw,delta,masks));
        if(its>0&&its<1)laid(mc,c,standAt,o.yaw,1,its,0,0,()->puppet(mc,c,o.stand,standAt,CrimsonClone.standYaw(o,delta),delta,masks));
        for(var g:CrimsonClone.GONE)if(!g.struck&&g.left(delta)>0&&there(eye,g.at)>0&&mc.world.getEntityById(g.entity) instanceof PlayerEntity p&&p.getUuid().equals(g.user))
            laid(mc,c,g.at,g.yaw,1,Math.min(g.left(delta),there(eye,g.at)),0,0,()->{
                body(mc,c,p,g.at,g.yaw,delta,masks);
                if(g.stand!=null)puppet(mc,c,g.stand,g.standAt,g.standYaw,delta,masks);
            });
        if(o!=null&&!TRAILS.isEmpty())trails(mc,c,eye,delta);
        if(o!=null&&lays(o)){
            float t=o.age(delta),k=solid(o,t);boolean third=c.camera().isThirdPerson();
            if(third||stand!=null)laid(mc,c,mc.player.getLerpedPos(delta),0,k,1,DUSK*(1-k)/(1-SEEN),0,()->{
                if(third)StandAuraLayer.body(mc,c,mc.player,1,delta,masks);
                if(stand!=null)puppet(mc,c,stand,stand.getPos(),stand.getYaw(),delta,masks);
            });
        }
    }

    // ───────────────────────────── what they leave behind as they go ─────────────────────────────

    private static void tick(MinecraftClient mc){
        if(mc.isPaused())return;
        TRAILS.removeIf(t->StandRush.ticks-t.born>LASTS*20+1);
        var p=mc.player;var before=was;
        if(p==null||mc.world==null){was=null;TRAILS.clear();return;}
        was=p.getPos();
        var o=CrimsonClone.own();
        if(o==null){TRAILS.clear();gone=0;return;}
        double far=before==null?0:was.distanceTo(before);
        // (not before the space is there, nor for being put somewhere else)
        if(!CrimsonClone.localAway()||far<WALKS||far>3||o.age(0)<CrimsonVoid.SNAP){gone=Math.min(gone,SPACED_DASH);return;}
        double spaced=far>CrimsonRush.DASHING?SPACED_DASH:SPACED,next=Math.max(0,spaced-gone);
        for(;next<=far;next+=spaced){
            // as they are drawn there this tick, that far into it
            float f=(float)(next/far);
            TRAILS.add(new Trail(before.lerp(was,f),MathHelper.lerpAngleDegrees(f,p.prevBodyYaw,p.bodyYaw),MathHelper.lerpAngleDegrees(f,p.prevHeadYaw,p.headYaw),
                MathHelper.lerp(f,p.prevPitch,p.getPitch()),CombatClient.pose(p,f),StandRush.ticks+f));
        }
        gone=far-(next-spaced);
        while(TRAILS.size()>LEFT)TRAILS.remove(0);
    }
    /** How long ago one was left (seconds; less than 0: they are not there yet). */
    static float age(Trail t,float delta){return (float)((StandRush.ticks-t.born+Math.max(0,Math.min(1,delta)))/20);}
    /** How much of one is left {@code age} seconds after it was. */
    static float left(float age){return 1-CrimsonPunch.smooth((age/LASTS-.28f)/.72f);}
    /** How clear one is that stands {@code off} blocks from their body: none of it on their body itself. */
    static float clear(double off){return CrimsonPunch.smooth((float)((off-CLOSE)/CLEARER));}
    /** How much of that of one between the camera and them (BEFORE of it right before them; all of it a way to the side, or beyond them): running from the camera they are not to be hidden behind themselves. */
    static float aside(Vec3d eye,Vec3d at,Vec3d now){
        Vec3d a=at.add(0,.9,0).subtract(eye),b=now.add(0,.9,0).subtract(eye);double la=a.length(),lb=b.length();if(la>=lb||la<1e-3)return 1;
        double off=Math.toDegrees(Math.acos(MathHelper.clamp(a.dotProduct(b)/(la*lb),-1,1)));
        return BEFORE+(1-BEFORE)*CrimsonPunch.smooth((float)((off-5)/13));
    }
    static final float BEFORE=.3f;
    /** How much of one shows this near the camera (none within NEAR blocks of it, all of it from FAR on): out of their own eyes one they have just left, or dash back through, is no more than red plates across the screen. */
    static float off(Vec3d eye,Vec3d at){return CrimsonPunch.smooth((float)((out(eye,at)-NEAR)/(FAR-NEAR)));}
    static final float NEAR=1.1f,FAR=2.4f;
    private static void trails(MinecraftClient mc,WorldRenderContext c,Vec3d eye,float delta){
        var p=mc.player;var now=p.getLerpedPos(delta);
        var all=new ArrayList<>(TRAILS);all.sort(java.util.Comparator.comparingDouble(t->-t.at.squaredDistanceTo(eye)));
        for(var t:all){
            float age=age(t,delta);if(age<0||age>=LASTS)continue;
            float shows=clear(t.at.distanceTo(now))*aside(eye,t.at,now)*off(eye,t.at),left=left(age);if(shows<=.01f||left<=0)continue;
            laid(mc,c,t.at,t.yaw,FAINT*shows,left,0,.35f+.65f*(1-age/LASTS),()->body(mc,c,p,t.at,t.yaw,t.head,t.pitch,t.pose,delta,masks));
        }
    }

    // ───────────────────────────── the clone ─────────────────────────────

    private static void whole(MinecraftClient mc,WorldRenderContext c,PlayerEntity p,Vec3d at,float yaw,CrimsonPuppet stand,Vec3d standAt,float standYaw,float delta){
        if(c.frustum()!=null&&!c.frustum().isVisible(new Box(at,at).expand(3)))return;
        if(p!=null)body(mc,c,p,at,yaw,delta,c.consumers());
        if(stand!=null)puppet(mc,c,stand,standAt,standYaw,delta,c.consumers());
    }
    /** {@code p} again, standing at rest at {@code at} (no name, no shadow, no fire: the game's own renderer of theirs alone). */
    private static void body(MinecraftClient mc,WorldRenderContext c,PlayerEntity p,Vec3d at,float yaw,float delta,VertexConsumerProvider into){
        body(mc,c,p,at,yaw,yaw,0,MotionClips.locomotion(0,0,1,0,0,0,StandRush.ticks+delta),delta,into);
    }
    /** ... or as {@code limbs} has them, their head turned {@code head} and {@code pitch}. */
    private static void body(MinecraftClient mc,WorldRenderContext c,PlayerEntity p,Vec3d at,float yaw,float head,float pitch,MotionPose limbs,float delta,VertexConsumerProvider into){
        var dispatcher=mc.getEntityRenderDispatcher();var renderer=dispatcher.getRenderer(p);var cam=c.camera().getPos();var m=c.matrixStack();
        float by=p.bodyYaw,pby=p.prevBodyYaw,hy=p.headYaw,phy=p.prevHeadYaw,y=p.getYaw(),py=p.prevYaw,pt=p.getPitch(),ppt=p.prevPitch,swing=p.handSwingProgress,last=p.lastHandSwingProgress;int hurt=p.hurtTime;
        p.bodyYaw=p.prevBodyYaw=yaw;p.headYaw=p.prevHeadYaw=head;p.setYaw(yaw);p.prevYaw=yaw;p.setPitch(pitch);p.prevPitch=pitch;p.hurtTime=0;p.handSwingProgress=p.lastHandSwingProgress=0;
        drawing=p;pose=limbs;
        if(masks!=null)masks.alpha=1;
        m.push();m.translate(at.x-cam.x,at.y-cam.y,at.z-cam.z);
        try{renderer.render(p,yaw,delta,m,into,CrimsonVoid.light(p,net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(mc.world,net.minecraft.util.math.BlockPos.ofFloored(at.x,at.y+1.2,at.z))));}
        finally{
            m.pop();drawing=null;pose=null;
            p.bodyYaw=by;p.prevBodyYaw=pby;p.headYaw=hy;p.prevHeadYaw=phy;p.setYaw(y);p.prevYaw=py;p.setPitch(pt);p.prevPitch=ppt;p.hurtTime=hurt;p.handSwingProgress=swing;p.lastHandSwingProgress=last;
        }
    }
    private static void puppet(MinecraftClient mc,WorldRenderContext c,CrimsonPuppet puppet,Vec3d at,float yaw,float delta,VertexConsumerProvider into){
        var dispatcher=mc.getEntityRenderDispatcher();var cam=c.camera().getPos();var m=c.matrixStack();
        puppet.place(at,yaw);if(masks!=null)masks.alpha=1;
        m.push();m.translate(at.x-cam.x,at.y-cam.y,at.z-cam.z);
        try{dispatcher.getRenderer(puppet).render(puppet,yaw,delta,m,into,dispatcher.getLight(puppet,delta));}finally{m.pop();}
    }

    // ───────────────────────────── a picture of their own ─────────────────────────────

    /** Draws what {@code bodies} draws into a picture of its own behind what stands before it, and lays that on the screen: as solid as {@code solid}, {@code left} of it there, so far into the violet as {@code dusk}; {@code trail}: one they left behind as they went, how bright its crimson is (0: none of those). */
    private static void laid(MinecraftClient mc,WorldRenderContext c,Vec3d feet,float yaw,float solid,float left,float dusk,float trail,Runnable bodies){
        var main=mc.getFramebuffer();int w=main.textureWidth,h=main.textureHeight;if(w<=0||h<=0)return;
        if(masks==null)masks=new StandAuraLayer.Masks(VertexConsumerProvider.immediate(new BufferBuilder(4096)));
        float[] clear=new float[4];GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE,clear);
        boolean depthTest=GL11.glIsEnabled(GL11.GL_DEPTH_TEST),blend=GL11.glIsEnabled(GL11.GL_BLEND),cull=GL11.glIsEnabled(GL11.GL_CULL_FACE),depthMask=GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        int depthFunc=GL11.glGetInteger(GL11.GL_DEPTH_FUNC),srcRgb=GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB),dstRgb=GL11.glGetInteger(GL14.GL_BLEND_DST_RGB),srcA=GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA),dstA=GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        int bound=GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try{
            if(picture==null)picture=new SimpleFramebuffer(w,h,true,MinecraftClient.IS_SYSTEM_MAC);
            else if(picture.textureWidth!=w||picture.textureHeight!=h)picture.resize(w,h,MinecraftClient.IS_SYSTEM_MAC);
            picture.copyDepthFrom(main);picture.beginWrite(true);
            RenderSystem.clearColor(0,0,0,0);RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,MinecraftClient.IS_SYSTEM_MAC);
            bodies.run();masks.inner.draw();
            main.beginWrite(true);
            var v=c.camera().getPos();
            var inv=lay.getUniform("Inv");if(inv!=null)inv.set(new Matrix4f(c.projectionMatrix()).mul(c.matrixStack().peek().getPositionMatrix()).invert());
            set("ScreenSize",w,h);set("Feet",(float)(feet.x-v.x),(float)(feet.y-v.y),(float)(feet.z-v.z));
            double r=Math.toRadians(yaw);set("Turn",(float)Math.cos(r),(float)Math.sin(r));set("Look",solid,left,dusk);set("Trail",trail);
            RenderSystem.setShader(()->lay);RenderSystem.setShaderTexture(0,picture.getColorAttachment());RenderSystem.setShaderTexture(1,picture.getDepthAttachment());RenderSystem.setShaderColor(1,1,1,1);
            // (over what is behind them; a body see-through leaves no depth, one solid or crumbling does)
            RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(solid>.95f);RenderSystem.disableCull();RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
            var b=Tessellator.getInstance().getBuffer();b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
            b.vertex(-1,-1,0).texture(0,0).next();b.vertex(1,-1,0).texture(1,0).next();b.vertex(1,1,0).texture(1,1).next();b.vertex(-1,1,0).texture(0,1).next();
            BufferRenderer.drawWithGlobalProgram(b.end());
        }catch(Exception|LinkageError e){
            failed=true;CelestialFall.LOGGER.error("King Crimson's user sees themselves solid in the time they erased from now on, after a graphics error",e);
        }finally{
            RenderSystem.clearColor(clear[0],clear[1],clear[2],clear[3]);
            if(bound==main.fbo)main.beginWrite(true);else GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER,bound);
            if(depthTest)RenderSystem.enableDepthTest();else RenderSystem.disableDepthTest();
            RenderSystem.depthFunc(depthFunc);RenderSystem.depthMask(depthMask);
            if(blend)RenderSystem.enableBlend();else RenderSystem.disableBlend();
            RenderSystem.blendFuncSeparate(srcRgb,dstRgb,srcA,dstA);
            if(cull)RenderSystem.enableCull();else RenderSystem.disableCull();
        }
    }
    private static void set(String name,float... v){
        var u=lay.getUniform(name);if(u==null)return;
        switch(v.length){case 1->u.set(v[0]);case 2->u.set(v[0],v[1]);default->u.set(v[0],v[1],v[2]);}
    }
    public static void release(){
        if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(CrimsonBodies::release);return;}
        if(picture!=null)picture.delete();picture=null;failed=false;
    }
    /** For the checks: how many of themselves are behind them now. */
    public static int trailing(){return TRAILS.size();}
}
