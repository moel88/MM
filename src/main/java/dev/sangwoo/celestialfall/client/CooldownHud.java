package dev.sangwoo.celestialfall.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.sangwoo.celestialfall.CelestialFall;
import dev.sangwoo.celestialfall.LongCooldowns;
import dev.sangwoo.celestialfall.client.gacha.GachaFont;
import dev.sangwoo.celestialfall.combat.CombatState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.*;
import org.joml.Matrix4f;
import java.util.UUID;
import static dev.sangwoo.celestialfall.stand.KagenoRules.*;

/**
 * The skill cooldown list (2.42.0, user request: the old "CID KAGENOU" panel is gone, rebuilt after the user's Roblox
 * recording with its pink bars sky blue). On the left under the HP art, the skill used last in a big box on top and the
 * others still cooling in small boxes below it ({@link CooldownList}); each box's bar runs out to the left with its
 * cooldown. Kageno's cooldowns come from the stand's status (the tick each skill is ready again; T and T held share one,
 * named after the one used), Atomic's from its sword's item cooldown. The attack (M1) shows only the rest after a combo,
 * whether its four hits ended it (from when the fourth hit is over, 2.43.1) or a late hit broke it (user request,
 * 2.43.0), and the dash (C) its cooldown from the combat state (2.43.0; the bar by the hotbar is gone). Every cooldown
 * runs once its skill is over (user request, 2.44.0): the server's ready tick is the skill's end plus its cooldown, and
 * the box comes in when the cooldown begins. The list keeps its own clock, the client's ticks while the game runs plus
 * the frame's partial tick: the world's time is set again by the server every second and can step by a tick. 2.73.0
 * (user request: "쿨타임 UI도 지금 너무 크니까 줄여주고 쿨타임이 다 흘러서 UI가 사라질때 모래시계 처럼 흘러내려서 사라지게"):
 * about seven tenths of its size, tucked under the smaller HP art, and a finished box runs out like an hourglass, its
 * box draining through a funnel in its middle while its sand pours down out of its bottom, behind the boxes below, and
 * fades (CooldownList). 2.74.2 (user request: "걍 다른 스탠드를 끼면 다른 스탠드 쿨타임은 사라진다 이게 힘든가? 서로 스탠드가
 * 다른데 왜 흐르는건데"): only the stand they have now has cooldowns in it ({@link #shows}); another stand's run out at
 * once as the stand changes (a Rokakaka, an arrow, the gacha, an operator's command), and come back no more. 2.74.3:
 * the server forgets another stand's long ones too (LongCooldowns.forgetOthers), and begins the new stand's in full;
 * and the list reads no ready tick before the server has set the world's clock ({@link #timed}).
 */
public final class CooldownHud {
    /**
     * The reference's measures, as shares of the screen's height (its left edge as a share of the width); 2.73.0 about
     * seven tenths of them (until 2.72.0: top .374, big .406 by .094, small .271 by .054, gap .0137, text .0385 and .027,
     * padding .0208 and .0139, bars .0069 and .0028).
     */
    private static final double LEFT=.036,TOP=.3,BIG_W=.29,BIG_H=.066,SMALL_W=.195,SMALL_H=.04,GAP=.0105,
        BIG_TEXT=.027,SMALL_TEXT=.0195,BIG_PAD=.015,SMALL_PAD=.01,BIG_BAR=.005,SMALL_BAR=.0022;
    /** A finished box's sand: the light along its surface, and its grains (two colours). */
    static final int RIM=0x8ca8e8ff,GRAIN=0xffa8e8ff,GRAIN_DEEP=0xff5fc6f5;
    /** The boxes' dark translucent violet (the reference's), the bars' sky blue (the gacha's R; the reference's are pink) and their glow. */
    static final int BOX=0xba0e0814,BAR=0xff74d8ff,BAR_TOP=0xffa8e8ff,GLOW=0x2fb4ff;
    /**
     * The attack rests {@link dev.sangwoo.celestialfall.stand.KagenoRules#M1_REST} ticks after a combo and waits
     * {@link dev.sangwoo.celestialfall.stand.KagenoRules#M1_STEP} between hits: this many ticks or more still to run when
     * the status arrives (late by the ping) marks a rest; the combo's own rhythm stays off the list.
     */
    private static final int COMBO_END=14;
    /** The dash's place in the list (after the stand's skill slots), then Star Platinum's punches' rest (2.54.0), its rush (2.57.0), its heavy punch (2.59.0), its Star Finger (2.60.0), its inhale (2.61.0), its beatdown (2.64.0) and its time stop (2.67.0). */
    static final int DASH=10,PUNCHES=11,BARRAGE=12,HEAVY=13,FINGER=14,INHALE=15,BEATDOWN=16,TIME_STOP=17;
    /**
     * Lee So-sang's attack's rest after a combo (2.77.0), after Star Platinum's; their E (2.80.0), R (2.81.0), H (2.82.0),
     * G (2.83.0), Z (2.93.0), H's basic attack (2.95.0), T (2.96.0) and Y (2.97.0).
     */
    static final int ISOSANG=18,ISOSANG_E=19,ISOSANG_R=20,ISOSANG_H=21,ISOSANG_G=22,ISOSANG_Z=23,ISOSANG_VOLLEY=24,ISOSANG_T=25,ISOSANG_Y=26;
    /** X Chara's G, the sword dance (2.112.0), after Lee So-sang's. */
    static final int XCHARA_G=27;
    /** X Chara's attack's rest after a combo (2.114.0). */
    static final int XCHARA=28;
    /** X Chara's Y with the hack on, the restore: from when it is over (or stopped short). (2.119.0: their E; Y from 2.121.0.) */
    static final int XCHARA_E=29;
    /** 30 was the cleave's (2.121.0 to 2.132.5, X Chara's R and then H with the hack on): gone in 2.133.0. */
    /** (2.124.0) X Chara's R with the hack off, the jab: 45 s from its end. */
    static final int XCHARA_JAB=31;
    /** (2.125.0) X Chara's R with the hack on, the double: 20 s from when the wall lets its one go (or from when it was blocked or called off). */
    static final int XCHARA_CLONE=32;
    /** (2.126.0) X Chara's T with the hack on, the weakening: fifty seconds from when it took (or was blocked, or called off). */
    static final int XCHARA_WEAKEN=33;
    /** (2.127.0) X Chara's Y with the hack on, the pull: twenty seconds from the pull (or from when it was blocked, or called off). */
    static final int XCHARA_PULL=34;
    /** (2.128.0) X Chara's G with the hack off, the slam (SlamRules): 60 s from its end, or from when it was stopped short. The name is the video's, "Overwrite Slam". */
    static final int XCHARA_SLAM=35;
    /** (2.129.0) X Chara's E with the hack off, the three cuts (CutterRules): 12 s from their end, or from when they were stopped short before the first. The name is mine, after the video's "Edge Cutter". */
    static final int XCHARA_CUTTER=36;
    /** (2.130.0) X Chara's Y with the hack off, the knives shot: from its end. */
    static final int XCHARA_SHOT=37;
    /** (2.131.0) X Chara's T with the hack off, the small knives thrown ('오염 나이프': 5 s from its end). */
    static final int XCHARA_KNIVES=38;
    /** (2.133.0) X Chara's H with the hack on, the terrain delete ('지형 삭제'): 60 s from its end (2.132.0 to 2.132.5 this was the rain of knives', H with the hack off). */
    static final int XCHARA_ERASE=39;
    /** (2.134.0) X Chara's H with the hack off, the great X slash ('X 대참격'): 50 s from its end, or from when it was stopped short before its X went. */
    static final int XCHARA_X=40;
    /** (2.138.0) X Chara's Z, the teleport ('순간이동'): fifteen seconds from the move, or from when it was called off. The hack on or off alike. */
    static final int XCHARA_Z=41;
    /** (2.143.0) The samurai's G, the one flash ('일섬'): three minutes from its end, or from when it was blocked or called off. */
    static final int SAMURAI_G=42;
    private static long samuraiGSeen;
    /** (2.157.0) The combat engine's evasive ('회피', Defense): fifteen seconds from its end. Everyone's, as the dash is. */
    static final int EVADE=43;
    private static long evadeSeen;
    /**
     * (2.173.0) Crazy Diamond's T: its bottle ('유리병', thirty seconds from when it is over: its last shard thrown, or its
     * shards left fallen) and the wait between its shards' throws ('유리 조각', three seconds from each press, while
     * shards are left). Its splash is in the Star Finger's box ('피 뿌리기', FINGER).
     */
    static final int DIAMOND_BOTTLE=44,DIAMOND_SHARD=45;
    private static long diamondBottleSeen,diamondShardSeen;
    /**
     * (2.202.0) Stone Free's Y held: its sewing ('꿰매기', forty-five seconds from when it is over or stopped short). Its
     * Y tapped, the body come undone into thread, is in the inhale's box ('실 풀기', INHALE: thirty seconds from when its
     * twenty seconds are up, its four passes are used or it is put away).
     */
    static final int STONE_SEW=46;
    private static long stoneSewSeen;
    private static final CooldownList LIST=new CooldownList();
    private static final long[] SEEN=new long[9];
    private static long ticks,dashSeen,punchesSeen,barrageSeen,heavySeen,fingerSeen,inhaleSeen,beatdownSeen,timeStopSeen,atomicSeen,isosangSeen,isosangESeen,isosangRSeen,isosangHSeen,isosangGSeen,isosangZSeen,isosangVSeen,isosangTSeen,isosangYSeen,xcharaGSeen,xcharaESeen,xcharaJabSeen,xcharaSlamSeen,xcharaCutterSeen,xcharaShotSeen,xcharaKnivesSeen,xcharaSeen,xcharaCloneSeen,xcharaWeakenSeen,xcharaPullSeen,xcharaEraseSeen,xcharaXSeen,xcharaZSeen;
    private static boolean atomic;
    private static UUID owner;private static Object world;
    /** The world whose clock the server has set since it was made (2.74.3, WorldTimeMixin). */
    private static Object timed;
    private static CooldownList.Metrics metrics;private static long metricsKey;
    private CooldownHud(){}

