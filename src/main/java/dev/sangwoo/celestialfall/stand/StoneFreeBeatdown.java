package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.CutsceneGlow;
import dev.sangwoo.celestialfall.combat.HitStun;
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
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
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
 * Stone Free's G, its beatdown (2.212.0, user request: "이제 G스킬 비트다운을 만들자 내가 아이디어가 생각이 안 나서 그러는데 이
 * 영상을 참고해서 너가 창작해서 비트다운을 만들어줘", with the anime's scene of Stone Free's naming; asked and answered: its flow
 * as drawn, "이대로"; its end, "꿰매 붙이기만, 바로 풀림"; its numbers, "크레이지 다이아몬드와 같게"; its sound, "영상 소리를
 * 쓰는데 자연스럽게"). The server's half, Crazy Diamond's beatdown's (CrazyDiamondBeatdown) with Stone Free's own end: G with
 * the stand out glows first (CutsceneGlow.STONE_BEATDOWN), its opening punch thrown as the glow ends, landing BEAT_CUT
 * ticks on on the first one in its way (StoneFreeRules.beatLane); a guard up breaks and nothing more comes of it; one
 * out of reach of blows (evading, behind a Möbius strip) is not taken; no one there, nothing. Landing on one with no
 * guard up, the cutscene: both are held where they are (KagenoManager.frozen, StarPlatinumBeatdown.involved) and nothing
 * else harms either (shielded); the rush's blows (beatShare, quietly) and the last (BEAT_FINAL) never take them below 1
 * health; on the slam (BEAT_SEWN) they are put where they are sewn (against the wall the last blow threw them at, or
 * on the ground) and the rest of its damage is dealt, which may kill them; at its end (BEAT_END) both are let go, at once.
 * Every client draws it from its word (client/stand/StoneBeatdown).
 */
