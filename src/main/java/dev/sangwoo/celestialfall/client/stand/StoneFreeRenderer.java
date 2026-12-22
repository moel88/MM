package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.stand.StoneFree;
import dev.sangwoo.celestialfall.stand.StoneFreeEntity;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.core.object.Color;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws Stone Free's figure in its skin (2.230.0, {@link StoneSkin}). Its own look is sculpted out of blocks: its body
 * ({@link GoldExperienceMesh}, as the other stands' are) skinned with dual quaternions by the bones' places as GeckoLib
 * goes down its skeleton, the light on it painted. Its skin "픽셀" (2.189.0) is the cubes of the model the user made, as
 * GeckoLib draws a Bedrock model (the game's own entity light on each face, the texture's texels as they are, nothing of
 * ours added). What follows is of either: (2.190.0) A stand beside its user is the same model, drawn at the size, solidity and colour of its look (see-through while it fades in or out,
 * and for its afterimages), its whole body leaning about its hips as it follows them, its shadow as dark as it is solid;
 * once it is out and at rest that is its own size, fully solid, in its own colours. (2.197.0) Its stance and its idle are
 * the model's doing (StoneFreeModel turns the bones each frame); nothing of them is drawn here. (2.199.0) An afterimage of
 * its rush's flying arms is the same model with only its arms' cubes drawn, as added light lit by itself (the game's own
 * layer for glowing eyes: over the world's light a see-through arm reads as dark smoke), each arm as strong as its look
 * says. (2.200.0, its strong punch: "스톤프리가 팔 중간이 실로 변하고 늘려서 주먹이 적을 맞추는거야") Its right arm is turned
 * at its shoulder to point at the place its look says its fist is thrown to, its forearm (with its hand) is drawn that
 * much further down the arm, and the gap between the upper arm and the forearm is drawn as string. (2.201.0, user
 * request: "실을 한 줄로 만들어 그리고 실 퀄리티를 엄청 올리고 원작 스톤프리 실처럼 만들어") That string is one thread
 * ({@link StoneThreads}: wound on the arm's two ends, coming undone in a spiral, one line between), drawn once the body
 * is, in a layer and with a picture of its own (textures/entity/stone_free_thread.png: pale sky blue and white, its
 * twist drawn on it; smoothed as it is drawn, as a thread a pixel or two wide has to be). The bones are turned and moved
 * for the one body being drawn and put back as they were; the model's cubes and its texture are not changed. (2.230.0) Its
 * own look's arm, one skin over its elbow, comes in two there as its forearm leaves it (GoldExperienceMesh.part), the
 * ends closed with wound thread. (2.213.0,
 * its beatdown's rush from its own eyes: StoneFlurry) A fist shot out of the screen is the same model with only its
 * forearm's cubes drawn (the forearm, the hand and its fingers), solid, the whole body turned onto the fist's flight and
 * made smaller (its look's frame) before anything else.
 */
public final class StoneFreeRenderer extends GeoEntityRenderer<StoneFreeEntity> {
    /** Its size in either skin: a unit of the model a sixteenth of a block (the top of its head 31.25 units, 1.95 blocks; its skin "픽셀"'s, the user's file V8, 31.68). */
    public static final float SCALE=1.0f;
    static final float SHADOW=.45f;
    /** (2.190.0) The height it leans about as it follows its user (blocks above its feet at its size): its hips (the "body" bone, 12 units up in either skin). */
    static final float WAIST=12f/16f*SCALE;
    private final java.util.EnumMap<StoneSkin,StoneFreeModel> models=new java.util.EnumMap<>(StoneSkin.class);
    /** The model of the body being drawn (GeckoLib asks for it as it draws). */
    private StoneFreeModel current;
    /** Per skin sculpted out of blocks: its body, and each bone's place this frame (null until it is first drawn). */
    private final java.util.EnumMap<StoneSkin,Skinning> skinnings=new java.util.EnumMap<>(StoneSkin.class);
    private record Skinning(GoldExperienceMesh mesh,Matrix4f[] poses,Matrix3f[] normals,boolean[] seen){}
    /** (2.230.0) The world's up as the body being drawn has it (GoldExperienceMesh.up). */
    private final org.joml.Vector3f up=new org.joml.Vector3f(0,1,0);
    /** For the capture tools: how many bodies have been drawn in each skin (by its ordinal). */
    public static final long[] DRAWN=new long[StoneSkin.values().length];

    public StoneFreeRenderer(EntityRendererFactory.Context context){
        super(context,new StoneFreeModel(StoneSkin.ORIGINAL));
        models.put(StoneSkin.ORIGINAL,(StoneFreeModel)super.getGeoModel());
        for(var skin:StoneSkin.values())if(skin!=StoneSkin.ORIGINAL)models.put(skin,new StoneFreeModel(skin));
        current=models.get(StoneSkin.ORIGINAL);withScale(SCALE);shadowRadius=SHADOW;
    }
    public static void initialize(){EntityRendererRegistry.register(StoneFree.TYPE,StoneFreeRenderer::new);}
    @Override public GeoModel<StoneFreeEntity> getGeoModel(){return current!=null?current:super.getGeoModel();}
    /** The skin a body is drawn in: a stand's its user's (StonePuppet), the figure's its own. */
    static StoneSkin skin(StoneFreeEntity e){return StoneSkin.of(e.skin());}
    /** (2.199.0) The look of the body being drawn (null: the figure, or none is). */
    private dev.sangwoo.celestialfall.stand.StoneFreeLook drawing;
    /** (2.200.0) The matrix a body is handed to be drawn with: its place in the world, before it leans or is sized (what its look's fist's place is measured from). */
    private final org.joml.Matrix4f entry=new org.joml.Matrix4f();
    /** (2.200.0) How far down its right arm its forearm is drawn this body (blocks in the arm's own space; 0: where it is built). */
    private float pull;
    /** (2.230.0) A sculpted body's, kept until it is drawn (once every bone is placed): how far down its arm its forearm was placed, and how solid its forearm is drawn (GoldExperienceMesh.WHOLE: its arm whole). */
    private float left,fore;
    /** (2.230.0) How far its forearm is down its arm once the two are wholly parted (blocks): over the first of it the skin over its elbow lets go. */
    static final float PARTING=.1f;
    /** (2.201.0) The thread of the body being drawn: noted as its upper arm is placed (the arm's own space then, its axis, its colour and light), drawn once the body is. */
    private boolean threaded;
    private final org.joml.Matrix4f armPose=new org.joml.Matrix4f();
    private float axisX,axisY,axisZ,run,threadRed,threadGreen,threadBlue,threadAlpha;
    private int threadLight,threadOverlay;
    /** The least light of the blocks round it its thread is drawn by (of 15): a pale thread catches what light there is. */
    static final int THREAD_LIGHT=10;
    /** For the capture tools: where the knuckles of its right fist were last drawn through a strong punch (blocks from where its body was drawn, the world's axes), how far its forearm was run out (blocks), and how many pieces its thread was drawn in. */
    public static final float[] fistDrawn=new float[3];
    public static float pullDrawn;public static int piecesDrawn;public static long punchesDrawn;
    @Override public void render(StoneFreeEntity e,float yaw,float delta,MatrixStack matrices,VertexConsumerProvider buffers,int light){
        var skin=skin(e);current=models.get(skin);DRAWN[skin.ordinal()]++;GoldExperienceMesh.up(matrices,up);
        var look=e.look(delta);
        drawing=look;pull=0;threaded=false;
        if(look!=null)entry.set(matrices.peek().getPositionMatrix());
        if(look==null){shadowOpacity=1;super.render(e,yaw,delta,matrices,buffers,light);return;}
        shadowOpacity=look.alpha*look.shadow;
        matrices.push();
        // (2.213.0) one of the fists its beatdown's rush shoots from its own eyes: the whole body taken about its feet
        // (turned onto the fist's flight and made smaller: its normals by the inverse's transpose, of the determinant
        // MatrixStack.scale keeps), as Crazy Diamond's
        if(look.frame!=null){
            var top=matrices.peek();top.getPositionMatrix().mul(new org.joml.Matrix4f(look.frame));
            var n=new org.joml.Matrix3f(look.frame).invert().transpose();
            n.scale((float)Math.cbrt(Math.abs(look.frame.determinant())));top.getNormalMatrix().mul(n);
        }
        if(look.lean!=0||look.roll!=0){
            // forward is (-sin yaw, cos yaw): a turn about (up x forward) tips its head forward, one about forward tips it to its right
            double r=Math.toRadians(yaw);float fx=(float)-Math.sin(r),fz=(float)Math.cos(r);
            matrices.translate(0,WAIST*look.scale,0);
            matrices.multiply(new org.joml.Quaternionf().rotateAxis((float)Math.toRadians(look.lean),fz,0,-fx).rotateAxis((float)Math.toRadians(-look.roll),fx,0,fz));
            matrices.translate(0,-WAIST*look.scale,0);
        }
        matrices.scale(look.scale,look.scale,look.scale);
        super.render(e,yaw,delta,matrices,buffers,light);
        matrices.pop();
        if(threaded){thread(buffers,look);threaded=false;}
        drawing=null;
    }
    /** (2.199.0) Which arm this bone is of (0 left, 1 right; -1: none of either). */
    static int arm(software.bernie.geckolib.cache.object.GeoBone bone){
        for(var b=bone;b!=null;b=b.getParent()){
            if(b.getName().equals("left_arm"))return 0;
            if(b.getName().equals("right_arm"))return 1;
        }
        return -1;
    }
    /** (2.213.0) Which forearm this bone is of, its hand and fingers with it (0 left, 1 right; -1: none of either). */
    static int forearm(software.bernie.geckolib.cache.object.GeoBone bone){
        for(var b=bone;b!=null;b=b.getParent()){
            if(b.getName().equals("left_forearm"))return 0;
            if(b.getName().equals("right_forearm"))return 1;
        }
        return -1;
    }
    /**
     * (2.200.0) Its strong punch: its right arm turned at the shoulder to its fist's place, and its forearm drawn further
     * down it. Both bones are put back as they were once drawn (the model's bones are shared by every body it draws, and
     * the model poses them once a frame).
     */
    @Override public void renderRecursively(MatrixStack matrices,StoneFreeEntity e,software.bernie.geckolib.cache.object.GeoBone bone,RenderLayer layer,VertexConsumerProvider buffers,net.minecraft.client.render.VertexConsumer buffer,boolean isReRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        var look=drawing;
        if(look!=null&&!look.armsOnly&&(look.aim>0||look.reach>0)){
            String name=bone.getName();
            if(name.equals("right_arm")){
                float bx=bone.getRotX(),by=bone.getRotY(),bz=bone.getRotZ();
                aim(matrices,bone,look,bx,by,bz);
                super.renderRecursively(matrices,e,bone,layer,buffers,buffer,isReRender,delta,light,overlay,red,green,blue,alpha);
                bone.setRotX(bx);bone.setRotY(by);bone.setRotZ(bz);pull=0;
                return;
            }
            if(name.equals("right_forearm")&&pull>0){
                // in its aura's mask the forearm fades out as it leaves the arm: the aura stays round the body
                float keep=StandAuraLayer.masking?inAura(pull):1;
                if(current.skin.sculpted){left=pull;fore=keep;}
                else{if(keep<=.003f)return;alpha*=keep;}
                float by=bone.getPosY();
                bone.setPosY(by-pull*16);
                super.renderRecursively(matrices,e,bone,layer,buffers,buffer,isReRender,delta,light,overlay,red,green,blue,alpha);
                bone.setPosY(by);
                return;
            }
        }
        super.renderRecursively(matrices,e,bone,layer,buffers,buffer,isReRender,delta,light,overlay,red,green,blue,alpha);
    }
    /** The turn of a bone that GeckoLib makes of these angles (about z, then y, then x). */
    static org.joml.Quaternionf turn(float x,float y,float z){return new org.joml.Quaternionf().rotateZ(z).rotateY(y).rotateX(x);}
    /** The angles (x, y, z) GeckoLib makes turn {@code q} of. */
    static float[] angles(org.joml.Quaternionf q){
        var m=new org.joml.Matrix3f().set(q);
        // row 2 of the turn about z, then y, then x: (-sin y, cos y sin x, cos y cos x); its first column: (cos z cos y, sin z cos y, -sin y)
        float sy=-m.m02;sy=sy<-1?-1:sy>1?1:sy;
        return new float[]{(float)Math.atan2(m.m12,m.m22),(float)Math.asin(sy),(float)Math.atan2(m.m01,m.m00)};
    }
    /**
     * The angles (about x and y, none about z) that point a bone's hanging arm (down its own y) along ({@code dx}, {@code
     * dy}, {@code dz}) in the space the bone is turned in.
     */
    static float[] towards(float dx,float dy,float dz){
        float far=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(far<1e-5f)return new float[]{0,0};
        float c=-dy/far;c=c<-1?-1:c>1?1:c;
        return new float[]{(float)Math.acos(c),(float)Math.atan2(-dx,-dz)};
    }
    /** How far down the arm its forearm is drawn so that its knuckles come {@code reach} of the way to a place {@code far} blocks from its shoulder, the arm {@code size} big ({@code knuckles}: from the shoulder to them at size 1). */
    static float pull(float far,float reach,float size,float knuckles){
        if(size<=0)return 0;
        return reach*Math.max(0,far-size*knuckles)/size;
    }
    private void aim(MatrixStack matrices,software.bernie.geckolib.cache.object.GeoBone bone,dev.sangwoo.celestialfall.stand.StoneFreeLook look,float bx,float by,float bz){
        // its fist's place, in the space its arm is turned in (its chest's)
        var inv=new org.joml.Matrix4f(matrices.peek().getPositionMatrix()).invert().mul(entry);
        var to=inv.transformPosition(new org.joml.Vector3f(look.toX,look.toY,look.toZ));
        float dx=to.x-(bone.getPivotX()-bone.getPosX())/16f,dy=to.y-(bone.getPivotY()+bone.getPosY())/16f,dz=to.z-(bone.getPivotZ()+bone.getPosZ())/16f;
        float far=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(far<1e-4f)return;
        float[] at=towards(dx,dy,dz);
        float k=look.aim<0?0:look.aim>1?1:look.aim;
        float[] a=angles(turn(bx,by,bz).slerp(turn(at[0],at[1],0),k));
        bone.setRotX(a[0]);bone.setRotY(a[1]);bone.setRotZ(a[2]);
        pull=pull(far,look.reach,bone.getScaleY(),StoneThreads.knuckles());
    }
    /** (2.200.0) Its right arm run out, its upper arm just placed: where its knuckles are (for the capture tools), and (2.201.0) what its thread is drawn by once its body is. */
    private void note(MatrixStack matrices,software.bernie.geckolib.cache.object.GeoBone bone,int light,int overlay,float red,float green,float blue,float alpha){
        axisX=bone.getPivotX()/16f;axisY=bone.getPivotY()/16f;axisZ=bone.getPivotZ()/16f;run=pull;
        armPose.set(matrices.peek().getPositionMatrix());
        var fist=new org.joml.Matrix4f(entry).invert().mul(armPose).transformPosition(new org.joml.Vector3f(axisX,axisY-StoneThreads.knuckles()-pull,axisZ));
        // (the capture tools' counts are of the body's own drawing, not of the aura's mask of it)
        if(!StandAuraLayer.masking){fistDrawn[0]=fist.x;fistDrawn[1]=fist.y;fistDrawn[2]=fist.z;pullDrawn=pull;punchesDrawn++;piecesDrawn=0;}
        threadRed=red;threadGreen=green;threadBlue=blue;threadAlpha=alpha;threadLight=light;threadOverlay=overlay;
        threaded=alpha>.003f;
    }
    /** (2.201.0) The thread its right arm's middle has run out as: from where the upper arm ends to where the forearm now begins. */
    private void thread(VertexConsumerProvider buffers,dev.sangwoo.celestialfall.stand.StoneFreeLook look){
        var arm=StoneThreads.arm(current.skin);
        float top=axisY-arm.upperEnd(),length=run-(arm.upperEnd()-arm.forearmTop());
        if(length<=0)return;
        // the way down in the world, across the arm: a loose thread sags that way
        var down=new org.joml.Matrix4f(armPose).invert().mul(entry).transformDirection(new org.joml.Vector3f(0,-1,0));
        if(down.lengthSquared()>1e-8f)down.normalize();
        // lit from above along all its length (its roundness is drawn on its picture): the world's up, as seen
        var up=entry.transformDirection(new org.joml.Vector3f(0,1,0));
        if(up.lengthSquared()>1e-8f)up.normalize();else up.set(0,1,0);
        // how wide a pixel is a block from the eye: it is never drawn narrower than it can be seen
        float m11=com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11();
        float screen=net.minecraft.client.MinecraftClient.getInstance().getWindow().getFramebufferHeight();
        float pixel=m11>.05f&&m11<60&&screen>0?2/(m11*screen):0;
        int light=net.minecraft.client.render.LightmapTextureManager.pack(Math.max(THREAD_LIGHT,net.minecraft.client.render.LightmapTextureManager.getBlockLightCoordinates(threadLight)),net.minecraft.client.render.LightmapTextureManager.getSkyLightCoordinates(threadLight));
        var buffer=buffers.getBuffer(ThreadLayer.LAYER);
        float r=threadRed,g=threadGreen,b=threadBlue,a=threadAlpha;int overlay=threadOverlay;
        int pieces=StoneThreads.lay(arm,armPose,axisX,top,axisZ,length,look.slack,look.spin,look.quiver,look.ripple,down.x,down.z,pixel,screen,(c,u0,u1,v0,v1,a0,a1)->{
            // (the picture's first row is its lit side: the corners at each end run from that side to the other)
            buffer.vertex(c[0],c[1],c[2],r,g,b,a*a0,u0,v0,overlay,light,up.x,up.y,up.z);
            buffer.vertex(c[3],c[4],c[5],r,g,b,a*a0,u0,v1,overlay,light,up.x,up.y,up.z);
            buffer.vertex(c[6],c[7],c[8],r,g,b,a*a1,u1,v1,overlay,light,up.x,up.y,up.z);
            buffer.vertex(c[9],c[10],c[11],r,g,b,a*a1,u1,v0,overlay,light,up.x,up.y,up.z);
        });
        if(!StandAuraLayer.masking)piecesDrawn=pieces;
    }
    /** (2.202.0) The thread's layer, for the thread on its user's own body (StoneBodyFeature). */
    static RenderLayer threadLayer(){return ThreadLayer.LAYER;}
    /** (2.201.0) The thread's own layer: see-through at its soft edges, seen from both its sides, its picture smoothed as it is drawn (it is a pixel or two wide). */
    private static final class ThreadLayer extends RenderLayer {
        private ThreadLayer(){super("celestialfall_unused",net.minecraft.client.render.VertexFormats.POSITION,net.minecraft.client.render.VertexFormat.DrawMode.QUADS,0,false,false,()->{},()->{});}
        static final Identifier PICTURE=new Identifier("celestialfall","textures/entity/stone_free_thread.png");
        static final RenderLayer LAYER=RenderLayer.of("celestialfall_stone_free_thread",
            net.minecraft.client.render.VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,net.minecraft.client.render.VertexFormat.DrawMode.QUADS,256,true,true,
            MultiPhaseParameters.builder().program(ENTITY_TRANSLUCENT_PROGRAM).texture(new Texture(PICTURE,true,false)).transparency(TRANSLUCENT_TRANSPARENCY)
                .cull(DISABLE_CULLING).lightmap(ENABLE_LIGHTMAP).overlay(ENABLE_OVERLAY_COLOR).build(true));
    }
    /**
     * (2.199.0) A body drawn as its arms alone: no cube of any other bone, each arm's as strong as it shows. (2.230.0)
     * Where GeckoLib would draw the cubes of a sculpted body's bone (it has none), the matrix that takes its rest pose to
     * the screen for that bone is kept.
     */
    @Override public void renderCubesOfBone(MatrixStack matrices,software.bernie.geckolib.cache.object.GeoBone bone,net.minecraft.client.render.VertexConsumer buffer,int light,int overlay,float red,float green,float blue,float alpha){
        var look=drawing;
        if(current.skin.sculpted){
            var k=skinning(current.skin);int i=k.mesh.bone(bone.getName());
            if(i>=0){k.poses[i].set(matrices.peek().getPositionMatrix());k.normals[i].set(matrices.peek().getNormalMatrix());k.seen[i]=true;}
            if(look!=null&&!look.armsOnly&&!look.armless&&pull>0&&bone.getName().equals("right_arm"))
                note(matrices,bone,light,overlay,red,green,blue,alpha*(StandAuraLayer.masking?inAura(pull):1));
            return;
        }
        // (2.218.0) its body without its arms (its beatdown's rush draws them after it, a blur)
        if(look!=null&&look.armless&&!look.armsOnly&&arm(bone)>=0)return;
        if(look!=null&&look.armsOnly){
            int arm=look.forearms?forearm(bone):arm(bone);if(arm<0)return;
            float show=arm==0?look.showL:look.showR;if(show<=.003f)return;
            red*=show;green*=show;blue*=show;
        }
        super.renderCubesOfBone(matrices,bone,buffer,light,overlay,red,green,blue,alpha);
        // (2.200.0) its strong punch: the string between its upper arm and its forearm ((2.201.0) noted here, drawn once the body is)
        if(look!=null&&!look.armsOnly&&pull>0&&bone.getName().equals("right_arm"))
            note(matrices,bone,light,overlay,red,green,blue,alpha*(StandAuraLayer.masking?inAura(pull):1));
    }
    /**
     * (2.230.0) A sculpted body: goes down its skeleton (placing every bone), then draws it skinned by those places: only its
     * arms for an afterimage of them, or its forearms alone, each closed at its elbow; its body without its arms; or the
     * whole of it, its right arm in two where its forearm has left it.
     */
    @Override public void actuallyRender(MatrixStack matrices,StoneFreeEntity e,BakedGeoModel model,RenderLayer layer,VertexConsumerProvider buffers,net.minecraft.client.render.VertexConsumer buffer,boolean reRender,float delta,int light,int overlay,float red,float green,float blue,float alpha){
        if(!current.skin.sculpted){super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);return;}
        var k=skinning(current.skin);var m=k.mesh;java.util.Arrays.fill(k.seen,false);left=0;fore=GoldExperienceMesh.WHOLE;
        super.actuallyRender(matrices,e,model,layer,buffers,buffer,reRender,delta,light,overlay,red,green,blue,alpha);
        var look=drawing;boolean armsOnly=look!=null&&look.armsOnly,lone=armsOnly&&look.forearms;
        m.part(GoldExperienceMesh.LEFT_ARM,lone?1:0);m.part(GoldExperienceMesh.RIGHT_ARM,lone?1:StoneThreads.smooth(left/PARTING));
        m.skin(k.poses,k.normals,k.seen,armsOnly,up);
        if(armsOnly&&look.solid)m.draw(buffer,light,overlay,red,green,blue,alpha,true,lone,look.showL,look.showR,null);
        else if(armsOnly)m.drawAdded(buffer,light,overlay,red,green,blue,true,lone,look.showL,look.showR);
        else m.draw(buffer,light,overlay,red,green,blue,alpha,false,false,look!=null&&look.armless,fore,1,1,null);
    }
    private Skinning skinning(StoneSkin skin){
        var k=skinnings.get(skin);if(k!=null)return k;
        var mesh=GoldExperienceMesh.get(skin);int n=mesh.bones.length;
        var poses=new Matrix4f[n];var normals=new Matrix3f[n];
        for(int i=0;i<n;i++){poses[i]=new Matrix4f();normals[i]=new Matrix3f();}
        k=new Skinning(mesh,poses,normals,new boolean[n]);skinnings.put(skin,k);return k;
    }
    /**
     * (2.200.0) How much of its run-out forearm and its string its aura still wraps, the forearm {@code pull} blocks down
     * the arm: all of it in the arm, none from AURA_LEAVES on (the aura wraps the body; the arm on its string reaches
     * far out of the box the aura is laid in, StandAuraLayer, and is drawn plain, in the arm's own colours).
     */
    static float inAura(float pull){float u=pull/AURA_LEAVES;u=u<0?0:u>1?1:u;return 1-u*u*(3-2*u);}
    /** Blocks its forearm runs down its arm before its aura has let go of it. */
    static final float AURA_LEAVES=.5f;
    /** (2.190.0) A stand fading in or out, or an afterimage coming out or going back, is drawn see-through; otherwise as the figure is. */
    @Override public RenderLayer getRenderType(StoneFreeEntity e,Identifier texture,VertexConsumerProvider buffers,float delta){
        var look=e.look(delta);
        // (2.199.0) its rush's flying arms: added light, lit by themselves ((2.213.0) not those its rush from its own eyes
        // shoots: solid, as the rest of it is)
        if(look!=null&&look.armsOnly&&!look.solid)return RenderLayer.getEyes(texture);
        // (2.222.0) its basic attack's afterimages ((2.223.0) and those as it comes out or goes back): see-through as the
        // others, but leaving no depth on the screen (the aura's masks are drawn against it: one that did cut its shape
        // out of the aura of whoever stood behind it, and the aura's white heart filled the hole). (2.223.0) In the layer
        // every stand's afterimages are drawn in (StandAfterimage). (2.230.0) A body sculpted out of blocks: only the
        // outsides of its faces.
        boolean sculpted=current.skin.sculpted;
        if(look!=null&&look.afterimage)return StandAfterimage.of(texture,sculpted);
        if(look!=null&&look.alpha<.999f)return sculpted?RenderLayer.getEntityTranslucentCull(texture):RenderLayer.getEntityTranslucent(texture);
        return sculpted?RenderLayer.getEntityCutout(texture):super.getRenderType(e,texture,buffers,delta);
    }
    @Override public Color getRenderColor(StoneFreeEntity e,float delta,int light){
        var look=e.look(delta);
        if(look==null)return super.getRenderColor(e,delta,light);
        // (2.199.0) added light is as strong as its colour: its strength is in the colour, not in how solid it is
        if(look.armsOnly&&!look.solid)return Color.ofRGBA(look.red*look.alpha,look.green*look.alpha,look.blue*look.alpha,1f);
        return Color.ofRGBA(look.red,look.green,look.blue,look.alpha);
    }
}
