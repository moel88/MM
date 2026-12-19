package dev.sangwoo.celestialfall.client.stand;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stone Free's H on its user's own chest, the Möbius strip of thread (2.210.0, StoneMobius has its clocks and its shape):
 * drawn round their torso as it is posed this frame, of the same thin pale blue thread as their stand's arm runs out as
 * (StoneYarn), STRANDS threads side by side, the strip twisted once so that a thread off its middle comes round to its
 * other edge (four threads twice round, and the middle one once). A few threads run from the chest out to it (it is the
 * chest's own thread: the body itself comes undone there, StoneBodyHoles), torn off as it is flung out.
 * <p>
 * Its stand wears the same, drawn by StoneFreeRenderer with {@link #draw}. Where it is drawn is noted on the strip (the
 * strip's own space as the world has it), for its light (StoneMobiusFx).
 */
public final class StoneMobiusFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /** A block of the model in the world (the game draws a player that much smaller than its model). */
    static final float SCALE=.9375f;
    /** Where the strip's middle is on the torso (blocks of the model, down from the neck: the chest). */
    static final float CHEST_Y=4.6f/16;
    /** How many times as thick as the arm's thread its threads are drawn, and the threads from the chest. */
    static final float GAUGE=1.6f,TETHER_GAUGE=1.4f;
    /** How many points a thread round it once is laid of. */
    static final int ROUND=64;
    /** The threads from the chest out to it. */
    static final int TETHERS=6,TETHER_POINTS=14;
    /** What was drawn last frame (the capture tools read these): the pieces of thread, and the strips. */
    public static int piecesDrawn,stripsDrawn;
    private static long countedAt=Long.MIN_VALUE;

    public StoneMobiusFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    /** What a frame's thread is drawn with (StoneBodyFeature's way: in the aura's mask, of the body). */
    static final class Pen implements StoneThreads.Sink {
        static final float SHOWS=.02f,OPAQUE=24f/32;
        VertexConsumer buffer;final Vector3f high=new Vector3f();float pixel,screen,red=1,green=1,blue=1;int light,overlay,pieces;boolean mask;
        @Override public void quad(float[] c,float u0,float u1,float v0,float v1,float a0,float a1){
            if(!(a0>SHOWS||a1>SHOWS))return;
            if(mask){v0=v1=OPAQUE;a0=a1=1;}
            buffer.vertex(c[0],c[1],c[2],red,green,blue,a0,u0,v0,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[3],c[4],c[5],red,green,blue,a0,u0,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[6],c[7],c[8],red,green,blue,a1,u1,v1,overlay,light,high.x,high.y,high.z);
            buffer.vertex(c[9],c[10],c[11],red,green,blue,a1,u1,v0,overlay,light,high.x,high.y,high.z);
            pieces++;
        }
        void tone(float v){red=green=blue=v;}
        /** Ready to draw in the space {@code entry} (the world's up as seen, how wide a pixel is, the light). */
        Pen ready(Matrix4f entry,VertexConsumerProvider buffers,int light){
            entry.transformDirection(high.set(0,1,0));
            if(high.lengthSquared()>1e-8f)high.normalize();else high.set(0,1,0);
            float m11=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
            screen=MinecraftClient.getInstance().getWindow().getFramebufferHeight();
            pixel=m11>.05f&&m11<60&&screen>0?2/(m11*screen):0;
            this.light=LightmapTextureManager.pack(Math.max(StoneFreeRenderer.THREAD_LIGHT,LightmapTextureManager.getBlockLightCoordinates(light)),LightmapTextureManager.getSkyLightCoordinates(light));
            overlay=OverlayTexture.DEFAULT_UV;pieces=0;tone(1);mask=StandAuraLayer.masking;
            buffer=buffers.getBuffer(StoneFreeRenderer.threadLayer());
            return this;
        }
    }
    private final Pen pen=new Pen();
    private static final StoneYarn.Line LINE=new StoneYarn.Line();
    private static final StoneMobius.Point P=new StoneMobius.Point();
    private static final float[] RIPPLE=new float[2];

    @Override public void render(MatrixStack matrices,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity player,float limbAngle,float limbDistance,float tickDelta,float animationProgress,float headYaw,float headPitch){
        if(!StandAuraLayer.masking&&StandRush.ticks!=countedAt){countedAt=StandRush.ticks;piecesDrawn=0;stripsDrawn=0;}
        if(player.isInvisible())return;
        var s=StoneMobius.of(player.getUuid());if(s==null)return;
        float t=s.age(tickDelta);if(!s.shows(t))return;
        matrices.push();
        getContextModel().body.rotate(matrices);
        // the strip's own space (its user's right, up and forward of its middle) in the torso's (x to the left, y down, z back)
        var pose=new Matrix4f(matrices.peek().getPositionMatrix()).translate(0,CHEST_Y,0).scale(-1,-1,-1);
        matrices.pop();
        if(!StandAuraLayer.masking){note(s.worn,pose);s.wornAt=StoneMobius.frames();}
        // (flung out as it gives back, as far as it reaches: its reach is the world's, the model drawn smaller)
        int pieces=draw(pose,buffers,light,s,t,(float)dev.sangwoo.celestialfall.stand.StoneFreeRules.MOBIUS_REACH/SCALE+.2f,true,pen);
        if(!StandAuraLayer.masking){piecesDrawn=Math.max(piecesDrawn,pieces);stripsDrawn++;}
    }

    /** Notes where the strip's own space ({@code pose}: as seen) is in the world this frame, into {@code into}. */
    static void note(Matrix4f into,Matrix4f pose){
        var cam=MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        var back=new Matrix4f().set(com.mojang.blaze3d.systems.RenderSystem.getInverseViewRotationMatrix());
        into.identity().translate((float)cam.x,(float)cam.y,(float)cam.z).mul(back).mul(pose);
    }

    /**
     * Draws strip {@code s} at {@code t} in the space {@code pose} (its own: right, up and forward of its middle, blocks
     * of the model, as seen), with its threads from the chest ({@code tethers}). Flung out, it goes to {@code reach}
     * out (blocks of the model). Returns how many pieces of thread it gave.
     */
    static int draw(Matrix4f pose,VertexConsumerProvider buffers,int light,StoneMobius.Strip s,float t,float reach,boolean tethers,Pen pen){
        float shown=s.shown(t);if(shown<=.004f)return 0;
        var p=pen.ready(pose,buffers,light);
        float radius=s.radius(t,reach),width=s.width(t),phase=s.phase(t),flat=s.flung(t),sweep=s.sweep(t);
        int n=StoneMobius.STRANDS,half=n/2;
        var l=LINE;var at=P;
        for(int k=0;k<=half;k++){
            // (a thread off its middle comes round to the strip's other edge after once round: twice round, it is two of them)
            int laps=k==half?1:2,points=ROUND*laps;
            l.clear().gauge(GAUGE);
            for(int q=0;q<=points;q++){
                float u=net.minecraft.util.math.MathHelper.TAU*q/ROUND;
                StoneMobius.point(s,k,u,t,radius,width,phase,flat,sweep,RIPPLE,at);
                l.add(pose,at.r,at.h,at.f,1,at.shown);
            }
            // (each a little darker toward the strip's edges: it reads as a band, not a sheet)
            p.tone(k==half?1:.86f+.04f*k);
            StoneYarn.lay(l,p.high,p.pixel,p.screen,shown,.17f*k+(s.seed()&7)*.05f,p);
        }
        p.tone(1);
        if(tethers)tethers(pose,s,t,radius,width,phase,sweep,shown,p);
        return p.pieces;
    }

    /** The threads from the chest out to the strip: it is the chest's own thread. Torn off and flung away as it gives back. */
    private static void tethers(Matrix4f pose,StoneMobius.Strip s,float t,float radius,float width,float phase,float sweep,float shown,Pen p){
        float e=s.since(t);
        float torn=e>0?(s.gives()?StoneMobius.smooth(e/.12f):0):0;
        float held=(1-torn)*(e>0&&!s.gives()?1-StoneMobius.smooth(e/(StoneMobius.WIND*.6f)):1);
        if(held<=.01f&&torn<=0)return;
        var l=LINE;var at=P;
        for(int j=0;j<TETHERS;j++){
            float u=net.minecraft.util.math.MathHelper.TAU*(j+.5f)/TETHERS+.31f*(float)Math.sin(1.7f*j+s.seed());
            // where it leaves the body (its surface at the chest, a little up or down) and where it meets the strip (its middle there)
            float sx=(float)Math.sin(u)*.27f,sz=(float)Math.cos(u)*.15f,sh=(j%3-1)*.06f;
            StoneMobius.point(s,StoneMobius.STRANDS/2,u,t,radius,width*.3f,phase,0,sweep,RIPPLE,at);
            float ex=at.r,eh=at.h,ef=at.f,showsThere=at.shown;
            if(showsThere<=.01f)continue;
            // torn off: its outer end flies on with the strip, its inner end comes free of the chest and trails after it
            float free=torn;
            float bx=sx+(ex-sx)*.7f*free,bh=sh+(eh-sh)*.7f*free,bf=sz+(ef-sz)*.7f*free;
            l.clear().gauge(TETHER_GAUGE);
            for(int q=0;q<TETHER_POINTS;q++){
                float v=q/(float)(TETHER_POINTS-1);
                // (a slack curve: it sags a little and flutters, more along its middle)
                float bow=(float)Math.sin(Math.PI*v);
                float x=bx+(ex-bx)*v,h=bh+(eh-bh)*v-.05f*bow+.025f*bow*(float)Math.sin(t*7.3f+j*2.1f+v*5),f=bf+(ef-bf)*v;
                float thick=torn>0?(q==0?0:1):1;
                l.add(pose,x,h,f,0,1,thick);
            }
            float alpha=held+torn*(1-StoneMobius.smooth(e/.3f));
            StoneYarn.lay(l,p.high,p.pixel,p.screen,shown*alpha*showsThere,.21f*j,p);
        }
    }
}
