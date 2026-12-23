package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.map.MapGate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.StoneFreeRules.*;

/**
 * Stone Free's Y, two skills on one key (2.202.0; StoneFreeRules has the user's words, what was asked and answered,
 * and the numbers). With the stand out, Y (the engine's input: Attacks.Skill; SkillKeys.TAP let go within Y_HOLD
 * ticks, SkillKeys.HOLD held that long):
 * <p>
 * Tapped, the thread body. Its user's body comes undone into thread for BODY_LENGTH ticks. A basic attack that would
 * land on them the while goes through a hole in it instead ({@link #passes}, asked by every basic attack as it lands,
 * before it does anything to whom it lands on): no harm, no stagger, no throw, nothing dropped. BODY_PASSES of them,
 * and a basic attack of several blows is one of them (its other blows go through with its first). A guard that would
 * take the blow takes it first, and one kept from them anyway (the evasive, a cutscene's hold) is not counted. Skills
 * land as ever. Its user walks, attacks and uses skills freely the while, and may begin it whatever they are doing
 * (mid-blow, mid-rush, on their guard) but held, staggered, in a cutscene or sewing. It is over as the time runs out, as the last
 * of them goes through, or as the stand goes in (or its user dies, leaves the map, is another stand's): its cooldown
 * runs from there (2.44.0's rule, and the user's words). Tapped again while it is on, nothing.
 * <p>
 * Held, the sewing. Its user sews their own body with thread for SEW_LENGTH ticks, walking slowly and doing nothing
 * else (CombatManager.busyOtherwise, actionLocked), and is healed SEW_HEAL as it ends. A blow that lands on them, a
 * stagger, an incapacitation, a cutscene or the stand gone in cuts it short, unhealed. Its cooldown runs from its end,
 * healed or cut short, and is its own: the sewing may be done while the thread body is on, and either while the other
 * rests.
 * <p>
 * Everyone near hears of both (stone_free_body_event_v1); the thread body is told again each second it is on, for
 * whoever came near since.
 */
