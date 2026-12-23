package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.kageno.FxLib;
import dev.sangwoo.celestialfall.client.vfx.FxFrame;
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
 * The Epitaph opening, as everyone sees it (2.239.0, King Crimson's H): a front of his squares runs out over the ground from
 * its user's feet as far as it takes ({@link KingCrimsonRules#EPITAPH_RANGE}), each lying on a block it goes over, and wears
 * away behind it; the last ring of them stays a moment, so that it can be read how far it reached. Round everyone it takes
 * squares close, on the ground and about their middle. And a glint on their brow as the Epitaph's eyes open.
 * <p>
 * Light and matter of the effect layer (FxTex), in King Crimson's crimson; all of it follows the Epitaph's own clock.
 */
final class CrimsonWaveFx {
    private CrimsonWaveFx(){}
    /** Seconds: the front runs this long, a square stands and wears away, the last ring stays longer by this. */
    static final float RUNS=.42f,STANDS=.1f,WEARS=.24f,STAYS=.34f;
    /** Seconds the squares that close on someone taken take to have closed, stand, and wear away. */
    static final float CLOSES=.2f,HOLDS=.26f,LETS=.24f;
    /** When it is all over at the latest (seconds after H). */
    static final float OVER=1.6f;
    private static final double REACH=KingCrimsonRules.EPITAPH_RANGE;

    /** A square on the ground: its middle, how far out it lies (blocks). */
    private record Spot(Vec3d at,float far,int seed){}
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

    static void clear(){WAVES.clear();FRAME.clear();}
    /** Someone's Epitaph opens. */
    static void began(MinecraftClient mc,CrimsonEpitaph.Sight sight){
        var user=mc.world==null?null:mc.world.getEntityById(sight.entity);if(user==null)return;
        Vec3d feet=user.getLerpedPos(mc.getTickDelta());
        WAVES.removeIf(w->w.sight.user.equals(sight.user));
        WAVES.add(new Wave(sight,feet,spots(mc.world,feet,sight.seed())));
    }
    /** The squares it goes over: on two blocks of three it reaches whose top can be seen, near its user's height. */
    private static List<Spot> spots(World world,Vec3d feet,int seed){
        var out=new ArrayList<Spot>();int r=(int)Math.ceil(REACH);
        for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++){
            int x=MathHelper.floor(feet.x)+dx,z=MathHelper.floor(feet.z)+dz,s=seed+(x*31+z)*71;
            double far=Math.hypot(x+.5-feet.x,z+.5-feet.z);
            if(far>REACH+.2||far<.8||far<REACH-1.1&&Ease.hash(s)>.64)continue;
            double y=top(world,x,MathHelper.floor(feet.y+.01),z);if(!Double.isNaN(y))out.add(new Spot(new Vec3d(x+.5,y+.025,z+.5),(float)far,s));
        }
        return out;
    }
    /** The ground's top at a block near {@code y} (NaN: a wall, or none). */
    private static double top(World world,int x,int y,int z){
        var at=new BlockPos.Mutable(x,y+1,z);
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

    static void tex(FxTex.Mesh m){
        for(var w:FRAME){
            float t=w.sight.age(delta),k=there(w.sight);if(k<=0)continue;
            for(var s:w.spots){
                float u=t-reaches(s.far);if(u<0)continue;
                boolean last=s.far>REACH-1.1;float stands=STANDS+(last?STAYS:0),wear=Ease.smooth(u,stands,stands+WEARS);if(wear>=1)continue;
                float in=Ease.out(u,0,.07f);double half=(last?.43:.2+.25*Ease.hash(s.seed+1))*(.55+.45*in);
                flat(m,s.at,half,Shape.FRAME,k*in,wear,s.seed);
                // (now and then what it goes over rises: a square piece of it)
                if(Ease.hash(s.seed+2)<.34)CrimsonPunchFx.square(m,s.at.add(0,.05+(.35+.55*Ease.hash(s.seed+3))*Ease.out(u,0,.42f),0),.05+.07*Ease.hash(s.seed+4),u*(4+5*Ease.hash(s.seed+5)),k*in,1.15f,Ease.smooth(u,.12f,.42f),s.seed+7);
            }
            var world=MinecraftClient.getInstance().world;
            for(int i=0;i<w.taken.size();i++){
                if(!(world.getEntityById(w.taken.get(i)[0]) instanceof LivingEntity e))continue;
                Vec3d at=e.getLerpedPos(delta);float u=t-Math.max(w.since.get(i),reaches(at.subtract(w.feet).horizontalLength()));if(u<0)continue;
                float wear=Ease.smooth(u,CLOSES+HOLDS,CLOSES+HOLDS+LETS);if(wear>=1)continue;
                float shut=Ease.out(u,0,CLOSES),in=Ease.smooth(u,0,.05f);int seed=w.sight.seed()+e.getId()*37;
                double wide=Math.max(.45,e.getWidth()*.75);
                flat(m,at.add(0,.04,0),MathHelper.lerp(shut,1.5,wide),Shape.FRAME,k*in,wear,seed);
                flat(m,at.add(0,e.getHeight()*.55,0),MathHelper.lerp(Ease.out(u,.05f,.05f+CLOSES),1.25,wide*.92),Shape.FRAME,k*in,wear,seed+3);
            }
            // the glint as its eyes open (not over the eyes of its own user, looking out from there)
            var user=world.getPlayerByUuid(w.sight.user);float g=FxLib.kick(t,CrimsonBrow.EYES+.04f,.1f)*k;
            if(user!=null&&g>.02f){
                Vec3d brow=user.getCameraPosVec(delta).add(user.getRotationVec(delta).multiply(.34)).add(0,.24,0);
                if(brow.squaredDistanceTo(m.camera())>.7){m.sprite(brow,.34,.4,Shape.FLARE,CrimsonPunchFx.light(.85f*g,1.5f).seed(w.sight.seed()));m.sprite(brow,.4,0,Shape.GLOW,CrimsonPunchFx.light(.35f*g,1.1f));}
            }
        }
    }
    /** A square lying on the ground, true to the blocks. */
    private static void flat(FxTex.Mesh m,Vec3d at,double half,Shape shape,float alpha,float wear,int seed){
        if(alpha<=.004f)return;
        double h=half/CrimsonPunchFx.FRAME_FRONT;Vec3d u=new Vec3d(h,0,0),v=new Vec3d(0,0,h);
        m.plane(at,u,v,shape,CrimsonPunchFx.matter(.92f*alpha).worn(wear,.06f).seed(seed));
        m.plane(at,u,v,shape,CrimsonPunchFx.light(.5f*alpha,1.1f).worn(wear,.06f).seed(seed));
    }
    /** The light it throws on the ground about its user as it opens. */
    static void frame(FxFrame f,Vec3d camera){
        for(var w:FRAME){
            float t=w.sight.age(delta),a=Ease.smooth(t,0,.05f)*(1-Ease.smooth(t,.12f,.6f))*there(w.sight);
            if(a>.01f)f.light(w.feet.add(0,.8,0),0xff3a50,8,1.5f*a);
        }
    }
}
