package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.stand.StoneBeatdown.Beat;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * (2.217.0, the user: "붉은 철망에서 때리는 구도도 너무너무 이상함", and their notes: "본체와 스탠드는 같은 쪽, 상대는 철망
 * 건너편. 붉은 굵은 창살과 얇은 사선 철망이 상대의 얼굴과 옷 일부를 실제로 가리게", "테스트용 돌벽은 위치 기준으로만 쓰고
 * 필요하면 컷신 동안에만 보이는 철문과 양옆 벽을 그려줘. 실제 월드 블록이나 전투 판정을 바꿀 필요는 없어", and the
 * drawing: "철창은 그대로 두고, 카메라를 반대편으로 옮긴다") The cell Stone Free's beatdown is seen in on its cutscene's
 * camera alone: a fence of red bars and slanted chain-link wire across the way from its user to the one it struck, just
 * short of where they are held (StoneBeatdown.cage), its user and its stand on the near side, they on the far side; the
 * walls either side of it (dark red in the cell, cold grey in the hall); and the hall beyond it (its ceiling, floor and
 * far wall, grey). The rush through the fence is seen from in the cell (⑤: the fence and the walls), the one struck
 * yanked face first into it from the hall (⑨: all of it). Nothing of the world is changed: it
 * is drawn on that camera alone (everyone else sees the world), in full light, its pictures made by
 * tools/stand/make_stone_cage.py.
 */
final class StoneCage {
    private StoneCage(){}

    static final Identifier MESH=CelestialFall.id("textures/entity/stone_cage_mesh.png"),BAR=CelestialFall.id("textures/entity/stone_cage_bar.png"),
        WALL=CelestialFall.id("textures/entity/stone_cage_wall.png");
    /**
     * Which of it a shot has (StoneBeatdown.caged): the fence, the walls either side of it, the hall beyond it; the fence
     * narrowed to a door (DOOR_HALF: seen from the hall, ⑨, the clip's iron door in its wall; from in the cell, ⑤, the
     * fence wide across the frame); (2.217.0) its bars alone, no wire (BARS: the first blow's shot, ②, from just beyond the
     * fence, where its wire would cross the frame in thick lines).
     */
    static final int FENCE=1,WALLS=2,HALL=4,DOOR=8,BARS=16;
    /**
     * Its sizes (blocks; along: from the fence, toward the hall; across: to its user's right of the line to them): the
     * fence's half width, its top, the ceiling, how far the walls go either way, how thick they are, how deep the hall is.
     */
    static final double FENCE_HALF=2.2,DOOR_HALF=1,TOP=2.75,ROOF=3.3,WALL_HALF=14,WALL_DEEP=.3,HALL_DEEP=3.2;
    /** (2.217.0) How high the fence goes standing alone (⑤: no walls round it; over the top of the frame looking up through it). */
    static final double FENCE_TOP=4.6;
    /**
     * The bars: their half width, where the first stands (across: a little right of the line to them, so one crosses
     * the face of the one struck seen from the cell, and their fists come in between it and the next), how far apart
     * they are; the rails across (their half height, how high); the posts at the fence's sides (half width).
     */
    static final double BAR_HALF=.045,BAR_FIRST=.1,BAR_GAP=.54,RAIL_HALF=.035,POST_HALF=.07;
    static final double[] RAILS={.08,1.05};
    /**
     * (2.217.0, the user's notes on the clip's last shot: "눈 사이를 굵은 세로 창살 하나가 가르고") Where the door's first bar
     * stands (across): a little left of the line to them, so from beside their face (the two faces, ⑩, until 2.219.0) one
     * stands between theirs and its user's (BAR_FIRST's, so near their face, was seen against its edge).
     */
    static final double DOOR_FIRST=-.12;
    /**
     * (2.217.0) Where the first of the bars stands when they are seen alone (BARS, ②): a gap's middle on the line to them,
     * so the thread arm of the first blow goes through between two (it crosses the fence about on the line).
     */
    static final double BARS_FIRST=BAR_GAP/2;
    /** Where the first of the bars of {@code parts} stands (across). */
    static double firstBar(int parts){return (parts&DOOR)!=0?DOOR_FIRST:(parts&BARS)!=0?BARS_FIRST:BAR_FIRST;}
    /** How wide one tile of the wire's picture is (blocks: two of its diamonds), and one of the bar's along it. */
    static final double MESH_TILE=.28,BAR_TILE=.4,WALL_TILE=1.6;
    /** Its colours: the hall's grey (walls, ceiling, floor), the cell's red, the bars and the wire as they are. */
    static final float[] GREY={.62f,.64f,.7f},CEIL={.42f,.44f,.5f},FLOOR={.5f,.5f,.55f},RED={.46f,.08f,.09f},IRON={1,1,1};
    static final int LIGHT=0xF000F0;