public final class StoneFreeBody {
    public static final Identifier EVENT=CelestialFall.id("stone_free_body_event_v1");
    /**
     * Said by a server that takes Stone Free's Y (a receiver of nothing, as StoneFreePunch.ENGINE): a client predicts
     * it only with one that does (a 2.201 server would turn every press down).
     */
    public static final Identifier ENGINE=CelestialFall.id("stone_free_y_v1");
    /**
     * The event's kinds: the body comes undone (or is still: told again each second), a basic attack goes through it,
     * it winds back whole; the sewing begins, heals, is cut short.
     */
    public static final int UNRAVEL=0,PASS=1,RAVEL=2,SEW=3,SEWN=4,CUT=5;
    /** Why the thread body wound back: its time ran out, the last basic attack went through, the stand went in. */
    public static final int TIME=0,SPENT=1,AWAY=2;
    /** The sewing's slow walk (the client knows its user's speed by it: StandClient.skillSlowed). */
    public static final UUID SLOW=UUID.fromString("7d0c4b1e-52a6-4f3b-9e18-6a2f0c9b5d43");
    private static final int RATE=20;
    private static final class State {
        final ServerWorld world;State(ServerPlayerEntity p){world=p.getServerWorld();}
        /** The thread body: whether it is on, since when, how many basic attacks have gone through, and the tick it is ready again. */
        boolean on;long start=Long.MIN_VALUE/4,ready;int used;
        /** The sewing: whether it is on, since when, and the tick it is ready again. */
        boolean sewing;long sewStart=Long.MIN_VALUE/4,sewReady;
        int window,presses;
        /** The basic attacks gone through of late, by their striker: {which of theirs (StoneFreeRules.swing), the tick its first blow went through}. */
        final Map<UUID,long[]> went=new HashMap<>();
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private StoneFreeBody(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(StoneFreeBody::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{slow(handler.player,false);STATES.remove(handler.player.getUuid());});
        ServerLifecycleEvents.SERVER_STOPPED.register(server->STATES.clear());
    }
    /** Whether Y is this player's: Stone Free's user with it out, alive, on the map. */
    public static boolean bodies(PlayerEntity p){
        return p!=null&&MapGate.enabled(p.getWorld())&&StandManager.stoneFree(p)&&((StandHolder)p).botand$isStandOut()&&p.isAlive()&&!p.isSpectator();
    }
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new State(p);STATES.put(p.getUuid(),s);}
        return s;
    }
    /** Whether this player's body is come undone into thread now. */
    public static boolean unravelled(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s!=null&&s.on&&s.world==p.getWorld();}
    /** How many more basic attacks go through this player's body now (0: it is whole). */
    public static int left(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        return s==null||!s.on||s.world!=p.getWorld()?0:bodyLeft(p.getWorld().getTime()-s.start,s.used);
    }
    /** Whether this player is sewing their body now (Y held): they may only walk. */
    public static boolean sewing(PlayerEntity p){var s=p==null?null:STATES.get(p.getUuid());return s!=null&&s.sewing&&s.world==p.getWorld();}
    /** The tick this player's thread body is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.ready;}
    /** The tick this player's sewing is ready again (0 if they have not used it). */
    public static long sewReady(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.sewReady;}
    /** This player's stand is not Stone Free (StandManager): its Y's cooldowns are gone. */
    public static void forget(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null){s.ready=0;s.sewReady=0;}}

    /** Y on the combat engine (engine.Attacks.Skill), taken as it comes: tapped (SkillKeys.TAP) the thread body, held (HOLD) the sewing, let go nothing. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.Y&&StandManager.stoneFree(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            return input(p,flags==dev.sangwoo.celestialfall.engine.SkillKeys.HOLD);
        }
    };
    /** What the client says (tapped, or held), counted against RATE. Returns whether what it asked for began. */
    static boolean input(ServerPlayerEntity p,boolean hold){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return hold?sew(p):unravel(p);
    }
    /** Y tapped: the body comes undone into thread now, if it may. Returns whether it did. */
    public static boolean unravel(ServerPlayerEntity p){
        // (it takes nothing of its user's body or their stand's: begun mid-blow, mid-rush, guarding or dashing alike; not
        // while they are held, staggered or broken, in a cutscene, or stopped in time)
        if(!bodies(p)||p.isSleeping()||p.hasVehicle()||HitStun.stunned(p)||CombatManager.incapacitated(p)||CombatManager.cinematic(p)||KagenoManager.frozen(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        // (on already: nothing; its cooldown has not begun, so it is not asked of it)
        if(s.on||s.sewing||now<s.ready&&!NoCooldownState.enabled(p))return false;
        s.on=true;s.start=now;s.used=0;s.went.clear();
        // (shown resting from the press on until its end is known: the cooldown list has its own word for it being on)
        s.ready=NoCooldownState.enabled(p)?now+BODY_LENGTH:bodyReady(now+BODY_LENGTH);
        send(p,s,UNRAVEL,0,0,0,-1);
        return true;
    }
    /** Y held: the sewing starts now, if it may. Returns whether it did. */
    public static boolean sew(ServerPlayerEntity p){
        if(!bodies(p)||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p))return false;
        // ((2.222.0) nor while a punch of its basic attack is thrown: the rule's "러시·강펀치·평타 도중에는 안 되는 것")
        if(StarPlatinumRush.rushing(p)||StoneFreePunch.punching(p)||StoneFreeAttack.punching(p)||StoneFreeSever.severing(p)||StoneFreeLasso.lassoing(p)||StoneFreeBeatdown.opening(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        if(s.sewing||now<s.sewReady&&!NoCooldownState.enabled(p))return false;
        s.sewing=true;s.sewStart=now;
        s.sewReady=NoCooldownState.enabled(p)?now+SEW_LENGTH:StoneFreeRules.sewReady(now+SEW_LENGTH);
        p.setSprinting(false);p.clearActiveItem();slow(p,true);
        send(p,s,SEW,0,0,0,-1);
        return true;
    }
    /**
     * Whether a basic attack about to land on {@code e} goes through their body come undone into thread instead, and
     * takes one of its passes if so (the last ends it). Asked by every basic attack as it lands, before it does anything
     * to whom it lands on: one that goes through does nothing at all. {@code guardable}: whether a guard may take this
     * blow (one up against it does, and no pass is taken); {@code swing}: which of its striker's basic attacks it is
     * (StoneFreeRules.swing: a striker's blows that say the same are one basic attack's, and go through together).
     * A blow kept from them anyway (no harm may come to them, the evasive, a cutscene's hold) takes none.
     */
    public static boolean passes(LivingEntity e,DamageSource source,boolean guardable,long swing){
        if(!(e instanceof ServerPlayerEntity p))return false;
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld())return false;
        long now=s.world.getTime();
        var striker=source.getAttacker();var by=striker==null?null:s.went.get(striker.getUuid());
        // (its first blow went through of late: the rest of that basic attack does, the body wound back since or not)
        boolean again=by!=null&&by[0]==swing&&now-by[1]<=BODY_SWING;
        if(!again&&(!s.on||!bodyOn(now-s.start,s.used)))return false;
        if(!p.isAlive()||p.isSpectator()||p.isInvulnerableTo(source))return false;
        if(CombatManager.untouchable(p)||dev.sangwoo.celestialfall.AtomicManager.invulnerable(p)||StarPlatinumBeatdown.shielded(p,source)
            ||dev.sangwoo.celestialfall.isosang.IsosangAttack.shielded(p,source)||dev.sangwoo.celestialfall.xchara.XCharaUltimate.shielded(p,source)
            ||dev.sangwoo.celestialfall.samurai.SamuraiUltimate.shielded(p,source))return false;
        Vec3d from=source.getPosition();
        if(guardable&&from!=null&&CombatManager.guardTakes(p,from,false))return false;
        // the way the blow goes, across the ground (from its striker to them; none known: into their front)
        Vec3d way=from==null?Vec3d.ZERO:p.getPos().subtract(from).multiply(1,0,1);
        float yaw=way.lengthSquared()<1e-6?MathHelper.wrapDegrees(p.getBodyYaw()+180):(float)Math.toDegrees(Math.atan2(-way.x,way.z));
        // how high on them it comes: its striker's hands' height against their own (0 their feet, 1 their head's top)
        float height=striker==null?.62f:(float)MathHelper.clamp((striker.getY()+striker.getHeight()*.68-p.getY())/Math.max(.1,p.getHeight()),.2,.86);
        if(again){send(p,s,PASS,1,yaw,height,striker.getId());return true;}
        s.used++;
        if(striker!=null)s.went.put(striker.getUuid(),new long[]{swing,now});
        send(p,s,PASS,0,yaw,height,striker==null?-1:striker.getId());
        if(s.used>=BODY_PASSES)ravel(p,s,now,SPENT);
        return true;
    }
    /** The same for a blow that is all of its basic attack. */
    public static boolean passes(LivingEntity e,DamageSource source,boolean guardable){
        return passes(e,source,guardable,swing(e.getWorld().getTime(),0));
    }
    /** The thread body winds back whole: its cooldown runs from now. */
    private static void ravel(ServerPlayerEntity p,State s,long now,int why){
        s.on=false;s.ready=NoCooldownState.enabled(p)?now:bodyReady(now);
        send(p,s,RAVEL,why,0,0,-1);
    }
    /** A blow landed on this player (HitStun.attackerDamaged, as the other stands' moves; a stagger or an incapacitation: CombatManager): the sewing is cut short. */
    public static void struck(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()||!s.sewing)return;
        cut(p,s,p.getWorld().getTime());
    }
    /** The sewing cut short, unhealed: its cooldown runs from now. */
    private static void cut(ServerPlayerEntity p,State s,long now){
        s.sewing=false;s.sewReady=NoCooldownState.enabled(p)?now:StoneFreeRules.sewReady(now);
        slow(p,false);
        send(p,s,CUT,0,0,0,-1);
    }
    /**
     * The last stitch drawn tight: its user is healed SEW_HEAL, and the sewing is over. Their bleed stops at once (the
     * user's words: "나중에 출혈딜 같은 시스템이 추가되면 출혈도 즉시 멎게"; 2.205.0: the bleed of Stone Free's T, the
     * first there is, StoneFreeSever.staunch; 2.235.0: and the hole King Crimson's arm left bleeding, KingCrimsonWound.staunch).
     */
    private static void sewn(ServerPlayerEntity p,State s,long now){
        s.sewing=false;s.sewReady=NoCooldownState.enabled(p)?now:StoneFreeRules.sewReady(now);
        slow(p,false);
        StoneFreeSever.staunch(p);KingCrimsonWound.staunch(p);
        float before=p.getHealth();p.heal(SEW_HEAL);
        send(p,s,SEWN,0,p.getHealth()-before,0,-1);
    }
    private static void tick(MinecraftServer server){
        for(var entry:new ArrayList<>(STATES.entrySet())){
            var p=server.getPlayerManager().getPlayer(entry.getKey());var s=entry.getValue();
            if(p==null||p.getServerWorld()!=s.world){if(p!=null)slow(p,false);STATES.remove(entry.getKey());continue;}
            long now=p.getWorld().getTime();
            if(s.on){
                if(!bodies(p))ravel(p,s,now,AWAY);
                else if(now-s.start>=BODY_LENGTH)ravel(p,s,now,TIME);
                // (told again each second: whoever came near since sees it as it is)
                else if((now-s.start)%20==0)send(p,s,UNRAVEL,1,0,0,-1);
            }
            if(s.sewing){
                if(!bodies(p)||HitStun.stunned(p)||CombatManager.incapacitated(p)||p.isSleeping()||p.hasVehicle()||CombatManager.cinematic(p)||KagenoManager.frozen(p))cut(p,s,now);
                else if(now>=s.sewStart+SEW_LENGTH)sewn(p,s,now);
                else p.setSprinting(false);
            }
            if(!s.went.isEmpty())s.went.values().removeIf(by->now-by[1]>BODY_SWING);
        }
    }
    private static void slow(ServerPlayerEntity p,boolean on){
        var attr=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);if(attr==null)return;
        if(attr.getModifier(SLOW)!=null)attr.removeModifier(SLOW);
        if(on)attr.addTemporaryModifier(new EntityAttributeModifier(SLOW,"Botand Stone Free sewing",-SEW_SLOW,EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
    }
    /**
     * Tells every player near the user (and the user) of their Y: what happened ({@code type}), the thread body's and
     * the sewing's clocks and cooldowns as they stand, and what goes with it ({@code what}: for UNRAVEL whether it is
     * told again, for PASS whether it is another blow of a basic attack gone through already, for RAVEL why; {@code a}
     * and {@code b}: for PASS the way the blow goes across the ground (a yaw) and how high on them it comes (0 to 1),
     * for SEWN what it healed; {@code other}: for PASS its striker).
     */
    private static void send(ServerPlayerEntity p,State s,int type,int what,float a,float b,int other){
        var world=p.getServerWorld();long now=world.getTime();
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var buf=PacketByteBufs.create();
            buf.writeByte(type);buf.writeUuid(p.getUuid());buf.writeIdentifier(world.getRegistryKey().getValue());
            buf.writeLong(now);
            buf.writeBoolean(s.on);buf.writeLong(s.start);buf.writeByte(s.used);buf.writeLong(s.ready);
            buf.writeBoolean(s.sewing);buf.writeLong(s.sewStart);buf.writeLong(s.sewReady);
            buf.writeByte(what);buf.writeFloat(a);buf.writeFloat(b);buf.writeInt(other);
            ServerPlayNetworking.send(viewer,EVENT,buf);
        }
    }
}