    public static void initialize(){
        ClientTickEvents.END_CLIENT_TICK.register(CooldownHud::tick);
        HudRenderCallback.EVENT.register(CooldownHud::render);
    }
    /** The list's clock on this frame (ticks). */
    static double clock(float delta){return ticks+delta;}
    public static void clear(){LIST.clear();java.util.Arrays.fill(SEEN,0);samuraiGSeen=0;evadeSeen=0;diamondBottleSeen=diamondShardSeen=0;stoneSewSeen=0;dashSeen=punchesSeen=barrageSeen=heavySeen=fingerSeen=inhaleSeen=beatdownSeen=timeStopSeen=atomicSeen=isosangSeen=isosangESeen=isosangRSeen=isosangHSeen=isosangGSeen=isosangZSeen=isosangVSeen=isosangTSeen=isosangYSeen=xcharaGSeen=xcharaESeen=xcharaCloneSeen=xcharaWeakenSeen=xcharaPullSeen=xcharaJabSeen=xcharaSlamSeen=xcharaCutterSeen=xcharaShotSeen=xcharaKnivesSeen=xcharaEraseSeen=xcharaXSeen=xcharaZSeen=xcharaSeen=0;atomic=false;owner=null;world=null;}
    /**
     * The server has just set {@code world}'s clock (its time packet, WorldTimeMixin). Until it first does, a world just
     * joined counts from 0, and a ready tick read against it (the long cooldowns are told as the player joins: Fabric
     * runs the join as the game starts the connection, before it sends the world's time) would put its box far ahead
     * (2.74.3: in the multiplayer check, joining again with Atomic's ten minutes running, the box was some 80 s away).
     */
    public static void timed(Object world){timed=world;}
    /** The names the list shows now, top first (for the QA tools). */
    public static java.util.List<String> shown(){return LIST.entries().stream().filter(e->!e.leaving()).map(e->e.name).toList();}

