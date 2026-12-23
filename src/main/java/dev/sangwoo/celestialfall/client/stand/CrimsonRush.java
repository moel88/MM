package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import dev.sangwoo.celestialfall.CelestialFall;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * The camera and the screen of King Crimson's user in the time their Y erases (2.237.0, user request: "시전자 시점 Y 화면효과와
 * 이펙트를 강화하자", "피한다는 느낌으로 움직일때 … 화면도 어울리는 효과를 넣어줘"), nobody else's:
 * <ul>
 * <li>their view draws in as the world cracks, is thrown wide with the snap of the sound and jolted, gives a little at its
 * second blow, draws in again as the world comes back and is let go as it is whole ({@link #kick}, {@link #jolt});
 * <li>as they move in it, their view leans the way they go and widens, more on a dash ({@link #lean}); at the edges of the
 * screen what shines trails after itself in crimson the way it goes by, and strings of small squares go by, hot ahead and
 * cooling behind, as the afterimages of the clip's shots do ({@link #beads}): the middle, where the one they dodge is, stays
 * as it is;
 * <li>what shines in the space glows, the edges sink into his crimson, breathing with the sound; the snap flashes in it
 * (never white) and a ripple runs out from them (shaders/core/crimson_rush).
 * </ul>
 * How they move is taken every tick and eased between, so every frame has its own. The game's own option for how much the
 * field of view moves holds for this too, as the mod's do for the shake, the flash, the lines, the ripple and all of it.
 */
public final class CrimsonRush {
    /** The view (degrees): drawn in up to the snap, thrown wide with it, at the second blow, drawn in as the world comes back, let go. */
    static final float DRAWN=-9,THROWN=15,SURGED=4.5f,CLOSED=-6.5f,LET_GO=7;
    /** ... wider as they run, and on a dash besides; how far it leans to the side they go (degrees), and how much more on a dash. */
    static final float WIDER=3.5f,WIDER_DASH=6,LEANS=2.4f,LEANS_DASH=.7f;
    /** The jolts (degrees): as all of it bursts, at the second blow, as it is whole; how it trembles before the first. */
    static final float JOLT_SNAP=2.6f,JOLT_DROP=.9f,JOLT_WHOLE=1.2f,TREMBLES=.55f;
    /** A run (blocks a tick) and a dash over it. */
    static final float RUN=.28f,DASHING=.36f,DASH=.3f;
    private static ShaderProgram program;private static SimpleFramebuffer frame,glow;private static boolean failed;
    /** A tick ago and now: how they go to the right and ahead of the way the camera looks (1: a run), how fast, how much of a dash; how far the camera turned to the right and down (radians). */
    private static final float[] WAS=new float[6],IS=new float[6];
    private static Vec3d last;private static float yaw,pitch;private static CrimsonClone.Erased of;
    private CrimsonRush(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->c.register(CelestialFall.id("crimson_rush"),VertexFormats.POSITION_TEXTURE,p->program=p));
        ClientTickEvents.END_CLIENT_TICK.register(CrimsonRush::tick);
    }

    // ───────────────────────────── how they move ─────────────────────────────

    private static void tick(MinecraftClient mc){
        var o=CrimsonClone.own();
        if(o==null||mc.player==null){if(of!=null){of=null;java.util.Arrays.fill(IS,0);java.util.Arrays.fill(WAS,0);}return;}
        if(mc.isPaused())return;
        var p=mc.player.getPos();var c=mc.gameRenderer.getCamera();
        if(of!=o){of=o;last=p;yaw=c.getYaw();pitch=c.getPitch();java.util.Arrays.fill(IS,0);}
        double dx=p.x-last.x,dz=p.z-last.z,r=Math.toRadians(c.getYaw());
        // (put somewhere else: no going)
        if(dx*dx+dz*dz>9)dx=dz=0;
        double ahead=-Math.sin(r)*dx+Math.cos(r)*dz,side=-Math.cos(r)*dx-Math.sin(r)*dz,speed=Math.hypot(dx,dz);
        System.arraycopy(IS,0,WAS,0,6);
        ease(0,MathHelper.clamp(side/RUN,-1.5,1.5),.34f);ease(1,MathHelper.clamp(ahead/RUN,-1.5,1.5),.34f);ease(2,Math.min(1.25,speed/RUN),.34f);
        double dash=MathHelper.clamp((speed-DASHING)/DASH,0,1);ease(3,dash,dash>IS[3]?.62f:.24f);
        ease(4,Math.toRadians(MathHelper.wrapDegrees(c.getYaw()-yaw)),.5f);ease(5,Math.toRadians(c.getPitch()-pitch),.5f);
        last=p;yaw=c.getYaw();pitch=c.getPitch();
    }
    private static void ease(int i,double to,float k){IS[i]+=((float)to-IS[i])*k;}
    private static float at(int i,float delta){return MathHelper.lerp(MathHelper.clamp(delta,0,1),WAS[i],IS[i]);}
    /** How much of the space is round them {@code t} seconds after the press, {@code back} since the world began to come back (less than 0: it has not): what goes with their moving goes by it. */
    static float space(float t,float back){return CrimsonVoid.smooth((t-CrimsonVoid.SNAP+.06)/.22)*(back<0?1:1-CrimsonVoid.smooth(back/.34));}

    // ───────────────────────────── the camera ─────────────────────────────

    /** A blow that comes in over a frame or two at {@code since} 0 and dies away over {@code tau} seconds. */
    private static float blow(float since,float tau){return since<=0?0:CrimsonVoid.smooth(since/.05)*(float)Math.exp(-since/tau);}
    /**
     * How much wider the view is (degrees) {@code t} seconds after the press, the blocks' clock at {@code clock} (it stands
     * still from when the world began to come back, {@code back} seconds ago; less than 0: it has not).
     */
    static float kick(float t,float clock,float back){
        float b=t-CrimsonVoid.SNAP,k;
        // (over before the snap: let go as the blocks fall back)
        if(clock<CrimsonVoid.SNAP)return DRAWN*(float)Math.pow(CrimsonVoid.smooth(clock/CrimsonVoid.SNAP),1.4)*(back<0?1:1-CrimsonVoid.smooth(back/.3));
        float gone=CrimsonVoid.smooth(b/.05);
        k=DRAWN*(1-gone)+THROWN*blow(b,.3f)+SURGED*blow(t-CrimsonVoid.DROP,.34f);
        if(back>=0){
            float whole=back-CrimsonVoid.WHOLE,over=1-CrimsonVoid.smooth((back-CrimsonClone.BACK+.2)/.2);
            k=k*(1-CrimsonVoid.smooth(back/.2))+CLOSED*(float)Math.pow(CrimsonVoid.smooth(back/CrimsonVoid.WHOLE),1.3)*(1-CrimsonVoid.smooth(whole/.05))+LET_GO*blow(whole,.13f)*over;
        }
        return k;
    }
    /** How hard it shakes (degrees) then. */
    static float jolt(float t,float clock,float back){
        if(back>CrimsonClone.BACK)return 0;
        float in=Math.min(clock,CrimsonVoid.SNAP)/CrimsonVoid.SNAP,k=clock<CrimsonVoid.SNAP?TREMBLES*in*in*(back<0?1:1-CrimsonVoid.smooth(back/.25)):0;
        if(clock>=CrimsonVoid.SNAP)k=Math.max(TREMBLES*(1-CrimsonVoid.smooth((t-CrimsonVoid.SNAP)/.2)),Math.max(JOLT_SNAP*blow(t-CrimsonVoid.SNAP,.15f),JOLT_DROP*blow(t-CrimsonVoid.DROP,.13f)));
        if(back>=0&&clock>=CrimsonVoid.SNAP)k=Math.max(k*(1-CrimsonVoid.smooth(back/.2)),JOLT_WHOLE*blow(back-CrimsonVoid.WHOLE,.09f)*(1-CrimsonVoid.smooth((back-CrimsonClone.BACK+.15)/.15)));
        return k;
    }
    private static float clock(CrimsonClone.Erased o,float delta){return Float.isNaN(o.backAt)?o.age(delta):Math.min(o.age(delta),o.backAt);}
    /** Degrees their field of view is wider by this frame (CinematicDirector: not in a cutscene). */
    public static float fov(float delta){
        var o=CrimsonClone.own();if(o==null)return 0;
        float in=space(clock(o,delta),o.back(delta)),much=(float)(double)MinecraftClient.getInstance().options.getFovEffectScale().getValue();
        return much*(kick(o.age(delta),clock(o,delta),o.back(delta))+in*(WIDER*Math.min(1,at(2,delta))+WIDER_DASH*at(3,delta)));
    }
    /** Degrees it leans this frame. */
    public static float lean(float delta){
        var o=CrimsonClone.own();if(o==null)return 0;
        return -LEANS*at(0,delta)*(1+LEANS_DASH*at(3,delta))*space(clock(o,delta),o.back(delta));
    }
    /** How hard their camera shakes this frame (KagenoCamera, which has the option for it). */
    public static float shake(float delta){var o=CrimsonClone.own();return o==null?0:jolt(o.age(delta),clock(o,delta),o.back(delta));}

    // ───────────────────────────── the screen ─────────────────────────────

    /** Over the frame, under the HUD (GameRendererMixin). */
    public static void render(float delta){
        var o=CrimsonClone.own();if(o==null||program==null||failed||!CelestialFall.CONFIG.postProcessing)return;
        float t=o.age(delta),back=o.back(delta);if(back>CrimsonClone.BACK)return;
        var mc=MinecraftClient.getInstance();var main=mc.getFramebuffer();int w=main.textureWidth,h=main.textureHeight;if(w<=0||h<=0)return;
        try{
            float in=space(clock(o,delta),back),speed=at(2,delta),dash=at(3,delta);
            RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableCull();
            if(CelestialFall.CONFIG.speedLines)beads(w,h,o,delta,in*Math.min(1,Math.max(0,speed-.25f)*1.1f+dash*.5f));
            RenderSystem.disableBlend();
            frame=size(frame,w,h);glow=size(glow,Math.max(1,w/2),Math.max(1,h/2));
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.fbo);GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,frame.fbo);
            GL30.glBlitFramebuffer(0,0,w,h,0,0,w,h,GL11.GL_COLOR_BUFFER_BIT,GL11.GL_NEAREST);
            set("ScreenSize",w,h);
            filter(frame,GL11.GL_LINEAR);
            // what shines, half as large, and that smaller and smaller
            glow.beginWrite(true);pass(0,frame.getColorAttachment(),frame.getColorAttachment());
            filter(glow,GL11.GL_LINEAR_MIPMAP_LINEAR);GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
            main.beginWrite(true);
            set("Clock",t,clock(o,delta),back,1-CrimsonVoid.smooth((back-CrimsonVoid.WHOLE)/(CrimsonClone.BACK-CrimsonVoid.WHOLE)));
            set("Beat",CrimsonVoid.SNAP,CrimsonVoid.DROP,CrimsonVoid.WHOLE);
            set("Move",at(0,delta)*in,at(1,delta)*in,Math.min(1,speed)*in,dash*in);
            // (how far things go by over the screen as the camera turns, in heights of it a tick)
            float tall=(float)(1/Math.tan(Math.toRadians(MathHelper.clamp(mc.options.getFov().getValue(),30,110))/2))*.5f;
            set("Turn",at(4,delta)*tall*in,at(5,delta)*tall*in);
            set("Options",CelestialFall.CONFIG.screenDistortion?1:0,CelestialFall.CONFIG.speedLines?1:0,CelestialFall.CONFIG.screenFlash?1:0,(float)CelestialFall.CONFIG.bloomStrength/1.35f);
            pass(1,frame.getColorAttachment(),glow.getColorAttachment());
        }catch(Exception|LinkageError e){
            failed=true;main.beginWrite(true);CelestialFall.LOGGER.error("The erased time has no effect of its own over the screen from now on, after a graphics error",e);
        }finally{
            RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        }
    }
    private static void filter(SimpleFramebuffer fb,int smaller){
        RenderSystem.bindTexture(fb.getColorAttachment());
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MIN_FILTER,smaller);GL11.glTexParameteri(GL11.GL_TEXTURE_2D,GL11.GL_TEXTURE_MAG_FILTER,GL11.GL_LINEAR);
    }
    private static void pass(int which,int a,int b){
        var u=program.getUniform("Pass");if(u!=null)u.set(which);
        RenderSystem.setShader(()->program);RenderSystem.setShaderTexture(0,a);RenderSystem.setShaderTexture(1,b);RenderSystem.setShaderColor(1,1,1,1);
        var q=Tessellator.getInstance().getBuffer();q.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
        q.vertex(-1,-1,0).texture(0,0).next();q.vertex(1,-1,0).texture(1,0).next();q.vertex(1,1,0).texture(1,1).next();q.vertex(-1,1,0).texture(0,1).next();
        BufferRenderer.drawWithGlobalProgram(q.end());
    }

    /** How many strings of squares go by at the edges, how many squares each is, how long one is seen (seconds). */
    static final int STRINGS=34,SQUARES=7;static final float SEEN=.34f;
    /** How far about the middle they keep out of (an ellipse as wide as the screen is to its height). */
    static final float CLEAR=.21f;
    /**
     * Where a string is on the screen {@code u} (0 to 1) into its going by: about the middle, in heights of the screen (x to the
     * right, y down), {@code a}, {@code b} its chances, {@code side} and {@code ahead} how they move; then the way it goes
     * (one long) into the other two. Never over the middle of the screen.
     */
    static void string(float a,float b,float u,float side,float ahead,float aspect,float[] out){
        // round the edge of the screen, more to its sides
        double turn=a*Math.PI*2;float x=(float)Math.cos(turn)*aspect*.5f*(.74f+.3f*b),y=(float)Math.sin(turn)*(.36f+.17f*b);
        // things go by away from the point they make for, and against the side they go to
        float fx=x*ahead*1.1f-side*.8f,fy=y*ahead*1.1f,n=(float)Math.sqrt(fx*fx+fy*fy);if(n<1e-4f){fx=1;fy=0;n=1;}
        fx/=n;fy/=n;
        // (one that goes inward ends where another is half way)
        float in=Math.max(0,-(x*fx+y*fy)/(float)Math.sqrt(x*x+y*y)),far=(u-.5f-.5f*in)*.5f;
        out[0]=x+fx*far;out[1]=y+fy*far;out[2]=fx;out[3]=fy;
        // (round the middle, never over it)
        float off=(float)Math.hypot(out[0]/aspect,out[1]);if(off<CLEAR&&off>1e-4f){out[0]*=CLEAR/off;out[1]*=CLEAR/off;}
    }
    private static void beads(float w,float h,CrimsonClone.Erased o,float delta,float much){
        if(much<.02f)return;
        float t=o.age(delta),side=at(0,delta),ahead=at(1,delta);float[] at=new float[4];
        BufferBuilder buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        for(int i=0;i<STRINGS;i++){
            float when=t/SEEN+i*.618034f;int turn=MathHelper.floor(when);float u=when-turn,a=CrimsonVoid.hash(i,turn,o.seed),b=CrimsonVoid.hash(i+77,turn,o.seed),d=CrimsonVoid.hash(i,turn+99,o.seed);
            string(a,b,u,side,ahead,w/h,at);
            float shows=much*CrimsonVoid.smooth(u/.25)*CrimsonVoid.smooth((1-u)/.35)*(.35f+.65f*d),big=(.0042f+.0050f*d*d)*h;
            for(int k=0;k<SQUARES;k++){
                float f=k/(float)(SQUARES-1),s=big*(1-.62f*f)*(k%2==1?.7f:1),gap=(k==0?0:big*(1.2f+2.05f*k)),x=w/2+at[0]*h-at[2]*gap,y=h/2+at[1]*h-at[3]*gap,hot=(float)Math.exp(-f*3);
                square(buf,x,y,s,.62f+.38f*hot,.03f+.66f*hot,.14f+.62f*hot,shows*(1-.72f*f));
            }
        }
        if(buf.isBatchEmpty()){buf.end().release();return;}
        var ms=RenderSystem.getModelViewStack();ms.push();ms.loadIdentity();RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0,w,h,0,-1,1),VertexSorter.BY_Z);
        RenderSystem.enableBlend();RenderSystem.blendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);RenderSystem.setShaderColor(1,1,1,1);
        BufferRenderer.drawWithGlobalProgram(buf.end());RenderSystem.defaultBlendFunc();
        RenderSystem.restoreProjectionMatrix();ms.pop();RenderSystem.applyModelViewMatrix();
    }
    private static void square(BufferBuilder buf,float x,float y,float s,float r,float g,float b,float a){
        buf.vertex(x-s,y+s,0).color(r,g,b,a).next();buf.vertex(x+s,y+s,0).color(r,g,b,a).next();buf.vertex(x+s,y-s,0).color(r,g,b,a).next();buf.vertex(x-s,y-s,0).color(r,g,b,a).next();
    }

    // ───────────────────────────── resources ─────────────────────────────

    private static void set(String name,float... v){
        var u=program.getUniform(name);if(u==null)return;
        switch(v.length){case 1->u.set(v[0]);case 2->u.set(v[0],v[1]);case 3->u.set(v[0],v[1],v[2]);default->u.set(v[0],v[1],v[2],v[3]);}
    }
    private static SimpleFramebuffer size(SimpleFramebuffer fb,int w,int h){
        if(fb==null)return new SimpleFramebuffer(w,h,false,MinecraftClient.IS_SYSTEM_MAC);
        if(fb.textureWidth!=w||fb.textureHeight!=h)fb.resize(w,h,MinecraftClient.IS_SYSTEM_MAC);
        return fb;
    }
    public static void release(){
        if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(CrimsonRush::release);return;}
        if(frame!=null)frame.delete();if(glow!=null)glow.delete();frame=glow=null;failed=false;
    }
    /** For the checks: how they move and what the camera does with it now. */
    public static String describe(float delta){
        return String.format(java.util.Locale.ROOT,"side %.2f ahead %.2f speed %.2f dash %.2f, fov %+.2f lean %+.2f shake %.2f%s",at(0,delta),at(1,delta),at(2,delta),at(3,delta),fov(delta),lean(delta),shake(delta),failed?" failed":"");
    }
}
