package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/**
 * Time going, over the screen of King Crimson's user as their R is held (2.235.0, user request, with a clip of it: "이건 시간
 * 날아갈때 화면 이펙트야 이걸 누끼나 그런거 따서 인게임에 넣어"): that clip itself, its black cut away so that the game shows through
 * (tools/stand/make_crimson_erase.py). A magenta painting tears in from the left and closes over the whole screen; time
 * jumps behind it; it is torn open on where they stand now, sweeps across once more, and is gone as King Crimson's arm goes
 * through whom it was for. Nobody else sees any of it, least of all whom the time was erased for.
 * <p>
 * The clip is twenty-four pictures a second and the game draws as many as it can, so the shader draws what lies between two
 * of them ({@link #at}). How fast it goes by follows the cast (CrimsonErase): it has closed just before time can jump, waits
 * closed, still drawing nearer, for the server's word that it has, and opens at that.
 * <p>
 * (2.242.0) And, shorter ({@link #caught}), over the two screens of a blow caught in King Crimson's T: its user's, and that of
 * whoever struck it.
 * <p>
 * Under the HUD, as the other pictures over a player's screen (DiamondBloodHud), and not in a cutscene (2.238.0: but for one
 * who struck King Crimson's user's clone from within their own: CinematicHud).
 */
public final class CrimsonEraseHud {
    static final Identifier SHEET=new Identifier("celestialfall","textures/effect/king_crimson_erase.png");
    /** Its pictures' size and how many are in a row of the sheet (the tool's W, H, COLS). */
    static final int W=640,H=386,COLS=4;
    /** When each of its pictures begins in the clip (seconds from the first: the tool's TIMES), and when the last is over. */
    static final float[] TIMES=times(3,12,17,22,27,32,37,40,45,50,55,60,65,70,75,80,85,90,95);
    static final float OVER=(100-3)/120f;
    /** The one that covers the whole screen, and where in the clip it is all there is to see. */
    static final int CLOSED=11;static final float SHUT=TIMES[CLOSED];
    /**
     * (2.236.0) The picture it begins at over the screen of one who struck King Crimson's user's clone: half closed already, as
     * the second clip the user sent has it ("적은 분신을 때리는 순간 저 영상의 이펙트가 나오게 시전자는 안 나오게"; the same painting, from
     * there on), and how long it is over it (seconds).
     */
    static final int HALF=7;static final float STRUCK=OVER+.05f-TIMES[HALF];
    /** Seconds after the press it has closed in (before time can jump, KingCrimsonRules.ERASE_JUMP), and the clip's rate until then. */
    static final float CLOSES=.42f,RATE=SHUT/CLOSES;
    /** From the last picture on its streaks wear away: how long that takes (seconds past OVER at the most), and by how much (its pixels). */
    static final float WEARS=.05f,WORN=30;
    /** Taken back (the server never began it), it is gone in as long as this (seconds). */
    static final float UNDONE=.16f;
    /** How much nearer it has drawn a second as it waits closed. */
    static final float NEARER=.35f;
    private static ShaderProgram program;
    private CrimsonEraseHud(){}

