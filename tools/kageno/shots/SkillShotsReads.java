package dev.sangwoo.botandshots;

import dev.sangwoo.celestialfall.client.BotandCamera;
import dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static org.lwjgl.glfw.GLFW.*;

/**
 * (2.239.0) "reads=FROM/TO": between those shot ticks the player is played as by one who reads what King Crimson's
 * Epitaph shows them (CrimsonEpitaph.blows): it steps out of the ground each blow to come passes over, stays near, turns
 * its camera after the nearest of those taken, and strikes back once a few have gone by and none is about to land. All of
 * it through the game's own keys, as a hand would press them. What became of each blow is logged (met it, or missed).
 * <p>
 * (2.240.0) "behind=N": from the shot tick N on it goes round behind the nearest of them instead, out of the way of what
 * is to come, and strikes the brand on its back as soon as a basic attack goes into it (KingCrimsonRules.strikesBack);
 * the camera is the game's own from then on (as "FREECAM"), and it stands still. It does not strike by R then.
 */
final class SkillShotsReads {
    interface Keys {void key(int key,boolean down);void click(boolean down);void free();}
    private final MinecraftClient mc=MinecraftClient.getInstance();private final Keys keys;private final StringBuilder log;
    /** The camera's way as the last tick had it and as this one has (NaN: it is not turned here). */
    private float was=Float.NaN,yaw=Float.NaN;
    private boolean w,a,s,d,clicked,punched;private int way=-1,kept,gone,rest,hold;private Vec3d start;private float health;
    private final java.util.Set<Long> landed=new java.util.HashSet<>();private int met,missed;
    /** The shot tick it goes behind them from (-1: it does not), and when it struck there (0: not yet). */
    private final int behind;private int struck;
    SkillShotsReads(Keys keys,StringBuilder log,int behind){this.keys=keys;this.log=log;this.behind=behind;}

    void stop(){press(-1,0);if(clicked){keys.click(false);clicked=false;}if(punched){keys.key(GLFW_KEY_R,false);punched=false;}was=yaw=Float.NaN;}
    String said(){return String.format(Locale.ROOT,"%d of the blows foretold met the player, %d missed",met,missed);}

    /** The camera between the ticks (every frame). */
    void camera(){if(!Float.isNaN(yaw))BotandCamera.STATE.yaw=was+MathHelper.wrapDegrees(yaw-was)*mc.getTickDelta();}

    private static final double PACE=.32;
    /** Whether {@code p} is on the ground {@code b} ({ticks until it lands, x, z, yaw, reach, wide}) passes over. */
    private static boolean on(double[] b,double x,double z){
        double dx=x-b[1],dz=z-b[2],r=Math.hypot(dx,dz),ax=-Math.sin(Math.toRadians(b[3])),az=Math.cos(Math.toRadians(b[3])),ahead=dx*ax+dz*az,side=Math.abs(dx*az-dz*ax);
        if(b[5]<=0)return ahead>-.6&&ahead<b[4]+.7&&side<1.15;
        return r<b[4]+.7&&(r<.9||Math.toDegrees(Math.acos(MathHelper.clamp(ahead/r,-1,1)))<=b[5]+12);
    }

