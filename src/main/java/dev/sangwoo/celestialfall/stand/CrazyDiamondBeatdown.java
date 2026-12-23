package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.CutsceneGlow;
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
import static dev.sangwoo.celestialfall.stand.CrazyDiamondRules.*;

/**
 * Crazy Diamond's G, the beatdown (2.176.0; 2.179.0 made anew on the sound of the user's clip; 2.180.0 Crazy Diamond's
 * own, a rock: CrazyDiamondRules has the user's words and every tick). With the stand out, G (the engine's input:
 * Attacks.Skill, its presser's time with it) makes its user glow first as every skill with a cutscene does (CutsceneGlow),
 * and as the glow ends the stand throws its opening punch, which lands BEAT_CUT ticks on on the first one in its way, the
 * way its user faced (judged where its presser saw them, GoldRewind): a guard up breaks (StarPlatinumRules.HEAVY_BREAK)
 * and nothing more comes of it; no one there, nothing. Landing on one with no guard up it begins the cutscene: its user
 * and the one struck are held where they are all through it (KagenoManager.frozen, by StarPlatinumBeatdown.involved,
 * which asks {@link #involved}) and nothing harms them but its own blows. The one struck is put where it pins them (knocked
 * back, then slammed back against the rock mended behind them: as far as there is room), and every client draws the rock
 * there and everything else from the beatdown's clock and what its start told them (client/stand/DiamondBeatdown). The
 * rush's blows and its last deal their shares of its damage, none taking them below one health; as the rock closes
 * round them (BEAT_FUSED) what is left of it is dealt, killing them if it was more than they had. Alive, they are held in
 * it (incapacitated, their legs stopped) until ROCK_HOLD ticks past the cutscene's end, when it crumbles; sooner if they
 * are not held there any more (their evasive got them out of it, or something moved them ROCK_SLIP off). Its cooldown
 * runs from its end (the punch's, if no cutscene came of it; cut short, from then). Gold Experience's beatdown's ways,
 * with this one's script.
 */
public final class CrazyDiamondBeatdown {
    /** (2.180.0: v3, its cutscene's word carries where they are knocked, where they are pinned and where the rock stands; the rock's own word again) */
    public static final Identifier EVENT=CelestialFall.id("crazy_diamond_beatdown_event_v3");
    /** Said by a server that takes Crazy Diamond's G (a receiver of nothing, as CrazyDiamondPunch.ENGINE): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("crazy_diamond_g_v1");
    /**
     * The event's kinds: the opening punch begins; it lands (on no one, or on a guard it breaks); it is stopped short (or
     * only its cooldown is told); the cutscene starts; it ends (done, or cut short); the glow began (its presser alone,
     * for the prediction's binding, as GoldExperienceBeatdown.GLOW); the rock closed round the one struck; it crumbled.
     */
    public static final int OPEN=0,LANDED=1,STOPPED=2,START=3,END=4,GLOW=5,ROCK=6,FREED=7;
    private static final int RATE=20;
    /** A player's opening punch and G's cooldown. */
    private static final class Open {
        final ServerWorld world;long start=Long.MIN_VALUE/4,ready;float yaw;boolean landed=true;int window,presses;
        /** Its player as it began (one the player list does not hold, a boss's or a stand-in's, is still theirs while it is there: CrazyDiamondBlood's). */
        final ServerPlayerEntity player;
        /** The press's delta (engine.Rewind.delta, taken as the glow began; negative: untimed). */
        long delta=-1;
        Open(ServerPlayerEntity p){world=p.getServerWorld();player=p;}
        boolean flying(long now){return now-start<BEAT_OPENER_LENGTH;}
    }
    /**
     * A cutscene: its user and the one struck, when the punch began, its way, where everyone is (where they stood, where
     * the opening punch knocks them, where it pins them against the rock, the rock's middle on the ground), its damage and
     * what it has dealt.
     */
    private static final class Beat {
        final ServerPlayerEntity user;final LivingEntity victim;final ServerWorld world;final long start;final float yaw;
        final Vec3d from,victimFrom,hold,pin,wall;final float damage;float dealt;
        /** Whether the rock has closed round them, and whether its closing (or a blow) killed them. */
        boolean fused,killed;
        Beat(ServerPlayerEntity user,LivingEntity victim,long start,float yaw,Vec3d hold,Vec3d pin,Vec3d wall,float damage){
            this.user=user;this.victim=victim;world=user.getServerWorld();this.start=start;this.yaw=yaw;from=user.getPos();victimFrom=victim.getPos();
            this.hold=hold;this.pin=pin;this.wall=wall;this.damage=damage;
        }
    }
    /** A rock with someone in it: whose stand closed it, whom, where it closed, when it closed and when it crumbles, its way. */
    private static final class Rock {
        final UUID user;final LivingEntity victim;final ServerWorld world;final Vec3d at;final long fused,until;final float yaw;
        Rock(UUID user,LivingEntity victim,ServerWorld world,Vec3d at,long fused,long until,float yaw){
            this.user=user;this.victim=victim;this.world=world;this.at=at;this.fused=fused;this.until=until;this.yaw=yaw;
        }
    }
    private static final Map<UUID,Open> OPENS=new HashMap<>();
    private static final Map<UUID,Beat> BY_USER=new HashMap<>(),BY_VICTIM=new HashMap<>();
    /** The rocks with someone in them, by whom. */
    private static final Map<UUID,Rock> ROCKS=new HashMap<>();
    /** Set while a cutscene's own blow is dealt (to its victim): the only harm that reaches them. */
    private static final ThreadLocal<LivingEntity> BLOW=new ThreadLocal<>();
    private CrazyDiamondBeatdown(){}