public final class StoneFreeBeatdown {
    public static final Identifier EVENT=CelestialFall.id("stone_free_beatdown_event_v1");
    /** (as the other skills' since 2.176.0) Whether the server takes its G through the combat engine (engine.Attacks): a client that can send this knows it does. */
    public static final Identifier ENGINE=CelestialFall.id("stone_free_g_v1");
    /** What the clients are told: its opening punch thrown, landed (on whom, a guard broken, or nothing), stopped short; the cutscene begun, over; its glow begun (its presser's alone). */
    public static final int OPEN=0,LANDED=1,STOPPED=2,START=3,END=4,GLOW=5;
    /** Presses heard a second at most (as the other skills'). */
    private static final int RATE=20;
    /** Its user's opening punch and cooldown. */
    private static final class Open {
        final ServerWorld world;long start=Long.MIN_VALUE/4,ready;float yaw;boolean landed=true;int window,presses;
        final ServerPlayerEntity player;
        /** How far behind on its presser's clock the press was (Rewind: whom its punch finds is where they were then; -1: none). */
        long delta=-1;
        Open(ServerPlayerEntity p){world=p.getServerWorld();player=p;}
        boolean flying(long now){return now-start<BEAT_OPENER_LENGTH;}
    }
    /** A cutscene: its user, the one struck, where everyone is, its damage and what it has dealt. */
    private static final class Beat {
        final ServerPlayerEntity user;final LivingEntity victim;final ServerWorld world;final long start;final float yaw;
        /** Its user, the one struck as it began, where they are held, where they are sewn and the way out of what they are sewn to (up: the ground). */
        final Vec3d from,victimFrom,hold,pin,normal;final float damage;float dealt;
        boolean sewn,killed;
        Beat(ServerPlayerEntity user,LivingEntity victim,long start,float yaw,Vec3d hold,Vec3d pin,Vec3d normal,float damage){
            this.user=user;this.victim=victim;world=user.getServerWorld();this.start=start;this.yaw=yaw;from=user.getPos();victimFrom=victim.getPos();
            this.hold=hold;this.pin=pin;this.normal=normal;this.damage=damage;
        }
    }
    private static final Map<UUID,Open> OPENS=new HashMap<>();
    private static final Map<UUID,Beat> BY_USER=new HashMap<>(),BY_VICTIM=new HashMap<>();
    /** The one the cutscene's own blow is landing on now (shielded lets it through). */
    private static final ThreadLocal<LivingEntity> BLOW=new ThreadLocal<>();
    private StoneFreeBeatdown(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(StoneFreeBeatdown::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var p=handler.player;var b=BY_USER.get(p.getUuid());if(b==null)b=BY_VICTIM.get(p.getUuid());
            if(b!=null)end(b,b.world.getTime(),true);
            OPENS.remove(p.getUuid());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{OPENS.clear();BY_USER.clear();BY_VICTIM.clear();});
    }
    private static Open state(ServerPlayerEntity p){
        var s=OPENS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Open(p);OPENS.put(p.getUuid(),s);}
        return s;
    }
    /** Whether {@code e} is in one of its cutscenes (its user or the one struck). */
    public static boolean involved(LivingEntity e){return e!=null&&!e.getWorld().isClient&&(BY_USER.containsKey(e.getUuid())||BY_VICTIM.containsKey(e.getUuid()));}
    /** Whether {@code e} is beating someone in one now. */
    public static boolean casting(LivingEntity e){return e!=null&&!e.getWorld().isClient&&BY_USER.containsKey(e.getUuid());}
    /** Whether harm from {@code source} on {@code e} is kept off: anything but the cutscene's own blows on one in it. */
    public static boolean shielded(LivingEntity e,DamageSource source){
        return involved(e)&&BLOW.get()!=e&&!source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
    /** Whether its user's opening punch is in flight (nothing else of its stand begins over it). */
    public static boolean opening(PlayerEntity p){var s=p==null?null:OPENS.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.flying(p.getWorld().getTime());}
    /** (for the bosses: BossThreats) Its opening punch on its way: {start, when it lands, its way's yaw's bits}, or null. */
    public static long[] coming(PlayerEntity p){
        var s=p==null?null:OPENS.get(p.getUuid());
        return s==null||s.world!=p.getWorld()||s.landed||!s.flying(p.getWorld().getTime())?null:new long[]{s.start,s.start+BEAT_CUT,Float.floatToIntBits(s.yaw)};
    }
    /** The tick its user's G is ready again (0: not known). */
    public static long ready(PlayerEntity p){var s=OPENS.get(p.getUuid());return s==null?0:s.ready;}
    /** Its user's stand is no longer Stone Free: its cooldown is forgotten. */
    public static void forget(PlayerEntity p){var s=OPENS.get(p.getUuid());if(s!=null)s.ready=0;}

    /** G on the combat engine (engine.Attacks): for Stone Free's user. */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.G&&StandManager.stoneFree(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            if(!pressed(p,pressed))return false;
            // its presser is told the glow's tick at once (its client's prediction is bound by it)
            glowWord(p,state(p),p.getWorld().getTime());
            return true;
        }
    };
    /** G pressed at {@code pressed} on its presser's clock (negative: none), counted against RATE. Returns whether its glow began. */
    static boolean pressed(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /** G: its user glows first if it may be begun (its opening punch thrown as the glow ends: {@link #glowed}). Returns whether it did. */
    public static boolean request(ServerPlayerEntity p,long pressed){
        if(!may(p))return false;
        if(!CutsceneGlow.begin(p,CutsceneGlow.STONE_BEATDOWN))return false;
        long now=p.getWorld().getTime();var s=state(p);
        s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        return true;
    }
    private static void glowWord(ServerPlayerEntity p,Open s,long now){
        if(!ServerPlayNetworking.canSend(p,EVENT))return;
        var world=p.getServerWorld();var b=PacketByteBufs.create();
        head(b,GLOW,p.getUuid(),world,now,now,MathHelper.wrapDegrees(p.getYaw()),s.ready);
        b.writeFloat(Float.NaN);b.writeInt(-1);b.writeBoolean(false);
        ServerPlayNetworking.send(p,EVENT,b);
    }
    /** Whether its user may begin it now: the stand out, its user free, none of its other skills that use its hands on, ready again. */
    private static boolean may(ServerPlayerEntity p){
        if(!StoneFreePunch.punches(p)||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p))return false;
        if(StarPlatinumRush.rushing(p)||StoneFreePunch.punching(p)||StoneFreeSever.severing(p)||StoneFreeLasso.lassoing(p)||StoneFreeBody.sewing(p)||involved(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        return !s.flying(now)&&(now>=s.ready||NoCooldownState.enabled(p));
    }
    /** Its glow is over (CutsceneGlow): its opening punch is thrown now, the way its user faces. Returns whether it was. */
    public static boolean glowed(ServerPlayerEntity p){
        if(!may(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        s.start=now;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.landed=false;
        s.ready=NoCooldownState.enabled(p)?now+BEAT_OPENER_LENGTH:beatReady(now+BEAT_OPENER_LENGTH);
        // a punch of its user's basic attack in flight gives way to it ((2.222.0) the stand's own since it has some)
        StarPlatinumAttack.yieldTo(p);StoneFreeAttack.yieldTo(p);
        send(p,s,OPEN,null,false);
        return true;
    }
    /** Its glow was cut short: no punch is thrown, its cooldown runs from now. */
    public static void glowCut(ServerPlayerEntity p){
        var s=state(p);long now=p.getWorld().getTime();
        s.ready=NoCooldownState.enabled(p)?now:beatReady(now);
        send(p,s,STOPPED,null,false);
    }
    /** A blow landed on this player (HitStun.attackerDamaged): their stand's opening punch not yet landed is stopped short, its cooldown running from now. */
    public static void struck(ServerPlayerEntity p){
        var s=OPENS.get(p.getUuid());long now=p.getWorld().getTime();
        if(s==null||s.world!=p.getServerWorld()||s.landed||!s.flying(now))return;
        stop(p,s,now);
    }
    private static void stop(ServerPlayerEntity p,Open s,long now){
        s.landed=true;s.ready=NoCooldownState.enabled(p)?now:beatReady(now);
        // told with the start the clients know the punch by, then forgotten
        send(p,s,STOPPED,null,false);
        s.start=Long.MIN_VALUE/4;
    }

    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(OPENS.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null&&!s.player.isRemoved())p=s.player;
            if(p==null||p.getServerWorld()!=s.world){OPENS.remove(e.getKey());continue;}
            long now=p.getWorld().getTime();
            if(!s.flying(now)||casting(p))continue;
            if(!StoneFreePunch.punches(p)||HitStun.stunned(p)||CombatManager.actionLocked(p)||StarPlatinumRush.rushing(p)){stop(p,s,now);continue;}
            if(!s.landed&&now>=s.start+BEAT_CUT)strike(p,s,now);
        }
        if(!BY_USER.isEmpty())for(var b:new ArrayList<>(BY_USER.values())){
            long now=b.world.getTime(),age=now-b.start;
            var u=b.user;var v=b.victim;
            boolean userGone=u.isRemoved()||!u.isAlive()||u.getServerWorld()!=b.world||u.isSpectator()||!StoneFreePunch.punches(u);
            boolean victimGone=!b.killed&&(v.isRemoved()||!v.isAlive()||v.getWorld()!=b.world||v.isSpectator());
            if(userGone||victimGone){end(b,now,true);continue;}
            KagenoManager.freeze(u);if(!b.killed){KagenoManager.freeze(v);v.fallDistance=0;if(v instanceof MobEntity mob)mob.getNavigation().stop();}
            float share=beatShare(age);
            if(share>0&&!b.sewn)blow(b,age,share);
            if(age>=BEAT_SEWN&&!b.sewn)sew(b);
            if(age>=BEAT_END)end(b,now,false);
        }
    }
    /** The first one in its opening punch's way (where they were {@code then}: the press's moment on its presser's clock), or null. */
    private static LivingEntity first(ServerPlayerEntity p,Open s,long then){
        var world=p.getServerWorld();long now=world.getTime();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2+GoldRewind.grow(then,now)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!beatLane(ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            if(StarPlatinumBeatdown.involved(e)||StarPlatinumTimeStop.stopped(e)||e instanceof ServerPlayerEntity sp&&CombatManager.cinematic(sp)||e instanceof GoldTreeEntity)continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** Its opening punch lands now: on the first one in its way, a guard broken, or the cutscene begun. */
    private static void strike(ServerPlayerEntity p,Open s,long now){
        s.landed=true;
        var world=p.getServerWorld();var e=first(p,s,GoldRewind.then(now,s.delta));
        if(e==null){send(p,s,LANDED,null,false);return;}
        if(CombatManager.breakGuard(e,StarPlatinumRules.HEAVY_BREAK)){send(p,s,LANDED,e,true);return;}
        var source=world.getDamageSources().playerAttack(p);
        if(e.isInvulnerableTo(source)||CombatManager.untouchable(e,p)||dev.sangwoo.celestialfall.isosang.IsosangAttack.dodges(e,source)||!begin(p,e,s.start,s.yaw)){send(p,s,LANDED,e,false);return;}
        p.onAttacking(e);
        // it lands without harm (the cutscene's blows deal it): a hit all the same, and the count is held open to the slam
        dev.sangwoo.celestialfall.combat.HitCounter.struck(p,e);
        dev.sangwoo.celestialfall.combat.HitCounter.hold(p,BEAT_SEWN-BEAT_CUT);
        world.playSound(null,e.getX(),e.getY(),e.getZ(),net.minecraft.sound.SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK,net.minecraft.sound.SoundCategory.PLAYERS,.9f,.8f);
    }

    /** The cutscene begins: where the one struck is held and where they will be sewn; both held; its word to everyone near. Returns whether it began. */
    private static boolean begin(ServerPlayerEntity user,LivingEntity victim,long start,float yaw){
        if(StarPlatinumBeatdown.involved(user)||StarPlatinumBeatdown.involved(victim))return false;
        dev.sangwoo.celestialfall.boss.Bosses.provoke(victim,user);
        var world=user.getServerWorld();long now=world.getTime();
        Vec3d f=Vec3d.fromPolar(0,yaw),at=user.getPos();
        // knocked back on the blow's line a little from where they stood (room for the stand between), Crazy Diamond's
        Vec3d to=at.add(f.multiply(beatHold(victim.getPos().subtract(at).dotProduct(f)))).withAxis(net.minecraft.util.math.Direction.Axis.Y,victim.getY());
        Vec3d hold=victim.getPos();
        for(int k=8;k>=0;k--){Vec3d p=victim.getPos().lerp(to,k/8.0);if(fits(world,victim,p)){hold=p;break;}}
        hold=ground(world,victim,hold);
        // where the last blow throws them: against the first wall behind them along it, or onto the ground further on
        Vec3d[] sewn=sewnAt(world,victim,hold,f);
        float damage=beatdownDamage(victim.getHealth(),victim.getMaxHealth());
        var b=new Beat(user,victim,start,yaw,hold,sewn[0],sewn[1],damage);
        BY_USER.put(user.getUuid(),b);BY_VICTIM.put(victim.getUuid(),b);
        // whatever either was doing stops: they are held (KagenoManager.frozen) and the one struck faces its user
        CombatManager.interrupt(victim);HitStun.release(victim.getUuid());
        if(victim instanceof ServerPlayerEntity sp){
            HitStun.attackerDamaged(sp);
            KagenoManager.disable(sp);sp.clearActiveItem();sp.setSprinting(false);if(sp.currentScreenHandler!=sp.playerScreenHandler)sp.closeHandledScreen();
        }
        if(victim instanceof MobEntity mob){mob.getNavigation().stop();mob.setTarget(null);}
        put(victim,hold,yaw+180);
        user.setYaw(yaw);user.setHeadYaw(yaw);user.setBodyYaw(yaw);
        user.clearActiveItem();user.setSprinting(false);if(user.currentScreenHandler!=user.playerScreenHandler)user.closeHandledScreen();
        KagenoManager.freeze(user);KagenoManager.freeze(victim);
        tell(b,START,now,false);
        return true;
    }
    /**
     * Where one held at {@code hold} is sewn, the blow's way {@code f}: {where they stand, the way out of what they are sewn
     * to}. Against the first wall within BEAT_FLY_WALL behind them along it (its face, as the blow's line meets it
     * BEAT_FLY_HEIGHT over their feet), their back against it, as near it as there is room for them; none there, on the
     * ground BEAT_FLY_GROUND on, as far as there is room (a block up or down as it goes), the way out of it up.
     */
    static Vec3d[] sewnAt(ServerWorld world,LivingEntity victim,Vec3d hold,Vec3d f){
        Vec3d eye=hold.add(0,BEAT_FLY_HEIGHT,0);
        var hit=world.raycast(new RaycastContext(eye,eye.add(f.multiply(BEAT_FLY_WALL)),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,victim));
        double half=victim.getWidth()*.5;
        if(hit.getType()==HitResult.Type.BLOCK&&hit.getSide().getAxis().isHorizontal()){
            Vec3d n=Vec3d.of(hit.getSide().getVector());
            Vec3d face=hit.getPos().add(n.multiply(half+BEAT_FLY_GAP));
            Vec3d pin=new Vec3d(face.x,hold.y,face.z);
            // as near the wall as there is room for them (back toward where they were held if need be)
            double far=Math.max(0,pin.subtract(hold).horizontalLength());
            for(double d=0;d<=far+1e-6;d+=.1){
                Vec3d p=pin.add(hold.subtract(pin).multiply(far<1e-6?0:d/far));
                if(fits(world,victim,p))return new Vec3d[]{ground(world,victim,p),n};
                if(fits(world,victim,p.add(0,1,0)))return new Vec3d[]{ground(world,victim,p.add(0,1,0)),n};
            }
            return new Vec3d[]{hold,n};
        }
        // no wall: onto the ground further on, as far as there is room for them (stepping a block up or down)
        Vec3d last=hold;
        for(double d=.25;d<=BEAT_FLY_GROUND+1e-6;d+=.25){
            Vec3d p=new Vec3d(hold.x+f.x*d,last.y,hold.z+f.z*d);
            if(fits(world,victim,p)){last=ground(world,victim,p);continue;}
            if(fits(world,victim,p.add(0,1,0))){last=ground(world,victim,p.add(0,1,0));continue;}
            break;
        }
        return new Vec3d[]{last,new Vec3d(0,1,0)};
    }
    private static boolean fits(ServerWorld world,LivingEntity e,Vec3d p){
        double half=e.getWidth()*.5;
        return world.isSpaceEmpty(e,new Box(p.x-half,p.y+.01,p.z-half,p.x+half,p.y+e.getHeight(),p.z+half));
    }
    /** {@code p} put on the ground under it (as far down as there is ground, four blocks), if they fit there. */
    private static Vec3d ground(ServerWorld world,LivingEntity e,Vec3d p){
        var hit=world.raycast(new RaycastContext(p.add(0,.05,0),p.add(0,-4,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,e));
        if(hit.getType()==HitResult.Type.MISS)return p;
        Vec3d g=hit.getPos();return fits(world,e,g)?g:p;
    }
    /** A blow of the cutscene {@code age} ticks in, its share of the damage: never below 1 health (the slam deals what is left). */
    private static void blow(Beat b,long age,float share){
        var v=b.victim;boolean last=age==BEAT_FINAL;
        // (one weakened by X Chara takes more of every blow, one its user's arm is cut off from less, its Möbius strip more: counted before that)
        float factor=Math.max(.01f,dev.sangwoo.celestialfall.xchara.XCharaWeaken.factor(b.user,v));
        float amount=Math.min(b.damage*share,Math.min(b.damage-b.dealt,(v.getHealth()-1)/factor));
        if(amount>0)deal(b,amount,!last);
        else if(v.isAlive()){
            b.world.sendEntityDamage(v,b.world.getDamageSources().playerAttack(b.user));
            dev.sangwoo.celestialfall.combat.HitCounter.struck(b.user,v);
        }
    }
    private static void deal(Beat b,float amount,boolean quietly){
        var v=b.victim;var source=b.world.getDamageSources().playerAttack(b.user);
        LivingEntity previous=BLOW.get();BLOW.set(v);
        try{
            v.timeUntilRegen=0;
            boolean landed=quietly?CombatManager.damageQuietly(v,source,amount):CombatManager.damageWithoutKnockback(v,source,amount);
            if(landed)b.dealt+=amount;
        }finally{if(previous==null)BLOW.remove();else BLOW.set(previous);}
    }
    /** The slam: they are put where they are sewn and the rest of its damage is dealt (which may kill them); its user is told the whole of it, once. */
    private static void sew(Beat b){
        b.sewn=true;
        var v=b.victim;
        // facing out of what they are sewn to (lying on it: facing its user)
        float face=b.normal.y>.5?b.yaw+180:(float)Math.toDegrees(Math.atan2(-b.normal.x,b.normal.z));
        put(v,b.pin,face);
        float rest=b.damage-b.dealt;
        if(rest>.001f)deal(b,rest,false);
        else if(v.isAlive())b.world.sendEntityDamage(v,b.world.getDamageSources().playerAttack(b.user));
        b.user.onAttacking(v);
        if(ServerPlayNetworking.canSend(b.user,KagenoManager.DAMAGE)){var buf=PacketByteBufs.create();buf.writeVarInt(v.getId());buf.writeFloat(b.damage);buf.writeFloat(b.yaw);ServerPlayNetworking.send(b.user,KagenoManager.DAMAGE,buf);}
        if(!v.isAlive()||v.isRemoved()){b.killed=true;BY_VICTIM.remove(v.getUuid());}
    }
    private static void put(LivingEntity v,Vec3d at,float yaw){
        if(v instanceof ServerPlayerEntity sp)sp.networkHandler.requestTeleport(at.x,at.y,at.z,yaw,0);
        else{v.refreshPositionAndAngles(at.x,at.y,at.z,yaw,0);}
        v.setYaw(yaw);v.setHeadYaw(yaw);v.setBodyYaw(yaw);
        v.setVelocity(Vec3d.ZERO);v.fallDistance=0;v.velocityModified=true;
    }
    /** It is over (cut short: someone gone): both are let go where they are, at once; its cooldown runs from now. */
    private static void end(Beat b,long now,boolean cut){
        BY_USER.remove(b.user.getUuid());if(BY_VICTIM.get(b.victim.getUuid())==b)BY_VICTIM.remove(b.victim.getUuid());
        if(cut)dev.sangwoo.celestialfall.combat.HitCounter.release(b.user);
        else if(!b.sewn&&b.victim.isAlive()&&!b.victim.isRemoved()&&b.victim.getWorld()==b.world)sew(b);
        var s=OPENS.get(b.user.getUuid());
        if(s!=null){s.start=Long.MIN_VALUE/4;s.landed=true;s.ready=NoCooldownState.enabled(b.user)?now:beatReady(now);}
        tell(b,END,now,cut);
    }

    private static void head(net.minecraft.network.PacketByteBuf b,int type,UUID user,ServerWorld world,long start,long now,float yaw,long ready){
        b.writeByte(type);b.writeUuid(user);b.writeIdentifier(world.getRegistryKey().getValue());
        b.writeLong(start);b.writeLong(now);b.writeFloat(yaw);b.writeLong(ready);
    }
    /** The opening punch's word to everyone near (and {@code whom}): thrown (and how far its first one in reach stands: its aim), landed, stopped short. */
    private static void send(ServerPlayerEntity p,Open s,int type,LivingEntity whom,boolean broke){
        var world=p.getServerWorld();long now=world.getTime();
        float aim=Float.NaN;
        if(type==OPEN){var e=first(p,s,now);if(e!=null)aim=(float)(e.getPos().subtract(p.getPos()).dotProduct(Vec3d.fromPolar(0,s.yaw))-e.getWidth()*.5);}
        for(var viewer:world.getPlayers()){
            if(viewer!=p&&viewer!=whom&&viewer.squaredDistanceTo(p)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            head(b,type,p.getUuid(),world,s.start,now,s.yaw,s.ready);
            b.writeFloat(aim);b.writeInt(whom==null?-1:whom.getId());b.writeBoolean(broke);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
    /** The cutscene's word to everyone near: begun or over (cut short, they killed), where everyone is, its damage. */
    private static void tell(Beat b,int type,long now,boolean cut){
        var u=b.user;var s=OPENS.get(u.getUuid());
        for(var viewer:b.world.getPlayers()){
            if(viewer!=u&&viewer!=b.victim&&viewer.squaredDistanceTo(u)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var buf=PacketByteBufs.create();
            head(buf,type,u.getUuid(),b.world,b.start,now,b.yaw,s==null?0:s.ready);
            buf.writeInt(b.victim.getId());buf.writeUuid(b.victim.getUuid());
            vec(buf,b.from);vec(buf,b.victimFrom);vec(buf,b.hold);vec(buf,b.pin);vec(buf,b.normal);
            buf.writeFloat(b.damage);buf.writeBoolean(cut);buf.writeBoolean(b.killed);
            ServerPlayNetworking.send(viewer,EVENT,buf);
        }
    }
    private static void vec(net.minecraft.network.PacketByteBuf buf,Vec3d v){buf.writeDouble(v.x);buf.writeDouble(v.y);buf.writeDouble(v.z);}
}
