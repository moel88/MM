package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.kageno.Ease;
import dev.sangwoo.celestialfall.client.vfx.FxSolids;
import dev.sangwoo.celestialfall.client.vfx.FxTex;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Book;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Paint;
import dev.sangwoo.celestialfall.client.vfx.FxTex.Shape;
import dev.sangwoo.celestialfall.client.vfx.FxToss;
import dev.sangwoo.celestialfall.stand.KingCrimsonRules;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.right;
import static dev.sangwoo.celestialfall.client.stand.StandPunchFx.up;

/**
 * The blood of King Crimson's R (2.235.0, user request: "배가 동그라미 모양으로 뚫려 그리고 출혈 … 이것도 출혈데미지가 있어"),
 * as Stone Free's severing has it (StoneSeverFx: the same blood, thrown and falling the same way): bursts of it where its
 * arm goes through them and comes out again ({@link #spray}, thrown by CrimsonPunchFx on the skill's own beats), drops that
 * fall and leave their marks on the floor, the hole dripping before and behind for as long as they bleed and spurting as
 * each second of it harms, the arm in them dripping, and the blood under one it holds up, spreading. Each drop is thrown
 * once and from there on is where its throw has it at this frame (FxToss: nothing is stepped).
 */
final class CrimsonBloodFx {
    private CrimsonBloodFx(){}
    static final FxTex.Palette BLOOD=DiamondBloodFx.BLOOD;
    static final double GRAVITY=DiamondBloodFx.GRAVITY;
    static final float SPLAT_STAYS=DiamondBloodFx.SPLAT_STAYS,SPLAT_FADES=DiamondBloodFx.SPLAT_FADES;
    /** Seconds: a burst of blood plays; a spurt's. */
    static final float SPLASH=.55f,SPURT=.4f;
    /** How often a hole drips (the chance of a drop each tick from each side of it): bleeding, and with the arm still in it; and the arm itself. */
    static final double DRIP=.5,HELD_DRIP=.34,ARM_DRIP=.3;
    /** Drops of a spurt from each side, and the most drops kept at once (the oldest go first). */
    static final int SPURT_DROPS=5,MOST=360;
    /** How far all of it is seen from, and how far a wound's drops are thrown from (blocks). */
    static final double FAR=96,DRIP_FAR=64;

    /** A drop: thrown at {@code born} (this client's ticks), it lands {@code lands} seconds on (NaN: never) at ({@code lx}, {@code lz}) and leaves its mark there. */
    record Drop(double born,FxToss toss,float lands,double half,double size,double floor,double lx,double lz,int seed){}
    /** A burst of it in the air: where, how big, and how long it plays. */
    record Splash(double born,Vec3d at,double half,float length,int seed){}
    private static final List<Drop> DROPS=new ArrayList<>();
    private static final List<Splash> SPLASHES=new ArrayList<>();
    /** For each one bleeding: since when (the server's tick), and the last second of it that spurted. */
    private static final Map<Integer,long[]> BEATS=new HashMap<>();
    private static Vec3d eye=Vec3d.ZERO;private static double clock;

    static void clear(){DROPS.clear();SPLASHES.clear();BEATS.clear();}

