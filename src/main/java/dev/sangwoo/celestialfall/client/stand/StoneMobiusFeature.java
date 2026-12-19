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
 * two upright figure eights at the right of the chest, drawn on its front and on its back (the band goes through the
 * body: the inside of each loop is a hole, StoneBodyHoles).
 * <p>
 * (As it was polished: the user asked for the band itself to be made far finer, fine close by, its light going round.)
 * Each eight's band is a body of its own: a ribbon laid round it ring by ring (flat faces, round edges), as wide as its
 * band and a third as thick, twisted half round at its crossing and standing up there over the other pass, its two ends
 * drawn to a point as it is drawn out of the chest (StoneBand draws it, as the anime's is: many fine threads lying along
 * it, wandering a little across it, a silken sheen on them and streaks of light running along them; light going round
 * in it in packets, each with a tail; and its dark outline, the same ribbon again with its far side pushed out). Each
 * hole is lined with a tube of the same thread through the body, seen from aside through it.
 * <p>
 * Where it is drawn is noted on the strip (the strip's own space as the world has it), for its light (StoneMobiusFx).
 */
public final class StoneMobiusFeature extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /** A block of the model in the world (the game draws a player that much smaller than its model). */
    static final float SCALE=.9375f;
    /** Where the strip's own space has its middle on the torso (blocks of the model, down from the neck: the chest). */
    static final float CHEST_Y=4.6f/16;
    /** How many rings each band is laid of once round (the big eight's, the small one's), and how many points round each ring. */
    static final int RINGS=200,RINGS_SMALL=112,AROUND=16,AROUND_SMALL=12;
    /** How square its ribbon is across (a superellipse's power: 2 an oval; more, its faces flatter and its edges rounder). */
    static final float SQUARE=4;
    /**
     * How many threads lie round each band, both its faces (even: the band has but one side), and how many streaks of
     * light run along each thread once round (whole: it meets itself), for its shader.
     */
    static final int FIBERS=32,FIBERS_SMALL=16,STREAKS=9,STREAKS_SMALL=5;
    /** The lining of each hole: points round it (a big loop's, a small one's), rings through the body, and the windings of its thread through it. */
    static final int LINING=40,LINING_SMALL=20,LINING_RINGS=5;
    static final float WINDINGS=16;
    /** How deep the lining runs each way from the body's middle (blocks of the model: to the jacket's face). */
    static final float DEPTH=.1406f;
    /** How fast the threads' picture flows along the band (of the light going round in it). */
    static final float STREAM=.55f;
    /**
     * How wide its dark outline is (of half the screen's height) close by and far off, and between what distances
     * (blocks) it goes from the one to the other: stone_free_band.vsh pushes it out so, and the aura's mask of its user's
     * body takes the band in that much bigger (StandAuraLayer: else it would take the outline, standing out of the body
     * there, for something hiding the body, and draw its light over it).
     */
    static final float OUTLINE_NEAR=.0075f,OUTLINE_FAR=.0026f,OUTLINE_FROM=1.5f,OUTLINE_TO=5.5f;
    /** Where the light comes from as the band's shader has it (as seen: from the upper left, a little toward the eye). */
    private static final Vector3f KEY=new Vector3f(-.58f,.72f,.38f).normalize();
    /** What was drawn last frame (the capture tools read these): the pieces of the band, and the strips. */
    public static int piecesDrawn,stripsDrawn;
    private static long countedAt=Long.MIN_VALUE;

    public StoneMobiusFeature(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    /**
     * What a frame's band is drawn with: its own layer (StoneBand); or Stone Free's thread layer, plain, where its shader
     * cannot be (a shader pack) and in the aura's mask (of the body: solid).
     */
    static final class Pen {
        static final float OPAQUE=24f/32;
        VertexConsumer buffer;int light,pieces;boolean mask,plain;
        Pen ready(VertexConsumerProvider buffers,int light){
            this.light=LightmapTextureManager.pack(Math.max(StoneFreeRenderer.THREAD_LIGHT,LightmapTextureManager.getBlockLightCoordinates(light)),LightmapTextureManager.getSkyLightCoordinates(light));
            pieces=0;mask=StandAuraLayer.masking;plain=mask||!StoneBand.available();
            buffer=buffers.getBuffer(plain?StoneFreeRenderer.threadLayer():StoneBand.layer());
            return this;
        }
        /**
         * One point: where it is and its normal (as seen), the light in it (0 to 2), how much of it shows, how far the
         * way along it lies toward the half way between the light and the eye (-1 to 1, for its sheen), where it is on
         * the band, what it is (StoneBand's) and its band's measure.
         */
        void point(Vector3f at,Vector3f normal,float lit,float shown,float sheen,float u,float v,int kind,int code){
            if(plain){
                if(mask){buffer.vertex(at.x,at.y,at.z,1,1,1,1,.5f,OPAQUE,OverlayTexture.DEFAULT_UV,light,normal.x,normal.y,normal.z);return;}
                float e=Math.min(1,lit);
                buffer.vertex(at.x,at.y,at.z,.3f+.55f*e,.58f+.4f*e,1,shown*.94f,.5f,OPAQUE,OverlayTexture.DEFAULT_UV,light,normal.x,normal.y,normal.z);
                return;
            }
            buffer.vertex(at.x,at.y,at.z,Math.min(1,lit*.5f),MathHelper.clamp(sheen*.5f+.5f,0,1),0,shown,u,v,(kind&0xFFFF)|(code<<16),light,normal.x,normal.y,normal.z);
        }
    }
    private final Pen pen=new Pen();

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

    // ───────────────────────────── laying it out ─────────────────────────────

    private static final StoneMobius.Frame F=new StoneMobius.Frame();
    private static final float[] HOLE=new float[3];
    private static final Vector3f A=new Vector3f(),B=new Vector3f(),C=new Vector3f(),D=new Vector3f();
    private static final Vector3f NA=new Vector3f(),NB=new Vector3f(),NC=new Vector3f(),ND=new Vector3f();
    /** Two rings of a band as seen (the last and this): each point's place and normal, and the ring's own measures. */
    private static final float[][] RING_AT={new float[3*(AROUND+1)],new float[3*(AROUND+1)]},RING_N={new float[3*(AROUND+1)],new float[3*(AROUND+1)]};
    /** How far round each point of the two rings is (0 to 1, by its length round: its threads lie evenly across its face). */
    private static final float[][] RING_V={new float[AROUND+1],new float[AROUND+1]};
    /** How far the way along each point of the two rings lies toward the half way between the light and the eye (-1 to 1). */
    private static final float[][] RING_SHEEN={new float[AROUND+1],new float[AROUND+1]};
    private static final Vector3f T=new Vector3f(),H=new Vector3f();
    /** How far the aura's mask pushes each point out (as the outline is: StandAuraLayer), and the projection's height. */
    private static boolean growing;private static float proj;
    /**
     * The ribbon's shape across, for each count of points round it: each point's way across and out of the band (of its
     * half width and half thickness) and its normal's (before they are measured).
     */
    private static final float[] SECTION=section(AROUND),SECTION_SMALL=section(AROUND_SMALL);
    static float[] section(int around){
        float[] q=new float[4*(around+1)];
        float e=2/SQUARE,g=2-2/SQUARE;
        for(int j=0;j<=around;j++){
            double phi=2*Math.PI*j/around;
            // (j round: the same as 0 to the last bit)
            float c=j==around?1:(float)Math.cos(phi),sn=j==around?0:(float)Math.sin(phi);
            q[4*j]=pow(c,e);q[4*j+1]=pow(sn,e);q[4*j+2]=pow(c,g);q[4*j+3]=pow(sn,g);
        }
        return q;
    }
    private static float pow(float c,float e){return Math.copySign((float)Math.pow(Math.abs(c),e),c);}
    private static final float[] RING_U=new float[2],RING_LIT=new float[2],RING_SHOWN=new float[2];

    /** Draws strip {@code s} at {@code t} in the space {@code pose} (its own, as seen). Returns how many pieces of it it gave. */
    static int draw(Matrix4f pose,VertexConsumerProvider buffers,int light,StoneMobius.Strip s,float t,Pen pen){
        float shown=s.shown(t);if(shown<=.004f)return 0;
        var p=pen.ready(buffers,light);
        growing=p.mask;proj=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        float size=s.size(t),band=s.band(t),flash=s.flash(t),round=s.circulated(t);
        // (which way round a quad's corners go for its face to be seen from outside, in the space it is seen in)
        boolean mirrored=pose.determinant3x3()<0;
        if(band>.004f&&size>.01f)for(var e:StoneEight.EIGHTS){
            float drawn=s.drawn(t,e==StoneEight.SMALL);if(drawn<=.002f)continue;
            for(int face=1;face>=-1;face-=2)band(pose,p,s,e,face,t,size,band,drawn,shown,flash,round,(face>0)!=mirrored);
        }
        if(!p.mask)linings(pose,p,s,t,size,shown,flash,round,mirrored);
        return p.pieces;
    }

    /**
     * Lays eight {@code e}'s band on face {@code face}: from its crossing both ways as far as it is drawn out (once round
     * all of it, meeting itself at its other crossing, half turned), ring by ring at even lengths along it; {@code outward}
     * whether its rings go round the way that faces out.
     */
    private static void band(Matrix4f pose,Pen p,StoneMobius.Strip s,StoneEight.Shape e,int face,float t,float size,float scale,float drawn,float shown,float flash,float round,boolean outward){
        boolean small=e==StoneEight.SMALL;
        int around=small?AROUND_SMALL:AROUND;
        int code=(small?FIBERS_SMALL:FIBERS)|((small?STREAKS_SMALL:STREAKS)<<6);
        float half=drawn>=1?MathHelper.PI:drawn*MathHelper.PI;
        float s0=StoneEight.along(e,StoneEight.CROSS-half),s1=StoneEight.along(e,StoneEight.CROSS+half);
        int n=Math.max(8,Math.round((small?RINGS_SMALL:RINGS)*(s1-s0)));
        for(int i=0;i<=n;i++){
            float sa=s0+(s1-s0)*i/n,v=StoneEight.v(e,sa);
            StoneMobius.frame(s,e,face,v,t,size,scale,drawn,F);
            int k=i&1;
            ring(pose,F,around,small?SECTION_SMALL:SECTION,RING_AT[k],RING_N[k],RING_V[k],RING_SHEEN[k]);
            RING_U[k]=sa-round*STREAM;
            RING_LIT[k]=StoneMobius.light(s,e,v,sa,t,drawn,F.lit,flash);
            RING_SHOWN[k]=shown*F.shown;
            if(i==0)continue;
            int was=k^1;
            if(RING_SHOWN[was]<=.004f&&RING_SHOWN[k]<=.004f)continue;
            for(int j=0;j<around;j++){
                // its face, outward; then (its own shader only) its outline, the same quad facing in
                quad(p,was,k,j,around,outward,0,code);
                if(!p.plain)quad(p,was,k,j,around,!outward,2,code);
            }
        }
    }
    /**
     * Lays ring {@code f} into {@code at}, {@code normal}, {@code round} and {@code sheen} as seen: {@code around} points
     * round its ribbon (and the first again; {@code q} its shape, SECTION's), its normals out of it, how far round it each
     * is by its length (0 to 1: half round on its other edge, as the band meets itself half turned), and how far its way
     * along lies toward the half way between the light and the eye there. Into the aura's mask, each point pushed out as
     * far as the outline is.
     */
    private static void ring(Matrix4f pose,StoneMobius.Frame f,int around,float[] q,float[] at,float[] normal,float[] round,float[] sheen){
        float a=Math.max(1e-5f,f.half),b=Math.max(1e-5f,f.thick);
        pose.transformDirection(T.set(f.tr,f.th,0));
        float tl=T.length();if(tl>1e-9f)T.div(tl);
        for(int j=0;j<=around;j++){
            float u=a*q[4*j],w=b*q[4*j+1];
            float x=f.r+u*f.wr+w*f.qr,y=f.h+u*f.wh+w*f.qh,z=f.f+u*f.wf+w*f.qf;
            pose.transformPosition(A.set(x,y,z));
            float nu=q[4*j+2]/a,nw=q[4*j+3]/b;
            float nx=nu*f.wr+nw*f.qr,ny=nu*f.wh+nw*f.qh,nz=nu*f.wf+nw*f.qf;
            pose.transformDirection(NA.set(nx,ny,nz));
            float l=NA.length();if(l>1e-9f)NA.div(l);
            float far=A.length();
            if(growing&&proj>1e-6f){float out=outline(far)*far/proj;A.add(NA.x*out,NA.y*out,NA.z*out);}
            at[3*j]=A.x;at[3*j+1]=A.y;at[3*j+2]=A.z;
            normal[3*j]=NA.x;normal[3*j+1]=NA.y;normal[3*j+2]=NA.z;
            // the half way between the light and the eye (the eye at the camera, where the band is seen from)
            if(far>1e-6f)H.set(-A.x/far+KEY.x,-A.y/far+KEY.y,-A.z/far+KEY.z);else H.set(KEY);
            float hl=H.length();
            sheen[j]=hl>1e-9f?T.dot(H)/hl:0;
        }
        rounds(q,around,a,b,round);
    }
    /** How wide the outline is {@code far} blocks off (of half the screen's height: stone_free_band.vsh's). */
    static float outline(float far){
        float k=MathHelper.clamp((far-OUTLINE_FROM)/(OUTLINE_TO-OUTLINE_FROM),0,1);
        k=k*k*(3-2*k);
        return OUTLINE_NEAR+(OUTLINE_FAR-OUTLINE_NEAR)*k;
    }
    /**
     * How far round a ribbon {@code a} wide and {@code b} thick (halves) each of its {@code around} points is (and the
     * first again: {@code q} its shape, SECTION's), into {@code round}: by its length round (0 to 1).
     */
    static void rounds(float[] q,int around,float a,float b,float[] round){
        float lx=a*q[0],ly=b*q[1],length=0;
        round[0]=0;
        for(int j=1;j<=around;j++){
            float u=a*q[4*j],w=b*q[4*j+1];
            length+=(float)Math.sqrt((u-lx)*(u-lx)+(w-ly)*(w-ly));
            round[j]=length;lx=u;ly=w;
        }
        float k=length>1e-9f?1/length:0;
        for(int j=1;j<around;j++)round[j]*=k;
        round[around]=1;
    }
    /** One quad of a band between its last ring and this one, {@code j} round: its corners the way {@code outward} says. */
    private static void quad(Pen p,int was,int is,int j,int around,boolean outward,int kind,int code){
        float[] vw=RING_V[was],vi=RING_V[is],sw=RING_SHEEN[was],si=RING_SHEEN[is];
        corner(A,NA,was,j);corner(B,NB,was,j+1);corner(C,NC,is,j+1);corner(D,ND,is,j);
        if(outward){
            p.point(A,NA,RING_LIT[was],RING_SHOWN[was],sw[j],RING_U[was],vw[j],kind,code);
            p.point(B,NB,RING_LIT[was],RING_SHOWN[was],sw[j+1],RING_U[was],vw[j+1],kind,code);
            p.point(C,NC,RING_LIT[is],RING_SHOWN[is],si[j+1],RING_U[is],vi[j+1],kind,code);
            p.point(D,ND,RING_LIT[is],RING_SHOWN[is],si[j],RING_U[is],vi[j],kind,code);
        }else{
            p.point(A,NA,RING_LIT[was],RING_SHOWN[was],sw[j],RING_U[was],vw[j],kind,code);
            p.point(D,ND,RING_LIT[is],RING_SHOWN[is],si[j],RING_U[is],vi[j],kind,code);
            p.point(C,NC,RING_LIT[is],RING_SHOWN[is],si[j+1],RING_U[is],vi[j+1],kind,code);
            p.point(B,NB,RING_LIT[was],RING_SHOWN[was],sw[j+1],RING_U[was],vw[j+1],kind,code);
        }
        p.pieces++;
    }
    private static void corner(Vector3f at,Vector3f n,int ring,int j){
        float[] a=RING_AT[ring],m=RING_N[ring];
        at.set(a[3*j],a[3*j+1],a[3*j+2]);n.set(m[3*j],m[3*j+1],m[3*j+2]);
    }

    /** The thread lining each hole through the body: a tube round its edge from the jacket's face in front to the one behind, seen from inside. */
    private static void linings(Matrix4f pose,Pen p,StoneMobius.Strip s,float t,float size,float shown,float flash,float round,boolean mirrored){
        float open=s.holes(t);if(open<=.02f)return;
        float lit=Math.min(2,.15f+.45f*s.charge(t)+.5f*flash+StoneMobius.FLUNG_LIGHT*s.flung(t));
        float alpha=shown*Math.min(1,open*1.5f);
        for(int n=0;n<StoneEight.HOLES;n++){
            StoneEight.hole(n,Math.min(size,1.04f),HOLE);
            float radius=HOLE[2]*open;if(radius<=.004f)continue;
            int around=n>=2?LINING_SMALL:LINING;
            for(int i=0;i<LINING_RINGS;i++){
                float d0=-DEPTH+2*DEPTH*i/LINING_RINGS,d1=-DEPTH+2*DEPTH*(i+1)/LINING_RINGS;
                float u0=(d0/DEPTH*.5f+.5f)*WINDINGS-round*STREAM*2,u1=(d1/DEPTH*.5f+.5f)*WINDINGS-round*STREAM*2;
                for(int j=0;j<around;j++){
                    float a0=MathHelper.TAU*j/around,a1=MathHelper.TAU*(j+1)/around;
                    lining(pose,HOLE[0],HOLE[1],radius,a0,d0,A,NA);lining(pose,HOLE[0],HOLE[1],radius,a1,d0,B,NB);
                    lining(pose,HOLE[0],HOLE[1],radius,a1,d1,C,NC);lining(pose,HOLE[0],HOLE[1],radius,a0,d1,D,ND);
                    float v0=j/(float)around,v1=(j+1)/(float)around;
                    // (seen from inside: its corners the other way round from its outside's)
                    if(!mirrored){
                        p.point(A,NA,lit,alpha,0,u0,v0,1,0);p.point(D,ND,lit,alpha,0,u1,v0,1,0);
                        p.point(C,NC,lit,alpha,0,u1,v1,1,0);p.point(B,NB,lit,alpha,0,u0,v1,1,0);
                    }else{
                        p.point(A,NA,lit,alpha,0,u0,v0,1,0);p.point(B,NB,lit,alpha,0,u0,v1,1,0);
                        p.point(C,NC,lit,alpha,0,u1,v1,1,0);p.point(D,ND,lit,alpha,0,u1,v0,1,0);
                    }
                    p.pieces++;
                }
            }
        }
    }
    private static void lining(Matrix4f pose,float r,float h,float radius,float turn,float depth,Vector3f at,Vector3f n){
        float c=MathHelper.cos(turn),sn=MathHelper.sin(turn);
        pose.transformPosition(at.set(r+radius*c,h+radius*sn,depth));
        pose.transformDirection(n.set(-c,-sn,0));
        float l=n.length();if(l>1e-9f)n.div(l);
    }
}