    private static void tick(MinecraftClient mc){
        var p=mc.player;
        if(mc.world==null||p==null||!MapClient.enabled()){if(owner!=null)clear();return;}
        if(!p.getUuid().equals(owner)||mc.world!=world){clear();owner=p.getUuid();world=mc.world;}
        // (2.74.3) nothing told is read before the server has set this world's clock: the ready ticks are its ticks
        if(timed!=mc.world)return;
        if(mc.isPaused())return;
        ticks++;double now=ticks;long time=mc.world.getTime();
        // the stand they have (2.74.2): the server's word of it (ProgressClient), which stays as they die and come back to
        // life; another stand's cooldowns count as over (their boxes drain away), and Star Platinum's short ones are
        // forgotten here as the server forgets them (StandManager), so none comes back with the stand
        String stand=ProgressClient.profile.stand();boolean kageno=shows(G,stand),star="star_platinum".equals(stand);
        if(!star){
            dev.sangwoo.celestialfall.client.stand.StandAttack.forget(p.getUuid());
            dev.sangwoo.celestialfall.client.stand.StandInhale.forget(p.getUuid());
        }
        // (2.147.0) the rush is Star Platinum's and Gold Experience's: each one's cooldown goes with its stand
        dev.sangwoo.celestialfall.client.stand.StandRush.forget(p.getUuid(),stand);boolean gold="gold_experience".equals(stand),diamond="crazy_diamond".equals(stand);
        var status=StandClient.STATES.get(p.getUuid());
        if(status!=null){
            long[] ready=status.ready();
            for(int slot=0;slot<Math.min(ready.length,SEEN.length);slot++){
                long r=kageno?ready[slot]:0,was=SEEN[slot];SEEN[slot]=r;
                if(slot==G||r==was)continue;
                long left=r-time;
                // the attack's steps between hits stay off the list: only its rest after a combo shows
                if(slot==M1&&left>0&&left<COMBO_END)continue;
                show(slot,name(slot,p.getUuid()),left,cooling(slot),now);
            }
        }
        // Atomic: from the server's ledger once it has told it (2.73.0, LongCooldowns: ten minutes, begun again in full on
        // coming back, and since 2.74.0 on coming back to life or being given a stand); else the sword's cooldown share at
        // this tick and one tick on gives its length
        boolean ledger=LongCooldownsClient.known();
        if(ledger){
            long atomicReady=kageno?LongCooldownsClient.ready(LongCooldowns.Skill.ATOMIC):0;
            if(atomicReady!=atomicSeen){show(G,NAMES[G],atomicReady-time,LongCooldownsClient.length(LongCooldowns.Skill.ATOMIC),now);atomicSeen=atomicReady;}
        }else{
            var cooldowns=p.getItemCooldownManager();
            float p0=cooldowns.getCooldownProgress(CelestialFall.ATOMIC_SWORD,0),p1=cooldowns.getCooldownProgress(CelestialFall.ATOMIC_SWORD,1);
            boolean running=kageno&&p0>0;
            if(running&&!atomic&&p0>p1){double total=1/(double)(p0-p1),left=p0*total;LIST.add(G,NAMES[G],now-(total-left),now+left,now);}
            else if(!running&&atomic)LIST.finish(G,now);
            atomic=running;
        }
        // the dash (C): the combat state's tick it is ready again
        long dash=CombatClient.snapshot(p.getUuid()).dashReady();
        if(dash!=dashSeen){show(DASH,dashName(),dash-time,CombatState.DASH_COOLDOWN,now);dashSeen=dash;}
        // (2.157.0) the evasive: the combat state's tick it is ready again, as the server says (not the prediction: an
        // evasive the server turns down shows no box, and with /botand nocooldown the server says it is ready at once)
        long evade=CombatClient.told(p.getUuid()).evadeReady();
        if(evade!=evadeSeen){show(EVADE,"회피",evade-time,dev.sangwoo.celestialfall.engine.Defense.EVADE_COOLDOWN,now);evadeSeen=evade;}
        // Star Platinum's punches (2.54.0): only their rest after a combo, as Kageno's attack (the server's ready tick)
        // (2.154.0) the punches' box is Gold Experience's basic attack's too (its rest after a combo; its own name)
        if(!"gold_experience".equals(stand))dev.sangwoo.celestialfall.client.stand.GoldCombo.forget(p.getUuid());
        if(!"crazy_diamond".equals(stand))dev.sangwoo.celestialfall.client.stand.DiamondCombo.forget(p.getUuid());
        // (2.222.0) and Stone Free's basic attack's, as Crazy Diamond's (named as theirs; this box does not ask shows)
        if(!"stone_free".equals(stand))dev.sangwoo.celestialfall.client.stand.StoneCombo.forget(p.getUuid());
        // (2.244.0) and King Crimson's
        if(!"king_crimson".equals(stand))dev.sangwoo.celestialfall.client.stand.CrimsonCombo.forget(p.getUuid());
        long punches=star?dev.sangwoo.celestialfall.client.stand.StandAttack.ready(p.getUuid()):"gold_experience".equals(stand)?dev.sangwoo.celestialfall.client.stand.GoldCombo.ready(p.getUuid())
            :"crazy_diamond".equals(stand)?dev.sangwoo.celestialfall.client.stand.DiamondCombo.ready(p.getUuid())
            :"stone_free".equals(stand)?dev.sangwoo.celestialfall.client.stand.StoneCombo.ready(p.getUuid())
            :"king_crimson".equals(stand)?dev.sangwoo.celestialfall.client.stand.CrimsonCombo.ready(p.getUuid()):0;
        if(punches!=punchesSeen){show(PUNCHES,"gold_experience".equals(stand)||"crazy_diamond".equals(stand)||"stone_free".equals(stand)||"king_crimson".equals(stand)?GOLD_PUNCHES:punchesName(),punches-time,dev.sangwoo.celestialfall.stand.StarPlatinumRules.REST,now);punchesSeen=punches;}
        // its rush (2.57.0): from when it is over (the server's ready tick, told as it ends)
        // ((2.170.0) and Crazy Diamond's: its own name; (2.199.0) and Stone Free's)
        boolean stone="stone_free".equals(stand);
        // ((2.241.0) and King Crimson's E, its heavy blows: from when they are over)
        boolean crimson="king_crimson".equals(stand);
        if(!crimson)dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.forget(p.getUuid());
        long barrage=star||gold||diamond||stone?dev.sangwoo.celestialfall.client.stand.StandRush.ready(p.getUuid()):crimson?dev.sangwoo.celestialfall.client.stand.CrimsonHeavy.ready(p.getUuid()):0;
        if(barrage!=barrageSeen){show(BARRAGE,gold?MUDA:diamond?DORA:stone?STONE_RUSH:crimson?HEAVY_BLOWS:barrageName(),barrage-time,crimson?dev.sangwoo.celestialfall.stand.KingCrimsonRules.HEAVY_COOLDOWN:gold?dev.sangwoo.celestialfall.stand.GoldExperienceRules.RUSH_COOLDOWN:diamond?dev.sangwoo.celestialfall.stand.CrazyDiamondRules.RUSH_COOLDOWN:stone?dev.sangwoo.celestialfall.stand.StoneFreeRules.RUSH_COOLDOWN:dev.sangwoo.celestialfall.stand.StarPlatinumRules.RUSH_COOLDOWN,now);barrageSeen=barrage;}
        // its heavy punch (2.59.0): from when it is over, or stopped short (the server's ready tick, told with each of its punches' news)
        // (2.148.0) the heavy punch's box is Gold Experience's overdrive's too (its own name and length)
        if(!gold)dev.sangwoo.celestialfall.client.stand.GoldPunch.forget(p.getUuid());
        // (2.171.0) and Crazy Diamond's R's (its own name and length: from when whom it struck is home again, or its punch is over)
        if(!diamond)dev.sangwoo.celestialfall.client.stand.DiamondPunch.forget(p.getUuid());
        // (2.200.0) and Stone Free's R's, its strong punch on a string (the user's word for it, "강펀치": the box's own name; its own length)
        if(!stone)dev.sangwoo.celestialfall.client.stand.StonePunch.forget(p.getUuid());
        // (2.235.0) and King Crimson's R's, tapped or held: one cooldown, named for the one last used (its own length)
        if(!crimson)dev.sangwoo.celestialfall.client.stand.CrimsonPunch.forget(p.getUuid());
        long heavy=star?dev.sangwoo.celestialfall.client.stand.StandAttack.heavyReady(p.getUuid()):gold?dev.sangwoo.celestialfall.client.stand.GoldPunch.ready(p.getUuid()):diamond?dev.sangwoo.celestialfall.client.stand.DiamondPunch.ready(p.getUuid())
            :stone?dev.sangwoo.celestialfall.client.stand.StonePunch.ready(p.getUuid()):crimson?dev.sangwoo.celestialfall.client.stand.CrimsonPunch.ready(p.getUuid()):0;
        // ((2.172.0) its heal punch shares it, under its own name: the user's word for it)
        if(heavy!=heavySeen){show(HEAVY,gold?OVERDRIVE:diamond?(dev.sangwoo.celestialfall.client.stand.DiamondPunch.healing(p.getUuid())?HEAL_PUNCH:COMEBACK):crimson&&dev.sangwoo.celestialfall.client.stand.CrimsonPunch.held(p.getUuid())?TIME_ERASED:heavyName(),heavy-time,gold?dev.sangwoo.celestialfall.stand.GoldExperienceRules.OVER_COOLDOWN:diamond?dev.sangwoo.celestialfall.stand.CrazyDiamondRules.PUNCH_COOLDOWN:stone?dev.sangwoo.celestialfall.stand.StoneFreeRules.PUNCH_COOLDOWN:crimson?dev.sangwoo.celestialfall.stand.KingCrimsonRules.COOLDOWN:dev.sangwoo.celestialfall.stand.StarPlatinumRules.HEAVY_COOLDOWN,now);heavySeen=heavy;}
        // its Star Finger (2.60.0): the same, told with each of its punches' news
        // (2.151.0) the Star Finger's box is Gold Experience's giving life's (T) too: from when its frog is gone, its fly is
        // gone (swatted or its time up), or its punch is over with no fly (its own name and length)
        if(!gold)dev.sangwoo.celestialfall.client.stand.GoldLife.forget(p.getUuid());
        // (2.173.0) and Crazy Diamond's splash of its blood (T): from its end, or from when it was stopped short
        if(!diamond)dev.sangwoo.celestialfall.client.stand.DiamondBlood.forget(p.getUuid());
        // (2.205.0) and Stone Free's T's, the thread it cuts an arm or a leg off with ('절단'): from when its cast is over (the part cut, no one met, or its thread snapped)
        if(!stone)dev.sangwoo.celestialfall.client.stand.StoneSever.forget(p.getUuid());
        // (2.242.0) and King Crimson's T's, the counter foreseen ('예지 반격'): from when it is over, whether a blow came or not
        if(!crimson)dev.sangwoo.celestialfall.client.stand.CrimsonCounter.forget(p.getUuid());
        long finger=crimson?dev.sangwoo.celestialfall.client.stand.CrimsonCounter.ready(p.getUuid()):star?dev.sangwoo.celestialfall.client.stand.StandAttack.fingerReady(p.getUuid()):gold?dev.sangwoo.celestialfall.client.stand.GoldLife.ready(p.getUuid()):diamond?dev.sangwoo.celestialfall.client.stand.DiamondBlood.splashReady(p.getUuid()):stone?dev.sangwoo.celestialfall.client.stand.StoneSever.ready(p.getUuid()):0;
        if(finger!=fingerSeen){show(FINGER,crimson?FORESEEN:gold?LIFE:diamond?BLOOD_SPLASH:stone?STONE_SEVER:fingerName(),finger-time,crimson?dev.sangwoo.celestialfall.stand.KingCrimsonRules.COUNTER_COOLDOWN:gold?dev.sangwoo.celestialfall.stand.GoldExperienceRules.LIFE_COOLDOWN:diamond?dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SPLASH_COOLDOWN:stone?dev.sangwoo.celestialfall.stand.StoneFreeRules.SEVER_COOLDOWN:dev.sangwoo.celestialfall.stand.StarPlatinumRules.FINGER_COOLDOWN,now);fingerSeen=finger;}
        // (2.173.0) its bottle, from when it is over; the wait between its shards' throws while it is open
        long bottle=diamond?dev.sangwoo.celestialfall.client.stand.DiamondBlood.bottleReady(p.getUuid()):0;
        if(bottle!=diamondBottleSeen){show(DIAMOND_BOTTLE,BOTTLE,bottle-time,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BOTTLE_COOLDOWN,now);diamondBottleSeen=bottle;}
        long shard=diamond?dev.sangwoo.celestialfall.client.stand.DiamondBlood.nextThrowTick(p.getUuid()):0;
        if(shard!=diamondShardSeen){show(DIAMOND_SHARD,SHARDS,shard-time,dev.sangwoo.celestialfall.stand.CrazyDiamondRules.SHARD_EVERY,now);diamondShardSeen=shard;}
        // its inhale (2.61.0): from when it is over (the server's ready tick, told as it ends)
        // (2.149.0) Gold Experience's healing (Y) is in the inhale's box: from when either one is over
        if(!gold)dev.sangwoo.celestialfall.client.stand.GoldHeal.forget(p.getUuid());
        // (2.202.0) and Stone Free's Y's, its body come undone into thread: from when it is over (its time up, its passes
        // used, or put away); its Y held, the sewing, has a box of its own
        if(!stone)dev.sangwoo.celestialfall.client.stand.StoneBody.forget(p.getUuid());
        // (2.236.0) and King Crimson's Y's, its clone: from when the time erased is over
        if(!crimson)dev.sangwoo.celestialfall.client.stand.CrimsonClone.forget(p.getUuid());
        long inhale=crimson?dev.sangwoo.celestialfall.client.stand.CrimsonClone.rests(p.getUuid()):star?dev.sangwoo.celestialfall.client.stand.StandInhale.ready(p.getUuid()):gold?dev.sangwoo.celestialfall.client.stand.GoldHeal.ready(p.getUuid()):stone?dev.sangwoo.celestialfall.client.stand.StoneBody.ready(p.getUuid()):0;
        if(inhale!=inhaleSeen){show(INHALE,crimson?CLONE_LEFT:gold?HEALING:stone?STONE_UNRAVEL:inhaleName(),inhale-time,crimson?dev.sangwoo.celestialfall.stand.KingCrimsonRules.CLONE_COOLDOWN:gold?dev.sangwoo.celestialfall.stand.GoldExperienceRules.HEAL_COOLDOWN:stone?dev.sangwoo.celestialfall.stand.StoneFreeRules.BODY_COOLDOWN:dev.sangwoo.celestialfall.stand.StarPlatinumRules.INHALE_COOLDOWN,now);inhaleSeen=inhale;}
        long sew=stone?dev.sangwoo.celestialfall.client.stand.StoneBody.sewReady(p.getUuid()):0;
        if(sew!=stoneSewSeen){show(STONE_SEW,STONE_SEWING,sew-time,dev.sangwoo.celestialfall.stand.StoneFreeRules.SEW_COOLDOWN,now);stoneSewSeen=sew;}
        // its beatdown (2.64.0): from when its blow is over, or its cutscene (the server's ready tick, told with its punches'
        // news; 2.73.0: from its ledger, which keeps it as they leave or die, once the server has told it)
        // (2.150.0) the beatdown's box is Gold Experience's beatdown's too (its own name and length; not kept in the ledger)
        // (2.176.0) and Crazy Diamond's G's (its own length; not kept in the ledger, as Gold Experience's)
        if(!gold)dev.sangwoo.celestialfall.client.stand.GoldBeatdown.forget(p.getUuid());
        if(!diamond)dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.forget(p.getUuid());
        // (2.212.0) and Stone Free's G's (its own length; not kept in the ledger, as Crazy Diamond's)
        if(!stone)dev.sangwoo.celestialfall.client.stand.StoneBeatdown.forget(p.getUuid());
        long beatdown=gold?dev.sangwoo.celestialfall.client.stand.GoldBeatdown.ready(p.getUuid()):diamond?dev.sangwoo.celestialfall.client.stand.DiamondBeatdown.ready(p.getUuid()):stone?dev.sangwoo.celestialfall.client.stand.StoneBeatdown.ready(p.getUuid()):!star?0:ledger?LongCooldownsClient.ready(LongCooldowns.Skill.BEATDOWN):dev.sangwoo.celestialfall.client.stand.StandAttack.beatdownReady(p.getUuid());
        int beatdownLength=gold?dev.sangwoo.celestialfall.stand.GoldExperienceRules.BEAT_COOLDOWN:diamond?dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BEAT_COOLDOWN:stone?dev.sangwoo.celestialfall.stand.StoneFreeRules.BEAT_COOLDOWN:ledger?LongCooldownsClient.length(LongCooldowns.Skill.BEATDOWN):dev.sangwoo.celestialfall.stand.StarPlatinumRules.BEATDOWN_COOLDOWN;
        if(beatdown!=beatdownSeen){show(BEATDOWN,gold?SEVEN_PAGES:beatdownName(),beatdown-time,beatdownLength,now);beatdownSeen=beatdown;}
        // its time stop (2.67.0): from when time moves again, or its call was cut short (the server's ready tick, told as it
        // ends; 2.73.0: from its ledger once the server has told it, as the beatdown's)
        // (2.152.0) the time stop's box is Gold Experience's tree of life's (H) too: from when the tree is back in the ground,
        // or it was stopped short (its own name and length; not kept in the ledger)
        if(!gold)dev.sangwoo.celestialfall.client.stand.GoldTree.forget(p.getUuid());
        // (2.182.0) and Crazy Diamond's H's, break and restore: from when it is over (the stand back in its guard), or it was
        // stopped short (its own name and length; not kept in the ledger)
        if(!diamond)dev.sangwoo.celestialfall.client.stand.DiamondBreak.forget(p.getUuid());
        // (2.210.0) and Stone Free's H's, the Möbius strip ('뫼비우스의 띠'): from when it comes undone (its own name and
        // length; not kept in the ledger). (The lasso that was its H, 2.209.0, is the OP command's only: it has no rest.)
        if(!stone)dev.sangwoo.celestialfall.client.stand.StoneMobius.forget(p.getUuid());
        // (2.239.0) and King Crimson's H's, the Epitaph: from when its user no longer looks into the future
        if(!crimson)dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.forget(p.getUuid());
        long timeStop=crimson?dev.sangwoo.celestialfall.client.stand.CrimsonEpitaph.rests(p.getUuid()):gold?dev.sangwoo.celestialfall.client.stand.GoldTree.ready(p.getUuid()):diamond?dev.sangwoo.celestialfall.client.stand.DiamondBreak.ready(p.getUuid()):stone?dev.sangwoo.celestialfall.client.stand.StoneMobius.ready(p.getUuid()):!star?0:ledger?LongCooldownsClient.ready(LongCooldowns.Skill.TIME_STOP):dev.sangwoo.celestialfall.client.stand.StandTimeStop.ready(p.getUuid());
        int timeStopLength=crimson?dev.sangwoo.celestialfall.stand.KingCrimsonRules.EPITAPH_COOLDOWN:gold?dev.sangwoo.celestialfall.stand.GoldExperienceRules.TREE_COOLDOWN:diamond?dev.sangwoo.celestialfall.stand.CrazyDiamondRules.BREAK_COOLDOWN:stone?dev.sangwoo.celestialfall.stand.StoneFreeRules.MOBIUS_COOLDOWN:ledger?LongCooldownsClient.length(LongCooldowns.Skill.TIME_STOP):dev.sangwoo.celestialfall.stand.StarPlatinumRules.TS_COOLDOWN;
        if(timeStop!=timeStopSeen){show(TIME_STOP,crimson?EPITAPH:gold?TREE:diamond?BREAK_RESTORE:stone?STONE_MOBIUS:timeStopName(),timeStop-time,timeStopLength,now);timeStopSeen=timeStop;}
        // Lee So-sang's attack (2.77.0): only its rest after a combo, as the others' (the server's ready tick, told with each hit's news)
        boolean isosang=shows(ISOSANG,stand);if(!isosang)dev.sangwoo.celestialfall.client.isosang.IsosangClient.forget(p.getUuid());
        long sword=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.ready(p.getUuid()):0;
        if(sword!=isosangSeen){show(ISOSANG,isosangName(),sword-time,dev.sangwoo.celestialfall.isosang.IsosangRules.REST,now);isosangSeen=sword;}
        // their E (2.80.0): from when the empowered combo it gave is over (the server's ready tick, told with each hit's news)
        long empower=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.eReady(p.getUuid()):0;
        if(empower!=isosangESeen){show(ISOSANG_E,isosangEName(),empower-time,dev.sangwoo.celestialfall.isosang.IsosangRules.E_COOLDOWN,now);isosangESeen=empower;}
        // their R (2.81.0): from when its motion is over, or it was cut short (the server's ready tick, told with each swing's news)
        long sweep=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.rReady(p.getUuid()):0;
        if(sweep!=isosangRSeen){show(ISOSANG_R,isosangRName(),sweep-time,dev.sangwoo.celestialfall.isosang.IsosangRules.R_COOLDOWN,now);isosangRSeen=sweep;}
        // their H (2.82.0): from when the sword formation is over, or it ended early (the server's ready tick, told with each swing's news)
        long formation=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.hReady(p.getUuid()):0;
        if(formation!=isosangHSeen){show(ISOSANG_H,isosangHName(),formation-time,dev.sangwoo.celestialfall.isosang.IsosangRules.H_COOLDOWN,now);isosangHSeen=formation;}
        // their G (2.83.0): from when its cutscene is over, or it was called off (the server's ready tick, told with each swing's news)
        long ultimate=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.gReady(p.getUuid()):0;
        if(ultimate!=isosangGSeen){show(ISOSANG_G,isosangGName(),ultimate-time,dev.sangwoo.celestialfall.isosang.IsosangRules.G_COOLDOWN,now);isosangGSeen=ultimate;}
        // their Z (2.93.0): from when its last move is used, or its window is over with fewer (the server's ready tick, told with each formation's news)
        long cross=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.zReady(p.getUuid()):0;
        if(cross!=isosangZSeen){show(ISOSANG_Z,isosangZName(),cross-time,dev.sangwoo.celestialfall.isosang.IsosangRules.Z_COOLDOWN,now);isosangZSeen=cross;}
        // H's basic attack (2.95.0): from when its last sword has struck (the server's ready tick, told with each volley's news)
        long volley=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.vReady(p.getUuid()):0;
        if(volley!=isosangVSeen){show(ISOSANG_VOLLEY,isosangVolleyName(),volley-time,dev.sangwoo.celestialfall.isosang.IsosangRules.VOLLEY_COOLDOWN,now);isosangVSeen=volley;}
        // their T (2.96.0): from when it is over, or it was called off (the server's ready tick, told with each T's news)
        long lunge=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.tReady(p.getUuid()):0;
        // (2.96.4: no cooldown for now, "T는 아직 쿨타임 없게": no slot; the moment it holds her is no cooldown)
        if(lunge!=isosangTSeen){
            if(dev.sangwoo.celestialfall.isosang.IsosangRules.LUNGE_COOLDOWN>0)show(ISOSANG_T,isosangTName(),lunge-time,dev.sangwoo.celestialfall.isosang.IsosangRules.LUNGE_COOLDOWN,now);
            else LIST.finish(ISOSANG_T,now);
            isosangTSeen=lunge;
        }
        // (2.97.0) Y: from when its swords are gone (the server's word of when it is ready again)
        long cage=isosang?dev.sangwoo.celestialfall.client.isosang.IsosangClient.yReady(p.getUuid()):0;
        if(cage!=isosangYSeen){show(ISOSANG_Y,isosangYName(),cage-time,dev.sangwoo.celestialfall.isosang.IsosangRules.CAGE_COOLDOWN,now);isosangYSeen=cage;}
        // (2.143.0) the samurai's G: from when it is over, blocked by a guard or called off (the server's word of when it is ready again)
        long flash=shows(SAMURAI_G,stand)?dev.sangwoo.celestialfall.client.samurai.SamuraiClient.ready(p.getUuid()):0;
        if(flash!=samuraiGSeen){show(SAMURAI_G,"일섬",flash-time,dev.sangwoo.celestialfall.samurai.SamuraiRules.COOLDOWN,now);samuraiGSeen=flash;}
        // (2.112.0) X Chara's G: from when it is over, blocked by a guard or called off (the server's word of when it is ready again)
        long dance=shows(XCHARA_G,stand)?dev.sangwoo.celestialfall.client.xchara.XCharaClient.ready(p.getUuid()):0;
        if(dance!=xcharaGSeen){show(XCHARA_G,xcharaGName(),dance-time,dev.sangwoo.celestialfall.xchara.XCharaRules.COOLDOWN,now);xcharaGSeen=dance;}
        // (2.119.0) their E: from when it is over (the server's word of when it is ready again, told as it starts)
        long heal=shows(XCHARA_E,stand)?dev.sangwoo.celestialfall.client.xchara.HealClient.ready(p.getUuid()):0;
        if(shows(XCHARA,stand)==false)dev.sangwoo.celestialfall.client.xchara.HealClient.forget(p.getUuid());
        if(heal!=xcharaESeen){show(XCHARA_E,xcharaEName(),heal-time,dev.sangwoo.celestialfall.xchara.XCharaRules.HEAL_COOLDOWN,now);xcharaESeen=heal;}
        // (2.121.0) their R, the cleave: from when it is over (the server's ready tick, told with the knife's news)
        long jab=shows(XCHARA_JAB,stand)?dev.sangwoo.celestialfall.client.xchara.KnifeClient.jabReady(p.getUuid()):0;
        if(jab!=xcharaJabSeen){show(XCHARA_JAB,xcharaJabName(),jab-time,dev.sangwoo.celestialfall.xchara.XCharaCombo.JAB_COOLDOWN,now);xcharaJabSeen=jab;}
        // (2.125.0) their R with the hack on, the double: from when it is over, blocked or called off (the server's word of when it is ready again)
        long clone=shows(XCHARA_CLONE,stand)?dev.sangwoo.celestialfall.client.xchara.CloneClient.ready(p.getUuid()):0;
        if(clone!=xcharaCloneSeen){show(XCHARA_CLONE,"분신",clone-time,dev.sangwoo.celestialfall.xchara.CloneRules.COOLDOWN,now);xcharaCloneSeen=clone;}
        long weaken=shows(XCHARA_WEAKEN,stand)?dev.sangwoo.celestialfall.client.xchara.WeakenClient.ready(p.getUuid()):0;
        if(weaken!=xcharaWeakenSeen){show(XCHARA_WEAKEN,"약화",weaken-time,dev.sangwoo.celestialfall.xchara.WeakenRules.COOLDOWN,now);xcharaWeakenSeen=weaken;}
        // (2.127.0) their Y with the hack on, the pull
        long slam=shows(XCHARA_SLAM,stand)?dev.sangwoo.celestialfall.client.xchara.KnifeClient.slamReady(p.getUuid()):0;
        if(slam!=xcharaSlamSeen){show(XCHARA_SLAM,"덮어쓰기 강타",slam-time,dev.sangwoo.celestialfall.xchara.SlamRules.COOLDOWN,now);xcharaSlamSeen=slam;}
        // (2.129.0) their E with the hack off, the three cuts
        long cutter=shows(XCHARA_CUTTER,stand)?dev.sangwoo.celestialfall.client.xchara.KnifeClient.cutterReady(p.getUuid()):0;
        if(cutter!=xcharaCutterSeen){show(XCHARA_CUTTER,"칼날 베기",cutter-time,dev.sangwoo.celestialfall.xchara.CutterRules.COOLDOWN,now);xcharaCutterSeen=cutter;}
        long shot=shows(XCHARA_SHOT,stand)?dev.sangwoo.celestialfall.client.xchara.KnifeClient.shotReady(p.getUuid()):0;
        if(shot!=xcharaShotSeen){show(XCHARA_SHOT,"칼날 발사",shot-time,dev.sangwoo.celestialfall.xchara.ShotRules.COOLDOWN,now);xcharaShotSeen=shot;}
        long knives=shows(XCHARA_KNIVES,stand)?dev.sangwoo.celestialfall.client.xchara.KnifeClient.knivesReady(p.getUuid()):0;
        if(knives!=xcharaKnivesSeen){show(XCHARA_KNIVES,"오염 나이프",knives-time,dev.sangwoo.celestialfall.xchara.KnivesRules.COOLDOWN,now);xcharaKnivesSeen=knives;}
        // (2.133.0) X Chara's H with the hack off, the delete slash: 60 s from its end
        long erase=shows(XCHARA_ERASE,stand)?dev.sangwoo.celestialfall.client.xchara.KnifeClient.eraseReady(p.getUuid()):0;
        if(erase!=xcharaEraseSeen){show(XCHARA_ERASE,"지형 삭제",erase-time,dev.sangwoo.celestialfall.xchara.EraseRules.COOLDOWN,now);xcharaEraseSeen=erase;}
        // (2.134.0) X Chara's H with the hack off, the great X slash: 50 s from its end
        long xslash=shows(XCHARA_X,stand)?dev.sangwoo.celestialfall.client.xchara.KnifeClient.xslashReady(p.getUuid()):0;
        if(xslash!=xcharaXSeen){show(XCHARA_X,"X 대참격",xslash-time,dev.sangwoo.celestialfall.xchara.XSlashRules.COOLDOWN,now);xcharaXSeen=xslash;}
        // (2.138.0) X Chara's Z, the teleport: 15 s from the move
        long blink=shows(XCHARA_Z,stand)?dev.sangwoo.celestialfall.client.xchara.BlinkClient.ready(p.getUuid()):0;
        if(blink!=xcharaZSeen){show(XCHARA_Z,"순간이동",blink-time,dev.sangwoo.celestialfall.xchara.BlinkRules.COOLDOWN,now);xcharaZSeen=blink;}
        long pull=shows(XCHARA_PULL,stand)?dev.sangwoo.celestialfall.client.xchara.PullClient.ready(p.getUuid()):0;
        if(pull!=xcharaPullSeen){show(XCHARA_PULL,"끌어오기",pull-time,dev.sangwoo.celestialfall.xchara.PullRules.COOLDOWN,now);xcharaPullSeen=pull;}
        // (2.114.0) their knife: only its rest after a combo, as the others' (the server's ready tick, told with each hit's news)
        boolean xchara=shows(XCHARA,stand);if(!xchara)dev.sangwoo.celestialfall.client.xchara.KnifeClient.forget(p.getUuid());
        long knife=xchara?dev.sangwoo.celestialfall.client.xchara.KnifeClient.ready(p.getUuid()):0;
        if(knife!=xcharaSeen){show(XCHARA,xcharaName(),knife-time,dev.sangwoo.celestialfall.xchara.XCharaCombo.REST,now);xcharaSeen=knife;}
        LIST.update(now);
    }
    /**
     * Whether the list shows this slot's cooldown to a player whose stand is {@code stand} (2.74.2): Kageno's skills and
     * Atomic to Kageno's user, Star Platinum's to its, and the dash to everyone; none of a stand's to one who has none
     * (after a Rokakaka). Since 2.74.3 the server keeps no long cooldown of another stand either (LongCooldowns): getting
     * the stand again (the arrow, the gacha) begins its long ones in full.
     */
    static boolean shows(int slot,String stand){
        if(slot==DASH||slot==EVADE)return true;
        // (2.77.0) Lee So-sang's to theirs
        if(slot==ISOSANG||slot==ISOSANG_E||slot==ISOSANG_R||slot==ISOSANG_H||slot==ISOSANG_G||slot==ISOSANG_Z||slot==ISOSANG_VOLLEY||slot==ISOSANG_T||slot==ISOSANG_Y)return "isosang".equals(stand);
        // (2.143.0) the samurai's to theirs
        if(slot==SAMURAI_G)return "samurai".equals(stand);
        // (2.112.0) X Chara's to theirs
        if(slot==XCHARA_G||slot==XCHARA||slot==XCHARA_E||slot==XCHARA_JAB||slot==XCHARA_CLONE||slot==XCHARA_WEAKEN||slot==XCHARA_PULL||slot==XCHARA_SLAM||slot==XCHARA_CUTTER||slot==XCHARA_SHOT||slot==XCHARA_KNIVES||slot==XCHARA_ERASE||slot==XCHARA_X||slot==XCHARA_Z)return "x_chara".equals(stand);
        // (2.147.0) the rush's box is Gold Experience's muda rush's too
        // (2.154.0) and the punches' box its basic attack's
        if((slot==PUNCHES||slot==BARRAGE||slot==HEAVY||slot==INHALE||slot==BEATDOWN||slot==FINGER||slot==TIME_STOP)&&"gold_experience".equals(stand))return true;
        // (2.170.0) and the rush's box Crazy Diamond's rush's; (2.171.0) the heavy punch's its R's
        if((slot==BARRAGE||slot==HEAVY)&&"crazy_diamond".equals(stand))return true;
        // (2.173.0) the Star Finger's box its splash's (T), and its bottle's and shards' own
        if(slot==FINGER&&"crazy_diamond".equals(stand))return true;
        // (2.176.0) and the beatdown's box its G's; (2.182.0) the time stop's its H's
        if((slot==BEATDOWN||slot==TIME_STOP)&&"crazy_diamond".equals(stand))return true;
        if(slot==DIAMOND_BOTTLE||slot==DIAMOND_SHARD)return "crazy_diamond".equals(stand);
        // (2.199.0) and the rush's box Stone Free's rush's; (2.200.0) the heavy punch's its R's, its strong punch on a string
        if((slot==BARRAGE||slot==HEAVY)&&"stone_free".equals(stand))return true;
        // (2.202.0) the inhale's box its Y's, the body come undone into thread; its sewing's is its own
        if(slot==INHALE&&"stone_free".equals(stand))return true;
        // (2.205.0) and the Star Finger's box its T's, the thread it cuts an arm or a leg off with
        if(slot==FINGER&&"stone_free".equals(stand))return true;
        // (2.208.0) and the time stop's box its H's, the net drawn tight; (2.212.0) the beatdown's its G's
        if((slot==TIME_STOP||slot==BEATDOWN)&&"stone_free".equals(stand))return true;
        if(slot==STONE_SEW)return "stone_free".equals(stand);
        // (2.241.0) the rush's box King Crimson's E's, its heavy blows
        if(slot==BARRAGE&&"king_crimson".equals(stand))return true;
        // (2.235.0) the heavy punch's box King Crimson's R's, tapped or held
        // (2.236.0) and the inhale's its Y's, its clone
        // (2.239.0) and the time stop's its H's, the Epitaph
        // (2.242.0) and the Star Finger's its T's, the counter foreseen
        if((slot==HEAVY||slot==INHALE||slot==TIME_STOP||slot==FINGER)&&"king_crimson".equals(stand))return true;
        return (slot<DASH?"kageno":"star_platinum").equals(stand);
    }
    /**
     * A cooldown that runs out {@code left} ticks from now, the last {@code length} ticks of that wait: until then its skill
     * is still being used and the list shows nothing for it (user request, 2.44.0). One that is over takes its box away.
     */
    private static void show(int slot,String name,long left,int length,double now){
        if(left<2)LIST.finish(slot,now);
        else LIST.schedule(slot,name,now+left-length,now+left,now);
    }
    /** The dash's name in the list: Korean like the stand's skill names beside it (KagenoRules.NAMES), whatever the game's language. */
    private static String dashName(){return "대시";}
    /** Star Platinum's punches' name in the list: its shout. */
    private static String punchesName(){return "오라!";}
    /** Star Platinum's rush's name in the list (the user's word for it). */
    private static String barrageName(){return "러시";}
    /** Gold Experience's basic attack in the list (2.154.0): the punches' box, named as the other characters' are. */
    static final String GOLD_PUNCHES="평타";
    /** Gold Experience's rush in the list (2.147.0): the rush's box, named for its own. */
    static final String MUDA="무다 러시";
    /** Crazy Diamond's rush in the list (2.170.0): the rush's box, named for its own ("도라라라…"). */
    static final String DORA="도라 러시";
    /** Stone Free's rush in the list (2.199.0): the rush's box, named plainly (the recording sent for it is of blows, with no call to name it for). */
    static final String STONE_RUSH="러시";
    /** Stone Free's Y in the list (2.202.0): the inhale's box, named for what it does (the body's thread let loose). */
    static final String STONE_UNRAVEL="실 풀기";
    /** Stone Free's Y held in the list (2.202.0): its own box, named for what it does (the user's word for it: "꿰매서"). */
    static final String STONE_SEWING="꿰매기";
    /** Stone Free's T in the list (2.205.0): the Star Finger's box, named for what it does (the user's word for it: "절단"). */
    static final String STONE_SEVER="절단";
    /** King Crimson's R held in the list (2.235.0): the heavy punch's box, which tapped it goes by the box's own name, named for what it does. */
    static final String TIME_ERASED="시간 삭제";
    /** (2.241.0) King Crimson's E in the rush's box: its heavy blows, one after another. */
    static final String HEAVY_BLOWS="연속 강타";
    /** (2.242.0) King Crimson's T in the Star Finger's box: the blow foreseen, erased, and answered from behind. */
    static final String FORESEEN="예지 반격";
    /** (2.236.0) King Crimson's Y in the inhale's box: its user's clone, left standing in the time they erase. */
    static final String CLONE_LEFT="분신";
    /** (2.239.0) King Crimson's H in the time stop's box: the Epitaph on its user's brow (the user's word for it: "H 에피타프"). */
    static final String EPITAPH="에피타프";
    /** Stone Free's H in the list (2.209.0): the time stop's box, named for what it is (the lasso it swings). */
    static final String STONE_MOBIUS="뫼비우스의 띠";
    /** Crazy Diamond's R in the list (2.171.0): the heavy punch's box, named for its own (the blow that comes back). */
    static final String COMEBACK="되돌아오는 한 방";
    /** Crazy Diamond's heal punch in the list (2.172.0: R in its restoration mode, sharing its strong punch's box; the user's word for it). */
    static final String HEAL_PUNCH="강펀치 힐";
    /** Crazy Diamond's T in the list (2.173.0): its splash of blood (the Star Finger's box), its bottle, and the wait between its shards. */
    static final String BLOOD_SPLASH="피 뿌리기",BOTTLE="유리병",SHARDS="유리 조각";
    /** Gold Experience's overdrive in the list (2.148.0): the heavy punch's box, named for its own (the user's word for it). */
    static final String OVERDRIVE="감각폭주";
    /** Gold Experience's healing in the list (2.149.0): the inhale's box, named for its own. */
    static final String HEALING="치유";
    /** Gold Experience's beatdown in the list (2.150.0): the beatdown's box, named for its own (the user's word for it). */
    static final String SEVEN_PAGES="7페이지 무다";
    /** Gold Experience's giving life in the list (2.151.0): the Star Finger's box, named for its own. */
    static final String LIFE="생명 부여";
    /** Gold Experience's tree of life in the list (2.152.0): the time stop's box, named for its own. */
    static final String TREE="생명의 나무";
    /** Crazy Diamond's H in the list (2.182.0): the time stop's box, named for its own (my name for it, as I put it to the user). */
    static final String BREAK_RESTORE="부수고 되돌리기";
    /** Its heavy punch's name in the list (the user's word for it). */
    private static String heavyName(){return "강펀치";}
    /** Its Star Finger's name in the list (the user's word for it). */
    private static String fingerName(){return "스타 핑거";}
    /** Its inhale's name in the list. */
    private static String inhaleName(){return "흡입";}
    /** Its beatdown's name in the list (the user's word for it). */
    private static String beatdownName(){return "비트다운";}
    /** Its time stop's name in the list (the user's word for it). */
    private static String timeStopName(){return "시간 정지";}
    /** Lee So-sang's attack's name in the list (the user's word for it, 2.77.0). */
    private static String isosangName(){return "평타";}
    /** Their E's name in the list (2.80.0; my choice, the user gave it none: it empowers the sword's next combo). */
    private static String isosangEName(){return "검 강화";}
    /** Their R's name in the list (2.81.0; my choice, the user gave it none: the giant sword it calls). */
    private static String isosangRName(){return "거대한 검";}
    /** Their H's name in the list (2.82.0; the name the user's video gives the state it puts them in: 검진, the sword formation). */
    private static String isosangHName(){return "검진";}
    /** (2.83.0) Lee So-sang's G. */
    private static String isosangGName(){return "궁극기";}
    /** (2.93.0) Their Z (my choice, the user gave it none: the move across the formation's swords). */
    private static String isosangZName(){return "검진 이동";}
    /** (2.95.0) H's basic attack (the name the user's video gives it). */
    private static String isosangVolleyName(){return "회풍만검";}
    /** (2.96.0) Lee So-sang's T. */
    private static String isosangTName(){return "돌진 베기";}
    /** (2.97.0) Lee So-sang's Y (my choice, the user gave it none: the swords caging the foe). */
    private static String isosangYName(){return "검의 감옥";}
    /** X Chara's G (2.112.0): the video's "Sword Dance". */
    private static String xcharaGName(){return "검무";}
    private static String xcharaEName(){return "복구";}
    private static String xcharaJabName(){return "오염 찌르기";}
    /** X Chara's attack's name in the list (2.114.0; as Lee So-sang's). */
    private static String xcharaName(){return "평타";}
    /** The skill's name; T's cooldown is shared with T held, so it is named after the one cast last. */
    private static String name(int slot,UUID me){
        if(slot!=T)return NAMES[slot];
        StandClient.Cast newest=null;
        for(var c:StandClient.CASTS.values())if(c.caster().equals(me)&&(c.skill()==T||c.skill()==RUSH)&&(newest==null||c.start()>newest.start()))newest=c;
        return newest!=null&&newest.skill()==RUSH?NAMES[RUSH]:NAMES[T];
    }