    /** The set this frame: the cage of the beatdown on this client's camera (a point on the fence in line with them, on the ground), and how it lies. */
    /** (2.217.0) How far the door is rattled as their face hits it (blocks). */
    static final double RATTLE=.035;
    private static Vec3d o,f,r,cam;private static Matrix4f pose;private static Matrix3f normals;
    /** This frame's fence's half width (FENCE_HALF, or DOOR_HALF for a door) and its top (TOP in its walls, or FENCE_TOP alone). */
    private static double half=FENCE_HALF,top=TOP,first=BAR_FIRST;

    static void render(MinecraftClient mc,WorldRenderContext c){
        var b=StoneBeatdown.onCamera();if(b==null||c.consumers()==null)return;
        float t=b.age(c.tickDelta());
        int parts=StoneBeatdown.caged(b,t);if(parts==0)return;
        o=StoneBeatdown.cage(b);f=b.f;r=b.r;cam=c.camera().getPos();half=(parts&DOOR)!=0?DOOR_HALF:FENCE_HALF;top=(parts&WALLS)!=0?TOP:FENCE_TOP;first=firstBar(parts);
        // (2.217.0, the user's notes on the clip's G: "철창과 머리가 한 번만 떨려") the door rattled once as their face hits it
        if((parts&DOOR)!=0){float s=t-StoneBeatdown.SLAM;if(s>0&&s<.5f)o=o.add(f.multiply(RATTLE*Math.exp(-s/.06)*Math.sin(s*90)));}
        // (2.218.0) and the fence driven back by each fist of the rush through it (⑤)
        if((parts&FENCE)!=0)o=o.add(f.multiply(StoneBeatdown.fenceShake(b,t)));
        pose=c.matrixStack().peek().getPositionMatrix();normals=c.matrixStack().peek().getNormalMatrix();
        var consumers=c.consumers();
        if((parts&(FENCE|BARS))!=0){
            if((parts&FENCE)!=0)fence(consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(MESH)));
            bars(consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(BAR)));
        }
        // (seen from either side: no face of it is culled)
        if((parts&WALLS)!=0)walls(consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(WALL)));
        if((parts&HALL)!=0)hall(consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(WALL)));
    }

    // ───────────────────────────── its parts ─────────────────────────────

    /** The wire across the fence (seen from either side). */
    private static void fence(VertexConsumer v){
        double h=half-POST_HALF;
        quad(v,IRON,0,0,-h,0,top,-h,0,top,h,0,0,h,-1,0,0,-h/MESH_TILE,0,h/MESH_TILE,top/MESH_TILE);
    }
    /** The bars, the rails across them, and the posts at its sides. */
    private static void bars(VertexConsumer v){
        for(double s=first-BAR_GAP*Math.floor((half-POST_HALF+first)/BAR_GAP);s<half-POST_HALF-BAR_HALF;s+=BAR_GAP)
            if(s>-half+POST_HALF+BAR_HALF)upright(v,s,BAR_HALF,0,top);
        for(int side=-1;side<=1;side+=2)upright(v,side*(half-POST_HALF),POST_HALF,0,top);
        for(double y:RAILS)rail(v,y,RAIL_HALF,-half+POST_HALF,half-POST_HALF);
        rail(v,top-.05,RAIL_HALF,-half+POST_HALF,half-POST_HALF);
    }
    /** A square upright (across at {@code s}, {@code half} wide, from {@code y0} up to {@code y1}): its four sides. */
    private static void upright(VertexConsumer v,double s,double half,double y0,double y1){
        double tv=(y1-y0)/BAR_TILE;
        // facing the hall, facing the cell, to the right, to the left
        quad(v,IRON,half,y0,s-half,half,y1,s-half,half,y1,s+half,half,y0,s+half,1,0,0,0,0,1,tv);
        quad(v,IRON,-half,y0,s+half,-half,y1,s+half,-half,y1,s-half,-half,y0,s-half,-1,0,0,0,0,1,tv);
        quad(v,IRON,half,y0,s+half,half,y1,s+half,-half,y1,s+half,-half,y0,s+half,0,0,1,0,0,1,tv);
        quad(v,IRON,-half,y0,s-half,-half,y1,s-half,half,y1,s-half,half,y0,s-half,0,0,-1,0,0,1,tv);
    }
    /** A square rail across the fence at {@code y} ({@code half} high), from {@code s0} to {@code s1}. */
    private static void rail(VertexConsumer v,double y,double half,double s0,double s1){
        double tv=(s1-s0)/BAR_TILE,a=half;
        quad(v,IRON,a,y-half,s0,a,y+half,s0,a,y+half,s1,a,y-half,s1,1,0,0,0,0,1,tv);
        quad(v,IRON,-a,y-half,s1,-a,y+half,s1,-a,y+half,s0,-a,y-half,s0,-1,0,0,0,0,1,tv);
        quad(v,IRON,a,y+half,s0,-a,y+half,s0,-a,y+half,s1,a,y+half,s1,0,1,0,0,0,1,tv);
        quad(v,IRON,-a,y-half,s0,a,y-half,s0,a,y-half,s1,-a,y-half,s1,0,-1,0,0,0,1,tv);
    }
    /**
     * The walls either side of the fence and over it: grey on the hall's side, dark red on the cell's, their edges round
     * the opening; laid a block at a time, darker further along (no light out there).
     */
    private static void walls(VertexConsumer v){
        for(int side=-1;side<=1;side+=2){
            for(double s=half;s<WALL_HALF;s+=1){
                double a=side*s,b=side*Math.min(WALL_HALF,s+1);
                double s0=Math.min(a,b),s1=Math.max(a,b);
                // the hall's side, the cell's
                strip(v,GREY,0,s0,s1,0,ROOF,1);
                strip(v,RED,-WALL_DEEP,s0,s1,0,ROOF,-1);
            }
            // the edge of the opening
            double s=side*half;
            quad(v,shade(GREY,s,.85f),0,0,s,0,TOP,s,-WALL_DEEP,TOP,s,-WALL_DEEP,0,s,0,0,-side,0,0,WALL_DEEP/WALL_TILE,TOP/WALL_TILE);
        }
        // over the fence
        strip(v,GREY,0,-half,half,TOP,ROOF,1);
        strip(v,RED,-WALL_DEEP,-half,half,TOP,ROOF,-1);
        quad(v,shade(GREY,0,.7f),0,TOP,-half,-WALL_DEEP,TOP,-half,-WALL_DEEP,TOP,half,0,TOP,half,0,-1,0,0,0,2*half/WALL_TILE,WALL_DEEP/WALL_TILE);
    }
    /** A face of a wall (along at {@code a}, across from {@code s0} to {@code s1}, from {@code y0} up to {@code y1}), facing the hall ({@code way} 1) or the cell (-1). */
    private static void strip(VertexConsumer v,float[] rgb,double a,double s0,double s1,double y0,double y1,int way){
        float[] c0=shade(rgb,s0,1),c1=shade(rgb,s1,1);
        double u0=s0/WALL_TILE,u1=s1/WALL_TILE,v0=y0/WALL_TILE,v1=y1/WALL_TILE;
        if(way>0)quad2(v,c0,c1,a,y0,s0,a,y1,s0,a,y1,s1,a,y0,s1,1,0,0,u0,v1,u1,v0);
        else quad2(v,c1,c0,a,y0,s1,a,y1,s1,a,y1,s0,a,y0,s0,-1,0,0,u1,v1,u0,v0);
    }
    /** The hall beyond the fence: its ceiling, its floor and its far wall, a block at a time across, darker further along. */
    private static void hall(VertexConsumer v){
        for(double s=-WALL_HALF;s<WALL_HALF;s+=1){
            double s0=s,s1=s+1;
            float[] c0=shade(CEIL,s0,1),c1=shade(CEIL,s1,1),g0=shade(FLOOR,s0,1),g1=shade(FLOOR,s1,1);
            quad2(v,c0,c1,0,ROOF,s0,HALL_DEEP,ROOF,s0,HALL_DEEP,ROOF,s1,0,ROOF,s1,0,-1,0,s0/WALL_TILE,0,s1/WALL_TILE,HALL_DEEP/WALL_TILE);
            quad2(v,g1,g0,0,0,s1,HALL_DEEP,0,s1,HALL_DEEP,0,s0,0,0,s0,0,1,0,s1/WALL_TILE,0,s0/WALL_TILE,HALL_DEEP/WALL_TILE);
            strip(v,GREY,HALL_DEEP,s0,s1,0,ROOF,-1);
        }
    }
    /** {@code rgb} darker {@code across} blocks along from the fence (the light is at the fence), times {@code k}. */
    static float[] shade(float[] rgb,double across,float k){
        float d=(float)(k/(1+.09*Math.max(0,Math.abs(across)-half)));
        return new float[]{rgb[0]*d,rgb[1]*d,rgb[2]*d};
    }

    // ───────────────────────────── laying it ─────────────────────────────

    /** A point of the set (along, up, across) where the camera has it. */
    private static float[] at(double a,double y,double s){
        Vec3d p=o.add(f.multiply(a)).add(r.multiply(s)).add(0,y,0).subtract(cam);
        return new float[]{(float)p.x,(float)p.y,(float)p.z};
    }
    /** A quad of one colour: its corners (along, up, across) in turn, its way out (along, up, across), and its picture from (u0, v0) to (u1, v1). */
    private static void quad(VertexConsumer v,float[] rgb,double a0,double y0,double s0,double a1,double y1,double s1,double a2,double y2,double s2,double a3,double y3,double s3,
            double na,double ny,double ns,double u0,double v0,double u1,double v1){
        quad2(v,rgb,rgb,a0,y0,s0,a1,y1,s1,a2,y2,s2,a3,y3,s3,na,ny,ns,u0,v0,u1,v1);
    }
    /** A quad whose first two corners are {@code c0} and last two {@code c1}. */
    private static void quad2(VertexConsumer v,float[] c0,float[] c1,double a0,double y0,double s0,double a1,double y1,double s1,double a2,double y2,double s2,double a3,double y3,double s3,
            double na,double ny,double ns,double u0,double v0,double u1,double v1){
        Vec3d n=f.multiply(na).add(r.multiply(ns)).add(0,ny,0);
        float nx=(float)n.x,nyy=(float)n.y,nz=(float)n.z;
        vertex(v,at(a0,y0,s0),c0,(float)u0,(float)v1,nx,nyy,nz);
        vertex(v,at(a1,y1,s1),c0,(float)u0,(float)v0,nx,nyy,nz);
        vertex(v,at(a2,y2,s2),c1,(float)u1,(float)v0,nx,nyy,nz);
        vertex(v,at(a3,y3,s3),c1,(float)u1,(float)v1,nx,nyy,nz);
    }
    private static void vertex(VertexConsumer v,float[] p,float[] c,float u,float w,float nx,float ny,float nz){
        v.vertex(pose,p[0],p[1],p[2]).color(c[0],c[1],c[2],1f).texture(u,w).overlay(OverlayTexture.DEFAULT_UV).light(LIGHT).normal(normals,nx,ny,nz).next();
    }
}
