package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;

/**
 * Crazy Diamond's beatdown's painted backdrops (2.177.0, made anew in 2.178.0; none in 2.179.0 and 2.180.0; 2.181.0 user
 * requests: "이제 여기서 초기처럼 배경을 넣고 1인칭으로 때리는거 다시 만들어보자", then with the clip of the anime's beating of
 * Angelo again: "벽 소환하는 건 유지하되 그냥 컷씬 전체를 이거랑 똑같이 만들면 안되나?"): each shot's backdrop as the clip's,
 * drawn anew (shaders/core/diamond_beatdown_stage; none of the clip's pictures). No fire, nothing burning (the user, of an
 * earlier draft: "화면에 불타는 효과는 빼라").
 * <ul>
 * <li>Its glare, from their eyes: a mauve-grey wall of scalloped clouds outlined in brown, rain falling, the corners in
 * shadow (mode 1).</li>
 * <li>Its lunge: dark brown, speed lines in maroon and brown bursting out of it at the lens, white shafts (2).</li>
 * <li>Their face beaten: dark olive streaks rushing past slantwise, the fists' yellow light on their side (3).</li>
 * <li>From its own eyes: green crystal chunks round a white-yellow light, speed lines, a yellow light filling in round
 * them toward its last blow (4).</li>
 * <li>Its last blow's burst, over everything: rays of yellow and white, shards of light, white (5); broken into shards of
 * glass flying off their hand out of the rock (6).</li>
 * </ul>
 * The world is left out of the frame through the painted shots (its blocks, sky, weather, particles, shadows, and
 * everyone but the one struck and its stand: the mixins ask {@link #hidden}, DiamondBeatdown.hidden; the rock too:
 * DiamondBeatdownFx); the backdrop is laid before anyone is drawn (no depth), so they and every effect are in front of
 * it, drawn in full light (it has no sun nor shade). The burst and the shards are laid over the whole screen, the HUD's
 * pass (CinematicHud). Only on the cutscene's own camera (its user's and the one struck's); everyone else sees the world.
 */
