package dev.sangwoo.celestialfall.client.vfx;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Solid pieces of the world thrown about by the effects, drawn with the real block models before the effect
 * layer (so the effects are hidden behind them): chunks of the ground block flying and bouncing, and ground
 * blocks lifted in a travelling wave. Only a picture: the world's blocks never change. Every motion is a closed
 * function of time (no per-tick simulation), so it plays smoothly at any frame rate.
 */
public final class FxSolids {
    public static final double GRAVITY=22;
    private final MinecraftClient mc;
    private final MatrixStack matrices;
    private final Vec3d camera;
    private int drawn;
    private final net.minecraft.util.math.random.Random random=net.minecraft.util.math.random.Random.create(42);
    FxSolids(MinecraftClient mc,MatrixStack matrices,Vec3d camera){this.mc=mc;this.matrices=matrices;this.camera=camera;}

    /**
     * Where a chunk thrown from {@code p0} with velocity {@code v0} is {@code t} seconds later, bouncing on the
     * plane y = {@code ground} (restitution .32, the sideways speed halved on each bounce) and resting after three
     * bounces. The chunk's lowest point never goes below the ground.
     */
    public static Vec3d flight(Vec3d p0,Vec3d v0,double ground,double t){
        double x=p0.x,y=Math.max(p0.y,ground),z=p0.z,vx=v0.x,vy=v0.y,vz=v0.z,left=Math.max(0,t);
        for(int bounce=0;bounce<4;bounce++){
            // Time to reach the ground from height y with upward speed vy.
            double h=y-ground,hit=(vy+Math.sqrt(vy*vy+2*GRAVITY*h))/GRAVITY;
            if(left<=hit)return new Vec3d(x+vx*left,y+vy*left-GRAVITY*left*left/2,z+vz*left);
            x+=vx*hit;z+=vz*hit;y=ground;double down=vy-GRAVITY*hit;left-=hit;
            vy=-down*.32;vx*=.5;vz*=.5;
            if(vy<.4)break;
        }
        // At rest, sliding to a stop.
        double slide=Math.min(left,.25);
        return new Vec3d(x+vx*slide*(1-slide/.5),ground,z+vz*slide*(1-slide/.5));
    }
    /** Height a lifted ground block rises to: a crest of {@code amplitude} travelling out at {@code speed} blocks a second. */
    public static double wave(double distance,double t,double amplitude,double speed,double width){
        if(t<=0)return 0;double front=speed*t,k=(distance-front)/width;
        if(Math.abs(k)>3)return 0;
        return amplitude*Math.exp(-k*k)*Math.exp(-distance/18);
    }

