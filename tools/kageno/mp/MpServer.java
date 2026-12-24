package dev.sangwoo.botandmp;

import dev.sangwoo.celestialfall.AtomicManager;
import dev.sangwoo.celestialfall.AtomicTimeline;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.map.MapGate;
import dev.sangwoo.celestialfall.progression.*;
import dev.sangwoo.celestialfall.stand.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.*;
import java.nio.file.*;
import java.util.*;

/**
 * Multiplayer smoke test, dedicated-server half (only with -Dbotand.mp.server=true): a flat lit stage,
 * "Caster" gets Kageno without cooldowns, "Watcher" stands 2.5 blocks in front of it (64 blocks out,
 * outside the damage column, while G runs). Both are kept alive and put back on their marks whenever no
 * Kageno cast is running. During G, still husks stand 4, 12, 20 and 26 blocks from the caster and the
 * cast age of the first hit on each is logged (the damage column opens with the pillar), with the ages the
 * column holds each one (75 % slower) and lets it go; they have enough health to outlast every hit. The 20-block husk is moved out of the column at age 300,
 * and the watcher (Botand health, healed every tick) stands still just outside the open wall from 250 to 276 (the
 * wall shake) and is moved into it at 320 and out again at 360, to log how soon the hold takes and lets go; the
 * watcher's client measures its walking speed outside and inside. Since 2.38.2 it also logs E walked and aimed (how far
 * the caster moved and turned, the planted way, and every hit on the watcher), when R's slowdown leaves the caster, the
 * way each T held slash was thrown, and an Atomic cast by the dummy (/botand dummy atomic): the watcher stands inside
 * its column, and every player hurt or held by it is logged (there should be none), as is the dummy going when it ends.
 * Not shipped in the mod jar.
 */
public final class MpServer implements ModInitializer {
    static final Path OUT=Path.of(System.getProperty("botand.mp.out","mp"));
    private final Map<UUID,int[]> live=new HashMap<>();private final Map<UUID,net.minecraft.util.math.Vec3d> logged=new HashMap<>();
    private int ground=Integer.MIN_VALUE;private boolean atomic,idle;
    private long atomicStart;private final Map<UUID,double[]> targets=new LinkedHashMap<>();
    private final Map<UUID,Long> holdLogged=new HashMap<>();

