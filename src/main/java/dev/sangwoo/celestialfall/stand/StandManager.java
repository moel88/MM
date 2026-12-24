package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.*;
import dev.sangwoo.celestialfall.map.MapGate;
import dev.sangwoo.celestialfall.progression.ProgressManager;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public final class StandManager {
    public static final Identifier SKILL=CelestialFall.id("stand_skill_v1");
    private static final java.util.Map<ServerPlayerEntity,Integer> NEXT_REQUEST=new java.util.WeakHashMap<>();
    private StandManager(){}
    public static boolean kageno(PlayerEntity p){return has(p,"kageno");}
    /** Star Platinum's user on the map (2.51.0): Q brings it out beside its user and sends it back (StandSummon). */
    public static boolean starPlatinum(PlayerEntity p){return has(p,"star_platinum");}
    /** Lee So-sang's player on the map (2.76.0): a character who fights in person; no skills yet. */
    public static boolean isosang(PlayerEntity p){return has(p,"isosang");}
    /** X Chara's player on the map (2.111.0): a character who fights in person with their knife; their G, the sword dance (2.112.0, XCharaUltimate), and their knife's four hits (2.114.0, XCharaAttack). */
    public static boolean xChara(PlayerEntity p){return has(p,"x_chara");}
    /** The samurai's player on the map (2.143.0): a test character who fights in person; their G, the one flash (samurai/SamuraiUltimate). */
    public static boolean samurai(PlayerEntity p){return has(p,"samurai");}
    /** Gold Experience's user on the map (2.146.0): Q brings it out beside its user and sends it back (StandSummon); no skills yet. */
    public static boolean goldExperience(PlayerEntity p){return has(p,"gold_experience");}
    /** Crazy Diamond's user on the map (2.170.0): Q brings it out beside its user and sends it back (StandSummon); its rush on E (StarPlatinumRush). */
    public static boolean crazyDiamond(PlayerEntity p){return has(p,"crazy_diamond");}
    /** Stone Free's user on the map (2.190.0): Q brings it out beside its user and sends it back (StandSummon); since 2.199.0 its rush on E (StarPlatinumRush), its one skill. */
    public static boolean stoneFree(PlayerEntity p){return has(p,"stone_free");}
    /** King Crimson's user on the map (2.235.0): Q brings it out beside its user and sends it back (StandSummon); its R, the blow through the belly (KingCrimsonPunch) and the time erased (KingCrimsonErase); (2.236.0) its Y, the clone left standing (KingCrimsonClone). */
    public static boolean kingCrimson(PlayerEntity p){return has(p,"king_crimson");}
    private static boolean has(PlayerEntity p,String stand){
        // (2.110.0) the map as it is for them: one in their vanilla mode has no stand nor character (VanillaMode)
        return p!=null&&MapGate.enabled(p)&&p.isAlive()&&!p.isSpectator()
            &&p instanceof StandHolder holder&&stand.equals(holder.botand$getStand());
    }
    public static void refresh(ServerPlayerEntity p){
        String stand=MapGate.enabled(p.getWorld())?ProgressManager.profile(p).stand():"none";
        ((StandHolder)p).botand$setStand(stand);
        // (2.156.0) and the skin it is drawn in, as a number among its skins (StandSkins): its own look, 0, if it has no such skin
        ((StandHolder)p).botand$setStandSkin(Math.max(0,StandSkins.number(stand,ProgressManager.skin(p))));
    }
    public static void initialize(){
        KagenoManager.initialize();StandSummon.initialize();StarPlatinumAttack.initialize();StarPlatinumRush.initialize();GoldExperienceOverdrive.initialize();GoldExperienceHeal.initialize();GoldExperienceBeatdown.initialize();GoldExperienceLife.initialize();GoldExperienceTree.initialize();GoldExperienceAttack.initialize();CrazyDiamondAttack.initialize();CrazyDiamondPunch.initialize();CrazyDiamondBreak.initialize();CrazyDiamondBeatdown.initialize();CrazyDiamondMode.initialize();CrazyDiamondBlood.initialize();StoneFreeAttack.initialize();StoneFreePunch.initialize();StoneFreeBody.initialize();StoneFreeSever.initialize();StoneFreeLasso.initialize();StoneFreeMobius.initialize();StoneFreeBeatdown.initialize();KingCrimsonAttack.initialize();KingCrimsonPunch.initialize();KingCrimsonHeavy.initialize();KingCrimsonErase.initialize();KingCrimsonWound.initialize();StarPlatinumInhale.initialize();StarPlatinumBeatdown.initialize();StarPlatinumTimeStop.initialize();StandArrow.initialize();
        // (2.236.0: after them all, so that a blow of theirs on King Crimson's clone is answered the tick it lands)
        KingCrimsonClone.initialize();
        // (2.242.0: and so that one of theirs in the last tick its T foresees is caught yet)
        KingCrimsonCounter.initialize();
        KingCrimsonFate.initialize();
        // (2.239.0) its H: the minds that play whom it has taken press their keys once all is judged
        KingCrimsonEpitaph.initialize();
        // (after the stands' own ticks, which may set a cooldown as a move they cut off ends)
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(StandManager::forgetOthers);
        ServerPlayNetworking.registerGlobalReceiver(SKILL,(server,player,handler,buf,response)->{
            if(buf.readableBytes()!=0)return;
            server.execute(()->{
                // Entity age resets on respawn; server ticks keep the rate limit continuous.
                int now=server.getTicks();
                if(now<NEXT_REQUEST.getOrDefault(player,0))return;
                NEXT_REQUEST.put(player,now+4);
                useSkill(player);
            });
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server->NEXT_REQUEST.clear());
    }
    /**
     * A stand that is not theirs takes its cooldowns with it (2.74.2, user request: "걍 다른 스탠드를 끼면 다른 스탠드
     * 쿨타임은 사라진다 이게 힘든가? 서로 스탠드가 다른데 왜 흐르는건데"): each tick, whoever's stand (their profile's,
     * which stays as they die) is not Star Platinum has none of its short cooldowns (the punches' rest, the rush, the heavy
     * punch, the Star Finger, the inhale), so they are ready if it comes back; Kageno's are gone the tick it is not theirs
     * (KagenoManager.leave). The long ones (Atomic, the time stop, the beatdown) are not shown to another stand's user
     * (CooldownHud.shows) and, since 2.74.3, are gone from their ledger too (LongCooldowns.forgetOthers): getting the
     * stand again (the arrow, the gacha) begins them in full. A boss is not a listed player and keeps its own.
     */
    private static void forgetOthers(net.minecraft.server.MinecraftServer server){
        for(var p:server.getPlayerManager().getPlayerList()){
            if(!"star_platinum".equals(ProgressManager.profile(p).stand())){StarPlatinumAttack.forget(p);StarPlatinumInhale.forget(p);}
            // (2.147.0) the rush is Star Platinum's and Gold Experience's: each one's cooldown goes with its stand
            // ((2.170.0) and Crazy Diamond's)
            StarPlatinumRush.forget(p,ProgressManager.profile(p).stand());
            // (2.148.0) Gold Experience's overdrive's cooldown
            if(!"gold_experience".equals(ProgressManager.profile(p).stand())){GoldExperienceOverdrive.forget(p);GoldExperienceHeal.forget(p);GoldExperienceBeatdown.forget(p);GoldExperienceLife.forget(p);GoldExperienceTree.forget(p);GoldExperienceAttack.forget(p);}
            // (2.171.0) Crazy Diamond's punch's cooldown
            // ((2.173.0) and its T's, the splash's and the bottle's)
            if(!"crazy_diamond".equals(ProgressManager.profile(p).stand())){CrazyDiamondPunch.forget(p);CrazyDiamondAttack.forget(p);CrazyDiamondBlood.forget(p);CrazyDiamondBeatdown.forget(p);CrazyDiamondBreak.forget(p);}
            // (2.200.0) Stone Free's strong punch's cooldown
            // ((2.202.0) and its Y's two)
            if(!"stone_free".equals(ProgressManager.profile(p).stand())){StoneFreeAttack.forget(p);StoneFreePunch.forget(p);StoneFreeBody.forget(p);StoneFreeSever.forget(p);StoneFreeLasso.forget(p);StoneFreeMobius.forget(p);StoneFreeBeatdown.forget(p);}
            // (2.235.0) King Crimson's R's cooldown, tapped or held
            // ((2.236.0) and its Y's, (2.239.0) and its H's, (2.241.0) and its E's, (2.242.0) and its T's; (2.244.0) and its basic attack's rest)
            if(!"king_crimson".equals(ProgressManager.profile(p).stand())){KingCrimsonAttack.forget(p);KingCrimsonPunch.forget(p);KingCrimsonHeavy.forget(p);KingCrimsonClone.forget(p);KingCrimsonEpitaph.forget(p);KingCrimsonCounter.forget(p);KingCrimsonFate.forget(p);}
            // (2.77.0) Lee So-sang's sword's rest after a combo, as Star Platinum's punches'
            if(!"isosang".equals(ProgressManager.profile(p).stand()))dev.sangwoo.celestialfall.isosang.IsosangAttack.forget(p);
            // (2.112.0) X Chara's G's cooldown
            // (2.114.0) and their knife's rest after a combo; (2.119.0) and their E's cooldown
            if(!"x_chara".equals(ProgressManager.profile(p).stand())){dev.sangwoo.celestialfall.xchara.XCharaUltimate.forget(p);dev.sangwoo.celestialfall.xchara.XCharaAttack.forget(p);dev.sangwoo.celestialfall.xchara.XCharaHeal.forget(p);}
            // (2.143.0) the samurai's G's cooldown
            if(!"samurai".equals(ProgressManager.profile(p).stand()))dev.sangwoo.celestialfall.samurai.SamuraiUltimate.forget(p);
            // 2.74.3: and the long ones not theirs are gone at once (they begin in full when the stand is theirs again)
            dev.sangwoo.celestialfall.LongCooldowns.forgetOthers(p);
        }
    }
    /** Inventory never determines skill ownership; the server's saved profile does. */
    public static boolean useSkill(ServerPlayerEntity p){
        if(!MapGate.enabled(p.getWorld())||!p.isAlive()||p.isSpectator()||p.isSleeping()
            ||!ProgressManager.canUseKageno(p))return false;
        return KagenoManager.input(p,KagenoRules.R);
    }
}
