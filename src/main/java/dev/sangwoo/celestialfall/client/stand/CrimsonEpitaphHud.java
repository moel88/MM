package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.CinematicDirector;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.gacha.GachaFont;
import dev.sangwoo.celestialfall.client.kageno.Ease;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;

/**
 * What King Crimson's H puts on a screen (2.239.0): on its user's a few crimson blocks along the edges and what is left of
 * the ten seconds, a square for each; on that of someone it took out of their own hands ("통제권을 잃고") the edges stand far
 * in and dark, and it says so, with the same ten squares. The middle of the screen is left as it is for both.
 * <p>
 * The blocks lie under the HUD, as the other pictures over a player's screen (InGameHudMixin), the words over it.
 */
public final class CrimsonEpitaphHud {
    private CrimsonEpitaphHud(){}
    static final String CAUGHT="통제 불가",CAUGHT_BY="몸이 저절로 싸웁니다",FORESEES="미래 예지";
    /** How far in the blocks stand (halves of the screen's height) while it is on and as it comes over the screen, and how solid: its user's, and theirs whom it took. */
    static final float[] REACH={.17f,.36f},SWEEP={.55f,1.0f},SOLID={.62f,.86f};
    /** Seconds they take to come in, to draw back to where they stay, and to go. */
    static final float COMES=.14f,BACK=.55f,GOES=.45f;
    private static ShaderProgram program;
    /** What a screen shows: whose it is (1: one it took), its clock, how long since it was over (less than 0: it is on), and what is left of it (seconds). */
    record Shown(int of,float age,float over,float left){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("crimson_sight"),VertexFormats.POSITION_TEXTURE,p->program=p));
        HudRenderCallback.EVENT.register(CrimsonEpitaphHud::words);
    }
    /** (whom it had here last, so that it goes from their screen as it is over) */
    private static CrimsonEpitaph.Sight had;private static float hadAge,freed=Float.NaN;

    static Shown now(float delta){
        var p=MinecraftClient.getInstance().player;if(p==null||!p.isAlive()){had=null;return null;}
        var by=CrimsonEpitaph.catcher(p.getUuid());
        if(by!=null){had=by;freed=Float.NaN;return new Shown(1,hadAge=by.age(delta),-1,by.left(delta));}
        if(had!=null){
            float now=had.age(delta);if(Float.isNaN(freed))freed=now;
            if(now-freed<GOES)return new Shown(1,hadAge,now-freed,0);
            had=null;
        }
        var own=CrimsonEpitaph.own();
        return own==null||own.over(delta)>=GOES?null:new Shown(0,own.on()?own.age(delta):own.overAt,own.over(delta),own.left(delta));
    }
    /** How far in the blocks stand. */
    static float reach(Shown s){
        float in=Ease.out(s.age,0,COMES),back=Ease.smooth(s.age,COMES,COMES+BACK),far=SWEEP[s.of]+(REACH[s.of]-SWEEP[s.of])*back;
        // (the last of it comes in once more as it is over, and is gone)
        return s.over<0?far*in:far*(1+.35f*Ease.window(s.over,0,GOES*.5f,GOES*.2f,GOES*.3f))*(1-Ease.smooth(s.over,GOES*.25f,GOES));
    }

    /** The blocks along the edges, under the HUD. */
    public static void render(float delta){
        if(program==null||!MapClient.enabled())return;var s=now(delta);if(s==null)return;float reach=reach(s);if(reach<=.02f)return;
        var window=MinecraftClient.getInstance().getWindow();
        CrimsonShot.set(program,"ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        CrimsonShot.set(program,"Look",s.age+Math.max(0,s.over),reach,SOLID[s.of],s.of);
        RenderSystem.setShader(()->program);RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        var q=Tessellator.getInstance().getBuffer();q.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
        q.vertex(-1,-1,0).texture(0,0).next();q.vertex(1,-1,0).texture(1,0).next();q.vertex(1,1,0).texture(1,1).next();q.vertex(-1,1,0).texture(0,1).next();
        BufferRenderer.drawWithGlobalProgram(q.end());
        RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();
    }

    /** The words and what is left of it: over the middle, a fifth of the way down, clear of the health's art. */
    static void words(DrawContext d,float delta){
        var mc=MinecraftClient.getInstance();
        if(!MapClient.enabled()||mc.player==null||mc.options.hudHidden||CinematicDirector.isActive()||mc.currentScreen!=null&&!(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))return;
        var s=now(delta);if(s==null)return;
        float a=Ease.smooth(s.age,.12f,.3f)*(s.over<0?1:1-Ease.smooth(s.over,0,.25f));if(a<=.01f)return;
        int w=d.getScaledWindowWidth(),h=d.getScaledWindowHeight();boolean caught=s.of==1;
        float size=Math.min(h*(caught?.052f:.026f),w*(caught?.045f:.024f)),half=GachaFont.width(caught?CAUGHT:FORESEES,size,GachaFont.Weight.HEAVY,.08f)/2;
        float square=Math.max(3,h*.0125f),gap=square*.55f,wide=LEFT*square+(LEFT-1)*gap;
        float y=StandArrowHud.clear(w,h*(caught?.2f:.17f),Math.max(half,wide/2),size*.8f,size+square*4),x=w/2f;
        GachaFont.text(caught?CAUGHT:FORESEES,x,y,size,GachaFont.Weight.HEAVY).align(.5f).gradient(caught?0xffff5a6e:0xffffb0ba,caught?0xffb0142c:0xffe23d5b).alpha(a*(caught?1:.9f))
            .spacing(.08f).glow(0x99300008,size*.35f,1).shadow(0xcc000000,size*.08f,0,size*.06f).draw(d);
        float under=y+size*.62f;
        if(caught){
            float small=size*.42f;under+=small*.75f;
            GachaFont.text(CAUGHT_BY,x,under,small,GachaFont.Weight.BOLD).align(.5f).color(0xffffd8dc).alpha(a*.92f).shadow(0xcc000000,small*.12f,0,small*.08f).draw(d);
            under+=small*.8f;
        }
        // a square a second, going out one after the other from the right
        float each=CrimsonEpitaph.LENGTH/LEFT;
        for(int i=0;i<LEFT;i++){
            float full=Math.max(0,Math.min(1,s.left/each-i)),x0=x-wide/2+i*(square+gap);
            box(d,x0-.5f,under+square*.3f-.5f,square+1,0x000000,a*.55f);
            box(d,x0,under+square*.3f,square,0x4d0d22,a*.85f);
            if(full>0){float in=square*(1-full)/2;box(d,x0+in,under+square*.3f+in,square*full,i==Math.ceil(s.left/each)-1?0xff8f9f:0xe23d5b,a);}
        }
    }
    static final int LEFT=10;
    private static void box(DrawContext d,float x,float y,float side,int colour,float alpha){
        var m=d.getMatrices().peek().getPositionMatrix();
        RenderSystem.setShader(net.minecraft.client.render.GameRenderer::getPositionColorProgram);RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        int r=colour>>16&255,g=colour>>8&255,b=colour&255,a=Math.round(255*Math.max(0,Math.min(1,alpha)));
        var q=Tessellator.getInstance().getBuffer();q.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        q.vertex(m,x,y+side,0).color(r,g,b,a).next();q.vertex(m,x+side,y+side,0).color(r,g,b,a).next();q.vertex(m,x+side,y,0).color(r,g,b,a).next();q.vertex(m,x,y,0).color(r,g,b,a).next();
        BufferRenderer.drawWithGlobalProgram(q.end());
    }
    /** For the checks: what this screen shows ("foresees/caught, left, how far in the blocks stand", or "none"). */
    public static String describe(float delta){var s=now(delta);return s==null?"none":String.format(java.util.Locale.ROOT,"%s %.1f s left, blocks %.2f in",s.of==1?"caught":"foresees",s.left,reach(s));}
}