public final class DiamondStage {
    private static ShaderProgram program;
    private DiamondStage(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("diamond_beatdown_stage"),VertexFormats.POSITION_TEXTURE_COLOR,p->program=p));
        WorldRenderEvents.BEFORE_ENTITIES.register(DiamondStage::backdrop);
    }

    /** The beatdown whose painted shot this client's camera shows now (null if none). */
    static DiamondBeatdown.Beat painting(float delta){
        var b=DiamondBeatdown.onCamera();if(b==null)return null;
        return DiamondBeatdown.painted(b,b.age(delta))?b:null;
    }
    /** The beatdown whose shot of their hand out of the rock this client's camera shows now (null if none): no stand is in it. */
    static DiamondBeatdown.Beat handing(float delta){
        var b=DiamondBeatdown.onCamera();if(b==null)return null;
        return DiamondBeatdown.handShot(b,b.age(delta))?b:null;
    }
    /** Whether the world is left out of this client's frame now (a painted shot of Crazy Diamond's beatdown is on its camera). */
    public static boolean hidden(){return painting(MinecraftClient.getInstance().getTickDelta())!=null;}
    /** The beatdown whose shot on this client's camera has no stand in it now (their face beaten, their hand out of the rock), or null. */
    static DiamondBeatdown.Beat standless(float delta){
        var b=DiamondBeatdown.onCamera();return DiamondBeatdown.standHidden(b,delta)?b:null;
    }
    /** Whether no stand is in this client's frame now but its beatdown's own (its painted shots) or none (their face, their hand out of the rock). */
    public static boolean standsOut(){float d=MinecraftClient.getInstance().getTickDelta();return painting(d)!=null||handing(d)!=null;}
    /** The light the bodies are drawn in through a painted shot (full: it has no sun nor shade), or -1 for the world's own. */
    public static int light(Entity e){return hidden()?0xF000F0:-1;}

    /** The painted shot's mode at {@code t} (the shader's: 1 the glare, 2 the lunge, 3 the face, 4 from its own eyes). */
    static int mode(float t){
        return t<DiamondBeatdown.LUNGE?1:t<DiamondBeatdown.FACE1?2:t<DiamondBeatdown.POV_FROM?3:4;
    }
    /** When the painted shot at {@code t} began (its backdrop's own clock runs from then). */
    static float since(float t){
        return t<DiamondBeatdown.LUNGE?DiamondBeatdown.SURGE:t<DiamondBeatdown.FACE1?DiamondBeatdown.LUNGE:t<DiamondBeatdown.POV_FROM?DiamondBeatdown.FACE1:DiamondBeatdown.POV_FROM;
    }
    /**
     * How hard the blows light the backdrop at {@code t} (0 to 1): the great blow, each fist of the rush as it lands (a
     * heavy one most) from their eyes and on their face, from its own eyes the flurry's fists each a flicker (all of them
     * together a steady swell, a heavy one a beat), its last blow hardest.
     */
    static float swell(DiamondBeatdown.Beat b,float t){
        float w=FxLib.kick(t,DiamondBeatdown.FIRST,.16f)+.5f*FxLib.kick(t,DiamondBeatdown.SLAMMED,.1f)+FxLib.kick(t,DiamondBeatdown.FINAL,.24f);
        if(DiamondBeatdown.pov(b,t)){
            // nearly sixty a second: together a steady swell (each one's own flicker would be a strobe), a heavy one a beat
            w+=.35f*Ease.smooth(t,DiamondFlurry.FROM-.05f,DiamondFlurry.FROM+.1f)*(1-Ease.smooth(t,DiamondBeatdown.DRAW,DiamondBeatdown.LOADED));
            for(var x:DiamondFlurry.blows(b,t,24))if(x.heavy())w+=.45f*FxLib.kick(t,x.at(),.07f);
        }else{
            int n=DiamondBeatdown.fists(b,t);
            for(int k=Math.max(0,n-4);k<n;k++)
                w+=(DiamondRushHits.heavy(k,b.seed)?.65f:.32f)*FxLib.kick(t,DiamondBeatdown.fistAt(b,k),.09f);
        }
        return Math.min(1,w);
    }
    /** The clip's yellow light filling in round the crystals from its own eyes (0 to 1): from the clip's 5.0 s, nearly full as its last blow comes. */
    static float light(float t){return Ease.smooth(t,5.8f,6.7f);}
    /**
     * Where each painted shot bursts from (0 to 1 across and up the frame): its glare's light behind its head, its lunge
     * at its face, their face's streaks round it, from its own eyes at them.
     */
    static float[] centre(float t){
        int m=mode(t);
        return m==1?new float[]{.5f,.62f}:m==2?new float[]{.5f,.58f}:m==3?new float[]{.42f,.55f}:new float[]{.5f,.5f};
    }
    /** The way their face's streaks rush on the screen in each of its four cuts (the clip's: slantwise, from the fists' side). */
    static final float[][] STREAKS={{-1,-.38f},{-1,.42f},{-1,-.2f},{-1,.3f}};
    static float[] streaks(float t){
        int c=t<DiamondBeatdown.FACE2?0:t<DiamondBeatdown.FACE3?1:t<DiamondBeatdown.FACE4?2:3;
        float[] d=STREAKS[c];float n=(float)Math.hypot(d[0],d[1]);return new float[]{d[0]/n,d[1]/n};
    }

    /** The backdrop, laid over the cleared frame before anyone is drawn (no depth: everyone drawn after is in front of it). */
    private static void backdrop(WorldRenderContext c){
        if(program!=null&&warmed!=program){warm();warmed=program;}
        float delta=c.tickDelta();var b=painting(delta);if(b==null||program==null)return;
        float t=b.age(delta);
        var window=MinecraftClient.getInstance().getWindow();
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        seti("Mode",mode(t));
        set("Age",t-since(t));set("Seed",(b.seed&1023)/97f);
        float[] ct=centre(t);set("Center",ct[0],ct[1]);
        set("Glow",swell(b,t));set("Light",light(t));
        float[] d=streaks(t);set("Dir",d[0],d[1]);
        set("Alpha",1);
        var j=DiamondBeatdown.jolt(b,t);set("Jolt",(float)(j.right()*.35),(float)(j.up()*.35));
        quad(1);
    }

    /**
     * Its last blow's burst over the whole screen (the clip's fifth shot): in over FINAL's first frames (them on its fist
     * seen through it a moment), whiter and whiter with flickers, all white a moment; then broken into shards of glass
     * (the clip's sixth), flying off and see-through, their hand out of the rock under them, gone by CLEAR.
     */
    static final float BURST_IN=.12f;
    /** How white the burst is at {@code t} (0 to 1): yellow at first, whiter (with flickers of white), all white by WHITE. */
    static final float WHITE=8.25f;
    static float white(float t){
        float w=Ease.smooth(t,DiamondBeatdown.FINAL+.25f,WHITE);
        // flickers of white (the clip's 6.7 to 7.4 s)
        w+=.35f*FxLib.kick(t,7.7f,.06f)+.3f*FxLib.kick(t,7.9f,.05f)+.4f*FxLib.kick(t,8.07f,.05f);
        return Math.min(1,w);
    }
    /** Called from CinematicHud on its cutscene's camera: the burst and the shards, over the whole screen. */
    static void overlay(DiamondBeatdown.Beat b,float delta){
        if(program==null)return;
        float t=b.age(delta);
        if(t<DiamondBeatdown.FINAL||t>=DiamondBeatdown.CLEAR||b.cut&&!Float.isNaN(b.ended)&&t>=b.ended)return;
        var window=MinecraftClient.getInstance().getWindow();
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        set("Seed",(b.seed&1023)/97f);set("Center",.5f,.5f);set("Light",0);set("Dir",0,-1);
        var j=DiamondBeatdown.jolt(b,t);set("Jolt",(float)(j.right()*.35),(float)(j.up()*.35));
        if(t<DiamondBeatdown.SHARDS){
            seti("Mode",5);set("Age",t-DiamondBeatdown.FINAL);set("Glow",white(t));
            set("Alpha",Ease.smooth(t,DiamondBeatdown.FINAL-.01f,DiamondBeatdown.FINAL+BURST_IN));
        }else{
            seti("Mode",6);set("Age",t-DiamondBeatdown.SHARDS);
            set("Glow",Ease.smooth(t,DiamondBeatdown.SHARDS+.04f,DiamondBeatdown.CLEAR));set("Alpha",1);
        }
        quad(1);
    }
    /**
     * (2.177.0) The program drawn once on the first frame of a world after it is (re)loaded, on one pixel and unseen: the
     * driver builds its code then, not on the first painted frame (where a capture saw the client stop for 0.12 s).
     */
    private static ShaderProgram warmed;
    private static void warm(){
        var window=MinecraftClient.getInstance().getWindow();
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        for(int m=1;m<=6;m++){seti("Mode",m);quad(0);}
    }
    /** One quad over the whole screen (or, {@code alpha} 0, over one pixel and unseen), no depth. */
    private static void quad(float alpha){
        var window=MinecraftClient.getInstance().getWindow();
        float x1=alpha>0?1:-1+2f/Math.max(1,window.getFramebufferWidth()),y1=alpha>0?1:-1+2f/Math.max(1,window.getFramebufferHeight());
        RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(()->program);
        var buf=Tessellator.getInstance().getBuffer();
        buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
        buf.vertex(-1,-1,0).texture(0,0).color(1f,1f,1f,alpha).next();
        buf.vertex(x1,-1,0).texture(1,0).color(1f,1f,1f,alpha).next();
        buf.vertex(x1,y1,0).texture(1,1).color(1f,1f,1f,alpha).next();
        buf.vertex(-1,y1,0).texture(0,1).color(1f,1f,1f,alpha).next();
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();
    }
    private static void set(String name,float... v){
        var u=program.getUniform(name);if(u==null)return;
        if(v.length==1)u.set(v[0]);else if(v.length==2)u.set(v[0],v[1]);else u.set(v[0],v[1],v[2]);
    }
    private static void seti(String name,int v){var u=program.getUniform(name);if(u!=null)u.set(v);}
}
