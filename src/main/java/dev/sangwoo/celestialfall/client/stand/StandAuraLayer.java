package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.vfx.VfxNoise;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

/**
 * The auras round the stands and their users (2.53.0; every stand's its own since 2.233.0, user request: "스탠드별로 아우라를
 * 특색있고 예쁘게 리워크 하자").
 * <p>
 * An aura is two things. A haze of the stand's light round the whole of both bodies: each frame a stand that is out and
 * its user are drawn once more, just as they are, into two masks of their own that share the scene's depth (so what hides
 * a body hides its aura); the masks are blurred close and wide, and out of them the stand's own shader ({@code
 * shaders/aura/haze_*.frag}) makes its light, laid on the screen round the bodies and never on one. And what goes round
 * the bodies in it ({@code shaders/aura/star, life, gem, thread, crimson}): shapes in the world, placed by their shader about the
 * body as it stands this frame, so what is behind a body is hidden by it, and what is before one passes before it; but
 * never before a face, whichever way the two are looked at. All of it goes with the bodies; nothing is left behind as they
 * walk ("걸을때 뒤에 이펙트 안 남기게").
 * <ul>
 * <li>{@link Look#STAR} Star Platinum: a violet nebula; stars that open and close in it, and two comets on rings about the
 * body, star dust lighting up behind them.</li>
 * <li>{@link Look#LIFE} Gold Experience: warm light rising off it; vines of light growing up round the body to its
 * shoulders, their leaves opening one by one, their flowers after them, all coming away as light.</li>
 * <li>{@link Look#GEM} Crazy Diamond: light cut as a gem is; cut diamonds turning about the body, one after another
 * breaking and mended. Pink; yellow in its restoration mode.</li>
 * <li>{@link Look#THREAD} Stone Free: blue light in fibres; threads winding up round the body, light running along them, one
 * now and then drawing a butterfly.</li>
 * <li>{@link Look#CRIMSON} King Crimson (2.234.0): time being erased. Light built of squares that burn and are gone; the
 * dial of a clock about it, its hours made of blocks, some of them crumbling again and again as the hand leaps over them.</li>
 * <li>{@link Look#GLITCH} X Chara the boss: the torn glow it was given (2.137.0), as it was.</li>
 * </ul>
 * Each stand and its user are drawn on their own, from the furthest to the nearest: their light is theirs alone, however
 * the bodies lie over each other on the screen. The clock goes round once in {@link #PERIOD} seconds and everything in the
 * shaders turns a whole number of times in it, so nothing ever jumps. With a shader pack, or post-processing off, there is
 * no aura; Star Platinum then glows with its shells instead (StarPlatinumRenderer). Raw GL is used only for these passes,
 * and what they change is put back.
 * <p>
 * It also draws the sky-blue glow of a body using a skill with a cutscene (2.65.0, CutsceneFlash: "몸 전체가 하늘색으로
 * 빛이 나야하는 쪽에 가까움 그러니까 몸 색깔을 바꾸는건 X"): the body into a third mask of its own, blurred further out
 * (GLOW_REACH blocks) and close, laid on the screen as sky-blue light spreading out round its whole outline, palest and
 * brightest right at it, with a little light along the body's edges just inside its outline; its colours are left as
 * they are ({@code sky.frag}).
 * <p>
 * (2.223.0) The stands and their users are drawn once more into a fourth mask, whole and solid: against no depth, and
 * not faded by the aura's strength, so it holds every part of them, what something in front of them hides as well, and
 * what is seen through one of them. The haze is drawn nowhere in it (user request: "응 둘 다 고쳐줘", to whether the
 * white seen by a stand's chest as its basic attack struck should be made less white): the masks that share the scene's
 * depth leave out what is hidden, so a part of a body hidden by something in front of it and ringed by the rest of it is a
 * hole in them, which the light would fill.
 * <p>
 * While a time stop shows (2.75.1) the auras are drawn once more on their own, into a texture of their own: the
 * stopped world takes its look under them and lays them back over it in their own colours (TimeStopView), as it keeps
 * the colours of the bodies they wrap, which move in it (none wraps one stopped).
 * <p>
 * (What came before: flames, 2.191.0 to 2.193.0, "누끼딴거같이 생겼고"; one glow with a nearly white heart for all four,
 * their colour and a small mark apart, 2.194.0 to 2.232.0, "솔직히 별로야": its white heart read as a sticker's edge.)
 */
