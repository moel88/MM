package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.combat.MotionClips;
import dev.sangwoo.celestialfall.combat.MotionPose;
import java.util.ArrayList;
import java.util.List;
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
 * <li>a clone that is gone, crumbling where it stood in blocks two of its pixels wide, his crimson at their edges.
 * </ul>
 * What is see-through or crumbles is drawn into a picture of its own with the depth of the world (so what stands before it
 * hides it), and that laid on the screen as one ({@code shaders/core/crimson_lay}). Under a shader pack's mod (Iris,
 * Oculus), whose bodies cannot be drawn so, its user sees themselves solid, and a clone is simply gone.
 */
public final class CrimsonBodies {
    /** How solid its user sees themselves in it; how long they take to go so (seconds) and to be solid again. */
    static final float SEEN=.42f,CLEARS=.24f;static final float SOLID=.28f;
    /** How far into the violet of the space they are drawn (0 to 1). */
    private static final float DUSK=.55f;
    private static ShaderProgram lay;private static SimpleFramebuffer picture;private static StandAuraLayer.Masks masks;
    private static Boolean able;private static boolean failed;
    /** This frame: the see-through stand beside its user (CrimsonPresence has placed it). */
    private static CrimsonPuppet beside;
    /** The body now drawn as a clone (its renderer's hooks for the real one stand aside, CloneClient.doubling), and its limbs. */
    private static Entity drawing;private static MotionPose pose;
    private CrimsonBodies(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("crimson_lay"),VertexFormats.POSITION_TEXTURE,p->lay=p));
        // (after the stands, StandPresence: a stand beside its user is placed by then, everyone else is drawn)
        WorldRenderEvents.AFTER_ENTITIES.register(CrimsonBodies::render);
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

    private static void render(WorldRenderContext c){
        var mc=MinecraftClient.getInstance();var stand=beside;beside=null;
        if(mc.world==null||mc.player==null||c.consumers()==null)return;
        var o=CrimsonClone.own();
        if(o==null&&CrimsonClone.GONE.isEmpty())return;
        float delta=c.tickDelta();
        // those whole: drawn as anyone is
        if(o!=null&&!o.over())whole(mc,c,mc.player,o.clone(delta),o.yaw,o.stand,CrimsonClone.stand(o,delta),CrimsonClone.standYaw(o,delta),delta);
        for(var g:CrimsonClone.GONE)if(g.struck&&g.left(delta)>0&&mc.world.getEntityById(g.entity) instanceof PlayerEntity p&&p.getUuid().equals(g.user))
            whole(mc,c,p,g.at,g.yaw,g.stand,g.standAt,g.standYaw,delta);
        if(!able())return;
        // all there is so far on the screen, its depth too
        if(c.consumers() instanceof VertexConsumerProvider.Immediate i)i.draw();
        for(var g:CrimsonClone.GONE)if(!g.struck&&g.left(delta)>0&&mc.world.getEntityById(g.entity) instanceof PlayerEntity p&&p.getUuid().equals(g.user))
            laid(mc,c,g.at,g.yaw,1,g.left(delta),0,()->{
                body(mc,c,p,g.at,g.yaw,delta,masks);
                if(g.stand!=null)puppet(mc,c,g.stand,g.standAt,g.standYaw,delta,masks);
            });
        if(o!=null&&lays(o)){
            float t=o.age(delta),k=solid(o,t);boolean third=c.camera().isThirdPerson();
            if(third||stand!=null)laid(mc,c,mc.player.getLerpedPos(delta),0,k,1,DUSK*(1-k)/(1-SEEN),()->{
                if(third)StandAuraLayer.body(mc,c,mc.player,1,delta,masks);
                if(stand!=null)puppet(mc,c,stand,stand.getPos(),stand.getYaw(),delta,masks);
            });
        }
    }

    // ───────────────────────────── the clone ─────────────────────────────

    private static void whole(MinecraftClient mc,WorldRenderContext c,PlayerEntity p,Vec3d at,float yaw,CrimsonPuppet stand,Vec3d standAt,float standYaw,float delta){
        if(c.frustum()!=null&&!c.frustum().isVisible(new Box(at,at).expand(3)))return;
        body(mc,c,p,at,yaw,delta,c.consumers());
        if(stand!=null)puppet(mc,c,stand,standAt,standYaw,delta,c.consumers());
    }
    /** {@code p} again, standing at rest at {@code at} (no name, no shadow, no fire: the game's own renderer of theirs alone). */
    private static void body(MinecraftClient mc,WorldRenderContext c,PlayerEntity p,Vec3d at,float yaw,float delta,VertexConsumerProvider into){
        var dispatcher=mc.getEntityRenderDispatcher();var renderer=dispatcher.getRenderer(p);var cam=c.camera().getPos();var m=c.matrixStack();
        float by=p.bodyYaw,pby=p.prevBodyYaw,hy=p.headYaw,phy=p.prevHeadYaw,y=p.getYaw(),py=p.prevYaw,pt=p.getPitch(),ppt=p.prevPitch,swing=p.handSwingProgress,last=p.lastHandSwingProgress;int hurt=p.hurtTime;
        p.bodyYaw=p.prevBodyYaw=yaw;p.headYaw=p.prevHeadYaw=yaw;p.setYaw(yaw);p.prevYaw=yaw;p.setPitch(0);p.prevPitch=0;p.hurtTime=0;p.handSwingProgress=p.lastHandSwingProgress=0;
        drawing=p;pose=MotionClips.locomotion(0,0,1,0,0,0,StandRush.ticks+delta);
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

    /** Draws what {@code bodies} draws into a picture of its own behind what stands before it, and lays that on the screen: as solid as {@code solid}, {@code left} of it there, so far into the violet as {@code dusk}. */
    private static void laid(MinecraftClient mc,WorldRenderContext c,Vec3d feet,float yaw,float solid,float left,float dusk,Runnable bodies){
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
            double r=Math.toRadians(yaw);set("Turn",(float)Math.cos(r),(float)Math.sin(r));set("Look",solid,left,dusk);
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
}