    private static void drop(double born,Vec3d from,Vec3d velocity,double half,double size,double floor,int seed){
        if(DROPS.size()>=MOST)DROPS.remove(0);
        // (it lies a hair over the floor at the least: thrown from under one, it lands where it is)
        var toss=FxToss.over(from,velocity,1.2,GRAVITY,Math.min(floor,from.y-.01),0,0);
        float lands=StoneSeverFx.lands(toss);double[] q=Float.isNaN(lands)?null:toss.at(lands+.001);
        DROPS.add(new Drop(born,toss,lands,half,size,Math.min(floor,from.y-.01),q==null?0:q[0],q==null?0:q[2],seed));
    }
    /**
     * Blood thrown out of {@code at} the way {@code go}: a burst {@code half} wide each way and {@code drops} drops,
     * {@code least} to {@code most} blocks a second fast, within {@code spread} of that way (1: 45 degrees), a little up.
     */
    static void spray(MinecraftClient mc,double born,Vec3d at,Vec3d go,double half,int drops,double least,double most,double spread,int seed){
        if(mc.world==null||at.squaredDistanceTo(mc.gameRenderer.getCamera().getPos())>FAR*FAR)return;
        if(half>0)SPLASHES.add(new Splash(born,at,half,SPLASH,seed));
        double floor=FxSolids.groundY(mc.world,at);Vec3d side=right(go),upv=up(go,side);
        if(side.lengthSquared()<1e-6){side=new Vec3d(1,0,0);upv=new Vec3d(0,0,1);}
        for(int i=0;i<drops;i++){
            int sd=seed+i*37;double ang=Ease.hash(sd)*Math.PI*2,off=Math.sqrt(Ease.hash(sd+1))*spread,sp=least+(most-least)*Math.pow(Ease.hash(sd+2),1.4);
            Vec3d d=go.add(side.multiply(Math.cos(ang)*off)).add(upv.multiply(Math.sin(ang)*off)).add(0,.22*Ease.hash(sd+3),0).normalize();
            drop(born+.6*Ease.hash(sd+4),at.add(d.multiply(.05+.1*Ease.hash(sd+5))),d.multiply(sp),.016+.016*Ease.hash(sd+6),.05+.08*Ease.hash(sd+7),floor,sd);
        }
    }

