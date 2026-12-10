package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.combat.MotionPose;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/**
 * A look at Crazy Diamond's T's whole-body splash and throw without the game (2.174.1; for whoever writes them, not a
 * check of them; as the samurai's KataPreviewDump): with the environment's BOTAND_CLIP_DUMP naming a folder, the body is
 * written there as points over each (splash.csv, throw.csv: a row every 1/120 s; the head, both arms' shoulder, elbow
 * and hand, both legs' hip, knee and foot, each as right, up and forward of the feet in blocks), in the columns
 * tools/samurai/preview_kata.py draws as stick figures (its knife and scabbard columns hold the main hand). Its pictures
 * are not game screens and are never sent as a check of the game. Without the variable it does nothing.
 */
class DiamondFlingPreviewDump {
    static double[] blocks(Vector3f m){Vec3d v=DiamondFling.world(m,Vec3d.ZERO,0);return new double[]{-v.x,v.y,v.z};}
    static double[][] points(MotionPose p){
        Vector3f neck=DiamondFling.neck(p),head=DiamondFling.torso(p).transform(new Vector3f(0,0,0)).add(neck).add(0,-7,0);
        return new double[][]{blocks(head),
            blocks(DiamondFling.torso(p).transform(new Vector3f(-5,2,0)).add(neck)),blocks(DiamondFling.arm(p,true,false)),blocks(DiamondFling.arm(p,true,true)),
            blocks(DiamondFling.torso(p).transform(new Vector3f(5,2,0)).add(neck)),blocks(DiamondFling.arm(p,false,false)),blocks(DiamondFling.arm(p,false,true)),
            blocks(new Vector3f(-1.9f+p.shift,12+p.bob,p.lean)),blocks(DiamondFling.leg(p,true,false)),blocks(DiamondFling.leg(p,true,true)),
            blocks(new Vector3f(1.9f+p.shift,12+p.bob,p.lean)),blocks(DiamondFling.leg(p,false,false)),blocks(DiamondFling.leg(p,false,true))};
    }
    interface Clip{MotionPose at(float t);}
    static void write(Path file,Clip c,float end,float release) throws Exception {
        try(var w=new PrintWriter(Files.newBufferedWriter(file))){
            w.println("t,yaw,pitch,roll,head,sR,eR,hR,sL,eL,hL,hipR,kR,fR,hipL,kL,fL,rod,heel,tip,mouth,end,blows="+release+",step=0,hold=0");
            for(double t=0;t<=end+1e-6;t+=1/120.0){
                MotionPose p=c.at((float)t);
                StringBuilder s=new StringBuilder(String.format(Locale.ROOT,"%.5f,0,0,0",t));
                double[][] q=points(p);
                for(double[] x:q)s.append(String.format(Locale.ROOT,",%.4f %.4f %.4f",x[0],x[1],x[2]));
                for(int i=0;i<5;i++)s.append(String.format(Locale.ROOT,",%.4f %.4f %.4f",q[3][0],q[3][1],q[3][2]));
                w.println(s);
            }
        }
    }