    public static void render(DrawContext d,float delta){
        var mc=MinecraftClient.getInstance();
        if(!MapClient.enabled()||mc.player==null||mc.world==null||mc.options.hudHidden||mc.player.isSpectator())return;
        if(mc.currentScreen!=null&&!(mc.currentScreen instanceof ChatScreen))return;
        double now=clock(delta);LIST.update(now);
        if(LIST.entries().isEmpty())return;
        int w=d.getScaledWindowWidth(),h=d.getScaledWindowHeight();
        var m=metrics(w,h);var boxes=LIST.layout(now,m);
        d.draw();
        var window=mc.getWindow();double k=window.getScaleFactor();int frameHeight=window.getFramebufferHeight();
        Matrix4f matrix=d.getMatrices().peek().getPositionMatrix();
        // the finished boxes' sand pours down out of their necks behind the boxes below (seen between and under them)
        for(var b:boxes)if(b.entry().leaving())pour(d,b,now);
        // oldest first, so a box sliding over another stays under the newer one
        for(int i=boxes.size()-1;i>=0;i--){
            var b=boxes.get(i);double p=b.presence(),big=b.big(),bh=b.height(),bw=b.width();
            boolean leaving=b.entry().leaving();
            // the box unfolds downwards from its slot's top edge (and a finished one rides up into it as its place closes)
            if(p<=0)continue;
            boolean clip=p<1;
            if(clip){
                int x0=(int)Math.floor(b.x()*k)-2,y1=(int)Math.ceil((b.y()+bh*p)*k),y0=(int)Math.floor(b.y()*k);
                if(y1<=y0)continue;
                RenderSystem.enableScissor(x0,frameHeight-y1,(int)Math.ceil(bw*k)+4,y1-y0);
            }
            double top=b.y()-bh*(1-p),x=b.x();float a=leaving?1:(float)Math.min(1,p*1.6);
            RenderSystem.enableBlend();RenderSystem.disableDepthTest();RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.defaultBlendFunc();
            double bar=Math.max(1/k,(SMALL_BAR+(BIG_BAR-SMALL_BAR)*big)*h),left=b.entry().remaining(now);
            double barRight=x+bw*left,barTop=top+bh-bar;
            double size=(SMALL_TEXT+(BIG_TEXT-SMALL_TEXT)*big)*h,pad=(SMALL_PAD+(BIG_PAD-SMALL_PAD)*big)*h;
            if(!leaving){
                rect(matrix,x,top,x+bw,top+bh,fade(BOX,a),fade(BOX,a));
                if(left>0){
                    // a soft sky-blue light over the bar, added, then the bar itself (lighter along its top edge)
                    RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA,GlStateManager.DstFactor.ONE);
                    rect(matrix,x,barTop-bar*2.2,barRight,barTop,(GLOW&0xffffff),fade(0xff000000|GLOW,a*.42f));
                    RenderSystem.defaultBlendFunc();
                    double edge=Math.min(bar*.45,1.2/k);
                    rect(matrix,x,barTop,barRight,barTop+edge,fade(BAR_TOP,a),fade(BAR_TOP,a));
                    rect(matrix,x,barTop+edge,barRight,top+bh,fade(BAR,a),fade(BAR,a));
                }
                GachaFont.text(b.entry().name,(float)(x+pad),(float)(top+(bh-bar)/2),(float)size,GachaFont.Weight.MEDIUM)
                    .color(0xffffffff).alpha(a).shadow(0x8c000000,.7f,0,(float)(size*.05)).draw(d);
            }else{
                // finished: it drains like an hourglass's upper bulb, down through a funnel in its middle
                double q=b.drain();
                drained(matrix,x,top,bw,bh,q,top,top+bh,BOX,k);
                if(left>0)drained(matrix,x,top,bw,bh,q,barTop,top+bh,BAR,k,barRight);
                rim(matrix,x,top,bw,bh,q,k);
                float fadeText=(float)(1-CooldownList.smooth(q/.45));
                if(fadeText>.01f)GachaFont.text(b.entry().name,(float)(x+pad),(float)(top+(bh-bar)/2+bh*.25*q),(float)size,GachaFont.Weight.MEDIUM)
                    .color(0xffffffff).alpha(fadeText).shadow(0x8c000000,.7f,0,(float)(size*.05)).draw(d);
            }
            if(clip)RenderSystem.disableScissor();
        }
        RenderSystem.enableDepthTest();RenderSystem.enableCull();RenderSystem.defaultBlendFunc();RenderSystem.disableBlend();RenderSystem.setShaderColor(1,1,1,1);
    }
    /** The part of a box ({@code x}, {@code boxTop}, {@code bw} by {@code bh}) still full at {@code q} and between {@code y0} and {@code y1}: column by column under its sand's surface. */
    private static void drained(Matrix4f m,double x,double boxTop,double bw,double bh,double q,double y0,double y1,int color,double k){drained(m,x,boxTop,bw,bh,q,y0,y1,color,k,x+bw);}
    private static void drained(Matrix4f m,double x,double boxTop,double bw,double bh,double q,double y0,double y1,int color,double k,double right){
        if(right<=x||y1<=y0)return;
        int cols=Math.max(12,(int)Math.ceil(bw*k/2.5));
        var buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        int r=color>>16&255,g=color>>8&255,bl=color&255,al=color>>>24;boolean any=false;
        for(int c=0;c<cols;c++){
            double xa=x+bw*c/cols,xb=Math.min(right,x+bw*(c+1)/cols);if(xb<=xa)break;
            double sa=Math.max(y0,boxTop+bh*CooldownList.surface(q,2*(xa-x)/bw-1)),sb=Math.max(y0,boxTop+bh*CooldownList.surface(q,2*(xb-x)/bw-1));
            if(sa>=y1&&sb>=y1)continue;
            sa=Math.min(sa,y1);sb=Math.min(sb,y1);any=true;
            buf.vertex(m,(float)xa,(float)sa,0).color(r,g,bl,al).next();buf.vertex(m,(float)xa,(float)y1,0).color(r,g,bl,al).next();
            buf.vertex(m,(float)xb,(float)y1,0).color(r,g,bl,al).next();buf.vertex(m,(float)xb,(float)sb,0).color(r,g,bl,al).next();
        }
        var built=buf.end();if(any)BufferRenderer.drawWithGlobalProgram(built);
    }
    /** The light along a draining box's sand surface. */
    private static void rim(Matrix4f m,double x,double top,double bw,double bh,double q,double k){
        if(q<=0||q>=1)return;
        int cols=Math.max(12,(int)Math.ceil(bw*k/2.5));double thick=Math.max(1/k,bh*.06);
        var buf=Tessellator.getInstance().getBuffer();buf.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        boolean any=false;double bottom=top+bh;
        for(int c=0;c<cols;c++){
            double xa=x+bw*c/cols,xb=x+bw*(c+1)/cols;
            double sa=top+bh*CooldownList.surface(q,2.0*c/cols-1),sb=top+bh*CooldownList.surface(q,2.0*(c+1)/cols-1);
            if(sa>=bottom-thick&&sb>=bottom-thick)continue;
            float fa=(float)CooldownList.clamp((bottom-sa)/(bh*.3)),fb=(float)CooldownList.clamp((bottom-sb)/(bh*.3));any=true;
            int ca=fade(RIM,fa),cb=fade(RIM,fb);
            buf.vertex(m,(float)xa,(float)sa,0).color(ca>>16&255,ca>>8&255,ca&255,ca>>>24).next();buf.vertex(m,(float)xa,(float)Math.min(bottom,sa+thick),0).color(ca>>16&255,ca>>8&255,ca&255,0).next();
            buf.vertex(m,(float)xb,(float)Math.min(bottom,sb+thick),0).color(cb>>16&255,cb>>8&255,cb&255,0).next();buf.vertex(m,(float)xb,(float)sb,0).color(cb>>16&255,cb>>8&255,cb&255,cb>>>24).next();
        }
        var built=buf.end();if(any)BufferRenderer.drawWithGlobalProgram(built);
    }
    /** A finished box's sand pouring out of its neck (the middle of its bottom edge): a thin stream while it runs, and grains falling and fading. */
    private static void pour(DrawContext d,CooldownList.Box b,double now){
        double since=b.entry().since(now);if(since<0||since>=CooldownList.LEAVE)return;
        double bh=b.height(),neckX=b.x()+b.width()/2,neckY=b.y()+bh*b.presence();
        var m=d.getMatrices().peek().getPositionMatrix();
        var buf=dev.sangwoo.celestialfall.client.gacha.GachaArt.begin(d,false);
        float px=dev.sangwoo.celestialfall.client.ui.SkyUi.px();
        double stream=CooldownList.stream(since);
        if(stream>.01)dev.sangwoo.celestialfall.client.gacha.GachaArt.line(buf,m,(float)neckX,(float)neckY,(float)neckX,(float)(neckY+bh*.9),Math.max(px,(float)(bh*.05)),
            fade(GRAIN,(float)(.85*stream)),fade(GRAIN_DEEP,0));
        for(int i=0;i<CooldownList.GRAINS;i++){
            double[] g=CooldownList.grain(i,since);if(g[2]<=.01)continue;
            float r=(float)Math.max(px*.75,bh*.05*(.7+.6*CooldownList.hash(i*3+3)));
            dev.sangwoo.celestialfall.client.gacha.GachaArt.fill(buf,m,dev.sangwoo.celestialfall.client.gacha.GachaArt.circle((float)(neckX+g[0]*bh),(float)(neckY+g[1]*bh),r,6),
                fade(i%3==0?GRAIN_DEEP:GRAIN,(float)g[2]));
        }
        dev.sangwoo.celestialfall.client.gacha.GachaArt.end(buf);
    }
    /** The list's measures for this screen, widened so every skill's name fits its box. */
    private static CooldownList.Metrics metrics(int w,int h){
        long key=((long)w<<32)^((long)h<<12)^Math.round(MinecraftClient.getInstance().getWindow().getScaleFactor()*64)^(BotandHud.enabled()?1L<<62:0);
        if(metrics!=null&&key==metricsKey)return metrics;
        double top=h*TOP;
        // under the HP art and its money line when they reach this far down
        if(BotandHud.enabled())top=Math.max(top,BotandHudLayout.bottom(w)+6);
        double bigW=h*BIG_W,smallW=h*SMALL_W;
        for(int s=M1;s<=G+4;s++){
            String name=s==G+1?dashName():s==G+2?punchesName():s==G+3?barrageName():s==G+4?heavyName():NAMES[s];
            bigW=Math.max(bigW,GachaFont.width(name,(float)(h*BIG_TEXT),GachaFont.Weight.MEDIUM)+h*BIG_PAD*2.4);
            smallW=Math.max(smallW,GachaFont.width(name,(float)(h*SMALL_TEXT),GachaFont.Weight.MEDIUM)+h*SMALL_PAD*2.4);
        }
        metrics=new CooldownList.Metrics(Math.max(8,w*LEFT),top,bigW,h*BIG_H,smallW,h*SMALL_H,h*GAP);metricsKey=key;
        return metrics;
    }
    private static int fade(int argb,float a){return ((int)((argb>>>24)*Math.max(0,Math.min(1,a)))<<24)|(argb&0xffffff);}
    private static void rect(Matrix4f m,double x0,double y0,double x1,double y1,int top,int bottom){
        if(x1<=x0||y1<=y0)return;
        var b=Tessellator.getInstance().getBuffer();b.begin(VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);
        b.vertex(m,(float)x0,(float)y0,0).color(top>>16&255,top>>8&255,top&255,top>>>24).next();
        b.vertex(m,(float)x0,(float)y1,0).color(bottom>>16&255,bottom>>8&255,bottom&255,bottom>>>24).next();
        b.vertex(m,(float)x1,(float)y1,0).color(bottom>>16&255,bottom>>8&255,bottom&255,bottom>>>24).next();
        b.vertex(m,(float)x1,(float)y0,0).color(top>>16&255,top>>8&255,top&255,top>>>24).next();
        BufferRenderer.drawWithGlobalProgram(b.end());
    }
}