    /** Each tick: a hole drips, before them and behind, and spurts as each second of the bleeding harms; an arm still in them drips; what has faded is forgotten. */
    static void tick(MinecraftClient mc){
        if(mc.world==null){clear();return;}
        double now=StandRush.ticks;
        DROPS.removeIf(d->(now-d.born)/20>(Float.isNaN(d.lands)?3:d.lands+SPLAT_STAYS+SPLAT_FADES)+.1);
        SPLASHES.removeIf(b->(now-b.born)/20>b.length+.1);
        BEATS.keySet().removeIf(id->CrimsonWound.of(id)==null);
        if(mc.isPaused())return;
        Vec3d cam=mc.gameRenderer.getCamera().getPos();
        for(var w:CrimsonWound.all()){
            if(w.ended()||!(mc.world.getEntityById(w.id) instanceof LivingEntity e)||!e.isAlive()||e.isInvisible()||e.getPos().squaredDistanceTo(cam)>DRIP_FAR*DRIP_FAR)continue;
            double n=w.now(0);boolean held=w.bleedSince<=CrimsonWound.NONE,bleeding=w.bleeds(0);
            boolean spurt=false;
            if(!held){
                int beat=(int)Math.floor((Math.min(n,w.until)-w.bleedSince)/KingCrimsonRules.BLEED_EVERY);
                var told=BEATS.get(w.id);
                // (one first seen bleeding, or opened again: the seconds already gone by do not spurt)
                if(told==null||told[0]!=w.bleedSince){BEATS.put(w.id,told=new long[]{w.bleedSince,beat});}
                spurt=beat>told[1]&&beat>=1;told[1]=Math.max(told[1],beat);
            }
            var place=CrimsonWound.place(w,e,0);double big=Math.max(.6,w.big),r=CrimsonWound.RADIUS*big;
            Vec3d move=e.getPos().subtract(e.prevX,e.prevY,e.prevZ).multiply(20*.5),across=place[1].crossProduct(place[2]);
            double floor=FxSolids.groundY(mc.world,e.getPos().add(0,.3,0));
            int seed=(int)(StandRush.ticks*31)+w.id*1009;
            for(int k=0;k<2;k++){
                Vec3d out=place[1].multiply(k==0?1:-1),edge=place[0].add(out.multiply(CrimsonWoundFeature.FACE*big+.015));int sd=seed+k*17;
                if(Ease.hash(sd)<(bleeding?DRIP:held?HELD_DRIP:0)){
                    // (off the lower lip of it, each a part of the way through the tick)
                    double s=(Ease.hash(sd+1)-.5)*1.5;
                    Vec3d from=edge.add(place[2].multiply(r*Math.sqrt(Math.max(0,1-s*s*.8)))).add(across.multiply(r*s));
                    Vec3d go=out.multiply(.15+.55*Ease.hash(sd+2)).add((Ease.hash(sd+3)-.5)*.4,-.2,(Ease.hash(sd+4)-.5)*.4).add(move);
                    drop(StandRush.ticks+Ease.hash(sd+5),from,go,.014+.012*Ease.hash(sd+6),.035+.04*Ease.hash(sd+7),floor,sd);
                }
                if(spurt){
                    for(int i=0;i<SPURT_DROPS;i++){
                        int q=sd+101+i*13;double ang=Ease.hash(q)*Math.PI*2;
                        Vec3d d=out.add(across.multiply(Math.cos(ang)*.45)).add(place[2].multiply(Math.sin(ang)*.45)).add(0,.25,0).normalize();
                        drop(StandRush.ticks+.3*Ease.hash(q+1),edge,d.multiply(1.3+1.9*Ease.hash(q+2)).add(move),.016+.012*Ease.hash(q+3),.045+.045*Ease.hash(q+4),floor,q);
                    }
                    SPLASHES.add(new Splash(StandRush.ticks,edge.add(out.multiply(.1)),.24*big,SPURT,sd+77));
                }
            }
        }
        for(var e:CrimsonErase.all().values()){
            if(!e.in()||e.fist==null||e.fist.squaredDistanceTo(cam)>DRIP_FAR*DRIP_FAR)continue;
            int seed=(int)(StandRush.ticks*53)+e.seed;if(Ease.hash(seed)>=ARM_DRIP)continue;
            // (from the arm that sticks out of them, down to its fist)
            Vec3d from=e.shoulder==null?e.fist:e.fist.add(e.shoulder.subtract(e.fist).normalize().multiply(.24*Ease.hash(seed+1)));
            drop(StandRush.ticks+Ease.hash(seed+2),from.add(0,-.09,0),new Vec3d((Ease.hash(seed+3)-.5)*.3,-.15,(Ease.hash(seed+4)-.5)*.3),.014+.012*Ease.hash(seed+5),.04+.04*Ease.hash(seed+6),FxSolids.groundY(mc.world,from),seed);
        }
    }