    @Override public void onInitialize(){
        if(!Boolean.getBoolean("botand.mp.server"))return;
        // (2.139.0) X Chara's H skills are the boss's alone; their own checks look at them from a player's hand
        dev.sangwoo.celestialfall.xchara.XCharaRules.playersH=XCHARAX_ONLY||XCHARAERASE_ONLY;
        ServerLifecycleEvents.SERVER_STARTED.register(this::started);
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->server.execute(()->joined(handler.player)));
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->note(server,"left "+handler.player.getGameProfile().getName()));
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        // Marks are restored before the network tick so vanilla's movement check sees the new spot.
        ServerTickEvents.START_SERVER_TICK.register(this::restore);
        if(DIAMONDH_ONLY&&STALL)ServerTickEvents.START_SERVER_TICK.register(this::diamondBreakTold);
    }
    private void note(MinecraftServer server,String line){
        try{Files.createDirectories(OUT);Files.writeString(OUT.resolve("server.txt"),server.getOverworld().getTime()+" "+line+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception ignored){}
    }
    private void started(MinecraftServer server){
        var w=server.getOverworld();MapGate.designate(w,true);
        w.setTimeOfDay(6000);w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false,server);w.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false,server);
        w.setWeather(999999,0,false,false);server.setPvpEnabled(true);
        ground=w.getTopY(Heightmap.Type.MOTION_BLOCKING,0,0);
        for(int x=-30;x<=30;x++)for(int z=-30;z<=30;z++)w.setBlockState(new BlockPos(x,ground-1,z),((x>>2)+(z>>2)&1)==0?Blocks.LIGHT_GRAY_CONCRETE.getDefaultState():Blocks.POLISHED_ANDESITE.getDefaultState());
        note(server,"started ground="+ground+" map="+MapGate.enabled(w)+" dedicated="+server.isDedicated());
        if(ENGINE_ONLY||SWINGS_ONLY||CRIMSONSKIP_ONLY||CRIMSONEPITAPH_ONLY)dev.sangwoo.celestialfall.engine.EngineDebug.trace=line->note(server,"engine: "+line);
        // (2.156.0, MP_ONLY=standskin) what is saved for the caster (a server started again: MP_RESTART=1)
        if(STANDSKIN_ONLY){var id=net.minecraft.util.Uuids.getOfflinePlayerUuid("Caster");var state=dev.sangwoo.celestialfall.progression.ProgressState.get(server);
            note(server,"saved for the caster: stand "+state.profile(id).stand()+", skin "+state.skin(id));}
    }
    private boolean bossPlaced;
    /**
     * 2.69.0, on the first tick (once the mod's own start has brought back a boss that was in play): Kujo Jotaro stands
     * 8 blocks behind the caster's mark before either client joins (each must be shown him as they come in), neutral;
     * a server started again finds him where the last one left him, with the health he had (MP_RESTART).
     */
    private void placeBoss(MinecraftServer server){
        bossPlaced=true;var w=server.getOverworld();
        var b=dev.sangwoo.celestialfall.boss.Bosses.live(BOSS_KIND);
        String how="brought back by the mod";
        if(b==null){how="new";b=dev.sangwoo.celestialfall.boss.Bosses.spawn(w,BOSS_KIND,new net.minecraft.util.math.Vec3d(.5,ground,-7.5),0,BOSS_KIND.health);}
        note(server,b==null?"ERROR no boss":String.format(java.util.Locale.ROOT,"boss %s (%s) at %.1f %.1f %.1f health %.0f (in the player list: %s)",b.getUuid(),how,b.getX(),b.getY(),b.getZ(),b.getHealth(),server.getPlayerManager().getPlayerList().contains(b)));
    }
    private static boolean caster(ServerPlayerEntity p){return p.getGameProfile().getName().equals("Caster");}
    private void joined(ServerPlayerEntity p){
        p.changeGameMode(GameMode.SURVIVAL);
        // (2.67.0: the time stop's own check keeps the caster's cooldowns, to see a second H refused)
        // (2.73.0, MP_ONLY=cooldowns: the caster keeps its cooldowns, and coming back keeps the stand it had; 2.74.3 the same for MP_ONLY=fresh)
        if(caster(p)){if(!COOLDOWNS_ONLY&&!FRESH_ONLY&&!STANDSKIN_ONLY||casterJoins++==0)ProgressManager.set(p,new ProgressProfile(1,0,0,ARROW_ONLY?"none":"kageno",10,0));
            NoCooldownState.get(p.getServer()).set(p.getUuid(),!TIMESTOP_ONLY&&!COOLDOWNS_ONLY&&!SWAP_ONLY&&!FRESH_ONLY&&!ISOSANG_ONLY&&!XCHARA_ONLY&&!SAMURAI_ONLY&&!SWINGS_ONLY);p.getServer().getPlayerManager().addToOperators(p.getGameProfile());}
        // (2.107.0, MP_ONLY=death) one who joins dead waits where it fell: its five seconds count from now
        if(DEATH_ONLY&&!p.isAlive()){deadAt.put(p.getUuid(),p.getServer().getOverworld().getTime());note(p.getServer(),String.format(java.util.Locale.ROOT,"%s joined dead at tick %d at %.2f %.2f %.2f",p.getGameProfile().getName(),p.getServer().getOverworld().getTime(),p.getX(),p.getY(),p.getZ()));}
        else home(p);
        note(p.getServer(),"joined "+p.getGameProfile().getName()+" kageno="+StandManager.kageno(p));
    }
    private void home(ServerPlayerEntity p){boolean c=caster(p);p.setVelocity(0,0,0);p.networkHandler.requestTeleport(.5,ground,c?.5:3,c?0:180,0);}
    private void tick(MinecraftServer server){
        // (2.157.0, MP_ONLY=engine) both players' combat states as the server has them, as they change
        if(ENGINE_ONLY)for(var p:server.getPlayerManager().getPlayerList()){
            var s=dev.sangwoo.celestialfall.combat.CombatManager.peek(p);if(s==null)continue;long now=p.getWorld().getTime();
            String st=String.format(java.util.Locale.ROOT,"strike %d@%d (wound back %d) guard %b (up %d, window %d, perfect now %b) pressure %.0f staggered %b (until %d) evading %b (from %d, ready %d) untouchable %b health %.1f",
                s.attack,s.attackStart,s.seen,s.guarding,s.guardUpAt,s.perfectAt,s.perfect(now),s.pressure,s.staggered(now),s.staggerUntil,s.evading(now),s.evadeStart,s.evadeReady,s.untouchable(now),p.getHealth());
            if(!st.equals(engineLogged.put(p.getUuid(),st)))note(server,String.format(java.util.Locale.ROOT,"%s: %s, at %.2f %.2f %.2f, ping %d ms",p.getGameProfile().getName(),st,p.getX(),p.getY(),p.getZ(),p.pingMilliseconds));
        }
        // (2.158.0, MP_ONLY=swings) every player's basic attack as the server has it (the swing on, its start, a press
        // kept, the rest), and their health, as they change; every blow judged is the engine's trace
        if(SWINGS_ONLY)for(var p:server.getPlayerManager().getPlayerList()){
            var a=dev.sangwoo.celestialfall.engine.Attacks.of(p);var t=a==null?null:a.told(p);
            String st=ProgressManager.profile(p).stand()+(t==null?" (no attack of the engine's)":String.format(java.util.Locale.ROOT," swing %d@%d%s ready %d",t.swing(),t.start(),t.queued()?" kept":"",t.ready()));
            if(!st.equals(swingsLogged.put(p.getUuid(),st)))note(server,String.format(java.util.Locale.ROOT,"%s: %s, ping %d ms",p.getGameProfile().getName(),st,p.pingMilliseconds));
            float h=p.getHealth();Float was=swingsHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(was-h)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s's health %.1f -> %.1f",p.getGameProfile().getName(),was,h));
        }
        // (2.159.0, MP_ONLY=spskills) every player's rush, inhale and time stop as the server has them, as they change
        if(SPSKILLS_ONLY)for(var p:server.getPlayerManager().getPlayerList()){
            var hold=dev.sangwoo.celestialfall.stand.StarPlatinumInhale.holding(p);
            String st=String.format(java.util.Locale.ROOT,"rush %s, inhale %s%s, time stop %s",
                dev.sangwoo.celestialfall.stand.StarPlatinumRush.rushing(p)?"on@"+dev.sangwoo.celestialfall.stand.StarPlatinumRush.startedAt(p):"off (ready "+dev.sangwoo.celestialfall.stand.StarPlatinumRush.ready(p)+")",
                dev.sangwoo.celestialfall.stand.StarPlatinumInhale.inhaling(p)?"on@"+dev.sangwoo.celestialfall.stand.StarPlatinumInhale.startedAt(p):"off (ready "+dev.sangwoo.celestialfall.stand.StarPlatinumInhale.ready(p)+")",
                hold==null?"":" holding "+hold.getName().getString(),
                dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.active(p)?(dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopping(p)?"stopping@":"calling@")+dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.calledAt(p)
                    :"off (ready "+dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.ready(p)+")"+(dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopped(p)?" stopped":""));
            if(!st.equals(spLogged.put(p.getUuid(),st)))note(server,String.format(java.util.Locale.ROOT,"%s: %s, at %.2f %.2f %.2f",p.getGameProfile().getName(),st,p.getX(),p.getY(),p.getZ()));
        }
        // (2.156.0, MP_ONLY=standskin) every player's stand and skin as the server has them, as they change
        if(STANDSKIN_ONLY)for(var p:server.getPlayerManager().getPlayerList()){
            var h=(dev.sangwoo.celestialfall.stand.StandHolder)p;
            String now="stand "+ProgressManager.profile(p).stand()+", skin "+ProgressManager.skin(p)+", tracked "+h.botand$standSkin()+", out "+h.botand$isStandOut()+", alive "+p.isAlive();
            if(!now.equals(skinsLogged.put(p.getUuid(),now)))note(server,p.getGameProfile().getName()+": "+now);
        }
        boolean busy=false;var seen=new HashSet<UUID>();
        for(var c:KagenoManager.casts()){
            seen.add(c.id);int[] info=live.get(c.id);
            if(info==null){live.put(c.id,info=new int[]{c.skill,0});note(server,"cast "+c.skill+" by "+c.player.getGameProfile().getName());
                // T held: the watcher stands on the line 12 blocks ahead, for the fire slashes to strike and the dash to
                // come to, and a still husk stands behind it 18 blocks ahead (a slash ends on the first one it reaches).
                // (not where the watcher is the one who throws them: MP_ONLY=crimsonfar)
                if(c.skill==KagenoRules.RUSH&&!CRIMSONHEAVY_ONLY){
                    var f=net.minecraft.util.math.Vec3d.fromPolar(0,c.yaw);
                    for(var p:server.getPlayerManager().getPlayerList())if(!caster(p)){
                        var at=c.origin.add(f.multiply(12));
                        p.setVelocity(0,0,0);p.networkHandler.requestTeleport(at.x,ground,at.z,c.yaw+180,0);note(server,"watcher moved onto the T+ line (12 blocks ahead)");}
                    var husk=net.minecraft.entity.EntityType.HUSK.create(server.getOverworld());
                    if(husk!=null){var at=c.origin.add(f.multiply(18));husk.refreshPositionAndAngles(at.x,ground,at.z,c.yaw+180,0);husk.setAiDisabled(true);husk.setPersistent();husk.setSilent(true);
                        husk.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(4000);husk.setHealth(4000);server.getOverworld().spawnEntity(husk);behind=husk;note(server,"husk behind the watcher (18 blocks ahead)");}
                }}
            if(c.skill==KagenoRules.RUSH)rush(server,c);
            if(c.skill==KagenoRules.E)thrusts(server,c);
            if(c.skill==KagenoRules.R)walkingR(server,c);
            if(c.skill==KagenoRules.R&&CRIMSONCOUNTER_ONLY)atTheLast(server,c);
            info[1]=Math.max(info[1],c.targets.size());
            if(c.age()<(c.skill==KagenoRules.Q?30:KagenoRules.DURATION[c.skill]))busy=true;
        }
        for(var it=live.entrySet().iterator();it.hasNext();){var e=it.next();if(!seen.contains(e.getKey())){note(server,"end "+e.getValue()[0]+" targets="+e.getValue()[1]);it.remove();}}
        if(AtomicManager.hasActive()&&!atomic){
            atomic=true;atomicStart=server.getOverworld().getTime();dummy=atomicDummy(server);
            if(dummy!=null){note(server,String.format(java.util.Locale.ROOT,"atomic start, cast by the dummy at %.1f %.1f %.1f",dummy.getX(),dummy.getY(),dummy.getZ()));inside(server);}
            else{note(server,"atomic start");outside(server);targets(server);}
        }
        else if(!AtomicManager.hasActive()&&atomic){atomic=false;note(server,"atomic end");if(dummy!=null)dummyGone=server.getOverworld().getTime()+2;else clearTargets(server);holdLogged.clear();}
        if(atomic&&dummy==null){watchTargets(server);for(var p:server.getPlayerManager().getPlayerList())if(hurtNow(p))note(server,"player "+p.getGameProfile().getName()+" hurt during the caster's Atomic at cast age "+(server.getOverworld().getTime()-atomicStart));}
        if(atomic&&dummy!=null)watchDummy(server);
        if(dummyGone>0&&server.getOverworld().getTime()>=dummyGone){
            int left=0;for(var e:server.getOverworld().iterateEntities())if(e.getCommandTags().contains(dev.sangwoo.celestialfall.training.TrainingDummies.ATOMIC_TAG))left++;
            note(server,"atomic dummies left after the cast: "+left);dummyGone=0;dummy=null;
        }
        busy|=atomic;
        punched(server);
        if(GOLDRUSH_ONLY||DIAMONDRUSH_ONLY||STONERUSH_ONLY)goldRush(server);
        if(DIAMONDPUNCH_ONLY||DIAMONDMODE_ONLY)diamondPunch(server);
        if(STONEPUNCH_ONLY)stonePunch(server);
        if(STONEY_ONLY)stoneY(server);
        if(STONESEVER_ONLY)stoneSever(server);
        if(CRIMSONR_ONLY)crimsonR(server);
        if(CRIMSONHEAVY_ONLY)crimsonE(server);
        if(CRIMSONCOUNTER_ONLY)crimsonT(server);
        if(CRIMSONY_ONLY||CRIMSONSKIP_ONLY)crimsonY(server);
        if(CRIMSONEPITAPH_ONLY){crimsonH(server);crimsonR(server);}
        if(STONELASSO_ONLY)stoneLasso(server);
        if(STONEMOBIUS_ONLY){stoneMobius(server);stoneLasso(server);}
        if(DIAMONDMODE_ONLY){goldRush(server);diamondMode(server);}
        if(DIAMONDT_ONLY)diamondBlood(server);
        if(DIAMONDH_ONLY)diamondBreak(server);
        if(GOLDOVER_ONLY)goldOver(server);
        if(GOLDHEAL_ONLY)goldHeal(server);
        if(GOLDBEAT_ONLY)goldBeat(server);
        if(DIAMONDG_ONLY)diamondBeat(server);
        if(STONEG_ONLY)stoneBeat(server);
        if(GOLDLIFE_ONLY)goldLife(server);
        if(GOLDTREE_ONLY)goldTree(server);
        if(GOLDM1_ONLY||DIAMONDM1_ONLY||STONEM1_ONLY||CRIMSONM1_ONLY)goldM1(server);
        called(server);
        if(COOLDOWNS_ONLY||SWAP_ONLY||FRESH_ONLY)cooldowns(server);
        if(STAGGER_ONLY||ISOSANG_ONLY)staggers(server);
        if(ISOSANG_ONLY)isosang(server);
        if(RESIST_ONLY)resist(server);
        if(BOSS_ONLY&&!bossPlaced)placeBoss(server);
        if(BOSS_ONLY)boss(server);
        if(ARROW_ONLY||COOLDOWNS_ONLY||SWAP_ONLY||FRESH_ONLY)arrow(server);
        if(DEATH_ONLY)deaths(server);
        if(GLOW_ONLY)glows(server);
        if(VANILLA_ONLY)vanillas(server);
        if(XCHARA_ONLY&&!XCHARAM1_ONLY||XCHARAE_ONLY)xchara(server);
        if(SAMURAI_ONLY)samurai(server);
        if(XCHARAM1_ONLY&&!XCHARAE_ONLY)knife(server);
        if(XCHARAE_ONLY){xcharaE(server);xcharaR(server);xcharaClone(server);}
        if(XCHARAT_ONLY){xcharaE(server);xcharaWeaken(server);}
        if(XCHARAY_ONLY)xcharaPull(server);
        if(XCHARAZ_ONLY)xcharaBlink(server);
        if(XCHARASLAM_ONLY)xcharaSlam(server);
        if(XCHARACUT_ONLY)xcharaCut(server);
        if(XCHARAERASE_ONLY)xcharaErase(server);
        if(XCHARAX_ONLY)xcharaX(server);
        if(XCHARASHOT_ONLY||XCHARAKNIVES_ONLY)xcharaShot(server);
        if(XCHARAQ_ONLY)hack(server);
        for(var p:server.getPlayerManager().getPlayerList()){
            var last=logged.get(p.getUuid());
            if(last==null||last.squaredDistanceTo(p.getPos())>1){logged.put(p.getUuid(),p.getPos());note(server,String.format(java.util.Locale.ROOT,"pos %s %.2f %.2f %.2f",p.getGameProfile().getName(),p.getX(),p.getY(),p.getZ()));}
            // (the beatdown's own check, 2.64.0: its damage is the point, so nobody is healed but by the script's HEAL)
            if(p.isAlive()&&p.getHealth()<p.getMaxHealth()&&!BEATDOWN_ONLY&&!SWINGS_ONLY&&!VANILLA_ONLY&&!TIMESTOP_ONLY&&!RESIST_ONLY&&!ARROW_ONLY&&!ISOSANG_ONLY&&!XCHARA_ONLY&&!SAMURAI_ONLY&&!XCHARAX_ONLY&&!GOLDHEAL_ONLY&&!GOLDBEAT_ONLY&&!DIAMONDG_ONLY&&!STONEG_ONLY&&!GOLDLIFE_ONLY&&!GOLDTREE_ONLY&&!DIAMONDMODE_ONLY&&!DIAMONDT_ONLY&&!DIAMONDH_ONLY&&!STONEY_ONLY&&!STONESEVER_ONLY&&!CRIMSONR_ONLY&&!CRIMSONHEAVY_ONLY&&!CRIMSONCOUNTER_ONLY&&!CRIMSONY_ONLY&&!CRIMSONSKIP_ONLY&&!CRIMSONEPITAPH_ONLY&&!STONELASSO_ONLY&&!STONEMOBIUS_ONLY&&(!BOSS_ONLY||caster(p)))p.setHealth(p.getMaxHealth());
        }
        idle=!busy;
    }
    private final Set<UUID> struck=new HashSet<>();private net.minecraft.entity.mob.HuskEntity behind;
    /** The glows as the server keeps them (2.109.0): whose, since when, for which skill. */
    private final Map<UUID,long[]> glowsSeen=new HashMap<>();
    /**
     * Every player's glow before a skill with a cutscene (2.109.0, MP_ONLY=glow, CutsceneGlow): when it begins (their
     * speed against their base), every blow on them meanwhile, and when it ends: cast (the skill begun) or cut short,
     * and the skill ready again how long after.
     */
    private void glows(MinecraftServer server){
        long now=server.getOverworld().getTime();
        for(var p:server.getPlayerManager().getPlayerList()){
            int skill=dev.sangwoo.celestialfall.combat.CutsceneGlow.skill(p);var was=glowsSeen.get(p.getUuid());
            String name=p.getGameProfile().getName();
            if(skill>=0&&was==null){
                glowsSeen.put(p.getUuid(),new long[]{now,skill});var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
                note(server,String.format(java.util.Locale.ROOT,"%s glows for %s at tick %d (speed x%.2f)",name,glowName(skill),now,speed.getValue()/speed.getBaseValue()));
                hurtNow(p);
            }else if(skill>=0){
                if(hurtNow(p))note(server,String.format(java.util.Locale.ROOT,"%s struck as it glows at tick %d (%d ticks in), health %.1f",name,now,now-was[0],p.getHealth()));
            }else if(was!=null){
                glowsSeen.remove(p.getUuid());int k=(int)was[1];
                boolean cast=switch(k){
                    case dev.sangwoo.celestialfall.combat.CutsceneGlow.KAGENO_H->KagenoManager.casts().stream().anyMatch(c->c.player==p&&c.skill==KagenoRules.H&&c.start>=was[0]);
                    case dev.sangwoo.celestialfall.combat.CutsceneGlow.BEATDOWN->{var pu=dev.sangwoo.celestialfall.stand.StarPlatinumAttack.punch(p);yield pu!=null&&pu.combo()==dev.sangwoo.celestialfall.stand.StarPlatinumRules.BEATDOWN&&pu.start()>=was[0];}
                    case dev.sangwoo.celestialfall.combat.CutsceneGlow.ISOSANG_G->dev.sangwoo.celestialfall.isosang.IsosangAttack.casting(p);
                    default->false;};
                long ready=switch(k){
                    case dev.sangwoo.celestialfall.combat.CutsceneGlow.KAGENO_H->KagenoManager.ready(p,KagenoRules.H);
                    case dev.sangwoo.celestialfall.combat.CutsceneGlow.BEATDOWN->dev.sangwoo.celestialfall.stand.StarPlatinumAttack.beatdownReady(p);
                    case dev.sangwoo.celestialfall.combat.CutsceneGlow.ISOSANG_G->dev.sangwoo.celestialfall.isosang.IsosangAttack.gReady(p);
                    default->0L;};
                note(server,String.format(java.util.Locale.ROOT,"%s's glow for %s over at tick %d, %d ticks after it began: %s; ready again in %.1f s%s",name,glowName(k),now,now-was[0],cast?"CAST":"CUT SHORT",
                    Math.max(0,ready-now)/20.0,dev.sangwoo.celestialfall.NoCooldownState.enabled(p)?" (cooldowns off)":""));
            }
        }
    }
    /** What the server last logged of each player's vanilla mode (2.110.0). */
    private final Map<UUID,String> vanillaSeen=new HashMap<>();
    /**
     * Each player's vanilla mode as the server keeps it (2.110.0, MP_ONLY=vanilla, VanillaMode): on or off, their game
     * mode, health and stand; every blow on them, and whether a time stop holds them.
     */
    private void vanillas(MinecraftServer server){
        long now=server.getOverworld().getTime();
        for(var p:server.getPlayerManager().getPlayerList()){
            String name=p.getGameProfile().getName();
            String v=String.format(java.util.Locale.ROOT,"vanilla %s, map for them %s, game mode %s, health %.1f of %.1f, stand out %s",dev.sangwoo.celestialfall.map.VanillaMode.on(p),MapGate.enabled(p),
                p.interactionManager.getGameMode().getName(),p.getHealth(),p.getMaxHealth(),((StandHolder)p).botand$isStandOut());
            if(!v.equals(vanillaSeen.put(p.getUuid(),v)))note(server,name+": "+v);
            if(!caster(p)&&hurtNow(p))note(server,String.format(java.util.Locale.ROOT,"%s struck at tick %d (vanilla %s), health %.1f",name,now,dev.sangwoo.celestialfall.map.VanillaMode.on(p),p.getHealth()));
            if(!caster(p)&&StarPlatinumTimeStop.stopped(p)&&now%20==0)note(server,name+" held by the time stop at tick "+now);
        }
    }
    private static String glowName(int skill){return switch(skill){case 0->"Kageno's H";case 1->"the beatdown";case 2->"Lee So-sang's G";case 3->"Gold Experience's beatdown";default->"?";};}
    private net.minecraft.entity.Entity dummy;private long dummyGone;private final Map<UUID,Integer> hurtSeen=new HashMap<>();
    /**
     * Whether the player was hurt since the last server tick: a blow raises its hurt time back to 10, whichever way this
     * tick and the skill's damage are ordered (the entity tick counts it down by one before this runs).
     */
    private boolean hurtNow(ServerPlayerEntity p){Integer before=hurtSeen.put(p.getUuid(),p.hurtTime);return p.hurtTime>=9&&(before==null||p.hurtTime>before);}
    /** The Atomic dummy casting now, if the cast that just started is its. */
    private static net.minecraft.entity.Entity atomicDummy(MinecraftServer server){
        for(var e:server.getOverworld().iterateEntities())if(e.getCommandTags().contains(dev.sangwoo.celestialfall.training.TrainingDummies.ATOMIC_TAG)&&AtomicManager.active(e.getUuid()))return e;
        return null;
    }
    /** For the dummy's Atomic the watcher stands 6 blocks from the dummy, well inside the column it opens. */
    private void inside(MinecraftServer server){
        for(var p:server.getPlayerManager().getPlayerList())if(!caster(p)){var at=dummy.getPos().add(0,0,6);p.setVelocity(0,0,0);p.networkHandler.requestTeleport(at.x,dummy.getY(),at.z,180,0);note(server,"watcher moved into the dummy's column (6 blocks from it)");}
    }
    /** Every player the dummy's Atomic hurts or holds (none should be) and when its damage column has opened past the watcher. */
    private void watchDummy(MinecraftServer server){
        long age=server.getOverworld().getTime()-atomicStart;
        for(var p:server.getPlayerManager().getPlayerList()){
            if(hurtNow(p))note(server,"player "+p.getGameProfile().getName()+" hurt during the dummy's Atomic at cast age "+age);
            hold(server,"player "+p.getGameProfile().getName(),p,age);
        }
        if(age==AtomicTimeline.BEAM_END)note(server,String.format(java.util.Locale.ROOT,"dummy's Atomic at the end of its beam: damage radius reached %.1f blocks, watcher %.1f blocks from the dummy",
            AtomicTimeline.damageRadius(AtomicTimeline.BEAM_END-1,dev.sangwoo.celestialfall.CelestialFall.CONFIG.atomicVisualRadius),
            server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).mapToDouble(q->q.distanceTo(dummy)).findFirst().orElse(-1)));
    }
    /** E walked and aimed: where the caster went and turned by the plant, the planted way, and each hit on the watcher. */
    private void thrusts(MinecraftServer server,KagenoManager.Cast c){
        int age=c.age();var f=net.minecraft.util.math.Vec3d.fromPolar(0,c.yaw);
        for(var p:server.getPlayerManager().getPlayerList())if(!caster(p)&&hurtNow(p))note(server,String.format(java.util.Locale.ROOT,"watcher hit by E at cast age %d (caster facing %.0f degrees from the cast facing)",age,net.minecraft.util.math.MathHelper.wrapDegrees(c.player.getYaw()-c.yaw)));
        if(age==KagenoRules.E_PLANT+1){
            var d=c.player.getPos().subtract(c.origin);
            note(server,String.format(java.util.Locale.ROOT,"E planted: caster walked %.2f blocks (%.2f ahead, %.2f to the right) and faces %.0f degrees right of the cast facing",
                d.horizontalLength(),d.dotProduct(f),d.dotProduct(new net.minecraft.util.math.Vec3d(-f.z,0,f.x)),net.minecraft.util.math.MathHelper.wrapDegrees(c.player.getYaw()-c.yaw)));
        }
        if(age==KagenoRules.E_FINISH+1){
            var d=c.player.getPos().subtract(c.origin);
            note(server,String.format(java.util.Locale.ROOT,"E finisher: caster %.2f blocks from the cast spot, planted way %.0f degrees right of the cast facing",d.horizontalLength(),net.minecraft.util.math.MathHelper.wrapDegrees(planted(c)-c.yaw)));
        }
    }
    /** The way E's finisher was planted (the cast's first aim), read the way the CAST packet carries it. */
    private static float planted(KagenoManager.Cast c){
        try{var f=KagenoManager.Cast.class.getDeclaredField("aims");f.setAccessible(true);return ((float[])f.get(c))[0];}catch(ReflectiveOperationException e){return Float.NaN;}
    }
    /** R's slowdown on its caster around the end of R's input window (2.38.2: it ends there, not with the effects). */
    private void walkingR(MinecraftServer server,KagenoManager.Cast c){
        int age=c.age();if(age!=KagenoRules.inputEnd(KagenoRules.R)-1&&age!=KagenoRules.inputEnd(KagenoRules.R)+1&&age!=KagenoRules.DURATION[KagenoRules.R]-2)return;
        var speed=c.player.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        note(server,String.format(java.util.Locale.ROOT,"R at cast age %d: caster slowdown %s, speed attribute x%.2f, sprinting %s",age,speed.getModifier(KagenoManager.R_SLOW)!=null?"on":"off",speed.getValue()/speed.getBaseValue(),c.player.isSprinting()));
    }
    /** T held: when the watcher is first held (a fire slash struck it), where the caster arrives, and the watcher thrown by the spin cut. */
    private void rush(MinecraftServer server,KagenoManager.Cast c){
        int age=c.age();
        for(var p:server.getPlayerManager().getPlayerList()){
            if(caster(p))continue;
            if(c.targets.containsKey(p)&&struck.add(c.id))note(server,"watcher struck and held by T+ at cast age "+age+String.format(java.util.Locale.ROOT," (%.2f blocks ahead of the cast spot)",p.getPos().subtract(c.origin).dotProduct(net.minecraft.util.math.Vec3d.fromPolar(0,c.yaw))));
            if(age==KagenoRules.RUSH_BURST+1)note(server,String.format(java.util.Locale.ROOT,"T+ after the arrival: caster %.2f blocks up the line, %.2f blocks from the watcher",c.player.getPos().subtract(c.origin).dotProduct(net.minecraft.util.math.Vec3d.fromPolar(0,c.yaw)),c.player.getPos().distanceTo(p.getPos())));
            if(age==KagenoRules.RUSH_FINISH+6)note(server,String.format(java.util.Locale.ROOT,"T+ after the spin cut: watcher %.2f blocks from the caster",c.player.getPos().distanceTo(p.getPos())));
        }
        if(age==KagenoRules.RUSH_START){
            try{var f=KagenoManager.Cast.class.getDeclaredField("aims");f.setAccessible(true);float[] a=(float[])f.get(c);
                note(server,String.format(java.util.Locale.ROOT,"T+ slash ways (degrees right of the cast facing): %.0f, %.0f, %.0f",
                    net.minecraft.util.math.MathHelper.wrapDegrees(a[0]-c.yaw),net.minecraft.util.math.MathHelper.wrapDegrees(a[1]-c.yaw),net.minecraft.util.math.MathHelper.wrapDegrees(a[2]-c.yaw)));
            }catch(ReflectiveOperationException e){note(server,"T+ slash ways: "+e);}
        }
        if(age==KagenoRules.DURATION[KagenoRules.RUSH]-2&&behind!=null){
            note(server,String.format(java.util.Locale.ROOT,"T+ husk behind the watcher: health %.0f of %.0f",behind.getHealth(),behind.getMaxHealth()));behind.discard();behind=null;}
    }
    /** During G the watcher stands 64 blocks out (outside the 28-block damage column), facing the caster. */
    private void outside(MinecraftServer server){
        var w=server.getOverworld();int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING,0,64);
        for(var p:server.getPlayerManager().getPlayerList())if(!caster(p)){p.setVelocity(0,0,0);p.networkHandler.requestTeleport(.5,y,64.5,180,0);note(server,"watcher outside y="+y);}
    }
    /** Still husks (no AI, sun-proof) in a line away from the watcher, at known distances from the caster. */
    private void targets(MinecraftServer server){
        var w=server.getOverworld();
        for(double d:new double[]{4,12,20,26}){
            var husk=net.minecraft.entity.EntityType.HUSK.create(w);if(husk==null)continue;
            husk.refreshPositionAndAngles(.5-d,ground,.5,90,0);husk.setAiDisabled(true);husk.setPersistent();husk.setSilent(true);
            // Enough health to outlast every hit, so the hold can be watched until it lets go.
            husk.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(4000);husk.setHealth(4000);
            w.spawnEntity(husk);targets.put(husk.getUuid(),new double[]{d,-1,husk.getHealth(),-1});
        }
        note(server,"targets "+targets.size());
    }
    private void watchTargets(MinecraftServer server){
        var w=server.getOverworld();long age=w.getTime()-atomicStart;
        for(var e:targets.entrySet()){
            var t=e.getValue();var mob=w.getEntity(e.getKey());
            if(t[1]<0){
                float health=mob instanceof net.minecraft.entity.LivingEntity l&&l.isAlive()?l.getHealth():0;
                if(health<t[2]){t[1]=age;note(server,String.format(java.util.Locale.ROOT,"target %.0f blocks first hit at cast age %d",t[0],age));}
            }
            if(mob instanceof net.minecraft.entity.LivingEntity l)hold(server,String.format(java.util.Locale.ROOT,"target %.0f blocks",t[0]),l,age);
            // The 20-block husk leaves the column once it is fully open.
            if(t[0]==20&&age==300&&mob!=null){mob.refreshPositionAndAngles(.5-40,ground,.5,90,0);note(server,"target 20 blocks moved out to 40 blocks at cast age "+age);}
        }
        for(var p:server.getPlayerManager().getPlayerList()){
            if(caster(p))continue;
            // Standing still just outside the fully open wall (3 blocks out) for the wall shake, back out before its walk at 280.
            if(age==250){p.setVelocity(0,0,0);p.networkHandler.requestTeleport(.5,ground,31.5,180,0);note(server,"watcher moved next to the wall (31 blocks) at cast age "+age);}
            if(age==276){int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING,0,64);p.setVelocity(0,0,0);p.networkHandler.requestTeleport(.5,y,64.5,180,0);note(server,"watcher moved out (64 blocks) at cast age "+age);}
            if(age==320){
                p.setVelocity(0,0,0);p.networkHandler.requestTeleport(.5,ground,10.5,180,0);note(server,"watcher moved into the column (10 blocks) at cast age "+age);
            }
            if(age==360){
                int y=w.getTopY(Heightmap.Type.MOTION_BLOCKING,0,64);
                p.setVelocity(0,0,0);p.networkHandler.requestTeleport(.5,y,64.5,180,0);note(server,"watcher moved out (64 blocks) at cast age "+age);
            }
            hold(server,"watcher",p,age);
        }
        if(age==AtomicTimeline.BEAM_END+1){
            int left=0;
            for(var id:targets.keySet())if(w.getEntity(id) instanceof net.minecraft.entity.LivingEntity l&&held(l))left++;
            for(var p:server.getPlayerManager().getPlayerList())if(held(p))left++;
            note(server,"held after the beam: "+left);
        }
    }
    private static boolean held(net.minecraft.entity.LivingEntity e){
        var speed=e.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        return speed!=null&&speed.getModifier(AtomicTimeline.HIT_SLOW_ID)!=null;
    }
    /** Logs each change of an entity's G hold with its speed against its base. */
    private void hold(MinecraftServer server,String name,net.minecraft.entity.LivingEntity e,long age){
        boolean now=held(e);Long since=holdLogged.get(e.getUuid());
        if(now==(since!=null))return;
        if(now)holdLogged.put(e.getUuid(),age);else holdLogged.remove(e.getUuid());
        var speed=e.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        note(server,String.format(java.util.Locale.ROOT,"%s %s at cast age %d (speed attribute x%.2f)",name,now?"held":"released",age,speed.getValue()/speed.getBaseValue()));
    }
    private void clearTargets(MinecraftServer server){
        var w=server.getOverworld();
        for(var e:targets.entrySet()){
            if(e.getValue()[1]<0)note(server,String.format(java.util.Locale.ROOT,"target %.0f blocks never hit",e.getValue()[0]));
            var mob=w.getEntity(e.getKey());if(mob!=null)mob.discard();
        }
        targets.clear();
    }
    private void restore(MinecraftServer server){
        if(!idle||ground==Integer.MIN_VALUE||server.getTicks()%10!=0||BOSS_ONLY||ARROW_ONLY)return;
        // a player with Star Platinum out walks with it (2.51.0): left where they are; and a player Star Platinum's
        // punches threw (2.54.0) is left where it came down
        // (2.60.0: and while the caster has Star Platinum out, the watcher stays where the script puts it: 4.5 blocks
        // in front of the caster for the Star Finger)
        // (2.77.0: and in Lee So-sang's script, where it is sent 8 blocks away for the first three hits to strike no one)
        boolean standOut=server.getPlayerManager().getPlayerList().stream().anyMatch(q->caster(q)&&dev.sangwoo.celestialfall.stand.StandSummon.out(q));
        // (2.114.0: and in X Chara's basic attack's script, where it is sent 6 blocks away and thrown by the finisher)
        // (2.130.0: and in X Chara's knives' script, where it stands 6 and 30 blocks off for them to fly to)
        // (2.160.0: and in the characters' skills' checks, where the script puts it before each skill)
        // (and the caster too: its dashes, slams and teleports leave it where they end, the watcher put before it each time)
        for(var p:server.getPlayerManager().getPlayerList()){boolean c=caster(p);if(SKILLS2160_ONLY)continue;if(!c&&(standOut||ISOSANG_ONLY||XCHARAM1_ONLY||XCHARASHOT_ONLY||XCHARAKNIVES_ONLY||XCHARAERASE_ONLY||XCHARAX_ONLY))continue;
            // (2.82.0: nor a player on Lee So-sang's sword formation, held up on its middle sword)
            if(p.isOnGround()&&!dev.sangwoo.celestialfall.stand.StandSummon.out(p)&&!thrownLately(p,server)&&dev.sangwoo.celestialfall.isosang.IsosangAttack.formationNow(p)==null&&!((XCHARASLAM_ONLY||XCHARACUT_ONLY||XCHARASHOT_ONLY||XCHARAERASE_ONLY)&&c)&&!dev.sangwoo.celestialfall.samurai.SamuraiUltimate.involved(p)&&p.squaredDistanceTo(.5,ground,c?.5:3)>1.2*1.2)home(p);}
    }
    private final Map<UUID,Long> thrown=new HashMap<>();private final Map<UUID,Long> flying=new HashMap<>();private int rushBlows;private float rushDamage;
    private boolean thrownLately(ServerPlayerEntity p,MinecraftServer server){Long at=thrown.get(p.getUuid());return at!=null&&server.getOverworld().getTime()-at<200;}
    /** Only Gold Experience's beatdown's script (2.150.0, MP_ONLY=goldbeat). */
    static final boolean GOLDBEAT_ONLY="goldbeat".equals(System.getProperty("botand.mp.only"));
    private int beatMode;private long beatSince,beatReady;private float beatWatcher=-1,beatLost,beatLowest;private int beatBlows;private net.minecraft.util.math.Vec3d beatAt;
    /**
     * Gold Experience's beatdown as the server runs it (2.150.0, MP_ONLY=goldbeat): the caster's opening punch as it
     * begins and ends, the cutscene as it begins and ends (how long, how many blows took how much of the watcher's
     * health, its lowest before it came down, how far it was moved), when G is ready again, and the watcher's health
     * outside the cutscene.
     */
    private void goldBeat(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        int mode=dev.sangwoo.celestialfall.stand.GoldExperienceBeatdown.casting(caster)?2:dev.sangwoo.celestialfall.stand.GoldExperienceBeatdown.opening(caster)?1:0;
        long ready=dev.sangwoo.celestialfall.stand.GoldExperienceBeatdown.ready(caster);
        if(mode!=beatMode){
            if(mode==1&&beatMode==0){beatSince=now;note(server,String.format(java.util.Locale.ROOT,"beatdown's opening punch begun at tick %d (the caster's stand out %s)",now,((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut()));}
            else if(mode==2){beatLost=0;beatBlows=0;beatLowest=watcher==null?0:watcher.getHealth();beatAt=watcher==null?null:watcher.getPos();
                note(server,String.format(java.util.Locale.ROOT,"beatdown's cutscene begun at tick %d, %d ticks after the punch began: the watcher's health %.1f, held %s, the caster held %s",now,now-beatSince,watcher==null?0:watcher.getHealth(),
                    watcher!=null&&dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster)));}
            else if(beatMode==2)note(server,String.format(java.util.Locale.ROOT,"beatdown's cutscene over at tick %d, %d ticks after the punch began: %d blows took %.1f of the watcher's health, its lowest %.1f, now %.1f; moved %.2f blocks; ready again in %d ticks",now,now-beatSince,beatBlows,beatLost,beatLowest,
                watcher==null?0:watcher.getHealth(),watcher==null||beatAt==null?0:watcher.getPos().distanceTo(beatAt),ready-now));
            else note(server,String.format(java.util.Locale.ROOT,"beatdown's opening punch over at tick %d, %d ticks on, no cutscene; ready again in %d ticks",now,now-beatSince,ready-now));
        }else if(ready!=beatReady)note(server,String.format(java.util.Locale.ROOT,"beatdown ready again in %d ticks (told at tick %d)",ready-now,now));
        beatMode=mode;beatReady=ready;
        if(watcher==null)return;
        float w=watcher.getHealth();
        if(beatWatcher>=0&&Math.abs(w-beatWatcher)>1e-3f){
            if(mode==2){
                if(w<beatWatcher){beatLost+=beatWatcher-w;beatBlows++;beatLowest=Math.min(beatLowest,w);
                    if(beatBlows<=3||beatWatcher-w>2||beatBlows%50==0)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.2f -> %.2f at tick %d, %d ticks into the beatdown (blow %d)",beatWatcher,w,now,now-beatSince,beatBlows));}
            }else note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d (%.2f blocks from the caster)",beatWatcher,w,now,watcher.distanceTo(caster)));
        }
        beatWatcher=w;
    }
    /** Only Crazy Diamond's beatdown's script (2.176.0, MP_ONLY=diamondg). */
    static final boolean DIAMONDG_ONLY="diamondg".equals(System.getProperty("botand.mp.only"));
    private int dBeatMode;private long dBeatSince,dBeatReady;private float dBeatWatcher=-1,dBeatLost,dBeatLowest;private int dBeatBlows;private net.minecraft.util.math.Vec3d dBeatAt;
    private boolean dBeatHeld,dBeatEncased,dBeatDown;private net.minecraft.util.math.Vec3d dBeatLast;
    /**
     * Crazy Diamond's beatdown as the server runs it (2.176.0, MP_ONLY=diamondg): as Gold Experience's (the caster's
     * opening punch, the cutscene: how long, how many blows took how much of the watcher's health, its lowest, how far it
     * was moved, when G is ready again), whether the watcher is held, (2.180.0) when the rock closes round it and lets it
     * out (how many ticks into the beatdown, where it is, whether it is incapacitated), when it is incapacitated and no
     * longer, if the server moves it more than 2 blocks in a tick (it should not: it stays pinned where it was), every
     * second of the cutscene and of the rock whether it is evading.
     */
    private void diamondBeat(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        int mode=dev.sangwoo.celestialfall.stand.CrazyDiamondBeatdown.casting(caster)?2:dev.sangwoo.celestialfall.stand.CrazyDiamondBeatdown.opening(caster)?1:0;
        long ready=dev.sangwoo.celestialfall.stand.CrazyDiamondBeatdown.ready(caster);
        if(mode!=dBeatMode){
            if(mode==1&&dBeatMode==0){dBeatSince=now;note(server,String.format(java.util.Locale.ROOT,"diamond beatdown's opening punch begun at tick %d (the caster's stand out %s)",now,((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut()));}
            else if(mode==2){dBeatLost=0;dBeatBlows=0;dBeatLowest=watcher==null?0:watcher.getHealth();dBeatAt=watcher==null?null:watcher.getPos();
                note(server,String.format(java.util.Locale.ROOT,"diamond beatdown's cutscene begun at tick %d, %d ticks after the punch began: the watcher's health %.1f, held %s, the caster held %s",now,now-dBeatSince,watcher==null?0:watcher.getHealth(),
                    watcher!=null&&dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster)));}
            else if(dBeatMode==2)note(server,String.format(java.util.Locale.ROOT,"diamond beatdown's cutscene over at tick %d, %d ticks after the punch began: %d blows took %.1f of the watcher's health, its lowest %.1f, now %.1f; moved %.2f blocks; ready again in %d ticks",now,now-dBeatSince,dBeatBlows,dBeatLost,dBeatLowest,
                watcher==null?0:watcher.getHealth(),watcher==null||dBeatAt==null?0:watcher.getPos().distanceTo(dBeatAt),ready-now));
            else note(server,String.format(java.util.Locale.ROOT,"diamond beatdown's opening punch over at tick %d, %d ticks on, no cutscene; ready again in %d ticks",now,now-dBeatSince,ready-now));
        }else if(ready!=dBeatReady)note(server,String.format(java.util.Locale.ROOT,"diamond beatdown ready again in %d ticks (told at tick %d)",ready-now,now));
        dBeatMode=mode;dBeatReady=ready;
        if(watcher==null)return;
        boolean held=dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher);
        if(held!=dBeatHeld){dBeatHeld=held;note(server,String.format(java.util.Locale.ROOT,"the watcher held %s at tick %d, %d ticks after the punch began (at %.2f %.2f %.2f)",held,now,now-dBeatSince,watcher.getX(),watcher.getY(),watcher.getZ()));}
        boolean encased=dev.sangwoo.celestialfall.stand.CrazyDiamondBeatdown.encased(watcher),down=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher);
        if(encased!=dBeatEncased){dBeatEncased=encased;note(server,String.format(java.util.Locale.ROOT,"the watcher %s at tick %d, %d ticks after the punch began (at %.2f %.2f %.2f, incapacitated %s, health %.1f, evading %s)",encased?"closed in the rock":"out of the rock",now,now-dBeatSince,watcher.getX(),watcher.getY(),watcher.getZ(),down,watcher.getHealth(),dev.sangwoo.celestialfall.combat.CombatManager.untouchable(watcher)));}
        if(down!=dBeatDown){dBeatDown=down;note(server,String.format(java.util.Locale.ROOT,"the watcher incapacitated %s at tick %d, %d ticks after the punch began",down,now,now-dBeatSince));}
        var at=watcher.getPos();
        if(dBeatLast!=null&&at.distanceTo(dBeatLast)>2)note(server,String.format(java.util.Locale.ROOT,"the watcher moved %.2f blocks in a tick at tick %d, %d ticks after the punch began: to %.2f %.2f %.2f (the beatdown %s)",at.distanceTo(dBeatLast),now,now-dBeatSince,at.x,at.y,at.z,mode==2?"going on":"over"));
        dBeatLast=at;
        if((mode==2||encased)&&(now-dBeatSince)%20==0&&dev.sangwoo.celestialfall.combat.CombatManager.untouchable(watcher))note(server,String.format(java.util.Locale.ROOT,"the watcher is evading at tick %d, %d ticks after the punch began (held %s, in the rock %s)",now,now-dBeatSince,held,encased));
        float w=watcher.getHealth();
        if(dBeatWatcher>=0&&Math.abs(w-dBeatWatcher)>1e-3f){
            if(mode==2){
                if(w<dBeatWatcher){dBeatLost+=dBeatWatcher-w;dBeatBlows++;dBeatLowest=Math.min(dBeatLowest,w);
                    if(dBeatBlows<=3||dBeatWatcher-w>2||dBeatBlows%10==0)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.2f -> %.2f at tick %d, %d ticks into the beatdown (blow %d)",dBeatWatcher,w,now,now-dBeatSince,dBeatBlows));}
            }else note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d (%.2f blocks from the caster)",dBeatWatcher,w,now,watcher.distanceTo(caster)));
        }
        dBeatWatcher=w;
    }
    /** Only Stone Free's beatdown's script (2.212.0, MP_ONLY=stoneg). */
    static final boolean STONEG_ONLY="stoneg".equals(System.getProperty("botand.mp.only"));
    private int sBeatMode;private long sBeatSince,sBeatReady,sBeatEnded=-1;private float sBeatWatcher=-1,sBeatLost,sBeatLowest;private int sBeatBlows;private net.minecraft.util.math.Vec3d sBeatAt,sBeatLast;
    private boolean sBeatHeld,sBeatUserHeld;
    /**
     * Stone Free's beatdown as the server runs it (2.212.0, MP_ONLY=stoneg): as Crazy Diamond's (the caster's opening
     * punch, the cutscene: how long, how many blows took how much of the watcher's health, its lowest, how far it was
     * moved, when G is ready again), whether the watcher and the caster are held, where the server puts the watcher when
     * it is sewn (the only time it moves more than 2 blocks in a tick), where it is let go and where it is a second on
     * (off a wall it falls), every second of the cutscene whether it is evading.
     */
    private void stoneBeat(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        int mode=dev.sangwoo.celestialfall.stand.StoneFreeBeatdown.casting(caster)?2:dev.sangwoo.celestialfall.stand.StoneFreeBeatdown.opening(caster)?1:0;
        long ready=dev.sangwoo.celestialfall.stand.StoneFreeBeatdown.ready(caster);
        if(mode!=sBeatMode){
            if(mode==1&&sBeatMode==0){sBeatSince=now;note(server,String.format(java.util.Locale.ROOT,"stone beatdown's opening punch begun at tick %d (the caster's stand out %s)",now,((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut()));}
            else if(mode==2){sBeatLost=0;sBeatBlows=0;sBeatLowest=watcher==null?0:watcher.getHealth();sBeatAt=watcher==null?null:watcher.getPos();
                note(server,String.format(java.util.Locale.ROOT,"stone beatdown's cutscene begun at tick %d, %d ticks after the punch began: the watcher's health %.1f, held %s, the caster held %s",now,now-sBeatSince,watcher==null?0:watcher.getHealth(),
                    watcher!=null&&dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster)));}
            else if(sBeatMode==2){sBeatEnded=now;note(server,String.format(java.util.Locale.ROOT,"stone beatdown's cutscene over at tick %d, %d ticks after the punch began: %d blows took %.1f of the watcher's health, its lowest %.1f, now %.1f; moved %.2f blocks, let go at %.2f %.2f %.2f; ready again in %d ticks",now,now-sBeatSince,sBeatBlows,sBeatLost,sBeatLowest,
                watcher==null?0:watcher.getHealth(),watcher==null||sBeatAt==null?0:watcher.getPos().distanceTo(sBeatAt),watcher==null?0:watcher.getX(),watcher==null?0:watcher.getY(),watcher==null?0:watcher.getZ(),ready-now));}
            else note(server,String.format(java.util.Locale.ROOT,"stone beatdown's opening punch over at tick %d, %d ticks on, no cutscene; ready again in %d ticks",now,now-sBeatSince,ready-now));
        }else if(ready!=sBeatReady)note(server,String.format(java.util.Locale.ROOT,"stone beatdown ready again in %d ticks (told at tick %d)",ready-now,now));
        sBeatMode=mode;sBeatReady=ready;
        boolean userHeld=dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster);
        if(userHeld!=sBeatUserHeld){sBeatUserHeld=userHeld;note(server,String.format(java.util.Locale.ROOT,"the caster held %s at tick %d, %d ticks after the punch began",userHeld,now,now-sBeatSince));}
        if(watcher==null)return;
        boolean held=dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher);
        if(held!=sBeatHeld){sBeatHeld=held;note(server,String.format(java.util.Locale.ROOT,"the watcher held %s at tick %d, %d ticks after the punch began (at %.2f %.2f %.2f)",held,now,now-sBeatSince,watcher.getX(),watcher.getY(),watcher.getZ()));}
        if(sBeatEnded>=0&&now==sBeatEnded+20)note(server,String.format(java.util.Locale.ROOT,"the watcher a second after it was let go at %.2f %.2f %.2f, on the ground %s, health %.1f",watcher.getX(),watcher.getY(),watcher.getZ(),watcher.isOnGround(),watcher.getHealth()));
        var at=watcher.getPos();
        if(sBeatLast!=null&&at.distanceTo(sBeatLast)>2)note(server,String.format(java.util.Locale.ROOT,"the watcher moved %.2f blocks in a tick at tick %d, %d ticks after the punch began: to %.2f %.2f %.2f (the beatdown %s)",at.distanceTo(sBeatLast),now,now-sBeatSince,at.x,at.y,at.z,mode==2?"going on":"over"));
        sBeatLast=at;
        if(mode==2&&(now-sBeatSince)%20==0&&dev.sangwoo.celestialfall.combat.CombatManager.untouchable(watcher))note(server,String.format(java.util.Locale.ROOT,"the watcher is evading at tick %d, %d ticks after the punch began (held %s)",now,now-sBeatSince,held));
        float w=watcher.getHealth();
        if(sBeatWatcher>=0&&Math.abs(w-sBeatWatcher)>1e-3f){
            if(mode==2){
                if(w<sBeatWatcher){sBeatLost+=sBeatWatcher-w;sBeatBlows++;sBeatLowest=Math.min(sBeatLowest,w);
                    if(sBeatBlows<=3||sBeatWatcher-w>2||sBeatBlows%10==0)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.2f -> %.2f at tick %d, %d ticks into the beatdown (blow %d)",sBeatWatcher,w,now,now-sBeatSince,sBeatBlows));}
            }else note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d (%.2f blocks from the caster)",sBeatWatcher,w,now,watcher.distanceTo(caster)));
        }
        sBeatWatcher=w;
    }
    /** Only Gold Experience's giving life's script (2.151.0, MP_ONLY=goldlife). */
    static final boolean GOLDLIFE_ONLY="goldlife".equals(System.getProperty("botand.mp.only"));
    private boolean lifeFrog,lifePunching,lifeHeld;private long lifeReady=-1;private float lifeCaster=-1,lifeWatcher=-1;private String lifeHand;
    private final java.util.Map<java.util.UUID,String> lifeFlies=new java.util.HashMap<>();
    /**
     * Gold Experience's T as the server runs it (2.151.0, MP_ONLY=goldlife): its frog on and off (what the caster's main
     * hand holds then), its punch, when it is ready again, every change of health of the caster and of the watcher, each
     * fly (whose, which part, where about its owner, whether it can be swatted) as it comes and goes and every second
     * between, and whether the server has the watcher incapacitated (knocked down by its own fly).
     */
    private void goldLife(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean frog=dev.sangwoo.celestialfall.stand.GoldExperienceLife.frogOn(caster),punching=dev.sangwoo.celestialfall.stand.GoldExperienceLife.punching(caster);
        long ready=dev.sangwoo.celestialfall.stand.GoldExperienceLife.ready(caster);
        var held=caster.getMainHandStack();String hand=held.isEmpty()?"nothing":net.minecraft.registry.Registries.ITEM.getId(held.getItem())+" x"+held.getCount();
        if(frog!=lifeFrog)note(server,String.format(java.util.Locale.ROOT,"the frog %s at tick %d: the caster's main hand holds %s",frog?"is on":"is off",now,hand));
        else if(!hand.equals(lifeHand))note(server,String.format(java.util.Locale.ROOT,"the caster's main hand holds %s at tick %d",hand,now));
        if(punching!=lifePunching)note(server,String.format(java.util.Locale.ROOT,"the punch %s at tick %d",punching?"thrown":"over",now));
        if(ready!=lifeReady)note(server,ready>Long.MAX_VALUE/8?String.format(java.util.Locale.ROOT,"T waits on its frog or its fly (tick %d)",now):String.format(java.util.Locale.ROOT,"T ready again in %d ticks (told at tick %d)",ready-now,now));
        lifeFrog=frog;lifePunching=punching;lifeReady=ready;lifeHand=hand;
        float h=caster.getHealth();
        if(lifeCaster>=0&&Math.abs(h-lifeCaster)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the caster's health %.1f -> %.1f at tick %d (the frog %s)",lifeCaster,h,now,frog?"on":"off"));
        lifeCaster=h;
        java.util.Set<java.util.UUID> seen=new java.util.HashSet<>();
        for(var e:caster.getServerWorld().iterateEntities()){
            if(!(e instanceof dev.sangwoo.celestialfall.stand.GoldFlyEntity fly)||!fly.isAlive())continue;
            seen.add(fly.getUuid());var o=fly.owner();
            String what=String.format(java.util.Locale.ROOT,"whose %s, part %d, swattable %s",o==null?"nobody":o.getName().getString(),fly.part(),fly.swattable());
            String was=lifeFlies.put(fly.getUuid(),what);
            if(!what.equals(was)||fly.age()%20==0){
                String where="";
                if(o!=null){var f=net.minecraft.util.math.Vec3d.fromPolar(0,dev.sangwoo.celestialfall.stand.GoldFlyEntity.facing(o));var right=new net.minecraft.util.math.Vec3d(-f.z,0,f.x);var d=fly.getPos().add(0,fly.getHeight()/2,0).subtract(o.getPos());
                    var c=fly.getPos().add(0,fly.getHeight()/2,0);
                    where=String.format(java.util.Locale.ROOT,", %.2f ahead %.2f right %.2f up of its owner; at %.2f %.2f %.2f, its owner at %.2f %.2f %.2f head %.1f",d.dotProduct(f),d.dotProduct(right),d.y,c.x,c.y,c.z,o.getX(),o.getY(),o.getZ(),o.getHeadYaw());}
                note(server,String.format(java.util.Locale.ROOT,"fly %s at tick %d, %d ticks old: %s%s",was==null?"born":"",now,fly.age(),what,where));
            }
        }
        for(var it=lifeFlies.keySet().iterator();it.hasNext();){var id=it.next();if(!seen.contains(id)){it.remove();note(server,"a fly gone at tick "+now);}}
        if(watcher==null)return;
        float w=watcher.getHealth();boolean down=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher);
        if(lifeWatcher>=0&&Math.abs(w-lifeWatcher)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d (%.2f blocks from the caster)",lifeWatcher,w,now,watcher.distanceTo(caster)));
        if(down!=lifeHeld)note(server,String.format(java.util.Locale.ROOT,"the watcher incapacitated %s at tick %d (its walking speed %.4f)",down,now,watcher.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));
        lifeWatcher=w;lifeHeld=down;
    }
    /** Only Gold Experience's tree of life's script (2.152.0, MP_ONLY=goldtree). */
    static final boolean GOLDTREE_ONLY="goldtree".equals(System.getProperty("botand.mp.only"));
    private boolean treeHolding,treeStanding,treeSpared;private long treeReady=-1,treeBurstAt=-1;private float treeCaster=-1,treeWatcher=-1;private int treeEntity=-1;
    /**
     * Gold Experience's H as the server runs it (2.152.0, MP_ONLY=goldtree): the caster held with the stand's palm on the
     * ground, the tree standing (its entity, where, how old, whether it still turns blows back), the caster flung (their
     * height over where they stood and how far on, every 2 ticks for two seconds, whether their fall is spared), when it is
     * ready again, every change of health of the caster and of the watcher (with the watcher's distance from the tree).
     */
    private void goldTree(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean holding=dev.sangwoo.celestialfall.stand.GoldExperienceTree.holding(caster),standing=dev.sangwoo.celestialfall.stand.GoldExperienceTree.standing(caster);
        long ready=dev.sangwoo.celestialfall.stand.GoldExperienceTree.ready(caster);boolean spared=dev.sangwoo.celestialfall.stand.GoldExperienceTree.spared(caster);
        if(holding!=treeHolding)note(server,String.format(java.util.Locale.ROOT,"the caster %s at tick %d (at %.2f %.2f %.2f, on the ground %s)",holding?"held with the palm on the ground":"no longer held",now,caster.getX(),caster.getY(),caster.getZ(),caster.isOnGround()));
        dev.sangwoo.celestialfall.stand.GoldTreeEntity tree=null;
        for(var e:caster.getServerWorld().iterateEntities())if(e instanceof dev.sangwoo.celestialfall.stand.GoldTreeEntity t&&t.isAlive())tree=t;
        if(standing!=treeStanding){
            if(standing&&tree!=null){treeBurstAt=now;treeEntity=tree.getId();}
            note(server,standing&&tree!=null?String.format(java.util.Locale.ROOT,"the tree burst up at tick %d: entity %d at %.2f %.2f %.2f facing %.1f, withers at %d, the watcher %.2f blocks from it",now,tree.getId(),tree.getX(),tree.getY(),tree.getZ(),tree.facing(),tree.witherAt(),watcher==null?-1:watcher.distanceTo(tree))
                :String.format(java.util.Locale.ROOT,"the tree gone at tick %d",now));
        }
        if(tree!=null&&tree.age()%20==0)note(server,String.format(java.util.Locale.ROOT,"the tree at tick %d: %d ticks old, still turns blows back %s",now,tree.age(),tree.standing()));
        if(spared!=treeSpared)note(server,String.format(java.util.Locale.ROOT,"the caster's fall %s at tick %d (fall distance %.2f, on the ground %s)",spared?"spared":"no longer spared",now,caster.fallDistance,caster.isOnGround()));
        if(treeBurstAt>=0&&now-treeBurstAt<=40&&(now-treeBurstAt)%2==0){
            note(server,String.format(java.util.Locale.ROOT,"the caster flung at tick %d (+%d): at %.2f %.2f %.2f, speed %.3f up, on the ground %s",now,now-treeBurstAt,caster.getX(),caster.getY(),caster.getZ(),caster.getVelocity().y,caster.isOnGround()));
        }
        if(ready!=treeReady)note(server,String.format(java.util.Locale.ROOT,"H ready again in %d ticks (told at tick %d)",ready-now,now));
        treeHolding=holding;treeStanding=standing;treeReady=ready;treeSpared=spared;
        float h=caster.getHealth();
        if(treeCaster>=0&&Math.abs(h-treeCaster)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the caster's health %.1f -> %.1f at tick %d",treeCaster,h,now));
        treeCaster=h;
        if(watcher==null)return;
        float w=watcher.getHealth();
        var te=treeEntity>=0?caster.getServerWorld().getEntityById(treeEntity):null;
        if(treeWatcher>=0&&Math.abs(w-treeWatcher)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d (%.2f blocks from the caster, %s from the tree)",treeWatcher,w,now,watcher.distanceTo(caster),te==null?"none":String.format(java.util.Locale.ROOT,"%.2f",watcher.distanceTo(te))));
        treeWatcher=w;
    }
    /** Only Gold Experience's healing's script (2.149.0, MP_ONLY=goldheal). */
    static final boolean GOLDHEAL_ONLY="goldheal".equals(System.getProperty("botand.mp.only"));
    private int healMode;private long healReady,healSince;private float healCaster=-1,healWatcher=-1,healGained;private int healBlows;private final java.util.List<Long> healTicks=new java.util.ArrayList<>();
    /**
     * Gold Experience's healing as the server runs it (2.149.0, MP_ONLY=goldheal): as either begins (the caster's walking
     * speed) and ends (how long, what the caster gained and on which ticks), when it is ready again, and every gain and
     * loss of health of the watcher and of the caster outside their own healing.
     */
    private void goldHeal(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        int mode=dev.sangwoo.celestialfall.stand.GoldExperienceHeal.selfing(caster)?2:dev.sangwoo.celestialfall.stand.GoldExperienceHeal.mending(caster)?1:0;
        long ready=dev.sangwoo.celestialfall.stand.GoldExperienceHeal.ready(caster);float h=caster.getHealth();
        if(mode!=healMode){
            if(mode!=0){healSince=now;healGained=0;healTicks.clear();
                note(server,String.format(java.util.Locale.ROOT,"healing %s at tick %d: the caster's stand %s (out %s), its health %.1f, its walking speed %.4f",mode==2?"of the caster begun (Y held)":"of another begun (Y tapped)",now,
                    dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand(),((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut(),h,caster.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));}
            else note(server,String.format(java.util.Locale.ROOT,"healing over at tick %d, %d ticks on: the caster gained %.1f on ticks %s; its health %.1f, its walking speed %.4f; ready again in %d ticks",now,now-healSince,healGained,healTicks,h,
                caster.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED),ready-now));
        }else if(ready!=healReady)note(server,String.format(java.util.Locale.ROOT,"healing ready again in %d ticks (told at tick %d)",ready-now,now));
        if(healCaster>=0&&Math.abs(h-healCaster)>1e-3f){
            if(mode==2||healMode==2){if(h>healCaster){healGained+=h-healCaster;healTicks.add(now-healSince);}else note(server,String.format(java.util.Locale.ROOT,"the caster lost %.1f at tick %d through its healing",healCaster-h,now));}
            else note(server,String.format(java.util.Locale.ROOT,"the caster's health %.1f -> %.1f at tick %d",healCaster,h,now));
        }
        healMode=mode;healReady=ready;healCaster=h;
        if(watcher==null)return;
        float w=watcher.getHealth();
        if(healWatcher>=0&&Math.abs(w-healWatcher)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d (%.2f blocks from the caster)%s",healWatcher,w,now,watcher.distanceTo(caster),mode==1?String.format(java.util.Locale.ROOT,", %d ticks into the tap",now-healSince):""));
        healWatcher=w;
    }
    /** Only Gold Experience's basic attack's script (2.154.0, MP_ONLY=goldm1). */
    static final boolean GOLDM1_ONLY="goldm1".equals(System.getProperty("botand.mp.only"));
    /** Only Crazy Diamond's basic attack's script (2.184.0, MP_ONLY=diamondm1): goldM1 reads its punches then. */
    static final boolean DIAMONDM1_ONLY="diamondm1".equals(System.getProperty("botand.mp.only"));
    /** Only Stone Free's basic attack's script (2.222.0, MP_ONLY=stonem1): goldM1 reads its punches then. */
    static final boolean STONEM1_ONLY="stonem1".equals(System.getProperty("botand.mp.only"));
    /** Only King Crimson's basic attack's script (2.244.0, MP_ONLY=crimsonm1): goldM1 reads its blows then. */
    static final boolean CRIMSONM1_ONLY="crimsonm1".equals(System.getProperty("botand.mp.only"));
    private long m1Start=-1,m1Thrown=-1;private int m1Combo=-1;private boolean m1Landed,m1Air,m1Guard,m1Staggered;private float m1Health=-1;private net.minecraft.util.math.Vec3d m1From;
    /**
     * Gold Experience's punches as the server runs them (2.154.0, MP_ONLY=goldm1): the caster's punch as it begins and
     * lands (which, when it began, the stand out or not, when the attack is ready again after a rest), every loss of
     * health of the watcher (how much, its guard, staggered, how fast it is leaving), its guard and stagger as they come
     * and go, and where the fourth's throw brings it down.
     */
    private void goldM1(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        record P(int combo,long start,boolean landed,long ready){}
        P punch;
        if(DIAMONDM1_ONLY){var d=dev.sangwoo.celestialfall.stand.CrazyDiamondAttack.punch(caster);punch=d==null?null:new P(d.combo(),d.start(),d.landed(),d.ready());}
        else if(STONEM1_ONLY){var d=dev.sangwoo.celestialfall.stand.StoneFreeAttack.punch(caster);punch=d==null?null:new P(d.combo(),d.start(),d.landed(),d.ready());}
        else if(CRIMSONM1_ONLY){var d=dev.sangwoo.celestialfall.stand.KingCrimsonAttack.punch(caster);punch=d==null?null:new P(d.combo(),d.start(),d.landed(),d.ready());}
        else{var g=dev.sangwoo.celestialfall.stand.GoldExperienceAttack.punch(caster);punch=g==null?null:new P(g.combo(),g.start(),g.landed(),g.ready());}
        if(punch!=null&&(punch.start()!=m1Start||punch.combo()!=m1Combo||punch.landed()!=m1Landed)){
            note(server,String.format(java.util.Locale.ROOT,"punch %d %s at tick %d (begun at %d: %d ticks in), the caster's stand %s (out %s), its attack ready again in %d ticks",
                punch.combo(),punch.landed()?"landed":"thrown",now,punch.start(),now-punch.start(),dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand(),
                ((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut(),punch.ready()-now));
            m1Start=punch.start();m1Combo=punch.combo();m1Landed=punch.landed();
        }
        if(watcher==null)return;
        boolean guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),staggered=dev.sangwoo.celestialfall.combat.CombatManager.staggered(watcher);
        if(guard!=m1Guard)note(server,"the watcher's guard "+(guard?"up":"down")+" at tick "+now+(dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher)?" (incapacitated)":""));
        if(staggered!=m1Staggered)note(server,"the watcher "+(staggered?"staggered":"free of its stagger")+" at tick "+now);
        m1Guard=guard;m1Staggered=staggered;
        float h=watcher.getHealth();
        if(m1Health>=0&&h<m1Health-1e-3f){
            note(server,String.format(java.util.Locale.ROOT,"the watcher lost %.1f at tick %d (health %.1f), its guard %s, leaving at %.3f blocks a tick, %.2f blocks from the caster",
                m1Health-h,now,h,guard?"up":"down",watcher.getVelocity().horizontalLength(),watcher.distanceTo(caster)));
            if(punch!=null&&punch.combo()==4&&now-punch.start()<=(DIAMONDM1_ONLY?dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_CONTACT[4]:STONEM1_ONLY?dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_CONTACT[4]:CRIMSONM1_ONLY?dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_CONTACT[4]:dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_CONTACT[4])+1){m1From=watcher.getPos();m1Thrown=now;m1Air=true;}
        }
        m1Health=h;
        if(m1Air&&now>m1Thrown+3&&watcher.isOnGround()){
            note(server,String.format(java.util.Locale.ROOT,"the watcher thrown by the fourth came down %.2f blocks from where it was struck, %d ticks after",watcher.getPos().distanceTo(m1From),now-m1Thrown));m1Air=false;}
    }
    /** Only Gold Experience's overdrive punch's script (2.148.0, MP_ONLY=goldover). */
    static final boolean GOLDOVER_ONLY="goldover".equals(System.getProperty("botand.mp.only"));
    private boolean overPunching,overOut,overHeld;private float overHealth=-1;private long overReady;private net.minecraft.util.math.Vec3d overAt;
    /**
     * Gold Experience's overdrive as the server runs it (2.148.0, MP_ONLY=goldover): the caster's punch as it begins and
     * ends (when it is ready again), every loss of health of the watcher (how much, whether its soul was out), the
     * watcher's soul going out and coming back (how far its body moved meanwhile: the knock back, nothing more), and
     * whether the server has it incapacitated.
     */
    private void goldOver(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean punching=dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive.punching(caster);long ready=dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive.ready(caster);
        if(punching!=overPunching||ready!=overReady)note(server,String.format(java.util.Locale.ROOT,"overdrive punch %s at tick %d: the caster's stand %s (out %s), ready again in %d ticks",punching?"thrown":"not in flight",now,
            dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand(),((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut(),ready-now));
        overPunching=punching;overReady=ready;
        if(watcher==null)return;
        boolean out=dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive.out(watcher),held=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher);
        float h=watcher.getHealth();
        if(overHealth>=0&&h<overHealth-1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher lost %.1f at tick %d (health %.1f), its soul %s, its guard %s",overHealth-h,now,h,out?"out":"in",dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)?"up":"down"));
        overHealth=h;
        if(out&&!overOut){overAt=watcher.getPos();note(server,String.format(java.util.Locale.ROOT,"the watcher's soul is out at tick %d for %d ticks; incapacitated %s; its walking speed %.4f; %.2f blocks from the caster",now,
            dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive.left(watcher),held,watcher.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED),watcher.distanceTo(caster)));}
        if(!out&&overOut)note(server,String.format(java.util.Locale.ROOT,"the watcher's soul is back at tick %d; its body moved %.2f blocks meanwhile (the server's place for it); incapacitated %s; its walking speed %.4f",now,
            overAt==null?-1:watcher.getPos().distanceTo(overAt),held,watcher.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));
        if(held!=overHeld&&!out)note(server,"the watcher incapacitated: "+held+" at tick "+now);
        overOut=out;overHeld=held;
    }
    /** Only Stone Free's R, the punch on a string (2.200.0, MP_ONLY=stonepunch). */
    static final boolean STONEPUNCH_ONLY="stonepunch".equals(System.getProperty("botand.mp.only"));
    private boolean spPunching,spGuard;private long spReady,spBlow=Long.MIN_VALUE;private float spHealth=-1;private net.minecraft.util.math.Vec3d spAt;
    /**
     * The caster's R as the server runs it (2.200.0, MP_ONLY=stonepunch): as it is thrown and over and when it is ready
     * again; the watcher's health as it drops (its guard then, and how far it stood from the caster); where the watcher
     * is from where it stood as it was struck, every other tick for 30 ticks from each blow.
     */
    private void stonePunch(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean punching=dev.sangwoo.celestialfall.stand.StoneFreePunch.punching(caster);long ready=dev.sangwoo.celestialfall.stand.StoneFreePunch.ready(caster);
        if(punching!=spPunching||ready!=spReady)note(server,String.format(java.util.Locale.ROOT,"stone punch %s at tick %d: the caster's stand %s (out %s), ready again in %d ticks",punching?"thrown":"not in flight",now,
            dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand(),((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut(),ready-now));
        spPunching=punching;spReady=ready;
        if(watcher==null)return;
        float h=watcher.getHealth();boolean guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher);
        if(spHealth>=0&&h<spHealth-1e-3f){spBlow=now;spAt=watcher.getPos();
            note(server,String.format(java.util.Locale.ROOT,"the watcher lost %.1f at tick %d (health %.1f), its guard %s, %.2f blocks from the caster",spHealth-h,now,h,guard?"up":"down",watcher.distanceTo(caster)));}
        spHealth=h;
        if(guard!=spGuard)note(server,"the watcher's guard "+(guard?"up":"down")+" at tick "+now);
        spGuard=guard;
        if(spAt!=null&&now-spBlow<=30&&(now-spBlow)%2==0)note(server,String.format(java.util.Locale.ROOT,"the watcher %d ticks after the blow: %.2f flat, %.2f up from where it stood",now-spBlow,
            Math.hypot(watcher.getX()-spAt.x,watcher.getZ()-spAt.z),watcher.getY()-spAt.y));
    }
    /** Only Stone Free's T, the thread that binds and severs (2.205.0, MP_ONLY=stonesever). */
    static final boolean STONESEVER_ONLY="stonesever".equals(System.getProperty("botand.mp.only"));
    private final java.util.Map<UUID,String> svState=new java.util.HashMap<>();private final java.util.Map<UUID,Float> svHealth=new java.util.HashMap<>();
    /**
     * Each player's T as the server runs it (2.205.0, MP_ONLY=stonesever): as any of it changes, whether its thread is
     * out and when it is ready again, whether its arm and its leg are off, whether it bleeds, whether it is bound
     * (incapacitated), its guard, its walking speed, how much of its blows land and its stand; its health as it changes
     * (with what is off and whether it bleeds then).
     */
    private void stoneSever(MinecraftServer server){
        long now=server.getOverworld().getTime();
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=caster(p)?"the caster":"the watcher";
            boolean severing=dev.sangwoo.celestialfall.stand.StoneFreeSever.severing(p),arm=dev.sangwoo.celestialfall.stand.StoneFreeSever.armOff(p),leg=dev.sangwoo.celestialfall.stand.StoneFreeSever.legOff(p),
                bleeding=dev.sangwoo.celestialfall.stand.StoneFreeSever.bleeding(p),bound=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(p),guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(p);
            long ready=dev.sangwoo.celestialfall.stand.StoneFreeSever.ready(p);boolean out=((dev.sangwoo.celestialfall.stand.StandHolder)p).botand$isStandOut();
            String state=severing+"/"+ready+"/"+arm+"/"+leg+"/"+bleeding+"/"+bound+"/"+guard+"/"+out+"/"+Math.round(p.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)*10000);
            if(!state.equals(svState.put(p.getUuid(),state)))note(server,String.format(java.util.Locale.ROOT,"stone T at tick %d: %s's thread %s, ready again in %d ticks; its arm %s, its leg %s, bleeding %s, bound %s, its guard %s; its walking speed %.4f, its blows land x%.2f; its stand %s (out %s)",
                now,who,severing?"out":"in",ready-now,arm?"off":"on",leg?"off":"on",bleeding,bound,guard?"up":"down",p.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED),
                dev.sangwoo.celestialfall.stand.StoneFreeSever.factor(p),dev.sangwoo.celestialfall.progression.ProgressManager.profile(p).stand(),out));
            float h=p.getHealth();Float was=svHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d (health %.1f): its arm %s, its leg %s, bleeding %s, its guard %s",who,h<was?"lost":"gained",Math.abs(h-was),now,h,arm?"off":"on",leg?"off":"on",bleeding,guard?"up":"down"));
        }
    }
    /** Only King Crimson's R, tapped and held (2.235.0, MP_ONLY=crimsonr). */
    static final boolean CRIMSONR_ONLY="crimsonr".equals(System.getProperty("botand.mp.only"));
    private final java.util.Map<UUID,String> crState=new java.util.HashMap<>();private final java.util.Map<UUID,Float> crHealth=new java.util.HashMap<>();private net.minecraft.util.math.Vec3d crFrom;private String crWhere="";
    /**
     * Each player's R as the server runs it (2.235.0, MP_ONLY=crimsonr): as any of it changes, whether their stand is
     * throwing its punch and when R is ready again, their hold (its phase: 1 the time being erased, 2 jumped, 3 the arm
     * through them, 4 out; what whom it is for did: 0 a skill, 1 gone some way, 2 a guard, 3 nothing), whether a hold has
     * them, whether they are bound, staggered and guarding, the hole and the bleeding, their stand; their health as it
     * changes. While a hold is on, where the watcher stands from the caster and from where it was as the hold began, as
     * that changes.
     */
    private void crimsonR(MinecraftServer server){
        long now=server.getOverworld().getTime();ServerPlayerEntity c=null,w=null;
        for(var p:server.getPlayerManager().getPlayerList()){
            if(caster(p))c=p;else w=p;
            String who=caster(p)?"the caster":"the watcher";
            long[] e=dev.sangwoo.celestialfall.stand.KingCrimsonErase.describe(p),hole=dev.sangwoo.celestialfall.stand.KingCrimsonWound.state(p);
            boolean punching=dev.sangwoo.celestialfall.stand.KingCrimsonPunch.punching(p),held=dev.sangwoo.celestialfall.stand.KingCrimsonErase.held(p),bound=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(p),
                staggered=dev.sangwoo.celestialfall.combat.CombatManager.staggered(p),guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(p),bleeding=dev.sangwoo.celestialfall.stand.KingCrimsonWound.bleeding(p),
                out=((dev.sangwoo.celestialfall.stand.StandHolder)p).botand$isStandOut(),outside=dev.sangwoo.celestialfall.stand.KingCrimsonErase.outside(p);
            long ready=dev.sangwoo.celestialfall.stand.KingCrimsonPunch.ready(p);
            String state=punching+"/"+ready+"/"+(e==null?"-":e[0]+","+e[5])+"/"+held+"/"+bound+"/"+staggered+"/"+guard+"/"+(hole==null?"-":hole[0]+"")+"/"+bleeding+"/"+out+"/"+outside;
            if(!state.equals(crState.put(p.getUuid(),state)))note(server,String.format(java.util.Locale.ROOT,"crimson R at tick %d: %s's punch %s, ready again in %d; hold %s%s; held %s, bound %s, staggered %s, its guard %s; hole %s, bleeding %s; its stand %s (out %s); at %.2f %.2f %.2f yaw %.0f",
                now,who,punching?"thrown":"-",ready-now,e==null?"none":"phase "+e[0]+" (begun "+(now-e[1])+" ago, they did "+e[5]+")",outside?", outside of time":"",held,bound,staggered,guard?"up":"down",hole==null?"none":"open "+(now-hole[0]),bleeding,
                dev.sangwoo.celestialfall.progression.ProgressManager.profile(p).stand(),out,p.getX(),p.getY(),p.getZ(),p.getYaw()));
            float h=p.getHealth();Float was=crHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d (health %.1f): held %s, bleeding %s, its guard %s",who,h<was?"lost":"gained",Math.abs(h-was),now,h,held,bleeding,guard?"up":"down"));
        }
        long[] on=c==null?null:dev.sangwoo.celestialfall.stand.KingCrimsonErase.describe(c);
        if(on==null||w==null){crFrom=null;return;}
        if(crFrom==null)crFrom=w.getPos();
        var d=w.getPos().subtract(c.getPos());var f=net.minecraft.util.math.Vec3d.fromPolar(0,w.getYaw());
        String where=String.format(java.util.Locale.ROOT,"the watcher %.2f off the caster (%.2f before its own back, %.2f up), %.2f from where the hold found it",Math.hypot(d.x,d.z),d.x*f.x+d.z*f.z,d.y,Math.hypot(w.getX()-crFrom.x,w.getZ()-crFrom.z));
        if(!where.equals(crWhere)){crWhere=where;note(server,"tick "+now+": "+where);}
    }
    /** Only King Crimson's E, the heavy blows (2.241.0, MP_ONLY=crimsonheavy), or what they knock away (MP_ONLY=crimsonfar). */
    static final boolean CRIMSONHEAVY_ONLY="crimsonheavy".equals(System.getProperty("botand.mp.only"))||"crimsonfar".equals(System.getProperty("botand.mp.only"));
    private final java.util.Map<UUID,String> cvState=new java.util.HashMap<>();private final java.util.Map<UUID,Float> cvHealth=new java.util.HashMap<>();private final java.util.Map<Integer,String> cvArrows=new java.util.HashMap<>();private net.minecraft.util.math.Vec3d cvAt;
    /**
     * Each player's E as the server runs it (2.241.0, MP_ONLY=crimsonheavy): as any of it changes, whether their stand is at
     * its blows, when they began and when E is ready again, whether they are staggered, bound (a guard broken) and guarding,
     * whether they look into the time erased (Y), whether X Chara's weakening is on them and whether they are held where they stand
     * (KagenoManager.frozen); their health as it changes; the watcher's place from the caster while it
     * goes more than a quarter of a block a tick; and each arrow: whose it is and which way it goes.
     */
    private void crimsonE(MinecraftServer server){
        long now=server.getOverworld().getTime();ServerPlayerEntity c=null,w=null;
        for(var p:server.getPlayerManager().getPlayerList()){
            if(caster(p))c=p;else w=p;String who=caster(p)?"the caster":"the watcher";
            boolean on=dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.striking(p),staggered=dev.sangwoo.celestialfall.combat.CombatManager.staggered(p),bound=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(p),
                guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(p),out=((dev.sangwoo.celestialfall.stand.StandHolder)p).botand$isStandOut(),away=dev.sangwoo.celestialfall.stand.KingCrimsonClone.away(p);
            long begun=dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.begun(p),ready=dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.ready(p);
            boolean weak=dev.sangwoo.celestialfall.xchara.XCharaWeaken.weakened(p),held=dev.sangwoo.celestialfall.stand.KagenoManager.frozen(p);
            String state=on+"/"+(on?begun:0)+"/"+ready+"/"+staggered+"/"+bound+"/"+guard+"/"+out+"/"+away+"/"+weak+"/"+held;
            if(!state.equals(cvState.put(p.getUuid(),state)))note(server,String.format(java.util.Locale.ROOT,"crimson E at tick %d: %s's blows %s, ready again in %d; staggered %s, bound %s, its guard %s; its stand %s (out %s)%s%s%s; at %.2f %.2f %.2f yaw %.0f",
                now,who,on?"on ("+(now-begun)+" ticks in)":"off",Math.max(0,ready-now),staggered,bound,guard?"up":"down",dev.sangwoo.celestialfall.progression.ProgressManager.profile(p).stand(),out,away?", away in the time erased":"",weak?", weakened true":"",held?", held true":"",p.getX(),p.getY(),p.getZ(),p.getYaw()));
            float h=p.getHealth();Float was=cvHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d%s (health %.1f), its guard %s",who,h<was?"lost":"gained",Math.abs(h-was),now,c!=null&&dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.striking(c)?", "+(now-dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.begun(c))+" ticks into the caster's E":"",h,guard?"up":"down"));
        }
        if(c!=null&&w!=null){
            var at=w.getPos();
            if(cvAt!=null&&cvAt.distanceTo(at)>.25){var d=at.subtract(c.getPos());note(server,String.format(java.util.Locale.ROOT,"tick %d: the watcher %.2f off the caster, %.2f up (%.2f in this tick)",now,Math.hypot(d.x,d.z),d.y,cvAt.distanceTo(at)));}
            cvAt=at;
            for(var a:c.getServerWorld().getEntitiesByClass(net.minecraft.entity.projectile.ArrowEntity.class,c.getBoundingBox().expand(40),a->true)){
                var d=a.getPos().subtract(c.getPos());var v=a.getVelocity();String told=(a.getOwner()==null?"no one's":a.getOwner()==c?"the caster's":"another's")+(v.length()<.05?", still":v.x*d.x+v.z*d.z<0?", coming at the caster":", going away");
                if(!told.equals(cvArrows.put(a.getId(),told)))note(server,String.format(java.util.Locale.ROOT,"arrow %d at tick %d: %s, (%.2f, %.2f, %.2f) from the caster, %.2f a tick",a.getId(),now,told,d.x,d.y,d.z,v.length()));
            }
        }
    }
    private final java.util.Map<UUID,Integer> lastOf=new java.util.HashMap<>();
    /**
     * (2.243.0, MP_LAST=8,9,10) The caster's T begun by the server itself once all of the very tick is over in which the
     * watcher's R is so many old, one age for each R in turn ("-": none): a client cannot press on a tick of the server's. It is
     * run between that tick and the next as a key's packet is (this check's own tick comes before Kageno's). His time stops at
     * KagenoRules.R_GRAY; T begun after the tick before that is the last there is.
     */
    private void atTheLast(MinecraftServer server,KagenoManager.Cast c){
        String all=System.getProperty("botand.mp.last","");if(all.isBlank()||caster(c.player))return;
        String[] ages=all.trim().split("\\s*,\\s*");int nth=lastOf.computeIfAbsent(c.id,k->lastOf.size());
        if(nth>=ages.length||ages[nth].equals("-")||c.age()!=Integer.parseInt(ages[nth]))return;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))
            server.send(new net.minecraft.server.ServerTask(server.getTicks(),()->note(server,"R number "+(nth+1)+" was "+c.age()+" ticks old in the tick just over (its time stops at "+KagenoRules.R_GRAY+"): the caster's T begun now: "+dev.sangwoo.celestialfall.stand.KingCrimsonCounter.start(p))));
    }
    /** Only King Crimson's T, the counter foreseen (2.242.0, MP_ONLY=crimsoncounter). */
    static final boolean CRIMSONCOUNTER_ONLY=String.valueOf(System.getProperty("botand.mp.only")).startsWith("crimsoncounter");
    private final java.util.Map<UUID,net.minecraft.util.math.Vec3d> ctAt=new java.util.HashMap<>();
    /**
     * Each player's T as the server runs it (2.242.0, MP_ONLY=crimsoncounter): as any of it changes, how far on it is (0 none,
     * 1 it foresees, 2 a blow is caught, 3 time has jumped, 4 its hand is down), when each came, when it is ready again, whether
     * they are staggered, able to do nothing (and may get out of it by their evasive), guarding, how fast they are against their
     * own speed and their stand; their health as it changes; every step of theirs of more than a quarter of a block in a tick,
     * and how far they walk while their counter has failed.
     */
    private void crimsonT(MinecraftServer server){
        long now=server.getOverworld().getTime();ServerPlayerEntity c=null,w=null;
        for(var p:server.getPlayerManager().getPlayerList()){
            if(caster(p))c=p;else w=p;String who=caster(p)?"the caster":"the watcher";
            long[] d=dev.sangwoo.celestialfall.stand.KingCrimsonCounter.describe(p);
            boolean staggered=dev.sangwoo.celestialfall.combat.CombatManager.staggered(p),bound=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(p),guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(p),
                failing=dev.sangwoo.celestialfall.stand.KingCrimsonCounter.failing(p),out=((dev.sangwoo.celestialfall.stand.StandHolder)p).botand$isStandOut(),cinematic=dev.sangwoo.celestialfall.combat.CombatManager.cinematic(p);
            var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);double fast=speed.getValue()/speed.getBaseValue();
            java.util.function.LongFunction<String> when=x->x<0?"-":(x-now)+"";
            String state=(d==null?"never":d[0]+"/"+d[1]+"/"+d[2]+"/"+d[3]+"/"+d[4]+"/"+d[5]+"/"+d[6]+"/"+d[7])+"|"+staggered+bound+guard+failing+out+cinematic+String.format(java.util.Locale.ROOT,"%.2f",fast);
            if(!state.equals(cvState.put(p.getUuid(),state)))note(server,String.format(java.util.Locale.ROOT,"crimson T at tick %d: %s's %s; staggered %s, able to do nothing %s%s, its guard %s, speed x%.2f; its stand %s (out %s)%s; at %.2f %.2f %.2f yaw %.0f",now,who,
                d==null?"never used":String.format(java.util.Locale.ROOT,"phase %d, begun %s, caught %s, jumped %s, down %s, failed %s (ticks from now), ready in %d",d[0],when.apply(d[1]),when.apply(d[2]),when.apply(d[3]),when.apply(d[4]),when.apply(d[5]),Math.max(0,d[6]-now)),
                staggered,bound,failing?" (its counter failed: no evasive)":"",guard?"up":"down",fast,ProgressManager.profile(p).stand(),out,cinematic?", IN A CUTSCENE":"",p.getX(),p.getY(),p.getZ(),p.getYaw()));
            float h=p.getHealth();Float was=cvHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d (health %.1f), its guard %s",who,h<was?"lost":"gained",Math.abs(h-was),now,h,guard?"up":"down"));
            var at=p.getPos();var last=ctAt.put(p.getUuid(),at);
            if(last!=null&&(last.distanceTo(at)>.25||failing&&last.distanceTo(at)>1e-3))note(server,String.format(java.util.Locale.ROOT,"tick %d: %s moved %.3f to %.2f %.2f %.2f",now,who,last.distanceTo(at),at.x,at.y,at.z));
        }
        if(c!=null&&w!=null&&dev.sangwoo.celestialfall.stand.KingCrimsonCounter.on(c)){
            var d=c.getPos().subtract(w.getPos());var f=net.minecraft.util.math.Vec3d.fromPolar(0,w.getYaw());
            note(server,String.format(java.util.Locale.ROOT,"tick %d: the caster %.2f from the watcher, %.2f behind its back",now,Math.hypot(d.x,d.z),-(d.x*f.x+d.z*f.z)));
        }
    }
    /** Only King Crimson's H, the Epitaph (2.239.0, MP_ONLY=crimsonepitaph). */
    static final boolean CRIMSONEPITAPH_ONLY="crimsonepitaph".equals(System.getProperty("botand.mp.only"));
    private final java.util.Map<UUID,String> chState=new java.util.HashMap<>();private final java.util.Map<UUID,Float> chHealth=new java.util.HashMap<>();
    /**
     * Each player's H as the server runs it (2.239.0, MP_ONLY=crimsonepitaph): as any of it changes, whether they look
     * into the future (since when, until when, ready again when, how many they took), whether they are taken (whether
     * what will be of them is told now, which future it is), how fast they are against their own speed, whether they are
     * staggered, their stand; their health as it changes; where one who is taken stands, every tick ("real": the server's
     * tick, where, which way: held to the "plan" lines of the caster's client).
     */
    private void crimsonH(MinecraftServer server){
        long now=server.getOverworld().getTime();
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=caster(p)?"the caster":"the watcher";
            double[] d=dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.describe(p),t=dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.describeTaken(p);
            var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);boolean quick=speed.getModifier(dev.sangwoo.celestialfall.stand.KingCrimsonEpitaph.SPEED)!=null;
            boolean staggered=dev.sangwoo.celestialfall.combat.CombatManager.staggered(p),out=((StandHolder)p).botand$isStandOut();
            String state=(d==null?"-":(long)d[0]+"/"+(long)d[1]+"/"+(long)d[2]+"/"+(long)d[3]+"/"+(long)d[4])+"|"+(t==null?"-":(long)t[0]+"/"+(long)t[1])+"|"+quick+"|"+staggered+"|"+out+"|"+p.isAlive();
            if(!state.equals(chState.put(p.getUuid(),state)))note(server,String.format(java.util.Locale.ROOT,"crimson H at tick %d: %s %s; %s; speed x%.2f of its base%s; staggered %s; its stand %s out %s; alive %s; at %.2f %.2f %.2f",
                now,who,d==null?"has never used it":String.format(java.util.Locale.ROOT,"%s (from %d to %d, ready again %+d from now, %d taken)",d[0]>0?"looks into the future":"does not",(long)d[1],(long)d[2],(long)d[3]-now,(long)d[4]),
                t==null?"in its own hands":"TAKEN, its future told "+(t[0]>0)+", #"+(long)t[1],speed.getValue()/speed.getBaseValue(),quick?" (the Epitaph's)":"",staggered,ProgressManager.profile(p).stand(),out,p.isAlive(),p.getX(),p.getY(),p.getZ()));
            float h=p.getHealth();Float was=chHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d (health %.1f)",who,h<was?"lost":"gained",Math.abs(h-was),now,h));
            if(t!=null)note(server,String.format(java.util.Locale.ROOT,"real %d %.3f %.3f %.3f %.0f",now,p.getX(),p.getY(),p.getZ(),p.getYaw()));
        }
    }
    /** Only the time erased of whoever strikes King Crimson's clone (2.238.0, MP_ONLY=crimsonskip). */
    static final boolean CRIMSONSKIP_ONLY="crimsonskip".equals(System.getProperty("botand.mp.only"));
    /** Only King Crimson's Y, the clone and the time erased (2.236.0, MP_ONLY=crimsony). */
    static final boolean CRIMSONY_ONLY="crimsony".equals(System.getProperty("botand.mp.only"));
    private final java.util.Map<UUID,String> cyState=new java.util.HashMap<>();private final java.util.Map<UUID,Float> cyHealth=new java.util.HashMap<>();
    /**
     * Each player's Y as the server runs it (2.236.0, MP_ONLY=crimsony): as any of it changes, whether they are away in the
     * time they erased (since when, ready again when), whether nothing reaches them, where their body stands (the clone)
     * and where they are, whether they are staggered, their stand; their health as it changes.
     */
    private void crimsonY(MinecraftServer server){
        long now=server.getOverworld().getTime();
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=caster(p)?"the caster":"the watcher";
            double[] d=dev.sangwoo.celestialfall.stand.KingCrimsonClone.describe(p);
            boolean away=dev.sangwoo.celestialfall.stand.KingCrimsonClone.away(p),outside=dev.sangwoo.celestialfall.stand.KingCrimsonClone.outside(p),staggered=dev.sangwoo.celestialfall.combat.CombatManager.staggered(p),out=((StandHolder)p).botand$isStandOut();
            String state=(d==null?"-":(long)d[1]+"/"+(long)d[2])+"/"+away+"/"+outside+"/"+staggered+"/"+out;
            if(!state.equals(cyState.put(p.getUuid(),state)))note(server,String.format(java.util.Locale.ROOT,"crimson Y at tick %d: %s %s%s; nothing reaches it %s, staggered %s; its stand out %s; its body at %.2f %.2f %.2f%s",
                now,who,away?"away in the time erased, begun "+(now-(long)d[1])+" ago":"here",d==null?"":", ready again in "+((long)d[2]-now),outside,staggered,out,p.getX(),p.getY(),p.getZ(),
                d==null?"":String.format(java.util.Locale.ROOT,", itself at %.2f %.2f %.2f",d[6],d[7],d[8])));
            float h=p.getHealth();Float was=cyHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d (health %.1f), away %s",who,h<was?"lost":"gained",Math.abs(h-was),now,h,away));
        }
    }
    /** Only Stone Free's H, the lasso (2.209.0, MP_ONLY=stonelasso). */
    static final boolean STONELASSO_ONLY="stonelasso".equals(System.getProperty("botand.mp.only"));
    private final java.util.Map<UUID,String> snState=new java.util.HashMap<>();private final java.util.Map<UUID,Float> snHealth=new java.util.HashMap<>();
    /**
     * Each player's H as the server runs it (2.209.0, MP_ONLY=stonelasso): as any of it changes, its lasso (its phase:
     * 1 thrown, 2 swinging, 0 neither; the ticks from its start to its catch, to its end and to ready again; whom it
     * caught), whether a lasso holds them, whether they are bound (incapacitated) and held where they stand (frozen),
     * their guard and their stand; each one's health as it changes (with how far it has fallen); every tick while a lasso
     * holds the watcher, where it stands from the caster (ahead and to the right of the way the caster faces, and up).
     */
    private void stoneLasso(MinecraftServer server){
        long now=server.getOverworld().getTime();ServerPlayerEntity c=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))c=p;
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=caster(p)?"the caster":"the watcher";
            long[] d=StoneFreeLasso.describe(p);
            boolean caught=StoneFreeLasso.caught(p),bound=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(p),guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(p);
            boolean held=StoneFreeLasso.holding(p),out=((StandHolder)p).botand$isStandOut();
            String lasso=d==null?"none":String.format(java.util.Locale.ROOT,"phase %d (started at %d: %s, ends %+d from now, ready again %+d from now), whom it caught %d",d[0],d[1],
                d[2]<d[1]?"no one caught":"caught "+(d[2]-d[1])+" ticks in",d[3]-now,d[4]-now,d[5]);
            String shape=(d==null?"none":d[0]+"/"+d[1]+"/"+d[2]+"/"+d[3]+"/"+d[4]+"/"+d[5])+"/"+caught+"/"+bound+"/"+held+"/"+guard+"/"+out;
            if(!shape.equals(snState.put(p.getUuid(),shape)))note(server,String.format(java.util.Locale.ROOT,"stone H at tick %d: %s's lasso %s; a lasso holds it %s, bound %s, held where it stands %s, its guard %s; its stand %s (out %s)",
                now,who,lasso,caught,bound,held,guard?"up":"down",ProgressManager.profile(p).stand(),out));
            float h=p.getHealth();Float was=snHealth.put(p.getUuid(),h);
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d (health %.1f): a lasso holds it %s, its guard %s, fallen %.2f",who,h<was?"lost":"gained",Math.abs(h-was),now,h,caught,guard?"up":"down",p.fallDistance));
        }
        if(c==null)return;
        for(var p:server.getPlayerManager().getPlayerList()){
            if(p==c||!StoneFreeLasso.caught(p))continue;
            var f=net.minecraft.util.math.Vec3d.fromPolar(0,c.getYaw());var right=new net.minecraft.util.math.Vec3d(-f.z,0,f.x);var dd=p.getPos().subtract(c.getPos());
            note(server,String.format(java.util.Locale.ROOT,"the watcher held by the lasso at tick %d: %.2f ahead of the caster, %.2f to its right, %.2f up",now,dd.dotProduct(f),dd.dotProduct(right),dd.y));
        }
    }
    /** Only Stone Free's H, the Möbius strip, and the lasso by its command (2.210.0, MP_ONLY=stonemobius). */
    static final boolean STONEMOBIUS_ONLY="stonemobius".equals(System.getProperty("botand.mp.only"));
    private final java.util.Map<UUID,String> smState=new java.util.HashMap<>();private final java.util.Map<UUID,Float> smHealth=new java.util.HashMap<>();private final java.util.Map<UUID,float[]> smHealed=new java.util.HashMap<>();
    /**
     * Each player's H as the server runs it (2.210.0, MP_ONLY=stonemobius): as any of it changes, its Möbius strip (on;
     * the ticks from its start, to ready again; what it has taken in; how many blows slid along it), whether a blow of
     * another's would slide along it now, whether they are staggered or bound, their guard and their stand; each one's
     * health as it changes (with how far the watcher is from the caster then, and its guard). (2.211.0) The strip's healing
     * (gains of under .2 a tick while it holds) told each second, summed, and as it stops.
     */
    private void stoneMobius(MinecraftServer server){
        long now=server.getOverworld().getTime();ServerPlayerEntity c=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))c=p;
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=caster(p)?"the caster":"the watcher";
            long[] d=dev.sangwoo.celestialfall.stand.StoneFreeMobius.describe(p);
            boolean wearing=dev.sangwoo.celestialfall.stand.StoneFreeMobius.wearing(p),stunned=dev.sangwoo.celestialfall.combat.HitStun.stunned(p);
            boolean bound=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(p),guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(p),out=((StandHolder)p).botand$isStandOut();
            String strip=d==null?"none":String.format(java.util.Locale.ROOT,"on %d (started at %d, ready again %+d from now), taken in %.2f, %d slid",d[0],d[1],d[2]-now,d[3]/100f,d[4]);
            String shape=(d==null?"none":d[0]+"/"+d[1]+"/"+d[2]+"/"+d[3]+"/"+d[4])+"/"+wearing+"/"+stunned+"/"+bound+"/"+guard+"/"+out;
            if(!shape.equals(smState.put(p.getUuid(),shape)))note(server,String.format(java.util.Locale.ROOT,"stone Möbius at tick %d: %s's strip %s; wearing it %s, staggered %s, bound %s, its guard %s; its stand %s (out %s)",
                now,who,strip,wearing,stunned,bound,guard?"up":"down",ProgressManager.profile(p).stand(),out));
            float h=p.getHealth();Float was=smHealth.put(p.getUuid(),h);
            float[] healed=smHealed.computeIfAbsent(p.getUuid(),k->new float[2]);
            if(was!=null&&wearing&&h>was&&h-was<.2f){
                // (2.211.0) the strip's healing, a tenth a tick: summed, told each second
                healed[0]+=h-was;healed[1]++;
                if(healed[1]>=20){note(server,String.format(java.util.Locale.ROOT,"%s healed %.2f over %d ticks to tick %d (health %.1f)",who,healed[0],(int)healed[1],now,h));healed[0]=healed[1]=0;}
                continue;
            }
            if(healed[1]>0&&(!wearing||was!=null&&Math.abs(h-was)>1e-3f)){note(server,String.format(java.util.Locale.ROOT,"%s healed %.2f over %d ticks to tick %d",who,healed[0],(int)healed[1],now));healed[0]=healed[1]=0;}
            if(was!=null&&Math.abs(h-was)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"%s %s %.1f at tick %d (health %.1f): %.2f blocks from the caster, its guard %s",who,h<was?"lost":"gained",Math.abs(h-was),now,h,
                c==null?-1:p.distanceTo(c),guard?"up":"down"));
        }
    }
    /** Only Stone Free's Y, the thread body and the sewing (2.202.0, MP_ONLY=stoney). */
    static final boolean STONEY_ONLY="stoney".equals(System.getProperty("botand.mp.only"));
    private String syState="";private float syHealth=-1,syWatcher=-1;private boolean syGuard,syStunned;
    /**
     * The caster's Y as the server runs it (2.202.0, MP_ONLY=stoney): its thread body (on, how many basic attacks more
     * go through, ready again) and its sewing (on, ready again, its walking speed) as they change; the caster's health
     * as it changes (with its thread body, its sewing, its guard and whether it is staggered then, and the watcher's
     * stand); its guard and its stagger as they change; the watcher's health as it drops.
     */
    private void stoneY(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean on=dev.sangwoo.celestialfall.stand.StoneFreeBody.unravelled(caster),sewing=dev.sangwoo.celestialfall.stand.StoneFreeBody.sewing(caster);
        int left=dev.sangwoo.celestialfall.stand.StoneFreeBody.left(caster);
        long ready=dev.sangwoo.celestialfall.stand.StoneFreeBody.ready(caster),sewReady=dev.sangwoo.celestialfall.stand.StoneFreeBody.sewReady(caster);
        boolean out=((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut();
        String state=on+"/"+left+"/"+ready+"/"+sewing+"/"+sewReady+"/"+out;
        if(!state.equals(syState))note(server,String.format(java.util.Locale.ROOT,"stone Y at tick %d: the thread body %s (%d more go through), ready again in %d ticks; the sewing %s, ready again in %d ticks; the caster's stand %s (out %s), its walking speed %.4f",
            now,on?"on":"off",left,ready-now,sewing?"on":"off",sewReady-now,dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand(),out,
            caster.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));
        syState=state;
        boolean guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(caster),stunned=dev.sangwoo.celestialfall.combat.HitStun.stunned(caster);
        float h=caster.getHealth();
        if(syHealth>=0&&Math.abs(h-syHealth)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the caster %s %.1f at tick %d (health %.1f): its thread body %s (%d more go through), its sewing %s, its guard %s, staggered %s; the watcher's stand %s (out %s)",
            h<syHealth?"lost":"gained",Math.abs(h-syHealth),now,h,on?"on":"off",left,sewing?"on":"off",guard?"up":"down",stunned,
            watcher==null?"none":dev.sangwoo.celestialfall.progression.ProgressManager.profile(watcher).stand(),watcher!=null&&((dev.sangwoo.celestialfall.stand.StandHolder)watcher).botand$isStandOut()));
        syHealth=h;
        if(guard!=syGuard)note(server,"the caster's guard "+(guard?"up":"down")+" at tick "+now);
        if(stunned!=syStunned)note(server,"the caster "+(stunned?"staggered":"staggered no more")+" at tick "+now);
        syGuard=guard;syStunned=stunned;
        if(watcher==null)return;
        float w=watcher.getHealth();
        if(syWatcher>=0&&w<syWatcher-1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher lost %.1f at tick %d (health %.1f)",syWatcher-w,now,w));
        syWatcher=w;
    }
    /** Only Crazy Diamond's R, the blow that comes back (2.171.0, MP_ONLY=diamondpunch). */
    static final boolean DIAMONDPUNCH_ONLY="diamondpunch".equals(System.getProperty("botand.mp.only"));
    private boolean dpPunching,dpHeld,dpGuard;private long dpReady,dpBlow=Long.MIN_VALUE;private float dpHealth=-1;private net.minecraft.util.math.Vec3d dpAt;
    /**
     * The caster's R as the server runs it (2.171.0, MP_ONLY=diamondpunch): as it is thrown and over and when it is
     * ready again; the watcher's health as it drops (and its guard then); where the watcher is from where it stood as
     * it was struck, every other tick for 40 ticks from each blow, and whether a piece of the floor drags it (held).
     */
    private void diamondPunch(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean punching=dev.sangwoo.celestialfall.stand.CrazyDiamondPunch.punching(caster);long ready=dev.sangwoo.celestialfall.stand.CrazyDiamondPunch.ready(caster);
        if(punching!=dpPunching||ready!=dpReady)note(server,String.format(java.util.Locale.ROOT,"diamond punch %s at tick %d: the caster's stand %s (out %s), ready again in %d ticks",punching?"thrown":"not in flight",now,
            dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand(),((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut(),ready-now));
        dpPunching=punching;dpReady=ready;
        if(watcher==null)return;
        float h=watcher.getHealth();boolean guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher);
        if(dpHealth>=0&&h<dpHealth-1e-3f){dpBlow=now;dpAt=watcher.getPos();
            note(server,String.format(java.util.Locale.ROOT,"the watcher lost %.1f at tick %d (health %.1f), its guard %s, %.2f blocks from the caster",dpHealth-h,now,h,guard?"up":"down",watcher.distanceTo(caster)));}
        dpHealth=h;
        if(guard!=dpGuard)note(server,"the watcher's guard "+(guard?"up":"down")+" at tick "+now);
        dpGuard=guard;
        boolean held=dev.sangwoo.celestialfall.stand.CrazyDiamondPunch.held(watcher);
        if(held!=dpHeld)note(server,String.format(java.util.Locale.ROOT,"the watcher %s by a piece of the floor at tick %d, at %.2f %.2f %.2f",held?"dragged":"let go",now,watcher.getX(),watcher.getY(),watcher.getZ()));
        dpHeld=held;
        if(dpAt!=null&&now-dpBlow<=40&&(now-dpBlow)%2==0)note(server,String.format(java.util.Locale.ROOT,"the watcher %d ticks after the blow: %.2f flat, %.2f up from where it stood%s",now-dpBlow,
            Math.hypot(watcher.getX()-dpAt.x,watcher.getZ()-dpAt.z),watcher.getY()-dpAt.y,held?" (dragged)":""));
    }
    /** Only Crazy Diamond's restoration mode (2.172.0, MP_ONLY=diamondmode). */
    static final boolean DIAMONDMODE_ONLY="diamondmode".equals(System.getProperty("botand.mp.only"));
    private boolean dmOn,dmCalling;private float dmHealth=-1;
    /**
     * The caster's restoration mode as the server runs it (2.172.0, MP_ONLY=diamondmode): the mode as it changes (with
     * whether the stand is out and its user alive), a call as it begins and ends, and the watcher's health as it rises.
     */
    private void diamondMode(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean on=dev.sangwoo.celestialfall.stand.CrazyDiamondMode.on(caster);
        if(on!=dmOn)note(server,String.format(java.util.Locale.ROOT,"restoration mode %s at tick %d: the stand %s, the caster %s",on?"on":"off",now,
            ((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut()?"out":"in",caster.isAlive()?"alive":"dead"));
        dmOn=on;
        boolean calling=dev.sangwoo.celestialfall.stand.CrazyDiamondPunch.restoring(caster);
        if(calling!=dmCalling)note(server,String.format(java.util.Locale.ROOT,"the caster's call %s at tick %d",calling?"on":"over",now));
        dmCalling=calling;
        if(watcher==null)return;
        float h=watcher.getHealth();
        if(dmHealth>=0&&h>dmHealth+1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher healed %.1f at tick %d (health %.1f of %.1f)",h-dmHealth,now,h,watcher.getMaxHealth()));
        dmHealth=h;
    }
    /** Only Crazy Diamond's T, the blood and the glass (2.173.0, MP_ONLY=diamondt). */
    static final boolean DIAMONDT_ONLY="diamondt".equals(System.getProperty("botand.mp.only"));
    private String dtState="";private float dtHealth=-1,dtSpeed=-1;private boolean dtGuard,dtBlood;
    /**
     * The caster's T as the server runs it (2.173.0, MP_ONLY=diamondt): busy, its bottle open, its shards thrown and in
     * flight, when its splash and bottle are ready again, as they change; whether its blood is on the watcher; the
     * watcher's health as it drops (and its guard then), how fast it may walk against its base as that changes.
     */
    private void diamondBlood(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        String st=String.format(java.util.Locale.ROOT,"busy %s, open %s, thrown %d, flying %d, splash ready in %d, bottle ready in %d, mode %s",
            dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.busy(caster),dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.open(caster),
            dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.thrown(caster),dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.flying(caster),
            Math.max(0,dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.splashReady(caster)-now),Math.max(0,dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.bottleReady(caster)-now),
            dev.sangwoo.celestialfall.stand.CrazyDiamondMode.on(caster)?"on":"off");
        if(!st.equals(dtState)){dtState=st;note(server,"diamond T at tick "+now+": "+st);}
        if(watcher==null)return;
        boolean blood=dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.bloodied(caster,watcher);
        if(blood!=dtBlood)note(server,"the caster's blood "+(blood?"on":"off")+" the watcher at tick "+now);
        dtBlood=blood;
        float h=watcher.getHealth();boolean guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher);
        if(dtHealth>=0&&Math.abs(h-dtHealth)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d, its guard %s, %.2f blocks from the caster",dtHealth,h,now,guard?"up":"down",watcher.distanceTo(caster)));
        dtHealth=h;
        if(guard!=dtGuard)note(server,"the watcher's guard "+(guard?"up":"down")+" at tick "+now);
        dtGuard=guard;
        var speed=watcher.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED);float x=(float)(speed.getValue()/speed.getBaseValue());
        if(dtSpeed>=0&&Math.abs(x-dtSpeed)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher's speed x%.2f -> x%.2f at tick %d",dtSpeed,x,now));
        dtSpeed=x;
    }
    /** Only Crazy Diamond's H, break and restore (2.182.0, MP_ONLY=diamondh). */
    static final boolean DIAMONDH_ONLY="diamondh".equals(System.getProperty("botand.mp.only"));
    /**
     * (2.182.0, MP_STALL) The first multiplayer check's float made sure of: its watcher stalls a frame as the slam brings
     * it down (MpClient.STALL), and here, the tick before the slam's 12, its server copy is set down as one landed from the
     * client's last report is (its velocity 0): the 12's velocity update then tells the server's velocity while the
     * client is still in the air. Before the fix that stopped it there; the fix tells the slam again.
     */
    static final boolean STALL=System.getProperty("botand.mp.stall")!=null;
    private String dhState="";private float dhHealth=-1;private boolean dhGuard,dhSpared,dhOn;private long dhStart=Long.MIN_VALUE;private double dhGround=Double.NaN;
    /**
     * The caster's H as the server runs it (2.182.0, MP_ONLY=diamondh): whether it is under way and holds its user, when
     * it is ready again, the restoration mode, as they change; the watcher's health as it drops (its guard then and how
     * far it stands from where the ground breaks), its height over where it stood as the smash began, every other tick
     * from the press to 10 ticks past its end, and whether its fall is spared.
     */
    private void diamondBreak(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean on=dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.active(caster);
        String st=String.format(java.util.Locale.ROOT,"active %s, holding %s, ready in %d, mode %s",on,dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.holding(caster),
            Math.max(0,dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.ready(caster)-now),dev.sangwoo.celestialfall.stand.CrazyDiamondMode.on(caster)?"on":"off");
        if(!st.equals(dhState)){dhState=st;note(server,"diamond H at tick "+now+": "+st);}
        if(watcher==null)return;
        if(on&&!dhOn){dhStart=now;dhGround=watcher.getY();
            var c=dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.coming(caster);
            if(c!=null)note(server,String.format(java.util.Locale.ROOT,"diamond H began at tick %d: the ground to break at tick %d, the watcher %.2f flat from where it breaks",now,c[1],
                Math.hypot(watcher.getX()-Double.longBitsToDouble(c[2]),watcher.getZ()-Double.longBitsToDouble(c[4]))));}
        dhOn=on;
        // (MP_STALL) the tick before the slam's 12 (it comes at the end of dhStart+SLAM_AT-1, after this hook): the server copy
        // set down as landed (velocity 0, as the game's own landing leaves it); and at the 12's tick, its velocity before it
        int slamTick=dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SLAM_AT-1;
        if(STALL&&dhStart!=Long.MIN_VALUE&&now-dhStart==slamTick-1&&!watcher.isOnGround()){watcher.setVelocity(0,0,0);
            note(server,String.format(java.util.Locale.ROOT,"the watcher's server copy set down at tick %d (%d into the H), %.2f up",now,now-dhStart,watcher.getY()-dhGround));}
        if(STALL&&dhStart!=Long.MIN_VALUE&&now-dhStart==slamTick)
            note(server,String.format(java.util.Locale.ROOT,"the watcher's server copy before the 12 at tick %d: falling %.4f, %.2f up",now,watcher.getVelocity().y,watcher.getY()-dhGround));
        if(dhStart!=Long.MIN_VALUE&&now-dhStart<=dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BREAK_LENGTH+10&&(now-dhStart)%2==0)
            note(server,String.format(java.util.Locale.ROOT,"the watcher %d ticks into the H: %.2f up from where it stood, on the ground %s, lifted %s, staggered %s, evading %s",now-dhStart,watcher.getY()-dhGround,watcher.isOnGround(),
                dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.lifted(watcher),dev.sangwoo.celestialfall.combat.CombatManager.staggered(watcher),dev.sangwoo.celestialfall.combat.CombatManager.untouchable(watcher)));
        float h=watcher.getHealth();boolean guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher);
        if(dhHealth>=0&&Math.abs(h-dhHealth)>1e-3f)note(server,String.format(java.util.Locale.ROOT,"the watcher's health %.1f -> %.1f at tick %d (%d into the H), its guard %s, %.2f blocks from the caster",
            dhHealth,h,now,dhStart==Long.MIN_VALUE?-1:now-dhStart,guard?"up":"down",watcher.distanceTo(caster)));
        dhHealth=h;
        if(guard!=dhGuard)note(server,"the watcher's guard "+(guard?"up":"down")+" at tick "+now);
        dhGuard=guard;
        boolean spared=dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.spared(watcher);
        if(spared!=dhSpared)note(server,"the watcher's fall "+(spared?"spared":"no longer spared")+" at tick "+now);
        dhSpared=spared;
    }
    /** (MP_STALL) At the start of the tick after the slam's 12: the velocity the game tells the watcher then. */
    private void diamondBreakTold(MinecraftServer server){
        if(dhStart==Long.MIN_VALUE)return;
        long now=server.getOverworld().getTime();if(now-dhStart!=dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SLAM_AT-1)return;
        for(var p:server.getPlayerManager().getPlayerList())if(!caster(p))
            note(server,String.format(java.util.Locale.ROOT,"the watcher's velocity told at the start of the next tick: falling %.4f (to be told %s), %.2f up",p.getVelocity().y,p.velocityModified,p.getY()-dhGround));
    }
    /** Only Gold Experience's muda rush's script (2.147.0, MP_ONLY=goldrush). */
    static final boolean GOLDRUSH_ONLY="goldrush".equals(System.getProperty("botand.mp.only"));
    /** Only Crazy Diamond's dora rush's script (2.170.0, MP_ONLY=diamondrush): logged as Gold Experience's is. */
    static final boolean DIAMONDRUSH_ONLY="diamondrush".equals(System.getProperty("botand.mp.only"));
    /** Only Stone Free's rush's script (2.199.0, MP_ONLY=stonerush): logged as Gold Experience's is. */
    static final boolean STONERUSH_ONLY="stonerush".equals(System.getProperty("botand.mp.only"));
    private boolean goldOn;private long goldStart;private float goldBefore,goldLast;private net.minecraft.util.math.Vec3d goldAt;private final java.util.List<Long> goldBlows=new java.util.ArrayList<>();
    /**
     * The caster's rush as the server runs it (2.147.0, MP_ONLY=goldrush): as it starts (whose it is, how fast its user
     * may walk) and as it ends (how long it ran, the ticks its blows took health from the watcher, what they took in
     * all, how far the watcher moved through it, when it is ready again).
     */
    private void goldRush(MinecraftServer server){
        ServerPlayerEntity caster=null,watcher=null;
        for(var p:server.getPlayerManager().getPlayerList())if(caster(p))caster=p;else watcher=p;
        if(caster==null)return;
        long now=server.getOverworld().getTime();boolean on=dev.sangwoo.celestialfall.stand.StarPlatinumRush.rushing(caster);
        if(on&&!goldOn){
            goldStart=dev.sangwoo.celestialfall.stand.StarPlatinumRush.startedAt(caster);goldBlows.clear();goldBefore=goldLast=watcher==null?0:watcher.getHealth();goldAt=watcher==null?null:watcher.getPos();
            note(server,String.format(java.util.Locale.ROOT,"rush on at tick %d: %s, the caster's stand %s (out %s), its walking speed %.4f",now,
                dev.sangwoo.celestialfall.stand.StarPlatinumRush.kind(caster)==dev.sangwoo.celestialfall.stand.StarPlatinumRush.GOLD?"Gold Experience's muda rush":dev.sangwoo.celestialfall.stand.StarPlatinumRush.kind(caster)==dev.sangwoo.celestialfall.stand.StarPlatinumRush.DIAMOND?"Crazy Diamond's dora rush":dev.sangwoo.celestialfall.stand.StarPlatinumRush.kind(caster)==dev.sangwoo.celestialfall.stand.StarPlatinumRush.STONE?"Stone Free's rush":"Star Platinum's",
                dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand(),((dev.sangwoo.celestialfall.stand.StandHolder)caster).botand$isStandOut(),caster.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));
        }
        if(on&&watcher!=null){float h=watcher.getHealth();if(h<goldLast-1e-3f)goldBlows.add(now-goldStart);goldLast=h;}
        if(!on&&goldOn){
            long ready=dev.sangwoo.celestialfall.stand.StarPlatinumRush.ready(caster);
            note(server,String.format(java.util.Locale.ROOT,"rush off at tick %d after %d ticks: %d blows took health from the watcher, at its ticks %s, %.1f in all (health %.1f), the watcher moved %.3f blocks, its guard %s; ready again in %d ticks; the caster's walking speed %.4f",
                now,now-goldStart,goldBlows.size(),goldBlows,watcher==null?0:goldBefore-watcher.getHealth(),watcher==null?0:watcher.getHealth(),watcher==null||goldAt==null?0:watcher.getPos().distanceTo(goldAt),
                watcher!=null&&dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)?"up":"down",ready-now,caster.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));
        }
        goldOn=on;
    }
    /**
     * Star Platinum's punches (2.54.0) on the watcher while the caster has it out: every hit (the damage, how fast it
     * leaves, how far from the caster) and, for one that throws it, where it comes down.
     */
    private void punched(MinecraftServer server){
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        if(caster==null||!dev.sangwoo.celestialfall.stand.StarPlatinumAttack.punches(caster))return;
        long now=server.getOverworld().getTime();
        for(var p:server.getPlayerManager().getPlayerList()){
            if(caster(p))continue;
            if(hurtNow(p)){
                double speed=p.getVelocity().horizontalLength();
                // 2.57.0: a blow of the rush (counted; every tenth logged), or a punch
                if(dev.sangwoo.celestialfall.stand.StarPlatinumRush.rushing(caster)){rushBlows++;rushDamage+=p.getMaxHealth()-p.getHealth();
                    if(rushBlows==1||rushBlows%10==0)note(server,String.format(java.util.Locale.ROOT,"watcher struck by the rush: blow %d, %.1f damage so far, leaving at %.2f blocks a tick, %.2f blocks from the caster",rushBlows,rushDamage,speed,p.distanceTo(caster)));
                    continue;}
                note(server,String.format(java.util.Locale.ROOT,"watcher punched by Star Platinum: %.1f damage, leaving at %.2f blocks a tick, %.2f blocks from the caster",p.getMaxHealth()-p.getHealth(),speed,p.distanceTo(caster)));
                if(speed>.8){thrown.put(p.getUuid(),now);flying.put(p.getUuid(),now);from.put(p.getUuid(),p.getPos());}
            }
            Long since=flying.get(p.getUuid());
            if(since!=null&&now-since>2&&p.isOnGround()){flying.remove(p.getUuid());var start=from.remove(p.getUuid());
                note(server,String.format(java.util.Locale.ROOT,"watcher came down %d ticks after the throw, %.2f blocks from the caster, %.2f blocks from where it was struck",now-since,p.distanceTo(caster),start==null?-1:Math.hypot(p.getX()-start.x,p.getZ()-start.z)));}
            // 2.59.0: the watcher's guard as the server keeps it (the heavy punch breaks it)
            boolean up=dev.sangwoo.celestialfall.combat.CombatManager.guarding(p);
            if(up!=Boolean.TRUE.equals(guardUp.put(p.getUuid(),up)))note(server,"watcher guard "+(up?"up":"down"));
            // 2.60.0: the watcher incapacitated as the server keeps it (the broken guard, the Star Finger), its speed
            boolean off=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(p);
            var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
            if(off!=Boolean.TRUE.equals(disabled.put(p.getUuid(),off)))note(server,String.format(java.util.Locale.ROOT,"watcher %s (speed attribute x%.2f, %.2f blocks from the caster)",off?"incapacitated":"free again",speed.getValue()/speed.getBaseValue(),p.distanceTo(caster)));
            String sp=String.format(java.util.Locale.ROOT,"x%.2f",speed.getValue()/speed.getBaseValue());
            if(!sp.equals(speeds.put(p.getUuid(),sp)))note(server,"watcher speed attribute "+sp);
            // 2.61.0: the watcher held by the caster's inhale as the server keeps it, and where it is from the caster
            // 2.62.0: the caster's inhale on and off as the server keeps it (held down: off the tick Y comes up)
            boolean on=dev.sangwoo.celestialfall.stand.StarPlatinumInhale.inhaling(caster);
            if(on!=Boolean.TRUE.equals(inhaling.put(caster.getUuid(),on)))note(server,"caster's inhale "+(on?"on":"off")+" at tick "+now);
            boolean held=dev.sangwoo.celestialfall.stand.StarPlatinumInhale.held(p);
            if(held!=Boolean.TRUE.equals(inhaled.put(p.getUuid(),held))){note(server,"watcher "+(held?"caught by the inhale":"let go by the inhale")+" "+where(p,caster));if(held)heldAt=now;}
            if(held&&(now-heldAt)%20==0)note(server,"watcher held "+(now-heldAt)+" ticks: "+where(p,caster));
            // 2.64.0: the watcher in the caster's beatdown's cutscene as the server keeps it, its health through it, its
            // death (the fall kills it as it comes down) and where it is put down
            boolean in=dev.sangwoo.celestialfall.stand.StarPlatinumBeatdown.involved(p);
            if(in!=Boolean.TRUE.equals(beaten.put(p.getUuid(),in)))note(server,String.format(java.util.Locale.ROOT,"watcher %s at tick %d, health %.1f %s",in?"in the beatdown's cutscene":"out of the beatdown's cutscene",now,p.getHealth(),where(p,caster)));
            Float before=healths.put(p.getUuid(),p.getHealth());
            if(before!=null&&Math.abs(before-p.getHealth())>.01f&&(in||BEATDOWN_ONLY||TIMESTOP_ONLY||RESIST_ONLY))note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at tick %d%s",before,p.getHealth(),now,in?" (in the cutscene)":""));
            // 2.67.0: the watcher stopped in the caster's stopped time as the server keeps it, and the caster's time stop
            boolean stopped=dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopped(p);
            if(stopped!=Boolean.TRUE.equals(timeStopped.put(p.getUuid(),stopped)))note(server,String.format(java.util.Locale.ROOT,"watcher %s at tick %d, health %.1f %s",stopped?"stopped in time":"moving again",now,p.getHealth(),where(p,caster)));
            boolean calling=dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.active(caster);
            if(calling!=Boolean.TRUE.equals(timeStopping.put(caster.getUuid(),calling)))note(server,"caster's time stop "+(calling?"called":"over")+" at tick "+now+", ready again at "+dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.ready(caster));
            boolean alive=p.isAlive();
            if(alive!=!Boolean.FALSE.equals(lives.put(p.getUuid(),alive)))note(server,"watcher "+(alive?"alive again":"died")+" at tick "+now+" "+where(p,caster));
        }
    }
    /**
     * The caster's awakening as the server keeps it (2.72.0: the time stop is the awakened's), and its stand, out or in
     * and whether at its call: every tick, its stand out or not (from punched, which runs only while it is out, its
     * going back was never seen).
     */
    private void called(MinecraftServer server){
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        boolean awake=ProgressManager.awakened(caster);
        if(awake!=Boolean.TRUE.equals(awakenings.put(caster.getUuid(),awake)))note(server,"caster "+(awake?"awakened":"not awakened")+" at tick "+now);
        var ch=(dev.sangwoo.celestialfall.stand.StandHolder)caster;
        String standNow=ch.botand$getStand()+" "+(ch.botand$isStandOut()?"out":"in")+(ch.botand$standCalled()?" (called)":" (not called)");
        if(!standNow.equals(standStates.put(caster.getUuid(),standNow)))note(server,"caster's stand "+standNow+" at tick "+now);
    }
    private int casterJoins;private String cooldownsLogged="";private Boolean casterAlive;
    /** 2.75.0 (MP_ONLY=resist): the watcher's state in the caster's stopped time last logged, where it was last tick, the caster's health. */
    private String resistLogged="";private net.minecraft.util.math.Vec3d resistLast;private float casterHealth=-1;private long resistSince=-1,stoppedSince=-1;
    /** A blow of 4 on the watcher from the caster through the game's own blow path (as the capture tool's HURT), and the watcher's health right after. */
    private void strike(MinecraftServer server,ServerPlayerEntity w,ServerPlayerEntity caster,String when){
        float before=w.getHealth();boolean ok=dev.sangwoo.celestialfall.combat.CombatManager.damageWithoutKnockback(w,w.getDamageSources().playerAttack(caster),4);
        note(server,String.format(java.util.Locale.ROOT,"a blow of 4 on the watcher %s at tick %d: %s, health %.1f -> %.1f",when,server.getOverworld().getTime(),ok?"landed":"refused",before,w.getHealth()));
    }
    /**
     * Star Platinum's users resisting another's stopped time (2.75.0, MP_ONLY=resist): whenever it changes, the watcher
     * resisting the caster's time stop, stopped in it, or neither (where, and its health), its own time stop called, its
     * inhale on, its beatdown's blow begun (none may while it resists); while the caster's time stop is on, every tick
     * the watcher moved (how far); and every change of the caster's health (the watcher's jab lands at once).
     */
    private void resist(MinecraftServer server){
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var w=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||w==null)return;
        long now=server.getOverworld().getTime();
        var punch=dev.sangwoo.celestialfall.stand.StarPlatinumAttack.punch(w);
        String state=(dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.resisting(w)?"resisting the caster's stopped time":dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopped(w)?"stopped in time":"free")
            +(dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.active(w)?", calling its own time stop":"")
            +(dev.sangwoo.celestialfall.stand.StarPlatinumInhale.inhaling(w)?", inhaling":"")
            +(punch!=null&&punch.combo()==dev.sangwoo.celestialfall.stand.StarPlatinumRules.BEATDOWN&&now<punch.start()+dev.sangwoo.celestialfall.stand.StarPlatinumRules.LENGTH[dev.sangwoo.celestialfall.stand.StarPlatinumRules.BEATDOWN]?", its beatdown's blow":"");
        if(!state.equals(resistLogged)){note(server,String.format(java.util.Locale.ROOT,"watcher %s at tick %d (at %.2f %.2f, health %.1f)",state,now,w.getX(),w.getZ(),w.getHealth()));resistLogged=state;
            if(state.startsWith("resisting"))resistSince=now;if(state.startsWith("stopped"))stoppedSince=now;}
        // the server's own checks, its clients' lag aside (a slow software-rendered client can be 50 ticks behind): 5 ticks
        // into resisting, its own time stop, inhale and beatdown asked for straight (all refused while it resists); 8 ticks
        // in, a blow of 4 through the game's own blow path (it lands at once); 10 ticks after it stopped, another (kept
        // until time moves, then dealt)
        if(resistSince>=0&&now==resistSince+5){
            note(server,String.format(java.util.Locale.ROOT,"asked straight while resisting: its own time stop %s, its inhale %s, its beatdown %s",
                dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.request(w)?"STARTED":"refused",dev.sangwoo.celestialfall.stand.StarPlatinumInhale.start(w)?"STARTED":"refused",
                dev.sangwoo.celestialfall.stand.StarPlatinumAttack.beatdown(w)?"STARTED":"refused"));
            dev.sangwoo.celestialfall.stand.StarPlatinumInhale.release(w);
        }
        if(resistSince>=0&&now==resistSince+8)strike(server,w,caster,"while it resists");
        if(stoppedSince>=0&&now==stoppedSince+10)strike(server,w,caster,"stopped two seconds in");
        if(dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopping(caster)&&resistLast!=null){
            double step=w.getPos().distanceTo(resistLast);
            if(step>1e-4)note(server,String.format(java.util.Locale.ROOT,"watcher moved %.3f blocks at tick %d (%s)",step,now,state));
        }
        resistLast=w.getPos();
        if(casterHealth>=0&&Math.abs(casterHealth-caster.getHealth())>.01f)note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at tick %d",casterHealth,caster.getHealth(),now));
        casterHealth=caster.getHealth();
    }
    /**
     * The long cooldowns (2.73.0, MP_ONLY=cooldowns): whenever any changes, the caster's as kept with the world
     * (LongCooldowns) and as each skill keeps its own (the Atomic's with its sword's cooldown, the time stop's, the
     * beatdown's), as the tick each is ready again and the seconds from now; and the caster dying and coming back.
     */
    private void cooldowns(MinecraftServer server){
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        if(!Boolean.valueOf(caster.isAlive()).equals(casterAlive)){casterAlive=caster.isAlive();note(server,"caster "+(casterAlive?"alive":"dead")+" at tick "+now);}
        var ledger=dev.sangwoo.celestialfall.LongCooldowns.get(server);var id=caster.getUuid();
        long[] kept={ledger.ready(id,dev.sangwoo.celestialfall.LongCooldowns.Skill.ATOMIC),ledger.ready(id,dev.sangwoo.celestialfall.LongCooldowns.Skill.TIME_STOP),ledger.ready(id,dev.sangwoo.celestialfall.LongCooldowns.Skill.BEATDOWN)};
        long[] own={AtomicManager.ready(id),StarPlatinumTimeStop.ready(caster),StarPlatinumAttack.beatdownReady(caster)};
        // 2.74.2 (MP_ONLY=swap): the short ones too, as Star Platinum's punches (their rest, the heavy punch, the Star
        // Finger), its rush and its inhale keep them, and as Kageno keeps its E's; and the stand of the caster's profile
        var punch=StarPlatinumAttack.punch(caster);
        long[] quick={punch==null?0:punch.ready(),StarPlatinumAttack.heavyReady(caster),StarPlatinumAttack.fingerReady(caster),
            dev.sangwoo.celestialfall.stand.StarPlatinumRush.ready(caster),dev.sangwoo.celestialfall.stand.StarPlatinumInhale.ready(caster),kagenoReady(caster,KagenoRules.E)};
        String stand=ProgressManager.profile(caster).stand();
        // (a cooldown over counts as none, so the line is logged as one starts or goes, not as one runs out)
        long[] live=new long[quick.length];for(int i=0;i<quick.length;i++)live[i]=quick[i]>now?quick[i]:0;
        String key=Arrays.toString(kept)+Arrays.toString(own)+caster.getItemCooldownManager().isCoolingDown(dev.sangwoo.celestialfall.CelestialFall.ATOMIC_SWORD)+(SWAP_ONLY?Arrays.toString(live)+stand:"");
        if(key.equals(cooldownsLogged))return;cooldownsLogged=key;
        String[] names={"atomic","time stop","beatdown"};var line=new StringBuilder("caster's long cooldowns at tick "+now+":");
        for(int i=0;i<3;i++)line.append(String.format(java.util.Locale.ROOT," %s kept %s, its own %s;",names[i],at(kept[i],now),at(own[i],now)));
        line.append(String.format(java.util.Locale.ROOT," sword cooling %.3f",caster.getItemCooldownManager().getCooldownProgress(dev.sangwoo.celestialfall.CelestialFall.ATOMIC_SWORD,0)));
        if(SWAP_ONLY){
            String[] quickNames={"punches' rest","heavy punch","Star Finger","rush","inhale","Kageno E"};
            line.append("; stand ").append(stand).append("; short ones:");
            for(int i=0;i<quick.length;i++)line.append(String.format(java.util.Locale.ROOT," %s %s;",quickNames[i],at(quick[i],now)));
        }
        note(server,line.toString());
    }
    /** The tick Kageno's skill is ready again for this player (0 if it keeps no state for them), read from KagenoManager's states. */
    private static long kagenoReady(ServerPlayerEntity p,int skill){
        try{
            var f=KagenoManager.class.getDeclaredField("STATES");f.setAccessible(true);var state=((Map<?,?>)f.get(null)).get(p);if(state==null)return 0;
            var r=state.getClass().getDeclaredField("ready");r.setAccessible(true);return ((long[])r.get(state))[skill];
        }catch(ReflectiveOperationException e){return -1;}
    }
    private static String at(long ready,long now){return ready<=0?"none":ready<=now?"over ("+ready+")":String.format(java.util.Locale.ROOT,"%d (%.1f s)",ready,(ready-now)/20.);}
    /** Only the script of the long cooldowns begun in full whatever they were (2.74.3, MP_ONLY=fresh). */
    static final boolean FRESH_ONLY="fresh".equals(System.getProperty("botand.mp.only"));
    /**
     * Only the combat engine's script (2.157.0, MP_ONLY=engine): the server logs both players' combat states as they
     * change (their strike and how far its targets are wound back, guard and its window, stagger, evasive, health,
     * where they are) and every blow judged, perfect guard and evasive as the engine has them (EngineDebug.trace).
     */
    static final boolean ENGINE_ONLY="engine".equals(System.getProperty("botand.mp.only"));
    /**
     * Only the characters' basic attacks' script (2.158.0, MP_ONLY=swings): the caster keeps its cooldowns (the rests
     * after a combo), nobody is healed but by the script's HEAL, and the server logs every player's basic attack as it
     * has it and their health as they change, and every blow judged (EngineDebug.trace: how far its targets were wound back, whom it met).
     */
    static final boolean SWINGS_ONLY="swings".equals(System.getProperty("botand.mp.only"))||"spskills".equals(System.getProperty("botand.mp.only"))
        // (2.160.0) the characters' skills on the combat engine: their attacks, health and every blow judged, as for the basic attacks
        ||java.util.Set.of("goskills","xcskills","isskills","kgskills").contains(System.getProperty("botand.mp.only"));
    /** (2.159.0) Star Platinum's skills on the combat engine (MP_ONLY=spskills): as for the basic attacks, and every player's rush, inhale and time stop as the server has them. */
    static final boolean SPSKILLS_ONLY="spskills".equals(System.getProperty("botand.mp.only"));
    /** (2.160.0) The other characters' skills on the combat engine (MP_ONLY=goskills, xcskills, isskills, kgskills). */
    static final boolean SKILLS2160_ONLY=java.util.Set.of("goskills","xcskills","isskills","kgskills").contains(System.getProperty("botand.mp.only"));
    private final Map<UUID,String> spLogged=new HashMap<>();
    private final Map<UUID,String> swingsLogged=new HashMap<>();private final Map<UUID,Float> swingsHealth=new HashMap<>();
    private final Map<UUID,String> engineLogged=new HashMap<>();
    /** Only the stand skins' script (2.156.0, MP_ONLY=standskin): the caster keeps their profile coming back, and the server logs every player's stand and skin. */
    static final boolean STANDSKIN_ONLY="standskin".equals(System.getProperty("botand.mp.only"));
    private final Map<UUID,String> skinsLogged=new HashMap<>();
    /** Only the script of another stand's cooldowns gone (2.74.2, MP_ONLY=swap). */
    static final boolean SWAP_ONLY="swap".equals(System.getProperty("botand.mp.only"));
    /** Only the long cooldowns' script (2.73.0, MP_ONLY=cooldowns). */
    static final boolean COOLDOWNS_ONLY="cooldowns".equals(System.getProperty("botand.mp.only"));
    /** Only the beatdown's script (2.64.0, MP_ONLY=beatdown). */
    static final boolean BEATDOWN_ONLY="beatdown".equals(System.getProperty("botand.mp.only"));
    /** (2.109.0) a skill with a cutscene glows first: only its check (MpClient.GLOW_SCRIPT). */
    static final boolean GLOW_ONLY="glow".equals(System.getProperty("botand.mp.only"));
    /** (2.110.0) plain Minecraft for one player: only its check (MpClient.VANILLA_SCRIPT). */
    static final boolean VANILLA_ONLY="vanilla".equals(System.getProperty("botand.mp.only"));
    /** Only the time stop's script (2.67.0, MP_ONLY=timestop). */
    static final boolean TIMESTOP_ONLY="timestop".equals(System.getProperty("botand.mp.only"));
    /** Only the script of Star Platinum's users resisting another's stopped time for two seconds (2.75.0, MP_ONLY=resist). */
    static final boolean RESIST_ONLY="resist".equals(System.getProperty("botand.mp.only"));
    /** Only the stagger's script (2.68.0, MP_ONLY=stagger). */
    static final boolean STAGGER_ONLY="stagger".equals(System.getProperty("botand.mp.only"));
    /** Only the boss's script (2.69.0, MP_ONLY=boss). */
    static final boolean BOSS_ONLY="boss".equals(System.getProperty("botand.mp.only"))||"xcharaboss".equals(System.getProperty("botand.mp.only"));
    /** Which boss (2.137.0): X Chara for MP_ONLY=xcharaboss, Kujo Jotaro else. */
    static final dev.sangwoo.celestialfall.boss.BossKind BOSS_KIND="xcharaboss".equals(System.getProperty("botand.mp.only"))?dev.sangwoo.celestialfall.boss.BossKind.XCHARA:dev.sangwoo.celestialfall.boss.BossKind.JOTARO;
    /** Only the script of coming back to life by itself (2.107.0, MP_ONLY=death). */
    static final boolean DEATH_ONLY="death".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's G's script (2.112.0, MP_ONLY=xchara). */
    static final boolean XCHARA_ONLY="xchara".equals(System.getProperty("botand.mp.only"))||"xcharam1".equals(System.getProperty("botand.mp.only"))||"xcharaq".equals(System.getProperty("botand.mp.only"))||"xcharaplain".equals(System.getProperty("botand.mp.only"))||"xcharae".equals(System.getProperty("botand.mp.only"))||"xcharat".equals(System.getProperty("botand.mp.only"))||"xcharay".equals(System.getProperty("botand.mp.only"))||"xcharaz".equals(System.getProperty("botand.mp.only"))||"xcharaslam".equals(System.getProperty("botand.mp.only"))||"xcharacut".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's basic attack's script (2.114.0, MP_ONLY=xcharam1): its cooldowns on and no healing, as for its G. */
    static final boolean XCHARAM1_ONLY="xcharam1".equals(System.getProperty("botand.mp.only"))||"xcharaq".equals(System.getProperty("botand.mp.only"))||"xcharaplain".equals(System.getProperty("botand.mp.only"))||"xcharae".equals(System.getProperty("botand.mp.only"))||"xcharat".equals(System.getProperty("botand.mp.only"))||"xcharay".equals(System.getProperty("botand.mp.only"))||"xcharaz".equals(System.getProperty("botand.mp.only"))||"xcharaslam".equals(System.getProperty("botand.mp.only"))||"xcharacut".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's Q's script (2.115.0, MP_ONLY=xcharaq; 2.117.0: or its plain swings', MP_ONLY=xcharaplain): as for the basic attack, and the caster's hack as it changes. */
    static final boolean XCHARAQ_ONLY="xcharaq".equals(System.getProperty("botand.mp.only"))||"xcharaplain".equals(System.getProperty("botand.mp.only"))||"xcharae".equals(System.getProperty("botand.mp.only"))||"xcharat".equals(System.getProperty("botand.mp.only"))||"xcharay".equals(System.getProperty("botand.mp.only"))||"xcharaz".equals(System.getProperty("botand.mp.only"))||"xcharaslam".equals(System.getProperty("botand.mp.only"))||"xcharacut".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's E's script (2.119.0, MP_ONLY=xcharae): as for the hack's, and the caster's health and E. */
    static final boolean XCHARAE_ONLY="xcharae".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's T's script (2.126.0, MP_ONLY=xcharat): as for the hack's and the basic attack's, and the caster's health, its E and its weakening. */
    static final boolean XCHARAT_ONLY="xcharat".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's Y's script (2.127.0, MP_ONLY=xcharay): as for the hack's, and the caster's pull and where the watcher is. */
    static final boolean XCHARAY_ONLY="xcharay".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's Z's script (2.138.0, MP_ONLY=xcharaz): as for the hack's, and the caster's teleport and where the two are. */
    static final boolean XCHARAZ_ONLY="xcharaz".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's slam's script (2.128.0, MP_ONLY=xcharaslam): as for the hack's, and the caster's slam and what it does to the watcher. */
    static final boolean XCHARASLAM_ONLY="xcharaslam".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's three cuts' script (2.129.0, MP_ONLY=xcharacut): as for the hack's, and the caster's cuts and what they do to the watcher. */
    static final boolean XCHARACUT_ONLY="xcharacut".equals(System.getProperty("botand.mp.only"));
    static final boolean XCHARASHOT_ONLY="xcharashot".equals(System.getProperty("botand.mp.only"));
    /** Only X Chara's small knives' script (2.131.0, MP_ONLY=xcharaknives): watched as the knives shot are ({@link #xcharaShot}), by their own cooldown. */
    static final boolean XCHARAKNIVES_ONLY="xcharaknives".equals(System.getProperty("botand.mp.only"));
    private static long knivesOrShotReady(net.minecraft.server.network.ServerPlayerEntity p){return XCHARAKNIVES_ONLY?dev.sangwoo.celestialfall.xchara.XCharaAttack.knivesReady(p):dev.sangwoo.celestialfall.xchara.XCharaAttack.shotReady(p);}
    private String shotSeen="";private long shotReady,shotStag;private float shotWatcher=-1,shotCaster=-1;private net.minecraft.util.math.Vec3d shotWatcherWas;
    /**
     * (2.130.0) X Chara's Y with the hack off, the four knives shot: when one begins and each knife is let go (how many
     * fly, the last aim told), the watcher's health as it changes, how long they could not act, whether they moved
     * (no knockback), and when it is ready again.
     */
    private void xcharaShot(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        Object[] d=dev.sangwoo.celestialfall.xchara.XCharaAttack.describeShot(caster);int flying=dev.sangwoo.celestialfall.xchara.XCharaShot.flying(caster);
        double far=Math.hypot(watcher.getX()-caster.getX(),watcher.getZ()-caster.getZ());
        if(shotWatcherWas!=null&&shotWatcherWas.distanceTo(watcher.getPos())>.25)
            note(server,String.format(java.util.Locale.ROOT,"the watcher moved %.2f blocks in a tick at %d: now %.2f from the caster",shotWatcherWas.distanceTo(watcher.getPos()),now,far));
        shotWatcherWas=watcher.getPos();
        String key=(d==null?"":d[0]+"/"+d[1])+"/"+flying;
        if(!key.equals(shotSeen)){
            if(d==null)note(server,String.format(java.util.Locale.ROOT,"caster's knives: none in hand at %d, %d flying; the watcher %.2f off, busy %s; ready again in %.1f s",now,flying,far,
                dev.sangwoo.celestialfall.combat.CombatManager.busy(caster),Math.max(0,knivesOrShotReady(caster)-now)/20.0));
            else note(server,String.format(java.util.Locale.ROOT,"caster's knives: began at %d (%d ticks in), %d let go, %d flying, aim told %s; the watcher %.2f off (guard %s, health %.1f)",(Long)d[0],now-(Long)d[0],(Integer)d[1],flying,
                d[2]==null?"none":String.format(java.util.Locale.ROOT,"(%.2f, %.2f, %.2f) from the watcher's feet",((net.minecraft.util.math.Vec3d)d[2]).x-watcher.getX(),((net.minecraft.util.math.Vec3d)d[2]).y-watcher.getY(),((net.minecraft.util.math.Vec3d)d[2]).z-watcher.getZ()),
                far,dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),watcher.getHealth()));
            shotSeen=key;
        }
        boolean stag=dev.sangwoo.celestialfall.combat.CombatManager.actionLocked(watcher);
        if(stag&&shotStag==0)shotStag=now;
        if(!stag&&shotStag!=0){note(server,"the watcher could not act for "+(now-shotStag)+" ticks (until "+now+")");shotStag=0;}
        if(Math.abs(watcher.getHealth()-shotWatcher)>.01f){if(shotWatcher>=0)note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d",shotWatcher,watcher.getHealth(),now));shotWatcher=watcher.getHealth();}
        if(Math.abs(caster.getHealth()-shotCaster)>.01f){if(shotCaster>=0)note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d",shotCaster,caster.getHealth(),now));shotCaster=caster.getHealth();}
        long ready=knivesOrShotReady(caster);
        if(ready!=shotReady){note(server,"caster's knives ready again at "+ready+" (now "+now+": "+String.format(java.util.Locale.ROOT,"%.1f",(ready-now)/20.0)+" s)");shotReady=ready;}
    }
    private String cutSeen="";private long cutReady;private float cutWatcher=-1,cutCaster=-1;private net.minecraft.util.math.Vec3d cutWas,cutWatcherWas;private long cutStag;
    /** Only X Chara's great X slash's script (2.134.0, MP_ONLY=xcharax): no healing (the watcher's health tells what struck it). */
    static final boolean XCHARAX_ONLY="xcharax".equals(System.getProperty("botand.mp.only"));
    private String xSeen="",xOut="",xErase="";private long xReady=-1,xSealed=-1;private float xWatcher=-1,xCaster=-1;private boolean xGuard;private net.minecraft.util.math.Vec3d xWatcherWas;
    /**
     * (2.134.0) X Chara's H with the hack off, the great X slash: when one begins and lets its X go (how far in), its X as
     * it goes (how far it can go, how many it has struck), the watcher's health as it changes and where it stands then
     * (ahead of the caster and to their right), its guard as the server has it and until when it is glitched, whether it
     * moved in a tick (no knockback), the caster's terrain delete (H with the hack on) as it begins, and when the X slash
     * is ready again.
     */
    private void xcharaX(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        var f=net.minecraft.util.math.Vec3d.fromPolar(0,caster.getYaw());var to=watcher.getPos().subtract(caster.getPos());
        double ahead=to.x*f.x+to.z*f.z,right=-to.x*f.z+to.z*f.x;
        String where=String.format(java.util.Locale.ROOT,"%.2f ahead, %.2f to the right, %.2f up",ahead,right,to.y);
        if(xWatcherWas!=null&&xWatcherWas.distanceTo(watcher.getPos())>.25&&xWatcherWas.distanceTo(watcher.getPos())<3)
            note(server,String.format(java.util.Locale.ROOT,"the watcher moved %.2f blocks in a tick at %d: now %s",xWatcherWas.distanceTo(watcher.getPos()),now,where));
        xWatcherWas=watcher.getPos();
        Object[] d=dev.sangwoo.celestialfall.xchara.XCharaAttack.describeXSlash(caster);
        String key=d==null?"":d[0]+"/"+d[1];
        if(!key.equals(xSeen)){
            if(d==null)note(server,String.format(java.util.Locale.ROOT,"caster's X slash: none at %d; the watcher %s, busy %s",now,where,dev.sangwoo.celestialfall.combat.CombatManager.busy(caster)));
            else note(server,String.format(java.util.Locale.ROOT,"caster's X slash: began at %d (%d ticks in), its X gone %s; the watcher %s (guard %s, glitched for %d more ticks, health %.1f)",(Long)d[0],now-(Long)d[0],d[1],
                where,dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),Math.max(0,dev.sangwoo.celestialfall.combat.CombatManager.sealedUntil(watcher)-now),watcher.getHealth()));
            xSeen=key;
        }
        String out=dev.sangwoo.celestialfall.xchara.XCharaXSlash.describe(caster);
        if(!out.equals(xOut)){note(server,"caster's X out (reach:struck): "+(out.isEmpty()?"none":out)+" at "+now+"; the watcher "+where);xOut=out;}
        Object[] e=dev.sangwoo.celestialfall.xchara.XCharaAttack.describeErase(caster);String ek=e==null?"":e[0]+"/"+e[3];
        if(!ek.equals(xErase)){if(e!=null)note(server,"caster's terrain delete: began at "+e[0]+", pressed "+e[3]+" (at "+now+")");xErase=ek;}
        boolean guard=dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher);
        if(guard!=xGuard){xGuard=guard;note(server,"the watcher's guard (the server's) "+guard+" at "+now);}
        long sealed=dev.sangwoo.celestialfall.combat.CombatManager.sealedUntil(watcher);
        if(sealed!=xSealed){xSealed=sealed;note(server,String.format(java.util.Locale.ROOT,"the watcher glitched until %d (now %d: %.2f s)",sealed,now,Math.max(0,sealed-now)/20.0));}
        if(Math.abs(watcher.getHealth()-xWatcher)>.01f){if(xWatcher>=0)note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d (%s)",xWatcher,watcher.getHealth(),now,where));xWatcher=watcher.getHealth();}
        if(Math.abs(caster.getHealth()-xCaster)>.01f){if(xCaster>=0)note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d",xCaster,caster.getHealth(),now));xCaster=caster.getHealth();}
        long ready=dev.sangwoo.celestialfall.xchara.XCharaAttack.xslashReady(caster);
        if(ready!=xReady){note(server,"caster's X slash ready again at "+ready+" (now "+now+": "+String.format(java.util.Locale.ROOT,"%.1f",(ready-now)/20.0)+" s)");xReady=ready;}
    }
    /** Only X Chara's delete slash's script (2.133.0, MP_ONLY=xcharaerase). */
    static final boolean XCHARAERASE_ONLY="xcharaerase".equals(System.getProperty("botand.mp.only"));
    private String eraseSeen="",marksSeen="";private long eraseReady;private float eraseWatcher=-1,eraseCaster=-1;private net.minecraft.util.math.Vec3d eraseWas;private boolean eraseCarried,eraseGround=true;private double eraseFellFrom=Double.NaN;private final Map<Integer,Boolean> eraseUp=new HashMap<>();
    /**
     * (2.133.0) X Chara's H with the hack on, the terrain delete: when its press begins and lands (where the caster stands,
     * the point its client told it aims at, how far off the watcher is); its grounds as they are marked (each: what it is
     * (where they look, under one near, at random), its corner, its top, how far its middle lies from the caster, whom it
     * is under, whether the watcher or the caster is over it), and an error if any two overlap, if a random one has the
     * caster on it or if one under the watcher has it off; each cube as it comes up (at the mark, in the ground) and as it
     * is gone, and every second while they stand each one's top and how many are on it; the watcher on a cube and off it
     * (its feet), off the ground and back on it (how far it fell, its health then: no harm from a fall off a cube); the
     * caster's walk (a tick's move of more than a quarter of a block: none, the press holds them; on a cube they are
     * carried up as the watcher is); either one's health as it changes; when it is ready again.
     */
    private void xcharaErase(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        Object[] cast=dev.sangwoo.celestialfall.xchara.XCharaAttack.describeErase(caster);
        String ck=cast==null?"":cast[0]+"/"+cast[3];
        if(!ck.equals(eraseSeen)){
            if(cast!=null){var aim=(net.minecraft.util.math.Vec3d)cast[2];
                note(server,String.format(java.util.Locale.ROOT,"caster's terrain delete: began at %d (%d ticks in) where they stand (%s), aim told %s, pressed %s; the watcher %.2f off at %.2f %.2f %.2f (health %.1f)",(Long)cast[0],now-(Long)cast[0],cast[1],
                    aim==null?"none":String.format(java.util.Locale.ROOT,"%.2f %.2f %.2f",aim.x,aim.y,aim.z),cast[3],Math.hypot(watcher.getX()-caster.getX(),watcher.getZ()-caster.getZ()),watcher.getX(),watcher.getY(),watcher.getZ(),watcher.getHealth()));}
            eraseSeen=ck;
        }
        if(eraseWas!=null&&eraseWas.distanceTo(caster.getPos())>.25)note(server,String.format(java.util.Locale.ROOT,"the caster moved %.2f blocks in a tick at %d (feet %.2f)",eraseWas.distanceTo(caster.getPos()),now,caster.getY()));
        eraseWas=caster.getPos();
        Object[] call=dev.sangwoo.celestialfall.xchara.XCharaErase.describe(caster);
        String mk=call==null?"":String.valueOf(call[0]);
        if(!mk.equals(marksSeen)){
            if(call!=null){
                long marked=(Long)call[0];var from=(net.minecraft.util.math.Vec3d)call[1];@SuppressWarnings("unchecked") var gs=(java.util.List<Object[]>)call[3];
                note(server,String.format(java.util.Locale.ROOT,"caster's grounds marked at %d (%s after the press began), where it stood %.2f %.2f %.2f: %d of them",marked,cast==null?"?":String.valueOf(marked-(Long)cast[0]),from.x,from.y,from.z,gs.size()));
                var wb=watcher.getBoundingBox();var cb=caster.getBoundingBox();
                for(int i=0;i<gs.size();i++){
                    var g=gs.get(i);int x0=(Integer)g[0],z0=(Integer)g[1],kind=(Integer)g[3],under=(Integer)g[4];double top=(Double)g[2];
                    double mx=x0+5,mz=z0+5;
                    boolean wOver=dev.sangwoo.celestialfall.xchara.EraseRules.over(x0,z0,wb.minX,wb.maxX,wb.minZ,wb.maxZ),cOver=dev.sangwoo.celestialfall.xchara.EraseRules.over(x0,z0,cb.minX,cb.maxX,cb.minZ,cb.maxZ);
                    note(server,String.format(java.util.Locale.ROOT,"  ground %d: %s, %d..%d x %d..%d, top %.2f, its middle %.2f from the caster, under %s; the watcher %s it, the caster %s it",
                        i,kind==dev.sangwoo.celestialfall.xchara.EraseRules.LOOK?"where they look":kind==dev.sangwoo.celestialfall.xchara.EraseRules.PLAYER?"under one near":"at random",x0,x0+10,z0,z0+10,top,Math.hypot(mx-caster.getX(),mz-caster.getZ()),
                        under<0?"no one":under==watcher.getId()?"the watcher":under==caster.getId()?"the caster":"entity "+under,wOver?"over":"off",cOver?"over":"off"));
                    if(kind==dev.sangwoo.celestialfall.xchara.EraseRules.RANDOM&&cOver)note(server,"ERROR a random ground has the caster on it");
                    if(kind==dev.sangwoo.celestialfall.xchara.EraseRules.PLAYER&&under==watcher.getId()&&!wOver)note(server,"ERROR the ground under the watcher has it off");
                    for(int j=0;j<i;j++){var h=gs.get(j);if(dev.sangwoo.celestialfall.xchara.EraseRules.overlap(x0,z0,(Integer)h[0],(Integer)h[1]))note(server,"ERROR grounds "+j+" and "+i+" overlap");}
                }
            }else note(server,"caster's grounds gone at "+now);
            marksSeen=mk;eraseUp.clear();
        }
        if(call!=null){
            long t=(Long)call[2];@SuppressWarnings("unchecked") var gs=(java.util.List<Object[]>)call[3];
            StringBuilder tops=new StringBuilder();
            for(int i=0;i<gs.size();i++){
                double top=(Double)gs.get(i)[5];boolean up=!Double.isNaN(top);Boolean was=eraseUp.get(i);
                if(was==null||was!=up){note(server,up?String.format(java.util.Locale.ROOT,"  cube %d stands at %d (%d after the mark), its top %.2f",i,now,t,top):String.format(java.util.Locale.ROOT,"  cube %d gone at %d (%d after the mark)",i,now,t));eraseUp.put(i,up);}
                tops.append(String.format(java.util.Locale.ROOT," [%d top %s on %d]",i,up?String.format(java.util.Locale.ROOT,"%.2f",top):"-",(Integer)gs.get(i)[6]));
            }
            if(t>=0&&t%20==0)note(server,String.format(java.util.Locale.ROOT,"  cubes at %d (%d after the mark):%s; the watcher's feet %.2f, on the ground %s; the caster's feet %.2f",now,t,tops,watcher.getY(),watcher.isOnGround(),caster.getY()));
            boolean carried=dev.sangwoo.celestialfall.xchara.XCharaErase.carried(watcher);
            if(carried!=eraseCarried){note(server,String.format(java.util.Locale.ROOT,"the watcher %s a cube at %d (%d after the mark), its feet %.2f",carried?"on":"off",now,t,watcher.getY()));eraseCarried=carried;}
        }else eraseCarried=false;
        boolean ground=watcher.isOnGround();
        if(ground!=eraseGround){
            if(!ground)eraseFellFrom=watcher.getY();
            note(server,String.format(java.util.Locale.ROOT,"the watcher %s at %d, its feet %.2f%s, health %.1f",ground?"lands":"off the ground",now,watcher.getY(),ground&&!Double.isNaN(eraseFellFrom)?String.format(java.util.Locale.ROOT," (from %.2f: %.2f down)",eraseFellFrom,eraseFellFrom-watcher.getY()):"",watcher.getHealth()));
            eraseGround=ground;
        }
        if(Math.abs(watcher.getHealth()-eraseWatcher)>.01f){if(eraseWatcher>=0)note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d",eraseWatcher,watcher.getHealth(),now));eraseWatcher=watcher.getHealth();}
        if(Math.abs(caster.getHealth()-eraseCaster)>.01f){if(eraseCaster>=0)note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d",eraseCaster,caster.getHealth(),now));eraseCaster=caster.getHealth();}
        long ready=dev.sangwoo.celestialfall.xchara.XCharaAttack.eraseReady(caster);
        if(ready!=eraseReady){note(server,"caster's terrain delete ready again at "+ready+" (now "+now+": "+String.format(java.util.Locale.ROOT,"%.1f",(ready-now)/20.0)+" s)");eraseReady=ready;}
    }
    /**
     * (2.129.0) X Chara's E with the hack off, the three cuts: when they begin (which kind, where a going forward
     * ends, how far off the watcher is, its guard), each cut as it lands (the watcher's health), when they are over or
     * stopped short; when the caster is moved more than a quarter of a block in a tick; how far the watcher is thrown
     * (a tick's move of more than a quarter of a block, and where it comes to rest); either one's health as it changes;
     * how long the watcher is staggered; when they are ready again.
     */
    private void xcharaCut(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        Object[] d=dev.sangwoo.celestialfall.xchara.XCharaAttack.describeCutter(caster);
        double far=Math.hypot(watcher.getX()-caster.getX(),watcher.getZ()-caster.getZ());
        if(cutWas!=null&&cutWas.distanceTo(caster.getPos())>.25)
            note(server,String.format(java.util.Locale.ROOT,"the caster moved %.2f blocks in a tick at %d%s: now %.2f from the watcher",cutWas.distanceTo(caster.getPos()),now,d==null?"":" ("+(now-(Long)d[0])+" ticks into their cuts)",far));
        cutWas=caster.getPos();
        if(cutWatcherWas!=null&&cutWatcherWas.distanceTo(watcher.getPos())>.25)
            note(server,String.format(java.util.Locale.ROOT,"the watcher moved %.2f blocks in a tick at %d: now %.2f from the caster",cutWatcherWas.distanceTo(watcher.getPos()),now,far));
        cutWatcherWas=watcher.getPos();
        String key=d==null?"":d[0]+"/"+d[3];
        if(!key.equals(cutSeen)){
            if(d==null)note(server,String.format(java.util.Locale.ROOT,"caster's cuts over at %d; the watcher %.2f off, busy %s; ready again in %.1f s",now,far,
                dev.sangwoo.celestialfall.combat.CombatManager.busy(caster),Math.max(0,dev.sangwoo.celestialfall.xchara.XCharaAttack.cutterReady(caster)-now)/20.0));
            else{var to=(net.minecraft.util.math.Vec3d)d[2];
                note(server,String.format(java.util.Locale.ROOT,"caster's cuts: began at %d (%d ticks in), kind %d, goes forward %s, blows %d; the watcher %.2f off (guard %s, health %.1f)",(Long)d[0],now-(Long)d[0],(Integer)d[1],
                    to==null?"nowhere":String.format(java.util.Locale.ROOT,"%.2f blocks",Math.hypot(to.x-caster.getX(),to.z-caster.getZ())),(Integer)d[3],far,dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),watcher.getHealth()));}
            cutSeen=key;
        }
        boolean stag=dev.sangwoo.celestialfall.combat.CombatManager.actionLocked(watcher);
        if(stag&&cutStag==0)cutStag=now;
        if(!stag&&cutStag!=0){note(server,"the watcher could not act for "+(now-cutStag)+" ticks (until "+now+")");cutStag=0;}
        if(Math.abs(watcher.getHealth()-cutWatcher)>.01f){if(cutWatcher>=0)note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d",cutWatcher,watcher.getHealth(),now));cutWatcher=watcher.getHealth();}
        if(Math.abs(caster.getHealth()-cutCaster)>.01f){if(cutCaster>=0)note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d",cutCaster,caster.getHealth(),now));cutCaster=caster.getHealth();}
        long ready=dev.sangwoo.celestialfall.xchara.XCharaAttack.cutterReady(caster);
        if(ready!=cutReady){note(server,"caster's cuts ready again at "+ready+" (now "+now+": "+String.format(java.util.Locale.ROOT,"%.1f",(ready-now)/20.0)+" s)");cutReady=ready;}
    }
    private String slamSeen="";private long slamReady;private float slamWatcher=-1,slamCaster=-1;private net.minecraft.util.math.Vec3d slamWas;private boolean slamAir;private long slamOff;
    /**
     * (2.128.0) X Chara's G with the hack off, the slam: when one begins (how high it rises, how far off the watcher
     * is, its guard), when where it comes down is settled (from where it began, how far from the watcher), when it
     * lands (where the caster is, the watcher's health and how long it can do nothing), when it is over or stopped
     * short; when the caster is in its air and out of it; when the caster is moved more than a block in a tick; either
     * one's health as it changes; when it is ready again.
     */
    private void xcharaSlam(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        Object[] d=dev.sangwoo.celestialfall.xchara.XCharaAttack.describeSlam(caster);
        double far=Math.hypot(watcher.getX()-caster.getX(),watcher.getZ()-caster.getZ());
        if(slamWas!=null&&slamWas.distanceTo(caster.getPos())>1)
            note(server,String.format(java.util.Locale.ROOT,"the caster moved %.2f blocks in a tick at %d: now (%.2f, %.2f, %.2f), %.2f from the watcher, yaw %.0f",slamWas.distanceTo(caster.getPos()),now,caster.getX(),caster.getY(),caster.getZ(),far,caster.getYaw()));
        slamWas=caster.getPos();
        boolean air=dev.sangwoo.celestialfall.xchara.XCharaAttack.airborne(caster);
        if(air!=slamAir){slamAir=air;note(server,"the caster in the air of their slam: "+air+" at "+now+(d==null?"":" ("+(now-(Long)d[0])+" ticks in)"));}
        String key=d==null?"":d[0]+"/"+(d[2]!=null)+"/"+d[3];
        if(!key.equals(slamSeen)){
            if(d==null)note(server,String.format(java.util.Locale.ROOT,"caster's slam over at %d; the caster at (%.2f, %.2f, %.2f), busy %s; ready again in %.1f s",now,caster.getX(),caster.getY(),caster.getZ(),
                dev.sangwoo.celestialfall.combat.CombatManager.busy(caster),Math.max(0,dev.sangwoo.celestialfall.xchara.XCharaAttack.slamReady(caster)-now)/20.0));
            else{var land=(net.minecraft.util.math.Vec3d)d[2];
                note(server,String.format(java.util.Locale.ROOT,"caster's slam: began at %d (%d ticks in), rise %.2f, comes down %s, blows %d; the caster at (%.2f, %.2f, %.2f), the watcher %.2f off (guard %s, health %.1f, can do nothing for %d more ticks)",(Long)d[0],now-(Long)d[0],(Double)d[1],
                    land==null?"not settled":String.format(java.util.Locale.ROOT,"at (%.2f, %.2f, %.2f), %.2f from the watcher",land.x,land.y,land.z,Math.hypot(land.x-watcher.getX(),land.z-watcher.getZ())),(Integer)d[3],
                    caster.getX(),caster.getY(),caster.getZ(),far,dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),watcher.getHealth(),dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher)?1:0));}
            slamSeen=key;
        }
        boolean off=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher);
        if(off&&slamOff==0)slamOff=now;
        if(!off&&slamOff!=0){note(server,"the watcher could do nothing for "+(now-slamOff)+" ticks (until "+now+")");slamOff=0;}
        if(Math.abs(watcher.getHealth()-slamWatcher)>.01f){if(slamWatcher>=0)note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d",slamWatcher,watcher.getHealth(),now));slamWatcher=watcher.getHealth();}
        if(Math.abs(caster.getHealth()-slamCaster)>.01f){if(slamCaster>=0)note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d",slamCaster,caster.getHealth(),now));slamCaster=caster.getHealth();}
        long ready=dev.sangwoo.celestialfall.xchara.XCharaAttack.slamReady(caster);
        if(ready!=slamReady){note(server,"caster's slam ready again at "+ready+" (now "+now+": "+String.format(java.util.Locale.ROOT,"%.1f",(ready-now)/20.0)+" s)");slamReady=ready;}
    }
    private long[] weakenSeen;private long weakenLeft,weakenReady=Long.MIN_VALUE,weakenCasterLeft;
    /**
     * (2.126.0) X Chara's T with the hack on, the weakening: when its "!!!" begins and whom it marks, when it is over
     * (and whether the watcher is weakened then, for how long), when the watcher's weakening ends, when it is ready
     * again; whether the caster is held through it.
     */
    private void xcharaWeaken(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        long[] d=dev.sangwoo.celestialfall.xchara.XCharaWeaken.describe(caster);
        long left=dev.sangwoo.celestialfall.xchara.XCharaWeaken.left(watcher),ready=dev.sangwoo.celestialfall.xchara.XCharaWeaken.ready(caster);
        if(d!=null&&(weakenSeen==null||d[0]!=weakenSeen[0]))
            note(server,String.format(java.util.Locale.ROOT,"caster's weakening began at %d, marking %s %.2f blocks off (watcher's guard %s); the caster held %s, the watcher marked %s",d[0],d[1]==watcher.getId()?"the watcher":"entity "+d[1],caster.distanceTo(watcher),
                dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster),dev.sangwoo.celestialfall.xchara.XCharaWeaken.marked(watcher)));
        if(d==null&&weakenSeen!=null)
            note(server,String.format(java.util.Locale.ROOT,"caster's weakening over at %d (%d in): the watcher weakened %s (%d ticks left); ready again at %d (%.1f s); the caster held %s",now,now-weakenSeen[0],left>0,left,ready,(ready-now)/20.0,dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster)));
        if(left>weakenLeft)note(server,"the watcher weakened at "+now+": "+left+" ticks of it (its body "+watcher.getId()+", alive "+watcher.isAlive()+")");
        if(left==0&&weakenLeft>0)note(server,"the watcher's weakening over at "+now+" (it had "+weakenLeft+" ticks left the tick before; alive "+watcher.isAlive()+")");
        long mine=dev.sangwoo.celestialfall.xchara.XCharaWeaken.left(caster);
        if(mine>weakenCasterLeft)note(server,"the CASTER weakened at "+now+": "+mine+" ticks");
        weakenCasterLeft=mine;
        if(ready!=weakenReady){note(server,"caster's weakening ready again at "+ready+" (now "+now+")");weakenReady=ready;}
        weakenSeen=d;weakenLeft=left;
    }
    private long[] pullSeen;private long pullReady=Long.MIN_VALUE;private float pullHealth=-1;private net.minecraft.util.math.Vec3d pullWas;
    /**
     * (2.127.0) X Chara's Y with the hack on, the pull: when its "!!!" begins and whom it marks (how far off, their
     * guard), when it is over and how (1 pulled, 2 blocked, 3 called off), where the watcher is then from the caster,
     * which way it faces, whether anything holds or disables it, its health; when the watcher is moved more than a
     * block in a tick; when it is ready again.
     */
    private void xcharaPull(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        long[] d=dev.sangwoo.celestialfall.xchara.XCharaPull.describe(caster);
        long ready=dev.sangwoo.celestialfall.xchara.XCharaPull.ready(caster);
        double far=Math.hypot(watcher.getX()-caster.getX(),watcher.getZ()-caster.getZ());
        if(pullWas!=null&&pullWas.distanceTo(watcher.getPos())>1)
            note(server,String.format(java.util.Locale.ROOT,"the watcher moved %.2f blocks in a tick at %d: now (%.2f, %.2f, %.2f), %.2f from the caster, yaw %.0f",pullWas.distanceTo(watcher.getPos()),now,watcher.getX(),watcher.getY(),watcher.getZ(),far,watcher.getYaw()));
        pullWas=watcher.getPos();
        if(d!=null&&(pullSeen==null||d[0]!=pullSeen[0]))
            note(server,String.format(java.util.Locale.ROOT,"caster's pull began at %d, marking %s %.2f blocks off (watcher's guard %s, yaw %.0f, health %.1f); the caster held %s, the watcher marked %s",d[0],d[1]==watcher.getId()?"the watcher":"entity "+d[1],far,
                dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),watcher.getYaw(),watcher.getHealth(),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster),dev.sangwoo.celestialfall.xchara.XCharaPull.marked(watcher)));
        if(d==null&&pullSeen!=null){
            double[] l=dev.sangwoo.celestialfall.xchara.XCharaPull.last(caster);
            note(server,String.format(java.util.Locale.ROOT,"caster's pull over at %d (%d in), how %s: the watcher %.2f from the caster at (%.2f, %.2f, %.2f), yaw %.0f, health %.1f, held %s, incapacitated %s, action locked %s; ready again at %d (%.1f s); the caster held %s; caster at (%.2f, %.2f, %.2f) yaw %.0f",now,now-pullSeen[0],
                l==null?"?":(int)l[0]+String.format(java.util.Locale.ROOT," (from (%.2f, %.2f, %.2f) to (%.2f, %.2f, %.2f))",l[2],l[3],l[4],l[5],l[6],l[7]),far,watcher.getX(),watcher.getY(),watcher.getZ(),watcher.getYaw(),watcher.getHealth(),
                dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher),dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher),dev.sangwoo.celestialfall.combat.CombatManager.actionLocked(watcher),
                ready,(ready-now)/20.0,dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster),caster.getX(),caster.getY(),caster.getZ(),caster.getYaw()));
        }
        if(Math.abs(watcher.getHealth()-pullHealth)>.01f){if(pullHealth>=0)note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d",pullHealth,watcher.getHealth(),now));pullHealth=watcher.getHealth();}
        if(ready!=pullReady){note(server,"caster's pull ready again at "+ready+" (now "+now+")");pullReady=ready;}
        pullSeen=d;
    }
    private boolean blinkSeen;private long blinkReady=Long.MIN_VALUE,blinkBegan;private double[] blinkLast;private float blinkHealth=-1;private net.minecraft.util.math.Vec3d blinkWas;
    /**
     * (2.138.0) X Chara's Z, the teleport: when it begins (where the caster stands, which way they look, their hack),
     * when it is over and how (1 moved, 2 called off), from where to where and how far, where the caster really is
     * then and how far from the watcher; when the caster is moved more than a block in a tick; the caster's health
     * as it changes; when it is ready again.
     */
    private boolean blinkCleave,blinkHack;
    private void xcharaBlink(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null)return;
        // (noted with or without the watcher there: it may have left by the end of the script)
        // (2.139.0) a skill of the knife's begun or over (H's two are the boss's alone: none begins from the caster's H)
        boolean cleave=dev.sangwoo.celestialfall.xchara.XCharaAttack.cleaving(caster);
        if(cleave!=blinkCleave){blinkCleave=cleave;note(server,"caster's knife skill "+(cleave?"begun":"over")+" at "+now+" (hack "+dev.sangwoo.celestialfall.xchara.XCharaHack.on(caster)+")");}
        if(dev.sangwoo.celestialfall.xchara.XCharaHack.on(caster)!=blinkHack){blinkHack=!blinkHack;note(server,"caster's hack "+(blinkHack?"on":"off")+" at "+now+"; knife skill running "+cleave+", busy "+dev.sangwoo.celestialfall.combat.CombatManager.busy(caster));}
        if(watcher==null)return;
        boolean on=dev.sangwoo.celestialfall.xchara.XCharaBlink.casting(caster);
        long ready=dev.sangwoo.celestialfall.xchara.XCharaBlink.ready(caster);
        double far=Math.hypot(watcher.getX()-caster.getX(),watcher.getZ()-caster.getZ());
        if(blinkWas!=null&&blinkWas.distanceTo(caster.getPos())>1)
            note(server,String.format(java.util.Locale.ROOT,"the caster moved %.2f blocks in a tick at %d: now (%.2f, %.2f, %.2f), %.2f from the watcher, yaw %.0f",blinkWas.distanceTo(caster.getPos()),now,caster.getX(),caster.getY(),caster.getZ(),far,caster.getYaw()));
        blinkWas=caster.getPos();
        if(on&&!blinkSeen){blinkBegan=now;
            note(server,String.format(java.util.Locale.ROOT,"caster's teleport began at %d: at (%.2f, %.2f, %.2f) yaw %.0f, hack %s, the watcher %.2f off; busy %s, held %s",now,caster.getX(),caster.getY(),caster.getZ(),caster.getYaw(),
                dev.sangwoo.celestialfall.xchara.XCharaHack.on(caster),far,dev.sangwoo.celestialfall.combat.CombatManager.busy(caster),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster)));}
        double[] l=dev.sangwoo.celestialfall.xchara.XCharaBlink.last(caster);
        if(l!=null&&(blinkLast==null||l[1]!=blinkLast[1]))
            note(server,String.format(java.util.Locale.ROOT,"caster's teleport over at %d (%d in), how %d: from (%.2f, %.2f, %.2f) to (%.2f, %.2f, %.2f), %.2f on; the caster at (%.2f, %.2f, %.2f) yaw %.0f, %.2f from the watcher, health %.1f; ready again at %d (%.1f s)",now,now-blinkBegan,(int)l[0],
                l[2],l[3],l[4],l[5],l[6],l[7],Math.hypot(l[5]-l[2],l[7]-l[4]),caster.getX(),caster.getY(),caster.getZ(),caster.getYaw(),far,caster.getHealth(),ready,(ready-now)/20.0));
        blinkLast=l;blinkSeen=on;
        if(Math.abs(caster.getHealth()-blinkHealth)>.01f){if(blinkHealth>=0)note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d (teleport on its way %s)",blinkHealth,caster.getHealth(),now,on));blinkHealth=caster.getHealth();}
        if(ready!=blinkReady){note(server,"caster's teleport ready again at "+ready+" (now "+now+")");blinkReady=ready;}
    }
    private String restoreSeen="";private float restoreHealth=-1;
    /** The caster's E as the server keeps it (when it began, whether its heal landed, when it is ready again) and their health, at each change. */
    private void xcharaE(MinecraftServer server){
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        if(caster==null)return;
        long now=server.getOverworld().getTime();
        if(Math.abs(caster.getHealth()-restoreHealth)>.01f){note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d",restoreHealth,caster.getHealth(),now));restoreHealth=caster.getHealth();}
        long[] e=dev.sangwoo.celestialfall.xchara.XCharaHeal.describe(caster);
        String key=e==null?"none":e[0]+"/"+e[1]+"/"+e[2];
        if(key.equals(restoreSeen))return;
        restoreSeen=key;
        if(e!=null)note(server,String.format(java.util.Locale.ROOT,"caster's E at %d: %s, healed %s, ready again at %d (%.2f s on); busy %s",now,e[0]<0?"none in flight":"began "+e[0],e[1]==1,e[2],(e[2]-now)/20.0,
            dev.sangwoo.celestialfall.xchara.XCharaHeal.busy(caster)));
    }
    private float cleaveHealth=-1;private String cleaveSeen="";private boolean cleaveHeld;private net.minecraft.util.math.Vec3d cleaveAt;private double cleaveMoved;
    /**
     * (2.121.0) X Chara's R with the hack on, the cleave: the caster's knife (which hit, when it began, its blows, when
     * the jab is ready again) at each change, the watcher's health at each change, and the watcher's incapacitation:
     * when it comes and goes and how far the watcher moved through it (it holds W: "WALK+"). (2.133.0: the cleave is gone,
     * H with the hack on the terrain delete with its own check, MP_ONLY=xcharaerase; this logs the jab's.)
     */
    private void xcharaR(MinecraftServer server){
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(p->!caster(p)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        long now=server.getOverworld().getTime();
        if(cleaveHealth<0)cleaveHealth=watcher.getHealth();
        if(Math.abs(watcher.getHealth()-cleaveHealth)>.01f){note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d",cleaveHealth,watcher.getHealth(),now));cleaveHealth=watcher.getHealth();}
        var h=dev.sangwoo.celestialfall.xchara.XCharaAttack.hit(caster);
        long jab=dev.sangwoo.celestialfall.xchara.XCharaAttack.jabReady(caster);
        String key=h==null?"none":h.combo()+"/"+h.start()+"/"+h.blows()+"/"+jab;
        if(!key.equals(cleaveSeen)){
            cleaveSeen=key;
            if(h!=null)note(server,String.format(java.util.Locale.ROOT,"caster's knife at %d: hit %d began %d, %d blows landed; jab ready at %d (%.2f s on); busy %s",now,h.combo(),h.start(),h.blows(),jab,(jab-now)/20.0,
                dev.sangwoo.celestialfall.xchara.XCharaAttack.busy(caster)));
        }
        boolean held=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher);
        if(held&&cleaveAt!=null)cleaveMoved+=watcher.getPos().distanceTo(cleaveAt);
        if(held!=cleaveHeld){
            if(held){cleaveMoved=0;note(server,String.format(java.util.Locale.ROOT,"watcher incapacitated at %d (speed %.4f)",now,watcher.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));}
            else note(server,String.format(java.util.Locale.ROOT,"watcher free again at %d: moved %.3f blocks through it (speed %.4f)",now,cleaveMoved,watcher.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.GENERIC_MOVEMENT_SPEED)));
            cleaveHeld=held;
        }
        cleaveAt=watcher.getPos();
    }
    private Object[] cloneSeen;private net.minecraft.util.math.Vec3d cloneWatcherAt;private double cloneMoved;private long cloneReady=Long.MIN_VALUE;
    /**
     * (2.125.0) X Chara's R with the hack on, the double: when it begins and whom it marks, when the one marked is seized
     * (and where the wall's foot is), when they are in the wall (where they are then, what it dealt), when it is over and
     * when it is ready again; how far the watcher moved while seized, before the wall.
     */
    private void xcharaClone(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        var d=dev.sangwoo.celestialfall.xchara.XCharaClone.describe(caster);
        long ready=dev.sangwoo.celestialfall.xchara.XCharaClone.ready(caster);
        if(d!=null&&(cloneSeen==null||!d[0].equals(cloneSeen[0])))
            note(server,String.format(java.util.Locale.ROOT,"caster's double began at %d, marking %s %.2f blocks off (watcher's guard %s)",(Long)d[0],(Integer)d[4]==watcher.getId()?"the watcher":"entity "+d[4],caster.distanceTo(watcher),dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)));
        if(d!=null&&(Boolean)d[1]&&(cloneSeen==null||!(Boolean)cloneSeen[1]||!d[0].equals(cloneSeen[0]))){
            var wall=(net.minecraft.util.math.Vec3d)d[5];
            note(server,String.format(java.util.Locale.ROOT,"caster's double: the watcher seized at %d (%d in) at %.2f %.2f %.2f, %.2f blocks from the caster; the wall's foot %.2f %.2f %.2f, %.2f blocks behind it; the watcher held %s, shielded from a blow %s; the caster held %s",
                now,now-(Long)d[0],watcher.getX(),watcher.getY(),watcher.getZ(),caster.distanceTo(watcher),wall.x,wall.y,wall.z,wall.distanceTo(watcher.getPos()),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher),
                dev.sangwoo.celestialfall.xchara.XCharaClone.shielded(watcher,server.getOverworld().getDamageSources().playerAttack(caster)),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster)));
            cloneWatcherAt=watcher.getPos();cloneMoved=0;
        }
        if(d!=null&&(Boolean)d[1]&&!(Boolean)d[2]&&cloneWatcherAt!=null)cloneMoved=Math.max(cloneMoved,watcher.getPos().distanceTo(cloneWatcherAt));
        if(d!=null&&(Boolean)d[2]&&(cloneSeen==null||!(Boolean)cloneSeen[2]||!d[0].equals(cloneSeen[0]))){
            var wall=(net.minecraft.util.math.Vec3d)d[5];
            note(server,String.format(java.util.Locale.ROOT,"caster's double: the watcher in the wall at %d (%d in): dealt %.1f, the watcher %.3f blocks from the wall's foot, facing %.0f (the caster %.0f); it moved %.3f blocks while seized; the caster held %s",
                now,now-(Long)d[0],(Float)d[3],watcher.getPos().distanceTo(wall),net.minecraft.util.math.MathHelper.wrapDegrees(watcher.getYaw()),net.minecraft.util.math.MathHelper.wrapDegrees(caster.getYaw()),cloneMoved,dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster)));
        }
        if(d==null&&cloneSeen!=null)
            note(server,String.format(java.util.Locale.ROOT,"caster's double over at %d (%d in): seized %s, in the wall %s, dealt %.1f; ready again at %d (%.1f s); the watcher held %s",
                now,now-(Long)cloneSeen[0],cloneSeen[1],cloneSeen[2],(Float)cloneSeen[3],ready,(ready-now)/20.0,dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher)));
        if(ready!=cloneReady){note(server,"caster's double ready again at "+ready+" (now "+now+")");cloneReady=ready;}
        cloneSeen=d;
    }
    private String hackSeen="";
    /** The caster's hack as the server has it, whenever it (or their body, or their stand) changes: with whether they may have it on and whether their Q is heard. */
    private void hack(MinecraftServer server){
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        if(caster==null)return;
        boolean on=dev.sangwoo.celestialfall.xchara.XCharaHack.on(caster);
        String stand=dev.sangwoo.celestialfall.progression.ProgressManager.profile(caster).stand();
        String key=on+"/"+caster.getId()+"/"+stand+"/"+caster.isAlive();
        if(key.equals(hackSeen))return;
        hackSeen=key;
        note(server,String.format(java.util.Locale.ROOT,"caster's hack %s at %d (stand %s, alive %s, body %d; may have it on %s, held %s)",on?"ON":"off",server.getOverworld().getTime(),stand,caster.isAlive(),caster.getId(),
            dev.sangwoo.celestialfall.xchara.XCharaHack.may(caster),caster.isAlive()&&dev.sangwoo.celestialfall.xchara.XCharaHack.held(caster)));
    }
    private String knifeSeen="";private int knifeBlows;private float knifeHealth=-1;private net.minecraft.util.math.Vec3d knifeWatcherAt,knifeThrownFrom;private long knifeUntil,knifeReady=Long.MIN_VALUE,knifeThrown=-1;
    /**
     * X Chara's basic attack (2.114.0) as the server keeps it: each of the caster's hits as it begins (which, the way
     * it goes, how far ahead the watcher stands, its guard), each of its blows as it lands, when the attack rests until,
     * the watcher's health at each change (its guard, whether it is staggered), every move of the watcher of more than a
     * hundredth of a block while a hit is in flight (a blow but the finisher's last throws no one: there should be none
     * before it), and how far it has flown every five ticks after the finisher's last blow.
     */
    private void knife(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        var h=dev.sangwoo.celestialfall.xchara.XCharaAttack.hit(caster);
        String key=h==null||h.combo()==0?"":h.combo()+"@"+h.start();
        if(!key.isEmpty()&&!key.equals(knifeSeen)){
            var f=net.minecraft.util.math.Vec3d.fromPolar(0,h.yaw());var d=watcher.getPos().subtract(caster.getPos());
            note(server,String.format(java.util.Locale.ROOT,"caster's hit %d began at %d (yaw %.0f): the watcher %.2f ahead, %.2f aside; its guard %s; the caster held by it %s",h.combo(),h.start(),h.yaw(),
                d.dotProduct(f),d.dotProduct(new net.minecraft.util.math.Vec3d(-f.z,0,f.x)),dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),dev.sangwoo.celestialfall.xchara.XCharaAttack.busy(caster)));
            knifeBlows=0;knifeUntil=now+dev.sangwoo.celestialfall.xchara.XCharaCombo.LENGTH[h.combo()];
        }
        if(key.isEmpty()&&!knifeSeen.isEmpty())note(server,"caster's combo over or stopped at "+now+" (was hit "+knifeSeen+")");
        knifeSeen=key;
        if(h!=null&&h.combo()>0&&h.blows()!=knifeBlows){
            for(int i=knifeBlows;i<h.blows();i++)note(server,String.format(java.util.Locale.ROOT,"  hit %d's blow %d landed at %d (%d in)",h.combo(),i,now,now-h.start()));
            knifeBlows=h.blows();
        }
        long ready=dev.sangwoo.celestialfall.xchara.XCharaAttack.ready(caster);
        if(ready!=knifeReady){note(server,String.format(java.util.Locale.ROOT,"caster's attack rests until %d (now %d: %.2f s)",ready,now,(ready-now)/20.0));knifeReady=ready;}
        if(Math.abs(watcher.getHealth()-knifeHealth)>.01f){
            float lost=knifeHealth-watcher.getHealth();
            note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d (guard %s, staggered %s, the caster's health %.1f)",knifeHealth,watcher.getHealth(),now,
                dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher),dev.sangwoo.celestialfall.combat.CombatManager.staggered(watcher),caster.getHealth()));
            // the lunge (10): how far it throws them
            if(h!=null&&dev.sangwoo.celestialfall.xchara.XCharaCombo.last(h.combo())&&h.blows()==1&&Math.abs(lost-10)<.01f){knifeThrown=now;knifeThrownFrom=knifeWatcherAt==null?watcher.getPos():knifeWatcherAt;}
            knifeHealth=watcher.getHealth();
        }
        if(knifeWatcherAt!=null&&now<=knifeUntil&&knifeThrown<0&&watcher.getPos().distanceTo(knifeWatcherAt)>.01)
            note(server,String.format(java.util.Locale.ROOT,"  the watcher moved %.3f at %d (a hit in flight)",watcher.getPos().distanceTo(knifeWatcherAt),now));
        if(knifeThrown>=0&&(now-knifeThrown)%5==0){
            note(server,String.format(java.util.Locale.ROOT,"  +%d after the last blow: the watcher %.2f blocks from where it stood (%.2f up)",now-knifeThrown,
                watcher.getPos().distanceTo(knifeThrownFrom),watcher.getY()-knifeThrownFrom.y));
            if(now-knifeThrown>=40)knifeThrown=-1;
        }
        knifeWatcherAt=watcher.getPos();
    }
    /** (2.107.0) The server tick each player was found dead (or joined dead), and the hotbar slot each was last seen with. */
    private final Map<UUID,Long> deadAt=new HashMap<>();private final Map<UUID,Integer> slots=new HashMap<>();
    /**
     * Coming back to life by itself (2.107.0, MP_ONLY=death) as the server keeps it: each player's death (when, where),
     * every second while dead whether its body is still in the world (Minecraft took the dead out a second after they
     * died) and where it lies, its coming back (when, how long after it died or joined dead, where), and every change of
     * its hotbar slot (alive or dead: none may come while dead).
     */
    private void deaths(MinecraftServer server){
        long now=server.getOverworld().getTime();
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=p.getGameProfile().getName();int slot=p.getInventory().selectedSlot;
            Integer was=slots.put(p.getUuid(),slot);
            if(was!=null&&was!=slot)note(server,String.format(java.util.Locale.ROOT,"%s slot %d -> %d at tick %d (%s)",who,was,slot,now,p.isAlive()?"alive":"dead"));
            Long since=deadAt.get(p.getUuid());
            if(!p.isAlive()&&since==null){deadAt.put(p.getUuid(),now);note(server,String.format(java.util.Locale.ROOT,"%s died at tick %d at %.2f %.2f %.2f",who,now,p.getX(),p.getY(),p.getZ()));}
            else if(!p.isAlive()&&(now-since)%20==0)note(server,String.format(java.util.Locale.ROOT,"%s dead %d ticks: at %.2f %.2f %.2f, body in the world %s (removed %s), death time %d",who,now-since,p.getX(),p.getY(),p.getZ(),p.getServerWorld().getPlayers().contains(p),p.isRemoved(),p.deathTime));
            else if(p.isAlive()&&since!=null){deadAt.remove(p.getUuid());note(server,String.format(java.util.Locale.ROOT,"%s alive again at tick %d, %d ticks after it died (or joined dead), at %.2f %.2f %.2f",who,now,now-since,p.getX(),p.getY(),p.getZ()));}
        }
    }
    /**
     * X Chara's G (2.112.0) as the server keeps it: each one's start (the one it marked, how far), its strange space,
     * its end (with its ready tick and what it dealt), the watcher's health at each change (and its guard), whether the
     * two are held (how far each moves a tick while it holds them) and where the watcher goes once it is over.
     */
    private Object[] danceSeen;private float danceHealth=-1;private net.minecraft.util.math.Vec3d danceCaster,danceWatcher;private long danceOver=-1,danceReady=Long.MIN_VALUE;private double danceMoved,danceWatcherMoved;
    /** Only the samurai's G's script (2.143.0, MP_ONLY=samurai). */
    static final boolean SAMURAI_ONLY="samurai".equals(System.getProperty("botand.mp.only"));
    private Object[] flashSeen;private net.minecraft.util.math.Vec3d flashCaster,flashWatcher;private double flashMoved,flashWatcherMoved;private long flashOver=-1,flashReady=Long.MIN_VALUE;private float flashHealth=-1;
    /** The samurai's G as the server has it: its start, its cutscene (where its user was put), its end and what it dealt, when it is ready again, how far the two moved while held, the watcher's health as it changes and its flight after. */
    private void samurai(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        var d=dev.sangwoo.celestialfall.samurai.SamuraiUltimate.describe(caster);
        long ready=dev.sangwoo.celestialfall.samurai.SamuraiUltimate.ready(caster);
        if(d!=null&&(flashSeen==null||!d[0].equals(flashSeen[0]))){
            note(server,String.format(java.util.Locale.ROOT,"caster's G began at %d, marking %s %.2f blocks off (watcher's guard %s)",(Long)d[0],(Integer)d[3]==watcher.getId()?"the watcher":"entity "+d[3],caster.distanceTo(watcher),dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)));
            flashCaster=caster.getPos();flashWatcher=watcher.getPos();flashMoved=flashWatcherMoved=0;
        }
        if(d!=null&&(Boolean)d[1]&&(flashSeen==null||!(Boolean)flashSeen[1]||!d[0].equals(flashSeen[0]))){
            note(server,String.format(java.util.Locale.ROOT,"caster's G: its cutscene at %d (%d in); the caster put %.2f blocks from the watcher (%.2f from where it stood), held %s, the watcher held %s",now,now-(Long)d[0],
                caster.distanceTo(watcher),caster.getPos().distanceTo(flashCaster),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher)));
            flashCaster=caster.getPos();flashMoved=0;
        }
        if(d!=null){
            flashMoved=Math.max(flashMoved,caster.getPos().distanceTo(flashCaster));
            if((Boolean)d[1]&&dev.sangwoo.celestialfall.samurai.SamuraiUltimate.held(watcher))flashWatcherMoved=Math.max(flashWatcherMoved,watcher.getPos().distanceTo(flashWatcher));
            else if(!(Boolean)d[1])flashWatcher=watcher.getPos();
        }
        if(d==null&&flashSeen!=null){
            note(server,String.format(java.util.Locale.ROOT,"caster's G over at %d (%d in): dealt %.1f, ready again at %d (%.1f s); the caster moved %.3f blocks at most while held, the watcher %.3f while held in its cutscene",
                now,now-(Long)flashSeen[0],(Float)flashSeen[2],ready,(ready-now)/20.0,flashMoved,flashWatcherMoved));
            flashOver=now;
        }
        if(d!=null&&flashSeen!=null&&d[0].equals(flashSeen[0])&&(now-(Long)d[0])>=dev.sangwoo.celestialfall.samurai.SamuraiRules.LAUNCH&&(now-(Long)d[0])<=dev.sangwoo.celestialfall.samurai.SamuraiRules.LAUNCH+40&&(now-(Long)d[0]-dev.sangwoo.celestialfall.samurai.SamuraiRules.LAUNCH)%5==0)
            note(server,String.format(java.util.Locale.ROOT,"  thrown +%d: the watcher %.2f blocks from where it was held (%.2f up), velocity %.2f %.2f %.2f",now-(Long)d[0]-dev.sangwoo.celestialfall.samurai.SamuraiRules.LAUNCH,
                watcher.getPos().distanceTo(flashWatcher),watcher.getY()-flashWatcher.y,watcher.getVelocity().x,watcher.getVelocity().y,watcher.getVelocity().z));
        if(ready!=flashReady){note(server,"caster's G ready again at "+ready+" (now "+now+")");flashReady=ready;}
        if(Math.abs(watcher.getHealth()-flashHealth)>.01f){note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d (guard %s)",flashHealth,watcher.getHealth(),now,dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)));flashHealth=watcher.getHealth();}
        flashSeen=d;
    }
    private void xchara(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        var d=dev.sangwoo.celestialfall.xchara.XCharaUltimate.describe(caster);
        long ready=dev.sangwoo.celestialfall.xchara.XCharaUltimate.ready(caster);
        if(d!=null&&(danceSeen==null||!d[0].equals(danceSeen[0]))){
            note(server,String.format(java.util.Locale.ROOT,"caster's G began at %d, marking %s %.2f blocks off (watcher's guard %s)",(Long)d[0],(Integer)d[3]==watcher.getId()?"the watcher":"entity "+d[3],caster.distanceTo(watcher),dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)));
            danceCaster=caster.getPos();danceWatcher=watcher.getPos();danceMoved=danceWatcherMoved=0;
        }
        if(d!=null&&(Boolean)d[1]&&(danceSeen==null||!(Boolean)danceSeen[1]||!d[0].equals(danceSeen[0])))
            note(server,String.format(java.util.Locale.ROOT,"caster's G: its strange space at %d (%d in); the caster held %s, the watcher held %s",now,now-(Long)d[0],dev.sangwoo.celestialfall.stand.KagenoManager.frozen(caster),dev.sangwoo.celestialfall.stand.KagenoManager.frozen(watcher)));
        if(d!=null){
            danceMoved=Math.max(danceMoved,caster.getPos().distanceTo(danceCaster));
            if((Boolean)d[1])danceWatcherMoved=Math.max(danceWatcherMoved,watcher.getPos().distanceTo(danceWatcher));else danceWatcher=watcher.getPos();
        }
        if(d==null&&danceSeen!=null){
            note(server,String.format(java.util.Locale.ROOT,"caster's G over at %d (%d in): dealt %.1f, ready again at %d (%.1f s); the caster moved %.3f blocks at most while held, the watcher %.3f in its strange space",
                now,now-(Long)danceSeen[0],(Float)danceSeen[2],ready,(ready-now)/20.0,danceMoved,danceWatcherMoved));
            danceOver=now;danceWatcher=watcher.getPos();
        }
        if(danceOver>=0&&now-danceOver<=40&&(now-danceOver)%5==0)
            note(server,String.format(java.util.Locale.ROOT,"  +%d: the watcher %.2f blocks from where it stood (%.2f up), velocity %.2f %.2f %.2f",now-danceOver,
                watcher.getPos().distanceTo(danceWatcher),watcher.getY()-danceWatcher.y,watcher.getVelocity().x,watcher.getVelocity().y,watcher.getVelocity().z));
        if(ready!=danceReady){note(server,"caster's G ready again at "+ready+" (now "+now+")");danceReady=ready;}
        if(Math.abs(watcher.getHealth()-danceHealth)>.01f){note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d (guard %s)",danceHealth,watcher.getHealth(),now,dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)));danceHealth=watcher.getHealth();}
        danceSeen=d;
    }
    /** Only Lee So-sang's basic attack's script (2.77.0, MP_ONLY=isosang). */
    static final boolean ISOSANG_ONLY="isosang".equals(System.getProperty("botand.mp.only"))||"isosange".equals(System.getProperty("botand.mp.only"))||"isosangr".equals(System.getProperty("botand.mp.only"))||"isosangh".equals(System.getProperty("botand.mp.only"))||"isosangg".equals(System.getProperty("botand.mp.only"))||"isosangz".equals(System.getProperty("botand.mp.only"))||"isosangdodge".equals(System.getProperty("botand.mp.only"))||"isosangvolley".equals(System.getProperty("botand.mp.only"))||"isosangt".equals(System.getProperty("botand.mp.only"))||"isosangy".equals(System.getProperty("botand.mp.only"))||"isosanghh".equals(System.getProperty("botand.mp.only"))||"isosanggauge".equals(System.getProperty("botand.mp.only"));
    /** (2.113.0) The caster's gauge and the watcher's slow last noted. */
    private String gaugeNoted="",zoneSlowNoted="";
    private String hitSeen="";private int blowsSeen;private float watcherHealth=-1;private net.minecraft.util.math.Vec3d watcherAt;private long watchUntil;
    private String eSeen="";private net.minecraft.util.math.Vec3d thrustFrom,casterFrom;private long thrustAt,giantSeen=-1;
    /**
     * Lee So-sang's basic attack (2.77.0) as the server keeps it: the caster's hits (each one, its blows as they land, its
     * rest), the watcher's health (each blow), its guard, and where it is: every move of more than a hundredth of a block
     * while a hit is in flight or for a second after one (a blow throws no one: there should be none).
     */
    private float dodgeHealth=-1;private String dodgeSeen="";private int onSeen=-1;
    /** (2.95.0) The caster's H basic attack last logged: its start, its blows, when it is ready again. */
    private long volleySeen=-1,vReadySeen=-1;private int volleyBlows;
    /** (2.96.0) The caster's T last logged: its start, its blows, when it is ready again. */
    private long lungeSeen=-1,tReadySeen=-1;private int lungeBlows;
    /** (2.97.0) The caster's Y last logged: its start, its blows, when it is ready again; whether the watcher was caged, and where it stood a tick ago. */
    private long cageSeen=-1,yReadySeen=-1;private int cageBlows;private boolean cagedSeen;private net.minecraft.util.math.Vec3d cageWatcherAt;
    /** (2.101.0) The caster's H again last logged: its start and its blows. */
    private long finaleSeen=-1;private int finaleBlows;
    private long sweepSeen=-1,rReadySeen=-1,formSeen=-1,hReadySeen=-1,gSeen=-1,gReadySeen=-1,zFrom=-1;private dev.sangwoo.celestialfall.isosang.IsosangRules.ZState zSeen;private net.minecraft.util.math.Vec3d gFrom;private float gHealth;private boolean formOver;private double formFloor;
    private void isosang(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
        if(caster==null||watcher==null)return;
        // (2.113.0) the caster's H gauge (and on H when it runs dry and the swords flare), the watcher's slow
        {
            int gu=dev.sangwoo.celestialfall.isosang.IsosangAttack.gauge(caster);double[] fg=dev.sangwoo.celestialfall.isosang.IsosangAttack.formationGauge(caster);
            String gs=gu+(fg==null?"":String.format(java.util.Locale.ROOT," %.2f %.2f",fg[0],fg[1]));
            if(!gs.equals(gaugeNoted)){gaugeNoted=gs;note(server,"caster's H gauge: "+gu+"/"+dev.sangwoo.celestialfall.isosang.IsosangRules.GAUGE_FULL+(fg==null?"":String.format(java.util.Locale.ROOT,", on H: it runs dry %.2f ticks in and the swords flare %.2f ticks in",fg[0],fg[1]))+" (tick "+now+")");}
            var sp=watcher.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);var mod=sp==null?null:sp.getModifier(dev.sangwoo.celestialfall.combat.CombatManager.SLOW);
            String ws=mod==null?"none":String.format(java.util.Locale.ROOT,"%.2f",mod.getValue());
            if(!ws.equals(zoneSlowNoted)){zoneSlowNoted=ws;var fo=dev.sangwoo.celestialfall.isosang.IsosangAttack.formationNow(caster);
                note(server,"watcher's slow: "+ws+" (tick "+now+(fo==null?"":String.format(java.util.Locale.ROOT,", %.2f from the formation's middle",Math.hypot(watcher.getX()-fo.centre().x,watcher.getZ()-fo.centre().z)))+")");}
        }
        var h=dev.sangwoo.celestialfall.isosang.IsosangAttack.hit(caster);
        String hit=h==null||h.combo()<1?"":h.combo()+"@"+h.start();
        if(!hit.equals(hitSeen)){
            if(!hit.isEmpty())note(server,String.format(java.util.Locale.ROOT,"caster's hit %d began at %d (way %.1f; ready again at %d) %s",h.combo(),h.start(),h.yaw(),dev.sangwoo.celestialfall.isosang.IsosangAttack.ready(caster),where(watcher,caster)));
            else note(server,"caster's attack: no hit (combo over or broken; ready again at "+dev.sangwoo.celestialfall.isosang.IsosangAttack.ready(caster)+")");
            hitSeen=hit;blowsSeen=0;watcherAt=watcher.getPos();
        }
        if(h!=null&&h.combo()>=1){
            if(h.blows()>blowsSeen){note(server,"caster's hit "+h.combo()+" blow "+h.blows()+" of "+dev.sangwoo.celestialfall.isosang.IsosangRules.blows(h.combo())+" landed at "+now);blowsSeen=h.blows();}
            watchUntil=now+20;
        }
        // (2.101.0) H again: its start (where she stands, its way, the watcher ahead and aside, the formation over or not,
        // H's ready tick), each blow as it lands, and every 10 ticks to 40 how high over where she stands the caster is
        var fi=dev.sangwoo.celestialfall.isosang.IsosangAttack.finaleNow(caster);
        if(fi!=null){
            var f=net.minecraft.util.math.Vec3d.fromPolar(0,fi.yaw());var d=watcher.getPos().subtract(fi.spot());
            if(fi.start()!=finaleSeen){finaleSeen=fi.start();finaleBlows=0;
                note(server,String.format(java.util.Locale.ROOT,"caster's H again began at %d: she stands %.2f from the caster, way %.1f, the watcher %.2f ahead and %.2f aside of her; formation %s; H ready again at %d",
                    fi.start(),Math.hypot(caster.getX()-fi.spot().x,caster.getZ()-fi.spot().z),fi.yaw(),d.dotProduct(f),d.dotProduct(new net.minecraft.util.math.Vec3d(-f.z,0,f.x)),
                    dev.sangwoo.celestialfall.isosang.IsosangAttack.formationNow(caster)==null?"over":"standing",dev.sangwoo.celestialfall.isosang.IsosangAttack.hReady(caster)));}
            if(fi.blows()>finaleBlows){finaleBlows=fi.blows();note(server,"caster's H again blow "+fi.blows()+" of "+dev.sangwoo.celestialfall.isosang.IsosangRules.blows(dev.sangwoo.celestialfall.isosang.IsosangRules.FINALE)+" landed at "+now+" ("+(now-fi.start())+" in)");}
            long in=now-fi.start();
            if(in%10==0&&in<=40)note(server,String.format(java.util.Locale.ROOT,"caster's H again +%d: %.2f over where she stands, %.2f off it, fall distance %.2f",in,caster.getY()-fi.spot().y,Math.hypot(caster.getX()-fi.spot().x,caster.getZ()-fi.spot().z),caster.fallDistance));
        }
        if(Math.abs(watcher.getHealth()-watcherHealth)>.01f){note(server,String.format(java.util.Locale.ROOT,"watcher health %.1f -> %.1f at %d (guard %s)",watcherHealth,watcher.getHealth(),now,dev.sangwoo.celestialfall.combat.CombatManager.guarding(watcher)));watcherHealth=watcher.getHealth();}
        // (2.80.0) the caster's E, and the empowered fourth: its step back and its throw of the watcher (that one moves)
        String e=dev.sangwoo.celestialfall.isosang.IsosangAttack.charged(caster)+"/"+dev.sangwoo.celestialfall.isosang.IsosangAttack.eReady(caster);
        if(!e.equals(eSeen)){eSeen=e;note(server,"caster's E: "+(dev.sangwoo.celestialfall.isosang.IsosangAttack.charged(caster)?"empowered":"not empowered")+", ready again at "+dev.sangwoo.celestialfall.isosang.IsosangAttack.eReady(caster)+" (now "+now+")");}
        boolean thrust=h!=null&&h.combo()==dev.sangwoo.celestialfall.isosang.IsosangRules.THRUST;
        if(thrust&&thrustFrom==null){thrustFrom=watcher.getPos();casterFrom=caster.getPos();thrustAt=now;}
        if(thrustFrom!=null&&now-thrustAt<=60){
            if(now-thrustAt==8||now-thrustAt==60)note(server,String.format(java.util.Locale.ROOT,"empowered fourth +%d: caster stepped %.2f blocks; watcher thrown %.2f blocks (horizontally %.2f) to %s",now-thrustAt,caster.getPos().distanceTo(casterFrom),watcher.getPos().distanceTo(thrustFrom),watcher.getPos().subtract(thrustFrom).horizontalLength(),where(watcher,caster)));
            watcherAt=watcher.getPos();
        }else if(!thrust)thrustFrom=null;
        // (2.80.1) the giant sword thrown: from where (behind where the hit began), which way, how far it flies
        var gf=dev.sangwoo.celestialfall.isosang.IsosangAttack.giant(caster);
        if(gf!=null&&gf.thrown()!=giantSeen&&casterFrom!=null&&h!=null){
            giantSeen=gf.thrown();
            note(server,String.format(java.util.Locale.ROOT,"giant sword thrown at %d (%d into the hit) from %.2f blocks behind where the hit began (caster now %.2f back), way %.1f, its point to stop %.2f blocks on",
                gf.thrown(),gf.thrown()-h.start(),gf.from().distanceTo(casterFrom),caster.getPos().distanceTo(casterFrom),gf.yaw(),gf.most()));
        }
        // (2.81.0) the caster's R: where its sweep stands against the caster, which way, when R is ready again; the watcher
        // must not move while it sweeps (it throws no one)
        var r=dev.sangwoo.celestialfall.isosang.IsosangAttack.sweeping(caster);
        if(r!=null&&r.start()!=sweepSeen){
            sweepSeen=r.start();var f=net.minecraft.util.math.Vec3d.fromPolar(0,r.yaw());var d=r.at().subtract(caster.getPos());
            note(server,String.format(java.util.Locale.ROOT,"caster's R began at %d: it stands %.2f ahead (%.2f to the side, %.2f up) of the caster, way %.1f, the watcher %.2f ahead; ready again at %d",
                r.start(),d.dotProduct(f),d.dotProduct(new net.minecraft.util.math.Vec3d(-f.z,0,f.x)),d.y,r.yaw(),watcher.getPos().subtract(caster.getPos()).dotProduct(f),dev.sangwoo.celestialfall.isosang.IsosangAttack.rReady(caster)));
            watcherAt=watcher.getPos();
        }
        if(r!=null)watchUntil=Math.max(watchUntil,now+20);
        long rr=dev.sangwoo.celestialfall.isosang.IsosangAttack.rReady(caster);if(rr!=rReadySeen){rReadySeen=rr;note(server,"caster's R ready again at "+rr+" (now "+now+")");}
        // (2.82.0) the caster's H: its formation as it begins (its middle against the caster), every second the caster's
        // height over its middle and how far off it level, and when it is over; when H is ready again
        var form=dev.sangwoo.celestialfall.isosang.IsosangAttack.formationNow(caster);
        if(form!=null){
            if(form.start()!=formSeen){formSeen=form.start();var d=form.centre().subtract(caster.getPos());
                note(server,String.format(java.util.Locale.ROOT,"caster's H began at %d: its middle %.2f %.2f %.2f from the caster; the watcher %.2f off it",form.start(),d.x,d.y,d.z,watcher.getPos().distanceTo(form.centre())));}
            if((now-form.start())%20==0||(now-form.start())>=24&&(now-form.start())<=40&&(now-form.start())%2==0){var d=caster.getPos().subtract(form.centre());var off=caster.getPos().subtract(form.holds());
                // (2.82.3: and how far off where it holds them level; 2.82.4: where they stood, on its outer ring, its middle ahead)
                note(server,String.format(java.util.Locale.ROOT,"caster's formation +%d: the caster %.2f over its middle, %.2f off it level, %.2f off where it holds them (%.2f from the middle) (on ground %s, fall %.2f)",
                    now-form.start(),d.y,Math.hypot(d.x,d.z),Math.hypot(off.x,off.z),Math.hypot(form.holds().x-form.centre().x,form.holds().z-form.centre().z),caster.isOnGround(),caster.fallDistance));}
            watchUntil=Math.max(watchUntil,now+20);
        }else if(formSeen>=0&&!formOver){formOver=true;note(server,"caster's formation over at "+now+String.format(java.util.Locale.ROOT," (the caster %.2f over the ground it began on)",caster.getY()-formFloor));}
        if(form!=null){formOver=false;formFloor=form.centre().y;}
        long hr=dev.sangwoo.celestialfall.isosang.IsosangAttack.hReady(caster);if(hr!=hReadySeen){hReadySeen=hr;note(server,"caster's H ready again at "+hr+" (now "+now+")");}
        // (2.93.0) the caster's Z: its state as it changes (its window's first move, how many, when it is ready again); and
        // every tick for 16 ticks from each move, how far off where the formation holds them the caster is, how high over its
        // middle, and how far from the middle that is (the sword they fly to)
        // (2.94.0) H's dodge: the caster's health as it changes, its formation's dodge (used or not) and the sword it stands
        // on as they change (a move of either kind: the per-tick lines below follow it as they follow Z's)
        if(Math.abs(caster.getHealth()-dodgeHealth)>.01f){note(server,String.format(java.util.Locale.ROOT,"caster health %.1f -> %.1f at %d",dodgeHealth,caster.getHealth(),now));dodgeHealth=caster.getHealth();}
        int on=dev.sangwoo.celestialfall.isosang.IsosangAttack.standsOn(caster);boolean dodged=dev.sangwoo.celestialfall.isosang.IsosangAttack.dodged(caster);String dg=dodged+"/"+on;
        if(!dg.equals(dodgeSeen)){if(onSeen>=0&&on>=0&&on!=onSeen)zFrom=now;onSeen=on;dodgeSeen=dg;
            note(server,String.format(java.util.Locale.ROOT,"caster's H dodge %s, on sword %d at %d",dodged?"used":"unused",on,now));}
        var z=dev.sangwoo.celestialfall.isosang.IsosangAttack.zNow(caster);
        if(!z.equals(zSeen)){if(zSeen!=null&&z.uses()>0&&(z.uses()!=zSeen.uses()||z.first()!=zSeen.first()))zFrom=now;zSeen=z;
            note(server,String.format(java.util.Locale.ROOT,"caster's Z: first %d, used %d, ready again at %d (now %d)",z.first(),z.uses(),z.ready(),now));}
        if(form!=null&&zFrom>=0&&now-zFrom<=16){var off=caster.getPos().subtract(form.holds());
            note(server,String.format(java.util.Locale.ROOT,"caster's Z +%d: %.2f off where it holds them level, %.2f over its middle, held %.2f from the middle (on ground %s)",
                now-zFrom,Math.hypot(off.x,off.z),caster.getY()-form.centre().y,Math.hypot(form.holds().x-form.centre().x,form.holds().z-form.centre().z),caster.isOnGround()));}
        // (2.83.0) the caster's G: as it begins, where it strikes against where the caster stands and the watcher; every
        // ten ticks while it holds the caster, how far the caster has moved from where it stood and its health
        var g=dev.sangwoo.celestialfall.isosang.IsosangAttack.ultimateNow(caster);
        if(g!=null&&g.start()!=gSeen){gSeen=g.start();gFrom=caster.getPos();gHealth=caster.getHealth();var f=net.minecraft.util.math.Vec3d.fromPolar(0,caster.getYaw());var d=g.strike().subtract(g.at());
            note(server,String.format(java.util.Locale.ROOT,"caster's G began at %d: it strikes %.2f ahead (%.2f across, %.2f up) of the caster; the watcher %.2f from the caster",g.start(),d.dotProduct(f),d.dotProduct(new net.minecraft.util.math.Vec3d(-f.z,0,f.x)),d.y,watcher.getPos().distanceTo(caster.getPos())));}
        if(gSeen>=0&&gFrom!=null&&now-gSeen<=110&&(now-gSeen)%10==0)
            note(server,String.format(java.util.Locale.ROOT,"caster's G +%d: held %s, moved %.3f blocks, health %.1f (was %.1f)",now-gSeen,dev.sangwoo.celestialfall.isosang.IsosangAttack.casting(caster),caster.getPos().distanceTo(gFrom),caster.getHealth(),gHealth));
        long gr=dev.sangwoo.celestialfall.isosang.IsosangAttack.gReady(caster);if(gr!=gReadySeen){gReadySeen=gr;note(server,"caster's G ready again at "+gr+" (now "+now+")");}
        // (2.95.0) the caster's H basic attack (회풍만검): each volley as it begins (whom it comes down on and where, against
        // the watcher's chest), its blows as they land (the watcher's health beside them), when it is ready again; the
        // watcher must not move while it strikes (no knockback)
        var vo=dev.sangwoo.celestialfall.isosang.IsosangAttack.volleyNow(caster);
        if(vo!=null&&vo.start()!=volleySeen){volleySeen=vo.start();volleyBlows=0;watcherAt=watcher.getPos();
            note(server,String.format(java.util.Locale.ROOT,"caster's volley began at %d on %s at %.2f %.2f %.2f (%.2f off the watcher's chest, the watcher %.2f from the caster); ready again at %d",
                vo.start(),vo.target()<0?"no one":vo.target()==watcher.getId()?"the watcher":"entity "+vo.target(),vo.at().x,vo.at().y,vo.at().z,vo.at().distanceTo(watcher.getPos().add(0,watcher.getHeight()*.55,0)),
                watcher.distanceTo(caster),dev.sangwoo.celestialfall.isosang.IsosangAttack.vReady(caster)));
            // (2.95.2) its reach is the formation and 3 blocks more: how far out (level) from the formation's middle where
            // they come down and the watcher are, and how high over its ground
            var fo=dev.sangwoo.celestialfall.isosang.IsosangAttack.formationNow(caster);
            if(fo!=null)note(server,String.format(java.util.Locale.ROOT,"  from the formation's middle: where they come down %.2f out, %.2f up; the watcher %.2f out, %.2f up (the reach %.0f out)",
                Math.hypot(vo.at().x-fo.centre().x,vo.at().z-fo.centre().z),vo.at().y-fo.centre().y,Math.hypot(watcher.getX()-fo.centre().x,watcher.getZ()-fo.centre().z),watcher.getY()-fo.centre().y,
                dev.sangwoo.celestialfall.isosang.IsosangRules.FORMATION_RADIUS+dev.sangwoo.celestialfall.isosang.IsosangRules.VOLLEY_BEYOND));}
        if(vo!=null){if(vo.blows()>volleyBlows){note(server,"caster's volley blow "+vo.blows()+" of 6 at "+now+" (its tick "+(now-vo.start())+")");volleyBlows=vo.blows();}watchUntil=Math.max(watchUntil,now+20);}
        long vr=dev.sangwoo.celestialfall.isosang.IsosangAttack.vReady(caster);if(vr!=vReadySeen){vReadySeen=vr;note(server,"caster's volley ready again at "+vr+" (now "+now+")");}
        // (2.97.0) the caster's Y: as it begins (on whom, its ring against the watcher's feet), its blows as they land, as it
        // is set (where, against the watcher), whether the watcher is caged (incapacitated) as that changes, and every tick
        // through it the watcher's step (it walks: four fifths shorter while caged); when it is ready again
        var ca=dev.sangwoo.celestialfall.isosang.IsosangAttack.cageNow(caster);
        if(ca!=null&&ca.start()!=cageSeen){cageSeen=ca.start();cageBlows=0;cageWatcherAt=watcher.getPos();
            note(server,String.format(java.util.Locale.ROOT,"caster's Y began at %d on %s, its ring at %.2f %.2f %.2f (%.2f from the watcher's feet); ready again at %d",
                ca.start(),ca.target()==watcher.getId()?"the watcher":ca.target()<0?"no one":"entity "+ca.target(),ca.at().x,ca.at().y,ca.at().z,Math.hypot(ca.at().x-watcher.getX(),ca.at().z-watcher.getZ()),dev.sangwoo.celestialfall.isosang.IsosangAttack.yReady(caster)));}
        if(ca!=null&&ca.blows()>cageBlows){cageBlows=ca.blows();note(server,String.format(java.util.Locale.ROOT,"caster's Y blow %d of %d landed at %d (+%d), its ring %.2f from the watcher's feet",ca.blows(),dev.sangwoo.celestialfall.isosang.IsosangRules.blows(dev.sangwoo.celestialfall.isosang.IsosangRules.CAGE),now,now-ca.start(),Math.hypot(ca.at().x-watcher.getX(),ca.at().z-watcher.getZ())));}
        boolean cagedNow=dev.sangwoo.celestialfall.combat.CombatManager.incapacitated(watcher);
        if(cagedNow!=cagedSeen){cagedSeen=cagedNow;note(server,"watcher "+(cagedNow?"caged (incapacitated)":"free")+" at "+now+(cageSeen>=0?" (+"+(now-cageSeen)+")":""));}
        if(cageSeen>=0&&now-cageSeen<=45&&cageWatcherAt!=null){double step=Math.hypot(watcher.getX()-cageWatcherAt.x,watcher.getZ()-cageWatcherAt.z);
            if(step>1e-4)note(server,String.format(java.util.Locale.ROOT,"watcher stepped %.3f blocks at +%d",step,now-cageSeen));cageWatcherAt=watcher.getPos();}
        long yr=dev.sangwoo.celestialfall.isosang.IsosangAttack.yReady(caster);if(yr!=yReadySeen){yReadySeen=yr;note(server,"caster's Y ready again at "+yr+" (now "+now+")");}
        // (2.96.0) the caster's T: as it begins (whom its blows come down on and where, against the watcher's chest; where the
        // caster lands against the watcher; the swords it flies from and to, and (2.96.1) whether that one is on the other
        // side of the formation's middle from the one it began on, of how many there), its blows as they land, every tick through it how far off where the formation holds them the
        // caster is and how high over its middle; when it is ready again. The watcher must not move (no knockback)
        var lu=dev.sangwoo.celestialfall.isosang.IsosangAttack.lungeNow(caster);
        if(lu!=null&&lu.start()!=lungeSeen){lungeSeen=lu.start();lungeBlows=0;watcherAt=watcher.getPos();
            var places=dev.sangwoo.celestialfall.isosang.IsosangAttack.formationPlaces(caster);
            var goal=lu.target()==watcher.getId()?watcher.getPos():lu.at();
            var mid=dev.sangwoo.celestialfall.isosang.IsosangAttack.formationNow(caster);
            double turn=Double.NaN;int across=0;
            if(places!=null&&mid!=null&&lu.from()>=0&&lu.to()>=0){
                double fx=places[lu.from()].x-mid.centre().x,fz=places[lu.from()].z-mid.centre().z;
                for(int k=0;k<places.length;k++)if(k!=lu.from()&&(places[k].x-mid.centre().x)*fx+(places[k].z-mid.centre().z)*fz<0)across++;
                double tx=places[lu.to()].x-mid.centre().x,tz=places[lu.to()].z-mid.centre().z;
                turn=Math.toDegrees(Math.acos(Math.max(-1,Math.min(1,(fx*tx+fz*tz)/(Math.hypot(fx,fz)*Math.hypot(tx,tz))))));
            }
            // (2.96.2) where it lands against the watcher: how far in front of it on the way the caster came, and to its side (right +)
            double front=Double.NaN,side=Double.NaN;
            if(places!=null&&lu.from()>=0){
                double wx=watcher.getX()-places[lu.from()].x,wz=watcher.getZ()-places[lu.from()].z,wl=Math.hypot(wx,wz);
                if(wl>1e-3){wx/=wl;wz/=wl;double dx=lu.past().x-watcher.getX(),dz=lu.past().z-watcher.getZ();front=-(dx*wx+dz*wz);side=dx*-wz+dz*wx;}
            }
            note(server,String.format(java.util.Locale.ROOT,"caster's T began at %d on %s at %.2f %.2f %.2f (%.2f off the watcher's chest, the watcher %.2f from the caster); it lands %.2f from the watcher's feet (%.2f in front of it, %.2f to its side, level), flies from sword %d to sword %d (%.2f from where it comes down; %.1f deg round the formation's middle from the first, %s, one of %d on the other side); ready again at %d",
                lu.start(),lu.target()<0?"no one":lu.target()==watcher.getId()?"the watcher":"entity "+lu.target(),lu.at().x,lu.at().y,lu.at().z,lu.at().distanceTo(watcher.getPos().add(0,watcher.getHeight()*.55,0)),watcher.distanceTo(caster),
                lu.past().distanceTo(watcher.getPos()),front,side,lu.from(),lu.to(),places==null||lu.to()<0?-1:Math.hypot(places[lu.to()].x-goal.x,places[lu.to()].z-goal.z),
                turn,turn>90?"on the other side":"NOT on the other side",across,
                dev.sangwoo.celestialfall.isosang.IsosangAttack.tReady(caster)));}
        if(lu!=null){
            if(lu.blows()>lungeBlows){note(server,"caster's T blow "+lu.blows()+" of "+dev.sangwoo.celestialfall.isosang.IsosangRules.blows(dev.sangwoo.celestialfall.isosang.IsosangRules.LUNGE)+" at "+now+" (its tick "+(now-lu.start())+")");lungeBlows=lu.blows();}
            var fo=dev.sangwoo.celestialfall.isosang.IsosangAttack.formationNow(caster);
            if(fo!=null){var off=caster.getPos().subtract(fo.holds());
                note(server,String.format(java.util.Locale.ROOT,"caster's T +%d: %.2f off where it holds them level, %.2f over its middle (on ground %s, fall %.2f)",now-lu.start(),Math.hypot(off.x,off.z),caster.getY()-fo.centre().y,caster.isOnGround(),caster.fallDistance));}
            watchUntil=Math.max(watchUntil,now+20);
        }
        long tr=dev.sangwoo.celestialfall.isosang.IsosangAttack.tReady(caster);if(tr!=tReadySeen){tReadySeen=tr;note(server,"caster's T ready again at "+tr+" (now "+now+")");}
        if(now<=watchUntil&&watcherAt!=null&&watcher.getPos().distanceTo(watcherAt)>.01){
            note(server,String.format(java.util.Locale.ROOT,"ERROR? watcher moved %.3f blocks at %d (velocity %.3f %.3f %.3f) %s",watcher.getPos().distanceTo(watcherAt),now,watcher.getVelocity().x,watcher.getVelocity().y,watcher.getVelocity().z,where(watcher,caster)));
            watcherAt=watcher.getPos();
        }
        if(now>watchUntil)watcherAt=watcher.getPos();
    }
    /** Only the stand arrow's script (2.70.0, MP_ONLY=arrow). */
    static final boolean ARROW_ONLY="arrow".equals(System.getProperty("botand.mp.only"));
    private boolean arrowHeld,arrowAlive=true;private String arrowStand="";private int arrowCount=-1;private boolean arrowOut;private net.minecraft.util.math.Vec3d arrowFrom;
    /**
     * The stand arrow (2.70.0): the next arrow's choice as the caster's script asks for it (the file OUT/rig), and the
     * caster: held by an arrow, its stand (and whether it is out), the arrows in its main hand, alive or dead, and any
     * move while held (there should be none: the server holds them where they stand).
     */
    private void arrow(MinecraftServer server){
        try{var rig=OUT.resolve("rig");if(Files.exists(rig)){String v=Files.readString(rig).trim();Files.delete(rig);dev.sangwoo.celestialfall.stand.StandArrow.rigged=v;note(server,"next arrow rigged to "+v);}}
        catch(Exception e){note(server,"ERROR rig "+e);}
        for(var p:server.getPlayerManager().getPlayerList()){
            if(!caster(p))continue;
            boolean held=dev.sangwoo.celestialfall.stand.StandArrow.stabbing(p);
            if(held!=arrowHeld){arrowHeld=held;note(server,String.format(java.util.Locale.ROOT,"caster %s at %.2f %.2f %.2f",held?"held by the arrow":"free of the arrow",p.getX(),p.getY(),p.getZ()));arrowFrom=held?p.getPos():null;}
            if(held&&arrowFrom!=null&&p.getPos().distanceTo(arrowFrom)>.05){note(server,String.format(java.util.Locale.ROOT,"ERROR caster moved %.2f blocks while held",p.getPos().distanceTo(arrowFrom)));arrowFrom=p.getPos();}
            String stand=ProgressManager.profile(p).stand();boolean out=((dev.sangwoo.celestialfall.stand.StandHolder)p).botand$isStandOut();
            if(!stand.equals(arrowStand)||out!=arrowOut){arrowStand=stand;arrowOut=out;note(server,"caster stand "+stand+(out?" (out)":""));}
            int count=p.getMainHandStack().isOf(dev.sangwoo.celestialfall.meteor.MeteorRegistry.STAND_ARROW)?p.getMainHandStack().getCount():0;
            if(count!=arrowCount){arrowCount=count;note(server,"caster holds "+count+" stand arrows");}
            if(p.isAlive()!=arrowAlive){arrowAlive=p.isAlive();note(server,"caster "+(arrowAlive?"alive":"dead"));}
        }
    }
    private String bossSeen="";private float bossHealth=-1;private final Map<UUID,Float> lastHealth=new HashMap<>();private final Map<UUID,Long> money=new HashMap<>();
    private int boxesSeen=-1;private net.minecraft.util.math.Vec3d bossFell;private boolean bossStopping;private final Map<UUID,Boolean> bossStopped=new HashMap<>();
    /**
     * Kujo Jotaro (2.69.0) as the server keeps him: in play or not and where, angry or not, whom he goes after and what
     * he does (each change), his health (each blow), his time stop, both players' health (each change: whom he struck),
     * stopped in his time or not, alive, their money (the reward), the boxes he left (how many, how far from where he
     * fell) and the watcher opening one (the caster's script asks with the file OUT/openbox).
     */
    private void boss(MinecraftServer server){
        long now=server.getOverworld().getTime();var w=server.getOverworld();
        var b=dev.sangwoo.celestialfall.boss.Bosses.live(BOSS_KIND);
        String seen;
        if(b==null)seen="none";
        else{var t=b.brain().target();seen=String.format(java.util.Locale.ROOT,"%s angry=%s target=%s doing=%s",b.getUuid().toString().substring(0,8),b.brain().angry(),t==null?"-":t.getName().getString(),b.brain().doing().isEmpty()?"-":b.brain().doing());}
        if(!seen.equals(bossSeen)){
            String at="";
            if(b!=null){var sb=new StringBuilder();for(var p:server.getPlayerManager().getPlayerList())sb.append(String.format(java.util.Locale.ROOT,", %s %.1f blocks (health %.1f)",p.getGameProfile().getName(),p.distanceTo(b),p.getHealth()));at=String.format(java.util.Locale.ROOT," at %.1f %.1f, health %.0f",b.getX(),b.getZ(),b.getHealth())+sb;}
            note(server,"boss "+seen+at);bossSeen=seen;
        }
        if(b!=null){
            if(Math.abs(b.getHealth()-bossHealth)>=.5f){note(server,String.format(java.util.Locale.ROOT,"boss health %.1f -> %.1f",bossHealth,b.getHealth()));bossHealth=b.getHealth();}
            bossFell=b.getPos();
            boolean calling=dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.active(b);
            if(calling!=bossStopping){note(server,"boss's time stop "+(calling?"called":"over")+" at tick "+now+" (health "+b.getHealth()+")");bossStopping=calling;}
        }else bossHealth=-1;
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=p.getGameProfile().getName();
            Float was=lastHealth.put(p.getUuid(),p.getHealth());
            if(was!=null&&Math.abs(was-p.getHealth())>.01f)note(server,String.format(java.util.Locale.ROOT,"%s health %.1f -> %.1f%s",who,was,p.getHealth(),b!=null&&p.getRecentDamageSource()!=null&&p.getRecentDamageSource().getAttacker()==b?" (the boss)":""));
            boolean stopped=dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopped(p);
            if(stopped!=Boolean.TRUE.equals(bossStopped.put(p.getUuid(),stopped)))note(server,who+(stopped?" stopped in time":" moving again")+" at tick "+now);
            long m=ProgressManager.profile(p).money();Long before=money.put(p.getUuid(),m);
            if(before!=null&&before!=m)note(server,who+" money "+before+" -> "+m);
        }
        var boxes=w.getEntitiesByClass(dev.sangwoo.celestialfall.loot.FieldLootEntity.class,new net.minecraft.util.math.Box(-64,ground-16,-64,64,ground+16,64),e->e.loose());
        if(boxes.size()!=boxesSeen){
            var sb=new StringBuilder();for(var e:boxes)sb.append(String.format(java.util.Locale.ROOT," (%.2f, %.2f) %.2f from where he fell%s",e.getX(),e.getZ(),bossFell==null?-1:Math.hypot(e.getX()-bossFell.x,e.getZ()-bossFell.z),e.opened()?" opened":""));
            note(server,"boxes left by the boss: "+boxes.size()+sb);boxesSeen=boxes.size();
        }
        if(Files.exists(OUT.resolve("openbox"))){
            try{Files.delete(OUT.resolve("openbox"));}catch(Exception ignored){}
            var watcher=server.getPlayerManager().getPlayerList().stream().filter(q->!caster(q)).findFirst().orElse(null);
            if(watcher!=null&&!boxes.isEmpty()){
                var box=boxes.stream().min(java.util.Comparator.comparingDouble(e->e.squaredDistanceTo(watcher))).get();
                watcher.networkHandler.requestTeleport(box.getX()+1.2,box.getY(),box.getZ(),90,20);
                var items=new StringBuilder();int before=0;for(int i=0;i<watcher.getInventory().size();i++)before+=watcher.getInventory().getStack(i).getCount();
                boolean near=dev.sangwoo.celestialfall.loot.LootServer.near(watcher,box);boolean ok=near&&dev.sangwoo.celestialfall.loot.LootServer.claim(watcher,box);
                for(int i=0;i<watcher.getInventory().size();i++){var st=watcher.getInventory().getStack(i);if(!st.isEmpty())items.append(' ').append(st.getCount()).append('x').append(net.minecraft.registry.Registries.ITEM.getId(st.getItem()));}
                note(server,"watcher opens a box: near="+near+" claimed="+ok+" opened="+box.opened()+" inventory:"+items+" (a second claim: "+dev.sangwoo.celestialfall.loot.LootServer.claim(watcher,box)+")");
            }else note(server,"watcher opens a box: none to open");
        }
    }
    private final Map<UUID,Long> staggeredUntil=new HashMap<>(),strikeStarts=new HashMap<>();private final Map<UUID,String> slowSeen=new HashMap<>();
    private final Map<UUID,Integer> hurtStagger=new HashMap<>();private static java.lang.reflect.Method stateOf;
    /**
     * The basic attack's stagger (2.68.0) as the server keeps it, for both players: each stagger (until when, its speed
     * then, where the watcher is), each bare-hand strike started, each blow taken, each change of speed, and the
     * watcher stopped in time or not.
     */
    private void staggers(MinecraftServer server){
        long now=server.getOverworld().getTime();
        var caster=server.getPlayerManager().getPlayerList().stream().filter(MpServer::caster).findFirst().orElse(null);
        for(var p:server.getPlayerManager().getPlayerList()){
            String who=p.getGameProfile().getName();
            dev.sangwoo.celestialfall.combat.CombatState s;
            try{
                if(stateOf==null){stateOf=dev.sangwoo.celestialfall.combat.CombatManager.class.getDeclaredMethod("state",ServerPlayerEntity.class);stateOf.setAccessible(true);}
                s=(dev.sangwoo.celestialfall.combat.CombatState)stateOf.invoke(null,p);
            }catch(ReflectiveOperationException e){note(server,"ERROR "+e);return;}
            var speed=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);String sp=String.format(java.util.Locale.ROOT,"x%.2f",speed.getValue()/speed.getBaseValue());
            boolean on=s.staggered(now);Long was=staggeredUntil.get(p.getUuid());
            if(on&&(was==null||was!=s.staggerUntil)){
                note(server,String.format(java.util.Locale.ROOT,"%s staggered until %d (%d ticks on; speed attribute %s%s)",who,s.staggerUntil,s.staggerUntil-now,sp,caster==null||caster==p?"":", "+where(p,caster)));
                staggeredUntil.put(p.getUuid(),s.staggerUntil);
            }else if(!on&&was!=null){note(server,who+" free of its stagger");staggeredUntil.remove(p.getUuid());}
            if(s.attack>0&&!Long.valueOf(s.attackStart).equals(strikeStarts.put(p.getUuid(),s.attackStart)))note(server,String.format(java.util.Locale.ROOT,"%s's bare-hand strike %d started at %d",who,s.attack,s.attackStart));
            if(!sp.equals(slowSeen.put(p.getUuid(),sp)))note(server,who+" speed attribute "+sp);
            Integer before=hurtStagger.put(p.getUuid(),p.hurtTime);
            if(p.hurtTime>=9&&(before==null||p.hurtTime>before))note(server,String.format(java.util.Locale.ROOT,"%s struck (health %.1f of %.1f)",who,p.getHealth(),p.getMaxHealth()));
            if(!caster(p)){boolean stopped=dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.stopped(p);
                if(stopped!=Boolean.TRUE.equals(timeStopped.put(p.getUuid(),stopped)))note(server,String.format(java.util.Locale.ROOT,"watcher %s at tick %d %s",stopped?"stopped in time":"not stopped (moving)",now,caster==null?"":where(p,caster)));}
            if(caster(p)){boolean calling=dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop.active(p);
                if(calling!=Boolean.TRUE.equals(timeStopping.put(p.getUuid(),calling)))note(server,"caster's time stop "+(calling?"called":"over")+" at tick "+now);}
        }
    }
    private final Map<UUID,Boolean> timeStopped=new HashMap<>(),timeStopping=new HashMap<>(),awakenings=new HashMap<>();
    private final Map<UUID,String> standStates=new HashMap<>();
    private final Map<UUID,Boolean> beaten=new HashMap<>(),lives=new HashMap<>();private final Map<UUID,Float> healths=new HashMap<>();
    private final Map<UUID,net.minecraft.util.math.Vec3d> from=new HashMap<>();private final Map<UUID,Boolean> guardUp=new HashMap<>(),disabled=new HashMap<>();
    private final Map<UUID,String> speeds=new HashMap<>();private final Map<UUID,Boolean> inhaled=new HashMap<>(),inhaling=new HashMap<>();private long heldAt;
    /** Where the watcher is from the caster: ahead along the way the caster faces, to its right, and how far. */
    private static String where(ServerPlayerEntity p,ServerPlayerEntity caster){
        var d=p.getPos().subtract(caster.getPos());var f=net.minecraft.util.math.Vec3d.fromPolar(0,caster.getYaw());
        return String.format(java.util.Locale.ROOT,"(%.2f blocks ahead of the caster, %.2f to its right, %.2f from it; caster inhaling %s)",d.x*f.x+d.z*f.z,-d.x*f.z+d.z*f.x,p.distanceTo(caster),
            dev.sangwoo.celestialfall.stand.StarPlatinumInhale.inhaling(caster));
    }
}
