package dev.sangwoo.celestialfall.client.vfx;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.ResourceTexture;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * Textured effects (2.167.0, user request: "지금 모든 캐릭터들 이펙트 규모가 너무 작고 퀄리티도 별로 안 좋은데 …",
 * then "내가 원하는건 너무 큰 이펙트가 아니고 퀄리티가 좋게 나오는거야"): effects drawn from painted shapes instead of flat
 * coloured polygons. Every shape in the atlas (tools/fx/make_fx_textures.py) carries its light (how hot each part of it
 * is: the colour comes from a palette, banded as cel shading is), the order it wears away in (tips and edges first, in
 * broken bits) and its ink (the dark edge drawn under it). One draws a shape as light (added), as ink (blended under
 * the light) or matte (a cel-shaded puff, blended), on four corners (any plane), facing the camera or stretched from a
 * tail to a head, with how far it has worn away and how hot it burns. The order a shape wears in is fixed on it
 * (noise that stays on the shape); a second noise drifts, shimmering in its light.
 *
 * <p>Order in the effect passes (KagenoRenderer): the blended pass of the textured effects (ink and matte) right after
 * the blended geometry, its light right after the added geometry. On the effect layer they are drawn through
 * {@link FxLayer#drawTex} (soft against the world, the layer's light); without it, straight on the screen.
 */
public final class FxTex {
    // (named here, not through CelestialFall: the tests read the table without the game's registries)
    public static final Identifier ATLAS=new Identifier("celestialfall","textures/effect/fx_atlas.png");
    public static final Identifier NOISE=new Identifier("celestialfall","textures/effect/fx_noise.png");
    public static final Identifier RAMP=new Identifier("celestialfall","textures/effect/fx_ramp.png");
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    /** Where each shape lies in the atlas (written with it). */
    static final String TABLE="/assets/celestialfall/effects/fx_atlas.json";
    /** The atlas's mip levels below its full size (each shape keeps four empty pixels round it: at an eighth, half of one). */
    static final int LEVELS=3;
    private static ShaderProgram shader;
    private static float time;
    private FxTex(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(new Identifier("celestialfall","fx_tex"),VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,s->shader=s));
    }

    /** The shapes in the atlas (each named as in its table). */
    public enum Shape {
        /** Impact bursts: spikes of uneven length round a disc, a hotter star inside and a hot heart; ink round them. */
        BURST_A("burst_a"),BURST_B("burst_b"),BURST_C("burst_c"),BURST_D("burst_d"),
        /** Shock rings: a sharp front at 0.8 of the shape's half (ring_b's at 0.76), light trailing in behind it; wear into arcs. */
        RING("ring"),RING_B("ring_b"),
        /** A soft wide ring of pressure at 0.66 of the half, light only. */
        RING_SOFT("ring_soft"),
        /** A ring of radial dashes (speed lines round an impact) from 0.42 to 0.97 of the half. */
        RING_LINES("ring_lines"),
        /** Cel-shaded puffs of smoke or dust (matte). */
        PUFF_A("puff_a"),PUFF_B("puff_b"),PUFF_C("puff_c"),
        /** A soft glow, and star glints (four long rays, four short). */
        GLOW("glow"),FLARE("flare"),FLARE_B("flare_b"),
        /** Long shapes, tail at the left (u 0) and head at the right (u 1): a strike's smear, lightning, streaks, a spark. */
        SMEAR("smear"),SMEAR_B("smear_b"),BOLT_A("bolt_a"),BOLT_B("bolt_b"),BOLT_C("bolt_c"),STREAK("streak"),STREAK_B("streak_b"),SPARK("spark");
        final String key;
        float u0,v0,u1,v1;
        /** Height over width. */
        float aspect=1;
        boolean known;
        Shape(String key){this.key=key;}
        public String key(){return key;}
        public float aspect(){return aspect;}
        public boolean known(){return known;}
    }
    /** The palettes (rows of the ramp, in the order the generator writes them). */
    public enum Palette {
        STAR("star"),STAR_SMOOTH("star_smooth"),GOLD("gold"),KAGENO("kageno"),ISOSANG("isosang"),XCHARA("xchara"),GUARD("guard"),INK("ink"),DUST("dust"),WHITE("white"),
        /** Pale lilac greys: dust and smoke drawn matte (light, not stone). */
        MIST("mist");
        final String key;
        Palette(String key){this.key=key;}
        public String key(){return key;}
    }
    /** How a shape is drawn: its light added; its ink (dark, under the light); matte (its tones inside its ink), blended. */
    public enum Mode {LIGHT,INK,MATTE}

    /**
     * How to paint a shape: its palette and mode, how strongly it shows (0..1), how far it has worn away (0 whole, 1
     * gone) and how wide the wearing edge is, how hot its light runs (1 as painted, above 1 hotter than white), a tint
     * (multiplied in) and its own seed (-1..1: where on the noise it lies, so no two look alike).
     */
    public record Paint(Palette palette,Mode mode,float alpha,float wear,float edge,float heat,int tint,float seed){
        public static Paint light(Palette palette,float alpha,float heat){return new Paint(palette,Mode.LIGHT,alpha,0,.08f,heat,0xffffff,0);}
        public static Paint ink(Palette palette,float alpha){return new Paint(palette,Mode.INK,alpha,0,.08f,1,0xffffff,0);}
        public static Paint matte(Palette palette,float alpha){return new Paint(palette,Mode.MATTE,alpha,0,.08f,1,0xffffff,0);}
        public Paint alpha(float a){return new Paint(palette,mode,a,wear,edge,heat,tint,seed);}
        public Paint worn(float w,float e){return new Paint(palette,mode,alpha,w,e,heat,tint,seed);}
        public Paint worn(float w){return worn(w,edge);}
        public Paint heat(float h){return new Paint(palette,mode,alpha,wear,edge,h,tint,seed);}
        public Paint tint(int rgb){return new Paint(palette,mode,alpha,wear,edge,heat,rgb,seed);}
        public Paint seed(float s){return new Paint(palette,mode,alpha,wear,edge,heat,tint,s);}
        /** A seed from any whole number (the same number gives the same seed). */
        public Paint seed(int k){return seed((float)(((k*0x9E3779B1L)>>>8&0xffff)/32767.5-1));}
        public Paint as(Mode m){return new Paint(palette,m,alpha,wear,edge,heat,tint,seed);}
    }

    // ───────────────────────────── the table ─────────────────────────────

    private static boolean loaded,matches;
    /** Reads where the shapes lie (once); whether the table matches the shapes and palettes this code knows. */
    public static synchronized boolean table(){
        if(loaded)return matches;loaded=true;
        try(var in=FxTex.class.getResourceAsStream(TABLE)){
            matches=read(JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"the atlas's table"),StandardCharsets.UTF_8)).getAsJsonObject());
        }catch(Exception e){
            LOG.error("The effect atlas's table could not be read",e);matches=false;
        }
        return matches;
    }
    /** Takes each shape's place from the table (half a texel in from its edges); whether it lists every shape and palette as this code does. */
    static boolean read(JsonObject root){
        float size=root.get("size").getAsFloat();
        var palettes=root.getAsJsonArray("palettes");
        boolean good=palettes.size()==Palette.values().length;
        for(int i=0;good&&i<palettes.size();i++)good=palettes.get(i).getAsString().equals(Palette.values()[i].key);
        var shapes=root.getAsJsonObject("shapes");
        for(Shape s:Shape.values()){
            var o=shapes.getAsJsonObject(s.key);
            if(o==null){s.known=false;good=false;continue;}
            float x=o.get("x").getAsFloat(),y=o.get("y").getAsFloat(),w=o.get("w").getAsFloat(),h=o.get("h").getAsFloat();
            s.u0=(x+.5f)/size;s.u1=(x+w-.5f)/size;s.v0=(y+.5f)/size;s.v1=(y+h-.5f)/size;s.aspect=h/w;s.known=true;
        }
        if(!good)LOG.error("The effect atlas's table does not list the shapes and palettes FxTex knows (run tools/fx/make_fx_textures.py)");
        return good;
    }

    // ───────────────────────────── drawing ─────────────────────────────

    /**
     * A pass of textured effects: {@code light} the added one (light), else the blended one (ink and matte). Every shape
     * given to it in the other pass's mode is skipped, so a skill can give all of its shapes to both.
     */
    public static final class Mesh {
        private final BufferBuilder buffer;
        private final Matrix4f matrix;
        private final Vec3d camera;
        private final boolean light;
        private int quads;
        Mesh(BufferBuilder buffer,Matrix4f matrix,Vec3d camera,boolean light){this.buffer=buffer;this.matrix=matrix;this.camera=camera;this.light=light;}
        public Vec3d camera(){return camera;}
        /** Whether this is the added pass. */
        public boolean light(){return light;}
        /** Whether this pass draws paint in that mode. */
        public boolean takes(Mode mode){return (mode==Mode.LIGHT)==light;}
        public int quads(){return quads;}

        /** A shape on four corners: {@code a} its lower left, {@code b} lower right, {@code c} upper right, {@code d} upper left (as it lies in the atlas: tail left, head right). */
        public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,Shape shape,Paint p){
            if(!takes(p.mode())||!shape.known||p.alpha()<=.002f||p.wear()>=1)return;
            int r=(p.tint()>>16)&255,g=(p.tint()>>8)&255,bl=p.tint()&255,al=Math.max(0,Math.min(255,Math.round(p.alpha()*255)));
            int wear=Math.max(0,Math.min(1000,Math.round(p.wear()*1000))),edge=Math.max(1,Math.min(1000,Math.round(p.edge()*1000)));
            int params=p.palette().ordinal()|p.mode().ordinal()<<8,heat=Math.max(0,Math.min(32000,Math.round(p.heat()*100)));
            float seed=Math.max(-1,Math.min(1,p.seed()));
            put(a,r,g,bl,al,shape.u0,shape.v1,wear,edge,params,heat,-1,-1,seed);
            put(b,r,g,bl,al,shape.u1,shape.v1,wear,edge,params,heat,1,-1,seed);
            put(c,r,g,bl,al,shape.u1,shape.v0,wear,edge,params,heat,1,1,seed);
            put(d,r,g,bl,al,shape.u0,shape.v0,wear,edge,params,heat,-1,1,seed);
            quads++;
        }
        private void put(Vec3d v,int r,int g,int b,int a,float u,float w,int wear,int edge,int params,int heat,float lx,float ly,float seed){
            buffer.vertex(matrix,(float)v.x,(float)v.y,(float)v.z).color(r,g,b,a).texture(u,w).overlay(wear,edge).light(params,heat).normal(lx,ly,seed).next();
        }
        /** A shape on a plane: its centre and the half axes along its width ({@code u}) and its height ({@code v}). */
        public void plane(Vec3d center,Vec3d u,Vec3d v,Shape shape,Paint p){
            quad(center.subtract(u).subtract(v),center.add(u).subtract(v),center.add(u).add(v),center.subtract(u).add(v),shape,p);
        }
        /** A shape facing the camera (a flash of light, so it may turn to the camera), {@code half} wide each way, turned {@code turn} radians on the screen. */
        public void sprite(Vec3d p,double half,double turn,Shape shape,Paint paint){
            Vec3d[] f=facing(p);if(f==null)return;
            double c=Math.cos(turn),s=Math.sin(turn);
            Vec3d right=f[0].multiply(c).add(f[1].multiply(s)),up=f[1].multiply(c).subtract(f[0].multiply(s));
            plane(p,right.multiply(half),up.multiply(half*shape.aspect),shape,paint);
        }
        /** The screen's right and up at {@code p}, as the camera sees it (null right at the camera). */
        public Vec3d[] facing(Vec3d p){
            Vec3d n=camera.subtract(p);if(n.lengthSquared()<1e-8)return null;n=n.normalize();
            Vec3d right=new Vec3d(0,1,0).crossProduct(n);
            if(right.lengthSquared()<1e-6)right=new Vec3d(1,0,0);
            right=right.normalize();
            return new Vec3d[]{right,n.crossProduct(right).normalize()};
        }
        /** A long shape from its tail at {@code a} to its head at {@code b}, {@code half} wide each way, turned across to the camera. */
        public void stretch(Vec3d a,Vec3d b,double half,Shape shape,Paint p){
            Vec3d d=b.subtract(a);if(d.lengthSquared()<1e-8)return;
            Vec3d side=d.crossProduct(camera.subtract(a.add(b).multiply(.5)));
            if(side.lengthSquared()<1e-10)return;
            stretch(a,b,side.normalize(),half,shape,p);
        }
        /** The same on a plane: {@code side} a unit vector across it. */
        public void stretch(Vec3d a,Vec3d b,Vec3d side,double half,Shape shape,Paint p){
            Vec3d h=side.multiply(half);
            quad(a.subtract(h),b.subtract(h),b.add(h),a.add(h),shape,p);
        }
    }

    /** Whether textured effects can be drawn (their shader loaded, their table read): if not, skills draw their flat effects instead. */
    public static boolean ready(){return shader!=null&&table();}
    /** Opens a pass (null if the shader or the table is not there). {@code ticks}: the world's clock (the light's shimmer drifts with it). */
    public static Mesh begin(Matrix4f matrix,Vec3d camera,boolean light,double ticks){
        if(shader==null||!table())return null;
        time=(float)((ticks%72000)/20);
        var buffer=Tessellator.getInstance().getBuffer();
        buffer.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
        return new Mesh(buffer,matrix,camera,light);
    }
    /** Draws a pass: on the effect layer ({@code layered}: soft against the world by {@code soft} blocks, its light by {@code gain}) or on the screen. */
    public static void end(Mesh m,boolean layered,float gain,float soft){
        if(m==null)return;
        var built=m.buffer.end();
        if(m.quads==0){built.release();return;}
        if(layered)FxLayer.drawTex(built,m.light,gain,soft);
        else draw(built,m.light,gain,0,0,1,1);
    }
    /** Draws a built pass with the scene's depth ({@code depth} 0: none, no soft edges). */
    static void draw(BufferBuilder.BuiltBuffer built,boolean light,float gain,float soft,int depth,int width,int height){
        var s=shader;if(s==null){built.release();return;}
        int atlas=atlas();
        s.addSampler("Sampler0",atlas);s.addSampler("Sampler1",depth>0?depth:atlas);
        s.addSampler("Sampler2",texture(RAMP));s.addSampler("Sampler3",texture(NOISE));
        if(s.modelViewMat!=null)s.modelViewMat.set(RenderSystem.getModelViewMatrix());
        if(s.projectionMat!=null)s.projectionMat.set(RenderSystem.getProjectionMatrix());
        if(s.colorModulator!=null)s.colorModulator.set(gain,gain,gain,1f);
        if(s.screenSize!=null)s.screenSize.set((float)Math.max(1,width),(float)Math.max(1,height));
        var u=s.getUniform("Soft");if(u!=null)u.set(depth>0?soft:0f);
        var t=s.getUniform("Time");if(t!=null)t.set(time);
        s.bind();
        RenderSystem.enableBlend();RenderSystem.blendEquation(GL14.GL_FUNC_ADD);
        if(light)RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA,GlStateManager.DstFactor.ONE);else RenderSystem.defaultBlendFunc();
        BufferRenderer.draw(built);
        s.unbind();
        RenderSystem.defaultBlendFunc();
    }

    // ───────────────────────────── textures ─────────────────────────────

    private static boolean registered;
    /** The atlas, with its mip levels: registered once as {@link Mipped} (it makes them again whenever the resources reload). */
    private static int atlas(){
        var textures=MinecraftClient.getInstance().getTextureManager();
        if(!registered){registered=true;textures.registerTexture(ATLAS,new Mipped(ATLAS));}
        return textures.getTexture(ATLAS).getGlId();
    }
    private static int texture(Identifier id){return MinecraftClient.getInstance().getTextureManager().getTexture(id).getGlId();}
    /** A texture loaded as any other, then given mip levels (so small shapes stay smooth, not shimmering). */
    static final class Mipped extends ResourceTexture {
        Mipped(Identifier id){super(id);}
        @Override public void load(ResourceManager manager) throws IOException {
            super.load(manager);
            if(RenderSystem.isOnRenderThreadOrInit())mip();else RenderSystem.recordRenderCall(this::mip);
        }
        private void mip(){
            bindTexture();
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL12.GL_TEXTURE_MAX_LEVEL,LEVELS);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL12.GL_TEXTURE_MAX_LOD,(float)LEVELS);
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_LINEAR_MIPMAP_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_LINEAR);
        }
    }
}
