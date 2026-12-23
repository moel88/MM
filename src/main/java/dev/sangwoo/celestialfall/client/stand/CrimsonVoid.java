package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.mixin.client.WorldRendererAccess;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * The time King Crimson erased, as its user sees it (2.236.0, the user's answer to what their own screen shows: "원작처럼
 * 우주": the ground and the sky break up and there is dark space full of stars, only the others plain to see). Y pressed, a
 * wave goes out from their feet over half a second, and each block it reaches goes as a whole, its edges lit crimson: one
 * near by is torn loose and tumbles off into the dark, shrinking ({@link Piece}: the block's own model), one farther off
 * shrinks where it is, the sky goes in square panes, and behind them all there is space (shaders/core/crimson_void: black,
 * a dust of small stars, a few crimson ones). A few squares of the ground stay round their feet, dark and violet, coming up
 * before them as they walk and going behind them, and a few under everyone else. Everyone in it is drawn over it in full
 * light, whatever wall stood between. As it is over the world comes back the same way, out from where they are.
 * <p>
 * Once the ground, the walls and the sky are drawn, and the water and the clouds over them, the frame is copied and drawn
 * back through the shader, which tells from its depth whose block each pixel is and leaves the farthest depth behind what
 * is gone; whoever is drawn after is drawn as ever. When each block goes ({@link #breaks}) and is back ({@link #lands}) is
 * reckoned the same here and there, so a piece leaves its place the moment its square does. A shader pack's frame (Iris:
 * the world is not drawn into the game's own framebuffer) has no depth to read: there the screen breaks into space in
 * panes, and the ground is left out of it once it has.
 */
public final class CrimsonVoid {
    /** When a block goes: how long the wave takes to have reached all of them, how far it has gone by a third of that, how uneven it is; how long a square takes to shrink (the shader's Breaks). */
    static final float WAVE=.5f,WIDE=13,UNEVEN=.13f,SHRINKS=.3f;
    /** When it is back (the shader's Lands). */
    static final float COMES=.3f,COMES_WIDE=12,COMES_UNEVEN=.1f,GROWS=.12f;
    /** Up to how far from where it began a block that goes is a piece of its own (the shader's Pieces). */
    static final float PIECES=10;
    /** How long a piece flies before it has shrunk to nothing, at the least and how much longer at the most; how long before it is back in its place it is seen coming. */
    static final float FLIES=.8f,FLIES_MORE=.6f,RETURNS=.34f;
    /** The squares that stay round their feet: whole up to so far, and gone over so much more (the shader's Near); those under others, past half their width. */
    static final float NEAR=3f,NEAR_FADE=1.6f,UNDER=1.05f;
    /** As many pieces as this at the most, the nearest. */
    private static final int MOST=900;
    /** How long until everyone in it stands in full light (seconds), and is in the world's light again. */
    private static final float LIT=.45f,UNLIT=.35f;
    private static ShaderProgram space,shard,warmed;
    private static SimpleFramebuffer scene;
    private static boolean failed,inner,plain;
    private static List<Piece> going=List.of(),coming=List.of();
    /** Whoever else stands in it this frame, about the camera: x, y, z, how far round them the squares stay. */
    private static final float[][] FOES=new float[8][4];private static int foes;
    private CrimsonVoid(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->{
            c.register(CelestialFall.id("crimson_void"),VertexFormats.POSITION_TEXTURE,p->space=p);
            c.register(CelestialFall.id("crimson_shard"),VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,p->shard=p);
        });
        WorldRenderEvents.BEFORE_ENTITIES.register(CrimsonVoid::render);
    }

    // ───────────────────────────── when, the shader's own reckoning ─────────────────────────────

    /** A block's own chance (0 to 1), the shader's hash of its place. */
    static float hash(int x,int y,int z){
        int h=x*374761393+y*668265263+z*1274126177;
        h=(h^h>>>13)*1274126177;h^=h>>>16;
        return (h&65535)/65535f;
    }
    /** How far a block whose middle is {@code mid} is from where the wave began, {@code from} (somebody's feet). */
    static double away(Vec3d mid,Vec3d from){double x=mid.x-from.x,y=(mid.y-from.y-.9)*.8,z=mid.z-from.z;return Math.sqrt(x*x+y*y+z*z);}
    /** When a block {@code far} off goes (seconds after the press), {@code h} its chance. */
    static float breaks(double far,float h){return (float)(WAVE*(1-Math.exp(-far/WIDE)))+UNEVEN*h;}
    /** When it is back (seconds after the world began to come back). */
    static float lands(double far,float h){return (float)(COMES*(1-Math.exp(-far/COMES_WIDE)))+COMES_UNEVEN*h;}
    private static float smooth(double v){v=v<0?0:v>1?1:v;return (float)(v*v*(3-2*v));}
    /** How much of a block is there for one standing by it (the shader's by). */
    static float by(double mx,double my,double mz,double fx,double fy,double fz,double reach,double wide){
        double up=Math.max(0,Math.max(fy-(my+.5)-.02,my-.5-fy-2.1))*1.4,x=mx-fx,z=mz-fz;
        return smooth((reach-Math.sqrt(x*x+up*up+z*z))/wide);
    }

    // ───────────────────────────── whether ─────────────────────────────

    /** The time erased as this client's screen has it now (null: it has not). */
    private static CrimsonClone.Erased shown(){
        var o=CrimsonClone.own();
        return o==null||o.back(0)>CrimsonClone.BACK?null:o;
    }
    /**
     * Whether this client's screen shows it now: what of the world is drawn after the ground is left out (its particles,
     * weather, border, the outline of the block looked at, the shadows on the ground, and the water and the clouds, which are
     * in the picture that breaks up: IsosangStageMixin and the rest).
     */
    public static boolean hidden(){return !inner&&shown()!=null;}
    /** Whether the blocks themselves are left out: under a shader pack, once the screen has broken into space. */
    public static boolean blocksHidden(){
        if(!plain||inner)return false;
        var o=shown();return o!=null&&o.age(MinecraftClient.getInstance().getTickDelta())>.85f&&o.back(0)<0;
    }
    /** Whether a chest, a sign or such at {@code pos} is gone from it now, with its block. */
    public static boolean gone(BlockPos pos){
        var o=shown();if(o==null)return false;
        if(plain)return true;
        float delta=MinecraftClient.getInstance().getTickDelta(),t=clock(o,delta);
        Vec3d mid=Vec3d.ofCenter(pos);float h=hash(pos.getX(),pos.getY(),pos.getZ());
        if(t<breaks(away(mid,o.from),h))return false;
        return !(o.back(delta)>=lands(away(mid,o.home==null?o.from:o.home),h));
    }
    /** The clock blocks go by: it stands still from when the world began to come back. */
    private static float clock(CrimsonClone.Erased o,float delta){float t=o.age(delta);return Float.isNaN(o.backAt)?t:Math.min(t,o.backAt);}
    /** The light {@code e} is drawn in now, {@code own} the world's where they are: full in space, which has no sun nor shade. */
    public static int light(Entity e,int own){
        var o=shown();if(o==null)return own;
        float delta=MinecraftClient.getInstance().getTickDelta(),back=o.back(delta);
        float k=back>=0?1-smooth(back/UNLIT):smooth(o.age(delta)/LIT);
        if(k<=0)return own;
        int block=own>>4&15,sky=own>>20&15;
        block=Math.round(block+(15-block)*k);sky=Math.round(sky+(15-sky)*k);
        return block<<4|sky<<20;
    }

    // ───────────────────────────── the blocks torn loose ─────────────────────────────

    /** Y was pressed here ({@code o}): the blocks round about it, to be torn loose as the wave reaches them. */
    static void began(MinecraftClient mc,CrimsonClone.Erased o){coming=List.of();going=failed?List.of():pieces(mc,o.from);}
    /** The world begins to come back: the blocks round about, to be back in their places as it reaches them. */
    static void comesBack(MinecraftClient mc,CrimsonClone.Erased o){coming=failed?List.of():pieces(mc,o.home);}

    /** A block of the world that flies off, or back: its model, and its own chances. */
    private static final class Piece {
        final Vec3d mid;final double far;final float h;final int light;
        /** Its corners about its middle and on its sheet (x, y, z, u, v, four to a face), each face's way out and colour (0 to 1). */
        final float[] at,face;final int faces;
        /** The way it goes (from where the wave began), what it turns round, and three chances more. */
        final float ox,oz;final Vector3f axis;final float a,b,c;
        Piece(Vec3d mid,double far,float h,int light,List<float[]> at,List<float[]> face,Vec3d from,BlockPos pos){
            this.mid=mid;this.far=far;this.h=h;this.light=light;faces=face.size();this.at=new float[faces*20];this.face=new float[faces*6];
            for(int i=0;i<faces;i++){System.arraycopy(at.get(i),0,this.at,i*20,20);System.arraycopy(face.get(i),0,this.face,i*6,6);}
            a=hash(pos.getX()+311,pos.getY()+97,pos.getZ());b=hash(pos.getX()+53,pos.getY(),pos.getZ()+701);c=hash(pos.getX(),pos.getY()+911,pos.getZ()+13);
            double x=mid.x-from.x,z=mid.z-from.z,d=Math.hypot(x,z),turn=(b-.5)*1.4;
            if(d<.4){double r=c*Math.PI*2;x=Math.cos(r);z=Math.sin(r);d=1;}
            x/=d;z/=d;ox=(float)(x*Math.cos(turn)-z*Math.sin(turn));oz=(float)(x*Math.sin(turn)+z*Math.cos(turn));
            axis=new Vector3f(oz+(a-.5f),(b-.5f)*1.2f,-ox+(c-.5f)).normalize();
        }
    }
    private static List<Piece> pieces(MinecraftClient mc,Vec3d from){
        var world=mc.world;var out=new ArrayList<Piece>();
        int r=(int)Math.ceil(PIECES),up=(int)Math.ceil(PIECES/.8);BlockPos at=BlockPos.ofFloored(from);var pos=new BlockPos.Mutable();
        var found=new ArrayList<Object[]>();
        for(int y=-up;y<=up;y++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            pos.set(at.getX()+x,at.getY()+y,at.getZ()+z);
            var state=world.getBlockState(pos);
            boolean water=state.getFluidState().isOf(Fluids.WATER)||state.getFluidState().isOf(Fluids.FLOWING_WATER);
            if(state.isAir()||state.getRenderType()!=BlockRenderType.MODEL&&!water)continue;
            double far=away(Vec3d.ofCenter(pos),from);
            if(far>=PIECES||!open(world,pos,water))continue;
            found.add(new Object[]{pos.toImmutable(),state,far});
        }
        found.sort(Comparator.comparingDouble(f->(double)f[2]));
        var random=Random.create();
        for(var f:found.size()>MOST?found.subList(0,MOST):found){
            var p=piece(mc,world,(BlockPos)f[0],(BlockState)f[1],(double)f[2],from,random);if(p!=null)out.add(p);
        }
        return out;
    }
    /** Whether any side of the block at {@code pos} is open to the air (water: its top). */
    private static boolean open(ClientWorld world,BlockPos pos,boolean water){
        var n=new BlockPos.Mutable();
        if(water)return world.getBlockState(n.set(pos,Direction.UP)).isAir();
        for(var d:Direction.values()){n.set(pos,d);if(!world.getBlockState(n).isOpaqueFullCube(world,n))return true;}
        return false;
    }
    private static Piece piece(MinecraftClient mc,ClientWorld world,BlockPos pos,BlockState state,double far,Vec3d from,Random random){
        var at=new ArrayList<float[]>();var face=new ArrayList<float[]>();Vec3d off=state.getModelOffset(world,pos);
        if(state.getRenderType()==BlockRenderType.MODEL){
            var model=mc.getBlockRenderManager().getModel(state);long seed=state.getRenderingSeed(pos);
            for(int i=0;i<7;i++){
                random.setSeed(seed);
                for(BakedQuad q:model.getQuads(state,i<6?Direction.values()[i]:null,random)){
                    int[] v=q.getVertexData();int step=v.length/4;float[] p=new float[20];
                    for(int k=0;k<4;k++){
                        p[k*5]=Float.intBitsToFloat(v[k*step])-.5f+(float)off.x;p[k*5+1]=Float.intBitsToFloat(v[k*step+1])-.5f+(float)off.y;p[k*5+2]=Float.intBitsToFloat(v[k*step+2])-.5f+(float)off.z;
                        p[k*5+3]=Float.intBitsToFloat(v[k*step+4]);p[k*5+4]=Float.intBitsToFloat(v[k*step+5]);
                    }
                    int c=q.hasColor()?mc.getBlockColors().getColor(state,world,pos,q.getColorIndex()):-1;
                    at.add(p);face.add(side(q.getFace(),c,q.hasShade()));
                }
            }
        }
        if(at.isEmpty()&&!state.getFluidState().isEmpty()){
            // water: its own still picture on the sides of a cube of it
            Sprite s=mc.getBakedModelManager().getBlockModels().getModelParticleSprite(Blocks.WATER.getDefaultState());int c=BiomeColors.getWaterColor(world,pos);
            for(var d:Direction.values()){at.add(cube(d,s));face.add(side(d,c,true));}
        }
        if(at.isEmpty())return null;
        int light=0;var n=new BlockPos.Mutable();
        for(var d:Direction.values()){
            int l=WorldRenderer.getLightmapCoordinates(world,n.set(pos,d));
            light=Math.max(light>>4&15,l>>4&15)<<4|Math.max(light>>20&15,l>>20&15)<<20;
        }
        return new Piece(Vec3d.ofCenter(pos),far,hash(pos.getX(),pos.getY(),pos.getZ()),light,at,face,from,pos);
    }
    private static float[] side(Direction d,int c,boolean shaded){
        return new float[]{d.getOffsetX(),shaded?d.getOffsetY():2,d.getOffsetZ(),(c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f};
    }
    /** One side of a whole cube about its middle, with all of a sprite on it (its corners counterclockwise seen from outside). */
    private static float[] cube(Direction d,Sprite s){
        var out=new Vector3f(d.getOffsetX(),d.getOffsetY(),d.getOffsetZ());
        var up=d.getAxis()==Direction.Axis.Y?new Vector3f(0,0,1):new Vector3f(0,1,0);var right=new Vector3f(up).cross(out);
        float[] p=new float[20];int[][] corner={{-1,-1},{1,-1},{1,1},{-1,1}};
        for(int k=0;k<4;k++){
            int a=corner[k][0],b=corner[k][1];
            p[k*5]=(out.x+right.x*a+up.x*b)*.5f;p[k*5+1]=(out.y+right.y*a+up.y*b)*.5f;p[k*5+2]=(out.z+right.z*a+up.z*b)*.5f;
            p[k*5+3]=a<0?s.getMinU():s.getMaxU();p[k*5+4]=b<0?s.getMaxV():s.getMinV();
        }
        return p;
    }
    /** Draws the blocks flying off, and those coming back. */
    private static void fly(WorldRenderContext c,CrimsonClone.Erased o,float delta,Vec3d cam,Vec3d feet){
        float t=o.age(delta),back=o.back(delta),clock=clock(o,delta);
        boolean go=!going.isEmpty()&&t<WAVE+UNEVEN+FLIES+FLIES_MORE,come=!coming.isEmpty()&&back>=0;
        if(!go&&!come||shard==null)return;
        var mc=MinecraftClient.getInstance();
        BufferBuilder buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
        var turn=new Quaternionf();
        if(go)for(var p:going){
            // (one the wave had not reached as the world began to come back stays where it is)
            float when=breaks(p.far,p.h),a=t-when;if(a<0||when>clock)continue;
            float lasts=FLIES+FLIES_MORE*p.a;if(a>=lasts)continue;
            float size=(1-smooth((a-.1)/(lasts-.1)))*(1-.06f*smooth(a/.07))*(1-stays(p,cam,feet));if(size<.02f)continue;
            // torn loose: a jolt out and up, soon spent; then it drifts off and sinks into the dark
            float jolt=1-(float)Math.exp(-a*5);
            double x=p.ox*((.3+.9*p.b)*jolt+.5*a),y=(.25+1.1*p.c)*jolt-(.35+.9*p.a)*a*a,z=p.oz*((.3+.9*p.b)*jolt+.5*a);
            turn.rotationAxis((.7f+2.2f*p.c)*(1-(float)Math.exp(-a*2.2))+.5f*a,p.axis);
            put(buf,p,x,y,z,size,turn,1-smooth(a/.4),(float)Math.exp(-a*5.5),cam);
        }
        if(come)for(var p:coming){
            float to=lands(p.far,p.h),a=to-back;if(a<=0||a>RETURNS)continue;
            // (one that never went has no way back to come)
            double far=away(p.mid,o.from);if(breaks(far,p.h)>clock)continue;
            float k=a/RETURNS,size=(1-k*k)*(1-stays(p,cam,feet));if(size<.02f)continue;
            double far2=Math.pow(k,1.5);
            turn.rotationAxis((.8f+1.6f*p.c)*(float)far2,p.axis);
            put(buf,p,p.ox*(.5+1.3*p.b)*far2,(.5-1.6*p.a)*far2,p.oz*(.5+1.3*p.b)*far2,size,turn,smooth(1-k),smooth(1-k)*.9f,cam);
        }
        if(buf.isBatchEmpty()){buf.end().release();return;}
        var ms=RenderSystem.getModelViewStack();ms.push();ms.multiplyPositionMatrix(c.matrixStack().peek().getPositionMatrix());RenderSystem.applyModelViewMatrix();
        mc.gameRenderer.getLightmapTextureManager().enable();
        RenderSystem.setShader(()->shard);RenderSystem.setShaderTexture(0,SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.disableBlend();RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.disableCull();
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();mc.gameRenderer.getLightmapTextureManager().disable();
        ms.pop();RenderSystem.applyModelViewMatrix();
    }
    /** How much of a block's square stays where it is for whoever stands by it: so much less of it flies. */
    private static float stays(Piece p,Vec3d cam,Vec3d feet){
        double x=p.mid.x-cam.x,y=p.mid.y-cam.y,z=p.mid.z-cam.z;
        float k=by(x,y,z,feet.x-cam.x,feet.y-cam.y,feet.z-cam.z,NEAR+(p.h-.5)*1.5,NEAR_FADE);
        for(int i=0;i<foes;i++)k=Math.max(k,.96f*by(x,y,z,FOES[i][0],FOES[i][1],FOES[i][2],FOES[i][3]+(p.h-.5)*.8,.8));
        return k;
    }
    private static final Vector3f V=new Vector3f(),N=new Vector3f();
    private static void put(BufferBuilder buf,Piece p,double x,double y,double z,float size,Quaternionf turn,float own,float heat,Vec3d cam){
        float px=(float)(p.mid.x+x-cam.x),py=(float)(p.mid.y+y-cam.y),pz=(float)(p.mid.z+z-cam.z);
        for(int f=0;f<p.faces;f++){
            int g=f*6;float ny=p.face[g+1],shade=1;
            // (this side's own chance, in the bits of the light the game leaves empty: how the pixels along its edges burn, crimson_shard)
            int side=(int)(p.h*255)*7+f*77;
            // (as the game shades a block's sides, by the way each faces as it turns)
            if(ny<1.5f){turn.transform(N.set(p.face[g],ny,p.face[g+2]));shade=N.y>0?.62f+.12f*N.z*N.z+.38f*N.y:.62f+.12f*N.z*N.z+.12f*N.y;}
            float r=Math.min(1,p.face[g+3]*shade),gr=Math.min(1,p.face[g+4]*shade),b=Math.min(1,p.face[g+5]*shade);
            for(int k=0;k<4;k++){
                int i=f*20+k*5;turn.transform(V.set(p.at[i],p.at[i+1],p.at[i+2])).mul(size);
                buf.vertex(px+V.x,py+V.y,pz+V.z).color(r,gr,b,own).texture(p.at[i+3],p.at[i+4]).light(p.light|side&15|(side>>4&15)<<16).normal(heat,k==0||k==3?-1:1,k<2?-1:1).next();
            }
        }
    }

    // ───────────────────────────── the frame ─────────────────────────────

    private static void render(WorldRenderContext c){
        var mc=MinecraftClient.getInstance();if(space==null||mc.world==null||mc.player==null)return;
        if(warmed!=space){warmed=space;warm();}
        var o=shown();if(o==null){going=coming=List.of();return;}
        float delta=c.tickDelta();var cam=c.camera().getPos();var main=mc.getFramebuffer();
        plain=failed||GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)!=main.fbo;
        int w=main.textureWidth,h=main.textureHeight;if(w<=0||h<=0)return;
        Vec3d feet=mc.player.getLerpedPos(delta);
        try{
            others(mc,o,delta,cam);
            if(!plain){
                over(mc,c,o,delta,cam);
                scene=size(scene,w,h);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.fbo);GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,scene.fbo);
                GL30.glBlitFramebuffer(0,0,w,h,0,0,scene.textureWidth,scene.textureHeight,GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT,GL11.GL_NEAREST);
                main.beginWrite(true);
                RenderSystem.setShaderTexture(0,scene.getColorAttachment());RenderSystem.setShaderTexture(1,scene.getDepthAttachment());
            }
            uniforms(c,o,delta,cam,feet,w,h);quad(1);
            // (whoever is drawn from here on stands in space: no haze of the world's between)
            BackgroundRenderer.clearFog();
            if(!plain)fly(c,o,delta,cam,feet);
        }catch(Exception|LinkageError e){
            failed=true;inner=false;main.beginWrite(true);
            CelestialFall.LOGGER.error("The erased time breaks up no block from now on, after a graphics error",e);
        }
    }
    /** The water, and while the sky is still whole or coming back the clouds, drawn over the ground now (the game would after everyone): they break up with it. */
    private static void over(MinecraftClient mc,WorldRenderContext c,CrimsonClone.Erased o,float delta,Vec3d cam){
        if(MinecraftClient.isFabulousGraphicsOrBetter())return;
        inner=true;
        try{
            if(mc.options.getCloudRenderModeValue()!=CloudRenderMode.OFF&&(o.age(delta)<1.1f||o.back(delta)>=0)){
                RenderSystem.setShader(GameRenderer::getPositionTexColorNormalProgram);
                mc.worldRenderer.renderClouds(c.matrixStack(),c.projectionMatrix(),delta,cam.x,cam.y,cam.z);
            }
            ((WorldRendererAccess)mc.worldRenderer).botand$renderLayer(RenderLayer.getTranslucent(),c.matrixStack(),cam.x,cam.y,cam.z,c.projectionMatrix());
        }finally{inner=false;}
    }
    /** Whoever else stands in it, the clone first, then the nearest. */
    private static void others(MinecraftClient mc,CrimsonClone.Erased o,float delta,Vec3d cam){
        foes=0;
        if(!o.over())foe(o.clone(delta).subtract(cam),1.4f);
        var near=new ArrayList<LivingEntity>();
        for(var e:mc.world.getEntities())if(e instanceof LivingEntity l&&e!=mc.player&&l.isAlive()&&!e.isInvisible()&&!e.isSpectator()&&!(e instanceof ArmorStandEntity)&&e.getPos().squaredDistanceTo(cam)<48*48)near.add(l);
        near.sort(Comparator.comparingDouble(e->e.getPos().squaredDistanceTo(cam)));
        for(var e:near)if(foes<FOES.length)foe(e.getLerpedPos(delta).subtract(cam),Math.min(4,e.getWidth()*.5f+UNDER));
    }
    private static void foe(Vec3d at,float reach){var f=FOES[foes++];f[0]=(float)at.x;f[1]=(float)at.y;f[2]=(float)at.z;f[3]=reach;}

    private static void uniforms(WorldRenderContext c,CrimsonClone.Erased o,float delta,Vec3d cam,Vec3d feet,int w,int h){
        var inv=new Matrix4f(c.projectionMatrix()).mul(c.matrixStack().peek().getPositionMatrix()).invert();
        set("Inv",inv);
        var m=new Matrix4f[]{new Matrix4f().zero(),new Matrix4f().zero()};
        for(int i=0;i<foes;i++)m[i/4].setColumn(i%4,new org.joml.Vector4f(FOES[i][0],FOES[i][1],FOES[i][2],FOES[i][3]));
        set("Foes0",m[0]);set("Foes1",m[1]);
        set("ScreenSize",w,h);set("Pixel",2f/Math.max(.01f,c.projectionMatrix().m11()*Math.max(1,h)));
        int bx=MathHelper.floor(cam.x),by=MathHelper.floor(cam.y),bz=MathHelper.floor(cam.z);
        var u=space.getUniform("Block");if(u!=null)u.set(bx,by,bz);
        set("Eye",(float)(cam.x-bx),(float)(cam.y-by),(float)(cam.z-bz));
        vec("From",o.from.subtract(cam));vec("Home",(o.home==null?o.from:o.home).subtract(cam));vec("Feet",feet.subtract(cam));
        set("Near",NEAR,NEAR_FADE);set("When",clock(o,delta),o.back(delta),o.age(delta));
        set("Breaks",WAVE,WIDE,UNEVEN,SHRINKS);set("Lands",COMES,COMES_WIDE,COMES_UNEVEN,GROWS);
        set("Pieces",going.isEmpty()?0:PIECES);
        var p=space.getUniform("Plain");if(p!=null)p.set(plain?1:0);
    }
    /** One quad over the whole screen (or, {@code alpha} 0, over one pixel of it), which writes the depth as the shader has it. */
    private static void quad(float alpha){
        var window=MinecraftClient.getInstance().getWindow();
        float x1=alpha>0?1:-1+2f/Math.max(1,window.getFramebufferWidth()),y1=alpha>0?1:-1+2f/Math.max(1,window.getFramebufferHeight());
        RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_ALWAYS);RenderSystem.depthMask(alpha>0);RenderSystem.disableCull();RenderSystem.disableBlend();
        RenderSystem.setShader(()->space);RenderSystem.setShaderColor(1,1,1,1);
        var b=Tessellator.getInstance().getBuffer();b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_TEXTURE);
        b.vertex(-1,-1,0).texture(0,0).next();b.vertex(x1,-1,0).texture(1,0).next();b.vertex(x1,y1,0).texture(1,1).next();b.vertex(-1,y1,0).texture(0,1).next();
        BufferRenderer.drawWithGlobalProgram(b.end());
        RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.enableCull();
    }
    /** The program drawn once on the first frame of a world, on one pixel at the corner: the driver builds its code then, not as Y is pressed. */
    private static void warm(){
        var p=space.getUniform("Plain");if(p!=null)p.set(1);
        set("When",0,-1,0);
        // (nothing of the sky has gone yet: the pixel is left as it is)
        quad(0);
    }
    private static void vec(String name,Vec3d v){set(name,(float)v.x,(float)v.y,(float)v.z);}
    private static void set(String name,Matrix4f m){var u=space.getUniform(name);if(u!=null)u.set(m);}
    private static void set(String name,float... v){
        var u=space.getUniform(name);if(u==null)return;
        switch(v.length){case 1->u.set(v[0]);case 2->u.set(v[0],v[1]);case 3->u.set(v[0],v[1],v[2]);default->u.set(v[0],v[1],v[2],v[3]);}
    }
    private static SimpleFramebuffer size(SimpleFramebuffer fb,int w,int h){
        if(fb==null)return new SimpleFramebuffer(w,h,true,MinecraftClient.IS_SYSTEM_MAC);
        if(fb.textureWidth!=w||fb.textureHeight!=h)fb.resize(w,h,MinecraftClient.IS_SYSTEM_MAC);
        return fb;
    }
    public static void release(){
        if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(CrimsonVoid::release);return;}
        if(scene!=null)scene.delete();scene=null;failed=false;going=coming=List.of();
    }
    /** For the checks: how many blocks fly off and come back, whether it is drawn as under a shader pack, and whether it failed. */
    public static String describe(){return "pieces "+going.size()+"/"+coming.size()+(plain?" plain":"")+(failed?" failed":"");}
}