    public static void initialize(){
        dev.sangwoo.celestialfall.engine.Attacks.register(SKILL);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(CrazyDiamondBeatdown::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{
            var p=handler.player;var b=BY_USER.get(p.getUuid());if(b==null)b=BY_VICTIM.get(p.getUuid());
            if(b!=null)end(b,b.world.getTime(),true);
            var r=ROCKS.remove(p.getUuid());if(r!=null)free(r,r.world.getTime(),true);
            OPENS.remove(p.getUuid());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server->{OPENS.clear();BY_USER.clear();BY_VICTIM.clear();ROCKS.clear();});
    }
    private static Open state(ServerPlayerEntity p){
        var s=OPENS.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Open(p);OPENS.put(p.getUuid(),s);}
        return s;
    }
    /** Whether this one is in a beatdown's cutscene now (its user, or the one struck). */
    public static boolean involved(LivingEntity e){return e!=null&&!e.getWorld().isClient&&(BY_USER.containsKey(e.getUuid())||BY_VICTIM.containsKey(e.getUuid()));}
    /** Whether this player is a beatdown's user, its cutscene going on now. */
    public static boolean casting(LivingEntity e){return e!=null&&!e.getWorld().isClient&&BY_USER.containsKey(e.getUuid());}
    /** Whether harm from {@code source} is kept from {@code e}: it is in a cutscene and this is not its own blow (what bypasses invulnerability still reaches them). */
    public static boolean shielded(LivingEntity e,DamageSource source){
        return involved(e)&&BLOW.get()!=e&&!source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
    /** Whether {@code e} is held in a rock its beatdown closed round them now. */
    public static boolean encased(LivingEntity e){
        if(e==null||e.getWorld().isClient||ROCKS.isEmpty())return false;
        var r=ROCKS.get(e.getUuid());return r!=null&&r.victim==e;
    }
    /** Whether this player's stand is throwing the opening punch now. */
    public static boolean opening(PlayerEntity p){var s=p==null?null:OPENS.get(p.getUuid());return s!=null&&s.world==p.getWorld()&&s.flying(p.getWorld().getTime());}
    /** The opening punch in flight for the bosses' reading of it: {start, the tick it lands, yaw as bits}, or null (none, or landed). */
    public static long[] coming(PlayerEntity p){
        var s=p==null?null:OPENS.get(p.getUuid());
        return s==null||s.world!=p.getWorld()||s.landed||!s.flying(p.getWorld().getTime())?null:new long[]{s.start,s.start+BEAT_CUT,Float.floatToIntBits(s.yaw)};
    }
    /** The tick this player's beatdown is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=OPENS.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not Crazy Diamond (StandManager): its cooldown is gone. */
    public static void forget(PlayerEntity p){var s=OPENS.get(p.getUuid());if(s!=null)s.ready=0;}

    /** The beatdown on the combat engine (engine.Attacks.Skill): G pressed with its presser's time, taken as it comes (the glow begins then). */
    public static final dev.sangwoo.celestialfall.engine.Attacks.Skill SKILL=new dev.sangwoo.celestialfall.engine.Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==dev.sangwoo.celestialfall.engine.SkillKeys.G&&StandManager.crazyDiamond(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            if(!pressed(p,pressed))return false;
            glowWord(p,state(p),p.getWorld().getTime());
            return true;
        }
    };
    /** G pressed at {@code pressed} on its presser's clock (negative: none), counted against RATE. Returns whether the glow began. */
    static boolean pressed(ServerPlayerEntity p,long pressed){
        var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
        if(s.window!=second){s.window=second;s.presses=0;}
        if(++s.presses>RATE)return false;
        return request(p,pressed);
    }
    /** G: its user glows now if it may be begun (CutsceneGlow), and its opening punch is thrown as the glow ends ({@link #glowed}). Returns whether the glow began. */
    public static boolean request(ServerPlayerEntity p,long pressed){
        if(!may(p))return false;
        if(!CutsceneGlow.begin(p,CutsceneGlow.DIAMOND_BEATDOWN))return false;
        long now=p.getWorld().getTime();var s=state(p);
        s.delta=dev.sangwoo.celestialfall.engine.Rewind.delta(now,pressed);
        return true;
    }
    /** Tells its presser the glow began now ({@link #GLOW}): the punch's start not known yet, the tick sent is the glow's. */
    private static void glowWord(ServerPlayerEntity p,Open s,long now){
        if(!ServerPlayNetworking.canSend(p,EVENT))return;
        var world=p.getServerWorld();var b=PacketByteBufs.create();
        head(b,GLOW,p.getUuid(),world,now,now,MathHelper.wrapDegrees(p.getYaw()),s.ready);
        b.writeFloat(Float.NaN);b.writeInt(-1);b.writeBoolean(false);
        ServerPlayNetworking.send(p,EVENT,b);
    }
    /** Whether the beatdown may be begun now: not while another of its stand's skills is under way. */
    private static boolean may(ServerPlayerEntity p){
        if(!CrazyDiamondPunch.punches(p)||p.isSleeping()||p.hasVehicle()||CombatManager.busy(p)||CombatManager.cinematic(p))return false;
        if(StarPlatinumRush.rushing(p)||CrazyDiamondPunch.punching(p)||CrazyDiamondPunch.restoring(p)||CrazyDiamondBlood.busy(p)||involved(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        return !s.flying(now)&&(now>=s.ready||NoCooldownState.enabled(p));
    }
    /** The glow is over (CutsceneGlow): the opening punch is thrown now, the way its user faces. Returns whether it was. */
    public static boolean glowed(ServerPlayerEntity p){
        if(!may(p))return false;
        var s=state(p);long now=p.getWorld().getTime();
        s.start=now;s.yaw=MathHelper.wrapDegrees(p.getYaw());s.landed=false;
        s.ready=NoCooldownState.enabled(p)?now+BEAT_OPENER_LENGTH:beatReady(now+BEAT_OPENER_LENGTH);
        CrazyDiamondAttack.yieldTo(p);
        send(p,s,OPEN,null,false);
        return true;
    }
    /** The glow was cut short (CutsceneGlow: a blow landed on its user as they glowed): its cooldown runs in full from now. */
    public static void glowCut(ServerPlayerEntity p){
        var s=state(p);long now=p.getWorld().getTime();
        s.ready=NoCooldownState.enabled(p)?now:beatReady(now);
        send(p,s,STOPPED,null,false);
    }
    /** A blow landed on this player: their stand's opening punch not yet landed is stopped short, its cooldown running from now (HitStun.attackerDamaged). */
    public static void struck(ServerPlayerEntity p){
        var s=OPENS.get(p.getUuid());long now=p.getWorld().getTime();
        if(s==null||s.world!=p.getServerWorld()||s.landed||!s.flying(now))return;
        stop(p,s,now);
    }
    private static void stop(ServerPlayerEntity p,Open s,long now){
        s.landed=true;s.ready=NoCooldownState.enabled(p)?now:beatReady(now);
        // told with the start the clients know the punch by, then forgotten (GoldExperienceBeatdown.stop)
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
            if(!CrazyDiamondPunch.punches(p)||HitStun.stunned(p)||CombatManager.actionLocked(p)||StarPlatinumRush.rushing(p)){stop(p,s,now);continue;}
            if(!s.landed&&now>=s.start+BEAT_CUT)strike(p,s,now);
        }
        if(!BY_USER.isEmpty())for(var b:new ArrayList<>(BY_USER.values())){
            long now=b.world.getTime(),age=now-b.start;
            var u=b.user;var v=b.victim;
            boolean userGone=u.isRemoved()||!u.isAlive()||u.getServerWorld()!=b.world||u.isSpectator()||!CrazyDiamondPunch.punches(u);
            boolean victimGone=!b.killed&&(v.isRemoved()||!v.isAlive()||v.getWorld()!=b.world||v.isSpectator());
            if(userGone||victimGone){end(b,now,true);continue;}
            KagenoManager.freeze(u);if(!b.killed){KagenoManager.freeze(v);v.fallDistance=0;}
            float share=beatShare(age);
            if(share>0&&!b.fused)blow(b,age,share);
            if(age>=BEAT_FUSED&&!b.fused)fuse(b,now);
            if(age>=BEAT_END)end(b,now,false);
        }
        if(!ROCKS.isEmpty())for(var e:new ArrayList<>(ROCKS.entrySet())){
            var r=e.getValue();var v=r.victim;long now=r.world.getTime();
            if(BY_VICTIM.containsKey(e.getKey()))continue;
            boolean gone=v.isRemoved()||!v.isAlive()||v.getWorld()!=r.world||v.isSpectator()||!MapGate.enabled(v.getWorld())
                ||v instanceof PlayerEntity q&&dev.sangwoo.celestialfall.map.VanillaMode.on(q);
            // out of it by their evasive (their incapacitation lifted), or moved off by something
            boolean out=v.getPos().squaredDistanceTo(r.at)>ROCK_SLIP*ROCK_SLIP||v instanceof ServerPlayerEntity sp&&!CombatManager.incapacitated(sp);
            if(gone||out||now>=r.until){
                ROCKS.remove(e.getKey());
                boolean early=now<r.until;
                if(early&&!gone)CombatManager.cut(v,r.until,now);
                free(r,now,early);
                continue;
            }
            v.fallDistance=0;
            if(!(v instanceof ServerPlayerEntity)){v.setVelocity(Vec3d.ZERO);v.velocityModified=true;if(v instanceof MobEntity mob)mob.getNavigation().stop();}
        }
    }
    /** The first one in the punch's way (the nearest, to its near side), in sight, in no cutscene and not stopped in a time stop; or null: by where they stood at {@code then} (GoldRewind). */
    private static LivingEntity first(ServerPlayerEntity p,Open s,long then){
        var world=p.getServerWorld();long now=world.getTime();Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,s.yaw),right=new Vec3d(-f.z,0,f.x);
        LivingEntity first=null;double best=Double.MAX_VALUE;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2+GoldRewind.grow(then,now)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=GoldRewind.feet(e,then,now).subtract(at);double ahead=d.dotProduct(f),half=e.getWidth()*.5;
            if(!punchLane(ahead,d.dotProduct(right),d.y,half)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            if(StarPlatinumBeatdown.involved(e)||StarPlatinumTimeStop.stopped(e)||e instanceof ServerPlayerEntity sp&&CombatManager.cinematic(sp)||e instanceof GoldTreeEntity)continue;
            if(ahead-half<best){best=ahead-half;first=e;}
        }
        return first;
    }
    /** The opening punch lands on the first one in its way: a guard up breaks and nothing more comes of it; none up, the cutscene begins. */
    private static void strike(ServerPlayerEntity p,Open s,long now){
        s.landed=true;
        var world=p.getServerWorld();var e=first(p,s,GoldRewind.then(now,s.delta));
        if(e==null){send(p,s,LANDED,null,false);return;}
        if(CombatManager.breakGuard(e,StarPlatinumRules.HEAVY_BREAK)){send(p,s,LANDED,e,true);return;}
        var source=world.getDamageSources().playerAttack(p);
        if(e.isInvulnerableTo(source)||CombatManager.untouchable(e,p)||dev.sangwoo.celestialfall.isosang.IsosangAttack.dodges(e,source)||!begin(p,e,s.start,s.yaw)){send(p,s,LANDED,e,false);return;}
        p.onAttacking(e);
        // it lands without harm (the cutscene's blows deal it): a hit all the same, and the count is held open to the last blow
        dev.sangwoo.celestialfall.combat.HitCounter.struck(p,e);
        dev.sangwoo.celestialfall.combat.HitCounter.hold(p,BEAT_FUSED-BEAT_CUT);
        world.playSound(null,e.getX(),e.getY(),e.getZ(),net.minecraft.sound.SoundEvents.ENTITY_PLAYER_ATTACK_KNOCKBACK,net.minecraft.sound.SoundCategory.PLAYERS,.9f,.8f);
    }

