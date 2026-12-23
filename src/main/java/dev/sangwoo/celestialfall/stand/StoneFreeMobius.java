package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import static dev.sangwoo.celestialfall.stand.StoneFreeRules.*;

/**
 * Stone Free's H, the Möbius strip, on the server (2.210.0, user request: "그냥 H를 원작 뫼비우스의 띠로 바꾸자 저 스킬은
 * 명령어로만 남겨놓고"; four things were asked before it was made, and answered with what was recommended: "받아내고 되돌림",
 * "3초·쿨타임 40초", "/botand lasso, OP만", "가슴의 실 띠 (원작)". The lasso it took the place of is StoneFreeLasso's,
 * thrown by its command only).
 * <p>
 * With the stand out, H (the engine's input: Attacks.Skill, a tap) unravels its user's chest into a strip of thread
 * twisted once, a Möbius strip (in the original, Jolyne's string turned so that it has but one side, and C-Moon's
 * turning inside out could do nothing to it), for MOBIUS_LENGTH ticks. A blow of another's that would land on them the
 * while slides along it instead ({@link #slides}, asked before anything else as harm comes to them): no harm, and no
 * stagger, incapacitation, hold or throw of its striker's takes them (CombatManager.untouchable has them as it has one
 * evading, and the throws ask {@link #wearing}).
 * <p>
 * (2.211.0, the user: "쿨타임은 1분 30초로 늘리고 지속시간을 10초 늘려 10초동안은 데미지 1.5배 상승 초당 피 회복 2 ... 한 번이라도
 * 맞는 순간 뫼비우스의 띠가 방출되서 상대가 데미지를 입게 그렇게 되면 뫼비우스의 띠가 즉시 끝나고 쿨타임이 흐르게"; asked and
 * answered: "10초, 띠 있는 동안만", "둘레 4칸 안의 모두", "피해 30 + 맞은 데미지", "바로 방출, 터지는 곳부터".) While it holds its
 * user deals MOBIUS_DEALT of what they would ({@link #scale}, as the blow comes; {@link #factor} for what works its harm
 * out beforehand) and is healed MOBIUS_REGEN a second, a twentieth of it each tick. The first blow of another's to slide
 * along it lets it go at once (at the end of that tick, whatever else slid along it that tick with it): it is flung out
 * and gives back MOBIUS_BLAST and the harm that slid (mobiusBack) to everyone within MOBIUS_REACH of its user, in sight
 * of them, thrown out from them (a guard up takes it its own way: CombatManager.block), and it is over: its rest runs
 * from then. A blow of no harm lets it go as well (MOBIUS_BLAST). Its time run out with no blow, it winds back into the
 * chest, giving nothing back. (2.210.0 took in every blow for 3 seconds and gave all of it back, 60 at most, as its time
 * ran out.)
 * <p>
 * Its user walks, attacks and uses skills freely the while, and may begin it whatever they are doing (mid-blow,
 * mid-rush, on their guard) but held, staggered, in a cutscene. Harm that is no blow (falling, fire, a bleed, the void)
 * lands as ever and does not let it go. It is over at once, giving nothing back, as the stand goes in (or its user dies,
 * leaves the map, is another stand's). Its rest runs from its end (2.44.0's rule). Everyone near hears of it
 * (stone_free_mobius_event_v2; told again each second it is on, for whoever came near since).
 */