    /** This frame's eye and clock; whether there is any of it to draw. */
    static boolean prepare(MinecraftClient mc,float tickDelta,Vec3d camera){
        eye=camera;clock=StandRush.ticks+MathHelper.clamp(tickDelta,0,1);
        return mc.world!=null&&(!DROPS.isEmpty()||!SPLASHES.isEmpty());
    }
    /** All of it that is in the air or on the floor (blended: it is matter, not light). */
    static void tex(FxTex.Mesh m){
        for(var b:SPLASHES){
            float life=(float)((clock-b.born)/20)/b.length;if(life<0||life>=1||m.light())continue;
            m.sprite(b.at,b.half,Ease.hash(b.seed)*6.3,Book.SPLATTER,life,Paint.matte(BLOOD,.95f*(1-Ease.smooth(life,.74f,1))).seed(b.seed));
        }
        for(var d:DROPS)drop(m,d);
        for(var e:CrimsonErase.all().values())pool(m,e);
    }
    /** A drop where its throw has it now, or the mark it left on the floor. */
    private static void drop(FxTex.Mesh m,Drop d){
        float age=(float)((clock-d.born)/20);if(age<0)return;
        if(Float.isNaN(d.lands)||age<d.lands){
            double[] q=d.toss.at(age);Vec3d p=new Vec3d(q[0],q[1],q[2]),vel=new Vec3d(q[3],q[4],q[5]);double vl=vel.length();
            if(vl<1e-3||p.squaredDistanceTo(eye)>FAR*FAR)return;
            Vec3d dir=vel.multiply(1/vl);
            if(!m.light())m.stretch(p.subtract(dir.multiply(Math.min(.26,vl*.032))),p,d.half,Shape.DROP,Paint.matte(BLOOD,.95f).seed(d.seed));
            else if(d.half>.02)m.stretch(p.subtract(dir.multiply(Math.min(.07,vl*.01))),p,d.half*.45,Shape.SPARK,Paint.light(BLOOD,.2f,1.15f).seed(d.seed));
            return;
        }
        if(m.light())return;
        float since=age-d.lands;if(since>SPLAT_STAYS+SPLAT_FADES)return;
        double size=d.size*(.35+.65*Ease.out(since,0,.08f)),turn=Ease.hash(d.seed+5)*6.3;
        lies(m,new Vec3d(d.lx,d.floor+.02+.0004*(d.seed&31),d.lz),size,turn,(d.seed&1)==0?Shape.SPLAT_B:Shape.SPLAT_A,.92f*(1-Ease.smooth(since,SPLAT_STAYS,SPLAT_STAYS+SPLAT_FADES)),Ease.smooth(since,.5f,3.5f),d.seed);
    }
    /** The blood under one it holds up: spreading for as long as its arm is in them, drying after, gone as its drops' marks are. */
    private static void pool(FxTex.Mesh m,CrimsonErase.Erase e){
        if(m.light()||Float.isNaN(e.stabbedAt))return;
        var world=MinecraftClient.getInstance().world;float u=e.since((float)(clock-StandRush.ticks))-e.stabbedAt;if(world==null||u<.35f)return;
        if(e.spot.squaredDistanceTo(eye)>FAR*FAR)return;
        float held=Float.isNaN(e.tornAt)?u:Math.min(u,e.tornAt-e.stabbedAt),left=Float.isNaN(e.tornAt)?0:u-(e.tornAt-e.stabbedAt);
        float a=.93f*Ease.smooth(u,.35f,.6f)*(1-Ease.smooth(left,3.2f,4.6f));if(a<=.004f)return;
        double ground=FxSolids.groundY(world,e.spot.add(0,.3,0));if(e.spot.y-ground>3)return;
        Vec3d front=Vec3d.fromPolar(0,e.yaw);
        for(int k=0;k<3;k++){
            int seed=e.seed+k*71;double size=(k==0?.5:.24)*(.12+.88*Ease.out(held-.12f*k,.3f,3.1f)),ang=Ease.hash(seed+3)*6.3,far=k==0?0:.3+.16*Ease.hash(seed+4);
            lies(m,new Vec3d(e.spot.x+front.x*.16+Math.cos(ang)*far,ground+.012+.002*k,e.spot.z+front.z*.16+Math.sin(ang)*far),size,Ease.hash(seed+5)*6.3,k==1?Shape.SPLAT_B:Shape.SPLAT_A,a,.6f*Ease.smooth(left,.5f,4),seed);
        }
    }
    private static void lies(FxTex.Mesh m,Vec3d c,double size,double turn,Shape shape,float alpha,float dry,int seed){
        Vec3d u=new Vec3d(Math.cos(turn),0,Math.sin(turn)).multiply(size),v=new Vec3d(-Math.sin(turn),0,Math.cos(turn)).multiply(size);
        m.plane(c,u,v,shape,Paint.matte(BLOOD,alpha).tint(DiamondBloodFx.dry(dry)).seed(seed));
    }
    /** For the checks: how many drops, marks among them, and bursts there are now. */
    static int[] count(){int marks=0;for(var d:DROPS)if(!Float.isNaN(d.lands)&&(clock-d.born)/20>=d.lands)marks++;return new int[]{DROPS.size(),marks,SPLASHES.size()};}
}