    /** The opening punch struck {@code victim} (no guard up): the cutscene begins. Returns whether it did (it does not for someone already in one). */
    private static boolean begin(ServerPlayerEntity user,LivingEntity victim,long start,float yaw){
        if(StarPlatinumBeatdown.involved(user)||StarPlatinumBeatdown.involved(victim))return false;
        dev.sangwoo.celestialfall.boss.Bosses.provoke(victim,user);
        var world=user.getServerWorld();long now=world.getTime();
        Vec3d f=Vec3d.fromPolar(0,yaw),at=user.getPos();
        // knocked back on the blow's line a little from where they stood (room for the stand between)
        Vec3d to=at.add(f.multiply(beatHold(victim.getPos().subtract(at).dotProduct(f)))).withAxis(net.minecraft.util.math.Direction.Axis.Y,victim.getY());
        Vec3d hold=victim.getPos();
        for(int k=8;k>=0;k--){Vec3d p=victim.getPos().lerp(to,k/8.0);if(fits(world,victim,p)){hold=p;break;}}
        // on the ground there (as far down as there is ground, four blocks)
        hold=ground(world,victim,hold);
        // slammed on back from there against the rock (as far as there is room for them): pinned there all through it
        Vec3d pin=hold;
        for(double d=.05;d<=BEAT_SLAM+1e-6;d+=.05){Vec3d p=hold.add(f.multiply(d));if(!fits(world,victim,p))break;pin=p;}
        pin=ground(world,victim,pin);
        // the rock behind them, on the ground there (its foot a block up or down from theirs: none there, at their height)
        Vec3d wall=pin.add(f.multiply(BEAT_WALL));
        var under=world.raycast(new RaycastContext(wall.add(0,1.2,0),wall.add(0,-1.2,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,victim));
        if(under.getType()!=HitResult.Type.MISS&&Math.abs(under.getPos().y-pin.y)<1.1)wall=new Vec3d(wall.x,under.getPos().y,wall.z);
        // out of a rock it had closed round them before, if it had
        var old=ROCKS.remove(victim.getUuid());if(old!=null){CombatManager.cut(victim,old.until,now);free(old,now,true);}
        float damage=beatdownDamage(victim.getHealth(),victim.getMaxHealth());
        var b=new Beat(user,victim,start,yaw,hold,pin,wall,damage);
        BY_USER.put(user.getUuid(),b);BY_VICTIM.put(victim.getUuid(),b);
        // whatever either was doing stops: they are held (KagenoManager.frozen) and the one struck faces its user
        CombatManager.interrupt(victim);HitStun.release(victim.getUuid());
        if(victim instanceof ServerPlayerEntity sp){
            StarPlatinumAttack.struck(sp);StarPlatinumRush.struck(sp);StarPlatinumInhale.struck(sp);StarPlatinumTimeStop.struck(sp);
            GoldExperienceOverdrive.struck(sp);GoldExperienceHeal.struck(sp);GoldExperienceBeatdown.struck(sp);CrazyDiamondPunch.struck(sp);CrazyDiamondBlood.struck(sp);struck(sp);
            KagenoManager.disable(sp);sp.clearActiveItem();sp.setSprinting(false);if(sp.currentScreenHandler!=sp.playerScreenHandler)sp.closeHandledScreen();
        }
        if(victim instanceof MobEntity mob){mob.getNavigation().stop();mob.setTarget(null);}
        float back=yaw+180;put(victim,pin,back);
        user.setYaw(yaw);user.setHeadYaw(yaw);user.setBodyYaw(yaw);
        user.clearActiveItem();user.setSprinting(false);if(user.currentScreenHandler!=user.playerScreenHandler)user.closeHandledScreen();
        KagenoManager.freeze(user);KagenoManager.freeze(victim);
        tell(b,START,now,false);
        return true;
    }
    private static boolean fits(ServerWorld world,LivingEntity e,Vec3d p){
        double half=e.getWidth()*.5;
        return world.isSpaceEmpty(e,new Box(p.x-half,p.y+.01,p.z-half,p.x+half,p.y+e.getHeight(),p.z+half));
    }
    /** {@code p} brought down onto the ground under it (no more than four blocks down; none there, as it is). */
    private static Vec3d ground(ServerWorld world,LivingEntity e,Vec3d p){
        var hit=world.raycast(new RaycastContext(p.add(0,.05,0),p.add(0,-4,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,e));
        if(hit.getType()==HitResult.Type.MISS)return p;
        Vec3d g=hit.getPos();return fits(world,e,g)?g:p;
    }
    /**
     * One of the cutscene's blows: its share of the damage (the last, all that is left of it), none taking the one struck
     * below one health: what is more than they had is the rock's as it closes (fuse). The rush's land quietly (the
     * recording carries them), the last with a cry. A blow that finds them at one health still shows as one.
     */
    private static void blow(Beat b,long age,float share){
        var v=b.victim;boolean last=age==BEAT_FINAL;
        // (2.126.0: one weakened by X Chara takes more of every blow; what the blow may deal is counted before that)
        float factor=Math.max(.01f,dev.sangwoo.celestialfall.xchara.XCharaWeaken.factor(b.user,v));
        float amount=Math.min(last?b.damage-b.dealt:b.damage*share,(v.getHealth()-1)/factor);
        if(amount>0)deal(b,amount,!last);
        else if(v.isAlive()){
            b.world.sendEntityDamage(v,b.world.getDamageSources().playerAttack(b.user));
            dev.sangwoo.celestialfall.combat.HitCounter.struck(b.user,v);
        }
        if(last){
            b.user.onAttacking(v);
            // its user's own hit feedback: the whole beatdown's damage, once
            if(ServerPlayNetworking.canSend(b.user,KagenoManager.DAMAGE)){var buf=PacketByteBufs.create();buf.writeVarInt(v.getId());buf.writeFloat(b.damage);buf.writeFloat(b.yaw);ServerPlayNetworking.send(b.user,KagenoManager.DAMAGE,buf);}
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
    /**
     * The pieces close round them (on the sound's boom): what is left of its damage is dealt, killing them if it was more
     * than they had (no longer held then: its user's cutscene runs on to its end); alive, a rock with them in it, they
     * incapacitated and their legs stopped until it crumbles (ROCK_HOLD ticks past the cutscene's end).
     */
    private static void fuse(Beat b,long now){
        b.fused=true;
        float rest=b.damage-b.dealt;
        if(rest>.001f)deal(b,rest,false);
        var v=b.victim;
        if(!v.isAlive()||v.isRemoved()){b.killed=true;BY_VICTIM.remove(v.getUuid());return;}
        var r=new Rock(b.user.getUuid(),v,b.world,b.pin,now,rockUntil(b.start),b.yaw);
        ROCKS.put(v.getUuid(),r);
        int hold=(int)(r.until-now);
        CombatManager.incapacitate(v,hold,hold,1);
        tellRock(r,ROCK,now,false);
    }
    /** The rock crumbles (at its time, or {@code early}: they got out of it, or are gone). */
    private static void free(Rock r,long now,boolean early){tellRock(r,FREED,now,early);}
    /** {@code v} put at {@code at}, facing {@code yaw}, still. */
    private static void put(LivingEntity v,Vec3d at,float yaw){
        if(v instanceof ServerPlayerEntity sp)sp.networkHandler.requestTeleport(at.x,at.y,at.z,yaw,0);
        else{v.refreshPositionAndAngles(at.x,at.y,at.z,yaw,0);}
        v.setYaw(yaw);v.setHeadYaw(yaw);v.setBodyYaw(yaw);
        v.setVelocity(Vec3d.ZERO);v.fallDistance=0;v.velocityModified=true;
    }
    /** The cutscene ends: done (the rock closed round them, if it had not yet) or cut short (out of the rock if it had closed). Its cooldown runs from now. */
    private static void end(Beat b,long now,boolean cut){
        BY_USER.remove(b.user.getUuid());if(BY_VICTIM.get(b.victim.getUuid())==b)BY_VICTIM.remove(b.victim.getUuid());
        if(cut)dev.sangwoo.celestialfall.combat.HitCounter.release(b.user);
        var v=b.victim;
        if(cut){var r=ROCKS.remove(v.getUuid());if(r!=null){CombatManager.cut(v,r.until,now);free(r,now,true);}}
        else if(!b.fused&&v.isAlive()&&!v.isRemoved()&&v.getWorld()==b.world)fuse(b,now);
        var s=OPENS.get(b.user.getUuid());
        if(s!=null){s.start=Long.MIN_VALUE/4;s.landed=true;s.ready=NoCooldownState.enabled(b.user)?now:beatReady(now);}
        tell(b,END,now,cut);
    }

    private static void head(net.minecraft.network.PacketByteBuf b,int type,UUID user,ServerWorld world,long start,long now,float yaw,long ready){
        b.writeByte(type);b.writeUuid(user);b.writeIdentifier(world.getRegistryKey().getValue());
        b.writeLong(start);b.writeLong(now);b.writeFloat(yaw);b.writeLong(ready);
    }
    /** Tells every player near the user (and the user, and whoever it met) of the opening punch. */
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
    /** Tells every player near the user (and the user, and the one struck) of the cutscene: it starts, it ends. */
    private static void tell(Beat b,int type,long now,boolean cut){
        var u=b.user;var s=OPENS.get(u.getUuid());
        for(var viewer:b.world.getPlayers()){
            if(viewer!=u&&viewer!=b.victim&&viewer.squaredDistanceTo(u)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var buf=PacketByteBufs.create();
            head(buf,type,u.getUuid(),b.world,b.start,now,b.yaw,s==null?0:s.ready);
            buf.writeInt(b.victim.getId());buf.writeUuid(b.victim.getUuid());
            vec(buf,b.from);vec(buf,b.victimFrom);vec(buf,b.hold);vec(buf,b.pin);vec(buf,b.wall);
            buf.writeFloat(b.damage);buf.writeBoolean(cut);buf.writeBoolean(b.killed);
            ServerPlayNetworking.send(viewer,EVENT,buf);
        }
    }
    /** Tells every player near the rock (and its user, and whom it holds) that it closed, or crumbled. */
    private static void tellRock(Rock r,int type,long now,boolean early){
        var server=r.world.getServer();var u=server==null?null:server.getPlayerManager().getPlayer(r.user);
        for(var viewer:r.world.getPlayers()){
            if(viewer!=u&&viewer!=r.victim&&viewer.squaredDistanceTo(r.at)>128*128)continue;
            if(!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var buf=PacketByteBufs.create();
            head(buf,type,r.user,r.world,r.fused,now,r.yaw,0);
            buf.writeInt(r.victim.getId());buf.writeUuid(r.victim.getUuid());vec(buf,r.at);buf.writeLong(r.until);buf.writeBoolean(early);
            ServerPlayNetworking.send(viewer,EVENT,buf);
        }
    }
    private static void vec(net.minecraft.network.PacketByteBuf buf,Vec3d v){buf.writeDouble(v.x);buf.writeDouble(v.y);buf.writeDouble(v.z);}
}