    void tick(int age){
        var me=mc.player;if(me==null)return;Vec3d at=me.getPos();if(start==null){start=at;health=me.getHealth();}
        if(struck>0){if(clicked&&age>struck+1){keys.click(false);clicked=false;}return;}
        // whom it took, and all that is still to come of them
        var foes=new ArrayList<LivingEntity>();var blows=new ArrayList<double[]>();LivingEntity nearest=null;
        for(var e:mc.world.getEntities())if(e instanceof LivingEntity l&&l!=me&&l.isAlive()){
            boolean had=CrimsonEpitaph.foretold(l.getUuid(),0)!=null;var b=CrimsonEpitaph.blows(l.getUuid());if(!had&&b.isEmpty()&&l.squaredDistanceTo(me)>100)continue;
            if(!had&&!(l instanceof net.minecraft.entity.player.PlayerEntity))continue;
            foes.add(l);blows.addAll(b);if(nearest==null||l.squaredDistanceTo(me)<nearest.squaredDistanceTo(me))nearest=l;
            // (what became of it)
            for(var x:b)if(x[0]<=0&&landed.add(mc.world.getTime()/3*31+l.getId())){gone++;boolean hit=on(x,at.x,at.z);if(hit)met++;else missed++;
                log.append(String.format(Locale.ROOT,"  reads: a blow lands at %d: %s (I am %.1f from who struck, health %.1f)%n",age,hit?"on me":"missed",at.distanceTo(l.getPos()),me.getHealth()));}
        }
        if(nearest==null){press(-1,0);return;}
        // the camera after the nearest, a little ahead of where they are
        var next=CrimsonEpitaph.foretold(nearest.getUuid(),-8);Vec3d to=nearest.getPos();if(next!=null)to=to.lerp(new Vec3d(next[1],next[2],next[3]),.6);
        Vec3d off=to.subtract(at);if(Float.isNaN(yaw))yaw=BotandCamera.STATE.yaw;was=yaw;
        if(off.horizontalLengthSquared()>.6)yaw+=MathHelper.clamp(MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-off.x,off.z))-yaw)*.13f,-7,7);
        if(clicked){keys.click(false);clicked=false;}if(punched){keys.key(GLFW_KEY_R,false);punched=false;}
        // strike back once two have gone by and nothing lands for a while where it stands
        double far=nearest.getPos().subtract(at).horizontalLength();int soon=99;for(var b:blows)if(on(b,at.x,at.z))soon=Math.min(soon,(int)b[0]);
        if(hold>0){hold--;press(-1,0);return;}
        if(rest>0)rest--;
        boolean goes=behind>=0&&age>=behind;
        if(goes&&dev.sangwoo.celestialfall.stand.KingCrimsonRules.strikesBack(nearest.getX()-at.x,nearest.getY()-at.y,nearest.getZ()-at.z,nearest.getWidth()/2,nearest.getYaw(),yaw,-.35)){
            press(-1,0);keys.click(true);clicked=true;struck=age;was=yaw=Float.NaN;keys.free();
            log.append(String.format(Locale.ROOT,"  reads: strikes its back at %d, %.2f from it%n",age,far));return;
        }
        // (round it, not through it: a point on the way to its back, as far off as it goes round)
        Vec3d back=null;
        if(goes){
            double fx=-Math.sin(Math.toRadians(nearest.getYaw())),fz=Math.cos(Math.toRadians(nearest.getYaw())),rx=at.x-nearest.getX(),rz=at.z-nearest.getZ();
            double turn=Math.atan2(rx*-fz-rz*-fx,rx*-fx+rz*-fz),step=Math.min(Math.abs(turn),Math.toRadians(60))*-Math.signum(turn),r=Math.abs(turn)<Math.toRadians(40)?2.1:2.7,l=Math.max(.01,Math.hypot(rx,rz));
            double c=Math.cos(-step),s1=Math.sin(-step),nx=(rx*c-rz*s1)/l,nz=(rx*s1+rz*c)/l;
            back=nearest.getPos().add(nx*r,0,nz*r);
        }
        if(behind<0&&gone>=2&&rest==0&&soon>12&&far<2.9&&Math.abs(MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-(nearest.getX()-at.x),nearest.getZ()-at.z))-yaw))<30){
            keys.key(GLFW_KEY_R,true);punched=true;gone=0;rest=50;hold=12;press(-1,0);log.append("  reads: strikes back at ").append(age).append('\n');return;
        }
        // which way: out of every blow's ground by the time it lands, near them, not through them, not away from the place
        double best=1e9;int go=-1;
        for(int i=-1;i<8;i++){
            double r=Math.toRadians(yaw+i*45),ux=i<0?0:-Math.sin(r),uz=i<0?0:Math.cos(r),cost=i==way?0:.9;if(i<0)cost+=.2;
            for(var b:blows)if(b[0]>=0&&b[0]<=20){double n=Math.min(b[0],9)*PACE;if(on(b,at.x+ux*n,at.z+uz*n))cost+=40*(1-b[0]/28);}
            double ex=at.x+ux*PACE*6,ez=at.z+uz*PACE*6;
            if(back!=null){double n=Math.min(6*PACE,Math.hypot(back.x-at.x,back.z-at.z));cost+=Math.hypot(back.x-at.x-ux*n,back.z-at.z-uz*n)*6;ex=at.x+ux*n;ez=at.z+uz*n;}
            for(var e:foes){double q=Math.hypot(e.getX()-ex,e.getZ()-ez);cost+=e==nearest?back!=null?0:(behind<0&&gone>=2&&soon>12?Math.max(0,q-2.2)*2.2:Math.pow(q-3.1,2)*.5):0;if(q<1.3)cost+=(1.3-q)*8;}
            double out=Math.hypot(ex-start.x,ez-start.z);if(out>5)cost+=(out-5)*2;
            if(cost<best){best=cost;go=i;}
        }
        if(go!=way&&kept<3&&best>2)kept++;else{if(go!=way)kept=0;way=go;}
        press(way,0);
    }
    /** The keys for one of eight ways about the camera's (0 ahead, clockwise; -1 none). */
    private void press(int way,int none){
        boolean W=way==0||way==1||way==7,D=way==1||way==2||way==3,S=way==3||way==4||way==5,A=way==5||way==6||way==7;
        if(W!=w)keys.key(GLFW_KEY_W,w=W);if(A!=a)keys.key(GLFW_KEY_A,a=A);if(S!=s)keys.key(GLFW_KEY_S,s=S);if(D!=d)keys.key(GLFW_KEY_D,d=D);
    }
}
