package dev.sangwoo.celestialfall.boss;

import dev.sangwoo.celestialfall.AtomicManager;
import dev.sangwoo.celestialfall.combat.CombatManager;
import dev.sangwoo.celestialfall.combat.CombatState;
import dev.sangwoo.celestialfall.combat.CutsceneGlow;
import dev.sangwoo.celestialfall.isosang.IsosangRules;
import dev.sangwoo.celestialfall.stand.KagenoManager;
import dev.sangwoo.celestialfall.stand.KagenoRules;
import dev.sangwoo.celestialfall.stand.StarPlatinumAttack;
import dev.sangwoo.celestialfall.stand.StarPlatinumInhale;
import dev.sangwoo.celestialfall.stand.StarPlatinumRules;
import dev.sangwoo.celestialfall.stand.StarPlatinumRush;
import dev.sangwoo.celestialfall.stand.StarPlatinumTimeStop;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * What is coming at a boss (2.69.0, BossBrain): every player's blow in the making near it, read off the server's own
 * state of their moves as they make them (a Star Platinum user's punches, rush, inhale and time stop, a bare hand's
 * swing, Kageno's casts, Lee So-sang's sword since 2.77.0, an Atomic), each with the ground it will strike, when, and
 * what a guard does against it. A
 * boss sees a move only {@link BossRules#REACTION} ticks after it began, as a quick player would.
 */
public final class BossThreats {
    private BossThreats(){}

    /**
     * Ground a blow strikes: a lane ahead of a spot along a way (from {@code near} to {@code far} ahead, {@code sideMin}
     * to {@code sideMax} to the right, {@code low} to {@code high} up), or a ring ({@code radius} round the spot).
     */
    public record Zone(double x,double y,double z,float yaw,double near,double far,double sideMin,double sideMax,double low,double high,double radius){
        public static Zone lane(Vec3d at,float yaw,double near,double far,double half,double low,double high){return new Zone(at.x,at.y,at.z,yaw,near,far,-half,half,low,high,0);}
        public static Zone ring(Vec3d at,double radius,double low,double high){return new Zone(at.x,at.y,at.z,0,0,0,0,0,low,high,radius);}
        /** Whether a body {@code half} across standing at ({@code px}, {@code py}, {@code pz}) is in it. */
        public boolean covers(double px,double py,double pz,double half){
            double dx=px-x,dy=py-y,dz=pz-z;
            if(dy<low||dy>high)return false;
            if(radius>0)return dx*dx+dz*dz<=(radius+half)*(radius+half);
            double r=Math.toRadians(yaw),fx=-Math.sin(r),fz=Math.cos(r);
            double ahead=dx*fx+dz*fz,side=dx*-fz+dz*fx;
            return ahead>=near-half&&ahead<=far+half&&side>=sideMin-half&&side<=sideMax+half;
        }
        public boolean covers(Vec3d p,double half){return covers(p.x,p.y,p.z,half);}
    }
    /**
     * A blow in the making: whose, what, when it began (it is seen REACTION after), when it lands (the next of its
     * blows, for one that goes on) and until when it goes on, where, whether a guard takes it or breaks under it,
     * whether it holds (an inhale, a beatdown), how much it harms, whether it is a time stop being called (struck, the
     * caller stops calling it) or ground to get out of (an Atomic's column).
     */
    public record Threat(ServerPlayerEntity from,String what,long seen,long hitAt,long until,Zone zone,boolean guardable,boolean breaksGuard,boolean holds,float damage,boolean timeStop,boolean flee){
        public boolean seenBy(long now){return now>=seen+BossRules.REACTION;}
    }

    /** Everything coming at {@code boss} now (none of its own). */
    public static List<Threat> against(BossPlayer boss,long now){
        var out=new ArrayList<Threat>();
        var world=boss.getServerWorld();
        for(var p:world.getPlayers()){
            if(p==boss||p instanceof BossPlayer||!p.isAlive()||p.isSpectator())continue;
            double d2=p.squaredDistanceTo(boss);
            // a time stop reaches far; the rest is near
            long called=StarPlatinumTimeStop.calledAt(p);
            if(called!=Long.MIN_VALUE&&!StarPlatinumTimeStop.stopping(p)&&d2<(StarPlatinumRules.TS_RANGE+12)*(StarPlatinumRules.TS_RANGE+12))
                out.add(new Threat(p,"time_stop",called,called+StarPlatinumRules.TS_WIND,called+StarPlatinumRules.TS_WIND,Zone.ring(p.getPos(),StarPlatinumRules.TS_RANGE,-64,64),false,false,true,999,true,false));
            if(d2>16*16)continue;
            punches(p,now,out);
            bare(p,now,out);
            kageno(p,now,out);
            isosang(p,now,out);
            xchara(p,now,out);
            glow(p,now,out);
        }
        // (2.112.0) X Chara's G marking it: the "!!!" until its strange space; nothing to get out of (it is marked
        // wherever it goes), only a guard up toward its user blocks it
        var mark=dev.sangwoo.celestialfall.xchara.XCharaUltimate.marking(boss);
        if(mark!=null){
            var by=(ServerPlayerEntity)mark[0];long start=(Long)mark[1],at=start+dev.sangwoo.celestialfall.xchara.XCharaRules.WARN-1;
            out.add(new Threat(by,"xchara_g",start,at,at,Zone.ring(boss.getPos(),256,-512,512),true,false,true,dev.sangwoo.celestialfall.xchara.XCharaRules.DAMAGE,false,false));
        }
        // (2.125.0) and their double's "!!!" on it, until the throw: a guard up toward its user blocks it, as G's
        var doubled=dev.sangwoo.celestialfall.xchara.XCharaClone.marking(boss);
        if(doubled!=null){
            var by=(ServerPlayerEntity)doubled[0];long start=(Long)doubled[1],at=start+dev.sangwoo.celestialfall.xchara.CloneRules.THROW-1;
            out.add(new Threat(by,"xchara_clone",start,at,at,Zone.ring(boss.getPos(),256,-512,512),true,false,true,dev.sangwoo.celestialfall.xchara.CloneRules.DAMAGE,false,false));
        }
        // (2.126.0) and their weakening's "!!!" on it: a guard up toward its user blocks it too
        var weakening=dev.sangwoo.celestialfall.xchara.XCharaWeaken.marking(boss);
        if(weakening!=null){
            var by=(ServerPlayerEntity)weakening[0];long start=(Long)weakening[1],at=start+dev.sangwoo.celestialfall.xchara.WeakenRules.APPLY-1;
            out.add(new Threat(by,"xchara_weaken",start,at,at,Zone.ring(boss.getPos(),256,-512,512),true,false,true,8,false,false));
        }
        // (2.173.0) a Crazy Diamond user's shard flying at it: it curves in on it wherever it goes (from as far as its user
        // throws, past the near players read above), and a guard up toward its user takes it
        var shard=dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.shardComing(boss);
        if(shard!=null){
            var by=(ServerPlayerEntity)shard[0];long left=(Long)shard[1],at=(Long)shard[2];
            out.add(new Threat(by,"diamond_shard",left,at,at,Zone.ring(boss.getPos(),256,-512,512),true,false,false,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SHARD_DAMAGE,false,false));
        }
        // (2.127.0) and their pull's "!!!" on it: a guard up toward its user blocks it too
        var pulling=dev.sangwoo.celestialfall.xchara.XCharaPull.marking(boss);
        if(pulling!=null){
            var by=(ServerPlayerEntity)pulling[0];long start=(Long)pulling[1],at=start+dev.sangwoo.celestialfall.xchara.PullRules.PULL-1;
            out.add(new Threat(by,"xchara_pull",start,at,at,Zone.ring(boss.getPos(),256,-512,512),true,false,true,8,false,false));
        }
        for(var c:AtomicManager.columns(world)){
            double dx=boss.getX()-c[0],dz=boss.getZ()-c[2];
            if(dx*dx+dz*dz<(c[4]+6)*(c[4]+6))out.add(new Threat(null,"atomic",now-BossRules.REACTION,now,now+40,Zone.ring(new Vec3d(c[0],c[1],c[2]),c[4]+1.5,-2,c[4]*2.5),false,false,false,40,false,true));
        }
        return out;
    }

    /** A Star Platinum user's punch, rush and inhale. */
    private static void punches(ServerPlayerEntity p,long now,List<Threat> out){
        var pu=StarPlatinumAttack.punch(p);
        if(pu!=null&&pu.combo()>=1&&!pu.landed()){
            int c=pu.combo();long hit=pu.start()+StarPlatinumRules.CONTACT[c];
            if(now<=hit){
                double far=c==StarPlatinumRules.FINGER?StarPlatinumRules.FINGER_REACH:c>=4?StarPlatinumRules.REACH_BIG:StarPlatinumRules.REACH;
                double half=c==StarPlatinumRules.FINGER?StarPlatinumRules.FINGER_HALF_WIDTH:StarPlatinumRules.HALF_WIDTH;
                boolean heavy=c==StarPlatinumRules.HEAVY,beat=c==StarPlatinumRules.BEATDOWN,finger=c==StarPlatinumRules.FINGER;
                float damage=beat?60:StarPlatinumRules.DAMAGE[c]+(finger?20:0);
                out.add(new Threat(p,"punch"+c,Math.min(pu.start(),now),hit,hit,Zone.lane(p.getPos(),pu.yaw(),StarPlatinumRules.NEAR,far,half,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
                    c<=3||finger,heavy||beat,beat,damage,false,false));
            }
        }
        // (2.154.0) Gold Experience's punches, read as Star Platinum's are: a guard takes the first three, not the fourth
        var gp=dev.sangwoo.celestialfall.stand.GoldExperienceAttack.punch(p);
        if(gp!=null&&gp.combo()>=1&&!gp.landed()){
            int c=gp.combo();long hit=gp.start()+dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_CONTACT[c];
            if(now<=hit)out.add(new Threat(p,"gold_punch"+c,Math.min(gp.start(),now),hit,hit,Zone.lane(p.getPos(),gp.yaw(),StarPlatinumRules.NEAR,c>=4?StarPlatinumRules.REACH_BIG:StarPlatinumRules.REACH,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
                c<=3,false,false,dev.sangwoo.celestialfall.stand.GoldExperienceRules.M1_DAMAGE[c],false,false));
        }
        // (2.184.0) and Crazy Diamond's, the same way
        var dp=dev.sangwoo.celestialfall.stand.CrazyDiamondAttack.punch(p);
        if(dp!=null&&dp.combo()>=1&&!dp.landed()){
            int c=dp.combo();long hit=dp.start()+dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_CONTACT[c];
            if(now<=hit)out.add(new Threat(p,"diamond_punch"+c,Math.min(dp.start(),now),hit,hit,Zone.lane(p.getPos(),dp.yaw(),StarPlatinumRules.NEAR,c>=4?StarPlatinumRules.REACH_BIG:StarPlatinumRules.REACH,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
                c<=3,false,false,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.M1_DAMAGE[c],false,false));
        }
        // (2.222.0) and Stone Free's, the same way
        var sp=dev.sangwoo.celestialfall.stand.StoneFreeAttack.punch(p);
        if(sp!=null&&sp.combo()>=1&&!sp.landed()){
            int c=sp.combo();long hit=sp.start()+dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_CONTACT[c];
            if(now<=hit)out.add(new Threat(p,"stone_punch"+c,Math.min(sp.start(),now),hit,hit,Zone.lane(p.getPos(),sp.yaw(),StarPlatinumRules.NEAR,c>=4?StarPlatinumRules.REACH_BIG:StarPlatinumRules.REACH,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
                c<=3,false,false,dev.sangwoo.celestialfall.stand.StoneFreeRules.M1_DAMAGE[c],false,false));
        }
        // (2.244.0) and King Crimson's, the same way
        var kp=dev.sangwoo.celestialfall.stand.KingCrimsonAttack.punch(p);
        if(kp!=null&&kp.combo()>=1&&!kp.landed()){
            int c=kp.combo();long hit=kp.start()+dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_CONTACT[c];
            if(now<=hit)out.add(new Threat(p,"crimson_punch"+c,Math.min(kp.start(),now),hit,hit,Zone.lane(p.getPos(),kp.yaw(),StarPlatinumRules.NEAR,c>=4?StarPlatinumRules.REACH_BIG:StarPlatinumRules.REACH,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
                c<=3,false,false,dev.sangwoo.celestialfall.stand.KingCrimsonRules.M1_DAMAGE[c],false,false));
        }
        long rush=StarPlatinumRush.startedAt(p);
        // (2.172.0) Crazy Diamond's rush begun in its restoration mode heals: no threat
        if(rush!=Long.MIN_VALUE&&!StarPlatinumRush.heals(p)){
            // (2.147.0) Gold Experience's muda rush is read as Star Platinum's rush is: its own length and what it deals
            int kind=StarPlatinumRush.kind(p);
            long next=Math.max(now,rush+StarPlatinumRules.RUSH_FIRST);
            out.add(new Threat(p,"rush",rush,next,rush+StarPlatinumRush.length(kind),Zone.lane(p.getPos(),MathHelper.wrapDegrees(p.getYaw()),StarPlatinumRules.NEAR,StarPlatinumRules.RUSH_REACH,StarPlatinumRules.RUSH_HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
                true,false,false,StarPlatinumRush.total(kind),false,false));
        }
        // (2.148.0) Gold Experience's overdrive punch: one blow down a lane, which a guard takes
        long[] over=dev.sangwoo.celestialfall.stand.GoldExperienceOverdrive.coming(p);
        if(over!=null)out.add(new Threat(p,"overdrive",over[0],over[1],over[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)over[2]),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            true,false,false,dev.sangwoo.celestialfall.stand.GoldExperienceRules.OVER_DAMAGE,false,false));
        // (2.171.0) Crazy Diamond's punch: a guard takes only some of it and they are thrown all the same, and open it pulls
        // them back after; read as one to get out of the way of
        long[] dora=dev.sangwoo.celestialfall.stand.CrazyDiamondPunch.coming(p);
        if(dora!=null)out.add(new Threat(p,"diamond_punch",dora[0],dora[1],dora[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)dora[2]),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            true,false,true,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.PUNCH_DAMAGE,false,false));
        // (2.200.0) Stone Free's strong punch: as Crazy Diamond's (a guard takes only some of it and they are thrown all the
        // same), down a lane more than twice as long
        long[] stone=dev.sangwoo.celestialfall.stand.StoneFreePunch.coming(p);
        if(stone!=null)out.add(new Threat(p,"stone_punch",stone[0],stone[1],stone[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)stone[2]),StarPlatinumRules.NEAR,dev.sangwoo.celestialfall.stand.StoneFreeRules.PUNCH_REACH,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            true,false,true,dev.sangwoo.celestialfall.stand.StoneFreeRules.PUNCH_DAMAGE,false,false));
        // (2.235.0) King Crimson's strong punch: as Crazy Diamond's (a guard takes only some of it and they are thrown all the
        // same; open, it goes through their belly)
        long[] crimson=dev.sangwoo.celestialfall.stand.KingCrimsonPunch.coming(p);
        if(crimson!=null)out.add(new Threat(p,"crimson_punch",crimson[0],crimson[1],crimson[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)crimson[2]),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            true,false,true,dev.sangwoo.celestialfall.stand.KingCrimsonRules.PUNCH_DAMAGE,false,false));
        // (2.241.0) its E, the heavy blows: read as a rush is, with those of them still to come (a guard takes them, though not all)
        long[] heavy=dev.sangwoo.celestialfall.stand.KingCrimsonHeavy.coming(p);
        if(heavy!=null)out.add(new Threat(p,"crimson_heavy",heavy[0],Math.max(now,heavy[1]),heavy[2],Zone.lane(p.getPos(),MathHelper.wrapDegrees(p.getYaw()),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.RUSH_HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            true,false,false,Float.intBitsToFloat((int)heavy[3]),false,false));
        // (2.173.0) its T's splash: a block's reach of blood in front of its user, which a guard takes whole (open, it slows
        // and blinds)
        long[] splash=dev.sangwoo.celestialfall.stand.CrazyDiamondBlood.coming(p);
        if(splash!=null)out.add(new Threat(p,"diamond_splash",splash[0],splash[1],splash[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)splash[2]),0,
            dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BODY_HALF+dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SPLASH_REACH,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SPLASH_HALF,
            dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SPLASH_LOW,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SPLASH_TOP),
            true,false,false,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SPLASH_DAMAGE,false,false));
        // (2.151.0) its T's punch: a guard takes its blow but not the fly it makes of an arm, so it is read as one to get out of the way of
        long[] life=dev.sangwoo.celestialfall.stand.GoldExperienceLife.coming(p);
        if(life!=null)out.add(new Threat(p,"gold_life",life[0],life[1],life[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)life[2]),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            false,false,false,dev.sangwoo.celestialfall.stand.GoldExperienceRules.FLY_SWAT,false,false));
        // (2.150.0) its beatdown's opening punch: a guard up against it breaks, and no guard up it begins the cutscene
        long[] open=dev.sangwoo.celestialfall.stand.GoldExperienceBeatdown.coming(p);
        if(open!=null)out.add(new Threat(p,"gold_beatdown",open[0],open[1],open[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)open[2]),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            false,true,true,dev.sangwoo.celestialfall.stand.GoldExperienceRules.BEAT_DAMAGE,false,false));
        // (2.176.0) Crazy Diamond's beatdown's opening punch: as Gold Experience's
        long[] beat=dev.sangwoo.celestialfall.stand.CrazyDiamondBeatdown.coming(p);
        if(beat!=null)out.add(new Threat(p,"diamond_beatdown",beat[0],beat[1],beat[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)beat[2]),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            false,true,true,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BEAT_DAMAGE,false,false));
        // (2.212.0) Stone Free's beatdown's opening punch: as theirs
        long[] stoneBeat=dev.sangwoo.celestialfall.stand.StoneFreeBeatdown.coming(p);
        if(stoneBeat!=null)out.add(new Threat(p,"stone_beatdown",stoneBeat[0],stoneBeat[1],stoneBeat[1],Zone.lane(p.getPos(),Float.intBitsToFloat((int)stoneBeat[2]),StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
            false,true,true,dev.sangwoo.celestialfall.stand.StoneFreeRules.BEAT_DAMAGE,false,false));
        // (2.152.0) its H: the ground bursts up round where its user stands, which a guard takes
        long[] tree=dev.sangwoo.celestialfall.stand.GoldExperienceTree.coming(p);
        if(tree!=null){
            Vec3d spot=new Vec3d(Double.longBitsToDouble(tree[2]),Double.longBitsToDouble(tree[4]),Double.longBitsToDouble(tree[3]));
            out.add(new Threat(p,"gold_tree",tree[0],tree[1],tree[1],Zone.ring(spot,dev.sangwoo.celestialfall.stand.GoldExperienceRules.TREE_RADIUS,-dev.sangwoo.celestialfall.stand.GoldExperienceRules.TREE_BELOW,dev.sangwoo.celestialfall.stand.GoldExperienceRules.TREE_ABOVE),
                true,false,false,dev.sangwoo.celestialfall.stand.GoldExperienceRules.TREE_DAMAGE,false,false));
        }
        // (2.182.0) Crazy Diamond's H: the ground breaks round where its two fists come down, which a guard takes
        // (open, they are lifted, held up about three seconds and slammed down after: 2.183.0)
        long[] smash=dev.sangwoo.celestialfall.stand.CrazyDiamondBreak.coming(p);
        if(smash!=null){
            Vec3d spot=new Vec3d(Double.longBitsToDouble(smash[2]),Double.longBitsToDouble(smash[3]),Double.longBitsToDouble(smash[4]));
            out.add(new Threat(p,"diamond_break",smash[0],smash[1],smash[1],Zone.ring(spot,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BREAK_RADIUS,-dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BREAK_LOW,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BREAK_HIGH),
                true,false,true,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BREAK_TOTAL,false,false));
        }
        long inhale=StarPlatinumInhale.startedAt(p);
        if(inhale!=Long.MIN_VALUE){
            long next=Math.max(now,inhale+StarPlatinumRules.INHALE_CATCH);
            out.add(new Threat(p,"inhale",inhale,next,inhale+StarPlatinumRules.INHALE_LENGTH,Zone.lane(p.getPos(),MathHelper.wrapDegrees(p.getYaw()),StarPlatinumRules.NEAR,StarPlatinumRules.INHALE_REACH,StarPlatinumRules.INHALE_HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),
                true,false,true,20,false,false));
        }
    }
    /**
     * A skill with a cutscene glowing before it is cast (2.109.0, CutsceneGlow): a blow cuts it short until its glow is
     * over, so it is read as landing then (a boss strikes first if it can). Where it would reach as it is cast: Kageno's H
     * whom it takes round its caster, the beatdown's opening punch the way its user faces; Lee So-sang's G strikes far
     * off and is read once cast (IsosangRules), its glow only in its caster's reach (nothing to get out of: a guard is harmless).
     */
    private static void glow(ServerPlayerEntity p,long now,List<Threat> out){
        int skill=CutsceneGlow.skill(p);if(skill<0)return;
        long start=CutsceneGlow.startedAt(p),cast=start+CutsceneGlow.length(skill);if(now>cast)return;
        Vec3d at=p.getPos();float yaw=MathHelper.wrapDegrees(p.getYaw());
        switch(skill){
            case CutsceneGlow.KAGENO_H->out.add(new Threat(p,"glow_h",start,cast,cast,Zone.ring(at,KagenoRules.HIGHEST_RADIUS,-2,4),false,false,true,30,false,false));
            case CutsceneGlow.BEATDOWN->out.add(new Threat(p,"glow_beatdown",start,cast,cast,Zone.lane(at,yaw,StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),false,true,true,60,false,false));
            case CutsceneGlow.GOLD_BEATDOWN->out.add(new Threat(p,"glow_gold_beatdown",start,cast,cast,Zone.lane(at,yaw,StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),false,true,true,dev.sangwoo.celestialfall.stand.GoldExperienceRules.BEAT_DAMAGE,false,false));
            case CutsceneGlow.DIAMOND_BEATDOWN->out.add(new Threat(p,"glow_diamond_beatdown",start,cast,cast,Zone.lane(at,yaw,StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),false,true,true,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BEAT_DAMAGE,false,false));
            // (2.212.0) and Stone Free's, its opening punch in the same lane
            case CutsceneGlow.STONE_BEATDOWN->out.add(new Threat(p,"glow_stone_beatdown",start,cast,cast,Zone.lane(at,yaw,StarPlatinumRules.NEAR,StarPlatinumRules.REACH_BIG,StarPlatinumRules.HALF_WIDTH,StarPlatinumRules.LOW,StarPlatinumRules.HIGH),false,true,true,dev.sangwoo.celestialfall.stand.StoneFreeRules.BEAT_DAMAGE,false,false));
            // (2.245.0) King Crimson's G: struck before its two seconds are up it comes to nothing; from then on it is a counter (CounterStance)
            case CutsceneGlow.CRIMSON_FATE->out.add(new Threat(p,"glow_crimson_fate",start,cast,cast,Zone.ring(at,4,-2,4),true,false,false,0,false,false));
            case CutsceneGlow.ISOSANG_G->out.add(new Threat(p,"glow_g",start,cast,cast,Zone.ring(at,4,-2,4),true,false,false,0,false,false));
            default->{}
        }
    }
    /**
     * A bare hand's swing (CombatManager), read off the move the combat engine runs (2.157.0, Moves.BARE): its hit's tick,
     * shape, harm and whether a guard takes it. (Every move moved onto the engine is read this one way.)
     */
    private static void bare(ServerPlayerEntity p,long now,List<Threat> out){
        var s=CombatManager.peek(p);
        if(s==null||s.attack<1||s.attack>dev.sangwoo.celestialfall.engine.Moves.BARE.size()||s.hitDone)return;
        var move=dev.sangwoo.celestialfall.engine.Moves.BARE.move(s.attack);var first=move.first();if(first==null)return;
        long hit=s.attackStart+first.tick();
        if(now>hit)return;
        out.add(new Threat(p,move.id,s.attackStart,hit,hit,zone(first.shape(),p),first.guard()==dev.sangwoo.celestialfall.engine.Move.Guard.BLOCKABLE,false,false,first.damage(),false,false));
    }
    /** The ground a move's shape covers for {@code p} as they stand now (a ray: a lane a little longer and as wide as a body and its pad). */
    static Zone zone(dev.sangwoo.celestialfall.engine.Hitbox shape,ServerPlayerEntity p){
        float yaw=MathHelper.wrapDegrees(p.getYaw());
        if(shape instanceof dev.sangwoo.celestialfall.engine.Hitbox.Ray r)return Zone.lane(p.getPos(),yaw,-.2,r.reach()+.15,r.pad()+.41,-.6,2.6);
        if(shape instanceof dev.sangwoo.celestialfall.engine.Hitbox.Lane l)return Zone.lane(p.getPos(),yaw,l.fwdMin(),l.fwdMax(),l.half(),l.low(),l.high());
        var b=(dev.sangwoo.celestialfall.engine.Hitbox.Sphere)shape;
        return Zone.ring(p.getPos().add(Vec3d.fromPolar(0,yaw).multiply(b.forward())),b.radius(),b.up()-b.radius(),b.up()+b.radius());
    }
    /** Kageno's casts that can be got out of the way of once begun (R's and H's take whom they take as they begin). */
    private static void kageno(ServerPlayerEntity p,long now,List<Threat> out){
        for(var c:KagenoManager.casts()){
            if(c.player!=p)continue;
            int age=c.age();Vec3d at=p.getPos();float yaw=MathHelper.wrapDegrees(p.getYaw());
            switch(c.skill){
                case KagenoRules.M1->{
                    long hit=c.start+KagenoRules.M1_HIT;
                    if(now<=hit)out.add(new Threat(p,"kageno_m1",c.start,hit,hit,new Zone(at.x,at.y,at.z,c.yaw,-.1,3.4,-3.4,3.4,-2,3,0),c.combo<4,false,false,c.combo==4?10:6,false,false));
                }
                case KagenoRules.E->{
                    if(age<KagenoRules.E_FINISH)out.add(new Threat(p,"kageno_e",c.start,Math.max(now,c.start+6),c.start+KagenoRules.E_FINISH,Zone.lane(at,yaw,-.15,3.6,.65,-2.2,2.2),age<KagenoRules.E_PLANT,false,false,20,false,false));
                }
                case KagenoRules.T->{
                    long hit=c.start+KagenoRules.T_STRIKE;
                    if(now<=hit+40)out.add(new Threat(p,"kageno_t",c.start,Math.max(now,hit),hit+40,new Zone(c.origin.x,c.origin.y,c.origin.z,c.yaw,-2.6,8.6,-4.6,6.4,-2,7,0),true,false,false,15,false,false));
                }
                case KagenoRules.RUSH->{
                    // the fire slashes fly up the line the caster faces (5 blocks a tick from a block out)
                    if(age<=KagenoRules.RUSH_SLASHES[2]+6)out.add(new Threat(p,"kageno_slash",c.start,Math.max(now,c.start+KagenoRules.RUSH_SLASHES[0]),c.start+KagenoRules.RUSH_SLASHES[2]+6,
                        Zone.lane(c.origin,yaw,0,KagenoRules.RUSH_RANGE,KagenoRules.RUSH_SLASH_HALF_WIDTH,-1.5,3.5),true,false,true,13,false,false));
                }
                case KagenoRules.Y->{
                    long hit=c.start+KagenoRules.Y_STOMP;
                    if(now<=c.start+KagenoRules.Y_FLASH)out.add(new Threat(p,"kageno_y",c.start,Math.max(now,hit),c.start+KagenoRules.Y_FLASH,Zone.ring(at,4,-2,4),false,false,true,16,false,false));
                }
                default->{}
            }
        }
    }
    /**
     * Lee So-sang's sword (2.77.0): the next blow of the hit in flight, in its way (the ring's all round them); and the
     * finisher's slash while it flies (2.77.2): the rest of its way ahead of where its band is now; the empowered first's
     * swords and the empowered fourth's giant sword while they fly (2.80.0, 2.80.1).
     */
    private static void isosang(ServerPlayerEntity p,long now,List<Threat> out){
        var w=dev.sangwoo.celestialfall.isosang.IsosangAttack.flight(p);
        if(w!=null){
            double flown=now-w.thrown(),back=IsosangRules.waveFront(flown)-IsosangRules.waveCurve(flown)-IsosangRules.WAVE_DEPTH;
            out.add(new Threat(p,"isosang4",w.thrown(),now,w.thrown()+IsosangRules.WAVE_TICKS,
                Zone.lane(w.from(),w.yaw(),back,IsosangRules.WAVE_RANGE,IsosangRules.WAVE_HALF_END,IsosangRules.LOW,IsosangRules.HIGH),false,false,false,IsosangRules.total(4),false,false));
        }
        // (2.80.1) the empowered fourth's giant sword in flight: the rest of its way ahead of its point, unguardable
        var g=dev.sangwoo.celestialfall.isosang.IsosangAttack.giant(p);
        if(g!=null){
            double head=IsosangRules.giantHead(now-g.thrown(),g.most());
            out.add(new Threat(p,"isosang6",g.thrown(),now,g.thrown()+(long)Math.ceil(IsosangRules.giantArrives(g.most())),
                Zone.lane(g.from(),g.yaw(),Math.max(IsosangRules.NEAR,head-IsosangRules.GIANT_SPEED),g.most(),IsosangRules.GIANT_HALF_WIDTH,IsosangRules.LOW,IsosangRules.HIGH),false,false,false,IsosangRules.damage(IsosangRules.THRUST,0),false,false));
        }
        // (2.81.0) R's sword about to sweep or sweeping: everything within its reach round its pommel, unguardable, from as
        // it begins to turn
        var r=dev.sangwoo.celestialfall.isosang.IsosangAttack.sweeping(p);
        if(r!=null){
            Vec3d pivot=r.at().add(Vec3d.fromPolar(0,r.yaw()).multiply(IsosangRules.SWEEP_PIVOT_FW));
            long hit=r.start()+(long)Math.floor(IsosangRules.SWEEP_START*20);
            out.add(new Threat(p,"isosangR",r.start(),Math.max(now,hit),r.start()+(long)Math.ceil(IsosangRules.SWEEP_END*20),
                Zone.ring(pivot,IsosangRules.SWEEP_REACH,IsosangRules.LOW,IsosangRules.SWEEP_HIGH),false,false,false,IsosangRules.SWEEP_DAMAGE,false,false));
        }
        // G before it strikes (the user's 2.87.0 preview: at 4.85 s; 2.87.1: 62 × 47 blocks round where the sword strikes, or its whole arena), unguardable
        var u=dev.sangwoo.celestialfall.isosang.IsosangAttack.ultimateNow(p);
        if(u!=null){
            long hit=u.start()+dev.sangwoo.celestialfall.isosang.GExplosionRules.HIT_TICK;
            out.add(new Threat(p,"isosangG",u.start(),Math.max(now,hit),hit,
                dev.sangwoo.celestialfall.isosang.GArenaServer.threat(u.strike(),p),false,false,false,200,false,false));
        }
        // (2.95.0) H's basic attack's swords coming down: round where they come down (its foe's feet as last seen), until its
        // last sword, guardable (the blows come from its user's side)
        var vo=dev.sangwoo.celestialfall.isosang.IsosangAttack.volleyNow(p);
        if(vo!=null&&vo.blows()<IsosangRules.VOLLEY_SWORDS){
            long hit=vo.start()+IsosangRules.blowAt(IsosangRules.VOLLEY,vo.blows());
            out.add(new Threat(p,"isosangV",vo.start(),Math.max(now,hit),vo.start()+IsosangRules.lastBlow(IsosangRules.VOLLEY),
                Zone.ring(vo.at().subtract(0,1,0),IsosangRules.VOLLEY_SPOT+.9,-1.5,3),true,false,false,IsosangRules.total(IsosangRules.VOLLEY),false,false));
        }
        // (2.96.0) T's blows (the dash cutting through its foe, the six swords, the three slashes): all on its foe (its chest
        // as last seen) or where it comes down, until its last, guardable (each comes from its user's side)
        var lu=dev.sangwoo.celestialfall.isosang.IsosangAttack.lungeNow(p);
        if(lu!=null&&lu.blows()<IsosangRules.blows(IsosangRules.LUNGE)){
            long hit=lu.start()+IsosangRules.blowAt(IsosangRules.LUNGE,lu.blows());
            out.add(new Threat(p,"isosangT",lu.start(),Math.max(now,hit),lu.start()+IsosangRules.lastBlow(IsosangRules.LUNGE),
                Zone.ring(lu.at().subtract(0,1,0),IsosangRules.VOLLEY_SPOT+.9,-1.5,3),true,false,false,IsosangRules.total(IsosangRules.LUNGE),false,false));
        }
        // (2.97.0) Y's swords coming down round its ring (its foe's feet until it is set): everything in it, unguardable,
        // caging whom it strikes, until its last blow
        var ca=dev.sangwoo.celestialfall.isosang.IsosangAttack.cageNow(p);
        if(ca!=null&&ca.blows()<IsosangRules.blows(IsosangRules.CAGE)){
            long hit=ca.start()+IsosangRules.blowAt(IsosangRules.CAGE,ca.blows());
            out.add(new Threat(p,"isosangY",ca.start(),Math.max(now,hit),ca.start()+IsosangRules.lastBlow(IsosangRules.CAGE),
                Zone.ring(ca.at(),IsosangRules.CAGE_RADIUS+.9,IsosangRules.CAGE_LOW,IsosangRules.CAGE_HIGH),false,false,true,IsosangRules.total(IsosangRules.CAGE),false,false));
        }
        // (2.101.0) H again: its swords coming down into the band ahead of her, unguardable, until its last blow
        var fi=dev.sangwoo.celestialfall.isosang.IsosangAttack.finaleNow(p);
        if(fi!=null&&fi.blows()<IsosangRules.blows(IsosangRules.FINALE)){
            long hit=fi.start()+IsosangRules.blowAt(IsosangRules.FINALE,fi.blows());
            out.add(new Threat(p,"isosangHH",fi.start(),Math.max(now,hit),fi.start()+IsosangRules.lastBlow(IsosangRules.FINALE),
                Zone.lane(fi.spot(),fi.yaw(),IsosangRules.FINALE_NEAR,IsosangRules.FINALE_REACH,IsosangRules.FINALE_HALF,IsosangRules.FINALE_LOW,IsosangRules.FINALE_HIGH),false,false,false,
                IsosangRules.total(IsosangRules.FINALE),false,false));
        }
        // (2.80.0) the empowered first's swords in flight: each a lane on along its way, reaching a body near it at once
        for(var sw:dev.sangwoo.celestialfall.isosang.IsosangAttack.swords(p)){
            float yaw=(float)Math.toDegrees(Math.atan2(-sw.dir().x,sw.dir().z));
            out.add(new Threat(p,"isosang5",now-3,now+1,now+1+(long)Math.ceil(sw.left()/IsosangRules.SWORD_SPEED),
                Zone.lane(sw.at(),yaw,-.5,sw.left(),IsosangRules.SWORD_RADIUS+.2,IsosangRules.LOW,IsosangRules.HIGH),true,false,false,IsosangRules.damage(IsosangRules.THROWS,0),false,false));
        }
        var h=dev.sangwoo.celestialfall.isosang.IsosangAttack.hit(p);
        if(h==null||!IsosangRules.valid(h.combo())||h.blows()>=IsosangRules.blows(h.combo()))return;
        int c=h.combo(),i=h.blows();long hit=h.start()+IsosangRules.blowAt(c,i);
        if(now>hit)return;
        // (2.80.1: the empowered fourth throws its giant sword from where its leap back takes its user, all along its way)
        double room=dev.sangwoo.celestialfall.isosang.IsosangAttack.room(p);
        Vec3d at=c==IsosangRules.THRUST?p.getPos().subtract(Vec3d.fromPolar(0,h.yaw()).multiply(IsosangRules.backstep(IsosangRules.blowAt(c,0),room)-IsosangRules.backstep(now-h.start(),room))):p.getPos();
        Zone zone=c==2?Zone.ring(p.getPos(),IsosangRules.SPIN_RADIUS,IsosangRules.LOW,IsosangRules.HIGH)
            :Zone.lane(at,h.yaw(),IsosangRules.near(c,i),IsosangRules.reach(c,i),IsosangRules.halfWidth(c,i),IsosangRules.LOW,IsosangRules.HIGH);
        float damage=IsosangRules.total(c,dev.sangwoo.celestialfall.isosang.IsosangAttack.charged(p)||c>=IsosangRules.THROWS);
        out.add(new Threat(p,"isosang"+c,h.start(),hit,h.start()+IsosangRules.lastBlow(c),zone,!IsosangRules.unblockable(c),false,false,damage,false,false));
    }
    /** X Chara's knife (2.114.0): the next blow of the hit in flight, in its way ahead of them; the fourth takes no guard. */
    private static void xchara(ServerPlayerEntity p,long now,List<Threat> out){
        // (2.133.0) the terrain delete's grounds marked: off each before it rises (it would carry them up: held), then its
        // cube as it bursts (whoever is on it); no guard takes either
        for(var w:dev.sangwoo.celestialfall.xchara.XCharaErase.going(p)){
            double half=dev.sangwoo.celestialfall.xchara.EraseRules.SIDE*.5;long rises=(long)w[3],burst=(long)w[4];
            if(now<=rises)out.add(new Threat(p,"xchara_erase",now-1,rises,rises+1,
                Zone.lane(new Vec3d(w[0],w[1],w[2]),0f,-half,half,half,-1.5,4),
                false,false,true,dev.sangwoo.celestialfall.xchara.EraseRules.BURST_DAMAGE,false,false));
            else if(!Double.isNaN(w[5]))out.add(new Threat(p,"xchara_erase_burst",rises,burst,burst+1,
                Zone.lane(new Vec3d(w[0],w[5],w[2]),0f,-half,half,half,-dev.sangwoo.celestialfall.xchara.EraseRules.ON_UNDER,dev.sangwoo.celestialfall.xchara.EraseRules.ON_OVER),
                false,false,false,dev.sangwoo.celestialfall.xchara.EraseRules.BURST_DAMAGE,false,false));
        }
        // (2.134.0) the great X slash's X in flight (the rest of its way, as wide as it grows), then the X it left on the
        // ground as it bursts (a band along each diagonal); no guard takes either
        for(var w:dev.sangwoo.celestialfall.xchara.XCharaXSlash.going(p)){
            Vec3d from=new Vec3d(w[0],w[1],w[2]);float yaw=(float)w[3];double reach=w[4];long fired=(long)w[5],burst=(long)w[6];
            long gone=fired+(long)Math.ceil(dev.sangwoo.celestialfall.xchara.XSlashRules.flight(reach))+1;
            if(now<=gone)out.add(new Threat(p,"xchara_xslash",fired-dev.sangwoo.celestialfall.xchara.XSlashRules.FIRE,fired,gone,
                Zone.lane(from,yaw,0,reach,dev.sangwoo.celestialfall.xchara.XSlashRules.HALF,dev.sangwoo.celestialfall.xchara.XSlashRules.LOW,dev.sangwoo.celestialfall.xchara.XSlashRules.HIGH),
                false,false,false,dev.sangwoo.celestialfall.xchara.XSlashRules.DAMAGE,false,false));
            Vec3d f=Vec3d.fromPolar(0,yaw),right=new Vec3d(-f.z,0,f.x);
            for(double[] d:dev.sangwoo.celestialfall.xchara.XSlashRules.diagonals(reach)){
                Vec3d a=from.add(f.multiply(d[0])).add(right.multiply(d[1])),b=from.add(f.multiply(d[2])).add(right.multiply(d[3])),dd=b.subtract(a);
                out.add(new Threat(p,"xchara_xslash_mark",fired,burst,burst+1,
                    Zone.lane(a,(float)Math.toDegrees(Math.atan2(-dd.x,dd.z)),0,dd.horizontalLength(),dev.sangwoo.celestialfall.xchara.XSlashRules.BAND,dev.sangwoo.celestialfall.xchara.XSlashRules.MARK_LOW,dev.sangwoo.celestialfall.xchara.XSlashRules.MARK_HIGH),
                    false,false,false,dev.sangwoo.celestialfall.xchara.XSlashRules.BURST_DAMAGE,false,false));
            }
        }
        var h=dev.sangwoo.celestialfall.xchara.XCharaAttack.hit(p);
        if(h==null||!dev.sangwoo.celestialfall.xchara.XCharaCombo.valid(h.combo()))return;
        // (2.133.0) the terrain delete before its grounds are marked: no one knows where they are until then
        if(h.combo()==dev.sangwoo.celestialfall.xchara.XCharaCombo.ERASE)return;
        // (2.134.0) the great X slash before its X goes: the way ahead of them as far as it can fly (they stand where they are)
        if(h.combo()==dev.sangwoo.celestialfall.xchara.XCharaCombo.XSLASH){
            long fire=h.start()+dev.sangwoo.celestialfall.xchara.XSlashRules.FIRE;
            if(h.blows()==0&&now<=fire)out.add(new Threat(p,"xchara_xslash",h.start(),fire,fire+(long)Math.ceil(dev.sangwoo.celestialfall.xchara.XSlashRules.flight(dev.sangwoo.celestialfall.xchara.XSlashRules.RANGE)),
                Zone.lane(p.getPos(),h.yaw(),0,dev.sangwoo.celestialfall.xchara.XSlashRules.RANGE,dev.sangwoo.celestialfall.xchara.XSlashRules.HALF,dev.sangwoo.celestialfall.xchara.XSlashRules.LOW,dev.sangwoo.celestialfall.xchara.XSlashRules.HIGH),
                false,false,false,dev.sangwoo.celestialfall.xchara.XSlashRules.DAMAGE,false,false));
            return;
        }
        if(h.blows()>=dev.sangwoo.celestialfall.xchara.XCharaCombo.blows(h.combo()))return;
        int c=h.combo(),i=h.blows();long hit=h.start()+dev.sangwoo.celestialfall.xchara.XCharaCombo.blowAt(c,i);
        if(now>hit)return;
        // (2.128.0) the slam: round where it comes down, once its dive has begun (no one knows before)
        if(c==dev.sangwoo.celestialfall.xchara.XCharaCombo.SLAM){
            Vec3d land=dev.sangwoo.celestialfall.xchara.XCharaAttack.landing(p);if(land==null)return;
            out.add(new Threat(p,"xchara"+c,h.start()+dev.sangwoo.celestialfall.xchara.SlamRules.DIVE,hit,hit,
                Zone.ring(land,dev.sangwoo.celestialfall.xchara.SlamRules.BLAST,dev.sangwoo.celestialfall.xchara.SlamRules.BLAST_LOW,dev.sangwoo.celestialfall.xchara.SlamRules.BLAST_HIGH),
                false,false,false,dev.sangwoo.celestialfall.xchara.XCharaCombo.total(c),false,false));
            return;
        }
        // (2.129.0) the three cuts going forward first: struck from where that ends
        Zone zone=Zone.lane(dev.sangwoo.celestialfall.xchara.XCharaCombo.cutter(c)?dev.sangwoo.celestialfall.xchara.XCharaAttack.cutsFrom(p):p.getPos(),h.yaw(),dev.sangwoo.celestialfall.xchara.XCharaCombo.near(c,i),dev.sangwoo.celestialfall.xchara.XCharaCombo.reach(c,i),
            dev.sangwoo.celestialfall.xchara.XCharaCombo.halfWidth(c,i),dev.sangwoo.celestialfall.xchara.XCharaCombo.LOW,dev.sangwoo.celestialfall.xchara.XCharaCombo.HIGH);
        out.add(new Threat(p,"xchara"+c,h.start(),hit,h.start()+dev.sangwoo.celestialfall.xchara.XCharaCombo.lastBlow(c),zone,
            !dev.sangwoo.celestialfall.xchara.XCharaCombo.unblockable(c),false,false,dev.sangwoo.celestialfall.xchara.XCharaCombo.total(c),false,false));
    }
    /** How far a dash has carried its dasher {@code ticks} ticks in (blocks; CombatState.dashSpeed, the whole dash after DASH_TICKS). */
    public static double dashDistance(int ticks){double d=0;for(int i=0;i<Math.min(ticks,CombatState.DASH_TICKS);i++)d+=CombatState.dashSpeed(i);return d;}
}
