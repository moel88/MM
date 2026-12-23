package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.boss.BossPath;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * The ground a mind of King Crimson's H walks its body on in advance (2.239.0, EpitaphMind.Land): the world as it is, by
 * the game's own way of moving a body through it (what stops it, up a step), and the bosses' way round what is in the way
 * (BossPath). Nothing is moved by it: it only says where the body would be.
 */
final class EpitaphLand implements EpitaphMind.Land {
    /** How high a step a player goes up without a jump (Minecraft's). */
    private static final double STEP=.6;
    private final ServerWorld world;private final LivingEntity body;private final EntityDimensions size;private final BossPath path=new BossPath();
    EpitaphLand(ServerWorld world,LivingEntity body){this.world=world;this.body=body;size=body.getDimensions(EntityPose.STANDING);}

    private Vec3d through(Vec3d by,Box box){return by.lengthSquared()==0?by:Entity.adjustMovementForCollisions(body,by,box,world,List.of());}
    @Override public double[] move(double x,double y,double z,double vx,double vy,double vz,boolean ground){
        Vec3d by=new Vec3d(vx,vy,vz);Box box=size.getBoxAt(x,y,z);
        Vec3d went=through(by,box);
        boolean barred=went.x!=by.x||went.z!=by.z;
        if(barred&&(ground||went.y!=by.y&&by.y<0)){
            // up a step, the game's own way (Entity.adjustMovementForCollisions(Vec3d))
            Vec3d up=through(new Vec3d(by.x,STEP,by.z),box),lift=through(new Vec3d(0,STEP,0),box.stretch(by.x,0,by.z));
            if(lift.y<STEP){
                Vec3d over=through(new Vec3d(by.x,0,by.z),box.offset(lift)).add(lift);
                if(over.horizontalLengthSquared()>up.horizontalLengthSquared())up=over;
            }
            if(up.horizontalLengthSquared()>went.horizontalLengthSquared())went=up.add(through(new Vec3d(0,-up.y+by.y,0),box.offset(up)));
        }
        return new double[]{went.x,went.y,went.z};
    }
    @Override public boolean wet(double x,double y,double z){return world.getFluidState(BlockPos.ofFloored(x,y,z)).isIn(FluidTags.WATER);}
    @Override public boolean floor(double x,double y,double z,double down){
        var under=new Box(x-.29,y-down,z-.29,x+.29,y+.05,z+.29);
        // (into no fire: lava is no ground)
        for(double h=.5;h>=-down;h-=.9)if(world.getFluidState(BlockPos.ofFloored(x,y+h,z)).isIn(FluidTags.LAVA))return false;
        return !world.isSpaceEmpty(body,under)||world.containsFluid(under);
    }
    @Override public double[] way(double x,double y,double z,double[] to,long tick){
        var next=path.next(world,body,new Vec3d(x,y,z),new Vec3d(to[0],to[1],to[2]),tick);
        return new double[]{next.x,next.y,next.z};
    }
    @Override public boolean sees(double x,double y,double z,double[] to){
        return world.raycast(new RaycastContext(new Vec3d(x,y+1.55,z),new Vec3d(to[0],to[1]+1.2,to[2]),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,body)).getType()==HitResult.Type.MISS;
    }
}
