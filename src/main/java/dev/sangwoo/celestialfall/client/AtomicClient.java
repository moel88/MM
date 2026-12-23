package dev.sangwoo.celestialfall.client;

import java.util.*;
import dev.sangwoo.celestialfall.*;
import dev.sangwoo.celestialfall.client.atomic.AtomicWorld;
import dev.sangwoo.celestialfall.client.kageno.AtomicPose;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;

/** Client side of G. The ordinary player camera is kept for the whole skill (no cutscene). */
public final class AtomicClient {
    public static final Map<UUID,Cast> CASTS=new LinkedHashMap<>();
    public static final class Cast {
        public final UUID id,caster;
        public final Identifier dimension;
        public final Vec3d origin;
        public final float yaw;
        public final long start;
        public final double radius;
        final CinematicSoundSequence audio;
        /** (2.160.0) The server's id of one drawn here ahead of its word (KagenoCastClient), once it told of it; null otherwise. */
        UUID server;
        Cast(UUID id,UUID caster,Identifier dimension,Vec3d origin,float yaw,long start,double radius) {
            this(id,caster,dimension,origin,yaw,start,radius,new CinematicSoundSequence(CinematicAudioPlan.ATOMIC));
        }
        private Cast(UUID id,UUID caster,Identifier dimension,Vec3d origin,float yaw,long start,double radius,CinematicSoundSequence audio) {
            this.id=id;this.caster=caster;this.dimension=dimension;this.origin=origin;this.yaw=yaw;this.start=start;
            this.radius=clamp(radius);this.audio=audio;
        }
        private static double clamp(double radius){return Math.max(8,Math.min(768,radius));}
        public float age(float delta) { var w=MinecraftClient.getInstance().world;return w==null?AtomicTimeline.END:Math.max(0,w.getTime()-start+delta); }
    }
    private AtomicClient() {}
    /** (2.160.0) The radius the server's last Atomic here was cast with (NaN until one is heard): a predicted one's. */
    private static double heardRadius=Double.NaN;
    /**
     * (2.160.0) The local player's Atomic drawn here at once as its key went down (KagenoCastClient, on the combat
     * engine): from where they stand, the way they face, now; the radius the server's last was cast with (this
     * client's config till one is heard: the server's own config may differ, and its word then sets it). Its id here.
     */
    static UUID predict(MinecraftClient mc,long now){
        var p=mc.player;UUID id=UUID.randomUUID();
        double radius=Double.isFinite(heardRadius)?heardRadius:CelestialFall.CONFIG.atomicVisualRadius;
        if(CASTS.size()>=4) { var oldest=CASTS.remove(CASTS.keySet().iterator().next());oldest.audio.stop(mc); }
        CASTS.put(id,new Cast(id,p.getUuid(),mc.world.getRegistryKey().getValue(),p.getPos(),p.getYaw(),now,radius));
        begun(mc,id,p.getUuid(),true);
        return id;
    }
    /**
     * An Atomic begins to be drawn; (2.238.0) time can be erased out of it (King Crimson's clone struck: engine/TimeSkips),
     * once the server tells of it ({@code here}: drawn here ahead of its word) and until it is over: the pillar's last
     * seconds are left, as on the server (AtomicManager.skip), its recording going on from there.
     */
    private static void begun(MinecraftClient mc,UUID id,UUID caster,boolean here){
        dev.sangwoo.celestialfall.client.engine.TimeSkips.motion(caster,AtomicTimeline.CAST_LOCK_END,()->{var c=CASTS.get(id);return c==null||here&&c.server==null?-1:(long)c.age(0);},n->{
            var c=CASTS.get(id);var on=new Cast(c.id,c.caster,c.dimension,c.origin,c.yaw,c.start-n,c.radius,c.audio);on.server=c.server;CASTS.put(id,on);
            if(mc.player!=null)on.audio.on(mc,(int)on.age(0),volume(mc,on));
        });
    }
    private static float volume(MinecraftClient mc,Cast s){return (float)(CelestialFall.CONFIG.effectVolume*Math.max(0,1-mc.player.getPos().distanceTo(s.origin)/1600));}
    /**
     * (2.160.0) The server's word of one drawn here (its id {@code server}, its radius): the one drawn here goes on as
     * it is (its id, the seed of its effects, its clock, its sound), answering to the server's id from now; its
     * radius made the server's if it was not. False if it is gone.
     */
    static boolean bind(UUID local,UUID server,double radius){
        var c=CASTS.get(local);if(c==null)return false;
        if(Math.abs(Cast.clamp(radius)-c.radius)>1e-6&&Double.isFinite(radius)){
            var again=new Cast(c.id,c.caster,c.dimension,c.origin,c.yaw,c.start,radius,c.audio);
            CASTS.put(local,again);c=again;AtomicWorld.forget(local);
        }
        c.server=server;return true;
    }
    /** (2.160.0) One drawn here that the server did not begin: taken back, its sound stopped. */
    static void unpredict(MinecraftClient mc,UUID local){var c=CASTS.remove(local);if(c!=null)c.audio.stop(mc);}
    public static void initialize() {
        ClientPlayNetworking.registerGlobalReceiver(CelestialFall.ATOMIC_PACKET,(mc,h,b,r)->{
            UUID id=b.readUuid(),caster=b.readUuid();Identifier dim=b.readIdentifier();
            Vec3d pos=new Vec3d(b.readDouble(),b.readDouble(),b.readDouble());float yaw=b.readFloat();long start=b.readLong();double radius=b.readDouble();
            mc.execute(()->{
                if(!MapClient.enabled()||mc.world==null || mc.player==null || !mc.world.getRegistryKey().getValue().equals(dim) || !Double.isFinite(radius))return;
                heardRadius=radius;
                // (2.160.0) the local player's own, drawn here ahead of this word: that one it is (this word again: still that one)
                for(var c:CASTS.values())if(id.equals(c.server))return;
                if(caster.equals(mc.player.getUuid())&&!CASTS.containsKey(id)&&KagenoCastClient.atomic(mc,id,start,radius))return;
                int age=(int)Math.max(0,mc.world.getTime()-start);
                if(age>=AtomicTimeline.END || CASTS.containsKey(id))return;
                // A fresh cast starts on arrival, so its one-frame flash is never lost to network delay.
                long begin=age<=3?mc.world.getTime():start;
                if(CASTS.size()>=4) { var oldest=CASTS.remove(CASTS.keySet().iterator().next());oldest.audio.stop(mc); }
                CASTS.put(id,new Cast(id,caster,dim,pos,yaw,begin,radius));
                begun(mc,id,caster,false);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(CelestialFall.ATOMIC_STOP_PACKET,(mc,h,b,r)->{
            UUID id=b.readUuid();mc.execute(()->{var removed=CASTS.remove(id);
                // (2.160.0) one drawn here answers to the server's id
                if(removed==null)for(var c:CASTS.values())if(id.equals(c.server)){removed=CASTS.remove(c.id);break;}
                if(removed!=null)removed.audio.stop(mc);});
        });
        ClientTickEvents.END_CLIENT_TICK.register(AtomicClient::tick);
        WorldRenderEvents.LAST.register(AtomicWorld::render);
        HudRenderCallback.EVENT.register(AtomicHud::render);
    }
    public static Cast nearest() {
        var mc=MinecraftClient.getInstance();if(!MapClient.enabled()||mc.world==null || mc.player==null)return null;
        return CASTS.values().stream().filter(s->s.dimension.equals(mc.world.getRegistryKey().getValue()))
            .min(Comparator.comparingDouble(s->mc.player.squaredDistanceTo(s.origin))).orElse(null);
    }
    /** G never takes the camera. */
    public static Cast cinematic(){return null;}
    public static Cast actor(UUID caster){return null;}
    /** The caster's body plays the G clip (real skin, armour and sword) until it settles back to idle. */
    public static Cast poseCast(UUID caster){
        if(!MapClient.enabled())return null;
        for(var cast:CASTS.values())if(cast.caster.equals(caster)&&cast.age(0)<AtomicPose.END*20)return cast;
        return null;
    }
    public static boolean locked(UUID caster){return MapClient.enabled()&&CASTS.values().stream().anyMatch(c->c.caster.equals(caster)&&AtomicTimeline.locked(c.age(0)));}
    /** A G column holds this player (the server's 75 % movement modifier has arrived). */
    public static boolean held(net.minecraft.entity.player.PlayerEntity p){
        var speed=p.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);
        return speed!=null&&speed.getModifier(AtomicTimeline.HIT_SLOW_ID)!=null;
    }
    public static void skip() {}
    public static float blend(float delta) { return 0; }
    public static float roll(float delta) { return 0; }
    public static double fov(double vanilla,float delta) { return vanilla; }
    public static CinematicDirector.Pose camera(Vec3d vanilla,float yaw,float pitch,float delta) { return null; }
    private static void tick(MinecraftClient mc) {
        if(!MapClient.enabled()||mc.world==null || mc.player==null) { clear(mc);return; }
        if(mc.isPaused())return;
        CASTS.values().removeIf(s->{
            boolean expired=!s.dimension.equals(mc.world.getRegistryKey().getValue()) || s.age(0)>=AtomicTimeline.END || mc.player.squaredDistanceTo(s.origin)>1700*1700;
            if(expired)s.audio.stop(mc);return expired;
        });
        for(Cast s:CASTS.values()) {
            int age=(int)s.age(0);
            boolean started=s.audio.tick(mc,age,volume(mc,s));
            if(started && age<=AtomicTimeline.AUDIO_START+2)mc.getMusicTracker().stop();
        }
    }
    public static void clear(MinecraftClient mc) {
        for(var s:CASTS.values())s.audio.stop(mc);
        CASTS.clear();heardRadius=Double.NaN;
    }
}