public final class StandAuraLayer {
    private StandAuraLayer(){}
    /**
     * Whose aura it is: its haze is {@code haze_KEY.frag}, and what goes round a body in it {@code KEY.vert} and
     * {@code KEY.frag}, of so many vertices (their {@code VERTICES}; the shader leaves out what a user's has less of). A stand's
     * size, which they are placed by: how tall it is, and half its width and depth (blocks).
     */
    enum Look {
        STAR("star",996,2.30f,.60f,.34f),
        LIFE("life",1488,2.20f,.58f,.34f),
        GEM("gem",420,2.20f,.60f,.36f),
        THREAD("thread",5760,2.10f,.52f,.32f),
        CRIMSON("crimson",12594,2.05f,.50f,.30f),
        /** X Chara the boss's torn glow (torn.frag): nothing goes round it. */
        GLITCH(null,0,1.8f,.5f,.3f);
        final String key;final int vertices;final float height,wide,deep;
        Look(String key,int vertices,float height,float wide,float deep){this.key=key;this.vertices=vertices;this.height=height;this.wide=wide;this.deep=deep;}
        String haze(){return key==null?"torn.frag":"haze_"+key+".frag";}
    }
    /** A user's size (blocks), as a stand's. */
    private static final float USER_HEIGHT=1.85f,USER_WIDE=.50f,USER_DEEP=.28f;
    /** How high the middle of a stand's face is (blocks from its feet; its user's is their eyes'). */
    static final float STAND_FACE=1.75f;
    /**
     * Something wrapped in an aura this frame (a stand's body or its user's) or glowing sky blue, and how strongly (0 to 1):
     * whose aura, how far it has turned to its other colour (Crazy Diamond's restoration mode), how much brighter it burns (0
     * to 1, as a stand bursts into its pose), whose the two bodies are (their user's id: they are wrapped as one) and how far
     * its body is from where it stands (2.234.0: King Crimson's figure glides in what it does at rest), and the seconds since
     * it erased time itself (below zero: before it; NEVER: it does not), which breaks the clock in King Crimson's.
     */
    record Bearer(Entity body,int kind,float strength,Look look,float turned,float flare,int owner,Vec3d off,float cut){
        static Bearer stand(Entity body,Entity user,float strength,Look look,float turned,float flare){return stand(body,user,strength,look,turned,flare,Vec3d.ZERO,NEVER);}
        static Bearer user(Entity user,float strength,Look look,float turned,float flare){return user(user,strength,look,turned,flare,NEVER);}
        /** (2.235.0) The same, its body glided {@code off} from where it stands, {@code cut} seconds after time was erased (King Crimson: CrimsonPresence). */
        static Bearer stand(Entity body,Entity user,float strength,Look look,float turned,float flare,Vec3d off,float cut){return new Bearer(body,STAND,strength,look,turned,flare,user.getId(),off,cut);}
        static Bearer user(Entity user,float strength,Look look,float turned,float flare,float cut){return new Bearer(user,USER,strength,look,turned,flare,user.getId(),Vec3d.ZERO,cut);}
        static Bearer glow(Entity body,float strength){return new Bearer(body,GLOW,strength,null,0,0,body.getId(),Vec3d.ZERO,NEVER);}
        /** (2.234.0) A stand's figure, nobody's: wrapped alone. */
        static Bearer figure(Entity body,float strength,Look look,float flare,Vec3d off,float cut){return new Bearer(body,STAND,strength,look,0,flare,body.getId(),off,cut);}
        /** (2.243.0) The same, {@code share} of its strength. */
        Bearer fainter(float share){return new Bearer(body,kind,strength*share,look,turned,flare,owner,off,cut);}
        /** Where its body is at the moment {@code delta} of the tick. */
        Vec3d at(float delta){return body.getLerpedPos(delta).add(off);}
    }
    /** No time erased (Bearer.cut): so long before it that nothing of it shows. */
    static final float NEVER=-99;
    /** The kinds of bearer, each its own mask: a stand, its user, a body glowing sky blue (CutsceneFlash). */
    static final int STAND=0,USER=1,GLOW=2;
    /** The users' aura beside the stands' (a little fainter). */
    static final float USER_GAIN=.8f;
    /** How far the close glow reaches beyond a body (blocks: the light along its outline, and the glitching one's glow). */
    static final float REACH=.17f;
    /** How far the wide glow reaches beyond a body (blocks: how far out the haze can tell it is), and how far above a body the box leaves room for what rises. */
    static final float WIDE=.42f,LICK=.6f;
    /** Room at a body's sides beyond the wide glow's own reach (blocks: for the haze's drift). */
    static final float LAP=.2f;
    /** How far the sky-blue glow's wide light reaches beyond a body (blocks; its close light reaches as far as the aura). */
    static final float GLOW_REACH=.8f;
    /** The auras' clock goes round once in so many seconds: whatever moves in them turns a whole number of times in it. */
    static final double PERIOD=240;
    /** How far out from the middle of a body its haze's pattern lies (blocks): as the camera goes round it, the pattern goes by as something lying there would ("불·연기는 카메라를 따라 돌지 않게"). */
    static final float LIES=.45f;
    /** How far before the nearer of a stand and its user something must stand to hide their haze (blocks): the ground at their feet does not. */
    static final double BEFORE=.9;
    /** What goes round the bodies is there up to so far from the camera (blocks), and all of it nearer than the first. */
    static final float FADE_FROM=22,FADE_TO=34;
    /** How fast the glitching one's three layers flow upwards, in texture units a second (torn.frag, as it was). */
    static final double[] FLOW={.32,.85,1.9};
    private static boolean failed;
    private static int vao,noiseTex,width,height;
    private static Program pack,blur,sky;
    private static final Map<Look,Program> HAZES=new java.util.EnumMap<>(Look.class),THINGS=new java.util.EnumMap<>(Look.class);
    private static final int[] maskTex=new int[3],maskFbo=new int[3],haloTex=new int[2],haloFbo=new int[2],wideTex=new int[2],wideFbo=new int[2];
    private static int drawnLast,glowedLast;
    private static Masks masks;
    /** The auras alone (premultiplied), and whether they were drawn there this frame (2.75.1, TimeStopView). */
    private static int layerTex,layerFbo;private static boolean layered;
    /** (2.223.0) The stands and their users whole and solid, hidden or not (alpha: something of them there). */
    private static int fullTex,fullFbo;

    /** Whether the aura can be drawn: post-processing on and no shader pack (which draws the world its own way). */
    public static boolean available(){
        if(failed||!CelestialFall.CONFIG.postProcessing)return false;
        var loader=FabricLoader.getInstance();
        return !loader.isModLoaded("iris")&&!loader.isModLoaded("oculus");
    }
    /**
     * This frame's auras alone (premultiplied: a texture, and the framebuffer drawing into it), or 0 if they were not drawn
     * there; taken once (TimeStopView, as it lays them back over the stopped world).
     */
    static int takeLayer(){boolean was=layered;layered=false;return was?layerTex:0;}
    static int layerFbo(){return layerFbo;}
    /** How many bodies the last frame wrapped in the aura, and made glow sky blue (for the capture tools' logs). */
    public static int drawnLast(){return drawnLast;}
    public static int glowedLast(){return glowedLast;}

