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
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Stone Free's H on its user's own body, the Möbius strip (2.210.0, StoneEight has its shape and StoneMobius its clocks):
 * two upright figure eights of thick blue thread at the right of the chest, drawn on its front and on its back (the band
 * goes through the body: the inside of each loop is a hole, StoneBodyHoles, lined with thread), each a band of STRANDS
 * threads of the same picture as Stone Free's arm runs out as (StoneYarn) side by side, deep blue at its edges and pale
 * down its middle, a dark line along its one edge (it has but one: twice round), its thread flowing along it.
 * <p>
 * Where it is drawn is noted on the strip (the strip's own space as the world has it), for its light (StoneMobiusFx).
 */
public final class StoneMobiusFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /** A block of the model in the world (the game draws a player that much smaller than its model). */
    static final float SCALE=.9375f;
    /** Where the strip's own space has its middle on the torso (blocks of the model, down from the neck: the chest). */
    static final float CHEST_Y=4.6f/16;
    /** How many points once round an eight is laid of (a thread off its band's middle goes twice round). */
    static final int ROUND=78;
    /** How many times as thick as the arm's thread its threads are drawn (the big eight's, the small one's), its edge's, and the thread lining its holes. */
    static final float GAUGE=1.25f,GAUGE_SMALL=.7f,EDGE_GAUGE=.75f,EDGE_SMALL=.5f,RIM_GAUGE=.85f,RIM_SMALL=.55f;
    /** Its threads' colours from its edges to its middle (times the thread's own pale blue), its edge's dark line, and its holes' lining. */
    static final float[][] TONES={{.36f,.56f,.98f},{.5f,.7f,1f},{.7f,.86f,1f},{.92f,.98f,1f}};
    static final float[] EDGE={.1f,.15f,.34f},RIM={.42f,.62f,.96f};
    /** How far the dark line lies out of the band's edges (of its half width). */
    static final float EDGE_OUT=1.14f;
    /** How deep in the body the lining of each hole runs (blocks of the model: the torso is .25 deep). */
    static final float[] RIM_DEPTHS={-.085f,0,.085f};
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
        void color(float[] c){red=c[0];green=c[1];blue=c[2];}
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
    private static final float[] HOLE=new float[3];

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
        int pieces=draw(pose,buffers,light,s,t,pen);
        if(!StandAuraLayer.masking){piecesDrawn=Math.max(piecesDrawn,pieces);stripsDrawn++;}
    }

    /** Notes where the strip's own space ({@code pose}: as seen) is in the world this frame, into {@code into}. */
    static void note(Matrix4f into,Matrix4f pose){
        var cam=MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
        var back=new Matrix4f().set(com.mojang.blaze3d.systems.RenderSystem.getInverseViewRotationMatrix());
        into.identity().translate((float)cam.x,(float)cam.y,(float)cam.z).mul(back).mul(pose);
    }

    /** Draws strip {@code s} at {@code t} in the space {@code pose} (its own, as seen). Returns how many pieces of thread it gave. */
    static int draw(Matrix4f pose,VertexConsumerProvider buffers,int light,StoneMobius.Strip s,float t,Pen pen){
        float shown=s.shown(t);if(shown<=.004f)return 0;
        var p=pen.ready(pose,buffers,light);
        float size=s.size(t),band=s.band(t),flow=s.flow(t);
        if(band>.004f&&size>.01f)for(var e:StoneEight.EIGHTS){
            boolean small=e==StoneEight.SMALL;
            float drawn=s.drawn(t,small);if(drawn<=.002f)continue;
            for(int face=1;face>=-1;face-=2){
                int half=StoneMobius.STRANDS/2;
                for(int k=0;k<=half;k++){
                    // (a thread off its middle comes round to the band's other edge after once round: twice round, it is two of them)
                    float across=-1+2f*k/(StoneMobius.STRANDS-1);
                    line(pose,s,e,face,across,k,k==half?1:2,t,size,band,drawn,small?GAUGE_SMALL:GAUGE,true);
                    p.color(TONES[Math.min(TONES.length-1,k)]);
                    StoneYarn.lay(LINE,p.high,p.pixel,p.screen,shown,-flow+.17f*k+face*.31f,p);
                }
                // its one edge, a dark line twice round
                line(pose,s,e,face,EDGE_OUT,0,2,t,size,band,drawn,small?EDGE_SMALL:EDGE_GAUGE,false);
                p.color(EDGE);
                StoneYarn.lay(LINE,p.high,p.pixel,p.screen,shown,-flow*.5f,p);
            }
        }
        rims(pose,s,t,size,shown,flow,p);
        p.tone(1);
        return p.pieces;
    }
    /** Lays into LINE the thread {@code across} eight {@code e}'s band on face {@code face}, {@code laps} times round. */
    private static void line(Matrix4f pose,StoneMobius.Strip s,StoneEight.Shape e,int face,float across,int k,int laps,float t,float size,float band,float drawn,float gauge,boolean weaves){
        var l=LINE.clear().gauge(gauge);var at=P;
        int points=Math.min(StoneYarn.MOST-1,ROUND*laps);
        for(int q=0;q<=points;q++){
            float v=MathHelper.TAU*laps*q/points;
            // (the threads are laid side by side, not quite flat: each weaves a little, its neighbours the other way)
            float weave=weaves?.0035f*size*MathHelper.sin(v*7+k*MathHelper.PI+t*3.1f):0;
            StoneMobius.place(s,e,face,across,weave,v,t,size,band,drawn,at);
            l.add(pose,at.r,at.h,at.f,1,at.shown);
        }
    }
    /** The thread lining each hole through the body (seen through it from aside), as wide as the hole is open. */
    private static void rims(Matrix4f pose,StoneMobius.Strip s,float t,float size,float shown,float flow,Pen p){
        float open=s.holes(t);if(open<=.02f)return;
        for(int n=0;n<StoneEight.HOLES;n++){
            StoneEight.hole(n,Math.min(size,1.04f),HOLE);
            float radius=HOLE[2]*open;if(radius<=.004f)continue;
            float seed=StoneMobius.holeSeed(s,n);boolean small=n>=2;
            int points=small?28:48;
            for(int d=0;d<RIM_DEPTHS.length;d++){
                var l=LINE.clear().gauge(small?RIM_SMALL:RIM_GAUGE);
                for(int q=0;q<=points;q++){
                    float turn=MathHelper.TAU*q/points;
                    // (the hole's own uneven edge as the shader cuts it: the torso's x is the strip's -r, its y its -h)
                    float r=StoneEight.edge(radius,(float)MathHelper.atan2(-MathHelper.sin(turn),-MathHelper.cos(turn)),seed)+.003f;
                    l.add(pose,HOLE[0]+MathHelper.cos(turn)*r,HOLE[1]+MathHelper.sin(turn)*r,RIM_DEPTHS[d],1,1);
                }
                p.color(RIM);
                StoneYarn.lay(l,p.high,p.pixel,p.screen,shown*Math.min(1,open*1.5f),-flow*.7f+.23f*d+n,p);
            }
        }
    }
}
