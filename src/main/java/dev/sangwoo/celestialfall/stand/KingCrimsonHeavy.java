package dev.sangwoo.celestialfall.stand;

import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.NoCooldownState;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.HitStun;
import dev.sangwoo.celestialfall.engine.Attacks;
import dev.sangwoo.celestialfall.engine.Launch;
import dev.sangwoo.celestialfall.engine.Rewind;
import dev.sangwoo.celestialfall.engine.SkillKeys;
import dev.sangwoo.celestialfall.engine.Swings;
import dev.sangwoo.celestialfall.engine.TimeSkip;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ExplosiveProjectileEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.ShulkerBulletEntity;
import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import static dev.sangwoo.celestialfall.stand.KingCrimsonRules.*;

/**
 * King Crimson's E, the heavy blows (2.241.0, user request: "이번에는 e스킬 만들자 얘는 러시대신에 묵직하게 여러번 때리는걸로", "마지막타만 시간이
 * 날아가서 모션이 끊겨보이게", "그리고 e스킬은 원거리공격 쳐낼 수 있게", "e스킬 누를때마다 한 방 말고 홀드로 다시 바꾸자"; KingCrimsonRules has all of it
 * and the numbers). As long as E is held with the stand out its fists come down on whoever is in front of its user, one
 * after another (KingCrimsonRules.heavyAt: slowly wound up, driven in at once), the way they face as each lands, each judged
 * where its presser saw them (engine.Swings.seen); let go, it stops there, but for a blow whose arm is on its way in
 * already, and the first (a tap is one heavy blow).
 * <p>
 * Whom one strikes can do nothing until the next could land (CombatManager.stagger); a guard takes them as it takes any
 * blow (its cost by their weight: the third breaks it). The fifth has its time erased: in the tick it lands whom it struck
 * are on their way already, HEAVY_GONE blocks off and in the air, and fly far off from there.
 * <p>
 * Its user walks slowly through it and turns, as through the other stands' rush, and does nothing else: it counts as that
 * wherever a rush is asked for (StarPlatinumRush.rushing, struck, begun), so all that ends one ends it. Its cooldown runs
 * from its end, let go, over, or cut short.
 * <p>
 * <b>What it knocks away.</b> From HEAVY_BATS ticks in, what comes at its user from the front and from far off does not
 * reach them, whoever's and whatever it is, with no word needed from whoever made it: something that flies by itself is
 * knocked off its way as it comes near ({@link #bat}), and a blow whose striker stands farther off than a stand's fist
 * reaches is refused as its harm is dealt (LivingCombatMixin) or as it asks whether it may take hold of them
 * (CombatManager.untouchable) ({@link #bats}). Not so an ultimate or an area attack (the striker's last skill was their G or
 * H: engine.Attacks.great), a harm no guard stops, or an explosion.
 */
public final class KingCrimsonHeavy {
    public static final Identifier EVENT=CelestialFall.id("king_crimson_heavy_event_v1");
    /** Said by a server that takes King Crimson's E (a receiver of nothing, as KingCrimsonPunch.ENGINE): a client predicts it only with one that does. */
    public static final Identifier ENGINE=CelestialFall.id("king_crimson_e_v1");
    /** The event's kinds: it begins; a blow lands (whom it met); E is let go (how long it was held); it is over; it is cut short; something from far off is knocked away (where, and which way it came from). */
    public static final int BEGUN=0,LANDED=1,LET_GO=2,OVER=3,CUT=4,BATTED=5;
    /** What a blow did to one it met: their guard took it, it struck them, it struck them and they are flying off. */
    public static final int GUARDED=1,STRUCK=2,THROWN=3;
    private static final int RATE=20;
    /** No more than one thing knocked away is told of in so many ticks (more of them at once are one swing of its arm). */
    private static final int BATS_EVERY=3;
    /** How much of its speed something knocked away keeps, and the least it has (blocks a tick). */
    private static final double BATTED_KEEPS=.75,BATTED_LEAST=1;
    private static final Random RANDOM=new Random();

    private static final class Heavy {
        final ServerWorld world;Heavy(ServerPlayerEntity p){world=p.getServerWorld();}
        /** Whether it is on, when it began and when it is ready again. */
        boolean on;long start=Long.MIN_VALUE/4,ready;
        /** Its start on its presser's clock (its blows are judged where they saw whom they strike), whether its press had a time, and how much of it has been erased (skip: its news names it by the start it had). */
        long startPressed;boolean timed;long skipped;
        /** How long E was held (ticks; HEAVY_HELD: it still is), and how many of its blows have been thrown. */
        long held=HEAVY_HELD;int thrown;
        /** A blow is landing (what it brings on that ends this waits for its news to be out), and whether something has. */
        boolean landing,cut;
        /** When it last told of something knocked away. */
        long batted=Long.MIN_VALUE/4;
        int window,presses;
    }
    private static final Map<UUID,Heavy> HEAVIES=new HashMap<>();
    private KingCrimsonHeavy(){}