    /** Where the auras' clock stands at {@code seconds}: 0 to 1, once round in PERIOD. */
    static float clock(double seconds){double t=seconds/PERIOD;return (float)(t-Math.floor(t));}
    /** The three layers' flow of the glitching one's glow at {@code seconds}: each wraps from 1 back to 0, which the tiling noise does not show. */
    static float[] flow(double seconds){
        float[] out=new float[FLOW.length];
        for(int k=0;k<FLOW.length;k++){double v=seconds*FLOW[k];out[k]=(float)(v-Math.floor(v));}
        return out;
    }
    /** (2.191.0) The wide glow's blur step in quarter-size pixels, where a block is {@code pixels} on screen: its 13 taps
     * reach 7.5 steps each way and it is blurred twice over (so half as far again), WIDE blocks in all. Far away it
     * stays as narrow as the bodies are small; close to, it stops at 8 (the taps would show). */
    static float wideStep(float pixels){return MathHelper.clamp(WIDE*pixels*.25f/7.5f/1.4142f,.15f,8f);}
    /** Screen pixels a block {@code distance} blocks away, for a screen {@code height} tall and a projection's y scale. */
    static float scale(int height,float projY,double distance){return (float)(height*.5*projY/Math.max(.3,distance));}
    /** One of a stand and its user's own numbers (0 to 1, always the same for them): no two auras move together. */
    static float seed(java.util.UUID id){int h=id.hashCode()*0x9E3779B1;return ((h>>>9)&0x3fff)/16384f;}

    /** A stand and its user, wrapped as one this frame: where on the screen, how big there and how far away. */
    private static final class Wrapped {
        final int owner;Bearer stand,user;final Box box=new Box();Vec3d centre;double away;
        Wrapped(int owner){this.owner=owner;}
        Bearer one(){return stand!=null?stand:user;}
        /** The point its haze's pattern hangs on (pixels), and how many pixels a block is there. */
        float x,y,pixels;
        /** How far round it the camera is (radians, going on and on as it goes round), and the depth of what hides its haze (the window's, 0 to 1). */
        float round,depth;
    }
    /** Whom the last frame wrapped, by their user: the way to them from the camera (radians), and all it has turned. */
    private static final Map<Integer,float[]> ROUND=new HashMap<>();
    /** All a way has turned, that was {@code last} ({its angle, all it had turned}) and is {@code now}: the short way round each frame, so it never jumps. */
    static float turned(float[] last,float now){
        float d=now-last[0];d-=(float)(Math.floor(d/(2*Math.PI)+.5)*2*Math.PI);
        last[0]=now;return last[1]+=d;
    }
    /** The window's depth (0 to 1) of what is {@code away} blocks before the camera. */
    static float depth(Matrix4f projection,double away){
        var v=new Vector4f(0,0,(float)-away,1).mul(projection);
        return v.w<=0?0:MathHelper.clamp(v.z/v.w*.5f+.5f,0,1);
    }
    /** A box on the screen (pixels): what is in it is drawn. */
    private static final class Box {
        float x0=Float.MAX_VALUE,y0=Float.MAX_VALUE,x1=-Float.MAX_VALUE,y1=-Float.MAX_VALUE;
        /** Whether it became all of the screen. */
        boolean all;
        void add(float x,float y){x0=Math.min(x0,x);y0=Math.min(y0,y);x1=Math.max(x1,x);y1=Math.max(y1,y);}
        void add(net.minecraft.util.math.Box b,Vec3d cam,Matrix4f viewProj,int w,int h){
            for(int k=0;k<8;k++){
                var v=new Vector4f((float)(((k&1)==0?b.minX:b.maxX)-cam.x),(float)(((k&2)==0?b.minY:b.maxY)-cam.y),(float)(((k&4)==0?b.minZ:b.maxZ)-cam.z),1).mul(viewProj);
                // (some of it beside or behind the camera: all of the screen)
                if(v.w<.05f){x0=0;y0=0;x1=w;y1=h;all=true;return;}
                add((v.x/v.w*.5f+.5f)*w,(v.y/v.w*.5f+.5f)*h);
            }
        }
        int left(){return Math.max(0,(int)Math.floor(x0));}
        int low(){return Math.max(0,(int)Math.floor(y0));}
        int right(int w){return Math.min(w,(int)Math.ceil(x1));}
        int high(int h){return Math.min(h,(int)Math.ceil(y1));}
        boolean empty(int w,int h){return right(w)<=left()||high(h)<=low();}
        /**
         * (2.233.0) Where a haze's light has gone out by, as its shader takes it (left, low, right, high): at its edges, so that
         * what reaches out of it (Star Platinum's stretched finger) is not cut off in a line; nowhere, where it is all of the screen.
         */
        float[] room(int w,int h){float far=1e5f;return all?new float[]{-far,-far,far,far}:new float[]{x0,y0,x1,y1};}
        /** Only it, on a target {@code k} times smaller. */
        void only(int w,int h,int k){RenderSystem.enableScissor(left()/k,low()/k,Math.max(1,(right(w)-left()+2*k-1)/k),Math.max(1,(high(h)-low()+2*k-1)/k));}
    }

