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
    public static final Identifier FLIP=new Identifier("celestialfall","textures/effect/fx_flip.png");
    private static final org.slf4j.Logger LOG=com.mojang.logging.LogUtils.getLogger();
    /** Where each shape lies in the atlas (written with it). */
    static final String TABLE="/assets/celestialfall/effects/fx_atlas.json";
    /** Where each flipbook lies in its atlas (written with it, tools/fx/make_fx_flipbooks.py). */
    static final String FLIP_TABLE="/assets/celestialfall/effects/fx_flip.json";
    /** The flipbooks' atlas's size, and the step its flipbooks' rows begin on (the shader counts in both). */
    static final int FLIP_SIZE=4096,FLIP_ROW=256;
    /** The atlas's mip levels below its full size (each shape keeps four empty pixels round it: at an eighth, half of one). */
    static final int LEVELS=3;
    private static ShaderProgram shader;
    private static float time;
    private FxTex(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(new Identifier("celestialfall","fx_tex"),VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,s->shader=s));
        // both atlases loaded as one joins a world (not at the first effect, which would wait for them)
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler,sender,mc)->mc.execute(FxTex::preload));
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
        SMEAR("smear"),SMEAR_B("smear_b"),BOLT_A("bolt_a"),BOLT_B("bolt_b"),BOLT_C("bolt_c"),STREAK("streak"),STREAK_B("streak_b"),SPARK("spark"),
        /** (2.173.0, Crazy Diamond's T) Blood, matte: two splashes seen square on, and a drop in flight (head at the right, its tail at the left). */
        SPLAT_A("splat_a"),SPLAT_B("splat_b"),DROP("drop"),
        /** (2.173.0) A splinter of its bottle's glass (matte, the glass palette, its tip up: along a plane's v), and the blood it is wetted with (the blood palette, drawn over it). */
        SHARD("shard"),SHARD_BLOOD("shard_blood"),
        /** (2.175.0, Crazy Diamond's T) A crescent blade of blood seen square on (matte, the blood palette): its chord along u, its keen edge bowed out toward +v, its inner side torn and beading. */
        BLADE("blade"),
        /**
         * (2.181.0, Crazy Diamond's G) An arm thrown in a rush, seen from the shoulder to the fist (matte): one width
         * along it (narrowing a little to the wrist), cel-shaded in three tones across it with a lit band, a dark ink
         * outline round it, its tail at the left (u 0, cut off at the frame's edge) and its head (the wrist) at the right.
         */
        LIMB("limb"),
        /** (2.213.0, Stone Free's G) The same arm stitched with its thread: a seam along it a little toward its lit side, sewn across with short stitches, in its darkest tone. */
        LIMB_STITCH("limb_stitch"),
        /** (2.235.0, King Crimson's R) A piece of the time it erases: a square, a bright band inside its edge, one corner chipped off in small squares; it wears away in small squares. */
        PIECE("piece"),
        /** (2.235.0, King Crimson's R) The square front its blow throws open: a keen square line at 0.8 of the shape's half, small squares of it trailing in behind it; it wears away square by square. */
        FRAME("frame"),
        /** (2.241.0, King Crimson's E) What a heavy fist leaves behind it as it comes round (its tail at the left, u 0): a crescent, a keen line along its outer edge (+v), its tail a comb of strokes with squares coming loose off them; it wears away square by square from its tail. */
        SWEEP("sweep"),
        /** (2.243.0, King Crimson's T) What its hand cuts open in the air: a long sliver pointed at both ends, dark in its heart with a few small squares hanging in it, a hot line along each edge, the one on +v the keener; it closes from its ends. */
        CUT("cut"),
        /** (2.243.0, King Crimson's T) The ground where that cut runs out over it (from under them at the left, u 0): a straight channel broken in steps as small as a block's pixels, hot along its sides; it closes from its far end and from its sides. */
        CLEFT("cleft"),
        /** (2.243.0, King Crimson's T) The edge its hand has as it cuts (its wrist at the left, u 0, its point at the right): dark in its body, one keen line in a long bow on the side it strikes with (+v), its back coming off in small squares; it wears away from its wrist. */
        EDGE("edge");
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
    /**
     * The flipbooks (animated shapes, played over a life: two frames at a time, blended): an anime impact burst
     * (spikes shooting out, breaking off and flying on as shards, the heart going out), two puffs of dust (lumps thrown
     * out, swelling, rising and wearing away in bits), light drawn in to a point (three spiral arms, looping) and (2.174.0)
     * blood bursting where it struck (matte: a blob, its arms pinching off their beads, drops flung out, drying away).
     */
    public enum Book {
        BURST("burst"),SMOKE_A("smoke_a"),SMOKE_B("smoke_b"),SWIRL("swirl"),SPLATTER("splatter");
        final String key;
        int row,frames=2;float warp=1;boolean big,loop,known;
        Book(String key){this.key=key;}
        public String key(){return key;}
        public int frames(){return frames;}
        public boolean loop(){return loop;}
        public boolean known(){return known;}
        /**
         * The two frames shown at {@code life} and how far between them: life 0..1 from the first frame to the last
         * (frame k at life (k/(frames-1))^warp, more frames where it moves fastest); a looping book's life counts its
         * turns (frames round and round).
         */
        public float[] at(float life){
            if(loop){
                float f=life*frames;f-=(float)Math.floor(f/frames)*frames;
                int a=Math.min(frames-1,(int)Math.floor(f));
                return new float[]{a,(a+1)%frames,f-a};
            }
            float x=Math.max(0,Math.min(1,life)),pos=(frames-1)*(float)Math.pow(x,1/warp);
            int a=Math.max(0,Math.min(frames-2,(int)Math.floor(pos)));
            return new float[]{a,a+1,Math.max(0,Math.min(1,pos-a))};
        }
    }
    /** The palettes (rows of the ramp, in the order the generator writes them). */
    public enum Palette {
        STAR("star"),STAR_SMOOTH("star_smooth"),GOLD("gold"),KAGENO("kageno"),ISOSANG("isosang"),XCHARA("xchara"),GUARD("guard"),INK("ink"),DUST("dust"),WHITE("white"),
        /** Pale lilac greys: dust and smoke drawn matte (light, not stone). */
        MIST("mist"),
        /** (2.170.0) Crazy Diamond's pink: night magenta, deep pink, the pink of its body and aura, pale pink, white. */
        DIAMOND("diamond"),
        /** (2.171.1) Crazy Diamond's restoring light: deep olive, ochre, its yellow, pale lemon, white (yellow to the glow's edge, no orange). */
        RESTORE("restore"),
        /** (2.173.0) Crazy Diamond's T, its user's blood (matte tones): black red, dark red, its red, a wet gloss pale at the top. */
        BLOOD("blood"),
        /** (2.173.0) The glass of its bottle (matte tones): slate, a pale sea glass, white where it catches the light. */
        GLASS("glass"),
        /**
         * (2.181.0) Crazy Diamond's arms thrown in its rush from its own eyes (matte tones, the clip's anime arms in its
         * yellow light): its ink, a dark olive shadow, an olive green middle, a pale yellow where the light falls, a pale
         * cream glint at the very top.
         */
        ARM("arm"),
        /**
         * (2.213.0) Stone Free's arms thrown in its beatdown's rush from its own eyes (matte tones, the clip's blue arms,
         * from its own texture): its ink, the dark blue of its shadow, its blue, a pale sky blue where the light falls, a
         * white glint at the very top.
         */
        STONE_ARM("stone_arm"),
        /** (2.235.0) King Crimson's light: the dark of a blood red, crimson, the red of its aura, a hot coral, a pale one, white. */
        CRIMSON("crimson");
        final String key;
        Palette(String key){this.key=key;}
        public String key(){return key;}
    }
    /**
     * How a shape is drawn: its light added; its ink (dark, under the light); matte (its tones inside its ink),
     * blended; flowing light along a mesh (streaks running along it), added.
     */
    public enum Mode {LIGHT,INK,MATTE,FLOW}

    /**
     * How to paint a shape: its palette and mode, how strongly it shows (0..1), how far it has worn away (0 whole, 1
     * gone) and how wide the wearing edge is, how hot its light runs (1 as painted, above 1 hotter than white), a tint
     * (multiplied in) and its own seed (-1..1: where on the noise it lies, so no two look alike).
     */
    public record Paint(Palette palette,Mode mode,float alpha,float wear,float edge,float heat,int tint,float seed){
        public static Paint light(Palette palette,float alpha,float heat){return new Paint(palette,Mode.LIGHT,alpha,0,.08f,heat,0xffffff,0);}
        public static Paint ink(Palette palette,float alpha){return new Paint(palette,Mode.INK,alpha,0,.08f,1,0xffffff,0);}
        public static Paint matte(Palette palette,float alpha){return new Paint(palette,Mode.MATTE,alpha,0,.08f,1,0xffffff,0);}
        public static Paint flow(Palette palette,float alpha,float heat){return new Paint(palette,Mode.FLOW,alpha,0,.08f,heat,0xffffff,0);}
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

    private static boolean flipLoaded,flipMatches;
    /** Reads where the flipbooks lie (once); whether it lists every flipbook as this code and the shader count them. */
    public static synchronized boolean flipTable(){
        if(flipLoaded)return flipMatches;flipLoaded=true;
        try(var in=FxTex.class.getResourceAsStream(FLIP_TABLE)){
            flipMatches=readFlip(JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in,"the flipbooks' table"),StandardCharsets.UTF_8)).getAsJsonObject());
        }catch(Exception e){
            LOG.error("The effect flipbooks' table could not be read",e);flipMatches=false;
        }
        return flipMatches;
    }
    /** Takes each flipbook's row, frames and how they follow its life; whether every one lies as the shader reads it (from the left, on a row of 256 pixels, frames 256 or 512 square, a full row each). */
    static boolean readFlip(JsonObject root){
        boolean good=root.get("size").getAsInt()==FLIP_SIZE;
        var books=root.getAsJsonObject("flipbooks");
        for(Book b:Book.values()){
            var o=books.getAsJsonObject(b.key);
            if(o==null){b.known=false;good=false;continue;}
            int x=o.get("x").getAsInt(),y=o.get("y").getAsInt(),w=o.get("w").getAsInt(),h=o.get("h").getAsInt(),cols=o.get("cols").getAsInt(),frames=o.get("frames").getAsInt();
            boolean fits=x==0&&y%FLIP_ROW==0&&y/FLIP_ROW<16&&w==h&&(w==256||w==512)&&cols==FLIP_SIZE/w&&frames>=2&&frames<=127;
            b.row=y/FLIP_ROW;b.big=w==512;b.frames=frames;b.warp=o.has("warp")?o.get("warp").getAsFloat():1;b.loop=o.has("loop")&&o.get("loop").getAsBoolean();
            b.known=fits;good&=fits;
        }
        if(!good)LOG.error("The effect flipbooks' table does not lie as FxTex reads it (run tools/fx/make_fx_flipbooks.py)");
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
        public boolean takes(Mode mode){return (mode==Mode.LIGHT||mode==Mode.FLOW)==light;}
        public int quads(){return quads;}

        /** A shape on four corners: {@code a} its lower left, {@code b} lower right, {@code c} upper right, {@code d} upper left (as it lies in the atlas: tail left, head right). */
        public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,Shape shape,Paint p){
            if(!takes(p.mode())||!shape.known||p.alpha()<=.002f||p.wear()>=1)return;
            int r=(p.tint()>>16)&255,g=(p.tint()>>8)&255,bl=p.tint()&255,al=Math.max(0,Math.min(255,Math.round(p.alpha()*255)));
            int wear=Math.max(0,Math.min(1000,Math.round(p.wear()*1000))),edge=Math.max(1,Math.min(1000,Math.round(p.edge()*1000)));
            int params=p.palette().ordinal()|p.mode().ordinal()<<5,heat=heat(p,0);
            float seed=Math.max(-1,Math.min(1,p.seed()));
            put(a,r,g,bl,al,shape.u0,shape.v1,wear,edge,params,heat,-1,-1,seed);
            put(b,r,g,bl,al,shape.u1,shape.v1,wear,edge,params,heat,1,-1,seed);
            put(c,r,g,bl,al,shape.u1,shape.v0,wear,edge,params,heat,1,1,seed);
            put(d,r,g,bl,al,shape.u0,shape.v0,wear,edge,params,heat,-1,1,seed);
            quads++;
        }
        private void put(Vec3d v,int r,int g,int b,int a,float u,float w,int wear,int edge,int params,int heat,float lx,float ly,float seed){
            buffer.vertex(matrix,(float)v.x,(float)v.y,(float)v.z).color(r,g,b,a).texture(u,w).overlay(wear,edge).light((short)params,(short)heat).normal(lx,ly,seed).next();
        }
        /**
         * A flipbook on four corners (as {@link #quad(Vec3d,Vec3d,Vec3d,Vec3d,Shape,Paint)}): its frame at {@code life}
         * (see {@link Book#at}), blended with the next.
         */
        public void quad(Vec3d a,Vec3d b,Vec3d c,Vec3d d,Book book,float life,Paint p){
            if(!takes(p.mode())||!book.known||p.mode()==Mode.FLOW||p.alpha()<=.002f||p.wear()>=1)return;
            float[] f=book.at(life);
            int r=(p.tint()>>16)&255,g=(p.tint()>>8)&255,bl=p.tint()&255,al=Math.max(0,Math.min(255,Math.round(p.alpha()*255)));
            int wear=Math.max(0,Math.min(1000,Math.round(p.wear()*1000))),edge=Math.max(1,Math.min(1000,Math.round(p.edge()*1000)));
            int params=p.palette().ordinal()|p.mode().ordinal()<<5|1<<8|(book.big?1:0)<<9|book.row<<10,heat=heat(p,f[2]);
            float seed=Math.max(-1,Math.min(1,p.seed()));
            // a little in from the frame's edges, so the frame's number reads the same at every corner
            float fa=2*f[0],fb=2*f[1],lo=.002f,hi=.998f;
            put(a,r,g,bl,al,fa+lo,fb+hi,wear,edge,params,heat,-1,-1,seed);
            put(b,r,g,bl,al,fa+hi,fb+hi,wear,edge,params,heat,1,-1,seed);
            put(c,r,g,bl,al,fa+hi,fb+lo,wear,edge,params,heat,1,1,seed);
            put(d,r,g,bl,al,fa+lo,fb+lo,wear,edge,params,heat,-1,1,seed);
            quads++;
        }
        /** A flipbook on a plane (centre, half axes along its width and its height). */
        public void plane(Vec3d center,Vec3d u,Vec3d v,Book book,float life,Paint p){
            quad(center.subtract(u).subtract(v),center.add(u).subtract(v),center.add(u).add(v),center.subtract(u).add(v),book,life,p);
        }
        /** A flipbook facing the camera (a flash of light), {@code half} wide each way, turned {@code turn} radians on the screen. */
        public void sprite(Vec3d p,double half,double turn,Book book,float life,Paint paint){
            Vec3d[] f=facing(p);if(f==null)return;
            double c=Math.cos(turn),s=Math.sin(turn);
            Vec3d right=f[0].multiply(c).add(f[1].multiply(s)),up=f[1].multiply(c).subtract(f[0].multiply(s));
            plane(p,right.multiply(half),up.multiply(half),book,life,paint);
        }
        /**
         * Flowing light on a mesh (a grid of {@code points[i][j]}: i along the flow, j across it): {@code u[i]} its
         * place along (already moved on by the caller's clock), {@code v[j]} across (0..1 on a strip whose edges fade
         * by {@code profile}, 0..2 round a closed one with {@code profile} 0), {@code alpha[i][j]} how much each point
         * shows (its ends fading, its edges turned from the camera); the paint's mode is FLOW.
         */
        public void grid(Vec3d[][] points,float[] u,float[] v,float[][] alpha,float profile,Paint p){
            if(!light||p.mode()!=Mode.FLOW||p.alpha()<=.002f||p.wear()>=1)return;
            int r=(p.tint()>>16)&255,g=(p.tint()>>8)&255,bl=p.tint()&255;
            int wear=Math.max(0,Math.min(1000,Math.round(p.wear()*1000))),edge=Math.max(1,Math.min(1000,Math.round(p.edge()*1000)));
            int params=p.palette().ordinal()|p.mode().ordinal()<<5,heat=heat(p,0);
            float seed=Math.max(-1,Math.min(1,p.seed())),pr=Math.max(0,Math.min(1,profile));
            for(int i=0;i+1<points.length;i++)for(int j=0;j+1<points[i].length;j++){
                float a00=alpha[i][j],a10=alpha[i+1][j],a11=alpha[i+1][j+1],a01=alpha[i][j+1];
                if(a00+a10+a11+a01<=.004f)continue;
                put(points[i][j],r,g,bl,al(p,a00),u[i],v[j],wear,edge,params,heat,pr,0,seed);
                put(points[i+1][j],r,g,bl,al(p,a10),u[i+1],v[j],wear,edge,params,heat,pr,0,seed);
                put(points[i+1][j+1],r,g,bl,al(p,a11),u[i+1],v[j+1],wear,edge,params,heat,pr,0,seed);
                put(points[i][j+1],r,g,bl,al(p,a01),u[i],v[j+1],wear,edge,params,heat,pr,0,seed);
                quads++;
            }
        }
        private static int al(Paint p,float a){return Math.max(0,Math.min(255,Math.round(p.alpha()*Math.max(0,Math.min(1,a))*255)));}
        /** The heat (hundredths, up to 5.11) and the blend to the next frame (in 127ths) as the shader reads them. */
        private static int heat(Paint p,float blend){
            return Math.max(0,Math.min(511,Math.round(p.heat()*100)))|Math.max(0,Math.min(127,Math.round(blend*127)))<<9;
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
        /**
         * (2.210.0) A long shape laid along a bent line as one (a stroke round an arc): its edges {@code lo[i]} and
         * {@code hi[i]} at its {@code n} points from its tail to its head; each piece takes its share of the shape by its
         * length along the line, and its noise runs on across the pieces as on one quad.
         */
        public void strip(Vec3d[] lo,Vec3d[] hi,int n,Shape shape,Paint p){
            if(n<2||!takes(p.mode())||!shape.known||p.alpha()<=.002f||p.wear()>=1)return;
            int r=(p.tint()>>16)&255,g=(p.tint()>>8)&255,bl=p.tint()&255,al=Math.max(0,Math.min(255,Math.round(p.alpha()*255)));
            int wear=Math.max(0,Math.min(1000,Math.round(p.wear()*1000))),edge=Math.max(1,Math.min(1000,Math.round(p.edge()*1000)));
            int params=p.palette().ordinal()|p.mode().ordinal()<<5,heat=heat(p,0);
            float seed=Math.max(-1,Math.min(1,p.seed()));
            double[] along=new double[n];
            for(int i=1;i<n;i++)along[i]=along[i-1]+lo[i].add(hi[i]).subtract(lo[i-1].add(hi[i-1])).length()*.5;
            double total=along[n-1];if(total<1e-6)return;
            for(int i=0;i+1<n;i++){
                float s0=(float)(along[i]/total),s1=(float)(along[i+1]/total);
                float u0=shape.u0+(shape.u1-shape.u0)*s0,u1=shape.u0+(shape.u1-shape.u0)*s1;
                put(lo[i],r,g,bl,al,u0,shape.v1,wear,edge,params,heat,-1+2*s0,-1,seed);
                put(lo[i+1],r,g,bl,al,u1,shape.v1,wear,edge,params,heat,-1+2*s1,-1,seed);
                put(hi[i+1],r,g,bl,al,u1,shape.v0,wear,edge,params,heat,-1+2*s1,1,seed);
                put(hi[i],r,g,bl,al,u0,shape.v0,wear,edge,params,heat,-1+2*s0,1,seed);
                quads++;
            }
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

    /** Whether textured effects can be drawn (their shader loaded, their tables read): if not, skills draw their flat effects instead. */
    public static boolean ready(){return shader!=null&&table()&&flipTable();}
    /** Opens a pass (null if the shader or the table is not there). {@code ticks}: the world's clock (the light's shimmer drifts with it). */
    public static Mesh begin(Matrix4f matrix,Vec3d camera,boolean light,double ticks){
        if(shader==null||!table()||!flipTable())return null;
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
        s.addSampler("Sampler2",texture(RAMP));s.addSampler("Sampler3",texture(NOISE));s.addSampler("Sampler4",flip());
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

    private static boolean registered,flipRegistered;
    /** The atlas, with its mip levels: registered once as {@link Mipped} (it makes them again whenever the resources reload). */
    private static int atlas(){
        var textures=MinecraftClient.getInstance().getTextureManager();
        if(!registered){registered=true;textures.registerTexture(ATLAS,new Mipped(ATLAS));}
        return textures.getTexture(ATLAS).getGlId();
    }
    /** The flipbooks' atlas, the same way. */
    private static int flip(){
        var textures=MinecraftClient.getInstance().getTextureManager();
        if(!flipRegistered){flipRegistered=true;textures.registerTexture(FLIP,new Mipped(FLIP));}
        return textures.getTexture(FLIP).getGlId();
    }
    /** Loads both atlases now (at the first frame of a world: so the first effect does not wait for 16 MB of frames). */
    public static void preload(){if(shader!=null){atlas();flip();}}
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
