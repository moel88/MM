package dev.sangwoo.celestialfall.client.kageno;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.client.CinematicDirector;
import dev.sangwoo.celestialfall.client.MapClient;
import dev.sangwoo.celestialfall.client.StandClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Cutscene shots (H) and the gameplay camera shake of the Kageno skills. */
public final class KagenoCamera {
    private KagenoCamera(){}
    /**
     * One camera sample, relative to the cast origin and facing: eye and look target as
     * (forward, up, right) in blocks, roll in degrees, vertical FOV in degrees.
     */
    public record Shot(double eyeFw,double eyeUp,double eyeRt,double lookFw,double lookUp,double lookRt,float roll,float fov){
        public static Shot lerp(Shot a,Shot b,double t){
            return new Shot(l(a.eyeFw,b.eyeFw,t),l(a.eyeUp,b.eyeUp,t),l(a.eyeRt,b.eyeRt,t),l(a.lookFw,b.lookFw,t),l(a.lookUp,b.lookUp,t),l(a.lookRt,b.lookRt,t),(float)l(a.roll,b.roll,t),(float)l(a.fov,b.fov,t));
        }
        private static double l(double a,double b,double t){return a+(b-a)*t;}
    }
    private static Shot shot(StandClient.Cast c,float delta){var s=KagenoSkills.of(c.skill());return s==null?null:s.shot(c.age(delta)/20f);}
    /** H: while the camera looks up (launch, sky), Minecraft's square sun would sit in the frame near the hero; it stays out of those shots. */
    public static boolean hideSun(float delta){
        var c=StandClient.cinematic();if(c==null||c.skill()!=dev.sangwoo.celestialfall.stand.KagenoRules.H)return false;
        float t=c.age(delta)/20f;return t<HighestSkill.SHOT2||t>=HighestSkill.SHOT3&&t<HighestSkill.STREET;
    }
    public static float blend(StandClient.Cast c,float delta){var s=KagenoSkills.of(c.skill());return s==null?0:s.shotBlend(c.age(delta)/20f);}
    public static double fov(StandClient.Cast c,float delta){var s=shot(c,delta);return s==null?70:s.fov();}
    public static CinematicDirector.Pose pose(StandClient.Cast c,float delta){
        var s=shot(c,delta);var mc=MinecraftClient.getInstance();
        if(s==null){var p=mc.gameRenderer.getCamera();return new CinematicDirector.Pose(p.getPos(),p.getYaw(),p.getPitch(),0);}
        Vec3d f=Vec3d.fromPolar(0,c.yaw()),right=new Vec3d(-f.z,0,f.x);
        Vec3d eye=c.origin().add(f.multiply(s.eyeFw())).add(0,s.eyeUp(),0).add(right.multiply(s.eyeRt()));
        Vec3d look=c.origin().add(f.multiply(s.lookFw())).add(0,s.lookUp(),0).add(right.multiply(s.lookRt()));
        Vec3d d=look.subtract(eye).normalize();
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z)),pitch=(float)-Math.toDegrees(Math.asin(Math.max(-1,Math.min(1,d.y))));
        return new CinematicDirector.Pose(eye,yaw,pitch,s.roll());
    }
    /** Hands the last cutscene orientation to the orbit camera when the cutscene cuts back. */
    public static void handoff(StandClient.Cast c){
        var s=KagenoSkills.of(c.skill());if(s==null)return;var shot=s.shot(4.95f);if(shot==null)return;
        Vec3d f=Vec3d.fromPolar(0,c.yaw()),right=new Vec3d(-f.z,0,f.x);
        Vec3d d=f.multiply(shot.lookFw()-shot.eyeFw()).add(right.multiply(shot.lookRt()-shot.eyeRt()));if(d.lengthSquared()<1e-6)return;
        dev.sangwoo.celestialfall.client.BotandCamera.STATE.yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        dev.sangwoo.celestialfall.client.BotandCamera.STATE.pitch=10;
    }
    /** Post-process pulse for the anime shader (0 = none). */
    public static float pulse(int skill,float age){var s=KagenoSkills.of(skill);return s==null?0:s.pulse(age/20f);}
    /** Gameplay-camera shake for the local viewer: {yaw, pitch, roll} degrees. */
    public static float[] shake(float delta){
        var mc=MinecraftClient.getInstance();if(mc.world==null||mc.player==null||!MapClient.enabled()||StandClient.cinematic()!=null)return null;
        float amount=0;float time=mc.world.getTime()+delta;float[] kick=null;
        var all=new java.util.ArrayList<>(StandClient.CASTS.values());
        // Lee So-sang's sword's hits (2.77.0) shake the camera as the casts do
        all.addAll(dev.sangwoo.celestialfall.client.isosang.IsosangClient.SWINGS.values());
        // (2.112.0) and X Chara's G's blows
        all.addAll(dev.sangwoo.celestialfall.client.xchara.XCharaClient.CASTS.values());
        // (2.143.0) and the samurai's G
        all.addAll(dev.sangwoo.celestialfall.client.samurai.SamuraiClient.CASTS.values());
        all.addAll(dev.sangwoo.celestialfall.client.xchara.CloneClient.CASTS.values());
        // (2.114.0) and their knife's hits
        all.addAll(dev.sangwoo.celestialfall.client.xchara.KnifeClient.SWINGS.values());
        // (2.133.0) and their delete slash as it goes (from where its front is)
        all.addAll(dev.sangwoo.celestialfall.client.xchara.EraseClient.CASTS.values());
        for(var c:all){
            var s=KagenoSkills.of(c.skill());if(s==null)continue;
            // Distance from the cast spot or from the caster, whichever is nearer (T held's caster ends 30 blocks away).
            var caster=mc.world.getPlayerByUuid(c.caster());
            double dist=Math.min(c.origin().distanceTo(mc.player.getPos()),caster==null?1e9:caster.getPos().distanceTo(mc.player.getPos()));
            // (2.81.1) or from Lee So-sang's R's sword, which may stand some 24 blocks out toward the foe in the crosshair
            var sword=dev.sangwoo.celestialfall.client.isosang.IsosangClient.sweepPivot(c.id());if(sword!=null)dist=Math.min(dist,sword.distanceTo(mc.player.getPos()));
            // (2.95.0) or from where H's basic attack's swords come down, up to 30 blocks off
            var rain=dev.sangwoo.celestialfall.client.isosang.IsosangClient.volleyPoint(c.id());if(rain!=null)dist=Math.min(dist,rain.distanceTo(mc.player.getPos()));
            // (2.133.0) or from where X Chara's delete slash's front is, up to 40 blocks off
            var erase=dev.sangwoo.celestialfall.client.xchara.EraseClient.front(c.id(),delta);if(erase!=null)dist=Math.min(dist,erase.distanceTo(mc.player.getPos()));
            float reach=(float)Math.max(0,1-dist/40);
            var k=s.kick(c,c.age(delta)/20f);
            if(k!=null&&reach>0){if(kick==null)kick=new float[3];for(int i=0;i<3;i++)kick[i]+=k[i]*reach;}
            float v=s.shake(c,c.age(delta)/20f);if(v<=0)continue;
            amount=Math.max(amount,v*reach);
        }
        // (2.170.1) and Crazy Diamond's rush's fists as they land on someone
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.DiamondRushHits.shake(delta));
        // (2.171.0) and its R as it lands, and as whom it struck is set down where they were struck
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.DiamondPunch.shake(delta));
        // (2.182.0) and its H as the ground breaks, as it is mended, and as whom it threw strike the ground
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.DiamondBreak.shake(delta));
        // (2.204.0) and Stone Free's strong punch as it lands on someone
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.StonePunch.shake(delta));
        // (2.205.0) Stone Free's T: its thread catching, and the cut
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.StoneSever.shake(delta));
        // (2.208.0) and its H: the net drawn tight and squeezed
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.StoneLasso.shake(delta));
        // (2.210.0) Stone Free's H: a jolt as a blow slides along the strip, and its giving back
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.StoneMobius.shake(delta));
        // (2.235.0) King Crimson's R: its fist through someone, and held its arm through them, driven in and torn out
        amount=Math.max(amount,Math.max(dev.sangwoo.celestialfall.client.stand.CrimsonPunch.shake(delta),dev.sangwoo.celestialfall.client.stand.CrimsonErase.shake(delta)));
        // (2.241.0) and its E: each heavy blow as it lands on someone
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.shake(delta));
        // (2.242.0) and its T: a blow caught, its hand coming down on whoever struck, their body on the ground
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.CrimsonCounter.shake(delta));
        // (2.237.0) and its Y, for its user alone: the world bursting into space, and whole again
        amount=Math.max(amount,dev.sangwoo.celestialfall.client.stand.CrimsonRush.shake(delta));
        if(amount<=0&&kick==null)return null;float strength=(float)CelestialFall.CONFIG.screenShakeStrength;amount*=strength;
        float[] out={amount*(float)(Math.sin(time*2.9)*.7+Math.sin(time*5.3)*.3),amount*(float)(Math.cos(time*3.7)*.7+Math.sin(time*6.1)*.3),amount*.35f*(float)Math.sin(time*4.4)};
        if(kick!=null)for(int i=0;i<3;i++)out[i]+=kick[i]*strength;
        return out;
    }
}
