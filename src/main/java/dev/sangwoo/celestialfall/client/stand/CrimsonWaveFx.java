package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * The Epitaph opening, as everyone sees it (2.239.0, King Crimson's H): a ring runs out over the ground from its user's feet
 * as far as it takes ({@link KingCrimsonRules#EPITAPH_RANGE}). The blocks it goes under are thrown up a little and tip away
 * from it, the top of each lit through in his crimson, and what is left of that is a square that wears away; the last ring
 * of them stays a moment, so that it can be read how far it reached. Round everyone it takes squares close, on the ground
 * and about their middle. And a glint on their brow as the Epitaph's eyes open.
 * <p>
 * Light and matter of the effect layer (FxTex) and pieces of the floor (FxSolids: only a picture, the world's blocks stay);
 * all of it follows the Epitaph's own clock.
 */
final class CrimsonWaveFx {
    private CrimsonWaveFx(){}
    /** Seconds: the front runs this long; a block is up and its top lit through about this long; a square stands and wears away; the last ring stays longer by this. */
    static final float RUNS=.46f,CREST=.075f,LIT=.13f,STANDS=.12f,WEARS=.26f,STAYS=.42f;
    /** How high a block is thrown (blocks) by its user's feet and where the ring stops. */
    static final double NEAR=.34,FAR=.2;
    /** Seconds the squares that close on someone taken take to have closed, stand, and wear away. */
    static final float CLOSES=.2f,HOLDS=.3f,LETS=.26f;
    /** When it is all over at the latest (seconds after H). */
    static final float OVER=1.7f;
    private static final double REACH=KingCrimsonRules.EPITAPH_RANGE;

    /** A block it goes under: where, how high its top is, how far out it lies (blocks), the way out from the user; whether a square is left of it. */
    private record Spot(BlockPos pos,double top,float far,Vec3d away,boolean left,boolean last,int seed){
        /** A place over it, from the middle of its top. */
        Vec3d at(double x,double y,double z){return new Vec3d(pos.getX()+.5+x,top+y,pos.getZ()+.5+z);}
    }
    /** One Epitaph opening. */
    private static final class Wave {
        final CrimsonEpitaph.Sight sight;final Vec3d feet;final List<Spot> spots;
        /** Whom it takes, and since when that has been known here (its clock). */
        final ArrayList<int[]> taken=new ArrayList<>();final ArrayList<Float> since=new ArrayList<>();
        Wave(CrimsonEpitaph.Sight sight,Vec3d feet,List<Spot> spots){this.sight=sight;this.feet=feet;this.spots=spots;}
    }
    private static final List<Wave> WAVES=new ArrayList<>();
    private static final List<Wave> FRAME=new ArrayList<>();private static float delta;

    /** When the front is {@code far} blocks out (seconds after H): fast at first, slower towards where it stops. */
    static float reaches(double far){return RUNS*(float)(1-Math.sqrt(Math.max(0,1-Math.min(1,far/REACH))));}
    /** How high a block {@code far} out is thrown {@code u} seconds after the front is there (blocks): up at once, down a little slower. */
    static double lift(double far,float u){
        double k=u<0?u/(CREST*.7):u/(CREST*1.35);
        return k<-2.5||k>2.5?0:MathHelper.lerp(Math.min(1,far/REACH),NEAR,FAR)*Math.exp(-k*k);
    }

    static void clear(){WAVES.clear();FRAME.clear();}
    /** Someone's Epitaph opens. */
    static void began(MinecraftClient mc,CrimsonEpitaph.Sight sight){
        var user=mc.world==null?null:mc.world.getEntityById(sight.entity);if(user==null)return;
        Vec3d feet=user.getLerpedPos(mc.getTickDelta());
        WAVES.removeIf(w->w.sight.user.equals(sight.user));
        WAVES.add(new Wave(sight,feet,spots(mc.world,feet,sight.seed())));
    }
    /** The blocks it goes under: all it reaches whose top can be seen, near its user's height. */
    private static List<Spot> spots(World world,Vec3d feet,int seed){
        var out=new ArrayList<Spot>();int r=(int)Math.ceil(REACH);
        for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            int x=MathHelper.floor(feet.x)+dx,z=MathHelper.floor(feet.z)+dz,s=seed+(x*31+z)*71;
            double ox=x+.5-feet.x,oz=z+.5-feet.z,far=Math.hypot(ox,oz);if(far>REACH+.2)continue;
            var at=new BlockPos.Mutable();double y=top(world,x,MathHelper.floor(feet.y+.01),z,at);if(Double.isNaN(y))continue;
            boolean last=far>REACH-.95;
            out.add(new Spot(at.toImmutable(),y,(float)far,far<1e-3?new Vec3d(1,0,0):new Vec3d(ox/far,0,oz/far),last||far>1&&Ease.hash(s)<.6,last,s));
        }
        return out;
    }
    /** The ground's top at a block near {@code y} (NaN: a wall, or none), {@code at} its block. */
    private static double top(World world,int x,int y,int z,BlockPos.Mutable at){
        at.set(x,y+1,z);
        if(!world.getBlockState(at).getCollisionShape(world,at).isEmpty())return Double.NaN;
        for(int i=0;i<4;i++){
            at.setY(y-i);var shape=world.getBlockState(at).getCollisionShape(world,at);
            if(!shape.isEmpty())return at.getY()+shape.getMax(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    /** Gathers this frame's; returns whether any show. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        FRAME.clear();delta=tickDelta;if(WAVES.isEmpty()||mc.world==null)return false;
        for(Iterator<Wave> it=WAVES.iterator();it.hasNext();){
            var w=it.next();float t=w.sight.age(delta);
            if(t>OVER||CrimsonEpitaph.of(w.sight.user)==null){it.remove();continue;}
            // (whom it takes is the server's to say: it is known here a moment later)
            for(int id:w.sight.ids()){boolean known=false;for(var k:w.taken)known|=k[0]==id;if(!known&&t<1){w.taken.add(new int[]{id});w.since.add(t);}}
            if(w.feet.squaredDistanceTo(camera)<72*72)FRAME.add(w);
        }
        return !FRAME.isEmpty();
    }
    /** How much of it is there (the server never began it: gone at once). */
    private static float there(CrimsonEpitaph.Sight s){return s.undone?1-Ease.smooth(s.over(delta),0,.12f):1;}

    /** The floor thrown up as the front goes under it. */
    static void solids(FxSolids s){
        for(var w:FRAME){
            float t=w.sight.age(delta),k=there(w.sight);if(t>RUNS+.4f||k<=0)continue;
            for(var p:w.spots){
                double lift=k*lift(p.far,t-reaches(p.far));if(lift<=.02)continue;
                s.lifted(p.pos,s.surface(p.pos),lift,tilt(lift),new Vec3d(-p.away.z,0,p.away.x),true);
            }
        }
    }
    /** How far a block thrown so high tips over away from the user (degrees). */
    private static float tilt(double lift){return (float)(lift*34);}

    static void tex(FxTex.Mesh m){
        for(var w:FRAME){
            float t=w.sight.age(delta),k=there(w.sight);if(k<=0)continue;
            for(var s:w.spots){
                float u=t-reaches(s.far);if(u<-.06f)continue;
                double lift=k*lift(s.far,u);
                // the top of it, where it is thrown to: about its middle, tipped as the block is
                double r=Math.toRadians(lift>.02?tilt(lift):0);Vec3d up=s.away.multiply(Math.sin(r)).add(0,Math.cos(r),0),out=s.away.multiply(Math.cos(r)).add(0,-Math.sin(r),0),side=new Vec3d(-s.away.z,0,s.away.x);
                double half=s.top-s.pos.getY()-.5;Vec3d middle=new Vec3d(s.pos.getX()+.5,s.pos.getY()+.5+(lift>.02?lift:0),s.pos.getZ()+.5),at=middle.add(up.multiply(half+.022));
                // (its sides stay with the blocks': X and Z turned as out and side are)
                Vec3d x=out.multiply(s.away.x).add(side.multiply(-s.away.z)),z=out.multiply(s.away.z).add(side.multiply(s.away.x));
                float lit=Ease.smooth(u,-.05f,.01f)*(1-Ease.smooth(u,.03f,LIT));
                if(lit>.004f){
                    float on=k*lit*(s.last?.75f:1);
                    m.plane(at,x.multiply(.49),z.multiply(.49),Shape.PIECE,CrimsonPunchFx.matter(.55f*on).worn(0,.05f).seed(s.seed));
                    m.plane(at,x.multiply(.49),z.multiply(.49),Shape.PIECE,CrimsonPunchFx.light(.62f*on,1.12f).worn(0,.05f).seed(s.seed));
                }
                if(u<0)continue;
                if(s.left){
                    float stands=STANDS+(s.last?STAYS:0)+.08f*(float)Ease.hash(s.seed+6),wear=Ease.smooth(u,stands,stands+WEARS);
                    if(wear<1){
                        double h=(s.last?.46:.26+.2*Ease.hash(s.seed+1))/CrimsonPunchFx.FRAME_FRONT;float on=k*Ease.smooth(u,0,.05f);
                        m.plane(at,x.multiply(h),z.multiply(h),Shape.FRAME,CrimsonPunchFx.matter(.95f*on).worn(wear,.06f).seed(s.seed));
                        m.plane(at,x.multiply(h),z.multiply(h),Shape.FRAME,CrimsonPunchFx.light((s.last?.95f:.7f)*on,1.2f).worn(wear,.06f).seed(s.seed));
                    }
                }
                // (now and then what it goes under gives off squares, that rise)
                if(Ease.hash(s.seed+2)<.42)for(int n=0;n<2;n++){
                    int sd=s.seed+n*17;float life=.34f+.3f*(float)Ease.hash(sd+8);
                    CrimsonPunchFx.square(m,s.at((Ease.hash(sd+9)-.5)*.8,.08+(.45+.85*Ease.hash(sd+3))*Ease.out(u,0,life),(Ease.hash(sd+10)-.5)*.8),.045+.075*Ease.hash(sd+4),u*(4+5*Ease.hash(sd+5)),k*Ease.smooth(u,0,.05f),1.2f,Ease.smooth(u,life*.4f,life),sd+7);
                }
            }
            var world=MinecraftClient.getInstance().world;
            for(int i=0;i<w.taken.size();i++){
                if(!(world.getEntityById(w.taken.get(i)[0]) instanceof LivingEntity e))continue;
                Vec3d at=e.getLerpedPos(delta);float u=t-Math.max(w.since.get(i),reaches(at.subtract(w.feet).horizontalLength()));if(u<0)continue;
                float wear=Ease.smooth(u,CLOSES+HOLDS,CLOSES+HOLDS+LETS);if(wear>=1)continue;
                float shut=Ease.out(u,0,CLOSES),in=Ease.smooth(u,0,.05f);int seed=w.sight.seed()+e.getId()*37;
                double wide=Math.max(.45,e.getWidth()*.78);
                flat(m,at.add(0,.05,0),MathHelper.lerp(shut,1.6,wide*1.2),k*in,wear,seed);
                for(int n=0;n<3;n++){
                    float v=u-n*.05f;if(v<=0)continue;
                    flat(m,at.add(0,e.getHeight()*(.28+.24*n),0),MathHelper.lerp(Ease.out(v,0,CLOSES),1.5,wide*(n==1?1:.94)),k*Ease.smooth(v,0,.05f),wear,seed+3+n);
                }
            }
            // the glint as its eyes open (not over the eyes of its own user, looking out from there)
            var user=world.getPlayerByUuid(w.sight.user);float g=FxLib.kick(t,CrimsonBrow.EYES+.04f,.1f)*k;
            if(user!=null&&g>.02f){
                Vec3d brow=user.getCameraPosVec(delta).add(user.getRotationVec(delta).multiply(.34)).add(0,.24,0);
                if(brow.squaredDistanceTo(m.camera())>.7){m.sprite(brow,.34,.4,Shape.FLARE,CrimsonPunchFx.light(.85f*g,1.5f).seed(w.sight.seed()));m.sprite(brow,.4,0,Shape.GLOW,CrimsonPunchFx.light(.35f*g,1.1f));}
            }
        }
    }
    /** A square's outline lying flat, true to the blocks. */
    private static void flat(FxTex.Mesh m,Vec3d at,double half,float alpha,float wear,int seed){
        if(alpha<=.004f)return;
        double h=half/CrimsonPunchFx.FRAME_FRONT;Vec3d u=new Vec3d(h,0,0),v=new Vec3d(0,0,h);
        m.plane(at,u,v,Shape.FRAME,CrimsonPunchFx.matter(.95f*alpha).worn(wear,.06f).seed(seed));
        m.plane(at,u,v,Shape.FRAME,CrimsonPunchFx.light(.85f*alpha,1.2f).worn(wear,.06f).seed(seed));
    }
    /** The light it throws on the ground about its user as it opens. */
    static void frame(FxFrame f,Vec3d camera){
        for(var w:FRAME){
            float t=w.sight.age(delta),a=Ease.smooth(t,0,.05f)*(1-Ease.smooth(t,.16f,.6f))*there(w.sight);
            // (little of it: red light on grass is yellow; the blocks' lit tops are what is crimson)
            if(a>.01f)f.light(w.feet.add(0,.9,0),0xff1f44,5.5f,.45f*a);
        }
    }
}
