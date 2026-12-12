package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;

/**
 * Crazy Diamond's beatdown's painted backdrops (2.177.0, user request: "이걸로 만들어줘 배경도 저거랑 똑같이" with the
 * clip of the anime's beating of Angelo; "러시 시작부터 배경을 새로 그려 저 비트다운 배경"): from its lunge on, the shots of
 * its cutscene's camera are not the world's but painted, as the clip's, drawn anew here (none of the clip's pictures:
 * shaders/core/diamond_beatdown_stage, its modes):
 * <ol>
 * <li>the lunge: deep red and black, speed lines bursting out at the lens, thin white slashes flashing across;</li>
 * <li>their face from beside them: violet to pale mauve, streaks rushing past from the stand's side (the right), haze, the fists' light pulsing there;</li>
 * <li>them from in front (the stand's own eyes): a green crystal space bright behind them and deep at the edges, streaming out, speed lines, sharp crystal shards flying out past the lens, pink lightning behind them, the light of the blows gathering round them, golden fire rising round the frame for the last;</li>
 * <li>the blast of its last blow over everything: a white-hot core, rays turning and flickering, shock rings, dark shards flung at the lens, burning out to white;</li>
 * <li>the boom: the light broken like glass round the centre, sharp shards rushing in, the rock closed under them.</li>
 * </ol>
 * (2.178.0, all of them made anew: "그리고 내가 말한거 빼도 전부 다 이상하니까 멋있게 바꿔") The first shot (the world,
 * from the one struck's eyes up at the stand) is not painted, only sunk in the glare's shadow round its edges.
 * The world is left out of the frame through them (its blocks, sky, weather, particles, shadows, and everyone but the one
 * struck: the mixins ask {@link #hidden}), the backdrop laid before anyone is drawn and the two drawn in full light (it
 * has no sun nor shade); the blast and the shards are laid over the whole frame as the HUD's first thing (CinematicHud).
 * Only on the cutscene's own camera (its user's and the one struck's); everyone else sees the world.
 */