    /** Each part's turn in the model's space (the torso's own; an arm on the torso; a leg its own), as MotionRig lays them. */
    static org.joml.Quaternionf[] parts(MotionPose p){
        var t=DiamondFling.torso(p);
        return new org.joml.Quaternionf[]{t,new org.joml.Quaternionf(t).mul(DiamondFling.turn(p.joint[MotionPose.RIGHT_ARM])),
            new org.joml.Quaternionf(t).mul(DiamondFling.turn(p.joint[MotionPose.LEFT_ARM])),
            DiamondFling.turn(p.joint[MotionPose.RIGHT_LEG]),DiamondFling.turn(p.joint[MotionPose.LEFT_LEG])};
    }
    static double between(org.joml.Quaternionf a,org.joml.Quaternionf b){
        double d=Math.abs(a.x*b.x+a.y*b.y+a.z*b.z+a.w*b.w);return Math.toDegrees(2*Math.acos(Math.min(1,d)));
    }
    static void stats(PrintWriter w,String name,Clip c,float end,float step){
        double[] most=new double[9];float[] at=new float[9];MotionPose last=null;
        for(float t=0;t<=end+.3f;t+=step){
            MotionPose p=c.at(t);
            if(last!=null){
                var a=parts(last);var b=parts(p);
                for(int i=0;i<5;i++){double d=between(a[i],b[i]);if(d>most[i]){most[i]=d;at[i]=t;}}
                double[] e={Math.abs(p.elbow[0]-last.elbow[0]),Math.abs(p.elbow[1]-last.elbow[1]),Math.abs(p.knee[0]-last.knee[0]),Math.abs(p.knee[1]-last.knee[1])};
                for(int i=0;i<4;i++)if(e[i]>most[5+i]){most[5+i]=e[i];at[5+i]=t;}
            }
            last=p;
        }
        String[] n={"body","rArm","lArm","rLeg","lLeg","rElbow","lElbow","rKnee","lKnee"};
        StringBuilder s=new StringBuilder(name);
        for(int i=0;i<9;i++)s.append(String.format(Locale.ROOT,"  %s %.1f@%.3f",n[i],most[i],at[i]));
        w.println(s);
    }
    @Test void dump() throws Exception {
        String out=System.getenv("BOTAND_CLIP_DUMP");
        if(out==null||out.isBlank())return;
        Path dir=Path.of(out);Files.createDirectories(dir);
        write(dir.resolve("hit_1.csv"),t->DiamondFling.splash(t,Float.NaN,true),DiamondFling.SPLASH.end(),DiamondFling.SPLASH_RELEASE);
        write(dir.resolve("hit_2.csv"),t->DiamondFling.throwing(t,Float.NaN,true),DiamondFling.THROW.end(),DiamondFling.THROW_RELEASE);
        try(var w=new PrintWriter(Files.newBufferedWriter(dir.resolve("stats.txt")))){
            for(float step:new float[]{1/60f,1/960f}){
                w.println("step "+step);
                for(float stopped:new float[]{Float.NaN,.04f,.09f,.13f,.165f,.2f,.31f,.5f}){
                    final float st=stopped;
                    stats(w,"splash "+stopped,t->DiamondFling.splash(t,st,true),DiamondFling.SPLASH.end(),step);
                }
                for(float stopped:new float[]{Float.NaN,.03f,.1f,.15f,.2f,.26f,.3f,.34f}){
                    final float st=stopped;
                    stats(w,"throw "+stopped,t->DiamondFling.throwing(t,st,true),DiamondFling.THROW.end(),step);
                }
            }
        }
        try(var w=new PrintWriter(Files.newBufferedWriter(dir.resolve("turns.txt")))){
            for(int k=0;k<2;k++){
                Clip c=k==0?t->DiamondFling.splash(t,Float.NaN,true):t->DiamondFling.throwing(t,Float.NaN,true);
                float end=k==0?DiamondFling.SPLASH.end():DiamondFling.THROW.end();MotionPose last=null;
                w.println(k==0?"splash  t body rArm lArm rLeg lLeg rElb lElb rKnee lKnee handSpeed":"throw");
                Vec3d lh=null;
                for(float t=0;t<=end+1e-4f;t+=1/60f){
                    MotionPose p=c.at(t);Vec3d h=DiamondFling.hand(p,true,Vec3d.ZERO,0);
                    if(last!=null){
                        var a=parts(last);var b=parts(p);StringBuilder s=new StringBuilder(String.format(Locale.ROOT,"%.3f",t));
                        for(int i=0;i<5;i++)s.append(String.format(Locale.ROOT," %5.1f",between(a[i],b[i])));
                        s.append(String.format(Locale.ROOT," %5.1f %5.1f %5.1f %5.1f %5.1f",p.elbow[0]-last.elbow[0],p.elbow[1]-last.elbow[1],p.knee[0]-last.knee[0],p.knee[1]-last.knee[1],h.distanceTo(lh)*60));
                        w.println(s);
                    }
                    last=p;lh=h;
                }
            }
        }
        // the main hand's way (world blocks, facing +z) and speed, every 1/240 s
        try(var w=new PrintWriter(Files.newBufferedWriter(dir.resolve("hands.txt")))){
            for(int k=0;k<2;k++){
                Clip c=k==0?t->DiamondFling.splash(t,Float.NaN,true):t->DiamondFling.throwing(t,Float.NaN,true);
                float end=k==0?DiamondFling.SPLASH.end():DiamondFling.THROW.end();Vec3d last=null;
                w.println(k==0?"splash":"throw");
                for(float t=0;t<=end;t+=1/240f){
                    Vec3d h=DiamondFling.hand(c.at(t),true,Vec3d.ZERO,0);
                    double v=last==null?0:h.distanceTo(last)*240;last=h;
                    w.println(String.format(Locale.ROOT,"%.4f %.3f %.3f %.3f %.2f",t,h.x,h.y,h.z,v));
                }
            }
        }
    }
}