    /** The full block below {@code p} (the ground a chunk is torn from), or null if there is none within 3 blocks. */
    public BlockState ground(Vec3d p){
        World world=mc.world;if(world==null)return null;
        BlockPos pos=BlockPos.ofFloored(p);
        for(int i=0;i<4;i++){
            BlockState s=world.getBlockState(pos);
            if(!s.isAir()&&s.isFullCube(world,pos))return s;
            pos=pos.down();
        }
        return null;
    }
    /** Top surface height of the ground below {@code p} (falls back to p.y). */
    public double groundY(Vec3d p){return groundY(mc.world,p);}
    /** The same in {@code world} (null: p.y). */
    public static double groundY(World world,Vec3d p){
        if(world==null)return p.y;
        BlockPos pos=BlockPos.ofFloored(p.x,p.y+.5,p.z);
        for(int i=0;i<5;i++){
            BlockState s=world.getBlockState(pos);
            if(!s.isAir()&&s.isFullCube(world,pos))return pos.getY()+1;
            pos=pos.down();
        }
        return p.y;
    }
    /** The block at {@code pos} if it is a full block with open air above it (a piece of floor that can heave), else null. */
    public BlockState surface(BlockPos pos){
        World world=mc.world;if(world==null)return null;
        BlockState s=world.getBlockState(pos);
        if(s.isAir()||!s.isFullCube(world,pos))return null;
        BlockState above=world.getBlockState(pos.up());
        return above.isAir()||!above.isSolidBlock(world,pos.up())?s:null;
    }
    /** A chunk of {@code state}: a small copy of the block, {@code size} blocks across, turned by the angles (degrees). */
    public void chunk(BlockState state,Vec3d p,double size,float yaw,float pitch,float roll){
        if(state==null||!(size>.01)||p.squaredDistanceTo(camera)>64*64)return;
        matrices.push();
        matrices.translate(p.x-camera.x,p.y-camera.y,p.z-camera.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
        matrices.scale((float)size,(float)size,(float)size);
        matrices.translate(-.5,-.5,-.5);
        draw(state,BlockPos.ofFloored(p));
        matrices.pop();
    }
    /** (2.243.0) The same in the colour {@code state} has at {@code own}, and lit as the world over that (King Crimson's T: broken grass is as green as the grass it lies on). */
    public void chunk(BlockState state,Vec3d p,double size,float yaw,float pitch,float roll,BlockPos own){
        if(state==null||!(size>.01)||p.squaredDistanceTo(camera)>64*64)return;
        matrices.push();
        matrices.translate(p.x-camera.x,p.y-camera.y,p.z-camera.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
        matrices.scale((float)size,(float)size,(float)size);
        matrices.translate(-.5,-.5,-.5);
        whole(state,own);
        matrices.pop();
    }
    /**
     * (2.183.0) A chunk seen through, as solid as {@code alpha} (all of it from .995): drawn after every solid, its front
     * faces only, writing no depth, so whatever is behind it still shows (Crazy Diamond's H: a boulder hanging between the
     * camera and the body it follows, as Gold Experience's tree is).
     */
    public void chunk(BlockState state,Vec3d p,double size,float yaw,float pitch,float roll,float alpha){
        if(!(alpha<.995f)){chunk(state,p,size,yaw,pitch,roll);return;}
        if(state==null||!(size>.01)||!(alpha>.004f)||p.squaredDistanceTo(camera)>64*64)return;
        seen.add(new Seen(state,p,size,yaw,pitch,roll,alpha));
    }
    private record Seen(BlockState state,Vec3d p,double size,float yaw,float pitch,float roll,float alpha){}
    private final java.util.List<Seen> seen=new java.util.ArrayList<>();
    /** A chunk seen through, its block's model quad by quad with its alpha (the game's own drawing of a block as an entity has none). */
    private void seen(net.minecraft.client.render.VertexConsumer vc,Seen x){
        var model=mc.getBlockRenderManager().getModel(x.state);
        BlockPos at=BlockPos.ofFloored(x.p);
        int light=WorldRenderer.getLightmapCoordinates(mc.world,at.up());
        // as the game tints a block drawn as an entity (BlockRenderManager.renderBlockAsEntity): its colour with no world
        int tint=mc.getBlockColors().getColor(x.state,null,null,0);
        float tr=tint==-1?1:(tint>>16&255)/255f,tg=tint==-1?1:(tint>>8&255)/255f,tb=tint==-1?1:(tint&255)/255f;
        matrices.push();
        matrices.translate(x.p.x-camera.x,x.p.y-camera.y,x.p.z-camera.z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(x.yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(x.pitch));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(x.roll));
        matrices.scale((float)x.size,(float)x.size,(float)x.size);
        matrices.translate(-.5,-.5,-.5);
        var entry=matrices.peek();var pos=entry.getPositionMatrix();var nor=entry.getNormalMatrix();
        net.minecraft.util.math.Direction[] sides=net.minecraft.util.math.Direction.values();
        for(int i=0;i<=sides.length;i++){
            random.setSeed(42);
            for(var q:model.getQuads(x.state,i<sides.length?sides[i]:null,random)){
                float r=q.hasColor()?tr:1,g=q.hasColor()?tg:1,b=q.hasColor()?tb:1;
                int[] d=q.getVertexData();var n=q.getFace().getVector();
                for(int v=0;v<4;v++){
                    int o=v*8;
                    vc.vertex(pos,Float.intBitsToFloat(d[o]),Float.intBitsToFloat(d[o+1]),Float.intBitsToFloat(d[o+2]))
                        .color(r,g,b,x.alpha).texture(Float.intBitsToFloat(d[o+4]),Float.intBitsToFloat(d[o+5]))
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(nor,n.getX(),n.getY(),n.getZ()).next();
                }
            }
        }
        matrices.pop();
    }
    /** The block at {@code pos} drawn {@code lift} blocks higher, tilted {@code tilt} degrees about {@code axis} (horizontal). */
    public void lifted(BlockPos pos,BlockState state,double lift,float tilt,Vec3d axis){lifted(pos,state,lift,tilt,axis,false);}
    /**
     * (2.239.0) The same; with {@code own} in the colour the block has where it lies (King Crimson's H heaves some two
     * hundred blocks of floor at once: grass drawn as the game draws a block with no world, bluer than the grass about
     * it, was a green carpet).
     */
    public void lifted(BlockPos pos,BlockState state,double lift,float tilt,Vec3d axis,boolean own){
        if(state==null||!(lift>.02)||Vec3d.ofCenter(pos).squaredDistanceTo(camera)>64*64)return;
        matrices.push();
        matrices.translate(pos.getX()+.5-camera.x,pos.getY()+.5+lift-camera.y,pos.getZ()+.5-camera.z);
        if(tilt!=0)matrices.multiply(RotationAxis.of(new org.joml.Vector3f((float)axis.x,0,(float)axis.z).normalize()).rotationDegrees(tilt));
        matrices.translate(-.5,-.5,-.5);
        if(own)whole(state,pos);else draw(state,pos);
        matrices.pop();
    }
    /** A block's whole model, in its colour at {@code at}, lit as the world over that. */
    private void whole(BlockState state,BlockPos at){
        var model=mc.getBlockRenderManager().getModel(state);
        var vc=mc.getBufferBuilders().getEntityVertexConsumers().getBuffer(net.minecraft.client.render.RenderLayers.getEntityBlockLayer(state,false));
        int light=WorldRenderer.getLightmapCoordinates(mc.world,at.up());var entry=matrices.peek();
        var sides=net.minecraft.util.math.Direction.values();
        for(int i=0;i<=sides.length;i++){
            random.setSeed(42);
            for(var q:model.getQuads(state,i<sides.length?sides[i]:null,random)){
                float r=1,g=1,b=1;
                if(q.hasColor()){int c=mc.getBlockColors().getColor(state,mc.world,at,q.getColorIndex());if(c!=-1){r=(c>>16&255)/255f;g=(c>>8&255)/255f;b=(c&255)/255f;}}
                vc.quad(entry,q,r,g,b,light,OverlayTexture.DEFAULT_UV);
            }
        }
        drawn++;
    }
    /**
     * (2.125.0, X Chara's double's wall: "벽은 아래 있는 블록에 따라 바뀜") A pointed spike of the block {@code state}:
     * its foot at {@code foot}, {@code length} blocks along {@code axis} (unit), four-sided, {@code half} blocks from its
     * middle to a corner at its widest, a little up from its foot ({@code side}, unit and square to the axis, is the
     * way to one corner), then narrowing to its point. Its faces carry the block's top face (what the floor shows of
     * it), in its colour there (grass is green), lit as the world at {@code lit}.
     */
    public void spike(BlockState state,BlockPos lit,Vec3d foot,Vec3d axis,Vec3d side,double length,double half){
        if(state==null||!(length>.03)||!(half>.01)||foot.squaredDistanceTo(camera)>96*96)return;
        var model=mc.getBlockRenderManager().getModel(state);
        var quads=model.getQuads(state,net.minecraft.util.math.Direction.UP,net.minecraft.util.math.random.Random.create(42));
        var sprite=quads.isEmpty()?model.getParticleSprite():quads.get(0).getSprite();
        int tint=0xffffff;
        if(!quads.isEmpty()&&quads.get(0).hasColor()){int c=mc.getBlockColors().getColor(state,mc.world,lit,quads.get(0).getColorIndex());if(c!=-1)tint=c;}
        float r=(tint>>16&255)/255f,g=(tint>>8&255)/255f,b=(tint&255)/255f;
        int light=WorldRenderer.getLightmapCoordinates(mc.world,lit);
        var vc=mc.getBufferBuilders().getEntityVertexConsumers().getBuffer(net.minecraft.client.render.RenderLayer.getEntityCutoutNoCull(net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE));
        var entry=matrices.peek();
        Vec3d other=axis.crossProduct(side).normalize();
        // its rings: the foot (narrower), the shoulder (its widest), and the point
        double shoulder=length*SPIKE_SHOULDER;
        Vec3d[] low=new Vec3d[4],mid=new Vec3d[4];Vec3d tip=foot.add(axis.multiply(length));
        for(int i=0;i<4;i++){
            Vec3d out=(i%2==0?side:other).multiply(i<2?1:-1);
            low[i]=foot.add(out.multiply(half*.72));mid[i]=foot.add(axis.multiply(shoulder)).add(out.multiply(half));
        }
        for(int i=0;i<4;i++){
            int j=(i+1)%4;float u0=sprite.getFrameU(i*4),u1=sprite.getFrameU(i*4+4);
            float v0=sprite.getFrameV(16),v1=sprite.getFrameV(16-16*SPIKE_SHOULDER),v2=sprite.getFrameV(0);
            Vec3d centre=foot.add(axis.multiply(length*.4));
            face(vc,entry,low[i],low[j],mid[j],mid[i],u0,v0,u1,v0,u1,v1,u0,v1,r,g,b,light,centre);
            float um=(u0+u1)*.5f;
            face(vc,entry,mid[i],mid[j],tip,tip,u0,v1,u1,v1,um,v2,um,v2,r,g,b,light,centre);
        }
        drawn++;
    }
    /** How far up a spike its widest is (of its length). */
    public static final double SPIKE_SHOULDER=.22;
    private void face(net.minecraft.client.render.VertexConsumer vc,MatrixStack.Entry entry,Vec3d a,Vec3d b,Vec3d c,Vec3d d,float ua,float va,float ub,float vb,float uc,float vcc,float ud,float vd,float r,float g,float bl,int light,Vec3d centre){
        Vec3d n=b.subtract(a).crossProduct(c.subtract(a));
        if(n.lengthSquared()<1e-12)n=c.subtract(b).crossProduct(d.subtract(b));
        if(n.lengthSquared()<1e-12)return;n=n.normalize();
        // (outward: away from the spike's middle)
        if(n.dotProduct(a.add(c).multiply(.5).subtract(centre))<0)n=n.negate();
        Vec3d[] p={a,b,c,d};float[] u={ua,ub,uc,ud},v={va,vb,vcc,vd};
        for(int i=0;i<4;i++)vc.vertex(entry.getPositionMatrix(),(float)(p[i].x-camera.x),(float)(p[i].y-camera.y),(float)(p[i].z-camera.z)).color(r,g,bl,1f).texture(u[i],v[i])
            .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry.getNormalMatrix(),(float)n.x,(float)n.y,(float)n.z).next();
    }
    /**
     * (2.133.0, X Chara's delete slash's cube of ground) One face of the block {@code state}, the way {@code dir}, drawn as
     * the block whose least corner is at ({@code x}, {@code y}, {@code z}) would show it (the model's quads that face
     * that way: what the world draws of it there), in its colour at {@code tintAt} (grass is green), lit as the world at
     * {@code lit}.
     */
    public void face(BlockState state,BlockPos tintAt,BlockPos lit,net.minecraft.util.math.Direction dir,double x,double y,double z){
        if(state==null)return;
        var model=mc.getBlockRenderManager().getModel(state);
        random.setSeed(42);
        var quads=model.getQuads(state,dir,random);
        if(quads.isEmpty())return;
        var vc=mc.getBufferBuilders().getEntityVertexConsumers().getBuffer(net.minecraft.client.render.TexturedRenderLayers.getEntityCutout());
        int light=WorldRenderer.getLightmapCoordinates(mc.world,lit);
        matrices.push();
        matrices.translate(x-camera.x,y-camera.y,z-camera.z);
        var entry=matrices.peek();
        for(var q:quads){
            float r=1,g=1,b=1;
            if(q.hasColor()){int c=mc.getBlockColors().getColor(state,mc.world,tintAt,q.getColorIndex());if(c!=-1){r=(c>>16&255)/255f;g=(c>>8&255)/255f;b=(c&255)/255f;}}
            vc.quad(entry,q,r,g,b,light,OverlayTexture.DEFAULT_UV);
        }
        matrices.pop();
        drawn++;
    }
    /**
     * (2.171.1, Crazy Diamond's restoring light, user request: "원작은 복원할때 노란색 이펙트가 둘러지거든 바위에 노란색 이펙트
     * 둘러줘") A glowing rim round a chunk drawn with {@link #chunk} (the same place, size and turn): shells a little
     * bigger than it ({@link #RIM_SHELLS}), drawn after every solid in {@code rgb} with no light. The far side of each
     * (its faces looking away from the camera) is as solid as {@code alpha}, so it shows only round the chunk's edges (the
     * chunk, drawn with depth, hides the rest of it): an outline that hugs it from any side; the near side is as faint as
     * {@code tint} of that, the chunk glowing through it. Only a picture.
     */
    public void rim(Vec3d p,double size,float yaw,float pitch,float roll,int rgb,float alpha,float tint){rim(p,size,yaw,pitch,roll,rgb,alpha,tint,1);}
    /**
     * A rim whose shells stand out from the chunk {@code spread} times as far as they would (2.176.0: Crazy Diamond's
     * beatdown's big pieces of rock: their outline as thin as a small chip's, not a swollen glow).
     */
    public void rim(Vec3d p,double size,float yaw,float pitch,float roll,int rgb,float alpha,float tint,float spread){
        if(!(alpha>.004f)||!(size>.01)||p.squaredDistanceTo(camera)>64*64)return;
        rims.add(new Rim(p,size,yaw,pitch,roll,rgb,Math.min(1,alpha),Math.max(0,Math.min(1,tint)),Math.max(0,spread)));
    }
    private record Rim(Vec3d p,double size,float yaw,float pitch,float roll,int rgb,float alpha,float tint,float spread){}
    private final java.util.List<Rim> rims=new java.util.ArrayList<>();
    /** A rim's shells: how much bigger than its chunk each is, and how solid (of its alpha); the softer, wider one first. */
    public static final float[][] RIM_SHELLS={{1.55f,.32f},{1.22f,1f}};
    private static final float[][] CORNERS={{-.5f,-.5f},{.5f,-.5f},{.5f,.5f},{-.5f,.5f}};
    private void rims(net.minecraft.client.render.VertexConsumer vc){
        int[][] faces={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for(var r:rims){
            float red=(r.rgb>>16&255)/255f,green=(r.rgb>>8&255)/255f,blue=(r.rgb&255)/255f;
            for(float[] shell:RIM_SHELLS){
                matrices.push();
                matrices.translate(r.p.x-camera.x,r.p.y-camera.y,r.p.z-camera.z);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(r.yaw));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(r.pitch));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(r.roll));
                float k=(float)(r.size*(1+(shell[0]-1)*r.spread));
                matrices.scale(k,k,k);
                var entry=matrices.peek();var pos=entry.getPositionMatrix();var nor=entry.getNormalMatrix();
                for(int[] f:faces){
                    // where the face's middle is and the way it looks, as the camera has them (it sits at the origin there)
                    var mid=pos.transformPosition(new org.joml.Vector3f(f[0]*.5f,f[1]*.5f,f[2]*.5f));
                    var way=nor.transform(new org.joml.Vector3f(f[0],f[1],f[2]));
                    boolean far=way.dot(mid)>0;
                    float a=r.alpha*shell[1]*(far?1:r.tint);if(a<=.004f)continue;
                    // the face's corners, round the two axes across it
                    int i=f[0]!=0?0:f[1]!=0?1:2,u=(i+1)%3,v=(i+2)%3;
                    for(float[] q:CORNERS){
                        float[] c=new float[3];c[i]=f[i]*.5f;c[u]=q[0];c[v]=q[1];
                        vc.vertex(pos,c[0],c[1],c[2]).color(red,green,blue,a).texture(.5f,.5f).overlay(OverlayTexture.DEFAULT_UV)
                            .light(net.minecraft.client.render.LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(nor,f[0],f[1],f[2]).next();
                    }
                }
                matrices.pop();
            }
        }
    }
    private void draw(BlockState state,BlockPos at){
        var consumers=mc.getBufferBuilders().getEntityVertexConsumers();
        int light=WorldRenderer.getLightmapCoordinates(mc.world,at.up());
        mc.getBlockRenderManager().renderBlockAsEntity(state,matrices,consumers,light,OverlayTexture.DEFAULT_UV);
        drawn++;
    }
    /**
     * Draws them, solid as the world is (2.133.0): depth written and tested, back faces culled. The effects' passes drawn
     * before these (KagenoRenderer.effectPasses) leave the depth mask and culling off, and the layers here only turn off
     * what they do not want, so without this a solid's faces did not hide one another: the delete slash's cube of ground
     * showed its inside, its far walls drawn over its near ones. Left as the passes after these expect it.
     */
    void finish(){
        if(drawn<=0&&rims.isEmpty()&&seen.isEmpty())return;
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();com.mojang.blaze3d.systems.RenderSystem.depthMask(true);com.mojang.blaze3d.systems.RenderSystem.enableCull();
        var consumers=mc.getBufferBuilders().getEntityVertexConsumers();
        consumers.draw();
        // (2.171.1) the rims after every solid, so the solids' depth hides what of them lies behind
        if(!rims.isEmpty()){
            rims(consumers.getBuffer(net.minecraft.client.render.RenderLayer.getEntityTranslucentEmissive(dev.sangwoo.celestialfall.client.CutsceneFlash.WHITE)));
            consumers.draw();rims.clear();
        }
        // (2.183.0) the chunks seen through after every solid (they write no depth: drawn before a solid behind them, it
        // would cover them) and after the rims: a chunk seen through hides nothing of its own rim's far shells, which
        // showed through it whole, a wash of the light the size of the chunk (Crazy Diamond's H: one by a lifted one's
        // lens filled a third of their screen with yellow); drawn over them it dims them as much as it is solid
        if(!seen.isEmpty()){
            var vc=consumers.getBuffer(SeeThrough.BLOCKS);
            for(var x:seen)seen(vc,x);
            consumers.draw();drawn+=seen.size();seen.clear();
        }
        com.mojang.blaze3d.systems.RenderSystem.depthMask(false);com.mojang.blaze3d.systems.RenderSystem.disableCull();
    }
    /**
     * The see-through layer for blocks: the game's translucent entity shading over the block atlas, its back faces culled,
     * writing colour only (no depth), as Gold Experience's tree's (GoldTreeRenderer). A subclass only to reach the game's
     * layer parts.
     */
    private static final class SeeThrough extends net.minecraft.client.render.RenderLayer {
        private SeeThrough(){super("celestialfall_unused",net.minecraft.client.render.VertexFormats.POSITION,net.minecraft.client.render.VertexFormat.DrawMode.QUADS,0,false,false,()->{},()->{});}
        static final net.minecraft.client.render.RenderLayer BLOCKS=net.minecraft.client.render.RenderLayer.of("celestialfall_fx_solids_see_through",
            net.minecraft.client.render.VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,net.minecraft.client.render.VertexFormat.DrawMode.QUADS,256,true,true,
            MultiPhaseParameters.builder().program(ENTITY_TRANSLUCENT_CULL_PROGRAM)
                .texture(new Texture(net.minecraft.client.texture.SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE,false,false)).transparency(TRANSLUCENT_TRANSPARENCY)
                .lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).writeMaskState(COLOR_MASK).build(true));
    }
    /** How many rims are waiting to be drawn (for the checks). */
    public int rims(){return rims.size();}
    public int drawn(){return drawn;}
}