public final class DiamondStage {
    private static ShaderProgram program;
    private DiamondStage(){}
    public static final int LUNGE=1,SIDE=2,FRONT=3,BLAST=4,SHARDS=5,GLARE=6;

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("diamond_beatdown_stage"),VertexFormats.POSITION_TEXTURE_COLOR,p->program=p));
        WorldRenderEvents.BEFORE_ENTITIES.register(DiamondStage::backdrop);
    }

    /** The beatdown whose painted shot this client's camera shows now (null if none). */
    static DiamondBeatdown.Beat painting(float delta){
        var b=DiamondBeatdown.onCamera();if(b==null)return null;
        return DiamondBeatdown.painted(b,b.age(delta))?b:null;
    }
    /** Whether the world is left out of this client's frame now (a painted shot of Crazy Diamond's beatdown is on its camera). */
    public static boolean hidden(){return painting(MinecraftClient.getInstance().getTickDelta())!=null;}
    /** The light the bodies are drawn in through a painted shot (full: it has no sun nor shade), or -1 for the world's own. */
    public static int light(Entity e){return hidden()?0xF000F0:-1;}

    /** Which backdrop the shot at {@code t} paints (0: none). */
    static int backdrop(float t){
        if(t<DiamondBeatdown.LUNGE)return 0;
        if(t<DiamondBeatdown.SIDE)return LUNGE;
        if(t<DiamondBeatdown.FRONT)return SIDE;
        return FRONT;
    }
    /**
     * How strongly the fists' light pulses at {@code t}: (2.178.0) the cutscene's own fists (DiamondBarrage), each as it
     * lands, a heavy one most; the fourth shot's forty a second each a flicker (all of them together a steady light).
     */
    static float fistsLight(DiamondBeatdown.Beat b,float t){
        float w=0;boolean front=t>=DiamondBeatdown.FRONT;
        for(var blow:DiamondBarrage.blows(b,t,4))
            w+=(blow.heavy()?1f:front?.16f:.6f)*FxLib.kick(t,blow.at(),front?.045f:.07f);
        return Math.min(1,w);
    }
    /** How far the light has gathered round them at {@code t} (the front shot's: some from its first frame, as the clip's, more from GOLD to the last blow). */
    static float gathered(float t){return LIT+(.85f-LIT)*DiamondBeatdown.smooth((t-DiamondBeatdown.GOLD)/(DiamondBeatdown.FINAL-DiamondBeatdown.GOLD));}
    /** (2.177.0) The front shot's light round them from its first frame (the clip's blows light it white and yellow throughout). */
    static final float LIT=.3f;
    /** How far the blast has burnt out to white at {@code t}: as the light breaks, more and more, white by the boom. */
    static float burnt(float t){
        return Math.min(1,.25f+.45f*DiamondBeatdown.smooth((t-DiamondBeatdown.FINAL)/1.3f)+.5f*DiamondBeatdown.smooth((t-(DiamondBeatdown.FUSED-.3f))/.3f));
    }
    /**
     * How much of the frame the blast has (0 to 1; the shader grows it out of the middle, the edges last), out at the boom:
     * (2.177.0) from BLAST_FROM, as all its arms are in, over BLAST_TIME, as the clip's light whites it out from the middle
     * (6.11 to 6.27 s), over the last blow's number and the ground flung up at the lens as it lands.
     */
    static float blast(DiamondBeatdown.Beat b,float t){
        if(b.killed&&t>DiamondBeatdown.FINAL+.6f)return 1-DiamondBeatdown.smooth((t-(DiamondBeatdown.FINAL+.6f))/.2f);
        return DiamondBeatdown.smooth((t-BLAST_FROM)/BLAST_TIME)*(t<DiamondBeatdown.FUSED?1:0);
    }
    static final float BLAST_FROM=DiamondBeatdown.FINAL-.08f,BLAST_TIME=.15f;
    /** How much of the frame the shards have: from the boom until the cut to the rock (out over two frames). */
    static float shards(DiamondBeatdown.Beat b,float t){
        if(b.killed||t<DiamondBeatdown.FUSED)return 0;
        return 1-DiamondBeatdown.smooth((t-(DiamondBeatdown.ROCK_SHOT-.03f))/.06f);
    }

    /** The backdrop, laid over the cleared frame before anyone is drawn (no depth: everyone drawn after is in front of it). */
    private static void backdrop(WorldRenderContext c){
        if(program!=null&&warmed!=program){warm();warmed=program;}
        float delta=c.tickDelta();var b=painting(delta);if(b==null||program==null)return;
        float t=b.age(delta);int mode=backdrop(t);if(mode==0)return;
        float age=t-(mode==LUNGE?DiamondBeatdown.LUNGE:mode==SIDE?DiamondBeatdown.SIDE:DiamondBeatdown.FRONT);
        float glow=mode==SIDE?fistsLight(b,t):mode==FRONT?Math.min(1,gathered(t)+.3f*fistsLight(b,t)):0;
        draw(mode,age,glow,1,b,t,.5f,mode==LUNGE?.6f:mode==FRONT?FRONT_CENTRE:.5f);
    }
    /** (2.178.0) How high on the frame the fourth shot's light bursts from (their chest, as its eye looks: 0 to 1 up it). */
    static final float FRONT_CENTRE=.5f;
    /**
     * (2.178.0) How much of the glare's shadow is over the first shot at {@code t} (the world under the stand's glare, its
     * edges sunk in a moving mauve shadow): in as it lands, until the lunge's painted shot has the frame.
     */
    static float glare(DiamondBeatdown.Beat b,float t){
        if(!b.scene||t<DiamondBeatdown.LANDS||t>=DiamondBeatdown.LUNGE)return 0;
        return DiamondBeatdown.smooth((t-DiamondBeatdown.LANDS)/.18f);
    }
    /** The glare, the blast and the shards over the whole frame (CinematicHud: its user's and the one struck's, as the HUD's first thing). */
    public static void overlay(float delta){
        var b=DiamondBeatdown.onCamera();if(b==null||program==null)return;
        float t=b.age(delta);if(t>=b.over())return;
        float glare=glare(b,t);
        if(glare>.003f)draw(GLARE,t-DiamondBeatdown.LANDS,0,glare,b,t,.5f,.5f);
        float blast=blast(b,t),shards=shards(b,t);
        if(blast>.003f)draw(BLAST,t-DiamondBeatdown.FINAL,burnt(t),blast,b,t,.5f,.5f);
        if(shards>.003f)draw(SHARDS,t-DiamondBeatdown.FUSED,FxLib.kick(t,DiamondBeatdown.FUSED,.06f)*.8f,shards,b,t,.5f,.5f);
    }
    /**
     * (2.177.0) The program drawn once on the first frame of a world after it is (re)loaded, on one pixel and unseen: the
     * driver builds its code then, not on the lunge's first frame (where the capture saw the client stop for 0.12 s).
     */
    private static ShaderProgram warmed;
    private static void warm(){
        var window=MinecraftClient.getInstance().getWindow();
        float px=2f/Math.max(1,window.getFramebufferWidth()),py=2f/Math.max(1,window.getFramebufferHeight());
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        var mu=program.getUniform("Mode");if(mu!=null)mu.set(FRONT);
        set("Alpha",0);
        RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(()->program);
        var buf=Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
        buf.vertex(-1,-1,0).texture(0,0).color(1f,1f,1f,0f).next();
        buf.vertex(-1+px,-1,0).texture(1,0).color(1f,1f,1f,0f).next();
        buf.vertex(-1+px,-1+py,0).texture(1,1).color(1f,1f,1f,0f).next();
        buf.vertex(-1,-1+py,0).texture(0,1).color(1f,1f,1f,0f).next();
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();
    }
    private static void draw(int mode,float age,float glow,float alpha,DiamondBeatdown.Beat b,float t,float cx,float cy){
        var mc=MinecraftClient.getInstance();var window=mc.getWindow();
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        var mu=program.getUniform("Mode");if(mu!=null)mu.set(mode);
        set("Age",age);set("Seed",(b.seed&1023)/97f);set("Center",cx,cy);
        int g=ground(b,mc);set("Ground",(g>>16&255)/255f,(g>>8&255)/255f,(g&255)/255f);
        set("Glow",glow);set("Alpha",alpha);
        var j=DiamondBeatdown.jolt(b,t);set("Jolt",(float)(j.right()*.35),(float)(j.up()*.35));
        RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(()->program);
        var buf=Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
        buf.vertex(-1,-1,0).texture(0,0).color(1f,1f,1f,1f).next();
        buf.vertex(1,-1,0).texture(1,0).color(1f,1f,1f,1f).next();
        buf.vertex(1,1,0).texture(1,1).color(1f,1f,1f,1f).next();
        buf.vertex(-1,1,0).texture(0,1).color(1f,1f,1f,1f).next();
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();
    }
    private static void set(String name,float... v){
        var u=program.getUniform(name);if(u==null)return;
        if(v.length==1)u.set(v[0]);else if(v.length==2)u.set(v[0],v[1]);else u.set(v[0],v[1],v[2]);
    }
    /** The colour of the ground's blocks where the rock closes (0xRRGGBB, as a map draws them; grass's green if none is found). */
    static int ground(DiamondBeatdown.Beat b,MinecraftClient mc){
        if(b.groundColour!=0)return b.groundColour;
        int c=0x7fb238;
        if(mc.world!=null&&b.rock!=null){
            var pos=BlockPos.ofFloored(b.rock.x,b.rock.y-.2,b.rock.z);
            for(int i=0;i<4;i++,pos=pos.down()){
                var st=mc.world.getBlockState(pos);if(st.isAir())continue;
                var mapColor=st.getMapColor(mc.world,pos);
                if(mapColor!=null&&mapColor!=MapColor.CLEAR){c=mapColor.color;break;}
            }
        }
        b.groundColour=c;return c;
    }
}