    private static float[] times(int... pts){float[] t=new float[pts.length];for(int i=0;i<t.length;i++)t[i]=(pts[i]-pts[0])/120f;return t;}
    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("king_crimson_erase"),VertexFormats.POSITION_TEXTURE_COLOR,p->program=p));
    }

    /** What the screen shows at a moment: where in the clip it is (seconds), how much nearer it has drawn (1: not), how much of it shows. */
    record Shown(float clip,float zoom,float alpha){}
    /**
     * What it shows {@code t} seconds after the press, {@code since} seconds after time jumped (NaN: it has not), over at
     * {@code over} on the first clock (NaN: not) and {@code undone} or not; null: nothing.
     */
    static Shown at(float t,float since,float over,boolean undone){
        if(t<0)return null;
        float opened=since;
        // (over before it jumped, whom it was for gone: it opens all the same, on nothing changed)
        if(Float.isNaN(since)&&!Float.isNaN(over)&&!undone)opened=t-over;
        float shut=Float.isNaN(opened)?t:t-opened,clip=Math.min(shut*RATE,SHUT),waited=Math.max(0,shut-CLOSES);
        float zoom=1+NEARER*waited;
        if(!Float.isNaN(opened)&&opened>0){clip+=opened;zoom+=NEARER*opened*.5f;}
        if(clip>=OVER+WEARS)return null;
        float alpha=undone?1-CrimsonPunch.smooth((t-over)/UNDONE):1;
        return alpha<=.003f?null:new Shown(clip,zoom,alpha);
    }
    /** (2.236.0) What the screen of one who struck a clone shows {@code t} seconds after it: from its half on, at the clip's own rate; null: nothing. */
    static Shown struck(float t){float clip=TIMES[HALF]+t;return t<0||clip>=OVER+WEARS?null:new Shown(clip,1+NEARER*t*.5f,1);}
    /**
     * (2.242.0) What the two screens of a blow caught in King Crimson's T show, its user's and that of whoever struck
     * ({@link CrimsonCounter}; the user's words: "둘 다"), {@code t} seconds after it was caught, {@code since} seconds after time
     * jumped (NaN: it has not), over before it could at {@code over} on the first clock (NaN: not): half closed already, as a
     * struck clone's; closed before time can jump, waiting so for the server's word that it has; torn open as it does. Null:
     * nothing.
     */
    static Shown caught(float t,float since,float over){
        if(t<0)return null;
        float opened=Float.isNaN(since)&&!Float.isNaN(over)?t-over:since,shut=Float.isNaN(opened)?t:t-opened;
        float clip=Math.min(TIMES[HALF]+shut,SHUT),zoom=1+NEARER*Math.max(0,shut-(SHUT-TIMES[HALF]));
        if(!Float.isNaN(opened)&&opened>0){clip+=opened;zoom+=NEARER*opened*.5f;}
        return clip>=OVER+WEARS?null:new Shown(clip,zoom,1);
    }
    /** Which two of its pictures it is between at {@code clip} seconds into it, and how far from the one to the other. */
    static float[] between(float clip){
        int k=0;while(k+1<TIMES.length&&TIMES[k+1]<=clip)k++;
        if(k+1>=TIMES.length)return new float[]{k,k,0};
        float f=(clip-TIMES[k])/(TIMES[k+1]-TIMES[k]);f=f<0?0:f>1?1:f;
        return new float[]{k,k+1,f*f*(3-2*f)};
    }
    /** How much of its shapes has worn away at {@code clip} seconds into it (its pixels): the last streaks, thinner and thinner. */
    static float worn(float clip){float last=TIMES[TIMES.length-1];return clip<=last?0:WORN*(clip-last)/(OVER+WEARS-last);}

    /** What the local player's screen shows now (null: nothing): their own hold of R, drawn from its press here. */
    static Shown now(float delta){
        var p=MinecraftClient.getInstance().player;if(p==null)return null;
        // (2.236.0) a clone they struck
        var hit=CrimsonClone.hit();if(hit!=null){var s=struck(hit.age(delta));if(s!=null)return s;}
        // (2.242.0) a blow caught in King Crimson's T: their own, or one they struck into
        var caught=CrimsonCounter.picture(delta);if(caught!=null)return caught;
        var e=CrimsonErase.of(p.getUuid());if(e==null||!e.pictured)return null;
        return at(e.age(delta),e.since(delta),e.overAt(),e.undone());
    }
    /** (2.238.0) Over a cutscene of the local player's: only what one who struck a clone sees (2.242.0: or into a T). */
    public static void struckInCutscene(float delta){if(CrimsonClone.hit()!=null||CrimsonCounter.picture(delta)!=null)render(delta);}
    public static void render(float delta){
        var mc=MinecraftClient.getInstance();
        var s=now(delta);if(s==null||program==null)return;
        var texture=mc.getTextureManager().getTexture(SHEET);texture.setFilter(true,false);
        var window=mc.getWindow();float[] b=between(s.clip);
        set("ScreenSize",window.getFramebufferWidth(),window.getFramebufferHeight());
        set("Cells",(int)b[0]%COLS,(int)b[0]/COLS,(int)b[1]%COLS,(int)b[1]/COLS);
        set("Between",b[2]);set("Zoom",s.zoom);set("Worn",worn(s.clip));set("Alpha",s.alpha);
        RenderSystem.setShader(()->program);RenderSystem.setShaderTexture(0,SHEET);RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
        var q=Tessellator.getInstance().getBuffer();q.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE_COLOR);
        q.vertex(-1,-1,0).texture(0,0).color(255,255,255,255).next();q.vertex(1,-1,0).texture(1,0).color(255,255,255,255).next();
        q.vertex(1,1,0).texture(1,1).color(255,255,255,255).next();q.vertex(-1,1,0).texture(0,1).color(255,255,255,255).next();
        BufferRenderer.drawWithGlobalProgram(q.end());
        RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();
        drawn++;
    }
    private static void set(String name,float... v){
        var u=program.getUniform(name);if(u==null)return;
        switch(v.length){case 1->u.set(v[0]);case 2->u.set(v[0],v[1]);default->u.set(v[0],v[1],v[2],v[3]);}
    }
    /** For the checks: how many frames it has been drawn over, and what it shows now ("clip,zoom,alpha", or "none"). */
    public static int drawn;
    public static String describe(float delta){var s=now(delta);return s==null?"none":String.format(java.util.Locale.ROOT,"%.3f,%.3f,%.2f",s.clip,s.zoom,s.alpha);}
}
