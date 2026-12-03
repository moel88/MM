package dev.sangwoo.celestialfall.client.stand;

import dev.sangwoo.celestialfall.client.engine.EngineClient;
import dev.sangwoo.celestialfall.engine.CastPrediction;
import dev.sangwoo.celestialfall.engine.Prediction;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;

/**
 * (2.160.0) Gold Experience's skills on the combat engine, as its user's client predicts them: what holds the local
 * player (the server's GoldExperienceAttack.other and each skill's own may: the overdrive punch, the healing, the
 * beatdown's glow and opening punch, the life punch, the tree's hold, the rush), the rule its records' clocks keep for
 * what the server decides (a moment the server tells of, on a cast drawn here ahead of the server's word, is taken as
 * the word comes, not back in the past), and what the checks read.
 * <p>
 * Each skill (GoldPunch R, GoldHeal Y, GoldBeatdown G, GoldLife T, GoldTree H, StandRush E) begins here as its key goes
 * down if this client judges it may (its CastPrediction: the cooldown's edge left to the server), its press going in
 * the engine's input; the server's word binds to it ({@code began}), one it never drew is drawn from the word
 * ({@code took}), one refused or never begun there stops ({@code undo}). A server without the engine's input is asked
 * through the old packets, as before.
 */
public final class GoldCasts {
    private GoldCasts(){}

    /** Whether one of the local player's Gold Experience skills holds them now as far as this client knows: their punches and the others wait (the server's GoldExperienceAttack.other, and each skill's may). */
    public static boolean busy(){
        return GoldPunch.localPunching()||GoldHeal.localActive()||GoldBeatdown.localOpening()||GoldLife.localPunching()||GoldTree.localHolding()||StandRush.localRushing();
    }
    /** Whether the local player is free for one of its skills as far as the engine and this client know (the key's own combatInput besides). */
    public static boolean free(){return EngineClient.free()&&!busy();}
    /** A cooldown's ready tick for CastPrediction.press: MIN_VALUE when none is known (0) or it is past. */
    static long ready(long ready){return ready<=0?Long.MIN_VALUE:ready;}
    /**
     * When a moment the server told of ({@code serverNow-start} ticks into the cast there) is on the clock of a cast
     * whose clock now reads {@code age} seconds: a cast drawn here ({@code here}) runs ahead of the server's word by the
     * round trip, so the moment is now (its effects begin as the word comes, not partway); one drawn from the word as
     * it was told (as before).
     */
    static float when(boolean here,long serverNow,long start,float age){
        float told=(serverNow-start)/20f;
        return here?Math.max(told,age):told;
    }
    /** For the checks: the local player's Gold Experience skills as predicted here ("skill=predicted/bound(age)", each), with their predictions' counters (EngineClient.castDescribe has every one). */
    public static String describe(){
        var mc=MinecraftClient.getInstance();if(mc.player==null)return "none";
        UUID id=mc.player.getUuid();
        return String.format(Locale.ROOT,"rush=%s over=%s heal=%s beat=%s life=%s tree=%s busy=%b",
            StandRush.goldDescribe(id),GoldPunch.predictedDescribe(id),GoldHeal.predictedDescribe(id),GoldBeatdown.predictedDescribe(id),GoldLife.predictedDescribe(id),GoldTree.predictedDescribe(id),busy());
    }
    /** For the checks: a prediction's counters "acked/undone/adopted last". */
    static String counters(CastPrediction c){return String.format(Locale.ROOT,"%d/%d/%d %s",c.acked,c.undone,c.adopted,c.last);}
    /** Whether a press did begin the cast here. */
    static boolean started(int did){return did==Prediction.STARTED;}
    /**
     * Whether the server takes Gold Experience's R, Y, G, T and H through the engine's input (one of 2.160.0's: it says
     * so, GoldExperienceOverdrive.ENGINE). A server before it (one of the engine's, 2.157.0 to 2.159.0, takes them only
     * through their old packets) is asked through those as before, nothing predicted here. (The rush E went through the
     * engine's input since 2.159.0: StandRush asks EngineClient.canEngine.)
     */
    public static boolean engine(){
        return EngineClient.canEngine()&&net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.canSend(dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive.ENGINE);
    }
    /**
     * The first one in the way {@code yaw} on this client (GoldExperienceRules.overLane: the overdrive's, the mend's
     * and the life punch's lane), the nearest to their near side, in sight; or null: what the server judges where its
     * presser saw them (stand.GoldRewind). {@code mend}: the hand's (anyone alive but a tree), else a blow's.
     */
    static net.minecraft.entity.LivingEntity first(MinecraftClient mc,float yaw,boolean mend){
        var user=mc.player;if(user==null||mc.world==null)return null;
        var at=user.getPos();var f=net.minecraft.util.math.Vec3d.fromPolar(0,yaw);var right=new net.minecraft.util.math.Vec3d(-f.z,0,f.x);
        net.minecraft.entity.LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:mc.world.getEntitiesByClass(net.minecraft.entity.LivingEntity.class,new net.minecraft.util.math.Box(at,at).expand(dev.sangwoo.celestialfall.stand.StarPlatinumRules.REACH_BIG+2),e->
            e!=user&&e.isAlive()&&!e.isSpectator()&&e.canHit()&&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity)&&!(mend&&e instanceof dev.sangwoo.celestialfall.stand.GoldTreeEntity))){
            var d=e.getPos().subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!dev.sangwoo.celestialfall.stand.GoldExperienceRules.overLane(ahead,d.dotProduct(right),d.y,half)||!user.canSee(e))continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** How far ahead (blocks along {@code yaw}) the first one in the way stands on this client, to the near side of their body, or NaN (what the server tells as the skill begins). */
    static float aim(MinecraftClient mc,float yaw,boolean mend){
        var e=first(mc,yaw,mend);if(e==null||mc.player==null)return Float.NaN;
        return (float)(e.getPos().subtract(mc.player.getPos()).dotProduct(net.minecraft.util.math.Vec3d.fromPolar(0,yaw))-e.getWidth()*.5);
    }
}