    public static void initialize(){
        Attacks.register(SKILL);
        TimeSkip.register(KingCrimsonHeavy::skip);
        ServerPlayNetworking.registerGlobalReceiver(ENGINE,(server,player,handler,buf,response)->{});
        ServerTickEvents.END_SERVER_TICK.register(KingCrimsonHeavy::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->HEAVIES.remove(handler.player.getUuid()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server->HEAVIES.clear());
    }
    private static Heavy state(ServerPlayerEntity p){
        var s=HEAVIES.get(p.getUuid());
        if(s==null||s.world!=p.getServerWorld()){s=new Heavy(p);HEAVIES.put(p.getUuid(),s);}
        return s;
    }
    /** This player's while it is on, or null. */
    private static Heavy on(PlayerEntity p){var s=p==null?null:HEAVIES.get(p.getUuid());return s!=null&&s.on&&s.world==p.getWorld()?s:null;}
    /** Whether this player's stand is at its heavy blows now (StarPlatinumRush.rushing says so of it too). */
    public static boolean striking(PlayerEntity p){return on(p)!=null;}
    /** When they began (the server's tick; the last ones if none are on). */
    public static long begun(PlayerEntity p){var s=p==null?null:HEAVIES.get(p.getUuid());return s==null?0:s.start;}
    /** The tick this player's E is ready again (0 if they have not used it). */
    public static long ready(PlayerEntity p){var s=HEAVIES.get(p.getUuid());return s==null?0:s.ready;}
    /** This player's stand is not King Crimson (StandManager): its cooldown is gone. */
    public static void forget(PlayerEntity p){var s=HEAVIES.get(p.getUuid());if(s!=null)s.ready=0;}
    /** Its blows still to come, for the bosses' reading of them: {start, the tick the next lands, the tick it is over, what they deal as bits}, or null (none). */
    public static long[] coming(PlayerEntity p){
        var s=on(p);if(s==null)return null;
        long age=s.world.getTime()-s.start;int last=heavyLast(s.held);long next=-1;float deals=0;
        for(int k=0;k<=last;k++)if(heavyAt(k)>=age){if(next<0)next=heavyAt(k);deals+=heavyDeals(k);}
        return next<0?null:new long[]{s.start,s.start+next,s.start+heavyOver(s.held),Float.floatToIntBits(deals)};
    }

    /** E on the combat engine (engine.Attacks.Skill): pressed and let go, each with its presser's time, taken as they come. */
    public static final Attacks.Skill SKILL=new Attacks.Skill(){
        @Override public boolean skills(ServerPlayerEntity p,int code){return code==SkillKeys.E&&StandManager.kingCrimson(p);}
        @Override public boolean press(ServerPlayerEntity p,int code,int flags,long t,long pressed,byte[] payload){
            var s=state(p);int second=p.getServer()==null?0:p.getServer().getTicks()/20;
            if(s.window!=second){s.window=second;s.presses=0;}
            return ++s.presses<=RATE&&start(p,pressed);
        }
        @Override public void release(ServerPlayerEntity p,int code,long t,long pressed){letGo(p,pressed);}
    };
    /** E goes down at {@code pressed} on its presser's clock (negative: none): the blows begin if they may. Returns whether they did. */
    public static boolean start(ServerPlayerEntity p,long pressed){
        long now=p.getWorld().getTime();var s=state(p);
        if(!KingCrimsonPunch.free(p,now)||now<s.ready&&!NoCooldownState.enabled(p))return false;
        CombatManager.stopPunch(p);
        long delta=Rewind.delta(now,pressed);
        s.on=true;s.start=now;s.timed=delta>=0;s.startPressed=s.timed?now-delta:now;s.skipped=0;
        s.held=HEAVY_HELD;s.thrown=0;s.landing=s.cut=false;
        p.setSprinting(false);p.clearActiveItem();StarPlatinumRush.slow(p,true);
        send(p,s,BEGUN,b->{});
        return true;
    }
    /** E comes up at {@code pressed} on its presser's clock (negative: none): it goes on no further than the blow whose arm is on its way in (one struck here already stays struck). */
    private static void letGo(ServerPlayerEntity p,long pressed){
        var s=on(p);if(s==null||s.held!=HEAVY_HELD)return;
        long now=s.world.getTime(),held=Math.max(0,s.timed&&pressed>=0?pressed-s.startPressed:now-s.start);
        s.held=s.thrown>0?Math.max(held,heavyAt(s.thrown-1)):held;
        send(p,s,LET_GO,b->b.writeLong(s.held));
        if(now-s.start>=heavyOver(s.held))end(p,s,now,false);
    }
    /** (engine.TimeSkip) Time is erased out of this player's (they struck another King Crimson's clone): it goes on from its last fifth, the blows between never struck. */
    private static void skip(ServerPlayerEntity p,long now){
        var s=on(p);if(s==null)return;
        int n=TimeSkip.ticks(now-s.start,HEAVY_LENGTH);
        s.start-=n;s.startPressed-=n;s.skipped+=n;
    }
    /** Its user was struck, staggered or incapacitated (StarPlatinumRush.struck: wherever a rush ends for that): it is cut short. */
    static void struck(ServerPlayerEntity p){
        var s=on(p);if(s==null)return;
        if(s.landing)s.cut=true;else end(p,s,s.world.getTime(),true);
    }
    private static void tick(MinecraftServer server){
        for(var e:new ArrayList<>(HEAVIES.entrySet())){
            var p=server.getPlayerManager().getPlayer(e.getKey());var s=e.getValue();
            if(p==null||p.getServerWorld()!=s.world){HEAVIES.remove(e.getKey());continue;}
            if(!s.on)continue;
            long now=s.world.getTime(),age=now-s.start;
            if(!KingCrimsonPunch.punches(p)||HitStun.stunned(p)||p.isSleeping()||p.hasVehicle()||CombatManager.cinematic(p)){end(p,s,now,true);continue;}
            p.setSprinting(false);
            if(age>=HEAVY_BATS)bat(p,s,now);
            int blow=heavyBlow(age);
            if(blow>=0&&blow<=heavyLast(s.held))land(p,s,blow,now);
            if(s.on&&now-s.start>=heavyOver(s.held))end(p,s,now,false);
        }
    }
    private static void end(ServerPlayerEntity p,Heavy s,long now,boolean cut){
        // its cooldown from now (none for a player the cooldowns are off for: /botand nocooldown)
        s.on=false;s.ready=NoCooldownState.enabled(p)?now:heavyReady(now);
        StarPlatinumRush.slow(p,false);
        send(p,s,cut?CUT:OVER,b->{});
    }

    // ───────────────────────────── the blows ─────────────────────────────

    /** One it met: what it did to them, and where they stood as it did. */
    private record Met(LivingEntity e,int did,Vec3d at,double ahead){}
    /** Blow {@code blow} lands: on everyone in its way in front of its user now, in sight (the PvP rule), the nearest first. */
    private static void land(ServerPlayerEntity p,Heavy s,int blow,long now){
        var world=s.world;float yaw=MathHelper.wrapDegrees(p.getYaw()),deals=heavyDeals(blow);
        Vec3d at=p.getPos(),f=Vec3d.fromPolar(0,yaw),right=new Vec3d(-f.z,0,f.x);
        var source=world.getDamageSources().playerAttack(p);
        long then=Swings.seen(now,s.startPressed,(int)(now-s.start),s.timed);
        List<Met> met=new ArrayList<>();
        s.thrown=blow+1;s.landing=true;
        for(var e:world.getEntitiesByClass(LivingEntity.class,new Box(at,at).expand(StarPlatinumRules.REACH_BIG+2+.6*(now-then)),e->e!=p&&e.isAlive()&&!e.isSpectator()&&e.canHit()
            &&!(e instanceof dev.sangwoo.celestialfall.commerce.MerchantEntity))){
            Vec3d d=Rewind.feet(e,then).subtract(at);double ahead=d.dotProduct(f);
            if(!heavyLane(ahead,d.dotProduct(right),d.y,e.getWidth()*.5)||!p.canSee(e))continue;
            if(e instanceof PlayerEntity other&&!p.shouldDamagePlayer(other))continue;
            Vec3d stood=e.getPos(),off=stood.subtract(at);
            // the way it goes: from its user to them
            float way=off.x*off.x+off.z*off.z<.09?yaw:(float)Math.toDegrees(Math.atan2(-off.x,off.z));
            boolean guarded=CombatManager.guardTakes(e,at,false);
            e.timeUntilRegen=0;
            if(!CombatManager.damageWithoutKnockback(e,source,deals)){
                if(!guarded)continue;
                if(blow==HEAVY_CUT)Launch.at(e,Vec3d.fromPolar(0,way).multiply(HEAVY_SHOVE).add(0,.1,0));
                met.add(new Met(e,GUARDED,stood,ahead));
                continue;
            }
            KingCrimsonPunch.feedback(p,e,deals,way,false);
            CombatManager.stagger(e,now+heavyHolds(blow));
            if(blow==HEAVY_CUT){fling(e,way);met.add(new Met(e,THROWN,stood,ahead));}
            else met.add(new Met(e,STRUCK,stood,ahead));
        }
        met.sort((a,b)->Double.compare(a.ahead,b.ahead));
        if(!met.isEmpty())p.onAttacking(met.get(0).e);
        send(p,s,LANDED,b->{
            b.writeByte(blow);b.writeVarInt(met.size());
            for(var m:met){
                Vec3d is=m.e.getPos();
                b.writeInt(m.e.getId());b.writeByte(m.did);
                b.writeDouble(m.at.x);b.writeDouble(m.at.y);b.writeDouble(m.at.z);
                b.writeDouble(is.x);b.writeDouble(is.y);b.writeDouble(is.z);
            }
        });
        s.landing=false;
        // (a perfect guard turned it back, or Gold Experience's frog threw it back at them)
        if(s.cut)end(p,s,now,true);
    }
    /**
     * The fifth met them: the time of the blow itself is gone, and with it the first of their flight. They are HEAVY_GONE
     * further along {@code way} and off the ground at once, as far as there is room, and fly on.
     */
    private static void fling(LivingEntity e,float way){
        Vec3d f=Vec3d.fromPolar(0,way);
        if(!StarPlatinumTimeStop.stopped(e)&&!CombatManager.untouchable(e)&&!e.hasVehicle()){
            Vec3d gone=Entity.adjustMovementForCollisions(e,f.multiply(HEAVY_GONE).add(0,HEAVY_UP,0),e.getBoundingBox(),e.getWorld(),List.of());
            if(gone.lengthSquared()>1e-4){KingCrimsonErase.put(e,e.getPos().add(gone),e.getYaw(),false);e.setOnGround(false);e.fallDistance=0;}
        }
        Launch.at(e,f.multiply(HEAVY_THROW).add(0,HEAVY_THROW_UP,0));
    }

    // ───────────────────────────── what it knocks away ─────────────────────────────

    /**
     * Whether the harm coming at {@code p} is knocked away by their stand's fists ({@code source}: LivingCombatMixin asks,
     * for whatever would harm them): from far off and in front, while it is on. It never reaches them then, and everyone
     * near sees where it was struck.
     */
    public static boolean bats(ServerPlayerEntity p,DamageSource source){
        if(on(p)==null||source.isIn(DamageTypeTags.BYPASSES_SHIELD)||source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY)||source.isIn(DamageTypeTags.IS_EXPLOSION))return false;
        // (what flies by itself and was not caught on its way here: from where it was flying)
        if(source.getSource() instanceof ProjectileEntity f){Vec3d v=f.getVelocity();return refuses(p,-v.x,-v.z,f.getPos());}
        return source.getAttacker() instanceof LivingEntity by&&bats(p,by);
    }
    /** The same for a skill of {@code by}'s that would take hold of {@code e} without harming them first (CombatManager.untouchable). */
    public static boolean bats(LivingEntity e,LivingEntity by){
        return e instanceof ServerPlayerEntity p&&wards(p,by)&&refuses(p,by.getX()-p.getX(),by.getZ()-p.getZ(),by.getPos().add(0,by.getHeight()*.62,0));
    }
    /** Whether what {@code by} does to {@code p} from where they are would be knocked away now (nobody is told anything). */
    private static boolean wards(ServerPlayerEntity p,LivingEntity by){
        var s=on(p);if(s==null||by==null||by==p||Attacks.great(by)||s.world.getTime()-s.start<HEAVY_BATS)return false;
        double dx=by.getX()-p.getX(),dz=by.getZ()-p.getZ();
        return heavyFar(dx,dz)&&heavyFront(dx,dz,p.getYaw());
    }
    /**
     * The body of {@code e} ({@code box}) as something that a skill of {@code by}'s sends flying by the server's own reckoning
     * meets it: while their heavy blows would knock it away, as far out as their fists are, so that it ends there and is not
     * seen to go on to the body (X Chara's blades: XCharaShot). Its harm is refused as any is ({@link #bats}).
     */
    public static net.minecraft.util.math.Box met(LivingEntity e,LivingEntity by,net.minecraft.util.math.Box box){
        if(!(e instanceof ServerPlayerEntity p)||!wards(p,by))return box;
        double out=Math.max(0,HEAVY_NEAR-box.getXLength()*.5);
        return box.expand(out,0,out);
    }
    /** The same for something at {@code at} now, on its way to {@code e} alone (Crazy Diamond's shards): whether their fists are on it. */
    public static boolean meets(LivingEntity e,LivingEntity by,Vec3d at){
        return e instanceof ServerPlayerEntity p&&wards(p,by)&&Math.hypot(at.x-p.getX(),at.z-p.getZ())<=HEAVY_NEAR;
    }
    /** Whether something from {@code dx, dz} off (its striker, or where it was flying from) is knocked away: told of where it is struck, on its way from {@code from}. */
    private static boolean refuses(ServerPlayerEntity p,double dx,double dz,Vec3d from){
        var s=on(p);if(s==null)return false;
        long now=s.world.getTime();
        if(now-s.start<HEAVY_BATS||!heavyFront(dx,dz,p.getYaw()))return false;
        Vec3d mid=middle(p),way=from.subtract(mid);double far=way.length();
        batted(p,s,now,far<1e-3?mid:mid.add(way.multiply(Math.min(1,HEAVY_NEAR/far))),dx,dz);
        return true;
    }
    private static Vec3d middle(PlayerEntity p){return p.getPos().add(0,p.getHeight()*.62,0);}
    /** What flies by itself and will be near its user within the next tick, from the front, is knocked off its way: on ahead of them, aside and up, theirs from then on. */
    private static void bat(ServerPlayerEntity p,Heavy s,long now){
        Vec3d mid=middle(p);
        for(var f:s.world.getEntitiesByClass(ProjectileEntity.class,p.getBoundingBox().expand(9),f->f.isAlive()&&f.getOwner()!=p&&!(f instanceof FishingBobberEntity))){
            Vec3d v=f.getVelocity(),x=f.getPos().subtract(mid);
            double t=heavyMeets(x.x,x.y,x.z,v.x,v.y,v.z);
            if(Double.isNaN(t)||!heavyFront(-v.x,-v.z,p.getYaw()))continue;
            Vec3d at=f.getPos().add(v.multiply(t));
            if(f instanceof ShulkerBulletEntity){f.damage(s.world.getDamageSources().playerAttack(p),1);batted(p,s,now,at,-v.x,-v.z);continue;}
            float yaw=p.getYaw()+(RANDOM.nextBoolean()?1:-1)*(12+RANDOM.nextFloat()*26),pitch=-(8+RANDOM.nextFloat()*24);
            Vec3d out=Vec3d.fromPolar(pitch,yaw).multiply(Math.max(BATTED_LEAST,v.length()*BATTED_KEEPS));
            f.setPosition(at);f.setVelocity(out);f.velocityModified=true;f.velocityDirty=true;
            // (a trident comes back to its owner: it stays theirs)
            if(!(f instanceof TridentEntity))f.setOwner(p);
            if(f instanceof ExplosiveProjectileEntity e){e.powerX=out.x*.1;e.powerY=out.y*.1;e.powerZ=out.z*.1;}
            batted(p,s,now,at,-v.x,-v.z);
        }
    }
    /** Everyone near is told: something that came from {@code dx, dz} off was struck out of its way at {@code at}. */
    private static void batted(ServerPlayerEntity p,Heavy s,long now,Vec3d at,double dx,double dz){
        if(now-s.batted<BATS_EVERY)return;
        s.batted=now;float from=(float)Math.toDegrees(Math.atan2(-dx,dz));
        send(p,s,BATTED,b->{b.writeDouble(at.x);b.writeDouble(at.y);b.writeDouble(at.z);b.writeFloat(from);});
    }

    /** Tells every player near its user (and them) of it: its kind, whose, where, its start and the moment it is (engine.TimeSkip: by the start it was told of first, and as far on as it is), the way its user faces, its cooldown, and what is this kind's own. */
    private static void send(ServerPlayerEntity p,Heavy s,int type,Consumer<PacketByteBuf> more){
        long now=s.world.getTime();float yaw=MathHelper.wrapDegrees(p.getYaw());
        for(var viewer:s.world.getPlayers()){
            if(viewer!=p&&viewer.squaredDistanceTo(p)>128*128||!ServerPlayNetworking.canSend(viewer,EVENT))continue;
            var b=PacketByteBufs.create();
            b.writeByte(type);b.writeUuid(p.getUuid());b.writeIdentifier(s.world.getRegistryKey().getValue());
            b.writeLong(s.start+s.skipped);b.writeLong(now+s.skipped);b.writeFloat(yaw);b.writeLong(s.ready);
            more.accept(b);
            ServerPlayNetworking.send(viewer,EVENT,b);
        }
    }
}
