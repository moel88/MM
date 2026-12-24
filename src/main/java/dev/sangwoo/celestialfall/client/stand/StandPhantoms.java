package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/**
 * (2.232.0, for King Crimson: "이제 킹크림슨에게 생기를 넣자") Phantoms of a stand's body: it as it stands in a moment that
 * is not now, what Epitaph shows of the moment to come or what is left of the time erased. A phantom is the whole body in
 * three tones of one colour with its eyes shining, seen through; it does not fade: it stands as blocks a unit wide, more
 * and more of them as it comes and fewer as it goes, the ones about to go glowing (the shader stand_phantom). They are
 * drawn with their own depth into a picture of their own, so nothing of a phantom is seen through itself and of two of
 * them the nearer hides the other, and that picture is laid over the finished bodies of the world, what is nearer than a
 * phantom hiding it, a fine bright line along every edge and their red light glowing close round them (stand_phantom_lay):
 * a row of them reads one by one. No depth is
 * left on the screen (the auras are drawn against that: {@link StandAfterimage}). With a shader pack, or post-processing
 * off, they are drawn plainly instead, as the stands' afterimages are.
 */
public final class StandPhantoms {
    /** How solid a plainly drawn one is. */
    private static final float PLAIN=.5f;
    /** How far round them their light reaches (blocks), and on the screen at the most (a share of its height). */
    private static final float GLOW=.12f,WIDEST=.06f;
    /** This frame's, by their body's texture. */
    private static final Map<Identifier,BufferBuilder> FIGURES=new LinkedHashMap<>();
    private static ShaderProgram body,lay;private static SimpleFramebuffer picture;private static boolean failed;
    /** For the capture tools: how many the last frame drew. */
    public static int drawnLast;private static int drawn;
    /** How far the nearest of this frame's is (blocks), and the box round them all as the camera sees them (from x, y, z to x, y, z). */
    private static float nearest;private static final float[] BOX=new float[6];
    private StandPhantoms(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->{
            c.register(CelestialFall.id("stand_phantom"),VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,s->body=s);
            c.register(CelestialFall.id("stand_phantom_lay"),VertexFormats.POSITION_TEXTURE,s->lay=s);
        });
        WorldRenderEvents.START.register(c->{for(var b:FIGURES.values())if(b.isBuilding())b.end().release();drawn=0;nearest=Float.MAX_VALUE;java.util.Arrays.fill(BOX,0,3,Float.MAX_VALUE);java.util.Arrays.fill(BOX,3,6,-Float.MAX_VALUE);});
    }
    /** Whether they are drawn their own way (as the auras are). */
    private static boolean available(){return !failed&&body!=null&&lay!=null&&StandAuraLayer.available();}
    /**
     * A phantom of the body {@code m}, skinned as it stands there, in {@code texture}: of the colour given, {@code there}
     * of it (0 none to 1 all of it). None while a body is drawn into the auras' masks.
     */
    static void add(VertexConsumerProvider buffers,GoldExperienceMesh m,Identifier texture,int overlay,float red,float green,float blue,float there){
        if(there<.01f||StandAuraLayer.masking)return;
        drawn++;
        if(!available()){m.draw(buffers.getBuffer(StandAfterimage.of(texture,true)),LightmapTextureManager.MAX_LIGHT_COORDINATE,overlay,red,green,blue,PLAIN*there,false,1,1);return;}
        var out=FIGURES.computeIfAbsent(texture,t->new BufferBuilder(1<<20));
        if(!out.isBuilding())out.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
        m.drawPhantom(out,red,green,blue,Math.min(1,there));
        for(int v=0;v<m.vertices();v++){
            float x=m.x(v),y=m.y(v),z=m.z(v);nearest=Math.min(nearest,-z);
            BOX[0]=Math.min(BOX[0],x);BOX[1]=Math.min(BOX[1],y);BOX[2]=Math.min(BOX[2],z);BOX[3]=Math.max(BOX[3],x);BOX[4]=Math.max(BOX[4],y);BOX[5]=Math.max(BOX[5],z);
        }
    }
    /**
     * This frame's phantoms over what is on the screen. (2.241.0) Called once every body that has some has been drawn, the
     * statues with the entities and their users' stands after them (StandPresence.render), before the auras are laid round
     * them: it was done as the entities were through, so those of a stand beside its user had none.
     */
    static void lay(WorldRenderContext c){
        drawnLast=drawn;
        if(FIGURES.values().stream().noneMatch(BufferBuilder::isBuilding))return;
        var mc=MinecraftClient.getInstance();var main=mc.getFramebuffer();int w=main.textureWidth,h=main.textureHeight;
        // (whatever of the bodies is still waiting is drawn first: the phantoms are laid over them)
        if(c.consumers() instanceof VertexConsumerProvider.Immediate im)im.drawCurrentLayer();
        try{
            if(picture==null)picture=new SimpleFramebuffer(w,h,true,MinecraftClient.IS_SYSTEM_MAC);
            else if(picture.textureWidth!=w||picture.textureHeight!=h)picture.resize(w,h,MinecraftClient.IS_SYSTEM_MAC);
            picture.setClearColor(0,0,0,0);picture.clear(MinecraftClient.IS_SYSTEM_MAC);picture.beginWrite(true);
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.colorMask(true,true,true,true);RenderSystem.enableCull();RenderSystem.disableBlend();
            for(var figure:FIGURES.entrySet()){
                if(!figure.getValue().isBuilding())continue;
                RenderSystem.setShader(()->body);RenderSystem.setShaderTexture(0,figure.getKey());
                BufferRenderer.drawWithGlobalProgram(figure.getValue().end());
            }
            main.beginWrite(true);
            RenderSystem.depthMask(false);RenderSystem.disableCull();RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(()->lay);RenderSystem.setShaderTexture(0,picture.getColorAttachment());RenderSystem.setShaderTexture(1,picture.getDepthAttachment());
            float[] lens=lens(.05f,mc.gameRenderer.getFarPlaneDistance());
            float pixel=2f/(h*Math.max(.05f,Math.abs(c.projectionMatrix().m11())));
            var u=lay.getUniform("Lens");if(u!=null)u.set(lens[0],lens[1],pixel);
            float reach=Math.min(WIDEST*h,GLOW/(Math.max(.3f,nearest)*pixel));
            u=lay.getUniform("Glow");if(u!=null)u.set(GLOW,reach);
            // (laid only where they are, their glow round them)
            float[] at=frame(BOX,c.projectionMatrix(),2*(reach+2)/w,2*(reach+2)/h);
            var t=Tessellator.getInstance().getBuffer();t.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
            t.vertex(at[0],at[1],0).texture(0,0).next();t.vertex(at[2],at[1],0).texture(1,0).next();t.vertex(at[2],at[3],0).texture(1,1).next();t.vertex(at[0],at[3],0).texture(0,1).next();
            BufferRenderer.drawWithGlobalProgram(t.end());
        }catch(Exception|LinkageError e){
            failed=true;CelestialFall.LOGGER.error("Stands' phantoms are drawn plainly after a graphics error",e);
        }finally{
            for(var b:FIGURES.values())if(b.isBuilding())b.end().release();
            main.beginWrite(true);
            RenderSystem.setShaderTexture(1,0);
            RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();RenderSystem.enableDepthTest();RenderSystem.depthMask(true);RenderSystem.enableCull();
        }
    }
    /**
     * Where on the screen (from x, y to x, y: -1 to 1) a box the camera sees ({@code box}: from x, y, z to x, y, z) can be,
     * and {@code wide}, {@code high} round it: all of the screen, should some of it be beside or behind the camera.
     */
    static float[] frame(float[] box,org.joml.Matrix4f projection,float wide,float high){
        float[] at={1,1,-1,-1};var p=new org.joml.Vector4f();
        for(int i=0;i<8;i++){
            projection.transform(p.set(box[(i&1)*3],box[1+(i>>1&1)*3],box[2+(i>>2&1)*3],1));
            if(p.w<.05f)return new float[]{-1,-1,1,1};
            at[0]=Math.min(at[0],p.x/p.w-wide);at[1]=Math.min(at[1],p.y/p.w-high);at[2]=Math.max(at[2],p.x/p.w+wide);at[3]=Math.max(at[3],p.y/p.w+high);
        }
        for(int i=0;i<4;i++)at[i]=Math.max(-1,Math.min(1,at[i]));
        return at;
    }
    /** What says how far a depth is, for a view from {@code near} to {@code far} blocks: far = b / (2 depth - 1 + a). */
    static float[] lens(float near,float far){return new float[]{-(far+near)/(far-near),-2*far*near/(far-near)};}
}
