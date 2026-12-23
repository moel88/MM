package dev.sangwoo.celestialfall.client.stand;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.mixin.client.WorldRendererAccess;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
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
import net.minecraft.util.Identifier;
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
 * 우주"; 2.237.0, user request: "우주로 변할때 더 멋있게 변하게 바꿔줘", "그냥 우주만 있으니까 슴슴하네"). It goes by the sound they hear with
 * it, which is the user's own clip's (tools/stand/cut_crimson_sounds.py; {@link #SNAP}, {@link #DROP}, {@link #WHOLE}):
 * <ul>
 * <li>to its snap, half a second: the blocks round them are torn loose one after another, faster and faster, and hang
 * there trembling ({@link Piece}: the block's own model); the colours run out of the world; and what is farther off, the
 * sky with it, cracks into square panes, light leaking through;
 * <li>with the snap all of it bursts: the panes ({@link Pane}), each with its piece of the picture that was there, fly
 * apart and away, the blocks are flung out, and behind it is space (shaders/core/crimson_void: torn clouds of magenta
 * light, crowds of stars running together ahead, tools/stand/make_crimson_space.py), a ring of lit squares running out over
 * where the ground was. A few blocks and panes stay hanging in it, and far off lights go by with beads of crimson behind
 * them, as the shots do in the clip ({@link #streams});
 * <li>with its second blow the clouds surge, and a second ring runs out;
 * <li>as it is over it all comes back the same way, whole as the blow of that sound falls.
 * </ul>
 * A few squares of the ground stay round their feet, dark glass with the clouds in it, coming up before them as they walk
 * and going behind them, and a few under everyone else. Everyone in it is drawn over it in full light, whatever wall stood
 * between.
 * <p>
 * Once the ground, the walls and the sky are drawn, and the water and the clouds over them, the frame is copied and drawn
 * back through the shader, which tells from its depth whose block each pixel is and leaves the farthest depth behind what
 * is gone; whoever is drawn after is drawn as ever. When each block goes ({@link #breaks}) and is back ({@link #lands}), and
 * where the panes are ({@link #panes}), is reckoned the same here and there, so a piece leaves its place the moment its
 * square does. A shader pack's frame (Iris: the world is not drawn into the game's own framebuffer) has no depth to read:
 * there the screen breaks into space in panes that go square by square, and the ground is left out of it once it has.
 */
public final class CrimsonVoid {
    /**
     * (2.237.0) The beats of the sound (seconds after the press; what the tool that cuts it prints): its snap, when all that
     * is far off bursts; its second blow, when the space surges; and, after the world began to come back, the blow of the
     * sound of that, when all of it is whole.
     */
    static final float SNAP=.535f,DROP=1.765f,WHOLE=.42f;
    /** When a block near by goes: how long until all of them have, how far off those are, how it gathers speed (the shader's Breaks), how uneven it is. All of them before the snap. */
    static final float TEARS=.47f,REACH=10,RUSHES=.625f,UNEVEN=.06f;
    /** When it is back (the shader's Lands). */
    static final float COMES=.24f,COMES_WIDE=8,COMES_UNEVEN=.08f,GROWS=.1f;
    /** Up to how far from where it began a block that goes is a piece of its own (the shader's Pieces). */
    static final float PIECES=10;
    /** How long before it is back in its place a piece is seen coming; how many of a hundred that are torn loose hang there until then. */
    static final float RETURNS=.34f,HANGS=.11f;
    /** The panes: how many squares to a side of the cube they break along, how many of a hundred stay whole (the others go in four: the shader's SIDE, WHOLE), how far off they are as they break, how many of a hundred stay hanging. */
    static final int SIDE=8;static final float UNSPLIT=.36f,OFF=12,STAYS=.15f;
    /** The squares that stay round their feet: whole up to so far, and gone over so much more (the shader's Near); those under others, past half their width. */
    static final float NEAR=3f,NEAR_FADE=1.6f,UNDER=1.05f;
    /** As many pieces as this at the most, the nearest. */
    private static final int MOST=900;
    /** How long until everyone in it stands in full light (seconds), and is in the world's light again. */
    private static final float LIT=.45f,UNLIT=.35f;
    static final Identifier SKY=new Identifier("celestialfall","textures/effect/crimson_space.png");
    private static ShaderProgram space,shard,glass,warmed;
    private static SimpleFramebuffer scene;
    private static boolean failed,inner,plain;
    private static List<Piece> going=List.of(),coming=List.of();
    /** The picture the panes carry off, as it was at the burst; from about the camera that saw it to where on it a thing is; where that camera was, and which way it looked (null: not taken). */
    private static SimpleFramebuffer shot;private static final Matrix4f SEEN=new Matrix4f();private static Vec3d shotFrom;private static final Vector3f SHOT_LOOK=new Vector3f();
    /** Whoever else stands in it this frame, about the camera: x, y, z, how far round them the squares stay. */
    private static final float[][] FOES=new float[8][4];private static int foes;
    private CrimsonVoid(){}

    public static void initialize(){
        CoreShaderRegistrationCallback.EVENT.register(c->{
            c.register(CelestialFall.id("crimson_void"),VertexFormats.POSITION_TEXTURE,p->space=p);
            c.register(CelestialFall.id("crimson_shard"),VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,p->shard=p);
            c.register(CelestialFall.id("crimson_pane"),VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL,p->glass=p);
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
    /** When a block {@code far} off goes (seconds after the press), {@code h} its chance: those farther off than PIECES go in the panes, at the snap. */
    static float breaks(double far,float h){return (float)(TEARS*Math.pow(Math.min(far/REACH,1),RUSHES))+UNEVEN*h;}
    /** When it is back (seconds after the world began to come back). */
    static float lands(double far,float h){return (float)(COMES*(1-Math.exp(-far/COMES_WIDE)))+COMES_UNEVEN*h;}
    /** When a pane is back in its place, {@code h} its chance (the shader's landsPane). */
    static float landsPane(float h){return WHOLE-.02f-.15f*h;}
    static float smooth(double v){v=v<0?0:v>1?1:v;return (float)(v*v*(3-2*v));}
    private static float exp(double v){return (float)Math.exp(v);}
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
     * in the picture that breaks up: IsosangStageMixin and the rest). (2.237.0: until all of it is whole again.)
     */
    public static boolean hidden(){return !inner&&away(shown());}
    private static boolean away(CrimsonClone.Erased o){return o!=null&&o.back(0)<WHOLE+.04f;}
    /** Whether the blocks themselves are left out: under a shader pack, once the screen has broken into space. */
    public static boolean blocksHidden(){
        if(!plain||inner)return false;
        var o=shown();return o!=null&&o.age(MinecraftClient.getInstance().getTickDelta())>SNAP+.4f&&o.back(0)<0;
    }
    /** Whether a chest, a sign or such at {@code pos} is gone from it now, with its block. */
    public static boolean gone(BlockPos pos){
        var o=shown();if(o==null)return false;
        if(plain)return true;
        float delta=MinecraftClient.getInstance().getTickDelta(),t=clock(o,delta);
        Vec3d mid=Vec3d.ofCenter(pos);float h=hash(pos.getX(),pos.getY(),pos.getZ());
        double far=away(mid,o.from),to=away(mid,o.home==null?o.from:o.home);
        if(t<=(far<PIECES?breaks(far,h):SNAP))return false;
        return !(o.back(delta)>=(to<PIECES?lands(to,h):landsPane(h)));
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
    static void began(MinecraftClient mc,CrimsonClone.Erased o){coming=List.of();going=failed?List.of():pieces(mc,o.from);shotFrom=null;}
    /** The world begins to come back: the blocks round about, to be back in their places as it reaches them (but for those that hung there: they come back themselves). */
    static void comesBack(MinecraftClient mc,CrimsonClone.Erased o){
        if(failed){coming=List.of();return;}
        var hung=new HashSet<Vec3d>();if(clock(o,0)>=SNAP)for(var p:going)if(p.hangs())hung.add(p.mid);
        coming=pieces(mc,o.home);coming.removeIf(p->hung.contains(p.mid));
    }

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
        boolean hangs(){return a<HANGS;}
    }
    /**
     * (2.237.0) Where a block torn loose is {@code t} seconds after the press, {@code when} it goes: x, y, z from its place,
     * how big it is, how far it has turned (radians), into {@code out}. Lifted off, it hangs there trembling harder and
     * harder, and is drawn in a little just before the snap; with it, flung out and gone small, or ({@code hangs}) to a place
     * where it stays, turning. {@code ox}, {@code oz}: the way out; {@code h}, {@code b}, {@code c}: its chances.
     */
    static void torn(boolean hangs,float when,float h,float b,float c,float ox,float oz,float t,float[] out){
        float s=Math.max(0,t-when),since=Math.max(0,t-SNAP),q=Math.min(1,t/SNAP);
        float off=1-exp(-3*s),drawn=.6f*smooth((Math.min(t,SNAP)-(SNAP-.17))/.17)*off,shake=(.012f+.07f*q*q)*exp(-since*14)*Math.min(1,s*14);
        double go=(.08+.24*c)*off-drawn,side=(h-.5)*.5*(1-exp(-2*s)),y=(.25+1.05*b)*(1-exp(-3.4*s));
        float size=1-.06f*smooth(s/.07),turn=(.3f+.9f*c)*(1-exp(-2.2*s));
        if(hangs){
            go+=(3.5+7.5*c)*(1-exp(-3.1*since))+.1*since;
            y+=(-.6+4.6*b)*(1-exp(-2.7*since))+.12*(Math.sin(1.1*since+h*6.28)-Math.sin(h*6.28));
            size*=1-(.22f+.3f*h)*smooth(since/.6);turn+=(1.6f+2*h)*(1-exp(-2.2*since))+.32f*since;
        }else{
            go+=(7+11*c)*(1-exp(-3.8*since))+1.2*since;y+=(.2+3.4*b)*(1-exp(-3*since));
            size*=1-smooth((since-.1)/(.5+.6*b));turn+=(3+5*h)*(1-exp(-2.4*since))+.8f*since;
        }
        out[0]=(float)(ox*go-oz*side+shake*Math.sin(t*97+h*40));out[1]=(float)(y+shake*Math.sin(t*83+b*40+1));out[2]=(float)(oz*go+ox*side+shake*Math.sin(t*109+c*40+2));
        out[3]=size;out[4]=turn;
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
        if(going.isEmpty()&&(coming.isEmpty()||back<0)||shard==null)return;
        var mc=MinecraftClient.getInstance();
        BufferBuilder buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
        var turn=new Quaternionf();float[] at=new float[5];
        for(var p:going){
            // (one the wave had not reached as the world began to come back stays where it is)
            float when=breaks(p.far,p.h);if(t<=when||clock<=when)continue;
            boolean hangs=p.hangs()&&clock>=SNAP;float k=1,heat=exp(-(t-when)*5.5);
            if(back>=0){
                // on its way back to its place, whichever: those near where they are now are drawn as they come (coming)
                double to=away(p.mid,o.home);float land=to<PIECES?lands(to,p.h):WHOLE-.05f;
                if(!hangs&&clock>=SNAP&&back>.3f)continue;
                k=hangs||clock<SNAP?MathHelper.clamp((land-back)/Math.min(RETURNS,land),0,1):1;if(k<=0)continue;
                heat=Math.max(heat,smooth(1-k)*.9f);
            }
            torn(p.hangs(),when,p.h,p.b,p.c,p.ox,p.oz,clock<SNAP?clock:t,at);
            float back1=(float)Math.pow(k,1.4),size=MathHelper.lerp(back1,1,at[3])*(1-stays(p,cam,feet));
            // (nothing hangs right before the eyes)
            double x=at[0]*back1,y=at[1]*back1,z=at[2]*back1,near=Math.sqrt(p.mid.add(x,y,z).squaredDistanceTo(cam));
            if(t>SNAP)size*=smooth((near-1.1)/1.7);
            if(size<.02f)continue;
            if(hangs)heat=Math.max(heat,.24f);
            put(buf,p,x,y,z,size,turn.rotationAxis(at[4]*back1,p.axis),Math.max(1-smooth((t-when)/.4),back>=0?smooth(1-k):0),heat,cam);
        }
        if(back>=0&&clock>=SNAP)for(var p:coming){
            float to=lands(p.far,p.h),a=to-back,lasts=Math.min(RETURNS,to);if(a<=0||a>lasts)continue;
            float k=a/lasts,size=(1-k*k)*(1-stays(p,cam,feet));if(size<.02f)continue;
            double far=Math.pow(k,1.5);
            turn.rotationAxis((.8f+1.6f*p.c)*(float)far,p.axis);
            put(buf,p,p.ox*(1.2+4.5*p.b)*far,(1.8-3.6*p.a)*far,p.oz*(1.2+4.5*p.b)*far,size,turn,smooth(1-k),smooth(1-k)*.9f,cam);
        }
        if(buf.isBatchEmpty()){buf.end().release();return;}
        mc.gameRenderer.getLightmapTextureManager().enable();
        RenderSystem.setShaderTexture(0,SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
        draw(c,buf,shard);
        mc.gameRenderer.getLightmapTextureManager().disable();
    }
    /** Solid things of the world about the camera, drawn with {@code program}. */
    private static void draw(WorldRenderContext c,BufferBuilder buf,ShaderProgram program){
        var ms=RenderSystem.getModelViewStack();ms.push();ms.multiplyPositionMatrix(c.matrixStack().peek().getPositionMatrix());RenderSystem.applyModelViewMatrix();
        RenderSystem.setShader(()->program);RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.disableBlend();RenderSystem.enableDepthTest();RenderSystem.depthFunc(GL11.GL_LEQUAL);RenderSystem.depthMask(true);RenderSystem.disableCull();
        BufferRenderer.drawWithGlobalProgram(buf.end());
        RenderSystem.enableCull();ms.pop();RenderSystem.applyModelViewMatrix();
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

    // ───────────────────────────── the panes ─────────────────────────────

    /** (2.237.0) A square of the cube round the camera along which the sky and what is far off break. */
    static final class Pane {
        final int side,chance;final boolean unsplit;final float u,v,half,h,a,b,c;
        /** Its middle on the cube (its sides 1 off), the way out through it, across it, and what it turns round. */
        final Vector3f mid,way,across,axis;
        Pane(int side,int x,int y,boolean unsplit){
            this.side=side;this.unsplit=unsplit;half=(unsplit?1f:.5f)/SIDE;
            u=(x+(unsplit?1:.5f))/SIDE-1;v=(y+(unsplit?1:.5f))/SIDE-1;
            h=hash(x,y,side+640+(unsplit?0:8));a=hash(x+977,y,side);b=hash(x,y+431,side+5);c=hash(x+59,y+59,side+11);
            chance=(int)(h*255)|(unsplit?256:0);
            mid=out(side,u,v);way=new Vector3f(mid).normalize();
            across=new Vector3f(way.z+(a-.5f)*.4f,(b-.5f)*1.6f,-way.x+(c-.5f)*.4f);across.sub(new Vector3f(way).mul(across.dot(way)));
            if(across.length()<.01f)across.set(1,0,0);across.normalize();
            axis=new Vector3f(across).mul(.9f).add((b-.5f)*.9f,(c-.5f)*.9f,(a-.5f)*.9f).normalize();
        }
        boolean hangs(){return a<STAYS;}
    }
    /** The way out through a place on a side of the cube (the shaders' onCube, the other way round). */
    static Vector3f out(int side,float u,float v){
        return switch(side){case 0->new Vector3f(1,v,u);case 1->new Vector3f(-1,v,u);case 2->new Vector3f(u,1,v);case 3->new Vector3f(u,-1,v);case 4->new Vector3f(u,v,1);default->new Vector3f(u,v,-1);};
    }
    /** All of them (the shader's pane): of the squares, each as many as SIDE across a side, some whole and most in four. */
    static final List<Pane> PANES=panes();
    private static List<Pane> panes(){
        var all=new ArrayList<Pane>();
        for(int side=0;side<6;side++)for(int i=0;i<SIDE;i++)for(int j=0;j<SIDE;j++){
            if(hash(2*i,2*j,side+640)<=UNSPLIT){all.add(new Pane(side,2*i,2*j,true));continue;}
            for(int k=0;k<4;k++)all.add(new Pane(side,2*i+k%2,2*j+k/2,false));
        }
        return List.copyOf(all);
    }
    /**
     * Where a pane is {@code since} seconds after the burst: x, y, z from the camera that saw it break, how big it is, how
     * far it has turned (radians), into {@code out}. Those about where it looked ({@code look}) fall away into the depth, some
     * of those round the edge come past it, and a few stay hanging out there.
     */
    static void burst(Pane p,Vector3f look,float since,float[] out){
        float seen=p.way.dot(look),e=1-exp(-3.1*since);
        float x=p.mid.x*OFF,y=p.mid.y*OFF,z=p.mid.z*OFF;
        if(!p.hangs()&&seen<.82f&&p.c<.5f){
            // past the camera, beside it
            float nx=p.way.x-look.x*seen,ny=p.way.y-look.y*seen,nz=p.way.z-look.z*seen,n=Math.max(.2f,(float)Math.sqrt(nx*nx+ny*ny+nz*nz)),r=(3.6f+3.4f*p.b)/n,k=1-exp(-2.7*since);
            out[0]=x+(nx*r-look.x*5-x)*k;out[1]=y+(ny*r-look.y*5-y)*k;out[2]=z+(nz*r-look.z*5-z)*k;
        }else{
            float far=p.hangs()?(10+26*p.c)*e+.4f*since:(16+36*p.c)*e+2*since,aside=(p.h-.5f)*5*e,up=(p.b-.45f)*4*e;
            out[0]=x+p.way.x*far+p.across.x*aside;out[1]=y+p.way.y*far+p.across.y*aside+up;out[2]=z+p.way.z*far+p.across.z*aside;
        }
        out[3]=p.hangs()?1-.4f*smooth(since/.8):1-smooth((since-.22)/(.55+.7*p.b));
        out[4]=p.hangs()?(1.4f+2.4f*p.h)*(1-exp(-1.8*since))+.26f*since:(2.2f+4.4f*p.h)*(1-exp(-2*since))+.5f*since;
    }
    /** Draws the panes: those that burst out, with the picture they carry off, and those that come back, with what is there now. */
    private static void glass(WorldRenderContext c,CrimsonClone.Erased o,float delta,Vec3d cam,int w,int h){
        if(glass==null)return;
        float t=o.age(delta),back=o.back(delta),clock=clock(o,delta),since=t-SNAP;
        if(clock<SNAP)return;
        var turn=new Quaternionf();float[] at=new float[5];var look=c.camera().getHorizontalPlane();
        if(shotFrom!=null){
            var buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
            float gone=back<0?1:1-smooth(back/.24);
            float ex=(float)(shotFrom.x-cam.x),ey=(float)(shotFrom.y-cam.y),ez=(float)(shotFrom.z-cam.z);
            if(gone>0)for(var p:PANES){
                if(p.way.dot(SHOT_LOOK)<.2f)continue;
                burst(p,SHOT_LOOK,since,at);float size=at[3]*gone;if(size<.02f)continue;
                float hot=Math.max(exp(-since*4.2),p.hangs()?.3f:0),dusk=smooth(since/.5)*(p.hangs()?.62f:.95f);
                // (the light runs over each as it breaks loose, and now and then over one that hangs there)
                float light=since<.9f?MathHelper.clamp(since/.42f-.6f*p.c,0,1):p.hangs()?MathHelper.fractionalPart(since*.3f+p.b):0;
                pane(buf,p,ex+at[0],ey+at[1],ez+at[2],size,turn.rotationAxis(at[4],p.axis),hot,dusk,light);
            }
            if(buf.isBatchEmpty())buf.end().release();else{
                glassed(0,SEEN,null,null);RenderSystem.setShaderTexture(0,shot.getColorAttachment());RenderSystem.setShaderTexture(1,shot.getColorAttachment());
                draw(c,buf,glass);
            }
        }
        if(back>=0&&back<WHOLE){
            var buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR_TEXTURE_LIGHT_NORMAL);
            for(var p:PANES){
                float land=landsPane(p.h),lasts=Math.min(RETURNS,land),k=(land-back)/lasts;if(k<=0||k>1||p.way.dot(look)<.1f)continue;
                float far=(float)Math.pow(k,1.4),aside=(p.c-.5f)*7*far,off=OFF*(1+1.7f*far);
                pane(buf,p,p.mid.x*off+p.across.x*aside,p.mid.y*off+p.across.y*aside,p.mid.z*off+p.across.z*aside,1-k*k,turn.rotationAxis((1.2f+2.2f*p.a)*(float)Math.pow(k,1.3),p.axis),smooth((1-k)*1.2),smooth(k*1.1),0);
            }
            if(buf.isBatchEmpty())buf.end().release();else{
                var now=new Matrix4f(c.projectionMatrix()).mul(c.matrixStack().peek().getPositionMatrix());
                glassed(1,now,new Matrix4f(now).invert(),(o.home==null?o.from:o.home).subtract(cam));
                RenderSystem.setShaderTexture(0,scene.getColorAttachment());RenderSystem.setShaderTexture(1,scene.getDepthAttachment());
                draw(c,buf,glass);
            }
        }
    }
    private static void glassed(int live,Matrix4f seen,Matrix4f inv,Vec3d home){
        var u=glass.getUniform("Live");if(u!=null)u.set(live);
        u=glass.getUniform("Pict");if(u!=null)u.set(seen);
        if(live==0)return;
        u=glass.getUniform("Inv");if(u!=null)u.set(inv);
        u=glass.getUniform("Home");if(u!=null)u.set((float)home.x,(float)home.y,(float)home.z,PIECES);
    }
    private static final int[][] CORNERS={{-1,-1},{1,-1},{1,1},{-1,1}};
    private static void pane(BufferBuilder buf,Pane p,float x,float y,float z,float size,Quaternionf turn,float hot,float dusk,float light){
        for(var k:CORNERS){
            float u=p.u+k[0]*p.half,v=p.v+k[1]*p.half;
            var corner=out(p.side,u,v);turn.transform(V.set(corner).sub(p.mid).mul(OFF*size));
            buf.vertex(x+V.x,y+V.y,z+V.z).color(hot,dusk,light,1f).texture(u,v).light(p.side,p.chance).normal(k[0],k[1],0).next();
        }
    }

    // ───────────────────────────── the lights that go by ─────────────────────────────

    /** How many go by while it lasts, how many more at once with the second blow of its sound, how long each is seen (seconds), how fast it goes (blocks a second), how many beads are behind it. */
    static final int STREAMS=26,VOLLEY=15;static final float CROSSES=1.9f,FAST=36;static final int BEADS=11;
    /**
     * (2.237.0) Far off, lights go by one after another, all the same way and down, a string of crimson beads behind each: the
     * shots of the clip the user sent, that go through whoever is not in this time. As the second blow of its sound falls a
     * whole volley of them flares up at once, some of them near.
     */
    private static void streams(WorldRenderContext c,CrimsonClone.Erased o,float delta,Vec3d cam){
        float t=o.age(delta)-SNAP-.15f,left=o.back(delta)<0?1:1-smooth(o.back(delta)/.2);if(t<=0||left<=0)return;
        double yaw=Math.toRadians(o.looked);var fw=new Vector3f((float)-Math.sin(yaw),0,(float)Math.cos(yaw));var right=new Vector3f(-fw.z,0,fw.x);
        var go=new Vector3f(right).mul(-.87f).add(0,-.36f,0).add(new Vector3f(fw).mul(.3f)).normalize();
        var over=new Vector3f(0,1,0).sub(new Vector3f(go).mul(go.y)).normalize();var aside=new Vector3f(go).cross(over);
        var buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        for(int i=0;i<STREAMS+VOLLEY;i++){
            float a=hash(o.seed,i,1),b=hash(o.seed,i,2),d=hash(o.seed,i,3),e=hash(o.seed,i,4);boolean volley=i>=STREAMS;
            // (those of the volley are on their way already as they flare up)
            float clock=t-(DROP-SNAP-.15f)-.10f*a,u=volley?.36f+.1f*b+clock/CROSSES:(t-i*(3.6f/STREAMS)-.12f*a)/CROSSES;if(u<=0||u>=1||volley&&clock<=0)continue;
            // (most of them before the way they looked as they pressed it, some all round)
            double turn=(i%4==3?(b-.5)*Math.PI*2:(b-.5)*2.1),r=volley&&i%3==0?15+7*d:30+26*d,go1=(FAST+12*a)*CROSSES*(u-.5)*(r<25?.55:1);
            double sin=Math.sin(turn),cos=Math.cos(turn);
            float x=(float)(o.from.x+(fw.x*cos+right.x*sin)*r+go.x*go1-cam.x),y=(float)(o.from.y+(r<25?3+9*e:5+25*e)+go.y*go1-cam.y),z=(float)(o.from.z+(fw.z*cos+right.z*sin)*r+go.z*go1-cam.z);
            float size=(r<25?.6f:.75f+.7f*d)*(volley?smooth(clock/.09)*(1+.5f*exp(-clock/.12)):smooth(u/.14))*smooth((1-u)/.2)*left;if(size<.03f)continue;
            // (round as squares are: a long one, white hot, through a broad one)
            box(buf,x,y,z,go,over,aside,1.25f*size,.25f*size,1,.93f,.90f);box(buf,x,y,z,go,over,aside,.88f*size,.41f*size,1,.80f,.80f);
            for(int k=1;k<=BEADS;k++){
                float f=k/(float)BEADS,at=(1.0f+1.02f*k)*size,s=.40f*size*(float)Math.pow(1.02-f,.6)*(k%2==0?.72f:1);
                // (hot by the light, cooling along the string)
                float hot=exp(-f*3.2);
                box(buf,x-go.x*at,y-go.y*at,z-go.z*at,go,over,aside,s,s,.32f+.68f*hot,.015f+.30f*hot,.075f+.36f*hot);
            }
        }
        if(buf.isBatchEmpty())buf.end().release();else draw(c,buf,GameRenderer.getPositionColorProgram());
    }
    /** A box about x, y, z: {@code la} to each end the way {@code a}, {@code lb} each way across it, its sides a little unlike each other. */
    private static void box(BufferBuilder buf,float x,float y,float z,Vector3f a,Vector3f b,Vector3f c,float la,float lb,float r,float g,float bl){
        for(int f=0;f<6;f++){
            var n=f<2?a:f<4?b:c;var u=f<2?b:f<4?c:a;var v=f<2?c:f<4?a:b;float s=f%2==0?1:-1,ln=f<2?la:lb,lu=f>=4?la:lb,lv=f==2||f==3?la:lb,shade=f==2?1:f==3?.55f:f<2?.9f:.76f;
            for(var k:CORNERS)buf.vertex(x+n.x*ln*s+u.x*lu*k[0]+v.x*lv*k[1],y+n.y*ln*s+u.y*lu*k[0]+v.y*lv*k[1],z+n.z*ln*s+u.z*lu*k[0]+v.z*lv*k[1]).color(r*shade,g*shade,bl*shade,1f).next();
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
            RenderSystem.setShaderTexture(2,SKY);
            if(!plain){
                // (whole again, the water and the clouds are the game's to draw once more)
                if(away(o))over(mc,c,o,delta,cam);
                scene=size(scene,w,h,true);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,main.fbo);GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,scene.fbo);
                GL30.glBlitFramebuffer(0,0,w,h,0,0,scene.textureWidth,scene.textureHeight,GL11.GL_COLOR_BUFFER_BIT|GL11.GL_DEPTH_BUFFER_BIT,GL11.GL_NEAREST);
                main.beginWrite(true);RenderSystem.setShaderTexture(2,SKY);
                RenderSystem.setShaderTexture(0,scene.getColorAttachment());RenderSystem.setShaderTexture(1,scene.getDepthAttachment());
                float clock=clock(o,delta);
                if(clock<SNAP)shotFrom=null;else if(shotFrom==null)carry(c,o,delta,cam,feet,w,h);
            }
            uniforms(c,o,delta,cam,feet,w,h,false);quad(1);
            // (whoever is drawn from here on stands in space: no haze of the world's between)
            BackgroundRenderer.clearFog();
            if(!plain){streams(c,o,delta,cam);fly(c,o,delta,cam,feet);glass(c,o,delta,cam,w,h);}
        }catch(Exception|LinkageError e){
            failed=true;inner=false;main.beginWrite(true);
            CelestialFall.LOGGER.error("The erased time breaks up no block from now on, after a graphics error",e);
        }
    }
    /** All of it bursts: the picture of it as it was at the snap, cracked, for the panes to carry off (nothing of it where there is space already). */
    private static void carry(WorldRenderContext c,CrimsonClone.Erased o,float delta,Vec3d cam,Vec3d feet,int w,int h){
        shot=size(shot,w,h,false);shot.setTexFilter(GL11.GL_LINEAR);
        shot.beginWrite(true);uniforms(c,o,delta,cam,feet,w,h,true);quad(1);
        MinecraftClient.getInstance().getFramebuffer().beginWrite(true);
        SEEN.set(c.projectionMatrix()).mul(c.matrixStack().peek().getPositionMatrix());shotFrom=cam;SHOT_LOOK.set(c.camera().getHorizontalPlane());
        RenderSystem.setShaderTexture(0,scene.getColorAttachment());RenderSystem.setShaderTexture(1,scene.getDepthAttachment());RenderSystem.setShaderTexture(2,SKY);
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

    private static void uniforms(WorldRenderContext c,CrimsonClone.Erased o,float delta,Vec3d cam,Vec3d feet,int w,int h,boolean carried){
        var inv=new Matrix4f(c.projectionMatrix()).mul(c.matrixStack().peek().getPositionMatrix()).invert();
        set("Inv",inv);
        var m=new Matrix4f[]{new Matrix4f().zero(),new Matrix4f().zero()};
        for(int i=0;i<foes;i++)m[i/4].setColumn(i%4,new org.joml.Vector4f(FOES[i][0],FOES[i][1],FOES[i][2],FOES[i][3]));
        set("Foes0",m[0]);set("Foes1",m[1]);
        set("ScreenSize",w,h);set("Pixel",2f/Math.max(.01f,c.projectionMatrix().m11()*Math.max(1,h)));
        int bx=MathHelper.floor(cam.x),by=MathHelper.floor(cam.y),bz=MathHelper.floor(cam.z);
        var u=space.getUniform("Block");if(u!=null)u.set(bx,by,bz);
        set("Eye",(float)(cam.x-bx),(float)(cam.y-by),(float)(cam.z-bz));
        var look=c.camera().getHorizontalPlane();set("Look",look.x,look.y,look.z);
        vec("From",o.from.subtract(cam));vec("Home",(o.home==null?o.from:o.home).subtract(cam));vec("Feet",feet.subtract(cam));vec("Second",(o.dropped==null?feet:o.dropped).subtract(cam));
        double yaw=Math.toRadians(o.looked);set("Turned",(float)Math.cos(yaw),(float)Math.sin(yaw));
        set("Near",NEAR,NEAR_FADE);
        if(carried)set("When",SNAP,-1,SNAP);else set("When",clock(o,delta),o.back(delta),o.age(delta));
        set("Beat",SNAP,DROP,WHOLE);set("Breaks",TEARS,REACH,RUSHES,UNEVEN);set("Lands",COMES,COMES_WIDE,COMES_UNEVEN,GROWS);
        set("Pieces",going.isEmpty()?0:PIECES);
        var p=space.getUniform("Plain");if(p!=null)p.set(plain?1:0);
        p=space.getUniform("Shot");if(p!=null)p.set(carried?1:0);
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
        RenderSystem.setShaderTexture(2,SKY);set("When",0,-1,0);
        // (nothing of the sky has gone yet: the pixel is left as it is)
        quad(0);
    }
    private static void vec(String name,Vec3d v){set(name,(float)v.x,(float)v.y,(float)v.z);}
    private static void set(String name,Matrix4f m){var u=space.getUniform(name);if(u!=null)u.set(m);}
    private static void set(String name,float... v){
        var u=space.getUniform(name);if(u==null)return;
        switch(v.length){case 1->u.set(v[0]);case 2->u.set(v[0],v[1]);case 3->u.set(v[0],v[1],v[2]);default->u.set(v[0],v[1],v[2],v[3]);}
    }
    private static SimpleFramebuffer size(SimpleFramebuffer fb,int w,int h,boolean depth){
        if(fb==null)return new SimpleFramebuffer(w,h,depth,MinecraftClient.IS_SYSTEM_MAC);
        if(fb.textureWidth!=w||fb.textureHeight!=h)fb.resize(w,h,MinecraftClient.IS_SYSTEM_MAC);
        return fb;
    }
    public static void release(){
        if(!RenderSystem.isOnRenderThread()){RenderSystem.recordRenderCall(CrimsonVoid::release);return;}
        if(scene!=null)scene.delete();if(shot!=null)shot.delete();scene=shot=null;shotFrom=null;failed=false;going=coming=List.of();
    }
    /** For the checks: how many blocks fly off and come back, whether it is drawn as under a shader pack, and whether it failed. */
    public static String describe(){return "pieces "+going.size()+"/"+coming.size()+(plain?" plain":"")+(failed?" failed":"");}
}