    /**
     * Wraps the bearers in their auras, on the screen as it is after the entities. {@code seconds} is the client clock.
     */
    static void draw(WorldRenderContext c,List<Bearer> bearers,double seconds){
        drawnLast=glowedLast=0;layered=false;
        // (2.243.0) none about whoever is black in the impact frame of King Crimson's T
        bearers=CrimsonCounter.auras(bearers,c.tickDelta());
        if(bearers.isEmpty()||!available())return;
        var mc=MinecraftClient.getInstance();var main=mc.getFramebuffer();
        int w=main.textureWidth,h=main.textureHeight;if(w<=0||h<=0)return;
        float delta=c.tickDelta();var cam=c.camera().getPos();
        Matrix4f view=new Matrix4f(c.matrixStack().peek().getPositionMatrix()),viewProj=new Matrix4f(c.projectionMatrix()).mul(view);
        // each stand with its user, where they are on the screen; and the bodies glowing sky blue
        var all=new LinkedHashMap<Integer,Wrapped>();var glows=new ArrayList<Bearer>();var glowBox=new Box();double glowAway=Double.MAX_VALUE;
        for(var b:bearers){
            var e=b.body();var at=b.at(delta);var box=e.getBoundingBox().offset(at.subtract(e.getPos()));
            if(b.kind()==GLOW){glows.add(b);glowBox.add(box.expand(GLOW_REACH+.2),cam,viewProj,w,h);glowAway=Math.min(glowAway,at.add(0,e.getHeight()*.5,0).distanceTo(cam));continue;}
            var g=all.computeIfAbsent(b.owner(),Wrapped::new);
            g.box.add(box.expand(WIDE+.2+LAP).stretch(0,LICK,0),cam,viewProj,w,h);
            if(b.kind()==STAND)g.stand=b;else g.user=b;
        }
        var wrapped=new ArrayList<Wrapped>();
        for(var g:all.values()){
            if(g.box.empty(w,h))continue;
            var e=g.one().body();g.centre=g.one().at(delta).add(0,e.getHeight()*.55,0);g.away=g.centre.distanceTo(cam);
            g.pixels=scale(h,c.projectionMatrix().m11(),g.away);g.x=w*.5f;g.y=h*.5f;
            var a=new Vector4f((float)(g.centre.x-cam.x),(float)(g.centre.y-cam.y),(float)(g.centre.z-cam.z),1).mul(viewProj);
            if(a.w>.05f){g.x=(a.x/a.w*.5f+.5f)*w;g.y=(a.y/a.w*.5f+.5f)*h;}
            float way=(float)Math.atan2(g.centre.x-cam.x,g.centre.z-cam.z);
            g.round=turned(ROUND.computeIfAbsent(g.owner,k->new float[]{way,0}),way);
            double near=Double.MAX_VALUE;
            for(var b:new Bearer[]{g.stand,g.user})if(b!=null){
                var at=b.at(delta);var v=new Vector4f((float)(at.x-cam.x),(float)(at.y+b.body().getHeight()*.5-cam.y),(float)(at.z-cam.z),1).mul(view);
                near=Math.min(near,-v.z);
            }
            g.depth=depth(c.projectionMatrix(),Math.max(.06,near-BEFORE));
            wrapped.add(g);
        }
        ROUND.keySet().retainAll(all.keySet());
        boolean glowing=!glows.isEmpty()&&!glowBox.empty(w,h);
        if(wrapped.isEmpty()&&!glowing)return;
        // the furthest first: a nearer one's aura is laid over it
        wrapped.sort((a,b)->Double.compare(b.away,a.away));
        // the frame's bodies first, so the auras are laid round them on the finished picture
        if(c.consumers() instanceof VertexConsumerProvider.Immediate im)im.drawCurrentLayer();
        int program=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM),array=GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        float[] clear=new float[4];GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE,clear);
        try{
            setup(mc,w,h);
            if(masks==null)masks=new Masks(VertexConsumerProvider.immediate(new BufferBuilder(4096)));
            int depth=main.getDepthAttachment();
            RenderSystem.clearColor(0,0,0,0);
            // (2.75.1) alone as well, while a time stop shows: the stopped world lays them back over itself in their own colours
            boolean alone=StandTimeStop.showing(delta);
            if(alone){
                if(!attachDepth(layerFbo,depth))throw new IllegalStateException("The screen's depth buffer cannot be shared");
                GlStateManager._viewport(0,0,w,h);RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,MinecraftClient.IS_SYSTEM_MAC);
            }
            // (2.223.0) every stand and user whole and solid, against no depth (none is attached: every part of them is
            // drawn, in any order) and as solid however faint their aura: everywhere they are, hidden or seen through one
            // another or not (no haze is drawn there)
            if(!wrapped.isEmpty()){
                target(fullFbo,w,h);RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,MinecraftClient.IS_SYSTEM_MAC);
                for(var b:bearers)if(b.kind()!=GLOW)body(mc,c,b.body(),1f,delta,masks);
                masks.inner.draw();
            }
            for(var g:wrapped){
                // the masks: each of the two bodies drawn again as it is, tested against the scene's depth
                mask(mc,c,g.stand,0,depth,delta,w,h);mask(mc,c,g.user,1,depth,delta,w,h);mask(mc,c,null,2,depth,delta,w,h);
                program=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);array=GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
                blurred(g.box,g.pixels,w,h,true);
                haze(g,main.fbo,seconds,w,h);if(alone)haze(g,layerFbo,seconds,w,h);
                things(g,main.fbo,view,c.projectionMatrix(),cam,seconds,delta,w,h);if(alone)things(g,layerFbo,view,c.projectionMatrix(),cam,seconds,delta,w,h);
                // (the next one's bodies are drawn by the game's own means)
                GL20.glUseProgram(program);GL30.glBindVertexArray(array);
            }
            if(glowing){
                mask(mc,c,null,0,depth,delta,w,h);mask(mc,c,null,1,depth,delta,w,h);mask(mc,c,null,2,depth,delta,w,h);
                for(var b:glows){body(mc,c,b.body(),b.strength(),delta,masks);glowedLast++;}
                masks.inner.draw();
                program=GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);array=GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
                blurred(glowBox,scale(h,c.projectionMatrix().m11(),glowAway),w,h,false);
                skyGlow(glowBox,main.fbo,w,h);if(alone)skyGlow(glowBox,layerFbo,w,h);
            }
            layered=alone;
            GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        }catch(Exception|LinkageError e){
            failed=true;drawnLast=glowedLast=0;layered=false;
            CelestialFall.LOGGER.error("The stand aura was switched off after a graphics error; stands glow without it",e);
        }finally{
            RenderSystem.disableScissor();GL11.glDepthRange(0,1);
            GL20.glUseProgram(program);GL30.glBindVertexArray(array);
            main.beginWrite(true);
            RenderSystem.clearColor(clear[0],clear[1],clear[2],clear[3]);
            RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();
            RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.enableCull();
        }
    }
    /** Mask {@code k}, sharing the scene's depth: only {@code b} in it (nothing, if null). All of it is emptied: a limb reaching beyond the box of the last one drawn in it must not show in this one's. */
    private static void mask(MinecraftClient mc,WorldRenderContext c,Bearer b,int k,int depth,float delta,int w,int h){
        if(!attachDepth(maskFbo[k],depth))throw new IllegalStateException("The screen's depth buffer cannot be shared");
        GlStateManager._viewport(0,0,w,h);RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,MinecraftClient.IS_SYSTEM_MAC);
        if(b==null)return;
        body(mc,c,b.body(),b.strength(),delta,masks);masks.inner.draw();drawnLast++;
    }
    /**
     * The masks blurred, within the box: close at half size (and the sky-blue glow's wide light with it), and, for the
     * auras, wide at quarter size.
     */
    private static void blurred(Box box,float pixels,int w,int h,boolean aura){
        RenderSystem.disableBlend();RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();RenderSystem.colorMask(true,true,true,true);
        int hw=Math.max(1,w/2),hh=Math.max(1,h/2),qw=Math.max(1,w/4),qh=Math.max(1,h/4);
        // the glow's targets empty outside the box: the hazes and the blur read beyond it, and must not find another's glow there
        for(int k=0;k<2;k++){
            target(haloFbo[k],hw,hh);RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,MinecraftClient.IS_SYSTEM_MAC);
            if(aura){target(wideFbo[k],qw,qh);RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT,MinecraftClient.IS_SYSTEM_MAC);}
        }
        box.only(w,h,2);
        use(pack);target(haloFbo[0],hw,hh);
        for(int k=0;k<3;k++)bind(k,maskTex[k]);
        pack.i("MaskA",0);pack.i("MaskB",1);pack.i("MaskC",2);pack.f("Texel",1f/w,1f/h);
        triangle();
        // the blur's 13 taps reach 7.5 steps each way: the glow's reach at that distance, in half-size pixels
        // (the sky-blue glow's further: GLOW_REACH)
        float step=MathHelper.clamp(REACH*pixels*.5f/7.5f,.6f,4f),far=MathHelper.clamp(GLOW_REACH*pixels*.5f/7.5f,.6f,12f);
        use(blur);blur.i("Src",0);
        target(haloFbo[1],hw,hh);bind(0,haloTex[0]);blur.f("Step",step/hw,0);blur.f("StepB",far/hw,0);triangle();
        target(haloFbo[0],hw,hh);bind(0,haloTex[1]);blur.f("Step",0,step/hh);blur.f("StepB",0,far/hh);triangle();
        if(aura){
            // (2.191.0) the wide glow the haze is made of: the close one blurred further, at quarter size, twice over
            box.only(w,h,4);
            float wide=wideStep(pixels);
            for(int pass=0;pass<2;pass++){
                target(wideFbo[0],qw,qh);bind(0,pass==0?haloTex[0]:wideTex[1]);blur.f("Step",wide/qw,0);blur.f("StepB",0,0);triangle();
                target(wideFbo[1],qw,qh);bind(0,wideTex[0]);blur.f("Step",0,wide/qh);triangle();
            }
        }
        RenderSystem.disableScissor();
    }
    private static void laid(){RenderSystem.enableBlend();RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE,GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);}
    /** A stand's haze round it and its user, laid on {@code fbo}. */
    private static void haze(Wrapped g,int fbo,double seconds,int w,int h){
        var b=g.one();var p=HAZES.get(b.look());
        use(p);target(fbo,w,h);
        bind(0,maskTex[0]);bind(1,maskTex[1]);bind(2,haloTex[0]);bind(3,noiseTex);bind(5,wideTex[1]);bind(6,fullTex);
        p.i("MaskA",0);p.i("MaskB",1);p.i("Halo",2);p.i("Noise",3);p.i("Wide",5);p.i("MaskF",6);
        p.f("Texel",1f/w,1f/h);p.f("Scale",g.pixels);p.f("Anchor",g.x,g.y);p.f("Round",g.round*LIES);
        p.f("Clock",clock(seconds));p.f("Seed",seed(owner(b)));p.f("Flare",MathHelper.clamp(b.flare(),0,1));p.f("Turned",b.turned());p.f("Cut",b.cut());p.f("Gain",1f,USER_GAIN);p.f("Room",g.box.room(w,h));
        if(b.look()==Look.GLITCH){float[] phase=flow(seconds);p.f("Phase",phase[0],phase[1],phase[2]);p.f("GlitchTime",(float)(seconds%600));}
        // (all of it as far as something just before the two: a wall or somebody nearer than that hides it)
        RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);GL11.glDepthRange(g.depth,g.depth);
        RenderSystem.depthMask(false);RenderSystem.disableCull();laid();
        g.box.only(w,h,1);triangle();RenderSystem.disableScissor();
        GL11.glDepthRange(0,1);RenderSystem.disableDepthTest();
    }
    private static java.util.UUID owner(Bearer b){
        var mc=MinecraftClient.getInstance();var e=mc.world==null?null:mc.world.getEntityById(b.owner());return (e==null?b.body():e).getUuid();
    }
    /** What goes round a stand and its user in its aura, against the scene's depth, on {@code fbo}. */
    private static void things(Wrapped g,int fbo,Matrix4f view,Matrix4f projection,Vec3d cam,double seconds,float delta,int w,int h){
        var look=g.one().look();var p=THINGS.get(look);if(p==null)return;
        use(p);target(fbo,w,h);
        RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(false);RenderSystem.disableCull();laid();
        p.f("View",view);p.f("Proj",projection);p.f("Clock",clock(seconds));p.f("Screen",w,h);p.f("Seed",seed(owner(g.one())));p.f("Cut",g.one().cut());
        bind(0,noiseTex);p.i("Noise",0);
        face(p,"FaceA",g.stand,view,cam,delta);face(p,"FaceB",g.user,view,cam,delta);
        for(var b:new Bearer[]{g.user,g.stand}){
            if(b==null)continue;
            var e=b.body();var at=b.at(delta);double away=at.add(0,e.getHeight()*.5,0).distanceTo(cam);
            float here=b.strength()*(1-MathHelper.clamp((float)(away-FADE_FROM)/(FADE_TO-FADE_FROM),0,1));if(here<.01f)continue;
            boolean stand=b.kind()==STAND;
            // (a user lying, swimming or gliding: nothing goes round them)
            if(!stand&&e.getHeight()<1.2f)continue;
            float yaw=(float)Math.toRadians(e instanceof LivingEntity l?MathHelper.lerpAngleDegrees(delta,l.prevBodyYaw,l.bodyYaw):e.getYaw());
            p.f("Base",(float)(at.x-cam.x),(float)(at.y-cam.y),(float)(at.z-cam.z));p.f("Face",-MathHelper.sin(yaw),MathHelper.cos(yaw));
            if(stand)p.f("Size",look.height,look.wide,look.deep);else p.f("Size",USER_HEIGHT,USER_WIDE,USER_DEEP);
            p.f("Role",stand?0:1);p.f("Here",here);p.f("Flare",MathHelper.clamp(b.flare(),0,1));p.f("Turned",b.turned());
            GL11.glDrawArrays(GL11.GL_TRIANGLES,0,look.vertices);
        }
    }
    /**
     * The face of one of the two for what goes round them (nothing of either's passes before it, things.glsl): where its
     * middle is from the camera, on the camera's axes, and how far it is turned to it (0 seen from behind, or nobody's).
     */
    private static void face(Program p,String name,Bearer b,Matrix4f view,Vec3d cam,float delta){
        if(b==null){p.f(name,0,0,0,0);return;}
        var e=b.body();var at=b.at(delta);boolean stand=b.kind()==STAND;
        float yaw=(float)Math.toRadians(!(e instanceof LivingEntity l)?e.getYaw():stand?MathHelper.lerpAngleDegrees(delta,l.prevBodyYaw,l.bodyYaw):MathHelper.lerpAngleDegrees(delta,l.prevHeadYaw,l.headYaw));
        var ahead=new Vec3d(-MathHelper.sin(yaw),0,MathHelper.cos(yaw));
        var to=at.add(ahead.multiply(.2)).add(0,stand?STAND_FACE:e.getStandingEyeHeight(),0).subtract(cam);
        var v=new Vector4f((float)to.x,(float)to.y,(float)to.z,1).mul(view);
        p.f(name,v.x,v.y,v.z,faces((float)-ahead.dotProduct(to.normalize())));
    }
    /** How far a face shows to the camera, whose way it looks being {@code towards} it (1) or away from it (-1): all of it well before it is seen from its side. */
    static float faces(float towards){float k=MathHelper.clamp((towards+.35f)/.4f,0,1);return k*k*(3-2*k);}
    /** The sky-blue glow round the bodies using a skill with a cutscene, laid on {@code fbo}. */
    private static void skyGlow(Box box,int fbo,int w,int h){
        use(sky);target(fbo,w,h);
        bind(2,haloTex[0]);bind(4,maskTex[2]);sky.i("Halo",2);sky.i("MaskC",4);sky.f("Texel",1f/w,1f/h);
        RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();laid();
        box.only(w,h,1);triangle();RenderSystem.disableScissor();
    }
    /**
     * One body into the mask bound now, {@code into}'s buffers: drawn as the game draws it at the moment {@code delta} (where
     * the world draws it, WorldRenderer.renderEntity; no shadow, no fire, no name tag), as solid as {@code strength}.
     */
    static void body(MinecraftClient mc,WorldRenderContext c,Entity e,float strength,float delta,Masks into){
        var dispatcher=mc.getEntityRenderDispatcher();var renderer=dispatcher.getRenderer(e);var cam=c.camera().getPos();
        double x=MathHelper.lerp(delta,e.lastRenderX,e.getX()),y=MathHelper.lerp(delta,e.lastRenderY,e.getY()),z=MathHelper.lerp(delta,e.lastRenderZ,e.getZ());
        float yaw=MathHelper.lerp(delta,e.prevYaw,e.getYaw());
        var off=renderer.getPositionOffset(e,delta);
        var m=c.matrixStack();m.push();
        m.translate(x-cam.x+off.x,y-cam.y+off.y,z-cam.z+off.z);
        into.alpha=MathHelper.clamp(strength,0,1);
        masking=true;
        try{renderer.render(e,yaw,delta,m,into,dispatcher.getLight(e,delta));}finally{masking=false;}
        m.pop();
    }
    /**
     * (2.200.0) Whether a body is being drawn into the aura's masks just now, not onto the screen: a renderer may leave
     * out of its aura what has left its body (Stone Free's forearm run out on its string, StoneFreeRenderer: the aura is
     * laid within a box round the body, and what reaches out of it would be cut off at the box's edge).
     */
    static boolean masking;

    /** The masks' buffers: every layer as the game draws it, but faded by the bearer's strength, and no name tags. */
    static final class Masks implements VertexConsumerProvider {
        final VertexConsumerProvider.Immediate inner;float alpha=1;
        Masks(VertexConsumerProvider.Immediate inner){this.inner=inner;}
        @Override public VertexConsumer getBuffer(RenderLayer layer){
            if(layer.toString().startsWith("RenderType[text"))return Nothing.INSTANCE;
            var vc=inner.getBuffer(layer);
            return alpha>=.999f?vc:new Faded(vc,alpha);
        }
    }
    /** A body drawn fainter: its alpha scaled (how solid it is in the mask). */
    private record Faded(VertexConsumer inner,float alpha) implements VertexConsumer {
        @Override public VertexConsumer vertex(double x,double y,double z){inner.vertex(x,y,z);return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){inner.color(r,g,b,Math.round(a*alpha));return this;}
        @Override public VertexConsumer texture(float u,float v){inner.texture(u,v);return this;}
        @Override public VertexConsumer overlay(int u,int v){inner.overlay(u,v);return this;}
        @Override public VertexConsumer light(int u,int v){inner.light(u,v);return this;}
        @Override public VertexConsumer normal(float x,float y,float z){inner.normal(x,y,z);return this;}
        @Override public void next(){inner.next();}
        @Override public void fixedColor(int r,int g,int b,int a){inner.fixedColor(r,g,b,Math.round(a*alpha));}
        @Override public void unfixColor(){inner.unfixColor();}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){
            inner.vertex(x,y,z,r,g,b,a*alpha,u,v,overlay,light,nx,ny,nz);
        }
    }
    /** Where a name tag goes: nowhere. */
    private static final class Nothing implements VertexConsumer {
        static final Nothing INSTANCE=new Nothing();
        @Override public VertexConsumer vertex(double x,double y,double z){return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer texture(float u,float v){return this;}
        @Override public VertexConsumer overlay(int u,int v){return this;}
        @Override public VertexConsumer light(int u,int v){return this;}
        @Override public VertexConsumer normal(float x,float y,float z){return this;}
        @Override public void next(){}
        @Override public void fixedColor(int r,int g,int b,int a){}
        @Override public void unfixColor(){}
        @Override public void vertex(float x,float y,float z,float r,float g,float b,float a,float u,float v,int overlay,int light,float nx,float ny,float nz){}
    }

    // ───────────────────────────── resources ─────────────────────────────

    private static void setup(MinecraftClient mc,int w,int h) throws Exception {
        if(vao==0){
            pack=new Program(mc,"fullscreen.vert","pack.frag");blur=new Program(mc,"fullscreen.vert","blur.frag");sky=new Program(mc,"fullscreen.vert","sky.frag");
            for(var l:Look.values()){
                HAZES.put(l,new Program(mc,"fullscreen.vert",l.haze()));
                if(l.vertices>0)THINGS.put(l,new Program(mc,l.key+".vert",l.key+".frag"));
            }
            vao=GL30.glGenVertexArrays();if(noiseTex==0)noiseTex=noise();
        }
        if(w==width&&h==height&&maskFbo[0]!=0)return;
        freeTargets();width=w;height=h;
        int hw=Math.max(1,w/2),hh=Math.max(1,h/2);
        for(int k=0;k<3;k++){maskTex[k]=texture(w,h,GL11.GL_RGBA8);maskFbo[k]=framebuffer(maskTex[k],false);}
        // (the blurred ones in half floats: how far a point is from the body is read out of their faint ends, where eight bits would show in steps)
        for(int k=0;k<2;k++){haloTex[k]=texture(hw,hh,GL30.GL_RGBA16F);haloFbo[k]=framebuffer(haloTex[k],true);}
        int qw=Math.max(1,w/4),qh=Math.max(1,h/4);
        for(int k=0;k<2;k++){wideTex[k]=texture(qw,qh,GL30.GL_RGBA16F);wideFbo[k]=framebuffer(wideTex[k],true);}
        layerTex=texture(w,h,GL11.GL_RGBA8);layerFbo=framebuffer(layerTex,true);
        // (2.223.0) the bodies whole: no depth
        fullTex=texture(w,h,GL11.GL_RGBA8);fullFbo=framebuffer(fullTex,true);
    }
    private static int noise(){
        int[] px=VfxNoise.abgr();int n=VfxNoise.SIZE;
        int t=TextureUtil.generateTextureId();GlStateManager._bindTexture(t);
        ByteBuffer data=org.lwjgl.system.MemoryUtil.memAlloc(n*n*4);
        try{
            for(int v:px)data.put((byte)(v&255)).put((byte)((v>>8)&255)).put((byte)((v>>16)&255)).put((byte)((v>>>24)&255));
            data.flip();
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT,4);GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH,0);GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS,0);GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS,0);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,n,n,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,data);
        }finally{org.lwjgl.system.MemoryUtil.memFree(data);}
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_LINEAR_MIPMAP_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_S,GL11.GL_REPEAT);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_T,GL11.GL_REPEAT);
        return t;
    }
    private static int texture(int w,int h,int format){
        int t=TextureUtil.generateTextureId();GlStateManager._bindTexture(t);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_LINEAR);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_S,GL13.GL_CLAMP_TO_EDGE);
        GlStateManager._texParameter(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_WRAP_T,GL13.GL_CLAMP_TO_EDGE);
        GlStateManager._texImage2D(GL11.GL_TEXTURE_2D,0,format,w,h,0,GL11.GL_RGBA,format==GL30.GL_RGBA16F?GL11.GL_FLOAT:GL11.GL_UNSIGNED_BYTE,(IntBuffer)null);
        return t;
    }
    /** A framebuffer drawing into one texture; {@code complete} checks it now (a mask's gets the screen's depth later). */
    private static int framebuffer(int color,boolean complete){
        int f=GlStateManager.glGenFramebuffers();GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER,f);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,GL30.GL_COLOR_ATTACHMENT0,GL11.GL_TEXTURE_2D,color,0);
        if(complete){
            int status=GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            if(status!=GL30.GL_FRAMEBUFFER_COMPLETE)throw new IllegalStateException("Incomplete aura framebuffer: "+status);
        }
        return f;
    }
    /** Binds a framebuffer with the screen's depth texture in it. */
    private static boolean attachDepth(int fbo,int depth){
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER,fbo);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER,GL30.GL_DEPTH_ATTACHMENT,GL11.GL_TEXTURE_2D,depth,0);
        return GlStateManager.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER)==GL30.GL_FRAMEBUFFER_COMPLETE;
    }
    private static void freeTargets(){
        for(int[][] two:new int[][][]{{maskFbo,maskTex},{haloFbo,haloTex},{wideFbo,wideTex}})for(int k=0;k<two[0].length;k++){
            if(two[0][k]!=0)GlStateManager._glDeleteFramebuffers(two[0][k]);if(two[1][k]!=0)TextureUtil.releaseTextureId(two[1][k]);
            two[0][k]=two[1][k]=0;
        }
        if(layerFbo!=0)GlStateManager._glDeleteFramebuffers(layerFbo);if(layerTex!=0)TextureUtil.releaseTextureId(layerTex);
        layerFbo=layerTex=0;layered=false;
        if(fullFbo!=0)GlStateManager._glDeleteFramebuffers(fullFbo);if(fullTex!=0)TextureUtil.releaseTextureId(fullTex);
        fullFbo=fullTex=0;
        width=height=0;
    }

    // ───────────────────────────── GL helpers ─────────────────────────────

    /** A shader program of the auras', and where its uniforms are (one it has not is left alone). */
    private static final class Program {
        final int id;private final Map<String,Integer> at=new HashMap<>();
        Program(MinecraftClient mc,String vertex,String fragment)throws Exception{
            int vs=compile(mc,GL20.GL_VERTEX_SHADER,vertex),fs=0,p=0;
            try{
                fs=compile(mc,GL20.GL_FRAGMENT_SHADER,fragment);
                p=GL20.glCreateProgram();GL20.glAttachShader(p,vs);GL20.glAttachShader(p,fs);
                GL20.glLinkProgram(p);
                if(GL20.glGetProgrami(p,GL20.GL_LINK_STATUS)==GL11.GL_FALSE)throw new IllegalStateException(vertex+", "+fragment+": "+GL20.glGetProgramInfoLog(p));
                id=p;p=0;
            }finally{GL20.glDeleteShader(vs);if(fs!=0)GL20.glDeleteShader(fs);if(p!=0)GL20.glDeleteProgram(p);}
        }
        private int at(String name){return at.computeIfAbsent(name,n->GL20.glGetUniformLocation(id,n));}
        void i(String name,int v){GL20.glUniform1i(at(name),v);}
        void f(String name,float v){GL20.glUniform1f(at(name),v);}
        void f(String name,float a,float b){GL20.glUniform2f(at(name),a,b);}
        void f(String name,float a,float b,float c){GL20.glUniform3f(at(name),a,b,c);}
        void f(String name,float a,float b,float c,float d){GL20.glUniform4f(at(name),a,b,c,d);}
        void f(String name,float[] v){f(name,v[0],v[1],v[2],v[3]);}
        void f(String name,Matrix4f m){try(var stack=MemoryStack.stackPush()){GL20.glUniformMatrix4fv(at(name),false,m.get(stack.mallocFloat(16)));}}
    }
    private static int compile(MinecraftClient mc,int type,String file) throws Exception {
        String source=source(mc,file);
        int shader=GL20.glCreateShader(type);
        GL20.glShaderSource(shader,source);GL20.glCompileShader(shader);
        if(GL20.glGetShaderi(shader,GL20.GL_COMPILE_STATUS)==GL11.GL_FALSE){String error=GL20.glGetShaderInfoLog(shader);GL20.glDeleteShader(shader);throw new IllegalStateException(file+": "+error);}
        return shader;
    }
    /** A shader's source, a line {@code //#include NAME} in it standing for the file of that name. */
    private static String source(MinecraftClient mc,String file) throws Exception {
        String text;
        try(var stream=mc.getResourceManager().getResource(CelestialFall.id("shaders/aura/"+file)).orElseThrow().getInputStream()){text=new String(stream.readAllBytes(),StandardCharsets.UTF_8);}
        var out=new StringBuilder();
        for(String line:text.split("\n",-1))out.append(line.startsWith("//#include ")?source(mc,line.substring(11).trim()):line).append('\n');
        return out.toString();
    }
    private static void target(int fbo,int w,int h){GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER,fbo);GlStateManager._viewport(0,0,w,h);}
    private static void use(Program p){GL20.glUseProgram(p.id);GL30.glBindVertexArray(vao);}
    private static void bind(int unit,int texture){GlStateManager._activeTexture(GL13.GL_TEXTURE0+unit);GlStateManager._bindTexture(texture);}
    private static void triangle(){GL11.glDrawArrays(GL11.GL_TRIANGLES,0,3);}
}
