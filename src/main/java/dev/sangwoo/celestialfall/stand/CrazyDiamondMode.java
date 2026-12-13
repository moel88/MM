package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.CutsceneGlow;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Crazy Diamond's Y, the restoration mode (2.172.0; CrazyDiamondRules has the user's words and the numbers): a state
 * their Y turns on and off, with the stand out. On, its rush heals whom it strikes instead of harming them and its R is
 * the heal punch, or, within the window after its strong punch's blow, the call that brings whom it struck back home;
 * its aura (and its user's) is yellow, not pink. Y has no cooldown (the user's word): it is heard at most once every
 * CrazyDiamondRules.MODE_RATE ticks, a double press's guard only.
 * <p>
 * Their client's Y goes in the engine's input (engine.Attacks.Skill) and the server decides: it keeps the answer on the
 * player as tracked data (a bit of the stand's byte, StandHolder.botand$isRestoring), so every client that sees the
 * player sees it change. It stays as the stand goes in and comes out (its aura shows it again); it goes off by itself
 * once its user cannot have it: dead, a spectator, asleep, off the map (or in their vanilla mode), or no longer Crazy
 * Diamond. A new body (a respawn, the next login) starts with it off. Y is not heard while its user can do nothing
 * ({@link #held}: incapacitated, held by another's skill or cutscene) nor while a skill of the stand's is under way whose
 * kind was set as it began (its rush, its R before its blow lands, the restore's call until they are home).
 */
public final class CrazyDiamondMode {
    /**
     * Said by a server that takes Crazy Diamond's Y (a receiver of nothing, as CrazyDiamondPunch.ENGINE): a client turns
     * the mode only with one that does.
     */
    public static final Identifier ENGINE=CelestialFall.id("crazy_diamond_y_v1");
    private static final Map<UUID,Integer> NEXT=new HashMap<>();
    private CrazyDiamondMode(){}
    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(server->{
            for(var p:server.getPlayerManager().getPlayerList())if(on(p)&&!may(p))((StandHolder)p).botand$setRestoring(false);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->NEXT.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->NEXT.clear());
    }
    /** Whether this player's restoration mode is on (on the server, or as a client was told). */
    public static boolean on(PlayerEntity p){return p instanceof StandHolder h&&h.botand$isRestoring();}
    /** What keeping it on takes: Crazy Diamond's player, alive and awake on the map (StandManager: not in their vanilla mode). */
    public static boolean may(PlayerEntity p){return StandManager.crazyDiamond(p)&&!p.isSleeping();}
    /** Whether their Y goes nowhere now: they can do nothing, or a skill of the stand's whose kind was set as it began is under way. */
    public static boolean held(ServerPlayerEntity p){
        return CombatManager.incapacitated(p)||CutsceneGlow.glowing(p)||StarPlatinumBeatdown.involved(p)||KagenoManager.frozen(p)
            ||dev.sangwoo.celestialfall.xchara.XCharaUltimate.involved(p)||StarPlatinumRush.rushing(p)||CrazyDiamondPunch.winding(p)||CrazyDiamondPunch.restoring(p)||CrazyDiamondBeatdown.opening(p)||CrazyDiamondBreak.holding(p);
    }
    /** The mode on the combat engine (engine.Attacks.Skill): Y pressed, taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.Y&&StandManager.crazyDiamond(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return request(p);}
    };
    /** A Y from their client: heard at most once every MODE_RATE ticks. Whether it turned (the engine's answer: its presser's client turned it at once). */
    static boolean request(ServerPlayerEntity p){
        if(p.getServer()==null)return false;
        int now=p.getServer().getTicks();
        if(now<NEXT.getOrDefault(p.getUuid(),0))return false;
        boolean was=on(p);
        boolean turned=toggle(p)!=was;
        if(turned)NEXT.put(p.getUuid(),now+CrazyDiamondRules.MODE_RATE);
        return turned;
    }
    /** Y: on if it is off, off if it is on, with the stand out and its user free. Returns whether it is on now. */
    public static boolean toggle(ServerPlayerEntity p){
        if(held(p)||!CrazyDiamondPunch.punches(p)||p.isSleeping())return on(p);
        boolean next=CrazyDiamondRules.modeAfter(on(p),may(p));
        if(next!=on(p))((StandHolder)p).botand$setRestoring(next);
        return next;
    }
}