public final class StoneFreeMobius {
    public static final Identifier EVENT=CelestialFall.id("stone_free_mobius_event_v2");
    /** Said by a server that takes Stone Free's H as the Möbius strip (a receiver of nothing): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("stone_free_h_v4");
    /** The event's kinds: the strip is made (or still on: told again each second); a blow slid along it; it came undone (and gave back what it took in). */
    public static final int MADE=0,SLID=1,UNDONE=2;
    /** Why it came undone: its time ran out (nothing given back: 2.211.0); the stand went in (or its user is gone: nothing given back); a blow let it go (it gives back: mobiusBack). */
    public static final int TIME=0,AWAY=1,LET_GO=2;
    /** What its giving back did to one: struck them, their guard took it, a perfect guard took it, it did them no harm. */
    public static final int STRUCK=0,GUARDED=1,PERFECT=2,RESISTED=3;
    /** Its harm, given back (its death message the game's for a player's blow; no bypass of a guard). */
    public static final RegistryKey<DamageType> MOBIUS=RegistryKey.of(RegistryKeys.DAMAGE_TYPE,CelestialFall.id("stone_free_mobius"));
    private static final int RATE=20;
    private static final class State {
        final ServerWorld world;State(ServerPlayerEntity p){world=p.getServerWorld();}
        /** Whether the strip is on, since when, the tick it is ready again, the harm it has taken in, and how many blows have slid along it. */
        boolean on;long start=Long.MIN_VALUE/4,ready;float taken;int slid;
        /** (2.211.0) A blow slid along it this tick: it is let go at the tick's end. And how many ticks of its healing it has given. */
        boolean letGo;int healed;
        int window,presses;
    }
    private static final Map<UUID,State> STATES=new HashMap<>();
    private StoneFreeMobius(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(StoneFreeMobius::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->STATES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->STATES.clear());
    }
    /** Whether H is this player's Möbius strip: Stone Free's user with it out, alive, on the map. */
    public static boolean strips(PlayerEntity p){return StoneFreeBody.bodies(p);}
    private static State state(ServerPlayerEntity p){
        var s=STATES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new State(p);STATES.put(p.getUuid(),s);}
        return s;
    }
    /** Whether {@code e}'s chest is a Möbius strip of thread now: no blow, hold or throw of another's takes them. */
    public static boolean wearing(LivingEntity e){
        if(!(e instanceof ServerPlayerEntity p)||STATES.isEmpty())return false;
        var s=STATES.get(p.getUuid());
        return s!=null&&s.on&&s.world==p.getWorld();
    }
    /** The tick this player's strip is ready again (0 if they have not made it). */
    public static long ready(PlayerEntity p){var s=STATES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Stone Free (StandManager): its rest is gone. */
    public static void forget(PlayerEntity p){var s=STATES.get(p.getUuid());if(s!=null)s.ready=0;}

    /** H on the combat engine (engine.Attacks.Skill), taken as it comes. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.H&&StandManager.stoneFree(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){return input(p);}
    };
    /** H pressed, counted against RATE. Returns whether the strip was made. */
    static boolean input(ServerPlayerEntity p){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p);
    }
    /** H: the strip is made now, if it may be. Returns whether it was. */
    public static boolean request(ServerPlayerEntity p){
        // (it takes nothing of its user's hands: begun mid-blow, mid-rush, guarding or dashing alike; not while they are
        // held, staggered or broken, in a cutscene, or stopped in time)
        if(!strips(p)||p.isSleeping()||p.hasVehicle()||HitStun.stunned(p)||CombatManager.incapacitated(p)||CombatManager.cinematic(p)||KagenoManager.frozen(p))return false;
        var s=state(p);long now=p.getWorld().getTime();boolean free=NoCooldownState.enabled(p);
        if(s.on||now<s.ready&&!free)return false;
        s.on=true;s.start=now;s.taken=0;s.slid=0;s.letGo=false;s.healed=0;
        // (shown resting from the press on as if it ran its length: the cooldown list has its own word for it being on)
        s.ready=free?now+MOBIUS_LENGTH:mobiusReady(now+MOBIUS_LENGTH);
        send(p,s,MADE,0,0,0,0,-1,null,null);
        return true;
    }
    /**
     * Whether a blow about to land on {@code p} slides along their Möbius strip instead, taken in if so (2.211.0: and
     * the strip is let go at this tick's end, giving it back). Asked before anything else as harm comes to them
     * (LivingCombatMixin): a blow of another's, of any harm; not one of their own, nor harm that is no blow (falling,
     * fire, the void and /kill, a tick of a bleed).
     */
    public static boolean slides(ServerPlayerEntity p,DamageSource source,float amount){
        if(STATES.isEmpty())return false;
        var s=STATES.get(p.getUuid());
        if(s==null||!s.on||s.world!=p.getServerWorld()||!p.isAlive()||p.isSpectator())return false;
        if(source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)||StoneFreeSever.dripping()||KingCrimsonWound.dripping())return false;
        var striker=source.getAttacker();
        if(striker==null||striker==p)return false;
        float take=Float.isFinite(amount)?Math.max(0,amount):0;
        s.taken+=take;s.slid++;s.letGo=true;
        // the way the blow goes, across the ground (from where it came to them: its striker, or what it threw)
        Vec3d from=source.getPosition()!=null?source.getPosition():striker.getPos();
        Vec3d way=p.getPos().subtract(from).multiply(1,0,1);
        float yaw=way.lengthSquared()<1e-6?MathHelper.wrapDegrees(p.getBodyYaw()+180):(float)Math.toDegrees(Math.atan2(-way.x,way.z));
        // how high on them it comes (0 their feet, 1 their head's top): its striker's hands' height against their own
        float height=(float)MathHelper.clamp((from.y+(source.getSource()==striker?striker.getHeight()*.68:0)-p.getY())/Math.max(.1,p.getHeight()),.2,.86);
        send(p,s,SLID,0,yaw,height,take,striker.getId(),null,null);
        return true;
    }
    private static void tick(MinecraftServer server){
        if(STATES.isEmpty())return;
        for(var entry:new ArrayList<>(STATES.entrySet())){
            var p=server.getPlayerManager().getPlayer(entry.getKey());var s=entry.getValue();
            if(p==null||p.getServerWorld()!=s.world){STATES.remove(entry.getKey());continue;}
            if(!s.on)continue;
            long now=p.getWorld().getTime();
            if(!strips(p))undo(p,s,now,AWAY);
            // (2.211.0) a blow slid along it: let go now, giving back
            else if(s.letGo)undo(p,s,now,LET_GO);
            else if(!mobiusOn(now-s.start))undo(p,s,now,TIME);
            else{
                // ("초당 피 회복 2") a twentieth of it for each tick it has held, this one with them (made after this turn of the
                // tick it was made in, as H comes in after it, its first tick is given the next: the first multiplayer check
                // healed 19.9 over its 10 s)
                int due=(int)Math.min(now-s.start+1,MOBIUS_LENGTH),more=due-s.healed;
                if(more>0){s.healed=due;if(p.isAlive()&&p.getHealth()<p.getMaxHealth())p.heal(mobiusHeal(more));}
                // (told again each second: whoever came near since sees it as it is)
                if((now-s.start)%20==0&&now>s.start)send(p,s,MADE,1,0,0,0,-1,null,null);
            }
        }
    }
    /** The strip comes undone: let go by a blow, it gives back MOBIUS_BLAST and what slid along it; its rest runs from now. */
    private static void undo(ServerPlayerEntity p,State s,long now,int why){
        // (off before its giving back: that is not dealt at MOBIUS_DEALT, "피해 30 + 맞은 데미지")
        s.on=false;s.letGo=false;s.ready=NoCooldownState.enabled(p)?now:mobiusReady(now);
        float back=why==LET_GO?mobiusBack(s.taken):0;
        List<LivingEntity> hit=null;List<Integer> did=null;
        if(back>0){
            hit=new ArrayList<>();did=new ArrayList<>();
            var blow=new DamageSource(s.world.getRegistryManager().get(RegistryKeys.DAMAGE_TYPE).entryOf(MOBIUS),p);
            Vec3d feet=p.getPos(),eye=feet.add(0,p.getHeight()*.55,0);
            for(var o:s.world.getEntitiesByClass(LivingEntity.class,new Box(feet,feet).expand(MOBIUS_REACH+2,MOBIUS_HIGH+2,MOBIUS_REACH+2),o->takes(p,o))){
                Vec3d d=o.getPos().subtract(feet);
                if(!mobiusReach(d.x,d.y,d.z,o.getWidth()*.5))continue;
                Vec3d chest=o.getPos().add(0,o.getHeight()*.5,0);
                if(s.world.raycast(new RaycastContext(eye,chest,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()!=HitResult.Type.MISS)continue;
                // (out of it by their evasive, or on a strip of their own: it goes by them)
                if(CombatManager.untouchable(o,p))continue;
                hit.add(o);did.add(strike(p,o,blow,back,feet));
            }
        }
        send(p,s,UNDONE,why,0,0,back,-1,hit,did);
    }
    /** What of its harm one deals while their strip holds (MOBIUS_DEALT, or 1): for the skills that work out their harm beforehand (XCharaWeaken.factor). */
    public static float factor(LivingEntity dealer){return wearing(dealer)?MOBIUS_DEALT:1;}
    /**
     * (2.211.0, "10초동안은 데미지 1.5배 상승") The harm {@code amount} from {@code source} comes to on {@code victim}:
     * MOBIUS_DEALT of it if whoever deals it wears their strip (LivingCombatMixin, as an arm cut off is taken: not harm
     * no one may be kept from, nor what stopped time gives back as it moves again, nor the strip's own giving back).
     */
    public static float scale(LivingEntity victim,DamageSource source,float amount){
        if(STATES.isEmpty()||victim==null||victim.getWorld().isClient||source==null||!Float.isFinite(amount)||amount<=0)return amount;
        if(source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)||source.isOf(MOBIUS)||StarPlatinumTimeStop.settling()||!dev.sangwoo.celestialfall.map.MapGate.enabled(victim.getWorld()))return amount;
        return source.getAttacker() instanceof LivingEntity a&&a!=victim&&wearing(a)?mobiusDealt(amount):amount;
    }
    /** Whether {@code o} may be struck by it at all (not a merchant, a tree, a fly, one in vanilla mode; the PvP rule). */
    private static boolean takes(ServerPlayerEntity p,LivingEntity o){
        if(o==p||!o.isAlive()||o.isSpectator()||!o.canHit())return false;
        if(o instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity||o instanceof GoldTreeEntity||o instanceof GoldFlyEntity)return false;
        if(o instanceof PlayerEntity q&&(dev.sangwoo.celestialfall.map.VanillaMode.on(q)||!p.shouldDamagePlayer(q)))return false;
        return true;
    }
    /**
     * Its giving back on {@code o} ({@code amount}): a guard up takes it its own way (CombatManager.block: a perfect one
     * turns its user back, one worn down may break); else it lands and they are thrown out from {@code from}. What it did.
     */
    private static int strike(ServerPlayerEntity p,LivingEntity o,DamageSource blow,float amount,Vec3d from){
        boolean guarded=CombatManager.guardTakes(o,p.getPos(),false),perfect=guarded&&CombatManager.perfectGuard(o);
        o.timeUntilRegen=0;
        boolean landed=CombatManager.damageWithoutKnockback(o,blow,amount);
        if(guarded)return perfect?PERFECT:GUARDED;
        if(!landed)return RESISTED;
        p.onAttacking(o);feedback(p,o,amount,toward(from,o));
        if(o.isAlive()){
            Vec3d d=o.getPos().subtract(from).multiply(1,0,1);
            d=d.lengthSquared()<1e-6?Vec3d.fromPolar(0,p.getYaw()):d.normalize();
            dev.sangwoo.celestialfall.engine.Launch.at(o,d.multiply(MOBIUS_KNOCK).add(0,MOBIUS_KNOCK_UP,0));
        }
        return STRUCK;
    }
    /** The way from {@code from} to {@code e} (degrees, the game's: its damage number flies along it). */
    private static float toward(Vec3d from,LivingEntity e){
        double dx=e.getX()-from.x,dz=e.getZ()-from.z;
        return dx*dx+dz*dz<1e-6?0:(float)Math.toDegrees(Math.atan2(-dx,dz));
    }
    /** Its user's own damage number for its harm (as the server sends every hit's: KagenoManager.DAMAGE; held back in stopped time). */
    private static void feedback(ServerPlayerEntity p,LivingEntity e,float amount,float yaw){
        if(!StarPlatinumTimeStop.deferFeedback(p,e,amount,yaw)&&ServerPlayNetworking.canSend(p,KagenoManager.DAMAGE)){
            var b=PacketByteBufs.create();b.writeVarInt(e.getId());b.writeFloat(amount);b.writeFloat(yaw);ServerPlayNetworking.send(p,KagenoManager.DAMAGE,b);
        }
    }
    /**
     * Tells every player near its user (and its user, and whom it gave back to) of it: what happened ({@code type}),
     * the strip's clock, rest and what it has taken in as they stand, and what goes with it ({@code what}: for MADE
     * whether it is told again, for UNDONE why; {@code a} and {@code b}: for SLID the way the blow went across the ground
     * (a yaw) and how high on them it came (0 to 1); {@code c}: for SLID the harm it took in, for UNDONE what it gave
     * back; {@code other}: for SLID its striker; for UNDONE whom it gave back to and what it did to each).
     */
    private static void send(ServerPlayerEntity p,State s,int type,int what,float a,float b,float c,int other,List<LivingEntity> some,List<Integer> did){
        var world=p.getServerWorld();long now=world.getTime();
        for(var viewer:world.getPlayers()){
            boolean theirs=viewer==p||some!=null&&some.contains(viewer);
            if(!theirs&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var buf=PacketByteBufs.create();
            buf.writeByte(type);buf.writeUuid(p.getUuid());buf.writeIdentifier(world.getRegistryKey().getValue());
            buf.writeLong(now);
            buf.writeBoolean(s.on);buf.writeLong(s.start);buf.writeLong(s.ready);buf.writeFloat(s.taken);buf.writeVarInt(s.slid);
            buf.writeByte(what);buf.writeFloat(a);buf.writeFloat(b);buf.writeFloat(c);buf.writeInt(other);
            int n=some==null?0:some.size();
            buf.writeVarInt(n);
            for(int i=0;i<n;i++){buf.writeInt(some.get(i).getId());buf.writeByte(did==null||i>=did.size()?STRUCK:did.get(i));}
            ServerPlayNetworking.send(viewer,EVENT,buf);
        }
    }
    /** For the checks: {on (1/0), start, ready, taken (hundredths), slid}, or null (never made). */
    public static long[] describe(PlayerEntity p){
        var s=p==null?null:STATES.get(p.getUuid());
        return s==null?null:new long[]{s.on?1:0,s.start,s.ready,Math.round(s.taken*100),s.slid};
    }
}
