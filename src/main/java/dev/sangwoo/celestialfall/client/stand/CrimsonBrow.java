package dev.sangwoo.celestialfall.client.stand;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * The Epitaph on its user's brow (2.239.0, the user's words: '플레이어 머리에서 에피타프가 생기고'): the small face that lies on King
 * Crimson's own forehead, block for block (FACE_ART of tools/stand/sculpt_king_crimson.py), on theirs. It is as wide as
 * half of it and lies between their hair's edge and their eyes: neither stands out over their head nor covers their eyes.
 * <p>
 * It comes out of the brow a block at a time from its middle outwards, each crimson and glowing as it does, its eyes last;
 * and goes the same way as the future is lost from sight. Everyone sees it. (2.242.0) Their T has it out as well, for the
 * moment they wait for a blow to come ({@link CrimsonCounter#brow}).
 */
public final class CrimsonBrow extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
    /**
     * Its face's right half, from the middle outwards, rows down: what is drawn on each block, as FACE_ART has it (p q r its
     * pinks, middle to darkest; E G its eye's greens; t teeth, s the gaps between them; a . nothing). CrimsonBrowTest holds it to that.
     */
    static final String[] FACE={"....",".....","r.....","rp....","p.rr..","..EGp.",".p.p..","qp....","rrr...","tstr.","tsttr","rrrr","...","r."};
    /** Seconds until its last block is out, its eyes open, each block takes to come out; it is gone after. */
    static final float OUT=.36f,EYES=.34f,EACH=.09f,GONE=.5f;
    /** A block's side (pixels of a skin), and how far before the face its frame and it stand. */
    private static final float SIDE=.25f,FRAME=.27f,STANDS=.5f;
    private static final Identifier WHITE=new Identifier("textures/misc/white.png");
    public CrimsonBrow(FeatureRendererContext<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> context){super(context);}

    /** What is at a block of its picture ({@code row}s down from the frame's top, {@code col}umns out from its middle): 0 nothing, 'F' its frame, or its face's letter. */
    static char at(int row,int col){
        if(face(row,col))return FACE[row-1].charAt(col);
        for(int r=-1;r<=1;r++)for(int c=-1;c<=1;c++)if(face(row+r,Math.abs(col+c)))return 'F';
        return 0;
    }
    private static boolean face(int row,int col){return row>=1&&row<=FACE.length&&col>=0&&col<FACE[row-1].length();}
    static final int ROWS=FACE.length+2,COLUMNS=7;
    static int colour(char at,int row,int col){
        return switch(at){
            case 'F'->row<6?0x887e99:row<12?0x6a607c:0x4c4460;
            case 'p'->0xd0769a;case 'q'->0xa34a72;case 'r'->0x5a2040;case 'E'->0x0f4420;case 'G'->0x6fdc55;case 't'->0xffffff;case 's'->0xa99dba;
            // (lit from above, as King Crimson's is painted)
            default->row<=3?0xfac3d6:row<=10&&col<4?0xeb9fbb:0xd98aab;
        };
    }
    /** When a block comes out (0 the first to 1 the last): from its middle outwards, not all of a ring at once. */
    private static float order(int row,int col,int side){
        int h=(row*374761393+col*668265263+side*1274126177)*1103515245;h^=h>>>15;
        float far=(float)Math.hypot((row-6)/8.5,col/6.5);
        return Math.min(1,.78f*Math.min(1,far)+.22f*((h&1023)/1023f));
    }

    @Override public void render(MatrixStack matrices,VertexConsumerProvider buffers,int light,AbstractClientPlayerEntity player,float limbAngle,float limbDistance,float tickDelta,float animationProgress,float headYaw,float headPitch){
        if(player.isInvisible())return;
        var s=CrimsonEpitaph.of(player.getUuid());float age=0,over=GONE,shine=0;
        if(s!=null){age=s.age(tickDelta);over=s.over(tickDelta);}
        // (2.242.0) and for their T (CrimsonCounter): out at once and burning as they foresee, gone as soon; if H has it out it burns all the same
        var counter=CrimsonCounter.brow(player.getUuid(),tickDelta);
        if(counter!=null){shine=counter[2];if(over>=0){age=counter[0];over=counter[1];}}
        if(over>=GONE)return;
        // (over a helmet, should they wear one)
        float skin=player.getEquippedStack(EquipmentSlot.HEAD).isEmpty()?4.5f:5.05f;
        matrices.push();getContextModel().head.rotate(matrices);
        var to=buffers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));var m=matrices.peek().getPositionMatrix();var n=matrices.peek().getNormalMatrix();
        // (2.243.1: as they foresee their body is flushed, and it is not)
        int overlay=counter!=null?CrimsonFlush.AS_IT_IS:LivingEntityRenderer.getOverlay(player,0);
        for(int row=0;row<ROWS;row++)for(int col=0;col<COLUMNS;col++){
            char at=at(row,col);if(at==0)continue;boolean eye=at=='E'||at=='G';
            for(int side=-1;side<=1;side+=2){
                float order=order(row,col,side),in=(age-(eye?EYES:order*(OUT-EACH)))/EACH,go=over<0?1:1-(over-order*(GONE-.16f))/.16f;
                float there=Math.min(1,Math.min(in,go));if(there<=0)continue;
                // crimson and glowing as it comes and goes; its eyes flare as they open, and shine from then on
                float hot=over>=0?1-Math.max(0,Math.min(1,go*1.4f-.4f)):1-Math.max(0,Math.min(1,(in-.6f)/2.4f));
                int c=colour(at,row,col);float r=(c>>16&255)/255f,g=(c>>8&255)/255f,b=(c&255)/255f;
                // (burning: its blocks redden, light and dark after one another, from its middle outwards)
                hot=Math.max(hot,shine*(.34f+.3f*(float)Math.sin(age*7-order*5)));
                if(eye){float open=Math.max(shine*.8f,1-Math.max(0,Math.min(1,(age-EYES-.05f)/.3f)));r+=(.95f-r)*open*.8f;g+=(1-g)*open*.8f;b+=(.85f-b)*open*.8f;if(over<0)hot=0;}
                r+=(1-r)*hot*.92f;g+=(.12f-g)*hot*.92f;b+=(.25f-b)*hot*.92f;
                float size=SIDE*.5f*Math.min(1,.35f+.65f*there),x=side*(col+.5f)*SIDE,y=-8+(row+.5f)*SIDE,z=-(skin+(at=='F'?FRAME:STANDS)*(over<0?CrimsonPunch.smooth(there):1));
                block(to,m,n,x-size,y-size,z,x+size,y+size,-3.9f,r,g,b,eye||hot>.35f?LightmapTextureManager.MAX_LIGHT_COORDINATE:light,overlay);
            }
        }
        matrices.pop();
    }
    /** A block of it, from its front ({@code z}) back into the head: its back is never seen. */
    private static void block(VertexConsumer to,Matrix4f m,Matrix3f n,float x0,float y0,float z,float x1,float y1,float back,float r,float g,float b,int light,int overlay){
        face(to,m,n,x0,y0,z,x1,y0,z,x1,y1,z,x0,y1,z,0,0,-1,r,g,b,light,overlay);
        face(to,m,n,x0,y0,back,x1,y0,back,x1,y0,z,x0,y0,z,0,-1,0,r,g,b,light,overlay);
        face(to,m,n,x0,y1,z,x1,y1,z,x1,y1,back,x0,y1,back,0,1,0,r,g,b,light,overlay);
        face(to,m,n,x0,y0,back,x0,y0,z,x0,y1,z,x0,y1,back,-1,0,0,r,g,b,light,overlay);
        face(to,m,n,x1,y0,z,x1,y0,back,x1,y1,back,x1,y1,z,1,0,0,r,g,b,light,overlay);
    }
    private static void face(VertexConsumer to,Matrix4f m,Matrix3f n,float ax,float ay,float az,float bx,float by,float bz,float cx,float cy,float cz,float dx,float dy,float dz,float nx,float ny,float nz,float r,float g,float b,int light,int overlay){
        to.vertex(m,ax/16,ay/16,az/16).color(r,g,b,1f).texture(.5f,.5f).overlay(overlay).light(light).normal(n,nx,ny,nz).next();
        to.vertex(m,bx/16,by/16,bz/16).color(r,g,b,1f).texture(.5f,.5f).overlay(overlay).light(light).normal(n,nx,ny,nz).next();
        to.vertex(m,cx/16,cy/16,cz/16).color(r,g,b,1f).texture(.5f,.5f).overlay(overlay).light(light).normal(n,nx,ny,nz).next();
        to.vertex(m,dx/16,dy/16,dz/16).color(r,g,b,1f).texture(.5f,.5f).overlay(overlay).light(light).normal(n,nx,ny,nz).next();
    }
}
