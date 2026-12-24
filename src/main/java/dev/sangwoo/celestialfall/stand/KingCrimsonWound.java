package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.map.MapGate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * What King Crimson's arm leaves in whom it goes through, on the server (2.235.0, user request: "배가 동그라미 모양으로 뚫려
 * 그리고 출혈 … 이것도 출혈데미지가 있어"; KingCrimsonRules has all of it and the numbers): a round hole through their belly
 * and a bleed.
 * <p>
 * The tap's punch opens both at once ({@link #open}). The hold's arm opens the hole as it goes through them ({@link
 * #pierce}) and stays in it; they begin to bleed as it is torn out ({@link #tear}). They bleed {@code each} every
 * BLEED_EVERY ticks, BLEED_TICKS times ({@link #BLEED}: a harm neither guard nor armour stops, dealt in the name of who
 * opened it, quiet, with no knockback), and as the last of it is dealt the hole is gone, with nothing to be seen of its
 * going (the user on a part Stone Free cut off coming back: "그냥 아무 효과도 없이 생기라고"). A tick of it is no blow, as
 * Stone Free's bleed's is none ({@link #dripping}: it counts for no hit count, cuts nothing short that they are doing and
 * does not stop their step, the game's no_impact tag). Opened again while it bleeds, all of it starts over (it does not
 * stack; a bleed of Stone Free's runs beside it). Sewn (Stone Free's Y held, "출혈도 즉시 멎게"), it is over at once, the hole
 * drawn shut with it ({@link #staunch}). It ends with their death or their leaving. It keeps them from nothing: they walk
 * and fight with it.
 */
public final class KingCrimsonWound {
    /** The hole in whom, and their bleed, for every client near them. */
    public static final Identifier STATE=CelestialFall.id("king_crimson_wound_v2");
    /** The state's kinds: told again; just opened (the tap: bleeding from now); an arm just through them, and in them; that arm just torn out (bleeding from now); sewn shut; over. */
    public static final int TOLD=0,OPENED=1,PIERCED=2,TORN=3,STAUNCHED=4,ENDED=5;
    /** The bleed's harm (bypasses_shield, bypasses_armor, no_impact). */
    public static final RegistryKey<DamageType> BLEED=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("king_crimson_bleed"));
    public static final long NEVER=Long.MIN_VALUE/4;
    /** An arm that never came to be torn out (whoever's it was is gone) leaves the hole no longer than this (ticks). */
    static final int LOST=HELD_TICKS+40;
    private static final class Wound {
        final LivingEntity entity;final ServerWorld world;
        /** When the hole was opened, since when they bleed and until when (NEVER: not yet), and what each tick of it deals. */
        long since=NEVER,bleedSince=NEVER,until=NEVER;float each;
        /** Whose stand opened it (the bleed is dealt in their name), and the way its arm went. */
        UUID by;float yaw;
        /** (2.240.0) Whether it is through the back, up where the Epitaph's brand lies, and not through the belly. */
        boolean back;
        Wound(LivingEntity e){entity=e;world=(ServerWorld)e.getWorld();}
        boolean bleeding(long now){return bleedSince!=NEVER&&now<=until;}
    }
    private static final Map<UUID,Wound> WOUNDS=new HashMap<>();
    private static boolean dripping;
    private KingCrimsonWound(){}

    public static void initialize(){
        ServerTickEvents.END_SERVER_TICK.register(KingCrimsonWound::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server->WOUNDS.clear());
    }
    private static Wound of(LivingEntity e){
        if(WOUNDS.isEmpty()||e==null)return null;
        var w=WOUNDS.get(e.getUuid());return w==null||w.entity!=e?null:w;
    }
    /** Whether {@code e} has a hole through it now. */
    public static boolean holed(LivingEntity e){return of(e)!=null;}
    /** Whether {@code e} bleeds from it now. */
    public static boolean bleeding(LivingEntity e){var w=of(e);return w!=null&&w.bleeding(w.world.getTime());}
    /** Whether a tick of this bleed is being dealt now: it is no blow (LivingCombatMixin, as StoneFreeSever.dripping). */
    public static boolean dripping(){return dripping;}

    /** A wound new or begun again on {@code e} (null: none can be). */
    private static Wound wound(LivingEntity e,ServerPlayerEntity by,float yaw,boolean back,long now){
        if(!(e.getWorld() instanceof ServerWorld world)||!e.isAlive())return null;
        var w=WOUNDS.get(e.getUuid());
        if(w==null||w.entity!=e||w.world!=world){w=new Wound(e);WOUNDS.put(e.getUuid(),w);}
        w.since=now;w.bleedSince=w.until=NEVER;w.each=0;w.by=by==null?null:by.getUuid();w.yaw=yaw;w.back=back;
        return w;
    }
    private static void bleedFrom(Wound w,long now,float each){w.bleedSince=now;w.until=now+BLEED_LENGTH;w.each=each;}
    /** {@code by}'s stand has punched through {@code e} the way {@code yaw}: the hole is open and they bleed {@code each} a time from now. */
    public static void open(LivingEntity e,ServerPlayerEntity by,float yaw,float each){
        long now=e.getWorld().getTime();var w=wound(e,by,yaw,false,now);if(w==null)return;
        bleedFrom(w,now,each);tell(w,OPENED,now);
    }
    /** {@code by}'s stand's arm has gone through {@code e} the way {@code yaw} and stays there: the hole is open, its arm in it; {@code back}: through the brand on their back (2.240.0), not through the belly. */
    public static void pierce(LivingEntity e,ServerPlayerEntity by,float yaw,boolean back){
        long now=e.getWorld().getTime();var w=wound(e,by,yaw,back,now);if(w!=null)tell(w,PIERCED,now);
    }
    /** That arm is torn out of {@code e}: they bleed {@code each} a time from now (the hole as old as it is; one that was not there is opened now, {@code back} as above). */
    public static void tear(LivingEntity e,ServerPlayerEntity by,float yaw,float each,boolean back){
        long now=e.getWorld().getTime();var w=of(e);
        if(w==null||w.since==NEVER||w.bleedSince!=NEVER)w=wound(e,by,yaw,back,now);
        if(w==null)return;
        w.by=by==null?null:by.getUuid();w.yaw=yaw;
        bleedFrom(w,now,each);tell(w,TORN,now);
    }
    /** The wound is sewn shut now (Stone Free's Y held, as its last stitch is drawn tight), unless an arm is still in it. */
    public static void staunch(LivingEntity e){
        var w=of(e);if(w==null||w.bleedSince==NEVER)return;
        long now=w.world.getTime();WOUNDS.remove(e.getUuid());
        w.since=w.bleedSince=w.until=NEVER;tell(w,STAUNCHED,now);
    }
    /** The wound is gone at once (a training dummy made whole again): closed, and no more blood of it. */
    public static void close(LivingEntity e){var w=of(e);if(w!=null)end(e.getUuid(),w,w.world.getTime());}
    private static void tick(MinecraftServer server){
        if(WOUNDS.isEmpty())return;
        for(var entry:new ArrayList<>(WOUNDS.entrySet())){
            var w=entry.getValue();var e=w.entity;long now=w.world.getTime();
            if(e.isRemoved()||!e.isAlive()||e.getWorld()!=w.world||!MapGate.enabled(w.world)){end(entry.getKey(),w,now);continue;}
            // (2.245.0) a hole G left deals nothing more: what G deals is dealt by then (KingCrimsonFate)
            if(w.each>0&&w.bleeding(now)&&bleeds(now-w.bleedSince)){
                bleed(server,w);
                // (dealt their death, or sewn or opened anew by what it set off)
                if(!e.isAlive()||e.isRemoved()){end(entry.getKey(),w,now);continue;}
                if(WOUNDS.get(entry.getKey())!=w)continue;
            }
            if(w.bleedSince!=NEVER?now>=w.until:now>=w.since+LOST){end(entry.getKey(),w,now);continue;}
            // (told again each second: whoever came near since sees them as they are)
            if((now+e.getId())%20==0)tell(w,TOLD,now);
        }
    }
    private static void end(UUID id,Wound w,long now){
        WOUNDS.remove(id,w);w.since=w.bleedSince=w.until=NEVER;tell(w,ENDED,now);
    }
    /** A tick of the bleed, in the name of whose stand opened it (if they are still here), quiet and with no knockback, and no blow ({@link #dripping}). */
    private static void bleed(MinecraftServer server,Wound w){
        var e=w.entity;var by=owner(server,w);
        var type=w.world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(BLEED);
        var source=by==null?new DamageSource(type):new DamageSource(type,by);
        // (it neither waits out the moment after another blow nor leaves one of its own behind it)
        int regen=e.timeUntilRegen;e.timeUntilRegen=0;
        boolean was=dripping,dealt;dripping=true;
        try{dealt=CombatManager.damageQuietly(e,source,w.each);}finally{dripping=was;}
        e.timeUntilRegen=regen;
        // (its number comes without the streak of blood a hit's has, as Stone Free's bleed's does)
        if(dealt&&by!=null)KingCrimsonPunch.feedback(by,e,w.each,w.yaw,false);
    }
    private static ServerPlayerEntity owner(MinecraftServer server,Wound w){
        var by=w.by==null?null:server.getPlayerManager().getPlayer(w.by);
        return by==null||by.getServerWorld()!=w.world||by.isRemoved()?null:by;
    }
    /** Tells every player near {@code w}'s one (and them) of the wound as it stands and what happened ({@code kind}), with the way the arm went and whose it was (their entity's id; -1: gone). */
    private static void tell(Wound w,int kind,long now){
        var e=w.entity;var world=w.world;var by=owner(world.getServer(),w);
        for(var viewer:world.getPlayers()){
            if(viewer!=e&&viewer.squaredDistanceTo(e)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,STATE))continue;
            var b=PacketByteBufs.create();
            b.writeByte(kind);b.writeIdentifier(world.getRegistryKey().getValue());b.writeInt(e.getId());b.writeLong(now);
            b.writeLong(w.since);b.writeLong(w.bleedSince);b.writeLong(w.until);
            b.writeFloat(w.yaw);b.writeInt(by==null?-1:by.getId());b.writeBoolean(w.back);
            ServerPlayNetworking.send(viewer,STATE,b);
        }
    }
    /** The wound in {@code e}, for the checks: {opened, bleeding since, until}, or null (none). */
    public static long[] state(LivingEntity e){var w=of(e);return w==null?null:new long[]{w.since,w.bleedSince,w.until};}
}
