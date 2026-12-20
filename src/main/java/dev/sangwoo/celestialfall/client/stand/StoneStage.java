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
 * Stone Free's beatdown's painted backdrops (2.212.0): its painted shots as the clip's (the storyboard's ③ and ⑤
 * (2.216.0), ⑤′ (2.213.0), ⑥, ⑦ and ⑧; the rest of it is the world's), drawn anew (shaders/core/stone_beatdown_stage;
 * none of the clip's pictures).
 * <ul>
 * <li>(2.216.0) Its user named, the stand leaning in on their left shoulder (③): the clip's red room, crimson wall
 * panels, a pale strip light across the top on the left, darker toward the bottom (5).</li>
 * <li>(2.216.0) The rush through the fence (⑤): a pink haze beyond it; (2.217.0) thin pale yellow and white lines drawn
 * in on where its fists land (their face), a new set many times a second; the fence itself in the world (StoneCage) (4).</li>
 * <li>(2.213.0) Their face beaten from right in front of it (⑤′): upright stripes in salmon red, crimson, maroon and
 * pale pink, thin white ones among them, a few of deep blue and sky blue to one side, rushing down; white flecks drifting
 * over them, a few broad pale streaks of light shooting across on the slant; lighter behind their head (3).</li>
 * <li>The two from the side as the rush ends and both draw back for the last blow (⑥): (2.217.0) a dark red-brown, thin
 * uneven lines rushing across it the way away from the one struck (1).</li>
 * <li>The last blow throwing them up (⑦ ⑧): (2.217.0) bright behind them, a deep violet out at the sides, thin lines
 * rushing down over it (2).</li>
 * </ul>
 * The world is left out of the frame through them (its blocks, sky, weather, particles, shadows, and everyone but its two
 * and its stand: the mixins ask {@link #hidden}, StoneBeatdown.hidden); the backdrop is laid before anyone is drawn (no
 * depth), so they and every effect are in front of it, drawn in full light. Only on the cutscene's own camera (its user's
 * and the one struck's); everyone else sees the world.
 */
public final class StoneStage {
    private static ShaderProgram program;
    private StoneStage(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("stone_beatdown_stage"),VertexFormats.POSITION_TEXTURE_COLOR,p->program=p));
        WorldRenderEvents.BEFORE_ENTITIES.register(StoneStage::backdrop);
    }

    /** The beatdown whose painted shot this client's camera shows now (null if none). */
    static StoneBeatdown.Beat painting(float delta){
        var b=StoneBeatdown.onCamera();if(b==null)return null;
        return StoneBeatdown.painted(b,b.age(delta))?b:null;
    }
    /** Whether the world is left out of this client's frame now (a painted shot of Stone Free's beatdown is on its camera). */
    public static boolean hidden(){return painting(MinecraftClient.getInstance().getTickDelta())!=null;}
    /** Whether no stand is in this client's frame now but its beatdown's own (its painted shots). */
    public static boolean standsOut(){return hidden();}
    /** The light the bodies are drawn in through a painted shot (full: it has no sun nor shade), or -1 for the world's own. */
    public static int light(Entity e){return hidden()?0xF000F0:-1;}

    /** How many backdrops it has (StoneBeatdown.painting). */
    static final int MODES=5;
    /** When the shot of each backdrop starts (its own clock counts from then). */
    static float since(int mode){
        return switch(mode){
            case 1->StoneBeatdown.SIDE_FROM;case 2->StoneBeatdown.FLY;case 4->StoneBeatdown.RUSH;case 5->StoneBeatdown.NAME;
            default->StoneBeatdown.POV_FROM;
        };
    }
    /** How hard the blows light the backdrop at {@code t} (0 to 1): each fist of the rush as it lands (a heavy one most; (2.213.0) in its face shot, its flurry's), its last blow hardest. */
    static float swell(StoneBeatdown.Beat b,float t){
        if(StoneBeatdown.pov(b,t)){
            float w=0;
            for(var x:StoneFlurry.felt(b,t))w+=(x.heavy()?(x.k()>=StoneFlurry.BUTTON?1f:.7f):.1f)*FxLib.kick(t,x.at(),x.heavy()?.1f:.05f);
            return Math.min(1,w);
        }
        float w=FxLib.kick(t,StoneBeatdown.FINAL,.24f);
        int n=StoneBeatdown.fists(b,t);
        // ((2.218.0, the user: "타격감이 너무 적고") harder: before, .6 and .26)
        for(int k=Math.max(0,n-4);k<=Math.min(StoneBeatdown.FISTS-1,n);k++)w+=(DiamondRushHits.heavy(k,b.seed)?.95f:.4f)*FxLib.kick(t,StoneBeatdown.fistAt(b,k),.09f);
        // (2.218.0) let down as ⑤ cuts to the face shot (it starts dark there)
        if(t<StoneBeatdown.POV_FROM)w*=1-Ease.smooth(t,StoneBeatdown.POV_FROM-.04f,StoneBeatdown.POV_FROM);
        return Math.min(1,w);
    }
    /**
     * The way the streaks rush on the screen (unit): across it (⑥) away from the one struck, whichever side of the frame
     * they are on (the way to them is its user's facing; (2.214.0) looking back along it, to the left); down it (⑦ ⑧, and
     * (2.213.0) ⑤′).
     */
    static float[] dir(StoneBeatdown.Beat b,int mode,net.minecraft.client.render.Camera camera){
        if(mode!=1)return new float[]{0,-1};
        var h=camera.getHorizontalPlane();
        // the frame's right in the world: the facing turned a quarter to the right
        double s=b.f.x*-h.z()+b.f.z*h.x();
        // ((2.214.0) looking back along the way to them, its user from where they are struck: across it to the left)
        if(Math.abs(s)<.35)return new float[]{-1,0};
        return new float[]{s>0?-1:1,0};
    }

    /** The backdrop, laid over the cleared frame before anyone is drawn (no depth: everyone drawn after is in front of it). */
    private static void backdrop(WorldRenderContext c){
        if(program!=null&&warmed!=program){warm();warmed=program;}
        float delta=c.tickDelta();var b=painting(delta);if(b==null||program==null)return;
        float t=b.age(delta);int mode=StoneBeatdown.painting(b,t);if(mode==0)return;
        var window=MinecraftClient.getInstance().getWindow();
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        seti("Mode",mode);
        set("Age",t-since(mode));set("Seed",(b.seed&1023)/97f);
        // ((2.217.0) ⑤'s lines drawn in on where its fists land: their face, wherever it is in the frame; before, out from
        // beside its user's face)
        if(mode==4){var f=StoneBeatdown.faceInFrame(b,t,window.getFramebufferWidth()/(double)Math.max(1,window.getFramebufferHeight()));set("Center",f[0],f[1]);}
        else set("Center",.5f,.5f);
        set("Glow",swell(b,t));
        float[] d=dir(b,mode,c.camera());set("Dir",d[0],d[1]);
        set("Alpha",1);
        var j=StoneBeatdown.jolt(b,t);set("Jolt",(float)(j.right()*.35),(float)(j.up()*.35));
        quad(1);
    }
    /**
     * The program drawn once on the first frame of a world after it is (re)loaded, on one pixel and unseen: the driver
     * builds its code then, not on the first painted frame (Crazy Diamond's: a capture saw the client stop for 0.12 s).
     */
    private static ShaderProgram warmed;
    private static void warm(){
        var window=MinecraftClient.getInstance().getWindow();
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        set("Dir",1,0);
        for(int m=1;m<=MODES;m++){seti("Mode",m);quad(0);}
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
        if(v.length==1)u.set(v[0]);else if(v.length==2)u.set(v[0],v[1]);else if(v.length==3)u.set(v[0],v[1],v[2]);else u.set(v[0],v[1],v[2],v[3]);
    }
    private static void seti(String name,int v){var u=program.getUniform(name);if(u!=null)u.set(v);}
}
